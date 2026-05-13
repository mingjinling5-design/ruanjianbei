import type { MenuItem, RepairStep } from '@/types'

export const menus: MenuItem[] = [
  { path: '/app/dashboard', name: 'Dashboard', label: '首页仪表盘', kicker: 'Overview', icon: 'DataAnalysis', roles: ['worker', 'auditor', 'admin'] },
  { path: '/app/chat', name: 'Chat', label: '智能检修助手', kicker: 'AI Assistant', icon: 'ChatDotRound', roles: ['worker', 'auditor', 'admin'] },
  { path: '/app/multimodal', name: 'Multimodal', label: '多模态检索', kicker: 'Search', icon: 'Search', roles: ['worker', 'auditor', 'admin'] },
  { path: '/app/workflow', name: 'Workflow', label: '标准化作业指引', kicker: 'Workflow', icon: 'Finished', roles: ['worker', 'auditor', 'admin'] },
  { path: '/app/knowledge', name: 'Knowledge', label: '知识库管理', kicker: 'Knowledge', icon: 'Files', roles: ['auditor', 'admin'] },
  { path: '/app/case-upload', name: 'CaseUpload', label: '检修案例上传', kicker: 'Case Upload', icon: 'UploadFilled', roles: ['worker', 'admin'] },
  { path: '/app/audit', name: 'Audit', label: '审核管理', kicker: 'Audit', icon: 'Stamp', roles: ['auditor', 'admin'] },
  { path: '/app/feedback', name: 'Feedback', label: '模型反馈修正', kicker: 'Feedback', icon: 'EditPen', roles: ['worker', 'auditor', 'admin'] },
  { path: '/app/management', name: 'Management', label: '用户与设备管理', kicker: 'Management', icon: 'Setting', roles: ['admin'] }
]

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
