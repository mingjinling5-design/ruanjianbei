# AI Agent 动态备忘录与错题本 (AGENTS.md)

> **AI 须知**：这是你在这个项目中的动态记忆库。每次你犯了错被人类开发者纠正，或者人类开发者确立了新的微观契约（如某个特殊的字段命名规则），你**必须自动**更新这个文档。在编写新代码前，请务必先查阅此文档。

## 🔴 核心避坑指南 (Lessons Learned)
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
- [2026-05-27] Mockito mock 接口的 `default` 方法时，如果 default 方法 A 内部调用了同接口的另一个方法 B，mock B 的签名必须与 B 的实际参数类型精确匹配；例如 `VectorStoreService.search(List<Double>, VectorSearchFilter, Integer)` 是 default 方法，它内部调用 `search(List<Double>, Long, Integer)`，测试中 mock `search(any(), (Long) any(), anyInt())` 不会拦截 default 方法的调用——必须 mock `search(any(), (VectorSearchFilter) any(), anyInt())` 才能匹配到服务层实际调用的签名。
- [2026-05-27] 接入 OpenAI 兼容 Chat Provider（如 MiMo）时，`QwenModelService` 是 `@Service` 全局注册且同时实现 `LanguageModelService` + `EmbeddingModelService` + `VisionModelService`；新增的 `OpenAiCompatModelService` 只做 chat，必须通过 `@ConditionalOnProperty(prefix="aifix.ai.chat", name="provider", havingValue="mimo")` + `@Primary` 解决 bean 冲突——当 `aifix.ai.chat.provider=mimo` 时 MiMo bean 存在且为 Primary，否则它不注册，QwenModelService 继续独占。MiMo 是推理模型，回复中可能包含 `<think>...</think>` 思考标签，必须在返回给业务层前 strip 掉。`AiProperties.Providers` record 新增字段时，所有使用该 record 构造器的测试也必须同步更新参数列表。
*(示例：时间处理必须统一使用 java.time.LocalDateTime，绝对禁止使用 java.util.Date。)*
*(示例：工单实体类中，AI生成步骤的字段名已统一命名为 `ai_steps_json`，不可擅自改成其他名字。)*

## 🟡 当前上下文与微观契约 (Current Context)
- **前后端联调状态**：当前真实可联调 API 文档已输出，联调以 `doc/ai_core_api_contract.md` 和 `doc/multimodal_rag_api.md` 为准，不再使用旧 API First 草案路径。
- **前端改动纪律**：联调阶段修改前端时，只允许调整请求库（axios/fetch）、环境变量和 API 挂载逻辑，严禁修改任何 Vue/React 组件的 UI、样式（CSS/Tailwind/布局）和 DOM 结构。
- **最小系统启动约定**：最小联调系统统一从仓库根目录执行 `.\start-minimal.ps1`；后端必须通过 Docker Compose 启动，真实模型联调前必须通过 `backend/.env.local` 或进程环境变量提供 `DASHSCOPE_API_KEY`。
- **AI 反馈分类契约**：`/api/ai/feedback` 新增 `feedbackType`、`severity`、`tags`、`expectedSources` 可选字段；旧请求不传时必须默认 `OTHER`、`MEDIUM`、空数组，数据库字段为 `feedback_type`、`severity`、`tags_json`、`expected_sources_json`。
- **质量回归阈值契约**：评测 run 级别统计统一输出 `total`、`passed`、`failed`、`pass_rate`、`status`；阈值通过脚本参数 `-MinPassRate` 或环境变量 `MIN_PASS_RATE` 配置，低于阈值时脚本必须非 0 退出。
- **索引任务告警契约**：`vector_index_tasks` 失败达到 `max_retry` 时只落库 `task_alerts`，暂不接邮件/Webhook；同一任务同一 `alert_type` 必须去重，错误信息写入任务和告警前必须脱敏截断，告警失败不能影响任务主流程。
- **生产启动安全契约**：`SPRING_PROFILES_ACTIVE=prod` 或 `AIFIX_ENV=prod` 时必须执行启动强校验；默认弱 JWT、空必要密钥、demo data 开启、默认数据库密码必须拒绝启动，错误信息只允许输出变量名和脱敏原因，不能输出真实密钥值。

## 🟢 待办与进度记忆 (Task State)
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
- [x] 任务 16：已接入 MiMo v2.5 Pro 作为 Chat Provider（混合模型架构），chat 走 OpenAI 兼容 HTTP，embedding/rerank 继续走 DashScope；通过 `@ConditionalOnProperty` + `@Primary` 解决 bean 冲突。
