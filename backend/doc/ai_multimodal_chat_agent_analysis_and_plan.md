# AI 多模态聊天 Agent 现状与后续计划

更新时间：2026-05-21  
适用范围：`backend/` AI 聊天、RAG 检索、多模态知识证据、反馈闭环和后续 Agent 建设。  
当前口径：以 `AGENTS.md`、`mvp_status_and_next_plan.md` 和当前 Java 代码为准。

## 1. 文档结论

当前后端已经不是“裸模型聊天”。`/api/chat` 同步兼容入口和 `/api/ai/chat` SSE 入口都已接入 `RagOrchestratorService`，默认执行混合知识检索、证据 Prompt 拼接和 Qwen 模型生成。

但当前也还不是完整自主 Agent。更准确的定义是：

> 一个受控编排式多模态 RAG 问答后端：后端固定编排检索、rerank、Prompt 和模型调用；模型主要负责基于证据生成答案。

已完成的关键能力：

- 会话持久化与 SSE 事件结构化。
- 文本 chunk 向量检索、维修手册图片描述向量检索、本地/MySQL 关键词召回。
- `HybridRetrievalService` 融合文本证据、图片证据、关键词证据和相关证据。
- DashScope/Qwen rerank，默认 `qwen3-rerank`，兼容 `gte-rerank-v2`。
- RAG 证据注入聊天 Prompt，图片证据随 SSE `session/done` 返回。
- AI 反馈审核通过后回灌知识库。

仍未完成的关键能力：

- 聊天请求不能直接携带现场图片；目前聊天中的图片证据主要来自知识库图片资产。
- PDF/Word/OCR 正文解析未接入，知识库质量仍受限。
- Prompt 仍分散在代码常量和服务内字符串中，缺少模板化管理。
- 检索证据没有完整持久化到 `chat_messages.metadata_json`。
- 没有 Agent 规划器、工具路由、中间步骤状态和人工确认式工具执行。
- 工单 Agent 和真实工单落库闭环未完成。

## 2. 当前主链路

### 2.1 SSE 聊天入口

入口：

- `src/main/java/com/it/g/aifix/controller/AiController.java`
- `POST /api/ai/chat`
- `POST /api/ai/chat/stream`

请求字段：

| 字段 | 状态 | 说明 |
| --- | --- | --- |
| `conversationId` | 已支持 | 为空时自动生成新会话 |
| `prompt` | 已支持 | 用户问题，不能为空 |
| `deviceId` | 已支持 | 限定检索设备范围 |
| `useKnowledge` | 已支持 | `false` 时跳过 RAG 检索 |
| `topK` | 已支持 | 文本证据数量 |
| `imageTopK` | 已支持 | 图片证据数量 |

调用链：

```text
AiController
  -> RagOrchestratorService.streamChat
    -> HybridRetrievalService.retrieve
      -> EmbeddingModelService
      -> VectorStoreService
      -> ImageVectorStoreService
      -> KeywordSearchService
      -> RerankService
    -> buildPrompt
    -> QwenModelService.streamChat
      -> ConversationContextService.startTurn
      -> DashScope Qwen streamCall
      -> ConversationContextService.completeTurn
```

### 2.2 同步兼容入口

入口：

- `src/main/java/com/it/g/aifix/controller/MvpFacadeController.java`
- `POST /api/chat`

当前实现：

- `MvpFacadeService.chat` 从 `question` 或 `prompt` 取用户问题。
- 调用 `RagOrchestratorService.chat`。
- 默认返回答案字符串。
- 如果请求包含 `returnEvidence=true` 或 `includeImages=true`，返回 `answer/images/retrieval`。

结论：`/api/chat` 已不是旧的固定 `mvp-chat` 裸问答，但仍是前端兼容门面，正式 SSE 场景优先使用 `/api/ai/chat`。

## 3. 当前 Prompt 实现

### 3.1 基础 System Prompt

位置：

- `ConversationContextService`

当前常量：

```java
private static final String SYSTEM_PROMPT =
        "你是设备检修知识检索与问答系统的专业助手，回答要简洁、准确、可执行。";
```

该 Prompt 仍是硬编码，未模板化。

### 3.2 RAG 运行时 Prompt

位置：

- `RagOrchestratorService.buildPrompt`

当前逻辑：

- 未命中知识库：明确提示“未命中知识库证据”，要求基于通用维修原则保守回答。
- 命中知识库：注入文本证据、图片证据和用户问题，要求输出结论、依据、操作步骤、风险提示、参考图片。

### 3.3 消息落库方式

`ConversationContextService.startTurn` 的行为：

- 用户消息落库保存原始 `prompt`。
- 模型消息上下文使用 RAG 后的 `modelPrompt`。
- 生成后 assistant 消息落库。

当前缺口：

- `metadata_json` 只记录 `role/modelName/streamed`。
- 尚未持久化本轮命中的 `documentId/chunkId/imageId/retrievalScore/rerankScore`。

## 4. 当前 SSE 协议

事件类型：

| 事件 | 状态 | 主要字段 |
| --- | --- | --- |
| `session` | 已支持 | `conversationId`、assistant `messageId`、`userMessageId`、`images` |
| `message` | 已支持 | `conversationId`、`messageId`、`content` |
| `done` | 已支持 | `conversationId`、`messageId`、`answer`、`images` |
| `error` | 已支持 | `conversationId`、`messageId`、`error` |

关键实现点：

- SSE 异步线程显式传递 `AuthPrincipal`。
- `finally` 中清理 `UserContextHolder`。
- 模型空输出、API Key 缺失、模型异常都会发 `error` 事件并关闭连接。

后续建议：

- 增加 `evidence` 或 `references` 事件，专门返回文本和图片证据。
- 增加 `retrieval_start/retrieval_done/rerank_done` 调试事件，仅在 debug 模式输出。

## 5. 当前 RAG 检索实现

### 5.1 文本向量检索

实现：

- `MilvusVectorStoreService`

能力：

- 使用 `text-embedding-v4` 生成 query 和 chunk embedding。
- 自动创建文本 collection。
- chunk upsert 到 Milvus/Zilliz。
- search 时支持 `device_id` 过滤。
- 删除文档时同步删除向量并重置 chunk 状态。
- 如果向量检索失败，保留本地文本匹配降级。

注意：

- 旧文档中“`search()` 直接返回空”“只标记本地状态”的描述已经过期。

### 5.2 图片描述向量检索

实现：

- `MilvusImageVectorStoreService`
- `ImageVectorIndexService`
- `KnowledgeDocumentImageService`

能力：

- 维修手册图片不做原始视觉向量。
- 图片先通过描述模型生成 `description/searchable_text`。
- 再对描述文本做 embedding。
- 写入独立图片 collection：默认 `aifix_knowledge_images`。
- 检索时用文本 query embedding 召回图片描述。

### 5.3 关键词召回

实现：

- `KeywordSearchService`

能力：

- 从 query 提取技术词、型号、数字、零件号、扭矩值、标记符号和中文词组。
- 查询文本 chunk 和图片描述字段。
- 生成 `RagEvidence` 后并入 `HybridRetrievalService`。
- 关键词召回是补充召回，不替代向量检索。

### 5.4 融合与 rerank

实现：

- `HybridRetrievalService`
- `QwenRerankService`
- `NoopRerankService`

融合流程：

```text
query
  -> 文本向量召回
  -> 图片描述向量召回
  -> 文本关联图片
  -> 图片关联文本
  -> 关键词文本召回
  -> 关键词图片召回
  -> 按向量/关键词权重融合
  -> Qwen rerank
  -> mergedEvidences
```

rerank 约束：

- 必须走 DashScope 专用 `text-rerank` HTTP 接口。
- 默认模型是 `qwen3-rerank`。
- 保留 `gte-rerank-v2` 的 `input/parameters` 请求体兼容。
- `RagEvidence.score` 不被 rerank 覆盖。
- `metadata.rerankScore` 只用于排序展示。
- provider 为 `none` 或调用失败时按召回分降级。

## 6. 文档入库与图片资产链路

当前任务链：

```text
审核通过 knowledge_documents
  -> DOCUMENT_PARSE
  -> TEXT_CHUNK_INDEX
  -> IMAGE_EXTRACT
  -> IMAGE_DESCRIBE
  -> IMAGE_INDEX
```

已完成：

- TXT 正文读取和分块。
- PDF 嵌入图片抽取。
- 图片描述生成、图片类型识别、searchable text 构造。
- 图片描述向量入库。
- 任务表定时扫描、启动后扫描、失败重试和手动 retry。

未完成：

- PDF 正文全文解析。
- Word 正文解析。
- 扫描 PDF / 图片文档 OCR 正文入库。
- 原文抽取结果、清洗结果和分块预览。
- 审核员对解析文本的人工修正能力。

## 7. 当前图像理解能力边界

已存在的图像能力：

- `POST /api/ai/vision/extract`：输入 `imageUrl`，调用 `OcrService` / Qwen 视觉模型提取图片内容。
- `POST /api/knowledge/search`：可上传图片，后端提取图片线索并拼进检索 query。
- 维修手册图片资产：PDF 图片抽取后生成描述并可被 RAG 召回。

聊天主链当前缺口：

- `ChatRequest` 没有 `imageUrl` 或文件字段。
- `/api/ai/chat` 不能直接接收现场图片并识别。
- 当前聊天中的图片证据来自知识库召回，不来自本轮用户上传图片。

下一步建议：

- 扩展聊天 JSON 请求支持 `imageUrl`。
- 另保留 multipart 版本用于现场图片直传。
- 将图片识别结果同时用于检索 query 和最终 Prompt。

## 8. 当前 Agent 能力判断

### 8.1 已具备的 Agent 基础部件

- 会话记忆：`chat_sessions`、`chat_messages`。
- 工具能力：向量检索、关键词检索、rerank、视觉识别、图片描述、AI 反馈入库。
- 编排层：`RagOrchestratorService`。
- 可审计数据：知识文档、分块、图片资产、索引任务、反馈审核记录。

### 8.2 尚未具备的 Agent 能力

- 自动判断是否需要检索、视觉、SOP、工单工具。
- 多工具执行计划。
- 工具调用中间状态。
- 工具失败后的恢复策略。
- 需要人工确认的副作用工具，例如提交工单。
- Agent run / step 表。
- 工单草稿表和正式工单表。

### 8.3 推荐目标形态

短期不建议做开放式自主 Agent，建议做受控 Agent：

```text
后端规则判断
  -> 选择工具
  -> 执行检索/视觉/SOP/工单草稿
  -> 组织结构化证据
  -> 模型生成答案或草稿
  -> 人工确认
  -> 执行有副作用动作
```

这样更适合检修场景，也更容易验收和排错。

## 9. AI 反馈闭环

已完成：

- 用户提交 AI 回答纠错。
- 审核员查看待审核反馈。
- 审核通过或驳回。
- 审核通过后生成 `source_type=AI_FEEDBACK` 的知识文档。
- 新知识文档进入同一套分块、向量和图片索引链路。

当前不足：

- 没有错误类型标签。
- 没有标记“模型幻觉 / 检索未命中 / 图片识别错误 / 安全提醒缺失”。
- 没有自动生成评测集。
- 没有把反馈关联到当轮 RAG 证据。

后续建议：

- 给反馈增加错误类型和问题分类。
- 把 `questionText/originalAnswer/correctedAnswer` 作为离线评测样本。
- 每次改 Prompt、检索策略或 rerank 策略后回放样本。

## 10. 主要风险

| 风险 | 当前状态 | 影响 | 建议 |
| --- | --- | --- | --- |
| PDF/Word/OCR 正文缺失 | 未完成 | 知识库召回质量不足 | 优先补解析和审核预览 |
| 聊天不能直接传图 | 未完成 | 现场图片诊断体验不完整 | 扩展 `imageUrl` / multipart 聊天入口 |
| Prompt 不可配置 | 半成品 | 难迭代、难评估 | 抽成模板和配置 |
| 证据未持久化 | 半成品 | 难追溯回答依据 | 写入 `chat_messages.metadata_json` |
| 工单闭环未落库 | 未完成 | 影响业务闭环验收 | 先补 `work_order` Entity/Mapper/Service |
| 外部服务依赖 | 半成品 | DashScope/Zilliz 不可用会降级 | 保留降级并补联调脚本 |
| 旧文档口径冲突 | 已发现 | 团队误判进度 | 以本文件和 MVP 状态文档为准 |

## 11. 后续优先级

### P0：先校准联调与验收口径

1. 更新正式 API 文档，使用当前真实路由和字段。
2. 明确 `/api/chat` 是同步兼容门面，`/api/ai/chat` 是 SSE 主入口。
3. 在接口文档中补 `deviceId/useKnowledge/topK/imageTopK` 和 SSE JSON 事件示例。
4. 标注旧 `/api/chat/ask`、`/api/workorder/extract`、`/api/workorder/submit` 为未实现草案或待实现接口。

### P1：补齐聊天多模态能力

1. `ChatRequest` 增加 `imageUrl`。
2. 增加 multipart 聊天入口。
3. 本轮图片识别结果进入 RAG query。
4. 本轮图片识别结果和知识证据一起进入 Prompt。
5. SSE `session/done` 返回图片识别摘要和引用证据。

### P1：补齐知识入库质量

1. 接入 PDFBox/Tika PDF 正文抽取。
2. 接入 Apache POI/Tika Word 正文抽取。
3. 接入 OCR 正文入库。
4. 增加解析预览、清洗预览、分块预览。
5. 审核通过后再写向量库。

### P1：补齐可追溯性

1. 持久化检索证据到 `chat_messages.metadata_json`。
2. 记录 `retrievalQuery`、命中文档、命中 chunk、命中图片、rerank 分数。
3. AI 反馈关联原回答的证据快照。

### P2：建设受控 Agent

1. 新增 `agent_runs`、`agent_run_steps`、`work_order_drafts`。
2. 工具清单先限制为 `knowledge_search`、`vision_extract`、`sop_lookup`、`work_order_draft`。
3. 所有有副作用动作必须人工确认。
4. 工单正式提交前必须落到真实 `work_order` 表。

## 12. 可对外说明口径

推荐表述：

> 当前系统已完成受控编排式多模态 RAG 问答：支持文本知识、维修手册图片描述、关键词补充召回和 Qwen rerank，并能通过 SSE 输出模型答案和图片证据。系统还保留 AI 反馈审核回灌知识库的闭环。下一阶段重点补齐 PDF/Word/OCR 全文解析、聊天直传图片、证据持久化和工单 Agent 落库。

不建议表述：

- “已经完成完整 Agent”。
- “已经完成 PDF/Word/OCR 全文 RAG”。
- “用户现场图片已完整接入聊天主链”。
- “工单已真实落库闭环”。
