# Chat RAG Quality Regression

- Generated at: 2026-07-17T18:13:10.1887898+08:00
- Base URL: http://localhost:8080
- Case source: D:\github\ruanjianbei\backend\scripts\eval_cases.sample.json
- Result: PASS
- Min pass rate: 0.8
- Provider mode: embedding=local, rerank=local, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 27 |
| Passed cases | 27 |
| Failed cases | 0 |
| Pass rate | 1 |
| Response success rate | 1 |
| Average keyword coverage | 1 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| rag-dx2025-e03-basic | PASS | 1 | 1 | 2 | 144ms |  |
| rag-vf800-overload-basic | PASS | 1 | 1 | 2 | 146ms |  |
| fault-compressor-vibration | PASS | 1 | 1 | 5 | 156ms |  |
| fault-bearing-temperature | PASS | 1 | 1 | 2 | 186ms |  |
| fault-startup-failure | PASS | 1 | 1 | 2 | 107ms |  |
| fault-exhaust-temperature | PASS | 1 | 1 | 5 | 135ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 143ms |  |
| safety-lockout-tagout | PASS | 1 | 1 | 5 | 111ms |  |
| safety-high-voltage | PASS | 1 | 1 | 5 | 113ms |  |
| safety-live-work-restriction | PASS | 1 | 1 | 5 | 95ms |  |
| safety-ppe-requirements | PASS | 1 | 1 | 5 | 91ms |  |
| parts-bearing-replacement-cycle | PASS | 1 | 1 | 5 | 120ms |  |
| parts-torque-value | PASS | 1 | 1 | 2 | 97ms |  |
| parts-lubricant-spec | PASS | 1 | 1 | 5 | 113ms |  |
| parts-sensor-calibration | PASS | 1 | 1 | 2 | 96ms |  |
| parts-filter-replacement | PASS | 1 | 1 | 5 | 101ms |  |
| sop-daily-inspection | PASS | 1 | 1 | 5 | 80ms |  |
| sop-pre-startup-check | PASS | 1 | 1 | 5 | 104ms |  |
| sop-fault-reporting | PASS | 1 | 1 | 5 | 106ms |  |
| sop-maintenance-acceptance | PASS | 1 | 1 | 5 | 87ms |  |
| sop-preventive-maintenance | PASS | 1 | 1 | 5 | 99ms |  |
| vf800-parameter-change | PASS | 1 | 1 | 2 | 90ms |  |
| dx2025-fan-check | PASS | 1 | 1 | 2 | 116ms |  |
| edge-unrelated-query | PASS | 1 | 1 | 0 | 102ms |  |
| edge-nonexistent-part | PASS | 1 | 1 | 0 | 89ms |  |
| edge-multi-device-mix | PASS | 1 | 1 | 4 | 125ms |  |
| edge-colloquial-query | PASS | 1 | 1 | 5 | 91ms |  |

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260717-181136.json
- Regression detected: False
- Notes: none
