export type TourRole = 'user' | 'admin'

export interface TourStep {
  selector: string
  route?: string
  navigateFromSelector?: string
  detailRoutePrefix?: string
  emptyHint?: string
  title: string
  purpose: string
  action: string
  success: string
  caution?: string
}

export interface TourModule {
  id: string
  title: string
  summary: string
  route: string
  icon: string
  steps: TourStep[]
}

export interface TourCurriculum {
  title: string
  summary: string
  outcome: string
  moduleIds: string[]
}

const userModules: TourModule[] = [
  {
    id: 'user-home', title: '首页与全局导航', summary: '认识系统入口、业务概览、通知和个人中心。', route: '/user/home', icon: 'fa-house',
    steps: [
      { selector: 'nav', title: '顶部主导航', purpose: '在首页、工作台、任务中心、智能知识库和设备台账之间切换。', action: '点击对应菜单进入业务区域。日常处理任务优先进入“任务中心”，现场诊断优先进入“工作台”。', success: '地址栏进入对应 /user 页面，当前菜单呈选中状态。', caution: '不要使用浏览器后退代替业务导航处理未保存表单。' },
      { selector: '.hero-bg', title: '首页能力说明', purpose: '快速理解系统覆盖 智能诊断、知识检索、工单闭环和设备维护。', action: '阅读首页核心能力后，从下方业务入口进入需要的功能。', success: '能够说清系统的核心价值和自己最常用的两个入口。' },
      { selector: 'main', title: '首页业务概览', purpose: '查看当前待办、推荐知识、设备或工单摘要。', action: '优先处理有数量提醒或风险提示的区域，点击卡片进入真实数据页面。', success: '能从首页找到待处理任务和异常设备入口。' },
      { selector: '[aria-label="打开通知中心"], [data-user-notification-trigger]', title: '通知与个人入口', purpose: '接收工单、公告、审核结果和系统提醒。', action: '点击铃铛查看通知；点击头像进入个人资料、公告和通知设置。', success: '能够查看通知并找到个人设置。' }
    ]
  },
  {
    id: 'user-workbench', title: '智能检修工作台', summary: '选择设备、描述故障、上传图片并获得有依据的诊断建议。', route: '/user/workbench', icon: 'fa-robot',
    steps: [
      { selector: 'main', title: '工作台整体流程', purpose: '把设备信息、故障描述、多模态材料和 智能建议组合成可执行检修流程。', action: '先选设备，再描述现象，最后发起诊断。不要跳过设备型号和现场参数。', success: '当前会话中显示正确设备和故障上下文。' },
      { selector: 'select, [data-device-selector]', title: '选择真实设备', purpose: '让智能系统使用正确的设备型号、状态和历史记录。', action: '从设备台账选择目标设备，核对名称、型号和区域。', success: '页面显示的设备与现场铭牌一致。', caution: '设备选择错误会导致知识引用和检修步骤偏离。' },
      { selector: 'textarea, input[placeholder*="故障"], input[placeholder*="问题"]', title: '描述故障现象', purpose: '给检索和诊断提供足够的可验证条件。', action: '写明报警码、温度、振动、电流、发生时间、工况和已采取措施。', success: '描述至少包含“设备 + 现象 + 参数或报警 + 时间/工况”。' },
      { selector: '.chat-composer, button[type="submit"]', title: '提交诊断并核对依据', purpose: '获得带知识来源、风险提醒和处理步骤的建议。', action: '提交后先阅读风险提醒，再核对引用来源，最后决定是否生成或更新工单。', success: '建议包含可追溯知识来源，且高风险操作未被直接执行。', caution: '智能建议是辅助信息，涉及高风险作业必须按许可证和 标准作业指引 执行。' }
    ]
  },
  {
    id: 'user-tasks', title: '任务中心与接单', summary: '只查看本人任务，完成接单、暂停、恢复和进度处理。', route: '/user/tasks', icon: 'fa-list-check',
    steps: [
      { selector: 'main', title: '本人任务范围', purpose: '集中展示管理员分派给当前账号的真实工单。', action: '按状态和优先级查看待接单、处理中、暂停和待确认任务。', success: '列表中不存在其他维修人员的任务。' },
      { selector: 'select, input[type="search"], input[placeholder*="搜索"]', title: '筛选与定位任务', purpose: '快速找到紧急、临期或指定设备工单。', action: '先按状态筛选，再按工单号、设备名称或故障关键词搜索。', success: '列表只保留符合条件的任务。' },
      { selector: 'a[href*="workorder-detail"], [data-work-order-link]', title: '进入工单详情', purpose: '查看分派信息、服务时限、设备、故障和现场处理要求。', action: '点击工单后先核对责任人、班组、设备和截止时间，再执行接单。', success: '详情页工单号与任务中心一致。', caution: '未接单前不能登记维修历史或领用备件。' }
    ]
  },
  {
    id: 'user-knowledge', title: '智能知识库与多模态检索', summary: '使用文本、图片和设备型号查找手册、案例与标准。', route: '/user/knowledge', icon: 'fa-book-open',
    steps: [
      { selector: '#knowledgeSearchInput', title: '输入可检索的问题', purpose: '从手册、案例和标准中召回相关内容。', action: '使用“设备型号 + 故障现象 + 参数/部件”的表达，例如“PUMP-1 轴承温升 92℃”。', success: '搜索词能够明确设备和问题，而不是只输入“坏了”。' },
      { selector: '#advancedFilterBtn', title: '高级筛选', purpose: '限定设备型号、文件类型、检索模式和返回数量。', action: '设备明确时必须选择设备型号；需要精确编号时使用混合或关键词检索。', success: '请求中包含正确 deviceModel，结果范围明显收窄。' },
      { selector: '#imageSearchModeBtn, #imageSearchInput', title: '图片辅助检索', purpose: '通过铭牌、故障部位或现场照片补充文本信息。', action: '选择清晰图片，并在搜索框补充设备型号、位置和异常现象。', success: '页面显示已选择图片，检索结果同时参考图片和文字。', caution: '不得上传包含无关人员隐私或敏感信息的照片。' },
      { selector: '#recommendedKnowledgeList', title: '查看结果与原文', purpose: '核对命中片段、来源页码和原始文档。', action: '先阅读命中内容，再打开原文确认上下文，最后将可信内容引用到诊断或工单。', success: '能够指出建议来自哪份文档、哪一页或哪个知识条目。' }
    ]
  },
  {
    id: 'user-devices', title: '设备台账与健康状态', summary: '查询设备状态、维护日期、检测值、可靠性和 设备物料清单。', route: '/user/devices', icon: 'fa-gears',
    steps: [
      { selector: 'main', title: '设备台账', purpose: '按真实设备编号查看名称、型号、区域和运行状态。', action: '通过搜索和筛选找到现场设备，核对编号后进入详情。', success: '选择的设备编号与现场铭牌一致。' },
      { selector: 'input[placeholder*="搜索"], input[type="search"]', title: '设备搜索与筛选', purpose: '快速定位型号、区域或异常设备。', action: '优先使用设备编号精确搜索，也可按名称、型号和状态筛选。', success: '列表只显示目标设备或目标类别。' },
      { selector: 'a[href*="device-detail"], [data-device-link]', title: '进入设备详情', purpose: '查看真实检测趋势、维护计划、可靠性和适配备件。', action: '点击详情后先看健康分的数据来源，再判断是否需要创建或处理工单。', success: '能区分真实检测数据和状态估算数据。' }
    ]
  },
  {
    id: 'user-workorder-detail', title: '工单现场闭环', summary: '完成接单、安全许可、标准作业指引、备件、维修历史和提交确认。', route: '/user/tasks', icon: 'fa-screwdriver-wrench',
    steps: [
      { selector: '#acceptOrderBtn', navigateFromSelector: 'a[href*="workorder-detail"]', detailRoutePrefix: '/user/workorder-detail', emptyHint: '当前任务中心暂无可演示工单。请先由管理员创建并分派一条工单，再重新开始本章节。', title: '先接单并核对责任', purpose: '确认当前工单确实分派给本人，并启动设备检修状态。', action: '进入任一待接单工单，核对设备、班组、优先级和 服务时限 后点击“接单”。', success: '工单进入“处理中”，设备显示“检修中”。', caution: '本章节需要从任务中心打开一条真实工单后继续。' },
      { selector: '#submitSafetyPermitBtn', navigateFromSelector: 'a[href*="workorder-detail"]', detailRoutePrefix: '/user/workorder-detail', emptyHint: '当前没有可打开的工单详情，因此无法演示安全作业许可证。', title: '高风险作业许可证', purpose: '记录停机断电、挂牌上锁、零能量验证、个人防护装备、签名和现场证据。', action: '逐项确认后提交许可证，等待管理员复核；批准前不得开始高风险操作。', success: '许可证状态变为“待复核”或“已批准”。' },
      { selector: '#sopSteps', navigateFromSelector: 'a[href*="workorder-detail"]', detailRoutePrefix: '/user/workorder-detail', emptyHint: '当前没有可打开的工单详情，因此无法演示步骤化 标准作业指引。', title: '按型号执行 标准作业指引', purpose: '使用设备型号和检修等级对应的标准作业步骤。', action: '加载 标准作业指引，逐步勾选完成项、安全确认并填写检测数据。', success: '所有必填步骤完成并成功提交 标准作业指引 记录。' },
      { selector: '#workOrderSparePart', navigateFromSelector: 'a[href*="workorder-detail"]', detailRoutePrefix: '/user/workorder-detail', emptyHint: '当前没有可打开的工单详情，因此无法演示备件领用与退库。', title: '领用与退回设备备件', purpose: '从管理员配置的设备物料清单中选择适配备件并同步库存。', action: '选择备件、领用数量和用途；剩余材料使用“退库”，不能超过尚未退回数量。', success: '流水显示领用/退库前后库存和本工单编号。' },
      { selector: '#saveMaintenanceEventBtn', navigateFromSelector: 'a[href*="workorder-detail"]', detailRoutePrefix: '/user/workorder-detail', emptyHint: '当前没有可打开的工单详情，因此无法演示维修历史归档。', title: '维修历史与提交确认', purpose: '形成 平均故障间隔、平均修复时间、停机时间和可审核的处理结论。', action: '填写故障模式、根因、维修动作、复测结果和起止时间，然后归档。', success: '工单进入“待确认”，管理员可以完成最终闭环。', caution: '维修人员不能直接关闭工单，必须由管理员确认结果。' }
    ]
  },
  {
    id: 'user-device-detail', title: '设备检测与维护协同', summary: '录入检测值并查看管理员维护计划、工单和可靠性指标。', route: '/user/devices', icon: 'fa-chart-line',
    steps: [
      { selector: '#measurementForm', navigateFromSelector: 'a[href*="device-detail"]', detailRoutePrefix: '/user/device-detail', emptyHint: '当前设备台账暂无可演示设备。请先由管理员建立设备档案，再重新开始本章节。', title: '录入真实检测值', purpose: '让健康分基于温度、振动、电流等真实测量，而不是固定状态估算。', action: '从设备台账进入详情，填写指标名称、编码、数值、单位、上下限和说明。', success: '提交后趋势和健康状态更新，数据来源显示真实检测。' },
      { selector: '#maintenancePlanList', navigateFromSelector: 'a[href*="device-detail"]', detailRoutePrefix: '/user/device-detail', emptyHint: '当前没有可打开的设备详情，因此无法演示维护计划。', title: '查看管理员维护计划', purpose: '了解周期、检修等级、责任班组和下次执行时间。', action: '核对当前设备是否有启用计划，以及计划责任人是否为本人。', success: '能够找到下次维护日期和对应自动工单。' },
      { selector: '#reliabilityStats', navigateFromSelector: 'a[href*="device-detail"]', detailRoutePrefix: '/user/device-detail', emptyHint: '当前没有可打开的设备详情，因此无法演示可靠性指标。', title: '可靠性与设备物料清单', purpose: '利用平均故障间隔、平均修复时间、停机时间和库存判断维修重点。', action: '结合历史故障与库存不足提醒，提前反馈备件或维护周期问题。', success: '能够解释设备的主要可靠性风险。' }
    ]
  },
  {
    id: 'user-account', title: '公告、个人资料与设置', summary: '维护联系方式、查看公告、设置通知并保护账号。', route: '/user/profile', icon: 'fa-user-gear',
    steps: [
      { selector: 'main', route: '/user/profile', title: '个人资料', purpose: '确保管理员和班组能通过正确姓名、电话和邮箱联系到你。', action: '核对姓名、手机号、邮箱和头像，修改后保存。班组信息由管理员维护。', success: '刷新页面后资料仍保持最新。' },
      { selector: 'form, main', route: '/user/settings', title: '账号与通知设置', purpose: '控制工单、公告和审核结果的提醒方式。', action: '进入设置页选择需要的通知类型；修改密码时使用独立且足够强的密码。保存后系统会撤销旧登录会话，请使用新密码重新登录。', success: '设置保存成功，旧令牌失效且新密码可正常登录。', caution: '系统不提供未经身份核验的“忘记密码”自助重置；无法登录时应联系管理员。' },
      { selector: 'main', route: '/user/announcements', title: '系统公告', purpose: '查看停机维护、安全要求和管理通知。', action: '进入公告页阅读最新发布内容，重要公告按要求执行。', success: '能够找到最新公告的发布时间和正文。' }
    ]
  }
]

const adminModules: TourModule[] = [
  {
    id: 'admin-overview', title: '管理总览', summary: '掌握待审核、开放工单、服务时限、异常设备和班组负载。', route: '/admin/overview', icon: 'fa-gauge-high',
    steps: [
      { selector: 'nav', title: '后台主导航', purpose: '在审核、工单、知识、设备、用户和日志之间切换。', action: '使用顶部菜单进入治理区域；运维功能从“运维驾驶舱”进入。', success: '能够找到七个后台主模块和运维驾驶舱。' },
      { selector: '#overview .metric-card', title: '关键指标', purpose: '快速识别待审核、打开工单、时限风险、异常设备和闭环率。', action: '点击有风险的指标直接跳转到对应列表，不要只查看数字。', success: '能够从指标进入具体待办。' },
      { selector: '#priorityQueueList, #overview', title: '优先处置队列', purpose: '按超时、优先级和进度确定管理顺序。', action: '先处理安全风险和超时工单，再处理知识审核和一般异常。', success: '能解释当前第一优先事项及原因。' },
      { selector: '#teamLoadPanel, #riskHotspotPanel', title: '班组负载与风险热区', purpose: '发现人员负荷不均、区域异常聚集和维护资源不足。', action: '结合工单数量、服务时限 和设备异常决定转派、补充班组或调整维护计划。', success: '能够指出需要重点关注的班组或区域。' }
    ]
  },
  {
    id: 'admin-audit', title: '审核中心与知识沉淀', summary: '审核维修经验、人工修正和安全许可证。', route: '/admin/audit', icon: 'fa-stamp',
    steps: [
      { selector: '#audit', title: '待审核经验', purpose: '把维修人员提交的现场经验转化为可检索知识。', action: '核对设备、故障、处理过程、复测结论和引用依据。', success: '能够判断记录是否完整、可复用且不包含敏感信息。' },
      { selector: '#audit table, #audit', title: '通过或驳回', purpose: '控制知识质量并形成修正闭环。', action: '内容正确完整时通过；信息不足时填写明确驳回原因，让提交人可按意见修正。', success: '审核状态更新，操作日志可追溯。', caution: '不得为了清空待办而批准缺少证据的经验。' },
      { selector: 'a[href="/admin/audit/permits"]', title: '安全许可证复核入口', purpose: '将知识审核与高风险作业复核分开处理。', action: '点击进入许可证页面，确认操作人与复核人不是同一人。', success: '能够进入安全许可证复核页面。' }
    ]
  },
  {
    id: 'admin-orders', title: '工单监管与闭环', summary: '查看所有工单、监督进度、确认维修结果并完成闭环。', route: '/admin/orders', icon: 'fa-clipboard-check',
    steps: [
      { selector: '#orders', title: '工单全局视图', purpose: '查看待分派、待接单、处理中、暂停、待确认和已关闭工单。', action: '使用状态、关键词和 服务时限 条件筛选，优先查看超时与高优先级任务。', success: '能够定位指定工单及当前责任人。' },
      { selector: '#orders table, #orders', title: '监管处理进度', purpose: '核对班组、责任人、设备、截止时间和现场记录。', action: '发现无人接单、长期暂停或信息不完整时进入分派模块处理。', success: '能识别需要转派、催办或补充信息的工单。' },
      { selector: '#orders [data-order-close], #orders', title: '管理员确认闭环', purpose: '审核维修结果后更新设备最近检修日期和运行状态。', action: '仅对“待确认”且结果完整、许可证已关闭的工单执行闭环。', success: '工单变为“已关闭”，设备状态同步。', caution: '不能绕过许可证、维修结果和现场复测要求。' }
    ]
  },
  {
    id: 'admin-dispatch', title: '工单分派与时限', summary: '按真实班组和人员完成分派、转派与时限管理。', route: '/admin/orders/dispatch', icon: 'fa-user-clock',
    steps: [
      { selector: 'form', title: '选择工单和责任班组', purpose: '把打开工单分配给具备相应专业能力的启用班组。', action: '先选择工单，再选择班组；系统只显示真实存在且启用的班组。', success: '责任人列表只包含所选班组的启用维修人员。' },
      { selector: 'form select:nth-of-type(3), form', title: '选择真实责任人', purpose: '建立 assignedUserId 关联，保证维修人员任务中心能收到任务。', action: '选择班组内责任人，设置计划开始时间、服务时限截止时间和分派说明。', success: '分派后工单为“待接单”，班组和人员信息一致。' },
      { selector: 'table, main', title: '打开工单与流转记录', purpose: '追踪分派、转派、接单、暂停和恢复全过程。', action: '点击工单查看流转记录；需要换人时使用转派，不要直接编辑责任人文本。', success: '每次人员变化都有时间、操作者和原因记录。' }
    ]
  },
  {
    id: 'admin-devices', title: '设备台账管理', summary: '维护设备主数据、运行状态、附件和检修日期。', route: '/admin/devices', icon: 'fa-gears',
    steps: [
      { selector: '#devices', title: '设备主数据', purpose: '统一维护编号、名称、型号、区域、部门和运行状态。', action: '新增或编辑时以现场铭牌和企业台账为准，设备编号必须唯一。', success: '维修人员设备台账能看到相同数据。' },
      { selector: '#devices table, #devices', title: '设备状态与维护日期', purpose: '让工单、健康监测和维护计划使用同一设备状态。', action: '停用设备前确认没有需要继续运行的维护任务；工单闭环后核对最近检修日期。', success: '管理员与维修人员看到的状态和日期一致。' },
      { selector: '#devices form, #devices', title: '附件与批量操作', purpose: '补充设备资料并提高台账维护效率。', action: '上传手册、铭牌等合规附件；批量操作前先筛选并核对选择范围。', success: '附件可读取，批量操作只影响目标设备。' }
    ]
  },
  {
    id: 'admin-maintenance', title: '预防性维护计划', summary: '按设备、周期、检修等级和责任人自动生成工单。', route: '/admin/devices/maintenance', icon: 'fa-calendar-check',
    steps: [
      { selector: 'form', title: '创建维护计划', purpose: '把周期保养转化为可自动执行的真实任务。', action: '选择设备、周期、等级、下次执行时间、班组、责任人、优先级和作业说明。', success: '计划保存后设备下次维护日期同步。' },
      { selector: 'form select', title: '班组与责任人联动', purpose: '防止计划指向不存在、停用或不属于班组的人员。', action: '必须先选班组，再从班组内启用人员中选择责任人。', success: '责任人与班组一致，自动工单可被维修人员收到。' },
      { selector: 'table', title: '周期计划与自动工单', purpose: '查看下次执行、最近工单、状态和计划是否启用。', action: '需要立即验证时点击“生成到期工单”；修改周期后核对新的下次执行时间。', success: '到期计划只生成一次工单，工单显示真实班组和责任人。' },
        { selector: 'section:last-of-type', title: '可靠性指标辅助决策', purpose: '用平均故障间隔、平均修复时间、停机和重复故障率调整周期。', action: '高频故障或平均故障间隔下降时缩短周期，并检查备件库存和标准作业指引。', success: '维护周期有历史数据依据，而不是固定经验值。' }
    ]
  },
  {
    id: 'admin-teams', title: '维修班组设置', summary: '创建班组、管理成员并保证工单和计划同步。', route: '/admin/users/teams', icon: 'fa-people-group',
    steps: [
      { selector: 'main', title: '班组清单', purpose: '维护班组编码、名称、专业方向、说明和启停状态。', action: '编码保持稳定；名称修改后系统会同步成员资料和未闭环工单。', success: '分派页面能看到启用班组。' },
      { selector: 'form, main', title: '新增或编辑班组', purpose: '建立真实组织结构，避免用文本伪造班组。', action: '填写唯一编码和清晰名称，专业方向应与维修能力匹配。', success: '班组保存后出现在成员和分派选择中。' },
      { selector: 'main section:last-of-type, main', title: '成员转入与转组', purpose: '保证一个维修人员只属于一个班组。', action: '选择人员加入班组；转组后系统同步其未闭环工单班组名称。', success: '用户资料、工单和维护计划展示同一班组。', caution: '有开放工单或启用计划时不能直接停用或移出人员，应先转派。' }
    ]
  },
  {
    id: 'admin-permits', title: '安全许可证复核', summary: '复核高风险作业证据、签名、隔离和挂牌信息。', route: '/admin/audit/permits', icon: 'fa-shield-halved',
    steps: [
      { selector: 'main', title: '待复核许可证', purpose: '集中查看维修人员提交的高风险作业申请。', action: '选择许可证，核对工单、设备、操作人、风险等级和提交时间。', success: '能够对应到真实工单和设备。' },
      { selector: 'main article, main', title: '核对安全证据', purpose: '确认停机隔离、挂牌上锁、零能量验证、个人防护装备、签名和现场证据完整。', action: '逐项核对隔离点、锁具编号和证据；复核人不能与操作人相同。', success: '所有高风险必填项都有可审计记录。' },
      { selector: 'main button', title: '批准或驳回整改', purpose: '阻止不合规作业进入执行阶段。', action: '完整合规时签名批准；不完整时填写具体整改原因并驳回。', success: '许可证状态正确更新，工单闭环前许可证已关闭。' }
    ]
  },
  {
    id: 'admin-spares', title: '备件库存与设备物料清单', summary: '管理备件、安全库存、流水、适配型号和替代件。', route: '/admin/spare-parts', icon: 'fa-boxes-stacked',
    steps: [
      { selector: 'main article:first-of-type, main', title: '备件档案与安全库存', purpose: '维护编码、名称、规格、单位、库位和安全库存。', action: '首次创建可填写初始库存；后续库存变化必须通过流水操作。', success: '低于安全库存的备件出现提醒。' },
      { selector: 'main article:nth-of-type(2), main', title: '库存操作与流水', purpose: '记录入库、盘点、工单领用和退库。', action: '管理员主要执行入库和盘点；出库或退库必须选择活动工单。', success: '流水包含操作人、工单、数量和前后库存。', caution: '不要通过编辑备件档案直接修改库存。' },
      { selector: 'main article:last-of-type, main', title: '设备物料清单与替代件', purpose: '限定维修人员只能领用与设备适配的备件。', action: '选择设备、主备件、需求数量和可用替代件，填写安装位置或说明。', success: '维修人员工单中只出现该设备物料清单中的备件。' }
    ]
  },
  {
    id: 'admin-knowledge', title: '知识库管理', summary: '管理知识目录、文档状态、解析、向量和检索可用性。', route: '/admin/knowledge', icon: 'fa-book',
    steps: [
      { selector: '#knowledge', title: '知识资产总览', purpose: '查看文档来源、审核、解析和向量索引状态。', action: '优先处理审核通过但解析或索引失败的文档。', success: '能够区分待审核、已入库和索引异常文档。' },
      { selector: '#knowledge table, #knowledge', title: '知识文档管理', purpose: '确保 智能检索引用真实、完整且可追溯的内容。', action: '核对标题、设备关联、来源和状态；必要时重新索引或修正文档。', success: '已入库文档可在维修人员知识库中检索并打开原文。' },
      { selector: '#knowledge form, #knowledge', title: '目录与知识范围', purpose: '按设备、专业或知识类型组织内容。', action: '目录名称和分类保持清晰，避免重复目录和无设备范围的模糊知识。', success: '维修人员可以通过设备型号和分类准确找到内容。' }
    ]
  },
  {
    id: 'admin-users', title: '用户权限管理', summary: '创建账号、设置角色、班组、启停状态和密码。', route: '/admin/users', icon: 'fa-users-gear',
    steps: [
      { selector: '#users', title: '用户权限表', purpose: '查看账号、姓名、角色、班组、联系方式和启停状态。', action: '使用真实人员账号，不要多人共享同一维修账号。', success: '每名维修人员都有独立账号和正确角色。' },
      { selector: '#users [data-admin-user-edit], #users', title: '编辑角色与班组', purpose: '让管理员功能和维修人员任务范围保持一致。', action: '维修人员必须加入真实班组；管理员不应被错误分派维修任务。', success: '保存后班组页面和工单分派显示一致。' },
      { selector: '#users [data-user-toggle], #users', title: '停用与密码重置', purpose: '安全处理离岗、账号异常或忘记密码。', action: '停用前先转派开放工单并更换维护计划责任人；需要重置密码时由管理员在用户管理中执行，并通知本人及时修改。', success: '停用、角色变更或密码重置后，该用户的旧登录会话立即失效。', caution: '系统仅支持管理员和维修人员两种正式角色，不使用审核员或共享账号。' }
    ]
  },
  {
    id: 'admin-quality', title: '检索质量回归', summary: '查看固定用例的通过率、关键词覆盖、来源覆盖和失败明细。', route: '/admin/quality', icon: 'fa-flask-vial',
    steps: [
      { selector: '.latest-strip, .quality-main', title: '最新质量结论', purpose: '确认当前知识检索在固定用例集上是否达到验收门槛。', action: '先看最新结果、通过用例数、通过率和完成时间；未通过时不要只刷新页面，应进入失败明细定位。', success: '能够说清本次回归是否通过以及采用的验收门槛。' },
      { selector: '.runs-panel, .quality-main', title: '比较回归历史', purpose: '识别模型、知识或检索配置变化带来的质量波动。', action: '选择不同运行记录，比较通过率和失败数量；运行记录由后端脚本生成，页面不手工修改结果。', success: '能够找到最近一次质量下降发生在哪次运行。' },
      { selector: '.detail-panel, .quality-main', title: '定位失败用例', purpose: '用具体 caseId、失败原因和耗时定位问题，而不是只看汇总数字。', action: '切换“仅失败”，检查关键词、来源和禁用文本等失败原因，再回到知识或检索配置修复。', success: '每个改进结论都有具体失败用例支持。' }
    ]
  },
  {
    id: 'admin-operations', title: '运维驾驶舱', summary: '集中查看安全、服务时限、库存、健康和可靠性风险。', route: '/admin/operations', icon: 'fa-industry',
    steps: [
      { selector: 'header', title: '系统与能力状态', purpose: '确认后端、智能服务和本地推理是否正常或降级。', action: '看到降级提示时仍可使用规则与本地能力，但应检查外部模型和基础服务。', success: '能够判断系统是否完整可用。' },
      { selector: 'main article:first-of-type, main', title: '优先处理队列', purpose: '按现场安全、服务时限 和库存风险安排管理动作。', action: '点击任务直接进入许可证、工单、备件或设备模块处理。', success: '风险处理发生在对应业务模块并留下记录。' },
      { selector: 'main section', title: '业务入口', purpose: '快速进入分派、班组、安全、备件和维护计划。', action: '根据问题类型选择对应入口，不在驾驶舱直接维护明细。', success: '能够为五类问题找到正确业务页面。' },
      { selector: 'main article:last-of-type, main', title: '健康与可靠性分析', purpose: '用真实检测和历史故障调整维护策略。', action: '查看风险设备和高频故障模式，联动维护计划与备件储备。', success: '能够形成一项有数据依据的运维改进建议。' }
    ]
  },
  {
    id: 'admin-logs', title: '系统日志与审计', summary: '追踪管理员操作、关键业务变化和异常。', route: '/admin/logs', icon: 'fa-clock-rotate-left',
    steps: [
      { selector: '#logs', title: '操作日志', purpose: '追踪用户、设备、知识、公告和工单管理动作。', action: '按关键词查找操作人、动作和对象，调查异常变化。', success: '能够找到某次管理操作的时间和详情。' },
      { selector: '#logs table, #logs', title: '审计与问题定位', purpose: '区分正常业务操作和系统错误。', action: '结合工单流转、库存流水和许可证记录交叉核对。', success: '问题结论有至少一条可追溯记录支持。' }
    ]
  },
  {
    id: 'admin-account', title: '公告、系统设置与个人中心', summary: '发布公告、维护全局参数和保护管理员账号。', route: '/admin/announcements', icon: 'fa-sliders',
    steps: [
      { selector: 'main', route: '/admin/announcements', title: '通知公告', purpose: '向维修人员发布停机、安全、制度和系统维护信息。', action: '填写清晰标题、正文和发布时间；发布前检查影响范围。', success: '维修人员通知中心和公告页可见已发布内容。' },
      { selector: 'main', route: '/admin/settings', title: '系统设置', purpose: '维护通知、运维和平台参数。', action: '修改前记录原值，保存后验证实际功能；敏感密钥不在页面说明或日志中传播。', success: '设置刷新后保持且对应功能正常。' },
      { selector: '[data-current-admin-name], main', route: '/admin/profile', title: '管理员个人与账号安全', purpose: '维护管理员资料和登录安全。', action: '使用独立管理员账号，定期更新密码，离开终端时退出登录。', success: '个人资料正确，账号不与他人共享。' }
    ]
  }
]

export const tourModules: Record<TourRole, TourModule[]> = { user: userModules, admin: adminModules }

export const tourCurricula: Record<TourRole, TourCurriculum> = {
  user: {
    title: '从发现问题到获得可信建议',
    summary: '先认识业务入口，再完成一次带设备上下文和知识来源的检索诊断。',
    outcome: '你将能够找到设备资料、核对知识原文，并在工作台获得有依据的检修建议。',
    moduleIds: ['user-home', 'user-knowledge', 'user-workbench']
  },
  admin: {
    title: '从识别风险到完成工单治理',
    summary: '先判断优先事项，再把真实工单分派给班组人员并监督闭环。',
    outcome: '你将能够定位最高风险任务、完成真实分派，并核对工单闭环条件。',
    moduleIds: ['admin-overview', 'admin-dispatch', 'admin-orders']
  }
}

export function roleLabel(role: TourRole) {
  return role === 'admin' ? '管理员' : '维修人员'
}
