package com.it.g.aifix.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record QualityRunResponse(
        String runId,
        String status,
        String caseSource,
        int total,
        int passed,
        int failed,
        BigDecimal passRate,
        BigDecimal minPassRate,
        Map<String, Object> thresholds,
        Map<String, Object> summary,
        String failureReason,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public record Detail(
            QualityRunResponse run,
            List<Item> cases
    ) {
    }

    public record Item(
            String caseId,
            String title,
            String queryText,
            String actualAnswer,
            Object actualSources,
            Map<String, Object> scores,
            boolean passed,
            String failureReason,
            Integer latencyMs,
            LocalDateTime createdAt
    ) {
    }
}
