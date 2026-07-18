# Chat RAG Quality Regression

- Generated at: 2026-07-17T18:00:00.1697728+08:00
- Base URL: http://localhost:8080
- Case source: D:\github\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: FAIL
- Min pass rate: 0.8
- Provider mode: embedding=local, rerank=local, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 27 |
| Passed cases | 10 |
| Failed cases | 17 |
| Pass rate | 0.3704 |
| Response success rate | 1 |
| Average keyword coverage | 0.5185 |
| Average citation coverage | 0.5556 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | FAIL | 0 | 0 | 0 | 1475ms | caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| rag-vf800-overload-basic | FAIL | 1 | 1 | 2 | 252ms | caseId=rag-vf800-overload-basic failed metrics: no_forbidden_text |
| fault-compressor-vibration | FAIL | 0 | 0 | 0 | 252ms | caseId=fault-compressor-vibration failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| fault-bearing-temperature | FAIL | 0 | 0 | 0 | 198ms | caseId=fault-bearing-temperature failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| fault-startup-failure | FAIL | 0 | 0 | 0 | 182ms | caseId=fault-startup-failure failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| fault-exhaust-temperature | FAIL | 0 | 0 | 0 | 162ms | caseId=fault-exhaust-temperature failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 125ms |  |
| safety-lockout-tagout | PASS | 1 | 1 | 5 | 134ms |  |
| safety-high-voltage | FAIL | 0 | 0 | 0 | 106ms | caseId=safety-high-voltage failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| safety-live-work-restriction | PASS | 1 | 1 | 5 | 100ms |  |
| safety-ppe-requirements | FAIL | 0 | 0 | 0 | 125ms | caseId=safety-ppe-requirements failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| parts-bearing-replacement-cycle | PASS | 1 | 1 | 5 | 148ms |  |
| parts-torque-value | PASS | 1 | 1 | 2 | 120ms |  |
| parts-lubricant-spec | FAIL | 1 | 1 | 5 | 134ms | caseId=parts-lubricant-spec failed metrics: no_forbidden_text |
| parts-sensor-calibration | FAIL | 0 | 0 | 0 | 134ms | caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| parts-filter-replacement | PASS | 1 | 1 | 5 | 183ms |  |
| sop-daily-inspection | PASS | 1 | 1 | 5 | 105ms |  |
| sop-pre-startup-check | FAIL | 1 | 1 | 5 | 197ms | caseId=sop-pre-startup-check failed metrics: no_forbidden_text |
| sop-fault-reporting | FAIL | 0 | 0 | 0 | 112ms | caseId=sop-fault-reporting failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| sop-maintenance-acceptance | PASS | 1 | 1 | 5 | 99ms |  |
| sop-preventive-maintenance | FAIL | 1 | 1 | 5 | 107ms | caseId=sop-preventive-maintenance failed metrics: no_forbidden_text |
| vf800-parameter-change | FAIL | 0 | 0 | 0 | 87ms | caseId=vf800-parameter-change failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| dx2025-fan-check | FAIL | 0 | 0 | 0 | 136ms | caseId=dx2025-fan-check failed metrics: answer_non_empty, expected_keyword_hit, source_hit |
| edge-unrelated-query | PASS | 1 | 1 | 0 | 113ms |  |
| edge-nonexistent-part | PASS | 1 | 1 | 0 | 158ms |  |
| edge-multi-device-mix | FAIL | 0 | 1 | 0 | 139ms | caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit |
| edge-colloquial-query | FAIL | 0 | 0 | 0 | 85ms | caseId=edge-colloquial-query failed metrics: answer_non_empty, expected_keyword_hit, source_hit |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `rag-vf800-overload-basic`: caseId=rag-vf800-overload-basic failed metrics: no_forbidden_text
- `fault-compressor-vibration`: caseId=fault-compressor-vibration failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `fault-bearing-temperature`: caseId=fault-bearing-temperature failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `fault-startup-failure`: caseId=fault-startup-failure failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `fault-exhaust-temperature`: caseId=fault-exhaust-temperature failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `safety-high-voltage`: caseId=safety-high-voltage failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `safety-ppe-requirements`: caseId=safety-ppe-requirements failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `parts-lubricant-spec`: caseId=parts-lubricant-spec failed metrics: no_forbidden_text
- `parts-sensor-calibration`: caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `sop-pre-startup-check`: caseId=sop-pre-startup-check failed metrics: no_forbidden_text
- `sop-fault-reporting`: caseId=sop-fault-reporting failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `sop-preventive-maintenance`: caseId=sop-preventive-maintenance failed metrics: no_forbidden_text
- `vf800-parameter-change`: caseId=vf800-parameter-change failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `dx2025-fan-check`: caseId=dx2025-fan-check failed metrics: answer_non_empty, expected_keyword_hit, source_hit
- `edge-multi-device-mix`: caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit
- `edge-colloquial-query`: caseId=edge-colloquial-query failed metrics: answer_non_empty, expected_keyword_hit, source_hit

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260717-155036.json
- Regression detected: True
- Notes: averageCitationCoverage dropped from 1 to 0.5556
