# 智能问答与智能开单 Agent 技术方案

编写日期：2026-05-19  
适用范围：当前 Java/Spring Boot 后端项目中基于 `LanguageModelService.chat`、`LanguageModelService.streamChat`、`conversationId` 的问答链路，以及后续智能开单 Agent 能力建设。

## 1. 背景与当前状态

当前后端已经具备以下基础能力：

- `POST /api/chat`：同步问答入口，当前经 `MvpFacadeController` -> `MvpFacadeService.chat` -> `LanguageModelService.chat` 调用模型。
- `POST /api/ai/chat`、`POST /api/ai/chat/stream`：SSE 流式问答入口，经 `AiController` -> `LanguageModelService.streamChat` -> `QwenModelService.streamChat` 调用通义千问。
- `ConversationContextService`：基于内存 Map 按 `conversationId` 保存最近 10 条上下文。
- `KnowledgeSearchService`：已有文本、图片、设备型号组合检索入口，但当前向量检索尚未真正接入 Milvus/DashVector。
- `AiFeedbackService`：支持 AI 反馈审核通过后转成已审核知识文档并触发索引。
- `SopService`：支持 SOP 模板查询和执行记录提交。

当前主要短板：

- `/api/chat` 当前固定使用 `mvp-chat` 会话 ID，存在多用户上下文串话风险。
- `ConversationContextService` 只保存在内存，服务重启后丢失，也不适合多实例部署。
- SSE 当前只输出普通 `message` 文本片段，缺少 `messageId`、`runId`、`done`、`error`、`tool_call` 等结构化事件。
- 普通问答没有自动调用知识检索、SOP、OCR 等工具，不是完整 RAG，也不是 Agent。
- 目前没有独立的 Agent 编排层、工具注册层和持久化运行状态。

## 2. 设计目标

- 普通问答保持轻量：支持同步或流式回答，适合低风险的一问一答。
- 智能开单作为 Agent 能力建设：从已有对话中提取故障信息，调用知识检索、OCR、SOP 等工具，生成可人工确认的工单草稿。
- 所有产生业务副作用的动作必须由用户确认后再落库，符合“现场自主建单”模式，不引入上级派单状态流转。
- 后端统一管理会话、消息、附件、Agent 运行过程和工单草稿，前端只保留必要的本地 UI 状态。

## 3. OCR 选型建议

### 3.1 推荐结论

短期推荐采用第三方 OCR / 视觉理解 API，长期保留本地模型适配能力。

当前项目已经接入 DashScope，并且 `QwenModelService.extractTextFromImage` 已经基于 `VisionModelService` 提供图片内容提取能力。因此 MVP 阶段建议优先复用第三方 API 路线，例如：

- 设备铭牌、现场照片、故障截图：优先使用 DashScope 视觉模型或云 OCR API。
- PDF/Word 内嵌图片或扫描件：先抽取图片页，再调用 OCR/视觉接口。
- 后续如遇离线部署、敏感数据不可出域、长期成本过高，再补本地 OCR 模型实现。

### 3.2 选型依据

| 维度 | 第三方 API | 本地模型 |
| --- | --- | --- |
| 上线速度 | 快，当前项目已具备 API Key 与模型服务配置 | 慢，需要模型、推理框架、部署调优 |
| 准确率 | 通用场景通常更稳定，尤其铭牌和复杂图片 | 取决于模型、训练数据和部署环境 |
| 运维成本 | 低，主要管理 API Key、调用限流和费用 | 高，需要 CPU/GPU/NPU、模型升级、性能监控 |
| 隐私安全 | 数据出域，需要脱敏和授权控制 | 数据留在内网，更适合高敏场景 |
| 国产化/离线 | 依赖网络和云服务 | 更适合离线或内网封闭部署 |
| LoongArch/麒麟适配 | 后端只需 HTTP/SDK 调用，适配压力小 | 推理框架和依赖适配风险较高 |

### 3.3 推荐实现方式

新增独立 `OcrService` 抽象，不直接把 OCR 写死在业务服务里：

```java
public interface OcrService {
    OcrResult recognizeImage(String imageUrl, OcrScene scene);
}
```

建议实现：

- `CloudOcrService`：默认实现，调用第三方 OCR / 视觉 API。
- `LocalOcrService`：预留实现，用于后续离线部署。
- `OcrResult`：包含 `text`、`confidence`、`blocks`、`rawResultJson`、`provider`、`processedAt`。

业务层使用策略：

- 普通问答不强制 OCR，只在用户上传图片并要求分析时调用。
- 知识入库时对扫描件或图片类文档做 OCR，结果作为文档文本进入分块和索引。
- 智能开单 Agent 在生成工单草稿前，优先读取已保存的 OCR 结果；如果没有，再按需调用 OCR。

## 4. 对话记录存储方案

### 4.1 推荐结论

未来新增对话记录功能时，应以后端存储为主，前端只保存当前 `conversationId`、草稿输入框和展示缓存。

原因：

- 智能开单需要从历史对话中提取上下文，必须有可信的后端记录。
- AI 反馈表已经包含 `conversationId` 和 `messageId`，说明后端需要稳定消息 ID 来关联纠错闭环。
- 前端本地存储无法满足多端同步、审计追踪、权限控制和数据保留策略。
- Agent 工具调用、工单草稿、引用来源都需要后端持久化。

### 4.2 推荐数据结构

建议新增以下表或实体：

#### chat_sessions

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| conversation_id | VARCHAR(128) | 对外会话 ID，唯一 |
| user_id | BIGINT | 会话所有者 |
| title | VARCHAR(255) | 会话标题，可由首条消息生成 |
| mode | VARCHAR(30) | `CHAT`、`AGENT_WORK_ORDER` |
| status | VARCHAR(30) | `ACTIVE`、`ARCHIVED`、`DELETED` |
| source | VARCHAR(30) | `WEB`、`MOBILE`、`API` |
| created_at / updated_at | DATETIME | 创建和更新时间 |
| deleted | TINYINT | 逻辑删除 |

#### chat_messages

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| message_id | VARCHAR(128) | 对外消息 ID，唯一 |
| conversation_id | VARCHAR(128) | 所属会话 |
| user_id | BIGINT | 消息所有者 |
| role | VARCHAR(30) | `system`、`user`、`assistant`、`tool` |
| content | MEDIUMTEXT | 消息正文 |
| content_type | VARCHAR(30) | `TEXT`、`IMAGE`、`FILE`、`TOOL_RESULT` |
| model_name | VARCHAR(100) | 生成该消息的模型 |
| parent_message_id | VARCHAR(128) | 上一条消息 ID，可选 |
| metadata_json | JSON | token、引用、设备、附件等扩展信息 |
| created_at | DATETIME | 创建时间 |
| deleted | TINYINT | 逻辑删除 |

#### chat_message_attachments

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| message_id | VARCHAR(128) | 所属消息 |
| file_url | VARCHAR(500) | 文件地址 |
| file_type | VARCHAR(50) | 图片、PDF、Word 等 |
| ocr_status | VARCHAR(30) | `NOT_REQUIRED`、`PENDING`、`SUCCESS`、`FAILED` |
| ocr_text | MEDIUMTEXT | OCR 结果 |
| ocr_provider | VARCHAR(50) | OCR 来源 |
| created_at | DATETIME | 创建时间 |

#### agent_runs

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| run_id | VARCHAR(128) | 对外 Agent 运行 ID，唯一 |
| conversation_id | VARCHAR(128) | 来源会话 |
| user_id | BIGINT | 发起用户 |
| agent_type | VARCHAR(50) | `WORK_ORDER_DRAFT` |
| status | VARCHAR(30) | `CREATED`、`RUNNING`、`WAITING_CONFIRMATION`、`SUCCEEDED`、`FAILED`、`CANCELLED` |
| input_json | JSON | 运行输入 |
| output_json | JSON | 运行结果 |
| error_message | VARCHAR(1000) | 失败原因 |
| created_at / updated_at | DATETIME | 时间字段 |

#### agent_run_steps

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| run_id | VARCHAR(128) | 所属 Agent 运行 |
| step_index | INT | 步骤序号 |
| step_type | VARCHAR(50) | `PLAN`、`TOOL_CALL`、`TOOL_RESULT`、`MODEL_DELTA`、`DRAFT_CREATED` |
| tool_name | VARCHAR(100) | 工具名称，可选 |
| status | VARCHAR(30) | `RUNNING`、`SUCCESS`、`FAILED` |
| request_json | JSON | 工具入参 |
| response_json | JSON | 工具出参 |
| created_at | DATETIME | 创建时间 |

#### work_order_drafts

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| draft_no | VARCHAR(64) | 草稿编号 |
| run_id | VARCHAR(128) | 生成该草稿的 Agent 运行 ID |
| conversation_id | VARCHAR(128) | 来源会话 |
| user_id | BIGINT | 创建人 |
| device_id | BIGINT | 设备 ID |
| device_name | VARCHAR(120) | 设备名称 |
| fault_phenomenon | TEXT | 故障现象 |
| ai_judgement | TEXT | AI 判断 |
| suggested_steps_json | JSON | 建议步骤 |
| safety_notes_json | JSON | 安全注意事项 |
| references_json | JSON | 引用来源 |
| status | VARCHAR(30) | `DRAFT`、`CONFIRMED`、`SUBMITTED`、`ABANDONED` |
| created_at / updated_at | DATETIME | 时间字段 |

### 4.3 持久化方案

推荐使用 MySQL + Redis 的组合：

- MySQL：持久化会话、消息、Agent 运行、工具调用、工单草稿和审核轨迹。
- Redis：缓存最近会话上下文、SSE 运行状态、幂等锁、短期进度状态。
- 本地存储或 OSS：保存图片、PDF、Word 等附件。

`ConversationContextService` 后续应从纯内存实现升级为：

- 读取最近 N 条消息：优先 Redis，未命中则查 MySQL。
- 写入消息：先落 MySQL，再刷新 Redis。
- 多实例部署：Redis 作为热上下文共享层，避免实例间上下文不一致。

### 4.4 隐私与安全考虑

- 会话查询必须按 `user_id` 和角色过滤，普通用户只能看自己的会话。
- 管理员/审核员查看 AI 反馈时，应只展示审核所需字段，避免泄露无关对话。
- 附件和 OCR 文本可能包含设备编号、联系人、手机号等敏感信息，应支持脱敏展示。
- API Key 只允许从环境变量读取，禁止写入消息、日志和数据库。
- 对话、附件、Agent 运行记录应支持逻辑删除和保留期限策略。
- SSE 事件中不要输出底层异常堆栈，不输出模型内部推理链，只输出可审计的计划、工具结果和最终答案。

## 5. 普通问答到智能开单 Agent 的衔接

### 5.1 业务边界

普通问答负责诊断建议和知识解释；智能开单负责基于已有对话生成工单草稿。

关键原则：

- 普通问答不会自动创建工单。
- 用户点击“智能开单”后，才启动 Agent。
- Agent 只生成草稿，最终提交必须由用户确认。
- 不引入“上级派单”状态流转，保持现场自主建单模式。

### 5.2 状态流转

推荐状态流如下：

```text
普通问答会话 ACTIVE
    -> 用户点击智能开单
    -> 创建 agent_run: CREATED
    -> Agent 读取上下文并规划: RUNNING
    -> 调用 OCR / 知识检索 / SOP 工具: RUNNING
    -> 生成 work_order_draft: WAITING_CONFIRMATION
    -> 用户编辑并确认: CONFIRMED
    -> 提交正式工单: SUBMITTED
```

失败或取消路径：

```text
RUNNING -> FAILED
RUNNING -> CANCELLED
WAITING_CONFIRMATION -> ABANDONED
```

### 5.3 上下文衔接

智能开单 Agent 启动时，后端应读取：

- `conversationId` 对应的用户消息和 AI 回复。
- 用户选择的关键消息范围，避免把无关闲聊带入工单。
- 附件 OCR 结果、图片识别结果。
- 当前设备 ID、设备型号、设备名称。
- 已检索到的知识引用、SOP 模板和安全注意事项。

推荐前端传入：

```json
{
  "conversationId": "conv-20260519-0001",
  "selectedMessageIds": ["msg-001", "msg-002", "msg-003"],
  "deviceId": 10001,
  "deviceModel": "DX-2025",
  "stream": true
}
```

如果 `selectedMessageIds` 为空，后端默认取最近一段有效对话，但必须限制最大消息数和 token 数。

## 6. 推荐接口设计

### 6.1 会话创建

```http
POST /api/chat/sessions
```

请求：

```json
{
  "mode": "CHAT",
  "title": "DX-2025 控制柜 E03 报警"
}
```

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "conversationId": "conv-20260519-0001"
  }
}
```

### 6.2 流式问答增强

保留现有：

```http
POST /api/ai/chat
```

建议请求扩展：

```json
{
  "conversationId": "conv-20260519-0001",
  "prompt": "E03 报警应该先检查什么？",
  "deviceId": 10001,
  "attachments": []
}
```

建议 SSE 事件：

```text
event: session
data: {"conversationId":"conv-20260519-0001","messageId":"msg-a001"}

event: message
data: {"type":"delta","content":"建议先确认温度传感器、"}

event: done
data: {"conversationId":"conv-20260519-0001","messageId":"msg-a001","answer":"建议先确认温度传感器、散热风道和负载状态。"}
```

兼容策略：

- 当前前端仍可消费纯文本 `message`。
- 新前端优先识别 JSON SSE。
- 后端可通过请求头或参数控制 `streamFormat=plain/json`。

### 6.3 启动智能开单 Agent

```http
POST /api/agent/work-orders/draft
```

请求：

```json
{
  "conversationId": "conv-20260519-0001",
  "selectedMessageIds": ["msg-u001", "msg-a001"],
  "deviceId": 10001,
  "deviceModel": "DX-2025",
  "stream": true
}
```

响应：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "runId": "run-20260519-0001",
    "status": "CREATED"
  }
}
```

### 6.4 Agent 运行流

```http
GET /api/agent/runs/{runId}/stream
```

SSE 示例：

```text
event: step
data: {"runId":"run-20260519-0001","type":"PLAN","content":"准备提取故障现象、设备信息和建议步骤。"}

event: tool_call
data: {"runId":"run-20260519-0001","toolName":"knowledge_search","input":{"deviceId":10001,"topK":5}}

event: tool_result
data: {"runId":"run-20260519-0001","toolName":"knowledge_search","status":"SUCCESS","summary":"命中 3 条控制柜 E03 相关知识。"}

event: draft
data: {"runId":"run-20260519-0001","draftNo":"WDRAFT202605190001","status":"DRAFT"}

event: done
data: {"runId":"run-20260519-0001","status":"WAITING_CONFIRMATION"}
```

### 6.5 查询工单草稿

```http
GET /api/work-order-drafts/{draftNo}
```

### 6.6 确认草稿

```http
POST /api/work-order-drafts/{draftNo}/confirm
```

请求：

```json
{
  "deviceName": "DX-2025 电机控制柜",
  "faultPhenomenon": "E03 报警、温升异常、风扇异响",
  "aiJudgement": "疑似散热不良或温度传感器漂移",
  "confirmedSteps": [],
  "remark": "现场已停机断电"
}
```

### 6.7 提交正式工单

```http
POST /api/work-orders
```

该接口应只接收用户确认后的最终数据，不能直接信任模型输出。

## 7. 后端推荐架构

### 7.1 分层结构

```text
Controller
  ChatSessionController
  AiController
  AgentWorkOrderController
  WorkOrderDraftController

Service
  ChatSessionService
  LanguageModelService
  AgentOrchestratorService
  AgentToolRegistry
  OcrService
  WorkOrderDraftService

Tool Adapter
  KnowledgeSearchTool
  OcrTool
  SopTemplateTool
  WorkOrderDraftTool

Persistence
  chat_sessions
  chat_messages
  chat_message_attachments
  agent_runs
  agent_run_steps
  work_order_drafts
```

### 7.2 Agent 编排职责

`AgentOrchestratorService` 负责：

- 校验当前用户是否拥有会话访问权限。
- 读取对话上下文和附件 OCR 结果。
- 根据设备信息调用知识检索和 SOP 工具。
- 调用模型抽取结构化工单草稿。
- 写入 `agent_runs`、`agent_run_steps`、`work_order_drafts`。
- 通过 SSE 输出可审计事件。

`LanguageModelService` 仍只作为模型适配层，不承载业务编排。

### 7.3 工具注册

建议每个工具实现统一接口：

```java
public interface AgentTool {
    String name();
    AgentToolResult execute(AgentToolContext context, Map<String, Object> input);
    boolean requiresConfirmation();
}
```

工具建议：

- `knowledge_search`：调用 `KnowledgeSearchService`。
- `ocr_extract`：调用 `OcrService`。
- `sop_template`：调用 `SopService.getTemplate`。
- `work_order_draft`：调用 `WorkOrderDraftService` 生成草稿。

有副作用的工具必须设置 `requiresConfirmation = true`，例如正式提交工单、提交 SOP 执行记录、审核知识文档。

## 8. 关键实现步骤

1. 新增会话与消息表：`chat_sessions`、`chat_messages`、`chat_message_attachments`。
2. 改造 `ConversationContextService`：从内存 Map 改为 MySQL + Redis 组合读取最近上下文。
3. 增强流式问答：SSE 首包返回 `conversationId` 和 `messageId`，结束时写入 assistant 消息。
4. 新增 `OcrService` 抽象：先实现第三方 API 版本，保留本地模型适配点。
5. 新增 Agent 表：`agent_runs`、`agent_run_steps`、`work_order_drafts`。
6. 新增 `AgentOrchestratorService` 和 `AgentToolRegistry`。
7. 实现智能开单 Agent：读取对话、调用 OCR、检索知识、生成草稿、等待用户确认。
8. 补齐正式工单实体和 Mapper，确保最终提交落库。
9. 补充 Knife4j 文档、接口示例和基础集成测试。

## 9. 潜在风险与规避措施

| 风险 | 影响 | 规避措施 |
| --- | --- | --- |
| 第三方 OCR 数据出域 | 可能涉及设备、人员和现场隐私 | 敏感图片脱敏、权限控制、保留本地 OCR 备选 |
| 会话串话 | 用户看到其他人的上下文 | `conversationId` 必须绑定 `userId`，禁止全局默认会话进入生产 |
| SSE 中断 | 前端拿不到完整结果 | `agent_runs` 持久化状态，支持按 `runId` 查询结果和重连 |
| 模型幻觉 | 生成错误工单 | 强制引用知识来源，草稿必须人工确认 |
| OCR 误识别 | 设备型号或故障现象错误 | 保存置信度，低置信度字段要求人工确认 |
| 工具调用副作用 | Agent 误提交工单或记录 | 所有写操作必须 `requiresConfirmation` |
| 向量检索未完成 | Agent 上下文不可靠 | 优先实现真实向量检索和文档解析 |
| 成本和延迟 | OCR、模型、检索调用变慢变贵 | 缓存 OCR 结果、限制 topK、复用上下文摘要 |
| 数据保留过长 | 隐私和合规压力 | 支持逻辑删除、归档、脱敏和保留期限 |

## 10. 推荐落地顺序

优先级从高到低：

1. 修正会话设计：避免 `mvp-chat` 共享会话，新增后端会话和消息持久化。
2. 增强 SSE 协议：补 `conversationId`、`messageId`、`done`、`error` 事件。
3. 抽象 OCR：先接第三方 API，形成可替换接口。
4. 补齐真实检索：实现向量检索和 PDF/Word/OCR 文本入库。
5. 建设 Agent 编排层：实现智能开单草稿生成。
6. 建设人工确认与正式工单提交闭环。

总体建议：普通问答继续保持轻量，智能开单作为独立 Agent 能力建设；二者通过 `conversationId`、`messageId`、`runId` 和工单草稿表衔接，避免把复杂业务状态塞进普通聊天接口。
