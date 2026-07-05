# Chat RAG Quality Regression

- Generated at: 2026-07-05T19:06:49.5072437+08:00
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
| rag-dx2025-e03-basic | FAIL | 0 | 1 | 0 | 8666ms | caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit |
| rag-vf800-overload-basic | PASS | 0.25 | 1 | 1 | 665ms |  |
| fault-compressor-vibration | PASS | 0.75 | 1 | 5 | 677ms |  |
| fault-inverter-overload | PASS | 0.5 | 1 | 5 | 573ms |  |
| fault-motor-e03 | FAIL | 0 | 1 | 0 | 374ms | caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit |
| fault-bearing-temperature | PASS | 0.75 | 1 | 6 | 606ms |  |
| fault-startup-failure | PASS | 0.5 | 1 | 5 | 654ms |  |
| fault-exhaust-temperature | PASS | 0.5 | 1 | 5 | 566ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 616ms |  |
| safety-lockout-tagout | FAIL | 0 | 1 | 5 | 680ms | caseId=safety-lockout-tagout failed metrics: expected_keyword_hit |
| safety-high-voltage | PASS | 0.5 | 1 | 5 | 647ms |  |
| safety-live-work-restriction | FAIL | 0 | 1 | 0 | 520ms | caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit |
| safety-ppe-requirements | FAIL | 0 | 1 | 5 | 579ms | caseId=safety-ppe-requirements failed metrics: expected_keyword_hit |
| parts-bearing-replacement-cycle | PASS | 0.5 | 1 | 6 | 590ms |  |
| parts-torque-value | PASS | 1 | 1 | 5 | 590ms |  |
| parts-lubricant-spec | PASS | 0.75 | 1 | 6 | 595ms |  |
| parts-sensor-calibration | FAIL | 0 | 1 | 0 | 480ms | caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit |
| parts-filter-replacement | FAIL | 0.25 | 1 | 5 | 552ms | caseId=parts-filter-replacement failed metrics: expected_keyword_hit |
| sop-daily-inspection | PASS | 0.5 | 1 | 5 | 495ms |  |
| sop-pre-startup-check | PASS | 0.5 | 1 | 5 | 516ms |  |
| sop-fault-reporting | PASS | 0.5 | 1 | 5 | 675ms |  |
| sop-maintenance-acceptance | PASS | 0.5 | 1 | 5 | 599ms |  |
| sop-preventive-maintenance | FAIL | 0.25 | 1 | 5 | 576ms | caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit |
| edge-unrelated-query | PASS | 1 | 1 | 3 | 522ms |  |
| edge-empty-query | FAIL | 1 | 1 | 0 | 33ms | HTTP 400 : {"code":400,"message":"Search text must not be blank","data":null} |
| edge-nonexistent-part | FAIL | 0 | 1 | 0 | 403ms | caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit |
| edge-multi-device-mix | FAIL | 0 | 1 | 0 | 444ms | caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit |
| edge-colloquial-query | PASS | 0.3333 | 1 | 2 | 570ms |  |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit
- `fault-motor-e03`: caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit
- `safety-lockout-tagout`: caseId=safety-lockout-tagout failed metrics: expected_keyword_hit
- `safety-live-work-restriction`: caseId=safety-live-work-restriction failed metrics: answer_non_empty, expected_keyword_hit
- `safety-ppe-requirements`: caseId=safety-ppe-requirements failed metrics: expected_keyword_hit
- `parts-sensor-calibration`: caseId=parts-sensor-calibration failed metrics: answer_non_empty, expected_keyword_hit
- `parts-filter-replacement`: caseId=parts-filter-replacement failed metrics: expected_keyword_hit
- `sop-preventive-maintenance`: caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit
- `edge-empty-query`: HTTP 400 : {"code":400,"message":"Search text must not be blank","data":null}
- `edge-nonexistent-part`: caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit
- `edge-multi-device-mix`: caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\Java\Javaproject\ruanjianbei\backend\quality-reports\quality-regression-20260705-190056.json
- Regression detected: False
- Notes: 
