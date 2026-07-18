package com.it.g.aifix.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record QualityRunIngestRequest(
        @NotBlank @Size(max = 128) String runId,
        String status,
        @Size(max = 500) String caseSource,
        String generatedAt,
        QualityThresholds thresholds,
        QualitySummary summary,
        @Size(max = 500) String reportJsonPath,
        @Size(max = 500) String reportMdPath,
        @Size(max = 1000) String failureReason,
        @Valid @NotEmpty List<QualityRunItemRequest> cases
) {

    public record QualityThresholds(
            BigDecimal minPassRate,
            BigDecimal defaultMinKeywordCoverage,
            BigDecimal defaultMinCitationCoverage
    ) {
    }

    public record QualitySummary(
            @JsonAlias("totalCases") Integer total,
            @JsonAlias("passedCases") Integer passed,
            @JsonAlias("failedCases") Integer failed,
            @JsonAlias({"pass_rate", "passRate"}) BigDecimal passRate,
            Integer responseOkCases,
            BigDecimal responseSuccessRate,
            BigDecimal averageKeywordCoverage,
            BigDecimal averageCitationCoverage
    ) {
    }

    public record QualityRunItemRequest(
            @JsonAlias("id") @NotBlank @Size(max = 128) String caseId,
            @Size(max = 255) String title,
            @JsonAlias("query") String queryText,
            Boolean responseOk,
            Boolean passed,
            Integer latencyMs,
            BigDecimal keywordCoverage,
            BigDecimal citationCoverage,
            @JsonAlias("actual_answer") String actualAnswer,
            @JsonAlias("actual_sources_json") Object actualSources,
            @JsonAlias("scores_json") Map<String, Object> scores,
            @JsonAlias({"failure_reason", "failureReason"}) @Size(max = 1000) String failureReason
    ) {
    }
}
