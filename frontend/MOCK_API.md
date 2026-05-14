# 假接口与后端对接说明

当前前端默认启用假接口：

```env
VITE_USE_MOCK=true
VITE_API_BASE_URL=http://localhost:8080/api
```

后端完成后，把 `VITE_USE_MOCK=false`，前端会通过 `src/api/modules.ts` 请求真实接口。`src/api/http.ts` 已经兼容两种返回：

```ts
{ code: 0, message: "success", data: ... }
```

或直接返回业务数据。

## 接口清单

| 前端方法 | 请求路径 | 方法 | 说明 |
| --- | --- | --- | --- |
| `api.login` | `/auth/login` | POST | 登录，返回 token、用户名、角色 |
| `api.getDashboard` | `/dashboard` | GET | 首页统计、待办、趋势、风险 |
| `api.getEquipmentModels` | `/equipment/models` | GET | 设备型号下拉 |
| `api.multimodalSearch` | `/search/multimodal` | POST | 多模态检索 |
| `api.chat` | `/chat` | POST | 智能问答，真实接口发送 `{ "question": "..." }` |
| `api.getRepairSteps` | `/workflow/repair-steps` | GET | 标准检修流程 |
| `api.getKnowledgeList` | `/knowledge` | GET | 知识库列表 |
| `api.uploadDocument` | `/upload` | POST | 上传维修手册 PDF，真实接口发送 `FormData`，文件字段名 `file` |
| `api.uploadKnowledge` | `/knowledge` | POST | 通用知识文档入库预留接口 |
| `api.uploadCase` | `/cases` | POST | 上传检修案例 |
| `api.getAuditList` | `/audit/list` | GET | 审核列表 |
| `api.approveAudit` | `/audit/{id}/approve` | POST | 审核通过 |
| `api.rejectAudit` | `/audit/{id}/reject` | POST | 审核驳回 |
| `api.getFeedbackList` | `/feedback` | GET | 模型反馈列表 |
| `api.submitFeedback` | `/feedback/{id}` | POST | 提交反馈修正 |
| `api.getUsers` | `/users` | GET | 用户列表 |
| `api.getDevices` | `/devices` | GET | 设备列表 |

## 角色约定

```ts
type Role = "worker" | "auditor" | "admin"
```

登录 mock 规则：

- `admin` 返回管理员
- `auditor` 返回审核员
- `worker` 返回维修人员

## 文件位置

- 假接口实现：`src/api/mock.ts`
- 前端统一接口：`src/api/modules.ts`
- Axios 配置：`src/api/http.ts`
- 类型定义：`src/types/index.ts`

## 已对齐的后端接口

### 大模型问答

```http
POST http://localhost:8080/api/chat
Content-Type: application/json
```

前端发送：

```json
{
  "question": "发动机漏油怎么处理？"
}
```

后端返回：

```json
{
  "code": 200,
  "message": "success",
  "data": "1. 检查密封圈是否老化；2. 确认螺丝是否拧紧。请佩戴防护手套操作！"
}
```

### 维修手册上传

```http
POST http://localhost:8080/api/upload
Content-Type: multipart/form-data
```

前端发送：

```text
FormData 字段名：file
```

后端返回：

```json
{
  "code": 200,
  "message": "文件上传成功！正在后台解析并写入向量数据库..."
}
```
