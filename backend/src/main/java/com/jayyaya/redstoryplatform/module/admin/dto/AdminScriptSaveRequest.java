package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台创建/修改剧本请求（不接收 status 字段，新建强制草稿）。
 */
@Data
public class AdminScriptSaveRequest {

    @NotNull(message = "chapterId 不能为空")
    private Long chapterId;

    @NotBlank(message = "title 不能为空")
    @Size(max = 100, message = "title 长度不能超过 100")
    private String title;

    @NotNull(message = "sortOrder 不能为空")
    private Integer sortOrder;

    private String summary;
    private String eraBackground;
    private String roleBriefing;
    private String taskGoal;

    @Min(value = 1, message = "estimatedMinutes 至少为 1")
    private Integer estimatedMinutes = 5;

    @Min(value = 1, message = "initMorale 至少为 1")
    private Integer initMorale = 3;

    private Boolean isFreeTrial = false;
    private Long rewardRelicId;
    private Integer firstClearSpark = 100;
    private Integer perfectClearSpark = 20;
    private String closingQuote;
}
