package com.it.g.aifix.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record SubmitSopRecordRequest(
        /** 正式模板 ID；缺省时由服务端绑定可持久化的通用安全基线。 */
        Long templateId,
        Long deviceId,
        String workOrderNo,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        Integer recordStatus,
        @NotNull JsonNode result,
        String abnormalDesc
) {
}
