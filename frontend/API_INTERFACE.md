# 前端接口文件说明

本接口文件只改前端，不改动后端。

- 浏览器接口文件：`frontend/api-interface.js`
- 构建静态资源同步文件：`frontend/public/api-interface.js`
- 全局对象：`window.MaintenanceApi`
- 返回格式：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

## 接口清单

| 方法 | 预留后端路径 | 说明 |
| --- | --- | --- |
| `listDevices()` | `GET /api/devices` | 设备列表 |
| `getDeviceDetail(id)` | `GET /api/devices/{id}` | 设备详情 |
| `listWorkOrders(params)` | `GET /api/work-orders` | 工单列表 |
| `getWorkOrderDetail(id)` | `GET /api/work-orders/{id}` | 工单详情 |
| `createWorkOrder(payload)` | `POST /api/work-orders` | 创建工单 |
| `listKnowledge(params)` | `GET /api/knowledge` | 知识库列表 |
| `getKnowledgeDetail(id)` | `GET /api/knowledge/{id}` | 知识库详情 |
| `searchKnowledge(payload)` | `POST /api/knowledge/search` | 知识库检索 |
| `sendChatMessage(payload)` | `POST /api/chat/messages` | AI 对话 |
| `createAttachmentRecord(fileLike)` | `POST /api/attachments` | 创建附件记录 |
| `getAttachmentDetail(id)` | `GET /api/attachments/{id}` | 附件详情 |
| `submitAiFeedback(payload)` | `POST /api/ai-feedback` | AI 回复反馈 |
| `submitExperience(payload)` | `POST /api/experiences` | 提交个人经验 |

## 数据类型

### Device

```ts
interface Device {
  id: string
  name: string
  model: string
  status: "运行中" | "待检修" | "异常" | "待点检"
  area: string
  risk: "高" | "中" | "低"
}
```

### WorkOrder

```ts
interface WorkOrder {
  id: string
  title: string
  deviceId: string
  deviceName: string
  priority: string
  status: "处理中" | "待确认" | "已关闭" | string
  description: string
  symptoms: string[]
  requirement?: string
  createdAt: string
}
```

### KnowledgeItem

```ts
interface KnowledgeItem {
  id: string
  title: string
  source: string
  section: string
  summary: string
  applicableDevices: string[]
}
```

### ChatMessage Request

```ts
interface SendChatMessagePayload {
  message: string
  deviceId?: string
  deviceName?: string
  workOrderId?: string
  attachmentIds?: string[]
}
```

### ChatMessage Response

```ts
interface AssistantReply {
  id: string
  role: "assistant"
  content: string
  intent: "cause" | "record" | "risk" | "steps"
  riskLevel: "高" | "中" | "低"
  references: KnowledgeItem[]
  createdAt: string
}
```

### Attachment

```ts
interface AttachmentRecord {
  id: string
  name: string
  type: string
  size: number
  status: "已选择" | string
  selectedAt: string
}
```

## 使用示例

在任意静态 HTML 页面中引入：

```html
<script src="./api-interface.js"></script>
```

调用设备列表：

```js
window.MaintenanceApi.listDevices().then((res) => {
  console.log(res.data)
})
```

调用 AI 对话：

```js
window.MaintenanceApi.sendChatMessage({
  deviceId: "AC-001",
  workOrderId: "WO-20260520-001",
  message: "1号空压机振动变大，排气温度偏高，怎么处理？"
}).then((res) => {
  console.log(res.data.content)
})
```

创建附件记录：

```js
window.MaintenanceApi.createAttachmentRecord({
  name: "fault-photo.jpg",
  type: "image/jpeg",
  size: 245760
})
```

## 存储方式

当前接口文件使用 `localStorage` 模拟后端数据：

- `demo-work-orders`
- `demo-attachments`
- `demo-chat-sessions`
- `demo-ai-feedback`
- `demo-experiences`

以后接真实后端时，只需要把 `api-interface.js` 内部实现替换为 `fetch('/api/...')`，页面调用方式可以保持不变。
