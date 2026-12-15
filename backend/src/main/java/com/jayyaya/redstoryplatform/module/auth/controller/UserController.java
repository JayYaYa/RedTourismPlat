package com.jayyaya.redstoryplatform.module.auth.controller;

import com.jayyaya.redstoryplatform.common.IdempotentLock;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.auth.dto.BindPhoneRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ChangePasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.UpdateProfileRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.UserSmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.service.AuthService;
import com.jayyaya.redstoryplatform.module.auth.service.UserProfileService;
import com.jayyaya.redstoryplatform.module.auth.vo.SmsSendVO;
import com.jayyaya.redstoryplatform.module.auth.vo.UserProfileVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 个人档案控制器。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserProfileService userProfileService;
    private final AuthService authService;
    private final GuestTokenResolver guestTokenResolver;
    private final IdempotentLock idempotentLock;

    public UserController(UserProfileService userProfileService,
                          AuthService authService,
                          GuestTokenResolver guestTokenResolver,
                          IdempotentLock idempotentLock) {
        this.userProfileService = userProfileService;
        this.authService = authService;
        this.guestTokenResolver = guestTokenResolver;
        this.idempotentLock = idempotentLock;
    }

    @RateLimit(key = "user_profile_get", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/me")
    public Result<UserProfileVO> getMyProfile() {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        return Result.ok(userProfileService.getProfile(userCtx.getActorId()));
    }

    @RateLimit(key = "user_profile_update", windowSeconds = 60, maxRequests = 60)
    @PutMapping("/me")
    public Result<UserProfileVO> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        return Result.ok(userProfileService.updateProfile(userCtx.getActorId(), req));
    }

    @RateLimit(key = "user_password_sms_send", windowSeconds = 60, maxRequests = 20)
    @PostMapping("/me/password/sms-send")
    public Result<SmsSendVO> sendPasswordSmsCode(@RequestBody(required = false) UserSmsSendRequest req) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        return Result.ok(authService.sendBoundPhoneSmsCode(
                userCtx.getActorId(), req == null ? new UserSmsSendRequest() : req
        ));
    }

    @RateLimit(key = "user_password_update", windowSeconds = 60, maxRequests = 10)
    @PutMapping("/me/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        authService.changePassword(userCtx.getActorId(), req);
        return Result.ok();
    }

    @RateLimit(key = "user_phone_bind", windowSeconds = 60, maxRequests = 10)
    @PutMapping("/me/phone")
    public Result<UserProfileVO> bindPhone(
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @Valid @RequestBody BindPhoneRequest req) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        idempotentLock.acquireOrThrow("user_phone_bind", requestId);
        return Result.ok(authService.bindPhone(userCtx.getActorId(), req));
    }

    @RateLimit(key = "user_avatar_upload", windowSeconds = 60, maxRequests = 10)
    @PostMapping("/me/avatar")
    public Result<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        String avatarUrl = userProfileService.updateAvatar(userCtx.getActorId(), file);
        return Result.ok(Map.of("avatarUrl", avatarUrl));
    }
}
