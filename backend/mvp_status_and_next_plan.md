# MVP 状态与下一步计划

更新时间：2026-05-24（全面审查版）
权威依据：`AGENTS.md`、`soul.md`、当前 `src/main/java` 实现、`doc/` 目录文档、Flyway V1-V13 迁移脚本、`db/schema.sql`、`frontend/src` 及 `frontend/public`。
适用范围：后端 MVP、前后端联调、答辩和验收口径。

## 1. 当前结论

项目后端核心链路（RAG 检索、AI 聊天、工单、Agent 编排、质量评测）已基本完整，但 `MvpFacadeController` 仍有大量硬编码桩代码未替换，前端 Vue SPA 默认 Mock 模式且与后端 API 路径存在多处不一致，需要在答辩前集中修复。

**后端已完整的模块**：Auth、Device、Knowledge 文档 CRUD、RAG 混合检索、AI 聊天 SSE、Agent 编排、工单 CRUD、反馈提交与审核、质量评测、Redis 缓存/限流/Token 管理、Flyway 迁移。

**后端仍有桩代码的模块**：`MvpFacadeController` 中 9 个端点返回硬编码数据（Dashboard、设备型号列表、多模态搜索、维修步骤、生成指南、反馈列表、用户列表、知识上传、案例上传）。

**前端主要问题**：Vue SPA 默认 Mock 模式、Experience API 路径与后端不匹配、设备/工单/知识引用使用硬编码数据、管理员按钮无响应。

## 2. 已完成能力

### 2.1 工程与安全基础

- Spring Boot 3.3.13、Java 17、MyBatis-Plus、MySQL 8.x 基础工程可运行。
- 统一响应 `ApiResponse<T>`、全局异常处理、参数校验错误包装。
- JWT 登录认证、角色权限拦截、Token 续期；Redis Token 会话管理和登出黑名单。
- Lua 滑动窗口限流：auth(5/60s)、chat(20/60s)、upload(10/60s)、search(60/60s)、admin(30/60s)、default(120/60s)。
- 生产启动强校验：`SPRING_PROFILES_ACTIVE=prod` 时拒绝弱 JWT、空密钥、demo data 和默认数据库密码。
- Knife4j / OpenAPI 在线接口文档，全局 `Authorization` JWT 调试请求头。
- Docker Compose 最小启动，前端 nginx 反向代理。
- 所有敏感配置已移至环境变量（`DASHSCOPE_API_KEY`、`JWT_SECRET` 等），配置文件无明文密钥。

### 2.2 真实数据库接口（16 个 Controller）

- `AuthController`：注册、登录、Token 刷新、登出。
- `DeviceController`：设备 CRUD，走真实 `devices` 表。
- `KnowledgeController` / `KnowledgeDocumentController`：文档上传、列表、审核通过/驳回，走真实 `knowledge_documents`、`audit_records` 表。
- `KnowledgeSearchController`：`/api/knowledge/search/hybrid` 混合检索。
- `KnowledgeViewerController`：文档查看。
- `MvpFacadeController`：工单 CRUD、智能提单、审核队列（**部分真实**，详见第 3 节）。
- `AiController`：AI 聊天同步/SSE。
- `AiFeedbackController`：AI 回答纠错提交。
- `AuditFeedbackController`：反馈审核。
- `SopController`：SOP 模板查询和执行记录。
- `UploadController`：文件上传。
- `AgentController`：Agent 工单草稿、运行状态、SSE 重连、工具确认/驳回。
- `MultimodalRagController`：多模态 RAG 调试接口。
- `DocumentIndexTaskController`：索引任务状态、告警查询。
- `SseEventController`：Redis SSE 事件恢复。
- `HealthController`：健康检查（含 Redis PING）。

### 2.3 AI 聊天与 SSE

- 默认聊天模型 `qwen3.6-flash`，通过 DashScope 多模态接口调用。
- `/api/ai/chat` 和 `/api/ai/chat/stream` 返回 SSE，事件包括 `session`、`message`、`done`、`error`。
- SSE 异步线程显式传递并清理 `AuthPrincipal`。
- 会话持久化到 `chat_sessions`、`chat_messages`。

### 2.4 RAG 全链路闭环

- **文档解析**：TXT 原文读取、PDF（PDFBox 原文提取 + 扫描页 OCR 降级）、Word（.doc HWPF + .docx XWPF），均返回带偏移量的 `ParsedDocumentSegment`。
- **OCR 三级降级**：百度 OCR（主）→ OCR.space（备）→ Qwen 视觉模型，`FallbackOcrService` 统一编排。
- **图片抽取**：PDF 嵌入图片抽取，生成 `KnowledgeDocumentImage`，调用视觉模型生成 `description/searchable_text`。
- **分 collection 存储**：文本 chunk `aifix_knowledge_chunks`、图片描述 `aifix_knowledge_images`，embedding 使用 `text-embedding-v4`（1024 维）。
- **混合检索**：`HybridRetrievalService` 融合文本向量、图片描述向量、文本关联图片、图片关联文本和 MySQL 关键词召回。
- **关键词增强**：`KeywordSearchService` 增强型号、零件号、扭矩值、标记符号等精确词召回。
- **Rerank 重排序**：DashScope `text-rerank` 专用接口，默认 `qwen3-rerank`，支持 `gte-rerank-v2` 兼容，失败时按召回分降级。
- **索引任务**：审核通过后自动创建索引任务链（文档解析 → 文本 chunk 入向量 → 图片抽取 → 图片描述 → 图片向量），支持定时扫描、失败重试、手动重试和 task_alerts 告警。

### 2.5 工单系统

- `work_order` 表已通过 Flyway V6 创建，30+ 字段覆盖设备信息、故障描述、AI 元数据 JSON、状态、优先级、软删除。
- `WorkOrderService` 支持创建、列表（状态/关键词过滤）、详情、智能提交，含工单号自动生成。
- Agent 工具 `WorkOrderSubmitAgentTool` 直连工单提交，支持人工确认门控。

### 2.6 受控 Agent 编排

- **工具接口**：`AgentTool` 接口 + `AgentToolRegistry` 注册表。
- **4 个具体工具**：`KnowledgeSearchAgentTool`、`DeviceLookupAgentTool`、`SopLookupAgentTool`、`WorkOrderSubmitAgentTool`。
- **执行计划**：固定 5 步（知识检索 → 设备查询 → SOP 查询 → 工单提交 → 结果汇总）。
- **确认门控**：`AgentToolConfirmationService` 管理待确认工具调用，支持确认/驳回流程和审计。
- **持久化**：`agent_runs`、`agent_run_steps`、`agent_tool_confirmations` 表（Flyway V9/V10）。
- **SSE 输出**：事件名 `run`、`step_started`、`step_finished`、`confirmation_required`、`done`、`error`。
- **重连恢复**：streamExistingRun()` 支持基于 runId 的 SSE 重连。

### 2.7 反馈与 SOP

- AI 反馈已支持 `feedbackType`、`severity`、`tags`、`expectedSources` 分类字段（Flyway V11）。
- 审核通过后生成已审核知识文档，复用文档分块和索引链路。
- SOP 模板查询和 SOP 执行记录提交接口。
- 反馈审核已统一响应 VO 和错误格式。

### 2.8 质量回归评测

- `eval_runs` 和 `eval_run_items` 表结构（Flyway V12）。
- `QualityRegressionMetricService` 4 项指标：`answer_non_empty`、`expected_keyword_hit`、`source_hit`、`no_forbidden_text`。
- `scripts/run-quality-regression.ps1` 端到端回归脚本（689 行），支持基线对比、`-FailOnRegression` 和 `--MinPassRate`。
- `scripts/eval_cases.sample.json` 样例评测用例。

### 2.9 任务告警

- `task_alerts` 表（Flyway V13），索引任务失败达 `max_retry` 时自动落库。
- 同一任务同一 `alert_type` 去重，错误信息脱敏截断。

### 2.10 测试覆盖

- 28 个测试文件，27 个为有断言的真实测试（96%），1 个骨架测试（`AifixApplicationTests`）。
- 核心服务测试覆盖：WorkOrderService(4)、AgentOrchestratorService(5)、HybridRetrievalService(5)、DocumentIndexingService(5)、AuthService(5)、QualityRegressionMetricService(3)。

## 3. 全面审查发现的问题清单

### 3.1 后端桩代码（MvpFacadeController）

以下端点仍返回硬编码/Mock 数据，未接入真实数据库或服务：

| ID | 端点 | 当前行为 | 预期行为 | 优先级 |
|----|------|----------|----------|--------|
| B-1 | `GET /api/dashboard` | 返回硬编码 Map（"待处理工单: 18"、"知识文档: 126" 等虚构数字和图表） | 从 WorkOrder、KnowledgeDocument 等表聚合真实统计数据 | **P0** |
| B-2 | `GET /api/equipment/models` | 返回固定 3 条设备型号（DX-2025、RB-410、VF-800） | 查询 `devices` 表返回真实设备型号列表 | **P0** |
| B-3 | `POST /api/search/multimodal` | 返回 2 条固定搜索结果，忽略 deviceModel/topK/image 参数 | 委托给 `KnowledgeSearchService` 执行真实多模态检索 | **P0** |
| B-4 | `GET /api/workflow/repair-steps` | 返回 4 条固定维修步骤 | 从 SOP 模板表或动态生成维修步骤 | **P1** |
| B-5 | `POST /api/workflow/generate-guide` | 返回 4 条固定指南步骤，仅插入用户输入的 `basis` 字段 | 调用 LLM 或 SOP 知识库动态生成维修指南 | **P1** |
| B-6 | `POST /api/knowledge` | 返回固定 `{"id":"K-NEW",...}`，不接受文件、不写数据库 | 接受文件上传并进入审核流程（复用 `KnowledgeDocumentController`） | **P0** |
| B-7 | `POST /api/cases` | 返回固定 `{"id":"A-NEW",...}`，不接受数据、不写数据库 | 接受案例数据并持久化到数据库 | **P0** |
| B-8 | `GET /api/feedback` | 返回固定 2 条反馈（F-001、F-002） | 查询 `ai_feedbacks` 表返回真实反馈列表 | **P1** |
| B-9 | `POST /api/feedback/{id}` | 直接返回 `{"id":id,"status":"已提交"}`，无请求体、无持久化 | 接受处理结果并更新反馈状态 | **P0** |
| B-10 | `GET /api/users` | 返回固定 3 个用户（张工、李工、管理员） | 查询 `users` 表返回真实用户列表（需权限控制） | **P1** |
| B-11 | `POST /api/work-orders/summary` | 返回模板文本或从请求体回传，不调用 AI | 调用 RAG/LLM 基于上下文生成真实维修总结 | **P1** |
| B-12 | `GET /api/work-orders/my` | 调用与 `/api/work-orders` 相同的方法，无用户过滤 | 根据当前登录用户过滤工单 | **P1** |

### 3.2 后端代码质量问题

| ID | 模块 | 问题 | 文件/位置 | 优先级 |
|----|------|------|-----------|--------|
| C-1 | HybridRetrievalService | 7 个 `safe*()` 方法 catch Exception 后返回空列表，**无任何日志输出**。Milvus 不可达或 DashScope 认证失败时零错误日志，用户只看到空结果。 | `HybridRetrievalService.java:194-248` | **P0** |
| C-2 | RagOrchestratorService | `retrieve()` catch Exception 返回空响应，无日志 | `RagOrchestratorService.java:63` | **P0** |
| C-3 | KnowledgeSearchService | `extractImageInsight()` catch Exception 返回 null，无日志 | `KnowledgeSearchService.java:119` | **P1** |
| C-4 | AgentController | `SseAgentRunEventSink.emit()` catch Exception 后直接 complete emitter，无日志、无错误事件发送给客户端 | `AgentController.java:118` | **P1** |
| C-5 | DemoDataInitializer | `matchIfMissing = true` 导致未配置时也注入演示数据；密码硬编码 `123456` | `DemoDataInitializer.java:22,82` | **P1** |
| C-6 | AgentOrchestratorService | `fixedPlan()` 始终返回相同的 5 步计划，不根据用户输入动态选择工具 | `AgentOrchestratorService.java:269` | **P1** |
| C-7 | 项目范围 | 工具方法大量重复：`firstNonBlank`、`nullToEmpty`、`blankToNull`、`putIfNotNull`、`asLong` 在 7+ 个 Service 中各有一份 | 多文件 | **P2** |
| C-8 | HealthController | `health()` 硬编码 application 状态为 "UP"，仅检查 Redis，不检查 MySQL/磁盘 | `HealthController.java:30` | **P2** |

### 3.3 数据库迁移缺口

| ID | 表名 | 问题 | 优先级 |
|----|------|------|--------|
| D-1 | `audit_records` | 存在于 `schema.sql` 但不在 Flyway 迁移中管理。新库通过 schema.sql 初始化可创建，旧库 Flyway 升级不会自动建此表 | **P1** |
| D-2 | `sop_records` | 同 D-1，存在于 `schema.sql` 但不在 Flyway 迁移中 | **P1** |
| D-3 | `sop_templates` | 同 D-1 | **P1** |
| D-4 | 多个表 | `V1` 和 `V5` 都有 `CREATE TABLE IF NOT EXISTS users`，重复定义 | **P2** |

### 3.4 前端问题

| ID | 问题 | 文件 | 优先级 |
|----|------|------|--------|
| F-1 | **Vue SPA 默认 Mock 模式**。`VITE_USE_MOCK` 默认不为 `'false'`，所有 API 走 mock 层，不连后端 | `src/api/modules.ts:29` | **P0** |
| F-2 | **两套前端系统完全脱节**。`index.html` iframe 加载 `public/*.html` 静态页，Vue SPA 有独立路由，二者互不可达 | `index.html`、`public/*.html`、`src/` | **P0** |
| F-3 | **Experience API 路径不存在**。前端调 `/api/experiences`、`/api/experiences/{id}/approve`，后端无此端点（后端是 `/api/audit/`） | `src/api/modules.ts:267-276` | **P0** |
| F-4 | **重置密码端点不存在**。前端调 `POST /api/auth/reset-password`，后端 AuthController 无此方法 | `src/api/modules.ts:222` | **P1** |
| F-5 | **`api-interface.js` 有 4 个错误端点路径**。`/api/attachments`、`/api/ai-feedback`（应为 `/api/ai/feedback`）、`/api/experiences` 不存在 | `public/api-interface.js:59-73` | **P0** |
| F-6 | **设备选择器硬编码 6 台设备**。后端有 `GET /api/devices` 但从未调用 | `src/views/UserSiteView.vue:503-510` | **P1** |
| F-7 | **当前工单和知识引用硬编码**。聊天界面的工单面板和知识引用面板使用固定数据 | `src/views/UserSiteView.vue:512-539` | **P1** |
| F-8 | **`buildMockAssistantReply` 本地生成 AI 回复**。SSE 响应为空时回退为本地 Mock 文本 | `src/views/UserSiteView.vue:755-770` | **P1** |
| F-9 | **管理员按钮无处理函数**。"新增用户"、"编辑"、"停用"、"新增设备"、"维护"、"查看"、"分派"等按钮均无 click handler | `src/views/AdminSiteView.vue` | **P2** |
| F-10 | **知识库操作按钮无处理函数**。"查看"、"编辑"、"删除"按钮无 click handler | `src/views/KnowledgeView.vue:25-28` | **P2** |
| F-11 | **Dashboard 知识库统计硬编码**。检修手册 42、历史案例 368、标准流程 18 写死在 HTML 中 | `src/views/UserSiteView.vue:245-248` | **P2** |
| F-12 | **无 `.env` 文件配置 `VITE_USE_MOCK`**。开发者必须手动创建 `.env.local` | `frontend/` | **P1** |
| F-13 | **ChatResult 类型包含 Mock 专用字段**。`judgement`、`possibleCauses`、`riskLevel` 等字段后端 SSE 不返回 | `src/types/index.ts:89-99` | **P2** |
| F-14 | **`/api/chat` 端点是死代码**。MvpFacadeController 的 `/api/chat` 与 AiController 的 `/api/ai/chat` 并存，前端只用后者 | `MvpFacadeController.java:98` | **P2** |

### 3.5 测试覆盖缺口

| 模块 | 现状 | 优先级 |
|------|------|--------|
| `AifixApplicationTests` | 空骨架，`contextLoads()` 无断言 | **P2** |
| `KnowledgeSearchService` | 无独立测试，仅通过 HybridRetrievalService 间接覆盖 | **P1** |
| `SopService` | 无独立测试，仅 AgentToolTest 中有 Stub | **P1** |
| `DeviceService` | 无独立测试，仅 AgentToolTest 中有 Stub | **P1** |
| MvpFacadeService（桩端点） | 无测试 | **P1** |
| 前端 | 零测试文件 | **P2** |

## 4. 优先级执行计划

### P0：答辩验收前必须修复（阻塞演示）

| 编号 | 任务 | 涉及文件 | 预估 |
|------|------|----------|------|
| P0-1 | **修复 MvpFacadeController 6 个桩端点**：dashboard→聚合真实统计；equipmentModels→查 devices 表；multimodalSearch→委托 KnowledgeSearchService；uploadKnowledge→复用 KnowledgeDocumentController；uploadCase→新建 CaseService 持久化；submitFeedback→委托 AiFeedbackService | `MvpFacadeService.java`、`MvpFacadeController.java` | 1 天 |
| P0-2 | **HybridRetrievalService/RagOrchestratorService 补日志**：7 个 safe*() 方法和 retrieve() 的 catch 块添加 `log.warn`，确保 Milvus/DashScope 故障时有可观测日志 | `HybridRetrievalService.java`、`RagOrchestratorService.java`、`KnowledgeSearchService.java` | 半天 |
| P0-3 | **前端关闭默认 Mock**：设置 `VITE_USE_MOCK=false` 为默认值，或在 `.env` 中显式配置 | `src/api/modules.ts`、新建 `frontend/.env` | 10 分钟 |
| P0-4 | **修复前端 API 路径不一致**：统一 `/api/experiences` → `/api/audit` 或后端新增端点；修复 `api-interface.js` 中 4 个错误路径 | `src/api/modules.ts`、`public/api-interface.js` | 半天 |
| P0-5 | **补充 Flyway 迁移**：为 `audit_records`、`sop_records`、`sop_templates` 创建 V14 迁移（IF NOT EXISTS，兼容 schema.sql 直接初始化的库） | 新建 `V14__ensure_audit_sop_tables.sql` | 半天 |
| P0-6 | **修复 DemoDataInitializer 安全风险**：`matchIfMissing` 改为 `false`，生产环境不注入演示数据 | `DemoDataInitializer.java:22` | 10 分钟 |
| P0-7 | **端到端联调验收**：Docker Compose 全链路跑通——登录→文档上传→索引→检索→AI 聊天→工单→Agent→反馈 | 全链路 | 1 天 |
| P0-8 | **补充 eval case**：为质量回归脚本补充 20-30 条覆盖核心场景的评测用例 | `scripts/eval_cases.sample.json` | 半天 |

### P1：提升答辩展示效果

| 编号 | 任务 | 涉及文件 | 预估 |
|------|------|----------|------|
| P1-1 | **修复 MvpFacadeController 6 个 P1 桩端点**：repairSteps→查 SOP 表；generateGuide→调 LLM；feedbackList→查 ai_feedbacks 表；users→查 users 表；workOrderSummary→调 AI 生成；myWorkOrders→添加用户过滤 | `MvpFacadeService.java` | 1 天 |
| P1-2 | **前端对接真实数据**：设备选择器调 `/api/devices`；工单面板调 `/api/work-orders`；知识引用调 `/api/knowledge/search/hybrid`；移除 `buildMockAssistantReply` | `src/views/UserSiteView.vue` | 1 天 |
| P1-3 | **补齐前端缺失端点**：新增 `POST /api/auth/reset-password`；新增或对齐 Experience API；修复管理员按钮处理函数 | 前后端协同 | 1 天 |
| P1-4 | **聊天证据持久化**：将 RAG 命中的 documentId/chunkId/retrievalScore/rerankScore 持久化到 `chat_messages.metadata_json` | `RagOrchestratorService.java`、`ChatMessage.java` | 半天 |
| P1-5 | **聊天请求支持现场图片**：扩展 `/api/ai/chat` 接受 imageUrl 或 multipart 图片 | `AiController.java`、`QwenModelService.java` | 1 天 |
| P1-6 | **Prompt 模板外置**：将硬编码 Prompt 抽离为可维护模板文件 | `QwenModelService.java`、`AgentOrchestratorService.java` 等 | 半天 |
| P1-7 | **Agent 动态规划**：将固定 5 步升级为 LLM 驱动的动态工具选择 | `AgentOrchestratorService.java` | 1-2 天 |
| P1-8 | **AgentController SSE 异常日志**：emit() catch 块添加 log.warn 并发送 error 事件 | `AgentController.java:118` | 10 分钟 |
| P1-9 | **提取重复工具方法**：将 firstNonBlank、blankToNull 等抽到共用工具类 | 新建 `CommonUtils.java` | 半天 |
| P1-10 | **补全核心模块单元测试**：KnowledgeSearchService、SopService、DeviceService、MvpFacadeService | `src/test/` | 1 天 |

### P2：答辩后持续建设

| 编号 | 任务 | 预估 |
|------|------|------|
| P2-1 | HealthController 增加 MySQL 连接检查 | 半天 |
| P2-2 | 前端管理员 CRUD 按钮接入后端 API | 1 天 |
| P2-3 | 知识库查看/编辑/删除按钮接入后端 API | 半天 |
| P2-4 | ChatResult 类型与后端 SSE 事件对齐 | 半天 |
| P2-5 | 移除 `/api/chat` 死代码端点 | 10 分钟 |
| P2-6 | Agent 工具扩展（维修记录、备件库存、历史工单） | 2-3 天 |
| P2-7 | 离线评测流水线与 CI 自动回归 | 1 天 |
| P2-8 | 生产加固（密钥管理、日志采集、监控告警） | 1 天 |
| P2-9 | LoongArch 架构兼容性验证 | 1 天 |
| P2-10 | 移除 V1/V5 重复 users 建表语句 | 10 分钟 |
| P2-11 | JSON 字段结构化（WorkOrder 12 个 JSON String 字段加序列化校验） | 半天 |

## 5. 功能完成度总览

| 功能模块 | 状态 | 可演示? | 说明 |
|----------|------|---------|------|
| JWT 认证/权限/限流 | ✅ 已完成 | ✅ | 注册、登录、Token 刷新、登出、角色拦截、Redis 限流 |
| 设备管理 CRUD | ✅ 已完成 | ✅ | 真实数据库查询 |
| 知识文档上传/审核 | ✅ 已完成 | ✅ | 上传、列表、审核通过/驳回 |
| RAG 混合检索 | ✅ 已完成 | ✅ | 文本/图片向量 + 关键词 + Rerank |
| AI 聊天 SSE | ✅ 已完成 | ✅ | 真实 Qwen 模型、SSE 流式、会话持久化 |
| 文档解析（TXT/PDF/Word） | ✅ 已完成 | ✅ | PDFBox + Apache POI + OCR 降级 |
| 工单 CRUD + 智能提交 | ✅ 已完成 | ✅ | 真实数据库持久化 |
| Agent 编排 | ✅ 已完成 | ⚠️ 需注意 | 固定 5 步计划，演示时需说明"受控编排"而非自主 Agent |
| AI 反馈提交/审核 | ✅ 已完成 | ✅ | 分类、标签、审核回灌 |
| 质量回归评测 | ✅ 已完成 | ✅ | 指标服务 + 回归脚本 |
| Dashboard 统计 | ❌ 桩代码 | ❌ | 全部硬编码，不反映真实数据 |
| 设备型号下拉 | ❌ 桩代码 | ❌ | 固定 3 条，不查数据库 |
| 多模态搜索（MvpFacade） | ❌ 桩代码 | ❌ | 固定 2 条结果，参数无效 |
| 知识上传（MvpFacade） | ❌ 桩代码 | ❌ | 返回假 ID，不写数据库 |
| 案例上传 | ❌ 桩代码 | ❌ | 返回假 ID，不写数据库 |
| 反馈列表/提交（MvpFacade） | ❌ 桩代码 | ❌ | 固定数据 |
| 用户列表 | ❌ 桩代码 | ❌ | 固定 3 个用户 |
| 维修步骤/指南生成 | ❌ 桩代码 | ❌ | 固定模板，不调 AI |
| 密码重置 | ❌ 未实现 | ❌ | 前端有入口，后端无端点 |
| 前端 Vue SPA | ⚠️ 部分完成 | ⚠️ | 默认 Mock 模式，多处硬编码，API 路径不一致 |
| 前端静态页 | ⚠️ 部分完成 | ⚠️ | 混合真实 SSE 调用和 localStorage Mock |

## 6. 文档目录索引

### 权威文档（开发以这些为准）

| 文档 | 用途 |
|------|------|
| `mvp_status_and_next_plan.md` | 项目状态总览与优先级排序 |
| `AGENTS.md` | AI 动态备忘录与错题本 |
| `soul.md` | 项目定位、技术栈约束与工程规范 |
| `doc/ai_core_api_contract.md` | 后端 4 大核心域 API 接口文档 |
| `doc/multimodal_rag_api.md` | 多模态 RAG 调试接口 |
| `doc/sop_feedback_loop.md` | AI 反馈闭环接口 |

### 参考文档（历史价值，不作为当前联调依据）

| 文档 | 说明 |
|------|------|
| `doc/api-docs.md` | API First 草案，包含未实现路径 |
| `doc/ai_chat_agent_workorder_design.md` | Agent 设计文档，状态描述已落后 |
| `doc/pdf_word_ocr_vector_ingestion_plan.md` | 缺口分析文档，"真实向量库未完成"描述已过期 |
| `doc/basic_backend_foundation.md` | 基础能力说明，会话和索引状态需以本文档为准 |
| `doc/project_mvp_current_summary.md` | 历史状态汇总 |
| `doc/quality_regression.md` | 质量回归说明 |
