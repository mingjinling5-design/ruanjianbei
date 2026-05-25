# P1 任务提示词集（提升答辩展示效果）

> **使用说明**：每个任务提示词可直接复制粘贴到新的 Claude Code 对话窗口中使用。
> 每条提示词已内置项目基础文件引用，无需额外提供上下文。
> **前置条件**：P0 任务全部完成后才开始执行 P1 任务。

---

## 基础文件引用说明

每条提示词开头均要求 AI 先阅读以下三份权威文件，建立项目全局认知：

- **`AGENTS.md`**：AI 动态备忘录与错题本，包含所有历史踩坑记录和微观契约
- **`mvp_status_and_next_plan.md`**：项目状态总览，包含已完成能力、问题清单和优先级排序
- **`soul.md`**：项目定位、技术栈约束（Java 17 / Spring Boot / MyBatis-Plus / MySQL）、工程规范

---

## P1-1：修复 MvpFacadeController 6 个 P1 桩端点

```
## 前置阅读

请先阅读以下三份文件，建立项目全局认知：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录与微观契约
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 项目状态总览（重点看第 3.1 节 B-4 到 B-12）
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束与工程规范

**前置条件**：P0-1 任务已完成（dashboard、equipmentModels、multimodalSearch、uploadKnowledge、uploadCase、submitFeedback 已接入真实数据）。

---

## 角色
你是本项目的高级后端工程师。

## 需要修复的 6 个方法

### 1. `repairSteps()` (MvpFacadeService.java line 66)
**当前**：返回 4 条固定维修步骤
**预期**：注入 `SopTemplateMapper`，查询 `sop_templates` 表中启用的模板，返回 `List<Map<String, String>>`（字段：title、risk、content、tip）。SOP 表为空时返回空列表。

### 2. `generateGuide(Map<String, Object> body)` (line 70)
**当前**：返回 4 条固定指南步骤
**预期**：注入 `RagOrchestratorService` 或 `QwenModelService`，将 body 中的 `basis`（故障描述）和 `deviceModel` 作为输入调用 LLM，将返回文本解析为 `List<Map<String, Object>>`（字段：id、index、title、risk、content、tip、status）。LLM 失败时返回错误信息。

### 3. `feedbackList()` (line 120)
**当前**：返回固定 2 条反馈（F-001、F-002）
**预期**：注入 `AiFeedbackMapper`，查询 `ai_feedbacks` 表按创建时间倒序，返回 `List<Map<String, String>>`（字段：id、question、answer、fixed、feedbackType、severity、status）。

### 4. `users()` (line 124)
**当前**：返回固定 3 个用户
**预期**：注入 `UserMapper`、`UserRoleMapper`、`RoleMapper`，查询 `users` 表（deleted=0）关联角色，返回 `List<Map<String, String>>`（字段：id、name、role、status）。

### 5. `workOrderSummary(Map<String, Object> body)` (line 75)
**当前**：从请求体回传值，无 AI 调用
**预期**：注入 `RagOrchestratorService` 或 `QwenModelService`，调用 LLM 生成 aiJudgement、finalResult、riskReminder、maintenanceAdvice。LLM 失败时 aiJudgement 填写"AI 生成失败，请人工填写"。

### 6. `myWorkOrders()` (Controller line 46-52)
**当前**：与 `workOrders()` 调用相同方法，无用户过滤
**预期**：从 `UserContextHolder` 或 `SecurityContextHolder` 获取当前用户 ID，新增 `WorkOrderService.listByUser(userId, status, keyword)` 方法，只返回当前用户的工单。

## 执行步骤
1. Read `MvpFacadeService.java` 和 `MvpFacadeController.java` 当前代码
2. Read `SopTemplateMapper.java`、`AiFeedbackMapper.java`、`UserMapper.java`、`UserRoleMapper.java`、`RoleMapper.java`
3. Read `WorkOrderService.java` 了解现有 list 方法签名
4. 为 MvpFacadeService 注入新依赖（构造函数注入）
5. 逐个修改 6 个方法

## 完成标准
- [ ] 6 个方法全部从数据库或 LLM 获取真实数据
- [ ] LLM 调用失败时返回有意义的错误信息，不用硬编码模板
- [ ] 编译通过，返回格式与前端期望一致

## 风险提示
- ⚠️ `users()` 暴露用户信息，确保有权限拦截
- ⚠️ `generateGuide` 和 `workOrderSummary` 调用 LLM，超时设置建议 30 秒
- ⚠️ `myWorkOrders` 需要从 SecurityContext 获取用户，确保拦截器已配置
```

---

## P1-2：前端对接真实数据，移除硬编码 Mock

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录（特别注意"前端改动纪律"：严禁修改 UI、样式和 DOM 结构）
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 问题清单第 3.4 节（F-6 到 F-8、F-11、F-13）
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责前端联调的前端工程师（Vue 3 + Element Plus）。

## 问题清单

### 问题 1：设备选择器硬编码 6 台设备
**文件**：`D:\Java\Javaproject\ruanjianbei\frontend\src\views\UserSiteView.vue` 行 503-510
**修复**：在组件 `onMounted` 中调用 `api.getDevices()`，将返回数据赋值给 `deviceOptions`

### 问题 2：当前工单和知识引用硬编码
**文件**：同上，行 512-539
**修复**：
- `currentWorkOrder`：调用 `api.getWorkOrders({ status: '处理中', limit: 1 })` 取第一条
- `knowledgeReferences`：在用户发送聊天消息后，从聊天响应的 references 字段中提取

### 问题 3：Dashboard 知识库统计硬编码
**文件**：同上，行 245-248
**修复**：绑定到响应式变量，从 `api.getDashboard()` 返回的 stats 中读取

### 问题 4：`buildMockAssistantReply` 本地生成 AI 回复
**文件**：同上，行 755-770
**修复**：移除此函数或改为在 SSE 响应为空时显示"AI 暂无回复，请重试"

### 问题 5：ChatResult 类型包含 Mock 字段
**文件**：`D:\Java\Javaproject\ruanjianbei\frontend\src\types\index.ts` 行 89-99
**修复**：后端不返回的字段标记为可选（加 `?`），`buildAssistantReply` 中检查字段是否存在再渲染

## 执行步骤
1. Read `UserSiteView.vue` 全文，理解组件结构
2. Read `src/types/index.ts` 中 ChatResult 定义
3. Read `src/api/modules.ts` 中可用的 API 函数
4. 修改 `onMounted` 钩子加载真实设备列表
5. 移除或修改 `buildMockAssistantReply`
6. 将硬编码 HTML 统计数字绑定到响应式变量

## 完成标准
- [ ] 设备选择器显示真实设备数据
- [ ] 无 `buildMockAssistantReply` 函数或已改为错误提示
- [ ] Dashboard 统计数字来自 API
- [ ] ChatResult 类型中后端不返回的字段标记为可选
- [ ] 页面在后端启动后可正常渲染

## 风险提示
- ⚠️ AGENTS.md 约定：**严禁修改 Vue 组件的 UI、样式（CSS/Tailwind/布局）和 DOM 结构**，只改数据获取逻辑
- ⚠️ `api.getDevices()` 返回格式需要与 `deviceOptions` 期望的字段对齐
- ⚠️ SSE 聊天流解析逻辑不要修改，只修改回退处理
```

---

## P1-3：补齐前端缺失端点

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 问题清单第 3.4 节（F-4、F-9、F-10）
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

**前置条件**：P0-4（前端 API 路径修复）已完成。

---

## 角色
你是全栈工程师，负责补齐前后端缺失的功能对接。

## 需要补齐的功能

### 1. 密码重置端点
**前端**：`POST /api/auth/reset-password`（modules.ts 行 222）
**方案 A（推荐）**：在 `AuthController` 中新增端点，接受 `{ phone: string }`，通过手机号查找用户并发送重置验证码（或直接重置为默认密码）
**方案 B**：前端禁用该功能，显示"暂不支持"

### 2. 管理员按钮处理函数
**文件**：`D:\Java\Javaproject\ruanjianbei\frontend\src\views\AdminSiteView.vue`
**缺失的处理函数**：
- "新增用户"按钮（行 122）→ 弹窗表单，调用 `POST /api/auth/register`
- "编辑"/"停用"按钮（行 127）→ 调用后端用户更新接口
- "新增设备"按钮（行 135）→ 弹窗表单，调用 `POST /api/devices`
- "维护"按钮（行 139）→ 跳转设备详情
- "查看"/"分派"按钮（行 76-77）→ 跳转工单详情

### 3. 知识库操作按钮
**文件**：`D:\Java\Javaproject\ruanjianbei\frontend\src\views\KnowledgeView.vue` 行 25-28
**缺失的处理函数**：
- "查看"按钮 → 打开文档查看器（调用 `/api/knowledge/documents/{id}/viewer`）
- "编辑"按钮 → 弹窗编辑元数据
- "删除"按钮 → 确认后调用删除接口

## 执行步骤
1. Read 目标 Vue 文件，理解组件结构
2. Read `modules.ts` 了解已有 API 函数
3. 为缺失的按钮添加 click handler
4. 如需新增后端端点，在对应 Controller 中添加

## 完成标准
- [ ] 管理员页面所有按钮有对应的 click handler
- [ ] 知识库页面查看/编辑/删除按钮有处理函数
- [ ] 密码重置功能已实现或明确禁用
- [ ] 所有新增的 API 调用路径与后端一致

## 风险提示
- ⚠️ AGENTS.md 约定：前端改动只允许调整请求库、环境变量和 API 挂载逻辑，严禁修改 UI/样式
- ⚠️ 新增后端端点需确保权限拦截配置正确
```

---

## P1-4：聊天证据持久化到 chat_messages.metadata_json

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责数据持久化的后端工程师。

## 目标
在 RAG 聊天流程中，将命中的检索证据持久化到 `chat_messages` 表的 `metadata_json` 字段。

## 当前状态
- `ChatMessage` Entity 已有 `metadataJson` 字段（String 类型）
- `RagOrchestratorService.chat()` 返回 `RagChatResult`，包含 `retrieval` 和 `images`
- 聊天消息保存逻辑在 `ConversationContextService` 或 `AiController` 中

## 修复方案

### 步骤 1：确认 ChatMessage.metadataJson 字段存在
Read `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\entity\ChatMessage.java`

### 步骤 2：找到消息保存点
Read `AiController.java` 或 `ConversationContextService.java`，找到 assistant 消息保存逻辑

### 步骤 3：构造 metadata 并保存
```java
Map<String, Object> metadata = new LinkedHashMap<>();
metadata.put("retrievalEvidence", retrieval.evidences().stream()
    .map(e -> Map.of(
        "documentId", e.documentId(),
        "chunkId", e.chunkId() != null ? e.chunkId() : "",
        "score", e.score(),
        "source", e.source() != null ? e.source() : ""
    )).toList());
metadata.put("imageEvidence", images.stream()
    .map(img -> Map.of(
        "imageId", img.imageId() != null ? img.imageId() : "",
        "description", img.description() != null
            ? img.description().substring(0, Math.min(100, img.description().length())) : "",
        "score", img.score()
    )).toList());
metadata.put("rerankProvider", "qwen3-rerank");

chatMessage.setMetadataJson(new ObjectMapper().writeValueAsString(metadata));
```

## 完成标准
- [ ] 每条 AI 回复的 chat_message 记录中 metadata_json 不为空
- [ ] 包含 retrievalEvidence 数组（documentId、chunkId、score、source）
- [ ] 包含 imageEvidence 数组（imageId、description 摘要、score）
- [ ] JSON 序列化使用 Jackson，不手动拼接
- [ ] 检索失败时 metadata_json 包含空数组而非 null

## 风险提示
- ⚠️ metadata_json 中不要存储完整的图片描述全文，截断到 100 字符
- ⚠️ 如果 ChatMessage.metadataJson 字段不存在，需要新增 Flyway 迁移
- ⚠️ 不要影响聊天响应速度，metadata 构造不要阻塞 SSE 流
```

---

## P1-5：聊天请求支持现场图片上传

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录（特别注意 DashScope 多模态接口约束）
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责多模态 AI 集成的后端工程师。

## 目标
扩展 `/api/ai/chat` 和 `/api/ai/chat/stream` 接口，支持前端在聊天请求中携带现场图片。

## 当前状态
- `AiController.java` 的 chat/chatStream 方法只接受 `ChatRequest`（conversationId + prompt）
- `QwenModelService` 已支持视觉模型（`qwen-vl-plus`）
- `KnowledgeSearchService.extractImageInsight()` 可从图片提取文本洞察

## 修复方案

### 步骤 1：扩展 ChatRequest DTO
在 `ChatRequest` 中增加可选字段：
```java
private String imageUrl;       // 图片 URL（可选）
private List<String> imageUrls; // 多张图片 URL（可选）
```

### 步骤 2：修改聊天流程
在 `RagOrchestratorService.chat()` 或 `QwenModelService` 中：
1. 如果请求包含 imageUrl，先调用视觉模型提取图片中的设备信息、故障现象
2. 将提取结果拼接到检索 query 中
3. 将图片 URL 传给 Qwen 多模态接口

### 步骤 3：Prompt 拼接
```
用户问题：{prompt}
现场图片识别：{imageInsight}
请结合知识库检索结果和现场图片信息，给出专业维修建议。
```

## 完成标准
- [ ] `/api/ai/chat` 接受 `{"prompt":"...", "imageUrl":"https://..."}` 格式
- [ ] 图片识别结果被纳入检索 query
- [ ] 不传 imageUrl 时行为与修改前完全一致（向后兼容）
- [ ] SSE 流式输出格式不变

## 风险提示
- ⚠️ AGENTS.md 约定：qwen3.6/qwen3.5 系列纯文本对话需要走多模态接口，避免 `url error`
- ⚠️ 图片 URL 必须是公网可访问的，Qwen API 需要能下载图片
- ⚠️ 视觉模型调用会增加响应时间，考虑异步提取
- ⚠️ 图片识别失败时应降级为纯文本聊天，不要阻断流程
```

---

## P1-6：Prompt 模板外置为可维护配置文件

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责 Prompt 管理的 AI 应用工程师。

## 目标
将硬编码在多个 Service 中的 Prompt 字符串抽离为独立的模板文件。

## 当前硬编码 Prompt 位置
1. `QwenModelService.java` ~行 159：视觉图片识别 Prompt
2. `AgentOrchestratorService.java` ~行 444：Agent 判断 Prompt
3. `AgentOrchestratorService.java` ~行 776：默认查询 Prompt
4. `RagOrchestratorService` 或相关 Service：RAG 问答系统/用户 Prompt
5. `WorkOrderService.java` 行 113-116：默认 AI 判断文本

## 修复方案

### 步骤 1：创建模板目录和文件
```
src/main/resources/prompts/
├── rag_system.txt           # RAG 问答系统 Prompt
├── rag_user.txt             # RAG 问答用户 Prompt 模板
├── vision_inspect.txt       # 视觉图片识别 Prompt
├── agent_judgement.txt      # Agent 判断 Prompt
├── agent_default_query.txt  # Agent 默认查询 Prompt
├── workorder_summary.txt    # 工单总结生成 Prompt
```

模板使用 `{{variable}}` 占位符：
```
# rag_system.txt 示例
你是设备维修知识助手。请基于以下检索到的知识文档回答用户问题。
如果知识文档中没有相关信息，请明确告知用户。

检索到的知识：
{{knowledge_context}}

相关图片：
{{image_context}}
```

### 步骤 2：创建 PromptTemplateService
```java
@Service
public class PromptTemplateService {
    private final Map<String, String> templates = new ConcurrentHashMap<>();

    @PostConstruct
    public void loadTemplates() {
        // 从 classpath:prompts/ 加载所有 .txt 文件
    }

    public String render(String templateName, Map<String, String> variables) {
        String template = templates.get(templateName);
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            template = template.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return template;
    }
}
```

### 步骤 3：替换各 Service 中的硬编码字符串

## 完成标准
- [ ] 所有 Prompt 模板存放在 `src/main/resources/prompts/` 目录
- [ ] `PromptTemplateService` 支持模板加载和变量替换
- [ ] 各 Service 不再包含硬编码 Prompt 字符串
- [ ] 模板文件修改后重启即生效
- [ ] 模板加载失败时有 fallback（使用代码中的默认值）

## 风险提示
- ⚠️ 模板文件是 UTF-8 编码，确保 resource 加载时编码正确
- ⚠️ 不要修改 Prompt 的实际语义，只改变存放位置
- ⚠️ 使用简单字符串 replace，不要引入复杂的模板引擎
```

---

## P1-7：Agent 动态规划升级

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 第 2.6 节 Agent 编排现状
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责 Agent 架构设计的 AI 工程师。

## 目标
将 `AgentOrchestratorService` 的固定 5 步执行计划升级为 LLM 驱动的动态工具选择。

## 当前状态
- `fixedPlan()` 方法（约行 269）始终返回相同的 5 步：knowledge_search → device_lookup → sop_lookup → work_order_submit → RESULT_SUMMARY
- 4 个可用工具已注册在 `AgentToolRegistry` 中

## 修复方案

### 步骤 1：创建规划 Prompt
```
你是一个设备维修助手的规划器。根据用户的请求，从以下可用工具中选择需要执行的工具，并决定执行顺序。

可用工具：
1. knowledge_search — 搜索维修知识库
2. device_lookup — 查询设备信息
3. sop_lookup — 查询标准操作流程
4. work_order_submit — 提交维修工单（需要人工确认）

规则：
- 如果用户只是问问题，knowledge_search + device_lookup + sop_lookup 即可
- 如果用户明确要开单，才包含 work_order_submit
- 如果用户的问题很简单（如"你好"），只返回 knowledge_search
- 输出 JSON 数组：[{"tool":"knowledge_search","reason":"需要检索相关知识"}]

用户请求：{{user_query}}
设备型号：{{device_model}}
```

### 步骤 2：新增 dynamicPlan() 方法
```java
private List<AgentPlanStep> dynamicPlan(String query, String deviceModel) {
    try {
        String planPrompt = renderPlanningPrompt(query, deviceModel);
        String llmResponse = qwenModelService.chat(planPrompt);
        return parsePlanFromLlm(llmResponse);
    } catch (Exception e) {
        log.warn("动态规划失败，降级为固定计划: {}", e.getMessage());
        return fixedPlan();  // 降级为固定计划
    }
}
```

### 步骤 3：修改计划执行入口
优先使用动态规划，失败时降级为固定计划。保持 RESULT_SUMMARY 为最后一步。work_order_submit 仍需人工确认。

## 完成标准
- [ ] 用户问"空压机振动大怎么办"→ LLM 选择 knowledge_search + device_lookup + sop_lookup
- [ ] 用户问"帮我开一张工单"→ LLM 选择全部 4 个工具
- [ ] 用户问"你好"→ LLM 只选择 knowledge_search
- [ ] LLM 规划失败时自动降级为固定 5 步计划
- [ ] SSE 事件格式不变
- [ ] work_order_submit 仍需人工确认

## 风险提示
- ⚠️ LLM 规划可能返回格式不正确的 JSON，需要 robust 的解析和降级处理
- ⚠️ 动态规划会增加 Agent 启动延迟（多一次 LLM 调用），控制在 3 秒内
- ⚠️ 不要让 LLM 能够选择不存在的工具，需要做工具名校验
- ⚠️ 保持固定计划的代码作为 fallback，不要删除
```

---

## P1-8：AgentController SSE 异常处理增强

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是后端工程师，负责修复 SSE 流式输出中的异常处理问题。

## 问题描述
`D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\controller\AgentController.java`
内部类 `SseAgentRunEventSink` 的 `emit()` 方法（约行 118）在 catch 块中直接调用 `emitter.complete()`，无日志、无错误事件。

## 修复方案

将 catch 块改为：
```java
catch (Exception exception) {
    log.warn("SSE 事件发送失败(runId={}): {} - {}",
             runId,
             exception.getClass().getSimpleName(),
             exception.getMessage());
    try {
        emitter.send(SseEmitter.event()
            .name("error")
            .data(Map.of("error", "连接异常断开", "code", "SSE_EMIT_FAILED")));
    } catch (Exception ignored) {
        // 客户端已断开，无法发送错误事件
    }
    emitter.complete();
}
```

确保类中有 Logger 声明：
```java
private static final Logger log = LoggerFactory.getLogger(SseAgentRunEventSink.class);
```

## 完成标准
- [ ] emit() catch 块包含 log.warn
- [ ] 尝试向客户端发送 error 事件
- [ ] 异常后仍调用 emitter.complete()

## 风险提示
- ⚠️ emitter.send() 本身也可能抛异常（客户端已断开），需要二次 catch
```

---

## P1-9：提取重复工具方法到公共工具类

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责代码质量的重构工程师。

## 问题描述
以下工具方法在 7+ 个 Service 文件中重复实现：
- `firstNonBlank(String... values)` — MvpFacadeSupport、QwenModelService、HybridRetrievalService、KeywordSearchService、UnifiedKnowledgeSearchService、KnowledgeViewerService、RagSourceLocationFactory
- `nullToEmpty(Object value)` — AgentOrchestratorService、DocumentIndexingService、KeywordSearchService
- `blankToNull(String value)` — MultimodalRagApiService、KnowledgeSearchService、SseEventStoreService、AgentOrchestratorService、AiFeedbackService
- `putIfNotNull(Map, String, Object)` — HybridRetrievalService、KeywordSearchService、DocumentIndexingService、MilvusVectorStoreService
- `asLong(Object value)` — KnowledgeSearchService、HybridRetrievalService、UnifiedKnowledgeSearchService、MilvusVectorStoreService

## 修复方案

### 步骤 1：创建 CommonUtils 工具类
```java
package com.it.g.aifix.common;

public final class CommonUtils {
    private CommonUtils() {}

    public static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    public static String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public static void putIfNotNull(Map<String, Object> map, String key, Object value) {
        if (value != null) map.put(key, value);
    }

    public static Long asLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long l) return l;
        if (value instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(value)); }
        catch (NumberFormatException e) { return null; }
    }
}
```

### 步骤 2：替换所有重复实现
- 将各文件中的 `firstNonBlank(...)` 替换为 `CommonUtils.firstNonBlank(...)`
- 删除各文件中的 private 方法定义
- 添加 import

## 完成标准
- [ ] `CommonUtils.java` 创建在 `com.it.g.aifix.common` 包下
- [ ] 所有重复方法已从原文件中删除
- [ ] 所有调用点已替换为 `CommonUtils.xxx()`
- [ ] 编译通过

## 风险提示
- ⚠️ 这是纯重构，不要修改任何方法的行为逻辑
- ⚠️ 某些 `firstNonBlank` 实现可能有细微差异（如返回 "" vs null），统一为返回 null
- ⚠️ `MvpFacadeSupport` 中的方法可能被子类继承使用，确认所有子类调用已更新
```

---

## P1-10：补充核心模块单元测试

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束
3. `D:\Java\Javaproject\ruanjianbei\backend\src\test\java\com\it\g\aifix\service\WorkOrderServiceTest.java` — 学习项目测试风格

---

## 角色
你是负责质量保障的测试工程师（JUnit 5 + Mockito）。

## 目标
为以下缺少独立测试的核心 Service 补充单元测试：
1. `KnowledgeSearchService` — 混合检索入口
2. `SopService` — SOP 模板 CRUD
3. `DeviceService` — 设备 CRUD
4. `MvpFacadeService`（P0-1/P1-1 修复后）— 验证桩代码已替换

## 测试用例设计

### KnowledgeSearchServiceTest
```java
@ExtendWith(MockitoExtension.class)
class KnowledgeSearchServiceTest {
    @Mock HybridRetrievalService hybridRetrievalService;
    @Mock DeviceMapper deviceMapper;
    @InjectMocks KnowledgeSearchService service;

    @Test void search_delegatesToHybridRetrieval() { ... }
    @Test void search_withDeviceFilter_passesDeviceIdToRetrieval() { ... }
    @Test void search_withEmptyQuery_returnsEmptyList() { ... }
    @Test void search_whenRetrievalFails_returnsEmptyList() { ... }
}
```

### SopServiceTest
```java
@ExtendWith(MockitoExtension.class)
class SopServiceTest {
    @Mock SopTemplateMapper sopTemplateMapper;
    @Mock SopRecordMapper sopRecordMapper;
    @InjectMocks SopService service;

    @Test void listTemplates_returnsActiveTemplates() { ... }
    @Test void listTemplates_whenEmpty_returnsEmptyList() { ... }
    @Test void submitRecord_savesToDatabase() { ... }
}
```

### DeviceServiceTest
```java
@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {
    @Mock DeviceMapper deviceMapper;
    @InjectMocks DeviceService service;

    @Test void list_returnsAllNonDeletedDevices() { ... }
    @Test void getById_returnsDevice() { ... }
    @Test void getById_notFound_returnsNull() { ... }
    @Test void create_savesDevice() { ... }
}
```

## 完成标准
- [ ] `KnowledgeSearchServiceTest.java` 至少 4 个测试方法
- [ ] `SopServiceTest.java` 至少 3 个测试方法
- [ ] `DeviceServiceTest.java` 至少 3 个测试方法
- [ ] 所有测试使用 Mockito，不启动 Spring 上下文
- [ ] `mvn test` 全部通过

## 风险提示
- ⚠️ 不要创建 @SpringBootTest，使用纯 Mockito 单元测试（与项目现有风格一致）
- ⚠️ 测试方法名使用下划线分隔的描述性命名（如 `search_withEmptyQuery_returnsEmptyList`）
```
