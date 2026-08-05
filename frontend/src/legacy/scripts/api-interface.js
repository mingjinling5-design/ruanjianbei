(function () {
  const STORAGE_KEYS = {
    chatSessions: 'aifix-chat-sessions'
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
      listKnowledge: 'GET /api/knowledge/documents',
      getKnowledgeDetail: 'GET /api/knowledge/documents/{id}/viewer',
      searchKnowledge: 'POST /api/knowledge/search',
      listKnowledgeLibraries: 'GET /api/knowledge/libraries',
      createKnowledgeLibrary: 'POST /api/knowledge/libraries',
      updateKnowledgeLibrary: 'PUT /api/knowledge/libraries/{id}',
      createKnowledgeItem: 'POST /api/knowledge/items',
      updateKnowledgeItem: 'PUT /api/knowledge/items/{id}',
      deleteKnowledgeItem: 'DELETE /api/knowledge/items/{id}',
      uploadLocalKnowledgeFile: 'POST /api/knowledge/upload',
      uploadKnowledgeDocument: 'POST /api/knowledge/documents',
      getKnowledgeDocumentViewer: 'GET /api/knowledge/documents/{id}/viewer',
      getKnowledgeDocumentFile: 'GET /api/knowledge/documents/{id}/file',
      getKnowledgeChunkContext: 'GET /api/knowledge/documents/{documentId}/chunks/{chunkId}/context',
      getKnowledgeImage: 'GET /api/knowledge/images/{imageId}',
      getKnowledgeGraph: 'GET /api/knowledge/graph'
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
    sop: {
      getSopTemplate: 'GET /api/sop/template',
      submitSopRecord: 'POST /api/sop/record'
    },
    devices: {
      listDevices: 'GET /api/devices',
      getDeviceDetail: 'GET /api/devices/{id}',
      createDevice: 'POST /api/devices',
      updateDevice: 'PUT /api/devices/{id}',
      deleteDevice: 'DELETE /api/devices/{id}',
      batchDevices: 'POST /api/devices/batch',
      exportDevices: 'GET /api/devices/export',
      getDeviceStatistics: 'GET /api/devices/statistics',
      uploadDeviceAttachment: 'POST /api/devices/{id}/attachments',
      listEquipmentModels: 'GET /api/equipment/models',
      getDeviceHealthOverview: 'GET /api/devices/health/overview',
      getDeviceHealth: 'GET /api/devices/{id}/health',
      getDeviceMeasurements: 'GET /api/devices/{id}/measurements',
      addDeviceMeasurement: 'POST /api/devices/{id}/measurements',
      getDeviceReliability: 'GET /api/devices/{id}/reliability',
      getDeviceBom: 'GET /api/devices/{id}/bom'
    },
    operations: {
      createSafetyPermit: 'POST /api/safety/permits',
      listSafetyPermits: 'GET /api/safety/permits',
      updateSafetyPermit: 'PUT /api/safety/permits/{id}',
      submitSafetyPermit: 'POST /api/safety/permits/{id}/submit',
      closeSafetyPermit: 'POST /api/safety/permits/{id}/close',
      acceptWorkOrder: 'POST /api/work-orders/{id}/accept',
      pauseWorkOrder: 'POST /api/work-orders/{id}/pause',
      resumeWorkOrder: 'POST /api/work-orders/{id}/resume',
      getAssignmentHistory: 'GET /api/work-orders/{id}/assignment-history',
      saveMaintenanceEvent: 'POST /api/work-orders/{id}/maintenance-event',
      listSpareParts: 'GET /api/spare-parts',
      inventoryTransaction: 'POST /api/spare-parts/{id}/transactions',
      inventoryTransactions: 'GET /api/spare-parts/{id}/transactions',
      listPreventivePlans: 'GET /api/preventive-plans',
      evaluateAiTrust: 'POST /api/ai/trust/evaluate',
      getLocalInferenceHealth: 'GET /api/local-inference/health',
      localClassify: 'POST /api/local-inference/classify'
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
      rejectExperience: 'POST /api/experiences/{id}/reject',
      deleteExperience: 'DELETE /api/experiences/{id}'
    },
    admin: {
      listUsers: 'GET /api/users',
      createUser: 'POST /api/admin/users',
      updateUser: 'PATCH /api/admin/users/{id}',
      resetUserPassword: 'POST /api/admin/users/{id}/reset-password',
      updateUserStatus: 'PATCH /api/users/{id}/status',
      listAdminLogs: 'GET /api/admin/logs',
      createAdminLog: 'POST /api/admin/logs',
      exportData: 'POST /api/admin/export',
      listAnnouncements: 'GET /api/admin/announcements',
      createAnnouncement: 'POST /api/admin/announcements',
      updateAnnouncement: 'PUT /api/admin/announcements/{id}',
      publishAnnouncement: 'POST /api/admin/announcements/{id}/publish',
      withdrawAnnouncement: 'POST /api/admin/announcements/{id}/withdraw',
      deleteAnnouncement: 'DELETE /api/admin/announcements/{id}',
      getSystemSettings: 'GET /api/admin/system-settings',
      updateSystemSettings: 'PUT /api/admin/system-settings'
    },
    notifications: {
      listNotifications: 'GET /api/notifications',
      markNotificationRead: 'POST /api/notifications/{id}/read'
    },
    account: {
      getCurrentProfile: 'GET /api/users/me',
      updateCurrentProfile: 'PUT /api/users/me',
      getCurrentAvatar: 'GET /api/users/me/avatar',
      uploadCurrentAvatar: 'POST /api/users/me/avatar',
      changeCurrentPassword: 'POST /api/users/me/password'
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
  const DEV_AUTO_LOGIN_ENABLED = String(window.AIFIX_DEV_AUTO_LOGIN || '').toLowerCase() === 'true';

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

  let devAuthPromise = null;

  function isLocalDevelopment() {
    return ['localhost', '127.0.0.1'].includes(window.location.hostname);
  }

  function expectedDevRole() {
    return /\/admin(?:\/|$)/.test(window.location.pathname) ? 'admin' : 'user';
  }

  async function requestDevAuthToken() {
    const role = expectedDevRole();
    const response = await fetch(apiUrl(`/dev/auth/token?role=${encodeURIComponent(role)}`));
    if (!response.ok) throw new Error('Local development authentication is unavailable');
    return saveAuthToken(await response.json());
  }

  async function ensureAuthToken() {
    const existing = authToken();
    const roleMismatch = isLocalDevelopment() && existing && localStorage.getItem('role') !== expectedDevRole();
    if (existing && !roleMismatch) return existing;
    if (roleMismatch) clearAuthToken();
    if (isLocalDevelopment() && DEV_AUTO_LOGIN_ENABLED) {
      if (!devAuthPromise) {
        devAuthPromise = requestDevAuthToken().finally(() => {
          devAuthPromise = null;
        });
      }
      try {
        return await devAuthPromise;
      } catch {
        // Use the normal login prompt when local development auth is disabled.
      }
    }
    throw new Error('请先登录后再访问系统数据');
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
        throw new Error(errorMessageFromPayload(payload, '接口请求失败'));
      }
      return payload.data || payload;
    }
    return payload;
  }

  function toApiResponse(data, message = 'success') {
    return { code: 200, message, data };
  }

  function formatErrorDetails(details) {
    if (!details) return '';
    if (typeof details === 'string') return details;
    if (Array.isArray(details)) return details.map(formatErrorDetails).filter(Boolean).join('；');
    if (typeof details === 'object') {
      return Object.entries(details)
        .map(([key, value]) => `${key}: ${formatErrorDetails(value)}`)
        .filter(item => !item.endsWith(': '))
        .join('；');
    }
    return String(details);
  }

  function errorMessageFromPayload(payload, fallback) {
    if (!payload || typeof payload !== 'object') return fallback;
    const message = payload.message || payload.error || payload.detail || fallback;
    const details = formatErrorDetails(payload.errors || payload.data?.errors || payload.data?.fieldErrors);
    return details ? `${message}（${details}）` : String(message || fallback);
  }

  async function readResponsePayload(response) {
    const text = await response.text().catch(() => '');
    return text ? parsePayload(text) : null;
  }

  async function fetchJson(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    const skipAuth = options.skipAuth === true || /^\/?auth\//.test(String(path || ''));
    const token = skipAuth ? authToken() : await ensureAuthToken();
    if (token) headers.Authorization = `Bearer ${token}`;
    const response = await fetch(apiUrl(path), { ...options, headers });
    const payload = await readResponsePayload(response);
    if (!response.ok) {
      if (response.status === 401 && !skipAuth && !options.__retriedAuth) {
        clearAuthToken();
        const freshToken = await ensureAuthToken();
        return fetchJson(path, { ...options, __retriedAuth: true, headers: { ...(options.headers || {}), Authorization: `Bearer ${freshToken}` } });
      }
      if (response.status === 401) clearAuthToken();
      throw new Error(errorMessageFromPayload(payload, `接口请求失败：HTTP ${response.status}`));
    }
    return unwrapPayload(payload);
  }

  function fileNameFromContentDisposition(value) {
    const header = String(value || '');
    const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(header);
    if (utf8Match && utf8Match[1]) {
      try {
        return decodeURIComponent(utf8Match[1]);
      } catch {
        return utf8Match[1];
      }
    }
    const quotedMatch = /filename="?([^";]+)"?/i.exec(header);
    return quotedMatch && quotedMatch[1] ? quotedMatch[1] : '';
  }

  async function fetchAuthenticatedFile(path, retried = false) {
    const token = await ensureAuthToken();
    const response = await fetch(apiUrl(path), {
      headers: { Authorization: `Bearer ${token}` }
    });

    if (!response.ok) {
      const payload = await readResponsePayload(response);
      if (response.status === 401 && !retried) {
        clearAuthToken();
        return fetchAuthenticatedFile(path, true);
      }
      if (response.status === 401) clearAuthToken();
      throw new Error(errorMessageFromPayload(payload, `文件请求失败：HTTP ${response.status}`));
    }

    return {
      blob: await response.blob(),
      contentType: response.headers.get('content-type') || '',
      fileName: fileNameFromContentDisposition(response.headers.get('content-disposition'))
    };
  }

  function asPositiveInteger(value) {
    if (typeof value === 'number' && Number.isInteger(value) && value > 0) return value;
    if (typeof value === 'string' && /^\d+$/.test(value.trim())) return Number(value.trim());
    return undefined;
  }

  function requireDeviceId(value) {
    const id = asPositiveInteger(value);
    if (!id) throw new Error('设备标识无效，请从设备台账重新选择设备');
    return id;
  }

  function normalizeLookupValue(value) {
    return String(value || '').trim().toUpperCase();
  }

  function dateOnly(value) {
    if (value === undefined || value === null || value === '') return value;
    return String(value).trim().slice(0, 10);
  }

  function compactObject(object) {
    return Object.fromEntries(
      Object.entries(object).filter(([, value]) => value !== undefined && value !== null)
    );
  }

  function sanitizeDevicePayload(payload = {}, includeStatus = false) {
    if (!payload || typeof payload !== 'object' || payload instanceof FormData) return payload;
    const area = payload.area || payload.region || payload.manufacturer || '';
    const rawRunningStatus = payload.runningStatus || payload.deviceStatus || payload.status || '';
    const runningStatus = String(rawRunningStatus).trim() || (includeStatus ? '' : '运行中');
    const sanitized = compactObject({
      deviceCode: payload.deviceCode || payload.code,
      deviceName: payload.deviceName || payload.name,
      deviceModel: payload.deviceModel || payload.model,
      category: payload.category || payload.type,
      manufacturer: payload.manufacturer || area,
      area,
      department: payload.department || payload.dept,
      runningStatus,
      lastInspectionAt: dateOnly(payload.lastInspectionAt || payload.lastRepair),
      nextMaintenanceAt: dateOnly(payload.nextMaintenanceAt || payload.nextMaintenance),
      description: payload.description
    });
    if (includeStatus && runningStatus) sanitized.status = runningStatus;
    return sanitized;
  }

  function shouldSanitizeDeviceBody(method, path) {
    if (method === 'POST') return path === '/devices';
    if (method === 'PUT' || method === 'PATCH') return /^\/devices\/[^/]+$/.test(path);
    return false;
  }

  let deviceLookupPromise = null;

  async function getDeviceLookupRows() {
    if (!deviceLookupPromise) {
      deviceLookupPromise = fetchJson('/devices').catch(error => {
        deviceLookupPromise = null;
        throw error;
      });
    }
    const rows = await deviceLookupPromise;
    return Array.isArray(rows) ? rows : [];
  }

  async function resolveChatDeviceId(payload = {}) {
    const directId = asPositiveInteger(payload.deviceId);
    if (directId) return directId;

    const candidates = [
      payload.deviceId,
      payload.deviceCode,
      payload.code,
      payload.deviceName,
      payload.deviceModel
    ].map(normalizeLookupValue).filter(Boolean);
    if (!candidates.length) return undefined;

    try {
      const devices = await getDeviceLookupRows();
      const matched = devices.find(device => {
        const values = [
          device.id,
          device.deviceCode,
          device.code,
          device.deviceName,
          device.name,
          device.model,
          device.deviceModel
        ].map(normalizeLookupValue).filter(Boolean);
        return candidates.some(candidate => values.includes(candidate));
      });
      return asPositiveInteger(matched && matched.id);
    } catch (error) {
      console.warn('[MaintenanceApi] device id lookup failed:', error);
      return undefined;
    }
  }

  async function requestEndpoint(name, options = {}) {
    const route = routeDefinition(name);
    const method = String(options.method || route.method || 'GET').toUpperCase();
    const params = options.params || {};
    const pathParams = options.pathParams || {};
    const body = options.body ?? options.data ?? {};
    const path = fillPath(route.path.replace(/^\/api/, ''), pathParams);
    const url = method === 'GET' ? `${path}${queryString(params)}` : path;
    const requestBody = shouldSanitizeDeviceBody(method, path)
      ? sanitizeDevicePayload(body, method !== 'POST')
      : body;
    try {
      if (method === 'GET') return toApiResponse(await fetchJson(url));
      const headers = requestBody instanceof FormData ? {} : { 'Content-Type': 'application/json' };
      const payload = requestBody instanceof FormData ? requestBody : JSON.stringify(requestBody);
      return toApiResponse(await fetchJson(url, { method, headers, body: payload }));
    } catch (error) {
      console.warn(`[MaintenanceApi] ${name} failed:`, error);
      throw error;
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

  /**
   * 从用户消息中提取设备标识符（如 DX-2025、VF-800、RB-410 等）
   */
  function extractDeviceFromMessage(message) {
    if (!message) return '';
    // 匹配常见设备编号格式：字母-数字、字母_数字、纯大写编号
    const match = message.match(/\b([A-Z]{2,}[-_]\d{2,}[A-Z0-9]*)\b/i);
    return match ? match[1].toUpperCase() : '';
  }

  /**
   * 判断用户消息中提到的设备是否与当前选中设备不同
   */
  function isDeviceMismatch(payload) {
    if (!payload.message || !payload.deviceName) return false;
    const mentioned = extractDeviceFromMessage(payload.message);
    if (!mentioned) return false;
    const selectedName = (payload.deviceName || '').toUpperCase();
    const selectedModel = (payload.deviceModel || '').toUpperCase();
    // 如果用户提到的设备标识不在选中设备的名称或型号中，则认为不匹配
    return mentioned !== selectedName && mentioned !== selectedModel
      && !selectedName.includes(mentioned) && !selectedModel.includes(mentioned);
  }

  function buildPrompt(payload) {
    const mismatch = isDeviceMismatch(payload);
    // 当用户消息中提到的设备与选中设备不同时，不注入选中设备的上下文，避免混淆
    const deviceLines = mismatch ? [] : [
      payload.deviceName ? `设备名称：${payload.deviceName}` : '',
      payload.deviceModel ? `设备型号：${payload.deviceModel}` : '',
      payload.deviceStatus ? `设备状态：${payload.deviceStatus}` : '',
      payload.deviceArea ? `所在区域：${payload.deviceArea}` : ''
    ];
    return [
      ...deviceLines,
      payload.attachments && payload.attachments.length ? `附件：${payload.attachments.map(item => item.name || item).join('、')}` : '',
      payload.message ? `用户问题：${payload.message}` : ''
    ].filter(Boolean).join('\n');
  }

  async function streamChat(payload = {}, handlers = {}) {
    const token = await ensureAuthToken();
    const deviceId = await resolveChatDeviceId(payload);
    const response = await fetch(apiUrl(CHAT_ENDPOINT), {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json',
        'Accept': 'text/event-stream'
      },
      body: JSON.stringify({
        conversationId: payload.conversationId || localStorage.getItem('aifix-chat-conversation-id') || undefined,
        prompt: payload.message || buildPrompt(payload) || '请结合当前设备故障给出检修建议。',
        deviceId,
        useKnowledge: payload.useKnowledge !== false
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
    let conversationId = payload.conversationId || localStorage.getItem('aifix-chat-conversation-id') || '';
    let messageId = '';
    const references = [];
    const images = [];

    function mergeById(target, incoming, idKey) {
      (Array.isArray(incoming) ? incoming : []).forEach(item => {
        const key = item && (item[idKey] || item.id || item.title || item.content);
        const index = target.findIndex(row => String(row && (row[idKey] || row.id || row.title || row.content)) === String(key));
        if (index === -1) target.push(item);
        else target[index] = Object.assign({}, target[index], item);
      });
    }

    function consume(block) {
      const item = parseSseBlock(block);
      if (!item.data) return;
      if (item.event === 'session') {
        const data = normalizeSseData(item.data, item.event).record;
        conversationId = data.conversationId || conversationId;
        messageId = data.messageId || messageId;
        mergeById(references, data.references, 'chunkId');
        mergeById(images, data.images, 'imageId');
        data.references = references.slice();
        data.images = images.slice();
        if (conversationId) localStorage.setItem('aifix-chat-conversation-id', conversationId);
        if (handlers.onSession) handlers.onSession(data);
        return;
      }
      if (item.event === 'done') {
        const data = normalizeSseData(item.data, item.event).record;
        conversationId = data.conversationId || conversationId;
        messageId = data.messageId || messageId;
        if (data.answer) answer = data.answer;
        mergeById(references, data.references, 'chunkId');
        mergeById(images, data.images, 'imageId');
        data.references = references.slice();
        data.images = images.slice();
        if (conversationId) localStorage.setItem('aifix-chat-conversation-id', conversationId);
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
    return { id: messageId || `MSG-${Date.now()}`, role: 'assistant', content: answer, conversationId, references, images, createdAt: new Date().toISOString() };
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

  const MaintenanceApi = {
    endpoints,
    endpointGroups,

    getEndpoint(name) {
      return endpoints[name] || '';
    },

    requestEndpoint,

    async login(payload) {
      const response = await requestEndpoint('login', { data: payload });
      saveAuthToken(response);
      return response;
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
      return requestEndpoint('logout');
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
      return requestEndpoint('getChartData', { params });
    },

    async listDevices(params = {}) {
      return requestEndpoint('listDevices', { params });
    },

    getDevices() {
      return this.listDevices();
    },

    getDeviceDetail(id) {
      return requestEndpoint('getDeviceDetail', { pathParams: { id: requireDeviceId(id) } });
    },

    listWorkOrders(params = {}) {
      return requestEndpoint('listWorkOrders', { params });
    },

    getWorkOrderDetail(id) {
      return requestEndpoint('getWorkOrderDetail', { pathParams: { id } });
    },

    createWorkOrder(payload = {}) {
      return requestEndpoint('createWorkOrder', { data: payload });
    },

    listMyWorkOrders(params = {}) {
      return requestEndpoint('listMyWorkOrders', { params });
    },

    updateWorkOrder(id, payload) {
      return requestEndpoint('updateWorkOrder', { pathParams: { id }, data: payload });
    },

    closeWorkOrder(id, payload = {}) {
      return requestEndpoint('closeWorkOrder', { pathParams: { id }, data: payload });
    },

    generateWorkOrderSummary(payload = {}) {
      return requestEndpoint('generateWorkOrderSummary', { data: payload });
    },

    submitSmartWorkOrder(payload = {}) {
      return requestEndpoint('submitSmartWorkOrder', { data: payload });
    },

    async listKnowledge(params = {}) {
      const query = Object.keys(params || {}).length ? params : { reviewStatus: 'APPROVED' };
      return requestEndpoint({ method: 'GET', path: '/api/knowledge/documents' }, { params: query });
    },

    getKnowledgeList(params = {}) {
      return this.listKnowledge(params);
    },

    async getKnowledgeDetail(id) {
      return requestEndpoint('getKnowledgeDetail', { pathParams: { id } });
    },

    getKnowledgeGraph(params = {}) {
      return requestEndpoint('getKnowledgeGraph', { params });
    },

    async searchKnowledge(payload = {}) {
      const keyword = payload.keyword || payload.text || payload.query || payload.deviceModel || '';
      if (payload instanceof FormData) {
        return toApiResponse(await fetchJson('/knowledge/search', { method: 'POST', body: payload }));
      }
      const body = {
        query: String(keyword || ''),
        mode: payload.mode || 'hybrid',
        searchTypes: payload.searchTypes || ['vector', 'keyword', 'exact'],
        deviceModel: payload.deviceModel || undefined,
        documentId: payload.documentId || undefined,
        fileType: payload.fileType || undefined,
        sourceType: payload.sourceType || undefined,
        topK: Number(payload.topK || 10),
        withHighlights: payload.withHighlights !== false
      };
      return toApiResponse(await fetchJson('/knowledge/search', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body)
      }));
    },

    async uploadKnowledgeDocument({ title, sourceType, deviceId, file }) {
      const form = new FormData();
      form.append('title', title || (file && file.name) || '知识文档');
      if (sourceType) form.append('sourceType', sourceType);
      if (deviceId) form.append('deviceId', deviceId);
      if (file) form.append('file', file);
      const token = await ensureAuthToken();
      const response = await fetch(apiUrl('/knowledge/documents'), {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
        body: form
      });
      const payload = await response.json().catch(() => null);
      if (!response.ok) throw new Error((payload && payload.message) || `上传失败：HTTP ${response.status}`);
      return toApiResponse(unwrapPayload(payload), 'uploaded');
    },

    async uploadLocalKnowledgeFile({ title, deviceId, file }) {
      const form = new FormData();
      if (title) form.append('title', title);
      if (deviceId) form.append('deviceId', deviceId);
      if (file) form.append('file', file);
      return requestEndpoint('uploadLocalKnowledgeFile', { data: form });
    },

    listKnowledgeLibraries() {
      return requestEndpoint('listKnowledgeLibraries');
    },

    createKnowledgeLibrary(payload = {}) {
      return requestEndpoint('createKnowledgeLibrary', { data: payload });
    },

    updateKnowledgeLibrary(id, payload = {}) {
      return requestEndpoint('updateKnowledgeLibrary', { pathParams: { id }, data: payload });
    },

    createKnowledgeItem(payload = {}) {
      return requestEndpoint('createKnowledgeItem', { data: payload });
    },

    updateKnowledgeItem(id, payload = {}) {
      return requestEndpoint('updateKnowledgeItem', { pathParams: { id }, data: payload });
    },

    deleteKnowledgeItem(id) {
      return requestEndpoint('deleteKnowledgeItem', { pathParams: { id } });
    },

    getKnowledgeDocumentViewer(id) {
      return requestEndpoint('getKnowledgeDocumentViewer', { pathParams: { id } });
    },

    getKnowledgeChunkContext(documentId, chunkId, params = {}) {
      return requestEndpoint('getKnowledgeChunkContext', { pathParams: { documentId, chunkId }, params });
    },

    getKnowledgeImage(imageId) {
      return requestEndpoint('getKnowledgeImage', { pathParams: { imageId } });
    },

    getKnowledgeDocumentFileUrl(id) {
      const route = routeDefinition('getKnowledgeDocumentFile');
      return apiUrl(fillPath(route.path.replace(/^\/api/, ''), { id }));
    },

    getKnowledgeDocumentFile(id) {
      const route = routeDefinition('getKnowledgeDocumentFile');
      const path = fillPath(route.path.replace(/^\/api/, ''), { id });
      return fetchAuthenticatedFile(path);
    },

    multimodalSearch(payload = {}) {
      return requestEndpoint('multimodalSearch', { data: payload });
    },

    recognizeImage(payload = {}) {
      return requestEndpoint('recognizeImage', { data: payload });
    },

    getRepairSteps(params = {}) {
      return requestEndpoint('getRepairSteps', { params });
    },

    generateGuideFromSearch(payload = {}) {
      return requestEndpoint('generateGuideFromSearch', { data: payload });
    },

    getSopTemplate(deviceModel, inspectionLevel) {
      return requestEndpoint('getSopTemplate', {
        params: { deviceModel, inspectionLevel }
      });
    },

    submitSopRecord(payload = {}) {
      return requestEndpoint('submitSopRecord', { data: payload });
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

    createAttachmentRecord(fileLike = {}) {
      return requestEndpoint('createAttachmentRecord', { data: fileLike });
    },

    getAttachmentDetail(id) {
      return requestEndpoint('getAttachmentDetail', { pathParams: { id } });
    },

    uploadAttachment(payload = {}) {
      const form = payload instanceof FormData ? payload : new FormData();
      if (!(payload instanceof FormData) && payload.file) form.append('file', payload.file);
      return requestEndpoint('uploadAttachment', { data: form });
    },

    deleteAttachment(id) {
      return requestEndpoint('deleteAttachment', { pathParams: { id } });
    },

    submitAiFeedback(payload) {
      return requestEndpoint('submitAiFeedback', { data: payload });
    },

    submitExperience(payload) {
      return requestEndpoint('submitExperience', { data: payload });
    },

    listExperienceSubmissions(params = {}) {
      return requestEndpoint('listExperienceSubmissions', { params });
    },

    getExperienceSubmissions(params = {}) {
      return this.listExperienceSubmissions(params);
    },

    approveExperience(id) {
      return requestEndpoint('approveExperience', { pathParams: { id } });
    },

    rejectExperience(id) {
      return requestEndpoint('rejectExperience', { pathParams: { id } });
    },

    deleteExperience(id) {
      return requestEndpoint('deleteExperience', { pathParams: { id } });
    },

    getUsers(params = {}) {
      return requestEndpoint('listUsers', { params });
    },

    createUser(payload = {}) {
      return requestEndpoint('createUser', { data: payload });
    },

    updateUserStatus(id, status) {
      return requestEndpoint('updateUserStatus', { pathParams: { id }, data: { status } });
    },

    updateUser(id, payload = {}) {
      return requestEndpoint('updateUser', { pathParams: { id }, data: payload });
    },

    resetUserPassword(id, newPassword) {
      return requestEndpoint('resetUserPassword', { pathParams: { id }, data: { newPassword } });
    },

    getCurrentProfile() {
      return requestEndpoint('getCurrentProfile');
    },

    updateCurrentProfile(payload = {}) {
      return requestEndpoint('updateCurrentProfile', { data: payload });
    },

    async getCurrentAvatarBlob() {
      const token = await ensureAuthToken();
      const response = await fetch(apiUrl('/users/me/avatar'), {
        headers: token ? { Authorization: `Bearer ${token}` } : {}
      });
      if (!response.ok) throw new Error(`头像读取失败：HTTP ${response.status}`);
      return response.blob();
    },

    uploadCurrentAvatar(file) {
      const form = new FormData();
      if (file) form.append('file', file);
      return requestEndpoint('uploadCurrentAvatar', { data: form });
    },

    changeCurrentPassword(payload = {}) {
      return requestEndpoint('changeCurrentPassword', { data: payload });
    },

    createDevice(payload = {}) {
      return requestEndpoint('createDevice', { data: sanitizeDevicePayload(payload) });
    },

    updateDevice(id, payload = {}) {
      return requestEndpoint('updateDevice', { pathParams: { id: requireDeviceId(id) }, data: sanitizeDevicePayload(payload, true) });
    },

    deleteDevice(id) {
      return requestEndpoint('deleteDevice', { pathParams: { id: requireDeviceId(id) } });
    },

    batchDevices(payload = {}) {
      return requestEndpoint('batchDevices', { data: payload });
    },

    getDeviceStatistics(params = {}) {
      return requestEndpoint('getDeviceStatistics', { params });
    },

    async uploadDeviceAttachment(id, file) {
      const form = new FormData();
      if (file) form.append('file', file);
      return requestEndpoint('uploadDeviceAttachment', { pathParams: { id: requireDeviceId(id) }, data: form });
    },

    getDeviceExportUrl(params = {}) {
      const query = new URLSearchParams(params).toString();
      return apiUrl(`/devices/export${query ? `?${query}` : ''}`);
    },

    listEquipmentModels(params = {}) {
      return requestEndpoint('listEquipmentModels', { params });
    },

    getEquipmentModels(params = {}) {
      return this.listEquipmentModels(params);
    },

    getDeviceHealth(id, params = {}) {
      return requestEndpoint('getDeviceHealth', { pathParams: { id: requireDeviceId(id) }, params });
    },

    getDeviceHealthOverview() {
      return requestEndpoint('getDeviceHealthOverview');
    },

    getDeviceMeasurements(id, params = {}) {
      return requestEndpoint('getDeviceMeasurements', { pathParams: { id: requireDeviceId(id) }, params });
    },

    addDeviceMeasurement(id, payload = {}) {
      return requestEndpoint('addDeviceMeasurement', { pathParams: { id: requireDeviceId(id) }, data: payload });
    },

    getDeviceReliability(id) {
      return requestEndpoint('getDeviceReliability', { pathParams: { id: requireDeviceId(id) } });
    },

    getDeviceBom(id) {
      return requestEndpoint('getDeviceBom', { pathParams: { id: requireDeviceId(id) } });
    },

    createSafetyPermit(payload = {}) {
      return requestEndpoint('createSafetyPermit', { data: payload });
    },

    listSafetyPermits(params = {}) {
      return requestEndpoint('listSafetyPermits', { params });
    },

    submitSafetyPermit(id, payload = {}) {
      return requestEndpoint('submitSafetyPermit', { pathParams: { id }, data: payload });
    },

    updateSafetyPermit(id, payload = {}) {
      return requestEndpoint('updateSafetyPermit', { pathParams: { id }, data: payload });
    },

    closeSafetyPermit(id, payload = {}) {
      return requestEndpoint('closeSafetyPermit', { pathParams: { id }, data: payload });
    },

    acceptWorkOrder(id) {
      return requestEndpoint('acceptWorkOrder', { pathParams: { id } });
    },

    pauseWorkOrder(id, reason) {
      return requestEndpoint('pauseWorkOrder', { pathParams: { id }, data: { reason } });
    },

    resumeWorkOrder(id) {
      return requestEndpoint('resumeWorkOrder', { pathParams: { id } });
    },

    getAssignmentHistory(id) {
      return requestEndpoint('getAssignmentHistory', { pathParams: { id } });
    },

    saveMaintenanceEvent(id, payload = {}) {
      return requestEndpoint('saveMaintenanceEvent', { pathParams: { id }, data: payload });
    },

    listSpareParts(params = {}) {
      return requestEndpoint('listSpareParts', { params });
    },

    inventoryTransaction(id, payload = {}) {
      return requestEndpoint('inventoryTransaction', { pathParams: { id }, data: payload });
    },

    inventoryTransactions(id, params = {}) {
      return requestEndpoint('inventoryTransactions', { pathParams: { id }, params });
    },

    listPreventivePlans(params = {}) {
      return requestEndpoint('listPreventivePlans', { params });
    },

    evaluateAiTrust(payload = {}) {
      return requestEndpoint('evaluateAiTrust', { data: payload });
    },

    getLocalInferenceHealth() {
      return requestEndpoint('getLocalInferenceHealth');
    },

    localClassify(text) {
      return requestEndpoint('localClassify', { data: { text } });
    },

    listAdminLogs(params = {}) {
      return requestEndpoint('listAdminLogs', { params });
    },

    getAdminLogs(params = {}) {
      return this.listAdminLogs(params);
    },

    createAdminLog(payload = {}) {
      return requestEndpoint('createAdminLog', { data: payload });
    },

    exportData(payload = {}) {
      return requestEndpoint('exportData', { data: payload });
    },

    listNotifications(params = {}) {
      return requestEndpoint('listNotifications', { params });
    },

    getNotifications(params = {}) {
      return this.listNotifications(params);
    },

    markNotificationRead(id) {
      return requestEndpoint('markNotificationRead', { pathParams: { id } });
    },

    listAnnouncements(params = {}) {
      return requestEndpoint('listAnnouncements', { params });
    },

    createAnnouncement(payload) {
      return requestEndpoint('createAnnouncement', { data: payload });
    },

    updateAnnouncement(id, payload) {
      return requestEndpoint('updateAnnouncement', { pathParams: { id }, data: payload });
    },

    publishAnnouncement(id) {
      return requestEndpoint('publishAnnouncement', { pathParams: { id } });
    },

    withdrawAnnouncement(id) {
      return requestEndpoint('withdrawAnnouncement', { pathParams: { id } });
    },

    deleteAnnouncement(id) {
      return requestEndpoint('deleteAnnouncement', { pathParams: { id } });
    },

    getSystemSettings() {
      return requestEndpoint('getSystemSettings');
    },

    updateSystemSettings(payload) {
      return requestEndpoint('updateSystemSettings', { data: payload });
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
