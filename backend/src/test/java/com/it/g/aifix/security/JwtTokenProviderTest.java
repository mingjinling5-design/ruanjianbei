package com.it.g.aifix.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.JwtProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenProviderTest {

    @Test
    void createTokenAddsJtiClaim() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties("test-secret", 24L), new ObjectMapper());

        JwtTokenProvider.TokenDetails tokenDetails = provider.createTokenDetails(1L, "alice", List.of("USER"));
        AuthPrincipal principal = provider.parseToken(tokenDetails.token());

        assertNotNull(tokenDetails.jti());
        assertEquals(tokenDetails.jti(), principal.jti());
        assertEquals(1L, principal.userId());
        assertEquals("alice", principal.username());
        assertEquals(List.of("USER"), principal.roles());
    }

    @Test
    void expiredTokenIsRejected() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties("test-secret", 0L), new ObjectMapper());
        String token = provider.createToken(1L, "alice", List.of("USER"));

        assertThrows(BusinessException.class, () -> provider.parseToken(token));
    }
}
