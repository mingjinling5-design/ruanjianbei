package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.RedisHealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(name = "系统健康", description = "服务健康检查接口")
public class HealthController {

    private final RedisHealthService redisHealthService;

    public HealthController(RedisHealthService redisHealthService) {
        this.redisHealthService = redisHealthService;
    }

    @GetMapping("/api/health")
    @Operation(summary = "健康检查", description = "返回当前后端服务和依赖组件健康状态。")
    public ApiResponse<Map<String, Object>> health() {
        RedisHealthService.RedisHealthStatus redis = redisHealthService.check();
        String overallStatus = redis.available() ? "UP" : "DEGRADED";
        return ApiResponse.success(Map.of(
                "status", overallStatus,
                "components", Map.of(
                        "application", Map.of("status", "UP"),
                        "redis", redis
                )
        ));
    }
}
