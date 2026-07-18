# Chat RAG Quality Regression

- Generated at: 2026-07-17T15:50:36.3323438+08:00
- Base URL: http://localhost:8080
- Case source: D:\github\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: PASS
- Min pass rate: 0
- Provider mode: embedding=mimo, rerank=mimo, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 28 |
| Passed cases | 0 |
| Failed cases | 28 |
| Pass rate | 0 |
| Response success rate | 0.9643 |
| Average keyword coverage | 0.0357 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | FAIL | 0 | 1 | 0 | 705ms | caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit |
| rag-vf800-overload-basic | FAIL | 0 | 1 | 0 | 217ms | caseId=rag-vf800-overload-basic failed metrics: answer_non_empty, expected_keyword_hit |
| fault-compressor-vibration | FAIL | 0 | 1 | 0 | 257ms | caseId=fault-compressor-vibration failed metrics: answer_non_empty, expected_keyword_hit |
| fault-inverter-overload | FAIL | 0 | 1 | 0 | 231ms | caseId=fault-inverter-overload failed metrics: answer_non_empty, expected_keyword_hit |
| fault-motor-e03 | FAIL | 0 | 1 | 0 | 259ms | caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit |
| fault-bearing-temperature | FAIL | 0 | 1 | 0 | 224ms | caseId=fault-bearing-temperature failed metrics: answer_non_empty, expected_keyword_hit |
| fault-startup-failure | FAIL | 0 | 1 | 0 | 221ms | caseId=fault-startup-failure failed metrics: answer_non_empty, expected_keyword_hit |
| fault-exhaust-temperature | FAIL | 0 | 1 | 0 | 267ms | caseId=fault-exhaust-temperature failed metrics: answer_non_empty, expected_keyword_hit |
| safety-shutdown-procedure | FAIL | 0 | 1 | 0 | 268ms | caseId=safety-shutdown-procedure failed metrics: answer_non_empty, expected_keyword_hit |
| safety-lockout-tagout | FAIL | 0 | 1 | 0 | 242ms | caseId=safety-lockout-tagout failed metrics: answer_non_empty, expected_keyword_hit |
| safety-high-voltage | FAIL | 0 | 1 | 0 | 240ms | caseId=safety-high-voltage failed metrics: answer_non_empty, expected_keyword_hit |
| safety-live-work-restriction | FAIL | 0 | 1 | 0 | 255ms | caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit |
| safety-ppe-requirements | FAIL | 0 | 1 | 0 | 230ms | caseId=safety-ppe-requirements failed metrics: answer_non_empty, expected_keyword_hit |
| parts-bearing-replacement-cycle | FAIL | 0 | 1 | 0 | 255ms | caseId=parts-bearing-replacement-cycle failed metrics: answer_non_empty, expected_keyword_hit |
| parts-torque-value | FAIL | 0 | 1 | 0 | 211ms | caseId=parts-torque-value failed metrics: answer_non_empty, expected_keyword_hit |
| parts-lubricant-spec | FAIL | 0 | 1 | 0 | 229ms | caseId=parts-lubricant-spec failed metrics: answer_non_empty, expected_keyword_hit |
| parts-sensor-calibration | FAIL | 0 | 1 | 0 | 220ms | caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit |
| parts-filter-replacement | FAIL | 0 | 1 | 0 | 236ms | caseId=parts-filter-replacement failed metrics: answer_non_empty, expected_keyword_hit |
| sop-daily-inspection | FAIL | 0 | 1 | 0 | 693ms | caseId=sop-daily-inspection failed metrics: answer_non_empty, expected_keyword_hit |
| sop-pre-startup-check | FAIL | 0 | 1 | 0 | 201ms | caseId=sop-pre-startup-check failed metrics: answer_non_empty, expected_keyword_hit |
| sop-fault-reporting | FAIL | 0 | 1 | 0 | 270ms | caseId=sop-fault-reporting failed metrics: answer_non_empty, expected_keyword_hit |
| sop-maintenance-acceptance | FAIL | 0 | 1 | 0 | 249ms | caseId=sop-maintenance-acceptance failed metrics: answer_non_empty, expected_keyword_hit |
| sop-preventive-maintenance | FAIL | 0 | 1 | 0 | 1263ms | caseId=sop-preventive-maintenance failed metrics: answer_non_empty, expected_keyword_hit |
| edge-unrelated-query | FAIL | 0 | 1 | 0 | 249ms | caseId=edge-unrelated-query failed metrics: answer_non_empty, expected_keyword_hit |
| edge-empty-query | FAIL | 1 | 1 | 0 | 52ms | eval case is missing query/text/question |
| edge-nonexistent-part | FAIL | 0 | 1 | 0 | 1215ms | caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit |
| edge-multi-device-mix | FAIL | 0 | 1 | 0 | 201ms | caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit |
| edge-colloquial-query | FAIL | 0 | 1 | 0 | 211ms | caseId=edge-colloquial-query failed metrics: answer_non_empty, expected_keyword_hit |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit
- `rag-vf800-overload-basic`: caseId=rag-vf800-overload-basic failed metrics: answer_non_empty, expected_keyword_hit
- `fault-compressor-vibration`: caseId=fault-compressor-vibration failed metrics: answer_non_empty, expected_keyword_hit
- `fault-inverter-overload`: caseId=fault-inverter-overload failed metrics: answer_non_empty, expected_keyword_hit
- `fault-motor-e03`: caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit
- `fault-bearing-temperature`: caseId=fault-bearing-temperature failed metrics: answer_non_empty, expected_keyword_hit
- `fault-startup-failure`: caseId=fault-startup-failure failed metrics: answer_non_empty, expected_keyword_hit
- `fault-exhaust-temperature`: caseId=fault-exhaust-temperature failed metrics: answer_non_empty, expected_keyword_hit
- `safety-shutdown-procedure`: caseId=safety-shutdown-procedure failed metrics: answer_non_empty, expected_keyword_hit
- `safety-lockout-tagout`: caseId=safety-lockout-tagout failed metrics: answer_non_empty, expected_keyword_hit
- `safety-high-voltage`: caseId=safety-high-voltage failed metrics: answer_non_empty, expected_keyword_hit
- `safety-live-work-restriction`: caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit
- `safety-ppe-requirements`: caseId=safety-ppe-requirements failed metrics: answer_non_empty, expected_keyword_hit
- `parts-bearing-replacement-cycle`: caseId=parts-bearing-replacement-cycle failed metrics: answer_non_empty, expected_keyword_hit
- `parts-torque-value`: caseId=parts-torque-value failed metrics: answer_non_empty, expected_keyword_hit
- `parts-lubricant-spec`: caseId=parts-lubricant-spec failed metrics: answer_non_empty, expected_keyword_hit
- `parts-sensor-calibration`: caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit
- `parts-filter-replacement`: caseId=parts-filter-replacement failed metrics: answer_non_empty, expected_keyword_hit
- `sop-daily-inspection`: caseId=sop-daily-inspection failed metrics: answer_non_empty, expected_keyword_hit
- `sop-pre-startup-check`: caseId=sop-pre-startup-check failed metrics: answer_non_empty, expected_keyword_hit
- `sop-fault-reporting`: caseId=sop-fault-reporting failed metrics: answer_non_empty, expected_keyword_hit
- `sop-maintenance-acceptance`: caseId=sop-maintenance-acceptance failed metrics: answer_non_empty, expected_keyword_hit
- `sop-preventive-maintenance`: caseId=sop-preventive-maintenance failed metrics: answer_non_empty, expected_keyword_hit
- `edge-unrelated-query`: caseId=edge-unrelated-query failed metrics: answer_non_empty, expected_keyword_hit
- `edge-empty-query`: eval case is missing query/text/question
- `edge-nonexistent-part`: caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit
- `edge-multi-device-mix`: caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit
- `edge-colloquial-query`: caseId=edge-colloquial-query failed metrics: answer_non_empty, expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260606-195759.json
- Regression detected: True
- Notes: responseSuccessRate dropped from 1 to 0.9643; averageKeywordCoverage dropped from 0.8 to 0.0357
