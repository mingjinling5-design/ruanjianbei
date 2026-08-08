# AI 对话优化 Goal 提示词（2026-08-08，D2 已按二次审计更正）

> 拆分为 D1（后端对话链路）与 D2（前端对话界面），均为自包含提示词，直接粘贴到新对话。
> 本文件仅本地提交，未推送。

## 二次审计更正（重要）

- ✅ **真流式已存在**：工作台 Copilot（`WorkbenchCopilot.vue`）使用 `api.streamChat` → `streamChatRequest`（fetch + ReadableStream + SSE 解析，事件 session/message/done/error，支持 AbortController、onDelta 增量渲染、引用/图片合并）。legacy `api-interface.js` 也有相同 `streamChat`。
- ⚠️ 之前审计误把**死代码 `ChatView.vue`**（非流式 api.chat + setInterval 模拟打字、上传按钮无 @click、大量洗数据正则）当作“当前对话界面”。`ChatView.vue` 全仓库无引用（无路由/无 import），与 `AuditView/DashboardView/KnowledgeView/MultimodalSearchView` 等同属旧版遗留视图。
- 因此 D2 目标从“做真流式”改为“**在已存在的真流式上做健壮性/能力补全**”。

## 并行关系结论

| 对话 | 内容 | 可与谁并行 | 不可与谁并行 |
|---|---|---|---|
| 对话1 (A) | 文档处理优化 | D1、D2 | C（保守） |
| 对话2 (B) | 图片向量检索 | C、D1 | **D2**（共享前端 api/types） |
| 对话3 (C) | Agent 优化 | A、B、D2 | **D1**（都改 QwenModelService/线程池/SSE） |
| 对话4 (D1) | 后端对话优化 | A、B、D2* | **C** |
| 对话5 (D2) | 前端对话界面 | A、C | **B** |

*D2 与 D1 可并行但必须遵守契约：SSE 事件名固定 `session/message/done/error`。
所有并行对话都推 `frontend`，push 前必须 `git fetch && git pull --rebase origin frontend`。

---

## 提示词 D1（新对话 4：后端对话链路优化）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（backend/ Spring Boot 3 + Java 17 + MyBatis-Plus + DashScope SDK）中，按顺序完成下列 6 项 AI 对话后端优化。只做这 6 项，不扩展范围；每完成一项：本地编译+相关测试通过后向我汇报，我确认后再继续下一项。

【项目上下文】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：Windows JDK24（JAVA_HOME=E:\Chromedownload\jdk-24.0.1）+ backend\mvnw.cmd compile/package；docker compose --env-file .env.local --profile vector up -d 可起本机依赖；chat/vision 走 qwen 云端（需 DASHSCOPE_API_KEY，.env.local 已有）。
- 生产：龙芯 /opt/aifix/current（systemd aifix.service）；部署流程：git archive frontend → 上传龙芯 /tmp → 解压 /home/vmuser/ruanjianbei-v2 → JAVA_HOME=/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.p01.ky11.loongarch64 mvn -DskipTests package → 建 /opt/aifix/releases/<ts>-<name>（backend jar + frontend dist 从 /home/vmuser/ruanjianbei-latest/ruanjianbei/frontend/dist 拷贝）→ chown aifix:aifix → ln -sfn 新目录 /opt/aifix/current → 改环境变量先备份 /opt/aifix/shared/aifix.env → systemctl restart aifix → 验证 /api/health UP。禁止清空/覆盖龙芯本地 Milvus 数据。
- 关键类：service/RagOrchestratorService（streamChat/chat/retrieve/buildPrompt/extractImageInsights/classifyIntent）、service/model/QwenModelService（doStreamChat/executeChat/streamModelResponse；默认 Executor=ForkJoinPool.commonPool；SseEmitter 超时=模型超时）、service/model/ConversationContextService（MAX_HISTORY_MESSAGES=10 固定；startTurn/completeTurn/loadRecentMessages）、service/IntentClassificationService（规则优先+模型）、controller/AiController、ChatController、dto/ChatGenerationOptions。

【第 1 项：真实流式完善（先做，契约优先）】
- SseEmitter 超时改为可配置（默认 300s），加心跳（每 15s 发 comment）；事件名保持 session/message/done/error 不变（前端 D2 依赖）。
- 流式内容增量持久化：startTurn 已建 assistant 占位消息，改为流式过程中定期/断线时把已生成内容落库（避免断线丢整段）；completeTurn 语义保留。
- 验收：>60s 长回答不断线；断线后重查会话能看到已生成部分；事件名兼容。

【第 2 项：独立线程池】
- 为 QwenModelService 流式执行新建专用线程池（如 chat-stream-*，固定 4-8，有界队列+拒绝策略），替换 ForkJoinPool.commonPool()。不要改 AgentOrchestratorService 的线程池（Agent 优化在另一个任务负责，避免冲突）。
- 验收：并发多个流式对话不阻塞并行流/其他接口。

【第 3 项：意图分类优化】
- 保持规则优先；模型意图分类增加结果缓存（Redis，key=规范化 query，TTL 可配）与开关；可选“纯 RAG 模式”配置（跳过模型意图分类，未命中规则直接走 RAG）。
- 验收：重复问法不再重复调模型；意图语义不变；开关默认不改变现有行为。

【第 4 项：历史上下文 token 预算】
- ConversationContextService 由固定 10 条改为按 token 预算（默认约 3000 tokens）从最近历史回填（保留 system + 当前 prompt），并提供可配置项；保证 role 顺序正确。
- 验收：长会话不超模型上下文；短会话行为不变。

【第 5 项：现场图片识别并发 + 缓存】
- extractImageInsights 并行识别（CompletableFuture + 并发上限 4），同图（URL hash）结果缓存（Redis，TTL 1h）；失败仍降级为空不阻断。
- 验收：多图请求耗时为单张量级；重复图不重复调用云视觉。

【第 6 项：错误重试统一 + 可观测】
- 流式/非流式共用重试策略（maxRetries 可配、退避）；错误信息脱敏（密钥/手机/邮箱）后进日志与 SSE error 事件。
- 每轮对话记录结构化日志：conversationId、intent、模型、耗时、检索是否命中（不含正文全文与密钥）。
- 验收：日志可看到每轮耗时与意图；重试生效且不重复落库。

【通用要求】每项：mvnw -DskipTests compile + 相关测试通过 → commit（refactor/fix/feat(backend)）→ push origin frontend → 汇报。不修改 .env.local 密钥；如需龙芯验证按部署流程先备份 aifix.env。
```

---

## 提示词 D2（新对话 5：前端对话界面优化，二次审计版）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（frontend/ Vue3 + TypeScript + Element Plus）中，按顺序完成下列 7 项对话界面优化。只做这 7 项，不扩展范围；每完成一项：npm run build 通过后向我汇报，我确认后再继续下一项。

【项目上下文与现状（已二次审计，代码为准）】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：cd frontend && npm ci --no-audit --no-fund && npm run dev（或 VITE_API_BASE_URL=/api VITE_USE_MOCK=false npm run build）；后端本地 8080/18080（docker compose --env-file .env.local --profile vector up -d，或连龙芯后端经 SSH 隧道：ssh -N -L 8080:127.0.0.1:8080 -L 18080:127.0.0.1:18080 -L 18081:127.0.0.1:18081 -p ***REMOVED*** root@***REMOVED***）。
- 主对话入口：src/components/user/WorkbenchCopilot.vue（工作台 Copilot）。
  - ✅ 已是真实流式：src/api/modules.ts 的 streamChatRequest（fetch+ReadableStream+SSE 解析，事件 session/message/done/error，AbortController，onDelta 增量渲染，引用/图片合并）；legacy src/legacy/scripts/api-interface.js 也有同款 streamChat。
  - ✅ 已具备：复制答案、附件上传（uploadAttachment）、客户端历史（localStorage：aifix:workbench-copilot:history）、引用展示与跳转（openReference→dispatchWorkspaceRoute）、设备上下文/相关工单/相关手册引导、自动滚动。
- 真实缺口（本次要做的）：
  1) 附件/图片**未作为视觉输入**：ChatRequest（src/types）无 imageUrls 字段，streamChatRequest 请求体也不传 imageUrls；后端 /api/ai/chat 已支持 imageUrls（vision 识别），前端未打通。
  2) 会话历史仅 localStorage，无服务端会话列表/恢复（后端有 chat_sessions/chat_messages，缺接口则补）。
  3) 无“停止生成”按钮（有 abort 能力无 UI）、无重新生成、无点赞/踩反馈（后端 ai_feedbacks）。
  4) 无 Markdown/代码块渲染（当前纯文本，若保持纯文本风格可跳过此项）。
- 死代码/重复（可清理）：
  - src/views/ChatView.vue 全仓库无引用（无路由/无 import），与 AuditView/DashboardView/KnowledgeView/MultimodalSearchView/WorkflowView/WorkOrdersView 等同属旧版遗留视图；先确认引用再删。
  - 知识库页 UserKnowledgeCompleteView.vue 内嵌 legacy 聊天与 Copilot 功能重叠（legacy JS 驱动，还有语音/附件按钮），需决策去留（建议移除内嵌聊天，跳转/复用 Copilot；语音按钮要么实现要么移除）。

【第 1 项：流式健壮性与体验（在已有真流式上完善）】
- 保留 streamChatRequest 的事件契约；优化：SSE 断线/超时给出友好提示与一键重试；onDelta 高频渲染用 requestAnimationFrame 节流；abort 后清理状态与 reader；done 后统一收尾（references/images/answer）。
- 增加“停止生成”按钮（abort）与“重新生成”（重发上一问并替换该回复）。
- 验收：流式逐字渲染流畅；停止/重生成可用；断线有提示可重试。

【第 2 项：图片/附件作为视觉输入】
- ChatRequest 增加 imageUrls（string[]）；streamChatRequest 请求体携带 imageUrls；WorkbenchCopilot 把已上传附件（图片类）转 URL 传入；输入区显示已选图片缩略图与删除；后端 vision 识别失败时给出降级提示不阻断回答。
- 验收：发图后后端收到 imageUrls 并返回基于图片的回答/引用。

【第 3 项：会话管理 + 服务端历史】
- 会话列表（新建/重命名/删除，后端 chat_sessions/chat_messages，缺接口则补简单接口）；进入会话加载服务端历史；localStorage 仅作离线回退。
- 验收：刷新/换浏览器能恢复会话与历史；列表可管理。

【第 4 项：消息操作补全】
- 复制（已有，保留）、重新生成、失败重试、停止（并入第 1 项）、点赞/踩反馈（接入 ai_feedbacks 或补接口）。
- 验收：操作可用且不产生重复会话记录。

【第 5 项：渲染与体验】
- Markdown/代码块渲染（如 marked + highlight.js，需 XSS 过滤）——若产品决定保持纯文本则跳过并在汇报中说明；长列表懒加载/虚拟化（如需要）；输入区回车发送（Shift+Enter 换行，检查现有 textarea 行为）；流式光标。
- 验收：长对话不卡顿；回车/粘贴行为正确。

【第 6 项：对话入口收敛 + 死代码清理】
- 决策并执行：知识库页内嵌 legacy 聊天去留（建议：移除聊天区块，保留检索/管理，问答跳转工作台 Copilot；或把 Copilot 抽成共享组件复用）。
- 删除无引用的 ChatView.vue（及确认无引用的 AuditView/DashboardView/KnowledgeView/MultimodalSearchView/WorkflowView/WorkOrdersView 等旧视图，删除前用 grep 确认零引用）。
- 验收：路由/构建无死引用；npm run build 通过；只剩一个主对话入口。

【第 7 项：legacy 语音/附件按钮处理】
- 知识库页 legacy 的语音输入与附件按钮：实现可用或移除，不得留“死按钮”。
- 验收：页面无功能性死按钮。

【通用要求】每项：npm run build 通过 → commit（feat/fix(前端)）→ push origin frontend → 汇报。不引入未授权的大依赖；样式沿用现有 design tokens。
```