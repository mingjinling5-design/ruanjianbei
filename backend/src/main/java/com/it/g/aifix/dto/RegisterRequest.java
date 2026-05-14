package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank String username,
        @NotBlank @Size(min = 6, max = 64) String password,
        String realName,
        String phone,
        String email
) {
}
