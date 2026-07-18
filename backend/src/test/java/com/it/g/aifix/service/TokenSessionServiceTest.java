package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.JwtProperties;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.JwtAuthInterceptor;
import com.it.g.aifix.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TokenSessionServiceTest {

    @Test
    void createSessionUsesTokenTtlAndCanValidate() {
        InMemoryRedisCacheService redis = new InMemoryRedisCacheService();
        TokenSessionService tokenSessionService = new TokenSessionService(redis, new ObjectMapper());
        JwtTokenProvider.TokenDetails tokenDetails = new JwtTokenProvider.TokenDetails(
                "token",
                "jti-1",
                Instant.now().plus(Duration.ofHours(24)),
                Duration.ofHours(24)
        );

        tokenSessionService.createSession(tokenDetails, 1L, "alice", List.of("USER"));

        assertEquals(Duration.ofHours(24), redis.ttls.get("aifix:auth:session:jti-1"));
        assertDoesNotThrow(() -> tokenSessionService.validate(
                new AuthPrincipal(1L, "alice", List.of("USER"), "jti-1", tokenDetails.expiresAt().getEpochSecond())
        ));
    }

    @Test
    void revokeDeletesSessionAndAddsBlacklistWithTtl() {
        InMemoryRedisCacheService redis = new InMemoryRedisCacheService();
        TokenSessionService tokenSessionService = new TokenSessionService(redis, new ObjectMapper());
        JwtTokenProvider.TokenDetails tokenDetails = new JwtTokenProvider.TokenDetails(
                "token",
                "jti-2",
                Instant.now().plus(Duration.ofHours(24)),
                Duration.ofHours(24)
        );
        AuthPrincipal principal = new AuthPrincipal(
                1L,
                "alice",
                List.of("USER"),
                "jti-2",
                tokenDetails.expiresAt().getEpochSecond()
        );
        tokenSessionService.createSession(tokenDetails, 1L, "alice", List.of("USER"));

        tokenSessionService.revoke(principal);

        assertEquals(Optional.empty(), redis.get("aifix:auth:session:jti-2"));
        assertEquals(true, redis.hasKey("aifix:auth:blacklist:jti-2"));
        assertThrows(BusinessException.class, () -> tokenSessionService.validate(principal));
    }

    @Test
    void invalidatingUserSessionsRejectsExistingTokens() {
        InMemoryRedisCacheService redis = new InMemoryRedisCacheService();
        TokenSessionService tokenSessionService = new TokenSessionService(redis, new ObjectMapper());
        JwtTokenProvider.TokenDetails tokenDetails = new JwtTokenProvider.TokenDetails(
                "token", "jti-version", Instant.now().plus(Duration.ofHours(24)), Duration.ofHours(24));
        AuthPrincipal principal = new AuthPrincipal(1L, "alice", List.of("USER"), "jti-version", tokenDetails.expiresAt().getEpochSecond());

        tokenSessionService.createSession(tokenDetails, 1L, "alice", List.of("USER"));
        tokenSessionService.invalidateUserSessions(1L);

        assertThrows(BusinessException.class, () -> tokenSessionService.validate(principal));
    }

    @Test
    void interceptorRejectsOldTokenAfterLogout() {
        InMemoryRedisCacheService redis = new InMemoryRedisCacheService();
        ObjectMapper objectMapper = new ObjectMapper();
        JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(new JwtProperties("test-secret", 24L), objectMapper);
        TokenSessionService tokenSessionService = new TokenSessionService(redis, objectMapper);
        JwtAuthInterceptor interceptor = new JwtAuthInterceptor(jwtTokenProvider, tokenSessionService);

        JwtTokenProvider.TokenDetails tokenDetails = jwtTokenProvider.createTokenDetails(1L, "alice", List.of("USER"));
        tokenSessionService.createSession(tokenDetails, 1L, "alice", List.of("USER"));

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("GET");
        when(request.getHeader("Authorization")).thenReturn("Bearer " + tokenDetails.token());

        assertDoesNotThrow(() -> interceptor.preHandle(request, mock(HttpServletResponse.class), new Object()));
        interceptor.afterCompletion(request, mock(HttpServletResponse.class), new Object(), null);

        tokenSessionService.revoke(jwtTokenProvider.parseToken(tokenDetails.token()));

        assertThrows(BusinessException.class, () -> interceptor.preHandle(request, mock(HttpServletResponse.class), new Object()));
    }

    private static class InMemoryRedisCacheService extends RedisCacheService {

        private final Map<String, String> values = new ConcurrentHashMap<>();
        private final Map<String, Instant> expiresAt = new ConcurrentHashMap<>();
        private final Map<String, Duration> ttls = new ConcurrentHashMap<>();

        InMemoryRedisCacheService() {
            super(null);
        }

        @Override
        public void set(String key, String value, Duration ttl) {
            values.put(key, value);
            ttls.put(key, ttl);
            if (ttl != null && !ttl.isZero() && !ttl.isNegative()) {
                expiresAt.put(key, Instant.now().plus(ttl));
            }
        }

        @Override
        public Optional<String> get(String key) {
            if (isExpired(key)) {
                return Optional.empty();
            }
            return Optional.ofNullable(values.get(key));
        }

        @Override
        public boolean delete(String key) {
            expiresAt.remove(key);
            ttls.remove(key);
            return values.remove(key) != null;
        }

        @Override
        public boolean hasKey(String key) {
            return get(key).isPresent();
        }

        @Override
        public long increment(String key) {
            long value = Long.parseLong(values.getOrDefault(key, "0")) + 1L;
            values.put(key, String.valueOf(value));
            return value;
        }

        private boolean isExpired(String key) {
            Instant expires = expiresAt.get(key);
            if (expires != null && !Instant.now().isBefore(expires)) {
                delete(key);
                return true;
            }
            return false;
        }
    }
}
