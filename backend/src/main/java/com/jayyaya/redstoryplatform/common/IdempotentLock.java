package com.jayyaya.redstoryplatform.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * 基于 X-Request-Id 的分布式幂等锁（Redis SETNX）。
 */
@Component
public class IdempotentLock {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );
    private static final Duration DEFAULT_TTL = Duration.ofSeconds(30);

    private final StringRedisTemplate stringRedisTemplate;

    public IdempotentLock(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 校验 X-Request-Id 存在且为合法 UUID，并尝试获取幂等锁；
     * 若已被占用则抛出 40901 DUPLICATE_REQUEST。
     */
    public String acquireOrThrow(String scene, String requestId) {
        if (!StringUtils.hasText(requestId) || !UUID_PATTERN.matcher(requestId.trim()).matches()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "缺少或非法的 X-Request-Id 请求头");
        }
        String cleanId = requestId.trim();
        String key = "idem:" + scene + ":" + cleanId;
        Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", DEFAULT_TTL);
        if (!Boolean.TRUE.equals(locked)) {
            throw new BusinessException(ErrorCode.DUPLICATE_REQUEST);
        }
        return cleanId;
    }
}
