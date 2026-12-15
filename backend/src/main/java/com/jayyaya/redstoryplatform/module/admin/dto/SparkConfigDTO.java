package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 后台星火奖励规则配置 DTO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SparkConfigDTO {

    @NotNull(message = "每日星火上限不能为空")
    @Min(value = 10, message = "每日星火上限不能低于 10")
    @Max(value = 10000, message = "每日星火上限不能超过 10000")
    private Integer dailySparkCap;

    @NotNull(message = "节点首答奖励不能为空")
    @Min(value = 1, message = "节点首答奖励不能低于 1")
    @Max(value = 500, message = "节点首答奖励不能超过 500")
    private Integer firstAnswerSpark;
}
