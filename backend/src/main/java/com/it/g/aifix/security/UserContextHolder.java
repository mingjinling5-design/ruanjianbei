package com.it.g.aifix.security;

import com.it.g.aifix.common.BusinessException;

public final class UserContextHolder {

    private static final ThreadLocal<AuthPrincipal> CONTEXT = new ThreadLocal<>();

    private UserContextHolder() {
    }

    public static void set(AuthPrincipal principal) {
        CONTEXT.set(principal);
    }

    public static AuthPrincipal get() {
        AuthPrincipal principal = CONTEXT.get();
        if (principal == null) {
            throw new BusinessException(401, "用户未登录");
        }
        return principal;
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
