# AI Agent 动态备忘录与错题本 (AGENTS.md)

> **AI 须知**：这是你在这个项目中的动态记忆库。每次你犯了错被人类开发者纠正，或者人类开发者确立了新的微观契约（如某个特殊的字段命名规则），你**必须自动**更新这个文档。在编写新代码前，请务必先查阅此文档。

## 当前配置契约（2026-08-17）

- 本地 Windows/Docker 统一使用 `backend/.env`；启动、停止、smoke/回归脚本和 Compose 都不会自动读取 `.env.local`。
- 如需临时测试另一套配置，必须显式传入 `-EnvFile` 或 `docker compose --env-file`；`.env.local`、`.env.bak-*` 仅作为迁移/历史备份，不是运行时配置。
- Compose 的 AI provider 选择项必须显式写入环境文件，缺少时直接失败，不再静默回退到 Qwen。

## 🔴 核心避坑指南 (Lessons Learned)
- [2026-08-16] **Agent 生命周期与可视化契约**：`POST /api/agent/runs/{runId}/cancel` 幂等置 CANCELLED 终态；`GET /api/agent/runs/active?workOrderId=` 查询当前用户该工单进行中的 run（重进详情页恢复订阅用）。前端离开详情页**不取消后端 run**（只断订阅），runId 持久化到 `localStorage['aifix.active-run.<workOrderId>']`，重进时 `resumeAgentRun(runId)` 按 output.draftMode 复用 `handleSopRunDone/handleDisposalRunDone/handleMaintenanceRunDone` 恢复动画与结果；显式「取消」才调 cancel 端点。Chat 采纳改为 SSE 流式（DRAFT_DISPOSAL），对话框内展示阶段点（准备上下文→检索知识→生成草案→风险检查→等待人工确认）；**Chat 镜像卡展示所有工单的 Agent 状态，不按当前绑定工单过滤**（Agent 运行不一定属于当前对话上下文/设备），卡面通过 workOrderId 标注归属。LOTO/知识/流水从右侧抽屉改为**居中悬浮卡片**（`.wo-drawer-panel`：`min(620px,92vw)` 居中 modal，嵌入工作台时不挤压 iframe 内容）。
- [2026-08-16] **处置草案与维修历史归档契约（V53 迁移）**：处置草案统一为真实 AgentRun（DRAFT_DISPOSAL），响应与事件带 `draftId`（`draft-<runId>`），Chat 与详情页用同一 draftId 追踪同一份草案。`ai-adopt` 返回 `{draft, raw, runId, draftId, workOrderId, conversationId, status, outputSummary, errorMessage}`。详情页「AI 生成处置草案」应用后**只回填处置表单**（rootCauseNarrative/repairActionNarrative/repairResult/verificationResult/confirmedBy 写入 `work_order` 新列，空值回退旧字段 manualFaultCause/record/finalResult），用户需再点「保存处置记录」；Chat 只能生成/发送草案，不能覆盖详情页或提交工单。维修历史 `saveMaintenanceEvent` 的 `submitForConfirmation` **默认 0**（不再自动把工单置为待确认），只有显式「确认归档并提交验收」才流转；`maintenance_events` 新增 `root_cause_code/repair_action_code/spare_parts/cost/requires_followup`，同一工单 UPSERT 不重复创建。MTTR=repair_started_at→repair_completed_at、停机=downtime_started_at→restored_at、MTBF=事件恢复时间间隔、重复故障率=标准字段统计，全部系统计算并标记，不允许 AI 文本覆盖；detail 的 maintenanceEvent 携带 `sourceWorkOrderNo/sourceDeviceName/sourceRecord/sourceFinalResult`（来源工单与原始处置记录）。
- [2026-08-15] **工单详情页桌面端信息架构（抽屉式 IA）**：右侧不再常驻 LOTO/知识/流水三张大型卡片，改为固定顶部摘要条（生命周期「第 N/4 步 · 状态」/ LOTO 六态紧凑 chip / 关联知识计数 / Agent 草案状态）+ 三个按需抽屉（`wo-drawer-*`，fixed 右滑，z-50）。LOTO 六态：无需LOTO/待风险确认/待审批/已许可/作业中/已关闭；SOP 存在高风险步骤（`isHighRiskSopStep`，与后端 `containsHighRiskStep` 同一套关键词+risk 判断）或已建 SOP 但步骤缺 risk 字段时自动展开 LOTO 抽屉（用户手动关闭后 `lotoUserDismissed` 抑制自动弹出）；未建 SOP 只显示风险未知横幅，不得默认判定无需 LOTO。高风险步骤行显示「需要 LOTO」按钮直达抽屉。知识抽屉默认前 3 条 + 「查看全部」，来源分类：设备手册/企业SOP/图纸/历史工单/维修记录（`knowledgeSourceType`）。流水抽屉区分工单生命周期 / LOTO 许可阶段 / SOP 执行进度三线。
- [2026-08-15] **SOP 模板级联兜底契约**：`GET /api/sop/template` 返回结构化 Map（非实体），顺序 ①设备型号+检修等级 → ②设备型号通用 → ③设备族（`device_family` 列，V52 迁移）→ ④任务类型（`task_type` 列）→ ⑤通用安全基线（库内 `SAFETY_BASELINE` 模板或内置 3 步基线）。响应含 `templateId/status(DRAFT|REVIEWING|APPROVED|RETIRED|BASELINE)/sourceLabel/sourceLevel/missing/aiDraftAllowed/steps/prerequisites/riskPolicy/lotoPolicy/tools/measurementFields/acceptanceCriteria/sources`（contentJson 兼容：数组或 {steps:[...]} 对象，模板级元信息读对象键）。模板缺失时 `missing=true`，AI 只能在基线之上生成建议草案（`SopLookupAgentTool` 返回 missing=true 后由 `AgentOrchestratorService.isSopResultMissing` 触发 `generateSopSteps`，草案不发布）。前端来源徽标：模板 vX.Y / 设备族通用模板 / 任务类型模板 / 通用安全兜底 / AI 草案 / Chat 采纳 / 人工 / 已保存。
- [2026-08-15] **Agent 草案模式三态契约（DRAFT_SOP/DRAFT_DISPOSAL/DRAFT_MAINTENANCE_EVENT）**：详情页/工作台 Chat 的 AI 生成全部走真实 AgentRun（`agent_runs` 持久化，`work_order_id` 列绑定工单，V51 迁移），禁止一次性 `chatWithoutTrace` 直接回填工单。`AgentOrchestratorService.resolveDraftMode` 服务端强制限制工具：草案模式在固定/动态规划中剔除 `work_order_submit`，DRAFT_DISPOSAL/DRAFT_MAINTENANCE_EVENT 追加 `DRAFT_GENERATE` 步骤（`disposal_draft_generate`/`maintenance_event_draft_generate`，内联 LLM 生成、步骤输出持久化）；`generateAdoptDraft`（`POST /api/work-orders/{id}/ai-adopt`）现在返回 `{draft, raw, runId, workOrderId, conversationId, status, outputSummary, errorMessage}`。草案只预览不落库，应用必须由用户在详情页点击「应用草案」，AI 永不自动提交/关闭工单。
- [2026-08-15] **Agent 事件联动协议（三通道 + 来源校验）**：统一事件 `aifix:agent-started/progress/draft-ready/applied/failed` + `aifix:work-order-updated`，载荷至少 `{runId, workOrderId, conversationId, status, message, outputSummary}`（实现集中在 `frontend/src/services/agentEvents.ts`）。详情页→父窗口用 `postMessage`（`aifix:agent:event` 前缀，接收方必须 `isTrustedAgentMessage` 校验 origin）；父窗口→iframe 由工作台 `postAgentEventToFrame` 转发；localStorage（`aifix.pending-agent-draft.<workOrderId>`）只是跨窗口兜底，不是唯一机制。Chat 采纳只生成草案并派发 draft-ready，不直接 `updateWorkOrder`；Chat 镜像 Agent 状态不重复启动；工作台打开工单详情自动绑定 Chat 工单上下文（不同工单/对话进行中弹窗确认）。草案以服务端为准：详情页按 runId `GET /api/agent/runs/{runId}` 拉取渲染差异。
- [2026-08-15] **本地联调 Milvus 以 `backend/.env` 为准：compose 只读 `.env`，`.env.local` 写了本地 Milvus 也不生效**。曾因 `.env` 里 `MILVUS_URI=https://…serverless.ali-cn-hangzhou.cloud.zilliz.com.cn` 一直连云端 Zilliz（健康检查 endpoint 即云端地址）。已切回本地：`MILVUS_URI=http://milvus:19530`、`MILVUS_TOKEN=` 空（compose 内服务名 `milvus`，容器间直连）；本地 docker Milvus（`docker compose --profile vector up -d`）已有同名集合 `aifix_knowledge_chunks_text_embedding_v4_1024`（含数据）与 `aifix_knowledge_images_visual_512`（云端反而没有），MySQL `vector_collection` 指针不用改。切换后必须重建 backend 容器并实测一次检索；云配置备份在 `backend/.env.bak-cloud-milvus`（gitignored，含云 token 严禁提交）。另外：动态规划的工具步骤会稳定重排 `knowledge_search` 先于 `sop_lookup`，否则 SOP 模板缺失回退 LLM 生成时拿不到 RAG 证据（日志"携带 RAG 证据 0 条"即此症状）。
- [2026-08-15] **SOP 数据契约（aiSteps）必须是结构化对象数组，禁止写入字符串数组**。字段：`id/title/content/risk/required/safetyChecks/measurementFields/acceptanceCriteria`。Chat 采纳（`WorkbenchCopilot.submitAdopt`）与详情页持久化（`persistSopSteps`）统一走此契约；`WorkOrderDetailCompleteView.toSopStep` 兼容旧字符串行（转为标题步骤）；后端 `WorkOrderService.containsHighRiskStep` 对字符串/无 risk 字段的步骤按关键词兜底（停机/断电/挂牌/上锁/LOTO/锁闭/高压/登高/受限空间/动火/吊装/带电），保证 Chat 回填的高风险步骤仍触发 LOTO 完工门禁。采纳草稿接口 `POST /api/work-orders/{id}/ai-adopt` 的 `draft.steps` 已是结构化数组（旧版字符串仍可解析）。
- [2026-08-15] **详情页"AI 开工规划"走 DRAFT 草案模式，禁止 work_order_submit**：前端 metadata 传 `mode=draft`（`source=work-order-detail` 同样生效），`AgentOrchestratorService.isDraftOnlyMode` 在固定/动态规划中强制剔除 work_order_submit，避免动态规划失败回退固定计划后误建新工单。测试构造 AgentRun 用假 `conversationId` 会撞 `agent_runs.conversation_id → chat_sessions` 外键报 500，必须用真实会话 ID。
- [2026-08-15] **工单更新即时刷新三通道**：同窗口 `CustomEvent('aifix:work-order-updated')`；跨窗口（工作台→iframe 详情）`localStorage.setItem('aifix.work-order-updated', …)`（storage 事件在子窗口触发）；iframe 详情→工作台 `parent.postMessage({type:'aifix:work-order-updated'})`。工作台嵌入态刷新时不得重建 iframe（`workOrderEmbedded` 时只刷 overview），避免丢失页面内编辑。iframe 内详情页（`window.self !== window.top`）隐藏 GuidedTour，避免与工作台外层按钮重复。
- [2026-08-15] **写回含中文的 Java/前端源码必须保持 UTF-8（无 BOM）编码，禁止把 UTF-8 文本按 GBK 写回**。此前一次会话写回代码时把中文按本地代码页（GBK）保存，导致 `AgentOrchestratorService`/`LocalHttpRerankService`/`WorkOrderService`/`LanguageModelService` 的注释与运行时字符串（如 `Agent SOP 模板缺失…` 日志、`message` 字段）变成“妯℃澘缂哄け”式乱码，日志直接输出乱码。恢复方法：把乱码串按 GBK 编码成字节再按 UTF-8 解码即还原（丢失字节处显示 `?`/`�` 需按语义手工补全）。修复时不要用字符串匹配替换（字节不匹配），应直接按行号整行替换；改完必须 `mvnw compile` 并用 GBK→UTF-8 反向探测脚本全仓扫描确认无残留。另外 PowerShell 5.1 管道直接查看 `docker logs` 中文会显示乱码是正常的渲染假象，须 `cmd /c docker logs > file` 落盘后按 UTF-8 读文件确认。
- [2026-08-14] **AI 能力 provider 契约：`image-description`/`rerank` 默认指向 qwen（DashScope），失效时表现为视觉失败 + 重排降级 + 意图分类降级**。现场图片识别报“视觉模型服务暂不可用”（QwenModelService 抛 IllegalStateException）、日志 `DashScope rerank request failed`、意图分类 `模型 API 返回错误: 403`——三者同源：这些能力依赖 DASHSCOPE 通道而当前不可用。已把 `backend/.env` 改为 `AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER=openai-compatible`（视觉走 mimo-v2.5 + opencode.ai zen，与 chat 同栈）与 `AIFIX_AI_RERANK_PROVIDER=local-http`（frp 网关 /rerank，失败自动降级本地词法重排）。注意 compose 默认值是 `AIFIX_AI_IMAGE_DESCRIPTION_PROVIDER:-qwen`、`AIFIX_AI_RERANK_PROVIDER:-local`，`.env` 里显式配置才会覆盖；排查“图片识别失败/重排降级”先 `docker exec aifix-backend env | grep AIFIX_AI` 确认 provider，再验证 DASHSCOPE_API_KEY（curl 返回 200 才算可用，400 业务参数错误不代表 key 有效）。
- [2026-08-14] **现场图片链路：后端容器无法回访浏览器 origin 的图片 URL**（如本地开发 `http://localhost:5173/files/...`，容器内 localhost 是自身）。前端上传后传 `/files/xxx` 或带浏览器 origin 的完整 URL，后端视觉模型拉图必失败。已修：`RagOrchestratorService.resolveAccessibleImageUrl` 把公共前缀（/files）路径从本地磁盘（`aifix.storage.upload-dir`）读取为 `data:image/...;base64,...` 再送视觉模型，缓存键仍用原始 URL（`describeImageWithCache` 先转再查/写缓存）。另外注意：opencode.ai zen 的 mimo 上游对极小图片（如联调用 1×1 测试 PNG）返回 `400 Error from provider (Console Go): Invalid request parameters`，与代码无关——联调视觉务必用真实尺寸照片；`OpenAiCompatibleModelService.httpPost` 错误信息已带响应体详情（截断 300 字符）便于诊断。
- [2026-08-18] **MiMo-v2.5 图像识别兼容约定**：通过 OpenAI-compatible Chat Completions 调用 `mimo-v2.5` 时，模型可能默认把输出预算全部用于 `reasoning_content`，导致 HTTP 200 但 `message.content=null`；必须对配置的 MiMo 模型发送 `reasoning_effort=none`，并兼容 `content` 数组/Responses 文本结构，不能把隐藏推理直接展示给用户。Windows 本机用当前 OpenCode 凭据可用；龙芯出口对同一网关返回 `403 error code: 1010`，属于地区/网关限制，生产必须保留独立 endpoint/凭据差异，不能把两套环境简单覆盖同步。
- [2026-08-14] **`.env` 与 `.env.local` 双文件契约：docker compose 变量插值只读 `backend/.env`，不读 `.env.local`**。改 `OPENAI_API_KEY`/`OPENAI_CHAT_BASE_URL`/`OPENAI_BASE_URL` 等 compose 注入变量后必须同步到 `.env` 并 `docker compose up -d` 重建容器（recreate 才会重新注入环境变量），否则容器继续用旧值。真实事故：`.env` 里 `OPENAI_API_KEY` 是 20 字符占位 key（有效 key 只在 `.env.local`），chat 调用 opencode.ai zen 稳定 401 → 模型调用失败 → 全部走证据降级拼接（特征话术“打开下方引用原文复核：《…》第 N 页”），页面表现为“回答质量严重下降”。排查先 `docker exec aifix-backend sh -c 'echo ${#OPENAI_API_KEY}'` 对比 `.env`/`.env.local` 长度。
- [2026-08-14] **opencode.ai zen 网关连通性/鉴权诊断禁止用 curl.exe**：curl 直连 `https://opencode.ai/zen/*` 会被 Cloudflare 按 TLS 客户端指纹识别为 bot 并返回 500（body 中 `{"type":"error","error":{"type":"error","message":"Internal server error"}}`，且 `GET /zen/v1/models` 却 200，极具误导性）；同一 key/同一 body 用 Java 17 HttpClient（后端同款栈）或 Node fetch 均 200，Codex/浏览器/opencode 客户端正常也印证网关无故障。诊断 zen 必须用 Java HttpClient 或 Node，curl 的 500 不可信。
- [2026-07-18] **面向 Windows PowerShell 5.1 的非 ASCII `.ps1` 必须使用 UTF-8 BOM**。无 BOM 的 UTF-8 中文字符串会按本地代码页读取，可能破坏引号并导致脚本在执行前语法失败；CI 必须同时检查 PowerShell 语法和“非 ASCII 脚本带 BOM”。
- [2026-07-18] **`Set-StrictMode` 下不能假设管道结果一定有 `.Count`，子脚本参数也不能用成对字符串数组模拟具名参数**。0/1/N 项管道结果必须显式包装为 `@(...)`；调用 PowerShell 子脚本应使用 hashtable splatting，避免参数按位置错绑。
- [2026-05-18] DashScope 官方 `dashscope-sdk-java` 的 `Generation`/`MultiModalConversation` 调用不要混用 OpenAI 兼容模式 `base-url`；当聊天模型切到 `qwen3.6`/`qwen3.5` 系列时，纯文本对话需要改走多模态接口，否则会稳定触发 `url error`。
- [2026-05-19] MySQL 8.4 容器不要再通过 `command` 传入 `--default-authentication-plugin`；该参数会直接导致容器启动失败。需要用独立的初始化/修复脚本在数据库健康后统一执行 `CREATE USER` / `ALTER USER`，并显式指定 `caching_sha2_password`。
- [2026-05-19] 新增或修改实体类字段时，必须同步更新数据库表结构；若修改涉及现有表字段，必须同时提供 `ALTER TABLE` 迁移脚本或启动期补表逻辑，不能只改 Java 实体和业务代码。
- [2026-05-19] 涉及现有表结构变更时，优先补 Flyway/Liquibase 增量迁移，不要依赖 MySQL 旧卷自动重建；开发环境也必须保证老库可平滑升级。
- [2026-05-19] Spring Boot 3.3.13 不要使用 Flyway 11+/12.x；`cleanOnValidationError` 已被移除，必须将 `flyway-core` / `flyway-mysql` 锁定在同一条 `10.x` 版本线上，避免自动配置 `NoSuchMethodError`。
- [2026-05-19] `V2__chat_session_schema_fix.sql` 不能再是一次性脚本；它必须幂等，并且启动时要先对这条失败迁移执行 `Flyway.repair()` 再 `migrate()`，这样旧库和新库都不会在同一个历史失败点卡死。
- [2026-05-19] 当迁移从空库补历史表时，必须先补 `V1__create_chat_sessions_table.sql`，并且 `V2` 只能做增量修复且要先判断表是否存在，不能假设空库里已经有 `chat_sessions` / `chat_messages`。
- [2026-05-21] 当前前端实际入口是 `frontend/index.html` iframe 加载的静态页面，并且 Docker/Vite 会从 `frontend/public/` 拷贝静态文件；修聊天等联调逻辑时不能只改 `frontend/src/`，必须同步检查根静态页、`api-interface.js` 和 `public/` 副本，否则浏览器仍会走本地 mock。
- [2026-05-21] 后端 SSE 若在 `CompletableFuture` 等异步线程里访问 `UserContextHolder`，必须显式传递并在 finally 清理 `AuthPrincipal`，否则 JWT 已通过拦截器也会在流式线程中报“用户未登录”。
- [2026-05-21] Docker 前端 nginx 不能长期缓存 `backend` 容器旧 IP；后端容器重建后必须使用 Docker DNS 动态解析或重启前端 nginx，否则 `/api/**` 可能出现 502。
- [2026-05-21] 阶段 5 图片检索先使用维修手册图片的 `description/searchable_text` 文本向量，不做原始图片视觉向量；文本 chunk 与图片资产必须分 collection，默认 `MILVUS_COLLECTION=aifix_knowledge_chunks`、`MILVUS_IMAGE_COLLECTION=aifix_knowledge_images`，embedding 继续使用 `text-embedding-v4`，`gte-rerank-v2` 只留给后续 rerank。
- [2026-05-21] Zilliz Serverless 云端实例可能没有名为 `default` 的 database；`MILVUS_DATABASE=default` 时后端应省略 SDK 的 `dbName/databaseName` 参数，只有显式非 default 数据库才传入，否则会报 `Database default not exist`。
- [2026-05-21] 阶段 7 关键词检索先走本地/MySQL 补充召回：`KeywordSearchService` 只增强精确词、型号、零件号、扭矩值、标记符号召回，不替代现有向量检索；后续接 Zilliz BM25/Lucene/ES 时必须保持关键词结果仍以 `RagEvidence` 并入 `HybridRetrievalService`。
- [2026-05-21] 阶段 8 rerank 必须走 DashScope 专用 `text-rerank` HTTP 接口，不走 OpenAI 兼容 `base-url`；`gte-rerank-v2` 使用 `input/parameters` 请求体，`qwen3-rerank` 使用 `query/documents/top_n` 请求体；`RagEvidence.score`/`metadata.retrievalScore` 保留召回融合分，`metadata.rerankScore` 只用于重排序展示，不能覆盖召回分。
- [2026-05-21] rerank 默认模型统一使用 `qwen3-rerank`，但必须保留 `gte-rerank-v2` 请求体和响应解析兼容能力；测试只能用本地可控 HTTP，不允许真实调用 DashScope。
- [2026-05-22] 质量回归评测必须可重复、默认不依赖真实大模型；`run-quality-regression.ps1` 的固定指标为 `answer_non_empty`、`expected_keyword_hit`、`source_hit`、`no_forbidden_text`，失败原因必须包含可定位的 `caseId`。
- [2026-05-30] **不要自作主张改变功能实现方式**。用户要求"打开原文"应该在页面中直接显示PDF内容，而不是下载文件或打开新窗口。实现功能前必须先理解用户的实际需求，不要擅自改成下载、弹窗等其他方式。如果不确定，应该先问用户期望的行为是什么。
- [2026-05-30] **前端详情页必须显示真实内容，不能显示占位文本**。知识详情页的"命中内容"区域必须显示从后端获取的真实chunk内容，不能显示"后端已返回该知识文档的预览元信息，点击'打开原文'可查看完整文件"这种占位文本。如果viewer API没有返回snippet，应该调用chunk API获取文档内容。
- [2026-05-30] **修改JS文件后必须检查语法正确性**。在 `multimodal-search-panel.js` 新增搜索结果详情分支后，没有删干净旧模板，留下了一段残余代码，形成 `Unexpected token 'else'` 语法错误，浏览器加载时直接中断执行，导致页面表现成"文件更新了但还是旧UI"。修改JS文件后必须用 `node --check` 或浏览器控制台验证无语法错误。
- [2026-05-30] **鉴权必须收口到通用请求链路**。只在个别调用点补 `ensureAuthToken()` 是不够的，新浏览器首次访问受保护接口时会先裸请求，稳定触发401。必须把鉴权逻辑统一到 `api-interface.js` 的通用请求函数（如 `fetchJson`）中，确保所有请求都自动携带token。
- [2026-05-30] **修改静态页面后必须校验所有副本一致性**。前端有两套文件：`frontend/` 根目录和 `frontend/public/` 目录，Docker构建时会从 `public/` 复制到nginx。修改后必须同时更新两处副本，并用 `node --check` 或构建验证确保源码、Docker构建产物、nginx实际加载文件一致。
- [2026-07-17] **`qwen3.7-plus` 等新模型可能只在 compatible-mode 提供，native SDK 路径会报 `url error`**。聊天主路径 `QwenModelService.executeChat`/`doStreamChat` 走 DashScope 官方 `dashscope-sdk-java` 的 `Generation().call()`，命中的是 native 生成端点（`/api/v1/services/aigc/text-generation/generation`）。用真实 key 实测：`qwen3.7-plus` 在该端点稳定返回 `InvalidParameter: url error`，但在 compatible-mode（`/compatible-mode/v1/chat/completions`）同步+流式都正常；`qwen-max`/`qwen3-max`/`qwen-plus`/`qwen-turbo` 则两个端点都正常。表现是：检索正常、生成失败并降级成"仅证据"模式（"外部模型服务暂时不可用"），而 `/api/health` 仍是绿的（健康检查不触发 native 生成路径）。**选模型前必须确认它在 native 生成端点可用**；若某模型只在 compatible-mode 提供，要么换 native 支持的模型（当前主聊天已定为 `qwen3-max`），要么把聊天路由改走 `OpenAiCompatibleModelService`（provider=mimo 分支，指向 compatible-mode base-url + 同一 DASHSCOPE_API_KEY）。
- [2026-07-18] **任务异常日志必须先脱敏，不能把原始异常对象直接交给日志框架**。即使数据库错误字段和告警消息已经脱敏，`log.warn(..., exception)` 仍会把 Authorization、Token、API Key 和完整堆栈写入控制台；应只记录异常类型与经过统一规则脱敏、截断后的消息，并用日志捕获测试防止回归。
- [2026-08-08] **SSE 有证据时也必须调用真实模型，证据降级只是最后的兜底**。`OpenAiCompatibleModelService.doStreamChat` 在存在 retrieval evidence 时不得跳过模型直接输出 `buildEvidenceModeAnswer`；只有模型调用失败且尚未输出任何 delta 时才允许证据降级，已输出部分内容后失败只能发 error，禁止拼接第二套答案。降级抽取必须是通用“动作+对象”短语（`QueryPhraseUtil.extractPhrase`，如“安装发动机”“更换火花塞”），禁止硬编码 DX-2025/风扇/温升等具体词。
- [2026-08-08] **引用契约：session 不携带候选引用，done.references 才是最终引用**。session 事件 references/images 必须为空列表；done.references 来自 `ChatGenerationOptions.finalReferences(3)`（mergedEvidences 最终顺序、优先 TEXT、最多 3 条），保留真实 documentId/chunkId/pageNo/sourceLocation。前端 `modules.ts` 收到 done 时用 splice 覆盖（不是 merge）累积引用；`WorkbenchCopilot.vue.setMessageReferences` 对空数组也要清空引用。
- [2026-08-08] **检索：召回候选数与最终 topK 分离，重排只对用户问题本身打分**。vector/keyword/exact 各召回 `max(20, topK*4)` 候选再融合；`fuseEvidence` 不得在重排前裁剪到 topK。rerank/短语加权只使用用户问题（constraintQuery，去掉“设备型号：”上下文行），设备型号只参与召回，否则会稀释“动作+对象”信号。远程 rerank（local-http/qwen）失败必须自动降级到 `LocalLexicalRerankService`（无符号 n-gram 重叠率，不能用带随机符号的哈希点积），而不是直接返回原始 RRF 顺序。
- [2026-08-08] **可信来源优先级与 AI_FEEDBACK 检索隔离**。手册/PDF/SOP 高于 CASE/AI_FEEDBACK/用户经验（`trustFactor`：AI_FEEDBACK 0.55、含审核话术 0.35、经验类 0.7）；存在匹配手册证据时 AI_FEEDBACK 必须从最终证据集剔除（`demoteSupplementalFeedback`），不得单独支撑扭矩或操作结论；不要物理删除 document 11。审核反馈入库（`AiFeedbackService.approve`）必须校验 correctedAnswer：过短或“原答案+通用反馈话术”直接拒绝。
- [2026-08-08] **前端联调注意**：PowerShell 5.1 的 `Invoke-WebRequest -Body` 字符串会按本地代码页（GBK）编码，发送中文 JSON 会导致后端收到乱码；联调 SSE 必须用 UTF-8 无 BOM 的 JSON 文件 + `curl.exe --data-binary`。
- [2026-08-09] **chat 图文塔契约**：CLIP 图文塔（local-http 视觉 embedding，512 维，集合 `aifix_knowledge_images_visual_512`）只服务两处——以图搜图（`VisualImageSearchService`）与 chat 的"文字搜图"补充。chat 侧通过 `HybridRetrievalService.visualTextImageEvidences` 在问句含图片意图（`hasImageIntent`：图/图片/示意/位置/外观/照片/标注等）且 `AIFIX_AI_VISUAL_TEXT_SEARCH_ENABLED`（默认 true）时，用 CLIP 文本塔搜视觉集合并以 0.8 权重并入图片候选；失败必须静默降级为空，不得阻断 chat。纯文字搜图入口为 `VisualImageSearchService.searchByText(text, deviceId, topK)`。
- [2026-08-10] **会话创建与自动命名契约**：前端“新建对话”（顶部 + / 历史面板按钮）点击即创建服务端会话（`WorkbenchCopilot.vue.startNewConversation` → `POST /chat/sessions`），失败时兜底为首条消息惰性创建；后端 `ConversationContextService.autoTitlePlaceholderSession` 对标题仍为占位符“新建对话”且无消息的会话，用首条用户问题自动命名（`buildTitle` 截断 80 字），已被用户重命名的会话不得覆盖。前端开局设备/会话不恢复（设备为空，引用工单自动带出）；上下文栏设备只读，仅欢迎页可切换；引用工单跨设备时弹窗确认后归档切设备。
- [2026-08-10] **图片描述合成契约**：`HybridRetrievalService.imageDescriptionTextEvidences` 只在“纯图片页”合成文本证据——页面任一正文 chunk 达到 `PURE_IMAGE_PAGE_MIN_TEXT_CHARS`(40) 即视为有真实文本并跳过合成。否则合成文本的“关键词：”锚点会仅凭词元提及（如示意图提到“火花塞”）把无关整页抬到答案页之前，压制真实文本证据（典型症状：火花塞问题引用从 3 页漂移到 7 页、回答缺失 0.7~0.9mm/20±2N·m 等标准值）。
*(示例：时间处理必须统一使用 java.time.LocalDateTime，绝对禁止使用 java.util.Date。)*
*(示例：工单实体类中，AI生成步骤的字段名已统一命名为 `ai_steps_json`，不可擅自改成其他名字。)*

## 🟡 当前上下文与微观契约 (Current Context)
- **前后端联调状态**：当前真实可联调 API 文档已输出，联调以 `doc/ai_core_api_contract.md` 和 `doc/multimodal_rag_api.md` 为准，不再使用旧 API First 草案路径。
- **前端改动纪律**：联调阶段修改前端时，只允许调整请求库（axios/fetch）、环境变量和 API 挂载逻辑，严禁修改任何 Vue/React 组件的 UI、样式（CSS/Tailwind/布局）和 DOM 结构。
- **最小系统启动约定**：最小联调系统统一从仓库根目录执行 `.\start-minimal.ps1`；后端必须通过 Docker Compose 启动，真实模型联调前必须通过 `canonical backend/.env` 或显式进程环境变量提供 `DASHSCOPE_API_KEY`。
- **AI 反馈分类契约**：`/api/ai/feedback` 新增 `feedbackType`、`severity`、`tags`、`expectedSources` 可选字段；旧请求不传时必须默认 `OTHER`、`MEDIUM`、空数组，数据库字段为 `feedback_type`、`severity`、`tags_json`、`expected_sources_json`。
- **质量回归阈值契约**：评测 run 级别统计统一输出 `total`、`passed`、`failed`、`pass_rate`、`status`；阈值通过脚本参数 `-MinPassRate` 或环境变量 `MIN_PASS_RATE` 配置，低于阈值时脚本必须非 0 退出。
- **索引任务告警契约**：`vector_index_tasks` 失败达到 `max_retry` 时只落库 `task_alerts`，暂不接邮件/Webhook；同一任务同一 `alert_type` 必须去重，错误信息写入任务和告警前必须脱敏截断，告警失败不能影响任务主流程。
- **生产启动安全契约**：`SPRING_PROFILES_ACTIVE=prod` 或 `AIFIX_ENV=prod` 时必须执行启动强校验；默认弱 JWT、空必要密钥、demo data 开启、默认数据库密码必须拒绝启动，错误信息只允许输出变量名和脱敏原因，不能输出真实密钥值。

## 🟢 待办与进度记忆 (Task State)
- [2026-07-16] **SOP 完成记录安全契约**：`POST /api/sop/record` 在 `recordStatus=COMPLETED` 时必须传 `result.steps`，模板中的必填步骤必须 `completed=true`；包含 `safetyChecks` 的步骤必须 `safetyConfirmed=true`。异常记录必须填写 `abnormalDesc`。
- [2026-07-16] **轻量知识图谱契约**：审核通过且文本解析完成的知识文档通过 `KnowledgeGraphService` 写入 `knowledge_graph_entities` / `knowledge_graph_relations`；图谱生成失败只能降级记录日志，不能阻断原有文本/图片向量索引。数据库结构必须同步 `V32__create_knowledge_graph_tables.sql` 和 `schema.sql`。
- [2026-08-18] **知识图谱文档根节点标题契约**：`DOCUMENT` 根节点的展示名以 `knowledge_documents.title` 为准，不信任历史 `knowledge_graph_entities.entity_name`；旧任务可能因字符集不一致写入字面量 `?`，需由 `V56__repair_knowledge_graph_document_names.sql` 修复，并在查询层保留文档标题兜底。
- [2026-07-16] **设备型号检索契约**：前端页面的设备型号筛选统一作为 `deviceModel` 传给 `/api/knowledge/search`；旧版 `KnowledgeSearchService` 也必须保留该字段，不能只在页面 UI 做本地过滤。
- [x] 任务 1：已输出 Markdown 格式的后端 4 大核心 API 接口文档，并按当前 Controller 真实路由替换旧 API First 草案口径。
- [x] 任务 2：已根据 API 文档，使用 MyBatis-Plus 补齐 `work_order` 表的 Entity、Mapper、Service、Flyway 迁移和门面真实持久化接入。
- [x] 任务 3：已接入 Knife4j 在线接口文档，并配置全局 `Authorization` JWT 调试请求头。
- [x] 任务 4：已将 `/api/devices` 与 `/api/knowledge` 列表接口切换为 MyBatis-Plus 真实数据库查询。
- [x] 任务 5：已将 `/api/audit/list` 列表接口切换为真实数据库查询，返回待审核知识文档队列。
- [x] 任务 6：已将 `/api/audit/{id}/approve` 与 `/api/audit/{id}/reject` 从 Mock 切换为真实审核落库逻辑。
- [x] 任务 7：已兼容前端 `user/admin` 角色契约，并将 `/api/chat` 切换为真实模型问答主路径。
- [x] 任务 8：已将默认聊天模型切换为 `qwen3.6-flash`，并移除配置文件中的明文 API Key。
- [x] 任务 9：已补齐 `backend/` 目录内的 Docker Compose 一键启动、前端反向代理和联调验证脚本。
- [x] 任务 10：已统一 `AiFeedback` / `AuditFeedback` 接口的响应 VO、错误码、异常返回格式与联调文档，反馈接口不再直接暴露数据库实体。
- [x] 任务 11：已为维修手册 RAG 增加本地/MySQL 关键词检索能力，并将文本 chunk 与图片描述关键词结果融合进 `HybridRetrievalService`。
- [x] 任务 12：已接入 DashScope/Qwen RerankService，对文本、图片描述和关键词候选统一重排序，并支持 provider=none 或调用失败时按召回分降级。
- [x] 任务 13：Agent run 已新增 MySQL 可查的异步启动与 SSE 输出；事件名固定为 `run`、`step_started`、`step_finished`、`confirmation_required`、`done`、`error`，事件只输出可审计字段，不输出底层堆栈。
- [x] 任务 14：AI 反馈已扩展分类、严重级别、标签和期望来源字段，并通过 Flyway 增量迁移保持旧库平滑升级。
- [x] 任务 15：质量回归已补齐 eval run/item 表结构、固定指标统计、run 级 PASS/FAIL 阈值判断和失败明细输出。
- [2026-07-16] **设备健康监测契约**：`/api/devices/{id}/health` 优先使用 `device_measurements` 最新检测值计算健康度；没有检测值时只能明确标注 `dataMode=STATUS_FALLBACK`，不得把固定状态分冒充真实监测结果。
- [2026-07-16] **安全许可证契约**：高风险作业许可证提交必须完成停机隔离、挂牌上锁、零能量验证、PPE、操作人签名和现场证据；批准人不得与操作人相同。
- [2026-07-16] **工单责任人契约**：工单责任人使用 `assigned_user_id` 关联真实用户；`contact` 仅保留兼容展示，分派、转派、接单、暂停和恢复必须写入 `work_order_assignment_events`。
- [2026-07-16] **离线检修契约**：离线队列只能保存可重放的结构化业务请求，不得保存密码、Token 或密钥；联网同步失败时保留队列并允许重试，不能静默丢失现场记录。

## 📌 环境补充（2026-08-09，AI 必读）
### 龙芯服务器访问（2026-08-13）
- 真实龙芯机器（LoongArch64 + 银河麒麟 V11）SSH 访问方式见 **`docs/loongarch-access.private.md`**（该文件已被 `.gitignore` 的 `*.private.md` 排除；**严禁把其中凭据写入任何可提交文件**，包括本 AGENTS.md）。
- 服务器上 `/home/vmuser/` 部署的 `start-all-loongarch.sh`/`stop-all-loongarch.sh` 是旧副本：中文注释/提示存在 UTF-8 乱码且缺少 `mkdir -p "$LOG_DIR" "$PID_DIR"`；仓库内 `milvus-loongarch/scripts/` 版本为最新修复版（2026-08-13 已在真实机器上实测：`start-all-loongarch.sh`（幂等）exit 0、`verify-connectivity.sh` 全链路通过、`verify-loongarch-kylin.sh` 8 PASS/0 FAIL）。

### 当前是“两个隧道/入口”，不要只写 SSH
1. **主用：frp 模型网关 `https://***REMOVED***:31780`**（本地联调模型直连，不需要 SSH 隧道）
   - 龙芯 `127.0.0.1:18000` nginx 模型网关，单 frp 隧道（樱花自动 TLS）共享三模型：
     - `/v1/embeddings` → 18081 bge-m3（1024 维）
     - `/rerank` → 18080 bge-reranker（sidecar 未运行时本地默认 LocalLexicalRerankService，不依赖远程）
     - `/v1/image-embeddings` → 18083 视觉图文塔（qwen2.5-vl-embedding，512 维，集合 aifix_knowledge_images_visual_512）
   - 自签 HTTPS 证书：Java HttpClient 必须 trust-all（`OpenAiCompatibleModelService`/`LocalHttpRerankService` 已支持；**新增 HTTP 客户端同样处理**）。
2. **备用：SSH 隧道（***REMOVED***）**：`milvus-loongarch/scripts/start-tunnel-windows.ps1`
   - `ssh -N -L 28080:127.0.0.1:18080 -L 18081:127.0.0.1:18081 -p ***REMOVED*** root@***REMOVED***`（可加 `-L 19530:127.0.0.1:19530` 连 Milvus）
   - 仅当网关不可达时作 fallback；`start.ps1` 的 `Ensure-ModelEndpoints` 自动检测（`-SkipTunnel` 跳过）。
3. 本地 `backend/.env` 以仓库实际为准：chat/vision 走 openai-compatible `https://opencode.ai/zen/go/v1`；embedding/视觉走网关；OCR 按 env 中明确的 provider 配置。**不要写死 `127.0.0.1:28080` / `127.0.0.1:18081` 等旧端点。**
4. 生产（龙芯 `/opt/aifix/shared/aifix.env`）仍本机直连 `18080/18081/18082`，与本地网关不同，不要混用、不要改动生产配置。

### Milvus 是必需环境，不是可降级项
- 本项目核心是知识库向量检索，**Milvus 是必需环境**；没有 Milvus 启动没有意义，应补齐环境后再启动，不要以“降级启动”作为替代。
- 必需环境清单（本地 Docker 版与龙芯生产版都要具备）：
  1. 向量库：Milvus v2.6.14 + etcd + MinIO/对象存储（本地：`docker compose --profile vector up -d`；龙芯：`milvus-loongarch/scripts/start-all-loongarch.sh`；或云端 Zilliz）
  2. 数据库：MySQL/MariaDB（含 Flyway 迁移）
  3. 缓存：Redis
  4. 模型服务：embedding bge-m3(1024) / rerank / 视觉(512) / OCR（本地 llama.cpp/OCR 或 frp 网关 https://***REMOVED***:31780）；chat/vision 走云端或 OpenAI 兼容网关
  5. Java 17（生产 jar 运行）
- 校验：prod 下 `StartupSafetyCheck` 要求 `MILVUS_URI`/`MILVUS_TOKEN` 非空（配置校验）；部署前先准备好 Milvus 再启动。
- 结论：Milvus 连不上/未部署 = 环境未就绪，应按部署文档补齐（本地 vector profile；龙芯 start-all-loongarch.sh）后再启动；不要新增“无 Milvus 也能降级运行”的逻辑，也不要写“DEGRADED 属预期”这类话术。”。
