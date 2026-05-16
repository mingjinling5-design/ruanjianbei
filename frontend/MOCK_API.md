# 假接口与后端对接文档

当前前端默认启用假接口：

```env
VITE_USE_MOCK=true
VITE_API_BASE_URL=http://localhost:8080/api
```

后端完成后，将 `VITE_USE_MOCK=false` 即可切换真实接口。统一响应格式建议保持：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

鉴权头：

```http
Authorization: Bearer <token>
```

## 入口

- 管理员页面：`/#/admin/dashboard`
- 普通用户页面：`/#/user/dashboard`
- 登录页：`/#/login`

## 角色

```ts
type Role = "worker" | "auditor" | "admin"
```

Mock 登录规则：

- 用户名 `admin` 返回管理员。
- 用户名 `worker` 返回维修人员。
- 用户名 `auditor` 返回审核员。

## 接口清单

| 前端方法 | 请求路径 | 方法 | 说明 |
| --- | --- | --- | --- |
| `api.login` | `/auth/login` | POST | 登录，返回 token、用户名、角色 |
| `api.getDashboard` | `/dashboard` | GET | 工作台统计、待办、趋势、风险 |
| `api.getWorkOrders` | `/work-orders` | GET | 工单列表，支持 `status`、`keyword` |
| `api.getWorkOrderDetail` | `/work-orders/{id}` | GET | 工单详情 |
| `api.createWorkOrder` | `/work-orders` | POST | 新建工单，支持人工创建或 AI 生成 |
| `api.getEquipmentModels` | `/equipment/models` | GET | 设备型号下拉 |
| `api.multimodalSearch` | `/search/multimodal` | POST | 文本、图片、设备型号检索 |
| `api.chat` | `/chat` | POST | 维修对话，前端会把 `message` 转成后端 `question` |
| `api.getRepairSteps` | `/workflow/repair-steps` | GET | 标准检修流程 |
| `api.getKnowledgeList` | `/knowledge` | GET | 知识库列表 |
| `api.uploadDocument` | `/upload` | POST | 上传维修手册 PDF，字段名 `file` |
| `api.uploadKnowledge` | `/knowledge` | POST | 通用知识文档入库预留接口 |
| `api.uploadCase` | `/cases` | POST | 上传检修案例 |
| `api.getAuditList` | `/audit/list` | GET | 审核列表 |
| `api.approveAudit` | `/audit/{id}/approve` | POST | 审核通过 |
| `api.rejectAudit` | `/audit/{id}/reject` | POST | 审核驳回 |
| `api.getFeedbackList` | `/feedback` | GET | 模型回答修正列表 |
| `api.submitFeedback` | `/feedback/{id}` | POST | 提交回答修正 |
| `api.getUsers` | `/users` | GET | 用户列表 |
| `api.getDevices` | `/devices` | GET | 设备列表 |

## 关键数据结构

### 登录请求

```json
{
  "username": "admin",
  "password": "123456"
}
```

### 登录响应

```json
{
  "token": "mock-token-xxx",
  "username": "admin",
  "role": "admin"
}
```

### 新建工单请求

```json
{
  "device": "DX-2025 电机控制柜",
  "faultDesc": "设备运行时温升异常，面板出现 E03 报警。",
  "contact": "张工",
  "phone": "13800001111",
  "priority": "高",
  "source": "AI 生成"
}
```

### 工单详情响应

```json
{
  "id": "wo-001",
  "code": "WO-20260516-001",
  "title": "DX-2025 控制柜温升异常",
  "device": "DX-2025 电机控制柜",
  "faultDesc": "设备连续运行 2 小时后温度升高，面板出现 E03 报警。",
  "requester": "张工",
  "assignee": "李工",
  "submitTime": "2026-05-16 09:20",
  "status": "处理中",
  "priority": "高",
  "source": "AI 生成",
  "contact": "张工",
  "phone": "13800001111",
  "diagnosisSource": [
    "DX-2025 控制柜维护手册 4.2",
    "E03 报警处理经验汇总"
  ],
  "faultCause": "散热风扇积尘和轴承润滑不足共同导致温升。",
  "faultPhenomenon": "面板 E03 报警、柜内温度 67 摄氏度、风扇异响。",
  "aiConclusion": "建议停机断电后检查散热风扇、滤网与轴承润滑状态。",
  "attachments": ["现场照片-控制柜.jpg"],
  "timeline": [
    {
      "time": "09:20",
      "title": "工单创建",
      "desc": "由维修对话自动生成并补全基础信息。"
    }
  ]
}
```

## 文件位置

- 假接口实现：`src/api/mock.ts`
- 统一 API 封装：`src/api/modules.ts`
- Axios 配置：`src/api/http.ts`
- Mock 数据：`src/mock/data.ts`
- 类型定义：`src/types/index.ts`
