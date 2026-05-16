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

鉴权：

```http
Authorization: Bearer <token>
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

| 前端方法 | 请求路径 | 方法 | 说明 |
| --- | --- | --- | --- |
| `api.login` | `/auth/login` | POST | 登录，按 `portal` 返回普通用户或管理员 |
| `api.register` | `/auth/register` | POST | 仅普通用户注册 |
| `api.resetPassword` | `/auth/reset-password` | POST | 普通用户找回密码 |
| `api.getDashboard` | `/dashboard` | GET | 首页统计、工单和知识库概览 |
| `api.getWorkOrders` | `/work-orders` | GET | 工单列表，支持 `status` 和 `keyword` |
| `api.getWorkOrderDetail` | `/work-orders/{id}` | GET | 工单详情 |
| `api.createWorkOrder` | `/work-orders` | POST | 新建工单，支持人工创建和 AI 生成 |
| `api.chat` | `/chat` | POST | 智能对话 |
| `api.getKnowledgeList` | `/knowledge` | GET | AI 知识库列表 |
| `api.uploadDocument` | `/upload` | POST | 上传资料或维修手册 |
| `api.getUsers` | `/users` | GET | 管理员获取普通用户列表 |
| `api.getDevices` | `/devices` | GET | 管理员获取设备列表 |
| `api.getEquipmentModels` | `/equipment/models` | GET | 设备型号下拉 |
| `api.getRepairSteps` | `/workflow/repair-steps` | GET | 标准作业步骤 |
| `api.multimodalSearch` | `/search/multimodal` | POST | 文本/图片检索 |

## 登录请求

```json
{
  "username": "user",
  "password": "123456",
  "portal": "user"
}
```

管理员登录：

```json
{
  "username": "admin",
  "password": "123456",
  "portal": "admin"
}
```

## 新建工单请求

```json
{
  "deviceName": "DX-2025 电机控制柜",
  "problemDesc": "运行后温升异常，报警 E03。",
  "contact": "张工",
  "contactPhone": "13800001111",
  "contactEmail": "zhang@example.com",
  "priority": "高",
  "source": "AI 生成"
}
```

## 工单详情响应

```json
{
  "id": "wo-001",
  "code": "WO-20260516-001",
  "title": "DX-2025 控制柜 E03 温升异常",
  "deviceName": "DX-2025 电机控制柜",
  "problemDesc": "运行 2 小时后柜内温度升高，面板出现 E03 报警。",
  "submitTime": "2026-05-16 09:20",
  "status": "处理中",
  "priority": "高",
  "source": "AI 生成",
  "contact": "张工",
  "contactPhone": "13800001111",
  "contactEmail": "zhang@example.com",
  "record": "现场已完成停机断电。",
  "finishTime": "",
  "faultPath": "动力车间 / 3 号线 / 控制柜",
  "faultPhenomenon": "E03 报警、温度 67 摄氏度、风扇异响。",
  "aiFaultCause": "AI 判断散热风扇积尘、轴承润滑不足或温度传感器漂移均可能触发该故障。",
  "manualFaultCause": "待维修人员复核后填写。",
  "diagnosisSource": "大模型知识库查询",
  "replaceMaterials": "待确认是否更换散热风扇、轴承润滑脂。",
  "resultImages": ["现场照片-控制柜.jpg", "报警日志.csv"]
}
```

## 文件位置

- 假接口实现：`src/api/mock.ts`
- 统一 API 封装：`src/api/modules.ts`
- Mock 数据：`src/mock/data.ts`
- 类型定义：`src/types/index.ts`
