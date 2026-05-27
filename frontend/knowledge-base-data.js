(function () {
  const STORAGE_KEY = 'aifix:local-knowledge-items';
  const items = [
    {
      id: 'kb-transformer-temp',
      title: '主变压器油温过高故障诊断与处理',
      category: '变压器 / 温度异常',
      deviceType: '变压器',
      faultType: '温度异常',
      riskLevel: 'high',
      keywords: ['主变压器', '变压器', '油温过高', '油温异常', '温度异常', '散热', '冷却系统', '冷却系统检查', '过热', '温升告警'],
      phenomenon: '主变压器运行中油温持续升高，后台出现温度告警，散热区域温差异常，部分场景可伴随油位波动或冷却风机异常。',
      causes: [
        '负荷升高导致绕组和油温同步上升。',
        '冷却风机、油泵或散热器运行效率下降。',
        '散热器堵塞、油路循环不畅或环境温度偏高。',
        '温度传感器漂移、接线松动或采集通道异常。'
      ],
      troubleshootingSteps: [
        '核对 SCADA、保护装置和现场温度表读数，确认油温过高是否真实存在。',
        '检查冷却风机、油泵运行状态，记录电流、启停状态和异常噪声。',
        '检查散热器表面积尘、油路阀门位置和油位变化。',
        '结合负荷曲线判断是否存在短时过载或环境温度影响。',
        '复核温度传感器、端子接线和采集模块状态。'
      ],
      solutions: [
        '先降低负荷或切换运行方式，避免温度继续上升。',
        '恢复冷却系统运行，清理散热器并确认油泵、风机联锁逻辑。',
        '若温度仍高，按规程申请停运检查绕组、油质和内部绝缘状态。',
        '处理完成后保留温度曲线、冷却设备状态和复测记录。'
      ],
      relatedEquipment: ['1号主变压器', '主变冷却系统', '温度监测回路'],
      relatedOrders: ['GD-2026-0012']
    },
    {
      id: 'kb-breaker-refusal',
      title: '断路器拒动故障排查指南',
      category: '开关设备 / 动作异常',
      deviceType: '断路器',
      faultType: '动作异常',
      riskLevel: 'high',
      keywords: ['断路器', '拒动', '无法合闸', '无法分闸', '操作机构', '合闸线圈', '分闸线圈', '机构卡涩'],
      phenomenon: '断路器收到分合闸命令后无动作或动作不完整，控制回路有指令但机构未完成储能、合闸或分闸。',
      causes: [
        '控制电源缺失、端子松动或辅助接点状态异常。',
        '分合闸线圈损坏、操作机构卡涩或储能机构故障。',
        '闭锁条件未解除，例如低气压、弹簧未储能或保护闭锁。',
        '二次回路继电器、控制把手或远方控制链路异常。'
      ],
      troubleshootingSteps: [
        '确认控制电源、电压等级和保护闭锁信号。',
        '检查储能状态、机构位置、气压或液压参数。',
        '测量分合闸线圈阻值和动作电流。',
        '按二次图纸核对端子、辅助接点和继电器动作链路。'
      ],
      solutions: [
        '解除误闭锁或恢复控制电源后再进行试操作。',
        '处理机构卡涩、线圈异常或辅助接点接触不良。',
        '拒动原因未排除前禁止强行操作，必要时申请设备停运。'
      ],
      relatedEquipment: ['10kV 断路器', '操作机构', '控制回路'],
      relatedOrders: []
    },
    {
      id: 'kb-pump-vibration',
      title: '水泵振动异常检修方案',
      category: '旋转设备 / 振动异常',
      deviceType: '水泵',
      faultType: '振动异常',
      riskLevel: 'medium',
      keywords: ['泵', '水泵', '一号泵', '1号泵', '振动', '振动异常', '轴承', '联轴器', '不对中', '叶轮'],
      phenomenon: '水泵运行时振动值升高，轴承座温度可能上升，联轴器区域伴随异响或周期性冲击。',
      causes: [
        '联轴器不对中、地脚螺栓松动或基础刚度不足。',
        '轴承磨损、润滑不足或轴承座装配异常。',
        '叶轮不平衡、汽蚀或入口滤网堵塞。',
        '管路应力传递到泵体导致运行振动放大。'
      ],
      troubleshootingSteps: [
        '记录水平、垂直、轴向振动值和轴承温度。',
        '检查地脚螺栓、联轴器防护罩和对中状态。',
        '检查润滑油脂、轴承游隙和异常噪声。',
        '检查入口压力、流量和是否存在汽蚀声。'
      ],
      solutions: [
        '重新紧固地脚螺栓并复测对中。',
        '补充或更换润滑脂，必要时更换轴承。',
        '清理入口滤网，调整工况到允许流量范围。',
        '检修后低负荷试运行并形成振动趋势记录。'
      ],
      relatedEquipment: ['一号泵', '冷却水泵', '联轴器', '轴承座'],
      relatedOrders: []
    },
    {
      id: 'kb-cable-insulation',
      title: '电缆绝缘老化检测与处置',
      category: '电气线路 / 绝缘问题',
      deviceType: '电缆',
      faultType: '绝缘问题',
      riskLevel: 'high',
      keywords: ['绝缘', '老化', '电缆', '局放', '击穿', '绝缘电阻', '护套', '受潮'],
      phenomenon: '电缆绝缘电阻下降，局放信号增强，护套或终端头存在老化、受潮、发热或放电痕迹。',
      causes: [
        '长期热老化、潮气侵入或机械损伤。',
        '电缆终端头制作质量不足或密封失效。',
        '过载运行造成绝缘加速劣化。',
        '外护套破损导致屏蔽层腐蚀。'
      ],
      troubleshootingSteps: [
        '执行绝缘电阻、介损或局放检测并保存原始数据。',
        '红外测温检查终端头、中间接头和电缆沟环境。',
        '检查护套破损、积水、放电痕迹和接地状态。',
        '必要时分段定位缺陷位置。'
      ],
      solutions: [
        '对缺陷接头、终端或受潮段进行更换。',
        '完善电缆沟排水、防潮和封堵。',
        '缺陷未消除前限制负荷并加强巡检。',
        '处置后复测绝缘和局放指标。'
      ],
      relatedEquipment: ['10kV 电缆', '电缆终端', '电缆沟'],
      relatedOrders: []
    },
    {
      id: 'kb-order-gd-2026-0012',
      title: '工单 GD-2026-0012 对应知识记录',
      category: '关联工单',
      deviceType: '变压器',
      faultType: '温度异常',
      riskLevel: 'high',
      keywords: ['GD-2026-0012', '工单 GD-2026-0012', '主变压器', '油温异常', '油温过高', '冷却系统'],
      phenomenon: 'GD-2026-0012 记录主变压器油温异常升高，现场检查发现冷却风机启停不稳定，散热器区域温差偏大。',
      causes: [
        '冷却风机控制回路接触不良。',
        '散热器积尘影响换热效率。',
        '高负荷运行期间温度裕度不足。'
      ],
      troubleshootingSteps: [
        '调取工单 GD-2026-0012 的温度曲线和处理记录。',
        '复核冷却风机控制回路和接触器状态。',
        '对照主变压器油温过高故障诊断条目复查冷却系统。'
      ],
      solutions: [
        '更换接触不良元件并清理散热器。',
        '建立冷却风机启停复测记录。',
        '关联查看“主变压器油温过高故障诊断与处理”。'
      ],
      relatedEquipment: ['1号主变压器', '冷却风机'],
      relatedOrders: ['GD-2026-0012'],
      relatedKnowledgeIds: ['kb-transformer-temp']
    }
  ];

  function readLocalItems() {
    try {
      const rows = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
      return Array.isArray(rows) ? rows : [];
    } catch {
      return [];
    }
  }

  function writeLocalItems(rows) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(rows));
  }

  function normalizeList(value) {
    if (Array.isArray(value)) return value.map(String).map(item => item.trim()).filter(Boolean);
    return String(value || '')
      .split(/[\n,，、;；]+/)
      .map(item => item.trim())
      .filter(Boolean);
  }

  function normalizeKnowledgeItem(payload) {
    const now = new Date().toISOString();
    const title = String(payload.title || '').trim() || '未命名知识条目';
    const id = payload.id || `kb-local-${Date.now()}`;
    const keywords = normalizeList(payload.keywords || title);
    return {
      id,
      title,
      category: payload.category || `${payload.deviceType || '通用设备'} / ${payload.faultType || '经验知识'}`,
      deviceType: payload.deviceType || '通用设备',
      faultType: payload.faultType || '经验知识',
      riskLevel: payload.riskLevel || 'medium',
      keywords: keywords.length ? keywords : [title],
      phenomenon: payload.phenomenon || '该知识由前端新增，请补充故障现象描述。',
      causes: normalizeList(payload.causes || '待现场复核原因'),
      troubleshootingSteps: normalizeList(payload.troubleshootingSteps || payload.steps || '按设备规程进行检查'),
      solutions: normalizeList(payload.solutions || '形成处理记录并复测确认'),
      relatedEquipment: normalizeList(payload.relatedEquipment),
      relatedOrders: normalizeList(payload.relatedOrders),
      sourceType: 'LOCAL_ADDED',
      createdAt: payload.createdAt || now,
      updatedAt: now
    };
  }

  function getItems() {
    return items.concat(readLocalItems());
  }

  function addItem(payload) {
    const created = normalizeKnowledgeItem(payload);
    const rows = readLocalItems();
    rows.unshift(created);
    writeLocalItems(rows.slice(0, 100));
    window.KnowledgeBaseData.items = getItems();
    window.dispatchEvent(new CustomEvent('aifix:knowledge-added', { detail: created }));
    return created;
  }

  window.KnowledgeBaseData = {
    items: getItems(),
    baseItems: items,
    getItems,
    addItem
  };
})();
