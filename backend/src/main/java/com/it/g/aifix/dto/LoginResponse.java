package com.it.g.aifix.dto;

import java.util.List;

public record LoginResponse(
        String token,
        Long userId,
        String username,
        String role,
        List<String> roles
) {
}
