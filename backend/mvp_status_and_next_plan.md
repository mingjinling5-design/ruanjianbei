# MVP 状态与下一步计划

更新时间：2026-05-22  
权威依据：`AGENTS.md`、当前 `src/main/java` 实现、`doc/` 目录现有文档梳理结果。  
适用范围：后端 MVP、前后端联调、答辩和验收口径。

## 1. 当前结论

项目已经从“API 文档定义阶段”推进到“可联调的后端 MVP 闭环阶段”。

当前可对外说明的核心能力是：

- 已具备 JWT 鉴权、Knife4j、统一响应、全局异常、Docker Compose 最小启动和前端反向代理基础。
- `/api/devices`、`/api/knowledge`、`/api/audit/list`、审核通过/驳回等联调接口已从 Mock 切到 MyBatis-Plus 真实数据库。
- `/api/chat` 同步兼容入口和 `/api/ai/chat`、`/api/ai/chat/stream` SSE 主入口已接入真实 Qwen 模型主路径，并通过 `RagOrchestratorService` 默认执行知识检索增强。
- 当前正式联调 API 文档已更新为 `doc/ai_core_api_contract.md` 和 `doc/multimodal_rag_api.md`，旧 `/api/chat/ask`、`/api/workorder/extract` 等 API First 草案路径仅作历史参考。
- 维修手册 RAG 已完成文本 chunk、维修手册图片描述、MySQL 关键词召回、Milvus/Zilliz 文本向量召回、图片描述向量召回和 Qwen Rerank 重排的基础闭环。
- AI 反馈提交与审核已统一响应 VO 和错误格式，审核通过后可回灌知识库并进入索引链路。

当前不能夸大的能力是：

- 还不是完整自主 Agent；当前是“受控编排式 RAG 问答”，不是模型自主规划和多工具自动执行。
- PDF/Word/OCR 全文解析仍未完成；TXT 可读全文，PDF 当前主要支持嵌入图片抽取/描述/索引，PDF 正文、Word 正文、扫描件 OCR 正文仍是缺口。
- 工单业务仍是前端演示/门面接口为主，缺少正式 `work_order` 表对应的 Entity、Mapper 和最终落库闭环。

## 2. 已完成能力

### 2.1 工程与联调基础

- Spring Boot 3.3.13、Java 17、MyBatis-Plus、MySQL 8.x 基础工程可运行。
- 已接入统一响应 `ApiResponse<T>`、全局异常处理、参数校验错误包装。
- 已接入 JWT 登录认证、角色权限拦截和 Token 续期。
- 已接入 Knife4j / OpenAPI，并配置全局 `Authorization` JWT 调试请求头。
- 已补齐 Docker Compose 最小启动、前端 nginx 反向代理和联调验证脚本。
- 默认模型配置已移除明文 API Key，统一通过 `DASHSCOPE_API_KEY` 等环境变量读取。

### 2.2 真实数据库接口

- `/api/devices` 列表、详情和创建设备接口已走真实 `devices` 表。
- `/api/knowledge` 前端兼容列表已走真实知识文档查询。
- `/api/knowledge/documents` 上传、列表、审核通过、审核驳回已走真实 `knowledge_documents`、`audit_records` 和索引任务表。
- `/api/audit/list` 已切换为真实待审核知识文档队列。
- `/api/audit/{id}/approve`、`/api/audit/{id}/reject` 已从 Mock 切到真实审核落库逻辑。

### 2.3 AI 聊天与 SSE

- 默认聊天模型为 `qwen3.6-flash`。
- `qwen3.6` / `qwen3.5` 系列纯文本聊天按项目约束走 DashScope 多模态接口，避免官方 SDK `url error`。
- `/api/ai/chat` 和 `/api/ai/chat/stream` 返回 SSE，事件包括 `session`、`message`、`done`、`error`。
- SSE 异步线程已显式传递并清理 `AuthPrincipal`，避免通过 JWT 后流式线程丢失登录态。
- 会话已持久化到 `chat_sessions`、`chat_messages`，不再依赖共享 `mvp-chat`。
- `/api/chat` 兼容前端同步调用，并通过 `MvpFacadeService` 进入 `RagOrchestratorService`。

### 2.4 RAG 检索与知识索引

- 已落地核心表：`knowledge_documents`、`knowledge_document_chunks`、`knowledge_document_images`、`vector_index_tasks`。
- 审核通过后创建索引任务，任务类型包括文档解析、文本 chunk 入向量库、PDF 图片抽取、图片描述、图片描述入向量库。
- `DocumentIndexTaskService` 已支持启动后调度、定时扫描、失败重试和手动重试接口。
- TXT 文档可读取真实正文并按滑窗切块。
- PDF 可抽取嵌入图片，生成 `KnowledgeDocumentImage`，调用图片描述模型生成 `description/searchable_text`，再写入独立图片向量集合。
- 文本 chunk 与图片描述分 collection：默认 `aifix_knowledge_chunks` 和 `aifix_knowledge_images`。
- Milvus/Zilliz Java SDK 已接入，支持自动建 collection、upsert、search、按文档删除旧向量。
- `MILVUS_DATABASE=default` 时按项目约束省略 database 参数，避免 Zilliz Serverless `Database default not exist`。
- `HybridRetrievalService` 已融合文本向量、图片描述向量、文本关联图片、图片关联文本和本地/MySQL 关键词召回。
- `KeywordSearchService` 已增强型号、零件号、扭矩值、标记符号等精确词召回，并以 `RagEvidence` 并入混合检索结果。
- 已接入 DashScope/Qwen `text-rerank` 专用接口，默认 `qwen3-rerank`，保留 `gte-rerank-v2` 请求体和响应解析兼容。
- `RagEvidence.score` 和 `metadata.retrievalScore` 保留召回融合分，`metadata.rerankScore` 只用于重排序展示。

### 2.5 反馈与 SOP

- `POST /api/ai/feedback` 已接入 AI 回答纠错提交。
- `GET /api/audit/feedbacks`、`POST /api/audit/feedback/{id}` 已接入反馈审核。
- `AiFeedback` / `AuditFeedback` 已统一响应 VO、错误码、异常返回格式，不再直接暴露数据库实体。
- AI 反馈审核通过后会生成已审核知识文档，复用文档分块和索引链路。
- SOP 模板查询和 SOP 执行记录提交接口已有基础实现。

## 3. 半成品与边界

### 3.1 AI 多模态聊天 Agent

当前 `/api/ai/chat` 已是 RAG 增强聊天，但还不是完整 Agent：

- 已完成：会话持久化、SSE、RAG 编排、文本/图片证据注入、图片证据随 SSE 返回。
- 未完成：模型自主规划、工具路由、中间步骤状态、直接在聊天请求中上传现场图片、检索证据持久化到消息元数据、长期记忆。

### 3.2 文档解析与 OCR

当前知识入库质量仍受解析能力限制：

- TXT：可用，能真实读取全文。
- PDF：可抽取嵌入图片并做图片描述检索；PDF 正文全文解析未接入。
- Word：`.doc/.docx` 正文解析未接入。
- 图片/扫描 PDF：聊天/检索场景可调用视觉模型，但知识入库阶段的页级 OCR 正文链路未完成。
- 清洗、预览、人工修正文档正文、分块预览等审核辅助能力未完成。

### 3.3 工单闭环

工单相关接口当前仍偏演示门面：

- `MvpFacadeService` 中工单列表、详情、创建、智能提交仍大量返回内存构造数据。
- 尚未生成 `work_order` 表对应的 Entity 和 Mapper。
- 尚未形成“一次性最终提单”模式下的正式工单持久化闭环。
- 智能开单 Agent 方案文档已有，但尚未进入真实实现阶段。

### 3.4 生产化与安全

- Redis 已作为依赖存在，但 Token 黑名单、单点登出、限流、分布式 SSE 状态尚未接入。
- 向量任务已有定时和重试，但缺少更完整的任务观测、死信处理和告警。
- 真实 Zilliz、DashScope、Docker 前后端联调仍依赖环境变量和外部服务可用性。
- 前端实际入口是 `frontend/index.html` iframe 静态页及 `frontend/public/` 副本，联调时必须同步检查根静态页、`api-interface.js` 和 public 副本。

## 4. 未完成事项

### P0：验收前必须校准

1. 已完成正式 API 文档更新：以当前真实路由为准，明确 `/api/chat` 同步兼容入口、`/api/ai/chat` 与 `/api/ai/chat/stream` SSE 主入口、`/api/knowledge/search/hybrid` 混合检索和反馈/审核最小样例；旧 `/api/chat/ask`、未实现的 `/api/workorder/extract` 等 API First 草案已降级为历史参考。
2. 完成 `work_order` 表的 Entity、Mapper、Service 和必要迁移脚本，避免工单仍停留在门面 Mock。
3. 已在正式 API 文档中为 `/api/chat`、`/api/ai/chat`、`/api/knowledge/search/hybrid` 补齐最小联调样例，明确同步、SSE、证据返回和降级行为。

### P1：增强 MVP 可信度

1. 接入 PDF 正文解析、Word 正文解析和 OCR 入库链路。
2. 增加解析文本预览、分块预览、重解析、重建索引接口。
3. 将聊天请求扩展为可直接携带 `imageUrl` 或 multipart 图片，并把现场图片识别结果纳入检索 query 和最终 Prompt。
4. 将 RAG 命中的 `documentId/chunkId/imageId/retrievalScore/rerankScore` 持久化到 `chat_messages.metadata_json`。
5. 将 Prompt 从硬编码和服务内字符串中抽离为可维护模板。

### P2：答辩后持续建设

1. 建设受控 Agent：工具规划、工具执行状态、失败重试、人工确认。
2. 完成反馈分类、离线评测样本集和质量回归脚本。
3. 引入 Redis Token 管理、限流、SSE 状态恢复和任务告警。
4. 按部署目标完善生产环境启动脚本、密钥管理和数据库迁移说明。

## 5. 文档目录整理结论

当前 `doc/` 目录保留为“资料库”，不建议直接删除旧文档；但后续开发应以以下文档优先：

- 权威状态文档：`mvp_status_and_next_plan.md`
- 当前文档索引与完成项汇总：`doc/project_mvp_current_summary.md`
- 当前后端 4 大核心域 API：`doc/ai_core_api_contract.md`
- AI 多模态聊天与 Agent 规划：`doc/ai_multimodal_chat_agent_analysis_and_plan.md`
- 多模态 RAG 调试接口：`doc/multimodal_rag_api.md`
- AI 反馈闭环接口：`doc/sop_feedback_loop.md`

需要降级为历史参考或后续重写的文档：

- `doc/api-docs.md`：仍包含 API First 草案路径和未实现的工单接口，不能作为当前联调依据。
- `doc/ai_chat_agent_workorder_design.md`：智能开单 Agent 设计仍有价值，但当前状态描述已落后。
- `doc/pdf_word_ocr_vector_ingestion_plan.md`：PDF/Word/OCR 缺口分析仍有价值，但“真实向量库未完成”的描述已过期。
- `doc/basic_backend_foundation.md`：基础能力说明可参考，但会话和索引状态需以后续权威文档为准。

## 6. 下一步执行顺序

1. 下一步落地 `work_order` Entity / Mapper / 迁移脚本 / 最小 Service，补齐工单真实持久化。
2. 对 RAG 和聊天做一次端到端联调：Docker 后端、前端反向代理、JWT、DashScope、Zilliz、SSE、rerank 降级全部跑通。
3. 接入 PDF/Word/OCR 正文解析和审核预览，提升知识库质量。
4. 最后再做受控 Agent、反馈评测闭环和生产化治理。
