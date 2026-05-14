package com.it.g.aifix.security;

import java.util.List;

public record AuthPrincipal(Long userId, String username, List<String> roles) {

    public boolean hasAnyRole(String[] requiredRoles) {
        for (String requiredRole : requiredRoles) {
            if (roles.contains(requiredRole)) {
                return true;
            }
        }
        return false;
    }
}
