package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.service.RedisHealthService;
import com.it.g.aifix.service.vector.MilvusImageVectorStoreService;
import com.it.g.aifix.service.vector.MilvusVectorStoreService;
import com.it.g.aifix.service.vector.MilvusVisualVectorStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@RestController
@Tag(name = "系统健康", description = "服务健康检查接口")
public class HealthController {

    private final RedisHealthService redisHealthService;
    private final MilvusProperties milvusProperties;
    private final MilvusVectorStoreService milvusVectorStoreService;
    private final MilvusImageVectorStoreService milvusImageVectorStoreService;
    private final MilvusVisualVectorStoreService milvusVisualVectorStoreService;

    /**
     * Dependency checks must never hold the health endpoint open for the full
     * Milvus RPC deadline when an external vector service is unreachable.
     */
    @Value("${aifix.health.dependency-timeout-ms:1500}")
    private long dependencyTimeoutMs = 1500L;

    public HealthController(
            RedisHealthService redisHealthService,
            MilvusProperties milvusProperties,
            MilvusVectorStoreService milvusVectorStoreService,
            MilvusImageVectorStoreService milvusImageVectorStoreService,
            MilvusVisualVectorStoreService milvusVisualVectorStoreService
    ) {
        this.redisHealthService = redisHealthService;
        this.milvusProperties = milvusProperties;
        this.milvusVectorStoreService = milvusVectorStoreService;
        this.milvusImageVectorStoreService = milvusImageVectorStoreService;
        this.milvusVisualVectorStoreService = milvusVisualVectorStoreService;
    }

    @GetMapping("/api/health/live")
    @Operation(summary = "存活检查", description = "仅检查后端应用是否已经启动，不访问外部依赖。")
    public ApiResponse<Map<String, Object>> liveness() {
        return ApiResponse.success(Map.of("status", "UP"));
    }

    @GetMapping("/api/health")
    @Operation(summary = "健康检查", description = "返回当前后端服务和依赖组件健康状态。")
    public ApiResponse<Map<String, Object>> health() {
        CompletableFuture<RedisHealthService.RedisHealthStatus> redisFuture =
                CompletableFuture.supplyAsync(redisHealthService::check);
        CompletableFuture<MilvusVectorStoreService.CollectionStatus> textVectorFuture =
                CompletableFuture.supplyAsync(milvusVectorStoreService::checkCollection);
        CompletableFuture<MilvusImageVectorStoreService.CollectionStatus> imageVectorFuture =
                CompletableFuture.supplyAsync(milvusImageVectorStoreService::checkCollection);
        CompletableFuture<MilvusVisualVectorStoreService.CollectionStatus> visualVectorFuture =
                CompletableFuture.supplyAsync(milvusVisualVectorStoreService::checkCollection);

        RedisHealthService.RedisHealthStatus redis = await(
                redisFuture,
                new RedisHealthService.RedisHealthStatus("DOWN", false, null, "Health check timed out")
        );
        MilvusVectorStoreService.CollectionStatus textVector = await(
                textVectorFuture,
                new MilvusVectorStoreService.CollectionStatus(
                        "DOWN",
                        false,
                        "unknown",
                        null,
                        "unknown",
                        null,
                        "Health check timed out"
                )
        );
        MilvusImageVectorStoreService.CollectionStatus imageVector = await(
                imageVectorFuture,
                new MilvusImageVectorStoreService.CollectionStatus(
                        "DOWN",
                        false,
                        "unknown",
                        null,
                        "unknown",
                        null,
                        "Health check timed out"
                )
        );
        MilvusVisualVectorStoreService.CollectionStatus visualVector = await(
                visualVectorFuture,
                new MilvusVisualVectorStoreService.CollectionStatus(
                        "DOWN",
                        false,
                        "unknown",
                        null,
                        "unknown",
                        null,
                        "Health check timed out"
                )
        );
        // 视觉集合是增量能力：缺失/不可用只影响“以图搜图”，不拉低整体健康状态。
        // A fresh local Milvus instance has no collections yet. The vector services
        // create them lazily on the first write, so a reachable endpoint is healthy
        // when automatic collection creation is enabled.
        boolean vectorsProvisionable = milvusProperties.shouldAutoCreateCollection()
                && textVector.error() == null
                && imageVector.error() == null;
        boolean vectorsHealthy = (textVector.available() && imageVector.available()) || vectorsProvisionable;
        String overallStatus = redis.available() && vectorsHealthy ? "UP" : "DEGRADED";

        Map<String, Object> components = new LinkedHashMap<>();
        components.put("application", Map.of("status", "UP"));
        components.put("redis", redis);
        components.put("milvusText", textVector);
        components.put("milvusImage", imageVector);
        components.put("milvusVisualImage", visualVector);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", overallStatus);
        body.put("components", components);
        return ApiResponse.success(body);
    }

    private <T> T await(CompletableFuture<T> future, T fallback) {
        long timeout = Math.max(100L, dependencyTimeoutMs);
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            return fallback;
        } catch (Exception exception) {
            return fallback;
        }
    }
}
