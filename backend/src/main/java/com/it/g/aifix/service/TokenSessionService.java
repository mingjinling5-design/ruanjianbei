package com.it.g.aifix.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.JwtTokenProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TokenSessionService {

    static final String SESSION_PREFIX = "aifix:auth:session:";
    static final String BLACKLIST_PREFIX = "aifix:auth:blacklist:";
    static final String USER_VERSION_PREFIX = "aifix:auth:user-version:";

    private final RedisCacheService redisCacheService;
    private final ObjectMapper objectMapper;

    public TokenSessionService(RedisCacheService redisCacheService, ObjectMapper objectMapper) {
        this.redisCacheService = redisCacheService;
        this.objectMapper = objectMapper;
    }

    public void createSession(JwtTokenProvider.TokenDetails tokenDetails, Long userId, String username, List<String> roles) {
        try {
            Map<String, Object> session = new LinkedHashMap<>();
            session.put("jti", tokenDetails.jti());
            session.put("userId", userId);
            session.put("username", username);
            session.put("roles", roles);
            session.put("userVersion", redisCacheService.get(userVersionKey(userId)).orElse("0"));
            session.put("expiresAtEpochSecond", tokenDetails.expiresAt().getEpochSecond());
            redisCacheService.set(sessionKey(tokenDetails.jti()), objectMapper.writeValueAsString(session), tokenDetails.ttl());
        } catch (Exception exception) {
            throw new BusinessException(500, "Token session creation failed");
        }
    }

    public void validate(AuthPrincipal principal) {
        String jti = requireJti(principal);
        if (redisCacheService.hasKey(blacklistKey(jti))) {
            throw new BusinessException(401, "Token revoked");
        }

        String sessionJson = redisCacheService.get(sessionKey(jti))
                .orElseThrow(() -> new BusinessException(401, "Token session expired"));
        try {
            Map<String, Object> session = objectMapper.readValue(sessionJson, new TypeReference<>() {
            });
            Number sessionUserId = (Number) session.get("userId");
            if (sessionUserId == null || !principal.userId().equals(sessionUserId.longValue())) {
                throw new BusinessException(401, "Token session mismatch");
            }
            String sessionVersion = String.valueOf(session.getOrDefault("userVersion", "0"));
            String currentVersion = redisCacheService.get(userVersionKey(principal.userId())).orElse("0");
            if (!sessionVersion.equals(currentVersion)) {
                throw new BusinessException(401, "Token no longer valid");
            }
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(401, "Token session invalid");
        }
    }

    public void revoke(AuthPrincipal principal) {
        String jti = requireJti(principal);
        redisCacheService.delete(sessionKey(jti));
        redisCacheService.set(blacklistKey(jti), "revoked", remainingTtl(principal));
    }

    public void invalidateUserSessions(Long userId) {
        if (userId == null) {
            return;
        }
        redisCacheService.increment(userVersionKey(userId));
    }

    private String requireJti(AuthPrincipal principal) {
        if (principal == null || principal.jti() == null || principal.jti().isBlank()) {
            throw new BusinessException(401, "Token missing jti");
        }
        return principal.jti();
    }

    private Duration remainingTtl(AuthPrincipal principal) {
        Long expiresAt = principal.expiresAtEpochSecond();
        if (expiresAt == null) {
            return Duration.ofSeconds(1);
        }
        long seconds = expiresAt - Instant.now().getEpochSecond();
        return Duration.ofSeconds(Math.max(seconds, 1));
    }

    private String sessionKey(String jti) {
        return SESSION_PREFIX + jti;
    }

    private String blacklistKey(String jti) {
        return BLACKLIST_PREFIX + jti;
    }

    private String userVersionKey(Long userId) {
        return USER_VERSION_PREFIX + userId;
    }
}
