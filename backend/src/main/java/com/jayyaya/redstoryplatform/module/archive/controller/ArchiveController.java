package com.jayyaya.redstoryplatform.module.archive.controller;

import com.jayyaya.redstoryplatform.common.IdempotentLock;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.archive.dto.WrongMasteredRequest;
import com.jayyaya.redstoryplatform.module.archive.service.RelicService;
import com.jayyaya.redstoryplatform.module.archive.service.ScriptRecordService;
import com.jayyaya.redstoryplatform.module.archive.service.WrongBookService;
import com.jayyaya.redstoryplatform.module.archive.vo.RelicDetailVO;
import com.jayyaya.redstoryplatform.module.archive.vo.RelicVO;
import com.jayyaya.redstoryplatform.module.archive.vo.ReplayResultVO;
import com.jayyaya.redstoryplatform.module.archive.vo.ScriptRecordVO;
import com.jayyaya.redstoryplatform.module.archive.vo.WrongBookDetailVO;
import com.jayyaya.redstoryplatform.module.archive.vo.WrongBookItemVO;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 历史信物馆、错题本（情景重演）与通关记录控制器。
 */
@RestController
@RequestMapping("/api/archive")
public class ArchiveController {

    private final RelicService relicService;
    private final WrongBookService wrongBookService;
    private final ScriptRecordService scriptRecordService;
    private final GuestTokenResolver guestTokenResolver;
    private final IdempotentLock idempotentLock;

    public ArchiveController(RelicService relicService,
                             WrongBookService wrongBookService,
                             ScriptRecordService scriptRecordService,
                             GuestTokenResolver guestTokenResolver,
                             IdempotentLock idempotentLock) {
        this.relicService = relicService;
        this.wrongBookService = wrongBookService;
        this.scriptRecordService = scriptRecordService;
        this.guestTokenResolver = guestTokenResolver;
        this.idempotentLock = idempotentLock;
    }

    @RateLimit(key = "archive_relics", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/relics")
    public Result<PageResult<RelicVO>> listRelics(
            @RequestParam(required = false) Long chapterId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        return Result.ok(relicService.listRelics(actor, chapterId, page, size));
    }

    @RateLimit(key = "archive_relic_detail", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/relics/{relicId}")
    public Result<RelicDetailVO> getRelicDetail(@PathVariable Long relicId, HttpServletRequest request) {
        ActorContext actor = guestTokenResolver.resolveActor(request);
        return Result.ok(relicService.getRelicDetail(actor, relicId));
    }

    @RateLimit(key = "archive_wrong_list", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/wrong-book")
    public Result<PageResult<WrongBookItemVO>> listWrongBook(
            @RequestParam(required = false) Boolean mastered,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        return Result.ok(wrongBookService.listWrongBook(actor, mastered, page, size));
    }

    @RateLimit(key = "archive_wrong_detail", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/wrong-book/{wrongId}")
    public Result<WrongBookDetailVO> getWrongDetail(@PathVariable Long wrongId) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        return Result.ok(wrongBookService.getWrongDetail(actor, wrongId));
    }

    @RateLimit(key = "archive_wrong_replay", windowSeconds = 60, maxRequests = 60)
    @PostMapping("/wrong-book/{wrongId}/replay")
    public Result<ReplayResultVO> replay(
            @PathVariable Long wrongId,
            @RequestHeader(value = IdempotentLock.REQUEST_ID_HEADER, required = false) String requestId,
            @Valid @RequestBody AnswerRequest req) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        String cleanReqId = idempotentLock.acquireOrThrow("archive_wrong_replay", requestId);
        return Result.ok(wrongBookService.replay(actor, wrongId, req, cleanReqId));
    }

    @RateLimit(key = "archive_wrong_mastered", windowSeconds = 60, maxRequests = 60)
    @PatchMapping("/wrong-book/{wrongId}/mastered")
    public Result<WrongBookItemVO> updateMastered(
            @PathVariable Long wrongId,
            @Valid @RequestBody WrongMasteredRequest req) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        return Result.ok(wrongBookService.updateMastered(actor, wrongId, Boolean.TRUE.equals(req.getMastered())));
    }

    @RateLimit(key = "archive_records", windowSeconds = 60, maxRequests = 60)
    @GetMapping("/records")
    public Result<PageResult<ScriptRecordVO>> listRecords(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        return Result.ok(scriptRecordService.listRecords(actor, page, size));
    }
}
