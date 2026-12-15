package com.jayyaya.redstoryplatform.module.story.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 决策节点/重演作答请求（对齐接口文档 4.6 节）。
 */
@Data
public class AnswerRequest {

    @NotNull(message = "answer 不能为空")
    private AnswerPayload answer;

    @Data
    public static class AnswerPayload {
        private String optionKey;
        private List<String> optionKeys;
        private List<String> orderedOptionKeys;
        private String text;
    }
}
