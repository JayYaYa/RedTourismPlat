package com.jayyaya.redstoryplatform.module.admin.controller;

import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.audit.AuditLog;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminChapterSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.service.AdminChapterService;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台历史时期管理控制器。
 */
@RestController
@RequestMapping("/api/admin/chapters")
@PreAuthorize("hasRole('ADMIN')")
public class AdminChapterController {

    private final AdminChapterService adminChapterService;

    public AdminChapterController(AdminChapterService adminChapterService) {
        this.adminChapterService = adminChapterService;
    }

    @GetMapping
    public Result<List<HistoryChapter>> list() {
        return Result.ok(adminChapterService.listAll());
    }

    @AuditLog(actionType = "CREATE", targetType = "CHAPTER")
    @PostMapping
    public Result<HistoryChapter> create(@Valid @RequestBody AdminChapterSaveRequest req) {
        return Result.ok(adminChapterService.create(req));
    }

    @AuditLog(actionType = "UPDATE", targetType = "CHAPTER")
    @PutMapping("/{chapterId}")
    public Result<HistoryChapter> update(@PathVariable Long chapterId,
                                         @Valid @RequestBody AdminChapterSaveRequest req) {
        return Result.ok(adminChapterService.update(chapterId, req));
    }

    @AuditLog(actionType = "DELETE", targetType = "CHAPTER")
    @DeleteMapping("/{chapterId}")
    public Result<Void> delete(@PathVariable Long chapterId) {
        adminChapterService.delete(chapterId);
        return Result.ok();
    }
}
