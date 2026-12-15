package com.jayyaya.redstoryplatform.module.story.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.module.archive.entity.SparkLedger;
import com.jayyaya.redstoryplatform.module.archive.mapper.SparkLedgerMapper;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.service.UserProfileService;
import com.jayyaya.redstoryplatform.module.story.vo.AnswerResultVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.List;

/**
 * 星火奖励与日上限、排行榜更新服务。
 */
@Service
public class SparkRewardService {

    public static final int DEFAULT_DAILY_SPARK_CAP = 200;
    public static final int DEFAULT_FIRST_ANSWER_SPARK = 10;
    public static final String SPARK_CONFIG_KEY = "sys:config:spark";
    public static final String LEADERBOARD_TOTAL_KEY = "leaderboard:total";
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final SparkLedgerMapper sparkLedgerMapper;
    private final SysUserMapper sysUserMapper;
    private final UserProfileService userProfileService;
    private final StringRedisTemplate stringRedisTemplate;

    public SparkRewardService(SparkLedgerMapper sparkLedgerMapper,
                              SysUserMapper sysUserMapper,
                              UserProfileService userProfileService,
                              StringRedisTemplate stringRedisTemplate) {
        this.sparkLedgerMapper = sparkLedgerMapper;
        this.sysUserMapper = sysUserMapper;
        this.userProfileService = userProfileService;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 发放星火（带 biz_unique_key 幂等去重与每日 200 上限控制）。
     */
    @Transactional(rollbackFor = Exception.class)
    public AnswerResultVO.StarChangeVO awardSpark(ActorContext actor,
                                                  String sourceType,
                                                  String businessKey,
                                                  int amount,
                                                  Long scriptId,
                                                  Long nodeId) {
        int actorType = actor.getActorType().getCode();
        Long actorId = actor.getActorId();
        String bizUniqueKey = actorType + ":" + actorId + ":" + sourceType + ":" + businessKey;
        LocalDate today = LocalDate.now(SHANGHAI_ZONE);

        int dailyCap = getDailySparkCap();
        // 已发放过同业务键，不再重复发放
        Long existed = sparkLedgerMapper.selectCount(
                new LambdaQueryWrapper<SparkLedger>().eq(SparkLedger::getBizUniqueKey, bizUniqueKey)
        );
        int todayTotal = getTodaySparkTotal(actorType, actorId, today);
        if (existed != null && existed > 0) {
            return new AnswerResultVO.StarChangeVO(0, todayTotal, dailyCap, todayTotal >= dailyCap);
        }

        int remaining = Math.max(0, dailyCap - todayTotal);
        int actualDelta = Math.min(amount, remaining);
        int newTodayTotal = todayTotal + actualDelta;
        boolean capReached = newTodayTotal >= dailyCap;

        int balanceAfter;
        if (actor.getActorType() == ActorType.USER) {
            SysUser user = sysUserMapper.selectById(actorId);
            int currentBalance = (user != null && user.getTotalSpark() != null) ? user.getTotalSpark() : 0;
            balanceAfter = currentBalance + actualDelta;
            if (user != null && actualDelta > 0) {
                user.setTotalSpark(balanceAfter);
                sysUserMapper.updateById(user);
                userProfileService.recalculateTitle(user);
            }
        } else {
            balanceAfter = getGuestSparkBalance(actorType, actorId) + actualDelta;
        }

        SparkLedger ledger = new SparkLedger();
        ledger.setActorType(actorType);
        ledger.setActorId(actorId);
        ledger.setSourceType(sourceType);
        ledger.setBizUniqueKey(bizUniqueKey);
        ledger.setScriptId(scriptId);
        ledger.setNodeId(nodeId);
        ledger.setDeltaSpark(actualDelta);
        ledger.setBalanceAfter(balanceAfter);
        ledger.setRecordDate(today);
        sparkLedgerMapper.insert(ledger);

        // 仅注册用户且实际增加星火时更新总榜与自然周榜
        if (actor.getActorType() == ActorType.USER && actualDelta > 0) {
            updateLeaderboards(actorId, balanceAfter, actualDelta, today);
        }

        return new AnswerResultVO.StarChangeVO(actualDelta, newTodayTotal, dailyCap, capReached);
    }

    /**
     * 读取每日星火上限（优先 Redis 动态配置，兜底默认值 200）。
     */
    public int getDailySparkCap() {
        return readIntConfig("dailySparkCap", DEFAULT_DAILY_SPARK_CAP);
    }

    /**
     * 读取节点首答奖励星火（优先 Redis 动态配置，兜底默认值 10）。
     */
    public int getFirstAnswerSpark() {
        return readIntConfig("firstAnswerSpark", DEFAULT_FIRST_ANSWER_SPARK);
    }

    /**
     * 更新星火配置至 Redis（不修改数据库表结构）。
     */
    public void updateSparkConfig(int dailySparkCap, int firstAnswerSpark) {
        stringRedisTemplate.opsForHash().put(SPARK_CONFIG_KEY, "dailySparkCap", String.valueOf(dailySparkCap));
        stringRedisTemplate.opsForHash().put(SPARK_CONFIG_KEY, "firstAnswerSpark", String.valueOf(firstAnswerSpark));
    }

    private int readIntConfig(String field, int defaultVal) {
        try {
            Object val = stringRedisTemplate.opsForHash().get(SPARK_CONFIG_KEY, field);
            if (val != null) {
                int parsed = Integer.parseInt(val.toString());
                if (parsed > 0) {
                    return parsed;
                }
            }
        } catch (Exception ignored) {
            // Redis 异常或格式非法时回退默认值
        }
        return defaultVal;
    }

    public int getTodaySparkTotal(int actorType, Long actorId, LocalDate today) {
        List<SparkLedger> todayLedgers = sparkLedgerMapper.selectList(
                new LambdaQueryWrapper<SparkLedger>()
                        .eq(SparkLedger::getActorType, actorType)
                        .eq(SparkLedger::getActorId, actorId)
                        .eq(SparkLedger::getRecordDate, today)
                        .ne(SparkLedger::getSourceType, "MERGE")
                        .select(SparkLedger::getDeltaSpark)
        );
        return todayLedgers.stream()
                .mapToInt(l -> l.getDeltaSpark() == null ? 0 : l.getDeltaSpark())
                .sum();
    }

    public static String currentWeekKey(LocalDate date) {
        WeekFields wf = WeekFields.ISO;
        int weekYear = date.get(wf.weekBasedYear());
        int weekNum = date.get(wf.weekOfWeekBasedYear());
        return String.format("leaderboard:week:%d-W%02d", weekYear, weekNum);
    }

    private int getGuestSparkBalance(int actorType, Long actorId) {
        List<SparkLedger> all = sparkLedgerMapper.selectList(
                new LambdaQueryWrapper<SparkLedger>()
                        .eq(SparkLedger::getActorType, actorType)
                        .eq(SparkLedger::getActorId, actorId)
                        .select(SparkLedger::getDeltaSpark)
        );
        return all.stream()
                .mapToInt(l -> l.getDeltaSpark() == null ? 0 : l.getDeltaSpark())
                .sum();
    }

    private void updateLeaderboards(Long userId, int totalBalance, int delta, LocalDate today) {
        String member = String.valueOf(userId);
        long nowMillis = System.currentTimeMillis();

        stringRedisTemplate.opsForZSet().add(LEADERBOARD_TOTAL_KEY, member, totalBalance);
        stringRedisTemplate.opsForHash().put("leaderboard:reached_at:total", member, String.valueOf(nowMillis));

        String weekKey = currentWeekKey(today);
        stringRedisTemplate.opsForZSet().incrementScore(weekKey, member, delta);
        stringRedisTemplate.opsForHash().put("leaderboard:reached_at:" + weekKey, member, String.valueOf(nowMillis));
    }
}
