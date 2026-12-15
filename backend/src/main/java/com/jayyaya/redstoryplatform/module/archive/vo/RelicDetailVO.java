package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 信物详情视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelicDetailVO {

    private Long relicId;
    private String relicName;
    private Long chapterId;
    private String chapterName;
    private String era;
    private String imageUrl;
    private String historicalStory;
    private Boolean unlocked;
    private List<RelatedScriptVO> relatedScripts;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RelatedScriptVO {
        private Long scriptId;
        private String title;
    }
}
