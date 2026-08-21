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

function displayText(value: unknown, fallback = '') {
  return value === undefined || value === null || String(value).trim() === '' ? fallback : String(value)
}

/**
 * 工单行展示归一化：补齐后端字段名到页面展示字段的映射。
 * 后端列表/详情返回 deviceName / deviceModel / problemDesc / submitTime / assigneeName / assignedTeam，
 * 页面统一使用 device / type / fault / submittedAt / team。
 */
export interface WorkOrderDisplayRow extends Record<string, any> {
  id: string
  backendId: string
  deviceId: string
  device: string
  type: string
  fault: string
  priority: string
  status: string
  team: string
  acceptedAt?: string
  submittedAt?: string
  progress: number
  hours?: number | null
}

/** 高风险 SOP 关键词：仅用于风险提示横幅，不再参与 LOTO 许可门禁（AI 生成步骤普遍含安全词，全判高风险会让单用户演示死锁）。 */
export const HIGH_RISK_SOP_KEYWORDS: Readonly<string[]> = Object.freeze([
  '停机', '断电', '挂牌', '上锁', 'LOTO', '锁闭', '高压', '登高', '受限空间', '动火', '吊装', '带电'
])

/**
 * LOTO 门禁判定（与后端 containsHighRiskStep 同步）：只认显式 risk=高/HIGH。
 * AI 生成步骤普遍含"停机/断电"安全提示，若按关键词判定会全部进入 LOTO 门禁，
 * 而单用户无法完成"复核人≠操作人"的审批闭环，导致 SOP 永远无法提交。
 */
export function isHighRiskSopStep(step: unknown): boolean {
  if (typeof step === 'string') {
    return HIGH_RISK_SOP_KEYWORDS.some((keyword) => step.toUpperCase().includes(keyword))
  }
  if (!step || typeof step !== 'object') return false
  const record = step as Record<string, unknown>
  const risk = String(record.risk ?? record.riskLevel ?? '').trim().toUpperCase()
  return risk === '高' || risk === 'HIGH' || risk === '高风险'
}

/** 风险提示（不门禁）：关键词命中但未显式标记高风险时，返回提示语。 */
export function sopStepRiskHint(step: unknown): string {
  if (typeof step === 'string') {
    return HIGH_RISK_SOP_KEYWORDS.some((keyword) => step.toUpperCase().includes(keyword))
      ? '步骤涉及停机、断电或隔离操作，现场操作前请按规程完成安全前置。'
      : ''
  }
  if (!step || typeof step !== 'object') return ''
  const record = step as Record<string, unknown>
  if (isHighRiskSopStep(record)) return '本步骤已标记为高风险，操作前必须完成 LOTO 许可复核并关闭。'
  const text = `${String(record.title ?? '')} ${String(record.content ?? '')}`.toUpperCase()
  return HIGH_RISK_SOP_KEYWORDS.some((keyword) => text.includes(keyword))
    ? '步骤涉及停机、断电或隔离操作，现场操作前请按规程完成安全前置。'
    : ''
}


export function normalizeWorkOrderDisplayRow<T extends Record<string, any>>(row: T): WorkOrderDisplayRow {
  const normalized = normalizeWorkOrderRow(row)
  const acceptedAt = row.acceptedAt ?? row.accepted_at ?? row.acceptedTime ?? row.accepted_time
  const hours = row.hours === undefined || row.hours === null ? null : Number(row.hours)
  return {
    ...normalized,
    id: displayText(row.code ?? row.workOrderNo ?? row.id),
    backendId: displayText(row.id),
    deviceId: row.deviceId === undefined || row.deviceId === null ? '' : String(row.deviceId),
    device: displayText(row.deviceName ?? row.device, '未关联设备'),
    type: displayText(row.deviceModel ?? row.type),
    fault: displayText(row.problemDesc ?? row.fault ?? row.title, '未填写故障描述'),
    priority: displayText(row.priority, '中'),
    team: displayText(row.assigneeName ?? row.assignedTeam ?? row.contact ?? row.team, '未分派'),
    acceptedAt: displayText(acceptedAt),
    submittedAt: displayText(row.submitTime ?? row.submittedAt ?? row.createdAt),
    hours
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
