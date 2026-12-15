package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 排序题判分策略：序列长度与顺序必须完全一致。
 */
@Component
public class SortOrderJudgeStrategy implements AnswerJudgeStrategy {

    private final ObjectMapper objectMapper;

    public SortOrderJudgeStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String questionType() {
        return "SORT";
    }

    @Override
    public boolean judge(AnswerRequest.AnswerPayload submitted, NodeAnswerConfig answerConfig) {
        if (submitted == null || CollectionUtils.isEmpty(submitted.getOrderedOptionKeys())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "排序题必须提供 orderedOptionKeys");
        }
        List<String> actual = submitted.getOrderedOptionKeys().stream()
                .filter(StringUtils::hasText)
                .map(s -> s.trim().toUpperCase())
                .toList();
        List<String> expected = extractOrder(answerConfig.getAnswerConfigJson());
        return !expected.isEmpty() && expected.equals(actual);
    }

    private List<String> extractOrder(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode arr = root.has("orderedOptionKeys") ? root.get("orderedOptionKeys")
                    : (root.has("correctOrder") ? root.get("correctOrder") : root.get("correctOptionKeys"));
            List<String> result = new ArrayList<>();
            if (arr != null && arr.isArray()) {
                for (JsonNode n : arr) {
                    if (n.isTextual() && StringUtils.hasText(n.asText())) {
                        result.add(n.asText().trim().toUpperCase());
                    }
                }
            }
            return result;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "答案配置解析失败");
        }
    }
}
