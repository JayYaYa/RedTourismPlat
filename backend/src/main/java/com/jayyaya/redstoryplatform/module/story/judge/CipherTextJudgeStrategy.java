package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 填空/破译题判分策略：忽略大小写、全半角、首尾空格，并匹配别名表。
 */
@Component
public class CipherTextJudgeStrategy implements AnswerJudgeStrategy {

    private final ObjectMapper objectMapper;

    public CipherTextJudgeStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String questionType() {
        return "CIPHER";
    }

    @Override
    public boolean judge(AnswerRequest.AnswerPayload submitted, NodeAnswerConfig answerConfig) {
        if (submitted == null || !StringUtils.hasText(submitted.getText())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "破译题必须提供 text");
        }
        String normalizedInput = normalize(submitted.getText());
        Set<String> validAnswers = extractValidAnswers(answerConfig);
        return validAnswers.contains(normalizedInput);
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u3000') {
                sb.append(' ');
            } else if (c >= '\uFF01' && c <= '\uFF5E') {
                sb.append((char) (c - 0xFEE0));
            } else {
                sb.append(c);
            }
        }
        return sb.toString().trim().toLowerCase(Locale.ROOT);
    }

    private Set<String> extractValidAnswers(NodeAnswerConfig config) {
        Set<String> set = new HashSet<>();
        try {
            JsonNode root = objectMapper.readTree(config.getAnswerConfigJson());
            addIfText(root, "answer", set);
            addIfText(root, "correctText", set);
            addIfText(root, "text", set);
            if (root.has("answers") && root.get("answers").isArray()) {
                for (JsonNode n : root.get("answers")) {
                    if (n.isTextual() && StringUtils.hasText(n.asText())) {
                        set.add(normalize(n.asText()));
                    }
                }
            }
            if (StringUtils.hasText(config.getAnswerAliasesJson())) {
                JsonNode aliases = objectMapper.readTree(config.getAnswerAliasesJson());
                if (aliases.isArray()) {
                    for (JsonNode n : aliases) {
                        if (n.isTextual() && StringUtils.hasText(n.asText())) {
                            set.add(normalize(n.asText()));
                        }
                    }
                }
            }
            return set;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "答案配置解析失败");
        }
    }

    private void addIfText(JsonNode root, String field, Set<String> set) {
        if (root.has(field) && root.get(field).isTextual() && StringUtils.hasText(root.get(field).asText())) {
            set.add(normalize(root.get(field).asText()));
        }
    }
}
