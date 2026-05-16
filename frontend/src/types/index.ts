export type Role = 'worker' | 'auditor' | 'admin'
export type Portal = 'user' | 'admin'
export type WorkOrderStatus = '处理中' | '待确认' | '已关闭'
export type WorkOrderPriority = '高' | '中' | '低'

export interface MenuItem {
  path: string
  name: string
  label: string
  icon: string
  kicker: string
  roles: Role[]
  portal?: Portal
}

export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface RepairStep {
  title: string
  risk: '低' | '中' | '高'
  content: string
  tip: string
}

export interface LoginResult {
  token: string
  username: string
  role: Role
}

export interface DashboardStat {
  label: string
  value: string
  trend: string
}

export interface TodoItem {
  title: string
  status: string
  type: 'success' | 'warning' | 'danger' | 'info'
  time: string
}

export interface SearchResultItem {
  title: string
  desc: string
  tags: string[]
}

export interface KnowledgeRow {
  id: string
  title: string
  device: string
  type: string
  status: string
}

export interface AuditRow {
  id: string
  title: string
  type: string
  submitter: string
  time: string
  status?: '待审核' | '已通过' | '已驳回'
}

export interface FeedbackRow {
  id: string
  question: string
  answer: string
  fixed: string
}

export interface UserRow {
  id: string
  name: string
  role: string
  status: string
}

export interface DeviceRow {
  id: string
  model: string
  type: string
  level: string
}

export interface WorkOrderRow {
  id: string
  code: string
  title: string
  device: string
  faultDesc: string
  requester: string
  assignee: string
  submitTime: string
  status: WorkOrderStatus
  priority: WorkOrderPriority
  source: '人工创建' | 'AI 生成'
}

export interface WorkOrderDetail extends WorkOrderRow {
  contact: string
  phone: string
  finishTime?: string
  diagnosisSource: string[]
  faultCause: string
  faultPhenomenon: string
  aiConclusion: string
  attachments: string[]
  timeline: Array<{ time: string; title: string; desc: string }>
}

export interface CreateWorkOrderRequest {
  device: string
  faultDesc: string
  contact: string
  phone: string
  priority: WorkOrderPriority
  source?: '人工创建' | 'AI 生成'
}

export interface EquipmentModel {
  label: string
  value: string
  type: string
  level: string
}

export interface DashboardData {
  stats: DashboardStat[]
  todos: TodoItem[]
  days: string[]
  bars: number[]
  assets: Array<{ name: string; site: string; health: number }>
  risks: Array<{ level: 'high' | 'mid'; levelText: string; title: string; desc: string }>
}

export interface ChatResult {
  reply: string
  references: string[]
}

export interface UploadResult {
  message: string
}
