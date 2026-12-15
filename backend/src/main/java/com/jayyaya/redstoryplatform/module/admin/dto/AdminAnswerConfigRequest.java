package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台节点答案配置与解析保存请求。
 */
@Data
public class AdminAnswerConfigRequest {

    @NotBlank(message = "answerConfigJson 不能为空")
    private String answerConfigJson;

    private String answerAliasesJson;
    private Integer moralePenalty = 1;
    private String historicalAnalysis;
}
