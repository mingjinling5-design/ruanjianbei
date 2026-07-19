package com.it.g.aifix.service.eval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.QualityRunIngestRequest;
import com.it.g.aifix.dto.response.QualityRunResponse;
import com.it.g.aifix.entity.EvalRun;
import com.it.g.aifix.entity.EvalRunItem;
import com.it.g.aifix.mapper.EvalRunItemMapper;
import com.it.g.aifix.mapper.EvalRunMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QualityRunServiceTest {

    @Test
    void ingestRecalculatesAuthoritativeSummaryFromCaseDetails() {
        EvalRunMapper runMapper = mock(EvalRunMapper.class);
        EvalRunItemMapper itemMapper = mock(EvalRunItemMapper.class);
        when(runMapper.selectOne(any())).thenReturn(null);
        when(runMapper.insert(any(EvalRun.class))).thenAnswer(invocation -> {
            EvalRun run = invocation.getArgument(0);
            run.setId(1L);
            return 1;
        });
        QualityRunService service = new QualityRunService(runMapper, itemMapper, new ObjectMapper());

        QualityRunIngestRequest request = new QualityRunIngestRequest(
                "run-20260717",
                "PASS",
                "eval_cases.json",
                "2026-07-17T15:50:36+08:00",
                new QualityRunIngestRequest.QualityThresholds(
                        new BigDecimal("0.8"),
                        new BigDecimal("0.5"),
                        new BigDecimal("0.5")
                ),
                new QualityRunIngestRequest.QualitySummary(
                        999,
                        999,
                        0,
                        BigDecimal.ONE,
                        2,
                        BigDecimal.ONE,
                        new BigDecimal("0.75"),
                        BigDecimal.ONE
                ),
                "report.json",
                "report.md",
                null,
                List.of(
                        item("case-pass", true),
                        item("case-fail", false)
                )
        );

        QualityRunResponse response = service.ingest(request);

        assertThat(response.status()).isEqualTo("FAIL");
        assertThat(response.total()).isEqualTo(2);
        assertThat(response.passed()).isEqualTo(1);
        assertThat(response.failed()).isEqualTo(1);
        assertThat(response.passRate()).isEqualByComparingTo("0.5000");
        assertThat(response.summary()).containsEntry("status", "FAIL");
        assertThat(response.summary().get("total")).isEqualTo(2);

        ArgumentCaptor<EvalRun> runCaptor = ArgumentCaptor.forClass(EvalRun.class);
        verify(runMapper).insert(runCaptor.capture());
        assertThat(runCaptor.getValue().getStatus()).isEqualTo("FAIL");
        assertThat(runCaptor.getValue().getTotal()).isEqualTo(2);
        assertThat(runCaptor.getValue().getPassRate()).isEqualByComparingTo("0.5000");
        verify(itemMapper, times(2)).insert(any(EvalRunItem.class));
    }

    private QualityRunIngestRequest.QualityRunItemRequest item(String caseId, boolean passed) {
        return new QualityRunIngestRequest.QualityRunItemRequest(
                caseId,
                caseId,
                "test query",
                true,
                passed,
                120,
                passed ? BigDecimal.ONE : BigDecimal.ZERO,
                BigDecimal.ONE,
                "answer",
                List.of(Map.of("documentId", 1)),
                Map.of("answer_non_empty", Map.of("passed", passed)),
                passed ? null : "expected_keyword_hit"
        );
    }
}
