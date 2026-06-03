package com.it.g.aifix.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class RedisHealthServiceTest {

    @Test
    void checkReturnsUpWhenRedisPingSucceeds() {
        RedisHealthService.RedisHealthStatus status = new RedisHealthService(() -> "PONG").check();

        assertThat(status.status()).isEqualTo("UP");
        assertThat(status.available()).isTrue();
        assertThat(status.response()).isEqualTo("PONG");
        assertThat(status.error()).isNull();
    }

    @Test
    void checkReturnsDownWhenRedisIsUnavailable() {
        RedisHealthService.RedisHealthStatus status = new RedisHealthService(() -> {
            throw new RedisConnectionFailureException("connection refused");
        }).check();

        assertThat(status.status()).isEqualTo("DOWN");
        assertThat(status.available()).isFalse();
        assertThat(status.response()).isNull();
        assertThat(status.error()).contains("RedisConnectionFailureException");
    }

    @Test
    void checkReturnsDownWhenConnectionFactoryIsMissing() {
        StringRedisTemplate redisTemplate = new StringRedisTemplate();

        RedisHealthService.RedisHealthStatus status = new RedisHealthService(redisTemplate).check();

        assertThat(status.status()).isEqualTo("DOWN");
        assertThat(status.available()).isFalse();
        assertThat(status.error()).contains("not configured");
    }
}
