# 未完成优化 Goal 提示词汇总（2026-08-09，环境已按网关更正）

> 本文件 = **尚未执行**的 Goal 提示词，按“对话”分组；每个提示词自包含，直接粘贴到对应新对话即可。
> 执行状态审计时间：2026-08-09（依据 git 提交 + 代码落点核实，详见 ai-chat-ui-retrieval-audit-2026-08-08.md）。
> 已完成并清理的提示词：A 文档处理优化（4/4 完成）、B 图片向量检索（主体完成）、D2 主体（Chat Copilot 修复：附件 imageUrls/Markdown/反馈/加载轮播）。

## ⚠️ 环境更正（2026-08-09，重要）

### 当前是“两个隧道/入口”，AI 必须知道
1. **主用：frp 模型网关 `https://***REMOVED***:31780`**——本地联调模型直连，不需要 SSH 隧道：
   - 龙芯 `127.0.0.1:18000` nginx 模型网关，单 frp 隧道（樱花自动 TLS）共享三模型：
     - `/v1/embeddings` → 18081 bge-m3（1024 维）
     - `/rerank` → 18080 bge-reranker（sidecar 未运行时本地默认 LocalLexicalRerankService）
     - `/v1/image-embeddings` → 18083 视觉图文塔（qwen2.5-vl-embedding，512 维，集合 aifix_knowledge_images_visual_512）
   - 自签 HTTPS 证书：Java HttpClient 必须 trust-all（OpenAiCompatibleModelService/LocalHttpRerankService 已支持；新增 HTTP 客户端同样处理）。
2. **备用：SSH 隧道（***REMOVED***）**：`milvus-loongarch/scripts/start-tunnel-windows.ps1`（`ssh -N -L 28080:127.0.0.1:18080 -L 18081:127.0.0.1:18081 -p ***REMOVED*** root@***REMOVED***`，可加 19530→Milvus）。仅当网关不可达时作 fallback；`start.ps1` 的 Ensure-ModelEndpoints 自动检测（-SkipTunnel 跳过）。
3. 本地 `.env.local` 以仓库实际为准：chat/vision 走 openai-compatible `https://opencode.ai/zen/go/v1`（deepseek-v4-flash / mimo-v2.5）；embedding/视觉走网关；OCR 本地 baidu。**不要写死 127.0.0.1:28080 / 127.0.0.1:18081 等旧端点。**
4. 生产（龙芯 `/opt/aifix/shared/aifix.env`）仍本机直连 18080/18081/18082，与本地网关不同，不要混用。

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
## 执行关系（并行/串行）

| 对话 | 内容 | 可与谁并行 | 不可与谁并行 |
|---|---|---|---|
| 对话3 (C) | Agent 优化（4 项） | D2收尾 | **D1**（都改 QwenModelService 线程池/SSE） |
| 对话4 (D1) | 后端对话优化（6 项） | D2收尾 | **C** |
| 对话5 (D2收尾) | 前端剩余 3 项 | C、D1 | **B 二期**（若在工作区未提交，共享前端 api/types/WorkbenchCopilot） |

- 通用规则：都推 `frontend`，push 前必须 `git fetch && git pull --rebase origin frontend`。
- C 与 D1 二选一先跑：谁先跑谁负责 QwenModelService 线程池（D1 第 2 项），后跑的跳过该项并说明。
- 若工作区“视觉二期”（VisualImageSearchService/HybridRetrievalService 等未提交）仍在跑，**D2 收尾（对话5）先等它提交**，避免前端共享文件冲突。

---

## 对话 3：Agent 优化（C）——新对话

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（backend/ Spring Boot 3 + Java 17 + MyBatis-Plus）中，按顺序完成下列 4 项 Agent 系统优化。只做这 4 项，不扩展范围；每完成一项：本地编译+相关测试通过后向我汇报，我确认后再继续下一项。

【项目上下文】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：Windows JDK24（JAVA_HOME=E:\Chromedownload\jdk-24.0.1）+ backend\mvnw.cmd compile/package；docker compose --env-file .env.local --profile vector up -d 起本机依赖。
- 模型调用（本地联调）：已改为 frp 模型网关直连，**不需要 SSH 隧道**：
  - 网关 https://***REMOVED***:31780（自签 HTTPS 证书，Java HttpClient 需 trust-all；现有 OpenAiCompatibleModelService/LocalHttpRerankService 已支持，新增客户端同样处理）
  - embedding /v1/embeddings（bge-m3 1024）；rerank /rerank（sidecar 未运行则本地 LocalLexical）；视觉 /v1/image-embeddings（qwen2.5-vl-embedding 512）
  - chat/vision 走 openai-compatible https://opencode.ai/zen/go/v1（deepseek-v4-flash / mimo-v2.5）；本地 .env.local 以仓库实际为准
- 生产：龙芯 /opt/aifix/current（systemd aifix.service）；部署流程：git archive frontend → 上传龙芯 /tmp → 解压 /home/vmuser/ruanjianbei-v2 → JAVA_HOME=/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.p01.ky11.loongarch64 mvn -DskipTests package → 建 /opt/aifix/releases/<ts>-<name>（backend jar + frontend dist 从 /home/vmuser/ruanjianbei-latest/ruanjianbei/frontend/dist 拷贝）→ chown aifix:aifix → ln -sfn 新目录 /opt/aifix/current → 改环境变量先备份 /opt/aifix/shared/aifix.env → systemctl restart aifix → 验证 /api/health UP。禁止清空/覆盖龙芯本地 Milvus 数据。
- 关键类：service/AgentOrchestratorService（createRun/startRunAsync/streamNewRun/streamExistingRun/initializeRun/executeRun/executeStep/dynamicPlan/fixedPlan/streamPersistedRun/buildFinalOutput；默认 Executor=ForkJoinPool.commonPool；SSE 事件 run/step_started/step_finished/confirmation_required/done/error，SseEmitter 60s）、service/AgentToolConfirmationService（createPendingConfirmation/confirm/reject；无原子更新锁）、agent/tool/AgentToolRegistry + 4 工具（knowledge_search/device_lookup/sop_lookup 只读，work_order_submit 写且 requiresConfirmation）、controller/AgentController、entity/AgentRun/AgentRunStep/AgentToolConfirmation。

【第 1 项：独立线程池】
- 新建专用 Executor（ThreadPoolTaskExecutor 或 Executors.newFixedThreadPool(4-8)，命名线程 agent-run-*，有界队列 + CallerRuns/Abort 拒绝策略），替换 AgentOrchestratorService 的 ForkJoinPool.commonPool()。
- 注意：QwenModelService 的流式执行线程池可能由另一个任务（D1）负责；若 D1 已完成，不要重复改；若 D1 未做且本任务先跑，可一并替换 QwenModelService 的 ForkJoinPool.commonPool() 并在汇报中说明。
- 验收：编译+测试通过；并发 10 个 Agent run 不阻塞其他并行流/接口。

【第 2 项：确认原子化 + 确认后续跑收尾】
- confirm/reject 用原子更新（UPDATE agent_tool_confirmations SET status=? WHERE confirmation_id=? AND status='WAITING_CONFIRMATION'，按受影响行数判赢），防并发重复提交工单。
- 确认执行成功后触发“收尾”：补全 run 的 outputJson/summary，run 状态转 SUCCEEDED/PARTIAL_SUCCESS；若确认后还有后续步骤则继续执行，或显式约束写工具必须是计划最后一步。
- 验收：并发 confirm 只执行一次写操作；确认后 run 有完整 output 且状态正确。

【第 3 项：SSE 与订阅优化】
- SseEmitter 超时从 60s 提高到可配置（默认 300s），加心跳（每 15s）；streamPersistedRun 轮询间隔可配置（默认 1000ms），终态 run 一次性回放后返回。
- 若改动量大可先只做“超时可配 + 心跳 + 终态快速回放”。
- 验收：长任务（>60s）不断开；重订阅无 DB 压力。

【第 4 项：动态规划健壮性 + 步骤上下文显式化 + 监控】
- dynamicPlan 解析：结构化输出/二次重试，JSON 提取更鲁棒，失败重试一次再降级 fixedPlan。
- 步骤间上下文：不用 findStringDeep 深挖 deviceModel，改为显式字段传递。
- 监控：AgentRun 耗时/成功统计日志（plan/每步/总耗时、状态）；确认记录 TTL（如 24h 未确认自动 CANCELLED）；每用户进行中 run 数限制（默认 3）。
- 验收：畸形 LLM 输出不崩可降级；日志可看每步耗时；并发限制生效。

【通用要求】每项：mvnw -DskipTests compile + 相关测试通过 → commit（refactor/fix/feat(backend)）→ push origin frontend → 汇报。不修改 .env.local 密钥；如需龙芯验证按部署流程先备份 aifix.env。
```

---

## 对话 4：后端对话优化（D1）——新对话

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（backend/ Spring Boot 3 + Java 17 + MyBatis-Plus + DashScope SDK）中，按顺序完成下列 6 项 AI 对话后端优化。只做这 6 项，不扩展范围；每完成一项：本地编译+相关测试通过后向我汇报，我确认后再继续下一项。

【项目上下文】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：Windows JDK24（JAVA_HOME=E:\Chromedownload\jdk-24.0.1）+ backend\mvnw.cmd compile/package；docker compose --env-file .env.local --profile vector up -d 可起本机依赖。
- 模型调用（本地联调）：frp 模型网关直连，**不需要 SSH 隧道**：
  - 网关 https://***REMOVED***:31780（自签 HTTPS 证书，Java HttpClient 需 trust-all；OpenAiCompatibleModelService 已支持，新增客户端同样处理）
  - embedding /v1/embeddings（bge-m3 1024）；rerank /rerank（sidecar 未运行则本地 LocalLexical）；视觉 /v1/image-embeddings（qwen2.5-vl-embedding 512）
  - chat/vision 走 openai-compatible https://opencode.ai/zen/go/v1（deepseek-v4-flash / mimo-v2.5）；本地 .env.local 以仓库实际为准（勿写死 127.0.0.1:28080/18081 等旧端点）
- 生产：龙芯 /opt/aifix/current（systemd aifix.service）；部署流程同对话 3（git archive → 上传 → mvn package → 新 release → ln -sfn current → 改 env 先备份 → restart → /api/health UP）。生产仍本机直连（18080/18081/18082），与本地网关不同。禁止清空/覆盖龙芯本地 Milvus 数据。
- 关键类：service/RagOrchestratorService（streamChat/chat/retrieve/buildPrompt/extractImageInsights/classifyIntent）、service/model/QwenModelService（doStreamChat/executeChat/streamModelResponse；默认 Executor=ForkJoinPool.commonPool；SseEmitter 超时=模型超时）、service/model/ConversationContextService（MAX_HISTORY_MESSAGES=10 固定；startTurn/completeTurn/loadRecentMessages）、service/IntentClassificationService（规则优先+模型，无缓存）、controller/AiController、ChatController、dto/ChatGenerationOptions。

【第 1 项：真实流式完善（先做，契约优先）】
- SseEmitter 超时改为可配置（默认 300s），加心跳（每 15s 发 comment）；事件名保持 session/message/done/error 不变（前端依赖）。
- 流式内容增量持久化：startTurn 已建 assistant 占位消息，改为流式过程中定期/断线时把已生成内容落库；completeTurn 语义保留。
- 验收：>60s 长回答不断线；断线后重查会话能看到已生成部分；事件名兼容。

【第 2 项：独立线程池】
- 为 QwenModelService 流式执行新建专用线程池（chat-stream-*，固定 4-8，有界队列+拒绝策略），替换 ForkJoinPool.commonPool()。
- 注意：Agent 优化（对话3）也可能改线程池；若 C 已完成 QwenModelService 线程池，本项跳过并说明。
- 验收：并发多个流式对话不阻塞并行流/其他接口。

【第 3 项：意图分类优化】
- 保持规则优先；模型意图分类增加结果缓存（Redis，key=规范化 query，TTL 可配）与开关；可选“纯 RAG 模式”配置（跳过模型意图分类，未命中规则直接走 RAG）。
- 验收：重复问法不再重复调模型；意图语义不变；开关默认不改变现有行为。

【第 4 项：历史上下文 token 预算】
- ConversationContextService 由固定 10 条改为按 token 预算（默认约 3000 tokens）从最近历史回填（保留 system + 当前 prompt），可配置；保证 role 顺序正确。
- 验收：长会话不超模型上下文；短会话行为不变。

【第 5 项：现场图片识别并发 + 缓存】
- extractImageInsights 并行识别（CompletableFuture + 并发上限 4），同图（URL hash）结果缓存（Redis，TTL 1h）；失败仍降级为空不阻断。
- 验收：多图请求耗时为单张量级；重复图不重复调用云视觉。

【第 6 项：错误重试统一 + 可观测】
- 流式/非流式共用重试策略（maxRetries 可配、退避）；错误脱敏（密钥/手机/邮箱）后进日志与 SSE error 事件。
- 每轮对话结构化日志：conversationId、intent、模型、耗时、检索是否命中（不含正文与密钥）。
- 验收：日志可看每轮耗时与意图；重试生效且不重复落库。

【通用要求】每项：mvnw -DskipTests compile + 相关测试通过 → commit（refactor/fix/feat(backend)）→ push origin frontend → 汇报。不修改 .env.local 密钥；如需龙芯验证按部署流程先备份 aifix.env。
```

---

## 对话 5：前端对话界面收尾（D2 剩余 3 项）——新对话

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（frontend/ Vue3 + TypeScript + Element Plus）中，完成对话界面剩余 3 项优化（主体已完成：真流式、附件 imageUrls、Markdown、反馈、加载轮播均已在）。只做这 3 项，不扩展范围；每完成一项：npm run build 通过后向我汇报。

【项目上下文】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：cd frontend && npm ci --no-audit --no-fund && npm run dev（或 VITE_API_BASE_URL=/api VITE_USE_MOCK=false npm run build）；后端本地 18080（docker compose --env-file .env.local --profile vector up -d）。模型调用走 frp 网关直连（https://***REMOVED***:31780），不需要 SSH 隧道。
- 主对话入口：src/components/user/WorkbenchCopilot.vue（真流式 streamChatRequest；已有复制/附件上传/Markdown/反馈/引用跳转/自动滚动；历史仍 localStorage）。
- 已知旧视图（零引用，可删）：src/views/ChatView.vue、AuditView.vue、DashboardView.vue、KnowledgeView.vue、MultimodalSearchView.vue、WorkflowView.vue、WorkOrdersView.vue（删除前逐个 grep 确认零引用）。
- 知识库页：src/views/user/UserKnowledgeCompleteView.vue 内嵌 legacy 聊天（legacy JS 驱动，有语音/附件按钮）与 Copilot 重复。
- 后端已有 chat_sessions/chat_messages（会话与消息表）；若缺“会话列表/历史/重命名/删除”接口，可新增简单后端接口（在 backend/ 补，并 push）。

【第 1 项：服务端会话管理】
- 会话列表（新建/重命名/删除）+ 服务端历史恢复；localStorage 仅作离线回退；进入会话加载历史消息。
- 验收：刷新/换浏览器能恢复会话与历史；列表可管理。

【第 2 项：死代码清理 + 对话入口收敛】
- 决策并执行：知识库页内嵌 legacy 聊天去留（建议移除聊天区块，保留检索/管理，问答跳转工作台 Copilot；或把 Copilot 抽成共享组件复用）。
- 删除零引用的 ChatView.vue 等旧视图（grep 确认后删）。
- 验收：路由/构建无死引用；只剩一个主对话入口；npm run build 通过。

【第 3 项：legacy 死按钮处理】
- 知识库页 legacy 的语音输入/附件按钮：实现可用或移除，不得留死按钮。
- 验收：页面无功能性死按钮。

【通用要求】每项：npm run build 通过 → commit（feat/fix(前端)）→ push origin frontend → 汇报。不引入未授权的大依赖；样式沿用现有 design tokens。
```