package com.jayyaya.redstoryplatform.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D11 后台操作只读审计日志。
 */
@Data
@TableName("sys_audit_log")
public class SysAuditLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long logId;
    private Long adminUserId;
    private String actionType;
    private String targetType;
    private Long targetId;
    private String changeDetail;
    private String clientIp;
    private LocalDateTime createdAt;
}
