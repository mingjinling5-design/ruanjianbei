package com.it.g.aifix.service.eval;

import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class QualityRegressionMetricServiceTest {

    private final QualityRegressionMetricService service = new QualityRegressionMetricService();

    @Test
    void evaluatesDeterministicMetricsAndPassesCase() {
        RagEvidence evidence = new RagEvidence(
                RagEvidenceType.TEXT,
                10L,
                20L,
                null,
                "DX-2025 fan maintenance",
                "DX-2025 E03 temperature rise: inspect fan and reset relay.",
                null,
                3,
                0.91D,
                Map.of("source", "keyword")
        );
        QualityRegressionMetricService.EvalCaseExpectation expectation =
                new QualityRegressionMetricService.EvalCaseExpectation(
                        List.of("DX-2025", "E03", "fan"),
                        List.of(new QualityRegressionMetricService.ExpectedSource(10L, 20L, null, 3, null, "temperature")),
                        List.of("cannot determine"),
                        1.0D,
                        1.0D
                );

        QualityRegressionMetricService.EvalItemResult result = service.evaluate(
                "case-pass",
                "Inspect the fan for DX-2025 E03 temperature rise.",
                List.of(evidence),
                expectation
        );

        assertThat(result.passed()).isTrue();
        assertThat(result.failureReason()).isNull();
        assertThat(result.scores().get("answer_non_empty").passed()).isTrue();
        assertThat(result.scores().get("expected_keyword_hit").score()).isEqualTo(1.0D);
        assertThat(result.scores().get("source_hit").passed()).isTrue();
        assertThat(result.scores().get("no_forbidden_text").passed()).isTrue();
    }

    @Test
    void reportsFailedMetricNamesWithCaseId() {
        QualityRegressionMetricService.EvalCaseExpectation expectation =
                new QualityRegressionMetricService.EvalCaseExpectation(
                        List.of("VF-800", "overload"),
                        List.of(new QualityRegressionMetricService.ExpectedSource(99L, null, null, null, null, null)),
                        List.of("hallucinated"),
                        1.0D,
                        1.0D
                );

        QualityRegressionMetricService.EvalItemResult result = service.evaluate(
                "case-fail",
                "hallucinated answer",
                List.of(),
                expectation
        );

        assertThat(result.passed()).isFalse();
        assertThat(result.failureReason())
                .contains("caseId=case-fail")
                .contains("expected_keyword_hit")
                .contains("source_hit")
                .contains("no_forbidden_text");
        assertThat(result.scores().get("answer_non_empty").passed()).isTrue();
    }

    @Test
    void summarizesRunWithThreshold() {
        QualityRegressionMetricService.EvalItemResult pass = new QualityRegressionMetricService.EvalItemResult(
                "a",
                "answer",
                List.of(),
                Map.of(),
                true,
                null
        );
        QualityRegressionMetricService.EvalItemResult fail = new QualityRegressionMetricService.EvalItemResult(
                "b",
                "",
                List.of(),
                Map.of(),
                false,
                "caseId=b failed metrics: answer_non_empty"
        );

        QualityRegressionMetricService.RunSummary summary = service.summarize(List.of(pass, fail), 0.75D);

        assertThat(summary.total()).isEqualTo(2);
        assertThat(summary.passed()).isEqualTo(1);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.passRate()).isEqualTo(0.5D);
        assertThat(summary.status()).isEqualTo("FAIL");
    }
}
