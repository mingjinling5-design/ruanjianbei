import http from './http'
import { mockApi } from './mock'
import type {
  ChatRequest,
  ChatResult,
  ChatStreamCallbacks,
  ChatStreamDone,
  ChatStreamSession,
  CreateWorkOrderRequest,
  DashboardData,
  DeviceRow,
  EquipmentModel,
  ExperienceSubmission,
  GuideStep,
  KnowledgeRow,
  LoginResult,
  RegisterRequest,
  RepairStep,
  SearchResultItem,
  SmartWorkOrderRequest,
  SubmitExperienceRequest,
  UploadResult,
  UserRow,
  WorkOrderSummary,
  WorkOrderDetail,
  WorkOrderRow
} from '@/types'

const useMock = import.meta.env.VITE_USE_MOCK !== 'false'

function request<T>(mockRequest: () => Promise<T>, realRequest: () => Promise<T>) {
  return useMock ? mockRequest() : realRequest()
}

function apiUrl(path: string) {
  const base = String(import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
  const normalizedPath = path.startsWith('/') ? path : `/${path}`
  return `${base}${normalizedPath}`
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
      prompt: data.message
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

  const consume = (block: string) => {
    const parsed = parseSseBlock(block)
    if (!parsed.data) return

    if (parsed.event === 'session') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      const session = normalized.record as unknown as ChatStreamSession
      conversationId = session.conversationId || conversationId
      messageId = session.messageId || messageId
      callbacks.onSession?.(session)
      return
    }

    if (parsed.event === 'done') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      const done = normalized.record as unknown as ChatStreamDone
      conversationId = done.conversationId || conversationId
      messageId = done.messageId || messageId
      if (done.answer) reply = done.answer
      callbacks.onDone?.(done)
      return
    }

    if (parsed.event === 'error') {
      const normalized = normalizeSseEvent(parsed.event, parsed.data)
      const error = new Error(String(normalized.record?.error || normalized.record?.message || 'Chat stream failed'))
      callbacks.onError?.(error)
      throw error
    }

    const delta = resolveDelta(parsed.event, parsed.data)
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

  return { reply, references: [], conversationId, messageId }
}

export const api = {
  login: (data: { username: string; password: string; portal?: 'user' | 'admin' }) =>
    request<LoginResult>(() => mockApi.login(data), () => http.post('/auth/login', { username: data.username, password: data.password })),

  register: (data: RegisterRequest) =>
    request<LoginResult>(() => mockApi.register(data), () => http.post('/auth/register', data)),

  resetPassword: (data: { phone: string }) =>
    request(() => mockApi.resetPassword(data), () => http.post('/auth/reset-password', data)),

  getDashboard: () =>
    request<DashboardData>(() => mockApi.getDashboard(), () => http.get('/dashboard')),

  getWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.getWorkOrders(params), () => http.get('/work-orders', { params })),

  listMyWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.listMyWorkOrders(params), () => http.get('/work-orders/my', { params })),

  getWorkOrderDetail: (id: string) =>
    request<WorkOrderDetail>(() => mockApi.getWorkOrderDetail(id), () => http.get(`/work-orders/${id}`)),

  createWorkOrder: (data: CreateWorkOrderRequest) =>
    request<WorkOrderDetail>(() => mockApi.createWorkOrder(data), () => http.post('/work-orders', data)),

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

  getKnowledgeList: (params?: Record<string, unknown>) =>
    request<KnowledgeRow[]>(() => mockApi.getKnowledgeList(params), () => http.get('/knowledge', { params })),

  searchKnowledge: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.searchKnowledge(data), () => http.post('/knowledge/search', data)),

  uploadDocument: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return request<UploadResult>(() => mockApi.uploadDocument(file), () => http.post('/upload', formData))
  },

  submitExperience: (data: SubmitExperienceRequest) =>
    request<ExperienceSubmission>(() => mockApi.submitExperience(data), () => http.post('/experiences', data)),

  getExperienceSubmissions: (params?: Record<string, unknown>) =>
    request<ExperienceSubmission[]>(() => mockApi.getExperienceSubmissions(params), () => http.get('/experiences', { params })),

  approveExperience: (id: string) =>
    request(() => mockApi.approveExperience(id), () => http.post(`/experiences/${id}/approve`)),

  rejectExperience: (id: string) =>
    request(() => mockApi.rejectExperience(id), () => http.post(`/experiences/${id}/reject`)),

  getUsers: () =>
    request<UserRow[]>(() => mockApi.getUsers(), () => http.get('/users')),

  getDevices: () =>
    request<DeviceRow[]>(() => mockApi.getDevices(), async () => {
      const rows = await http.get('/devices')
      return Array.isArray(rows)
        ? rows.map((item: Record<string, unknown>) => ({
            id: String(item.id ?? ''),
            model: String(item.deviceModel ?? item.model ?? ''),
            type: String(item.deviceType ?? item.type ?? ''),
            level: String(item.riskLevel ?? item.level ?? '')
          }))
        : []
    }),

  getEquipmentModels: () =>
    request<EquipmentModel[]>(() => mockApi.getEquipmentModels(), () => http.get('/equipment/models')),

  getRepairSteps: () =>
    request<RepairStep[]>(() => mockApi.getRepairSteps(), () => http.get('/workflow/repair-steps')),

  generateGuideFromSearch: (data?: Record<string, unknown>) =>
    request<GuideStep[]>(() => mockApi.generateGuideFromSearch(data), () => http.post('/workflow/generate-guide', data)),

  generateWorkOrderSummary: (data: SmartWorkOrderRequest) =>
    request<WorkOrderSummary>(() => mockApi.generateWorkOrderSummary(data), () => http.post('/work-orders/summary', data)),

  submitSmartWorkOrder: (data: WorkOrderSummary) =>
    request<WorkOrderDetail>(() => mockApi.submitSmartWorkOrder(data), () => http.post('/work-orders/smart-submit', data)),

  multimodalSearch: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.multimodalSearch(data), () => http.post('/search/multimodal', data))
}
