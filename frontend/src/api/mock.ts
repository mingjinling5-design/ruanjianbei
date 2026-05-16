import {
  auditRows,
  dashboardStats,
  deviceRows,
  feedbackRows,
  knowledgeRows,
  repairSteps,
  searchResults,
  todos,
  userRows,
  workOrderRows
} from '@/mock/data'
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
  TodoItem,
  UploadResult,
  UserRow,
  WorkOrderDetail,
  WorkOrderRow
} from '@/types'

const MOCK_DELAY = 360

const mockKnowledgeRows: KnowledgeRow[] = knowledgeRows.map((item, index) => ({
  id: `kb-${index + 1}`,
  ...item
}))

const mockAuditRows: AuditRow[] = auditRows.map((item, index) => ({
  id: `audit-${index + 1}`,
  status: '待审核',
  ...item
}))

const mockFeedbackRows: FeedbackRow[] = feedbackRows.map((item, index) => ({
  id: `feedback-${index + 1}`,
  ...item
}))

const mockUserRows: UserRow[] = userRows.map((item, index) => ({
  id: `user-${index + 1}`,
  ...item
}))

const mockDeviceRows: DeviceRow[] = deviceRows.map((item, index) => ({
  id: `device-${index + 1}`,
  ...item
}))

const mockWorkOrderRows: WorkOrderDetail[] = workOrderRows.map((item) => ({ ...item }))

function clone<T>(data: T): T {
  return JSON.parse(JSON.stringify(data)) as T
}

function wait<T>(data: T, delay = MOCK_DELAY): Promise<T> {
  return new Promise((resolve) => {
    window.setTimeout(() => resolve(clone(data)), delay)
  })
}

function getFormValue(data: FormData | Record<string, unknown>, key: string) {
  if (data instanceof FormData) {
    return data.get(key)?.toString() || ''
  }
  return String(data[key] || '')
}

export const mockApi = {
  login(data: { username: string; password: string }) {
    return wait<LoginResult>({
      token: `mock-token-${Date.now()}`,
      username: data.username || '管理员',
      role: data.username === 'worker' ? 'worker' : data.username === 'auditor' ? 'auditor' : 'admin'
    })
  },

  getDashboard() {
    return wait<DashboardData>({
      stats: dashboardStats,
      todos: todos as TodoItem[],
      days: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'],
      bars: [42, 58, 36, 72, 66, 84, 61],
      assets: [
        { name: 'DX-2025 控制柜', site: '一车间 / 3 号线', health: 86 },
        { name: 'GX-420 高压泵站', site: '动力站 / 北区', health: 73 },
        { name: 'LS-800 传感模块', site: '仓储区 / 冷链', health: 92 }
      ],
      risks: [
        { level: 'high', levelText: '高', title: '温升异常连续出现', desc: 'DX-2025 近 24 小时出现 3 次 E03 报警。' },
        { level: 'mid', levelText: '中', title: '手册版本待确认', desc: '2 份维护手册需审核后才能进入知识库。' }
      ]
    })
  },

  getEquipmentModels() {
    return wait<EquipmentModel[]>(
      mockDeviceRows.map((item) => ({
        label: `${item.model} ${item.type}`,
        value: item.model,
        type: item.type,
        level: item.level
      }))
    )
  },

  multimodalSearch(data: FormData | Record<string, unknown>) {
    const model = getFormValue(data, 'model') || 'DX-2025'
    const text = getFormValue(data, 'text') || '设备异常'
    const result = searchResults.map((item, index) => ({
      ...item,
      desc: index === 0 ? `已结合 ${model} 与“${text.slice(0, 24)}”完成识别。${item.desc}` : item.desc
    }))
    return wait<SearchResultItem[]>(result)
  },

  chat(data: { message: string }) {
    const message = data.message || ''
    return wait<ChatResult>({
      reply: `已收到：${message || '设备故障描述'}。建议先核对设备型号、报警码与最近一次检修记录，再执行停机断电、故障码复核、散热通道检查、轴承状态检查和试运行归档。关键结论请提交审核后入库。`,
      references: ['DX-2025 控制柜维护手册 4.2', '电机轴承巡检规范 2.1', 'E03 报警处理经验汇总']
    })
  },

  getWorkOrders(params?: Record<string, unknown>) {
    const status = String(params?.status || '全部')
    const keyword = String(params?.keyword || '').trim()
    const rows = mockWorkOrderRows.filter((item) => {
      const hitStatus = status === '全部' || item.status === status
      const hitKeyword = !keyword || `${item.code}${item.title}${item.device}${item.requester}${item.assignee}`.includes(keyword)
      return hitStatus && hitKeyword
    })
    return wait<WorkOrderRow[]>(rows)
  },

  getWorkOrderDetail(id: string) {
    const row = mockWorkOrderRows.find((item) => item.id === id) || mockWorkOrderRows[0]
    return wait<WorkOrderDetail>(row)
  },

  createWorkOrder(data: CreateWorkOrderRequest) {
    const created: WorkOrderDetail = {
      id: `wo-${Date.now()}`,
      code: `WO-${new Date().toISOString().slice(0, 10).replace(/-/g, '')}-${String(mockWorkOrderRows.length + 1).padStart(3, '0')}`,
      title: `${data.device || '未知设备'} 故障处理`,
      device: data.device || '未知设备',
      faultDesc: data.faultDesc || '待补充故障描述',
      requester: data.contact || '当前用户',
      assignee: '待派工',
      submitTime: new Date().toLocaleString('zh-CN', { hour12: false }),
      status: '处理中',
      priority: data.priority || '中',
      source: data.source || '人工创建',
      contact: data.contact || '当前用户',
      phone: data.phone || '',
      diagnosisSource: ['基于 AI 大模型查询到的同类工单', '设备维护手册索引'],
      faultCause: '待现场复核后确认。',
      faultPhenomenon: data.faultDesc || '待补充故障现象。',
      aiConclusion: '建议先完成安全隔离、故障码复核和关键部件检查，再提交处理记录。',
      attachments: [],
      timeline: [
        { time: '刚刚', title: '工单创建', desc: `${data.source || '人工创建'}，等待派工。` }
      ]
    }
    mockWorkOrderRows.unshift(created)
    return wait<WorkOrderDetail>(created)
  },

  getRepairSteps() {
    return wait<RepairStep[]>(repairSteps)
  },

  getKnowledgeList(params?: Record<string, unknown>) {
    const keyword = String(params?.keyword || '').trim()
    const rows = keyword
      ? mockKnowledgeRows.filter((item) => `${item.title}${item.device}${item.type}${item.status}`.includes(keyword))
      : mockKnowledgeRows
    return wait<KnowledgeRow[]>(rows)
  },

  uploadKnowledge(data: FormData | Record<string, unknown>) {
    const title = getFormValue(data, 'title') || '新上传维护手册'
    const device = getFormValue(data, 'device') || '通用设备'
    const row: KnowledgeRow = {
      id: `kb-${Date.now()}`,
      title,
      device,
      type: 'PDF',
      status: '待审核'
    }
    mockKnowledgeRows.unshift(row)
    mockAuditRows.unshift({
      id: `audit-${Date.now()}`,
      title,
      type: '文档',
      submitter: '管理员',
      time: new Date().toISOString().slice(0, 10),
      status: '待审核'
    })
    return wait(row)
  },

  uploadDocument(file: File) {
    const row: KnowledgeRow = {
      id: `kb-${Date.now()}`,
      title: file.name || '维修手册.pdf',
      device: '待识别',
      type: 'PDF',
      status: '解析中'
    }
    mockKnowledgeRows.unshift(row)
    return wait<UploadResult>({
      message: '文件上传成功！正在后台解析并写入向量数据库...'
    })
  },

  uploadCase(data: FormData | Record<string, unknown>) {
    const device = getFormValue(data, 'device') || getFormValue(data, 'model') || '未知设备'
    const faultType = getFormValue(data, 'faultType') || '检修案例'
    const row: AuditRow = {
      id: `audit-${Date.now()}`,
      title: `${device} ${faultType}案例`,
      type: '案例',
      submitter: '当前用户',
      time: new Date().toISOString().slice(0, 10),
      status: '待审核'
    }
    mockAuditRows.unshift(row)
    return wait(row)
  },

  getAuditList(params?: Record<string, unknown>) {
    const type = String(params?.type || '全部')
    const rows = type === '全部' ? mockAuditRows : mockAuditRows.filter((item) => item.type === type)
    return wait<AuditRow[]>(rows)
  },

  approveAudit(id: string) {
    const row = mockAuditRows.find((item) => item.id === id)
    if (row) row.status = '已通过'
    return wait({ id, status: '已通过' })
  },

  rejectAudit(id: string, reason: string) {
    const row = mockAuditRows.find((item) => item.id === id)
    if (row) row.status = '已驳回'
    return wait({ id, status: '已驳回', reason })
  },

  getFeedbackList() {
    return wait<FeedbackRow[]>(mockFeedbackRows)
  },

  submitFeedback(id: string, fixed: string) {
    const row = mockFeedbackRows.find((item) => item.id === id)
    if (row) row.fixed = fixed
    mockAuditRows.unshift({
      id: `audit-${Date.now()}`,
      title: '模型回答修正',
      type: '修正',
      submitter: '当前用户',
      time: new Date().toISOString().slice(0, 10),
      status: '待审核'
    })
    return wait({ id, status: '待审核' })
  },

  getUsers() {
    return wait<UserRow[]>(mockUserRows)
  },

  getDevices() {
    return wait<DeviceRow[]>(mockDeviceRows)
  }
}
