import { deviceRows, knowledgeRows, repairSteps, userRows, workOrderRows } from '@/mock/data'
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

const MOCK_DELAY = 220
const mockWorkOrders: WorkOrderDetail[] = workOrderRows.map((item) => ({ ...item }))
const mockKnowledge: KnowledgeRow[] = knowledgeRows.map((item) => ({ ...item }))

function clone<T>(data: T): T {
  return JSON.parse(JSON.stringify(data)) as T
}

function wait<T>(data: T, delay = MOCK_DELAY): Promise<T> {
  return new Promise((resolve) => {
    window.setTimeout(() => resolve(clone(data)), delay)
  })
}

export const mockApi = {
  login(data: { username: string; password: string; portal?: 'user' | 'admin' }) {
    const isAdmin = data.portal === 'admin' || data.username === 'admin'
    return wait<LoginResult>({
      token: `mock-token-${Date.now()}`,
      username: isAdmin ? '管理员' : data.username || '普通用户',
      role: isAdmin ? 'admin' : 'user'
    })
  },

  register(data: RegisterRequest) {
    return wait<LoginResult>({
      token: `mock-token-${Date.now()}`,
      username: data.username || data.phone,
      role: 'user'
    })
  },

  resetPassword(data: { phone: string }) {
    return wait({ phone: data.phone, message: '重置链接已发送' })
  },

  getDashboard() {
    return wait<DashboardData>({
      stats: [
        { label: '处理中工单', value: String(mockWorkOrders.filter((item) => item.status === '处理中').length), trend: '今日新增 2' },
        { label: '待确认工单', value: String(mockWorkOrders.filter((item) => item.status === '待确认').length), trend: '等待用户确认' },
        { label: '已关闭工单', value: String(mockWorkOrders.filter((item) => item.status === '已关闭').length), trend: '闭环率 92%' },
        { label: '知识条目', value: String(mockKnowledge.length), trend: '可用于 AI 查询' }
      ],
      orders: mockWorkOrders,
      knowledge: mockKnowledge
    })
  },

  getWorkOrders(params?: Record<string, unknown>) {
    const status = String(params?.status || '全部')
    const keyword = String(params?.keyword || '').trim()
    const rows = mockWorkOrders.filter((item) => {
      const hitStatus = status === '全部' || item.status === status
      const hitKeyword = !keyword || `${item.code}${item.title}${item.deviceName}${item.problemDesc}${item.submitTime}`.includes(keyword)
      return hitStatus && hitKeyword
    })
    return wait<WorkOrderRow[]>(rows)
  },

  getWorkOrderDetail(id: string) {
    return wait<WorkOrderDetail>(mockWorkOrders.find((item) => item.id === id) || mockWorkOrders[0])
  },

  createWorkOrder(data: CreateWorkOrderRequest) {
    const created: WorkOrderDetail = {
      id: `wo-${Date.now()}`,
      code: `WO-${new Date().toISOString().slice(0, 10).replace(/-/g, '')}-${String(mockWorkOrders.length + 1).padStart(3, '0')}`,
      title: `${data.deviceName || '未知设备'} 故障工单`,
      deviceName: data.deviceName || '未知设备',
      problemDesc: data.problemDesc || '待补充问题描述',
      submitTime: new Date().toLocaleString('zh-CN', { hour12: false }),
      status: '处理中',
      priority: data.priority || '中',
      source: data.source || '人工创建',
      contact: data.contact || '当前用户',
      contactPhone: data.contactPhone || '',
      contactEmail: data.contactEmail || '',
      record: '新建工单，等待处理。',
      finishTime: '',
      faultPath: '待补充故障路径',
      faultPhenomenon: data.problemDesc || '待补充故障现象',
      aiFaultCause: 'AI 初步判断需结合设备手册、历史工单和现场照片继续分析。',
      manualFaultCause: '待人工填写。',
      diagnosisSource: data.source === 'AI 生成' ? '大模型知识库查询' : '人工诊断',
      replaceMaterials: '待确认更换零件或耗材。',
      resultImages: [],
      timeline: [{ time: '刚刚', title: '创建工单', desc: `${data.source || '人工创建'}，等待维修处理。` }]
    }
    mockWorkOrders.unshift(created)
    return wait<WorkOrderDetail>(created)
  },

  chat(data: { message: string }) {
    return wait<ChatResult>({
      reply: `根据你描述的“${data.message || '设备故障'}”，建议先确认设备名称、报警码、故障路径和现场照片。系统可直接生成工单，并把 AI 判断、知识库来源和后续人工修正写入详情。`,
      references: ['DX-2025 控制柜维护手册', 'E03 报警处理经验汇总', '同类历史工单']
    })
  },

  getKnowledgeList(params?: Record<string, unknown>) {
    const keyword = String(params?.keyword || '').trim()
    const rows = keyword ? mockKnowledge.filter((item) => `${item.title}${item.device}${item.type}`.includes(keyword)) : mockKnowledge
    return wait<KnowledgeRow[]>(rows)
  },

  uploadDocument(file: File) {
    mockKnowledge.unshift({
      id: `kb-${Date.now()}`,
      title: file.name || '新维修资料.pdf',
      device: '待识别',
      type: 'PDF',
      status: '解析中'
    })
    return wait<UploadResult>({ message: '文件已上传，正在解析并写入知识库。' })
  },

  getUsers() {
    return wait<UserRow[]>(userRows)
  },

  getDevices() {
    return wait<DeviceRow[]>(deviceRows)
  },

  getEquipmentModels() {
    return wait<EquipmentModel[]>(deviceRows.map((item) => ({
      label: `${item.model} ${item.type}`,
      value: item.model,
      type: item.type,
      level: item.level
    })))
  },

  getRepairSteps() {
    return wait<RepairStep[]>(repairSteps)
  },

  multimodalSearch(data: FormData | Record<string, unknown>) {
    const text = data instanceof FormData ? String(data.get('text') || '') : String(data.text || '')
    return wait<SearchResultItem[]>([
      { title: 'AI 初步判断', desc: `已结合故障描述“${text || '设备异常'}”匹配同类工单。`, tags: ['大模型知识库查询', '相似度 0.91'] },
      { title: '推荐处理', desc: '建议先完成安全隔离，再检查报警码、散热、轴承和传感器读数。', tags: ['SOP', '二级检修'] }
    ])
  }
}
