# 后端核心 API 摘要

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

SSE 接口返回 `text/event-stream`，不能按普通 JSON 处理。

角色：

| 角色码 | 说明 |
| --- | --- |
| `USER` | 普通用户 |
| `REVIEWER` | 审核员 |
| `ADMINISTRATOR` | 管理员 |

## 核心接口

### 健康检查

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/health` | 应用和 Redis 健康状态 |

### 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/auth/register` | 注册 |
| `POST` | `/api/auth/login` | 登录并返回 JWT |
| `POST` | `/api/auth/refresh` | 刷新 JWT |
| `POST` | `/api/auth/logout` | 注销当前会话 |

### 设备

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/devices?keyword=` | 查询设备 |
| `GET` | `/api/devices/{id}` | 设备详情 |
| `POST` | `/api/devices` | 创建设备，审核员或管理员 |
| `GET` | `/api/equipment/models` | 前端型号下拉 |

### 知识库

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/knowledge?keyword=` | 前端兼容知识列表 |
| `POST` | `/api/knowledge/documents` | 上传知识文档，`multipart/form-data` |
| `GET` | `/api/knowledge/documents?reviewStatus=` | 查询文档 |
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

详细字段见 [multimodal_rag_api.md](multimodal_rag_api.md)。

### AI 问答

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/chat` | 同步兼容入口 |
| `POST` | `/api/ai/chat` | SSE 主入口 |
| `POST` | `/api/ai/chat/stream` | SSE 兼容入口 |
| `POST` | `/api/ai/embedding` | 文本向量化 |
| `POST` | `/api/ai/vision/extract` | 图片内容提取 |

详细联调步骤见 [chat_rag_e2e_smoke.md](chat_rag_e2e_smoke.md)。

### 工单与工作流

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/dashboard` | 首页聚合数据 |
| `GET` | `/api/work-orders` | 工单列表 |
| `GET` | `/api/work-orders/my` | 当前用户工单 |
| `GET` | `/api/work-orders/{id}` | 工单详情 |
| `POST` | `/api/work-orders` | 创建工单 |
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

详细字段见 [sop_feedback_loop.md](sop_feedback_loop.md)。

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

- [agent_run_sse_api.md](agent_run_sse_api.md)
- [agent_tool_confirmation_api.md](agent_tool_confirmation_api.md)

### 文件上传

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/upload` | 通用文件上传 |

## 最小联调顺序

1. `GET /api/health`
2. `POST /api/auth/login`
3. `GET /api/devices`
4. `POST /api/knowledge/search`
5. `POST /api/ai/chat`
6. `POST /api/work-orders`
7. `GET /api/dashboard`

需要完整 Chat 与 RAG 验证时，按 [chat_rag_e2e_smoke.md](chat_rag_e2e_smoke.md) 执行。
