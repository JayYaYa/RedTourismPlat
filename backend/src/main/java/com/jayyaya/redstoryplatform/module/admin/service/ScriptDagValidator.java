package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.module.admin.vo.PublishResultVO;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeMediaRel;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 剧本发布前 DAG 连通性与业务规则校验器（对齐接口文档 6.2 节 7 条规则）。
 */
@Component
public class ScriptDagValidator {

    private final ScriptNodeMapper scriptNodeMapper;
    private final NodeOptionMapper optionMapper;
    private final NodeAnswerConfigMapper answerConfigMapper;
    private final NodeMediaRelMapper mediaRelMapper;
    private final MediaAssetMapper mediaAssetMapper;
    private final CulturalRelicMapper culturalRelicMapper;
    private final StoryScriptMapper storyScriptMapper;
    private final ObjectMapper objectMapper;

    public ScriptDagValidator(ScriptNodeMapper scriptNodeMapper,
                              NodeOptionMapper optionMapper,
                              NodeAnswerConfigMapper answerConfigMapper,
                              NodeMediaRelMapper mediaRelMapper,
                              MediaAssetMapper mediaAssetMapper,
                              CulturalRelicMapper culturalRelicMapper,
                              StoryScriptMapper storyScriptMapper,
                              ObjectMapper objectMapper) {
        this.scriptNodeMapper = scriptNodeMapper;
        this.optionMapper = optionMapper;
        this.answerConfigMapper = answerConfigMapper;
        this.mediaRelMapper = mediaRelMapper;
        this.mediaAssetMapper = mediaAssetMapper;
        this.culturalRelicMapper = culturalRelicMapper;
        this.storyScriptMapper = storyScriptMapper;
        this.objectMapper = objectMapper;
    }

    public PublishResultVO validate(StoryScript script) {
        List<PublishResultVO.ValidationError> errors = new ArrayList<>();

        // 校验奖励信物与同章节序号唯一性
        validateScriptMetadata(script, errors);

        List<ScriptNode> nodes = scriptNodeMapper.selectList(
                new LambdaQueryWrapper<ScriptNode>().eq(ScriptNode::getScriptId, script.getScriptId())
        );
        if (nodes.isEmpty()) {
            errors.add(new PublishResultVO.ValidationError(null, "nodes", "剧本至少需要包含 START 与 ENDING 节点"));
            return new PublishResultVO(false, errors);
        }

        Map<Long, ScriptNode> nodeMap = nodes.stream()
                .collect(Collectors.toMap(ScriptNode::getNodeId, n -> n));
        Set<Long> nodeIds = nodeMap.keySet();

        List<ScriptNode> startNodes = nodes.stream().filter(n -> "START".equals(n.getNodeType())).toList();
        List<ScriptNode> endingNodes = nodes.stream().filter(n -> "ENDING".equals(n.getNodeType())).toList();
        if (startNodes.size() != 1) {
            errors.add(new PublishResultVO.ValidationError(null, "nodeType", "必须存在唯一 START 节点"));
        }
        if (endingNodes.isEmpty()) {
            errors.add(new PublishResultVO.ValidationError(null, "nodeType", "至少需要 1 个 ENDING 节点"));
        }

        Map<Long, List<NodeOption>> optionsByNode = loadOptionsByNode(nodeIds);
        Map<Long, NodeAnswerConfig> answerByNode = loadAnswerByNode(nodeIds);
        validateMediaRefs(nodeIds, errors);

        // 构建全图有向边与去除受控回环后的 DAG 边
        Map<Long, Set<Long>> fullAdj = new HashMap<>();
        Map<Long, Set<Long>> dagAdj = new HashMap<>();
        for (Long id : nodeIds) {
            fullAdj.put(id, new HashSet<>());
            dagAdj.put(id, new HashSet<>());
        }

        for (ScriptNode node : nodes) {
            String type = node.getNodeType();
            Long nid = node.getNodeId();
            if ("START".equals(type) || "STORY".equals(type) || "CLUE".equals(type)) {
                validateNextNodeRef(nid, "defaultNextNodeId", node.getDefaultNextNodeId(), nodeMap, errors);
                if (node.getDefaultNextNodeId() != null && nodeMap.containsKey(node.getDefaultNextNodeId())) {
                    fullAdj.get(nid).add(node.getDefaultNextNodeId());
                    dagAdj.get(nid).add(node.getDefaultNextNodeId());
                }
            } else if ("COUNTERFACTUAL".equals(type)) {
                validateNextNodeRef(nid, "defaultNextNodeId", node.getDefaultNextNodeId(), nodeMap, errors);
                if (node.getDefaultNextNodeId() != null && nodeMap.containsKey(node.getDefaultNextNodeId())) {
                    fullAdj.get(nid).add(node.getDefaultNextNodeId());
                    // COUNTERFACTUAL -> QUIZ 属于受控回环，不加入 dagAdj，但若指向非 QUIZ 则加入 dagAdj 检测非法环路
                    ScriptNode target = nodeMap.get(node.getDefaultNextNodeId());
                    if (!"QUIZ".equals(target.getNodeType())) {
                        dagAdj.get(nid).add(node.getDefaultNextNodeId());
                    }
                }
            } else if ("QUIZ".equals(type)) {
                validateQuizNode(node, optionsByNode.getOrDefault(nid, Collections.emptyList()),
                        answerByNode.get(nid), nodeMap, fullAdj, dagAdj, errors);
            }
        }

        // 连通性与死胡同校验
        if (startNodes.size() == 1 && !endingNodes.isEmpty()) {
            Long startId = startNodes.get(0).getNodeId();
            Set<Long> reachableFromStart = bfs(startId, fullAdj);
            for (ScriptNode n : nodes) {
                if (!reachableFromStart.contains(n.getNodeId())) {
                    errors.add(new PublishResultVO.ValidationError(n.getNodeId(), "reachability", "节点从 START 不可达（孤儿节点）"));
                }
            }

            // 反向图判断所有节点是否能到达 ENDING
            Map<Long, Set<Long>> reverseAdj = new HashMap<>();
            for (Long id : nodeIds) {
                reverseAdj.put(id, new HashSet<>());
            }
            fullAdj.forEach((from, tos) -> tos.forEach(to -> reverseAdj.get(to).add(from)));
            Set<Long> canReachEnding = new HashSet<>();
            for (ScriptNode ending : endingNodes) {
                canReachEnding.addAll(bfs(ending.getNodeId(), reverseAdj));
            }
            for (ScriptNode n : nodes) {
                if (!canReachEnding.contains(n.getNodeId())) {
                    errors.add(new PublishResultVO.ValidationError(n.getNodeId(), "endingReachability", "节点无法到达任何 ENDING（死胡同）"));
                }
            }

            if (Integer.valueOf(1).equals(script.getIsFreeTrial())) {
                boolean trialReachable = endingNodes.stream().anyMatch(e -> reachableFromStart.contains(e.getNodeId()));
                if (!trialReachable) {
                    errors.add(new PublishResultVO.ValidationError(startId, "isFreeTrial", "试玩剧本必须从 START 可达 ENDING"));
                }
            }
        }

        // 去除受控回环后做拓扑排序检测非法环路
        detectCycleInDag(nodes, dagAdj, errors);

        return new PublishResultVO(errors.isEmpty(), errors);
    }

    private void validateScriptMetadata(StoryScript script, List<PublishResultVO.ValidationError> errors) {
        if (script.getRewardRelicId() != null) {
            CulturalRelic relic = culturalRelicMapper.selectById(script.getRewardRelicId());
            if (relic == null) {
                errors.add(new PublishResultVO.ValidationError(null, "rewardRelicId", "奖励信物不存在"));
            }
        }
        Long dupSort = storyScriptMapper.selectCount(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getChapterId, script.getChapterId())
                        .eq(StoryScript::getSortOrder, script.getSortOrder())
                        .eq(StoryScript::getIsCurrent, 1)
                        .ne(StoryScript::getScriptGroupId, script.getScriptGroupId())
        );
        if (dupSort != null && dupSort > 0) {
            errors.add(new PublishResultVO.ValidationError(null, "sortOrder", "同一历史时期内当前版本剧本序号必须唯一"));
        }
    }

    private void validateMediaRefs(Set<Long> nodeIds, List<PublishResultVO.ValidationError> errors) {
        if (nodeIds.isEmpty()) {
            return;
        }
        List<NodeMediaRel> rels = mediaRelMapper.selectList(
                new LambdaQueryWrapper<NodeMediaRel>().in(NodeMediaRel::getNodeId, nodeIds)
        );
        if (rels.isEmpty()) {
            return;
        }
        Set<Long> assetIds = rels.stream().map(NodeMediaRel::getAssetId).collect(Collectors.toSet());
        Set<Long> existingAssets = mediaAssetMapper.selectBatchIds(assetIds).stream()
                .map(a -> a.getAssetId())
                .collect(Collectors.toSet());
        for (NodeMediaRel rel : rels) {
            if (!existingAssets.contains(rel.getAssetId())) {
                errors.add(new PublishResultVO.ValidationError(rel.getNodeId(), "media", "引用的素材不存在: " + rel.getAssetId()));
            }
        }
    }

    private void validateQuizNode(ScriptNode node,
                                  List<NodeOption> options,
                                  NodeAnswerConfig answerCfg,
                                  Map<Long, ScriptNode> nodeMap,
                                  Map<Long, Set<Long>> fullAdj,
                                  Map<Long, Set<Long>> dagAdj,
                                  List<PublishResultVO.ValidationError> errors) {
        Long nid = node.getNodeId();
        String qType = node.getQuestionType() == null ? "" : node.getQuestionType().trim().toUpperCase();
        if (answerCfg == null || !StringUtils.hasText(answerCfg.getAnswerConfigJson())) {
            errors.add(new PublishResultVO.ValidationError(nid, "answerConfig", "QUIZ 节点必须配置答案"));
            return;
        }

        if ("CIPHER".equals(qType)) {
            validateCipherConfig(nid, answerCfg.getAnswerConfigJson(), errors);
            if (node.getCounterfactualNodeId() == null || !nodeMap.containsKey(node.getCounterfactualNodeId())) {
                errors.add(new PublishResultVO.ValidationError(nid, "counterfactualNodeId", "CIPHER 节点必须配置有效的错题推演节点"));
            } else {
                ScriptNode cf = nodeMap.get(node.getCounterfactualNodeId());
                if (!"COUNTERFACTUAL".equals(cf.getNodeType()) || !nid.equals(cf.getDefaultNextNodeId())) {
                    errors.add(new PublishResultVO.ValidationError(nid, "counterfactualNodeId", "错题推演节点必须回指原 QUIZ 节点"));
                }
                fullAdj.get(nid).add(cf.getNodeId());
            }
            validateNextNodeRef(nid, "defaultNextNodeId", node.getDefaultNextNodeId(), nodeMap, errors);
            if (node.getDefaultNextNodeId() != null && nodeMap.containsKey(node.getDefaultNextNodeId())) {
                fullAdj.get(nid).add(node.getDefaultNextNodeId());
                dagAdj.get(nid).add(node.getDefaultNextNodeId());
            }
            return;
        }

        // SINGLE / MULTI / SORT
        if (options.size() < 2) {
            errors.add(new PublishResultVO.ValidationError(nid, "options", "选项类 QUIZ 至少需要 2 个选项"));
        }
        Set<String> optionKeys = options.stream()
                .map(o -> o.getOptionKey().trim().toUpperCase())
                .collect(Collectors.toSet());
        Set<String> correctKeys = extractCorrectOptionKeys(nid, qType, answerCfg.getAnswerConfigJson(), optionKeys, errors);
        if (correctKeys.isEmpty()) {
            errors.add(new PublishResultVO.ValidationError(nid, "answerConfigJson", "至少需要 1 个合法的正确选项"));
        }

        for (NodeOption opt : options) {
            Long targetId = opt.getTargetNodeId();
            if (targetId == null || !nodeMap.containsKey(targetId)) {
                errors.add(new PublishResultVO.ValidationError(nid, "options", "选项 " + opt.getOptionKey() + " 跳转目标节点不存在"));
                continue;
            }
            ScriptNode target = nodeMap.get(targetId);
            fullAdj.get(nid).add(targetId);
            boolean isCorrectOption = "SORT".equals(qType) || correctKeys.contains(opt.getOptionKey().trim().toUpperCase());
            if (isCorrectOption) {
                if ("COUNTERFACTUAL".equals(target.getNodeType())) {
                    errors.add(new PublishResultVO.ValidationError(nid, "options", "正确选项不能指向 COUNTERFACTUAL 节点"));
                }
                dagAdj.get(nid).add(targetId);
            } else {
                if (!"COUNTERFACTUAL".equals(target.getNodeType()) || !nid.equals(target.getDefaultNextNodeId())) {
                    errors.add(new PublishResultVO.ValidationError(nid, "options",
                            "错误选项 " + opt.getOptionKey() + " 必须指向回指本 QUIZ 的 COUNTERFACTUAL 节点"));
                }
            }
        }

        // 多选/排序若配置了节点级 counterfactualNodeId 也校验其回指
        if (node.getCounterfactualNodeId() != null) {
            ScriptNode cf = nodeMap.get(node.getCounterfactualNodeId());
            if (cf == null || !"COUNTERFACTUAL".equals(cf.getNodeType()) || !nid.equals(cf.getDefaultNextNodeId())) {
                errors.add(new PublishResultVO.ValidationError(nid, "counterfactualNodeId", "错题推演节点必须存在且回指原 QUIZ"));
            } else {
                fullAdj.get(nid).add(cf.getNodeId());
            }
        }
        if (("MULTI".equals(qType) || "SORT".equals(qType)) && node.getDefaultNextNodeId() != null) {
            if (!nodeMap.containsKey(node.getDefaultNextNodeId())) {
                errors.add(new PublishResultVO.ValidationError(nid, "defaultNextNodeId", "目标节点不存在"));
            } else {
                fullAdj.get(nid).add(node.getDefaultNextNodeId());
                dagAdj.get(nid).add(node.getDefaultNextNodeId());
            }
        }
    }

    private void validateCipherConfig(Long nodeId, String json, List<PublishResultVO.ValidationError> errors) {
        try {
            JsonNode root = objectMapper.readTree(json);
            boolean hasAnswers = (root.has("answers") && root.get("answers").isArray() && !root.get("answers").isEmpty())
                    || (root.has("answer") && StringUtils.hasText(root.get("answer").asText()));
            if (!hasAnswers) {
                errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "CIPHER 题型必须配置标准答案"));
            }
        } catch (Exception ex) {
            errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "answerConfigJson 格式非法"));
        }
    }

    private Set<String> extractCorrectOptionKeys(Long nodeId,
                                                 String qType,
                                                 String json,
                                                 Set<String> validKeys,
                                                 List<PublishResultVO.ValidationError> errors) {
        Set<String> keys = new HashSet<>();
        try {
            JsonNode root = objectMapper.readTree(json);
            if ("SINGLE".equals(qType)) {
                if (root.has("correctOptionKey") && StringUtils.hasText(root.get("correctOptionKey").asText())) {
                    keys.add(root.get("correctOptionKey").asText().trim().toUpperCase());
                } else if (root.has("correctOptionKeys") && root.get("correctOptionKeys").isArray()) {
                    for (JsonNode k : root.get("correctOptionKeys")) {
                        keys.add(k.asText().trim().toUpperCase());
                    }
                }
                if (keys.size() != 1) {
                    errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "SINGLE 题型必须有且仅有 1 个正确选项"));
                }
            } else if ("MULTI".equals(qType)) {
                if (root.has("correctOptionKeys") && root.get("correctOptionKeys").isArray()) {
                    for (JsonNode k : root.get("correctOptionKeys")) {
                        keys.add(k.asText().trim().toUpperCase());
                    }
                }
                if (keys.isEmpty()) {
                    errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "MULTI 题型至少需要 1 个正确选项"));
                }
            } else if ("SORT".equals(qType)) {
                JsonNode arr = root.has("orderedOptionKeys") ? root.get("orderedOptionKeys")
                        : (root.has("correctOrder") ? root.get("correctOrder") : root.get("correctOptionKeys"));
                if (arr != null && arr.isArray()) {
                    for (JsonNode k : arr) {
                        keys.add(k.asText().trim().toUpperCase());
                    }
                }
                if (!keys.equals(validKeys) || validKeys.isEmpty()) {
                    errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "SORT 题型正确顺序必须完整覆盖所有选项"));
                }
            } else {
                errors.add(new PublishResultVO.ValidationError(nodeId, "questionType", "不支持的题型: " + qType));
            }
            for (String k : keys) {
                if (!validKeys.contains(k)) {
                    errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "答案中引用的选项不存在: " + k));
                }
            }
        } catch (Exception ex) {
            errors.add(new PublishResultVO.ValidationError(nodeId, "answerConfigJson", "answerConfigJson 解析失败"));
        }
        return keys;
    }

    private void validateNextNodeRef(Long nodeId,
                                     String field,
                                     Long targetId,
                                     Map<Long, ScriptNode> nodeMap,
                                     List<PublishResultVO.ValidationError> errors) {
        if (targetId == null || !nodeMap.containsKey(targetId)) {
            errors.add(new PublishResultVO.ValidationError(nodeId, field, "目标节点不存在"));
        }
    }

    private Set<Long> bfs(Long startId, Map<Long, Set<Long>> adj) {
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        visited.add(startId);
        queue.add(startId);
        while (!queue.isEmpty()) {
            Long cur = queue.poll();
            for (Long next : adj.getOrDefault(cur, Collections.emptySet())) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return visited;
    }

    private void detectCycleInDag(List<ScriptNode> nodes,
                                  Map<Long, Set<Long>> dagAdj,
                                  List<PublishResultVO.ValidationError> errors) {
        Map<Long, Integer> inDegree = new HashMap<>();
        for (ScriptNode n : nodes) {
            inDegree.put(n.getNodeId(), 0);
        }
        dagAdj.forEach((from, tos) -> tos.forEach(to -> inDegree.merge(to, 1, Integer::sum)));

        Queue<Long> queue = new ArrayDeque<>();
        inDegree.forEach((id, deg) -> {
            if (deg == 0) {
                queue.add(id);
            }
        });
        int visitedCount = 0;
        while (!queue.isEmpty()) {
            Long cur = queue.poll();
            visitedCount++;
            for (Long next : dagAdj.getOrDefault(cur, Collections.emptySet())) {
                int newDeg = inDegree.merge(next, -1, Integer::sum);
                if (newDeg == 0) {
                    queue.add(next);
                }
            }
        }
        if (visitedCount < nodes.size()) {
            for (ScriptNode n : nodes) {
                if (inDegree.getOrDefault(n.getNodeId(), 0) > 0) {
                    errors.add(new PublishResultVO.ValidationError(n.getNodeId(), "cycle", "检测到非法环路（仅允许 QUIZ ↔ COUNTERFACTUAL 受控回环）"));
                }
            }
        }
    }

    private Map<Long, List<NodeOption>> loadOptionsByNode(Set<Long> nodeIds) {
        if (nodeIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return optionMapper.selectList(
                new LambdaQueryWrapper<NodeOption>()
                        .in(NodeOption::getNodeId, nodeIds)
                        .orderByAsc(NodeOption::getSortOrder)
        ).stream().collect(Collectors.groupingBy(NodeOption::getNodeId));
    }

    private Map<Long, NodeAnswerConfig> loadAnswerByNode(Set<Long> nodeIds) {
        if (nodeIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return answerConfigMapper.selectList(
                new LambdaQueryWrapper<NodeAnswerConfig>().in(NodeAnswerConfig::getNodeId, nodeIds)
        ).stream().collect(Collectors.toMap(NodeAnswerConfig::getNodeId, a -> a, (a, b) -> a));
    }
}
