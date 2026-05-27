package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.RedisHealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;

@RestController
@Tag(name = "系统健康", description = "服务健康检查接口")
public class HealthController {

    private final RedisHealthService redisHealthService;
    private final DataSource dataSource;

    public HealthController(RedisHealthService redisHealthService, DataSource dataSource) {
        this.redisHealthService = redisHealthService;
        this.dataSource = dataSource;
    }

    @GetMapping("/api/health")
    @Operation(summary = "健康检查", description = "返回当前后端服务和依赖组件健康状态。")
    public ApiResponse<Map<String, Object>> health() {
        RedisHealthService.RedisHealthStatus redis = redisHealthService.check();
        Map<String, Object> mysql = checkMySQL();

        boolean redisUp = redis.available();
        boolean mysqlUp = Boolean.TRUE.equals(mysql.get("available"));

        String overallStatus;
        if (redisUp && mysqlUp) {
            overallStatus = "UP";
        } else if (!redisUp && !mysqlUp) {
            overallStatus = "DOWN";
        } else {
            overallStatus = "DEGRADED";
        }

        return ApiResponse.success(Map.of(
                "status", overallStatus,
                "components", Map.of(
                        "application", Map.of("status", "UP"),
                        "redis", redis,
                        "database", mysql
                )
        ));
    }

    private Map<String, Object> checkMySQL() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            if (rs.next() && rs.getInt(1) == 1) {
                return Map.of("status", "UP", "available", true);
            }
            return Map.of("status", "DOWN", "available", false, "error", "unexpected result");
        } catch (Exception e) {
            return Map.of("status", "DOWN", "available", false, "error", "MySQL connection failed");
        }
    }
}
