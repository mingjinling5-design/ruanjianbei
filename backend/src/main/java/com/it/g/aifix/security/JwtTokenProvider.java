package com.it.g.aifix.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.JwtProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;

    public JwtTokenProvider(JwtProperties jwtProperties, ObjectMapper objectMapper) {
        this.jwtProperties = jwtProperties;
        this.objectMapper = objectMapper;
    }

    public String createToken(Long userId, String username, List<String> roles) {
        return createTokenDetails(userId, username, roles).token();
    }

    public TokenDetails createTokenDetails(Long userId, String username, List<String> roles) {
        try {
            Duration ttl = Duration.ofHours(jwtProperties.expireHours());
            Instant issuedAt = Instant.now();
            Instant expiresAt = issuedAt.plus(ttl);
            String jti = UUID.randomUUID().toString();

            Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", userId.toString());
            payload.put("jti", jti);
            payload.put("username", username);
            payload.put("roles", roles);
            payload.put("iat", issuedAt.getEpochSecond());
            payload.put("exp", expiresAt.getEpochSecond());

            String headerPart = base64Url(objectMapper.writeValueAsBytes(header));
            String payloadPart = base64Url(objectMapper.writeValueAsBytes(payload));
            String signaturePart = sign(headerPart + "." + payloadPart);
            return new TokenDetails(headerPart + "." + payloadPart + "." + signaturePart, jti, expiresAt, ttl);
        } catch (Exception exception) {
            throw new BusinessException(500, "Token generation failed");
        }
    }

    public AuthPrincipal parseToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new BusinessException(401, "Token format invalid");
            }
            String expectedSignature = sign(parts[0] + "." + parts[1]);
            if (!constantTimeEquals(expectedSignature, parts[2])) {
                throw new BusinessException(401, "Token signature invalid");
            }

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> payload = objectMapper.readValue(payloadBytes, new TypeReference<>() {
            });
            Number exp = (Number) payload.get("exp");
            if (exp == null || Instant.now().getEpochSecond() >= exp.longValue()) {
                throw new BusinessException(401, "Token expired");
            }

            Long userId = Long.valueOf((String) payload.get("sub"));
            String jti = (String) payload.get("jti");
            if (jti == null || jti.isBlank()) {
                throw new BusinessException(401, "Token missing jti");
            }
            String username = (String) payload.get("username");
            List<String> roles = objectMapper.convertValue(payload.get("roles"), new TypeReference<>() {
            });
            return new AuthPrincipal(userId, username, roles, jti, exp.longValue());
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(401, "Token parse failed");
        }
    }

    private String sign(String content) throws Exception {
        Mac mac = Mac.getInstance(HMAC_SHA256);
        SecretKeySpec keySpec = new SecretKeySpec(jwtProperties.secret().getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
        mac.init(keySpec);
        return base64Url(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left.length() != right.length()) {
            return false;
        }
        int result = 0;
        for (int index = 0; index < left.length(); index++) {
            result |= left.charAt(index) ^ right.charAt(index);
        }
        return result == 0;
    }

    public record TokenDetails(String token, String jti, Instant expiresAt, Duration ttl) {
    }
}
