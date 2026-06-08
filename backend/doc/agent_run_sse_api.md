# Agent Run SSE 协议

更新时间：2026-06-06

本文档描述智能开单 Agent 的运行、SSE 事件和断线恢复协议。接口字段以 `AgentController`、`AgentOrchestratorService` 和 Knife4j 为准。

## 1. 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/agent/work-orders/draft` | 后台启动智能开单 Agent，立即返回 `runId` |
| `POST` | `/api/agent/work-orders/draft/stream` | 启动 Agent 并直接返回 SSE 流 |
| `GET` | `/api/agent/runs/{runId}` | 查询持久化 Run 详情和步骤 |
| `GET` | `/api/agent/runs/{runId}/stream` | 按已有 `runId` 订阅状态变化 |
| `GET` | `/api/sse-events?runId=...` | 按 Run 恢复最近 SSE 事件 |
| `GET` | `/api/sse-events?conversationId=...` | 按会话恢复最近 SSE 事件 |

所有接口都需要 JWT。普通用户只能访问自己的 Agent run；管理员和审核员只能在工具确认接口里管理全部待确认记录，Run 详情仍按当前权限逻辑校验所有者。

## 2. 创建请求

`AgentRunCreateRequest`：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | String | 否 | 来源会话 ID |
| `query` | String | 否 | 用户故障描述；为空时使用默认 Agent query |
| `deviceId` | Long | 否 | 已知设备 ID |
| `deviceModel` | String | 否 | 已知设备型号 |
| `inspectionLevel` | String | 否 | 检修等级，默认 `A` |
| `selectedMessageIds` | Array<String> | 否 | 前端选中的上下文消息 |
| `metadata` | Object | 否 | 扩展元数据 |

示例：

```json
{
  "conversationId": "conv-1",
  "query": "DX-2025 控制柜 E03 温升异常，需要生成检修工单",
  "deviceId": 1001,
  "deviceModel": "DX-2025",
  "inspectionLevel": "A",
  "selectedMessageIds": ["msg-1"],
  "metadata": {
    "source": "chat"
  }
}
```

## 3. Run 状态

| 状态 | 含义 |
| --- | --- |
| `CREATED` | Run 已创建，步骤已规划 |
| `RUNNING` | Run 正在执行工具 |
| `WAITING_CONFIRMATION` | 至少一个写工具等待人工确认 |
| `SUCCEEDED` | Run 已成功完成 |
| `PARTIAL_SUCCESS` | Run 完成，但部分步骤降级或失败 |
| `FAILED` | Run 执行失败 |
| `CANCELLED` | 待确认工具被拒绝，Run 取消 |

Run 和 Step 会持久化到 MySQL。SSE 只负责实时观察，不能替代最终状态查询。

## 4. SSE 事件

每个 SSE 事件的 `data` 都是 JSON。事件只暴露可审计业务字段，不输出堆栈、Token、密钥或底层异常细节。

| 事件 | 触发时机 |
| --- | --- |
| `run` | Run 状态变化 |
| `step_started` | Step 开始执行 |
| `step_finished` | Step 执行完成、失败、取消或进入待确认 |
| `confirmation_required` | 写工具创建人工确认记录 |
| `done` | Run 进入终态或待确认态 |
| `error` | Run 失败或流等待超时 |

事件示例：

```text
event: run
data: {"runId":"run-20260606101010-a1b2c3d4","conversationId":"conv-1","agentType":"WORK_ORDER_DRAFT","status":"RUNNING","startedAt":"2026-06-06T10:10:10","finishedAt":""}

event: step_started
data: {"runId":"run-20260606101010-a1b2c3d4","stepIndex":1,"stepType":"TOOL_CALL","toolName":"knowledge_search","status":"RUNNING","request":{"query":"E03 温升异常","textTopK":5,"imageTopK":3},"response":{},"errorMessage":"","startedAt":"2026-06-06T10:10:11","finishedAt":""}

event: step_finished
data: {"runId":"run-20260606101010-a1b2c3d4","stepIndex":1,"stepType":"TOOL_CALL","toolName":"knowledge_search","status":"SUCCESS","request":{"query":"E03 温升异常","textTopK":5,"imageTopK":3},"response":{"toolName":"knowledge_search","success":true,"confirmationRequired":false,"code":200,"message":"成功","data":{}},"errorMessage":"","startedAt":"2026-06-06T10:10:11","finishedAt":"2026-06-06T10:10:12"}

event: confirmation_required
data: {"runId":"run-20260606101010-a1b2c3d4","stepIndex":4,"toolName":"work_order_submit","status":"WAITING_CONFIRMATION","confirmation":{"confirmationId":"confirm-20260606101013-e5f6g7h8","runId":"run-20260606101010-a1b2c3d4","stepId":4,"toolName":"work_order_submit","status":"WAITING_CONFIRMATION"}}

event: done
data: {"runId":"run-20260606101010-a1b2c3d4","status":"WAITING_CONFIRMATION","output":{"runId":"run-20260606101010-a1b2c3d4","agentType":"WORK_ORDER_DRAFT","degraded":false},"errorMessage":"","finishedAt":""}

event: error
data: {"runId":"run-20260606101010-a1b2c3d4","status":"FAILED","error":"Agent run stream timeout; please query run detail by runId."}
```

## 5. 断线恢复

后端会把 Agent SSE 事件写入 Redis 短期缓存：

| 项 | 值 |
| --- | --- |
| 缓存作用域 | `runId` 和 `conversationId` |
| TTL | 30 分钟 |
| 每个作用域最大事件数 | 200 |
| 默认查询数量 | 100 |

恢复请求：

```powershell
curl.exe -H "Authorization: Bearer <JWT>" `
  "http://localhost:8080/api/sse-events?runId=<runId>&lastEventId=<lastEventId>&limit=100"
```

返回结构：

```json
{
  "code": 200,
  "message": "成功",
  "data": [
    {
      "id": "12345",
      "event": "step_finished",
      "data": {},
      "runId": "run-20260606101010-a1b2c3d4",
      "conversationId": "conv-1",
      "createdAt": "2026-06-06T10:10:12"
    }
  ]
}
```

规则：

- `runId` 和 `conversationId` 必须且只能传一个。
- `lastEventId` 为空时返回缓存内最近事件；不为空时只返回该 ID 之后的事件。
- Redis 异常时事件缓存会降级为空，不影响 Agent 主流程；此时应查询 `/api/agent/runs/{runId}` 获取最终状态。
- 对 `conversationId` 恢复事件时，会校验会话所有者。

## 6. 查询 Run 详情

```powershell
curl.exe -H "Authorization: Bearer <JWT>" `
  http://localhost:8080/api/agent/runs/<runId>
```

响应示例：

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "runId": "run-20260606101010-a1b2c3d4",
    "conversationId": "conv-1",
    "userId": 7,
    "agentType": "WORK_ORDER_DRAFT",
    "status": "WAITING_CONFIRMATION",
    "inputJson": "{\"conversationId\":\"conv-1\",\"query\":\"E03 温升异常\"}",
    "outputJson": "{\"runId\":\"run-20260606101010-a1b2c3d4\",\"degraded\":false}",
    "errorMessage": null,
    "startedAt": "2026-06-06T10:10:10",
    "finishedAt": null,
    "steps": [
      {
        "stepIndex": 1,
        "stepType": "TOOL_CALL",
        "toolName": "knowledge_search",
        "status": "SUCCESS",
        "requestJson": "{\"query\":\"E03 温升异常\",\"textTopK\":5,\"imageTopK\":3}",
        "responseJson": "{\"toolName\":\"knowledge_search\",\"success\":true}",
        "errorMessage": null,
        "startedAt": "2026-06-06T10:10:11",
        "finishedAt": "2026-06-06T10:10:12"
      }
    ]
  }
}
```

## 7. Smoke

```powershell
curl.exe -N -H "Authorization: Bearer <JWT>" -H "Content-Type: application/json" `
  -d "{\"conversationId\":\"conv-1\",\"query\":\"E03 温升异常，需要生成工单\",\"deviceId\":1001,\"selectedMessageIds\":[\"msg-1\"]}" `
  http://localhost:8080/api/agent/work-orders/draft/stream
```

验收点：

- 流中至少出现 `run`、`step_started`、`step_finished` 和 `done` 或 `error`。
- 若规划包含 `work_order_submit`，应出现 `confirmation_required`，真实写操作不会在确认前执行。
- 断线后可用 `/api/sse-events` 恢复近期事件，并用 `/api/agent/runs/{runId}` 校验最终状态。
