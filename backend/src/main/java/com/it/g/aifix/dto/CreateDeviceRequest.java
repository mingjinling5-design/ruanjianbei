package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateDeviceRequest(
        @NotBlank String deviceCode,
        @NotBlank String deviceName,
        @NotBlank String deviceModel,
        String category,
        String manufacturer,
        String description
) {
}
