package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色身份卡视图（对齐接口文档 7.4 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BriefingVO {

    private Long scriptId;
    private String title;
    private String eraBackground;
    private String roleBriefing;
    private String taskGoal;
    private Integer estimatedMinutes;
    private Integer initMorale;
    private Boolean isFreeTrial;
    private Integer version;
    private RewardRelicVO rewardRelic;
    private String progress;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RewardRelicVO {
        private Long relicId;
        private String relicName;
    }
}
