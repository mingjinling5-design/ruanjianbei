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
@RequestMapping("/api")
@Tag(name = "\u4eea\u8868\u76d8")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "\u83b7\u53d6\u9996\u9875\u4eea\u8868\u76d8", description = "\u8fd4\u56de Dashboard \u6240\u9700\u7684\u7edf\u8ba1\u3001\u5f85\u529e\u548c\u98ce\u9669\u4fe1\u606f\u3002")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.success(dashboardService.dashboard());
    }

    @GetMapping("/dashboard/charts")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "\u83b7\u53d6\u4eea\u8868\u76d8\u56fe\u8868\u6570\u636e", description = "\u8fd4\u56de Dashboard \u4e2d\u7684\u56fe\u8868\u5e8f\u5217\u6570\u636e\uff08\u65e5\u671f\u3001\u67f1\u72b6\u56fe\u3001\u8d44\u4ea7\uff09\u3002")
    public ApiResponse<Map<String, Object>> dashboardCharts() {
        return ApiResponse.success(dashboardService.charts());
    }
}
