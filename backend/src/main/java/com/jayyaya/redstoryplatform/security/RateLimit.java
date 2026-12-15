package com.jayyaya.redstoryplatform.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 分布式限流注解（基于 Redis + 客户端 IP）。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /**
     * 限流业务前缀。
     */
    String key();

    /**
     * 时间窗口（秒），默认 60 秒。
     */
    int windowSeconds() default 60;

    /**
     * 窗口内最大允许请求数，默认 60 次。
     */
    int maxRequests() default 60;
}
