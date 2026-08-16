/**
 * 工作台 / Chat / 工单详情页 Agent 联动事件协议。
 *
 * 事件类型（CustomEvent + postMessage + localStorage 三通道，消息必须校验来源）：
 * - aifix:agent-started         Agent run 已启动（runId/workOrderId/conversationId/status）
 * - aifix:agent-progress        Agent 步骤进展（message 为统一阶段文案）
 * - aifix:agent-draft-ready     草案已生成待人工应用（runId 指向服务端 AgentRun，草案以服务端为准）
 * - aifix:agent-applied         草案已在详情页人工应用
 * - aifix:agent-failed          Agent 运行失败
 * - aifix:work-order-updated    工单数据已更新（沿用既有契约）
 *
 * 载荷至少包含：{ runId, workOrderId, conversationId, status, message, outputSummary }
 *
 * 规则：
 * 1. 详情页只派发 Agent 状态事件，Chat 只镜像，不重复启动第二个 Agent；
 * 2. Chat 采纳只生成草案（DRAFT_DISPOSAL AgentRun），应用必须由用户在详情页点击「应用草案」；
 * 3. iframe/父窗口通信必须用 isTrustedAgentMessage 校验 message.origin；
 * 4. localStorage 只是跨窗口兜底通道，不是唯一同步机制；
 * 5. 最终事实来源：服务端工单数据（GET /api/work-orders/{id}）与 AgentRun 输出（GET /api/agent/runs/{runId}）。
 */

export const AGENT_EVENT_STARTED = 'aifix:agent-started'
export const AGENT_EVENT_PROGRESS = 'aifix:agent-progress'
export const AGENT_EVENT_DRAFT_READY = 'aifix:agent-draft-ready'
export const AGENT_EVENT_APPLIED = 'aifix:agent-applied'
export const AGENT_EVENT_FAILED = 'aifix:agent-failed'
export const AGENT_EVENT_WORK_ORDER_UPDATED = 'aifix:work-order-updated'

export const AGENT_EVENT_BIND_WORK_ORDER = 'aifix:bind-work-order'

/** 详情页把 Agent 状态同步给父窗口（工作台）时使用的 postMessage type 前缀。 */
export const AGENT_MESSAGE_PREFIX = 'aifix:agent:'

/** localStorage 兜底键：同一 workOrderId 的待应用草案引用（值仅存 runId 等元信息，草案本体在服务端）。 */
export function agentPendingDraftKey(workOrderId: string) {
  return `aifix.pending-agent-draft.${workOrderId}`
}

export interface AgentEventPayload {
  runId: string
  workOrderId: string
  conversationId: string
  status: string
  message: string
  outputSummary: string
  /** 处置草案统一标识（DRAFT_DISPOSAL）：Chat 与详情页用同一 draftId 追踪同一份草案。 */
  draftId?: string
  [key: string]: unknown
}

/** 归一化 Agent 事件载荷：缺字段补空串，保证三端拿到同一结构。 */
export function normalizeAgentPayload(payload: unknown): AgentEventPayload {
  const record = payload && typeof payload === 'object' && !Array.isArray(payload)
    ? payload as Record<string, unknown>
    : {}
  return {
    runId: String(record.runId ?? record.run_id ?? ''),
    workOrderId: String(record.workOrderId ?? record.work_order_id ?? ''),
    conversationId: String(record.conversationId ?? record.conversation_id ?? ''),
    status: String(record.status ?? ''),
    message: String(record.message ?? ''),
    outputSummary: String(record.outputSummary ?? record.output_summary ?? ''),
    ...record
  }
}

/** 同一窗口派发：CustomEvent + localStorage 兜底（storage 事件会在同源 iframe/标签页触发）。 */
export function dispatchAgentEvent(type: string, payload: unknown, storageKey?: string) {
  const normalized = normalizeAgentPayload(payload)
  const body = { type, ...normalized }
  window.dispatchEvent(new CustomEvent(type, { detail: body, bubbles: true, cancelable: true }))
  if (storageKey || (normalized.workOrderId && type === AGENT_EVENT_DRAFT_READY)) {
    try {
      const key = storageKey || agentPendingDraftKey(normalized.workOrderId)
      localStorage.setItem(key, JSON.stringify(body))
    } catch {
      /* localStorage 不可用时依赖同窗口事件与 postMessage 通道 */
    }
  }
  return body
}

/** 校验跨窗口 message 来源：只接受同源消息。 */
export function isTrustedAgentMessage(event: MessageEvent): boolean {
  return Boolean(event.origin && event.origin === window.location.origin)
}

/** 详情页 → 父窗口（工作台）：带来源校验目标的 postMessage。 */
export function postAgentEventToParent(type: string, payload: unknown) {
  if (typeof window.parent !== 'undefined' && window.parent !== window) {
    window.parent.postMessage(
      { type: `${AGENT_MESSAGE_PREFIX}event`, event: type, ...normalizeAgentPayload(payload) },
      window.location.origin
    )
  }
}

/** 父窗口 → iframe：往指定 frame 转发事件（目标源固定为同源）。 */
export function postAgentEventToFrame(frame: HTMLIFrameElement | null, type: string, payload: unknown) {
  if (frame && frame.contentWindow) {
    frame.contentWindow.postMessage(
      { type: `${AGENT_MESSAGE_PREFIX}event`, event: type, ...normalizeAgentPayload(payload) },
      window.location.origin
    )
  }
}

/** 从 postMessage / CustomEvent / storage 载荷中提取 Agent 事件。 */
export function parseAgentEventData(data: unknown): { type: string; payload: AgentEventPayload } | null {
  const record = data && typeof data === 'object' && !Array.isArray(data) ? data as Record<string, unknown> : null
  if (!record || typeof record.type !== 'string') return null
  let type = record.type
  if (type.startsWith(AGENT_MESSAGE_PREFIX)) {
    type = typeof record.event === 'string' && record.event.startsWith('aifix:') ? record.event : ''
  }
  if (!type) return null
  return { type, payload: normalizeAgentPayload(record) }
}
