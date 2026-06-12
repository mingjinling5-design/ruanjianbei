package com.it.g.aifix.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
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
