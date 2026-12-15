package com.jayyaya.redstoryplatform.module.admin.controller;

import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.audit.AuditLog;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminAnswerConfigRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminNodeMediaRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminNodeSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminOptionSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminScriptSaveRequest;
import com.jayyaya.redstoryplatform.module.admin.service.AdminImportService;
import com.jayyaya.redstoryplatform.module.admin.service.AdminScriptService;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminNodeVO;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminScriptDetailVO;
import com.jayyaya.redstoryplatform.module.admin.vo.AdminScriptListItemVO;
import com.jayyaya.redstoryplatform.module.admin.vo.ImportResultVO;
import com.jayyaya.redstoryplatform.module.admin.vo.PublishResultVO;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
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
 * 后台剧本、版本、节点、选项、答案、发布校验与批量导入控制器。
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminScriptController {

    private final AdminScriptService adminScriptService;
    private final AdminImportService adminImportService;

    public AdminScriptController(AdminScriptService adminScriptService,
                                 AdminImportService adminImportService) {
        this.adminScriptService = adminScriptService;
        this.adminImportService = adminImportService;
    }

    @GetMapping("/scripts")
    public Result<PageResult<AdminScriptListItemVO>> listScripts(
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return Result.ok(adminScriptService.listScripts(chapterId, status, keyword, page, size));
    }

    @AuditLog(actionType = "CREATE", targetType = "SCRIPT")
    @PostMapping("/scripts")
    public Result<AdminScriptDetailVO> createScript(@Valid @RequestBody AdminScriptSaveRequest req) {
        return Result.ok(adminScriptService.createScript(req));
    }

    @GetMapping("/scripts/{scriptId}")
    public Result<AdminScriptDetailVO> getScriptDetail(@PathVariable Long scriptId) {
        return Result.ok(adminScriptService.getScriptDetail(scriptId));
    }

    @AuditLog(actionType = "UPDATE", targetType = "SCRIPT")
    @PutMapping("/scripts/{scriptId}")
    public Result<AdminScriptDetailVO> updateScript(@PathVariable Long scriptId,
                                                    @Valid @RequestBody AdminScriptSaveRequest req) {
        return Result.ok(adminScriptService.updateScript(scriptId, req));
    }

    @AuditLog(actionType = "CREATE", targetType = "SCRIPT")
    @PostMapping("/scripts/{scriptId}/versions")
    public Result<AdminScriptDetailVO> createNewVersion(@PathVariable Long scriptId) {
        return Result.ok(adminScriptService.createNewVersion(scriptId));
    }

    @PostMapping("/scripts/{scriptId}/validate")
    public Result<PublishResultVO> validateScript(@PathVariable Long scriptId) {
        return Result.ok(adminScriptService.validateScript(scriptId));
    }

    @AuditLog(actionType = "PUBLISH", targetType = "SCRIPT")
    @PostMapping("/scripts/{scriptId}/publish")
    public Result<PublishResultVO> publishScript(@PathVariable Long scriptId) {
        PublishResultVO res = adminScriptService.publishScript(scriptId);
        if (!Boolean.TRUE.equals(res.getValid())) {
            return Result.fail(ErrorCode.PUBLISH_DAG_INVALID, res);
        }
        return Result.ok(res);
    }

    @AuditLog(actionType = "UNPUBLISH", targetType = "SCRIPT")
    @PostMapping("/scripts/{scriptId}/unpublish")
    public Result<Void> unpublishScript(@PathVariable Long scriptId) {
        adminScriptService.unpublishScript(scriptId);
        return Result.ok();
    }

    @AuditLog(actionType = "DELETE", targetType = "SCRIPT")
    @DeleteMapping("/scripts/{scriptId}")
    public Result<Void> deleteDraftScript(@PathVariable Long scriptId) {
        adminScriptService.deleteDraftScript(scriptId);
        return Result.ok();
    }

    @AuditLog(actionType = "IMPORT", targetType = "SCRIPT")
    @PostMapping("/scripts/{scriptId}/import")
    public Result<ImportResultVO> importNodes(@PathVariable Long scriptId,
                                              @RequestParam("file") MultipartFile file,
                                              @RequestParam(defaultValue = "false") boolean overwrite) {
        ImportResultVO res = adminImportService.importScriptNodes(scriptId, file, overwrite);
        if (!Boolean.TRUE.equals(res.getSuccess())) {
            return Result.fail(ErrorCode.IMPORT_VALIDATION_FAILED, res);
        }
        return Result.ok(res);
    }

    @GetMapping("/scripts/{scriptId}/nodes")
    public Result<List<AdminNodeVO>> listNodes(@PathVariable Long scriptId) {
        return Result.ok(adminScriptService.listNodes(scriptId));
    }

    @AuditLog(actionType = "CREATE", targetType = "NODE")
    @PostMapping("/scripts/{scriptId}/nodes")
    public Result<AdminNodeVO> createNode(@PathVariable Long scriptId,
                                          @Valid @RequestBody AdminNodeSaveRequest req) {
        return Result.ok(adminScriptService.createNode(scriptId, req));
    }

    @AuditLog(actionType = "UPDATE", targetType = "NODE")
    @PutMapping("/nodes/{nodeId}")
    public Result<AdminNodeVO> updateNode(@PathVariable Long nodeId,
                                          @Valid @RequestBody AdminNodeSaveRequest req) {
        return Result.ok(adminScriptService.updateNode(nodeId, req));
    }

    @AuditLog(actionType = "DELETE", targetType = "NODE")
    @DeleteMapping("/nodes/{nodeId}")
    public Result<Void> deleteNode(@PathVariable Long nodeId) {
        adminScriptService.deleteNode(nodeId);
        return Result.ok();
    }

    @AuditLog(actionType = "CREATE", targetType = "NODE")
    @PostMapping("/nodes/{nodeId}/options")
    public Result<NodeOption> createOption(@PathVariable Long nodeId,
                                           @Valid @RequestBody AdminOptionSaveRequest req) {
        return Result.ok(adminScriptService.createOption(nodeId, req));
    }

    @AuditLog(actionType = "UPDATE", targetType = "NODE")
    @PutMapping("/options/{optionId}")
    public Result<NodeOption> updateOption(@PathVariable Long optionId,
                                           @Valid @RequestBody AdminOptionSaveRequest req) {
        return Result.ok(adminScriptService.updateOption(optionId, req));
    }

    @AuditLog(actionType = "DELETE", targetType = "NODE")
    @DeleteMapping("/options/{optionId}")
    public Result<Void> deleteOption(@PathVariable Long optionId) {
        adminScriptService.deleteOption(optionId);
        return Result.ok();
    }

    @AuditLog(actionType = "UPDATE", targetType = "NODE")
    @PutMapping("/nodes/{nodeId}/answer-config")
    public Result<NodeAnswerConfig> saveAnswerConfig(@PathVariable Long nodeId,
                                                     @Valid @RequestBody AdminAnswerConfigRequest req) {
        return Result.ok(adminScriptService.saveAnswerConfig(nodeId, req));
    }

    @AuditLog(actionType = "UPDATE", targetType = "NODE")
    @PutMapping("/nodes/{nodeId}/media")
    public Result<Void> bindNodeMedia(@PathVariable Long nodeId,
                                      @Valid @RequestBody AdminNodeMediaRequest req) {
        adminScriptService.bindNodeMedia(nodeId, req);
        return Result.ok();
    }
}
