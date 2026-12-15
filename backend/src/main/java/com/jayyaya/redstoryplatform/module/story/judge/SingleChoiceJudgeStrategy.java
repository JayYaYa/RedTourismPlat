package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 单选题判分策略。
 */
@Component
public class SingleChoiceJudgeStrategy implements AnswerJudgeStrategy {

    private final ObjectMapper objectMapper;

    public SingleChoiceJudgeStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String questionType() {
        return "SINGLE";
    }

    @Override
    public boolean judge(AnswerRequest.AnswerPayload submitted, NodeAnswerConfig answerConfig) {
        if (submitted == null || !StringUtils.hasText(submitted.getOptionKey())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单选题必须提供 optionKey");
        }
        List<String> expected = extractKeys(answerConfig.getAnswerConfigJson());
        if (expected.size() != 1) {
            return false;
        }
        return expected.get(0).equalsIgnoreCase(submitted.getOptionKey().trim());
    }

    private List<String> extractKeys(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            List<String> result = new ArrayList<>();
            if (root.has("correctOptionKeys") && root.get("correctOptionKeys").isArray()) {
                for (JsonNode n : root.get("correctOptionKeys")) {
                    if (n.isTextual() && StringUtils.hasText(n.asText())) {
                        result.add(n.asText().trim());
                    }
                }
            } else if (root.has("correctOptionKey") && root.get("correctOptionKey").isTextual()) {
                result.add(root.get("correctOptionKey").asText().trim());
            }
            return result;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "答案配置解析失败");
        }
    }
}
