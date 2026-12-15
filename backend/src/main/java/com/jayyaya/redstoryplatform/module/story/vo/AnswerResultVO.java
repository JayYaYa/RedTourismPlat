package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 决策节点判分响应（对齐接口文档 7.7 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnswerResultVO {

    private Boolean correct;
    private MoraleChangeVO morale;
    private StarChangeVO star;
    private CounterfactualVO counterfactual;
    private NodeVO returnNode;
    private String historyNote;
    private AnalysisVO analysis;
    private NodeVO nextNode;
    private CheckpointVO checkpoint;
    private SettlementVO settlement;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MoraleChangeVO {
        private Integer before;
        private Integer after;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StarChangeVO {
        private Integer delta;
        private Integer todayTotal;
        private Integer cap;
        private Boolean capReached;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CounterfactualVO {
        private Long nodeId;
        private String nodeType;
        private String speakerName;
        private String content;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalysisVO {
        private String historicalAnalysis;
    }
}
