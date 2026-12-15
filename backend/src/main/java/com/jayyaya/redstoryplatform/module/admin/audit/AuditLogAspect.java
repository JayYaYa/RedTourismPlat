package com.jayyaya.redstoryplatform.module.admin.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.entity.SysAuditLog;
import com.jayyaya.redstoryplatform.module.admin.mapper.SysAuditLogMapper;
import com.jayyaya.redstoryplatform.security.ActorContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 后台只读审计日志切面：异步将敏感操作写入 sys_audit_log。
 */
@Slf4j
@Aspect
@Component
public class AuditLogAspect {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final SysAuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public AuditLogAspect(SysAuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        this.auditLogMapper = auditLogMapper;
        this.objectMapper = objectMapper;
    }

    @AfterReturning(pointcut = "@annotation(auditLog)", returning = "retVal")
    public void recordAudit(JoinPoint joinPoint, AuditLog auditLog, Object retVal) {
        Long adminUserId = resolveAdminUserId();
        if (adminUserId == null) {
            return;
        }
        String clientIp = resolveClientIp();
        Long targetId = extractTargetId(joinPoint.getArgs(), retVal);
        String detailJson = buildChangeDetail(joinPoint.getSignature().getName(), joinPoint.getArgs());
        saveAsync(adminUserId, auditLog.actionType(), auditLog.targetType(), targetId, detailJson, clientIp);
    }

    @Async
    public void saveAsync(Long adminUserId,
                          String actionType,
                          String targetType,
                          Long targetId,
                          String changeDetail,
                          String clientIp) {
        try {
            SysAuditLog entry = new SysAuditLog();
            entry.setAdminUserId(adminUserId);
            entry.setActionType(actionType);
            entry.setTargetType(targetType);
            entry.setTargetId(targetId);
            entry.setChangeDetail(changeDetail);
            entry.setClientIp(clientIp);
            entry.setCreatedAt(LocalDateTime.now(SHANGHAI_ZONE));
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.error("写入后台审计日志失败: action={}, target={}, targetId={}", actionType, targetType, targetId, ex);
        }
    }

    private Long resolveAdminUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ActorContext ctx && ctx.isRegisteredUser()) {
            return ctx.getActorId();
        }
        return null;
    }

    private String resolveClientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String xff = req.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                return xff.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        }
        return "";
    }

    private Long extractTargetId(Object[] args, Object retVal) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Long l) {
                    return l;
                }
            }
        }
        Object data = (retVal instanceof Result<?> r) ? r.getData() : retVal;
        if (data == null) {
            return null;
        }
        if (data instanceof Long l) {
            return l;
        }
        for (String getter : new String[]{"getScriptId", "getNodeId", "getOptionId", "getChapterId", "getRelicId", "getAssetId", "getAnswerId"}) {
            try {
                Method m = data.getClass().getMethod(getter);
                Object val = m.invoke(data);
                if (val instanceof Long l) {
                    return l;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private String buildChangeDetail(String methodName, Object[] args) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("method", methodName);
        if (args != null && args.length > 0) {
            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                if (arg == null || arg instanceof HttpServletRequest || arg instanceof ActorContext) {
                    continue;
                }
                String className = arg.getClass().getSimpleName();
                if (className.contains("MultipartFile")) {
                    detail.put("arg" + i, className);
                } else {
                    detail.put("arg" + i, arg);
                }
            }
        }
        try {
            String json = objectMapper.writeValueAsString(detail);
            return json.length() > 4000 ? json.substring(0, 4000) : json;
        } catch (Exception ex) {
            return "{\"method\":\"" + methodName + "\"}";
        }
    }
}
