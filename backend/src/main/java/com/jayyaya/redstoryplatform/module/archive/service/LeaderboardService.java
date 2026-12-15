package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.archive.vo.LeaderboardVO;
import com.jayyaya.redstoryplatform.module.auth.entity.GrowthTitleConfig;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.GrowthTitleConfigMapper;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.story.service.SparkRewardService;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 星火排行榜服务（周榜 Asia/Shanghai 自然周 / 总榜，同分按达到时间先后排序）。
 */
@Service
public class LeaderboardService {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final StringRedisTemplate stringRedisTemplate;
    private final SysUserMapper sysUserMapper;
    private final GrowthTitleConfigMapper titleConfigMapper;

    public LeaderboardService(StringRedisTemplate stringRedisTemplate,
                              SysUserMapper sysUserMapper,
                              GrowthTitleConfigMapper titleConfigMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.sysUserMapper = sysUserMapper;
        this.titleConfigMapper = titleConfigMapper;
    }

    /**
     * 查询排行榜（仅展示昵称、头像、称号，不展示手机号等敏感信息）。
     */
    public LeaderboardVO getLeaderboard(ActorContext actor, String period, Integer limit) {
        String normalizedPeriod = (period == null || period.isBlank()) ? "week" : period.trim().toLowerCase();
        if (!"week".equals(normalizedPeriod) && !"total".equals(normalizedPeriod)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "period 仅支持 week 或 total");
        }
        int safeLimit = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(1, limit), MAX_LIMIT);

        String zsetKey;
        String reachedAtKey;
        if ("total".equals(normalizedPeriod)) {
            zsetKey = SparkRewardService.LEADERBOARD_TOTAL_KEY;
            reachedAtKey = "leaderboard:reached_at:total";
        } else {
            zsetKey = SparkRewardService.currentWeekKey(LocalDate.now(SHANGHAI_ZONE));
            reachedAtKey = "leaderboard:reached_at:" + zsetKey;
        }

        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .reverseRangeWithScores(zsetKey, 0, -1);
        if (tuples == null || tuples.isEmpty()) {
            return LeaderboardVO.builder()
                    .period(normalizedPeriod)
                    .items(Collections.emptyList())
                    .self(LeaderboardVO.SelfRankVO.builder()
                            .rank(null)
                            .spark(resolveFallbackSelfSpark(actor.getActorId(), normalizedPeriod))
                            .gapToPrevious(null)
                            .build())
                    .build();
        }

        Map<Object, Object> reachedAtMap = stringRedisTemplate.opsForHash().entries(reachedAtKey);

        List<RankedMember> sorted = new ArrayList<>();
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if (tuple.getValue() == null || tuple.getScore() == null) {
                continue;
            }
            Long userId = parseLongSafe(tuple.getValue());
            if (userId == null) {
                continue;
            }
            int spark = (int) Math.round(tuple.getScore());
            long reachedAtMillis = parseReachedAtMillis(reachedAtMap.get(tuple.getValue()));
            sorted.add(new RankedMember(userId, spark, reachedAtMillis));
        }

        // 按星火降序，同分按达到时间升序，再按 userId 升序保证确定性
        sorted.sort(Comparator.comparingInt(RankedMember::spark).reversed()
                .thenComparingLong(RankedMember::reachedAtMillis)
                .thenComparingLong(RankedMember::userId));

        List<RankedMember> topMembers = sorted.subList(0, Math.min(safeLimit, sorted.size()));
        Map<Long, SysUser> userMap = loadUserMap(topMembers);
        Map<Integer, String> titleMap = loadTitleMap();

        List<LeaderboardVO.LeaderboardItemVO> items = new ArrayList<>(topMembers.size());
        for (int i = 0; i < topMembers.size(); i++) {
            RankedMember m = topMembers.get(i);
            SysUser user = userMap.get(m.userId());
            String nickname = user != null && user.getNickname() != null ? user.getNickname() : "红旅学员";
            String avatarUrl = user != null ? user.getAvatarUrl() : "";
            String titleName = (user != null && user.getTitleId() != null)
                    ? titleMap.getOrDefault(user.getTitleId(), "")
                    : "";
            OffsetDateTime reachedAt = m.reachedAtMillis() == Long.MAX_VALUE
                    ? null
                    : OffsetDateTime.ofInstant(Instant.ofEpochMilli(m.reachedAtMillis()), SHANGHAI_ZONE);

            items.add(LeaderboardVO.LeaderboardItemVO.builder()
                    .rank(i + 1)
                    .userId(m.userId())
                    .nickname(nickname)
                    .avatarUrl(avatarUrl)
                    .titleName(titleName)
                    .spark(m.spark())
                    .reachedAt(reachedAt)
                    .build());
        }

        LeaderboardVO.SelfRankVO selfRank = buildSelfRank(actor.getActorId(), normalizedPeriod, sorted);
        return LeaderboardVO.builder()
                .period(normalizedPeriod)
                .items(items)
                .self(selfRank)
                .build();
    }

    private LeaderboardVO.SelfRankVO buildSelfRank(Long userId, String period, List<RankedMember> sorted) {
        for (int i = 0; i < sorted.size(); i++) {
            RankedMember m = sorted.get(i);
            if (Objects.equals(m.userId(), userId)) {
                int gap = (i == 0) ? 0 : Math.max(0, sorted.get(i - 1).spark() - m.spark());
                return LeaderboardVO.SelfRankVO.builder()
                        .rank(i + 1)
                        .spark(m.spark())
                        .gapToPrevious(gap)
                        .build();
            }
        }
        int selfSpark = resolveFallbackSelfSpark(userId, period);
        Integer gap = sorted.isEmpty() ? null : Math.max(0, sorted.get(sorted.size() - 1).spark() - selfSpark);
        return LeaderboardVO.SelfRankVO.builder()
                .rank(null)
                .spark(selfSpark)
                .gapToPrevious(gap)
                .build();
    }

    private int resolveFallbackSelfSpark(Long userId, String period) {
        if ("total".equals(period)) {
            SysUser user = sysUserMapper.selectById(userId);
            return (user != null && user.getTotalSpark() != null) ? user.getTotalSpark() : 0;
        }
        return 0;
    }

    private Map<Long, SysUser> loadUserMap(List<RankedMember> members) {
        if (members.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> userIds = members.stream().map(RankedMember::userId).collect(Collectors.toSet());
        return sysUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getUserId, u -> u, (a, b) -> a));
    }

    private Map<Integer, String> loadTitleMap() {
        return titleConfigMapper.selectList(
                        new LambdaQueryWrapper<GrowthTitleConfig>().eq(GrowthTitleConfig::getStatus, 1)
                ).stream()
                .collect(Collectors.toMap(GrowthTitleConfig::getTitleId, GrowthTitleConfig::getTitleName, (a, b) -> a));
    }

    private Long parseLongSafe(String raw) {
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private long parseReachedAtMillis(Object raw) {
        if (raw == null) {
            return Long.MAX_VALUE;
        }
        try {
            return Long.parseLong(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return Long.MAX_VALUE;
        }
    }

    private record RankedMember(Long userId, int spark, long reachedAtMillis) {
    }
}
