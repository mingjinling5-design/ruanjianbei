import type { MenuItem, RepairStep, WorkOrderDetail } from '@/types'

export const userMenus: MenuItem[] = [
  { path: '/user/dashboard', name: 'UserDashboard', label: '工作台', kicker: 'Overview', icon: 'DataAnalysis', roles: ['worker', 'auditor'], portal: 'user' },
  { path: '/user/orders', name: 'UserOrders', label: '我的工单', kicker: 'Orders', icon: 'Tickets', roles: ['worker', 'auditor'], portal: 'user' },
  { path: '/user/chat', name: 'UserChat', label: '维修对话', kicker: 'Consultation', icon: 'ChatDotRound', roles: ['worker', 'auditor'], portal: 'user' },
  { path: '/user/multimodal', name: 'UserMultimodal', label: '资料检索', kicker: 'Search', icon: 'Search', roles: ['worker', 'auditor'], portal: 'user' },
  { path: '/user/workflow', name: 'UserWorkflow', label: '作业指引', kicker: 'Workflow', icon: 'Finished', roles: ['worker', 'auditor'], portal: 'user' },
  { path: '/user/case-upload', name: 'UserCaseUpload', label: '案例上传', kicker: 'Case Upload', icon: 'UploadFilled', roles: ['worker'], portal: 'user' },
  { path: '/user/feedback', name: 'UserFeedback', label: '回答修正', kicker: 'Feedback', icon: 'EditPen', roles: ['worker', 'auditor'], portal: 'user' }
]

export const adminMenus: MenuItem[] = [
  { path: '/admin/dashboard', name: 'AdminDashboard', label: '管理驾驶舱', kicker: 'Overview', icon: 'DataAnalysis', roles: ['admin'], portal: 'admin' },
  { path: '/admin/orders', name: 'AdminOrders', label: '工单监管', kicker: 'Orders', icon: 'Tickets', roles: ['admin'], portal: 'admin' },
  { path: '/admin/knowledge', name: 'AdminKnowledge', label: '知识库管理', kicker: 'Knowledge', icon: 'Files', roles: ['admin'], portal: 'admin' },
  { path: '/admin/audit', name: 'AdminAudit', label: '审核中心', kicker: 'Audit', icon: 'Stamp', roles: ['admin'], portal: 'admin' },
  { path: '/admin/management', name: 'AdminManagement', label: '用户与设备', kicker: 'Management', icon: 'Setting', roles: ['admin'], portal: 'admin' },
  { path: '/admin/multimodal', name: 'AdminMultimodal', label: '资料检索', kicker: 'Search', icon: 'Search', roles: ['admin'], portal: 'admin' }
]

export const menus: MenuItem[] = [...userMenus, ...adminMenus]

export const dashboardStats = [
  { label: '知识文档', value: '1,286', trend: '本月新增 42' },
  { label: '检修案例', value: '368', trend: '审核通过率 92%' },
  { label: '待审核', value: '24', trend: '平均处理 1.6 天' },
  { label: '智能问答', value: '8,914', trend: '满意度 96%' }
]

export const todos = [
  { title: 'DX-2025 控制柜手册待审核', status: '待审核', type: 'warning', time: '09:20' },
  { title: 'E03 故障案例提交入库', status: '已通过', type: 'success', time: '昨天' },
  { title: '模型回答修正等待复核', status: '待复核', type: 'danger', time: '周一' }
]

export const searchResults = [
  { title: '故障识别结果', desc: '疑似轴承润滑不足，伴随温升异常与 E03 报警。', tags: ['E03', '温升异常', '轴承检查'] },
  { title: '相关检修手册', desc: '匹配《DX-2025 控制柜维护手册》第 4.2 节与《电机轴承巡检规范》。', tags: ['相似度 0.91', '手册', '规范'] },
  { title: '历史维修案例', desc: '近似案例显示，该类故障多由散热通道堵塞或轴承润滑脂失效导致。', tags: ['3 条案例', '已审核'] },
  { title: '推荐作业流程', desc: '建议执行二级检修流程：停机断电、故障码复核、部件检查、试运行。', tags: ['二级检修', '合规提醒'] }
]

export const repairSteps: RepairStep[] = [
  { title: '停机断电', risk: '高', content: '切断设备主电源，确认隔离开关状态，并悬挂检修警示牌。', tip: '必须执行挂牌上锁流程，禁止带电开盖。' },
  { title: '故障码复核', risk: '中', content: '读取控制面板报警码，核对 E03 报警触发时间和关联传感器数据。', tip: '记录原始报警信息，避免直接清除日志。' },
  { title: '散热检查', risk: '中', content: '检查风扇、滤网、散热通道是否堵塞，确认设备运行环境温度。', tip: '清理滤网时佩戴防护手套和护目镜。' },
  { title: '轴承检查', risk: '高', content: '检查轴承温度、异响、润滑状态，必要时补充或更换润滑脂。', tip: '不得在设备运行状态下拆卸防护罩。' },
  { title: '试运行归档', risk: '低', content: '完成复装后进行短时试运行，记录温度、噪声和报警恢复情况。', tip: '试运行记录需纳入检修台账。' }
]

export const knowledgeRows = [
  { title: 'DX-2025 控制柜维护手册', device: 'DX-2025', type: 'PDF', status: '已入库' },
  { title: '电机轴承巡检规范', device: '通用电机', type: 'DOCX', status: '已入库' },
  { title: 'E03 报警处理经验汇总', device: 'LS-800', type: '案例', status: '待审核' }
]

export const auditRows = [
  { title: 'GX-420 高压泵站渗漏案例', type: '案例', submitter: '王工', time: '2026-05-13' },
  { title: 'E03 报警修正答案', type: '修正', submitter: '李工', time: '2026-05-12' },
  { title: '控制柜年度维护手册', type: '文档', submitter: '管理员', time: '2026-05-11' }
]

export const feedbackRows = [
  { question: 'E03 报警是否一定是温度传感器损坏？', answer: '可能是温度传感器损坏。', fixed: 'E03 也可能由散热异常、线路接触不良或传感器漂移引起，应先做复核检查。' },
  { question: '设备异响时能否继续运行？', answer: '可以短时运行。', fixed: '不建议继续运行，应按检修等级执行停机确认，避免扩大损坏。' }
]

export const userRows = [
  { name: '张工', role: '维修人员', status: '启用' },
  { name: '李工', role: '审核员', status: '启用' },
  { name: '管理员', role: '管理员', status: '启用' }
]

export const deviceRows = [
  { model: 'DX-2025', type: '电机控制柜', level: '二级' },
  { model: 'LS-800', type: '传感器模块', level: '一级' },
  { model: 'GX-420', type: '高压泵站', level: '三级' }
]

export const workOrderRows: WorkOrderDetail[] = [
  {
    id: 'wo-001',
    code: 'WO-20260516-001',
    title: 'DX-2025 控制柜温升异常',
    device: 'DX-2025 电机控制柜',
    faultDesc: '设备连续运行 2 小时后温度升高，面板出现 E03 报警，风扇有异响。',
    requester: '张工',
    assignee: '李工',
    submitTime: '2026-05-16 09:20',
    finishTime: '',
    status: '处理中',
    priority: '高',
    source: 'AI 生成',
    contact: '张工',
    phone: '13800001111',
    diagnosisSource: ['DX-2025 控制柜维护手册 4.2', 'E03 报警处理经验汇总', '历史案例 WO-20260428-006'],
    faultCause: '散热风扇积尘和轴承润滑不足共同导致温升。',
    faultPhenomenon: '面板 E03 报警、柜内温度 67 摄氏度、风扇异响。',
    aiConclusion: '建议停机断电后检查散热风扇、滤网与轴承润滑状态，复核温度传感器读数后试运行。',
    attachments: ['现场照片-控制柜.jpg', '报警日志.csv'],
    timeline: [
      { time: '09:20', title: '工单创建', desc: '由维修对话自动生成并补全基础信息。' },
      { time: '09:42', title: 'AI 诊断', desc: '匹配 3 条知识库资料，生成二级检修建议。' },
      { time: '10:10', title: '派工处理', desc: '已分派给李工，等待现场复核。' }
    ]
  },
  {
    id: 'wo-002',
    code: 'WO-20260515-014',
    title: 'GX-420 高压泵站疑似渗漏',
    device: 'GX-420 高压泵站',
    faultDesc: '巡检时发现泵体底部有油迹，压力波动较大。',
    requester: '王工',
    assignee: '赵工',
    submitTime: '2026-05-15 16:35',
    status: '待确认',
    priority: '中',
    source: '人工创建',
    contact: '王工',
    phone: '13900002222',
    diagnosisSource: ['GX-420 高压泵站维护手册 3.1', '密封件更换 SOP'],
    faultCause: '初步判断密封圈老化，需要拆检确认。',
    faultPhenomenon: '底部油迹、压力曲线波动、运行噪声略高。',
    aiConclusion: '建议先隔离压力源，检查密封件和接头紧固状态。',
    attachments: ['泵站油迹照片.png'],
    timeline: [
      { time: '16:35', title: '工单创建', desc: '巡检人员提交现场描述。' },
      { time: '17:05', title: '处理完成', desc: '已更换密封圈，等待审核确认。' }
    ]
  },
  {
    id: 'wo-003',
    code: 'WO-20260513-009',
    title: 'LS-800 传感模块信号漂移',
    device: 'LS-800 传感器模块',
    faultDesc: '低温仓储区传感数据偏移，需重新标定。',
    requester: '陈工',
    assignee: '张工',
    submitTime: '2026-05-13 11:05',
    finishTime: '2026-05-13 15:30',
    status: '已关闭',
    priority: '低',
    source: '人工创建',
    contact: '陈工',
    phone: '13700003333',
    diagnosisSource: ['LS-800 标定指南 2.4'],
    faultCause: '冷链环境湿度偏高导致信号漂移。',
    faultPhenomenon: '采集值与标准表偏差 4.8%。',
    aiConclusion: '建议执行重新标定并检查防潮封装。',
    attachments: ['标定记录.pdf'],
    timeline: [
      { time: '11:05', title: '工单创建', desc: '人工录入故障信息。' },
      { time: '15:30', title: '工单关闭', desc: '完成标定并归档。' }
    ]
  }
]
