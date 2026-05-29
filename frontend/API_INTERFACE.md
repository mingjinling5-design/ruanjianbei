# 前端接口预留说明

本次只补前端接口层，不要求后端已经存在。

- 静态 HTML 接口文件：`frontend/api-interface.js`
- 静态构建镜像：`frontend/public/api-interface.js`
- Vue 接口文件：`frontend/src/api/modules.ts`
- 静态页全局对象：`window.MaintenanceApi`
- Vue 页统一对象：`api`
- 统一返回建议：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

## 使用方式

静态 HTML：

```html
<script src="./api-interface.js"></script>
```

```js
window.MaintenanceApi.listWorkOrders({ status: "处理中" }).then((res) => {
  console.log(res.data)
})
```

Vue：

```ts
import { api } from "@/api/modules"

const rows = await api.getWorkOrders({ status: "处理中" })
```

## 后端切换

- 静态 HTML 默认使用 `window.AIFIX_API_BASE_URL || "/api"`。
- Vue 默认使用 `VITE_API_BASE_URL || "/api"`。
- Vue 假接口开关：`VITE_USE_MOCK=false` 时走真实后端。
- 静态 HTML 可设置 `window.AIFIX_USE_MOCK_API = true` 强制只走预留返回。

## 接口域

| 业务域 | 覆盖内容 |
| --- | --- |
| `auth` | 登录、注册、找回密码、退出、当前用户 |
| `dashboard` | 普通用户总览、管理员总览、图表数据 |
| `workOrders` | 工单列表、我的工单、详情、创建、更新、关闭、AI 总结、智能提交 |
| `knowledge` | 知识列表、详情、检索、知识库目录、知识条目、文档上传、文档预览和原文件 |
| `ai` | 智能对话、流式对话、AI 反馈、图片识别 |
| `search` | 多模态检索、检索生成作业指引 |
| `workflow` | 检修步骤、作业指引生成 |
| `devices` | 设备列表、详情、新增、更新、型号下拉、健康趋势 |
| `attachments` | 附件记录、详情、上传、删除 |
| `experiences` | 个人经验提交、审核列表、通过、驳回 |
| `admin` | 用户、用户状态、管理员日志、数据导出 |
| `notifications` | 通知列表、已读 |

## 主要方法

| 方法 | 预留后端路径 |
| --- | --- |
| `login(payload)` | `POST /api/auth/login` |
| `register(payload)` | `POST /api/auth/register` |
| `resetPassword(payload)` | `POST /api/auth/reset-password` |
| `getDashboard()` | `GET /api/dashboard` |
| `getAdminOverview(params)` | `GET /api/admin/overview` |
| `listWorkOrders(params)` / `getWorkOrders(params)` | `GET /api/work-orders` |
| `listMyWorkOrders(params)` | `GET /api/work-orders/my` |
| `getWorkOrderDetail(id)` | `GET /api/work-orders/{id}` |
| `createWorkOrder(payload)` | `POST /api/work-orders` |
| `updateWorkOrder(id, payload)` | `PUT /api/work-orders/{id}` |
| `closeWorkOrder(id, payload)` | `POST /api/work-orders/{id}/close` |
| `listKnowledge(params)` / `getKnowledgeList(params)` | `GET /api/knowledge` |
| `getKnowledgeDetail(id)` | `GET /api/knowledge/{id}` |
| `searchKnowledge(payload)` | `POST /api/knowledge/search` |
| `listKnowledgeLibraries()` / `getKnowledgeLibraries()` | `GET /api/knowledge/libraries` |
| `createKnowledgeLibrary(payload)` | `POST /api/knowledge/libraries` |
| `createKnowledgeItem(payload)` | `POST /api/knowledge/items` |
| `uploadKnowledgeDocument(payload)` | `POST /api/knowledge/documents` |
| `getKnowledgeDocumentViewer(id)` | `GET /api/knowledge/documents/{id}/viewer` |
| `sendChatMessage(payload)` / `streamChat(payload)` | `POST /api/ai/chat` |
| `submitAiFeedback(payload)` | `POST /api/ai-feedback` |
| `recognizeImage(payload)` | `POST /api/ai/image-recognition` |
| `multimodalSearch(payload)` | `POST /api/search/multimodal` |
| `generateGuideFromSearch(payload)` | `POST /api/workflow/generate-guide` |
| `getRepairSteps()` | `GET /api/workflow/repair-steps` |
| `listDevices()` / `getDevices()` | `GET /api/devices` |
| `getDeviceDetail(id)` | `GET /api/devices/{id}` |
| `listEquipmentModels()` / `getEquipmentModels()` | `GET /api/equipment/models` |
| `createAttachmentRecord(payload)` | `POST /api/attachments` |
| `getAttachmentDetail(id)` | `GET /api/attachments/{id}` |
| `submitExperience(payload)` | `POST /api/experiences` |
| `listExperienceSubmissions(params)` / `getExperienceSubmissions(params)` | `GET /api/experiences` |
| `approveExperience(id)` | `POST /api/experiences/{id}/approve` |
| `rejectExperience(id)` | `POST /api/experiences/{id}/reject` |
| `getUsers()` | `GET /api/users` |
| `updateUserStatus(id, status)` | `PATCH /api/users/{id}/status` |
| `listAdminLogs(params)` / `getAdminLogs(params)` | `GET /api/admin/logs` |
| `exportData(payload)` | `POST /api/admin/export` |
| `listNotifications(params)` / `getNotifications(params)` | `GET /api/notifications` |

## 接口清单读取

静态页可以读取完整清单：

```js
console.log(window.MaintenanceApi.endpointGroups)
console.log(window.MaintenanceApi.getEndpoint("createWorkOrder"))
```

Vue 页可以读取：

```ts
import { apiRoutes } from "@/api/modules"

console.log(apiRoutes.workOrders.createWorkOrder)
```
