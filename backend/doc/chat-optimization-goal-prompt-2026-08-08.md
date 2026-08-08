# AI 对话优化 Goal 提示词（2026-08-08）

> 拆分为 D1（后端对话链路）与 D2（前端对话界面），均为自包含提示词，直接粘贴到新对话。
> 本文件仅本地提交，未推送。

## 并行关系结论

| 对话 | 内容 | 可与谁并行 | 不可与谁并行 |
|---|---|---|---|
| 对话1 (A) | 文档处理优化 | D1、D2 | C（冲突面小，但保守起见串行） |
| 对话2 (B) | 图片向量检索 | C、D1 | **D2**（共享前端 api/types） |
| 对话3 (C) | Agent 优化 | A、B、D2 | **D1**（都改 QwenModelService/线程池/SSE） |
| 对话4 (D1) | 后端对话优化 | A、B、D2* | **C** |
| 对话5 (D2) | 前端对话界面 | A、C | **B** |

*D2 建议在 D1 之后或与 D1 并行但双方遵守契约：SSE 事件名固定 `session/message/done/error`。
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

## 提示词 D2（新对话 5：前端对话界面优化）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（frontend/ Vue3 + TypeScript + Element Plus）中，按顺序完成下列 7 项对话界面优化。只做这 7 项，不扩展范围；每完成一项：npm run build 通过后向我汇报，我确认后再继续下一项。

【项目上下文】
- 分支 frontend（云端已同步；commit 到 frontend 并 push origin frontend，push 前 pull --rebase）。
- 本地开发：cd frontend && npm ci --no-audit --no-fund && npm run dev（或 VITE_API_BASE_URL=/api VITE_USE_MOCK=false npm run build）；后端本地 8080/18080（docker compose --env-file .env.local --profile vector up -d，或连龙芯后端经 SSH 隧道：ssh -N -L 8080:127.0.0.1:8080 -L 18080:127.0.0.1:18080 -L 18081:127.0.0.1:18081 -p ***REMOVED*** root@***REMOVED***）。
- 关键文件：src/views/ChatView.vue（当前假流式：api.chat() 拿全文 + setInterval 22ms 模拟打字；上传按钮无 @click；大量前端洗数据正则 cleanMessageContent/compactLegacyDiagnostic；历史仅 localStorage 30 条；buildReferenceViewerUrl 固定返回 /user）、src/api/modules（api.chat 等）、src/types（ChatReferenceEvidence/ChatImageEvidence）、src/utils/authenticatedAsset.ts。
- 后端现有 SSE 接口：POST /api/ai/chat/stream（事件名 session/message/done/error，见后端 D1，未完成前事件名不变）。

【第 1 项：真实流式】
- 新增 api.chatStream：用 fetch + ReadableStream（或 EventSource 兼容封装）消费 /api/ai/chat/stream；message 事件增量追加到当前回复；session 事件初始化会话/引用，done 事件收尾（references/images/完整 answer）。
- 支持“停止生成”：AbortController 中止 fetch，状态复位。
- 后端不可用时回退现有 api.chat 非流式（保留降级）。
- 验收：文字逐 token 出现（非定时器模拟）；停止立即生效；引用在完成时展示。

【第 2 项：上传图片接线】
- 上传按钮实现真实逻辑：选择图片（限制类型/大小）→ 转 data URL 或经上传接口拿 URL → 随消息发送 imageUrls；输入区显示已选图片缩略图与删除按钮；与文字一起发送。
- 验收：发图后后端能收到 imageUrls，回复中引用/图片正常。

【第 3 项：移除前端洗数据正则】
- 删除 cleanMessageContent/compactLegacyDiagnostic 的清洗（仅保留基本 trim/换行），改为后端保证格式；若后端 D1 未完成，可保留一个开关（默认关）。
- 验收：模型输出直接渲染无明显脏格式。

【第 4 项：会话管理 + 服务端历史】
- 会话列表（新建/重命名/删除，后端已有 chat_sessions/chat_messages；若缺接口则新增简单后端接口）；进入会话加载服务端历史消息；localStorage 仅作离线回退。
- 验收：刷新/换浏览器能恢复会话与历史。

【第 5 项：消息操作】
- 复制、重新生成（重发上一问并替换该回复）、失败重试、停止（并入第1项）、反馈（点赞/踩，接入现有 ai_feedbacks 或后端补接口）。
- 验收：操作可用且不产生重复会话记录。

【第 6 项：查看原文跳转】
- buildReferenceViewerUrl 由占位 /user 改为真实文档查看器路由（携带 documentId/page/chunkId/imageId）；打开后定位到对应页/片段。
- 验收：点击引用卡片“查看原文”能打开正确文档页。

【第 7 项：渲染与体验】
- Markdown/代码块渲染（如 marked + highlight.js，需 XSS 过滤）；自动滚动到最新消息；长列表虚拟化或分页；回车发送（Shift+Enter 换行）；输入中禁用发送；流式光标。
- 验收：长对话不卡顿；粘贴多行/回车行为正确。

【通用要求】每项：npm run build 通过 → commit（feat/fix(前端)）→ push origin frontend → 汇报。不引入未授权的大依赖；样式沿用现有 design tokens。
```