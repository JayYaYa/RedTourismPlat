package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 错题情景重演结果视图（严格隔离，不含士气、星火、断点）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReplayResultVO {

    private Boolean correct;
    private AnalysisVO analysis;
    private Boolean isMastered;
    private Integer wrongCount;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalysisVO {
        private String historicalAnalysis;
    }
}
