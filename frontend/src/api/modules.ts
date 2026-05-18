import http from './http'
import { mockApi } from './mock'
import type {
  ChatResult,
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

  chat: (data: { message: string }) =>
    request<ChatResult>(
      () => mockApi.chat(data),
      async () => {
        const reply = await http.post('/chat', { question: data.message })
        return {
          reply: typeof reply === 'string' ? reply : String(reply ?? ''),
          references: []
        }
      }
    ),

  sendChatMessage: (data: { message: string }) =>
    request<ChatResult>(
      () => mockApi.sendChatMessage(data),
      async () => {
        const reply = await http.post('/chat', { question: data.message })
        return {
          reply: typeof reply === 'string' ? reply : String(reply ?? ''),
          references: []
        }
      }
    ),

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
