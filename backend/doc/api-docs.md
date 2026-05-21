# 后端 API 接口设计文档 (V1.0)

## 1. 文档说明

- 项目名称：基于多模态大模型的设备检修知识检索与作业系统
- 文档版本：V1.0
- 编写阶段：API First 接口定义阶段
- 后端基础路径：`/api`
- 数据格式：除文件上传和 SSE 外，默认使用 `application/json; charset=UTF-8`
- 鉴权方式：`Authorization: Bearer <JWT Token>`
- 时间格式：`yyyy-MM-dd HH:mm:ss`

## 2. 统一响应格式

普通 REST 接口统一返回：

```json
{
  "code": 200,
  "message": "成功",
  "data": {}
}
```

错误响应示例：

```json
{
  "code": 400,
  "message": "请求参数校验失败",
  "data": null
}
```

说明：

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| code | Integer | 是 | 业务状态码，`200` 表示成功，`400` 表示参数或业务错误，`401` 表示未登录，`403` 表示无权限，`500` 表示系统异常 |
| message | String | 是 | 给前端展示或调试使用的提示信息 |
| data | Object | 否 | 业务数据，失败时通常为 `null` |

除 SSE 流式接口外，当前后端统一采用 `HTTP 200 + body.code` 表达业务成功或失败，前端联调时必须优先判断 `body.code`，不要只看 HTTP 状态码。

SSE 流式接口响应头为 `text/event-stream`，每个 `data:` payload 仍使用统一 JSON 结构，方便前端复用解析逻辑。

## 3. 接口总览

| 接口名称 | 请求方式 | URL | 鉴权 | 说明 |
| --- | --- | --- | --- | --- |
| 大模型流式问答接口 | POST | `/api/chat/ask` | 需要 Token | 根据设备 ID 和用户问题进行 RAG 检索，并返回 SSE 流式答案 |
| AI 智能提取工单接口 | POST | `/api/workorder/extract` | 需要 Token | 将完整聊天记录提取为结构化工单草稿 |
| 工单最终提交入库接口 | POST | `/api/workorder/submit` | 需要 Token | 保存用户确认后的最终工单 |
| 维修手册上传与解析接口 | POST | `/api/knowledge/upload` | 需要 Token，建议管理员/审核员权限 | 上传 PDF 维修手册并触发解析入库 |

---

## 4. 大模型流式问答接口

### 4.1 基本信息

- 接口名称：大模型流式问答接口
- URL：`/api/chat/ask`
- 请求方式：`POST`
- Content-Type：`application/json`
- Accept：`text/event-stream`
- 是否需要 Token：是
- 接口说明：前端传入设备 ID 和聊天内容，后端检索维修知识库，拼接 Prompt 调用大模型，通过 SSE 持续返回答案片段，并在结束事件中返回引用的参考文献来源。

### 4.2 请求 Header

| Header 名称 | 必填 | 示例 | 中文说明 |
| --- | --- | --- | --- |
| Authorization | 是 | `Bearer eyJhbGciOi...` | 登录后获取的 JWT Token |
| Content-Type | 是 | `application/json` | 请求体格式 |
| Accept | 是 | `text/event-stream` | 声明前端希望接收 SSE 流 |

### 4.3 入参字段

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| conversationId | String | 否 | 会话 ID。为空时后端可自动生成或使用默认会话 |
| deviceId | Long | 是 | 设备主键 ID，用于限定知识检索范围 |
| message | String | 是 | 用户本轮输入的故障描述或问题 |
| topK | Integer | 否 | 检索参考文献数量，默认 `5`，最大建议 `20` |
| enableReferences | Boolean | 否 | 是否返回参考文献来源，默认 `true` |

### 4.4 入参 JSON 示例

```json
{
  "conversationId": "conv-20260516-0001",
  "deviceId": 10001,
  "message": "主变压器运行时油温持续升高，并伴随轻微异响，应该先检查哪些项目？",
  "topK": 5,
  "enableReferences": true
}
```

### 4.5 SSE 出参示例

响应 Header：

```http
HTTP/1.1 200 OK
Content-Type: text/event-stream;charset=UTF-8
Cache-Control: no-cache
Connection: keep-alive
```

流式文本事件：

```text
event: message
data: {"code":200,"message":"streaming","data":{"conversationId":"conv-20260516-0001","type":"delta","content":"建议先确认油温表计是否正常，"}}

event: message
data: {"code":200,"message":"streaming","data":{"conversationId":"conv-20260516-0001","type":"delta","content":"再检查冷却系统、油位、负载率和异响位置。"}}

event: references
data: {"code":200,"message":"成功","data":{"conversationId":"conv-20260516-0001","type":"references","references":[{"documentId":501,"chunkId":9001,"title":"主变压器检修手册","sourceType":"PDF","fileUrl":"/files/manual-transformer-2026.pdf","pageNo":12,"score":0.873,"excerpt":"油温异常升高时，应检查冷却器、油位、负载和温控装置。"},{"documentId":502,"chunkId":9018,"title":"电气设备巡检规范","sourceType":"PDF","fileUrl":"/files/inspection-standard.pdf","pageNo":35,"score":0.812,"excerpt":"设备伴随异响时，应记录声音位置、频率变化和运行负载。"}]}}

event: done
data: {"code":200,"message":"完成","data":{"conversationId":"conv-20260516-0001","type":"done","answer":"建议先确认油温表计是否正常，再检查冷却系统、油位、负载率和异响位置。若油温继续升高，应降低负载并上报检修。"}}
```

### 4.6 SSE 错误事件示例

```text
event: error
data: {"code":500,"message":"大模型服务暂时不可用，请稍后重试","data":null}
```

---

## 5. AI 智能提取工单接口

### 5.1 基本信息

- 接口名称：AI 智能提取工单接口
- URL：`/api/workorder/extract`
- 请求方式：`POST`
- Content-Type：`application/json`
- 是否需要 Token：是
- 接口说明：前端提交完整聊天记录，后端调用大模型，将对话内容提取为结构化工单草稿。该接口只生成草稿，不直接入库。

### 5.2 请求 Header

| Header 名称 | 必填 | 示例 | 中文说明 |
| --- | --- | --- | --- |
| Authorization | 是 | `Bearer eyJhbGciOi...` | 登录后获取的 JWT Token |
| Content-Type | 是 | `application/json` | 请求体格式 |

### 5.3 入参字段

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| conversationId | String | 否 | 会话 ID，用于关联问答链路 |
| deviceId | Long | 否 | 设备主键 ID。若聊天记录中已明确设备，可不传 |
| chatRecords | Array | 是 | 完整聊天记录数组 |
| chatRecords[].role | String | 是 | 消息角色，可选值：`user`、`assistant` |
| chatRecords[].content | String | 是 | 消息正文 |
| chatRecords[].createdAt | String | 否 | 消息创建时间 |
| extractionMode | String | 否 | 提取模式，默认 `WORKORDER_DRAFT` |

### 5.4 入参 JSON 示例

```json
{
  "conversationId": "conv-20260516-0001",
  "deviceId": 10001,
  "chatRecords": [
    {
      "role": "user",
      "content": "主变压器运行时油温持续升高，并伴随轻微异响。",
      "createdAt": "2026-05-16 10:20:12"
    },
    {
      "role": "assistant",
      "content": "建议先检查冷却系统、油位、负载率和温控装置，并记录异响位置。",
      "createdAt": "2026-05-16 10:20:18"
    },
    {
      "role": "user",
      "content": "现场看到 1 号冷却风机没有转动。",
      "createdAt": "2026-05-16 10:21:03"
    }
  ],
  "extractionMode": "WORKORDER_DRAFT"
}
```

### 5.5 出参字段

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| data.draftNo | String | 是 | 后端生成的临时草稿编号，仅用于前端展示或后续追踪 |
| data.deviceId | Long | 否 | 设备主键 ID |
| data.deviceName | String | 否 | 故障设备名称 |
| data.deviceModel | String | 否 | 故障设备型号 |
| data.faultPhenomenon | String | 是 | 故障现象描述 |
| data.faultLevel | String | 否 | 故障等级建议，如 `LOW`、`MEDIUM`、`HIGH` |
| data.suggestedSteps | Array | 是 | AI 提取出的建议执行步骤 |
| data.suggestedSteps[].stepNo | Integer | 是 | 步骤序号 |
| data.suggestedSteps[].title | String | 是 | 步骤标题 |
| data.suggestedSteps[].description | String | 是 | 步骤说明 |
| data.requiredTools | Array | 否 | 建议工具列表 |
| data.safetyNotes | Array | 否 | 安全注意事项 |
| data.confidence | Double | 是 | AI 提取置信度，范围 `0` 到 `1` |

### 5.6 出参 JSON 示例

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "draftNo": "WDRAFT20260516103000001",
    "deviceId": 10001,
    "deviceName": "1 号主变压器",
    "deviceModel": "S11-M-1000/10",
    "faultPhenomenon": "运行油温持续升高，伴随轻微异响，现场发现 1 号冷却风机未转动。",
    "faultLevel": "MEDIUM",
    "suggestedSteps": [
      {
        "stepNo": 1,
        "title": "确认温度与负载",
        "description": "核对油温表计、后台监控温度和当前负载率，排除测量误差。"
      },
      {
        "stepNo": 2,
        "title": "检查冷却系统",
        "description": "重点检查 1 号冷却风机供电、控制回路、接触器和电机状态。"
      },
      {
        "stepNo": 3,
        "title": "记录并评估异响",
        "description": "记录异响位置、声音变化和持续时间，必要时降低负载并上报检修。"
      }
    ],
    "requiredTools": [
      "红外测温仪",
      "万用表",
      "绝缘手套",
      "巡检记录终端"
    ],
    "safetyNotes": [
      "检查风机控制柜前必须确认带电风险",
      "靠近主变压器时保持安全距离",
      "温度继续升高时应及时上报并执行降载措施"
    ],
    "confidence": 0.86
  }
}
```

---

## 6. 工单最终提交入库接口

### 6.1 基本信息

- 接口名称：工单最终提交入库接口
- URL：`/api/workorder/submit`
- 请求方式：`POST`
- Content-Type：`application/json`
- 是否需要 Token：是
- 接口说明：前端提交用户确认后的完整工单表单。来源可以是 AI 提取后的草稿，也可以是纯手工填写的数据。后端保存到 MySQL，并返回最终工单编号。

### 6.2 请求 Header

| Header 名称 | 必填 | 示例 | 中文说明 |
| --- | --- | --- | --- |
| Authorization | 是 | `Bearer eyJhbGciOi...` | 登录后获取的 JWT Token |
| Content-Type | 是 | `application/json` | 请求体格式 |

### 6.3 入参字段

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| draftNo | String | 否 | AI 提取接口返回的草稿编号。纯手工开单可为空 |
| sourceType | String | 是 | 工单来源，可选值：`AI_EXTRACT`、`MANUAL` |
| deviceId | Long | 是 | 故障设备主键 ID |
| deviceName | String | 是 | 故障设备名称 |
| deviceModel | String | 否 | 故障设备型号 |
| faultPhenomenon | String | 是 | 故障现象 |
| faultLevel | String | 是 | 故障等级，可选值：`LOW`、`MEDIUM`、`HIGH`、`CRITICAL` |
| workOrderTitle | String | 是 | 工单标题 |
| workOrderType | String | 是 | 工单类型，如 `INSPECTION`、`REPAIR`、`MAINTENANCE` |
| expectedStartTime | String | 否 | 预计开始时间 |
| expectedEndTime | String | 否 | 预计结束时间 |
| executorId | Long | 否 | 指派执行人用户 ID |
| steps | Array | 是 | 执行步骤数组 |
| steps[].stepNo | Integer | 是 | 步骤序号 |
| steps[].title | String | 是 | 步骤标题 |
| steps[].description | String | 是 | 步骤说明 |
| requiredTools | Array | 否 | 工具列表 |
| safetyNotes | Array | 否 | 安全注意事项 |
| attachments | Array | 否 | 附件 URL 列表 |
| remark | String | 否 | 备注 |

### 6.4 入参 JSON 示例

```json
{
  "draftNo": "WDRAFT20260516103000001",
  "sourceType": "AI_EXTRACT",
  "deviceId": 10001,
  "deviceName": "1 号主变压器",
  "deviceModel": "S11-M-1000/10",
  "faultPhenomenon": "运行油温持续升高，伴随轻微异响，现场发现 1 号冷却风机未转动。",
  "faultLevel": "MEDIUM",
  "workOrderTitle": "1 号主变压器油温升高检修工单",
  "workOrderType": "REPAIR",
  "expectedStartTime": "2026-05-16 14:00:00",
  "expectedEndTime": "2026-05-16 18:00:00",
  "executorId": 20001,
  "steps": [
    {
      "stepNo": 1,
      "title": "确认温度与负载",
      "description": "核对油温表计、后台监控温度和当前负载率。"
    },
    {
      "stepNo": 2,
      "title": "检查冷却系统",
      "description": "检查 1 号冷却风机供电、控制回路、接触器和电机状态。"
    }
  ],
  "requiredTools": [
    "红外测温仪",
    "万用表"
  ],
  "safetyNotes": [
    "检查控制柜前确认带电风险",
    "靠近主变压器时保持安全距离"
  ],
  "attachments": [
    "/files/workorder/photo-001.jpg"
  ],
  "remark": "由 AI 草稿确认后提交。"
}
```

### 6.5 出参 JSON 示例

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "workOrderId": 30001,
    "workOrderNo": "WO20260516110000001",
    "status": "SUBMITTED",
    "submittedAt": "2026-05-16 11:00:00"
  }
}
```

---

## 7. 维修手册上传与解析接口

### 7.1 基本信息

- 接口名称：维修手册上传与解析接口
- URL：`/api/knowledge/upload`
- 请求方式：`POST`
- Content-Type：`multipart/form-data`
- 是否需要 Token：是
- 推荐权限：管理员、审核员
- 接口说明：后台管理端上传 PDF 维修手册。后端保存文件，创建知识库文档记录，并触发 PDF 解析、文本切块、向量化入库任务。

### 7.2 请求 Header

| Header 名称 | 必填 | 示例 | 中文说明 |
| --- | --- | --- | --- |
| Authorization | 是 | `Bearer eyJhbGciOi...` | 登录后获取的 JWT Token |
| Content-Type | 是 | `multipart/form-data` | 文件上传格式 |

### 7.3 表单入参字段

| 字段 | 类型 | 必填 | 中文说明 |
| --- | --- | --- | --- |
| file | File | 是 | PDF 文件，仅允许 `.pdf` |
| title | String | 是 | 维修手册标题 |
| deviceId | Long | 否 | 关联设备 ID |
| deviceModel | String | 否 | 关联设备型号 |
| sourceType | String | 否 | 来源类型，默认 `MANUAL_UPLOAD` |
| description | String | 否 | 文件说明 |
| autoParse | Boolean | 否 | 是否上传后立即解析，默认 `true` |

### 7.4 Swagger 表单示例

```json
{
  "file": "transformer-maintenance-manual.pdf",
  "title": "主变压器维修手册",
  "deviceId": 10001,
  "deviceModel": "S11-M-1000/10",
  "sourceType": "MANUAL_UPLOAD",
  "description": "后台上传的主变压器标准维修手册。",
  "autoParse": true
}
```

### 7.5 cURL 示例

```bash
curl -X POST "http://localhost:8080/api/knowledge/upload" \
  -H "Authorization: Bearer eyJhbGciOi..." \
  -F "file=@transformer-maintenance-manual.pdf" \
  -F "title=主变压器维修手册" \
  -F "deviceId=10001" \
  -F "deviceModel=S11-M-1000/10" \
  -F "sourceType=MANUAL_UPLOAD" \
  -F "description=后台上传的主变压器标准维修手册。" \
  -F "autoParse=true"
```

### 7.6 出参 JSON 示例

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "documentId": 501,
    "title": "主变压器维修手册",
    "fileName": "transformer-maintenance-manual.pdf",
    "fileUrl": "/files/8f4c7e6d-6d91-4d87-9b91-8fa5f0e6c901.pdf",
    "fileType": "PDF",
    "fileSize": 2457600,
    "reviewStatus": "APPROVED",
    "parseStatus": "PARSING",
    "vectorStatus": "INDEXING",
    "parseTaskId": 70001,
    "uploadedAt": "2026-05-16 11:20:00"
  }
}
```

### 7.7 上传失败示例

```json
{
  "code": 400,
  "message": "仅支持上传 PDF 文件",
  "data": null
}
```

## 8. 状态码约定

| code | 中文说明 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数错误或业务校验失败 |
| 401 | 未登录或 Token 无效 |
| 403 | 当前用户无权限访问该接口 |
| 500 | 系统异常或第三方服务调用失败 |

## 9. 前后端联调注意事项

- `/api/chat/ask` 是 SSE 接口，前端不能按普通 JSON 一次性读取，需要监听 `message`、`references`、`done`、`error` 事件。
- `/api/workorder/extract` 只生成草稿，不落最终工单表。
- `/api/workorder/submit` 是最终入库接口，后端应以该接口收到的数据为准。
- `/api/knowledge/upload` 使用 `multipart/form-data`，前端不要手动把文件转成 Base64。
- 所有需要 Token 的接口都必须携带 `Authorization: Bearer <token>`。
