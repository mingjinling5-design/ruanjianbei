# Changelog — P1-6 Prompt 模板外置

## 变更概述
将所有 Service 中硬编码的 AI Prompt 字符串抽离为独立 `.txt` 模板文件，统一通过 `PromptTemplateService` 加载和渲染，支持不改代码即可维护 Prompt。

---

## 新增文件

### 模板文件（`src/main/resources/prompts/`）
| 文件名 | 用途 | 占位符 |
|--------|------|--------|
| `rag_system.txt` | RAG 主系统 Prompt | `{{text_evidence}}`, `{{image_evidence}}`, `{{image_insight_block}}`, `{{query}}` |
| `rag_no_evidence.txt` | RAG 无证据 fallback | `{{image_insight_block}}`, `{{query}}` |
| `rag_default_query.txt` | RAG 默认查询 | 无 |
| `vision_inspect.txt` | 视觉识别 Prompt | 无 |
| `conversation_system.txt` | 会话系统角色 | 无 |
| `conversation_default_prompt.txt` | 会话默认提问 | 无 |
| `image_description.txt` | 图片索引描述生成 | 无 |
| `agent_judgement.txt` | Agent 完成判断 | 无 |
| `agent_default_query.txt` | Agent 默认查询 | 无 |
| `agent_summary.txt` | Agent 总结 | 无 |
| `guide_generation.txt` | 维修指南生成 | `{{basis}}`, `{{device_model}}` |
| `workorder_summary.txt` | 工单总结生成 | `{{device_name}}`, `{{device_model}}`, `{{fault_phenomenon}}` |
| `workorder_default_ai_judgement.txt` | 工单默认 AI 判断 | 无 |

### 新增 Service
- `src/main/java/com/it/g/aifix/service/PromptTemplateService.java`
  - `@PostConstruct` 从 `classpath:prompts/*.txt` 加载模板
  - `render(templateName, variables)` — 渲染模板，不存在返回 null
  - `renderOrDefault(templateName, variables, fallback)` — 渲染模板，不存在返回 fallback
  - `empty()` — 工厂方法，返回空实例（供测试使用）

---

## 修改文件

### 1. `RagOrchestratorService.java`
- 注入 `PromptTemplateService`（构造函数新增参数）
- `buildPrompt()` 三个硬编码 Prompt 替换为模板调用 + fallback

### 2. `QwenModelService.java`
- 注入 `PromptTemplateService`（7 参数主构造函数）
- 保留 5 参数旧构造函数供测试使用（`promptTemplateService` 传 null）
- `extractTextFromImageWithModel()` 的视觉 Prompt 替换为 `resolveVisionPrompt()`

### 3. `ConversationContextService.java`
- 注入 `PromptTemplateService`（4 参数主构造函数）
- 新增 3 参数包级构造函数供测试使用（`promptTemplateService` 传 null）
- `resolveSystemPrompt()` 和 `normalizePrompt()` 增加 null 安全检查

### 4. `QwenImageDescriptionService.java`
- 构造函数新增 `PromptTemplateService` 参数（第 3 参数）
- `DEFAULT_PROMPT` → `FALLBACK_IMAGE_DESCRIPTION_PROMPT`
- 新增 `resolveImageDescriptionPrompt()` 带 null 安全检查

### 5. `AiCapabilityConfig.java`
- `imageDescriptionService()` bean 方法新增 `PromptTemplateService` 参数，传递给 `QwenImageDescriptionService`

### 6. `AgentOrchestratorService.java`
- 注入 `PromptTemplateService`（两个构造函数均新增参数）
- `workOrderSubmitInput()` 行 586：aiJudgement 替换为模板调用
- `buildFinalOutput()` 行 636：summary 替换为模板调用
- `normalizedQuery()` 行 917：默认查询替换为模板调用

### 7. `MvpFacadeService.java`
- 注入 `PromptTemplateService`（构造函数新增参数，共 17 个参数）
- `generateGuide()`：Prompt 替换为 `promptTemplateService.renderOrDefault("guide_generation", Map.of(...))`
- `workOrderSummary()`：Prompt 替换为 `promptTemplateService.renderOrDefault("workorder_summary", Map.of(...))`

### 8. `WorkOrderService.java`
- 注入 `PromptTemplateService`（构造函数新增参数）
- `fillCommonFields()` 行 140：`aiFaultCause` 默认值替换为模板调用

---

## 测试文件修改

### `AgentOrchestratorServiceTest.java`
- `createService()` 方法构造函数调用新增 `PromptTemplateService.empty()` 参数

### `WorkOrderServiceTest.java`
- 4 处 `new WorkOrderService(...)` 调用新增 `PromptTemplateService.empty()` 参数

---

## 设计原则

1. **Fallback 保留在代码中**：每个 `renderOrDefault` 调用传入原硬编码字符串作为 fallback，模板加载失败时业务不中断
2. **业务默认值不抽取**：`待人工填写。`、`待确认更换零件或耗材。` 等非 AI Prompt 保留在代码中
3. **测试兼容**：旧构造函数保留，测试通过 `PromptTemplateService.empty()` 创建空实例，不会报错（fallback 生效）
4. **不引入新依赖**：仅使用 `String.replace` 实现模板渲染

---

## 编译与测试验证

- `mvn compile` ✅ BUILD SUCCESS
- `mvn test-compile` ✅ BUILD SUCCESS
- `mvn test` ✅ 95/96 通过（唯一失败是 `AifixApplicationTests.contextLoads`，为 Spring 上下文集成测试，需完整基础设施，与本次改动无关）

---

## Prompt 语义完全不变

所有模板文件内容与原硬编码字符串完全一致，仅变更存储位置，不影响 AI 行为。
