package com.jayyaya.redstoryplatform.module.auth.controller;

import com.jayyaya.redstoryplatform.common.IdempotentLock;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.auth.service.GuestService;
import com.jayyaya.redstoryplatform.module.auth.vo.GuestMergeVO;
import com.jayyaya.redstoryplatform.module.auth.vo.GuestSessionVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 游客会话与资产合并接口。
 */
@RestController
@RequestMapping("/api/guest")
public class GuestController {

    private final GuestService guestService;
    private final GuestTokenResolver guestTokenResolver;
    private final IdempotentLock idempotentLock;

    public GuestController(GuestService guestService,
                           GuestTokenResolver guestTokenResolver,
                           IdempotentLock idempotentLock) {
        this.guestService = guestService;
        this.guestTokenResolver = guestTokenResolver;
        this.idempotentLock = idempotentLock;
    }

    @RateLimit(key = "guest_session", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/session")
    public Result<GuestSessionVO> createOrRefreshSession(
            @RequestHeader(value = GuestTokenResolver.GUEST_TOKEN_HEADER, required = false) String guestToken) {
        return Result.ok(guestService.createOrRefreshSession(guestToken));
    }

    @RateLimit(key = "guest_merge", windowSeconds = 60, maxRequests = 5)
    @PostMapping("/merge")
    public Result<GuestMergeVO> mergeGuestAssets(
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @RequestHeader(value = GuestTokenResolver.GUEST_TOKEN_HEADER, required = false) String guestToken) {
        ActorContext userCtx = guestTokenResolver.requireRegisteredUser();
        idempotentLock.acquireOrThrow("guest_merge", requestId);
        return Result.ok(guestService.mergeGuestAssets(userCtx.getActorId(), guestToken));
    }
}
