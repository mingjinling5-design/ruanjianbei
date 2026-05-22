# 项目 MVP 当前状态汇总

更新时间：2026-05-22  
用途：合并当前已完成功能说明，并给 `doc/` 目录文档做使用优先级标记。详细计划以根目录 `mvp_status_and_next_plan.md` 为准。

## 1. 已完成能力汇总

### 后端基础

- 统一响应 `ApiResponse<T>`、全局异常处理、参数校验错误包装。
- JWT 登录认证、角色权限拦截、Token 续期。
- Knife4j / OpenAPI 在线接口文档，全局 `Authorization` JWT 调试请求头。
- Docker Compose 最小启动、前端 nginx 反向代理和联调验证脚本。
- Flyway 迁移、MyBatis-Plus、MySQL 真实数据访问。

### 真实数据库接口

- `/api/devices`：设备列表、详情和新增走真实表。
- `/api/knowledge`、`/api/knowledge/documents`：知识文档上传、列表、审核状态走真实表。
- `/api/audit/list`：真实待审核文档队列。
- `/api/audit/{id}/approve`、`/api/audit/{id}/reject`：真实审核落库。
- `AiFeedback` / `AuditFeedback`：反馈提交、审核、VO 响应和审核后知识入库闭环。

### 当前 API 文档

- `doc/ai_core_api_contract.md`：当前后端 4 大核心域真实可联调 API 文档。
- `doc/multimodal_rag_api.md`：当前图片资产与 `/api/knowledge/search/hybrid` 混合检索专项文档。
- 旧 `/api/chat/ask`、`/api/workorder/extract` 等 API First 草案路径已降级为历史参考，不作为当前联调依据。

### AI 聊天与 RAG

- `/api/chat`：前端同步兼容入口，已接入 `RagOrchestratorService`。
- `/api/ai/chat`、`/api/ai/chat/stream`：SSE 主入口，事件包括 `session/message/done/error`。
- 默认聊天模型：`qwen3.6-flash`。
- 会话持久化：`chat_sessions`、`chat_messages`。
- RAG 编排：文本向量、图片描述向量、关键词召回、相关证据补充、Qwen rerank。
- Milvus/Zilliz：文本 collection 和图片描述 collection 分离。
- rerank：默认 `qwen3-rerank`，兼容 `gte-rerank-v2`。

### 知识库与图片资产

- TXT 正文读取、分块、向量入库。
- PDF 嵌入图片抽取、图片描述生成、图片 searchable text 入库。
- `knowledge_document_images` 图片资产管理接口。
- `/api/knowledge/search/hybrid` 混合检索调试接口。
- 索引任务调度、启动后扫描、定时扫描、失败重试和手动重试。

## 2. 半成品能力

- AI 聊天是受控 RAG 编排，不是完整自主 Agent。
- 聊天请求暂不支持直接上传现场图片或传入 `imageUrl`。
- Prompt 仍分散在 `ConversationContextService` 常量和 `RagOrchestratorService` 字符串中。
- RAG 证据尚未完整持久化到 `chat_messages.metadata_json`。
- PDF 正文、Word 正文、扫描件 OCR 正文入库未完成。
- 工单列表、详情、创建、智能提交仍主要是 `MvpFacadeService` 演示数据；正式 `work_order` Entity / Mapper / Service 未完成。

## 3. 未完成优先级

### P0

- 已完成正式 API 文档重写，按当前真实接口替换旧草案路径。
- 补齐 `work_order` 表的 Entity、Mapper、Service 和迁移。
- 做一次 Docker + 前端代理 + JWT + DashScope + Zilliz 的端到端联调记录。

### P1

- PDF/Word/OCR 正文解析、清洗、预览、分块预览。
- 聊天直传图片或 `imageUrl`，把图片识别结果纳入检索和 Prompt。
- 持久化 RAG 证据和 rerank 分数。
- Prompt 模板化。

### P2

- 受控 Agent、工单草稿、Agent run/step、人工确认式工具执行。
- AI 反馈分类、离线评测集、质量回归脚本。
- Redis Token 黑名单、限流、SSE 状态恢复、任务告警。

## 4. 文档使用优先级

### 当前权威文档

| 文档 | 用途 |
| --- | --- |
| `../mvp_status_and_next_plan.md` | 当前 MVP 状态与下一步计划的权威文档 |
| `project_mvp_current_summary.md` | 已完成功能和文档目录索引 |
| `ai_core_api_contract.md` | 当前后端 4 大核心域真实可联调 API 文档 |
| `ai_multimodal_chat_agent_analysis_and_plan.md` | AI 多模态聊天、RAG 和 Agent 后续路线 |
| `multimodal_rag_api.md` | 当前多模态 RAG 图片资产和混合检索调试接口 |
| `sop_feedback_loop.md` | SOP 与 AI 反馈闭环接口 |

### 可参考但需按当前状态修正

| 文档 | 当前问题 |
| --- | --- |
| `basic_backend_foundation.md` | 基础能力说明有价值，但“内存会话”等描述已过期 |
| `pdf_word_ocr_vector_ingestion_plan.md` | PDF/Word/OCR 缺口分析有价值，但“真实向量库未完成”已过期 |

### 历史设计参考

| 文档 | 当前问题 |
| --- | --- |
| `api-docs.md` | API First 草案，含 `/api/chat/ask` 和未实现工单接口，不可直接用于联调 |
| `ai_chat_agent_workorder_design.md` | 智能开单 Agent 设计有价值，但当前状态描述已落后 |
| `deployment_strategy.md` | 早期部署策略，后续需结合 Docker Compose 和目标环境重写 |
| `mvp_frontend_integration.md` | 早期联调说明，前端实际入口和静态文件副本规则需补充 |

## 5. 当前验收口径

可以展示：

- 登录鉴权、Knife4j、JWT 调试。
- 设备、知识文档、审核、反馈真实数据库闭环。
- SSE 流式 AI 问答。
- 文本知识 + 维修手册图片描述 + 关键词 + rerank 的 RAG 检索增强。
- AI 反馈审核后进入知识库。

需要说明仍在建设：

- PDF/Word/OCR 全文解析。
- 聊天直传现场图片。
- 完整自主 Agent。
- 正式工单落库闭环。
