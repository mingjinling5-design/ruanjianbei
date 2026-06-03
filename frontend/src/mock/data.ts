import type { DeviceRow, ExperienceSubmission, KnowledgeRow, MenuItem, RepairStep, UserRow, WorkOrderDetail } from '@/types'

export const userMenus: MenuItem[] = [
  { id: 'create', label: '新建工单', icon: 'Plus' },
  { id: 'chat', label: '智能对话', icon: 'ChatDotRound' },
  { id: 'knowledge', label: 'AI 知识库', icon: 'Files' },
  { id: 'orders', label: '我的工单', icon: 'Tickets' },
  { id: 'experience', label: '提交个人经验', icon: 'EditPen' }
]

export const adminMenus: MenuItem[] = [
  { id: 'overview', label: '管理总览', icon: 'DataAnalysis' },
  { id: 'orders', label: '工单监管', icon: 'Tickets' },
  { id: 'experienceAudit', label: '经验审核', icon: 'Stamp' },
  { id: 'users', label: '用户管理', icon: 'User' },
  { id: 'devices', label: '设备管理', icon: 'Cpu' },
  { id: 'knowledge', label: '知识库', icon: 'Files' }
]

export const workOrderRows: WorkOrderDetail[] = [
  {
    id: 'wo-001',
    code: 'WO-20260516-001',
    title: 'DX-2025 控制柜 E03 温升异常',
    deviceName: 'DX-2025 电机控制柜',
    problemDesc: '运行 2 小时后柜内温度升高，面板出现 E03 报警，风扇有明显异响。',
    submitTime: '2026-05-16 09:20',
    status: '处理中',
    priority: '高',
    source: 'AI 生成',
    contact: '张工',
    contactPhone: '13800001111',
    contactEmail: 'zhang@example.com',
    record: '现场已完成停机断电，等待拆检散热风扇与轴承。',
    finishTime: '',
    faultPath: '动力车间 / 3 号线 / 控制柜',
    faultPhenomenon: 'E03 报警、温度 67 摄氏度、风扇异响、柜门有轻微振动。',
    aiFaultCause: 'AI 判断散热风扇积尘、轴承润滑不足或温度传感器漂移均可能触发该故障。',
    manualFaultCause: '待维修人员复核后填写。',
    diagnosisSource: '大模型知识库查询',
    replaceMaterials: '待确认是否更换散热风扇、轴承润滑脂。',
    resultImages: ['现场照片-控制柜.jpg', '报警日志.csv'],
    timeline: [
      { time: '09:20', title: '创建工单', desc: '由智能对话根据故障描述自动生成。' },
      { time: '09:35', title: '补充诊断', desc: '匹配控制柜手册、E03 经验案例与巡检规范。' },
      { time: '10:10', title: '进入处理', desc: '维修人员开始现场复核。' }
    ]
  },
  {
    id: 'wo-002',
    code: 'WO-20260515-014',
    title: 'GX-420 高压泵站底部渗漏',
    deviceName: 'GX-420 高压泵站',
    problemDesc: '泵体底部出现油迹，压力曲线波动，噪声略高。',
    submitTime: '2026-05-15 16:35',
    status: '待确认',
    priority: '中',
    source: '人工创建',
    contact: '王工',
    contactPhone: '13900002222',
    contactEmail: 'wang@example.com',
    record: '已更换密封圈，待班组确认关闭。',
    finishTime: '2026-05-15 18:05',
    faultPath: '动力站 / 北区 / 高压泵站',
    faultPhenomenon: '泵体底部油迹、压力波动、连接处轻微渗漏。',
    aiFaultCause: '疑似密封件老化或接头松动。',
    manualFaultCause: '密封圈老化，接头螺栓扭矩不足。',
    diagnosisSource: '人工诊断',
    replaceMaterials: '密封圈 1 套，清洁布 3 张。',
    resultImages: ['更换后照片.png'],
    timeline: [
      { time: '16:35', title: '创建工单', desc: '人工录入巡检发现。' },
      { time: '17:20', title: '完成维修', desc: '更换密封圈并复测压力。' },
      { time: '18:05', title: '等待确认', desc: '等待用户确认关闭。' }
    ]
  },
  {
    id: 'wo-003',
    code: 'WO-20260513-009',
    title: 'LS-800 传感模块信号漂移',
    deviceName: 'LS-800 传感器模块',
    problemDesc: '冷链仓储区传感读数偏移，需要重新标定。',
    submitTime: '2026-05-13 11:05',
    status: '已关闭',
    priority: '低',
    source: '人工创建',
    contact: '陈工',
    contactPhone: '13700003333',
    contactEmail: 'chen@example.com',
    record: '已完成标定并归档。',
    finishTime: '2026-05-13 15:30',
    faultPath: '仓储区 / 冷链 / 传感模块',
    faultPhenomenon: '采集值与标准表偏差 4.8%。',
    aiFaultCause: '可能由湿度偏高或传感器长时间未标定导致。',
    manualFaultCause: '湿度偏高导致短时信号漂移。',
    diagnosisSource: '人工诊断',
    replaceMaterials: '防潮封装材料 1 套。',
    resultImages: ['标定记录.pdf'],
    timeline: [
      { time: '11:05', title: '创建工单', desc: '普通用户提交。' },
      { time: '15:30', title: '关闭工单', desc: '完成标定并上传记录。' }
    ]
  }
]

export const knowledgeRows: KnowledgeRow[] = [
  { id: 'kb-001', title: 'DX-2025 控制柜维护手册', device: 'DX-2025', type: 'PDF', status: '已入库' },
  { id: 'kb-002', title: 'E03 报警处理经验汇总', device: '通用控制柜', type: '案例', status: '已入库' },
  { id: 'kb-003', title: '高压泵站密封件更换 SOP', device: 'GX-420', type: 'DOCX', status: '已入库' }
]

export const userRows: UserRow[] = [
  { id: 'user-001', name: '张工', phone: '13800001111', status: '启用' },
  { id: 'user-002', name: '王工', phone: '13900002222', status: '启用' },
  { id: 'user-003', name: '陈工', phone: '13700003333', status: '停用' }
]

export const deviceRows: DeviceRow[] = [
  { id: 'device-001', model: 'DX-2025', type: '电机控制柜', level: '二级' },
  { id: 'device-002', model: 'GX-420', type: '高压泵站', level: '三级' },
  { id: 'device-003', model: 'LS-800', type: '传感器模块', level: '一级' }
]

export const repairSteps: RepairStep[] = [
  { title: '停机断电', risk: '高', content: '切断主电源，确认隔离开关状态并挂牌上锁。', tip: '禁止带电开盖。' },
  { title: '故障码复核', risk: '中', content: '读取控制面板报警码，核对触发时间和传感器记录。', tip: '保留原始日志。' },
  { title: '部件检查', risk: '中', content: '检查风扇、滤网、轴承和接头状态。', tip: '佩戴防护手套和护目镜。' },
  { title: '试运行归档', risk: '低', content: '复装后短时试运行，记录温度、噪声和报警恢复情况。', tip: '结果必须写入工单。' }
]

export const experienceRows: ExperienceSubmission[] = [
  {
    id: 'exp-001',
    title: 'DX-2025 E03 温升异常处理经验',
    deviceName: 'DX-2025 电机控制柜',
    faultPhenomenon: '运行 2 小时后温升异常，面板报警 E03，散热风扇异响。',
    process: '停机断电后清理滤网，拆检散热风扇，补充轴承润滑脂，复测温度恢复正常。',
    summary: 'E03 不一定是温度传感器损坏，应先检查散热通道、风扇和轴承润滑。',
    aiOriginal: 'AI 初步判断温度传感器可能损坏。',
    manualCorrection: '应优先排查散热和机械部件，传感器作为后续复核项。',
    submitter: '张工',
    submitTime: '2026-05-16 10:30',
    status: '待审核'
  }
]
