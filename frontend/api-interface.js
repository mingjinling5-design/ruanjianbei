(function () {
  const STORAGE_KEYS = {
    workOrders: 'demo-work-orders',
    attachments: 'demo-attachments',
    chatSessions: 'demo-chat-sessions',
    feedback: 'demo-ai-feedback',
    experiences: 'demo-experiences'
  };

  const devices = [
    { id: 'P-101A', name: '高压水泵 P-101A', model: 'ISG125-250', status: '异常', area: '循环水系统一区', risk: '高' },
    { id: 'CT-202', name: '冷却塔 CT-202', model: 'CT-500', status: '检修中', area: '冷却站', risk: '高' },
    { id: 'AC-301', name: '空压机 AC-301', model: 'GA75', status: '运行中', area: '动力车间', risk: '中' },
    { id: 'MOTOR-A03', name: '输送带电机 A-03', model: 'YE3-160M', status: '异常', area: '包装产线', risk: '高' },
    { id: 'P-02', name: '冷却水泵 P-02', model: 'ISG80-160', status: '运行中', area: '冷却站', risk: '中' },
    { id: 'GGD-01', name: '配电柜 GGD-01', model: 'GGD-01', status: '运行中', area: '配电室', risk: '中' },
    { id: 'CNC-06', name: '数控机床 CNC-06', model: 'CNC-06', status: '待点检', area: '机加车间', risk: '低' }
  ];

  const knowledge = [
    {
      id: 'KB-001',
      title: '旋转设备异常振动排查手册',
      source: '企业设备检修知识库',
      section: '第 3.2 节',
      summary: '针对水泵、风机、电机的振动、轴承温度、联轴器对中和润滑状态进行排查说明。',
      applicableDevices: ['P-101A', 'P-02', 'MOTOR-A03']
    },
    {
      id: 'KB-002',
      title: '旋转设备异常振动排查手册',
      source: '设备维护标准文档',
      section: '第 5 章',
      summary: '说明轴承磨损、地脚螺栓松动、联轴器不对中等常见振动原因。',
      applicableDevices: ['P-101A', 'MOTOR-A03', 'P-02']
    },
    {
      id: 'KB-003',
      title: '空压机高温报警处理流程',
      source: '安全操作规程',
      section: '第 2.4 节',
      summary: '要求在温度异常时优先检查冷却系统、润滑系统和负载状态。',
      applicableDevices: ['AC-301']
    }
  ];

  const defaultWorkOrder = {
    id: 'WO-20260529-0026',
    title: '高压水泵 P-101A 轴承振动异常',
    deviceId: 'P-101A',
    deviceName: '高压水泵 P-101A',
    priority: '紧急',
    status: '待处理',
    description: '设备运行过程中轴承振动值连续 2 小时超限，驱动端温度升至 82℃，需要优先安排现场复核。',
    symptoms: ['轴承振动超限', '驱动端温度偏高', '运行噪声增大'],
    requirement: '请分析可能原因，并给出安全、规范、可执行的检修处理步骤。',
    createdAt: '2026-05-29 08:42'
  };

  const endpointGroups = {
    auth: {
      login: 'POST /api/auth/login',
      register: 'POST /api/auth/register',
      resetPassword: 'POST /api/auth/reset-password',
      logout: 'POST /api/auth/logout',
      currentUser: 'GET /api/auth/me'
    },
    dashboard: {
      getDashboard: 'GET /api/dashboard',
      getAdminOverview: 'GET /api/admin/overview',
      getUserOverview: 'GET /api/user/overview',
      getChartData: 'GET /api/dashboard/charts'
    },
    workOrders: {
      listWorkOrders: 'GET /api/work-orders',
      listMyWorkOrders: 'GET /api/work-orders/my',
      getWorkOrderDetail: 'GET /api/work-orders/{id}',
      createWorkOrder: 'POST /api/work-orders',
      updateWorkOrder: 'PUT /api/work-orders/{id}',
      closeWorkOrder: 'POST /api/work-orders/{id}/close',
      generateWorkOrderSummary: 'POST /api/work-orders/summary',
      submitSmartWorkOrder: 'POST /api/work-orders/smart-submit'
    },
    knowledge: {
      listKnowledge: 'GET /api/knowledge',
      getKnowledgeDetail: 'GET /api/knowledge/{id}',
      searchKnowledge: 'POST /api/knowledge/search',
      listKnowledgeLibraries: 'GET /api/knowledge/libraries',
      createKnowledgeLibrary: 'POST /api/knowledge/libraries',
      updateKnowledgeLibrary: 'PUT /api/knowledge/libraries/{id}',
      createKnowledgeItem: 'POST /api/knowledge/items',
      updateKnowledgeItem: 'PUT /api/knowledge/items/{id}',
      deleteKnowledgeItem: 'DELETE /api/knowledge/items/{id}',
      uploadKnowledgeDocument: 'POST /api/knowledge/documents',
      getKnowledgeDocumentViewer: 'GET /api/knowledge/documents/{id}/viewer',
      getKnowledgeDocumentFile: 'GET /api/knowledge/documents/{id}/file'
    },
    ai: {
      sendChatMessage: 'POST /api/ai/chat',
      streamChat: 'POST /api/ai/chat',
      submitAiFeedback: 'POST /api/ai/feedback',
      recognizeImage: 'POST /api/ai/image-recognition'
    },
    search: {
      multimodalSearch: 'POST /api/search/multimodal',
      generateGuideFromSearch: 'POST /api/workflow/generate-guide'
    },
    workflow: {
      getRepairSteps: 'GET /api/workflow/repair-steps',
      generateGuideFromSearch: 'POST /api/workflow/generate-guide'
    },
    devices: {
      listDevices: 'GET /api/devices',
      getDeviceDetail: 'GET /api/devices/{id}',
      createDevice: 'POST /api/devices',
      updateDevice: 'PUT /api/devices/{id}',
      listEquipmentModels: 'GET /api/equipment/models',
      getDeviceHealth: 'GET /api/devices/{id}/health'
    },
    attachments: {
      createAttachmentRecord: 'POST /api/attachments',
      getAttachmentDetail: 'GET /api/attachments/{id}',
      uploadAttachment: 'POST /api/attachments/upload',
      deleteAttachment: 'DELETE /api/attachments/{id}'
    },
    experiences: {
      submitExperience: 'POST /api/experiences',
      listExperienceSubmissions: 'GET /api/experiences',
      approveExperience: 'POST /api/experiences/{id}/approve',
      rejectExperience: 'POST /api/experiences/{id}/reject'
    },
    admin: {
      listUsers: 'GET /api/users',
      updateUserStatus: 'PATCH /api/users/{id}/status',
      listAdminLogs: 'GET /api/admin/logs',
      createAdminLog: 'POST /api/admin/logs',
      exportData: 'POST /api/admin/export'
    },
    notifications: {
      listNotifications: 'GET /api/notifications',
      markNotificationRead: 'POST /api/notifications/{id}/read'
    },
    agent: {
      createAgentRun: 'POST /api/agent/work-orders/draft',
      streamAgentRun: 'POST /api/agent/work-orders/draft/stream',
      getAgentRun: 'GET /api/agent/runs/{runId}',
      streamAgentRunById: 'GET /api/agent/runs/{runId}/stream',
      listPendingConfirmations: 'GET /api/agent/tool-confirmations/pending',
      confirmTool: 'POST /api/agent/tool-confirmations/{confirmationId}/confirm',
      rejectTool: 'POST /api/agent/tool-confirmations/{confirmationId}/reject'
    }
  };

  const endpoints = Object.fromEntries(
    Object.values(endpointGroups).flatMap(group => Object.entries(group))
  );

  function ok(data, message = 'success') {
    return Promise.resolve({ code: 200, message, data });
  }

  const API_BASE_URL = (window.AIFIX_API_BASE_URL || '/api').replace(/\/$/, '');
  const AUTH_TOKEN_KEY = 'token';
  const CHAT_ENDPOINT = '/ai/chat';
  const DEMO_LOGIN = { username: 'worker', password: '123456' };

  function apiUrl(path) {
    return API_BASE_URL + (path.startsWith('/') ? path : `/${path}`);
  }

  function routeDefinition(key) {
    if (typeof key === 'object' && key) return key;
    for (const group of Object.values(endpointGroups)) {
      if (group[key]) {
        const [method, path] = group[key].split(' ');
        return { method, path };
      }
    }
    throw new Error(`未预留接口：${key}`);
  }

  function fillPath(path, params = {}) {
    return path.replace(/\{([^}]+)\}/g, (_, name) => encodeURIComponent(params[name] ?? ''));
  }

  function queryString(params = {}) {
    const search = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value === undefined || value === null || value === '') return;
      search.append(key, String(value));
    });
    const value = search.toString();
    return value ? `?${value}` : '';
  }

  function mockReserved(name, data = {}, message = 'reserved') {
    return ok({
      reserved: true,
      endpoint: endpoints[name] || name,
      request: data
    }, message);
  }

  function authToken() {
    return localStorage.getItem(AUTH_TOKEN_KEY) || localStorage.getItem('aifix-token') || '';
  }

  function saveAuthToken(payload) {
    const data = payload && payload.data && typeof payload.data === 'object' ? payload.data : payload;
    const token = data && data.token ? String(data.token) : '';
    if (!token) throw new Error('后端登录成功但未返回 token');
    localStorage.setItem(AUTH_TOKEN_KEY, token);
    if (data.username) localStorage.setItem('username', String(data.username));
    if (data.role) localStorage.setItem('role', String(data.role));
    return token;
  }

  function clearAuthToken() {
    localStorage.removeItem(AUTH_TOKEN_KEY);
    localStorage.removeItem('aifix-token');
  }

  async function ensureAuthToken() {
    const existing = authToken();
    if (existing) return existing;
    const response = await fetch(apiUrl('/auth/login'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(DEMO_LOGIN)
    });
    const payload = await response.json().catch(() => null);
    if (!response.ok) {
      throw new Error((payload && payload.message) || `登录失败：HTTP ${response.status}`);
    }
    if (payload && Number(payload.code) !== 200) {
      throw new Error(payload.message || '登录失败');
    }
    return saveAuthToken(payload);
  }

  function parsePayload(value) {
    try {
      return JSON.parse(value);
    } catch {
      return value;
    }
  }

  function unwrapPayload(payload) {
    if (payload && typeof payload === 'object' && 'code' in payload) {
      if (Number(payload.code) !== 200) {
        throw new Error(payload.message || '接口请求失败');
      }
      return payload.data || payload;
    }
    return payload;
  }

  function toApiResponse(data, message = 'success') {
    return { code: 200, message, data };
  }

  async function fetchJson(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    const skipAuth = options.skipAuth === true || /^\/?auth\//.test(String(path || ''));
    const token = authToken() || (skipAuth ? '' : await ensureAuthToken());
    if (token) headers.Authorization = `Bearer ${token}`;
    const response = await fetch(apiUrl(path), { ...options, headers });
    const payload = await response.json().catch(() => null);
    if (!response.ok) {
      if (response.status === 401 && !skipAuth && !options.__retriedAuth) {
        clearAuthToken();
        const freshToken = await ensureAuthToken();
        return fetchJson(path, { ...options, __retriedAuth: true, headers: { ...(options.headers || {}), Authorization: `Bearer ${freshToken}` } });
      }
      if (response.status === 401) clearAuthToken();
      throw new Error((payload && payload.message) || `接口请求失败：HTTP ${response.status}`);
    }
    return unwrapPayload(payload);
  }

  async function requestEndpoint(name, options = {}) {
    const route = routeDefinition(name);
    const method = String(options.method || route.method || 'GET').toUpperCase();
    const params = options.params || {};
    const pathParams = options.pathParams || {};
    const body = options.body ?? options.data ?? {};
    const path = fillPath(route.path.replace(/^\/api/, ''), pathParams);
    const url = method === 'GET' ? `${path}${queryString(params)}` : path;
    if (options.mockOnly || window.AIFIX_USE_MOCK_API === true) {
      return mockReserved(name, { params, pathParams, body });
    }
    try {
      if (method === 'GET') return toApiResponse(await fetchJson(url));
      const headers = body instanceof FormData ? {} : { 'Content-Type': 'application/json' };
      const payload = body instanceof FormData ? body : JSON.stringify(body);
      return toApiResponse(await fetchJson(url, { method, headers, body: payload }));
    } catch (error) {
      console.warn(`[MaintenanceApi] ${name} fallback:`, error);
      return mockReserved(name, { params, pathParams, body }, 'fallback-reserved');
    }
  }

  function nextSseSeparator(buffer) {
    const lf = buffer.indexOf('\n\n');
    const crlf = buffer.indexOf('\r\n\r\n');
    if (lf === -1) return crlf;
    if (crlf === -1) return lf;
    return Math.min(lf, crlf);
  }

  function sseSeparatorLength(buffer, index) {
    return buffer.slice(index, index + 4) === '\r\n\r\n' ? 4 : 2;
  }

  function parseSseBlock(block) {
    let event = 'message';
    const data = [];
    block.split(/\r?\n/).forEach(line => {
      if (line.startsWith('event:')) event = line.slice('event:'.length).trim();
      if (line.startsWith('data:')) data.push(line.slice('data:'.length).trimStart());
    });
    return { event, data: data.join('\n') };
  }

  function normalizeSseData(data, eventName) {
    const payload = unwrapPayload(parsePayload(data));
    const record = payload && typeof payload === 'object' ? payload : { content: String(payload || '') };
    const nested = record.data && typeof record.data === 'object' ? record.data : record;
    return { payload, record: nested, type: nested.type || eventName };
  }

  function buildPrompt(payload) {
    return [
      payload.deviceName ? `设备名称：${payload.deviceName}` : '',
      payload.deviceModel ? `设备型号：${payload.deviceModel}` : '',
      payload.deviceStatus ? `设备状态：${payload.deviceStatus}` : '',
      payload.deviceArea ? `所在区域：${payload.deviceArea}` : '',
      payload.attachments && payload.attachments.length ? `附件：${payload.attachments.map(item => item.name || item).join('、')}` : '',
      payload.message ? `用户问题：${payload.message}` : ''
    ].filter(Boolean).join('\n');
  }

  async function streamChat(payload = {}, handlers = {}) {
    const token = await ensureAuthToken();
    const response = await fetch(apiUrl(CHAT_ENDPOINT), {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json',
        'Accept': 'text/event-stream'
      },
      body: JSON.stringify({
        conversationId: payload.conversationId || localStorage.getItem('demo-chat-conversation-id') || undefined,
        prompt: buildPrompt(payload) || payload.message || '请结合当前设备故障给出检修建议。'
      })
    });

    const contentType = response.headers.get('content-type') || '';
    if (!response.ok || !response.body || !contentType.includes('text/event-stream')) {
      const text = await response.text();
      const data = text ? parsePayload(text) : null;
      if (response.status === 401) clearAuthToken();
      unwrapPayload(data);
      throw new Error(text || `聊天接口请求失败：HTTP ${response.status}`);
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let answer = '';
    let conversationId = payload.conversationId || localStorage.getItem('demo-chat-conversation-id') || '';
    let messageId = '';

    function consume(block) {
      const item = parseSseBlock(block);
      if (!item.data) return;
      if (item.event === 'session') {
        const data = normalizeSseData(item.data, item.event).record;
        conversationId = data.conversationId || conversationId;
        messageId = data.messageId || messageId;
        if (conversationId) localStorage.setItem('demo-chat-conversation-id', conversationId);
        if (handlers.onSession) handlers.onSession(data);
        return;
      }
      if (item.event === 'done') {
        const data = normalizeSseData(item.data, item.event).record;
        conversationId = data.conversationId || conversationId;
        messageId = data.messageId || messageId;
        if (data.answer) answer = data.answer;
        if (conversationId) localStorage.setItem('demo-chat-conversation-id', conversationId);
        if (handlers.onDone) handlers.onDone(data);
        return;
      }
      if (item.event === 'error') {
        const data = normalizeSseData(item.data, item.event).record;
        throw new Error(data.error || data.message || '聊天流返回错误');
      }
      const data = normalizeSseData(item.data, item.event).record;
      const delta = data.content || data.delta || (typeof data === 'string' ? data : '');
      if (delta) {
        answer += delta;
        if (handlers.onDelta) handlers.onDelta(delta, data);
      }
    }

    while (true) {
      const result = await reader.read();
      if (result.done) break;
      buffer += decoder.decode(result.value, { stream: true });
      let separator = nextSseSeparator(buffer);
      while (separator !== -1) {
        const block = buffer.slice(0, separator).trim();
        buffer = buffer.slice(separator + sseSeparatorLength(buffer, separator));
        if (block) consume(block);
        separator = nextSseSeparator(buffer);
      }
    }

    buffer += decoder.decode();
    if (buffer.trim()) consume(buffer.trim());
    return { id: messageId || `MSG-${Date.now()}`, role: 'assistant', content: answer, conversationId, references: [], createdAt: new Date().toISOString() };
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
    endpointGroups,

    getEndpoint(name) {
      return endpoints[name] || '';
    },

    requestEndpoint,

    login(payload) {
      return requestEndpoint('login', { data: payload });
    },

    register(payload) {
      return requestEndpoint('register', { data: payload });
    },

    resetPassword(payload) {
      return requestEndpoint('resetPassword', { data: payload });
    },

    logout() {
      clearAuthToken();
      localStorage.removeItem('username');
      localStorage.removeItem('role');
      return requestEndpoint('logout', { mockOnly: true });
    },

    async ensureAuthToken() {
      return await ensureAuthToken();
    },

    getCurrentUser() {
      return ok({
        username: localStorage.getItem('username') || '系统用户',
        role: localStorage.getItem('role') || 'user',
        token: authToken()
      });
    },

    getDashboard(params = {}) {
      return requestEndpoint('getDashboard', { params });
    },

    getAdminOverview(params = {}) {
      return requestEndpoint('getAdminOverview', { params });
    },

    getUserOverview(params = {}) {
      return requestEndpoint('getUserOverview', { params });
    },

    getChartData(params = {}) {
      return ok(window.MaintenanceChartData || {}, 'reserved');
    },

    async listDevices() {
      try {
        const rows = await fetchJson('/devices');
        return toApiResponse(Array.isArray(rows) ? rows : []);
      } catch (error) {
        console.warn('[MaintenanceApi] listDevices fallback:', error);
        return ok(devices);
      }
    },

    getDevices() {
      return this.listDevices();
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

    listMyWorkOrders(params) {
      return this.listWorkOrders(params);
    },

    updateWorkOrder(id, payload) {
      const rows = listWorkOrders();
      const index = rows.findIndex(item => String(item.id) === String(id));
      if (index >= 0) rows[index] = { ...rows[index], ...payload, id: rows[index].id };
      writeList(STORAGE_KEYS.workOrders, rows);
      return ok(index >= 0 ? rows[index] : { id, ...payload }, 'updated');
    },

    closeWorkOrder(id, payload = {}) {
      return this.updateWorkOrder(id, { ...payload, status: '已关闭', closedAt: payload.closedAt || new Date().toLocaleString('zh-CN') });
    },

    generateWorkOrderSummary(payload = {}) {
      return requestEndpoint('generateWorkOrderSummary', { data: payload, mockOnly: true });
    },

    submitSmartWorkOrder(payload = {}) {
      return requestEndpoint('submitSmartWorkOrder', { data: payload, mockOnly: true });
    },

    async listKnowledge(params = {}) {
      const keyword = params.keyword ? String(params.keyword) : '';
      try {
        const query = keyword ? `?keyword=${encodeURIComponent(keyword)}` : '';
        const rows = await fetchJson(`/knowledge${query}`);
        return toApiResponse(Array.isArray(rows) ? rows : []);
      } catch (error) {
        console.warn('[MaintenanceApi] listKnowledge fallback:', error);
        return ok(keyword ? knowledge.filter(item => JSON.stringify(item).includes(keyword)) : knowledge);
      }
    },

    getKnowledgeList(params = {}) {
      return this.listKnowledge(params);
    },

    async getKnowledgeDetail(id) {
      try {
        const viewer = await fetchJson(`/knowledge/documents/${encodeURIComponent(id)}/viewer`);
        return toApiResponse(viewer);
      } catch (error) {
        console.warn('[MaintenanceApi] getKnowledgeDetail fallback:', error);
        return ok(knowledge.find(item => String(item.id) === String(id)) || knowledge[0]);
      }
    },

    async searchKnowledge(payload = {}) {
      const keyword = payload.keyword || payload.text || payload.query || payload.deviceModel || '';
      try {
        if (payload instanceof FormData) {
          const rows = await fetchJson('/knowledge/search', { method: 'POST', body: payload });
          return toApiResponse(rows);
        }
        const body = {
          query: String(keyword || '设备检修'),
          mode: payload.mode || 'hybrid',
          searchTypes: payload.searchTypes || ['vector', 'keyword', 'exact'],
          deviceModel: payload.deviceModel || undefined,
          documentId: payload.documentId || undefined,
          fileType: payload.fileType || undefined,
          sourceType: payload.sourceType || undefined,
          topK: Number(payload.topK || 10),
          withHighlights: payload.withHighlights !== false
        };
        const rows = await fetchJson('/knowledge/search', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(body)
        });
        return toApiResponse(rows);
      } catch (error) {
        console.warn('[MaintenanceApi] searchKnowledge fallback:', error);
        const rows = knowledge.map((item, index) => ({
          ...item,
          matchScore: 0.96 - index * 0.08,
          matchType: index === 0 ? '精准语义匹配' : index === 1 ? '跨模态相似案例' : '推荐作业流程',
          query: keyword
        }));
        return ok(rows);
      }
    },

    async uploadKnowledgeDocument({ title, sourceType, deviceId, file }) {
      const form = new FormData();
      form.append('title', title || (file && file.name) || '知识文档');
      if (sourceType) form.append('sourceType', sourceType);
      if (deviceId) form.append('deviceId', deviceId);
      if (file) form.append('file', file);
      try {
        const token = await ensureAuthToken();
        const response = await fetch(apiUrl('/knowledge/documents'), {
          method: 'POST',
          headers: { Authorization: `Bearer ${token}` },
          body: form
        });
        const payload = await response.json().catch(() => null);
        if (!response.ok) throw new Error((payload && payload.message) || `上传失败：HTTP ${response.status}`);
        return toApiResponse(unwrapPayload(payload), 'uploaded');
      } catch (error) {
        console.warn('[MaintenanceApi] uploadKnowledgeDocument fallback:', error);
        return ok({ id: `LOCAL-${Date.now()}`, title: title || file?.name || '知识文档', status: 'PENDING' }, 'local-uploaded');
      }
    },

    listKnowledgeLibraries() {
      const rows = window.KnowledgeBaseData && typeof window.KnowledgeBaseData.getLibraries === 'function'
        ? window.KnowledgeBaseData.getLibraries()
        : [];
      return ok(rows);
    },

    createKnowledgeLibrary(payload = {}) {
      if (window.KnowledgeBaseData && typeof window.KnowledgeBaseData.addLibrary === 'function') {
        return ok(window.KnowledgeBaseData.addLibrary(payload), 'created');
      }
      return requestEndpoint('createKnowledgeLibrary', { data: payload, mockOnly: true });
    },

    updateKnowledgeLibrary(id, payload = {}) {
      return requestEndpoint('updateKnowledgeLibrary', { pathParams: { id }, data: payload, mockOnly: true });
    },

    createKnowledgeItem(payload = {}) {
      if (window.KnowledgeBaseData && typeof window.KnowledgeBaseData.addItem === 'function') {
        return ok(window.KnowledgeBaseData.addItem(payload), 'created');
      }
      return requestEndpoint('createKnowledgeItem', { data: payload, mockOnly: true });
    },

    updateKnowledgeItem(id, payload = {}) {
      return requestEndpoint('updateKnowledgeItem', { pathParams: { id }, data: payload, mockOnly: true });
    },

    deleteKnowledgeItem(id) {
      return requestEndpoint('deleteKnowledgeItem', { pathParams: { id }, mockOnly: true });
    },

    getKnowledgeDocumentViewer(id) {
      return requestEndpoint('getKnowledgeDocumentViewer', { pathParams: { id } });
    },

    getKnowledgeDocumentFileUrl(id) {
      const route = routeDefinition('getKnowledgeDocumentFile');
      return apiUrl(fillPath(route.path.replace(/^\/api/, ''), { id }));
    },

    multimodalSearch(payload = {}) {
      return requestEndpoint('multimodalSearch', { data: payload });
    },

    recognizeImage(payload = {}) {
      return requestEndpoint('recognizeImage', { data: payload, mockOnly: true });
    },

    getRepairSteps(params = {}) {
      return requestEndpoint('getRepairSteps', { params });
    },

    generateGuideFromSearch(payload = {}) {
      return requestEndpoint('generateGuideFromSearch', { data: payload });
    },

    async sendChatMessage(payload, handlers) {
      const reply = await streamChat(payload || {}, handlers || {});
      const sessions = readList(STORAGE_KEYS.chatSessions, []);
      sessions.unshift({
        id: `CHAT-${Date.now()}`,
        deviceId: payload?.deviceId || 'AC-001',
        userMessage: payload?.message || '',
        assistantMessage: reply,
        createdAt: new Date().toISOString()
      });
      writeList(STORAGE_KEYS.chatSessions, sessions.slice(0, 100));
      return ok(reply);
    },

    chat(payload, handlers) {
      return this.sendChatMessage(payload, handlers);
    },

    streamChat(payload, handlers) {
      return this.sendChatMessage(payload, handlers);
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

    uploadAttachment(payload = {}) {
      return requestEndpoint('uploadAttachment', { data: payload, mockOnly: true });
    },

    deleteAttachment(id) {
      return requestEndpoint('deleteAttachment', { pathParams: { id }, mockOnly: true });
    },

    submitAiFeedback(payload) {
      return requestEndpoint('submitAiFeedback', { data: payload });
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
    },

    listExperienceSubmissions(params = {}) {
      const rows = readList(STORAGE_KEYS.experiences, []);
      const status = params.status ? String(params.status) : '';
      const keyword = params.keyword ? String(params.keyword) : '';
      return ok(rows.filter(item => {
        const matchesStatus = !status || status === '全部' || item.status === status;
        const matchesKeyword = !keyword || JSON.stringify(item).includes(keyword);
        return matchesStatus && matchesKeyword;
      }));
    },

    getExperienceSubmissions(params = {}) {
      return this.listExperienceSubmissions(params);
    },

    approveExperience(id) {
      return requestEndpoint('approveExperience', { pathParams: { id }, mockOnly: true });
    },

    rejectExperience(id) {
      return requestEndpoint('rejectExperience', { pathParams: { id }, mockOnly: true });
    },

    getUsers(params = {}) {
      return requestEndpoint('listUsers', { params });
    },

    updateUserStatus(id, status) {
      return requestEndpoint('updateUserStatus', { pathParams: { id }, data: { status }, mockOnly: true });
    },

    createDevice(payload = {}) {
      return requestEndpoint('createDevice', { data: payload });
    },

    updateDevice(id, payload = {}) {
      return requestEndpoint('updateDevice', { pathParams: { id }, data: payload, mockOnly: true });
    },

    listEquipmentModels(params = {}) {
      return requestEndpoint('listEquipmentModels', { params });
    },

    getEquipmentModels(params = {}) {
      return this.listEquipmentModels(params);
    },

    getDeviceHealth(id, params = {}) {
      return requestEndpoint('getDeviceHealth', { pathParams: { id }, params, mockOnly: true });
    },

    listAdminLogs(params = {}) {
      return requestEndpoint('listAdminLogs', { params, mockOnly: true });
    },

    getAdminLogs(params = {}) {
      return this.listAdminLogs(params);
    },

    createAdminLog(payload = {}) {
      return requestEndpoint('createAdminLog', { data: payload, mockOnly: true });
    },

    exportData(payload = {}) {
      return requestEndpoint('exportData', { data: payload, mockOnly: true });
    },

    listNotifications(params = {}) {
      return requestEndpoint('listNotifications', { params, mockOnly: true });
    },

    getNotifications(params = {}) {
      return this.listNotifications(params);
    },

    markNotificationRead(id) {
      return requestEndpoint('markNotificationRead', { pathParams: { id }, mockOnly: true });
    },

    async startAgentRun(payload = {}, handlers = {}) {
      const token = await ensureAuthToken();
      const response = await fetch(apiUrl('/agent/work-orders/draft/stream'), {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token}`,
          'Content-Type': 'application/json',
          'Accept': 'text/event-stream'
        },
        body: JSON.stringify(payload)
      });

      const contentType = response.headers.get('content-type') || '';
      if (!response.ok || !response.body || !contentType.includes('text/event-stream')) {
        const text = await response.text();
        const data = text ? parsePayload(text) : null;
        if (response.status === 401) clearAuthToken();
        unwrapPayload(data);
        throw new Error(text || `Agent接口请求失败：HTTP ${response.status}`);
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      let runId = '';
      let result = null;

      function consume(block) {
        const item = parseSseBlock(block);
        if (!item.data) return;
        const data = normalizeSseData(item.data, item.event).record;

        if (item.event === 'run') {
          runId = data.runId || runId;
          if (handlers.onRun) handlers.onRun(data);
          return;
        }
        if (item.event === 'step_started') {
          if (handlers.onStepStarted) handlers.onStepStarted(data);
          return;
        }
        if (item.event === 'step_finished') {
          if (handlers.onStepFinished) handlers.onStepFinished(data);
          return;
        }
        if (item.event === 'confirmation_required') {
          if (handlers.onConfirmationRequired) handlers.onConfirmationRequired(data);
          return;
        }
        if (item.event === 'done') {
          result = data;
          if (handlers.onDone) handlers.onDone(data);
          return;
        }
        if (item.event === 'error') {
          throw new Error(data.error || data.message || 'Agent执行失败');
        }
      }

      while (true) {
        const readResult = await reader.read();
        if (readResult.done) break;
        buffer += decoder.decode(readResult.value, { stream: true });
        let separator = nextSseSeparator(buffer);
        while (separator !== -1) {
          const block = buffer.slice(0, separator).trim();
          buffer = buffer.slice(separator + sseSeparatorLength(buffer, separator));
          if (block) consume(block);
          separator = nextSseSeparator(buffer);
        }
      }

      buffer += decoder.decode();
      if (buffer.trim()) consume(buffer.trim());
      return { runId, result };
    },

    getAgentRun(runId) {
      return requestEndpoint('getAgentRun', { pathParams: { runId } });
    },

    listPendingConfirmations(runId) {
      const params = runId ? { runId } : {};
      return requestEndpoint('listPendingConfirmations', { params });
    },

    confirmTool(confirmationId) {
      return requestEndpoint('confirmTool', { pathParams: { confirmationId } });
    },

    rejectTool(confirmationId, reason) {
      return requestEndpoint('rejectTool', { pathParams: { confirmationId }, data: { reason } });
    }
  };

  window.MaintenanceApi = MaintenanceApi;
})();
