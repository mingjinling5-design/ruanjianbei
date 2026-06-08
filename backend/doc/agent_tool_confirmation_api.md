# Agent 工具人工确认机制

更新时间：2026-06-06

本文档说明 Agent 写工具的人工确认流程。当前只有 `work_order_submit` 会产生真实写操作，必须先创建确认记录，用户确认后才执行。

## 1. 工具清单

| 工具名 | 类型 | 是否需要确认 | 说明 |
| --- | --- | --- | --- |
| `knowledge_search` | 只读 | 否 | 检索文本 chunk 和图片描述证据 |
| `device_lookup` | 只读 | 否 | 按设备 ID 或关键词查询设备 |
| `sop_lookup` | 只读 | 否 | 按设备型号和检修等级查询 SOP 模板 |
| `work_order_submit` | 写操作 | 是 | 提交正式维修工单，确认前不会落库 |

## 2. 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/agent/work-orders/draft` | 后台启动智能开单 Agent |
| `POST` | `/api/agent/work-orders/draft/stream` | 启动智能开单 Agent 并订阅 SSE |
| `GET` | `/api/agent/runs/{runId}` | 查询 Run 与 Step 状态 |
| `GET` | `/api/agent/tool-confirmations/pending?runId=` | 查询待确认记录 |
| `POST` | `/api/agent/tool-confirmations/{confirmationId}/confirm` | 确认并执行真实写操作 |
| `POST` | `/api/agent/tool-confirmations/{confirmationId}/reject` | 拒绝执行，拒绝后不可再次确认 |

## 3. 确认记录状态

| 状态 | 含义 |
| --- | --- |
| `WAITING_CONFIRMATION` | 等待用户确认 |
| `CONFIRMED` | 用户已确认，且真实工具执行成功 |
| `REJECTED` | 用户拒绝执行 |
| `EXECUTION_FAILED` | 用户已确认，但真实工具执行失败 |

状态流转：

```text
WAITING_CONFIRMATION -> CONFIRMED
WAITING_CONFIRMATION -> REJECTED
WAITING_CONFIRMATION -> EXECUTION_FAILED
CONFIRMED / REJECTED / EXECUTION_FAILED -> 拒绝重复处理
```

## 4. Run 与 Step 状态联动

当 Agent 规划到 `work_order_submit`：

1. `AgentOrchestratorService` 不直接执行工具。
2. `AgentToolConfirmationService.createPendingConfirmation` 写入 `agent_tool_confirmations`。
3. 当前 Step 进入 `WAITING_CONFIRMATION`。
4. 当前 Run 进入 `WAITING_CONFIRMATION`。
5. SSE 输出 `confirmation_required` 和 `done`。

用户确认后：

- 工具执行成功：确认记录为 `CONFIRMED`，Step 为 `SUCCESS`，Run 为 `SUCCEEDED`。
- 工具执行失败：确认记录为 `EXECUTION_FAILED`，Step 为 `FAILED`，Run 为 `FAILED`。

用户拒绝后：

- 确认记录为 `REJECTED`。
- Step 为 `CANCELLED`。
- Run 为 `CANCELLED`。

## 5. 待确认查询

```powershell
curl.exe -H "Authorization: Bearer <JWT>" `
  "http://localhost:8080/api/agent/tool-confirmations/pending?runId=<runId>"
```

响应字段：

| 字段 | 说明 |
| --- | --- |
| `confirmationId` | 确认记录业务 ID |
| `runId` | 关联 Agent run |
| `stepId` | 关联 Agent step 表 ID |
| `toolName` | 工具名 |
| `status` | 确认状态 |
| `requestedBy` | 发起确认的用户 |
| `confirmedBy` / `confirmedAt` | 确认人和确认时间 |
| `rejectedBy` / `rejectedAt` | 拒绝人和拒绝时间 |
| `executedAt` | 真实工具执行时间 |
| `requestJson` | 待执行工具入参 |
| `responseJson` | 工具执行响应 |
| `errorMessage` | 拒绝原因或执行失败原因 |

权限：

- 普通用户只能查询自己发起的待确认记录。
- `ADMINISTRATOR`、`ADMIN`、`REVIEWER`、`reviewer` 可查询全部待确认记录。

## 6. 确认执行

```powershell
curl.exe -X POST -H "Authorization: Bearer <JWT>" `
  "http://localhost:8080/api/agent/tool-confirmations/<confirmationId>/confirm"
```

执行规则：

- 只有 `WAITING_CONFIRMATION` 状态可确认。
- 普通用户只能确认自己发起的 Run。
- 管理员和审核员可处理全部确认记录。
- 确认后会调用工具真实 `execute`，`work_order_submit` 会调用 `WorkOrderService.smartSubmit` 创建工单。
- 重复确认、拒绝后确认、确认不存在的记录都会返回业务错误，不会重复执行写操作。

## 7. 拒绝执行

```powershell
curl.exe -X POST -H "Authorization: Bearer <JWT>" -H "Content-Type: application/json" `
  -d "{\"reason\":\"工单信息不完整，暂不提交\"}" `
  "http://localhost:8080/api/agent/tool-confirmations/<confirmationId>/reject"
```

拒绝规则：

- `reason` 可选；为空时默认“用户拒绝执行该工具”。
- 只有 `WAITING_CONFIRMATION` 状态可拒绝。
- 拒绝后确认记录不可再次确认。

## 8. 审计与安全

`agent_tool_confirmations` 会保存：

- `tool_name`
- `requested_by`
- `request_json`
- `response_json`
- `confirmed_by`
- `confirmed_at`
- `rejected_by`
- `rejected_at`
- `executed_at`
- `error_message`

安全边界：

- 工具注册层 `AgentToolRegistry.execute` 对 `requiresConfirmation=true` 工具只返回 `confirmationRequired=true`，不直接执行。
- 当前编排层会先创建待确认记录，再由确认接口执行真实写操作。
- 错误信息会做长度限制和敏感信息脱敏，避免泄露 Token、Key、手机号、邮箱等内容。
