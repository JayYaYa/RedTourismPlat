package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 节点视图（对齐接口文档 7.5 节，严禁包含答案、解析与跳转目标字段）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NodeVO {

    private Long nodeId;
    private String nodeType;
    private String speakerName;
    private String content;
    private String questionType;
    private List<MediaVO> media;
    private List<String> requiredClueIds;
    private List<ClueVO> clues;
    private List<String> collectedClueIds;
    private List<OptionVO> options;
    private Boolean canSkip;
    private Integer scriptVersion;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MediaVO {
        private String slot;
        private String url;
    }

    /**
     * 选项白名单 DTO：仅允许 optionId、optionKey、optionText、sortOrder 四个字段，严禁返回 targetNodeId。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionVO {
        private Long optionId;
        private String optionKey;
        private String optionText;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClueVO {
        private String clueId;
        private String label;
        private Double x;
        private Double y;
        private Double width;
        private Double height;
        private String hint;
        private Boolean found;
        private String foundText;
    }
}
