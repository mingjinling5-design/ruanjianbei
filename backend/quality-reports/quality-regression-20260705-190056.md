# Chat RAG Quality Regression

- Generated at: 2026-07-05T19:00:56.4799527+08:00
- Base URL: http://localhost:18080
- Case source: D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: PASS
- Min pass rate: 0
- Provider mode: embedding=qwen, rerank=qwen, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 28 |
| Passed cases | 17 |
| Failed cases | 11 |
| Pass rate | 0.6071 |
| Response success rate | 0.9643 |
| Average keyword coverage | 0.4226 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | FAIL | 0 | 1 | 0 | 8640ms | caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit |
| rag-vf800-overload-basic | PASS | 0.25 | 1 | 1 | 580ms |  |
| fault-compressor-vibration | PASS | 0.75 | 1 | 5 | 647ms |  |
| fault-inverter-overload | PASS | 0.5 | 1 | 5 | 575ms |  |
| fault-motor-e03 | FAIL | 0 | 1 | 0 | 373ms | caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit |
| fault-bearing-temperature | PASS | 0.75 | 1 | 6 | 558ms |  |
| fault-startup-failure | PASS | 0.5 | 1 | 5 | 628ms |  |
| fault-exhaust-temperature | PASS | 0.5 | 1 | 5 | 556ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 682ms |  |
| safety-lockout-tagout | FAIL | 0 | 1 | 5 | 514ms | caseId=safety-lockout-tagout failed metrics: expected_keyword_hit |
| safety-high-voltage | PASS | 0.5 | 1 | 5 | 560ms |  |
| safety-live-work-restriction | FAIL | 0 | 1 | 0 | 469ms | caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit |
| safety-ppe-requirements | FAIL | 0 | 1 | 5 | 558ms | caseId=safety-ppe-requirements failed metrics: expected_keyword_hit |
| parts-bearing-replacement-cycle | PASS | 0.5 | 1 | 6 | 574ms |  |
| parts-torque-value | PASS | 1 | 1 | 5 | 540ms |  |
| parts-lubricant-spec | PASS | 0.75 | 1 | 6 | 558ms |  |
| parts-sensor-calibration | FAIL | 0 | 1 | 0 | 549ms | caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit |
| parts-filter-replacement | FAIL | 0.25 | 1 | 5 | 584ms | caseId=parts-filter-replacement failed metrics: expected_keyword_hit |
| sop-daily-inspection | PASS | 0.5 | 1 | 5 | 520ms |  |
| sop-pre-startup-check | PASS | 0.5 | 1 | 5 | 586ms |  |
| sop-fault-reporting | PASS | 0.5 | 1 | 5 | 575ms |  |
| sop-maintenance-acceptance | PASS | 0.5 | 1 | 5 | 616ms |  |
| sop-preventive-maintenance | FAIL | 0.25 | 1 | 5 | 567ms | caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit |
| edge-unrelated-query | PASS | 1 | 1 | 3 | 523ms |  |
| edge-empty-query | FAIL | 1 | 1 | 0 | 3ms | eval case is missing query/text/question |
| edge-nonexistent-part | FAIL | 0 | 1 | 0 | 388ms | caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit |
| edge-multi-device-mix | FAIL | 0 | 1 | 0 | 384ms | caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit |
| edge-colloquial-query | PASS | 0.3333 | 1 | 2 | 456ms |  |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit
- `fault-motor-e03`: caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit
- `safety-lockout-tagout`: caseId=safety-lockout-tagout failed metrics: expected_keyword_hit
- `safety-live-work-restriction`: caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit
- `safety-ppe-requirements`: caseId=safety-ppe-requirements failed metrics: expected_keyword_hit
- `parts-sensor-calibration`: caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit
- `parts-filter-replacement`: caseId=parts-filter-replacement failed metrics: expected_keyword_hit
- `sop-preventive-maintenance`: caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit
- `edge-empty-query`: eval case is missing query/text/question
- `edge-nonexistent-part`: caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit
- `edge-multi-device-mix`: caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\Java\Javaproject\ruanjianbei\backend\quality-reports\quality-regression-20260606-195759.json
- Regression detected: True
- Notes: responseSuccessRate dropped from 1 to 0.9643; averageKeywordCoverage dropped from 0.8 to 0.4226
