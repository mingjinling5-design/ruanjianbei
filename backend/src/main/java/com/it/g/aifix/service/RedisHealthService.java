package com.it.g.aifix.service;

import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

@Service
public class RedisHealthService {

    private final StringRedisTemplate redisTemplate;
    private final Supplier<String> pingSupplier;

    @Autowired
    public RedisHealthService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.pingSupplier = null;
    }

    RedisHealthService(Supplier<String> pingSupplier) {
        this.redisTemplate = null;
        this.pingSupplier = pingSupplier;
    }

    public RedisHealthStatus check() {
        try {
            String pong = ping();
            if ("PONG".equalsIgnoreCase(pong)) {
                return RedisHealthStatus.up(pong);
            }
            return RedisHealthStatus.down("Unexpected Redis PING response: " + pong);
        } catch (Exception ex) {
            return RedisHealthStatus.down(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private String ping() {
        if (pingSupplier != null) {
            return pingSupplier.get();
        }
        RedisConnectionFactory connectionFactory = redisTemplate.getConnectionFactory();
        if (connectionFactory == null) {
            throw new IllegalStateException("Redis connection factory is not configured");
        }
        try (RedisConnection connection = connectionFactory.getConnection()) {
            return connection.ping();
        }
    }

    public record RedisHealthStatus(
            String status,
            boolean available,
            String response,
            String error
    ) {

        static RedisHealthStatus up(String response) {
            return new RedisHealthStatus("UP", true, response, null);
        }

        static RedisHealthStatus down(String error) {
            return new RedisHealthStatus("DOWN", false, null, error);
        }
    }
}
