# 提示词：接入小米 MiMo v2.5 Pro 作为 Chat Provider（混合模型架构）

```
先阅读以下文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md （避坑指南与微观契约）
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md （架构规范与技术栈约束）
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md （当前进度）

## 任务：接入 MiMo v2.5 Pro 作为 Chat Provider（混合模型架构）

### 背景

当前项目所有大模型调用都绑定在阿里云 DashScope / 通义千问上。需要将 **chat（对话/planning/summary）** 能力切换为小米 MiMo v2.5 Pro，同时 **embedding 和 rerank 继续使用 DashScope**（MiMo 不支持这两项能力）。

### 当前架构

项目有 3 条模型调用通道，均已通过接口抽象：

| 通道 | 接口 | 当前实现 | 耦合程度 |
|---|---|---|---|
| 对话 | `LanguageModelService` | `QwenModelService`（DashScope SDK） | **核心耦合** — 21 个 DashScope SDK import |
| Embedding | `EmbeddingModelService` | `QwenModelService`（DashScope SDK `TextEmbedding`） | 保持不变 |
| Rerank | `RerankService` | `QwenRerankService`（HttpClient + DashScope REST） | 保持不变 |

消费 `LanguageModelService` 接口的业务 Service（**无需修改**）：
- `AgentOrchestratorService` — Agent 动态规划
- `RagOrchestratorService` — RAG 问答
- `SopService` — SOP 指南生成
- `WorkOrderService` — 工单摘要
- `ConversationContextService` — 会话上下文

配置层已有的 provider 路由机制：
- `AiProperties`（`aifix.ai.*`）— 按 capability 分 provider 路由
- `AiCapabilityConfig` — Bean 工厂，按 `provider` 字符串创建不同实现
- `QwenProperties`（`aifix.qwen.*`）— 旧配置兼容层

### 关键文件清单（必须阅读）

1. **`src/main/java/com/it/g/aifix/service/model/LanguageModelService.java`** — 对话接口，核心方法：
   - `String chat(String conversationId, String prompt)`
   - `String chat(String conversationId, String prompt, ChatGenerationOptions options)`
   - `SseEmitter streamChat(String conversationId, String prompt)`
   - `SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options)`

2. **`src/main/java/com/it/g/aifix/service/model/QwenModelService.java`** — 当前唯一实现，同时实现 `LanguageModelService` + `EmbeddingModelService` + `VisionModelService`。关键耦合点：
   - 第 235-270 行 `executeChat()`：双路径（`Generation` SDK vs `MultiModalConversation` SDK）
   - 第 272-310 行 `streamModelResponse()`：同样的双路径流式调用
   - 第 356-359 行 `shouldUseMultiModalChat()`：**Qwen 特有耦合** — `qwen3.6`/`qwen3.5` 前缀强制走多模态接口
   - 第 433-441 行 `ensureQwenCapability()`：provider 不是 "qwen" 直接拒绝

3. **`src/main/java/com/it/g/aifix/config/AiProperties.java`** — 配置 record，`Providers` 内嵌 record 只有 `qwen`/`baiduOcr`/`ocrSpace` 三个 provider 配置

4. **`src/main/java/com/it/g/aifix/config/AiCapabilityConfig.java`** — Bean 工厂，`isQwenEnabled()` 只认 "qwen" provider

5. **`src/main/java/com/it/g/aifix/service/model/ConversationContextService.java`** — 会话上下文管理，`startTurn()` 返回 `ChatTurnContext`，内含 `messages` 列表（DashScope `Message` 格式）。MiMo 适配器需要自己构建 HTTP 请求的消息格式

6. **`src/main/java/com/it/g/aifix/dto/ChatGenerationOptions.java`** — 对话选项，含 `imageUrls`、`effectivePrompt()`、`retrievalResponse()` 等

7. **`src/main/resources/application.yml`** 第 75-134 行 — 全部 AI 配置

8. **`src/main/java/com/it/g/aifix/service/ai/rerank/QwenRerankService.java`** — Rerank 不动，但需了解其独立 HTTP 调用模式作为参考

### 需要做的事

#### 1. 新增 MiMo provider 配置

在 `AiProperties.Providers` record 中新增 `MiMoProvider`：
```java
public record MiMoProvider(
    String apiKey,
    String baseUrl,
    String model,
    Integer timeout,
    Integer maxRetries
) {}
```

在 `application.yml` 中新增：
```yaml
aifix.ai:
  providers:
    mimo:
      api-key: ${MIMO_API_KEY:}
      base-url: ${MIMO_BASE_URL:https://api.siliconflow.cn/v1}
      model: ${MIMO_MODEL:mimo-v2.5-pro}
      timeout: ${MIMO_TIMEOUT_SECONDS:60}
      max-retries: ${MIMO_MAX_RETRIES:2}
```

#### 2. 实现 `OpenAiCompatModelService`

新建 `src/main/java/com/it/g/aifix/service/model/OpenAiCompatModelService.java`：
- 实现 `LanguageModelService` 接口（**只做 chat/streamChat，不做 embedding 和 vision**）
- 使用 `java.net.http.HttpClient` 调用 OpenAI 兼容端点 `/v1/chat/completions`
- **不引入任何新 SDK 依赖**（参考 `QwenRerankService` 的 HttpClient 调用模式）
- `chat()` 方法：POST JSON，解析 `choices[0].message.content`
- `streamChat()` 方法：POST JSON with `"stream": true`，逐行解析 `data: {...}` 和 `data: [DONE]`，通过 `SseEmitter` 推送给前端
- 构建 OpenAI 格式 messages 数组：`[{"role":"system","content":"..."},{"role":"user","content":"..."}]`
- 需要从 `ConversationContextService.ChatTurnContext` 中的消息列表转换为 OpenAI 格式（当前是 DashScope `Message` 对象）
- 错误处理：HTTP 非 2xx、JSON 解析失败、超时都应转为 `BusinessException`
- 需要注入 `AiProperties` 和 `QwenProperties`（作为 fallback），从 `AiProperties.Providers.mimo()` 读取配置
- 需要实现 `ensureMimoCapability()` 检查 provider 是否为 "mimo"

#### 3. 修改 `AiCapabilityConfig` 注册 MiMo provider

在 `AiCapabilityConfig` 中：
- 新增 `isMimoEnabled()` 方法（类似 `isQwenEnabled()`）
- 在需要的地方（chat capability 路由）增加 "mimo" 分支
- **当前 `QwenModelService` 是 `@Service` 全局注册的**（不是在 `AiCapabilityConfig` 中创建的 bean），所以需要确保 `OpenAiCompatModelService` 作为 `LanguageModelService` 的候选 bean 被正确注入

**注意**：这是一个关键设计决策点。当前 `QwenModelService` 通过 `@Service` 注解注册为 `LanguageModelService` + `EmbeddingModelService` + `VisionModelService` 的实现。如果同时存在 `OpenAiCompatModelService` 也实现 `LanguageModelService`，会产生两个 bean 冲突。

推荐方案：
- 方案 A（推荐）：使用 `@Primary` + `@ConditionalOnProperty` — 当 `aifix.ai.chat.provider=mimo` 时，`OpenAiCompatModelService` 为 `@Primary`，否则 `QwenModelService` 为 `@Primary`
- 方案 B：使用 `@Qualifier` 注解在每个注入点指定
- 方案 C：将 `QwenModelService` 的 `@Service` 拆分为 `AiCapabilityConfig` 中的条件 bean

#### 4. 处理 `ConversationContextService` 的消息格式问题

当前 `ConversationContextService.startTurn()` 返回的 `ChatTurnContext` 内部用 DashScope `Message` 对象存储消息历史。`OpenAiCompatModelService` 需要将其转换为 OpenAI 格式。

两种处理方式：
- **方式 A（推荐）**：在 `OpenAiCompatModelService` 内部实现 `Message` → OpenAI JSON 的转换方法
- **方式 B**：修改 `ConversationContextService` 使用通用消息格式（改动较大，不推荐本次做）

#### 5. 流式响应处理

MiMo 通过 OpenAI 兼容端点返回的流式格式：
```
data: {"id":"...","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":"你"},"finish_reason":null}]}

data: {"id":"...","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":"好"},"finish_reason":null}]}

data: {"id":"...","object":"chat.completion.chunk","choices":[{"index":0,"delta":{},"finish_reason":"stop"}]}

data: [DONE]
```

需要逐行解析，提取 `delta.content`，拼接完整回复。

#### 6. 测试

在 `src/test/java/` 下新增 `OpenAiCompatModelServiceTest`：
- mock HTTP 响应，验证 chat() 正确解析 OpenAI 格式 JSON
- mock HTTP 响应，验证 streamChat() 正确处理 SSE 流式格式
- 验证 `data: [DONE]` 终止符处理
- 验证 HTTP 错误（4xx/5xx）转为 `BusinessException`
- 验证超时处理
- 验证 API key 缺失时的错误提示

现有 `AgentOrchestratorServiceTest` 中的动态规划测试已通过 mock `LanguageModelService` 隔离，不受影响。

#### 7. 配置驱动切换

最终切换只需环境变量：
```bash
AIFIX_AI_CHAT_PROVIDER=mimo
MIMO_API_KEY=your-mimo-api-key
MIMO_BASE_URL=https://api.siliconflow.cn/v1
MIMO_MODEL=mimo-v2.5-pro
```

embedding 和 rerank 继续使用 DashScope（无需改配置）。

### 约束

- **不要改动前端代码**
- **不要修改 `LanguageModelService`、`EmbeddingModelService`、`VisionModelService` 接口定义**
- **不要修改 `QwenModelService` 内部逻辑**（它继续作为 embedding/vision/qwen-chat 的实现）
- **不要引入新的 Maven 依赖**（用 `java.net.http.HttpClient`）
- **不要修改 `planning_prompt.txt` 等 prompt 模板文件**
- **embedding 和 rerank 必须继续走 DashScope**，不能被 MiMo 替代
- **`QwenRerankService`、`BaiduOcrService`、`OcrSpaceService` 不做任何修改**
- 完成后运行 `.\mvnw.cmd compile` + `.\mvnw.cmd test` 确认通过
- 更新 `AGENTS.md` 记录新的避坑点（如有）
- 更新 `mvp_status_and_next_plan.md`

### 风险提醒

1. **MiMo 是推理模型**（thinking → answer），在 `AgentOrchestratorService.dynamicPlan()` 中要求严格 JSON 数组输出。如果 MiMo 的回复包含思考过程（`<think>...</think>`），需要在 `OpenAiCompatModelService` 中 strip 掉这些标签
2. **MiMo 的上下文窗口可能不同于 qwen3.6-flash**，`ConversationContextService` 的 `MAX_HISTORY_MESSAGES=10` 可能需要调整
3. **`ChatGenerationOptions.imageUrls`** — MiMo 纯文本模型不支持图片输入，如果 options 包含 imageUrls 需要抛出明确错误或忽略
4. **并发 bean 冲突** — `QwenModelService` 是 `@Service` 全局注册的，同时存在两个 `LanguageModelService` 实现时 Spring 会报 `NoUniqueBeanDefinitionException`，必须通过 `@Primary` / `@ConditionalOnProperty` / `@Qualifier` 解决
```
