package com.jayyaya.redstoryplatform.security;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/**
 * 双轨身份解析器：
 * - 若已通过 JWT 认证，直接返回注册用户 ActorContext（即使同时携带 X-Guest-Token 也以注册用户为准）。
 * - 否则校验 X-Guest-Token（UUID v4）并从 Redis guest:session:{token} 映射游客 ID。
 */
@Component
public class GuestTokenResolver {

    public static final String GUEST_TOKEN_HEADER = "X-Guest-Token";
    public static final String GUEST_SESSION_KEY_PREFIX = "guest:session:";
    public static final String GUEST_ARCHIVED_KEY_PREFIX = "guest:archived:";

    private static final Pattern UUID_V4_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"
    );

    private final StringRedisTemplate stringRedisTemplate;

    public GuestTokenResolver(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 获取当前已登录的注册用户上下文；未登录则抛出 40100。
     */
    public ActorContext requireRegisteredUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ActorContext ctx && ctx.isRegisteredUser()) {
            return ctx;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }

    /**
     * 若当前请求已登录，返回注册用户上下文，否则返回 null。
     */
    public ActorContext getRegisteredUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ActorContext ctx && ctx.isRegisteredUser()) {
            return ctx;
        }
        return null;
    }

    /**
     * 解析当前请求的双轨主体（优先注册用户，其次游客；均无则抛出 40100）。
     */
    public ActorContext resolveActor(HttpServletRequest request) {
        ActorContext userCtx = getRegisteredUserOrNull();
        if (userCtx != null) {
            return userCtx;
        }
        String rawToken = request.getHeader(GUEST_TOKEN_HEADER);
        if (!StringUtils.hasText(rawToken)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        String token = validateGuestTokenFormat(rawToken);
        Long guestId = resolveGuestIdByToken(token);
        if (guestId == null) {
            throw new BusinessException(ErrorCode.GUEST_TOKEN_INVALID);
        }
        return new ActorContext(ActorType.GUEST, guestId, "guest_" + guestId, "ROLE_GUEST");
    }

    /**
     * 校验 X-Guest-Token 格式（UUID v4）。
     */
    public String extractValidGuestToken(HttpServletRequest request) {
        String token = request.getHeader(GUEST_TOKEN_HEADER);
        return validateGuestTokenFormat(token);
    }

    public String validateGuestTokenFormat(String token) {
        if (!StringUtils.hasText(token) || !UUID_V4_PATTERN.matcher(token.trim()).matches()) {
            throw new BusinessException(ErrorCode.GUEST_TOKEN_INVALID);
        }
        return token.trim();
    }

    public Long resolveGuestIdByToken(String guestToken) {
        String val = stringRedisTemplate.opsForValue().get(GUEST_SESSION_KEY_PREFIX + guestToken);
        if (!StringUtils.hasText(val)) {
            return null;
        }
        try {
            return Long.valueOf(val);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
