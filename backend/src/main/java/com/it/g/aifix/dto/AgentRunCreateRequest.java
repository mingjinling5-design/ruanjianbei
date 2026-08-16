package com.it.g.aifix.dto;

import java.util.List;
import java.util.Map;

public record AgentRunCreateRequest(
        String conversationId,
        String query,
        Long deviceId,
        String deviceModel,
        String inspectionLevel,
        List<String> selectedMessageIds,
        Map<String, Object> metadata,
        String workOrderId
) {
}
