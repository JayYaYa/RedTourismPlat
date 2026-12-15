package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理端节点详情视图（包含选项 targetNodeId、答案配置与素材绑定）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminNodeVO {

    private Long nodeId;
    private Long scriptId;
    private String nodeType;
    private String speakerName;
    private String content;
    private String questionType;
    private Long defaultNextNodeId;
    private Long counterfactualNodeId;
    private Integer sortOrder;
    private List<AdminOptionVO> options;
    private AdminAnswerConfigVO answerConfig;
    private List<AdminNodeMediaVO> media;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminOptionVO {
        private Long optionId;
        private String optionKey;
        private String optionText;
        private Long targetNodeId;
        private Integer sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminAnswerConfigVO {
        private Long answerId;
        private String answerConfigJson;
        private String answerAliasesJson;
        private Integer moralePenalty;
        private String historicalAnalysis;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminNodeMediaVO {
        private Long relId;
        private Long assetId;
        private String assetName;
        private String assetType;
        private String usageSlot;
        private String ossUrl;
        private Integer sortOrder;
    }
}
