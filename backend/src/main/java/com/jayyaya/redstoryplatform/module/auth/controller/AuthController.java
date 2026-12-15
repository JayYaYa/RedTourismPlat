package com.jayyaya.redstoryplatform.module.auth.controller;

import com.jayyaya.redstoryplatform.common.IdempotentLock;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.auth.dto.LoginRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.RefreshTokenRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.RegisterRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ResetPasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsLoginRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.service.AuthService;
import com.jayyaya.redstoryplatform.module.auth.vo.AuthResponseVO;
import com.jayyaya.redstoryplatform.module.auth.vo.CaptchaConfigVO;
import com.jayyaya.redstoryplatform.module.auth.vo.SmsSendVO;
import com.jayyaya.redstoryplatform.module.auth.vo.TokensVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器：注册、登录、刷新令牌、登出。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final GuestTokenResolver guestTokenResolver;
    private final IdempotentLock idempotentLock;

    public AuthController(AuthService authService,
                          GuestTokenResolver guestTokenResolver,
                          IdempotentLock idempotentLock) {
        this.authService = authService;
        this.guestTokenResolver = guestTokenResolver;
        this.idempotentLock = idempotentLock;
    }

    @RateLimit(key = "auth_register", windowSeconds = 60, maxRequests = 5)
    @PostMapping("/register")
    public Result<AuthResponseVO> register(
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            @Valid @RequestBody RegisterRequest req) {
        idempotentLock.acquireOrThrow("auth_register", requestId);
        return Result.ok(authService.register(req, userAgent));
    }

    @RateLimit(key = "auth_login", windowSeconds = 60, maxRequests = 10)
    @PostMapping("/login")
    public Result<AuthResponseVO> login(@Valid @RequestBody LoginRequest req,
                                        @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
                                        HttpServletRequest request) {
        String clientIp = resolveClientIp(request);
        return Result.ok(authService.login(req, clientIp, userAgent));
    }

    @RateLimit(key = "auth_captcha_config", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/captcha/config")
    public Result<CaptchaConfigVO> captchaConfig() {
        return Result.ok(authService.getCaptchaConfig());
    }

    @RateLimit(key = "auth_sms_send", windowSeconds = 60, maxRequests = 20)
    @PostMapping("/sms/send")
    public Result<SmsSendVO> sendSmsCode(@Valid @RequestBody SmsSendRequest req) {
        return Result.ok(authService.sendSmsCode(req));
    }

    @RateLimit(key = "auth_sms_login", windowSeconds = 60, maxRequests = 10)
    @PostMapping("/sms/login")
    public Result<AuthResponseVO> smsLogin(
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            @Valid @RequestBody SmsLoginRequest req) {
        idempotentLock.acquireOrThrow("auth_sms_login", requestId);
        return Result.ok(authService.smsLogin(req, userAgent));
    }

    @RateLimit(key = "auth_password_reset", windowSeconds = 60, maxRequests = 10)
    @PostMapping("/password/reset")
    public Result<Void> resetPassword(
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @Valid @RequestBody ResetPasswordRequest req) {
        idempotentLock.acquireOrThrow("auth_password_reset", requestId);
        authService.resetPasswordBySms(req);
        return Result.ok();
    }

    @RateLimit(key = "auth_refresh", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/refresh")
    public Result<TokensVO> refresh(@Valid @RequestBody RefreshTokenRequest req,
                                    @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return Result.ok(authService.refresh(req.getRefreshToken(), userAgent));
    }

    @RateLimit(key = "auth_logout", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/logout")
    public Result<Void> logout() {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        authService.logout(userCtx.getActorId());
        return Result.ok();
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xff)) {
            int commaIdx = xff.indexOf(',');
            return (commaIdx > 0 ? xff.substring(0, commaIdx) : xff).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
