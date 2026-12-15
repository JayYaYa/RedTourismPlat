package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 个人档案视图（对齐接口文档 7.2 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileVO {

    private Long userId;
    private String username;
    private String phone;
    private String nickname;
    private String avatarUrl;
    private String signature;
    private String role;
    private TitleVO title;
    private NextTitleVO nextTitle;
    private Integer totalSpark;
    private Double clearRate;
    private Double firstTryAccuracy;
    private Long totalPlays;
    private Integer streakDays;
    private Long unlockedRelicCount;
    private Long relicTotal;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TitleVO {
        private Integer titleId;
        private String titleName;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NextTitleVO {
        private Integer titleId;
        private String titleName;
        private Integer minSpark;
    }
}
