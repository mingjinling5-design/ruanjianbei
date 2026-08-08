# AI 对话 / 对话界面 / 知识库检索 审计报告（2026-08-08）

> 状态：只审计，未修改代码。本文件仅本地提交，未推送，等待统一推送。

## 一、AI 对话（后端）审计

现状链路：`RagOrchestratorService.streamChat/chat` → 意图分类（规则优先，未命中调 LLM）→ GREETING/IRRELEVANT/直连/RAG 四分支 → RAG 分支 `retrieve()` → `buildPrompt()` 拼证据 → `QwenModelService.streamChat/chat`（DashScope）→ `ConversationContextService`（每会话最近 10 条历史 + system prompt）→ 持久化 chat_session/chat_message + 元数据。

### 🔴 高优先级
1. 一次问答串行多次 LLM 调用：意图分类 1 次 + 回答 1 次（+ 现场图片每张 1 次视觉）。→ 规则命中已跳过模型；未命中可考虑“意图+生成合并”或常见问法缓存。
2. SSE 超时=模型超时（默认 60s）：长回答会断开；无心跳；断线后已生成内容未增量保存（completeTurn 在流结束后整段落库）。→ 超时/心跳可配、增量持久化。
3. 流式/非流式两套逻辑并存，且都用 ForkJoinPool.commonPool()（与 Agent 相同问题）→ 独立线程池。

### 🟡 中优先级
4. 历史固定 10 条、无 token 预算 → 按 token 预算裁剪（保留最近 + 关键证据优先）。
5. 现场图片识别串行、无缓存 → 并发识别 + 同图 hash 缓存。
6. 错误重试策略不一致（非流式有 maxRetries，流式直接失败）→ 统一重试/退避。
7. 无对话级可观测性（每轮耗时/模型/检索命中埋点）。

## 二、对话界面（前端 ChatView.vue）审计

### 🔴 高优先级
1. 假流式：调用非流式 api.chat() 拿全文，再用 setInterval(22ms) 逐字模拟打字；后端真实 SSE 流式接口未使用。→ 改 fetch/EventSource 消费 /api/ai/chat/stream，真增量渲染并支持停止（abort）。
2. 上传图片按钮无 @click（死按钮）；后端已支持 imageUrls 但前端未接。→ 接上传并随消息发送。
3. 大量洗数据正则在前端（cleanMessageContent/compactLegacyDiagnostic）→ 后端应保证输出格式，前端只做展示。

### 🟡 中优先级
4. 历史只有 localStorage（最近 30 条），后端有 chat_messages 但 UI 不加载、无会话列表/新建/重命名/删除。
5. 无消息操作：复制、重新生成、停止、失败重试、反馈（后端有 ai_feedbacks）。
6. “查看原文”是占位（buildReferenceViewerUrl 固定返回 /user）。
7. 无 Markdown 渲染、无自动滚动锚定、长列表无虚拟化；无回车发送。

## 三、知识库检索审计

现状：多路召回——向量（文本+图片描述）+ 关键词（MySQL LIKE，候选≤300、SQL 词≤24）+ 精确（型号/扭矩正则）+ 知识图谱（规则）→ RRF(k=60) 融合 + 语义去重 + 本地 rerank（bge-reranker）/词法降级 + 置信度阈值（云端 0.35/本地 0.08）+ 技术约束过滤 + 图片↔文本双向关联。整体设计完整、降级健全。

### 🔴 高优先级
1. 关键词检索用 MySQL LIKE，无全文索引，大表全表扫描风险 → FULLTEXT(ngram) 或 ES；短期先加索引与 EXPLAIN 验证。
2. 单次检索 10+ 次 SQL（向量、关键词、精确、图、findImagesByChunk/findTextByImage 回查）→ 批量 IN 查询、关联结果合并加载、进程内缓存。

### 🟡 中优先级
3. 无检索缓存（同设备型号高频 query 重复全链路）→ Redis 缓存（key 含 query/deviceId/filter/topK，TTL + 文档更新失效）。
4. RRF 只按排名、精确命中固定 boost 1.3、阈值硬编码 → 可配置化 + 归一化分数加权。
5. 图片↔文本关联 N+1 → 批量。
6. 无检索埋点（耗时/召回/rerank 分布）→ Metrics/日志。
7. embedding 模型一致性：换模型必须重灌（当前集合为空是窗口期）；关键词提取应使用原始 query，避免拼接设备型号/图片信息后的噪声。