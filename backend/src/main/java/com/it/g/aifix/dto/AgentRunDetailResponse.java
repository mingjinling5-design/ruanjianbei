package com.it.g.aifix.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AgentRunDetailResponse(
        String runId,
        String conversationId,
        String workOrderId,
        Long userId,
        String agentType,
        String status,
        String inputJson,
        String outputJson,
        String outputSummary,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        List<AgentRunStepDetail> steps
) {
    public record AgentRunStepDetail(
            Integer stepIndex,
            String stepType,
            String toolName,
            String status,
            String requestJson,
            String responseJson,
            String errorMessage,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
    }
}
