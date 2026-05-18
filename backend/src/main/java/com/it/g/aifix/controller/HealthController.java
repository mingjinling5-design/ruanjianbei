package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(name = "系统健康", description = "服务健康检查接口")
public class HealthController {

    @GetMapping("/api/health")
    @Operation(summary = "健康检查", description = "返回当前后端服务健康状态。")
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.success(Map.of("status", "UP"));
    }
}
