package com.it.g.aifix.agent.tool;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AgentToolContext(
        Long userId,
        String role,
        String conversationId,
        String runId,
        String requestId,
        Map<String, Object> metadata
) {
    public AgentToolContext {
        metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    public static AgentToolContext anonymous() {
        return new AgentToolContext(null, null, null, null, null, Map.of());
    }
}
