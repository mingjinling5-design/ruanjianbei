# Chat/RAG 端到端 Smoke 指南

更新时间：2026-06-06

本指南面向最小联调验收，覆盖 `/api/chat`、`/api/ai/chat`、`/api/ai/chat/stream`、`/api/knowledge/search/hybrid`。内容按当前后端真实实现编写，不以历史 API First 文档为准。

## 1. 最小启动

从仓库根目录执行：

```powershell
.\start.ps1 -Minimal
```

当前约定是后端必须通过 Docker Compose 启动。若只在 `backend/` 目录内调试脚本，可直接执行：

```powershell
..\start.ps1 -Minimal
```

真实模型联调前必须在 canonical `backend/.env` 中提供（或显式传入 `-EnvFile`）：

```dotenv
# Configure the credential required by the explicitly selected provider.
OPENAI_API_KEY=sk-...
DASHSCOPE_API_KEY=sk-...
```

常用端口来自 `backend/.env` 或环境变量，默认：

- 后端：`http://localhost:8080`
- 前端：`http://localhost:5173`
- 演示账号：`admin / 123456`

如果只验证 JWT、SSE 错误事件、RAG 检索降级和 rerank provider=none，不希望自动化真实调用 DashScope rerank，可在启动前设置：

```dotenv
AIFIX_AI_RERANK_PROVIDER=none
```

当前后端没有 chat/embedding 的 no-op provider；`AIFIX_AI_CHAT_PROVIDER=none` 或 `AIFIX_AI_EMBEDDING_PROVIDER=none` 不会真正禁用对应模型，除 `mimo` 外会回落到 Qwen 实现。离线自动化如果没有配置 `DASHSCOPE_API_KEY`，聊天接口应返回标准错误或 SSE `error` 事件；hybrid 检索在 embedding 调用失败后会尽量降级到 MySQL 文本 fallback 和关键词召回。严格避免外部调用时，不要提供真实模型 Key，并在隔离网络或可接受模型错误的环境中运行 smoke。

## 2. 登录获取 JWT

```powershell
$BaseUrl = "http://localhost:8080"
$login = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" `
  -Method Post `
  -ContentType "application/json; charset=utf-8" `
  -Body (@{ username = "admin"; password = "123456" } | ConvertTo-Json)

$token = $login.data.token
$headers = @{ Authorization = "Bearer $token" }
```

后续所有业务接口都需要 `Authorization: Bearer <JWT>`。`/api/auth/login` 和 `/api/health` 例外。

## 3. `/api/chat` 同步聊天

定位：前端兼容同步入口，返回统一 `ApiResponse`。它不是 SSE。

请求：

```powershell
$body = @{
  question = "DX-2025 控制柜 E03 报警且温升异常，优先排查什么？"
  conversationId = "smoke-sync-001"
  useKnowledge = "true"
  topK = "3"
  imageTopK = "2"
  returnEvidence = "true"
} | ConvertTo-Json

Invoke-RestMethod -Uri "$BaseUrl/api/chat" `
  -Method Post `
  -Headers $headers `
  -ContentType "application/json; charset=utf-8" `
  -Body $body
```

响应说明：

- 不传 `returnEvidence=true` 且不传 `includeImages=true` 时，`data` 是 answer 字符串。
- 传 `returnEvidence=true` 或 `includeImages=true` 时，`data.answer` 是回答，`data.images` 是图片证据，`data.retrieval` 是完整 RAG 检索结果。
- 若未配置或无法访问 DashScope，接口会返回 `code=500` 的统一 JSON；这说明模型链路不可用，不代表 JWT 或 RAG smoke 必然失败。

## 4. `/api/ai/chat` SSE 聊天

定位：主 SSE 聊天入口，返回 `text/event-stream`。

请求：

```powershell
$body = @{
  conversationId = "smoke-sse-001"
  prompt = "请用三点说明 DX-2025 E03 温升异常的安全排查顺序。"
  useKnowledge = $true
  topK = 3
  imageTopK = 2
} | ConvertTo-Json

$sseHeaders = $headers.Clone()
$sseHeaders["Accept"] = "text/event-stream"

Invoke-WebRequest -Uri "$BaseUrl/api/ai/chat" `
  -Method Post `
  -Headers $sseHeaders `
  -ContentType "application/json; charset=utf-8" `
  -Body $body
```

SSE 事件格式固定为：

```text
event: session
data: {"conversationId":"...","messageId":"...","userMessageId":"...","images":[...]}

event: message
data: {"conversationId":"...","messageId":"...","content":"增量文本"}

event: done
data: {"conversationId":"...","messageId":"...","answer":"完整回答","images":[...]}

event: error
data: {"conversationId":"...","messageId":null,"error":"错误原因"}
```

正常模型链路通常是 `session` -> 多个 `message` -> `done`。模型配置缺失、DashScope 不可达或超时时，后端会发送 `error` 并关闭连接。

## 5. `/api/ai/chat/stream` SSE 兼容路径

定位：兼容前端调用习惯的 SSE 路径，行为与 `/api/ai/chat` 一致。

```powershell
$sseHeaders = $headers.Clone()
$sseHeaders["Accept"] = "text/event-stream"

Invoke-WebRequest -Uri "$BaseUrl/api/ai/chat/stream" `
  -Method Post `
  -Headers $sseHeaders `
  -ContentType "application/json; charset=utf-8" `
  -Body $body
```

验收时不要把 `/api/ai/chat/stream` 写成同步 JSON 接口；它同样需要按 SSE 消费。

## 6. `/api/knowledge/search/hybrid` 混合检索

定位：RAG 调试接口，用于验证文本 chunk、图片描述和合并重排证据。需要 `USER` 或 `ADMINISTRATOR` 角色。

```powershell
$hybridBody = @{
  text = "DX-2025 E03 温升异常 风扇 扭矩 标记"
  deviceModel = "DX-2025"
  topK = 5
  imageTopK = 3
} | ConvertTo-Json

Invoke-RestMethod -Uri "$BaseUrl/api/knowledge/search/hybrid" `
  -Method Post `
  -Headers $headers `
  -ContentType "application/json; charset=utf-8" `
  -Body $hybridBody
```

响应核心字段：

```json
{
  "code": 200,
  "data": {
    "queryText": "DX-2025 E03 温升异常 风扇 扭矩 标记\ndeviceModel: DX-2025",
    "textEvidences": [],
    "imageEvidences": [],
    "mergedEvidences": [],
    "confidence": 0.0
  }
}
```

证据字段说明：

- `textEvidences`：文本 chunk 证据。
- `imageEvidences`：维修手册图片的 `description/searchableText` 证据，不是原始图片视觉向量。
- `mergedEvidences`：文本、图片、关键词候选融合后再重排的候选。
- `confidence`：top evidence 置信度，真实 rerank 低置信且无确定性证据时可能返回空证据。
- `sourceLocation`：证据溯源定位，包含文档、chunk、图片、页码、`sourceUrl`、`viewerUrl` 等。
- `metadata.retrievalScore`：召回融合分，必须保留。
- `metadata.rerankScore`：仅用于重排序展示，不覆盖 `score` 或 `retrievalScore`。

没有导入并审核知识文档、没有 Zilliz/Milvus 或外部 embedding 不可用时，接口仍应返回 `code=200` 和空证据数组，或返回本地/MySQL 关键词召回结果。外部服务缺失不是本接口 smoke 的唯一失败条件。

## 7. rerank provider=none 降级

`AIFIX_AI_RERANK_PROVIDER=none` 时不会调用 DashScope `text-rerank` HTTP 接口，而是使用本地 `NoopRerankService`。该路径用于自动化和离线 smoke：

- 不真实调用 DashScope。
- 保持召回排序，不替换 `RagEvidence.score`。
- 若存在候选，`mergedEvidences[*].metadata.retrievalScore` 仍是召回融合分。
- `metadata.rerankScore` 可能出现，值来自本地 no-op 候选分，不代表 DashScope rerank 成功。

DashScope rerank 真正启用时仍必须走专用接口：

```text
https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank
```

不要改走 OpenAI 兼容 `base-url`。

## 8. 后端 smoke 脚本

运行：

```powershell
.\scripts\smoke-chat-rag.ps1
```

指定地址：

```powershell
.\scripts\smoke-chat-rag.ps1 -BaseUrl "http://localhost:8080"
```

要求模型链路也必须成功时：

```powershell
.\scripts\smoke-chat-rag.ps1 -RequireModelSuccess
```

脚本覆盖：

- `/api/health`
- `/api/auth/login` 获取 JWT
- `/api/knowledge/search/hybrid` RAG shape、证据计数、rerank 降级提示
- `/api/chat` 同步聊天
- `/api/ai/chat` SSE 事件
- `/api/ai/chat/stream` SSE 事件

脚本成功不等于 DashScope/Zilliz 已真实可用；它会在输出里标明模型或检索降级原因。若要验证真实 DashScope，需要配置 `DASHSCOPE_API_KEY`，并将 chat、embedding、rerank provider 配置为 `qwen`；不要把 chat 或 embedding 写成 `none`，因为当前实现不会把它们切到 no-op。
