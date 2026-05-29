(function () {
  const STORAGE_KEY = 'aifix:local-knowledge-items';
  const LIBRARY_STORAGE_KEY = 'aifix:knowledge-libraries';
  const defaultLibraries = [
    { id: 'lib-transformer', name: '配电设备知识库', deviceType: '配电设备', desc: '沉淀变压器、配电柜温升和红外点检处置知识。', sourceType: 'SYSTEM' },
    { id: 'lib-switchgear', name: '冷却设备知识库', deviceType: '冷却设备', desc: '管理冷却塔风机、电流异常、噪声和换热效率资料。', sourceType: 'SYSTEM' },
    { id: 'lib-rotating', name: '旋转设备知识库', deviceType: '泵类设备', desc: '覆盖水泵、轴承、联轴器和振动异常处置方案。', sourceType: 'SYSTEM' },
    { id: 'lib-cable', name: '动力与电机知识库', deviceType: '电机设备', desc: '维护空压机、电机启动电流和动力设备诊断记录。', sourceType: 'SYSTEM' },
    { id: 'lib-experience', name: '现场经验知识库', deviceType: '通用设备', desc: '保存员工新增的现场经验、案例和处置记录。', sourceType: 'LOCAL' }
  ];
  const items = [
    {
      id: 'kb-transformer-temp',
      title: '变压器油温升高处置指南',
      category: '配电设备 / 温度异常',
      deviceType: '配电设备',
      faultType: '温度异常',
      riskLevel: 'high',
      keywords: ['变压器', 'T-02', '油温升高', '红外点检', '散热片', '温升告警', '配电设备'],
      phenomenon: '变压器运行中油温较周均值升高，红外点检显示散热片温差扩大，负荷曲线无明显突增。',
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
      relatedEquipment: ['变压器 T-02', '散热片', '温度监测回路'],
      relatedOrders: ['WO-20260528-0019']
    },
    {
      id: 'kb-breaker-refusal',
      title: '配电柜开关温升排查规范',
      category: '配电设备 / 温升异常',
      deviceType: '配电设备',
      faultType: '温升异常',
      riskLevel: 'high',
      keywords: ['配电柜', 'GGD-01', '开关温升', '接线端子', '红外测温', '母排', '紧固'],
      phenomenon: '配电柜分路开关或母排接头红外测温偏高，局部温升高于同柜其他回路，可能伴随轻微异味。',
      causes: [
        '端子压接松动或接触电阻增大。',
        '回路负载接近上限，长期热积累导致温升扩大。',
        '柜内通风不畅或积尘影响散热。',
        '开关触点老化导致局部发热。'
      ],
      troubleshootingSteps: [
        '复测红外温度并记录同柜相邻回路对比值。',
        '核对回路负载电流和开关额定容量。',
        '停电后检查端子压接、母排连接面和触点状态。',
        '清理柜内积尘并确认通风路径。'
      ],
      solutions: [
        '按扭矩要求重新紧固端子和母排连接点。',
        '更换老化开关或触点组件。',
        '处理后带载复测 30 分钟，确认温升回落。'
      ],
      relatedEquipment: ['配电柜 GGD-01', '低压配电柜 MNS-02', '分路开关'],
      relatedOrders: ['WO-20260527-0008', 'WO-20260522-0006']
    },
    {
      id: 'kb-pump-vibration',
      title: '水泵振动异常检修方案',
      category: '旋转设备 / 振动异常',
      deviceType: '泵类设备',
      faultType: '振动异常',
      riskLevel: 'medium',
      keywords: ['泵', '水泵', 'P-101A', '高压水泵', '振动', '振动异常', '轴承', '联轴器', '不对中', '叶轮'],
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
      relatedEquipment: ['高压水泵 P-101A', '冷却水泵 P-02', '循环水泵 P-203B', '联轴器', '轴承座'],
      relatedOrders: ['WO-20260529-0026', 'WO-20260525-0015']
    },
    {
      id: 'kb-cable-insulation',
      title: '冷却塔风机电流偏高处理卡',
      category: '冷却设备 / 电流异常',
      deviceType: '冷却设备',
      faultType: '电流异常',
      riskLevel: 'medium',
      keywords: ['冷却塔', 'CT-202', '风机电流', '运行噪声', '轴承', '皮带', '换热效率'],
      phenomenon: '冷却塔风机运行电流高于额定值，噪声增大，塔体振动略有上升，冷却水出水温度回落变慢。',
      causes: [
        '风机轴承润滑不足或磨损。',
        '皮带张力过紧或偏磨。',
        '填料堵塞导致风机负载升高。',
        '电机绕组或接线端子存在局部发热。'
      ],
      troubleshootingSteps: [
        '记录三相电流、轴承温度和现场噪声位置。',
        '检查皮带张力、轮槽磨损和风机轴承状态。',
        '检查填料堵塞、喷淋均匀性和进风通道。',
        '复核电机接线端子温升。'
      ],
      solutions: [
        '调整或更换皮带，补充轴承润滑脂。',
        '清理填料和进风通道，恢复换热效率。',
        '处理后复测电流和冷却水出水温度。'
      ],
      relatedEquipment: ['冷却塔 CT-202', '风机电机', '皮带轮'],
      relatedOrders: ['WO-20260529-0024']
    },
    {
      id: 'kb-order-wo-20260528-0019',
      title: '工单 WO-20260528-0019 对应知识记录',
      category: '关联工单',
      deviceType: '配电设备',
      faultType: '温度异常',
      riskLevel: 'high',
      keywords: ['WO-20260528-0019', '工单 WO-20260528-0019', '变压器 T-02', '油温异常', '油温升高', '散热片'],
      phenomenon: 'WO-20260528-0019 记录变压器 T-02 油温较周均值升高，红外点检发现散热片温差扩大。',
      causes: [
        '散热片局部换热效率下降。',
        '散热器积尘影响换热效率。',
        '高负荷运行期间温度裕度不足。'
      ],
      troubleshootingSteps: [
        '调取工单 WO-20260528-0019 的温度曲线和处理记录。',
        '复核散热片、油位和温控回路状态。',
        '对照变压器油温升高处置指南复查冷却系统。'
      ],
      solutions: [
        '清理散热片并复核温度采集回路。',
        '建立油温复测记录。',
        '关联查看“变压器油温升高处置指南”。'
      ],
      relatedEquipment: ['变压器 T-02', '散热片'],
      relatedOrders: ['WO-20260528-0019'],
      relatedKnowledgeIds: ['kb-transformer-temp']
    },
    {
      id: 'kb-air-compressor-temp',
      title: '空压机排气温度升高复测流程',
      category: '压缩设备 / 温度异常',
      deviceType: '压缩设备',
      faultType: '温度异常',
      riskLevel: 'medium',
      keywords: ['空压机', 'AC-301', '排气温度', '油位', '滤芯', '复测'],
      phenomenon: '空压机排气温度短时升高，补油或清洁滤芯后仍需确认温度是否稳定回落。',
      causes: ['润滑油位偏低。', '冷却器积尘或换热效率下降。', '进气滤芯堵塞导致负载升高。'],
      troubleshootingSteps: ['记录排气温度趋势和油位。', '检查冷却器、滤芯和风扇。', '补油后低负荷运行并复测 30 分钟。'],
      solutions: ['补充或更换润滑油。', '清洁冷却器和滤芯。', '复测合格后将工单置为待确认。'],
      relatedEquipment: ['空压机 AC-301', '空压机 AC-302'],
      relatedOrders: ['WO-20260528-0021']
    },
    {
      id: 'kb-motor-current',
      title: '电机启动电流冲击诊断流程',
      category: '电机设备 / 启动异常',
      deviceType: '电机设备',
      faultType: '启动异常',
      riskLevel: 'medium',
      keywords: ['输送带电机', 'MOTOR-A03', '启动电流', '保护参数', '软启动'],
      phenomenon: '电机启动瞬间电流冲击偏大，保护装置接近动作阈值，现场需要确认机械负载和电气参数。',
      causes: ['输送带机械负载偏高。', '软启动或保护参数设置不匹配。', '电机轴承阻力增大。'],
      troubleshootingSteps: ['记录启动电流曲线。', '检查输送带空载阻力和轴承状态。', '复核保护参数与电机铭牌。'],
      solutions: ['调整保护参数并保留审批记录。', '排除机械卡滞后复测启动。', '连续三次启动正常后关闭工单。'],
      relatedEquipment: ['输送带电机 A-03'],
      relatedOrders: ['WO-20260527-0012']
    },
    {
      id: 'kb-fan-vibration',
      title: '引风机联轴器偏移与振动超限处理',
      category: '通风设备 / 振动异常',
      deviceType: '通风设备',
      faultType: '振动异常',
      riskLevel: 'high',
      keywords: ['引风机', 'F-110', '联轴器', '振动超限', '对中', '地脚螺栓'],
      phenomenon: '引风机联轴器径向偏移，振动峰值达到报警阈值，机壳有周期性冲击声。',
      causes: ['联轴器对中偏差。', '地脚螺栓松动。', '叶轮积灰导致动平衡下降。'],
      troubleshootingSteps: ['记录水平、垂直、轴向振动值。', '检查联轴器对中和地脚紧固状态。', '检查叶轮积灰与磨损。'],
      solutions: ['重新找正联轴器。', '紧固地脚螺栓并复测振动。', '必要时安排叶轮清灰和动平衡校正。'],
      relatedEquipment: ['引风机 F-110'],
      relatedOrders: ['WO-20260527-0017']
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

  function readLibraries() {
    try {
      const rows = JSON.parse(localStorage.getItem(LIBRARY_STORAGE_KEY) || '[]');
      return Array.isArray(rows) ? rows : [];
    } catch {
      return [];
    }
  }

  function writeLibraries(rows) {
    localStorage.setItem(LIBRARY_STORAGE_KEY, JSON.stringify(rows));
  }

  function getLibraries() {
    const localRows = readLibraries();
    const ids = new Set();
    return defaultLibraries.concat(localRows).filter(item => {
      if (!item || !item.id || ids.has(item.id)) return false;
      ids.add(item.id);
      return true;
    });
  }

  function findLibrary(id) {
    return getLibraries().find(item => String(item.id) === String(id));
  }

  function addLibrary(payload) {
    const now = new Date().toISOString();
    const created = {
      id: payload.id || `lib-local-${Date.now()}`,
      name: String(payload.name || '').trim() || '未命名知识库',
      deviceType: payload.deviceType || '通用设备',
      desc: payload.desc || '由前端新增的本地知识库。',
      owner: payload.owner || '设备管理部',
      sourceType: 'LOCAL',
      createdAt: now,
      updatedAt: now
    };
    const rows = readLibraries().filter(item => String(item.id) !== String(created.id));
    rows.unshift(created);
    writeLibraries(rows.slice(0, 50));
    window.dispatchEvent(new CustomEvent('aifix:knowledge-library-added', { detail: created }));
    return created;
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
    const library = findLibrary(payload.knowledgeBaseId) || findLibrary('lib-experience');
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
      knowledgeBaseId: payload.knowledgeBaseId || library?.id || 'lib-experience',
      knowledgeBaseName: payload.knowledgeBaseName || library?.name || '现场经验知识库',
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
    addItem,
    getLibraries,
    addLibrary
  };
})();
