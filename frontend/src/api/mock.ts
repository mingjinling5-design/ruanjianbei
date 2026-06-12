import { deviceRows, experienceRows, knowledgeRows, repairSteps, userRows, workOrderRows } from '@/mock/data'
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

const MOCK_DELAY = 220
const mockWorkOrders: WorkOrderDetail[] = workOrderRows.map((item) => ({ ...item }))
const mockKnowledge: KnowledgeRow[] = knowledgeRows.map((item) => ({ ...item }))
const mockExperiences: ExperienceSubmission[] = experienceRows.map((item) => ({ ...item }))

const deviceDetailSeed: Record<string, Partial<DeviceRow>> = {
  'device-001': {
    code: 'EQ-DX-2025-001',
    name: 'DX-2025 电机控制柜',
    area: '动力车间 / 3 号线',
    status: '运行中',
    dept: '设备管理部',
    manufacturer: '东辰自动化',
    serialNo: 'SN-DX2025-0618',
    location: '动力车间 A 区 3 号线',
    owner: '张工程师',
    installDate: '2024-08-12',
    lastRepair: '2026-05-16',
    nextMaintenance: '2026-06-18',
    updatedAt: '2026-06-09 14:30:00',
    health: 82,
    risk: '中',
    description: '关键产线控制柜，近期出现过 E03 温升告警，需重点关注散热风扇和温度传感器。',
    maintenancePlan: '每 30 天清洁滤网并复核风扇轴承，每季度校验温度传感器。',
    documents: ['DX-2025 维护手册.pdf', 'E03 告警处理经验.md'],
    lifecycle: [
      { time: '2024-08-12', title: '安装投运', desc: '完成接线、调试和初始参数归档。' },
      { time: '2026-05-16', title: '检修记录', desc: '处理 E03 温升告警，检查散热风扇与滤网。' },
      { time: '2026-06-18', title: '计划保养', desc: '执行滤网清洁、风扇轴承润滑和传感器复核。' }
    ]
  },
  'device-002': {
    code: 'EQ-GX-420-014',
    name: 'GX-420 高压泵站',
    area: '动力站 / 北区',
    status: '检修中',
    dept: '动力保障班',
    manufacturer: '恒压装备',
    serialNo: 'SN-GX420-0521',
    location: '动力站北区 B2',
    owner: '王工程师',
    installDate: '2023-11-02',
    lastRepair: '2026-05-15',
    nextMaintenance: '2026-06-12',
    updatedAt: '2026-06-09 14:30:00',
    health: 68,
    risk: '高',
    description: '泵体底部曾出现油迹和压力波动，当前处于复测确认阶段。',
    maintenancePlan: '每 15 天复核密封件、接头扭矩和压力曲线。',
    documents: ['GX-420 密封件更换 SOP.docx', '压力复测记录.csv'],
    lifecycle: [
      { time: '2023-11-02', title: '安装投运', desc: '完成泵站安装和压力标定。' },
      { time: '2026-05-15', title: '更换密封圈', desc: '处理底部渗漏并完成压力复测。' },
      { time: '2026-06-12', title: '计划复检', desc: '复核密封件状态和压力波动。' }
    ]
  },
  'device-003': {
    code: 'EQ-LS-800-006',
    name: 'LS-800 传感器模块',
    area: '仓储区 / 冷链',
    status: '运行中',
    dept: '仓储运维组',
    manufacturer: '灵敏仪控',
    serialNo: 'SN-LS800-0217',
    location: '冷链仓储区 C1',
    owner: '陈工程师',
    installDate: '2025-02-17',
    lastRepair: '2026-05-13',
    nextMaintenance: '2026-07-01',
    updatedAt: '2026-06-09 14:30:00',
    health: 91,
    risk: '低',
    description: '冷链读数采集模块，完成重新标定后运行稳定。',
    maintenancePlan: '每 60 天校验读数偏差并检查防潮封装。',
    documents: ['LS-800 标定记录.pdf'],
    lifecycle: [
      { time: '2025-02-17', title: '安装投运', desc: '完成采集模块安装和基准标定。' },
      { time: '2026-05-13', title: '重新标定', desc: '处理读数偏移，补充防潮封装。' },
      { time: '2026-07-01', title: '计划点检', desc: '复核读数偏差和环境湿度。' }
    ]
  }
}

function enrichDevice(row: DeviceRow): DeviceRow {
  return {
    ...row,
    ...(deviceDetailSeed[row.id] || {}),
    name: deviceDetailSeed[row.id]?.name || row.name || row.model,
    code: deviceDetailSeed[row.id]?.code || row.code || row.id,
    status: deviceDetailSeed[row.id]?.status || row.status || '运行中'
  }
}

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
      userId: Date.now(),
      username: data.realName || data.username || data.phone || '普通用户',
      roles: ['USER'],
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

  listMyWorkOrders(params?: Record<string, unknown>) {
    return this.getWorkOrders(params)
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
      reply: `先停机断电并确认无法误启动，再处理 ${data.message || '该故障'}。\n\n1. 复核报警码、温度和运行状态。\n2. 检查散热风扇、滤网和风道是否积尘或堵塞。\n3. 检查轴承温升、润滑状态和异响位置。\n4. 处理异常后低负载试运行，复测温度和报警状态。\n\n工单记录：报警码、温度值、清理内容、旧件状态和复测结果。`,
      references: [
        { title: 'DX-2025 控制柜维护手册', content: '第 4.2 节要求先停机断电，再检查散热风扇、滤网和温度传感器。', pageNo: 12 },
        { title: 'E03 报警处理经验汇总', content: '同类报警常见原因包括滤网堵塞、风扇积尘和温度传感器漂移。' }
      ],
      judgement: '疑似散热异常叠加轴承润滑不足。',
      possibleCauses: ['散热风扇积尘', '滤网堵塞', '轴承润滑不足', '温度传感器漂移'],
      riskLevel: '高',
      checkItems: ['停机断电', '故障码复核', '散热部件检查', '试运行归档'],
      nextAction: '生成作业指引并按步骤确认。'
    })
  },

  sendChatMessage(data: { message: string }) {
    return this.chat(data)
  },

  getKnowledgeList(params?: Record<string, unknown>) {
    const keyword = String(params?.keyword || '').trim()
    const rows = keyword ? mockKnowledge.filter((item) => `${item.title}${item.device}${item.type}`.includes(keyword)) : mockKnowledge
    return wait<KnowledgeRow[]>(rows)
  },

  searchKnowledge(data: FormData | Record<string, unknown>) {
    return this.multimodalSearch(data)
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

  submitExperience(data: SubmitExperienceRequest) {
    const row: ExperienceSubmission = {
      id: `exp-${Date.now()}`,
      title: data.title,
      deviceName: data.deviceName,
      faultPhenomenon: data.faultPhenomenon,
      process: data.process,
      summary: data.summary,
      aiOriginal: data.aiOriginal,
      manualCorrection: data.manualCorrection,
      submitter: '当前用户',
      submitTime: new Date().toLocaleString('zh-CN', { hour12: false }),
      status: '待审核'
    }
    mockExperiences.unshift(row)
    return wait<ExperienceSubmission>(row)
  },

  getExperienceSubmissions(params?: Record<string, unknown>) {
    const status = String(params?.status || '全部')
    const keyword = String(params?.keyword || '').trim()
    const rows = mockExperiences.filter((item) => {
      const hitStatus = status === '全部' || item.status === status
      const hitKeyword = !keyword || `${item.title}${item.deviceName}${item.faultPhenomenon}${item.submitter}`.includes(keyword)
      return hitStatus && hitKeyword
    })
    return wait<ExperienceSubmission[]>(rows)
  },

  approveExperience(id: string) {
    const row = mockExperiences.find((item) => item.id === id)
    if (row) {
      row.status = '已通过'
      mockKnowledge.unshift({
        id: `kb-${Date.now()}`,
        title: row.title,
        device: row.deviceName,
        type: '经验案例',
        status: '已入库'
      })
    }
    return wait({ id, status: '已通过' })
  },

  rejectExperience(id: string) {
    const row = mockExperiences.find((item) => item.id === id)
    if (row) row.status = '已驳回'
    return wait({ id, status: '已驳回' })
  },

  getUsers() {
    return wait<UserRow[]>(userRows)
  },

  getDevices() {
    return wait<DeviceRow[]>(deviceRows.map(enrichDevice))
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

  generateGuideFromSearch(data?: Record<string, unknown>) {
    const steps: GuideStep[] = repairSteps.map((step, index) => ({
      id: `guide-${index + 1}`,
      index: index + 1,
      title: step.title,
      risk: step.risk,
      content: data?.basis ? `${step.content}（依据：${String(data.basis).slice(0, 36)}）` : step.content,
      tip: step.tip,
      status: index === 0 ? 'current' : 'locked'
    }))
    return wait<GuideStep[]>(steps)
  },

  generateWorkOrderSummary(data: SmartWorkOrderRequest) {
    const summary: WorkOrderSummary = {
      deviceName: data.deviceName,
      deviceModel: data.deviceModel,
      faultPhenomenon: data.faultPhenomenon,
      aiJudgement: data.aiJudgement,
      knowledgeSources: data.knowledgeSources,
      completedSteps: data.completedSteps,
      finalResult: data.finalResult || '已按标准流程完成排查，等待现场复核确认。',
      riskReminder: data.riskReminder || '高温与带电环境存在风险，必须确认停机断电和挂牌上锁。',
      maintenanceAdvice: data.maintenanceAdvice || '建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。',
      handler: data.handler,
      contactPhone: data.contactPhone,
      submitTime: new Date().toLocaleString('zh-CN', { hour12: false }),
      status: '待确认'
    }
    return wait<WorkOrderSummary>(summary)
  },

  submitSmartWorkOrder(data: WorkOrderSummary) {
    const created: WorkOrderDetail = {
      id: `wo-${Date.now()}`,
      code: `WO-${new Date().toISOString().slice(0, 10).replace(/-/g, '')}-${String(mockWorkOrders.length + 1).padStart(3, '0')}`,
      title: `${data.deviceModel || data.deviceName} 智能处理工单`,
      deviceName: data.deviceName,
      problemDesc: data.faultPhenomenon,
      submitTime: data.submitTime,
      status: data.status,
      priority: data.riskReminder.includes('高') ? '高' : '中',
      source: 'AI 生成',
      contact: data.handler,
      contactPhone: data.contactPhone,
      contactEmail: '',
      record: data.finalResult,
      finishTime: '',
      faultPath: data.deviceModel,
      faultPhenomenon: data.faultPhenomenon,
      aiFaultCause: data.aiJudgement,
      manualFaultCause: data.finalResult,
      diagnosisSource: '大模型知识库查询',
      replaceMaterials: data.maintenanceAdvice,
      resultImages: data.knowledgeSources,
      timeline: data.completedSteps.map((step) => ({
        time: '已完成',
        title: `步骤 ${step.index} ${step.title}`,
        desc: step.content
      }))
    }
    mockWorkOrders.unshift(created)
    return wait<WorkOrderDetail>(created)
  },

  multimodalSearch(data: FormData | Record<string, unknown>) {
    const text = data instanceof FormData ? String(data.get('text') || '') : String(data.text || '')
    const model = data instanceof FormData ? String(data.get('model') || '') : String(data.model || '')
    const hasImage = data instanceof FormData ? Boolean(data.get('image')) : Boolean(data.imageName)
    return wait<SearchResultItem[]>([
      { title: '精准语义匹配', desc: `已结合${model || '设备型号'}、${text || '故障描述'}${hasImage ? '和故障图片' : ''}匹配检修资料。`, tags: ['文本语义', '设备型号', hasImage ? '图片特征' : '无图片'], source: '检修手册', score: 0.93, category: '精准语义匹配' },
      { title: '跨模态相似案例', desc: '历史案例显示，温升异常常与散热通道堵塞、风扇老化或轴承润滑不足相关。', tags: ['历史工单', '经验案例'], source: '知识图谱', score: 0.89, category: '跨模态相似案例' },
      { title: '推荐作业流程', desc: '建议推送二级检修流程：停机断电、故障码复核、部件检查、试运行归档。', tags: ['SOP', '合规提醒'], source: '标准作业库', score: 0.86, category: '推荐作业流程' }
    ])
  }
}
