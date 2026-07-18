# SOP 与 AI 反馈闭环技术说明

更新时间：2026-06-06

## 1. 适用范围

本文档覆盖以下后端接口与数据闭环：

- `GET /api/sop/template`
- `POST /api/sop/record`
- `POST /api/ai/feedback`
- `GET /api/audit/feedbacks`
- `POST /api/audit/feedback/{id}`

其中 `AiFeedback` 链路已按联调口径统一为：

- 入参、出参字段统一使用 `camelCase`
- 普通业务错误、参数错误和系统异常统一返回 `{"code","message","data"}`，其中鉴权/权限类错误会带 HTTP `401` / `403`
- 反馈时间字段统一返回 `yyyy-MM-dd HH:mm:ss`

## 2. 统一响应与错误码

普通 REST 接口统一返回：

```json
{
  "code": 200,
  "message": "成功",
  "data": {}
}
```

错误响应示例：

```json
{
  "code": 400,
  "message": "审核驳回时必须填写 rejectReason",
  "data": null
}
```

错误码约定：

| code | 含义 | 典型场景 |
| --- | --- | --- |
| 200 | 成功 | 查询、提交、审核成功 |
| 400 | 参数错误或业务校验失败 | 字段缺失、类型不符、重复审核 |
| 401 | 未登录或登录态失效 | 缺少 Token、Token 过期 |
| 403 | 权限不足 | 非管理员调用审核接口 |
| 500 | 系统异常 | 文件落盘失败、模型或索引链路异常 |

联调说明：

- 前端必须优先判断 `body.code`，同时正确处理 HTTP `401` / `403` 登录态和权限异常。
- 非 SSE 接口失败时固定 `data = null`。
- 参数校验、业务异常、鉴权异常都统一走同一套 JSON 返回格式；其中参数校验和普通业务错误通常为 HTTP 200，鉴权和权限错误通常为 HTTP 401/403。

## 3. 数据表与状态约定

涉及三张业务表：

- `sop_templates`：保存设备型号和检修等级对应的固定 SOP 模板。
- `sop_records`：保存维修人员提交的 SOP 执行记录。
- `ai_feedbacks`：保存用户对 AI 回答的人工修正。

`ai_feedbacks.feedback_status` 状态约定：

| 值 | 含义 |
| --- | --- |
| 0 | 待审核 |
| 1 | 已通过 |
| 2 | 已驳回 |

AI 反馈审核通过后，会通过 `indexed_document_id` 关联自动生成的 `knowledge_documents` 记录，便于追溯“哪条人工修正进入了知识库”。

## 4. SOP 接口

### 4.1 SOP 模板查询

`GET /api/sop/template?deviceModel={deviceModel}&inspectionLevel={inspectionLevel}`

从 `sop_templates` 中读取启用状态模板，按最新 ID 返回一条匹配记录。

### 4.2 SOP 执行记录提交

`POST /api/sop/record`

请求体示例：

```json
{
  "templateId": 1,
  "deviceId": 1,
  "workOrderNo": "WO-20260514-001",
  "startedAt": "2026-05-14T09:00:00",
  "completedAt": "2026-05-14T10:00:00",
  "recordStatus": 1,
  "result": {
    "steps": [
      {
        "stepNo": 1,
        "completed": true,
        "remark": "已断电并挂牌"
      }
    ]
  },
  "abnormalDesc": null
}
```

## 5. AI 反馈提交接口

### 5.1 提交反馈

`POST /api/ai/feedback`

请求字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | String | 否 | 会话 ID，最长 64 |
| messageId | String | 否 | 消息 ID，最长 64 |
| deviceId | Long | 否 | 设备 ID，传值时必须为正整数 |
| questionText | String | 是 | 用户问题原文，最长 1000 |
| originalAnswer | String | 否 | AI 原始回答，最长 5000 |
| correctedAnswer | String | 是 | 人工修正答案，最长 5000 |
| feedbackType | String | 否 | 反馈分类，不传默认 `OTHER`；支持 `FACT_ERROR`、`SOURCE_ERROR`、`STEP_MISSING`、`SAFETY_RISK`、`FORMAT_ISSUE`、`RETRIEVAL_MISS`、`OTHER` |
| severity | String | 否 | 严重级别，不传默认 `MEDIUM`；支持 `LOW`、`MEDIUM`、`HIGH`、`CRITICAL` |
| tags | Array<String> | 否 | 反馈标签，最多 20 个，每项最长 64，用于后续评测筛选 |
| expectedSources | Array<String> | 否 | 用户期望引用的文档、章节、URL 或来源说明，最多 20 个，每项最长 500 |

请求示例：

```json
{
  "conversationId": "conv-001",
  "messageId": "msg-001",
  "deviceId": 1,
  "questionText": "变频器过流报警如何处理？",
  "originalAnswer": "原AI回答",
  "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。",
  "feedbackType": "SOURCE_ERROR",
  "severity": "HIGH",
  "tags": ["变频器", "引用缺失"],
  "expectedSources": ["DX-2025维修手册 第3章"]
}
```

旧前端仍可只提交 `questionText`、`originalAnswer`、`correctedAnswer` 等原字段；后端会自动补齐 `feedbackType = OTHER`、`severity = MEDIUM`、`tags = []`、`expectedSources = []`。

成功响应示例：

```json
{
  "code": 200,
  "message": "AI反馈提交成功",
  "data": {
    "id": 101,
    "conversationId": "conv-001",
    "messageId": "msg-001",
    "submitterId": 12,
    "deviceId": 1,
    "questionText": "变频器过流报警如何处理？",
    "originalAnswer": "原AI回答",
    "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。",
    "feedbackType": "SOURCE_ERROR",
    "severity": "HIGH",
    "tags": ["变频器", "引用缺失"],
    "expectedSources": ["DX-2025维修手册 第3章"],
    "feedbackStatus": 0,
    "feedbackStatusLabel": "待审核",
    "reviewerId": null,
    "reviewRemark": null,
    "rejectReason": null,
    "indexedDocumentId": null,
    "reviewedAt": null,
    "createdAt": "2026-05-21 14:20:00",
    "updatedAt": "2026-05-21 14:20:00"
  }
}
```

### 5.2 常见错误示例

```json
{
  "code": 400,
  "message": "correctedAnswer 不能为空",
  "data": null
}
```

```json
{
  "code": 401,
  "message": "缺少Authorization Token",
  "data": null
}
```

## 6. AI 反馈审核接口

### 6.1 查询待审核反馈

`GET /api/audit/feedbacks`

成功响应示例：

```json
{
  "code": 200,
  "message": "查询待审核反馈成功",
  "data": [
    {
      "id": 101,
      "conversationId": "conv-001",
      "messageId": "msg-001",
      "submitterId": 12,
      "deviceId": 1,
      "questionText": "变频器过流报警如何处理？",
      "originalAnswer": "原AI回答",
      "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。",
      "feedbackType": "SOURCE_ERROR",
      "severity": "HIGH",
      "tags": ["变频器", "引用缺失"],
      "expectedSources": ["DX-2025维修手册 第3章"],
      "feedbackStatus": 0,
      "feedbackStatusLabel": "待审核",
      "reviewerId": null,
      "reviewRemark": null,
      "rejectReason": null,
      "indexedDocumentId": null,
      "reviewedAt": null,
      "createdAt": "2026-05-21 14:20:00",
      "updatedAt": "2026-05-21 14:20:00"
    }
  ]
}
```

### 6.2 审核反馈

`POST /api/audit/feedback/{id}`

通过请求体示例：

```json
{
  "approved": true,
  "rejectReason": null,
  "reviewRemark": "修正内容可入库"
}
```

驳回请求体示例：

```json
{
  "approved": false,
  "rejectReason": "修正内容缺少检修依据",
  "reviewRemark": "请补充标准来源"
}
```

审核成功响应示例：

```json
{
  "code": 200,
  "message": "AI反馈审核处理成功",
  "data": {
    "id": 101,
    "conversationId": "conv-001",
    "messageId": "msg-001",
    "submitterId": 12,
    "deviceId": 1,
    "questionText": "变频器过流报警如何处理？",
    "originalAnswer": "原AI回答",
    "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。",
    "feedbackType": "SOURCE_ERROR",
    "severity": "HIGH",
    "tags": ["变频器", "引用缺失"],
    "expectedSources": ["DX-2025维修手册 第3章"],
    "feedbackStatus": 1,
    "feedbackStatusLabel": "已通过",
    "reviewerId": 3,
    "reviewRemark": "修正内容可入库",
    "rejectReason": null,
    "indexedDocumentId": 501,
    "reviewedAt": "2026-05-21 14:30:00",
    "createdAt": "2026-05-21 14:20:00",
    "updatedAt": "2026-05-21 14:30:00"
  }
}
```

驳回时的校验错误示例：

```json
{
  "code": 400,
  "message": "审核驳回时必须填写 rejectReason",
  "data": null
}
```

重复审核错误示例：

```json
{
  "code": 400,
  "message": "该反馈已审核，不能重复处理",
  "data": null
}
```

## 7. 审核通过后的知识入库流转

1. `AiFeedbackService.audit` 校验反馈必须处于待审核状态。
2. 审核通过后调用 `KnowledgeDocumentService.createApprovedTextDocument`。
3. 该方法将“问题 + 修正答案”写成 TXT 文本，生成一条 `knowledge_documents` 记录：
   - `source_type = AI_FEEDBACK`
   - `review_status = APPROVED`
   - `vector_status = NOT_INDEXED`
4. 调用 `DocumentIndexTaskService.createDocumentParseTask(documentId)` 创建 `DOCUMENT_PARSE` 索引任务。
5. 索引调度器在启动后和定时任务中处理待执行任务：
   - `DOCUMENT_PARSE`：解析文档，写入 `knowledge_document_chunks`，并创建 `TEXT_CHUNK_INDEX` 与 `IMAGE_EXTRACT`。
   - `TEXT_CHUNK_INDEX`：将文本 chunk 写入文本向量集合。
   - `IMAGE_EXTRACT`：提取图片资产，并为每张图片创建 `IMAGE_DESCRIBE`。
   - `IMAGE_DESCRIBE`：生成图片描述，并创建 `IMAGE_INDEX`。
   - `IMAGE_INDEX`：将图片描述写入图片向量集合。
6. `ai_feedbacks.indexed_document_id` 回填生成的知识库文档 ID。

这样可以复用现有知识库审核后入库链路，不绕过统一的文档、分块和向量状态表。

## 8. 前后端联调注意事项

- `AiFeedback` 相关出参不再直接暴露数据库实体，前端请按 `AiFeedbackResponse` 解析。
- `feedbackType`、`severity`、`tags`、`expectedSources` 均为可选增强字段；旧请求不传时按 `OTHER`、`MEDIUM`、空数组返回。
- `feedbackStatus` 与 `feedbackStatusLabel` 会同时返回，前端状态展示优先用 `feedbackStatusLabel`。
- `reviewedAt`、`createdAt`、`updatedAt` 为字符串时间，格式固定为 `yyyy-MM-dd HH:mm:ss`。
- `approved = false` 时，`rejectReason` 必填。
- 审核通过后才会写入知识库，并回填 `indexedDocumentId`。
