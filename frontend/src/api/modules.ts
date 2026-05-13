import http from './http'

export const api = {
  login: (data: { username: string; password: string }) => http.post('/auth/login', data),
  getEquipmentModels: () => http.get('/equipment/models'),
  multimodalSearch: (data: FormData) => http.post('/search/multimodal', data),
  chat: (data: { message: string }) => http.post('/chat', data),
  getKnowledgeList: (params?: Record<string, unknown>) => http.get('/knowledge', { params }),
  uploadCase: (data: FormData) => http.post('/cases', data),
  getAuditList: () => http.get('/audit/list'),
  approveAudit: (id: string) => http.post(`/audit/${id}/approve`),
  rejectAudit: (id: string, reason: string) => http.post(`/audit/${id}/reject`, { reason })
}
