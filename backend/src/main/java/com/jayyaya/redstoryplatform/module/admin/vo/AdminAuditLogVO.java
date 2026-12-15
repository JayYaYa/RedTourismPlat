package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 只读审计日志视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLogVO {

    private Long logId;
    private Long adminUserId;
    private String actionType;
    private String targetType;
    private Long targetId;
    private String changeDetail;
    private String clientIp;
    private LocalDateTime createdAt;
}
