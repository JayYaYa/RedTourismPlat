package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 排行榜响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaderboardVO {

    private String period;
    private List<LeaderboardItemVO> items;
    private SelfRankVO self;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LeaderboardItemVO {
        private Integer rank;
        private Long userId;
        private String nickname;
        private String avatarUrl;
        private String titleName;
        private Integer spark;
        private OffsetDateTime reachedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SelfRankVO {
        private Integer rank;
        private Integer spark;
        private Integer gapToPrevious;
    }
}
