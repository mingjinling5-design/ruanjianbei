# Chat RAG Quality Regression

- Generated at: 2026-07-17T18:11:36.6202123+08:00
- Base URL: http://localhost:8080
- Case source: D:\github\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: PASS
- Min pass rate: 0.8
- Provider mode: embedding=local, rerank=local, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 27 |
| Passed cases | 23 |
| Failed cases | 4 |
| Pass rate | 0.8519 |
| Response success rate | 1 |
| Average keyword coverage | 1 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | FAIL | 1 | 1 | 2 | 962ms | caseId=rag-dx2025-e03-basic failed metrics: no_forbidden_text |
| rag-vf800-overload-basic | PASS | 1 | 1 | 2 | 316ms |  |
| fault-compressor-vibration | PASS | 1 | 1 | 5 | 334ms |  |
| fault-bearing-temperature | PASS | 1 | 1 | 2 | 315ms |  |
| fault-startup-failure | FAIL | 1 | 1 | 2 | 218ms | caseId=fault-startup-failure failed metrics: no_forbidden_text |
| fault-exhaust-temperature | FAIL | 1 | 1 | 5 | 299ms | caseId=fault-exhaust-temperature failed metrics: no_forbidden_text |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 182ms |  |
| safety-lockout-tagout | PASS | 1 | 1 | 5 | 167ms |  |
| safety-high-voltage | PASS | 1 | 1 | 5 | 131ms |  |
| safety-live-work-restriction | PASS | 1 | 1 | 5 | 138ms |  |
| safety-ppe-requirements | PASS | 1 | 1 | 5 | 129ms |  |
| parts-bearing-replacement-cycle | PASS | 1 | 1 | 5 | 184ms |  |
| parts-torque-value | PASS | 1 | 1 | 2 | 116ms |  |
| parts-lubricant-spec | PASS | 1 | 1 | 5 | 145ms |  |
| parts-sensor-calibration | PASS | 1 | 1 | 2 | 144ms |  |
| parts-filter-replacement | PASS | 1 | 1 | 5 | 143ms |  |
| sop-daily-inspection | PASS | 1 | 1 | 5 | 139ms |  |
| sop-pre-startup-check | PASS | 1 | 1 | 5 | 154ms |  |
| sop-fault-reporting | FAIL | 1 | 1 | 5 | 124ms | caseId=sop-fault-reporting failed metrics: no_forbidden_text |
| sop-maintenance-acceptance | PASS | 1 | 1 | 5 | 94ms |  |
| sop-preventive-maintenance | PASS | 1 | 1 | 5 | 96ms |  |
| vf800-parameter-change | PASS | 1 | 1 | 2 | 89ms |  |
| dx2025-fan-check | PASS | 1 | 1 | 2 | 103ms |  |
| edge-unrelated-query | PASS | 1 | 1 | 0 | 75ms |  |
| edge-nonexistent-part | PASS | 1 | 1 | 0 | 83ms |  |
| edge-multi-device-mix | PASS | 1 | 1 | 4 | 143ms |  |
| edge-colloquial-query | PASS | 1 | 1 | 5 | 113ms |  |

## Failures

- `rag-dx2025-e03-basic`: caseId=rag-dx2025-e03-basic failed metrics: no_forbidden_text
- `fault-startup-failure`: caseId=fault-startup-failure failed metrics: no_forbidden_text
- `fault-exhaust-temperature`: caseId=fault-exhaust-temperature failed metrics: no_forbidden_text
- `sop-fault-reporting`: caseId=sop-fault-reporting failed metrics: no_forbidden_text

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260717-180000.json
- Regression detected: False
- Notes: none
