package com.jayyaya.redstoryplatform.module.admin.controller;

import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.audit.AuditLog;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminRelicSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.service.AdminMediaService;
import com.jayyaya.redstoryplatform.module.admin.service.AdminRelicService;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.story.entity.MediaAsset;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 后台信物与多媒体素材管理控制器。
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAssetController {

    private final AdminRelicService adminRelicService;
    private final AdminMediaService adminMediaService;

    public AdminAssetController(AdminRelicService adminRelicService,
                                AdminMediaService adminMediaService) {
        this.adminRelicService = adminRelicService;
        this.adminMediaService = adminMediaService;
    }

    @GetMapping("/relics")
    public Result<List<CulturalRelic>> listRelics() {
        return Result.ok(adminRelicService.listAll());
    }

    @AuditLog(actionType = "CREATE", targetType = "RELIC")
    @PostMapping("/relics")
    public Result<CulturalRelic> createRelic(@Valid @RequestBody AdminRelicSaveRequest req) {
        return Result.ok(adminRelicService.create(req));
    }

    @AuditLog(actionType = "UPDATE", targetType = "RELIC")
    @PutMapping("/relics/{relicId}")
    public Result<CulturalRelic> updateRelic(@PathVariable Long relicId,
                                             @Valid @RequestBody AdminRelicSaveRequest req) {
        return Result.ok(adminRelicService.update(relicId, req));
    }

    @AuditLog(actionType = "DELETE", targetType = "RELIC")
    @DeleteMapping("/relics/{relicId}")
    public Result<Void> deleteRelic(@PathVariable Long relicId) {
        adminRelicService.delete(relicId);
        return Result.ok();
    }

    @GetMapping("/media")
    public Result<PageResult<MediaAsset>> listMedia(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return Result.ok(adminMediaService.listMedia(type, keyword, page, size));
    }

    @AuditLog(actionType = "CREATE", targetType = "ASSET")
    @PostMapping("/media")
    public Result<MediaAsset> uploadMedia(@RequestParam("file") MultipartFile file,
                                          @RequestParam(required = false) String assetName) {
        return Result.ok(adminMediaService.upload(file, assetName));
    }

    @AuditLog(actionType = "DELETE", targetType = "ASSET")
    @DeleteMapping("/media/{assetId}")
    public Result<Void> deleteMedia(@PathVariable Long assetId) {
        adminMediaService.delete(assetId);
        return Result.ok();
    }
}
