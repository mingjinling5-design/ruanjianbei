# 后端当前真实可联调 API 文档

更新时间：2026-05-22  
适用范围：当前 `backend/` Spring Boot 实现、前端联调、Postman/Apifox 调试。  
权威依据：`AuthController`、`DeviceController`、`KnowledgeController`、`KnowledgeDocumentController`、`KnowledgeSearchController`、`MultimodalRagController`、`AiController`、`MvpFacadeController`、`AuditFeedbackController`、`AiFeedbackController`、`DocumentIndexTaskController`、`SopController`。

> 旧 `doc/api-docs.md`、早期 API First 草案中的 `/api/chat/ask`、`/api/workorder/extract`、`/api/workorder/submit` 等路径是历史设计参考，不作为当前联调依据。当前同步聊天入口是 `POST /api/chat`；SSE 主入口是 `POST /api/ai/chat` 和 `POST /api/ai/chat/stream`。

## 1. 通用约定

### 1.1 基础地址

- 本地后端默认：`http://localhost:8080`
- Docker/前端代理联调：以前端 nginx/Vite 代理暴露的 `/api/**` 为准。
- Knife4j：`/doc.html`

### 1.2 鉴权

除以下路径外，`/api/**` 当前都会经过 JWT 拦截器：

- `POST /api/auth/login`
- `POST /api/auth/register`
- `GET /api/health`

其余接口请求头统一携带：

```http
Authorization: Bearer <JWT>
Content-Type: application/json
```

文件上传接口使用 `multipart/form-data`。SSE 接口建议增加：

```http
Accept: text/event-stream
```

角色约束：

| 角色码 | 说明 |
| --- | --- |
| `USER` | 普通维修/使用用户 |
| `REVIEWER` | 审核员 |
| `ADMINISTRATOR` | 管理员 |

### 1.3 统一响应

除 SSE 流式接口外，REST 接口统一返回 `ApiResponse<T>`：

```json
{
  "code": 200,
  "message": "成功",
  "data": {}
}
```

错误也通常使用 HTTP 200 承载业务错误码，前端应以 `body.code` 判断：

| code | 含义 |
| --- | --- |
| `200` | 成功 |
| `400` | 请求参数错误、JSON 格式错误、上传字段缺失 |
| `401` | 缺少或无效 `Authorization` Token |
| `403` | 角色权限不足 |
| `500` | 系统繁忙、模型/向量库/外部服务调用失败 |

错误示例：

```json
{
  "code": 401,
  "message": "缺少Authorization Token",
  "data": null
}
```

### 1.4 当前能力边界

- 设备、知识文档、审核、反馈、索引任务已走真实 MySQL/MyBatis-Plus。
- 聊天已接入真实 Qwen 主路径和 RAG 编排；真实调用依赖 `DASHSCOPE_API_KEY`。
- RAG 已融合文本向量、图片描述向量、本地/MySQL 关键词召回、关联证据补充和 rerank。
- `/api/chat` 是同步兼容入口；`/api/ai/chat`、`/api/ai/chat/stream` 是 SSE 主入口。
- 工单相关 `/api/work-orders/**` 当前仍是 MVP 门面/演示数据，尚未完成正式 `work_order` 表落库闭环。
- PDF 当前主要支持嵌入图片抽取、描述和检索；PDF 正文、Word 正文、扫描件 OCR 正文入库仍未完成。

## 2. 核心域一：认证与用户

### 2.1 接口总览

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | 否 | 注册用户并返回 JWT |
| `POST` | `/api/auth/login` | 否 | 登录并返回 JWT、用户和角色 |
| `POST` | `/api/auth/refresh` | 是 | 基于当前 JWT 刷新令牌 |
| `GET` | `/api/users` | 是 | MVP 门面用户列表 |

### 2.2 登录

`POST /api/auth/login`

请求：

```json
{
  "username": "admin",
  "password": "123456"
}
```

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "token": "<jwt>",
    "userId": 1,
    "username": "admin",
    "role": "admin",
    "roles": ["ADMINISTRATOR"]
  }
}
```

### 2.3 注册

`POST /api/auth/register`

请求：

```json
{
  "username": "worker01",
  "password": "123456",
  "realName": "张工",
  "phone": "13800001111",
  "email": "worker01@example.com"
}
```

说明：`password` 长度为 6 到 64。响应结构同登录。

### 2.4 刷新令牌

`POST /api/auth/refresh`

请求头：

```http
Authorization: Bearer <JWT>
```

响应结构同登录。

## 3. 核心域二：知识库、审核与索引

### 3.1 接口总览

| 方法 | 路径 | 鉴权/角色 | 说明 |
| --- | --- | --- | --- |
| `GET` | `/api/devices?keyword=` | 是 | 真实设备列表 |
| `GET` | `/api/devices/{id}` | 是 | 设备详情 |
| `POST` | `/api/devices` | `REVIEWER`/`ADMINISTRATOR` | 创建设备 |
| `GET` | `/api/knowledge?keyword=` | 是 | 前端兼容知识文档列表 |
| `POST` | `/api/knowledge/documents` | `USER`/`REVIEWER`/`ADMINISTRATOR` | 上传知识文档 |
| `GET` | `/api/knowledge/documents?reviewStatus=` | 是 | 文档列表 |
| `POST` | `/api/knowledge/documents/{id}/approve` | `REVIEWER`/`ADMINISTRATOR` | 文档审核通过 |
| `POST` | `/api/knowledge/documents/{id}/reject` | `REVIEWER`/`ADMINISTRATOR` | 文档审核驳回 |
| `GET` | `/api/audit/list?type=` | 是 | MVP 审核队列，真实待审核文档 |
| `POST` | `/api/audit/{id}/approve` | 是 | MVP 审核通过门面 |
| `POST` | `/api/audit/{id}/reject` | 是 | MVP 审核驳回门面 |
| `GET` | `/api/knowledge/index-tasks` | `REVIEWER`/`ADMINISTRATOR` | 索引任务列表 |
| `POST` | `/api/knowledge/index-tasks/{id}/retry` | `REVIEWER`/`ADMINISTRATOR` | 重试索引任务 |
| `POST` | `/api/knowledge/index-tasks/run-pending` | `REVIEWER`/`ADMINISTRATOR` | 立即调度待处理任务 |
| `GET` | `/api/knowledge/documents/{documentId}/images` | 是 | 文档图片资产列表 |
| `GET` | `/api/knowledge/images/{imageId}` | 是 | 图片资产详情 |
| `POST` | `/api/knowledge/images/{imageId}/describe` | `REVIEWER`/`ADMINISTRATOR` | 重新生成图片描述 |
| `POST` | `/api/knowledge/images/{imageId}/reindex` | `REVIEWER`/`ADMINISTRATOR` | 重新索引图片描述向量 |

### 3.2 设备列表

`GET /api/devices?keyword=DX-2025`

响应 `data[]` 字段：

| 字段 | 说明 |
| --- | --- |
| `id` | 设备 ID |
| `deviceCode` | 设备编码 |
| `deviceName` | 设备名称 |
| `deviceModel` | 设备型号 |
| `category` | 设备分类 |
| `manufacturer` | 厂商 |
| `status` | 状态 |

### 3.3 创建设备

`POST /api/devices`

请求：

```json
{
  "deviceCode": "DX-2025-001",
  "deviceName": "DX-2025 电机控制柜",
  "deviceModel": "DX-2025",
  "category": "电气控制柜",
  "manufacturer": "示例厂商",
  "description": "东线一号控制柜"
}
```

### 3.4 知识文档上传

`POST /api/knowledge/documents`

`Content-Type: multipart/form-data`

表单字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `title` | String | 是 | 文档标题 |
| `sourceType` | String | 否 | 来源类型，如 `manual`、`case` |
| `deviceId` | Long | 否 | 关联设备 ID |
| `file` | File | 是 | 上传文件 |

curl 示例：

```bash
curl -X POST "http://localhost:8080/api/knowledge/documents" \
  -H "Authorization: Bearer <JWT>" \
  -F "title=DX-2025 控制柜维护手册" \
  -F "sourceType=manual" \
  -F "deviceId=1" \
  -F "file=@DX-2025.pdf"
```

说明：上传后写入 `knowledge_documents`，进入审核流程；审核通过后会创建解析/向量索引任务。

### 3.5 知识文档列表

`GET /api/knowledge/documents?reviewStatus=PENDING`

响应 `data[]` 为 `KnowledgeDocument` 实体当前字段。前端列表优先使用兼容接口：

`GET /api/knowledge?keyword=控制柜`

兼容列表 `data[]` 关键字段：

| 字段 | 说明 |
| --- | --- |
| `id` | 文档 ID |
| `title` | 标题 |
| `device` | 关联设备型号 |
| `type` | 文件类型 |
| `status` | 审核状态 |
| `parseStatus` | 解析状态 |
| `vectorStatus` | 向量状态 |
| `fileUrl` | 文件访问地址 |
| `createdAt` | 创建时间 |

### 3.6 审核队列与审核

查询待审核队列：

`GET /api/audit/list?type=all`

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": [
    {
      "id": 1,
      "title": "DX-2025 控制柜维护手册",
      "type": "文档",
      "submitter": "张工",
      "time": "2026-05-17 22:10:03",
      "status": "待审核"
    }
  ]
}
```

审核通过：

```http
POST /api/audit/1/approve?remark=内容可入库
Authorization: Bearer <JWT>
```

审核驳回：

```http
POST /api/audit/1/reject?reason=资料不完整&remark=请补充型号页
Authorization: Bearer <JWT>
```

文档 Controller 也提供更直接的审核接口：

- `POST /api/knowledge/documents/{id}/approve?remark=...`
- `POST /api/knowledge/documents/{id}/reject`

驳回请求体：

```json
{
  "reason": "资料不完整",
  "remark": "请补充型号页"
}
```

### 3.7 索引任务

索引任务来自知识文档审核通过后的解析与向量化链路。当前真实能力包括 TXT 分块、PDF 嵌入图片抽取、图片描述生成、文本/图片描述向量入库、失败重试。

查询：

`GET /api/knowledge/index-tasks?documentId=1&status=FAILED`

重试：

`POST /api/knowledge/index-tasks/10/retry`

立即调度：

`POST /api/knowledge/index-tasks/run-pending`

### 3.8 图片资产

文档图片列表：

`GET /api/knowledge/documents/12/images`

图片详情：

`GET /api/knowledge/images/1`

响应 `KnowledgeDocumentImageResponse` 关键字段：

| 字段 | 说明 |
| --- | --- |
| `id` | 图片资产 ID |
| `documentId` | 知识文档 ID |
| `chunkId` | 关联文本 chunk ID |
| `imageUrl` | 图片访问地址 |
| `pageNo` | 页码 |
| `imageType` | 图片类型 |
| `description` | 模型生成描述 |
| `searchableText` | 用于检索和 embedding 的文本 |
| `vectorStatus` | 图片描述向量状态 |
| `parseStatus` | 图片解析状态 |

## 4. 核心域三：AI 聊天与 RAG 检索

### 4.1 接口总览

| 方法 | 路径 | 返回 | 说明 |
| --- | --- | --- | --- |
| `POST` | `/api/chat` | `ApiResponse<String/Object>` | 同步兼容聊天入口 |
| `POST` | `/api/ai/chat` | `text/event-stream` | SSE 主入口 |
| `POST` | `/api/ai/chat/stream` | `text/event-stream` | SSE 兼容入口 |
| `POST` | `/api/knowledge/search/hybrid` | `ApiResponse<HybridRetrievalResponse>` | 真实混合 RAG 检索调试 |
| `POST` | `/api/knowledge/search` | `ApiResponse<KnowledgeSearchResponse>` | 旧兼容多模态检索入口 |
| `POST` | `/api/search/multimodal` | `ApiResponse<List<Map>>` | MVP 门面检索 |
| `POST` | `/api/ai/embedding` | `ApiResponse<Map>` | 文本向量化 |
| `POST` | `/api/ai/vision/extract` | `ApiResponse<Map>` | 图片内容提取 |

### 4.2 同步聊天兼容入口

`POST /api/chat`

说明：这是前端同步兼容入口，当前已通过 `MvpFacadeService` 进入 `RagOrchestratorService`，默认执行 RAG 检索增强后调用真实 Qwen 模型。不是 SSE。

请求：

```json
{
  "conversationId": "conv-20260522-001",
  "question": "DX-2025 控制柜 E03 温升报警应先排查什么？",
  "deviceId": "1",
  "useKnowledge": "true",
  "topK": "5",
  "imageTopK": "3"
}
```

普通响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": "建议先停机断电并确认散热风道、风扇、温度传感器和负载状态..."
}
```

如传 `returnEvidence=true` 或 `includeImages=true`，`data` 会变为对象：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "answer": "建议先停机断电...",
    "images": [],
    "retrieval": {
      "queryText": "DX-2025 控制柜 E03 温升报警应先排查什么？",
      "textEvidences": [],
      "imageEvidences": [],
      "mergedEvidences": []
    }
  }
}
```

### 4.3 SSE 聊天主入口

`POST /api/ai/chat`  
`POST /api/ai/chat/stream`

说明：两个路径行为一致，均返回 `SseEmitter`。当前 SSE 会话已持久化到 `chat_sessions`、`chat_messages`，并在异步线程中显式传递 JWT 登录态。

请求：

```json
{
  "conversationId": "conv-20260522-001",
  "prompt": "请按步骤说明 DX-2025 控制柜 E03 温升报警的处理流程。",
  "deviceId": 1,
  "useKnowledge": true,
  "topK": 5,
  "imageTopK": 3
}
```

字段说明：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | String | 否 | 会话 ID，空则后端生成或解析默认会话 |
| `prompt` | String | 是 | 用户输入 |
| `deviceId` | Long | 否 | 设备过滤 |
| `useKnowledge` | Boolean | 否 | 是否启用知识库；`false` 时不检索证据 |
| `topK` | Integer | 否 | 文本证据数量，默认 5，最大 20 |
| `imageTopK` | Integer | 否 | 图片证据数量，默认 3，最大 20 |

SSE 事件：

```text
event: session
data: {"conversationId":"conv-20260522-001","messageId":"msg-a","userMessageId":"msg-u","images":[]}

event: message
data: {"conversationId":"conv-20260522-001","messageId":"msg-a","content":"一、结论..."}

event: done
data: {"conversationId":"conv-20260522-001","messageId":"msg-a","answer":"完整回答文本","images":[]}
```

错误事件：

```text
event: error
data: {"conversationId":"conv-20260522-001","messageId":"msg-a","error":"模型连接中断，请稍后重试。"}
```

前端消费要点：

- 不能按普通 JSON 一次性读取。
- 使用 `fetch` stream 或兼容 POST SSE 的客户端读取事件流。
- `message.content` 是增量片段，前端需自行拼接。
- `done.answer` 是完整最终答案。
- `session.images`、`done.images` 是本轮检索到的图片证据。

### 4.4 混合 RAG 检索

`POST /api/knowledge/search/hybrid`

角色：`USER`、`REVIEWER`、`ADMINISTRATOR`

请求：

```json
{
  "text": "凸轮轴正时标记怎么对齐，注意哪些扭矩值？",
  "deviceModel": "DX-2025",
  "topK": 5,
  "imageTopK": 3
}
```

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "queryText": "凸轮轴正时标记怎么对齐，注意哪些扭矩值？\ndeviceModel: DX-2025",
    "textEvidences": [
      {
        "evidenceType": "TEXT",
        "documentId": 12,
        "chunkId": 34,
        "imageId": null,
        "title": "DX-2025 维修手册",
        "content": "相关手册片段...",
        "imageUrl": null,
        "pageNo": null,
        "score": 0.82,
        "metadata": {
          "source": "text_vector",
          "retrievalScore": 0.82,
          "candidateId": "TEXT:34"
        }
      }
    ],
    "imageEvidences": [
      {
        "evidenceType": "IMAGE",
        "documentId": 12,
        "chunkId": 34,
        "imageId": 7,
        "title": "DX-2025 维修手册",
        "content": "图片描述或 searchableText...",
        "imageUrl": "/files/document-images/doc-12/page-3-img-1.png",
        "pageNo": 3,
        "score": 0.76,
        "metadata": {
          "source": "image_vector",
          "retrievalScore": 0.76,
          "imageType": "MARKING_DIAGRAM"
        }
      }
    ],
    "mergedEvidences": [
      {
        "evidenceType": "TEXT",
        "documentId": 12,
        "chunkId": 34,
        "imageId": null,
        "title": "DX-2025 维修手册",
        "content": "相关手册片段...",
        "imageUrl": null,
        "pageNo": null,
        "score": 0.82,
        "metadata": {
          "candidateId": "TEXT:34",
          "retrievalScore": 0.82,
          "rerankScore": 0.91,
          "rerankRank": 1
        }
      }
    ]
  }
}
```

证据字段说明：

| 字段 | 说明 |
| --- | --- |
| `evidenceType` | `TEXT` 或 `IMAGE` |
| `documentId` | 知识文档 ID |
| `chunkId` | 文本 chunk ID，图片证据可能关联文本 chunk |
| `imageId` | 图片资产 ID，仅图片证据有值 |
| `title` | 文档标题 |
| `content` | 文本片段或图片描述/searchableText |
| `imageUrl` | 图片访问地址，仅图片证据通常有值 |
| `pageNo` | 手册页码 |
| `score` | 召回融合分，rerank 不覆盖该字段 |
| `metadata.source` | 候选来源，如 `text_vector`、`image_vector`、`keyword_text`、`keyword_image`、`text_related_image`、`image_related_text` |
| `metadata.retrievalScore` | 召回融合分，保留原始检索排序依据 |
| `metadata.rerankScore` | rerank 分数，仅 rerank 成功时出现 |
| `metadata.rerankRank` | rerank 名次，仅 rerank 成功时出现 |

降级行为：

- embedding 或向量库调用失败时，会尝试本地/向量服务文本 fallback 检索。
- 文本向量无结果时，会继续尝试文本 fallback 检索。
- 关键词召回独立兜底，失败时只返回空关键词候选，不中断整体检索。
- rerank provider 为 `none`、返回空结果或调用失败时，`mergedEvidences` 按召回融合分排序返回；此时通常没有 `metadata.rerankScore`。
- `RagEvidence.score` 与 `metadata.retrievalScore` 始终表示召回融合分，不能用 `rerankScore` 覆盖。

### 4.5 兼容知识检索

`POST /api/knowledge/search`

JSON 请求：

```json
{
  "text": "控制柜 E03 温升报警",
  "deviceModel": "DX-2025",
  "topK": 5
}
```

也支持 `multipart/form-data` 参数：`text`、`deviceModel`、`topK`、`image`。该接口返回 `KnowledgeSearchResponse`，用于旧联调兼容；当前 RAG 调试和聊天证据验证优先使用 `/api/knowledge/search/hybrid`。

### 4.6 向量化与视觉提取

文本向量化：

`POST /api/ai/embedding`

```json
{
  "text": "控制柜 E03 报警，温升异常，风扇有异响。"
}
```

图片内容提取：

`POST /api/ai/vision/extract`

```json
{
  "imageUrl": "https://example.com/device-fault.jpg",
  "prompt": "请识别图片中的设备铭牌、故障现象和可见风险点。"
}
```

## 5. 核心域四：反馈、SOP 与工单门面

### 5.1 接口总览

| 方法 | 路径 | 鉴权/角色 | 说明 |
| --- | --- | --- | --- |
| `POST` | `/api/ai/feedback` | `USER`/`REVIEWER`/`ADMINISTRATOR` | 提交 AI 回答纠错 |
| `GET` | `/api/audit/feedbacks` | `REVIEWER`/`ADMINISTRATOR` | 查询待审核 AI 反馈 |
| `POST` | `/api/audit/feedback/{id}` | `REVIEWER`/`ADMINISTRATOR` | 审核 AI 反馈 |
| `GET` | `/api/sop/template` | 是 | 查询 SOP 模板 |
| `POST` | `/api/sop/record` | `USER`/`REVIEWER`/`ADMINISTRATOR` | 提交 SOP 执行记录 |
| `GET` | `/api/work-orders` | 是 | MVP 工单列表门面 |
| `GET` | `/api/work-orders/my` | 是 | 我的工单门面 |
| `GET` | `/api/work-orders/{id}` | 是 | 工单详情门面 |
| `POST` | `/api/work-orders` | 是 | 创建工单门面，当前非正式落库 |
| `POST` | `/api/work-orders/summary` | 是 | 生成工单总结 |
| `POST` | `/api/work-orders/smart-submit` | 是 | 智能提交工单门面 |
| `GET` | `/api/workflow/repair-steps` | 是 | 检修步骤模板 |
| `POST` | `/api/workflow/generate-guide` | 是 | 生成检修指引 |
| `GET` | `/api/dashboard` | 是 | MVP 仪表盘 |
| `GET` | `/api/equipment/models` | 是 | 设备型号下拉 |

### 5.2 提交 AI 反馈

`POST /api/ai/feedback`

请求：

```json
{
  "conversationId": "conv-20260522-001",
  "messageId": "msg-20260522-001",
  "deviceId": 1,
  "questionText": "变频器过流报警如何处理？",
  "originalAnswer": "原 AI 回答",
  "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。"
}
```

响应 `data` 为 `AiFeedbackResponse`，关键字段：

| 字段 | 说明 |
| --- | --- |
| `id` | 反馈 ID |
| `feedbackStatus` | `0` 待审核、`1` 已通过、`2` 已驳回 |
| `feedbackStatusLabel` | 状态中文 |
| `indexedDocumentId` | 审核通过后生成的知识文档 ID |
| `reviewedAt` | 审核时间 |

### 5.3 审核 AI 反馈

查询待审核：

`GET /api/audit/feedbacks`

审核通过：

`POST /api/audit/feedback/101`

```json
{
  "approved": true,
  "reviewRemark": "修正内容可入库"
}
```

审核驳回：

```json
{
  "approved": false,
  "rejectReason": "修正内容缺少检修依据",
  "reviewRemark": "请补充手册来源"
}
```

说明：反馈审核通过后会生成已审核知识文档，并复用知识文档分块和索引链路。

### 5.4 SOP 模板与执行记录

查询模板：

`GET /api/sop/template?deviceModel=DX-2025&inspectionLevel=A`

提交记录：

`POST /api/sop/record`

```json
{
  "templateId": 1,
  "deviceId": 1,
  "workOrderNo": "WO-20260522-001",
  "startedAt": "2026-05-22T09:00:00",
  "completedAt": "2026-05-22T09:30:00",
  "recordStatus": 1,
  "result": {
    "steps": [
      {"name": "停机断电", "checked": true}
    ]
  },
  "abnormalDesc": ""
}
```

### 5.5 工单门面

当前工单接口用于 MVP 前端演示和联调，不是正式 `work_order` 表闭环。不要把早期草案 `/api/workorder/extract` 写成当前接口。

工单列表：

`GET /api/work-orders?status=处理中&keyword=控制柜`

创建工单门面：

`POST /api/work-orders`

```json
{
  "deviceName": "DX-2025 电机控制柜",
  "problemDesc": "运行后温升异常，面板报警 E03，风扇有异响。",
  "priority": "高",
  "contact": "张工",
  "contactPhone": "13800001111",
  "source": "人工创建"
}
```

生成工单总结：

`POST /api/work-orders/summary`

```json
{
  "deviceName": "DX-2025 电机控制柜",
  "deviceModel": "DX-2025",
  "faultPhenomenon": "E03 报警、温升异常",
  "aiJudgement": "疑似散热不良或温度传感器异常",
  "knowledgeSources": [],
  "completedSteps": [],
  "finalResult": "已完成停机检查，等待更换风扇。",
  "handler": "张工",
  "contactPhone": "13800001111"
}
```

智能提交工单门面：

`POST /api/work-orders/smart-submit`

请求体沿用工单总结结果字段，响应返回前端展示用工单对象。

## 6. 最小联调顺序

1. `POST /api/auth/login` 获取 `token`。
2. `GET /api/devices` 验证 JWT 和真实数据库访问。
3. `GET /api/knowledge?keyword=控制柜` 验证知识文档列表。
4. `POST /api/knowledge/search/hybrid` 验证文本/图片描述/关键词/rerank 检索。
5. `POST /api/chat` 验证同步兼容聊天。
6. `POST /api/ai/chat` 或 `/api/ai/chat/stream` 验证 SSE 流式聊天。
7. `POST /api/ai/feedback`、`GET /api/audit/feedbacks`、`POST /api/audit/feedback/{id}` 验证反馈闭环。

## 7. 历史草案路径说明

以下路径只存在于旧文档或设计稿中，当前后端 Controller 未实现，不能作为联调依据：

| 历史路径 | 当前替代 |
| --- | --- |
| `POST /api/chat/ask` | 同步用 `POST /api/chat`；流式用 `POST /api/ai/chat` |
| `POST /api/workorder/extract` | 暂无正式实现；当前仅有 `/api/work-orders/summary`、`/api/work-orders/smart-submit` 门面 |
| `POST /api/workorder/submit` | 暂无正式实现；当前 `POST /api/work-orders` 是 MVP 门面 |
| 早期“内存会话”描述 | 当前聊天会话已持久化到 `chat_sessions`、`chat_messages` |
