package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 通关记录视图（按剧本版本隔离）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScriptRecordVO {

    private Long recordId;
    private Long scriptId;
    private String scriptTitle;
    private Integer scriptVersion;
    private Integer bestScore;
    private BigDecimal bestFirstAccuracy;
    private Integer bestDurationSeconds;
    private String bestRating;
    private Integer clearCount;
    private LocalDateTime firstClearedAt;
    private LocalDateTime lastClearedAt;
}
