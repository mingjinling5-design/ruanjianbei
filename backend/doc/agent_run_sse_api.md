# Agent Run SSE API

## API routes

- `POST /api/agent/work-orders/draft`
  - Start a work-order draft Agent run in the background.
  - Returns `runId` immediately. Use the detail or stream route to observe final state.

- `POST /api/agent/work-orders/draft/stream`
  - Start a work-order draft Agent run and receive live SSE events.

- `GET /api/agent/runs/{runId}`
  - Query persisted run detail from MySQL.
  - The caller must be the run owner.

- `GET /api/agent/runs/{runId}/stream`
  - Subscribe to persisted run state by `runId`.
  - This stage does not require Redis event recovery; reconnecting clients should use `GET /api/agent/runs/{runId}` for full status.

## SSE event protocol

Each SSE data payload is JSON. Events expose auditable business fields only; stack traces and low-level exception details are not emitted.

```text
event: run
data: {"runId":"run-20260522101010-a1b2c3d4","conversationId":"conv-1","agentType":"WORK_ORDER_DRAFT","status":"RUNNING","startedAt":"2026-05-22T10:10:10","finishedAt":""}

event: step_started
data: {"runId":"run-20260522101010-a1b2c3d4","stepIndex":1,"stepType":"TOOL_CALL","toolName":"knowledge_search","status":"RUNNING","request":{"query":"E03 温升异常","textTopK":5,"imageTopK":3},"response":{},"errorMessage":"","startedAt":"2026-05-22T10:10:11","finishedAt":""}

event: step_finished
data: {"runId":"run-20260522101010-a1b2c3d4","stepIndex":1,"stepType":"TOOL_CALL","toolName":"knowledge_search","status":"SUCCESS","request":{"query":"E03 温升异常","textTopK":5,"imageTopK":3},"response":{"toolName":"knowledge_search","success":true,"confirmationRequired":false,"code":200,"message":"成功","data":{}},"errorMessage":"","startedAt":"2026-05-22T10:10:11","finishedAt":"2026-05-22T10:10:12"}

event: confirmation_required
data: {"runId":"run-20260522101010-a1b2c3d4","stepIndex":4,"toolName":"work_order_submit","status":"WAITING_CONFIRMATION","confirmation":{"confirmationId":"confirm-20260522101013-e5f6g7h8","runId":"run-20260522101010-a1b2c3d4","stepId":4,"toolName":"work_order_submit","status":"WAITING_CONFIRMATION"}}

event: done
data: {"runId":"run-20260522101010-a1b2c3d4","status":"WAITING_CONFIRMATION","output":{"runId":"run-20260522101010-a1b2c3d4","agentType":"WORK_ORDER_DRAFT","degraded":false},"errorMessage":"","finishedAt":""}

event: error
data: {"runId":"run-20260522101010-a1b2c3d4","status":"FAILED","error":"Agent run stream timeout; please query run detail by runId."}
```

## Query response example

```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "runId": "run-20260522101010-a1b2c3d4",
    "conversationId": "conv-1",
    "userId": 7,
    "agentType": "WORK_ORDER_DRAFT",
    "status": "WAITING_CONFIRMATION",
    "inputJson": "{\"conversationId\":\"conv-1\",\"query\":\"E03 温升异常\"}",
    "outputJson": "{\"runId\":\"run-20260522101010-a1b2c3d4\",\"degraded\":false}",
    "errorMessage": null,
    "startedAt": "2026-05-22T10:10:10",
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
        "startedAt": "2026-05-22T10:10:11",
        "finishedAt": "2026-05-22T10:10:12"
      }
    ]
  }
}
```

## Smoke test

1. Start a run:
   ```powershell
   curl.exe -N -H "Authorization: Bearer <JWT>" -H "Content-Type: application/json" `
     -d "{\"conversationId\":\"conv-1\",\"query\":\"E03 温升异常\",\"deviceId\":1001,\"selectedMessageIds\":[\"msg-1\"]}" `
     http://localhost:8080/api/agent/work-orders/draft/stream
   ```

2. Confirm the stream includes `run`, `step_started`, `step_finished`, `confirmation_required`, and `done` or `error`.

3. Re-query final state after disconnect:
   ```powershell
   curl.exe -H "Authorization: Bearer <JWT>" http://localhost:8080/api/agent/runs/<runId>
   ```
