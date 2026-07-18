# Chat RAG Quality Regression

- Generated at: 2026-07-18T01:40:26.5314817+08:00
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
| rag-dx2025-e03-basic | PASS | 1 | 1 | 2 | 917ms |  |
| rag-vf800-overload-basic | PASS | 1 | 1 | 2 | 292ms |  |
| fault-compressor-vibration | PASS | 1 | 1 | 5 | 275ms |  |
| fault-bearing-temperature | PASS | 1 | 1 | 2 | 229ms |  |
| fault-startup-failure | PASS | 1 | 1 | 2 | 221ms |  |
| fault-exhaust-temperature | PASS | 1 | 1 | 5 | 205ms |  |
| safety-shutdown-procedure | PASS | 1 | 1 | 5 | 152ms |  |
| safety-lockout-tagout | PASS | 1 | 1 | 5 | 122ms |  |
| safety-high-voltage | PASS | 1 | 1 | 5 | 116ms |  |
| safety-live-work-restriction | PASS | 1 | 1 | 5 | 135ms |  |
| safety-ppe-requirements | PASS | 1 | 1 | 5 | 125ms |  |
| parts-bearing-replacement-cycle | PASS | 1 | 1 | 5 | 160ms |  |
| parts-torque-value | PASS | 1 | 1 | 2 | 110ms |  |
| parts-lubricant-spec | PASS | 1 | 1 | 5 | 151ms |  |
| parts-sensor-calibration | PASS | 1 | 1 | 2 | 147ms |  |
| parts-filter-replacement | PASS | 1 | 1 | 5 | 167ms |  |
| sop-daily-inspection | PASS | 1 | 1 | 5 | 136ms |  |
| sop-pre-startup-check | PASS | 1 | 1 | 5 | 157ms |  |
| sop-fault-reporting | PASS | 1 | 1 | 5 | 129ms |  |
| sop-maintenance-acceptance | PASS | 1 | 1 | 5 | 111ms |  |
| sop-preventive-maintenance | PASS | 1 | 1 | 5 | 118ms |  |
| vf800-parameter-change | PASS | 1 | 1 | 2 | 107ms |  |
| dx2025-fan-check | PASS | 1 | 1 | 2 | 120ms |  |
| edge-unrelated-query | PASS | 1 | 1 | 0 | 102ms |  |
| edge-nonexistent-part | PASS | 1 | 1 | 0 | 97ms |  |
| edge-multi-device-mix | PASS | 1 | 1 | 4 | 204ms |  |
| edge-colloquial-query | PASS | 1 | 1 | 5 | 124ms |  |

## Baseline Comparison

- Baseline file: D:\github\ruanjianbei\backend\quality-reports\quality-regression-20260717-181310.json
- Regression detected: False
- Notes: none
