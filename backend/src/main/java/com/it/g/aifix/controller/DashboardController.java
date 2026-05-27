package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "仪表盘", description = "首页统计与风险信息接口")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取仪表盘", description = "返回仪表盘所需的统计、待办和风险信息。")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.success(dashboardService.dashboard());
    }
}
