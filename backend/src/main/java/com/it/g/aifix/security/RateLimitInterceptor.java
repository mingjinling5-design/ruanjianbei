package com.it.g.aifix.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.RateLimitProperties;
import com.it.g.aifix.service.RedisRateLimitService;
import com.it.g.aifix.service.RedisRateLimitService.RateLimitCheckResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.util.AntPathMatcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
    private static final String AUTH = "auth";
    private static final String CHAT = "chat";
    private static final String UPLOAD = "upload";
    private static final String SEARCH = "search";
    private static final String ADMIN = "admin";
    private static final String DEFAULT = "default";

    private static final List<String> EXCLUDED_PATTERNS = List.of(
            "/api/health",
            "/doc.html",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**",
            "/webjars/**",
            "/error"
    );
    private static final List<String> AUTH_PATTERNS = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/auth/logout"
    );
    private static final List<String> CHAT_PATTERNS = List.of(
            "/api/ai/chat",
            "/api/ai/chat/stream",
            "/api/chat",
            "/api/agent/work-orders/draft",
            "/api/agent/work-orders/draft/stream"
    );
    private static final List<String> SEARCH_PATTERNS = List.of(
            "/api/knowledge/search",
            "/api/knowledge/search/**",
            "/api/search/multimodal",
            "/api/ai/embedding",
            "/api/ai/vision/extract"
    );
    private static final List<String> ADMIN_PATTERNS = List.of(
            "/api/audit/**",
            "/api/users",
            "/api/feedback/**",
            "/api/knowledge/index-tasks/**",
            "/api/knowledge/documents/*/approve",
            "/api/knowledge/documents/*/reject",
            "/api/knowledge/images/*/describe",
            "/api/knowledge/images/*/reindex",
            "/api/agent/tool-confirmations/**"
    );

    private final RedisRateLimitService rateLimitService;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public RateLimitInterceptor(
            RedisRateLimitService rateLimitService,
            RateLimitProperties properties,
            ObjectMapper objectMapper
    ) {
        this.rateLimitService = rateLimitService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (!properties.isEnabled() || shouldSkip(request)) {
            return true;
        }

        String group = resolveGroup(request);
        RateLimitProperties.Rule rule = properties.ruleFor(group);
        try {
            RateLimitCheckResult result = rateLimitService.check(group, resolveSubject(request), resolveApi(request), rule);
            if (result.allowed()) {
                return true;
            }
            writeTooManyRequests(response, result.retryAfterSeconds());
            return false;
        } catch (RuntimeException exception) {
            log.warn("Rate limit check failed for group {}", group, exception);
            if (properties.isFailOpen()) {
                return true;
            }
            writeTooManyRequests(response, rule.getWindowSeconds());
            return false;
        }
    }

    String resolveGroup(HttpServletRequest request) {
        String path = requestPath(request);
        String method = request.getMethod();
        if (matchesAny(AUTH_PATTERNS, path)) {
            return AUTH;
        }
        if (matchesAny(CHAT_PATTERNS, path)) {
            return CHAT;
        }
        if ("POST".equalsIgnoreCase(method) && (pathMatcher.match("/api/upload/**", path) || "/api/upload".equals(path))) {
            return UPLOAD;
        }
        if ("POST".equalsIgnoreCase(method) && "/api/knowledge/documents".equals(path)) {
            return UPLOAD;
        }
        if (matchesAny(SEARCH_PATTERNS, path)) {
            return SEARCH;
        }
        if (matchesAny(ADMIN_PATTERNS, path)) {
            return ADMIN;
        }
        return DEFAULT;
    }

    private boolean shouldSkip(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return matchesAny(EXCLUDED_PATTERNS, requestPath(request));
    }

    private boolean matchesAny(List<String> patterns, String path) {
        return patterns.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private String resolveSubject(HttpServletRequest request) {
        AuthPrincipal principal = currentPrincipal();
        if (principal != null && principal.userId() != null) {
            return "user:" + principal.userId();
        }
        return "ip:" + clientIp(request);
    }

    private AuthPrincipal currentPrincipal() {
        try {
            return UserContextHolder.get();
        } catch (BusinessException exception) {
            return null;
        }
    }

    private String resolveApi(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String apiPath = pattern instanceof String value ? value : requestPath(request);
        return request.getMethod() + ":" + apiPath;
    }

    private String requestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private String clientIp(HttpServletRequest request) {
        // X-Forwarded-For / X-Real-IP 由客户端任意构造。直接采信会让攻击者每发一次
        // 登录请求就换一个"IP"，从而绕开按 IP 计数的限流。只有显式开启
        // aifix.rate-limit.trust-forwarded-headers（部署在可信反代之后）才使用它们。
        if (properties.isTrustForwardedHeaders()) {
            String forwardedFor = request.getHeader("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                return forwardedFor.split(",")[0].trim();
            }
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return realIp.trim();
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null || remoteAddr.isBlank() ? "unknown" : remoteAddr;
    }

    private void writeTooManyRequests(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, retryAfterSeconds)));
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(429, "Requests are too frequent, please try again later"));
    }
}
