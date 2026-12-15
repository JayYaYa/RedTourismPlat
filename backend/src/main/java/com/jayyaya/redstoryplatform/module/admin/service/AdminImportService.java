package com.jayyaya.redstoryplatform.module.admin.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.read.listener.ReadListener;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.admin.vo.ImportResultVO;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeMediaRel;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import lombok.Data;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台剧本节点批量导入服务（支持 .json / .xlsx，≤ 5MB，仅作用于草稿版本）。
 */
@Service
public class AdminImportService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> VALID_NODE_TYPES = Set.of("START", "STORY", "CLUE", "QUIZ", "COUNTERFACTUAL", "ENDING");
    private static final Set<String> VALID_QUESTION_TYPES = Set.of("SINGLE", "MULTI", "SORT", "CIPHER");
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final StoryScriptMapper storyScriptMapper;
    private final ScriptNodeMapper scriptNodeMapper;
    private final NodeOptionMapper optionMapper;
    private final NodeAnswerConfigMapper answerConfigMapper;
    private final NodeMediaRelMapper mediaRelMapper;
    private final ObjectMapper objectMapper;

    public AdminImportService(StoryScriptMapper storyScriptMapper,
                              ScriptNodeMapper scriptNodeMapper,
                              NodeOptionMapper optionMapper,
                              NodeAnswerConfigMapper answerConfigMapper,
                              NodeMediaRelMapper mediaRelMapper,
                              ObjectMapper objectMapper) {
        this.storyScriptMapper = storyScriptMapper;
        this.scriptNodeMapper = scriptNodeMapper;
        this.optionMapper = optionMapper;
        this.answerConfigMapper = answerConfigMapper;
        this.mediaRelMapper = mediaRelMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public ImportResultVO importScriptNodes(Long scriptId, MultipartFile file, boolean overwrite) {
        StoryScript script = storyScriptMapper.selectById(scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "剧本不存在");
        }
        if (!Integer.valueOf(AdminScriptService.STATUS_DRAFT).equals(script.getStatus())) {
            throw new BusinessException(ErrorCode.SCRIPT_ALREADY_PUBLISHED, "仅允许向草稿版本导入");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "导入文件不能为空");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "导入文件大小不能超过 5MB");
        }

        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        List<ImportRow> rows;
        try {
            if (filename.endsWith(".json")) {
                rows = objectMapper.readValue(file.getInputStream(), new TypeReference<>() {});
            } else if (filename.endsWith(".xlsx")) {
                rows = parseExcel(file);
            } else {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "仅支持 .json 或 .xlsx 格式");
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.IMPORT_VALIDATION_FAILED, "解析导入文件失败: " + ex.getMessage());
        }

        if (rows == null || rows.isEmpty()) {
            return ImportResultVO.builder()
                    .success(false)
                    .total(0)
                    .succeeded(0)
                    .failed(0)
                    .rowErrors(List.of(new ImportResultVO.RowError(0, "file", "导入数据为空")))
                    .build();
        }

        List<ImportResultVO.RowError> errors = new ArrayList<>();
        Set<Long> existingNodeIds = scriptNodeMapper.selectList(
                new LambdaQueryWrapper<ScriptNode>().eq(ScriptNode::getScriptId, scriptId)
        ).stream().map(ScriptNode::getNodeId).collect(Collectors.toSet());

        Set<Long> seenImportIds = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 1;
            ImportRow row = rows.get(i);
            if (row.getScriptId() != null && !row.getScriptId().equals(scriptId)) {
                errors.add(new ImportResultVO.RowError(rowNum, "scriptId", "剧本 ID 不匹配"));
            }
            String nodeType = row.getNodeType() == null ? "" : row.getNodeType().trim().toUpperCase();
            if (!VALID_NODE_TYPES.contains(nodeType)) {
                errors.add(new ImportResultVO.RowError(rowNum, "nodeType", "节点类型非法"));
            }
            if (!StringUtils.hasText(row.getContent())) {
                errors.add(new ImportResultVO.RowError(rowNum, "content", "题干/对话内容不能为空"));
            }
            if (row.getNodeId() != null) {
                if (!seenImportIds.add(row.getNodeId())) {
                    errors.add(new ImportResultVO.RowError(rowNum, "nodeId", "导入文件中存在重复节点 ID"));
                }
                if (!overwrite && existingNodeIds.contains(row.getNodeId())) {
                    errors.add(new ImportResultVO.RowError(rowNum, "nodeId", "节点 ID 已存在，默认拒绝覆盖"));
                }
            }
            if ("QUIZ".equals(nodeType)) {
                String qType = row.getQuestionType() == null ? "" : row.getQuestionType().trim().toUpperCase();
                if (!VALID_QUESTION_TYPES.contains(qType)) {
                    errors.add(new ImportResultVO.RowError(rowNum, "questionType", "QUIZ 题型非法"));
                }
                if (!StringUtils.hasText(row.getAnswerConfigJson())) {
                    errors.add(new ImportResultVO.RowError(rowNum, "answerConfigJson", "QUIZ 缺少正确答案配置"));
                }
            }
        }

        if (!errors.isEmpty()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ImportResultVO.builder()
                    .success(false)
                    .total(rows.size())
                    .succeeded(0)
                    .failed(errors.size())
                    .rowErrors(errors)
                    .build();
        }

        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        if (overwrite) {
            Set<Long> overwriteIds = rows.stream()
                    .map(ImportRow::getNodeId)
                    .filter(id -> id != null && existingNodeIds.contains(id))
                    .collect(Collectors.toSet());
            if (!overwriteIds.isEmpty()) {
                optionMapper.delete(new LambdaQueryWrapper<NodeOption>().in(NodeOption::getNodeId, overwriteIds));
                answerConfigMapper.delete(new LambdaQueryWrapper<NodeAnswerConfig>().in(NodeAnswerConfig::getNodeId, overwriteIds));
                mediaRelMapper.delete(new LambdaQueryWrapper<NodeMediaRel>().in(NodeMediaRel::getNodeId, overwriteIds));
                scriptNodeMapper.deleteBatchIds(overwriteIds);
            }
        }

        Map<Long, ScriptNode> insertedByRefId = new HashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            ImportRow row = rows.get(i);
            ScriptNode node = new ScriptNode();
            if (row.getNodeId() != null) {
                node.setNodeId(row.getNodeId());
            }
            node.setScriptId(scriptId);
            node.setNodeType(row.getNodeType().trim().toUpperCase());
            node.setSpeakerName(row.getSpeakerName());
            node.setContent(row.getContent());
            node.setQuestionType(StringUtils.hasText(row.getQuestionType()) ? row.getQuestionType().trim().toUpperCase() : null);
            node.setDefaultNextNodeId(row.getNextNodeId());
            node.setCounterfactualNodeId(row.getCounterfactualNodeId());
            node.setSortOrder(row.getSortOrder() != null ? row.getSortOrder() : (i + 1));
            node.setCreatedAt(now);
            node.setUpdatedAt(now);
            scriptNodeMapper.insert(node);
            insertedByRefId.put(node.getNodeId(), node);

            if (row.getOptions() != null && !row.getOptions().isEmpty()) {
                for (int j = 0; j < row.getOptions().size(); j++) {
                    ImportOption optRow = row.getOptions().get(j);
                    NodeOption opt = new NodeOption();
                    opt.setNodeId(node.getNodeId());
                    opt.setOptionKey(optRow.getOptionKey().trim().toUpperCase());
                    opt.setOptionText(optRow.getOptionText());
                    opt.setTargetNodeId(optRow.getTargetNodeId());
                    opt.setSortOrder(optRow.getSortOrder() != null ? optRow.getSortOrder() : (j + 1));
                    opt.setCreatedAt(now);
                    opt.setUpdatedAt(now);
                    optionMapper.insert(opt);
                }
            }

            if (StringUtils.hasText(row.getAnswerConfigJson())) {
                NodeAnswerConfig cfg = new NodeAnswerConfig();
                cfg.setNodeId(node.getNodeId());
                cfg.setAnswerConfigJson(row.getAnswerConfigJson());
                cfg.setAnswerAliasesJson(row.getAnswerAliasesJson());
                cfg.setMoralePenalty(row.getMoralePenalty() != null ? row.getMoralePenalty() : 1);
                cfg.setHistoricalAnalysis(row.getHistoricalAnalysis());
                cfg.setCreatedAt(now);
                cfg.setUpdatedAt(now);
                answerConfigMapper.insert(cfg);
            }
        }

        return ImportResultVO.builder()
                .success(true)
                .total(rows.size())
                .succeeded(rows.size())
                .failed(0)
                .rowErrors(List.of())
                .build();
    }

    private List<ImportRow> parseExcel(MultipartFile file) throws IOException {
        List<ImportRow> rows = new ArrayList<>();
        EasyExcel.read(file.getInputStream(), ImportRow.class, new ReadListener<ImportRow>() {
            @Override
            public void invoke(ImportRow data, AnalysisContext context) {
                rows.add(data);
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        }).sheet().doRead();
        return rows;
    }

    @Data
    public static class ImportRow {
        private Long scriptId;
        private Long nodeId;
        private String nodeType;
        private String speakerName;
        private String content;
        private String questionType;
        private Long nextNodeId;
        private Long counterfactualNodeId;
        private Integer sortOrder;
        private List<ImportOption> options;
        private String answerConfigJson;
        private String answerAliasesJson;
        private Integer moralePenalty;
        private String historicalAnalysis;
    }

    @Data
    public static class ImportOption {
        private String optionKey;
        private String optionText;
        private Long targetNodeId;
        private Integer sortOrder;
    }
}
