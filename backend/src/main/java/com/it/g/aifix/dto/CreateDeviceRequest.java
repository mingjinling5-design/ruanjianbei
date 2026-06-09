package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateDeviceRequest(
        @NotBlank String deviceCode,
        @NotBlank String deviceName,
        String deviceModel,
        String category,
        String manufacturer,
        String area,
        String department,
        String runningStatus,
        String lastInspectionAt,
        String nextMaintenanceAt,
        String description
) {
}
