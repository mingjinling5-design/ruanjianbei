import http from './http'
import { mockApi, mockKnowledgeMutations } from './mock'
import type {
  AiFeedbackSubmitRequest,
  ChatRequest,
  ChatImageEvidence,
  ChatReferenceEvidence,
  ChatResult,
  ChatStreamCallbacks,
  ChatStreamDone,
  ChatStreamSession,
  ChatSessionCreateRequest,
  ChatSessionDetail,
  ChatSessionRenameRequest,
  ChatSessionSummary,
  CreateWorkOrderRequest,
  DashboardData,
  DeviceRow,
  EquipmentModel,
  ExperienceSubmission,
  GuideStep,
  KnowledgeRow,
  LoginResult,
  NotificationRow,
  AnnouncementRow,
  CurrentUserProfile,
  UserNotificationPreferences,
  RegisterRequest,
  RepairStep,
  SearchResultItem,
  SmartWorkOrderRequest,
  SubmitExperienceRequest,
  UploadResult,
  VisualImageSearchResponse,
  UserRow,
  WorkOrderSummary,
  WorkOrderDetail,
  WorkOrderRow,
  WorkOrderAdoptDraftResponse
} from '@/types'

const useMock = import.meta.env.VITE_USE_MOCK === 'true'

type ApiMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
type ApiRoute = { method: ApiMethod; path: string }

export const apiRoutes = {
  auth: {
    login: { method: 'POST', path: '/auth/login' },
    register: { method: 'POST', path: '/auth/register' },
    resetPassword: { method: 'POST', path: '/auth/reset-password' },
    logout: { method: 'POST', path: '/auth/logout' },
    currentUser: { method: 'GET', path: '/auth/me' }
  },
  dashboard: {
    getDashboard: { method: 'GET', path: '/dashboard' },
    getAdminOverview: { method: 'GET', path: '/admin/overview' },
    getUserOverview: { method: 'GET', path: '/user/overview' },
    getChartData: { method: 'GET', path: '/dashboard/charts' }
  },
  workOrders: {
    getWorkOrders: { method: 'GET', path: '/work-orders' },
    listMyWorkOrders: { method: 'GET', path: '/work-orders/my' },
    getWorkOrderDetail: { method: 'GET', path: '/work-orders/{id}' },
    createWorkOrder: { method: 'POST', path: '/work-orders' },
    updateWorkOrder: { method: 'PUT', path: '/work-orders/{id}' },
    closeWorkOrder: { method: 'POST', path: '/work-orders/{id}/close' },
    generateWorkOrderSummary: { method: 'POST', path: '/work-orders/summary' },
    submitSmartWorkOrder: { method: 'POST', path: '/work-orders/smart-submit' }
  },
  knowledge: {
    getKnowledgeList: { method: 'GET', path: '/knowledge' },
    listKnowledge: { method: 'GET', path: '/knowledge/documents' },
    getKnowledgeDetail: { method: 'GET', path: '/knowledge/{id}' },
    searchKnowledge: { method: 'POST', path: '/knowledge/search' },
    getKnowledgeLibraries: { method: 'GET', path: '/knowledge/libraries' },
    createKnowledgeLibrary: { method: 'POST', path: '/knowledge/libraries' },
    updateKnowledgeLibrary: { method: 'PUT', path: '/knowledge/libraries/{id}' },
    deleteKnowledgeLibrary: { method: 'DELETE', path: '/knowledge/libraries/{id}' },
    createKnowledgeItem: { method: 'POST', path: '/knowledge/items' },
    updateKnowledgeItem: { method: 'PUT', path: '/knowledge/items/{id}' },
    deleteKnowledgeItem: { method: 'DELETE', path: '/knowledge/items/{id}' },
    uploadKnowledgeDocument: { method: 'POST', path: '/knowledge/documents' },
    getKnowledgeDocumentViewer: { method: 'GET', path: '/knowledge/documents/{id}/viewer' },
    getKnowledgeDocumentFile: { method: 'GET', path: '/knowledge/documents/{id}/file' },
    getKnowledgeDocumentText: { method: 'GET', path: '/knowledge/documents/{id}/text' },
    getKnowledgeChunkContext: { method: 'GET', path: '/knowledge/documents/{documentId}/chunks/{chunkId}/context' },
    getKnowledgeImage: { method: 'GET', path: '/knowledge/images/{imageId}' },
    getKnowledgeImageFile: { method: 'GET', path: '/knowledge/images/{imageId}/file' },
    getKnowledgeGraph: { method: 'GET', path: '/knowledge/graph' },
    rebuildKnowledgeGraph: { method: 'POST', path: '/knowledge/graph/{documentId}/rebuild' }
  },
  ai: {
    chat: { method: 'POST', path: '/ai/chat' },
    sendChatMessage: { method: 'POST', path: '/ai/chat' },
    submitAiFeedback: { method: 'POST', path: '/ai/feedback' },
    recognizeImage: { method: 'POST', path: '/ai/image-recognition' }
  },
  chatSessions: {
    list: { method: 'GET', path: '/chat/sessions' },
    create: { method: 'POST', path: '/chat/sessions' },
    get: { method: 'GET', path: '/chat/sessions/{conversationId}' },
    rename: { method: 'PATCH', path: '/chat/sessions/{conversationId}' },
    delete: { method: 'DELETE', path: '/chat/sessions/{conversationId}' }
  },
  search: {
    multimodalSearch: { method: 'POST', path: '/search/multimodal' },
    generateGuideFromSearch: { method: 'POST', path: '/workflow/generate-guide' }
  },
  workflow: {
    getRepairSteps: { method: 'GET', path: '/workflow/repair-steps' },
    generateGuideFromSearch: { method: 'POST', path: '/workflow/generate-guide' }
  },
  devices: {
    getDevices: { method: 'GET', path: '/devices' },
    getDeviceDetail: { method: 'GET', path: '/devices/{id}' },
    createDevice: { method: 'POST', path: '/devices' },
    updateDevice: { method: 'PUT', path: '/devices/{id}' },
    getEquipmentModels: { method: 'GET', path: '/equipment/models' },
    getDeviceHealth: { method: 'GET', path: '/devices/{id}/health' },
    getDeviceMeasurements: { method: 'GET', path: '/devices/{id}/measurements' },
    addDeviceMeasurement: { method: 'POST', path: '/devices/{id}/measurements' },
    getDeviceHealthOverview: { method: 'GET', path: '/devices/health/overview' },
    getDeviceReliability: { method: 'GET', path: '/devices/{id}/reliability' },
    getDeviceBom: { method: 'GET', path: '/devices/{id}/bom' }
  },
  operations: {
    createSafetyPermit: { method: 'POST', path: '/safety/permits' },
    listSafetyPermits: { method: 'GET', path: '/safety/permits' },
    submitSafetyPermit: { method: 'POST', path: '/safety/permits/{id}/submit' },
    updateSafetyPermit: { method: 'PUT', path: '/safety/permits/{id}' },
    approveSafetyPermit: { method: 'POST', path: '/safety/permits/{id}/approve' },
    rejectSafetyPermit: { method: 'POST', path: '/safety/permits/{id}/reject' },
    closeSafetyPermit: { method: 'POST', path: '/safety/permits/{id}/close' },
    assignWorkOrder: { method: 'POST', path: '/work-orders/{id}/assign' },
    acceptWorkOrder: { method: 'POST', path: '/work-orders/{id}/accept' },
    pauseWorkOrder: { method: 'POST', path: '/work-orders/{id}/pause' },
    resumeWorkOrder: { method: 'POST', path: '/work-orders/{id}/resume' },
    getAssignmentHistory: { method: 'GET', path: '/work-orders/{id}/assignment-history' },
    listMaintenanceTeams: { method: 'GET', path: '/maintenance-teams' },
    getMaintenanceTeam: { method: 'GET', path: '/maintenance-teams/{id}' },
    createMaintenanceTeam: { method: 'POST', path: '/maintenance-teams' },
    updateMaintenanceTeam: { method: 'PUT', path: '/maintenance-teams/{id}' },
    deleteMaintenanceTeam: { method: 'DELETE', path: '/maintenance-teams/{id}' },
    saveMaintenanceEvent: { method: 'POST', path: '/work-orders/{id}/maintenance-event' },
    getReliabilityOverview: { method: 'GET', path: '/reliability/overview' },
    listSpareParts: { method: 'GET', path: '/spare-parts' },
    createSparePart: { method: 'POST', path: '/spare-parts' },
    updateSparePart: { method: 'PUT', path: '/spare-parts/{id}' },
    deleteSparePart: { method: 'DELETE', path: '/spare-parts/{id}' },
    inventoryTransaction: { method: 'POST', path: '/spare-parts/{id}/transactions' },
    inventoryTransactions: { method: 'GET', path: '/spare-parts/{id}/transactions' },
    addDeviceBom: { method: 'POST', path: '/devices/{deviceId}/bom' },
    removeDeviceBom: { method: 'DELETE', path: '/devices/{deviceId}/bom/{bomId}' },
    listPreventivePlans: { method: 'GET', path: '/preventive-plans' },
    createPreventivePlan: { method: 'POST', path: '/preventive-plans' },
    updatePreventivePlan: { method: 'PUT', path: '/preventive-plans/{id}' },
    deletePreventivePlan: { method: 'DELETE', path: '/preventive-plans/{id}' },
    runDuePreventivePlans: { method: 'POST', path: '/preventive-plans/run-due' },
    evaluateAiTrust: { method: 'POST', path: '/ai/trust/evaluate' },
    getLocalInferenceHealth: { method: 'GET', path: '/local-inference/health' },
    localClassify: { method: 'POST', path: '/local-inference/classify' }
  },
  sop: {
    getTemplate: { method: 'GET', path: '/sop/template' },
    submitRecord: { method: 'POST', path: '/sop/record' }
  },
  attachments: {
    createAttachmentRecord: { method: 'POST', path: '/attachments' },
    getAttachmentDetail: { method: 'GET', path: '/attachments/{id}' },
    uploadAttachment: { method: 'POST', path: '/attachments/upload' },
    deleteAttachment: { method: 'DELETE', path: '/attachments/{id}' }
  },
  experiences: {
    submitExperience: { method: 'POST', path: '/experiences' },
    getExperienceSubmissions: { method: 'GET', path: '/experiences' },
    approveExperience: { method: 'POST', path: '/experiences/{id}/approve' },
    rejectExperience: { method: 'POST', path: '/experiences/{id}/reject' },
    deleteExperience: { method: 'DELETE', path: '/experiences/{id}' }
  },
  admin: {
    getUsers: { method: 'GET', path: '/users' },
    createUser: { method: 'POST', path: '/admin/users' },
    updateUser: { method: 'PATCH', path: '/admin/users/{id}' },
    resetUserPassword: { method: 'POST', path: '/admin/users/{id}/reset-password' },
    updateUserStatus: { method: 'PATCH', path: '/users/{id}/status' },
    getAdminLogs: { method: 'GET', path: '/admin/logs' },
    createAdminLog: { method: 'POST', path: '/admin/logs' },
    exportData: { method: 'POST', path: '/admin/export' },
    getAnnouncements: { method: 'GET', path: '/admin/announcements' },
    createAnnouncement: { method: 'POST', path: '/admin/announcements' },
    updateAnnouncement: { method: 'PUT', path: '/admin/announcements/{id}' },
    publishAnnouncement: { method: 'POST', path: '/admin/announcements/{id}/publish' },
    withdrawAnnouncement: { method: 'POST', path: '/admin/announcements/{id}/withdraw' },
    deleteAnnouncement: { method: 'DELETE', path: '/admin/announcements/{id}' },
    getSystemSettings: { method: 'GET', path: '/admin/system-settings' },
    updateSystemSettings: { method: 'PUT', path: '/admin/system-settings' }
  },
  notifications: {
    getNotifications: { method: 'GET', path: '/notifications' },
    markNotificationRead: { method: 'POST', path: '/notifications/{id}/read' }
  },
  account: {
    getCurrentProfile: { method: 'GET', path: '/users/me' },
    updateCurrentProfile: { method: 'PUT', path: '/users/me' },
    currentAvatar: { method: 'GET', path: '/users/me/avatar' },
    uploadCurrentAvatar: { method: 'POST', path: '/users/me/avatar' },
    getNotificationPreferences: { method: 'GET', path: '/users/me/preferences' },
    updateNotificationPreferences: { method: 'PUT', path: '/users/me/preferences' },
    changePassword: { method: 'POST', path: '/users/me/password' }
  },
  agent: {
    createAgentRun: { method: 'POST', path: '/agent/work-orders/draft' },
    streamAgentRun: { method: 'POST', path: '/agent/work-orders/draft/stream' },
    getAgentRun: { method: 'GET', path: '/agent/runs/{runId}' },
    cancelAgentRun: { method: 'POST', path: '/agent/runs/{runId}/cancel' },
    listActiveAgentRuns: { method: 'GET', path: '/agent/runs/active' },
    streamAgentRunById: { method: 'GET', path: '/agent/runs/{runId}/stream' },
    listPendingConfirmations: { method: 'GET', path: '/agent/tool-confirmations/pending' },
    confirmTool: { method: 'POST', path: '/agent/tool-confirmations/{confirmationId}/confirm' },
    rejectTool: { method: 'POST', path: '/agent/tool-confirmations/{confirmationId}/reject' }
  }
} as const

function request<T>(mockRequest: () => Promise<T>, realRequest: () => Promise<T>) {
  return useMock ? mockRequest() : realRequest()
}

function apiUrl(path: string) {
  const base = String(import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
  const normalizedPath = path.startsWith('/') ? path : `/${path}`
  return `${base}${normalizedPath}`
}

function fillPath(path: string, pathParams: Record<string, unknown> = {}) {
  return path.replace(/\{([^}]+)\}/g, (_, key: string) => encodeURIComponent(String(pathParams[key] ?? '')))
}

function reservedPayload<T>(endpoint: string, requestData?: unknown) {
  return Promise.resolve({
    reserved: true,
    endpoint,
    request: requestData ?? null
  } as T)
}

function routeRequest<T>(
  route: { readonly method: ApiMethod; readonly path: string },
  options: { params?: Record<string, unknown>; data?: unknown; pathParams?: Record<string, unknown>; mockData?: T } = {}
) {
  const endpoint = `${route.method} ${route.path}`
  return request<T>(
    () => options.mockData !== undefined ? Promise.resolve(options.mockData) : reservedPayload<T>(endpoint, options.data ?? options.params),
    async () => {
      const path = fillPath(route.path, options.pathParams)
      if (route.method === 'GET') return http.get(path, { params: options.params })
      if (route.method === 'DELETE') return http.delete(path, { data: options.data })
      if (route.method === 'PUT') return http.put(path, options.data)
      if (route.method === 'PATCH') return http.patch(path, options.data)
      return http.post(path, options.data)
    }
  )
}

function firstText(...values: unknown[]) {
  const found = values.find(value => value !== undefined && value !== null && String(value).trim() !== '')
  return found === undefined ? '' : String(found).trim()
}

function requireDeviceId(value: string | number) {
  const id = String(value ?? '').trim()
  if (!/^\d+$/.test(id) || Number(id) <= 0) {
    throw new Error('设备标识无效，请从设备台账重新选择设备')
  }
  return id
}

function normalizeDeviceStatus(value: unknown) {
  if (value === 0 || value === '0') return '停用'
  if (value === 2 || value === '2') return '检修中'
  if (value === 3 || value === '3') return '异常'
  const text = firstText(value, '未知')
  const upper = text.toUpperCase()
  const map: Record<string, string> = {
    ENABLED: '运行中',
    ENABLE: '运行中',
    RUNNING: '运行中',
    NORMAL: '运行中',
    DISABLED: '停用',
    STOPPED: '停用',
    REPAIRING: '检修中',
    MAINTENANCE: '检修中',
    FAULT: '异常',
    ABNORMAL: '异常',
    ERROR: '异常'
  }
  if (map[upper]) return map[upper]
  if (/停用/.test(text)) return '停用'
  if (/检修|维修|维护/.test(text)) return '检修中'
  if (/异常|故障|告警/.test(text)) return '异常'
  if (/启用|正常|运行/.test(text)) return '运行中'
  return text
}

function normalizeDeviceRow(item: Record<string, unknown>): DeviceRow {
  const status = normalizeDeviceStatus(item.runningStatus ?? item.statusText ?? item.deviceStatus ?? item.status)
  const healthValue = item.health === undefined || item.health === null || item.health === '' ? null : Number(item.health)
  return {
    id: String(item.id ?? item.deviceId ?? item.deviceCode ?? item.code ?? ''),
    code: firstText(item.deviceCode, item.code, item.id),
    name: firstText(item.deviceName, item.name, item.model, item.deviceCode, '未命名设备'),
    model: firstText(item.deviceModel, item.model, item.specification, '--'),
    type: firstText(item.type, item.category, item.deviceType, '设备'),
    area: firstText(item.area, item.region, item.manufacturer),
    status,
    level: firstText(item.level, status === '停用' ? 'B' : 'A'),
    dept: firstText(item.department, item.dept, item.useDepartment),
    manufacturer: firstText(item.manufacturer),
    lastRepair: firstText(item.lastRepair, item.lastInspectionAt, item.lastMaintenanceDate),
    nextMaintenance: firstText(item.nextMaintenance, item.nextMaintenanceAt, item.nextMaintenanceDate),
    updatedAt: firstText(item.updatedAt, item.updateTime, item.modifiedAt),
    health: healthValue !== null && Number.isFinite(healthValue) ? healthValue : undefined,
    risk: firstText(item.risk, item.riskLevel),
    description: firstText(item.description, item.deviceDesc, item.remark),
    documents: item.attachmentOriginalName ? [String(item.attachmentOriginalName)] : [],
    lifecycle: [
      { time: firstText(item.createdAt), title: '设备登记', desc: '设备已纳入台账。' },
      { time: firstText(item.lastInspectionAt, item.lastRepair), title: '最近检修', desc: '最近一次维护记录。' },
      { time: firstText(item.nextMaintenanceAt, item.nextMaintenance), title: '下次保养', desc: '按计划进行巡检或保养。' }
    ].filter(item => item.time)
  }
}

function normalizeDevicePayload(data: Record<string, unknown>) {
  return {
    deviceCode: firstText(data.deviceCode, data.code),
    deviceName: firstText(data.deviceName, data.name),
    deviceModel: firstText(data.deviceModel, data.model),
    category: firstText(data.category, data.type),
    manufacturer: firstText(data.manufacturer, data.area),
    area: firstText(data.area, data.manufacturer),
    department: firstText(data.department, data.dept),
    runningStatus: firstText(data.runningStatus, data.status, '运行中'),
    lastInspectionAt: firstText(data.lastInspectionAt, data.lastRepair),
    nextMaintenanceAt: firstText(data.nextMaintenanceAt, data.nextMaintenance),
    description: firstText(data.description)
  }
}

function authHeaders() {
  const headers: Record<string, string> = {
    Accept: 'text/event-stream',
    'Content-Type': 'application/json'
  }
  const token = localStorage.getItem('token')
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }
  return headers
}

function asRecord(value: unknown): Record<string, unknown> | undefined {
  return value && typeof value === 'object' ? value as Record<string, unknown> : undefined
}

function normalizeImageEvidence(value: unknown): ChatImageEvidence | undefined {
  const record = asRecord(value)
  if (!record) return undefined
  const sourceLocation = asRecord(record.sourceLocation)
  const rawImageId = record.imageId ?? sourceLocation?.imageId ?? record.id
  const imageUrl = record.imageUrl ?? record.url ?? record.src ?? sourceLocation?.sourceUrl
  if (rawImageId == null || imageUrl == null) return undefined
  const rawPageNo = record.pageNo ?? record.page ?? sourceLocation?.pageNumber
  const pageNo = rawPageNo == null || rawPageNo === '' ? undefined : Number(rawPageNo)
  return {
    imageId: typeof rawImageId === 'number' ? rawImageId : String(rawImageId),
    imageUrl: String(imageUrl),
    title: record.title == null && sourceLocation?.fileName == null ? undefined : String(record.title ?? sourceLocation?.fileName),
    pageNo: Number.isFinite(pageNo) ? pageNo : undefined,
    content: record.content == null ? undefined : String(record.content),
    sourceLocation: sourceLocation ? {
      documentId: sourceLocation.documentId == null ? undefined : String(sourceLocation.documentId),
      chunkId: sourceLocation.chunkId == null ? undefined : String(sourceLocation.chunkId),
      imageId: sourceLocation.imageId == null ? undefined : String(sourceLocation.imageId),
      pageNumber: Number.isFinite(Number(sourceLocation.pageNumber)) ? Number(sourceLocation.pageNumber) : undefined,
      fileName: sourceLocation.fileName == null ? undefined : String(sourceLocation.fileName),
      sectionTitle: sourceLocation.sectionTitle == null ? undefined : String(sourceLocation.sectionTitle),
      sourceUrl: sourceLocation.sourceUrl == null ? undefined : String(sourceLocation.sourceUrl),
      viewerUrl: sourceLocation.viewerUrl == null ? undefined : String(sourceLocation.viewerUrl)
    } : undefined
  }
}

function normalizeImageEvidences(value: unknown): ChatImageEvidence[] {
  return Array.isArray(value)
    ? value.map(normalizeImageEvidence).filter((item): item is ChatImageEvidence => Boolean(item))
    : []
}

function imagesFromRecord(record?: Record<string, unknown>) {
  if (!record) return []
  return normalizeImageEvidences(record.images ?? record.imageEvidences)
}

function normalizeReferenceEvidence(value: unknown): ChatReferenceEvidence | undefined {
  const record = asRecord(value)
  if (!record) return undefined
  const sourceLocation = asRecord(record.sourceLocation)
  const evidenceType = record.evidenceType == null ? undefined : String(record.evidenceType)
  const chunkId = record.chunkId ?? sourceLocation?.chunkId ?? record.id
  const imageId = record.imageId ?? sourceLocation?.imageId
  const content = record.content ?? record.summary ?? record.text
  if (chunkId == null && imageId == null && content == null && record.title == null) return undefined
  const rawPageNo = record.pageNo ?? record.page ?? sourceLocation?.pageNumber
  const pageNo = rawPageNo == null || rawPageNo === '' ? undefined : Number(rawPageNo)
  const rawScore = record.score
  const score = rawScore == null || rawScore === '' ? undefined : Number(rawScore)
  return {
    evidenceType,
    documentId: record.documentId == null && sourceLocation?.documentId == null ? undefined : String(record.documentId ?? sourceLocation?.documentId),
    chunkId: chunkId == null ? undefined : String(chunkId),
    imageId: imageId == null ? undefined : String(imageId),
    title: record.title == null && sourceLocation?.fileName == null ? undefined : String(record.title ?? sourceLocation?.fileName),
    content: content == null ? undefined : String(content),
    imageUrl: record.imageUrl == null && sourceLocation?.sourceUrl == null ? undefined : String(record.imageUrl ?? sourceLocation?.sourceUrl),
    pageNo: Number.isFinite(pageNo) ? pageNo : undefined,
    score: Number.isFinite(score) ? score : undefined,
    sourceLocation: sourceLocation ? {
      documentId: sourceLocation.documentId == null ? undefined : String(sourceLocation.documentId),
      chunkId: sourceLocation.chunkId == null ? undefined : String(sourceLocation.chunkId),
      imageId: sourceLocation.imageId == null ? undefined : String(sourceLocation.imageId),
      pageNumber: Number.isFinite(Number(sourceLocation.pageNumber)) ? Number(sourceLocation.pageNumber) : undefined,
      fileName: sourceLocation.fileName == null ? undefined : String(sourceLocation.fileName),
      sectionTitle: sourceLocation.sectionTitle == null ? undefined : String(sourceLocation.sectionTitle),
      sourceUrl: sourceLocation.sourceUrl == null ? undefined : String(sourceLocation.sourceUrl),
      viewerUrl: sourceLocation.viewerUrl == null ? undefined : String(sourceLocation.viewerUrl)
    } : undefined
  }
}

function normalizeReferenceEvidences(value: unknown): ChatReferenceEvidence[] {
  return Array.isArray(value)
    ? value.map(normalizeReferenceEvidence).filter((item): item is ChatReferenceEvidence => Boolean(item))
    : []
}

function referencesFromRecord(record?: Record<string, unknown>) {
  if (!record) return []
  return normalizeReferenceEvidences(record.references ?? record.textEvidences)
}

function mergeImages(target: ChatImageEvidence[], incoming: ChatImageEvidence[]) {
  for (const image of incoming) {
    const key = String(image.imageId)
    const index = target.findIndex((item) => String(item.imageId) === key)
    if (index === -1) {
      target.push(image)
    } else {
      target[index] = { ...target[index], ...image }
    }
  }
}

function mergeReferences(target: ChatReferenceEvidence[], incoming: ChatReferenceEvidence[]) {
  for (const reference of incoming) {
    const key = `${reference.evidenceType || 'TEXT'}:${reference.chunkId || reference.imageId || reference.title || reference.content}`
    const index = target.findIndex((item) => `${item.evidenceType || 'TEXT'}:${item.chunkId || item.imageId || item.title || item.content}` === key)
    if (index === -1) {
      target.push(reference)
    } else {
      target[index] = { ...target[index], ...reference }
    }
  }
}

function parsePayload(value: string): unknown {
  try {
    return JSON.parse(value)
  } catch {
    return value
  }
}

function unwrapPayload(payload: unknown) {
  const response = asRecord(payload)
  if (response && 'code' in response) {
    const code = Number(response.code)
    if (code !== 200) {
      throw new Error(String(response.message || 'Chat request failed'))
    }
    return response.data ?? response
  }
  return payload
}

function parseSseBlock(block: string) {
  let event = 'message'
  const data: string[] = []
  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) {
      event = line.slice('event:'.length).trim()
    } else if (line.startsWith('data:')) {
      data.push(line.slice('data:'.length).trimStart())
    }
  }
  return { event, data: data.join('\n') }
}

function nextSseSeparator(buffer: string) {
  const lf = buffer.indexOf('\n\n')
  const crlf = buffer.indexOf('\r\n\r\n')
  if (lf === -1) return crlf
  if (crlf === -1) return lf
  return Math.min(lf, crlf)
}

function sseSeparatorLength(buffer: string, index: number) {
  return buffer.slice(index, index + 4) === '\r\n\r\n' ? 4 : 2
}

function createAbortError() {
  return new DOMException('Chat request stopped', 'AbortError')
}

function throwIfAborted(signal?: AbortSignal) {
  if (signal?.aborted) {
    throw createAbortError()
  }
}

function waitForMockChunk(ms: number, signal?: AbortSignal) {
  throwIfAborted(signal)
  return new Promise<void>((resolve, reject) => {
    const timer = window.setTimeout(resolve, ms)
    signal?.addEventListener('abort', () => {
      window.clearTimeout(timer)
      reject(createAbortError())
    }, { once: true })
  })
}

function normalizeSseEvent(eventName: string, data: string) {
  const payload = unwrapPayload(parsePayload(data))
  const record = asRecord(payload)
  const dataRecord = asRecord(record?.data) || record
  const type = String(dataRecord?.type || eventName)
  return { payload, record: dataRecord, type }
}

function resolveDelta(eventName: string, data: string) {
  const normalized = normalizeSseEvent(eventName, data)
  const content = normalized.record?.content ?? normalized.record?.delta ?? (
    typeof normalized.payload === 'string' ? normalized.payload : undefined
  )
  return { event: normalized.record as ChatStreamDone | undefined, content: content == null ? '' : String(content) }
}

async function streamChatRequest(data: ChatRequest, callbacks: ChatStreamCallbacks = {}): Promise<ChatResult> {
  const { signal } = callbacks
  if (useMock) {
    throwIfAborted(signal)
    const result = await mockApi.chat(data)
    throwIfAborted(signal)
    for (let index = 0; index < result.reply.length; index += 8) {
      await waitForMockChunk(26, signal)
      callbacks.onDelta?.(result.reply.slice(index, index + 8))
    }
    callbacks.onDone?.({ answer: result.reply })
    return result
  }

  const response = await fetch(apiUrl('/ai/chat'), {
    method: 'POST',
    headers: authHeaders(),
    signal,
    body: JSON.stringify({
      conversationId: data.conversationId,
      prompt: data.message,
      deviceId: data.deviceId,
      workOrderId: data.workOrderId,
      useKnowledge: true,
      imageUrls: data.imageUrls ?? []
    })
  })

  if (!response.ok || !response.body) {
    throw new Error(await response.text() || `Chat request failed: ${response.status}`)
  }

  if (!String(response.headers.get('content-type') || '').includes('text/event-stream')) {
    const text = await response.text()
    try {
      unwrapPayload(parsePayload(text))
    } catch (error) {
      throw error
    }
    throw new Error(text || 'Chat stream did not return text/event-stream')
  }

  const reader = response.body.getReader()
  const cancelReader = () => {
    reader.cancel().catch(() => undefined)
  }
  signal?.addEventListener('abort', cancelReader, { once: true })
  const decoder = new TextDecoder()
  let buffer = ''
  let reply = ''
  let conversationId: string | undefined
  let messageId: string | undefined
  const images: ChatImageEvidence[] = []
  const references: ChatReferenceEvidence[] = []

  const consume = (block: string) => {
    const parsed = parseSseBlock(block)
    if (!parsed.data) return

    if (parsed.event === 'session') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      // session 不是最终引用来源：以本事件携带的引用为准，避免把全部候选提前当最终引用。
      references.splice(0, references.length, ...referencesFromRecord(normalized.record))
      images.splice(0, images.length, ...imagesFromRecord(normalized.record))
      const session = normalized.record as unknown as ChatStreamSession
      conversationId = session.conversationId || conversationId
      messageId = session.messageId || messageId
      callbacks.onSession?.({ ...session, references: session.references || [...references], images: session.images || [...images] })
      return
    }

    if (parsed.event === 'done') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      // done 是最终引用来源：必须覆盖 session 期间累积的候选引用，而不是合并。
      references.splice(0, references.length, ...referencesFromRecord(normalized.record))
      images.splice(0, images.length, ...imagesFromRecord(normalized.record))
      const done = normalized.record as unknown as ChatStreamDone
      conversationId = done.conversationId || conversationId
      messageId = done.messageId || messageId
      if (done.answer) reply = done.answer
      callbacks.onDone?.({ ...done, references: done.references || [...references], images: done.images || [...images] })
      return
    }

    if (parsed.event === 'error') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      const error = new Error(String(normalized.record?.error || normalized.record?.message || 'Chat stream failed'))
      callbacks.onError?.(error)
      throw error
    }

    const delta = resolveDelta(parsed.event, parsed.data)
    mergeImages(images, imagesFromRecord(delta.event as unknown as Record<string, unknown> | undefined))
    if (delta.content) {
      reply += delta.content
      callbacks.onDelta?.(delta.content, delta.event)
    }
  }

  try {
    while (true) {
      throwIfAborted(signal)
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let separator = nextSseSeparator(buffer)
      while (separator !== -1) {
        const block = buffer.slice(0, separator).trim()
        buffer = buffer.slice(separator + sseSeparatorLength(buffer, separator))
        if (block) consume(block)
        separator = nextSseSeparator(buffer)
      }
    }

    throwIfAborted(signal)
    buffer += decoder.decode()
    if (buffer.trim()) consume(buffer.trim())
  } finally {
    signal?.removeEventListener('abort', cancelReader)
  }

  return { reply, references, images, conversationId, messageId }
}

type AgentStreamCallbacks = {
  signal?: AbortSignal
  onRun?: (event: Record<string, unknown>) => void
  onStepStarted?: (event: Record<string, unknown>) => void
  onStepFinished?: (event: Record<string, unknown>) => void
  onConfirmationRequired?: (event: Record<string, unknown>) => void
  onDone?: (event: Record<string, unknown>) => void
  onError?: (error: Error) => void
}

async function streamAgentRequest(
  path: string,
  options: { method?: 'GET' | 'POST'; data?: Record<string, unknown>; callbacks?: AgentStreamCallbacks } = {}
) {
  const callbacks = options.callbacks || {}
  const { signal } = callbacks
  if (useMock) {
    return reservedPayload<{ runId: string; result: Record<string, unknown> | null }>(`${options.method || 'POST'} ${path}`, options.data)
  }

  const response = await fetch(apiUrl(path), {
    method: options.method || 'POST',
    headers: authHeaders(),
    signal,
    body: options.method === 'GET' ? undefined : JSON.stringify(options.data || {})
  })

  if (!response.ok || !response.body) {
    throw new Error(await response.text() || `Agent stream request failed: ${response.status}`)
  }

  if (!String(response.headers.get('content-type') || '').includes('text/event-stream')) {
    const text = await response.text()
    try {
      unwrapPayload(parsePayload(text))
    } catch (error) {
      throw error
    }
    throw new Error(text || 'Agent stream did not return text/event-stream')
  }

  const reader = response.body.getReader()
  const cancelReader = () => {
    reader.cancel().catch(() => undefined)
  }
  signal?.addEventListener('abort', cancelReader, { once: true })
  const decoder = new TextDecoder()
  let buffer = ''
  let runId = ''
  let result: Record<string, unknown> | null = null

  const consume = (block: string) => {
    const parsed = parseSseBlock(block)
    if (!parsed.data) return
    const normalized = normalizeSseEvent(parsed.event, parsed.data)
    const event = (normalized.record || {}) as Record<string, unknown>
    if (typeof event.runId === 'string') runId = event.runId

    if (parsed.event === 'run') callbacks.onRun?.(event)
    else if (parsed.event === 'step_started') callbacks.onStepStarted?.(event)
    else if (parsed.event === 'step_finished') callbacks.onStepFinished?.(event)
    else if (parsed.event === 'confirmation_required') callbacks.onConfirmationRequired?.(event)
    else if (parsed.event === 'done') {
      result = event
      callbacks.onDone?.(event)
    } else if (parsed.event === 'error') {
      const error = new Error(String(event.error || event.message || 'Agent stream failed'))
      callbacks.onError?.(error)
      throw error
    }
  }

  try {
    while (true) {
      throwIfAborted(signal)
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let separator = nextSseSeparator(buffer)
      while (separator !== -1) {
        const block = buffer.slice(0, separator).trim()
        buffer = buffer.slice(separator + sseSeparatorLength(buffer, separator))
        if (block) consume(block)
        separator = nextSseSeparator(buffer)
      }
    }

    throwIfAborted(signal)
    buffer += decoder.decode()
    if (buffer.trim()) consume(buffer.trim())
  } finally {
    signal?.removeEventListener('abort', cancelReader)
  }

  return { runId, result }
}

export const api = {
  routes: apiRoutes,

  getEndpoint: (name: string) => {
    for (const group of Object.values(apiRoutes)) {
      const route = (group as Record<string, ApiRoute>)[name]
      if (route) return `${route.method} /api${route.path}`
    }
    return ''
  },

  ensureAuthToken: () => {
    const token = localStorage.getItem('token')
    return token ? Promise.resolve(token) : Promise.reject(new Error('请先登录后再访问系统数据'))
  },

  login: (data: { username: string; password: string; portal?: 'user' | 'admin' }) =>
    request<LoginResult>(() => mockApi.login(data), () => http.post('/auth/login', { username: data.username, password: data.password })),

  register: (data: RegisterRequest) =>
    request<LoginResult>(() => mockApi.register(data), () => http.post('/auth/register', data)),

  resetPassword: (data: { username?: string; phone: string }) =>
    request(() => mockApi.resetPassword(data), () => http.post('/auth/reset-password', data)),

  logout: () =>
    routeRequest(apiRoutes.auth.logout),

  getCurrentUser: () =>
    routeRequest(apiRoutes.auth.currentUser, { mockData: { username: localStorage.getItem('username') || '普通用户', role: localStorage.getItem('role') || 'user' } }),

  getDashboard: () =>
    request<DashboardData>(() => mockApi.getDashboard(), () => http.get('/dashboard')),

  getAdminOverview: (params?: Record<string, unknown>) =>
    routeRequest(apiRoutes.dashboard.getAdminOverview, { params }),

  getUserOverview: (params?: Record<string, unknown>) =>
    routeRequest(apiRoutes.dashboard.getUserOverview, { params }),

  getChartData: (params?: Record<string, unknown>) =>
    routeRequest(apiRoutes.dashboard.getChartData, { params }),

  getWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.getWorkOrders(params), () => http.get('/work-orders', { params })),

  listWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.getWorkOrders(params), () => http.get('/work-orders', { params })),

  listMyWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.listMyWorkOrders(params), () => http.get('/work-orders/my', { params })),

  getWorkOrderDetail: (id: string) =>
    request<WorkOrderDetail>(() => mockApi.getWorkOrderDetail(id), () => http.get(`/work-orders/${id}`)),

  createWorkOrder: (data: CreateWorkOrderRequest) =>
    request<WorkOrderDetail>(() => mockApi.createWorkOrder(data), () => http.post('/work-orders', data)),

  updateWorkOrder: (id: string, data: Partial<WorkOrderDetail>) =>
    routeRequest<WorkOrderDetail>(apiRoutes.workOrders.updateWorkOrder, { pathParams: { id }, data }),

  closeWorkOrder: (id: string, data?: Record<string, unknown>) =>
    request<WorkOrderDetail>(() => mockApi.closeWorkOrder(id, data), () => http.post(`/work-orders/${encodeURIComponent(id)}/close`, data)),

  chat: (data: ChatRequest) =>
    request<ChatResult>(
      () => mockApi.chat(data),
      () => streamChatRequest(data)
    ),

  sendChatMessage: (data: ChatRequest) =>
    request<ChatResult>(
      () => mockApi.sendChatMessage(data),
      () => streamChatRequest(data)
    ),

  streamChat: (data: ChatRequest, callbacks?: ChatStreamCallbacks) =>
    streamChatRequest(data, callbacks),

  listChatSessions: () =>
    routeRequest<ChatSessionSummary[]>(apiRoutes.chatSessions.list),

  createChatSession: (data?: ChatSessionCreateRequest) =>
    routeRequest<ChatSessionSummary>(apiRoutes.chatSessions.create, { data }),

  getChatSession: (conversationId: string) =>
    routeRequest<ChatSessionDetail>(apiRoutes.chatSessions.get, { pathParams: { conversationId } }),

  renameChatSession: (conversationId: string, data: ChatSessionRenameRequest) =>
    routeRequest<ChatSessionSummary>(apiRoutes.chatSessions.rename, { pathParams: { conversationId }, data }),

  deleteChatSession: (conversationId: string) =>
    routeRequest<void>(apiRoutes.chatSessions.delete, { pathParams: { conversationId } }),

  getKnowledgeList: (params?: Record<string, unknown>) =>
    request<KnowledgeRow[]>(() => mockKnowledgeMutations.getKnowledgeList(params), () => http.get('/knowledge', { params })),

  listKnowledge: (params?: Record<string, unknown>) =>
    request<KnowledgeRow[]>(() => mockKnowledgeMutations.getKnowledgeList(params), () => http.get('/knowledge/documents', { params })),

  getKnowledgeDetail: (id: string) =>
    request<KnowledgeRow>(() => mockApi.getKnowledgeDetail(id) as Promise<KnowledgeRow>, () => http.get(`/knowledge/${encodeURIComponent(id)}`)),

  getKnowledgeLibraries: (params?: Record<string, unknown>) =>
    request(() => mockKnowledgeMutations.getKnowledgeLibraries(), () => http.get('/knowledge/libraries', { params })),

  listKnowledgeLibraries: (params?: Record<string, unknown>) =>
    request(() => mockKnowledgeMutations.getKnowledgeLibraries(), () => http.get('/knowledge/libraries', { params })),

  createKnowledgeLibrary: (data: Record<string, unknown>) =>
    request(() => mockKnowledgeMutations.createKnowledgeLibrary(data), () => http.post('/knowledge/libraries', data)),

  updateKnowledgeLibrary: (id: string, data: Record<string, unknown>) =>
    routeRequest(apiRoutes.knowledge.updateKnowledgeLibrary, { pathParams: { id }, data }),

  deleteKnowledgeLibrary: (id: string) =>
    request(() => mockKnowledgeMutations.deleteKnowledgeLibrary(id), () => http.delete(`/knowledge/libraries/${encodeURIComponent(id)}`)),

  createKnowledgeItem: (data: Record<string, unknown>) =>
    request(() => mockKnowledgeMutations.createKnowledgeItem(data), () => http.post('/knowledge/items', data)),

  updateKnowledgeItem: (id: string, data: Record<string, unknown>) =>
    routeRequest(apiRoutes.knowledge.updateKnowledgeItem, { pathParams: { id }, data }),

  deleteKnowledgeItem: (id: string) =>
    routeRequest(apiRoutes.knowledge.deleteKnowledgeItem, { pathParams: { id } }),

  searchKnowledge: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.searchKnowledge(data), () => http.post('/knowledge/search', data)),

  searchKnowledgeImage: (data: FormData) =>
    request<VisualImageSearchResponse>(() => mockApi.searchKnowledgeImage(data), () => http.post('/knowledge/search/image', data)),

  uploadDocument: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return request<UploadResult>(() => mockApi.uploadDocument(file), () => http.post('/upload', formData))
  },

  uploadKnowledgeDocument: (data: FormData | Record<string, unknown>) =>
    routeRequest(apiRoutes.knowledge.uploadKnowledgeDocument, { data }),

  getKnowledgeDocumentViewer: (id: string) =>
    routeRequest(apiRoutes.knowledge.getKnowledgeDocumentViewer, { pathParams: { id } }),

  getKnowledgeDocumentFile: (id: string) =>
    routeRequest(apiRoutes.knowledge.getKnowledgeDocumentFile, { pathParams: { id } }),

  getKnowledgeDocumentFileUrl: (id: string) =>
    apiUrl(fillPath(apiRoutes.knowledge.getKnowledgeDocumentFile.path, { id })),

  getKnowledgeDocumentTextUrl: (id: string) =>
    apiUrl(fillPath(apiRoutes.knowledge.getKnowledgeDocumentText.path, { id })),

  getKnowledgeChunkContext: (documentId: string, chunkId: string, params?: Record<string, unknown>) =>
    routeRequest(apiRoutes.knowledge.getKnowledgeChunkContext, { pathParams: { documentId, chunkId }, params }),

  getKnowledgeImage: (imageId: string) =>
    routeRequest(apiRoutes.knowledge.getKnowledgeImage, { pathParams: { imageId } }),

  getKnowledgeImageFile: (imageId: string) =>
    http.get(`/knowledge/images/${encodeURIComponent(imageId)}/file`, { responseType: 'blob' }).then((response) => response),

  submitExperience: (data: SubmitExperienceRequest) =>
    request<ExperienceSubmission>(() => mockApi.submitExperience(data), () => http.post('/experiences', data)),

  getExperienceSubmissions: (params?: Record<string, unknown>) =>
    request<ExperienceSubmission[]>(() => mockApi.getExperienceSubmissions(params), () => http.get('/experiences', { params })),

  listExperienceSubmissions: (params?: Record<string, unknown>) =>
    request<ExperienceSubmission[]>(() => mockApi.getExperienceSubmissions(params), () => http.get('/experiences', { params })),

  approveExperience: (id: string) =>
    request(() => mockApi.approveExperience(id), () => http.post(`/experiences/${id}/approve`)),

  rejectExperience: (id: string) =>
    request(() => mockApi.rejectExperience(id), () => http.post(`/experiences/${id}/reject`)),

  deleteExperience: (id: string) =>
    routeRequest(apiRoutes.experiences.deleteExperience, { pathParams: { id } }),

  submitAiFeedback: (data: AiFeedbackSubmitRequest) =>
    routeRequest(apiRoutes.ai.submitAiFeedback, { data }),

  getUsers: () =>
    request<UserRow[]>(() => mockApi.getUsers(), () => http.get('/users')),

  listUsers: (params?: Record<string, unknown>) =>
    routeRequest<UserRow[]>(apiRoutes.admin.getUsers, { params }),

  createUser: (data: Record<string, unknown>) =>
    routeRequest(apiRoutes.admin.createUser, { data }),

  updateUser: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<CurrentUserProfile>(apiRoutes.admin.updateUser, { pathParams: { id }, data }),

  resetUserPassword: (id: string | number, newPassword: string) =>
    routeRequest<void>(apiRoutes.admin.resetUserPassword, { pathParams: { id }, data: { newPassword } }),

  updateUserStatus: (id: string, status: string) =>
    routeRequest(apiRoutes.admin.updateUserStatus, { pathParams: { id }, data: { status } }),

  getDevices: () =>
    request<DeviceRow[]>(() => mockApi.getDevices(), async () => {
      const rows = await http.get('/devices')
      return Array.isArray(rows)
        ? rows.map((item: Record<string, unknown>) => normalizeDeviceRow(item))
        : []
    }),

  listDevices: (params?: Record<string, unknown>) =>
    routeRequest<DeviceRow[]>(apiRoutes.devices.getDevices, { params }),

  getDeviceDetail: (id: string | number) =>
    request<DeviceRow>(() => mockApi.getDevices().then(rows => rows.find(row => row.id === String(id)) as DeviceRow), async () => {
      const row = await http.get(`/devices/${encodeURIComponent(requireDeviceId(id))}`)
      return normalizeDeviceRow(row as unknown as Record<string, unknown>)
    }),

  createDevice: (data: Record<string, unknown>) =>
    request<DeviceRow>(() => reservedPayload<DeviceRow>('POST /devices', data), async () => {
      const row = await http.post('/devices', normalizeDevicePayload(data))
      return normalizeDeviceRow(row as unknown as Record<string, unknown>)
    }),

  updateDevice: (id: string | number, data: Record<string, unknown>) =>
    request<DeviceRow>(() => reservedPayload<DeviceRow>(`PUT /devices/${requireDeviceId(id)}`, data), async () => {
      const row = await http.put(`/devices/${encodeURIComponent(requireDeviceId(id))}`, normalizeDevicePayload(data))
      return normalizeDeviceRow(row as unknown as Record<string, unknown>)
    }),

  getDeviceHealth: (id: string | number, params?: Record<string, unknown>) =>
    routeRequest(apiRoutes.devices.getDeviceHealth, { pathParams: { id: requireDeviceId(id) }, params }),

  getDeviceMeasurements: (id: string | number, params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.devices.getDeviceMeasurements, { pathParams: { id: requireDeviceId(id) }, params }),

  addDeviceMeasurement: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.devices.addDeviceMeasurement, { pathParams: { id: requireDeviceId(id) }, data }),

  getDeviceHealthOverview: () =>
    routeRequest<Record<string, unknown>>(apiRoutes.devices.getDeviceHealthOverview),

  getDeviceReliability: (id: string | number) =>
    routeRequest<Record<string, unknown>>(apiRoutes.devices.getDeviceReliability, { pathParams: { id: requireDeviceId(id) } }),

  getDeviceBom: (id: string | number) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.devices.getDeviceBom, { pathParams: { id: requireDeviceId(id) } }),

  createSafetyPermit: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.createSafetyPermit, { data }),
  listSafetyPermits: (params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.listSafetyPermits, { params }),

  submitSafetyPermit: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.submitSafetyPermit, { pathParams: { id }, data }),

  updateSafetyPermit: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.updateSafetyPermit, { pathParams: { id }, data }),

  approveSafetyPermit: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.approveSafetyPermit, { pathParams: { id }, data }),

  rejectSafetyPermit: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.rejectSafetyPermit, { pathParams: { id }, data }),

  closeSafetyPermit: (id: string | number, data?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.closeSafetyPermit, { pathParams: { id }, data }),

  getSopTemplate: (params: { deviceModel: string; inspectionLevel: string; deviceFamily?: string; taskType?: string }) =>
    routeRequest<Record<string, unknown>>(apiRoutes.sop.getTemplate, { params }),

  submitSopRecord: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.sop.submitRecord, { data }),

  assignWorkOrder: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.assignWorkOrder, { pathParams: { id }, data }),

  acceptWorkOrder: (id: string | number) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.acceptWorkOrder, { pathParams: { id } }),

  pauseWorkOrder: (id: string | number, reason: string) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.pauseWorkOrder, { pathParams: { id }, data: { reason } }),

  resumeWorkOrder: (id: string | number) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.resumeWorkOrder, { pathParams: { id } }),

  getAssignmentHistory: (id: string | number) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.getAssignmentHistory, { pathParams: { id } }),

  listMaintenanceTeams: (params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.listMaintenanceTeams, { params }),

  getMaintenanceTeam: (id: string | number) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.getMaintenanceTeam, { pathParams: { id } }),

  createMaintenanceTeam: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.createMaintenanceTeam, { data }),

  updateMaintenanceTeam: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.updateMaintenanceTeam, { pathParams: { id }, data }),

  deleteMaintenanceTeam: (id: string | number) =>
    routeRequest<void>(apiRoutes.operations.deleteMaintenanceTeam, { pathParams: { id } }),

  saveMaintenanceEvent: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.saveMaintenanceEvent, { pathParams: { id }, data }),

  getReliabilityOverview: () =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.getReliabilityOverview),

  listSpareParts: (params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.listSpareParts, { params }),

  createSparePart: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.createSparePart, { data }),

  updateSparePart: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.updateSparePart, { pathParams: { id }, data }),

  deleteSparePart: (id: string | number) =>
    routeRequest<void>(apiRoutes.operations.deleteSparePart, { pathParams: { id } }),

  inventoryTransaction: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.inventoryTransaction, { pathParams: { id }, data }),

  inventoryTransactions: (id: string | number, params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.inventoryTransactions, { pathParams: { id }, params }),

  addDeviceBom: (deviceId: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.addDeviceBom, { pathParams: { deviceId }, data }),

  removeDeviceBom: (deviceId: string | number, bomId: string | number) =>
    routeRequest<void>(apiRoutes.operations.removeDeviceBom, { pathParams: { deviceId, bomId } }),

  listPreventivePlans: (params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>[]>(apiRoutes.operations.listPreventivePlans, { params }),

  createPreventivePlan: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.createPreventivePlan, { data }),

  updatePreventivePlan: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.updatePreventivePlan, { pathParams: { id }, data }),

  deletePreventivePlan: (id: string | number) =>
    routeRequest<void>(apiRoutes.operations.deletePreventivePlan, { pathParams: { id } }),

  runDuePreventivePlans: () =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.runDuePreventivePlans),

  evaluateAiTrust: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.evaluateAiTrust, { data }),

  getLocalInferenceHealth: () =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.getLocalInferenceHealth),

  localClassify: (text: string) =>
    routeRequest<Record<string, unknown>>(apiRoutes.operations.localClassify, { data: { text } }),

  getEquipmentModels: () =>
    request<EquipmentModel[]>(() => mockApi.getEquipmentModels(), () => http.get('/equipment/models')),

  listEquipmentModels: (params?: Record<string, unknown>) =>
    routeRequest<EquipmentModel[]>(apiRoutes.devices.getEquipmentModels, { params }),

  getRepairSteps: () =>
    request<RepairStep[]>(() => mockApi.getRepairSteps(), () => http.get('/workflow/repair-steps')),

  generateGuideFromSearch: (data?: Record<string, unknown>) =>
    request<GuideStep[]>(() => mockApi.generateGuideFromSearch(data), () => http.post('/workflow/generate-guide', data)),

  getKnowledgeGraph: (params?: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.knowledge.getKnowledgeGraph, { params }),

  rebuildKnowledgeGraph: (documentId: string | number) =>
    routeRequest<Record<string, unknown>>(apiRoutes.knowledge.rebuildKnowledgeGraph, { pathParams: { documentId } }),

  generateWorkOrderSummary: (data: SmartWorkOrderRequest) =>
    request<WorkOrderSummary>(() => mockApi.generateWorkOrderSummary(data), () => http.post('/work-orders/summary', data)),

  submitSmartWorkOrder: (data: WorkOrderSummary) =>
    request<WorkOrderDetail>(() => mockApi.submitSmartWorkOrder(data), () => http.post('/work-orders/smart-submit', data)),

  generateWorkOrderAdoptDraft: (id: string, data: { content: string; sources?: unknown[]; conversationId?: string }) =>
    request<WorkOrderAdoptDraftResponse>(() => Promise.reject(new Error('mock unavailable')), () => http.post(`/work-orders/${encodeURIComponent(id)}/ai-adopt`, data)),

  multimodalSearch: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.multimodalSearch(data), () => http.post('/search/multimodal', data)),

  recognizeImage: (data: FormData | Record<string, unknown>) =>
    routeRequest(apiRoutes.ai.recognizeImage, { data }),

  createAttachmentRecord: (data: Record<string, unknown>) =>
    routeRequest(apiRoutes.attachments.createAttachmentRecord, { data }),

  getAttachmentDetail: (id: string) =>
    request(() => mockApi.getAttachmentDetail(id), () => http.get(`/attachments/${encodeURIComponent(id)}`)),

  uploadAttachment: (data: FormData | Record<string, unknown>) =>
    routeRequest(apiRoutes.attachments.uploadAttachment, { data }),

  deleteAttachment: (id: string) =>
    request(() => mockApi.deleteAttachment(id), () => http.delete(`/attachments/${encodeURIComponent(id)}`)),

  getAdminLogs: (params?: Record<string, unknown>) =>
    request(() => mockApi.getAdminLogs(params), () => http.get('/admin/logs', { params })),

  listAdminLogs: (params?: Record<string, unknown>) =>
    request(() => mockApi.getAdminLogs(params), () => http.get('/admin/logs', { params })),

  createAdminLog: (data: Record<string, unknown>) =>
    routeRequest(apiRoutes.admin.createAdminLog, { data }),

  exportData: (data: Record<string, unknown>) =>
    routeRequest(apiRoutes.admin.exportData, { data }),

  listAnnouncements: (params?: Record<string, unknown>) =>
    routeRequest<AnnouncementRow[]>(apiRoutes.admin.getAnnouncements, { params }),

  createAnnouncement: (data: Record<string, unknown>) =>
    routeRequest<AnnouncementRow>(apiRoutes.admin.createAnnouncement, { data }),

  updateAnnouncement: (id: string | number, data: Record<string, unknown>) =>
    routeRequest<AnnouncementRow>(apiRoutes.admin.updateAnnouncement, { pathParams: { id }, data }),

  publishAnnouncement: (id: string | number) =>
    routeRequest<AnnouncementRow>(apiRoutes.admin.publishAnnouncement, { pathParams: { id } }),

  withdrawAnnouncement: (id: string | number) =>
    routeRequest<AnnouncementRow>(apiRoutes.admin.withdrawAnnouncement, { pathParams: { id } }),

  deleteAnnouncement: (id: string | number) =>
    routeRequest<void>(apiRoutes.admin.deleteAnnouncement, { pathParams: { id } }),

  getSystemSettings: () =>
    routeRequest<Record<string, unknown>>(apiRoutes.admin.getSystemSettings),

  updateSystemSettings: (data: Record<string, unknown>) =>
    routeRequest<Record<string, unknown>>(apiRoutes.admin.updateSystemSettings, { data }),

  getNotifications: (params?: Record<string, unknown>) =>
    routeRequest<NotificationRow[]>(apiRoutes.notifications.getNotifications, { params }),

  listNotifications: (params?: Record<string, unknown>) =>
    routeRequest<NotificationRow[]>(apiRoutes.notifications.getNotifications, { params }),

  markNotificationRead: (id: string) =>
    routeRequest<NotificationRow>(apiRoutes.notifications.markNotificationRead, { pathParams: { id } }),

  getCurrentProfile: () =>
    routeRequest<CurrentUserProfile>(apiRoutes.account.getCurrentProfile),

  updateCurrentProfile: (data: Record<string, unknown>) =>
    routeRequest<CurrentUserProfile>(apiRoutes.account.updateCurrentProfile, { data }),

  getCurrentAvatar: () =>
    request<Blob>(() => Promise.reject(new Error('模拟模式不提供头像文件')), () => http.get('/users/me/avatar', { responseType: 'blob' })),

  uploadCurrentAvatar: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return routeRequest<CurrentUserProfile>(apiRoutes.account.uploadCurrentAvatar, { data: form })
  },

  getNotificationPreferences: () =>
    routeRequest<UserNotificationPreferences>(apiRoutes.account.getNotificationPreferences),

  updateNotificationPreferences: (data: Record<string, unknown>) =>
    routeRequest<UserNotificationPreferences>(apiRoutes.account.updateNotificationPreferences, { data }),

  changeCurrentPassword: (data: Record<string, unknown>) =>
    routeRequest<void>(apiRoutes.account.changePassword, { data }),

  createAgentRun: (data: Record<string, unknown>) =>
    routeRequest(apiRoutes.agent.createAgentRun, { data }),

  streamAgentRun: (data: Record<string, unknown>, callbacks?: AgentStreamCallbacks) =>
    streamAgentRequest(apiRoutes.agent.streamAgentRun.path, { data, callbacks }),

  startAgentRun: (data: Record<string, unknown>, callbacks?: AgentStreamCallbacks) =>
    streamAgentRequest(apiRoutes.agent.streamAgentRun.path, { data, callbacks }),

  getAgentRun: (runId: string) =>
    routeRequest(apiRoutes.agent.getAgentRun, { pathParams: { runId } }),

  cancelAgentRun: (runId: string) =>
    routeRequest(apiRoutes.agent.cancelAgentRun, { pathParams: { runId } }),

  listActiveAgentRuns: (workOrderId: string) =>
    routeRequest(apiRoutes.agent.listActiveAgentRuns, { params: { workOrderId } }),

  streamAgentRunById: (runId: string, callbacks?: AgentStreamCallbacks) =>
    streamAgentRequest(fillPath(apiRoutes.agent.streamAgentRunById.path, { runId }), { method: 'GET', callbacks }),

  listPendingConfirmations: (runId?: string) =>
    routeRequest(apiRoutes.agent.listPendingConfirmations, { params: runId ? { runId } : undefined }),

  confirmTool: (confirmationId: string) =>
    routeRequest(apiRoutes.agent.confirmTool, { pathParams: { confirmationId } }),

  rejectTool: (confirmationId: string, reason?: string) =>
    routeRequest(apiRoutes.agent.rejectTool, { pathParams: { confirmationId }, data: { reason } })
}
