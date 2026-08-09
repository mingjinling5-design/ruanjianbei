# Chat Copilot 前端修复 Goal 提示词（2026-08-08）

> 用途：在新对话中粘贴执行。配套审计结论见当时会话（gemini 审计 chat 前端，10/13 条属实）。
> 目标：修复 WorkbenchCopilot.vue 的 4 类问题：附件未接入对话、无 Markdown 渲染、无 👍👎 反馈、无加载阶段提示，外加健壮性小修。
> 执行节奏：**每期完成构建/验证后汇报，我确认后再进入下一期**；只改前端，禁止改后端代码。

## 提示词（直接粘贴到新对话）

```text
【任务】在仓库 D:\Java\Javaproject\ruanjianbei（frontend/ Vue 3 + TypeScript + Element Plus + Pinia）中，按 4 期完成 Chat Copilot 前端修复。只做本提示词范围，不扩展；每期 npm run build 通过后汇报，我确认后再继续下一期。先探索只读，不要修改。

【关键背景（审计结论，直接采用）】
- 目标文件：frontend/src/components/user/WorkbenchCopilot.vue（832 行，UI+API+localStorage 混合的巨石组件，本次只做功能修复不做重构）；frontend/src/views/ChatView.vue（654 行，另一 chat 页，仅 Markdown 渲染期顺带处理）。
- 现状事实：
  * 消息渲染为纯文本插值（WorkbenchCopilot.vue:82/99 `{{ message.content }}`、ChatView.vue:21 `{{ cleanMessageContent(msg.content) }}`），无 Markdown 渲染。
  * ChatView.vue:125 `cleanMessageContent` 只清理后端 RAG 占位符（`[TXT-...]`、`{IMG:...}`、'依据/参考图片' 段落等）——**没有过滤 Markdown 语法，保留它不要删**。
  * 附件上传：modules.ts:152 `uploadAttachment: POST /attachments/upload`；WorkbenchCopilot.vue:550-561 `selectFiles` 上传后记 backendId，附件 status 为 'uploading'/'ready'/'error'。
  * 发送：WorkbenchCopilot.vue:468-548 `sendMessage`；487-494 调 `api.streamChat({message, conversationId, deviceId, deviceName, deviceModel, workOrderId})`——**请求体没有附件参数**；473 行 `readyAttachments` 只取 ready 附件，uploading 附件被静默跳过。
  * canSend：279 行 `!streaming && (draft.trim() || attachments.some(status==='ready'))`——有文本时即使附件还在 uploading 也可发送（竞态）。
  * 前端 API 层：modules.ts:537-561 `streamChatRequest` 请求体为 `{conversationId, prompt, deviceId, useKnowledge: true}`——**没有 imageUrls**；后端 ChatRequest 已支持 `imageUrls: string[]`（后端代码已实现，无需改后端）。
  * 反馈：后端 `POST /api/ai/feedback` 已就绪，请求体 AiFeedbackSubmitRequest：{conversationId?, messageId?, deviceId?, questionText(必填), originalAnswer?, correctedAnswer(必填), feedbackType?(FACT_ERROR/SOURCE_ERROR/STEP_MISSING/SAFETY_RISK/FORMAT_ISSUE/RETRIEVAL_MISS/OTHER), severity?(LOW/MEDIUM/HIGH/CRITICAL), tags?[], expectedSources?[]}。
  * loading 提示：WorkbenchCopilot.vue:87 静态文案'正在检索与分析'、96-98 `copilot-thinking` 打字机；无阶段轮播。
  * 答案操作：100-103 行只有'复制/查看工单'，无 👍👎。
  * 引用：90-95 `copilot-source-strip` 文档级按钮列表（openReference 跳转 PDF），无内联引用（内联引用需后端配合，本次不做）。
  * deviceKey：305-307 行无 id 时降级 displayName（同名设备 key 冲突风险）；v-for 在 26/53 行。
  * 多标签同步：682-696 watch 写 localStorage，无 window 'storage' 监听。
  * onReferenceWorkOrder：331-332 行 `(event as CustomEvent<{order?: DataRow}>).detail` 强制断言无 instanceof 检查。
  * 依赖：package.json 无 marked/dompurify（需要新增）；已有 pinia。
- 前端纪律（AGENTS.md）：修改 JS/TS 后用 node --check 或构建验证；前端有 mock 分支（VITE_USE_MOCK 时走 mockApi），改动 modules.ts 后 mock 分支不需要同步（mock 数据不变）。

【第 1 期：附件接入对话 + 竞态修复（P0）】
1. frontend/src/types/index.ts：ChatRequest 增加 `imageUrls?: string[]`。
2. frontend/src/api/modules.ts：streamChatRequest 请求体增加 `imageUrls: data.imageUrls ?? []`。
3. WorkbenchCopilot.vue sendMessage：图片附件（文件名匹配 image/* 或 type 为图片）取上传返回的图片 URL 组装 imageUrls 传入 streamChat；非图片附件（PDF/doc 等）不传 imageUrls，界面给出提示（如'文档附件暂不支持对话分析'）；uploading 附件不得被静默丢弃。
4. canSend 改为：`!streaming && (Boolean(draft.trim()) || attachments.value.length === 0 || attachments.value.every(a => a.status === 'ready'))`——有附件时必须全部上传完成才能发送。
5. 验收：上传图片后可随消息发送且后端收到 imageUrls（后端日志出现 vision 调用即可佐证）；附件 uploading 时发送按钮禁用；构建通过。
6. 汇报后我确认再进第 2 期。

【第 2 期：Markdown 渲染（P0，含安全）】
1. 新增依赖：marked + dompurify（+ 对应 @types 包），package.json 与 lock 文件一起更新。
2. 新建 frontend/src/utils/markdown.ts：`renderMarkdown(text)` = DOMPurify.sanitize(marked.parse(text))（sanitize 默认配置即可）；导出供组件使用。
3. WorkbenchCopilot.vue 99 行与 ChatView.vue 21 行改为 v-html 渲染（保留 ChatView 的 cleanMessageContent 先清理占位符再走 markdown）；在组件样式补充 pre/code/ul/ol/strong/blockquote 等样式（scoped 内）。
4. 安全验证：回答含 `<script>` 标签时被剥离不执行；**加粗/列表/代码块**渲染正常；原有占位符清理（[TXT-]/{IMG:}/依据段落）仍生效。
5. 汇报后我确认再进第 3 期。

【第 3 期：👍👎 反馈闭环（P1，后端接口已就绪，只改前端）】
1. modules.ts 增加 submitAiFeedback（POST /api/ai/feedback，请求体见背景契约）。
2. WorkbenchCopilot.vue 答案操作区（copilot-answer-actions）增加 👍/👎 按钮：
   - 👍：直接提交（feedbackType=OTHER、severity=MEDIUM、correctedAnswer 兜底填 originalAnswer、携带 conversationId/messageId/deviceId/questionText/originalAnswer）。
   - 👎：弹窗收集（反馈类型单选：FACT_ERROR/SOURCE_ERROR/STEP_MISSING/SAFETY_RISK/FORMAT_ISSUE/RETRIEVAL_MISS/OTHER；可选修正文本），correctedAnswer 为空时兜底填 originalAnswer。
   - 提交成功后按钮置灰（已反馈），失败提示但不阻断。
3. 验收：点赞/点踩后 MySQL ai_feedbacks 表新增记录（docker exec aifix-mysql 查询验证）；构建通过。
4. 汇报后我确认再进第 4 期。

【第 4 期：加载阶段轮播 + 健壮性小修（P2/P3）】
1. 加载轮播：WorkbenchCopilot.vue loading 期间轮播文案数组 ['正在搜索设备台账…','正在匹配历史工单…','正在阅读维修手册…']，每 2 秒切换；onDelta 首个内容到达后停止轮播、显示回答。
2. deviceKey：v-for 的 :key 追加索引（如 deviceKey(device) + '-' + index）消除冲突。
3. 多标签同步：onMounted 增加 window.addEventListener('storage', ...) 重读 messages/historyRecords/referencedOrder/selectedDeviceId。
4. onReferenceWorkOrder：先 instanceof CustomEvent 校验再读 detail，异常时静默返回。
5. 验收：loading 文案轮播可见；两个同型号无 id 设备不报 Duplicate keys 警告（可构造测试数据验证或代码审查）；跨标签页发送消息后另一标签页同步；构建通过。

【通用要求】
- 只改前端（frontend/ 下文件），**禁止改后端任何文件**（当前有其他 agent 在并行修改后端 HybridRetrievalService/RagOrchestratorService，工作区有它们的未提交改动，不要触碰、不要 git add 它们的文件）。
- commit 前：git status 确认只暂存自己的文件；git fetch && git pull --rebase origin frontend（若因他人未提交改动导致 rebase 失败，直接跳过 rebase 正常 push 即可）；push origin frontend。
- 每期验证需真实跑通：本地 docker 后端已运行（http://127.0.0.1:18080），前端 npm run dev 或构建产物联调；模型链路（embedding/rerank 走 https://***REMOVED***:31780 网关、chat/vision 走 opencode.ai）已就绪，不用动。
- 任何与上述背景不符的发现（如后端 ChatRequest 实际不支持 imageUrls、反馈接口字段变更），先停下汇报，不自行绕道。
```

## 使用说明

- 粘贴到新对话直接执行；建议工作区设为 `D:\Java\Javaproject\ruanjianbei`。
- 第 1 期（附件）是唯一的功能缺陷修复，第 2 期（Markdown）直接影响阅读体验，建议前两期连续执行。
- 前端构建命令：`cd frontend && npm ci --no-audit --no-fund && npm run build`（或 `npm run dev` 联调）。
