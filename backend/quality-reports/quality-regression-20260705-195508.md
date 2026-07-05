# Chat RAG Quality Regression

- Generated at: 2026-07-05T19:55:09.0017744+08:00
- Base URL: http://localhost:8080
- Case source: D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: PASS
- Min pass rate: 0
- Provider mode: embedding=qwen, rerank=qwen, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 28 |
| Passed cases | 18 |
| Failed cases | 10 |
| Pass rate | 0.6429 |
| Response success rate | 0.9643 |
| Average keyword coverage | 0.4494 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | FAIL | 0 | 1 | 0 | 1098ms | caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit |
| rag-vf800-overload-basic | PASS | 0.25 | 1 | 1 | 1140ms |  |
| fault-compressor-vibration | PASS | 0.75 | 1 | 5 | 559ms |  |
| fault-inverter-overload | PASS | 0.5 | 1 | 5 | 583ms |  |
| fault-motor-e03 | FAIL | 0 | 1 | 0 | 319ms | caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit |
| fault-bearing-temperature | PASS | 0.75 | 1 | 6 | 1086ms |  |
| fault-startup-failure | PASS | 0.5 | 1 | 5 | 1150ms |  |
| fault-exhaust-temperature | PASS | 0.5 | 1 | 5 | 547ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 583ms |  |
| safety-lockout-tagout | FAIL | 0 | 1 | 5 | 1017ms | caseId=safety-lockout-tagout failed metrics: expected_keyword_hit |
| safety-high-voltage | PASS | 0.5 | 1 | 5 | 548ms |  |
| safety-live-work-restriction | PASS | 0.5 | 1 | 2 | 567ms |  |
| safety-ppe-requirements | FAIL | 0 | 1 | 5 | 499ms | caseId=safety-ppe-requirements failed metrics: expected_keyword_hit |
| parts-bearing-replacement-cycle | PASS | 0.5 | 1 | 6 | 993ms |  |
| parts-torque-value | PASS | 1 | 1 | 5 | 541ms |  |
| parts-lubricant-spec | PASS | 0.75 | 1 | 6 | 510ms |  |
| parts-sensor-calibration | FAIL | 0.25 | 1 | 1 | 508ms | caseId=parts-sensor-calibration failed metrics: expected_keyword_hit |
| parts-filter-replacement | FAIL | 0.25 | 1 | 5 | 525ms | caseId=parts-filter-replacement failed metrics: expected_keyword_hit |
| sop-daily-inspection | PASS | 0.5 | 1 | 5 | 504ms |  |
| sop-pre-startup-check | PASS | 0.5 | 1 | 5 | 1008ms |  |
| sop-fault-reporting | PASS | 0.5 | 1 | 5 | 555ms |  |
| sop-maintenance-acceptance | PASS | 0.5 | 1 | 5 | 1019ms |  |
| sop-preventive-maintenance | FAIL | 0.25 | 1 | 5 | 503ms | caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit |
| edge-unrelated-query | PASS | 1 | 1 | 3 | 427ms |  |
| edge-empty-query | FAIL | 1 | 1 | 0 | 25ms | HTTP 400 : {"code":400,"message":"Search text must not be blank","data":null} |
| edge-nonexistent-part | FAIL | 0 | 1 | 0 | 336ms | caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit |
| edge-multi-device-mix | FAIL | 0 | 1 | 0 | 303ms | caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit |
| edge-colloquial-query | PASS | 0.3333 | 1 | 2 | 496ms |  |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: answer_non_empty, expected_keyword_hit
- `fault-motor-e03`: caseId=fault-motor-e03 failed metrics: answer_non_empty, expected_keyword_hit
- `safety-lockout-tagout`: caseId=safety-lockout-tagout failed metrics: expected_keyword_hit
- `safety-ppe-requirements`: caseId=safety-ppe-requirements failed metrics: expected_keyword_hit
- `parts-sensor-calibration`: caseId=parts-sensor-calibration failed metrics: expected_keyword_hit
- `parts-filter-replacement`: caseId=parts-filter-replacement failed metrics: expected_keyword_hit
- `sop-preventive-maintenance`: caseId=sop-preventive-maintenance failed metrics: expected_keyword_hit
- `edge-empty-query`: HTTP 400 : {"code":400,"message":"Search text must not be blank","data":null}
- `edge-nonexistent-part`: caseId=edge-nonexistent-part failed metrics: answer_non_empty, expected_keyword_hit
- `edge-multi-device-mix`: caseId=edge-multi-device-mix failed metrics: answer_non_empty, expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\Java\Javaproject\ruanjianbei\backend\quality-reports\quality-regression-20260705-190649.json
- Regression detected: False
- Notes: 
