package com.it.g.aifix.service.eval;

import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagSourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class QualityRegressionMetricService {

    public EvalItemResult evaluate(
            String caseId,
            String actualAnswer,
            List<RagEvidence> actualSources,
            EvalCaseExpectation expectation
    ) {
        EvalCaseExpectation safeExpectation = expectation == null ? EvalCaseExpectation.empty() : expectation;
        List<RagEvidence> safeSources = actualSources == null ? List.of() : actualSources;
        String evaluationText = normalize(actualAnswer + "\n" + joinSourceText(safeSources));

        MetricResult answerNonEmpty = new MetricResult(
                "answer_non_empty",
                actualAnswer != null && !actualAnswer.isBlank(),
                actualAnswer != null && !actualAnswer.isBlank() ? 1.0D : 0.0D,
                Map.of()
        );

        List<String> missingKeywords = safeExpectation.expectedKeywords().stream()
                .filter(keyword -> !contains(evaluationText, keyword))
                .toList();
        double keywordCoverage = safeExpectation.expectedKeywords().isEmpty()
                ? 1.0D
                : (safeExpectation.expectedKeywords().size() - missingKeywords.size())
                / (double) safeExpectation.expectedKeywords().size();
        MetricResult expectedKeywordHit = new MetricResult(
                "expected_keyword_hit",
                keywordCoverage >= safeExpectation.minKeywordCoverage(),
                round4(keywordCoverage),
                Map.of("missing", missingKeywords, "threshold", safeExpectation.minKeywordCoverage())
        );

        List<ExpectedSource> missingSources = safeExpectation.expectedSources().stream()
                .filter(expected -> safeSources.stream().noneMatch(source -> matchesSource(expected, source)))
                .toList();
        double sourceCoverage = safeExpectation.expectedSources().isEmpty()
                ? 1.0D
                : (safeExpectation.expectedSources().size() - missingSources.size())
                / (double) safeExpectation.expectedSources().size();
        MetricResult sourceHit = new MetricResult(
                "source_hit",
                sourceCoverage >= safeExpectation.minSourceCoverage(),
                round4(sourceCoverage),
                Map.of("missing", missingSources, "threshold", safeExpectation.minSourceCoverage())
        );

        List<String> forbiddenHits = safeExpectation.forbiddenTexts().stream()
                .filter(text -> contains(evaluationText, text))
                .toList();
        MetricResult noForbiddenText = new MetricResult(
                "no_forbidden_text",
                forbiddenHits.isEmpty(),
                forbiddenHits.isEmpty() ? 1.0D : 0.0D,
                Map.of("forbiddenHits", forbiddenHits)
        );

        List<MetricResult> metrics = List.of(answerNonEmpty, expectedKeywordHit, sourceHit, noForbiddenText);
        List<String> failedMetrics = metrics.stream()
                .filter(metric -> !metric.passed())
                .map(MetricResult::name)
                .toList();
        boolean passed = failedMetrics.isEmpty();
        String failureReason = passed ? null : "caseId=" + caseId + " failed metrics: " + String.join(", ", failedMetrics);
        Map<String, MetricResult> scores = new LinkedHashMap<>();
        metrics.forEach(metric -> scores.put(metric.name(), metric));
        return new EvalItemResult(caseId, actualAnswer, safeSources, scores, passed, failureReason);
    }

    public RunSummary summarize(List<EvalItemResult> items, double minPassRate) {
        List<EvalItemResult> safeItems = items == null ? List.of() : items;
        int total = safeItems.size();
        int passed = (int) safeItems.stream().filter(EvalItemResult::passed).count();
        int failed = total - passed;
        double passRate = total == 0 ? 0.0D : round4(passed / (double) total);
        String status = passRate >= minPassRate ? "PASS" : "FAIL";
        return new RunSummary(total, passed, failed, passRate, minPassRate, status);
    }

    private boolean matchesSource(ExpectedSource expected, RagEvidence actual) {
        if (expected.documentId() != null && !expected.documentId().equals(actual.documentId())) {
            return false;
        }
        if (expected.chunkId() != null && !expected.chunkId().equals(actual.chunkId())) {
            return false;
        }
        if (expected.imageId() != null && !expected.imageId().equals(actual.imageId())) {
            return false;
        }
        if (expected.pageNo() != null && !expected.pageNo().equals(actual.pageNo())) {
            return false;
        }
        if (expected.titleContains() != null && !contains(actual.title(), expected.titleContains())) {
            return false;
        }
        return expected.contentContains() == null || contains(actual.content(), expected.contentContains());
    }

    private String joinSourceText(List<RagEvidence> sources) {
        List<String> parts = new ArrayList<>();
        for (RagEvidence source : sources) {
            add(parts, source.title());
            add(parts, source.content());
            add(parts, source.imageUrl());
            RagSourceLocation location = source.sourceLocation();
            if (location != null) {
                add(parts, location.fileName());
                add(parts, location.fileType());
                add(parts, location.sourceType());
                add(parts, location.sourceUrl());
                add(parts, location.viewerUrl());
                add(parts, location.sectionTitle());
            }
        }
        return String.join("\n", parts);
    }

    private void add(List<String> parts, String value) {
        if (value != null && !value.isBlank()) {
            parts.add(value);
        }
    }

    private boolean contains(String haystack, String needle) {
        if (needle == null || needle.isBlank()) {
            return true;
        }
        return normalize(haystack).contains(normalize(needle));
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private double round4(double value) {
        return Math.round(value * 10000.0D) / 10000.0D;
    }

    public record EvalCaseExpectation(
            List<String> expectedKeywords,
            List<ExpectedSource> expectedSources,
            List<String> forbiddenTexts,
            double minKeywordCoverage,
            double minSourceCoverage
    ) {
        public static EvalCaseExpectation empty() {
            return new EvalCaseExpectation(List.of(), List.of(), List.of(), 1.0D, 1.0D);
        }
    }

    public record ExpectedSource(
            Long documentId,
            Long chunkId,
            Long imageId,
            Integer pageNo,
            String titleContains,
            String contentContains
    ) {
    }

    public record MetricResult(
            String name,
            boolean passed,
            double score,
            Map<String, Object> details
    ) {
    }

    public record EvalItemResult(
            String caseId,
            String actualAnswer,
            List<RagEvidence> actualSources,
            Map<String, MetricResult> scores,
            boolean passed,
            String failureReason
    ) {
    }

    public record RunSummary(
            int total,
            int passed,
            int failed,
            double passRate,
            double minPassRate,
            String status
    ) {
    }
}
