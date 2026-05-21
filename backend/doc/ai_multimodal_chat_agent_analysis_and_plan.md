# AI 多模态问答 / Agent 现状分析与分步改造方案

编写日期：2026-05-21  
适用范围：`backend/`  
依据文档：`AGENTS.md`、`mvp_status_and_next_plan.md`、`soul.md`、当前 Java 后端代码

## 1. 文档目的

本文档用于回答以下问题，并作为后续逐步实施的执行底稿：

1. 当前大模型回答能力是如何实现的。
2. 基础 Prompt 目前在哪里、内容是什么、如何拼接调用。
3. 基础 Prompt 应该如何优化。
4. 如何实现“大模型同步检索知识库 + 识别图片 + 整合输出”。
5. 当前代码里的“Agent”能力现状是什么，缺什么。
6. `AiFeedback` 反馈数据如何用于后续回答质量提升。
7. 后续应按什么顺序一步步改造。

本文档只基于现有代码和文档做分析，不代表这些能力已经全部实现。

---

## 2. 本次前端代码拉取结果

已在仓库根目录执行：

```powershell
git pull --ff-only origin main
```

结果：

- 仓库从 `0af05a8` 快进到 `27f6c48`。
- 本次远端更新仅涉及 `frontend/` 与 `yuangong/` 目录。
- 本地已有未提交的后端改动未被覆盖。
- 当前 `backend/` 仍然存在未提交工作树改动，后续实施时需要避免误覆盖。

---

## 3. 当前大模型回答功能实现逻辑

### 3.1 入口与主链路

当前 AI 问答主入口在：

- `src/main/java/com/it/g/aifix/controller/AiController.java`

核心接口：

- `POST /api/ai/chat`
- `POST /api/ai/chat/stream`

两者都调用：

- `LanguageModelService.streamChat(conversationId, prompt)`

实际实现类为：

- `src/main/java/com/it/g/aifix/service/model/QwenModelService.java`

主调用链如下：

```text
AiController
  -> QwenModelService.streamChat / chat
    -> ConversationContextService.startTurn
      -> 创建/获取会话
      -> 组装 system + history + 当前用户消息
      -> 落库用户消息
    -> 调用 DashScope Qwen 模型
    -> ConversationContextService.completeTurn
      -> 落库 assistant 消息
```

### 3.2 当前基础 System Prompt 定义位置

定义位置：

- `src/main/java/com/it/g/aifix/service/model/ConversationContextService.java`

当前定义代码：

```java
private static final String SYSTEM_PROMPT = "你是设备检修知识检索与问答系统的专业助手，回答要简洁、准确、可执行。";
```

说明：

- 当前 Prompt 是硬编码常量。
- 不在配置文件中。
- 不在数据库中。
- 没有按场景、角色、设备类型动态切换。

### 3.3 当前 Prompt 的拼接方式

拼接逻辑位于：

- `ConversationContextService.buildMessages(String conversationId, String prompt)`

当前顺序为：

1. 放入一条 system 消息。
2. 加载该会话最近 10 条历史消息。
3. 加入当前用户提问。

等价逻辑：

```text
messages = [
  { role: "system", content: SYSTEM_PROMPT },
  ...recentHistory,
  { role: "user", content: currentPrompt }
]
```

### 3.4 当前默认用户 Prompt

若前端没有传 prompt，系统会使用默认值：

```java
"请结合当前设备故障现象给出诊断建议。"
```

定义位置：

- `ConversationContextService.normalizePrompt`

### 3.5 当前模型调用方式

模型配置位于：

- `src/main/resources/application.yml`

当前默认模型：

- 聊天模型：`qwen3.6-flash`
- 视觉模型：`qwen-vl-plus`
- 向量模型：`text-embedding-v4`

调用逻辑位于：

- `QwenModelService.executeChat`
- `QwenModelService.doStreamChat`

分支规则：

- 当聊天模型名以 `qwen3.6` 或 `qwen3.5` 开头时，纯文本聊天也走 `MultiModalConversation`。
- 否则走 `Generation`。

这是为了规避 `AGENTS.md` 中已记录的 DashScope 接口兼容问题。

### 3.6 当前 SSE 输出协议

流式问答通过 `SseEmitter` 返回四类事件：

- `session`
- `message`
- `done`
- `error`

事件中会携带：

- `conversationId`
- `messageId`
- `userMessageId` 或 `content` 或 `answer` 或 `error`

### 3.7 当前会话记忆逻辑

当前上下文记忆位于：

- `chat_sessions`
- `chat_messages`

由 `ConversationContextService` 管理。

能力现状：

- 仅保留最近 10 条消息。
- 没有摘要压缩。
- 没有长期记忆。
- 没有知识证据缓存。
- `metadata_json` 目前只记录 `role/modelName/streamed`。

### 3.8 当前聊天能力的边界

当前 `/api/ai/chat` 还不是完整 RAG 问答，原因如下：

1. 聊天主链路里没有调用 `KnowledgeSearchService`。
2. 聊天主链路里没有调用图片识别。
3. 当前 system prompt 没有注入知识库证据块。
4. 没有工具规划、工具路由和中间推理状态。

结论：

- 当前能力本质上是“带会话历史的模型问答”。
- 不是“知识库增强问答”。
- 更不是“完整 Agent”。

---

## 4. 当前知识库与图片识别能力现状

### 4.1 知识库检索入口

知识检索入口在：

- `src/main/java/com/it/g/aifix/controller/KnowledgeSearchController.java`

接口：

- `POST /api/knowledge/search`

支持输入：

- `text`
- `deviceModel`
- `topK`
- `image`

### 4.2 当前知识检索流程

核心实现：

- `src/main/java/com/it/g/aifix/service/KnowledgeSearchService.java`

流程如下：

1. 根据 `deviceModel` 解析设备。
2. 如有图片，先存储图片，再调用视觉模型提取图片线索。
3. 把 `text + deviceModel + imageInsight` 拼成检索 query。
4. 先尝试 embedding 检索。
5. 若 embedding 检索为空，则回退到文本匹配检索。
6. 返回命中的文档分块列表。

### 4.3 当前图片识别流程

视觉模型入口：

- `VisionModelService.extractTextFromImage`
- 实现位于 `QwenModelService.extractTextFromImage`

默认视觉提示词：

```text
请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。
```

在知识检索场景下，使用了另一个更具体的提示词：

```text
请提取图片中的设备型号、故障现象、铭牌文字和可见风险点。
```

### 4.4 当前向量检索实现状态

向量接口定义在：

- `src/main/java/com/it/g/aifix/service/vector/VectorStoreService.java`

实现类为：

- `src/main/java/com/it/g/aifix/service/vector/MilvusVectorStoreService.java`

现状：

- `upsertChunks` 目前只是把 chunk 标记为已索引。
- `search(List<Double> queryVector, ...)` 当前直接返回空列表。
- `searchByText(String queryText, ...)` 走的是本地文本包含打分，不是真正的向量召回。

结论：

- 当前“知识库检索”已具备接口形态和数据链路。
- 但真正的 Milvus / DashVector 向量召回还没有落地完成。

### 4.5 当前文档入库流程

文档入库能力在：

- `KnowledgeDocumentService`
- `DocumentIndexingService`

现状：

1. 文档审核通过后，创建索引任务。
2. 文档被切块后写入 `knowledge_document_chunks`。
3. 之后走向量存储服务。

但文档解析能力仍有限：

- TXT 可读取全文。
- PDF / Word / 图片当前没有真正全文解析。
- 当前只会写入“标题、文件名、文件类型、待接入专用解析器/OCR”的说明性文本。

这与 `mvp_status_and_next_plan.md` 的未完成项一致。

---

## 5. 当前基础 Prompt 的问题与优化方向

### 5.1 当前 Prompt 存在的问题

当前 Prompt 只有一句：

`你是设备检修知识检索与问答系统的专业助手，回答要简洁、准确、可执行。`

主要问题：

1. 角色边界太弱。
2. 没有限制输出结构。
3. 没有安全优先原则。
4. 没有知识库优先原则。
5. 没有幻觉控制要求。
6. 没有明确要求区分“事实 / 推断 / 待确认”。
7. 没有异常兜底语义。
8. 没有针对多模态输入的融合规范。

### 5.2 建议的 Prompt 优化维度

#### 5.2.1 角色设定

建议明确：

- 你是工业设备检修助手。
- 你的目标是帮助维修人员进行安全、可执行的故障分析。
- 你不能替代现场确认、带电检测审批或安全制度。

#### 5.2.2 回答风格

建议明确：

- 先给结论，再给依据。
- 优先输出步骤化建议。
- 使用简短、明确、可执行的措辞。
- 避免泛泛而谈。

#### 5.2.3 知识库约束

建议明确：

- 如果提供了知识库证据，必须优先基于证据回答。
- 不得捏造手册页码、设备参数、故障码含义。
- 如果知识不足，必须明确说明“以下为通用经验判断”。

#### 5.2.4 上下文使用

建议把上下文拆成四类：

- 用户当前问题
- 会话历史摘要
- 图片识别结果
- 知识库命中片段

这样比把所有文本平铺成一段更稳。

#### 5.2.5 幻觉控制

建议要求模型输出时显式区分：

- 已知事实
- 可能原因
- 待确认项

并要求：

- 不确定时直接说不确定。
- 不要补全不存在的设备信息。

#### 5.2.6 输出格式

建议固定成如下结构：

```text
一、初步判断
二、主要依据
三、建议排查步骤
四、安全风险提示
五、仍需补充的信息
```

如命中知识库，可增加：

```text
六、参考知识来源
```

#### 5.2.7 异常兜底

当检索或视觉失败时，不应静默吞掉，应让模型知道：

- 图片未成功识别
- 知识库未命中
- 当前回答仅基于用户文字描述

### 5.3 建议的 Prompt 结构化方案

建议把 Prompt 拆成：

1. 固定 system prompt
2. 本轮运行时上下文块
3. 用户问题

建议示意：

```text
[系统角色]
你是工业设备检修问答助手...

[回答规则]
1. 优先安全
2. 优先使用知识证据
3. 不确定时明确说明
4. 输出采用固定结构

[本轮上下文]
设备型号：...
图片识别：...
知识依据：...
会话摘要：...

[用户问题]
...
```

### 5.4 推荐的第一版可落地 Prompt 草案

```text
你是面向工业设备检修场景的专业问答助手。你的首要目标是帮助维修人员在保证安全的前提下，给出简洁、准确、可执行的故障分析建议。

请严格遵守以下规则：
1. 优先安全，涉及停机、断电、挂牌、残余能量释放等事项时必须先提醒。
2. 如提供了知识库依据、图片识别结果或设备型号，优先基于这些信息回答，不得忽略。
3. 不得编造设备参数、手册内容、故障码定义、零部件型号或现场事实。
4. 若证据不足，明确说明“信息不足”或“以下为通用经验判断，需现场复核”。
5. 将内容区分为“已知事实、可能原因、建议步骤、风险提示、待补充信息”。
6. 回答要短句、步骤化、可执行，避免空泛表述。

请按以下格式输出：
一、初步判断
二、主要依据
三、建议排查步骤
四、安全风险提示
五、仍需补充的信息
六、参考知识来源（如有）
```

---

## 6. 如何实现“大模型同步检索知识库 + 识别图片 + 整合输出”

### 6.1 目标能力定义

目标不是把检索接口和聊天接口并排存在，而是形成一条统一编排链路：

```text
用户请求
  -> 图片识别
  -> 检索 query 构造
  -> 知识库召回
  -> 证据整理
  -> Prompt 拼接
  -> 大模型生成答案
  -> 会话与证据落库
```

### 6.2 推荐的统一入口

建议未来统一到：

- `POST /api/ai/chat`

请求体建议扩展为：

- `conversationId`
- `prompt`
- `deviceModel`
- `image` 或 `imageUrl`
- `topK`
- `useKnowledge`
- `useVision`

其中：

- SSE 仍然保留。
- 只是让聊天接口本身具备检索与图像能力。

### 6.3 推荐的后端编排流程

#### 第一步：接收请求

控制器接收文本、设备型号、图片等输入，交给编排服务。

建议新增服务：

- `ChatOrchestratorService`

#### 第二步：预处理与入参标准化

包括：

- prompt 规范化
- deviceModel 标准化
- 图片上传与 URL 生成
- topK 限制

#### 第三步：图片识别

若存在图片且开启视觉能力：

1. 调用 `VisionModelService`
2. 提取：
   - 设备型号
   - 铭牌信息
   - 故障现象
   - 可见风险点

输出为 `imageInsight`。

#### 第四步：构造检索 Query

建议把检索 query 分成三个来源：

- 用户问题文本
- 设备型号
- 图片识别摘要

然后生成统一 retrieval query。

#### 第五步：知识库检索

调用 `KnowledgeSearchService`，建议返回：

- queryText
- imageInsight
- 命中文档列表
- chunk 片段
- 分数
- 文档标题/URL

#### 第六步：证据重排与截断

对命中的知识块做：

- 去重
- 相似分合并
- 最大 token 截断
- 保留最有用的前 N 条

否则后续 Prompt 容易过长。

#### 第七步：构造最终模型上下文

建议组织成固定块：

```text
【设备型号】
...

【图片识别结果】
...

【知识库依据】
1. 文档A：...
2. 文档B：...

【会话历史摘要】
...

【用户问题】
...
```

#### 第八步：调用大模型生成答案

Qwen 只负责基于结构化上下文生成答案。

此时模型不再“裸答”，而是“证据增强后再答”。

#### 第九步：返回 SSE 并落库

建议把以下信息一起落库到消息元数据：

- deviceModel
- imageInsight
- retrievalQuery
- 命中的 documentId 列表
- 命中的 chunkId 列表
- topK
- 是否启用视觉
- 是否命中知识库

### 6.4 需要改造的模块

#### 控制层

- 扩展 `ChatRequest`
- 保持 `/api/ai/chat` 作为主入口
- 明确 multipart / json 两种调用模式

#### 编排层

- 新增 `ChatOrchestratorService`
- 负责视觉、检索、Prompt 组装、模型调用

#### 模型层

- `QwenModelService` 保持“模型适配器”角色
- 不建议让它继续承担业务编排职责

#### 会话层

- `ConversationContextService` 需要支持更丰富的 `metadata_json`
- 后续最好支持历史摘要，而非只取最近 10 条消息

#### 检索层

- `KnowledgeSearchService` 需要从“独立接口服务”升级为“可被聊天主链复用的检索组件”
- `VectorStoreService` 需要完成真实向量召回实现

#### 文档解析层

- `DocumentIndexingService` 需要补全 PDF / Word / 图片 OCR 解析
- 否则知识库质量上不去，RAG 很难稳定

---

## 7. 当前 Agent 业务逻辑现状与目标形态

### 7.1 当前代码里实际存在的能力

当前代码里存在的是：

1. 会话持久化
2. 模型问答
3. 独立知识检索
4. 独立图片识别
5. 反馈入库与审核

### 7.2 当前代码里不存在的真正 Agent 能力

以下能力当前并未真正存在：

1. 任务规划
2. 自动决定是否检索
3. 自动决定是否调用视觉模型
4. 多工具串联推理
5. 中间状态管理
6. 失败后重试策略编排
7. 反馈驱动在线策略更新

结论：

- 当前系统不是完整 Agent。
- 当前更准确的定义是“具备会话、检索、视觉、反馈等离散能力的 AI 后端”。

### 7.3 目标 Agent 的推荐结构

后续如要做真正 Agent，建议至少包含以下环节：

#### 1. 任务规划

判断当前问题属于：

- 纯文本问答
- 文本 + 知识检索
- 文本 + 图片识别
- 文本 + 图片 + 检索联合回答

#### 2. 工具调用策略

工具清单可包括：

- `knowledge_search`
- `vision_extract`
- `conversation_memory`
- `feedback_reference`

#### 3. 知识库检索

按设备型号、关键词和图片线索共同召回。

#### 4. 图像理解

提取铭牌、报警画面、设备外观异常、危险状态。

#### 5. 上下文记忆

短期：

- 当前会话最近消息

长期：

- 历史会话摘要
- 用户偏好
- 设备历史问题

#### 6. 回答生成

按“结构化证据 -> 结构化回答”的方式输出。

#### 7. 反馈闭环

对用户纠错、审核通过内容和失败案例形成后续优化素材。

### 7.4 推荐的 Agent 落地边界

建议不要一开始就做“自主长链 Agent”，而是先做“受控编排式 Agent”：

- 后端决定何时调用哪些工具
- 模型只负责证据理解与自然语言生成

这样可控性更高，也更适合当前项目阶段。

---

## 8. `AiFeedback` 模块的现状与后续利用方式

### 8.1 当前反馈实体结构

实体位于：

- `src/main/java/com/it/g/aifix/entity/AiFeedback.java`

核心字段：

- `conversationId`
- `messageId`
- `submitterId`
- `deviceId`
- `questionText`
- `originalAnswer`
- `correctedAnswer`
- `feedbackStatus`
- `reviewerId`
- `reviewRemark`
- `rejectReason`
- `reviewedAt`
- `indexedDocumentId`

### 8.2 当前已实现的闭环

当前流程位于：

- `AiFeedbackController`
- `AuditFeedbackController`
- `AiFeedbackService`

流程如下：

1. 用户提交 AI 回答纠错。
2. 反馈进入待审核状态。
3. 审核通过后，将“问题 + 修正答案”写成文本知识。
4. 该文本进入 `knowledge_documents`。
5. 之后触发文档分块和索引流程。

这是一个很明确的“人工纠错 -> 知识库补充”闭环。

### 8.3 当前闭环的价值

它至少解决了一个关键问题：

- 模型原始回答不准时，系统允许人工把正确答案沉淀进知识库。

这比简单记录投诉更有价值。

### 8.4 当前反馈链路的不足

1. 没有错误类型标签。
2. 没有把反馈用于 Prompt 优化统计。
3. 没有把反馈用于自动评测集构建。
4. 没有把反馈与具体检索证据关联。
5. 没有区分“模型回答错”还是“知识库没命中”。

### 8.5 推荐的后续利用方式

#### 5.1 人工纠错沉淀

审核通过的反馈继续进入知识库，这是必须保留的。

#### 5.2 Prompt 迭代依据

按反馈高频问题分析：

- 是否答非所问
- 是否缺少安全提醒
- 是否过度自信
- 是否没有引用知识证据
- 是否步骤不完整

这些都能直接反推 system prompt 的改造方向。

#### 5.3 知识库补充依据

按 `deviceId`、问题类型、故障码、文档来源统计知识缺口，形成知识建设清单。

#### 5.4 评估闭环

用以下数据构造离线评测集：

- `questionText`
- `originalAnswer`
- `correctedAnswer`

后续每改一次 Prompt、检索策略或视觉策略，都可以回放这些样本做对比评估。

#### 5.5 质量归因

后续建议新增分类字段，用于区分：

- 幻觉
- 知识未命中
- 图片识别错误
- 回答结构差
- 安全提醒缺失
- 与设备型号不匹配

这样才能精确优化。

---

## 9. 现状问题清单

结合当前代码，至少有以下关键问题需要在实施前明确：

### 9.1 聊天主链路未接入检索与视觉

这是当前最核心的能力缺口。

### 9.2 基础 Prompt 过弱且硬编码

不利于持续迭代，也不利于不同场景切换。

### 9.3 向量检索未真正落地

`MilvusVectorStoreService.search(...)` 当前返回空。

### 9.4 文档全文解析能力不足

PDF / Word / 图片 OCR 未真正接入，影响知识质量。

### 9.5 会话记忆过浅

只有最近 10 条消息，没有摘要。

### 9.6 缺少受控编排层

当前 `QwenModelService` 同时承担模型适配与部分业务流程，不利于后续演进。

### 9.7 同步聊天门面存在参数错位问题

`MvpFacadeController` -> `MvpFacadeService.chat` 当前参数语义不一致，存在把 `conversationId` 当成 `question` 使用的风险。

---

## 10. 推荐的分步实施顺序

以下顺序适合“你接下来要一步步执行”的场景，建议严格按顺序推进。

### 第 1 步：先重构 Prompt 管理

目标：

- 把 system prompt 从硬编码常量中抽离。
- 支持统一维护和后续迭代。

建议动作：

1. 新增 Prompt 配置类或模板服务。
2. 将当前固定 prompt 改为可配置加载。
3. 定义第一版标准 system prompt 模板。

验收标准：

- 聊天仍可正常回答。
- Prompt 不再写死在 `ConversationContextService` 常量中。

### 第 2 步：新增聊天编排层

目标：

- 让聊天主链不再直接只接 prompt。

建议动作：

1. 新增 `ChatOrchestratorService`。
2. 将 `QwenModelService` 收缩为模型调用适配器。
3. 聊天入口先统一收敛到编排层。

验收标准：

- 控制层只调编排层。
- 编排层可决定是否启用检索和视觉。

### 第 3 步：把知识检索正式接入聊天主链

目标：

- 聊天不再裸答，而是先检索再答。

建议动作：

1. 复用 `KnowledgeSearchService`。
2. 把 topK 结果整理成证据块。
3. 注入到最终 Prompt。

验收标准：

- 聊天回答中能稳定使用知识库命中内容。
- 当未命中知识库时能给出明确降级说明。

### 第 4 步：把图片识别正式接入聊天主链

目标：

- 文本 + 图片 + 知识 联合作答。

建议动作：

1. 扩展聊天请求支持图片。
2. 接入 `VisionModelService`。
3. 将 `imageInsight` 纳入检索 query 和最终 Prompt。

验收标准：

- 有图时能识别设备线索并影响最终回答。

### 第 5 步：补齐向量检索真实实现

目标：

- 用真实 Milvus / DashVector 代替当前本地文本打分兜底。

建议动作：

1. 完成 `VectorStoreService.search` 实现。
2. 建立 chunk embedding 写入和召回逻辑。
3. 保留文本检索作为兜底。

验收标准：

- 向量召回有真实结果。
- 文本匹配只作为 fallback。

### 第 6 步：补齐文档解析能力

目标：

- 提高知识库质量。

建议动作：

1. 接入 PDF 解析。
2. 接入 Word 解析。
3. 接入 OCR。

验收标准：

- `knowledge_documents` 中非 TXT 文档也能产生有效 chunk 文本。

### 第 7 步：增强会话记忆与元数据

目标：

- 支撑更稳的多轮对话。

建议动作：

1. 扩展 `metadata_json`。
2. 记录检索与视觉证据。
3. 增加历史摘要机制。

验收标准：

- 历史对话不会无限膨胀。
- 重要上下文可持续保留。

### 第 8 步：构建反馈驱动的评估闭环

目标：

- 让 `AiFeedback` 不止用于补知识，还能用于量化优化效果。

建议动作：

1. 构建反馈样本集。
2. 给反馈加错误类型标签。
3. 对 Prompt / 检索策略迭代做回归测试。

验收标准：

- 每次优化后都能比较“优化前后”的回答质量。

---

## 11. 推荐的阶段性交付物

为了让实施过程可控，建议每一步都产出明确交付物：

### 阶段 A：Prompt 与聊天编排

交付物：

- Prompt 模板文件/服务
- 聊天编排服务
- 更新后的接口文档

### 阶段 B：RAG 接入

交付物：

- 聊天主链检索接入
- 证据格式规范
- 检索失败兜底策略

### 阶段 C：多模态接入

交付物：

- 图片识别接入
- 图片 + 文本 + 知识 联合回答

### 阶段 D：索引与解析增强

交付物：

- 真正向量召回
- OCR/PDF/Word 解析

### 阶段 E：反馈评测闭环

交付物：

- 反馈分类
- 评测样本集
- 质量报表或回归脚本

---

## 12. 实施时需要特别遵守的项目约束

根据 `AGENTS.md` 与 `soul.md`，后续执行时应继续遵守：

1. 数据库结构变更必须配套增量迁移。
2. 时间字段统一使用 `java.time.LocalDateTime`。
3. 聊天模型仍需遵守 `qwen3.6/qwen3.5` 走多模态接口的约束。
4. 后端只在 `backend/` 范围内修改。
5. 优先维持三层架构清晰，不要把业务逻辑塞回 Controller。

---

## 13. 总结

当前系统已经具备以下基础：

- 会话问答
- SSE 流式输出
- 独立图片识别
- 独立知识检索
- 文档审核与索引
- AI 反馈回灌知识库

但它距离目标中的“多模态 RAG 问答 Agent”还有明显差距，最关键的缺口有四个：

1. 聊天主链未接入检索和视觉。
2. Prompt 过弱且硬编码。
3. 向量召回未真正落地。
4. 文档解析质量不足。

建议后续严格按以下主顺序推进：

```text
Prompt 管理
  -> 聊天编排层
  -> 聊天接入知识检索
  -> 聊天接入图片识别
  -> 补齐真实向量检索
  -> 补齐文档解析/OCR
  -> 增强会话记忆
  -> 建立反馈评估闭环
```

这条路线和当前项目状态、现有代码结构、以及 `mvp_status_and_next_plan.md` 中记录的未完成项是对齐的。
