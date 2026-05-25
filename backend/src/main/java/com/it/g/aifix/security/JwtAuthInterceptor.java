package com.it.g.aifix.security;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.service.TokenSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JwtAuthInterceptor implements HandlerInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenSessionService tokenSessionService;

    public JwtAuthInterceptor(JwtTokenProvider jwtTokenProvider, TokenSessionService tokenSessionService) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenSessionService = tokenSessionService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        AuthPrincipal principal = jwtTokenProvider.parseToken(extractToken(request));
        tokenSessionService.validate(principal);

        if (handler instanceof HandlerMethod handlerMethod) {
            RequireRoles requireRoles = handlerMethod.getMethodAnnotation(RequireRoles.class);
            if (requireRoles == null) {
                requireRoles = handlerMethod.getBeanType().getAnnotation(RequireRoles.class);
            }
            if (requireRoles != null && !principal.hasAnyRole(requireRoles.value())) {
                throw new BusinessException(403, "Permission denied");
            }
        }
        UserContextHolder.set(principal);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContextHolder.clear();
    }

    private String extractToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BusinessException(401, "Missing Authorization token");
        }
        return authorization.substring("Bearer ".length());
    }
}
