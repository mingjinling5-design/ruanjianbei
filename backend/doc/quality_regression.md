# Chat RAG Quality Regression

`scripts/smoke-chat-rag.ps1` is a connectivity and response-shape check. Use `scripts/run-quality-regression.ps1` when you need an archiveable quality report over eval cases.

## Offline provider mode

Start the backend with external AI providers disabled:

```dotenv
AIFIX_AI_CHAT_PROVIDER=none
AIFIX_AI_EMBEDDING_PROVIDER=none
AIFIX_AI_RERANK_PROVIDER=none
```

Then run:

```powershell
.\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080" -OutputDir ".\quality-reports" -FailOnRegression
```

By default the script refuses to run when `AIFIX_AI_EMBEDDING_PROVIDER` or `AIFIX_AI_RERANK_PROVIDER` is not `none`, because `/api/knowledge/search/hybrid` can otherwise call DashScope embedding or rerank. `QWEN_RERANK_MODEL` only names the rerank model used when rerank provider is enabled; with `AIFIX_AI_RERANK_PROVIDER=none`, the backend uses local no-op rerank and must not call DashScope `text-rerank`.

Use `-AllowExternalProviders` only for an intentional online run.

## Metrics

The run uses deterministic checks only. It does not call an evaluation model.

- `answer_non_empty`: passes when the deterministic answer text is not blank. In offline mode the answer is built from returned `mergedEvidences.content`, falling back to all evidence content.
- `expected_keyword_hit`: passes when `expectedKeywords` coverage is greater than or equal to the case `minKeywordCoverage`.
- `source_hit`: passes when `expectedSources` / `expectedCitations` coverage is greater than or equal to the case `minCitationCoverage`.
- `no_forbidden_text`: passes when none of `forbiddenTexts` / `forbiddenText` appears in the answer or source text.

Each item report includes database-ready fields: `actual_answer`, `actual_sources_json`, `scores_json`, `passed`, and `failure_reason`. Failures include the `caseId`.

## Thresholds

Run-level status is based on pass rate:

```powershell
.\scripts\run-quality-regression.ps1 -MinPassRate 0.8
```

You can also set the environment variable:

```powershell
$env:MIN_PASS_RATE = "0.8"
.\scripts\run-quality-regression.ps1
```

If `pass_rate < MIN_PASS_RATE`, the script exits non-zero. The default threshold is `0`, so existing smoke-style runs keep working unless a threshold is configured.

## Case loading

The script logs in, keeps the JWT only in memory, then tries these optional endpoints:

- `/api/eval/cases/enabled`
- `/api/eval/cases?enabled=true`
- `/api/eval-cases?enabled=true`

If those endpoints are unavailable, it reads `scripts/eval_cases.sample.json` or the file passed with `-CasesFile`.

Each case may define:

- `id`, `title`, `enabled`
- `query` or `text` or `question`
- `deviceModel`, `documentId`, `fileType`, `sourceType`, `topK`, `imageTopK`
- `expectedKeywords`
- `expectedSources` or `expectedCitations`
- `forbiddenTexts` or `forbiddenText`
- `minKeywordCoverage`, `minCitationCoverage`

## Report fields

The script writes `quality-regression-<timestamp>.json` and `.md` into `OutputDir`.

Summary fields:

- `total`, `passed`, `failed`, `pass_rate`, `status`
- `totalCases`
- `passedCases`
- `responseOkCases`
- `responseSuccessRate`
- `averageKeywordCoverage`
- `averageCitationCoverage`
- `failedCases`

Per-case fields:

- `id`, `title`, `query`, `deviceModel`
- `responseOk`, `passed`, `latencyMs`
- `actual_answer`, `actual_sources_json`, `scores_json`, `failure_reason`
- `keywordCoverage`, `foundKeywords`, `missingKeywords`
- `citationCoverage`, `missingCitations`
- `textEvidenceCount`, `imageEvidenceCount`, `mergedEvidenceCount`
- `failureReason`

When `-FailOnRegression` is set, the script exits non-zero if any case fails or if the latest previous JSON report in the same output directory has better response success, keyword coverage, or citation coverage.

## Report example

```text
Summary: status=FAIL total=2 passed=1 failed=1 passRate=0.5 minPassRate=0.8
Failures:
- `rag-vf800-overload-basic`: caseId=rag-vf800-overload-basic failed metrics: expected_keyword_hit, source_hit
```
