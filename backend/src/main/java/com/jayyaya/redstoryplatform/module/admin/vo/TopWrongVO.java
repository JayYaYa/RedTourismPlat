package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 高频错题 TOP N 视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopWrongVO {

    private Long nodeId;
    private Long scriptId;
    private String scriptTitle;
    private BigDecimal errorRate;
    private Long sampleSize;
}
