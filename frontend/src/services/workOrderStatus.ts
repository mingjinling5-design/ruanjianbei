export const WORK_ORDER_PROGRESS: Readonly<Record<string, number>> = Object.freeze({
  待分派: 5,
  待接单: 10,
  待处理: 20,
  处理中: 55,
  已暂停: 55,
  等待备件: 55,
  待确认: 90,
  已完成: 100,
  已关闭: 100
})

export const WORK_ORDER_STATUSES = Object.freeze(Object.keys(WORK_ORDER_PROGRESS))

const WORK_ORDER_STATUS_ALIASES: Readonly<Record<string, string>> = Object.freeze({
  PENDING_ASSIGNMENT: '待分派',
  UNASSIGNED: '待分派',
  PENDING: '待处理',
  ASSIGNED: '待接单',
  PENDING_ACCEPT: '待接单',
  PROCESSING: '处理中',
  IN_PROGRESS: '处理中',
  PAUSED: '已暂停',
  WAITING_PARTS: '等待备件',
  CONFIRMING: '待确认',
  TO_CONFIRM: '待确认',
  COMPLETED: '已完成',
  CLOSED: '已关闭'
})

function clampProgress(value: number) {
  return Math.min(100, Math.max(0, value))
}

function hasValue(value: unknown) {
  return value !== undefined && value !== null && String(value).trim() !== ''
}

export function normalizeWorkOrderStatus(value: unknown, acceptedAt?: unknown) {
  const raw = String(value ?? '').trim()
  const upper = raw.toUpperCase()
  let status = WORK_ORDER_STATUS_ALIASES[upper] || WORK_ORDER_STATUS_ALIASES[raw] || raw || '待处理'
  if (!WORK_ORDER_PROGRESS[status]) status = '待处理'

  // 接单动作会先落 acceptedAt，再由接口更新 status。兼容短暂的旧状态，
  // 确保员工端、管理员端和详情页不会分别显示成“未接单”。
  if (hasValue(acceptedAt) && ['待分派', '待接单', '待处理'].includes(status)) status = '处理中'
  return status
}

export function workOrderProgress(status: unknown, explicitProgress?: unknown, acceptedAt?: unknown) {
  const normalized = normalizeWorkOrderStatus(status, acceptedAt)
  const mapped = WORK_ORDER_PROGRESS[normalized]
  if (mapped !== undefined) return mapped

  const explicit = Number(explicitProgress)
  return Number.isFinite(explicit) ? clampProgress(explicit) : 0
}

export function normalizeWorkOrderRow<T extends Record<string, any>>(row: T): T & { status: string; progress: number } {
  const acceptedAt = row.acceptedAt ?? row.accepted_at ?? row.acceptedTime ?? row.accepted_time
  const status = normalizeWorkOrderStatus(row.status, acceptedAt)
  return {
    ...row,
    status,
    progress: workOrderProgress(status, row.progress, acceptedAt)
  }
}

declare global {
  interface Window {
    AifixWorkOrderStatus?: {
      map: Readonly<Record<string, number>>
      normalize: typeof normalizeWorkOrderStatus
      progress: typeof workOrderProgress
    }
  }
}

export function installWorkOrderStatus() {
  window.AifixWorkOrderStatus = {
    map: WORK_ORDER_PROGRESS,
    normalize: normalizeWorkOrderStatus,
    progress: workOrderProgress
  }
}
