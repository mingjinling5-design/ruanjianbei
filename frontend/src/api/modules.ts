import http from './http'
import { mockApi } from './mock'
import type {
  AuditRow,
  ChatResult,
  CreateWorkOrderRequest,
  DashboardData,
  DeviceRow,
  EquipmentModel,
  FeedbackRow,
  KnowledgeRow,
  LoginResult,
  RepairStep,
  SearchResultItem,
  UploadResult,
  UserRow,
  WorkOrderDetail,
  WorkOrderRow
} from '@/types'

const useMock = import.meta.env.VITE_USE_MOCK !== 'false'

function request<T>(mockRequest: () => Promise<T>, realRequest: () => Promise<T>) {
  return useMock ? mockRequest() : realRequest()
}

export const api = {
  login: (data: { username: string; password: string }) =>
    request<LoginResult>(() => mockApi.login(data), () => http.post('/auth/login', data)),

  getDashboard: () =>
    request<DashboardData>(() => mockApi.getDashboard(), () => http.get('/dashboard')),

  getEquipmentModels: () =>
    request<EquipmentModel[]>(() => mockApi.getEquipmentModels(), () => http.get('/equipment/models')),

  multimodalSearch: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.multimodalSearch(data), () => http.post('/search/multimodal', data)),

  chat: (data: { message: string }) =>
    request<ChatResult>(
      () => mockApi.chat(data),
      () =>
        http.post('/chat', { question: data.message }).then((reply) => ({
          reply: String(reply),
          references: []
        }))
    ),

  getWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.getWorkOrders(params), () => http.get('/work-orders', { params })),

  getWorkOrderDetail: (id: string) =>
    request<WorkOrderDetail>(() => mockApi.getWorkOrderDetail(id), () => http.get(`/work-orders/${id}`)),

  createWorkOrder: (data: CreateWorkOrderRequest) =>
    request<WorkOrderDetail>(() => mockApi.createWorkOrder(data), () => http.post('/work-orders', data)),

  getRepairSteps: () =>
    request<RepairStep[]>(() => mockApi.getRepairSteps(), () => http.get('/workflow/repair-steps')),

  getKnowledgeList: (params?: Record<string, unknown>) =>
    request<KnowledgeRow[]>(() => mockApi.getKnowledgeList(params), () => http.get('/knowledge', { params })),

  uploadKnowledge: (data: FormData | Record<string, unknown>) =>
    request<KnowledgeRow>(() => mockApi.uploadKnowledge(data), () => http.post('/knowledge', data)),

  uploadDocument: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return request<UploadResult>(
      () => mockApi.uploadDocument(file),
      () =>
        http.post('/upload', formData).then((message) => ({
          message: String(message)
        }))
    )
  },

  uploadCase: (data: FormData | Record<string, unknown>) =>
    request<AuditRow>(() => mockApi.uploadCase(data), () => http.post('/cases', data)),

  getAuditList: (params?: Record<string, unknown>) =>
    request<AuditRow[]>(() => mockApi.getAuditList(params), () => http.get('/audit/list', { params })),

  approveAudit: (id: string) =>
    request(() => mockApi.approveAudit(id), () => http.post(`/audit/${id}/approve`)),

  rejectAudit: (id: string, reason: string) =>
    request(() => mockApi.rejectAudit(id, reason), () => http.post(`/audit/${id}/reject`, { reason })),

  getFeedbackList: () =>
    request<FeedbackRow[]>(() => mockApi.getFeedbackList(), () => http.get('/feedback')),

  submitFeedback: (id: string, fixed: string) =>
    request(() => mockApi.submitFeedback(id, fixed), () => http.post(`/feedback/${id}`, { fixed })),

  getUsers: () =>
    request<UserRow[]>(() => mockApi.getUsers(), () => http.get('/users')),

  getDevices: () =>
    request<DeviceRow[]>(() => mockApi.getDevices(), () => http.get('/devices'))
}
