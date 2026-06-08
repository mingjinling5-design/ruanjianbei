# Chat RAG Quality Regression

- Generated at: 2026-06-06T18:58:16.1316613+08:00
- Base URL: http://localhost:18080
- Case source: D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.demo-rag.json
- Result: PASS
- Min pass rate: 0
- Provider mode: embedding=qwen, rerank=qwen, rerankModel=qwen3-rerank

## Summary

| Metric | Value |
| --- | ---: |
| Total cases | 5 |
| Passed cases | 2 |
| Failed cases | 3 |
| Pass rate | 0.4 |
| Response success rate | 1 |
| Average keyword coverage | 0.2333 |
| Average citation coverage | 1 |

## Cases

| ID | Result | Keywords | Citations | Evidence | Latency | Failure |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| demo-dx2025-e03-temperature | PASS | 0.5 | 1 | 4 | 9147ms |  |
| demo-fan-screw-torque | FAIL | 0.3333 | 1 | 4 | 720ms | caseId=demo-fan-screw-torque failed metrics: expected_keyword_hit |
| demo-vf800-overload | FAIL | 0 | 1 | 0 | 651ms | caseId=demo-vf800-overload failed metrics: answer_non_empty, expected_keyword_hit |
| demo-manual-image-mark | FAIL | 0.3333 | 1 | 8 | 765ms | caseId=demo-manual-image-mark failed metrics: expected_keyword_hit |
| demo-no-evidence-degrade | PASS | 0 | 1 | 0 | 672ms |  |

## Failures

- `demo-fan-screw-torque`: caseId=demo-fan-screw-torque failed metrics: expected_keyword_hit
- `demo-vf800-overload`: caseId=demo-vf800-overload failed metrics: answer_non_empty, expected_keyword_hit
- `demo-manual-image-mark`: caseId=demo-manual-image-mark failed metrics: expected_keyword_hit

## Baseline Comparison

- Baseline file: D:\Java\Javaproject\ruanjianbei\backend\quality-reports\quality-regression-20260606-183548.json
- Regression detected: False
- Notes: 
