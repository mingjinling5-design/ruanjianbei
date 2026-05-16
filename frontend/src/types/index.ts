export type Role = 'user' | 'admin'
export type Portal = 'user' | 'admin'
export type WorkOrderStatus = '处理中' | '待确认' | '已关闭'
export type WorkOrderPriority = '高' | '中' | '低'
export type WorkOrderSource = '人工创建' | 'AI 生成'

export interface MenuItem {
  id: string
  label: string
  icon: string
}

export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface LoginResult {
  token: string
  username: string
  role: Role
}

export interface RegisterRequest {
  username: string
  phone: string
  password: string
}

export interface WorkOrderRow {
  id: string
  code: string
  title: string
  deviceName: string
  problemDesc: string
  submitTime: string
  status: WorkOrderStatus
  priority: WorkOrderPriority
  source: WorkOrderSource
}

export interface WorkOrderDetail extends WorkOrderRow {
  contact: string
  contactPhone: string
  contactEmail: string
  record: string
  finishTime?: string
  faultPath: string
  faultPhenomenon: string
  aiFaultCause: string
  manualFaultCause: string
  diagnosisSource: '大模型知识库查询' | '人工诊断'
  replaceMaterials: string
  resultImages: string[]
  timeline: Array<{ time: string; title: string; desc: string }>
}

export interface CreateWorkOrderRequest {
  deviceName: string
  problemDesc: string
  contact: string
  contactPhone: string
  contactEmail?: string
  priority: WorkOrderPriority
  source?: WorkOrderSource
}

export interface ChatResult {
  reply: string
  references: string[]
}

export interface KnowledgeRow {
  id: string
  title: string
  device: string
  type: string
  status: string
}

export interface UserRow {
  id: string
  name: string
  phone: string
  status: string
}

export interface DeviceRow {
  id: string
  model: string
  type: string
  level: string
}

export interface DashboardStat {
  label: string
  value: string
  trend: string
}

export interface DashboardData {
  stats: DashboardStat[]
  orders: WorkOrderRow[]
  knowledge: KnowledgeRow[]
}

export interface SearchResultItem {
  title: string
  desc: string
  tags: string[]
}

export interface RepairStep {
  title: string
  risk: '低' | '中' | '高'
  content: string
  tip: string
}

export interface EquipmentModel {
  label: string
  value: string
  type: string
  level: string
}

export interface UploadResult {
  message: string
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
