package com.jayyaya.redstoryplatform.module.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.archive.entity.SparkLedger;
import com.jayyaya.redstoryplatform.module.archive.entity.UserRelicCollection;
import com.jayyaya.redstoryplatform.module.archive.entity.UserScriptRecord;
import com.jayyaya.redstoryplatform.module.archive.entity.UserWrongBook;
import com.jayyaya.redstoryplatform.module.archive.mapper.SparkLedgerMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserWrongBookMapper;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.vo.GuestMergeVO;
import com.jayyaya.redstoryplatform.module.auth.vo.GuestSessionVO;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.UserScriptCheckpoint;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.UserScriptCheckpointMapper;
import com.jayyaya.redstoryplatform.security.ActorType;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 游客会话与资产幂等合并服务。
 */
@Service
public class GuestService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Duration GUEST_SESSION_TTL = Duration.ofDays(7);
    private static final Duration ARCHIVED_TTL = Duration.ofDays(30);
    private static final Duration MERGE_LOCK_TTL = Duration.ofSeconds(30);
    private static final String LEADERBOARD_TOTAL_KEY = "leaderboard:total";

    private final GuestTokenResolver guestTokenResolver;
    private final StringRedisTemplate stringRedisTemplate;
    private final TransactionTemplate transactionTemplate;
    private final SysUserMapper sysUserMapper;
    private final UserProfileService userProfileService;
    private final UserScriptCheckpointMapper checkpointMapper;
    private final UserScriptRecordMapper scriptRecordMapper;
    private final UserWrongBookMapper wrongBookMapper;
    private final UserRelicCollectionMapper relicCollectionMapper;
    private final NodeInteractionLogMapper interactionLogMapper;
    private final SparkLedgerMapper sparkLedgerMapper;

    public GuestService(GuestTokenResolver guestTokenResolver,
                        StringRedisTemplate stringRedisTemplate,
                        TransactionTemplate transactionTemplate,
                        SysUserMapper sysUserMapper,
                        UserProfileService userProfileService,
                        UserScriptCheckpointMapper checkpointMapper,
                        UserScriptRecordMapper scriptRecordMapper,
                        UserWrongBookMapper wrongBookMapper,
                        UserRelicCollectionMapper relicCollectionMapper,
                        NodeInteractionLogMapper interactionLogMapper,
                        SparkLedgerMapper sparkLedgerMapper) {
        this.guestTokenResolver = guestTokenResolver;
        this.stringRedisTemplate = stringRedisTemplate;
        this.transactionTemplate = transactionTemplate;
        this.sysUserMapper = sysUserMapper;
        this.userProfileService = userProfileService;
        this.checkpointMapper = checkpointMapper;
        this.scriptRecordMapper = scriptRecordMapper;
        this.wrongBookMapper = wrongBookMapper;
        this.relicCollectionMapper = relicCollectionMapper;
        this.interactionLogMapper = interactionLogMapper;
        this.sparkLedgerMapper = sparkLedgerMapper;
    }

    public GuestSessionVO createOrRefreshSession(String rawGuestToken) {
        String token = guestTokenResolver.validateGuestTokenFormat(rawGuestToken);
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(GuestTokenResolver.GUEST_ARCHIVED_KEY_PREFIX + token))) {
            throw new BusinessException(ErrorCode.GUEST_ALREADY_ARCHIVED);
        }

        String sessionKey = GuestTokenResolver.GUEST_SESSION_KEY_PREFIX + token;
        Long guestId = guestTokenResolver.resolveGuestIdByToken(token);
        if (guestId == null) {
            guestId = IdWorker.getId();
            stringRedisTemplate.opsForValue().set(sessionKey, String.valueOf(guestId), GUEST_SESSION_TTL);
        } else {
            stringRedisTemplate.expire(sessionKey, GUEST_SESSION_TTL);
        }

        String expiresAt = ZonedDateTime.now(SHANGHAI_ZONE).plus(GUEST_SESSION_TTL)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        return new GuestSessionVO(guestId, expiresAt);
    }

    public GuestMergeVO mergeGuestAssets(Long userId, String rawGuestToken) {
        String token = guestTokenResolver.validateGuestTokenFormat(rawGuestToken);
        String archivedKey = GuestTokenResolver.GUEST_ARCHIVED_KEY_PREFIX + token;

        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(archivedKey))) {
            return GuestMergeVO.builder()
                    .merged(true)
                    .alreadyMerged(true)
                    .scriptsMerged(0)
                    .relicsMerged(0)
                    .sparkTransferred(0)
                    .build();
        }

        Long guestId = guestTokenResolver.resolveGuestIdByToken(token);
        if (guestId == null) {
            throw new BusinessException(ErrorCode.GUEST_TOKEN_INVALID);
        }

        String lockKey = "lock:guest:merge:" + guestId;
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, String.valueOf(userId), MERGE_LOCK_TTL);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new BusinessException(ErrorCode.DUPLICATE_REQUEST, "游客资产正在合并中，请勿重复提交");
        }

        try {
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(archivedKey))) {
                return GuestMergeVO.builder()
                        .merged(true)
                        .alreadyMerged(true)
                        .scriptsMerged(0)
                        .relicsMerged(0)
                        .sparkTransferred(0)
                        .build();
            }

            GuestMergeVO result = transactionTemplate.execute(status -> executeMergeInTx(userId, guestId, token));
            if (result == null) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR);
            }

            stringRedisTemplate.opsForValue().set(archivedKey, String.valueOf(userId), ARCHIVED_TTL);
            stringRedisTemplate.delete(GuestTokenResolver.GUEST_SESSION_KEY_PREFIX + token);

            // 更新总榜 ZSet（MERGE 不计入周榜）
            SysUser latestUser = sysUserMapper.selectById(userId);
            if (latestUser != null && result.getSparkTransferred() > 0) {
                stringRedisTemplate.opsForZSet().add(
                        LEADERBOARD_TOTAL_KEY,
                        String.valueOf(userId),
                        latestUser.getTotalSpark()
                );
            }
            return result;
        } finally {
            stringRedisTemplate.delete(lockKey);
        }
    }

    /**
     * 剥离 biz_unique_key 的前两段主体前缀（actor_type:actor_id:source_type:business_key -> source_type:business_key）。
     */
    public static String stripActorPrefix(String bizUniqueKey) {
        if (!StringUtils.hasText(bizUniqueKey)) {
            return "";
        }
        int firstColon = bizUniqueKey.indexOf(':');
        if (firstColon < 0) {
            return bizUniqueKey;
        }
        int secondColon = bizUniqueKey.indexOf(':', firstColon + 1);
        if (secondColon < 0 || secondColon + 1 >= bizUniqueKey.length()) {
            return bizUniqueKey;
        }
        return bizUniqueKey.substring(secondColon + 1);
    }

    private GuestMergeVO executeMergeInTx(Long userId, Long guestId, String guestToken) {
        int userType = ActorType.USER.getCode();
        int guestType = ActorType.GUEST.getCode();

        int scriptsMerged = mergeCheckpointsAndRecords(userId, guestId, userType, guestType);
        mergeWrongBook(userId, guestId, userType, guestType);
        int relicsMerged = mergeRelics(userId, guestId, userType, guestType);
        mergeInteractionLogs(userId, guestId, userType, guestType);
        int sparkTransferred = mergeSparkLedger(userId, guestId, userType, guestType);

        return GuestMergeVO.builder()
                .merged(true)
                .alreadyMerged(false)
                .scriptsMerged(scriptsMerged)
                .relicsMerged(relicsMerged)
                .sparkTransferred(sparkTransferred)
                .build();
    }

    private int mergeCheckpointsAndRecords(Long userId, Long guestId, int userType, int guestType) {
        Set<Long> mergedScriptIds = new HashSet<>();

        // 1. 断点迁移：正式用户无该剧本断点则直接迁移；已有则清理游客断点
        List<UserScriptCheckpoint> guestCheckpoints = checkpointMapper.selectList(
                new LambdaQueryWrapper<UserScriptCheckpoint>()
                        .eq(UserScriptCheckpoint::getActorType, guestType)
                        .eq(UserScriptCheckpoint::getActorId, guestId)
        );
        if (!guestCheckpoints.isEmpty()) {
            Set<Long> userCpScripts = checkpointMapper.selectList(
                            new LambdaQueryWrapper<UserScriptCheckpoint>()
                                    .eq(UserScriptCheckpoint::getActorType, userType)
                                    .eq(UserScriptCheckpoint::getActorId, userId)
                                    .select(UserScriptCheckpoint::getScriptId)
                    ).stream()
                    .map(UserScriptCheckpoint::getScriptId)
                    .collect(Collectors.toSet());

            for (UserScriptCheckpoint cp : guestCheckpoints) {
                if (!userCpScripts.contains(cp.getScriptId())) {
                    cp.setActorType(userType);
                    cp.setActorId(userId);
                    checkpointMapper.updateById(cp);
                    mergedScriptIds.add(cp.getScriptId());
                } else {
                    checkpointMapper.deleteById(cp.getCheckpointId());
                }
            }
        }

        // 2. 最佳成绩迁移：无则直接迁移；双方均有则保留更高成绩与首次通关状态
        List<UserScriptRecord> guestRecords = scriptRecordMapper.selectList(
                new LambdaQueryWrapper<UserScriptRecord>()
                        .eq(UserScriptRecord::getActorType, guestType)
                        .eq(UserScriptRecord::getActorId, guestId)
        );
        if (!guestRecords.isEmpty()) {
            Map<Long, UserScriptRecord> userRecordMap = scriptRecordMapper.selectList(
                            new LambdaQueryWrapper<UserScriptRecord>()
                                    .eq(UserScriptRecord::getActorType, userType)
                                    .eq(UserScriptRecord::getActorId, userId)
                    ).stream()
                    .collect(Collectors.toMap(UserScriptRecord::getScriptId, Function.identity()));

            for (UserScriptRecord gr : guestRecords) {
                UserScriptRecord ur = userRecordMap.get(gr.getScriptId());
                if (ur == null) {
                    gr.setActorType(userType);
                    gr.setActorId(userId);
                    scriptRecordMapper.updateById(gr);
                    mergedScriptIds.add(gr.getScriptId());
                } else {
                    if (gr.getBestScore() != null && (ur.getBestScore() == null || gr.getBestScore() > ur.getBestScore())) {
                        ur.setBestScore(gr.getBestScore());
                        ur.setBestRating(gr.getBestRating());
                    }
                    if (gr.getBestFirstAccuracy() != null && (ur.getBestFirstAccuracy() == null
                            || gr.getBestFirstAccuracy().compareTo(ur.getBestFirstAccuracy()) > 0)) {
                        ur.setBestFirstAccuracy(gr.getBestFirstAccuracy());
                    }
                    if (gr.getBestDurationSeconds() != null && gr.getBestDurationSeconds() > 0
                            && (ur.getBestDurationSeconds() == null || ur.getBestDurationSeconds() <= 0
                            || gr.getBestDurationSeconds() < ur.getBestDurationSeconds())) {
                        ur.setBestDurationSeconds(gr.getBestDurationSeconds());
                    }
                    ur.setClearCount((ur.getClearCount() == null ? 0 : ur.getClearCount())
                            + (gr.getClearCount() == null ? 0 : gr.getClearCount()));
                    if (ur.getFirstClearedAt() == null || (gr.getFirstClearedAt() != null
                            && gr.getFirstClearedAt().isBefore(ur.getFirstClearedAt()))) {
                        ur.setFirstClearedAt(gr.getFirstClearedAt());
                    }
                    if (ur.getLastClearedAt() == null || (gr.getLastClearedAt() != null
                            && gr.getLastClearedAt().isAfter(ur.getLastClearedAt()))) {
                        ur.setLastClearedAt(gr.getLastClearedAt());
                    }
                    scriptRecordMapper.updateById(ur);
                    scriptRecordMapper.deleteById(gr.getRecordId());
                }
            }
        }
        return mergedScriptIds.size();
    }

    private void mergeWrongBook(Long userId, Long guestId, int userType, int guestType) {
        List<UserWrongBook> guestWrongs = wrongBookMapper.selectList(
                new LambdaQueryWrapper<UserWrongBook>()
                        .eq(UserWrongBook::getActorType, guestType)
                        .eq(UserWrongBook::getActorId, guestId)
        );
        if (guestWrongs.isEmpty()) {
            return;
        }
        Map<Long, UserWrongBook> userWrongMap = wrongBookMapper.selectList(
                        new LambdaQueryWrapper<UserWrongBook>()
                                .eq(UserWrongBook::getActorType, userType)
                                .eq(UserWrongBook::getActorId, userId)
                ).stream()
                .collect(Collectors.toMap(UserWrongBook::getNodeId, Function.identity()));

        for (UserWrongBook gw : guestWrongs) {
            UserWrongBook uw = userWrongMap.get(gw.getNodeId());
            if (uw == null) {
                gw.setActorType(userType);
                gw.setActorId(userId);
                wrongBookMapper.updateById(gw);
            } else {
                uw.setWrongCount((uw.getWrongCount() == null ? 0 : uw.getWrongCount())
                        + (gw.getWrongCount() == null ? 0 : gw.getWrongCount()));
                if (gw.getLastWrongAt() != null && (uw.getLastWrongAt() == null || gw.getLastWrongAt().isAfter(uw.getLastWrongAt()))) {
                    uw.setLastWrongAt(gw.getLastWrongAt());
                    uw.setLastWrongAnswer(gw.getLastWrongAnswer());
                }
                wrongBookMapper.updateById(uw);
                wrongBookMapper.deleteById(gw.getWrongId());
            }
        }
    }

    private int mergeRelics(Long userId, Long guestId, int userType, int guestType) {
        List<UserRelicCollection> guestRelics = relicCollectionMapper.selectList(
                new LambdaQueryWrapper<UserRelicCollection>()
                        .eq(UserRelicCollection::getActorType, guestType)
                        .eq(UserRelicCollection::getActorId, guestId)
        );
        if (guestRelics.isEmpty()) {
            return 0;
        }
        Set<Long> userRelicIds = relicCollectionMapper.selectList(
                        new LambdaQueryWrapper<UserRelicCollection>()
                                .eq(UserRelicCollection::getActorType, userType)
                                .eq(UserRelicCollection::getActorId, userId)
                                .select(UserRelicCollection::getRelicId)
                ).stream()
                .map(UserRelicCollection::getRelicId)
                .collect(Collectors.toSet());

        int count = 0;
        for (UserRelicCollection gr : guestRelics) {
            if (!userRelicIds.contains(gr.getRelicId())) {
                gr.setActorType(userType);
                gr.setActorId(userId);
                relicCollectionMapper.updateById(gr);
                count++;
            } else {
                relicCollectionMapper.deleteById(gr.getCollectionId());
            }
        }
        return count;
    }

    private void mergeInteractionLogs(Long userId, Long guestId, int userType, int guestType) {
        interactionLogMapper.update(
                null,
                new LambdaUpdateWrapper<NodeInteractionLog>()
                        .eq(NodeInteractionLog::getActorType, guestType)
                        .eq(NodeInteractionLog::getActorId, guestId)
                        .set(NodeInteractionLog::getActorType, userType)
                        .set(NodeInteractionLog::getActorId, userId)
        );
    }

    private int mergeSparkLedger(Long userId, Long guestId, int userType, int guestType) {
        List<SparkLedger> guestLedgers = sparkLedgerMapper.selectList(
                new LambdaQueryWrapper<SparkLedger>()
                        .eq(SparkLedger::getActorType, guestType)
                        .eq(SparkLedger::getActorId, guestId)
                        .gt(SparkLedger::getDeltaSpark, 0)
        );
        if (guestLedgers.isEmpty()) {
            return 0;
        }

        Set<String> existingSuffixes = sparkLedgerMapper.selectList(
                        new LambdaQueryWrapper<SparkLedger>()
                                .eq(SparkLedger::getActorType, userType)
                                .eq(SparkLedger::getActorId, userId)
                                .select(SparkLedger::getBizUniqueKey)
                ).stream()
                .map(l -> stripActorPrefix(l.getBizUniqueKey()))
                .collect(Collectors.toCollection(HashSet::new));

        int transfer = 0;
        for (SparkLedger gl : guestLedgers) {
            String suffix = stripActorPrefix(gl.getBizUniqueKey());
            if (!existingSuffixes.contains(suffix)) {
                transfer += gl.getDeltaSpark();
                existingSuffixes.add(suffix);
            }
        }

        if (transfer > 0) {
            SysUser user = sysUserMapper.selectById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            int newTotal = (user.getTotalSpark() == null ? 0 : user.getTotalSpark()) + transfer;
            user.setTotalSpark(newTotal);
            sysUserMapper.updateById(user);
            userProfileService.recalculateTitle(user);

            SparkLedger mergeLedger = new SparkLedger();
            mergeLedger.setActorType(userType);
            mergeLedger.setActorId(userId);
            mergeLedger.setSourceType("MERGE");
            mergeLedger.setBizUniqueKey(userType + ":" + userId + ":MERGE:" + guestId);
            mergeLedger.setDeltaSpark(transfer);
            mergeLedger.setBalanceAfter(newTotal);
            mergeLedger.setRecordDate(LocalDate.now(SHANGHAI_ZONE));
            sparkLedgerMapper.insert(mergeLedger);
        }
        return transfer;
    }
}
