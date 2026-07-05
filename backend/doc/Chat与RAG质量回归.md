# Chat/RAG 质量回归

更新时间：2026-07-05

`scripts/smoke-chat-rag.ps1` 用于检查服务连通性和接口响应形状。需要可归档的质量报告时，使用 `scripts/run-quality-regression.ps1` 对评测用例执行确定性指标检查。

## 1. 运行方式

从 `backend/` 目录执行：

```powershell
.\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080" -OutputDir ".\quality-reports"
```

常用参数：

| 参数 | 说明 |
| --- | --- |
| `-BaseUrl` | 后端地址，默认从 `.env.local` / `.env` 的 `BACKEND_PORT` 推导 |
| `-OutputDir` | 报告目录，默认 `backend/quality-reports` |
| `-CasesFile` | 本地评测用例文件，默认 `scripts/eval_cases.sample.json` |
| `-Username` / `-Password` | 登录账号，默认 `admin / 123456` |
| `-MinPassRate` | 最小通过率，低于阈值时脚本非 0 退出 |
| `-FailOnRegression` | 有失败用例或相对上一份报告退化时非 0 退出 |
| `-AllowExternalProviders` | 明确允许外部 embedding/rerank provider |

## 2. 离线 provider 约束

默认情况下，脚本拒绝在可能调用外部 embedding 或 rerank provider 的配置下运行。启动后端前建议设置：

```dotenv
AIFIX_AI_EMBEDDING_PROVIDER=none
AIFIX_AI_RERANK_PROVIDER=none
```

原因：

- `/api/knowledge/search/hybrid` 会触发 embedding 和 rerank 链路。
- 质量回归需要可重复，不应默认消耗 DashScope 或其他外部服务额度。
- `QWEN_RERANK_MODEL` 只表示启用 Qwen rerank 时使用的模型；`AIFIX_AI_RERANK_PROVIDER=none` 时后端使用本地 no-op rerank，不应调用 DashScope `text-rerank`。

注意当前后端没有 embedding no-op bean。`AIFIX_AI_EMBEDDING_PROVIDER=none` 是质量回归脚本的安全门槛，但 `AiCapabilityConfig` 对 embedding 仍会在非 `mimo` 时回落到 Qwen 实现；如果进程里配置了真实 `DASHSCOPE_API_KEY`，仍可能发起 embedding 调用。严格离线回归时不要提供真实模型 Key，或在隔离网络中运行，并接受 hybrid 检索降级到 MySQL 文本 fallback 和关键词召回。

`AIFIX_AI_CHAT_PROVIDER` 不参与该脚本的核心检查；脚本只调用混合检索接口，不调用聊天生成接口。

需要在线真实模型评测时，显式传入：

```powershell
.\scripts\run-quality-regression.ps1 -AllowExternalProviders
```

## 3. 用例来源

脚本登录后会依次尝试以下可选接口：

```text
/api/eval/cases/enabled
/api/eval/cases?enabled=true
/api/eval-cases?enabled=true
```

如果接口不可用，则读取：

```text
scripts/eval_cases.sample.json
```

单个用例可定义：

| 字段 | 说明 |
| --- | --- |
| `id` / `caseId` / `name` | 用例 ID |
| `title` | 用例标题 |
| `enabled` | 是否启用 |
| `query` / `text` / `question` | 检索问题；字段存在但为空字符串时会真实请求后端，字段缺失才视为用例配置错误 |
| `deviceModel` | 设备型号过滤 |
| `documentId`、`fileType`、`sourceType` | 检索过滤条件 |
| `topK`、`imageTopK` | 文本和图片证据数量 |
| `expectedKeywords` | 期望命中的关键词 |
| `expectedSources` / `expectedCitations` | 期望来源 |
| `forbiddenTexts` / `forbiddenText` | 禁止出现的文本 |
| `minKeywordCoverage` | 关键词覆盖率阈值 |
| `minCitationCoverage` | 来源覆盖率阈值 |

## 4. 指标

该脚本只做确定性检查，不调用评测模型。

| 指标 | 通过条件 |
| --- | --- |
| `answer_non_empty` | 由 `mergedEvidences.content` 或全部证据内容拼出的确定性答案不为空 |
| `expected_keyword_hit` | `expectedKeywords` 覆盖率大于等于 `minKeywordCoverage` |
| `source_hit` | `expectedSources` / `expectedCitations` 覆盖率大于等于 `minCitationCoverage` |
| `no_forbidden_text` | 证据文本和确定性答案中不包含禁用文本 |

脚本使用 `mergedEvidences` 作为主要答案来源；为空时回退到 `textEvidences` 和 `imageEvidences`。

## 5. 阈值

按通过率判断 Run 级别状态：

```powershell
.\scripts\run-quality-regression.ps1 -MinPassRate 0.8
```

也可以通过环境变量配置：

```powershell
$env:MIN_PASS_RATE = "0.8"
.\scripts\run-quality-regression.ps1
```

默认 `MIN_PASS_RATE=0`，用于保持 smoke 风格的宽松运行。设置阈值后，如果 `pass_rate < MIN_PASS_RATE`，脚本会非 0 退出。

## 6. 报告

脚本在 `OutputDir` 写入：

```text
quality-regression-<timestamp>.json
quality-regression-<timestamp>.md
```

汇总字段：

| 字段 | 说明 |
| --- | --- |
| `total` / `totalCases` | 用例总数 |
| `passed` / `passedCases` | 通过用例数 |
| `failed` / `failedCases` | 失败用例数 |
| `pass_rate` | 通过率 |
| `status` | `PASS` 或 `FAIL` |
| `responseOkCases` | API `code=200` 的用例数 |
| `responseSuccessRate` | API 成功率 |
| `averageKeywordCoverage` | 平均关键词覆盖率 |
| `averageCitationCoverage` | 平均来源覆盖率 |

单用例字段：

| 字段 | 说明 |
| --- | --- |
| `id` / `caseId` | 用例 ID |
| `title`、`query`、`deviceModel` | 用例描述 |
| `responseOk` | API 是否返回 `code=200` |
| `passed` | 用例是否通过 |
| `latencyMs` | 请求耗时 |
| `keywordCoverage` | 关键词覆盖率 |
| `citationCoverage` | 来源覆盖率 |
| `textEvidenceCount` | 文本证据数 |
| `imageEvidenceCount` | 图片证据数 |
| `mergedEvidenceCount` | 合并证据数 |
| `actual_answer` | 确定性答案文本 |
| `actual_sources_json` | 实际来源列表 |
| `scores_json` | 各指标得分 |
| `failure_reason` / `failureReason` | 失败原因 |

## 7. 回归判断

启用 `-FailOnRegression` 后，脚本会和输出目录中上一份 `quality-regression-*.json` 对比：

- `responseSuccessRate` 下降。
- `averageKeywordCoverage` 下降。
- `averageCitationCoverage` 下降。
- 本轮存在失败用例。

满足任意条件时脚本非 0 退出。

## 8. 输出示例

```text
Summary: status=FAIL total=2 passed=1 failed=1 passRate=0.5 minPassRate=0.8
Failures:
- `rag-vf800-overload-basic`: caseId=rag-vf800-overload-basic failed metrics: expected_keyword_hit, source_hit
```

## 9. 最近一次本地执行记录

- 执行时间：2026-07-05 19:00:56 / 19:06:49 +08:00
- 执行环境：本地当前源码 jar，端口 `18080`，MySQL / Redis 使用 Docker Compose 依赖容器，embedding 与 rerank 显式允许外部 provider。
- 报告文件：
  - `quality-reports/quality-regression-20260705-190056.json`
  - `quality-reports/quality-regression-20260705-190056.md`
  - `quality-reports/quality-regression-20260705-190649.json`
  - `quality-reports/quality-regression-20260705-190649.md`
- 汇总结果：28 个用例，通过 17 个，失败 11 个，通过率 `0.6071`，响应成功率 `0.9643`，平均关键词覆盖率 `0.4226`，平均来源覆盖率 `1`。
- 基线结论：19:00 报告相对 `quality-regression-20260606-195759.json` 出现退化，响应成功率从 `1` 降至 `0.9643`，平均关键词覆盖率从 `0.8` 降至 `0.4226`。
- 脚本修复验证：19:06 报告确认 `edge-empty-query` 已真实请求后端，并收到 `HTTP 400` / `Search text must not be blank`，不再被脚本误判为缺少 `query/text/question` 字段。

### Docker 后端复测

- 执行时间：2026-07-05 19:55:08 +08:00
- 执行环境：当前源码 Docker 后端，`backend-backend:latest`，Base URL `http://localhost:8080`。
- 报告文件：
  - `quality-reports/quality-regression-20260705-195508.json`
  - `quality-reports/quality-regression-20260705-195508.md`
- 汇总结果：28 个用例，通过 18 个，失败 10 个，通过率 `0.6429`，响应成功率 `0.9643`，平均关键词覆盖率 `0.4494`，平均来源覆盖率 `1`。
- 对比结论：相对 `quality-regression-20260705-190649.json` 未检测到进一步退化；但相对 2026-06-06 的早期高覆盖率基线，RAG 检索质量问题仍未关闭。
