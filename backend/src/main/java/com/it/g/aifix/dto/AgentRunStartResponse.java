package com.it.g.aifix.dto;

public record AgentRunStartResponse(
        String runId,
        String status,
        boolean degraded,
        String outputJson,
        String workOrderId,
        String outputSummary
) {
}
