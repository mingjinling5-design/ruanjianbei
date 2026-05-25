package com.it.g.aifix.service;

import com.it.g.aifix.config.RateLimitProperties;
import com.it.g.aifix.service.RedisRateLimitService.RateLimitCheckResult;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedisRateLimitServiceTest {

    @Test
    void allowsRequestsAtOrBelowLimit() {
        FakeStringRedisTemplate redisTemplate = new FakeStringRedisTemplate(5L, 30L);
        RedisRateLimitService service = new RedisRateLimitService(redisTemplate, new RateLimitProperties());

        RateLimitCheckResult result = service.check(
                "auth",
                "ip:192.0.2.10",
                "POST:/api/auth/login",
                new RateLimitProperties.Rule(5, 60)
        );

        assertTrue(result.allowed());
    }

    @Test
    void blocksRequestsAboveLimit() {
        FakeStringRedisTemplate redisTemplate = new FakeStringRedisTemplate(6L, 42L);
        RedisRateLimitService service = new RedisRateLimitService(redisTemplate, new RateLimitProperties());

        RateLimitCheckResult result = service.check(
                "auth",
                "ip:192.0.2.10",
                "POST:/api/auth/login",
                new RateLimitProperties.Rule(5, 60)
        );

        assertFalse(result.allowed());
    }

    private static class FakeStringRedisTemplate extends StringRedisTemplate {

        private final Long count;
        private final Long ttlSeconds;

        FakeStringRedisTemplate(Long count, Long ttlSeconds) {
            this.count = count;
            this.ttlSeconds = ttlSeconds;
        }

        @Override
        public <T> T execute(RedisScript<T> script, List<String> keys, Object... args) {
            return script.getResultType().cast(count);
        }

        @Override
        public Long getExpire(String key, TimeUnit timeUnit) {
            return ttlSeconds;
        }
    }
}
