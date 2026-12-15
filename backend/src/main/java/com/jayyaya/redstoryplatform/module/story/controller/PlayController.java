package com.jayyaya.redstoryplatform.module.story.controller;

import com.jayyaya.redstoryplatform.common.IdempotentLock;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.story.dto.AdvanceRequest;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.service.PlayEngineService;
import com.jayyaya.redstoryplatform.module.story.service.SandboxService;
import com.jayyaya.redstoryplatform.module.story.vo.AnswerResultVO;
import com.jayyaya.redstoryplatform.module.story.vo.BriefingVO;
import com.jayyaya.redstoryplatform.module.story.vo.PlayStateVO;
import com.jayyaya.redstoryplatform.module.story.vo.SandboxVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 沙盘与沉浸式闯关控制器。
 */
@RestController
@RequestMapping("/api/play")
public class PlayController {

    private final SandboxService sandboxService;
    private final PlayEngineService playEngineService;
    private final GuestTokenResolver guestTokenResolver;
    private final IdempotentLock idempotentLock;

    public PlayController(SandboxService sandboxService,
                          PlayEngineService playEngineService,
                          GuestTokenResolver guestTokenResolver,
                          IdempotentLock idempotentLock) {
        this.sandboxService = sandboxService;
        this.playEngineService = playEngineService;
        this.guestTokenResolver = guestTokenResolver;
        this.idempotentLock = idempotentLock;
    }

    @RateLimit(key = "play_sandbox", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/sandbox")
    public Result<SandboxVO> getSandbox(HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        return Result.ok(sandboxService.getSandbox(actor));
    }

    @RateLimit(key = "play_briefing", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/scripts/{scriptId}/briefing")
    public Result<BriefingVO> getBriefing(@PathVariable Long scriptId, HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        return Result.ok(sandboxService.getBriefing(actor, scriptId));
    }

    @RateLimit(key = "play_start", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/scripts/{scriptId}/start")
    public Result<PlayStateVO> startOrResume(
            @PathVariable Long scriptId,
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        idempotentLock.acquireOrThrow("play_start", requestId);
        return Result.ok(playEngineService.startOrResume(actor, scriptId));
    }

    @RateLimit(key = "play_checkpoint", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/scripts/{scriptId}/checkpoint")
    public Result<PlayStateVO> getCheckpoint(@PathVariable Long scriptId, HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        return Result.ok(playEngineService.getCheckpoint(actor, scriptId));
    }

    @RateLimit(key = "play_advance", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/scripts/{scriptId}/nodes/{nodeId}/advance")
    public Result<PlayStateVO> advance(
            @PathVariable Long scriptId,
            @PathVariable Long nodeId,
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @RequestBody(required = false) AdvanceRequest req,
            HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        String cleanReqId = idempotentLock.acquireOrThrow("play_advance", requestId);
        return Result.ok(playEngineService.advance(actor, scriptId, nodeId, req, cleanReqId));
    }

    @RateLimit(key = "play_answer", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/scripts/{scriptId}/nodes/{nodeId}/answer")
    public Result<AnswerResultVO> answer(
            @PathVariable Long scriptId,
            @PathVariable Long nodeId,
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @Valid @RequestBody AnswerRequest req,
            HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        String cleanReqId = idempotentLock.acquireOrThrow("play_answer", requestId);
        return Result.ok(playEngineService.answer(actor, scriptId, nodeId, req, cleanReqId));
    }

    @RateLimit(key = "play_reset", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/scripts/{scriptId}/reset")
    public Result<PlayStateVO> reset(
            @PathVariable Long scriptId,
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        idempotentLock.acquireOrThrow("play_reset", requestId);
        return Result.ok(playEngineService.reset(actor, scriptId));
    }
}
