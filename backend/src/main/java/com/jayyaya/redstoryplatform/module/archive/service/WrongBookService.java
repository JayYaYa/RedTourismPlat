package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.archive.entity.UserWrongBook;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserWrongBookMapper;
import com.jayyaya.redstoryplatform.module.archive.vo.ReplayResultVO;
import com.jayyaya.redstoryplatform.module.archive.vo.WrongBookDetailVO;
import com.jayyaya.redstoryplatform.module.archive.vo.WrongBookItemVO;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeFactory;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeStrategy;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.module.story.service.PlayEngineService;
import com.jayyaya.redstoryplatform.module.story.vo.NodeVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 错题本与情景重演服务（固定 scene_type=2 严格隔离，不改断点/士气/星火/统计）。
 */
@Service
public class WrongBookService {

    public static final int REPLAY_SCENE_TYPE = 2;
    private static final int MAX_PAGE_SIZE = 100;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final UserWrongBookMapper wrongBookMapper;
    private final StoryScriptMapper storyScriptMapper;
    private final HistoryChapterMapper historyChapterMapper;
    private final ScriptNodeMapper scriptNodeMapper;
    private final NodeAnswerConfigMapper answerConfigMapper;
    private final NodeInteractionLogMapper interactionLogMapper;
    private final AnswerJudgeFactory answerJudgeFactory;
    private final PlayEngineService playEngineService;
    private final ObjectMapper objectMapper;

    public WrongBookService(UserWrongBookMapper wrongBookMapper,
                            StoryScriptMapper storyScriptMapper,
                            HistoryChapterMapper historyChapterMapper,
                            ScriptNodeMapper scriptNodeMapper,
                            NodeAnswerConfigMapper answerConfigMapper,
                            NodeInteractionLogMapper interactionLogMapper,
                            AnswerJudgeFactory answerJudgeFactory,
                            PlayEngineService playEngineService,
                            ObjectMapper objectMapper) {
        this.wrongBookMapper = wrongBookMapper;
        this.storyScriptMapper = storyScriptMapper;
        this.historyChapterMapper = historyChapterMapper;
        this.scriptNodeMapper = scriptNodeMapper;
        this.answerConfigMapper = answerConfigMapper;
        this.interactionLogMapper = interactionLogMapper;
        this.answerJudgeFactory = answerJudgeFactory;
        this.playEngineService = playEngineService;
        this.objectMapper = objectMapper;
    }

    /**
     * 分页查询当前用户的错题本。
     */
    public PageResult<WrongBookItemVO> listWrongBook(ActorContext actor, Boolean mastered, long page, long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        LambdaQueryWrapper<UserWrongBook> wrapper = new LambdaQueryWrapper<UserWrongBook>()
                .eq(UserWrongBook::getActorType, actor.getActorType().getCode())
                .eq(UserWrongBook::getActorId, actor.getActorId())
                .orderByDesc(UserWrongBook::getLastWrongAt)
                .orderByDesc(UserWrongBook::getWrongId);
        if (mastered != null) {
            wrapper.eq(UserWrongBook::getIsMastered, mastered ? 1 : 0);
        }

        Page<UserWrongBook> pageResult = wrongBookMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<UserWrongBook> records = pageResult.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), pageResult.getTotal(), safePage, safeSize);
        }

        Map<Long, StoryScript> scriptMap = loadScriptMap(records);
        Map<Long, String> chapterNameMap = loadChapterNameMap(scriptMap);

        List<WrongBookItemVO> items = records.stream()
                .map(w -> toItemVO(w, scriptMap, chapterNameMap))
                .toList();
        return new PageResult<>(items, pageResult.getTotal(), safePage, safeSize);
    }

    /**
     * 查询错题详情与重演上下文（仅本人记录；选项走白名单，严禁返回 targetNodeId 与标准答案）。
     */
    public WrongBookDetailVO getWrongDetail(ActorContext actor, Long wrongId) {
        UserWrongBook wrong = requireOwnedWrongRecord(actor, wrongId);
        StoryScript script = storyScriptMapper.selectById(wrong.getScriptId());
        String scriptTitle = script == null ? "" : script.getTitle();
        String chapterName = "";
        if (script != null && script.getChapterId() != null) {
            HistoryChapter chapter = historyChapterMapper.selectById(script.getChapterId());
            if (chapter != null) {
                chapterName = chapter.getChapterName();
            }
        }

        ScriptNode node = scriptNodeMapper.selectById(wrong.getNodeId());
        NodeVO replayContext = null;
        if (node != null) {
            replayContext = playEngineService.buildSafeNodeVO(actor, node, null);
            replayContext.setScriptVersion(wrong.getScriptVersion());
        }

        return WrongBookDetailVO.builder()
                .wrongId(wrong.getWrongId())
                .scriptId(wrong.getScriptId())
                .scriptTitle(scriptTitle)
                .nodeId(wrong.getNodeId())
                .questionSummary(wrong.getQuestionSnapshot())
                .chapterName(chapterName)
                .wrongCount(wrong.getWrongCount())
                .lastWrongAt(wrong.getLastWrongAt())
                .isMastered(Integer.valueOf(1).equals(wrong.getIsMastered()))
                .lastWrongAnswer(wrong.getLastWrongAnswer())
                .analysisSnapshot(wrong.getAnalysisSnapshot())
                .replayContext(replayContext)
                .build();
    }

    /**
     * 错题情景重演判分：固定 scene_type=2，仅写 D8 流水与更新错题本，绝不修改断点/士气/星火/统计。
     */
    @Transactional(rollbackFor = Exception.class)
    public ReplayResultVO replay(ActorContext actor, Long wrongId, AnswerRequest req, String requestId) {
        UserWrongBook wrong = requireOwnedWrongRecord(actor, wrongId);
        ScriptNode node = scriptNodeMapper.selectById(wrong.getNodeId());
        if (node == null) {
            throw new BusinessException(ErrorCode.WRONG_RECORD_NOT_FOUND);
        }

        NodeAnswerConfig answerConfig = answerConfigMapper.selectOne(
                new LambdaQueryWrapper<NodeAnswerConfig>().eq(NodeAnswerConfig::getNodeId, node.getNodeId())
        );
        if (answerConfig == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "节点判分配置缺失");
        }

        AnswerJudgeStrategy strategy = answerJudgeFactory.getStrategy(node.getQuestionType());
        boolean correct = strategy.judge(req.getAnswer(), answerConfig);

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        String submittedAnswerJson = serializeAnswer(req);

        // 固定 scene_type = 2，严禁修改断点、士气、星火与通关成绩
        NodeInteractionLog replayLog = new NodeInteractionLog();
        replayLog.setActorType(actor.getActorType().getCode());
        replayLog.setActorId(actor.getActorId());
        replayLog.setScriptId(wrong.getScriptId());
        replayLog.setScriptVersion(wrong.getScriptVersion());
        replayLog.setNodeId(wrong.getNodeId());
        replayLog.setNodeType(node.getNodeType());
        replayLog.setSceneType(REPLAY_SCENE_TYPE);
        replayLog.setSubmittedAnswer(submittedAnswerJson);
        replayLog.setIsCorrect(correct ? 1 : 0);
        replayLog.setIsFirstAttempt(0);
        replayLog.setIsPlayedComplete(1);
        replayLog.setCostSeconds(0);
        replayLog.setRequestId(requestId);
        replayLog.setCreatedAt(now);
        interactionLogMapper.insert(replayLog);

        if (correct) {
            wrong.setIsMastered(1);
        } else {
            wrong.setIsMastered(0);
            int currentCount = wrong.getWrongCount() == null ? 0 : wrong.getWrongCount();
            wrong.setWrongCount(currentCount + 1);
            wrong.setLastWrongAnswer(submittedAnswerJson);
            wrong.setLastWrongAt(now);
        }
        wrong.setUpdatedAt(now);
        wrongBookMapper.updateById(wrong);

        String historicalAnalysis = answerConfig.getHistoricalAnalysis() != null
                ? answerConfig.getHistoricalAnalysis()
                : wrong.getAnalysisSnapshot();

        return ReplayResultVO.builder()
                .correct(correct)
                .analysis(new ReplayResultVO.AnalysisVO(historicalAnalysis))
                .isMastered(Integer.valueOf(1).equals(wrong.getIsMastered()))
                .wrongCount(wrong.getWrongCount())
                .build();
    }

    /**
     * 切换错题已掌握状态：mastered=true 要求最近一次重演正确，否则返回 30003；mastered=false 允许撤销。
     */
    @Transactional(rollbackFor = Exception.class)
    public WrongBookItemVO updateMastered(ActorContext actor, Long wrongId, boolean mastered) {
        UserWrongBook wrong = requireOwnedWrongRecord(actor, wrongId);
        if (mastered) {
            NodeInteractionLog latestReplay = interactionLogMapper.selectOne(
                    new LambdaQueryWrapper<NodeInteractionLog>()
                            .eq(NodeInteractionLog::getActorType, actor.getActorType().getCode())
                            .eq(NodeInteractionLog::getActorId, actor.getActorId())
                            .eq(NodeInteractionLog::getScriptId, wrong.getScriptId())
                            .eq(NodeInteractionLog::getScriptVersion, wrong.getScriptVersion())
                            .eq(NodeInteractionLog::getNodeId, wrong.getNodeId())
                            .eq(NodeInteractionLog::getSceneType, REPLAY_SCENE_TYPE)
                            .orderByDesc(NodeInteractionLog::getCreatedAt)
                            .orderByDesc(NodeInteractionLog::getInteractionId)
                            .last("LIMIT 1")
            );
            if (latestReplay == null || !Integer.valueOf(1).equals(latestReplay.getIsCorrect())) {
                throw new BusinessException(ErrorCode.REPLAY_NOT_PASSED);
            }
        }

        wrong.setIsMastered(mastered ? 1 : 0);
        wrong.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        wrongBookMapper.updateById(wrong);

        Map<Long, StoryScript> scriptMap = loadScriptMap(List.of(wrong));
        Map<Long, String> chapterNameMap = loadChapterNameMap(scriptMap);
        return toItemVO(wrong, scriptMap, chapterNameMap);
    }

    private UserWrongBook requireOwnedWrongRecord(ActorContext actor, Long wrongId) {
        UserWrongBook wrong = wrongBookMapper.selectOne(
                new LambdaQueryWrapper<UserWrongBook>()
                        .eq(UserWrongBook::getWrongId, wrongId)
                        .eq(UserWrongBook::getActorType, actor.getActorType().getCode())
                        .eq(UserWrongBook::getActorId, actor.getActorId())
        );
        if (wrong == null) {
            throw new BusinessException(ErrorCode.WRONG_RECORD_NOT_FOUND);
        }
        return wrong;
    }

    private Map<Long, StoryScript> loadScriptMap(List<UserWrongBook> records) {
        Set<Long> scriptIds = records.stream()
                .map(UserWrongBook::getScriptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (scriptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return storyScriptMapper.selectBatchIds(scriptIds).stream()
                .collect(Collectors.toMap(StoryScript::getScriptId, s -> s, (a, b) -> a));
    }

    private Map<Long, String> loadChapterNameMap(Map<Long, StoryScript> scriptMap) {
        Set<Long> chapterIds = scriptMap.values().stream()
                .map(StoryScript::getChapterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (chapterIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return historyChapterMapper.selectBatchIds(chapterIds).stream()
                .collect(Collectors.toMap(HistoryChapter::getChapterId, HistoryChapter::getChapterName, (a, b) -> a));
    }

    private WrongBookItemVO toItemVO(UserWrongBook wrong,
                                     Map<Long, StoryScript> scriptMap,
                                     Map<Long, String> chapterNameMap) {
        StoryScript script = scriptMap.get(wrong.getScriptId());
        String scriptTitle = script == null ? "" : script.getTitle();
        String chapterName = (script != null && script.getChapterId() != null)
                ? chapterNameMap.getOrDefault(script.getChapterId(), "")
                : "";
        return WrongBookItemVO.builder()
                .wrongId(wrong.getWrongId())
                .scriptId(wrong.getScriptId())
                .scriptTitle(scriptTitle)
                .nodeId(wrong.getNodeId())
                .questionSummary(wrong.getQuestionSnapshot())
                .chapterName(chapterName)
                .wrongCount(wrong.getWrongCount())
                .lastWrongAt(wrong.getLastWrongAt())
                .isMastered(Integer.valueOf(1).equals(wrong.getIsMastered()))
                .build();
    }

    private String serializeAnswer(AnswerRequest req) {
        try {
            return objectMapper.writeValueAsString(req);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
