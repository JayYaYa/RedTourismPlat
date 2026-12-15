package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 剧本进入→通关漏斗视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScriptFunnelVO {

    private Long scriptId;
    private String scriptTitle;
    private Long enteredUsers;
    private Long clearedUsers;
    private BigDecimal completionRate;
}
