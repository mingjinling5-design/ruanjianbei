# Chat RAG Quality Regression

- Generated at: 2026-06-06T19:14:23.6115895+08:00
- Base URL: http://localhost:18080
- Case source: D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.demo-rag.json
- Result: PASS
- Min pass rate: 0
- Provider mode: embedding=qwen, rerank=qwen, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 5 |
| Passed cases | 3 |
| Failed cases | 2 |
| Pass rate | 0.6 |
| Response success rate | 1 |
| Average keyword coverage | 0.4 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| demo-dx2025-e03-temperature | FAIL | 0 | 1 | 0 | 8893ms | caseId=demo-dx2025-e03-temperature failed metrics: answer_non_empty, expected_keyword_hit |
| demo-fan-screw-torque | FAIL | 0 | 1 | 0 | 790ms | caseId=demo-fan-screw-torque failed metrics: answer_non_empty, expected_keyword_hit |
| demo-vf800-overload | PASS | 1 | 1 | 0 | 608ms |  |
| demo-manual-image-mark | PASS | 1 | 1 | 8 | 1030ms |  |
| demo-no-evidence-degrade | PASS | 0 | 1 | 0 | 481ms |  |

## Failures

- `demo-dx2025-e03-temperature`: caseId=demo-dx2025-e03-temperature failed metrics: answer_non_empty, expected_keyword_hit
- `demo-fan-screw-torque`: caseId=demo-fan-screw-torque failed metrics: answer_non_empty, expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\Java\Javaproject\ruanjianbei\backend\quality-reports\quality-regression-20260606-185816.json
- Regression detected: False
- Notes: 
