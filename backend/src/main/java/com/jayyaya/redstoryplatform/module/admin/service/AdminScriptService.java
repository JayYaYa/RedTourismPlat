package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminAnswerConfigRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminNodeMediaRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminNodeSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminOptionSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminScriptSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminNodeVO;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminScriptDetailVO;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminScriptListItemVO;
import com.jayyaya.redstoryplatform.module.admin.vo.PublishResultVO;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.MediaAsset;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeMediaRel;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台剧本、版本、节点、选项、答案与素材编排服务。
 */
@Service
public class AdminScriptService {

    public static final int STATUS_DRAFT = 0;
    public static final int STATUS_PUBLISHED = 1;
    public static final int STATUS_OFFLINE = 2;
    private static final int MAX_PAGE_SIZE = 100;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final StoryScriptMapper storyScriptMapper;
    private final HistoryChapterMapper historyChapterMapper;
    private final ScriptNodeMapper scriptNodeMapper;
    private final NodeOptionMapper optionMapper;
    private final NodeAnswerConfigMapper answerConfigMapper;
    private final NodeMediaRelMapper mediaRelMapper;
    private final MediaAssetMapper mediaAssetMapper;
    private final ScriptDagValidator dagValidator;

    public AdminScriptService(StoryScriptMapper storyScriptMapper,
                              HistoryChapterMapper historyChapterMapper,
                              ScriptNodeMapper scriptNodeMapper,
                              NodeOptionMapper optionMapper,
                              NodeAnswerConfigMapper answerConfigMapper,
                              NodeMediaRelMapper mediaRelMapper,
                              MediaAssetMapper mediaAssetMapper,
                              ScriptDagValidator dagValidator) {
        this.storyScriptMapper = storyScriptMapper;
        this.historyChapterMapper = historyChapterMapper;
        this.scriptNodeMapper = scriptNodeMapper;
        this.optionMapper = optionMapper;
        this.answerConfigMapper = answerConfigMapper;
        this.mediaRelMapper = mediaRelMapper;
        this.mediaAssetMapper = mediaAssetMapper;
        this.dagValidator = dagValidator;
    }

    public PageResult<AdminScriptListItemVO> listScripts(Long chapterId, Integer status, String keyword, long page, long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        LambdaQueryWrapper<StoryScript> wrapper = new LambdaQueryWrapper<StoryScript>()
                .orderByAsc(StoryScript::getSortOrder)
                .orderByDesc(StoryScript::getVersion)
                .orderByDesc(StoryScript::getScriptId);
        if (chapterId != null) {
            wrapper.eq(StoryScript::getChapterId, chapterId);
        }
        if (status != null) {
            wrapper.eq(StoryScript::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(StoryScript::getTitle, keyword.trim());
        }

        Page<StoryScript> pageResult = storyScriptMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<StoryScript> scripts = pageResult.getRecords();
        if (scripts.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), pageResult.getTotal(), safePage, safeSize);
        }

        Set<Long> chapterIds = scripts.stream().map(StoryScript::getChapterId).collect(Collectors.toSet());
        Map<Long, String> chapterNameMap = historyChapterMapper.selectBatchIds(chapterIds).stream()
                .collect(Collectors.toMap(HistoryChapter::getChapterId, HistoryChapter::getChapterName, (a, b) -> a));

        List<AdminScriptListItemVO> items = scripts.stream()
                .map(s -> AdminScriptListItemVO.builder()
                        .scriptId(s.getScriptId())
                        .scriptGroupId(s.getScriptGroupId())
                        .version(s.getVersion())
                        .isCurrent(Integer.valueOf(1).equals(s.getIsCurrent()))
                        .title(s.getTitle())
                        .chapterId(s.getChapterId())
                        .chapterName(chapterNameMap.getOrDefault(s.getChapterId(), ""))
                        .status(s.getStatus())
                        .isFreeTrial(Integer.valueOf(1).equals(s.getIsFreeTrial()))
                        .sortOrder(s.getSortOrder())
                        .updatedAt(s.getUpdatedAt())
                        .build())
                .toList();
        return new PageResult<>(items, pageResult.getTotal(), safePage, safeSize);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminScriptDetailVO createScript(AdminScriptSaveRequest req) {
        if (historyChapterMapper.selectById(req.getChapterId()) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "历史时期不存在");
        }
        validateChapterSortOrderUnique(req.getChapterId(), req.getSortOrder(), null);
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        long newScriptId = IdWorker.getId();
        StoryScript script = new StoryScript();
        script.setScriptId(newScriptId);
        script.setScriptGroupId(newScriptId);
        applySaveRequest(script, req);
        script.setVersion(1);
        script.setIsCurrent(1);
        script.setStatus(STATUS_DRAFT);
        script.setCreatedAt(now);
        script.setUpdatedAt(now);
        storyScriptMapper.insert(script);
        return getScriptDetail(newScriptId);
    }

    public AdminScriptDetailVO getScriptDetail(Long scriptId) {
        StoryScript script = requireScript(scriptId);
        List<AdminNodeVO> nodes = listNodes(scriptId);
        return AdminScriptDetailVO.builder()
                .scriptId(script.getScriptId())
                .chapterId(script.getChapterId())
                .scriptGroupId(script.getScriptGroupId())
                .version(script.getVersion())
                .isCurrent(Integer.valueOf(1).equals(script.getIsCurrent()))
                .title(script.getTitle())
                .sortOrder(script.getSortOrder())
                .summary(script.getSummary())
                .eraBackground(script.getEraBackground())
                .roleBriefing(script.getRoleBriefing())
                .taskGoal(script.getTaskGoal())
                .estimatedMinutes(script.getEstimatedMinutes())
                .initMorale(script.getInitMorale())
                .isFreeTrial(Integer.valueOf(1).equals(script.getIsFreeTrial()))
                .rewardRelicId(script.getRewardRelicId())
                .firstClearSpark(script.getFirstClearSpark())
                .perfectClearSpark(script.getPerfectClearSpark())
                .closingQuote(script.getClosingQuote())
                .status(script.getStatus())
                .createdAt(script.getCreatedAt())
                .updatedAt(script.getUpdatedAt())
                .nodes(nodes)
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminScriptDetailVO updateScript(Long scriptId, AdminScriptSaveRequest req) {
        StoryScript script = requireScript(scriptId);
        if (Integer.valueOf(1).equals(script.getIsCurrent())) {
            validateChapterSortOrderUnique(req.getChapterId(), req.getSortOrder(), scriptId);
        }
        applySaveRequest(script, req);
        script.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        storyScriptMapper.updateById(script);
        return getScriptDetail(scriptId);
    }

    /**
     * 校验同一历史时期下当前版本的 sortOrder 唯一性，避免触发数据库唯一索引异常。
     */
    private void validateChapterSortOrderUnique(Long chapterId, Integer sortOrder, Long excludeScriptId) {
        if (chapterId == null || sortOrder == null) {
            return;
        }
        LambdaQueryWrapper<StoryScript> wrapper = new LambdaQueryWrapper<StoryScript>()
                .eq(StoryScript::getChapterId, chapterId)
                .eq(StoryScript::getIsCurrent, 1)
                .eq(StoryScript::getSortOrder, sortOrder);
        if (excludeScriptId != null) {
            wrapper.ne(StoryScript::getScriptId, excludeScriptId);
        }
        if (storyScriptMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "同一时期下排序序号已被占用，请更换排序号");
        }
    }

    /**
     * 复制当前剧本节点/选项/答案/素材，生成 version+1 的新草稿版本。
     */
    @Transactional(rollbackFor = Exception.class)
    public AdminScriptDetailVO createNewVersion(Long scriptId) {
        StoryScript source = requireScript(scriptId);
        List<StoryScript> sameGroup = storyScriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>().eq(StoryScript::getScriptGroupId, source.getScriptGroupId())
        );
        int maxVersion = sameGroup.stream()
                .mapToInt(s -> s.getVersion() == null ? 1 : s.getVersion())
                .max()
                .orElse(1);

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        StoryScript newScript = new StoryScript();
        newScript.setChapterId(source.getChapterId());
        newScript.setScriptGroupId(source.getScriptGroupId());
        newScript.setVersion(maxVersion + 1);
        newScript.setIsCurrent(0);
        newScript.setTitle(source.getTitle());
        newScript.setSortOrder(source.getSortOrder());
        newScript.setSummary(source.getSummary());
        newScript.setEraBackground(source.getEraBackground());
        newScript.setRoleBriefing(source.getRoleBriefing());
        newScript.setTaskGoal(source.getTaskGoal());
        newScript.setEstimatedMinutes(source.getEstimatedMinutes());
        newScript.setInitMorale(source.getInitMorale());
        newScript.setIsFreeTrial(source.getIsFreeTrial());
        newScript.setRewardRelicId(source.getRewardRelicId());
        newScript.setFirstClearSpark(source.getFirstClearSpark());
        newScript.setPerfectClearSpark(source.getPerfectClearSpark());
        newScript.setClosingQuote(source.getClosingQuote());
        newScript.setStatus(STATUS_DRAFT);
        newScript.setCreatedAt(now);
        newScript.setUpdatedAt(now);
        storyScriptMapper.insert(newScript);

        copyScriptGraph(source.getScriptId(), newScript.getScriptId(), now);
        return getScriptDetail(newScript.getScriptId());
    }

    public PublishResultVO validateScript(Long scriptId) {
        StoryScript script = requireScript(scriptId);
        return dagValidator.validate(script);
    }

    @Transactional(rollbackFor = Exception.class)
    public PublishResultVO publishScript(Long scriptId) {
        StoryScript script = requireScript(scriptId);
        PublishResultVO result = dagValidator.validate(script);
        if (!Boolean.TRUE.equals(result.getValid())) {
            return result;
        }

        // 将同组旧版本设为非当前，当前版本设为已上架且为当前版本
        storyScriptMapper.update(null, new LambdaUpdateWrapper<StoryScript>()
                .eq(StoryScript::getScriptGroupId, script.getScriptGroupId())
                .ne(StoryScript::getScriptId, scriptId)
                .set(StoryScript::getIsCurrent, 0)
        );
        script.setStatus(STATUS_PUBLISHED);
        script.setIsCurrent(1);
        script.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        storyScriptMapper.updateById(script);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void unpublishScript(Long scriptId) {
        StoryScript script = requireScript(scriptId);
        if (Integer.valueOf(1).equals(script.getIsFreeTrial()) && Integer.valueOf(STATUS_PUBLISHED).equals(script.getStatus())) {
            Long otherTrialCount = storyScriptMapper.selectCount(
                    new LambdaQueryWrapper<StoryScript>()
                            .eq(StoryScript::getStatus, STATUS_PUBLISHED)
                            .eq(StoryScript::getIsFreeTrial, 1)
                            .ne(StoryScript::getScriptId, scriptId)
            );
            if (otherTrialCount == null || otherTrialCount == 0) {
                throw new BusinessException(ErrorCode.PUBLISH_DAG_INVALID, "平台至少需保留 1 个已上架试玩剧本");
            }
        }
        script.setStatus(STATUS_OFFLINE);
        script.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        storyScriptMapper.updateById(script);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDraftScript(Long scriptId) {
        StoryScript script = requireScript(scriptId);
        if (!Integer.valueOf(STATUS_DRAFT).equals(script.getStatus())) {
            throw new BusinessException(ErrorCode.SCRIPT_ALREADY_PUBLISHED, "仅允许删除草稿版本");
        }
        List<ScriptNode> nodes = scriptNodeMapper.selectList(
                new LambdaQueryWrapper<ScriptNode>().eq(ScriptNode::getScriptId, scriptId)
        );
        if (!nodes.isEmpty()) {
            Set<Long> nodeIds = nodes.stream().map(ScriptNode::getNodeId).collect(Collectors.toSet());
            optionMapper.delete(new LambdaQueryWrapper<NodeOption>().in(NodeOption::getNodeId, nodeIds));
            answerConfigMapper.delete(new LambdaQueryWrapper<NodeAnswerConfig>().in(NodeAnswerConfig::getNodeId, nodeIds));
            mediaRelMapper.delete(new LambdaQueryWrapper<NodeMediaRel>().in(NodeMediaRel::getNodeId, nodeIds));
            scriptNodeMapper.delete(new LambdaQueryWrapper<ScriptNode>().eq(ScriptNode::getScriptId, scriptId));
        }
        storyScriptMapper.deleteById(scriptId);
    }

    public List<AdminNodeVO> listNodes(Long scriptId) {
        requireScript(scriptId);
        List<ScriptNode> nodes = scriptNodeMapper.selectList(
                new LambdaQueryWrapper<ScriptNode>()
                        .eq(ScriptNode::getScriptId, scriptId)
                        .orderByAsc(ScriptNode::getSortOrder)
                        .orderByAsc(ScriptNode::getNodeId)
        );
        if (nodes.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> nodeIds = nodes.stream().map(ScriptNode::getNodeId).collect(Collectors.toSet());
        Map<Long, List<NodeOption>> optionsMap = optionMapper.selectList(
                new LambdaQueryWrapper<NodeOption>()
                        .in(NodeOption::getNodeId, nodeIds)
                        .orderByAsc(NodeOption::getSortOrder)
        ).stream().collect(Collectors.groupingBy(NodeOption::getNodeId));

        Map<Long, NodeAnswerConfig> answerMap = answerConfigMapper.selectList(
                new LambdaQueryWrapper<NodeAnswerConfig>().in(NodeAnswerConfig::getNodeId, nodeIds)
        ).stream().collect(Collectors.toMap(NodeAnswerConfig::getNodeId, a -> a, (a, b) -> a));

        List<NodeMediaRel> rels = mediaRelMapper.selectList(
                new LambdaQueryWrapper<NodeMediaRel>()
                        .in(NodeMediaRel::getNodeId, nodeIds)
                        .orderByAsc(NodeMediaRel::getRelId)
        );
        Map<Long, MediaAsset> assetMap = rels.isEmpty() ? Collections.emptyMap()
                : mediaAssetMapper.selectBatchIds(rels.stream().map(NodeMediaRel::getAssetId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(MediaAsset::getAssetId, a -> a, (a, b) -> a));
        Map<Long, List<NodeMediaRel>> mediaMap = rels.stream().collect(Collectors.groupingBy(NodeMediaRel::getNodeId));

        return nodes.stream().map(n -> toAdminNodeVO(n, optionsMap, answerMap, mediaMap, assetMap)).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminNodeVO createNode(Long scriptId, AdminNodeSaveRequest req) {
        StoryScript script = requireScript(scriptId);
        requireDraft(script);

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        ScriptNode node = new ScriptNode();
        node.setScriptId(scriptId);
        node.setNodeType(req.getNodeType().trim().toUpperCase());
        node.setSpeakerName(req.getSpeakerName());
        node.setContent(req.getContent());
        node.setQuestionType(req.getQuestionType() == null ? null : req.getQuestionType().trim().toUpperCase());
        node.setDefaultNextNodeId(req.getDefaultNextNodeId());
        node.setCounterfactualNodeId(req.getCounterfactualNodeId());
        node.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        node.setCreatedAt(now);
        node.setUpdatedAt(now);
        scriptNodeMapper.insert(node);
        return toAdminNodeVO(node, Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminNodeVO updateNode(Long nodeId, AdminNodeSaveRequest req) {
        ScriptNode node = requireNode(nodeId);
        StoryScript script = requireScript(node.getScriptId());
        if (Integer.valueOf(STATUS_PUBLISHED).equals(script.getStatus())) {
            // 已上架版本仅允许热改文案与说话人，改结构直接 40005
            boolean structureChanged = !Objects.equals(node.getNodeType(), req.getNodeType().trim().toUpperCase())
                    || !Objects.equals(node.getQuestionType(), req.getQuestionType())
                    || !Objects.equals(node.getDefaultNextNodeId(), req.getDefaultNextNodeId())
                    || !Objects.equals(node.getCounterfactualNodeId(), req.getCounterfactualNodeId());
            if (structureChanged) {
                throw new BusinessException(ErrorCode.SCRIPT_ALREADY_PUBLISHED);
            }
            node.setSpeakerName(req.getSpeakerName());
            node.setContent(req.getContent());
        } else {
            node.setNodeType(req.getNodeType().trim().toUpperCase());
            node.setSpeakerName(req.getSpeakerName());
            node.setContent(req.getContent());
            node.setQuestionType(req.getQuestionType() == null ? null : req.getQuestionType().trim().toUpperCase());
            node.setDefaultNextNodeId(req.getDefaultNextNodeId());
            node.setCounterfactualNodeId(req.getCounterfactualNodeId());
            if (req.getSortOrder() != null) {
                node.setSortOrder(req.getSortOrder());
            }
        }
        node.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        scriptNodeMapper.updateById(node);
        return listNodes(node.getScriptId()).stream()
                .filter(v -> v.getNodeId().equals(nodeId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteNode(Long nodeId) {
        ScriptNode node = requireNode(nodeId);
        requireDraft(requireScript(node.getScriptId()));
        optionMapper.delete(new LambdaQueryWrapper<NodeOption>().eq(NodeOption::getNodeId, nodeId));
        answerConfigMapper.delete(new LambdaQueryWrapper<NodeAnswerConfig>().eq(NodeAnswerConfig::getNodeId, nodeId));
        mediaRelMapper.delete(new LambdaQueryWrapper<NodeMediaRel>().eq(NodeMediaRel::getNodeId, nodeId));
        scriptNodeMapper.deleteById(nodeId);
    }

    @Transactional(rollbackFor = Exception.class)
    public NodeOption createOption(Long nodeId, AdminOptionSaveRequest req) {
        ScriptNode node = requireNode(nodeId);
        requireDraft(requireScript(node.getScriptId()));

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        NodeOption opt = new NodeOption();
        opt.setNodeId(nodeId);
        opt.setOptionKey(req.getOptionKey().trim().toUpperCase());
        opt.setOptionText(req.getOptionText());
        opt.setTargetNodeId(req.getTargetNodeId());
        opt.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        opt.setCreatedAt(now);
        opt.setUpdatedAt(now);
        optionMapper.insert(opt);
        return opt;
    }

    @Transactional(rollbackFor = Exception.class)
    public NodeOption updateOption(Long optionId, AdminOptionSaveRequest req) {
        NodeOption opt = optionMapper.selectById(optionId);
        if (opt == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "选项不存在");
        }
        ScriptNode node = requireNode(opt.getNodeId());
        requireDraft(requireScript(node.getScriptId()));

        opt.setOptionKey(req.getOptionKey().trim().toUpperCase());
        opt.setOptionText(req.getOptionText());
        opt.setTargetNodeId(req.getTargetNodeId());
        if (req.getSortOrder() != null) {
            opt.setSortOrder(req.getSortOrder());
        }
        opt.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        optionMapper.updateById(opt);
        return opt;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteOption(Long optionId) {
        NodeOption opt = optionMapper.selectById(optionId);
        if (opt == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "选项不存在");
        }
        ScriptNode node = requireNode(opt.getNodeId());
        requireDraft(requireScript(node.getScriptId()));
        optionMapper.deleteById(optionId);
    }

    @Transactional(rollbackFor = Exception.class)
    public NodeAnswerConfig saveAnswerConfig(Long nodeId, AdminAnswerConfigRequest req) {
        ScriptNode node = requireNode(nodeId);
        requireDraft(requireScript(node.getScriptId()));

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        NodeAnswerConfig existing = answerConfigMapper.selectOne(
                new LambdaQueryWrapper<NodeAnswerConfig>().eq(NodeAnswerConfig::getNodeId, nodeId)
        );
        if (existing == null) {
            NodeAnswerConfig cfg = new NodeAnswerConfig();
            cfg.setNodeId(nodeId);
            cfg.setAnswerConfigJson(req.getAnswerConfigJson());
            cfg.setAnswerAliasesJson(req.getAnswerAliasesJson());
            cfg.setMoralePenalty(req.getMoralePenalty() != null ? req.getMoralePenalty() : 1);
            cfg.setHistoricalAnalysis(req.getHistoricalAnalysis());
            cfg.setCreatedAt(now);
            cfg.setUpdatedAt(now);
            answerConfigMapper.insert(cfg);
            return cfg;
        }
        existing.setAnswerConfigJson(req.getAnswerConfigJson());
        existing.setAnswerAliasesJson(req.getAnswerAliasesJson());
        existing.setMoralePenalty(req.getMoralePenalty() != null ? req.getMoralePenalty() : 1);
        existing.setHistoricalAnalysis(req.getHistoricalAnalysis());
        existing.setUpdatedAt(now);
        answerConfigMapper.updateById(existing);
        return existing;
    }

    @Transactional(rollbackFor = Exception.class)
    public void bindNodeMedia(Long nodeId, AdminNodeMediaRequest req) {
        requireNode(nodeId);
        mediaRelMapper.delete(new LambdaQueryWrapper<NodeMediaRel>().eq(NodeMediaRel::getNodeId, nodeId));
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        for (AdminNodeMediaRequest.MediaSlotItem item : req.getItems()) {
            if (mediaAssetMapper.selectById(item.getAssetId()) == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "素材不存在: " + item.getAssetId());
            }
            NodeMediaRel rel = new NodeMediaRel();
            rel.setNodeId(nodeId);
            rel.setAssetId(item.getAssetId());
            rel.setUsageSlot(item.getUsageSlot().trim().toUpperCase());
            rel.setCreatedAt(now);
            mediaRelMapper.insert(rel);
        }
    }

    private void copyScriptGraph(Long sourceScriptId, Long targetScriptId, LocalDateTime now) {
        List<ScriptNode> sourceNodes = scriptNodeMapper.selectList(
                new LambdaQueryWrapper<ScriptNode>().eq(ScriptNode::getScriptId, sourceScriptId)
        );
        if (sourceNodes.isEmpty()) {
            return;
        }
        Map<Long, Long> nodeIdMap = new HashMap<>();
        for (ScriptNode src : sourceNodes) {
            ScriptNode copy = new ScriptNode();
            copy.setScriptId(targetScriptId);
            copy.setNodeType(src.getNodeType());
            copy.setSpeakerName(src.getSpeakerName());
            copy.setContent(src.getContent());
            copy.setQuestionType(src.getQuestionType());
            copy.setSortOrder(src.getSortOrder());
            copy.setCreatedAt(now);
            copy.setUpdatedAt(now);
            scriptNodeMapper.insert(copy);
            nodeIdMap.put(src.getNodeId(), copy.getNodeId());
        }

        for (ScriptNode src : sourceNodes) {
            Long newNodeId = nodeIdMap.get(src.getNodeId());
            Long mappedNextId = src.getDefaultNextNodeId() == null ? null : nodeIdMap.get(src.getDefaultNextNodeId());
            Long mappedCfId = src.getCounterfactualNodeId() == null ? null : nodeIdMap.get(src.getCounterfactualNodeId());
            if (mappedNextId != null || mappedCfId != null) {
                ScriptNode update = new ScriptNode();
                update.setNodeId(newNodeId);
                update.setDefaultNextNodeId(mappedNextId);
                update.setCounterfactualNodeId(mappedCfId);
                scriptNodeMapper.updateById(update);
            }

            List<NodeOption> opts = optionMapper.selectList(
                    new LambdaQueryWrapper<NodeOption>().eq(NodeOption::getNodeId, src.getNodeId())
            );
            for (NodeOption opt : opts) {
                NodeOption copyOpt = new NodeOption();
                copyOpt.setNodeId(newNodeId);
                copyOpt.setOptionKey(opt.getOptionKey());
                copyOpt.setOptionText(opt.getOptionText());
                copyOpt.setTargetNodeId(opt.getTargetNodeId() == null ? null : nodeIdMap.get(opt.getTargetNodeId()));
                copyOpt.setSortOrder(opt.getSortOrder());
                copyOpt.setCreatedAt(now);
                copyOpt.setUpdatedAt(now);
                optionMapper.insert(copyOpt);
            }

            NodeAnswerConfig cfg = answerConfigMapper.selectOne(
                    new LambdaQueryWrapper<NodeAnswerConfig>().eq(NodeAnswerConfig::getNodeId, src.getNodeId())
            );
            if (cfg != null) {
                NodeAnswerConfig copyCfg = new NodeAnswerConfig();
                copyCfg.setNodeId(newNodeId);
                copyCfg.setAnswerConfigJson(cfg.getAnswerConfigJson());
                copyCfg.setAnswerAliasesJson(cfg.getAnswerAliasesJson());
                copyCfg.setMoralePenalty(cfg.getMoralePenalty());
                copyCfg.setHistoricalAnalysis(cfg.getHistoricalAnalysis());
                copyCfg.setCreatedAt(now);
                copyCfg.setUpdatedAt(now);
                answerConfigMapper.insert(copyCfg);
            }

            List<NodeMediaRel> rels = mediaRelMapper.selectList(
                    new LambdaQueryWrapper<NodeMediaRel>().eq(NodeMediaRel::getNodeId, src.getNodeId())
            );
            for (NodeMediaRel rel : rels) {
                NodeMediaRel copyRel = new NodeMediaRel();
                copyRel.setNodeId(newNodeId);
                copyRel.setAssetId(rel.getAssetId());
                copyRel.setUsageSlot(rel.getUsageSlot());
                copyRel.setCreatedAt(now);
                mediaRelMapper.insert(copyRel);
            }
        }
    }

    private StoryScript requireScript(Long scriptId) {
        StoryScript script = storyScriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "剧本不存在");
        }
        return script;
    }

    private ScriptNode requireNode(Long nodeId) {
        ScriptNode node = scriptNodeMapper.selectById(nodeId);
        if (node == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "节点不存在");
        }
        return node;
    }

    private void requireDraft(StoryScript script) {
        if (!Integer.valueOf(STATUS_DRAFT).equals(script.getStatus())) {
            throw new BusinessException(ErrorCode.SCRIPT_ALREADY_PUBLISHED);
        }
    }

    private void applySaveRequest(StoryScript script, AdminScriptSaveRequest req) {
        script.setChapterId(req.getChapterId());
        script.setTitle(req.getTitle().trim());
        script.setSortOrder(req.getSortOrder());
        script.setSummary(req.getSummary());
        script.setEraBackground(req.getEraBackground());
        script.setRoleBriefing(req.getRoleBriefing());
        script.setTaskGoal(req.getTaskGoal());
        script.setEstimatedMinutes(req.getEstimatedMinutes() != null ? req.getEstimatedMinutes() : 5);
        script.setInitMorale(req.getInitMorale() != null ? req.getInitMorale() : 3);
        script.setIsFreeTrial(Boolean.TRUE.equals(req.getIsFreeTrial()) ? 1 : 0);
        script.setRewardRelicId(req.getRewardRelicId());
        script.setFirstClearSpark(req.getFirstClearSpark() != null ? req.getFirstClearSpark() : 100);
        script.setPerfectClearSpark(req.getPerfectClearSpark() != null ? req.getPerfectClearSpark() : 20);
        script.setClosingQuote(req.getClosingQuote());
    }

    private AdminNodeVO toAdminNodeVO(ScriptNode node,
                                      Map<Long, List<NodeOption>> optionsMap,
                                      Map<Long, NodeAnswerConfig> answerMap,
                                      Map<Long, List<NodeMediaRel>> mediaMap,
                                      Map<Long, MediaAsset> assetMap) {
        List<AdminNodeVO.AdminOptionVO> optionVOs = optionsMap.getOrDefault(node.getNodeId(), Collections.emptyList())
                .stream()
                .map(o -> AdminNodeVO.AdminOptionVO.builder()
                        .optionId(o.getOptionId())
                        .optionKey(o.getOptionKey())
                        .optionText(o.getOptionText())
                        .targetNodeId(o.getTargetNodeId())
                        .sortOrder(o.getSortOrder())
                        .build())
                .toList();

        NodeAnswerConfig cfg = answerMap.get(node.getNodeId());
        AdminNodeVO.AdminAnswerConfigVO answerVO = cfg == null ? null : AdminNodeVO.AdminAnswerConfigVO.builder()
                .answerId(cfg.getAnswerId())
                .answerConfigJson(cfg.getAnswerConfigJson())
                .answerAliasesJson(cfg.getAnswerAliasesJson())
                .moralePenalty(cfg.getMoralePenalty())
                .historicalAnalysis(cfg.getHistoricalAnalysis())
                .build();

        List<AdminNodeVO.AdminNodeMediaVO> mediaVOs = mediaMap.getOrDefault(node.getNodeId(), Collections.emptyList())
                .stream()
                .map(r -> {
                    MediaAsset asset = assetMap.get(r.getAssetId());
                    return AdminNodeVO.AdminNodeMediaVO.builder()
                            .relId(r.getRelId())
                            .assetId(r.getAssetId())
                            .assetName(asset == null ? "" : asset.getAssetName())
                            .assetType(asset == null ? "" : asset.getAssetType())
                            .usageSlot(r.getUsageSlot())
                            .ossUrl(asset == null ? "" : asset.getOssUrl())
                            .sortOrder(0)
                            .build();
                })
                .toList();

        return AdminNodeVO.builder()
                .nodeId(node.getNodeId())
                .scriptId(node.getScriptId())
                .nodeType(node.getNodeType())
                .speakerName(node.getSpeakerName())
                .content(node.getContent())
                .questionType(node.getQuestionType())
                .defaultNextNodeId(node.getDefaultNextNodeId())
                .counterfactualNodeId(node.getCounterfactualNodeId())
                .sortOrder(node.getSortOrder())
                .options(optionVOs)
                .answerConfig(answerVO)
                .media(mediaVOs)
                .build();
    }
}
