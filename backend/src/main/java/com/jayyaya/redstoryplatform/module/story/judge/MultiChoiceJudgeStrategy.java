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

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 多选题判分策略：选项集合必须完全一致，部分正确判错。
 */
@Component
public class MultiChoiceJudgeStrategy implements AnswerJudgeStrategy {

    private final ObjectMapper objectMapper;

    public MultiChoiceJudgeStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String questionType() {
        return "MULTI";
    }

    @Override
    public boolean judge(AnswerRequest.AnswerPayload submitted, NodeAnswerConfig answerConfig) {
        if (submitted == null || CollectionUtils.isEmpty(submitted.getOptionKeys())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "多选题必须提供 optionKeys");
        }
        Set<String> actual = submitted.getOptionKeys().stream()
                .filter(StringUtils::hasText)
                .map(s -> s.trim().toUpperCase())
                .collect(Collectors.toSet());
        Set<String> expected = extractKeySet(answerConfig.getAnswerConfigJson());
        return !expected.isEmpty() && expected.equals(actual);
    }

    private Set<String> extractKeySet(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            Set<String> result = new HashSet<>();
            if (root.has("correctOptionKeys") && root.get("correctOptionKeys").isArray()) {
                for (JsonNode n : root.get("correctOptionKeys")) {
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
