export type Role = 'user' | 'admin'
export type Portal = 'user' | 'admin'
export type ThemeMode = 'system' | 'dark' | 'light'
export type WorkOrderStatus = '处理中' | '待确认' | '已关闭'
export type WorkOrderPriority = '高' | '中' | '低'
export type WorkOrderSource = '人工创建' | 'AI 生成'
export type ExperienceStatus = '待审核' | '已通过' | '已驳回'
export type ChatRole = 'worker' | 'assistant' | 'system'
export type GuideStepStatus = 'locked' | 'current' | 'done'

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
  userId?: number | string
  username: string
  role: Role
  roles?: string[]
}

export interface RegisterRequest {
  username: string
  password: string
  realName?: string
  phone?: string
  email?: string
  groupName?: string
}

export interface NotificationRow {
  id: string | number
  type?: 'ANNOUNCEMENT' | 'SYSTEM_ALERT' | 'MAINTENANCE_PLAN' | string
  announcementId?: string | number
  taskId?: string | number
  maintenancePlanNotificationId?: string | number
  planId?: string | number
  workOrderId?: string | number
  notificationType?: 'PLAN_ASSIGNMENT' | 'WORK_ORDER' | string
  assignmentType?: 'USER' | 'TEAM' | string
  planName?: string
  deviceName?: string
  actionPath?: string
  taskStatus?: string
  title?: string
  message?: string
  category?: string
  severity?: string
  audience?: string
  publisherName?: string
  status?: string
  createdAt?: string
  handledAt?: string
  updatedAt?: string
  expiresAt?: string
}

export interface AnnouncementRow {
  id: string | number
  title: string
  content: string
  category: 'NOTICE' | 'MAINTENANCE' | 'POLICY' | 'SECURITY' | string
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT' | string
  audience: 'ALL' | 'USER' | 'ADMIN' | string
  status: 'DRAFT' | 'PUBLISHED' | 'WITHDRAWN' | string
  publisherName?: string
  publishedAt?: string
  expiresAt?: string
  createdAt?: string
  updatedAt?: string
}

export interface CurrentUserProfile {
  id: string | number
  username: string
  name: string
  realName?: string
  phone?: string
  email?: string
  groupName?: string
  avatarUrl?: string
  role?: string
  lastLoginAt?: string
}

export interface UserNotificationPreferences {
  announcementEnabled: boolean
  workOrderEnabled: boolean
  maintenanceEnabled: boolean
  emailEnabled: boolean
  quietHoursEnabled: boolean
  quietStart: string
  quietEnd: string
  updatedAt?: string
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

export type WorkOrder = WorkOrderDetail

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

export interface SmartWorkOrderRequest {
  deviceName: string
  deviceModel: string
  faultPhenomenon: string
  aiJudgement: string
  knowledgeSources: string[]
  completedSteps: GuideStep[]
  finalResult: string
  riskReminder: string
  maintenanceAdvice: string
  handler: string
  contactPhone: string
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

export interface ChatImageEvidence {
  imageId: number | string
  imageUrl: string
  title?: string
  pageNo?: number
  content?: string
  sourceLocation?: ChatReferenceEvidence['sourceLocation']
}

export interface ChatReferenceEvidence {
  evidenceType?: string
  documentId?: number | string
  chunkId?: number | string
  imageId?: number | string
  title?: string
  content?: string
  imageUrl?: string
  pageNo?: number
  score?: number
  sourceLocation?: {
    documentId?: number | string
    chunkId?: number | string
    imageId?: number | string
    pageNumber?: number
    fileName?: string
    sectionTitle?: string
    sourceUrl?: string
    viewerUrl?: string
  }
}

export interface ChatResult {
  reply: string
  references: Array<string | ChatReferenceEvidence>
  images?: ChatImageEvidence[]
  conversationId?: string
  messageId?: string
  judgement?: string
  possibleCauses?: string[]
  riskLevel?: '高' | '中' | '低'
  checkItems?: string[]
  nextAction?: string
}

export interface ChatSessionSummary {
  conversationId: string
  title: string
  mode?: string
  status?: string
  createdAt?: string
  updatedAt?: string
  messageCount?: number
}

export interface ChatSessionMessage {
  messageId: string
  role: 'user' | 'assistant' | 'system' | string
  content: string
  contentType?: string
  modelName?: string
  createdAt?: string
}

export interface ChatSessionDetail extends ChatSessionSummary {
  messages: ChatSessionMessage[]
}

export interface ChatSessionCreateRequest {
  title?: string
}

export interface ChatSessionRenameRequest {
  title: string
}

export interface ChatMessage {
  id: string
  role: ChatRole
  content: string
  time: string
}

export interface ChatRequest {
  message: string
  conversationId?: string
  deviceId?: string | number
  deviceName?: string
  deviceModel?: string
  workOrderId?: string | number
  imageUrls?: string[]
}

export interface ChatStreamSession {
  conversationId: string
  messageId?: string
  userMessageId?: string
  references?: ChatReferenceEvidence[]
  images?: ChatImageEvidence[]
  intent?: string
}

export interface ChatStreamDone {
  conversationId?: string
  messageId?: string
  answer?: string
  references?: ChatReferenceEvidence[]
  images?: ChatImageEvidence[]
  canAdopt?: boolean
}

export interface WorkOrderAdoptDraftStep {
  id?: string
  title: string
  content?: string
  risk?: string
  required?: boolean
  safetyChecks?: string[]
  measurementFields?: Array<{ name: string; unit: string; required?: boolean }>
  acceptanceCriteria?: string[]
}

export interface WorkOrderAdoptDraft {
  cause: string
  /** 结构化步骤数组（新契约）或旧版编号步骤文本（向后兼容） */
  steps: string | WorkOrderAdoptDraftStep[]
  materials: string
  riskReminder: string
}

export interface WorkOrderAdoptDraftResponse {
  draft: WorkOrderAdoptDraft
  raw: boolean
  /** 真实 AgentRun 元信息（DRAFT_DISPOSAL 模式）：草案以服务端 run 输出为准，详情页按 runId 拉取。 */
  runId?: string
  /** 处置草案统一标识：Chat 与详情页用同一 draftId 追踪同一份草案。 */
  draftId?: string
  workOrderId?: string
  conversationId?: string
  status?: string
  outputSummary?: string
  errorMessage?: string
}

export interface ChatStreamCallbacks {
  signal?: AbortSignal
  onSession?: (session: ChatStreamSession) => void
  onDelta?: (content: string, event?: ChatStreamDone) => void
  onDone?: (event: ChatStreamDone) => void
  onError?: (error: Error) => void
}

export interface KnowledgeRow {
  id: string
  title: string
  device: string
  type: string
  status: string
}

export interface KnowledgeItem extends KnowledgeRow {
  source?: string
  updatedAt?: string
}

export interface UserRow {
  id: string
  name: string
  phone: string
  status: string
}

export interface DeviceRow {
  id: string
  code?: string
  name?: string
  model: string
  type: string
  area?: string
  status?: string
  level: string
  dept?: string
  manufacturer?: string
  serialNo?: string
  location?: string
  owner?: string
  installDate?: string
  lastRepair?: string
  nextMaintenance?: string
  updatedAt?: string
  health?: number
  risk?: '高' | '中' | '低' | string
  description?: string
  maintenancePlan?: string
  documents?: string[]
  lifecycle?: Array<{ time: string; title: string; desc: string }>
}

export interface DeviceInfo extends DeviceRow {
  name?: string
}

export interface DeviceOption {
  id: string
  name: string
  models: string[]
}

export type AiFeedbackType = 'helpful' | 'not_helpful'

export interface AiMessageFeedback {
  messageId: string
  type: AiFeedbackType
  reasons?: string[]
  otherReason?: string
  createdAt: string
}

export type AiFeedbackCategory = 'FACT_ERROR' | 'SOURCE_ERROR' | 'STEP_MISSING' | 'SAFETY_RISK' | 'FORMAT_ISSUE' | 'RETRIEVAL_MISS' | 'OTHER'
export type AiFeedbackSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'

export interface AiFeedbackSubmitRequest {
  conversationId?: string
  messageId?: string
  deviceId?: number | string
  questionText: string
  originalAnswer?: string
  correctedAnswer: string
  feedbackType?: AiFeedbackCategory
  severity?: AiFeedbackSeverity
  tags?: string[]
  expectedSources?: string[]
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
  source?: string
  score?: number
  documentId?: string | number
  chunkId?: string | number
  imageId?: string | number
  pageNo?: number
  pageNumber?: number
  sourceUrl?: string
  viewerUrl?: string
  category?: '精准语义匹配' | '跨模态相似案例' | '推荐作业流程'
}

export type SearchResult = SearchResultItem

export interface VisualImageSearchItem {
  documentId?: string | number
  imageId?: string | number
  chunkId?: string | number
  pageNo?: number
  imageUrl?: string
  fileName?: string
  fileType?: string
  sourceType?: string
  imageType?: string
  sectionTitle?: string
  description?: string
  score?: number
  metadata?: Record<string, unknown>
}

export interface VisualImageSearchResponse {
  mode: string
  visualModelAvailable: boolean
  visualCollectionAvailable: boolean
  fallbackUsed: boolean
  queryText?: string
  items: VisualImageSearchItem[]
}

export interface RepairStep {
  title: string
  risk: '低' | '中' | '高'
  content: string
  tip: string
}

export interface GuideStep {
  id: string
  index: number
  title: string
  risk: '低' | '中' | '高'
  content: string
  tip: string
  status: GuideStepStatus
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

export interface ExperienceSubmission {
  id: string
  title: string
  deviceName: string
  faultPhenomenon: string
  process: string
  summary: string
  aiOriginal: string
  manualCorrection: string
  submitter: string
  submitTime: string
  status: ExperienceStatus
  relatedOrder?: string
}

export type ExperienceSubmit = ExperienceSubmission

export interface SubmitExperienceRequest {
  title: string
  deviceName: string
  deviceModel?: string
  faultPhenomenon: string
  process: string
  summary: string
  aiOriginal: string
  manualCorrection: string
  relatedOrder?: string
}

export interface WorkOrderSummary {
  deviceName: string
  deviceModel: string
  faultPhenomenon: string
  aiJudgement: string
  knowledgeSources: string[]
  completedSteps: GuideStep[]
  finalResult: string
  riskReminder: string
  maintenanceAdvice: string
  handler: string
  contactPhone: string
  submitTime: string
  status: WorkOrderStatus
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
