# Chat/RAG 质量回归

更新时间：2026-07-17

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
| `-SkipPersist` | 只生成本地报告，不写入后端评测运行记录 |

## 2. 离线 provider 约束

默认情况下，脚本拒绝在可能调用外部 embedding 或 rerank provider 的配置下运行。启动后端前建议设置：

```dotenv
AIFIX_AI_EMBEDDING_PROVIDER=local
AIFIX_AI_RERANK_PROVIDER=local
MILVUS_COLLECTION=aifix_knowledge_chunks_local_hash_v1_1024
MILVUS_IMAGE_COLLECTION=aifix_knowledge_images_local_hash_v1_1024
```

原因：

- `/api/knowledge/search/hybrid` 会触发 embedding 和 rerank 链路。
- 质量回归需要可重复，不应默认消耗 DashScope 或其他外部服务额度。
- `local` embedding 使用确定性 feature hashing，不需要模型密钥。
- `local` rerank 使用确定性词法重排，不调用 DashScope `text-rerank`。
- 本地哈希向量不得与云 embedding 向量混入同一个 Milvus collection，因此 collection 名包含 `local_hash_v1` 版本标识。

若 `.env.local` 配置了远程 `MILVUS_URI`，它会覆盖 Docker 内的本地 Milvus。竞赛离线回归可在当前 PowerShell 进程临时指定：

```powershell
$env:MILVUS_URI = "http://milvus:19530"
docker compose --env-file .env.local --profile vector up -d --build backend
```

该方式不修改密钥文件，关闭当前终端后即可恢复。不要把真实 Milvus token 写入文档或提交到仓库。

`AIFIX_AI_CHAT_PROVIDER` 不参与该脚本的核心检查；脚本只调用混合检索接口，不调用聊天生成接口。

需要在线真实模型评测时，显式传入：

```powershell
.\scripts\run-quality-regression.ps1 -AllowExternalProviders
```

## 3. 用例来源

首次运行前，可通过正式的上传、审核、解析和向量索引链路幂等导入竞赛演示知识基线：

```powershell
.\scripts\seed-competition-knowledge.ps1 -BaseUrl "http://localhost:8080"
```

知识文件位于 `scripts/demo-knowledge/`，均明确标注为竞赛演示资料，不冒充制造商正式手册。若历史索引任务已达到最大重试次数，脚本会调用管理员接口 `POST /api/knowledge/documents/{id}/reindex` 创建新的索引任务。

## 4. 用例定义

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
| `query` / `text` / `question` | 检索问题 |
| `deviceModel` | 设备型号过滤 |
| `documentId`、`fileType`、`sourceType` | 检索过滤条件 |
| `topK`、`imageTopK` | 文本和图片证据数量 |
| `expectedKeywords` | 期望命中的关键词 |
| `expectedSources` / `expectedCitations` | 期望来源 |
| `forbiddenTexts` / `forbiddenText` | 禁止出现的文本 |
| `minKeywordCoverage` | 关键词覆盖率阈值 |
| `minCitationCoverage` | 来源覆盖率阈值 |

## 5. 指标

该脚本只做确定性检查，不调用评测模型。

| 指标 | 通过条件 |
| --- | --- |
| `answer_non_empty` | 由 `mergedEvidences.content` 或全部证据内容拼出的确定性答案不为空 |
| `expected_keyword_hit` | `expectedKeywords` 覆盖率大于等于 `minKeywordCoverage` |
| `source_hit` | `expectedSources` / `expectedCitations` 覆盖率大于等于 `minCitationCoverage` |
| `no_forbidden_text` | 证据文本和确定性答案中不包含禁用文本 |

脚本使用 `mergedEvidences` 作为主要答案来源；为空时回退到 `textEvidences` 和 `imageEvidences`。

## 6. 阈值

按通过率判断 Run 级别状态：

```powershell
.\scripts\run-quality-regression.ps1 -MinPassRate 0.8
```

也可以通过环境变量配置：

```powershell
$env:MIN_PASS_RATE = "0.8"
.\scripts\run-quality-regression.ps1
```

默认 `MIN_PASS_RATE=0.8`。如果 `pass_rate < MIN_PASS_RATE`，脚本会非 0 退出。仅做接口连通性排查时可以显式传入 `-MinPassRate 0 -SkipPersist`，但该结果不能作为质量验收通过证据。

## 7. 报告

脚本在 `OutputDir` 写入：

```text
quality-regression-<timestamp>.json
quality-regression-<timestamp>.md
```

默认还会通过 `POST /api/eval/runs` 将运行汇总与逐用例明细持久化到 `eval_runs`、`eval_run_items`，可通过以下接口查询：

```text
GET /api/eval/runs
GET /api/eval/runs/latest
GET /api/eval/runs/{runId}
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

## 8. 回归判断

启用 `-FailOnRegression` 后，脚本会和输出目录中上一份 `quality-regression-*.json` 对比：

- `responseSuccessRate` 下降。
- `averageKeywordCoverage` 下降。
- `averageCitationCoverage` 下降。
- 本轮存在失败用例。

满足任意条件时脚本非 0 退出。

## 9. 输出示例

```text
Summary: status=FAIL total=2 passed=1 failed=1 passRate=0.5 minPassRate=0.8
Failures:
- `rag-vf800-overload-basic`: caseId=rag-vf800-overload-basic failed metrics: expected_keyword_hit, source_hit
```
