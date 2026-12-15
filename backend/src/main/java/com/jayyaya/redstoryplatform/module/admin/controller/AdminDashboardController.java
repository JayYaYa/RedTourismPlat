package com.jayyaya.redstoryplatform.module.admin.controller;

import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.admin.service.AdminDashboardService;
import com.jayyaya.redstoryplatform.module.admin.vo.DashboardOverviewVO;
import com.jayyaya.redstoryplatform.module.admin.vo.ScriptFunnelVO;
import com.jayyaya.redstoryplatform.module.admin.vo.TopWrongVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 后台运营看板控制器。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    public AdminDashboardController(AdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public Result<DashboardOverviewVO> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(dashboardService.getOverview(from, to));
    }

    @GetMapping("/scripts")
    public Result<List<ScriptFunnelVO>> scriptFunnel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long scriptId) {
        return Result.ok(dashboardService.getScriptFunnel(from, to, scriptId));
    }

    @GetMapping("/top-wrong")
    public Result<List<TopWrongVO>> topWrong(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(dashboardService.getTopWrongNodes(from, to, limit));
    }
}
