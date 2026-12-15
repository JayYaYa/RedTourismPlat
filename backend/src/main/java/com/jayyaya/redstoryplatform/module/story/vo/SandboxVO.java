package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 沙盘大厅视图（对齐接口文档 7.3 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SandboxVO {

    private List<ChapterItemVO> chapters;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChapterItemVO {
        private Long chapterId;
        private String chapterName;
        private String description;
        private Integer sortOrder;
        private List<ScriptItemVO> scripts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScriptItemVO {
        private Long scriptId;
        private String title;
        private Integer version;
        private Boolean isFreeTrial;
        private String unlockState;
        private String lockReason;
        private String progress;
        private Integer bestScore;
        private String bestRating;
        private Integer estimatedMinutes;
    }
}
