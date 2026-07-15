package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.RedisHealthService;
import com.it.g.aifix.service.vector.MilvusImageVectorStoreService;
import com.it.g.aifix.service.vector.MilvusVectorStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@Tag(name = "系统健康", description = "服务健康检查接口")
public class HealthController {

    private final RedisHealthService redisHealthService;
    private final MilvusVectorStoreService milvusVectorStoreService;
    private final MilvusImageVectorStoreService milvusImageVectorStoreService;

    public HealthController(
            RedisHealthService redisHealthService,
            MilvusVectorStoreService milvusVectorStoreService,
            MilvusImageVectorStoreService milvusImageVectorStoreService
    ) {
        this.redisHealthService = redisHealthService;
        this.milvusVectorStoreService = milvusVectorStoreService;
        this.milvusImageVectorStoreService = milvusImageVectorStoreService;
    }

    @GetMapping("/api/health/live")
    @Operation(summary = "存活检查", description = "仅检查后端应用是否已经启动，不访问外部依赖。")
    public ApiResponse<Map<String, Object>> liveness() {
        return ApiResponse.success(Map.of("status", "UP"));
    }

    @GetMapping("/api/health")
    @Operation(summary = "健康检查", description = "返回当前后端服务和依赖组件健康状态。")
    public ApiResponse<Map<String, Object>> health() {
        RedisHealthService.RedisHealthStatus redis = redisHealthService.check();
        MilvusVectorStoreService.CollectionStatus textVector = milvusVectorStoreService.checkCollection();
        MilvusImageVectorStoreService.CollectionStatus imageVector = milvusImageVectorStoreService.checkCollection();
        String overallStatus = redis.available() && textVector.available() && imageVector.available() ? "UP" : "DEGRADED";

        Map<String, Object> components = new LinkedHashMap<>();
        components.put("application", Map.of("status", "UP"));
        components.put("redis", redis);
        components.put("milvusText", textVector);
        components.put("milvusImage", imageVector);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", overallStatus);
        body.put("components", components);
        return ApiResponse.success(body);
    }
}
