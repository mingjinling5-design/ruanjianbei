# Chat RAG Quality Regression

- Generated at: 2026-07-18T08:29:55.2379184+08:00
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
| rag-dx2025-e03-basic | PASS | 1 | 1 | 2 | 712ms |  |
| rag-vf800-overload-basic | PASS | 1 | 1 | 2 | 166ms |  |
| fault-compressor-vibration | PASS | 1 | 1 | 5 | 241ms |  |
| fault-bearing-temperature | PASS | 1 | 1 | 2 | 204ms |  |
| fault-startup-failure | PASS | 1 | 1 | 2 | 155ms |  |
| fault-exhaust-temperature | PASS | 1 | 1 | 5 | 208ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 141ms |  |
| safety-lockout-tagout | PASS | 1 | 1 | 5 | 115ms |  |
| safety-high-voltage | PASS | 1 | 1 | 5 | 110ms |  |
| safety-live-work-restriction | PASS | 1 | 1 | 5 | 111ms |  |
| safety-ppe-requirements | PASS | 1 | 1 | 5 | 150ms |  |
| parts-bearing-replacement-cycle | PASS | 1 | 1 | 5 | 160ms |  |
| parts-torque-value | PASS | 1 | 1 | 2 | 108ms |  |
| parts-lubricant-spec | PASS | 1 | 1 | 5 | 137ms |  |
| parts-sensor-calibration | PASS | 1 | 1 | 2 | 111ms |  |
| parts-filter-replacement | PASS | 1 | 1 | 5 | 143ms |  |
| sop-daily-inspection | PASS | 1 | 1 | 5 | 94ms |  |
| sop-pre-startup-check | PASS | 1 | 1 | 5 | 126ms |  |
| sop-fault-reporting | PASS | 1 | 1 | 5 | 116ms |  |
| sop-maintenance-acceptance | PASS | 1 | 1 | 5 | 110ms |  |
| sop-preventive-maintenance | PASS | 1 | 1 | 5 | 94ms |  |
| vf800-parameter-change | PASS | 1 | 1 | 2 | 84ms |  |
| dx2025-fan-check | PASS | 1 | 1 | 2 | 89ms |  |
| edge-unrelated-query | PASS | 1 | 1 | 0 | 82ms |  |
| edge-nonexistent-part | PASS | 1 | 1 | 0 | 86ms |  |
| edge-multi-device-mix | PASS | 1 | 1 | 4 | 157ms |  |
| edge-colloquial-query | PASS | 1 | 1 | 5 | 126ms |  |

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260718-014026.json
- Regression detected: False
- Notes: none
