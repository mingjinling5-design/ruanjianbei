package com.it.g.aifix.service;

import com.it.g.aifix.config.RateLimitProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Service
public class RedisRateLimitService {

    private static final RedisScript<Long> RATE_LIMIT_SCRIPT = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            else
                local ttl = redis.call('PTTL', KEYS[1])
                if ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                end
            end
            return current
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;

    public RedisRateLimitService(StringRedisTemplate redisTemplate, RateLimitProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public RateLimitCheckResult check(
            String group,
            String subject,
            String api,
            RateLimitProperties.Rule rule
    ) {
        String key = buildKey(group, subject, api);
        Duration window = Duration.ofSeconds(rule.getWindowSeconds());
        Long count = redisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                List.of(key),
                String.valueOf(window.toMillis())
        );
        long current = count == null ? 1L : count;
        long retryAfterSeconds = resolveRetryAfterSeconds(key, window);
        if (current > rule.getMaxRequests()) {
            return RateLimitCheckResult.blocked(group, key, current, rule.getMaxRequests(), retryAfterSeconds);
        }
        return RateLimitCheckResult.allowed(group, key, current, rule.getMaxRequests(), retryAfterSeconds);
    }

    private String buildKey(String group, String subject, String api) {
        return properties.getKeyPrefix()
                + ":" + normalize(group)
                + ":" + digest(subject)
                + ":" + digest(api);
    }

    private long resolveRetryAfterSeconds(String key, Duration fallback) {
        Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        if (ttl == null || ttl < 0) {
            return Math.max(1, fallback.toSeconds());
        }
        return Math.max(1, ttl);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "default";
        }
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
    }

    private String digest(String value) {
        String safeValue = value == null ? "" : value;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(safeValue.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException exception) {
            return Integer.toHexString(safeValue.hashCode());
        }
    }

    public record RateLimitCheckResult(
            boolean allowed,
            String group,
            String key,
            long current,
            long limit,
            long retryAfterSeconds
    ) {

        public static RateLimitCheckResult allowed(
                String group,
                String key,
                long current,
                long limit,
                long retryAfterSeconds
        ) {
            return new RateLimitCheckResult(true, group, key, current, limit, retryAfterSeconds);
        }

        public static RateLimitCheckResult blocked(
                String group,
                String key,
                long current,
                long limit,
                long retryAfterSeconds
        ) {
            return new RateLimitCheckResult(false, group, key, current, limit, retryAfterSeconds);
        }
    }
}
