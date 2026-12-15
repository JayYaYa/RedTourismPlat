package com.jayyaya.redstoryplatform.module.story.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.entity.UserRelicCollection;
import com.jayyaya.redstoryplatform.module.archive.entity.UserScriptRecord;
import com.jayyaya.redstoryplatform.module.archive.entity.UserWrongBook;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserWrongBookMapper;
import com.jayyaya.redstoryplatform.module.story.dto.AdvanceRequest;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.MediaAsset;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.NodeMediaRel;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.entity.UserScriptCheckpoint;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeFactory;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeStrategy;
import com.jayyaya.redstoryplatform.module.story.judge.ClueConfigParser;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.UserScriptCheckpointMapper;
import com.jayyaya.redstoryplatform.module.story.vo.AnswerResultVO;
import com.jayyaya.redstoryplatform.module.story.vo.CheckpointVO;
import com.jayyaya.redstoryplatform.module.story.vo.NodeVO;
import com.jayyaya.redstoryplatform.module.story.vo.NoticeVO;
import com.jayyaya.redstoryplatform.module.story.vo.PlayStateVO;
import com.jayyaya.redstoryplatform.module.story.vo.SettlementVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 沉浸式互动叙事状态机与判分引擎（scene_type = 1）。
 */
@Service
public class PlayEngineService {

    private static final int NORMAL_SCENE_TYPE = 1;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Duration CHECKPOINT_CACHE_TTL = Duration.ofDays(7);

    private final StoryScriptMapper scriptMapper;
    private final ScriptNodeMapper nodeMapper;
    private final NodeOptionMapper optionMapper;
    private final NodeAnswerConfigMapper answerConfigMapper;
    private final NodeMediaRelMapper mediaRelMapper;
    private final MediaAssetMapper mediaAssetMapper;
    private final UserScriptCheckpointMapper checkpointMapper;
    private final NodeInteractionLogMapper interactionLogMapper;
    private final UserWrongBookMapper wrongBookMapper;
    private final UserScriptRecordMapper scriptRecordMapper;
    private final UserRelicCollectionMapper relicCollectionMapper;
    private final CulturalRelicMapper relicMapper;
    private final SandboxService sandboxService;
    private final SparkRewardService sparkRewardService;
    private final AnswerJudgeFactory judgeFactory;
    private final ClueConfigParser clueConfigParser;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public PlayEngineService(StoryScriptMapper scriptMapper,
                             ScriptNodeMapper nodeMapper,
                             NodeOptionMapper optionMapper,
                             NodeAnswerConfigMapper answerConfigMapper,
                             NodeMediaRelMapper mediaRelMapper,
                             MediaAssetMapper mediaAssetMapper,
                             UserScriptCheckpointMapper checkpointMapper,
                             NodeInteractionLogMapper interactionLogMapper,
                             UserWrongBookMapper wrongBookMapper,
                             UserScriptRecordMapper scriptRecordMapper,
                             UserRelicCollectionMapper relicCollectionMapper,
                             CulturalRelicMapper relicMapper,
                             SandboxService sandboxService,
                             SparkRewardService sparkRewardService,
                             AnswerJudgeFactory judgeFactory,
                             ClueConfigParser clueConfigParser,
                             StringRedisTemplate stringRedisTemplate,
                             ObjectMapper objectMapper) {
        this.scriptMapper = scriptMapper;
        this.nodeMapper = nodeMapper;
        this.optionMapper = optionMapper;
        this.answerConfigMapper = answerConfigMapper;
        this.mediaRelMapper = mediaRelMapper;
        this.mediaAssetMapper = mediaAssetMapper;
        this.checkpointMapper = checkpointMapper;
        this.interactionLogMapper = interactionLogMapper;
        this.wrongBookMapper = wrongBookMapper;
        this.scriptRecordMapper = scriptRecordMapper;
        this.relicCollectionMapper = relicCollectionMapper;
        this.relicMapper = relicMapper;
        this.sandboxService = sandboxService;
        this.sparkRewardService = sparkRewardService;
        this.judgeFactory = judgeFactory;
        this.clueConfigParser = clueConfigParser;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public PlayStateVO startOrResume(ActorContext actor, Long scriptId) {
        StoryScript script = scriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_AVAILABLE);
        }

        UserScriptCheckpoint existing = findCheckpoint(actor, scriptId);
        boolean isExpired = existing != null && existing.getUpdatedAt() != null
                && existing.getUpdatedAt().isBefore(LocalDateTime.now(SHANGHAI_ZONE).minusDays(7));

        if (existing != null && !isExpired) {
            if (existing.getScriptVersion().equals(script.getVersion())) {
                ScriptNode currentNode = nodeMapper.selectById(existing.getCurrentNodeId());
                if (currentNode != null) {
                    syncCheckpointCache(actor, existing);
                    return PlayStateVO.builder()
                            .checkpoint(toCheckpointVO(existing))
                            .node(buildSafeNodeVO(actor, currentNode, existing))
                            .notice(null)
                            .build();
                }
            }
            // 版本不一致：清除旧断点，从新版本起点重开
            checkpointMapper.deleteById(existing.getCheckpointId());
            deleteCheckpointCache(actor, scriptId);
            if (!Integer.valueOf(1).equals(script.getStatus())) {
                throw new BusinessException(ErrorCode.SCRIPT_OFFLINE_NO_CHECKPOINT);
            }
            sandboxService.checkScriptUnlocked(actor, script);
            return createFreshCheckpoint(actor, script,
                    new NoticeVO("SCRIPT_VERSION_CHANGED", "剧本版本已更新，已从新版本起点开始"));
        }

        if (isExpired) {
            checkpointMapper.deleteById(existing.getCheckpointId());
            deleteCheckpointCache(actor, scriptId);
        }

        boolean crossVersionReplaced = false;
        if (existing == null && script.getScriptGroupId() != null) {
            crossVersionReplaced = cleanupCrossVersionCheckpoints(actor, script.getScriptGroupId(), scriptId);
        }

        if (!Integer.valueOf(1).equals(script.getStatus())) {
            throw new BusinessException(ErrorCode.SCRIPT_OFFLINE_NO_CHECKPOINT);
        }
        sandboxService.checkScriptUnlocked(actor, script);

        NoticeVO notice = null;
        if (crossVersionReplaced) {
            notice = new NoticeVO("SCRIPT_VERSION_CHANGED", "剧本版本已更新，已从新版本起点开始");
        } else if (isExpired) {
            notice = new NoticeVO("CHECKPOINT_EXPIRED", "断点已过期，已重新开始");
        }
        return createFreshCheckpoint(actor, script, notice);
    }

    public PlayStateVO getCheckpoint(ActorContext actor, Long scriptId) {
        StoryScript script = scriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_AVAILABLE);
        }
        UserScriptCheckpoint cp = findCheckpoint(actor, scriptId);
        if (cp == null || (cp.getUpdatedAt() != null
                && cp.getUpdatedAt().isBefore(LocalDateTime.now(SHANGHAI_ZONE).minusDays(7)))) {
            throw new BusinessException(ErrorCode.CHECKPOINT_NOT_FOUND);
        }
        if (!cp.getScriptVersion().equals(script.getVersion())) {
            throw new BusinessException(ErrorCode.SCRIPT_VERSION_UPDATED);
        }
        ScriptNode currentNode = nodeMapper.selectById(cp.getCurrentNodeId());
        if (currentNode == null) {
            throw new BusinessException(ErrorCode.CHECKPOINT_NOT_FOUND);
        }
        return PlayStateVO.builder()
                .checkpoint(toCheckpointVO(cp))
                .node(buildSafeNodeVO(actor, currentNode, cp))
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public PlayStateVO advance(ActorContext actor, Long scriptId, Long nodeId, AdvanceRequest req, String requestId) {
        UserScriptCheckpoint cp = requireActiveCheckpoint(actor, scriptId, nodeId);
        ScriptNode node = nodeMapper.selectById(nodeId);
        if (node == null) {
            throw new BusinessException(ErrorCode.NODE_NOT_CURRENT);
        }

        String type = node.getNodeType();
        if ("START".equals(type) || "STORY".equals(type)) {
            return advanceStoryNode(actor, cp, node, req, requestId);
        } else if ("CLUE".equals(type)) {
            return advanceClueNode(actor, cp, node, req, requestId);
        } else {
            throw new BusinessException(ErrorCode.NODE_ACTION_MISMATCH);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public AnswerResultVO answer(ActorContext actor, Long scriptId, Long nodeId, AnswerRequest req, String requestId) {
        UserScriptCheckpoint cp = requireActiveCheckpoint(actor, scriptId, nodeId);
        if (cp.getCurrentMorale() <= 0) {
            throw new BusinessException(ErrorCode.NODE_ACTION_MISMATCH, "士气已归零，请先重整队伍");
        }
        ScriptNode node = nodeMapper.selectById(nodeId);
        if (node == null || !"QUIZ".equals(node.getNodeType())) {
            throw new BusinessException(ErrorCode.NODE_ACTION_MISMATCH);
        }
        NodeAnswerConfig answerConfig = answerConfigMapper.selectOne(
                new LambdaQueryWrapper<NodeAnswerConfig>().eq(NodeAnswerConfig::getNodeId, nodeId)
        );
        if (answerConfig == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "题目缺少标准答案配置");
        }

        AnswerJudgeStrategy strategy = judgeFactory.getStrategy(node.getQuestionType());
        boolean correct = strategy.judge(req.getAnswer(), answerConfig);

        // 判断是否历史首次作答（仅 scene_type = 1）
        Long priorFirstCount = interactionLogMapper.selectCount(
                new LambdaQueryWrapper<NodeInteractionLog>()
                        .eq(NodeInteractionLog::getActorType, actor.getActorType().getCode())
                        .eq(NodeInteractionLog::getActorId, actor.getActorId())
                        .eq(NodeInteractionLog::getNodeId, nodeId)
                        .eq(NodeInteractionLog::getSceneType, NORMAL_SCENE_TYPE)
                        .eq(NodeInteractionLog::getIsFirstAttempt, 1)
        );
        boolean isFirstAttempt = (priorFirstCount == null || priorFirstCount == 0);

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        int costSeconds = (int) Math.max(0, Duration.between(cp.getUpdatedAt() != null ? cp.getUpdatedAt() : cp.getStartedAt(), now).getSeconds());

        NodeInteractionLog log = new NodeInteractionLog();
        log.setActorType(actor.getActorType().getCode());
        log.setActorId(actor.getActorId());
        log.setScriptId(scriptId);
        log.setScriptVersion(cp.getScriptVersion());
        log.setNodeId(nodeId);
        log.setNodeType(node.getNodeType());
        log.setSceneType(NORMAL_SCENE_TYPE);
        log.setSubmittedAnswer(toJson(req.getAnswer()));
        log.setIsFirstAttempt(isFirstAttempt ? 1 : 0);
        log.setIsCorrect(correct ? 1 : 0);
        log.setIsPlayedComplete(1);
        log.setCostSeconds(costSeconds);
        log.setRequestId(requestId);
        interactionLogMapper.insert(log);

        int moraleBefore = cp.getCurrentMorale();
        if (!correct) {
            int penalty = answerConfig.getMoralePenalty() == null ? 1 : answerConfig.getMoralePenalty();
            int moraleAfter = Math.max(0, moraleBefore - penalty);
            cp.setCurrentMorale(moraleAfter);
            cp.setWrongCount((cp.getWrongCount() == null ? 0 : cp.getWrongCount()) + 1);
            cp.setUpdatedAt(now);

            // 1. 先写 MySQL 断点
            checkpointMapper.updateById(cp);
            // 2. 写入错题本
            upsertWrongBook(actor, cp.getScriptId(), cp.getScriptVersion(), node, req, answerConfig, now);
            // 3. 更新 Redis 断点缓存
            syncCheckpointCache(actor, cp);

            AnswerResultVO.CounterfactualVO cfVO = null;
            if (node.getCounterfactualNodeId() != null) {
                ScriptNode cfNode = nodeMapper.selectById(node.getCounterfactualNodeId());
                if (cfNode != null) {
                    cfVO = AnswerResultVO.CounterfactualVO.builder()
                            .nodeId(cfNode.getNodeId())
                            .nodeType(cfNode.getNodeType())
                            .speakerName(cfNode.getSpeakerName())
                            .content(cfNode.getContent())
                            .build();
                }
            }

            int todayTotal = sparkRewardService.getTodaySparkTotal(actor.getActorType().getCode(), actor.getActorId(), now.toLocalDate());
            int dailyCap = sparkRewardService.getDailySparkCap();
            return AnswerResultVO.builder()
                    .correct(false)
                    .morale(new AnswerResultVO.MoraleChangeVO(moraleBefore, moraleAfter))
                    .star(new AnswerResultVO.StarChangeVO(0, todayTotal, dailyCap, todayTotal >= dailyCap))
                    .counterfactual(cfVO)
                    .returnNode(buildSafeNodeVO(actor, node, cp))
                    .analysis(new AnswerResultVO.AnalysisVO(answerConfig.getHistoricalAnalysis()))
                    .checkpoint(toCheckpointVO(cp))
                    .build();
        }

        // 答对处理
        AnswerResultVO.StarChangeVO starChange = sparkRewardService.awardSpark(
                actor,
                "FIRST_ANSWER",
                String.valueOf(nodeId),
                sparkRewardService.getFirstAnswerSpark(),
                scriptId,
                nodeId
        );

        Set<Long> answeredIds = parseLongSet(cp.getAnsweredNodeIds());
        answeredIds.add(nodeId);
        cp.setAnsweredNodeIds(toJson(answeredIds));

        Set<Long> playedIds = parseLongSet(cp.getPlayedNodeIds());
        playedIds.add(nodeId);
        cp.setPlayedNodeIds(toJson(playedIds));

        ScriptNode nextNode = node.getDefaultNextNodeId() == null ? null : nodeMapper.selectById(node.getDefaultNextNodeId());
        if (nextNode != null && "ENDING".equals(nextNode.getNodeType())) {
            SettlementVO settlement = settleEnding(actor, cp, nextNode, now);
            return AnswerResultVO.builder()
                    .correct(true)
                    .morale(new AnswerResultVO.MoraleChangeVO(moraleBefore, moraleBefore))
                    .star(starChange)
                    .analysis(new AnswerResultVO.AnalysisVO(answerConfig.getHistoricalAnalysis()))
                    .nextNode(buildSafeNodeVO(actor, nextNode, cp))
                    .checkpoint(toCheckpointVO(cp))
                    .settlement(settlement)
                    .build();
        }

        if (nextNode != null) {
            cp.setCurrentNodeId(nextNode.getNodeId());
            if ("QUIZ".equals(nextNode.getNodeType())) {
                cp.setCheckpointNodeId(nextNode.getNodeId());
            }
        }
        cp.setUpdatedAt(now);
        // 先写 MySQL 再更新 Redis
        checkpointMapper.updateById(cp);
        syncCheckpointCache(actor, cp);

        return AnswerResultVO.builder()
                .correct(true)
                .morale(new AnswerResultVO.MoraleChangeVO(moraleBefore, moraleBefore))
                .star(starChange)
                .analysis(new AnswerResultVO.AnalysisVO(answerConfig.getHistoricalAnalysis()))
                .nextNode(nextNode == null ? null : buildSafeNodeVO(actor, nextNode, cp))
                .checkpoint(toCheckpointVO(cp))
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public PlayStateVO reset(ActorContext actor, Long scriptId) {
        UserScriptCheckpoint cp = findCheckpoint(actor, scriptId);
        if (cp == null) {
            throw new BusinessException(ErrorCode.CHECKPOINT_NOT_FOUND);
        }
        if (cp.getCurrentMorale() == null || cp.getCurrentMorale() > 0) {
            throw new BusinessException(ErrorCode.MORALE_NOT_ZERO);
        }
        StoryScript script = scriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_AVAILABLE);
        }

        Long targetNodeId = cp.getCheckpointNodeId() != null ? cp.getCheckpointNodeId() : cp.getCurrentNodeId();
        cp.setCurrentMorale(script.getInitMorale());
        cp.setCurrentNodeId(targetNodeId);
        cp.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));

        // 先写 MySQL 再更新 Redis
        checkpointMapper.updateById(cp);
        syncCheckpointCache(actor, cp);

        ScriptNode targetNode = nodeMapper.selectById(targetNodeId);
        return PlayStateVO.builder()
                .checkpoint(toCheckpointVO(cp))
                .node(targetNode == null ? null : buildSafeNodeVO(actor, targetNode, cp))
                .build();
    }

    private PlayStateVO createFreshCheckpoint(ActorContext actor, StoryScript script, NoticeVO notice) {
        ScriptNode startNode = nodeMapper.selectOne(
                new LambdaQueryWrapper<ScriptNode>()
                        .eq(ScriptNode::getScriptId, script.getScriptId())
                        .eq(ScriptNode::getNodeType, "START")
                        .last("LIMIT 1")
        );
        if (startNode == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "剧本缺少 START 节点");
        }

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        UserScriptCheckpoint cp = new UserScriptCheckpoint();
        cp.setActorType(actor.getActorType().getCode());
        cp.setActorId(actor.getActorId());
        cp.setScriptId(script.getScriptId());
        cp.setCurrentNodeId(startNode.getNodeId());
        cp.setCheckpointNodeId(startNode.getNodeId());
        cp.setCurrentMorale(script.getInitMorale());
        cp.setCollectedClues("[]");
        cp.setAnsweredNodeIds("[]");
        cp.setPlayedNodeIds("[]");
        cp.setWrongCount(0);
        cp.setScriptVersion(script.getVersion());
        cp.setStartedAt(now);
        cp.setUpdatedAt(now);

        // 先写 MySQL 再更新 Redis
        checkpointMapper.insert(cp);
        syncCheckpointCache(actor, cp);

        return PlayStateVO.builder()
                .checkpoint(toCheckpointVO(cp))
                .node(buildSafeNodeVO(actor, startNode, cp))
                .notice(notice)
                .build();
    }

    private PlayStateVO advanceStoryNode(ActorContext actor,
                                         UserScriptCheckpoint cp,
                                         ScriptNode node,
                                         AdvanceRequest req,
                                         String requestId) {
        boolean skip = req != null && Boolean.TRUE.equals(req.getSkip());
        Set<Long> playedIds = parseLongSet(cp.getPlayedNodeIds());

        if (skip) {
            Long histPlayed = interactionLogMapper.selectCount(
                    new LambdaQueryWrapper<NodeInteractionLog>()
                            .eq(NodeInteractionLog::getActorType, actor.getActorType().getCode())
                            .eq(NodeInteractionLog::getActorId, actor.getActorId())
                            .eq(NodeInteractionLog::getNodeId, node.getNodeId())
                            .eq(NodeInteractionLog::getSceneType, NORMAL_SCENE_TYPE)
                            .eq(NodeInteractionLog::getIsPlayedComplete, 1)
            );
            if (!playedIds.contains(node.getNodeId()) && (histPlayed == null || histPlayed == 0)) {
                throw new BusinessException(ErrorCode.NODE_NOT_FULLY_PLAYED);
            }
        }

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        recordAdvanceLog(actor, cp, node, requestId, now);
        playedIds.add(node.getNodeId());
        cp.setPlayedNodeIds(toJson(playedIds));

        ScriptNode nextNode = node.getDefaultNextNodeId() == null ? null : nodeMapper.selectById(node.getDefaultNextNodeId());
        if (nextNode != null) {
            cp.setCurrentNodeId(nextNode.getNodeId());
            if ("QUIZ".equals(nextNode.getNodeType())) {
                cp.setCheckpointNodeId(nextNode.getNodeId());
            }
        }
        cp.setUpdatedAt(now);

        // 先写 MySQL 再更新 Redis
        checkpointMapper.updateById(cp);
        syncCheckpointCache(actor, cp);

        return PlayStateVO.builder()
                .checkpoint(toCheckpointVO(cp))
                .node(nextNode == null ? null : buildSafeNodeVO(actor, nextNode, cp))
                .advanced(true)
                .build();
    }

    private PlayStateVO advanceClueNode(ActorContext actor,
                                        UserScriptCheckpoint cp,
                                        ScriptNode node,
                                        AdvanceRequest req,
                                        String requestId) {
        if (req != null && Boolean.TRUE.equals(req.getSkip())) {
            throw new BusinessException(ErrorCode.NODE_ACTION_MISMATCH, "搜证节点不支持跳过");
        }
        if (req == null || !StringUtils.hasText(req.getClueId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "缺少 clueId");
        }

        ClueConfigParser.ClueNodeConfig config = clueConfigParser.parse(node.getContent());
        String clueId = req.getClueId().trim();
        boolean validClue = config.getClues().stream().anyMatch(c -> clueId.equals(c.getClueId()));
        if (!validClue) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的线索标识: " + clueId);
        }

        Set<String> collected = parseStringSet(cp.getCollectedClues());
        boolean newlyFound = collected.add(clueId);
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);

        if (!newlyFound) {
            return PlayStateVO.builder()
                    .checkpoint(toCheckpointVO(cp))
                    .node(buildSafeNodeVO(actor, node, cp))
                    .advanced(false)
                    .build();
        }

        boolean allRequiredFound = collected.containsAll(config.getRequiredClueIds());
        cp.setCollectedClues(toJson(collected));
        cp.setUpdatedAt(now);

        if (!allRequiredFound) {
            checkpointMapper.updateById(cp);
            syncCheckpointCache(actor, cp);
            return PlayStateVO.builder()
                    .checkpoint(toCheckpointVO(cp))
                    .node(buildSafeNodeVO(actor, node, cp))
                    .advanced(false)
                    .build();
        }

        // 线索集齐，推进到下一节点
        recordAdvanceLog(actor, cp, node, requestId, now);
        Set<Long> playedIds = parseLongSet(cp.getPlayedNodeIds());
        playedIds.add(node.getNodeId());
        cp.setPlayedNodeIds(toJson(playedIds));

        ScriptNode nextNode = node.getDefaultNextNodeId() == null ? null : nodeMapper.selectById(node.getDefaultNextNodeId());
        if (nextNode != null) {
            cp.setCurrentNodeId(nextNode.getNodeId());
            if ("QUIZ".equals(nextNode.getNodeType())) {
                cp.setCheckpointNodeId(nextNode.getNodeId());
            }
        }

        checkpointMapper.updateById(cp);
        syncCheckpointCache(actor, cp);

        return PlayStateVO.builder()
                .checkpoint(toCheckpointVO(cp))
                .node(nextNode == null ? null : buildSafeNodeVO(actor, nextNode, cp))
                .advanced(true)
                .build();
    }

    private SettlementVO settleEnding(ActorContext actor,
                                      UserScriptCheckpoint cp,
                                      ScriptNode endingNode,
                                      LocalDateTime now) {
        StoryScript script = scriptMapper.selectById(cp.getScriptId());
        int actorType = actor.getActorType().getCode();
        Long actorId = actor.getActorId();

        // 记录 ENDING 到达流水（scene_type = 1）
        NodeInteractionLog endingLog = new NodeInteractionLog();
        endingLog.setActorType(actorType);
        endingLog.setActorId(actorId);
        endingLog.setScriptId(cp.getScriptId());
        endingLog.setScriptVersion(cp.getScriptVersion());
        endingLog.setNodeId(endingNode.getNodeId());
        endingLog.setNodeType("ENDING");
        endingLog.setSceneType(NORMAL_SCENE_TYPE);
        endingLog.setIsPlayedComplete(1);
        endingLog.setCostSeconds(0);
        interactionLogMapper.insert(endingLog);

        // 统计本局首次准确率（基于 answeredNodeIds 对应首次尝试，若 wrongCount == 0 则 1.0）
        Set<Long> answeredIds = parseLongSet(cp.getAnsweredNodeIds());
        int totalQuiz = Math.max(1, answeredIds.size());
        int wrongCount = cp.getWrongCount() == null ? 0 : cp.getWrongCount();
        double firstTryAccuracy = wrongCount == 0 ? 1.0 : Math.max(0.0, (double) (totalQuiz - Math.min(totalQuiz, wrongCount)) / totalQuiz);

        int durationSeconds = (int) Math.max(1, Duration.between(cp.getStartedAt(), now).getSeconds());
        // 结算公式：星级(100%→3★, ≥70%→2★, 通关→1★)；得分=首次准确率×70 + 剩余士气比例×20 + 耗时达标分×10
        int initialMorale = (script != null && script.getInitMorale() != null && script.getInitMorale() > 0)
                ? script.getInitMorale() : 3;
        int currentMorale = cp.getCurrentMorale() == null ? 0 : Math.max(0, cp.getCurrentMorale());
        double moraleRatio = Math.min(1.0, (double) currentMorale / initialMorale);

        int targetSeconds = ((script != null && script.getEstimatedMinutes() != null && script.getEstimatedMinutes() > 0)
                ? script.getEstimatedMinutes() : 10) * 60;
        double durationScore = durationSeconds <= targetSeconds
                ? 1.0
                : Math.max(0.0, 1.0 - (double) (durationSeconds - targetSeconds) / targetSeconds);

        int score = (int) Math.round(firstTryAccuracy * 70.0 + moraleRatio * 20.0 + durationScore * 10.0);
        int stars = firstTryAccuracy >= 0.999 ? 3 : (firstTryAccuracy >= 0.7 ? 2 : 1);
        String rating = stars == 3 ? "星火先锋" : (stars == 2 ? "红色尖兵" : "革命新秀");

        UserScriptRecord record = scriptRecordMapper.selectOne(
                new LambdaQueryWrapper<UserScriptRecord>()
                        .eq(UserScriptRecord::getActorType, actorType)
                        .eq(UserScriptRecord::getActorId, actorId)
                        .eq(UserScriptRecord::getScriptId, cp.getScriptId())
        );
        boolean isFirstClear = (record == null || record.getClearCount() == null || record.getClearCount() == 0);
        boolean bestUpdated = false;
        if (record == null) {
            record = new UserScriptRecord();
            record.setActorType(actorType);
            record.setActorId(actorId);
            record.setScriptId(cp.getScriptId());
            record.setScriptVersion(cp.getScriptVersion());
            record.setBestScore(score);
            record.setBestFirstAccuracy(BigDecimal.valueOf(firstTryAccuracy).setScale(4, RoundingMode.HALF_UP));
            record.setBestDurationSeconds(durationSeconds);
            record.setBestRating(rating);
            record.setClearCount(1);
            record.setFirstClearedAt(now);
            record.setLastClearedAt(now);
            scriptRecordMapper.insert(record);
            bestUpdated = true;
        } else {
            if (score > (record.getBestScore() == null ? 0 : record.getBestScore())) {
                record.setBestScore(score);
                record.setBestRating(rating);
                bestUpdated = true;
            }
            BigDecimal acc = BigDecimal.valueOf(firstTryAccuracy).setScale(4, RoundingMode.HALF_UP);
            if (record.getBestFirstAccuracy() == null || acc.compareTo(record.getBestFirstAccuracy()) > 0) {
                record.setBestFirstAccuracy(acc);
            }
            if (record.getBestDurationSeconds() == null || record.getBestDurationSeconds() <= 0
                    || durationSeconds < record.getBestDurationSeconds()) {
                record.setBestDurationSeconds(durationSeconds);
            }
            record.setClearCount((record.getClearCount() == null ? 0 : record.getClearCount()) + 1);
            if (record.getFirstClearedAt() == null) {
                record.setFirstClearedAt(now);
            }
            record.setLastClearedAt(now);
            record.setScriptVersion(cp.getScriptVersion());
            scriptRecordMapper.updateById(record);
        }

        int firstClearAward = 0;
        int perfectAward = 0;
        if (isFirstClear && script != null) {
            int fcBase = script.getFirstClearSpark() == null ? 100 : script.getFirstClearSpark();
            firstClearAward = sparkRewardService.awardSpark(
                    actor, "FIRST_CLEAR", String.valueOf(script.getScriptId()), fcBase, script.getScriptId(), endingNode.getNodeId()
            ).getDelta();

            if (firstTryAccuracy >= 0.999) {
                int pfBase = script.getPerfectClearSpark() == null ? 20 : script.getPerfectClearSpark();
                perfectAward = sparkRewardService.awardSpark(
                        actor, "PERFECT_CLEAR", String.valueOf(script.getScriptId()), pfBase, script.getScriptId(), endingNode.getNodeId()
                ).getDelta();
            }
        }

        SettlementVO.RelicRewardVO relicVO = null;
        if (script != null && script.getRewardRelicId() != null) {
            CulturalRelic relic = relicMapper.selectById(script.getRewardRelicId());
            if (relic != null) {
                Long unlockedCount = relicCollectionMapper.selectCount(
                        new LambdaQueryWrapper<UserRelicCollection>()
                                .eq(UserRelicCollection::getActorType, actorType)
                                .eq(UserRelicCollection::getActorId, actorId)
                                .eq(UserRelicCollection::getRelicId, relic.getRelicId())
                );
                if (unlockedCount == null || unlockedCount == 0) {
                    UserRelicCollection col = new UserRelicCollection();
                    col.setActorType(actorType);
                    col.setActorId(actorId);
                    col.setRelicId(relic.getRelicId());
                    col.setSourceScriptId(script.getScriptId());
                    col.setUnlockedAt(now);
                    relicCollectionMapper.insert(col);
                }
                relicVO = SettlementVO.RelicRewardVO.builder()
                        .relicId(relic.getRelicId())
                        .relicName(relic.getRelicName())
                        .imageUrl(relic.getImageUrl())
                        .unlocked(true)
                        .build();
            }
        }

        // 通关完成，清理本局断点
        checkpointMapper.deleteById(cp.getCheckpointId());
        deleteCheckpointCache(actor, cp.getScriptId());

        return SettlementVO.builder()
                .score(score)
                .firstTryAccuracy(firstTryAccuracy)
                .durationSeconds(durationSeconds)
                .rating(rating)
                .stars(stars)
                .isFirstClear(isFirstClear)
                .starAward(new SettlementVO.StarAwardVO(firstClearAward, perfectAward, firstClearAward + perfectAward))
                .relic(relicVO)
                .bestUpdated(bestUpdated)
                .build();
    }

    private void upsertWrongBook(ActorContext actor,
                                 Long scriptId,
                                 Integer scriptVersion,
                                 ScriptNode node,
                                 AnswerRequest req,
                                 NodeAnswerConfig answerConfig,
                                 LocalDateTime now) {
        int actorType = actor.getActorType().getCode();
        Long actorId = actor.getActorId();

        UserWrongBook existing = wrongBookMapper.selectOne(
                new LambdaQueryWrapper<UserWrongBook>()
                        .eq(UserWrongBook::getActorType, actorType)
                        .eq(UserWrongBook::getActorId, actorId)
                        .eq(UserWrongBook::getNodeId, node.getNodeId())
        );

        String lastWrongAnswerJson = toJson(req.getAnswer());
        if (existing == null) {
            UserWrongBook wb = new UserWrongBook();
            wb.setActorType(actorType);
            wb.setActorId(actorId);
            wb.setScriptId(scriptId);
            wb.setNodeId(node.getNodeId());
            wb.setScriptVersion(scriptVersion);
            wb.setQuestionSnapshot(node.getContent());
            wb.setLastWrongAnswer(lastWrongAnswerJson);
            wb.setAnalysisSnapshot(answerConfig.getHistoricalAnalysis());
            wb.setWrongCount(1);
            wb.setIsMastered(0);
            wb.setLastWrongAt(now);
            wrongBookMapper.insert(wb);
        } else {
            existing.setWrongCount((existing.getWrongCount() == null ? 0 : existing.getWrongCount()) + 1);
            existing.setLastWrongAnswer(lastWrongAnswerJson);
            existing.setAnalysisSnapshot(answerConfig.getHistoricalAnalysis());
            existing.setIsMastered(0);
            existing.setLastWrongAt(now);
            wrongBookMapper.updateById(existing);
        }
    }

    private void recordAdvanceLog(ActorContext actor,
                                  UserScriptCheckpoint cp,
                                  ScriptNode node,
                                  String requestId,
                                  LocalDateTime now) {
        int costSeconds = (int) Math.max(0, Duration.between(cp.getUpdatedAt() != null ? cp.getUpdatedAt() : cp.getStartedAt(), now).getSeconds());
        NodeInteractionLog log = new NodeInteractionLog();
        log.setActorType(actor.getActorType().getCode());
        log.setActorId(actor.getActorId());
        log.setScriptId(cp.getScriptId());
        log.setScriptVersion(cp.getScriptVersion());
        log.setNodeId(node.getNodeId());
        log.setNodeType(node.getNodeType());
        log.setSceneType(NORMAL_SCENE_TYPE);
        log.setIsPlayedComplete(1);
        log.setCostSeconds(costSeconds);
        log.setRequestId(requestId);
        interactionLogMapper.insert(log);
    }

    /**
     * 构建绝对安全的 NodeVO（严禁下发 targetNodeId、answerConfigJson、isCorrect、historicalAnalysis）。
     */
    public NodeVO buildSafeNodeVO(ActorContext actor, ScriptNode node, UserScriptCheckpoint cp) {
        List<NodeMediaRel> rels = mediaRelMapper.selectList(
                new LambdaQueryWrapper<NodeMediaRel>().eq(NodeMediaRel::getNodeId, node.getNodeId())
        );
        List<NodeVO.MediaVO> mediaVOs = Collections.emptyList();
        if (!rels.isEmpty()) {
            Set<Long> assetIds = rels.stream().map(NodeMediaRel::getAssetId).collect(Collectors.toSet());
            Map<Long, MediaAsset> assetMap = mediaAssetMapper.selectBatchIds(assetIds).stream()
                    .collect(Collectors.toMap(MediaAsset::getAssetId, Function.identity()));
            mediaVOs = rels.stream()
                    .filter(r -> assetMap.containsKey(r.getAssetId()))
                    .map(r -> new NodeVO.MediaVO(r.getUsageSlot(), assetMap.get(r.getAssetId()).getOssUrl()))
                    .toList();
        }

        List<NodeVO.OptionVO> optionVOs = Collections.emptyList();
        if ("QUIZ".equals(node.getNodeType())) {
            optionVOs = optionMapper.selectList(
                            new LambdaQueryWrapper<NodeOption>()
                                    .eq(NodeOption::getNodeId, node.getNodeId())
                                    .orderByAsc(NodeOption::getSortOrder)
                    ).stream()
                    .map(o -> new NodeVO.OptionVO(o.getOptionId(), o.getOptionKey(), o.getOptionText(), o.getSortOrder()))
                    .toList();
        }

        String displayContent = node.getContent();
        List<String> requiredClueIds = Collections.emptyList();
        List<NodeVO.ClueVO> clueVOs = null;
        List<String> collectedClueIds = Collections.emptyList();

        if ("CLUE".equals(node.getNodeType())) {
            ClueConfigParser.ClueNodeConfig clueConfig = clueConfigParser.parse(node.getContent());
            displayContent = clueConfig.getText();
            requiredClueIds = clueConfig.getRequiredClueIds();
            Set<String> collected = cp == null ? Collections.emptySet() : parseStringSet(cp.getCollectedClues());
            collectedClueIds = new ArrayList<>(collected);
            clueVOs = clueConfigParser.toClueVOs(clueConfig, collected);
        }

        boolean canSkip = false;
        if (("START".equals(node.getNodeType()) || "STORY".equals(node.getNodeType())) && actor != null) {
            Long played = interactionLogMapper.selectCount(
                    new LambdaQueryWrapper<NodeInteractionLog>()
                            .eq(NodeInteractionLog::getActorType, actor.getActorType().getCode())
                            .eq(NodeInteractionLog::getActorId, actor.getActorId())
                            .eq(NodeInteractionLog::getNodeId, node.getNodeId())
                            .eq(NodeInteractionLog::getSceneType, NORMAL_SCENE_TYPE)
                            .eq(NodeInteractionLog::getIsPlayedComplete, 1)
            );
            canSkip = played != null && played > 0;
        }

        return NodeVO.builder()
                .nodeId(node.getNodeId())
                .nodeType(node.getNodeType())
                .speakerName(node.getSpeakerName())
                .content(displayContent)
                .questionType(node.getQuestionType())
                .media(mediaVOs)
                .requiredClueIds(requiredClueIds)
                .clues(clueVOs)
                .collectedClueIds(collectedClueIds)
                .options(optionVOs)
                .canSkip(canSkip)
                .scriptVersion(cp == null ? null : cp.getScriptVersion())
                .build();
    }

    private UserScriptCheckpoint requireActiveCheckpoint(ActorContext actor, Long scriptId, Long nodeId) {
        UserScriptCheckpoint cp = findCheckpoint(actor, scriptId);
        if (cp == null || (cp.getUpdatedAt() != null
                && cp.getUpdatedAt().isBefore(LocalDateTime.now(SHANGHAI_ZONE).minusDays(7)))) {
            throw new BusinessException(ErrorCode.CHECKPOINT_NOT_FOUND);
        }
        if (!cp.getCurrentNodeId().equals(nodeId)) {
            throw new BusinessException(ErrorCode.NODE_NOT_CURRENT);
        }
        return cp;
    }

    private UserScriptCheckpoint findCheckpoint(ActorContext actor, Long scriptId) {
        return checkpointMapper.selectOne(
                new LambdaQueryWrapper<UserScriptCheckpoint>()
                        .eq(UserScriptCheckpoint::getActorType, actor.getActorType().getCode())
                        .eq(UserScriptCheckpoint::getActorId, actor.getActorId())
                        .eq(UserScriptCheckpoint::getScriptId, scriptId)
        );
    }

    /**
     * 清理同剧本组（script_group_id）下其他 scriptId 的旧版本断点。
     * @return 是否存在未过期的旧版本断点被清理（用于触发 SCRIPT_VERSION_CHANGED 提示）
     */
    private boolean cleanupCrossVersionCheckpoints(ActorContext actor, Long scriptGroupId, Long currentScriptId) {
        List<StoryScript> groupScripts = scriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getScriptGroupId, scriptGroupId)
                        .ne(StoryScript::getScriptId, currentScriptId)
                        .select(StoryScript::getScriptId)
        );
        if (groupScripts == null || groupScripts.isEmpty()) {
            return false;
        }
        List<Long> oldScriptIds = groupScripts.stream().map(StoryScript::getScriptId).toList();
        List<UserScriptCheckpoint> oldCheckpoints = checkpointMapper.selectList(
                new LambdaQueryWrapper<UserScriptCheckpoint>()
                        .eq(UserScriptCheckpoint::getActorType, actor.getActorType().getCode())
                        .eq(UserScriptCheckpoint::getActorId, actor.getActorId())
                        .in(UserScriptCheckpoint::getScriptId, oldScriptIds)
        );
        if (oldCheckpoints == null || oldCheckpoints.isEmpty()) {
            return false;
        }
        LocalDateTime expireThreshold = LocalDateTime.now(SHANGHAI_ZONE).minusDays(7);
        boolean hasActiveOld = false;
        for (UserScriptCheckpoint oldCp : oldCheckpoints) {
            if (oldCp.getUpdatedAt() == null || !oldCp.getUpdatedAt().isBefore(expireThreshold)) {
                hasActiveOld = true;
            }
            checkpointMapper.deleteById(oldCp.getCheckpointId());
            deleteCheckpointCache(actor, oldCp.getScriptId());
        }
        return hasActiveOld;
    }

    private void syncCheckpointCache(ActorContext actor, UserScriptCheckpoint cp) {
        String key = checkpointCacheKey(actor, cp.getScriptId());
        stringRedisTemplate.opsForValue().set(key, toJson(toCheckpointVO(cp)), CHECKPOINT_CACHE_TTL);
    }

    private void deleteCheckpointCache(ActorContext actor, Long scriptId) {
        stringRedisTemplate.delete(checkpointCacheKey(actor, scriptId));
    }

    private String checkpointCacheKey(ActorContext actor, Long scriptId) {
        return "play:checkpoint:" + actor.getActorType().getCode() + ":" + actor.getActorId() + ":" + scriptId;
    }

    private CheckpointVO toCheckpointVO(UserScriptCheckpoint cp) {
        return CheckpointVO.builder()
                .checkpointId(cp.getCheckpointId())
                .scriptId(cp.getScriptId())
                .scriptVersion(cp.getScriptVersion())
                .currentNodeId(cp.getCurrentNodeId())
                .checkpointNodeId(cp.getCheckpointNodeId())
                .currentMorale(cp.getCurrentMorale())
                .wrongCount(cp.getWrongCount())
                .startedAt(formatTime(cp.getStartedAt()))
                .updatedAt(formatTime(cp.getUpdatedAt()))
                .build();
    }

    private String formatTime(LocalDateTime time) {
        if (time == null) {
            return null;
        }
        return time.atZone(SHANGHAI_ZONE).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private Set<Long> parseLongSet(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashSet<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashSet<Long>>() {});
        } catch (Exception ex) {
            return new LinkedHashSet<>();
        }
    }

    private Set<String> parseStringSet(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashSet<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashSet<String>>() {});
        } catch (Exception ex) {
            return new LinkedHashSet<>();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
