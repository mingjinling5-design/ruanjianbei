package com.it.g.aifix.security;

import java.util.List;

public record AuthPrincipal(
        Long userId,
        String username,
        List<String> roles,
        String jti,
        Long expiresAtEpochSecond
) {
    private static final String ADMINISTRATOR = "ADMINISTRATOR";
    private static final String REVIEWER = "REVIEWER";

    public AuthPrincipal(Long userId, String username, List<String> roles) {
        this(userId, username, roles, null, null);
    }

    public boolean hasAnyRole(String[] requiredRoles) {
        for (String requiredRole : requiredRoles) {
            if (REVIEWER.equalsIgnoreCase(requiredRole)) {
                continue;
            }
            if (hasRole(requiredRole)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasRole(String role) {
        if (role == null || role.isBlank() || roles == null) {
            return false;
        }
        return roles.stream().anyMatch(existing -> role.equalsIgnoreCase(existing));
    }

    public boolean isAdministrator() {
        return hasRole(ADMINISTRATOR);
    }
}
