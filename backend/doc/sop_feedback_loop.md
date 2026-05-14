# SOP与AI反馈闭环技术说明

## 1. 数据库更新

本次新增三张业务表：

- `sop_templates`：保存设备型号和检修等级对应的固定SOP模板，模板步骤以 MySQL `JSON` 字段保存。
- `sop_records`：保存维修人员提交的SOP执行记录，记录执行人、设备、检修等级和逐步执行结果。
- `ai_feedbacks`：保存用户对AI回答的人工修正，状态为 `0` 待审核、`1` 审核通过、`2` 已驳回。

AI反馈审核通过后，会通过 `indexed_document_id` 关联自动生成的 `knowledge_documents` 记录，便于追溯“哪条人工修正进入了知识库”。

## 2. API

### 2.1 SOP模板查询

`GET /api/sop/template?deviceModel={deviceModel}&inspectionLevel={inspectionLevel}`

从 `sop_templates` 中读取启用状态的模板，按最新ID返回一条匹配模板。

### 2.2 SOP执行记录提交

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
      {"stepNo": 1, "completed": true, "remark": "已断电并挂牌"}
    ]
  },
  "abnormalDesc": null
}
```

### 2.3 AI反馈提交

`POST /api/ai/feedback`

请求体示例：

```json
{
  "conversationId": "conv-001",
  "messageId": "msg-001",
  "deviceId": 1,
  "questionText": "变频器过流报警如何处理？",
  "originalAnswer": "原AI回答",
  "correctedAnswer": "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。"
}
```

### 2.4 反馈审核

`GET /api/audit/feedbacks`

返回待审核反馈列表。

`POST /api/audit/feedback/{id}`

请求体示例：

```json
{
  "approved": true,
  "rejectReason": null,
  "reviewRemark": "修正内容可入库"
}
```

驳回时：

```json
{
  "approved": false,
  "rejectReason": "修正内容缺少检修依据",
  "reviewRemark": "请补充标准来源"
}
```

## 3. 审核通过后的知识入库流转

1. `AiFeedbackService.audit` 校验反馈必须处于待审核状态。
2. 审核通过后调用 `KnowledgeDocumentService.createApprovedTextDocument`。
3. 该方法将“问题 + 修正答案”写成TXT文本，生成一条 `knowledge_documents` 记录：
   - `source_type = AI_FEEDBACK`
   - `review_status = APPROVED`
   - `vector_status = NOT_INDEXED`
4. 同步创建 `vector_index_tasks`。
5. 调用 `DocumentIndexingService.processDocument(documentId)`。
6. 现有索引服务完成文本解析、分块写入 `knowledge_document_chunks`，并通过 `VectorStoreService` 标记向量状态。
7. `ai_feedbacks.indexed_document_id` 回填生成的知识库文档ID。

这样可以复用现有知识库审核后入库链路，不绕过统一的文档、分块和向量状态表。
