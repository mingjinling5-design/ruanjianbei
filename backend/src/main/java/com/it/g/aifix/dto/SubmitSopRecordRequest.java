package com.it.g.aifix.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record SubmitSopRecordRequest(
        @NotNull Long templateId,
        Long deviceId,
        String workOrderNo,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        Integer recordStatus,
        @NotNull JsonNode result,
        String abnormalDesc
) {
}
