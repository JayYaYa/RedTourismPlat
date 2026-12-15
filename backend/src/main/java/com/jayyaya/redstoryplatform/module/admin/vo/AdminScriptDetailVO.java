package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端剧本完整详情视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminScriptDetailVO {

    private Long scriptId;
    private Long chapterId;
    private Long scriptGroupId;
    private Integer version;
    private Boolean isCurrent;
    private String title;
    private Integer sortOrder;
    private String summary;
    private String eraBackground;
    private String roleBriefing;
    private String taskGoal;
    private Integer estimatedMinutes;
    private Integer initMorale;
    private Boolean isFreeTrial;
    private Long rewardRelicId;
    private Integer firstClearSpark;
    private Integer perfectClearSpark;
    private String closingQuote;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<AdminNodeVO> nodes;
}
