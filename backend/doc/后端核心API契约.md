# 后端核心 API 摘要

更新时间：2026-07-05

适用范围：前后端联调、接口定位和手工验证。

在线 Knife4j 和当前 Controller 实现优先于本文档：

```text
http://localhost:8080/doc.html
```

## 通用约定

默认基础地址：

```text
http://localhost:8080
```

除登录、注册和健康检查外，请求应携带：

```http
Authorization: Bearer <JWT>
```

REST 接口统一返回：

```json
{
  "code": 200,
  "message": "成功",
  "data": {}
}
```

普通业务错误、参数错误和系统异常通常也返回统一 JSON，其中 `code != 200`、`data = null`。鉴权和权限类 `BusinessException` 会使用对应 HTTP 状态 `401` 或 `403`，同时返回同样结构的 JSON。

SSE 接口返回 `text/event-stream`，不能按普通 JSON 处理。

角色：

| 角色码 | 说明 |
| --- | --- |
| `USER` | 普通用户 |
| `ADMINISTRATOR` | 管理员 |

## 核心接口

### 健康检查

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/health` | 应用、Redis、文本向量集合和图片向量集合健康状态；依赖异常时整体状态为 `DEGRADED` |

### 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/auth/register` | 注册 |
| `POST` | `/api/auth/login` | 登录并返回 JWT |
| `POST` | `/api/auth/refresh` | 刷新 JWT |
| `GET` | `/api/auth/me` | 查询当前登录用户兼容信息 |
| `POST` | `/api/auth/reset-password` | 找回密码兼容入口，当前返回未启用 |
| `POST` | `/api/auth/logout` | 注销当前会话 |

### 开发免登

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/dev/auth/token?role=user|admin` | 本地开发免登 Token，仅 `AIFIX_DEV_AUTH_ENABLED=true` 时启用 |
| `POST` | `/api/dev/auth/token?role=user|admin` | 同上 |

生产环境必须关闭 `AIFIX_DEV_AUTH_ENABLED`。

### 设备

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/devices?keyword=` | 查询设备 |
| `GET` | `/api/devices/{id}` | 设备详情 |
| `POST` | `/api/devices` | 创建设备，仅管理员 |
| `PUT` | `/api/devices/{id}` | 更新设备，仅管理员 |
| `GET` | `/api/devices/{id}/health` | 设备健康摘要 |
| `GET` | `/api/equipment/models` | 前端型号下拉 |

### 知识库

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/knowledge?keyword=` | 前端兼容知识列表 |
| `POST` | `/api/knowledge/documents` | 上传知识文档，`multipart/form-data` |
| `GET` | `/api/knowledge/documents?reviewStatus=` | 查询文档 |
| `GET` | `/api/knowledge/documents/{id}` | 查询文档元数据详情 |
| `POST` | `/api/knowledge/documents/{id}/approve` | 审核通过 |
| `POST` | `/api/knowledge/documents/{id}/reject` | 审核驳回 |
| `GET` | `/api/knowledge/documents/{id}/viewer` | 预览元数据 |
| `GET` | `/api/knowledge/documents/{id}/file` | 原文件 |
| `GET` | `/api/knowledge/documents/{id}/outline` | 文档目录 |
| `GET` | `/api/knowledge/documents/{id}/chunks/{chunkId}/context` | Chunk 上下文 |
| `GET` | `/api/knowledge/documents/{id}/pages/{page}/ocr` | OCR 与 bbox |

### 检索与图片资产

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/knowledge/search` | JSON 或 multipart 统一检索 |
| `POST` | `/api/knowledge/search/hybrid` | 文本、图片证据混合检索 |
| `GET` | `/api/knowledge/documents/{id}/images` | 文档图片列表 |
| `GET` | `/api/knowledge/images/{id}` | 图片详情 |
| `POST` | `/api/knowledge/images/{id}/describe` | 重新生成图片描述 |
| `POST` | `/api/knowledge/images/{id}/reindex` | 重新索引图片向量 |

详细字段见 [多模态RAG接口文档.md](多模态RAG接口文档.md)。

### AI 问答

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/chat` | 同步兼容入口 |
| `POST` | `/api/ai/chat` | SSE 主入口 |
| `POST` | `/api/ai/chat/stream` | SSE 兼容入口 |
| `POST` | `/api/ai/embedding` | 文本向量化 |
| `POST` | `/api/ai/vision/extract` | 图片内容提取 |
| `POST` | `/api/ai/image-recognition` | 旧前端图片识别兼容入口，支持 multipart 和 JSON |

详细联调步骤见 [Chat与RAG端到端冒烟测试.md](Chat与RAG端到端冒烟测试.md)。

### 工单与工作流

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/dashboard` | 首页聚合数据 |
| `GET` | `/api/dashboard/charts` | 首页图表序列数据 |
| `GET` | `/api/work-orders` | 工单列表 |
| `GET` | `/api/work-orders/my` | 当前用户工单 |
| `GET` | `/api/work-orders/{id}` | 工单详情 |
| `POST` | `/api/work-orders` | 创建工单 |
| `PUT` | `/api/work-orders/{id}` | 更新工单兼容入口 |
| `POST` | `/api/work-orders/{id}/close` | 关闭工单兼容入口 |
| `POST` | `/api/work-orders/summary` | 生成工单总结 |
| `POST` | `/api/work-orders/smart-submit` | 智能提交工单 |
| `GET` | `/api/workflow/repair-steps` | 检修步骤模板 |
| `POST` | `/api/workflow/generate-guide` | 生成检修指引 |

### SOP 与反馈

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/sop/template` | SOP 模板 |
| `POST` | `/api/sop/record` | SOP 执行记录 |
| `POST` | `/api/ai/feedback` | 提交 AI 反馈 |
| `GET` | `/api/audit/feedbacks` | 待审核反馈 |
| `POST` | `/api/audit/feedback/{id}` | 审核反馈 |

详细字段见 [SOP与AI反馈闭环说明.md](SOP与AI反馈闭环说明.md)。

### 索引任务

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/knowledge/index-tasks` | 索引任务 |
| `POST` | `/api/knowledge/index-tasks/{id}/retry` | 重试任务 |
| `POST` | `/api/knowledge/index-tasks/run-pending` | 立即调度 |
| `GET` | `/api/knowledge/index-tasks/alerts` | 告警列表 |
| `POST` | `/api/knowledge/index-tasks/alerts/{id}/handled` | 标记告警已处理 |

### Agent

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/agent/work-orders/draft` | 启动智能开单 Agent |
| `POST` | `/api/agent/work-orders/draft/stream` | 启动并订阅 SSE |
| `GET` | `/api/agent/runs/{runId}` | Run 详情 |
| `GET` | `/api/agent/runs/{runId}/stream` | 订阅已有 Run |
| `GET` | `/api/agent/tool-confirmations/pending` | 待确认工具 |
| `POST` | `/api/agent/tool-confirmations/{id}/confirm` | 确认执行 |
| `POST` | `/api/agent/tool-confirmations/{id}/reject` | 拒绝执行 |
| `GET` | `/api/sse-events` | SSE 断线恢复 |

详细协议见：

- [Agent运行SSE协议.md](Agent运行SSE协议.md)
- [Agent工具人工确认接口.md](Agent工具人工确认接口.md)

### 文件上传

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/upload` | 通用文件上传 |

### 前端集成与管理补充接口

这些接口服务 Vue 页面和旧版静态页面的统一联调层，详细字段以 Knife4j 和 `FrontendIntegrationController` 为准。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin/overview` | 管理员总览，仅管理员 |
| `GET` | `/api/user/overview` | 普通用户工作台总览 |
| `GET` | `/api/knowledge/libraries` | 知识库目录 |
| `POST` | `/api/knowledge/libraries` | 创建知识库目录 |
| `PUT` | `/api/knowledge/libraries/{id}` | 更新知识库目录 |
| `GET` | `/api/knowledge/{id}` | 前端知识条目详情 |
| `POST` | `/api/knowledge/items` | 新增文本知识条目 |
| `PUT` | `/api/knowledge/items/{id}` | 更新知识条目 |
| `DELETE` | `/api/knowledge/items/{id}` | 删除知识条目 |
| `POST` | `/api/attachments` | 创建附件记录 |
| `POST` | `/api/attachments/upload` | 上传附件 |
| `GET` | `/api/attachments/{id}` | 附件详情 |
| `DELETE` | `/api/attachments/{id}` | 删除附件 |
| `POST` | `/api/experiences` | 提交个人经验 |
| `GET` | `/api/experiences` | 查询个人经验 |
| `POST` | `/api/experiences/{id}/approve` | 审核通过个人经验 |
| `POST` | `/api/experiences/{id}/reject` | 驳回个人经验 |
| `DELETE` | `/api/experiences/{id}` | 删除个人经验 |
| `GET` | `/api/users` | 查询用户列表，管理员 |
| `PATCH` | `/api/users/{id}/status` | 更新用户启停状态，管理员 |
| `POST` | `/api/admin/users` | 新增普通用户，管理员 |
| `GET` | `/api/admin/logs` | 查询管理员操作日志 |
| `POST` | `/api/admin/logs` | 记录管理员操作日志 |
| `POST` | `/api/admin/export` | 生成数据导出摘要 |
| `GET` | `/api/notifications` | 查询通知 |
| `POST` | `/api/notifications/{id}/read` | 标记通知已读 |

### 兼容检索入口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/search/multimodal` | 旧前端多模态检索兼容入口 |

## 最小联调顺序

1. `GET /api/health`
2. `POST /api/auth/login`
3. `GET /api/devices`
4. `POST /api/knowledge/search`
5. `POST /api/ai/chat`
6. `POST /api/work-orders`
7. `GET /api/dashboard`

需要完整 Chat 与 RAG 验证时，按 [Chat与RAG端到端冒烟测试.md](Chat与RAG端到端冒烟测试.md) 执行。
