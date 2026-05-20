(function () {
  const STORAGE_KEYS = {
    workOrders: 'demo-work-orders',
    attachments: 'demo-attachments',
    chatSessions: 'demo-chat-sessions',
    feedback: 'demo-ai-feedback',
    experiences: 'demo-experiences'
  };

  const devices = [
    { id: 'AC-001', name: '1号空压机', model: 'GA75', status: '运行中', area: '动力车间', risk: '中' },
    { id: 'AC-002', name: '2号空压机', model: 'GA90', status: '待检修', area: '动力车间', risk: '高' },
    { id: 'MOTOR-A03', name: '输送带电机 A-03', model: 'YE3-160M', status: '异常', area: '包装产线', risk: '高' },
    { id: 'PUMP-P02', name: '冷却水泵 P-02', model: 'ISG80-160', status: '运行中', area: '冷却站', risk: '中' },
    { id: 'GGD-01', name: '配电柜 GGD-01', model: 'GGD-01', status: '运行中', area: '配电室', risk: '中' },
    { id: 'CNC-06', name: '数控机床 CNC-06', model: 'CNC-06', status: '待点检', area: '机加车间', risk: '低' }
  ];

  const knowledge = [
    {
      id: 'KB-001',
      title: '空压机日常点检规范',
      source: '企业设备检修知识库',
      section: '第 3.2 节',
      summary: '针对空压机振动、温度、润滑状态、排气压力等关键指标进行点检说明。',
      applicableDevices: ['AC-001', 'AC-002']
    },
    {
      id: 'KB-002',
      title: '旋转设备异常振动排查手册',
      source: '设备维护标准文档',
      section: '第 5 章',
      summary: '说明轴承磨损、地脚螺栓松动、联轴器不对中等常见振动原因。',
      applicableDevices: ['AC-001', 'MOTOR-A03', 'PUMP-P02']
    },
    {
      id: 'KB-003',
      title: '空压机高温报警处理流程',
      source: '安全操作规程',
      section: '第 2.4 节',
      summary: '要求在温度异常时优先检查冷却系统、润滑系统和负载状态。',
      applicableDevices: ['AC-001', 'AC-002']
    }
  ];

  const defaultWorkOrder = {
    id: 'WO-20260520-001',
    title: '1号空压机异常振动与排气温度偏高',
    deviceId: 'AC-001',
    deviceName: '1号空压机',
    priority: '紧急',
    status: '处理中',
    description: '设备运行过程中出现明显振动，排气温度持续升高，现场人员已进行初步停机检查。',
    symptoms: ['异常振动', '排气温度偏高', '运行噪声增大'],
    requirement: '请分析可能原因，并给出安全、规范、可执行的检修处理步骤。',
    createdAt: '2026-05-20 09:10'
  };

  const endpoints = {
    listDevices: 'GET /api/devices',
    getDeviceDetail: 'GET /api/devices/{id}',
    listWorkOrders: 'GET /api/work-orders',
    getWorkOrderDetail: 'GET /api/work-orders/{id}',
    createWorkOrder: 'POST /api/work-orders',
    listKnowledge: 'GET /api/knowledge',
    getKnowledgeDetail: 'GET /api/knowledge/{id}',
    searchKnowledge: 'POST /api/knowledge/search',
    sendChatMessage: 'POST /api/chat/messages',
    createAttachmentRecord: 'POST /api/attachments',
    getAttachmentDetail: 'GET /api/attachments/{id}',
    submitAiFeedback: 'POST /api/ai-feedback',
    submitExperience: 'POST /api/experiences'
  };

  function ok(data, message = 'success') {
    return Promise.resolve({ code: 200, message, data });
  }

  function readList(key, fallback) {
    try {
      return JSON.parse(localStorage.getItem(key) || JSON.stringify(fallback));
    } catch {
      return fallback;
    }
  }

  function writeList(key, rows) {
    localStorage.setItem(key, JSON.stringify(rows));
    return rows;
  }

  function listWorkOrders(params = {}) {
    const rows = readList(STORAGE_KEYS.workOrders, [defaultWorkOrder]);
    const keyword = params.keyword ? String(params.keyword) : '';
    const status = params.status ? String(params.status) : '';
    return rows.filter(row => {
      const matchKeyword = !keyword || JSON.stringify(row).includes(keyword);
      const matchStatus = !status || status === '全部' || row.status === status;
      return matchKeyword && matchStatus;
    });
  }

  function buildChatReply(payload) {
    const device = devices.find(item => item.id === payload.deviceId) || devices.find(item => item.name === payload.deviceName) || devices[0];
    const text = payload.message || '';
    const risk = device.risk === '高' || /温度|振动|报警|异常|停机/.test(text) ? '高' : '中';
    const intent = /原因|为什么|根因/.test(text) ? 'cause' : /工单|记录|总结/.test(text) ? 'record' : /风险|危险|停机/.test(text) ? 'risk' : 'steps';
    const replyMap = {
      cause: `结合${device.name}当前状态，优先考虑地脚螺栓松动、联轴器不对中、轴承润滑不足或冷却系统效率下降。建议补充振动值、轴承温度、负载和润滑油状态。`,
      risk: `${device.name}当前按${risk}风险处理。若温度继续上升、振动加剧或出现保护报警，应停止带负荷运行，先做停机隔离和现场复核。`,
      record: `工单记录建议写明设备、故障现象、检测值、已执行动作、处理结论和复测结果。当前设备为${device.name}，型号${device.model}，建议关联知识库条目 KB-001、KB-002、KB-003。`,
      steps: `建议按以下顺序处理：1. 安全确认，停机断电挂牌；2. 现象复核，记录振动、温度和报警；3. 检查地脚螺栓、联轴器和轴承；4. 检查润滑油、油路和过滤器；5. 检查冷却器、风道和风扇；6. 处理后低负载试运行并补充工单记录。`
    };
    return {
      id: `MSG-${Date.now()}`,
      role: 'assistant',
      content: replyMap[intent],
      intent,
      riskLevel: risk,
      references: knowledge,
      createdAt: new Date().toISOString()
    };
  }

  const MaintenanceApi = {
    endpoints,

    listDevices() {
      return ok(devices);
    },

    getDeviceDetail(id) {
      return ok(devices.find(item => item.id === id) || devices[0]);
    },

    listWorkOrders(params) {
      return ok(listWorkOrders(params));
    },

    getWorkOrderDetail(id) {
      return ok(listWorkOrders().find(item => item.id === id) || defaultWorkOrder);
    },

    createWorkOrder(payload) {
      const rows = listWorkOrders();
      const created = {
        id: payload.id || `WO-${Date.now()}`,
        title: payload.title || payload.description || '现场新增工单',
        deviceId: payload.deviceId || 'AC-001',
        deviceName: payload.deviceName || '1号空压机',
        priority: payload.priority || '普通',
        status: payload.status || '处理中',
        description: payload.description || '',
        symptoms: payload.symptoms || [],
        createdAt: new Date().toLocaleString('zh-CN')
      };
      rows.unshift(created);
      writeList(STORAGE_KEYS.workOrders, rows.slice(0, 50));
      return ok(created, 'created');
    },

    listKnowledge(params = {}) {
      const keyword = params.keyword ? String(params.keyword) : '';
      return ok(keyword ? knowledge.filter(item => JSON.stringify(item).includes(keyword)) : knowledge);
    },

    getKnowledgeDetail(id) {
      return ok(knowledge.find(item => item.id === id) || knowledge[0]);
    },

    searchKnowledge(payload = {}) {
      const keyword = payload.keyword || payload.text || payload.deviceModel || '';
      const rows = knowledge.map((item, index) => ({
        ...item,
        matchScore: 0.96 - index * 0.08,
        matchType: index === 0 ? '精准语义匹配' : index === 1 ? '跨模态相似案例' : '推荐作业流程',
        query: keyword
      }));
      return ok(rows);
    },

    sendChatMessage(payload) {
      const sessions = readList(STORAGE_KEYS.chatSessions, []);
      const reply = buildChatReply(payload || {});
      const record = {
        id: `CHAT-${Date.now()}`,
        deviceId: payload?.deviceId || 'AC-001',
        userMessage: payload?.message || '',
        assistantMessage: reply,
        createdAt: new Date().toISOString()
      };
      sessions.unshift(record);
      writeList(STORAGE_KEYS.chatSessions, sessions.slice(0, 100));
      return ok(reply);
    },

    createAttachmentRecord(fileLike) {
      const rows = readList(STORAGE_KEYS.attachments, []);
      const created = {
        id: fileLike.id || `ATT-${Date.now()}`,
        name: fileLike.name || 'local-file',
        type: fileLike.type || '未知类型',
        size: fileLike.size || 0,
        status: '已选择',
        selectedAt: new Date().toLocaleString('zh-CN')
      };
      rows.unshift(created);
      writeList(STORAGE_KEYS.attachments, rows.slice(0, 100));
      return ok(created, 'created');
    },

    getAttachmentDetail(id) {
      const rows = readList(STORAGE_KEYS.attachments, []);
      return ok(rows.find(item => item.id === id) || rows[0] || { id, name: 'local-file', type: '未知类型', size: 0, status: '已选择' });
    },

    submitAiFeedback(payload) {
      const rows = readList(STORAGE_KEYS.feedback, []);
      const created = {
        id: `FB-${Date.now()}`,
        messageId: payload.messageId,
        type: payload.type,
        reasons: payload.reasons || [],
        createdAt: new Date().toISOString()
      };
      rows.unshift(created);
      writeList(STORAGE_KEYS.feedback, rows.slice(0, 100));
      return ok(created, 'submitted');
    },

    submitExperience(payload) {
      const rows = readList(STORAGE_KEYS.experiences, []);
      const created = {
        id: `EXP-${Date.now()}`,
        ...payload,
        status: '待审核',
        createdAt: new Date().toLocaleString('zh-CN')
      };
      rows.unshift(created);
      writeList(STORAGE_KEYS.experiences, rows.slice(0, 100));
      return ok(created, 'submitted');
    }
  };

  window.MaintenanceApi = MaintenanceApi;
})();
