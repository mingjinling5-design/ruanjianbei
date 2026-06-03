# Agent 工具人工确认机制

## 接口

- `POST /api/agent/work-orders/draft`：启动智能开单 Agent。只读工具立即执行，`requiresConfirmation=true` 的写工具只创建待确认记录。
- `GET /api/agent/runs/{runId}`：查询 Agent run 与步骤状态。
- `GET /api/agent/tool-confirmations/pending?runId=`：查询待确认记录。普通用户仅能查询自己的记录，管理员和审核员可查询全部。
- `POST /api/agent/tool-confirmations/{confirmationId}/confirm`：人工确认并执行真实写操作。
- `POST /api/agent/tool-confirmations/{confirmationId}/reject`：拒绝执行，拒绝后不可再次确认。

## 状态机

```text
WAITING_CONFIRMATION -> CONFIRMED
WAITING_CONFIRMATION -> REJECTED
WAITING_CONFIRMATION -> EXECUTION_FAILED
CONFIRMED / REJECTED / EXECUTION_FAILED -> 拒绝重复处理
```

`CONFIRMED` 表示用户已确认且工具执行成功；`EXECUTION_FAILED` 表示用户已确认，但真实写操作执行失败。

## 审计字段

`agent_tool_confirmations` 保存 `tool_name`、`requested_by`、`request_json`、`response_json`、`confirmed_by`、`confirmed_at`、`rejected_by`、`rejected_at`、`executed_at`、`error_message`。

## 安全控制

- `AgentToolRegistry.execute` 对 `requiresConfirmation=true` 工具只返回 `confirmationRequired=true`，不直接执行工具。
- `AgentToolConfirmationService.confirm` 在权限校验通过后才调用工具的真实 `execute`。
- 普通用户只能处理自己发起的 run；`ADMINISTRATOR/ADMIN/REVIEWER` 可处理全部确认记录。
- 重复确认、拒绝后确认都会返回业务错误，不会重复执行写操作。
