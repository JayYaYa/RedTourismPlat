package com.jayyaya.redstoryplatform.module.admin.controller;

import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.audit.AuditLog;
import com.jayyaya.redstoryplatform.module.admin.dto.SparkConfigDTO;
import com.jayyaya.redstoryplatform.module.story.service.SparkRewardService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台系统参数配置控制器（基于 Redis 存储，不改动数据库表结构）。
 */
@RestController
@RequestMapping("/api/admin/config")
@PreAuthorize("hasRole('ADMIN')")
public class AdminConfigController {

    private final SparkRewardService sparkRewardService;

    public AdminConfigController(SparkRewardService sparkRewardService) {
        this.sparkRewardService = sparkRewardService;
    }

    @GetMapping("/spark")
    public Result<SparkConfigDTO> getSparkConfig() {
        return Result.ok(new SparkConfigDTO(
                sparkRewardService.getDailySparkCap(),
                sparkRewardService.getFirstAnswerSpark()
        ));
    }

    @PutMapping("/spark")
    @AuditLog(actionType = "UPDATE", targetType = "CONFIG")
    public Result<SparkConfigDTO> updateSparkConfig(@Valid @RequestBody SparkConfigDTO dto) {
        sparkRewardService.updateSparkConfig(dto.getDailySparkCap(), dto.getFirstAnswerSpark());
        return Result.ok(new SparkConfigDTO(
                sparkRewardService.getDailySparkCap(),
                sparkRewardService.getFirstAnswerSpark()
        ));
    }
}
