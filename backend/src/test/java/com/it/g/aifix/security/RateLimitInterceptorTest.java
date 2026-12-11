package com.it.g.aifix.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.RateLimitProperties;
import com.it.g.aifix.service.RedisRateLimitService;
import com.it.g.aifix.service.RedisRateLimitService.RateLimitCheckResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitInterceptorTest {

    private final RateLimitProperties properties = new RateLimitProperties();
    private final CapturingRateLimitService rateLimitService = new CapturingRateLimitService(properties);
    private final RateLimitInterceptor interceptor = new RateLimitInterceptor(
            rateLimitService,
            properties,
            new ObjectMapper()
    );

    @AfterEach
    void clearUserContext() {
        UserContextHolder.clear();
    }

    @Test
    void healthCheckIsNotRateLimited() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals(0, rateLimitService.calls);
    }

    @Test
    void chatRequestUsesAuthenticatedUserSubject() throws Exception {
        UserContextHolder.set(new AuthPrincipal(42L, "alice", List.of("USER")));
        MockHttpServletRequest request = request("POST", "/api/ai/chat");
        MockHttpServletResponse response = new MockHttpServletResponse();
        rateLimitService.nextResult = RateLimitCheckResult.allowed("chat", "key", 1, 20, 60);

        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals("chat", rateLimitService.group);
        assertEquals("user:42", rateLimitService.subject);
        assertEquals("POST:/api/ai/chat", rateLimitService.api);
    }

    @Test
    void anonymousLoginUsesIpSubject() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.setRemoteAddr("192.0.2.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        rateLimitService.nextResult = RateLimitCheckResult.allowed("auth", "key", 1, 5, 60);

        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals("auth", rateLimitService.group);
        assertEquals("ip:192.0.2.10", rateLimitService.subject);
        assertEquals("POST:/api/auth/login", rateLimitService.api);
    }

    @Test
    void overLimitWrites429ApiResponse() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/ai/vision/extract");
        MockHttpServletResponse response = new MockHttpServletResponse();
        rateLimitService.nextResult = RateLimitCheckResult.blocked("search", "key", 61, 60, 12);

        assertFalse(interceptor.preHandle(request, response, new Object()));

        assertEquals(429, response.getStatus());
        assertEquals("12", response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("\"code\":429"));
        assertTrue(response.getContentAsString().contains("Requests are too frequent"));
    }

    @Test
    void forgedForwardedForHeaderCannotBypassIpLimitByDefault() throws Exception {
        // 攻击者每次请求换一个 X-Forwarded-For，如果被采信就能绕开登录限流。
        properties.setTrustForwardedHeaders(false);

        String firstSubject = captureLoginSubject("203.0.113.1");
        String secondSubject = captureLoginSubject("203.0.113.2");

        assertEquals("ip:192.0.2.10", firstSubject);
        assertEquals("ip:192.0.2.10", secondSubject, "forged header must not change the limiter subject");
    }

    @Test
    void forwardedHeadersAreHonouredWhenExplicitlyTrusted() throws Exception {
        properties.setTrustForwardedHeaders(true);

        String subject = captureLoginSubject("203.0.113.1");

        assertEquals("ip:203.0.113.1", subject);
    }

    private String captureLoginSubject(String forwardedFor) throws Exception {
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.setRemoteAddr("192.0.2.10");
        request.addHeader("X-Forwarded-For", forwardedFor);
        rateLimitService.nextResult = RateLimitCheckResult.allowed("auth", "key", 1, 5, 60);

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        return rateLimitService.subject;
    }

    @Test
    void routesAreGroupedByCostSurface() {
        assertEquals("auth", interceptor.resolveGroup(request("POST", "/api/auth/login")));
        assertEquals("chat", interceptor.resolveGroup(request("POST", "/api/ai/chat/stream")));
        assertEquals("upload", interceptor.resolveGroup(request("POST", "/api/upload")));
        assertEquals("upload", interceptor.resolveGroup(request("POST", "/api/knowledge/documents")));
        assertEquals("search", interceptor.resolveGroup(request("POST", "/api/knowledge/search/hybrid")));
        assertEquals("admin", interceptor.resolveGroup(request("POST", "/api/audit/1/approve")));
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setAttribute("org.springframework.web.servlet.HandlerMapping.bestMatchingPattern", path);
        return request;
    }

    private static class CapturingRateLimitService extends RedisRateLimitService {

        private RateLimitCheckResult nextResult = RateLimitCheckResult.allowed("default", "key", 1, 1, 60);
        private int calls;
        private String group;
        private String subject;
        private String api;

        CapturingRateLimitService(RateLimitProperties properties) {
            super(null, properties);
        }

        @Override
        public RateLimitCheckResult check(
                String group,
                String subject,
                String api,
                RateLimitProperties.Rule rule
        ) {
            this.calls++;
            this.group = group;
            this.subject = subject;
            this.api = api;
            return nextResult;
        }
    }
}
