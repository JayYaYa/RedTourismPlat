package com.jayyaya.redstoryplatform.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.module.admin.entity.SysAuditLog;
import com.jayyaya.redstoryplatform.module.admin.mapper.SysAuditLogMapper;
import com.jayyaya.redstoryplatform.module.story.entity.UserScriptCheckpoint;
import com.jayyaya.redstoryplatform.module.story.mapper.UserScriptCheckpointMapper;
import com.jayyaya.redstoryplatform.security.ActorType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 定时清理任务：清理超过 7 天未活跃的游客过期断点与超过 180 天的审计日志。
 */
@Slf4j
@Component
public class GuestCheckpointCleanupTask {

    private static final int GUEST_EXPIRE_DAYS = 7;
    private static final int AUDIT_RETENTION_DAYS = 180;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final UserScriptCheckpointMapper checkpointMapper;
    private final SysAuditLogMapper auditLogMapper;

    public GuestCheckpointCleanupTask(UserScriptCheckpointMapper checkpointMapper,
                                      SysAuditLogMapper auditLogMapper) {
        this.checkpointMapper = checkpointMapper;
        this.auditLogMapper = auditLogMapper;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Shanghai")
    public void cleanupExpiredData() {
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        LocalDateTime guestDeadline = now.minusDays(GUEST_EXPIRE_DAYS);
        int deletedCheckpoints = checkpointMapper.delete(
                new LambdaQueryWrapper<UserScriptCheckpoint>()
                        .eq(UserScriptCheckpoint::getActorType, ActorType.GUEST.getCode())
                        .lt(UserScriptCheckpoint::getUpdatedAt, guestDeadline)
        );

        LocalDateTime auditDeadline = now.minusDays(AUDIT_RETENTION_DAYS);
        int deletedAudits = auditLogMapper.delete(
                new LambdaQueryWrapper<SysAuditLog>()
                        .lt(SysAuditLog::getCreatedAt, auditDeadline)
        );

        log.info("定时清理完成: 过期游客断点={} 条, 超期审计日志={} 条", deletedCheckpoints, deletedAudits);
    }
}
