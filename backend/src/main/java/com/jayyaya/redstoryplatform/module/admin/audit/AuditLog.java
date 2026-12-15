package com.jayyaya.redstoryplatform.module.admin.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 后台敏感操作只读审计日志注解。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /**
     * 操作类型：CREATE / UPDATE / DELETE / IMPORT / PUBLISH / UNPUBLISH。
     */
    String actionType();

    /**
     * 对象类型：CHAPTER / SCRIPT / NODE / ASSET / RELIC。
     */
    String targetType();
}
