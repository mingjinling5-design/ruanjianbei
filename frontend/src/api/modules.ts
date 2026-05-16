import http from './http'
import { mockApi } from './mock'
import type {
  ChatResult,
  CreateWorkOrderRequest,
  DashboardData,
  DeviceRow,
  EquipmentModel,
  KnowledgeRow,
  LoginResult,
  RegisterRequest,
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
  login: (data: { username: string; password: string; portal?: 'user' | 'admin' }) =>
    request<LoginResult>(() => mockApi.login(data), () => http.post('/auth/login', data)),

  register: (data: RegisterRequest) =>
    request<LoginResult>(() => mockApi.register(data), () => http.post('/auth/register', data)),

  resetPassword: (data: { phone: string }) =>
    request(() => mockApi.resetPassword(data), () => http.post('/auth/reset-password', data)),

  getDashboard: () =>
    request<DashboardData>(() => mockApi.getDashboard(), () => http.get('/dashboard')),

  getWorkOrders: (params?: Record<string, unknown>) =>
    request<WorkOrderRow[]>(() => mockApi.getWorkOrders(params), () => http.get('/work-orders', { params })),

  getWorkOrderDetail: (id: string) =>
    request<WorkOrderDetail>(() => mockApi.getWorkOrderDetail(id), () => http.get(`/work-orders/${id}`)),

  createWorkOrder: (data: CreateWorkOrderRequest) =>
    request<WorkOrderDetail>(() => mockApi.createWorkOrder(data), () => http.post('/work-orders', data)),

  chat: (data: { message: string }) =>
    request<ChatResult>(() => mockApi.chat(data), () => http.post('/chat', { question: data.message })),

  getKnowledgeList: (params?: Record<string, unknown>) =>
    request<KnowledgeRow[]>(() => mockApi.getKnowledgeList(params), () => http.get('/knowledge', { params })),

  uploadDocument: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return request<UploadResult>(() => mockApi.uploadDocument(file), () => http.post('/upload', formData))
  },

  getUsers: () =>
    request<UserRow[]>(() => mockApi.getUsers(), () => http.get('/users')),

  getDevices: () =>
    request<DeviceRow[]>(() => mockApi.getDevices(), () => http.get('/devices')),

  getEquipmentModels: () =>
    request<EquipmentModel[]>(() => mockApi.getEquipmentModels(), () => http.get('/equipment/models')),

  getRepairSteps: () =>
    request<RepairStep[]>(() => mockApi.getRepairSteps(), () => http.get('/workflow/repair-steps')),

  multimodalSearch: (data: FormData | Record<string, unknown>) =>
    request<SearchResultItem[]>(() => mockApi.multimodalSearch(data), () => http.post('/search/multimodal', data))
}
