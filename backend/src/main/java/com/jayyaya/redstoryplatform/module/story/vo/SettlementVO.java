package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通关结算视图（对齐接口文档 7.8 节，score/rating/stars 先按基础预留值填充）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementVO {

    private Integer score;
    private Double firstTryAccuracy;
    private Integer durationSeconds;
    private String rating;
    private Integer stars;
    private Boolean isFirstClear;
    private StarAwardVO starAward;
    private RelicRewardVO relic;
    private Boolean bestUpdated;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StarAwardVO {
        private Integer firstClear;
        private Integer perfect;
        private Integer delta;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RelicRewardVO {
        private Long relicId;
        private String relicName;
        private String imageUrl;
        private Boolean unlocked;
    }
}
