package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.admin.entity.SysAuditLog;
import com.jayyaya.redstoryplatform.module.admin.mapper.SysAuditLogMapper;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminAuditLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 只读审计日志查询服务（保留 180 天）。
 */
@Service
public class AdminAuditService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int RETENTION_DAYS = 180;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final SysAuditLogMapper auditLogMapper;

    public AdminAuditService(SysAuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    public PageResult<AdminAuditLogVO> listAuditLogs(LocalDate from,
                                                     LocalDate to,
                                                     String actionType,
                                                     String targetType,
                                                     long page,
                                                     long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        LocalDateTime earliest = LocalDateTime.now(SHANGHAI_ZONE).minusDays(RETENTION_DAYS);
        LocalDateTime fromTime = from != null ? from.atStartOfDay() : earliest;
        if (fromTime.isBefore(earliest)) {
            fromTime = earliest;
        }

        LambdaQueryWrapper<SysAuditLog> wrapper = new LambdaQueryWrapper<SysAuditLog>()
                .ge(SysAuditLog::getCreatedAt, fromTime)
                .orderByDesc(SysAuditLog::getCreatedAt)
                .orderByDesc(SysAuditLog::getLogId);
        if (to != null) {
            wrapper.le(SysAuditLog::getCreatedAt, to.plusDays(1).atStartOfDay().minusNanos(1));
        }
        if (StringUtils.hasText(actionType)) {
            wrapper.eq(SysAuditLog::getActionType, actionType.trim().toUpperCase());
        }
        if (StringUtils.hasText(targetType)) {
            wrapper.eq(SysAuditLog::getTargetType, targetType.trim().toUpperCase());
        }

        Page<SysAuditLog> pageResult = auditLogMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<AdminAuditLogVO> items = pageResult.getRecords().stream()
                .map(l -> AdminAuditLogVO.builder()
                        .logId(l.getLogId())
                        .adminUserId(l.getAdminUserId())
                        .actionType(l.getActionType())
                        .targetType(l.getTargetType())
                        .targetId(l.getTargetId())
                        .changeDetail(l.getChangeDetail())
                        .clientIp(l.getClientIp())
                        .createdAt(l.getCreatedAt())
                        .build())
                .toList();
        return new PageResult<>(items, pageResult.getTotal(), safePage, safeSize);
    }
}
