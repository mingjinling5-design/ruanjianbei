# 假接口与接口文档

当前默认启用假接口：

```env
VITE_USE_MOCK=true
VITE_API_BASE_URL=http://localhost:8080/api
```

统一响应建议：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

## 角色

```ts
type Role = "user" | "admin"
```

没有审核员角色。

## 页面入口

- 普通用户登录：`/#/user/login`
- 普通用户注册：`/#/user/register`
- 普通用户忘记密码：`/#/user/forgot`
- 普通用户网页：`/#/user`
- 管理员登录：`/#/admin/login`
- 管理员网页：`/#/admin`

## 接口清单

完整前端预留接口以 `API_INTERFACE.md`、`src/api/modules.ts` 的 `apiRoutes` 和静态页 `window.MaintenanceApi.endpointGroups` 为准。下面是 Vue 页面当前已经直接调用的核心方法。

| 前端方法 | 请求路径 | 方法 | 说明 |
| --- | --- | --- | --- |
| `api.login` | `/auth/login` | POST | 登录，按 `portal` 返回普通用户或管理员 |
| `api.register` | `/auth/register` | POST | 普通用户注册 |
| `api.resetPassword` | `/auth/reset-password` | POST | 普通用户找回密码 |
| `api.getDashboard` | `/dashboard` | GET | 统计、工单、知识库概览 |
| `api.createWorkOrder` | `/work-orders` | POST | 手动创建工单 |
| `api.listMyWorkOrders` | `/work-orders/my` | GET | 我的工单列表 |
| `api.getWorkOrders` | `/work-orders` | GET | 工单列表 |
| `api.getWorkOrderDetail` | `/work-orders/{id}` | GET | 工单详情 |
| `api.searchKnowledge` | `/knowledge/search` | POST | AI 知识库多模态检索 |
| `api.multimodalSearch` | `/search/multimodal` | POST | 多模态检索兼容接口 |
| `api.sendChatMessage` | `/chat` | POST | 智能对话 |
| `api.generateGuideFromSearch` | `/workflow/generate-guide` | POST | 根据检索或对话生成作业指引 |
| `api.generateWorkOrderSummary` | `/work-orders/summary` | POST | 根据对话与步骤生成工单总结 |
| `api.submitSmartWorkOrder` | `/work-orders/smart-submit` | POST | 智能提交工单 |
| `api.getKnowledgeList` | `/knowledge` | GET | 知识库列表 |
| `api.uploadDocument` | `/upload` | POST | 上传资料或维修手册 |
| `api.submitExperience` | `/experiences` | POST | 普通用户提交个人经验 |
| `api.getExperienceSubmissions` | `/experiences` | GET | 管理员查询经验提交列表 |
| `api.approveExperience` | `/experiences/{id}/approve` | POST | 管理员审核通过，经验进入知识库 |
| `api.rejectExperience` | `/experiences/{id}/reject` | POST | 管理员驳回经验 |
| `api.getUsers` | `/users` | GET | 管理员获取普通用户列表 |
| `api.getDevices` | `/devices` | GET | 管理员获取设备列表 |
| `api.getEquipmentModels` | `/equipment/models` | GET | 设备型号下拉 |

## 智能对话请求

```json
{
  "message": "DX-2025 控制柜运行后温升异常，面板报警 E03，风扇有异响，怎么处理？"
}
```

返回内容必须体现检修助手能力：

```json
{
  "reply": "初步判断：可能与散热通道堵塞、风扇异常或轴承润滑不足有关...",
  "references": ["DX-2025 控制柜维护手册 4.2", "E03 报警处理经验汇总"],
  "riskLevel": "高",
  "checkItems": ["停机断电", "故障码复核", "散热部件检查"]
}
```

## 多模态检索请求

```json
{
  "model": "DX-2025",
  "text": "报警 E03，温度升高，风扇异响",
  "imageName": "fault-photo.jpg"
}
```

返回结果分为精准语义匹配、跨模态相似案例、推荐作业流程：

```json
[
  {
    "category": "精准语义匹配",
    "title": "精准语义匹配",
    "source": "检修手册",
    "score": 0.93,
    "desc": "已结合设备型号、故障描述和故障图片匹配检修资料。",
    "tags": ["文本语义", "设备型号", "图片特征"]
  }
]
```

## 作业指引结构

```json
{
  "id": "guide-1",
  "index": 1,
  "title": "停机断电",
  "risk": "高",
  "content": "切断主电源，确认隔离开关状态并挂牌上锁。",
  "tip": "禁止带电开盖。",
  "status": "current"
}
```

## 智能提交工单请求

```json
{
  "deviceName": "DX-2025 电机控制柜",
  "deviceModel": "DX-2025",
  "faultPhenomenon": "报警 E03，温度升高，风扇异响",
  "aiJudgement": "疑似散热异常叠加风扇或轴承问题。",
  "knowledgeSources": ["DX-2025 控制柜维护手册 4.2"],
  "completedSteps": [],
  "finalResult": "已按步骤完成排查。",
  "riskReminder": "高温和带电环境存在风险。",
  "maintenanceAdvice": "后续关注散热风扇和温度传感器。",
  "handler": "张工",
  "contactPhone": "13800001111"
}
```

## 提交个人经验请求

```json
{
  "title": "DX-2025 E03 温升异常处理经验",
  "deviceName": "DX-2025 电机控制柜",
  "deviceModel": "DX-2025",
  "faultPhenomenon": "运行后温度升高，面板报警 E03。",
  "process": "停机断电，清理滤网，检查风扇与轴承润滑。",
  "summary": "不要直接判断传感器损坏，先查散热和机械部件。",
  "aiOriginal": "AI 判断可能是温度传感器损坏。",
  "manualCorrection": "应优先排查散热通道、风扇和轴承润滑。",
  "relatedOrder": "WO-20260516-001"
}
```

## 文件位置

- 假接口实现：`src/api/mock.ts`
- 统一 API 封装：`src/api/modules.ts`
- Mock 数据：`src/mock/data.ts`
- 类型定义：`src/types/index.ts`
