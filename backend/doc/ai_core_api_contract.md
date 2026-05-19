# AI 核心接口文档（前后端联调版）

> 适用范围：当前 Java 后端项目中与 `LanguageModelService` 相关的 4 个核心能力，面向前后端联调与接口对齐。

## 1. 通用约定

- 基础路径：`/api`
- 鉴权方式：`Authorization: Bearer <JWT>`
- 非 SSE 接口统一返回 `ApiResponse<T>`，即 `HTTP 200 + body.code`
- SSE 接口直接返回 `text/event-stream`
- 模型运行依赖：`DASHSCOPE_API_KEY`
- 默认模型：
  - 同步/流式问答：`qwen3.6-flash`
  - 向量化：`text-embedding-v4`
  - 图像理解：`qwen-vl-plus`
- 会话说明：
  - 流式问答支持 `conversationId`
  - 当前会话上下文保存在内存中，重启后会丢失
  - `conversationId` 为空时使用默认会话

## 2. 接口总览

| 接口名称 | 方法 | 路径 | 返回形式 | 前端建议 |
| --- | --- | --- | --- | --- |
| 同步智能问答 | POST | `/api/chat` | `ApiResponse<String>` | `axios` / `fetch` |
| 流式智能问答 | POST | `/api/ai/chat` | `text/event-stream` | `EventSource` / `fetch stream` |
| 流式智能问答兼容路径 | POST | `/api/ai/chat/stream` | `text/event-stream` | 与上一个接口一致 |
| 文本向量化 | POST | `/api/ai/embedding` | `ApiResponse<Map<String, Object>>` | `axios` / `fetch` |
| 图像内容提取 | POST | `/api/ai/vision/extract` | `ApiResponse<Map<String, String>>` | `axios` / `fetch` |

## 3. 统一错误码

| code | 含义 |
| --- | --- |
| 400 | 请求参数校验失败、JSON 格式错误、业务参数缺失 |
| 401 | 缺少或无效的 JWT |
| 500 | 模型调用失败、API Key 未配置、超时、服务异常 |

> 说明：非 SSE 接口即使发生错误，HTTP 状态也通常仍为 `200`，真正的业务状态看 `body.code`。

---

## 4. 同步智能问答

**接口名**：同步智能问答  
**路径**：`POST /api/chat`  
**鉴权**：需要

### 功能描述
提供一个轻量、同步的问答入口。当前实现会固定使用内部会话 `mvp-chat` 调用大模型，适合前端快速联调和简单问答。

### 调用方式
- `Content-Type: application/json`
- `Authorization: Bearer <JWT>`

### 请求参数

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| question | String | 建议传 | 用户问题。当前实现未做强校验，缺省时会回落到默认诊断主题 |

### 请求示例
```json
{
  "question": "当前设备 E03 报警的可能原因是什么？"
}
```

### 返回结果

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| code | Integer | `200` 成功 |
| message | String | 提示信息 |
| data | String | 大模型返回的最终回答 |

### 返回示例
```json
{
  "code": 200,
  "message": "成功",
  "data": "建议优先检查温度传感器、散热风道和负载状态。"
}
```

### 异常 / 错误码
- `401`：未携带或无效 JWT
- `500`：大模型调用失败、API Key 未配置、服务异常
- `400`：仅在请求体格式异常时出现；`question` 为空时当前实现会自动兜底

### 适用场景
- MVP 联调
- 单轮问答
- 前端快速验证模型链路
- 不需要流式输出的轻量场景

### 示例说明
适合用作“问一句，回一句”的同步能力入口。当前实现对空问题会自动回落为默认诊断主题，因此更偏向联调友好而非强约束 API。

### 前端接入提示
- 直接按 JSON 提交即可
- 适合 `axios.post('/api/chat', body)` 这类调用
- 结果是普通 JSON，不需要特殊流式解析

---

## 5. 流式智能问答

**接口名**：流式智能问答  
**路径**：`POST /api/ai/chat`  
**兼容路径**：`POST /api/ai/chat/stream`  
**鉴权**：需要

### 功能描述
基于 `LanguageModelService.streamChat` 的流式问答接口，支持 SSE 分段输出，适合长回答、前端逐字渲染和多轮会话。

### 调用方式
- `Content-Type: application/json`
- `Accept: text/event-stream`
- `Authorization: Bearer <JWT>`

### 请求参数

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | String | 否 | 会话 ID。为空时使用默认会话 |
| prompt | String | 是 | 本轮用户输入，不能为空 |

### 请求示例
```json
{
  "conversationId": "conv-20260519-001",
  "prompt": "请分析控制柜 E03 告警的优先排查步骤。"
}
```

### 返回结果
- 返回类型：`SseEmitter`
- 响应类型：`text/event-stream`
- 输出方式：按 `message` 事件持续推送文本片段

### SSE 示例
```text
event: message
data: 建议先检查温度传感器和散热风道。

event: message
data: 再核对负载、电源和端子连接。

event: message
data: 最后结合历史告警记录判断是否为重复故障。
```

### 异常 / 错误码
- `400`：`prompt` 为空或请求体校验失败
- `401`：未携带或无效 JWT
- `500`：API Key 未配置、模型调用失败、超时、空输出、其他系统异常

> 流式接口在连接建立后，不再走普通 `ApiResponse` 包装。若运行期发生错误，后端会发送错误文本并关闭连接。

### 适用场景
- 长文本回答
- 前端流式渲染
- 需要上下文记忆的多轮对话
- 调试大模型实时输出

### 示例说明
该接口会在内存中维护会话历史，最多保留最近 10 条消息。当前实现适合联调和轻量多轮问答，不适合作为持久化会话存储方案。

### 前端接入提示
- 推荐用 `EventSource` 或 `fetch stream`
- 不要把它当成普通 JSON 一次性读取
- 前端应按 `message` 事件逐段拼接文本
- 如果使用 `conversationId`，前端可以把它绑定到会话页签或对话列表项
- `/api/ai/chat/stream` 与 `/api/ai/chat` 行为一致，可作为兼容路由

---

## 6. 文本向量化

**接口名**：文本向量化  
**路径**：`POST /api/ai/embedding`  
**鉴权**：需要

### 功能描述
调用向量模型把文本转换为 embedding，用于知识检索、相似度匹配、向量入库等场景。

### 调用方式
- `Content-Type: application/json`
- `Authorization: Bearer <JWT>`

### 请求参数

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| text | String | 是 | 待向量化文本，不能为空 |

### 请求示例
```json
{
  "text": "控制柜 E03 报警，温升异常，风扇有异响。"
}
```

### 返回结果

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| code | Integer | `200` 成功 |
| message | String | 提示信息 |
| data.dimension | Integer | 向量维度 |
| data.embedding | Array<Double> | 文本向量 |

### 返回示例
```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "dimension": 1536,
    "embedding": [0.0123, -0.0456, 0.0789]
  }
}
```

### 异常 / 错误码
- `400`：`text` 为空或请求校验失败
- `401`：未携带或无效 JWT
- `500`：API Key 未配置、模型调用失败、未返回 embedding、服务异常

### 适用场景
- 知识库向量化
- 语义检索
- 相似案例召回
- 文本去重和聚类

### 示例说明
该接口更适合作为后端基础能力，被知识检索、RAG、相似问题推荐等模块复用。

### 前端接入提示
- 直接按 JSON 提交即可
- 返回的是普通 JSON，可直接用 `axios` 或 `fetch`
- 不需要流式解析

---

## 7. 图像内容提取

**接口名**：图像内容提取  
**路径**：`POST /api/ai/vision/extract`  
**鉴权**：需要

### 功能描述
调用视觉模型解析图片内容，提取设备信息、铭牌文字、故障现象和可见风险点。

### 调用方式
- `Content-Type: application/json`
- `Authorization: Bearer <JWT>`

### 请求参数

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| imageUrl | String | 是 | 图片地址，需确保模型可访问 |
| prompt | String | 否 | 额外提示词。为空时使用默认识别提示 |

### 请求示例
```json
{
  "imageUrl": "https://example.com/device-fault.jpg",
  "prompt": "请识别图片中的设备铭牌、故障现象和可见风险点。"
}
```

### 返回结果

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| code | Integer | `200` 成功 |
| message | String | 提示信息 |
| data.content | String | 图像识别结果 |

### 返回示例
```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "content": "图片显示为 DX-2025 控制柜，铭牌编号清晰可见，左上区域有温升痕迹，建议检查散热风道和负载状态。"
  }
}
```

### 异常 / 错误码
- `400`：`imageUrl` 为空或请求校验失败
- `401`：未携带或无效 JWT
- `500`：API Key 未配置、视觉模型调用失败、上传文件异常、空输出、服务异常

### 适用场景
- 设备铭牌识别
- 故障照片分析
- 现场图片辅助诊断
- 图像转文本后的工单草稿生成

### 示例说明
若未传 `prompt`，后端会使用默认提示词，重点识别设备信息、铭牌文字、故障现象和可见风险点，适合现场拍照后的快速辅助判断。

### 前端接入提示
- `imageUrl` 需要是模型可访问的地址
- 如果前端已经上传了文件，通常直接传后端返回的公开 URL
- 该接口返回普通 JSON，可直接解析 `data.content`

---

## 8. 前后端联调检查清单

- 所有请求都要带 `Authorization: Bearer <JWT>`
- `/api/chat` 适合普通 JSON 请求
- `/api/ai/chat` 和 `/api/ai/chat/stream` 需要按 SSE 方式消费
- `/api/ai/embedding` 和 `/api/ai/vision/extract` 直接按 JSON 处理即可
- `imageUrl` 不是文件对象，而是可访问的图片地址
- 任何非 200 的业务结果都要优先看 `body.code`，不要只看 HTTP 状态码

