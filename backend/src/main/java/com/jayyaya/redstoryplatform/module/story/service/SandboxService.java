package com.jayyaya.redstoryplatform.module.story.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.entity.UserScriptRecord;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.entity.UserScriptCheckpoint;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.UserScriptCheckpointMapper;
import com.jayyaya.redstoryplatform.module.story.vo.BriefingVO;
import com.jayyaya.redstoryplatform.module.story.vo.SandboxVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 时空沙盘大厅与角色身份卡服务。
 */
@Service
public class SandboxService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final HistoryChapterMapper chapterMapper;
    private final StoryScriptMapper scriptMapper;
    private final UserScriptRecordMapper recordMapper;
    private final UserScriptCheckpointMapper checkpointMapper;
    private final CulturalRelicMapper relicMapper;

    public SandboxService(HistoryChapterMapper chapterMapper,
                          StoryScriptMapper scriptMapper,
                          UserScriptRecordMapper recordMapper,
                          UserScriptCheckpointMapper checkpointMapper,
                          CulturalRelicMapper relicMapper) {
        this.chapterMapper = chapterMapper;
        this.scriptMapper = scriptMapper;
        this.recordMapper = recordMapper;
        this.checkpointMapper = checkpointMapper;
        this.relicMapper = relicMapper;
    }

    public SandboxVO getSandbox(ActorContext actor) {
        List<HistoryChapter> chapters = chapterMapper.selectList(
                new LambdaQueryWrapper<HistoryChapter>()
                        .eq(HistoryChapter::getStatus, 1)
                        .orderByAsc(HistoryChapter::getSortOrder)
        );
        List<StoryScript> allScripts = scriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getIsCurrent, 1)
                        .eq(StoryScript::getStatus, 1)
                        .orderByAsc(StoryScript::getSortOrder)
        );
        Map<Long, List<StoryScript>> scriptsByChapter = allScripts.stream()
                .collect(Collectors.groupingBy(StoryScript::getChapterId));

        int actorType = actor.getActorType().getCode();
        Long actorId = actor.getActorId();

        Map<Long, UserScriptRecord> recordMap = recordMapper.selectList(
                        new LambdaQueryWrapper<UserScriptRecord>()
                                .eq(UserScriptRecord::getActorType, actorType)
                                .eq(UserScriptRecord::getActorId, actorId)
                ).stream()
                .collect(Collectors.toMap(UserScriptRecord::getScriptId, Function.identity(), (a, b) -> a));

        LocalDateTime expireThreshold = LocalDateTime.now(SHANGHAI_ZONE).minusDays(7);
        Map<Long, UserScriptCheckpoint> cpMap = checkpointMapper.selectList(
                        new LambdaQueryWrapper<UserScriptCheckpoint>()
                                .eq(UserScriptCheckpoint::getActorType, actorType)
                                .eq(UserScriptCheckpoint::getActorId, actorId)
                                .gt(UserScriptCheckpoint::getUpdatedAt, expireThreshold)
                ).stream()
                .collect(Collectors.toMap(UserScriptCheckpoint::getScriptId, Function.identity(), (a, b) -> a));

        List<SandboxVO.ChapterItemVO> chapterVOs = new ArrayList<>(chapters.size());
        for (HistoryChapter chapter : chapters) {
            List<StoryScript> chapterScripts = scriptsByChapter.getOrDefault(chapter.getChapterId(), Collections.emptyList());
            List<SandboxVO.ScriptItemVO> scriptVOs = new ArrayList<>(chapterScripts.size());

            boolean previousCleared = true;
            for (StoryScript script : chapterScripts) {
                UserScriptRecord record = recordMap.get(script.getScriptId());
                UserScriptCheckpoint cp = cpMap.get(script.getScriptId());
                boolean isCleared = record != null && record.getClearCount() != null && record.getClearCount() > 0;
                boolean isFreeTrial = Integer.valueOf(1).equals(script.getIsFreeTrial());

                String unlockState;
                String lockReason = null;
                if (actor.isGuest()) {
                    if (isFreeTrial) {
                        unlockState = "UNLOCKED";
                    } else {
                        unlockState = "LOCKED_LOGIN_REQUIRED";
                        lockReason = "登录后解锁完整历史剧本";
                    }
                } else {
                    if (isFreeTrial || previousCleared) {
                        unlockState = "UNLOCKED";
                    } else {
                        unlockState = "LOCKED_PREVIOUS_SCRIPT";
                        lockReason = "请先通关上一节剧本";
                    }
                }

                String progress = isCleared ? "CLEARED" : (cp != null ? "IN_PROGRESS" : "NOT_STARTED");
                scriptVOs.add(SandboxVO.ScriptItemVO.builder()
                        .scriptId(script.getScriptId())
                        .title(script.getTitle())
                        .version(script.getVersion())
                        .isFreeTrial(isFreeTrial)
                        .unlockState(unlockState)
                        .lockReason(lockReason)
                        .progress(progress)
                        .bestScore(record == null || record.getBestScore() == null ? 0 : record.getBestScore())
                        .bestRating(record == null ? null : record.getBestRating())
                        .estimatedMinutes(script.getEstimatedMinutes())
                        .build());

                previousCleared = isCleared;
            }

            chapterVOs.add(SandboxVO.ChapterItemVO.builder()
                    .chapterId(chapter.getChapterId())
                    .chapterName(chapter.getChapterName())
                    .description(chapter.getDescription())
                    .sortOrder(chapter.getSortOrder())
                    .scripts(scriptVOs)
                    .build());
        }
        return new SandboxVO(chapterVOs);
    }

    public BriefingVO getBriefing(ActorContext actor, Long scriptId) {
        StoryScript script = scriptMapper.selectById(scriptId);
        if (script == null || !Integer.valueOf(1).equals(script.getStatus())) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_AVAILABLE);
        }
        checkScriptUnlocked(actor, script);

        BriefingVO.RewardRelicVO rewardRelic = null;
        if (script.getRewardRelicId() != null) {
            CulturalRelic relic = relicMapper.selectById(script.getRewardRelicId());
            if (relic != null) {
                rewardRelic = new BriefingVO.RewardRelicVO(relic.getRelicId(), relic.getRelicName());
            }
        }

        int actorType = actor.getActorType().getCode();
        Long actorId = actor.getActorId();
        UserScriptRecord record = recordMapper.selectOne(
                new LambdaQueryWrapper<UserScriptRecord>()
                        .eq(UserScriptRecord::getActorType, actorType)
                        .eq(UserScriptRecord::getActorId, actorId)
                        .eq(UserScriptRecord::getScriptId, scriptId)
        );
        String progress;
        if (record != null && record.getClearCount() != null && record.getClearCount() > 0) {
            progress = "CLEARED";
        } else {
            Long cpCount = checkpointMapper.selectCount(
                    new LambdaQueryWrapper<UserScriptCheckpoint>()
                            .eq(UserScriptCheckpoint::getActorType, actorType)
                            .eq(UserScriptCheckpoint::getActorId, actorId)
                            .eq(UserScriptCheckpoint::getScriptId, scriptId)
                            .gt(UserScriptCheckpoint::getUpdatedAt, LocalDateTime.now(SHANGHAI_ZONE).minusDays(7))
            );
            progress = (cpCount != null && cpCount > 0) ? "IN_PROGRESS" : "NOT_STARTED";
        }

        return BriefingVO.builder()
                .scriptId(script.getScriptId())
                .title(script.getTitle())
                .eraBackground(script.getEraBackground())
                .roleBriefing(script.getRoleBriefing())
                .taskGoal(script.getTaskGoal())
                .estimatedMinutes(script.getEstimatedMinutes())
                .initMorale(script.getInitMorale())
                .isFreeTrial(Integer.valueOf(1).equals(script.getIsFreeTrial()))
                .version(script.getVersion())
                .rewardRelic(rewardRelic)
                .progress(progress)
                .build();
    }

    public void checkScriptUnlocked(ActorContext actor, StoryScript script) {
        if (Integer.valueOf(1).equals(script.getIsFreeTrial())) {
            return;
        }
        if (actor.isGuest()) {
            throw new BusinessException(ErrorCode.SCRIPT_LOCKED, "游客仅可体验试玩剧本，请登录后继续");
        }
        List<StoryScript> chapterScripts = scriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getChapterId, script.getChapterId())
                        .eq(StoryScript::getIsCurrent, 1)
                        .eq(StoryScript::getStatus, 1)
                        .orderByAsc(StoryScript::getSortOrder)
        );
        StoryScript prev = null;
        for (StoryScript s : chapterScripts) {
            if (s.getScriptId().equals(script.getScriptId())) {
                break;
            }
            prev = s;
        }
        if (prev == null) {
            return;
        }
        UserScriptRecord prevRecord = recordMapper.selectOne(
                new LambdaQueryWrapper<UserScriptRecord>()
                        .eq(UserScriptRecord::getActorType, actor.getActorType().getCode())
                        .eq(UserScriptRecord::getActorId, actor.getActorId())
                        .eq(UserScriptRecord::getScriptId, prev.getScriptId())
        );
        if (prevRecord == null || prevRecord.getClearCount() == null || prevRecord.getClearCount() <= 0) {
            throw new BusinessException(ErrorCode.SCRIPT_LOCKED, "请先通关前置剧本「" + prev.getTitle() + "」");
        }
    }
}
