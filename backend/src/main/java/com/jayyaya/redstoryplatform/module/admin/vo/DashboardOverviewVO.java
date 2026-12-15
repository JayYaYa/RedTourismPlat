package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 运营看板概览视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardOverviewVO {

    private Long registeredUsers;
    private Long dauRegistered;
    private Long dauGuest;
    private Long totalPlays;
    private BigDecimal firstTryAccuracy;
}
