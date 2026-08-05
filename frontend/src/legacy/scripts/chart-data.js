(function () {
  const workOrders = [];
  const devices = [];
  const knowledgeItems = [];
  const searchLogs = [];
  const healthOverview = {
    total: 0,
    healthy: 0,
    attention: 0,
    risk: 0,
    noData: 0,
    coverageRate: 0,
    averageScore: null,
    devices: [],
    loaded: false
  };

  function unwrap(response) {
    return response && response.data !== undefined ? response.data : response;
  }

  function replaceRows(target, rows) {
    target.splice(0, target.length, ...(Array.isArray(rows) ? rows : []));
  }

  function rows(response) {
    const value = unwrap(response);
    return Array.isArray(value) ? value : [];
  }

  function text(value, fallback = '') {
    return value === undefined || value === null || value === '' ? fallback : String(value);
  }

  function datePart(value) {
    return text(value).slice(5, 10);
  }

  function todayLabel() {
    return new Date().toISOString().slice(5, 10);
  }

  function normalizeStatus(value, acceptedAt) {
    if (window.AifixWorkOrderStatus?.normalize) {
      return window.AifixWorkOrderStatus.normalize(value, acceptedAt);
    }
    const status = text(value, '待处理');
    const aliases = {
      PENDING_ASSIGNMENT: '待分派',
      UNASSIGNED: '待分派',
      PENDING: '待处理',
      ASSIGNED: '待接单',
      PENDING_ACCEPT: '待接单',
      PROCESSING: '处理中',
      IN_PROGRESS: '处理中',
      PAUSED: '已暂停',
      WAITING_PARTS: '等待备件',
      CONFIRMING: '待确认',
      TO_CONFIRM: '待确认',
      CLOSED: '已关闭',
      COMPLETED: '已完成'
    };
    let normalized = aliases[status.toUpperCase()] || status;
    if (acceptedAt && ['待分派', '待接单', '待处理'].includes(normalized)) normalized = '处理中';
    return ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已完成', '已关闭'].includes(normalized)
      ? normalized
      : '待处理';
  }

  function normalizeWorkOrder(row = {}) {
    const acceptedAt = text(row.acceptedAt || row.accepted_at || row.acceptedTime || row.accepted_time);
    const status = normalizeStatus(row.status, acceptedAt);
    const progressForStatus = window.AifixWorkOrderStatus?.progress || ((value, explicit) => {
      const map = { '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 };
      return map[value] ?? (Number.isFinite(Number(explicit)) ? Math.min(100, Math.max(0, Number(explicit))) : 0);
    });
    return {
      id: text(row.code || row.workOrderNo || row.id),
      backendId: text(row.id),
      deviceId: row.deviceId == null ? '' : text(row.deviceId),
      device: text(row.deviceName || row.device, '未关联设备'),
      type: text(row.deviceModel || row.type),
      fault: text(row.problemDesc || row.fault || row.title, '未填写故障描述'),
      priority: text(row.priority, '中'),
      status,
      team: text(row.assigneeName || row.assignedTeam || row.contact || row.team, '未分派'),
      assignedUserId: row.assignedUserId == null ? '' : text(row.assignedUserId),
      acceptedAt,
      dueAt: text(row.dueAt),
      pausedAt: text(row.pausedAt),
      pauseReason: text(row.pauseReason),
      overdue: Boolean(row.overdue),
      submittedAt: text(row.submitTime || row.submittedAt || row.createdAt),
      closedAt: text(row.finishTime || row.closedAt),
      hours: row.hours === undefined ? null : row.hours,
      progress: progressForStatus(status, row.progress, acceptedAt)
    };
  }

  function normalizeDeviceStatus(row = {}) {
    const raw = row.deviceStatus ?? row.statusText ?? row.runStatus ?? row.runningStatus ?? row.status;
    if (raw === undefined || raw === null || raw === '') return '未知';
    if (typeof raw === 'number') {
      if (raw === 0) return '停用';
      if (raw === 2) return '检修中';
      if (raw === 3) return '异常';
      return '运行中';
    }
    const value = String(raw).trim();
    const upper = value.toUpperCase();
    const aliases = {
      ENABLED: '运行中',
      ENABLE: '运行中',
      RUNNING: '运行中',
      NORMAL: '运行中',
      DISABLED: '停用',
      STOPPED: '停用',
      REPAIRING: '检修中',
      MAINTENANCE: '检修中',
      FAULT: '异常',
      ABNORMAL: '异常',
      ERROR: '异常',
      启用: '运行中',
      正常: '运行中',
      运行: '运行中',
      运行中: '运行中',
      检修: '检修中',
      检修中: '检修中',
      异常: '异常',
      停用: '停用'
    };
    return aliases[upper] || aliases[value] || value;
  }

  function parseDateValue(value) {
    const raw = text(value);
    if (!raw || raw === '--') return null;
    const date = raw.length <= 10 ? new Date(`${raw}T00:00:00`) : new Date(raw.replace(' ', 'T'));
    return Number.isNaN(date.getTime()) ? null : date;
  }

  function daysUntil(value) {
    const date = parseDateValue(value);
    if (!date) return Number.POSITIVE_INFINITY;
    const today = new Date();
    const start = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    return Math.ceil((date.getTime() - start.getTime()) / 86400000);
  }

  function normalizeDevice(row = {}) {
    const status = normalizeDeviceStatus(row);
    const healthValue = row.health === undefined || row.health === null || row.health === '' ? null : Number(row.health);
    const healthFromRow = Number.isFinite(healthValue) ? healthValue : null;
    const nextMaintenance = text(row.nextMaintenance || row.nextMaintenanceDate || row.maintenanceDate, '--');
    return {
      id: text(row.deviceCode || row.code || row.id),
      backendId: text(row.id),
      code: text(row.deviceCode || row.code || row.id),
      name: text(row.deviceName || row.name || row.model, '未命名设备'),
      model: text(row.deviceModel || row.model, '--'),
      type: text(row.type || row.category || row.deviceType, '设备'),
      status,
      area: text(row.area || row.region || row.manufacturer, '未分配'),
      dept: text(row.dept || row.department || row.useDepartment, '--'),
      health: healthFromRow,
      nextMaintenanceDays: row.nextMaintenanceDays == null ? daysUntil(nextMaintenance) : Number(row.nextMaintenanceDays),
      lastRepair: text(row.lastRepair || row.lastMaintenanceDate || row.lastInspectionAt || row.updatedAt, '--'),
      nextMaintenance,
      risk: row.risk ?? row.riskLevel ?? null,
      runtime: Array.isArray(row.runtime)
        ? row.runtime.map(value => Number(value)).filter(value => Number.isFinite(value))
        : []
    };
  }

  function normalizeKnowledge(row = {}) {
    return {
      id: text(row.id),
      title: text(row.title, '未命名知识条目'),
      type: text(row.fileType || row.type || row.sourceType, '知识文档'),
      source: text(row.sourceType || row.libraryName, '知识库'),
      deviceType: text(row.deviceType || row.deviceModel, '通用'),
      views: Number(row.views || 0),
      citations: Number(row.citations || 0),
      hit: Number(row.hit || 0),
      status: text(row.reviewStatus || row.status)
    };
  }

  async function refresh() {
    const api = window.MaintenanceApi;
    if (!api) {
      healthOverview.loaded = true;
      return { workOrders, devices, knowledgeItems, searchLogs, healthOverview };
    }
    const orderLoader = localStorage.getItem('role') === 'user' && typeof api.listMyWorkOrders === 'function'
      ? () => api.listMyWorkOrders()
      : () => api.listWorkOrders();
    const healthLoader = typeof api.getDeviceHealthOverview === 'function'
      ? () => api.getDeviceHealthOverview()
      : () => Promise.reject(new Error('设备健康总览接口不可用'));
    healthOverview.loaded = false;
    const [orderResponse, deviceResponse, knowledgeResponse, healthResponse] = await Promise.allSettled([
      orderLoader(),
      api.listDevices(),
      api.listKnowledge({ reviewStatus: 'APPROVED' }),
      healthLoader()
    ]);
    if (orderResponse.status === 'fulfilled') replaceRows(workOrders, rows(orderResponse.value).map(normalizeWorkOrder));
    if (healthResponse.status === 'fulfilled') {
      const payload = unwrap(healthResponse.value) || {};
      Object.assign(healthOverview, {
        total: Number(payload.total || 0),
        healthy: Number(payload.healthy || 0),
        attention: Number(payload.attention || 0),
        risk: Number(payload.risk || 0),
        noData: Number(payload.noData || 0),
        coverageRate: Number(payload.coverageRate || 0),
        averageScore: payload.averageScore == null ? null : Number(payload.averageScore),
        devices: Array.isArray(payload.devices) ? payload.devices : []
      });
    }
    if (deviceResponse.status === 'fulfilled') {
      const normalized = rows(deviceResponse.value).map(normalizeDevice);
      const healthByKey = new Map();
      healthOverview.devices.forEach(item => {
        [item.deviceId, item.deviceCode].forEach(key => {
          if (key !== undefined && key !== null && key !== '') healthByKey.set(String(key), item);
        });
      });
      normalized.forEach(device => {
        const condition = healthByKey.get(String(device.backendId)) || healthByKey.get(String(device.code));
        if (!condition || condition.score == null || !Number.isFinite(Number(condition.score))) return;
        device.health = Number(condition.score);
        device.risk = condition.riskLevel || null;
        device.healthStatus = condition.status || null;
        device.healthDataMode = condition.dataMode || null;
      });
      replaceRows(devices, normalized);
    }
    if (knowledgeResponse.status === 'fulfilled') replaceRows(knowledgeItems, rows(knowledgeResponse.value).map(normalizeKnowledge));
    replaceRows(searchLogs, []);
    healthOverview.loaded = true;
    if (orderResponse.status === 'rejected' && deviceResponse.status === 'rejected') {
      throw orderResponse.reason || deviceResponse.reason;
    }
    return { workOrders, devices, knowledgeItems, searchLogs, healthOverview };
  }

  function countBy(items, selector) {
    return items.reduce((acc, item) => {
      const key = typeof selector === 'function' ? selector(item) : item[selector];
      if (key) acc[key] = (acc[key] || 0) + 1;
      return acc;
    }, {});
  }

  function daysFromOrders(orders = workOrders) {
    return Array.from(new Set(orders.map(order => datePart(order.submittedAt)).filter(Boolean))).sort();
  }

  function orderTrend(orders = workOrders) {
    const days = daysFromOrders(orders);
    return {
      days,
      submitted: days.map(day => orders.filter(order => datePart(order.submittedAt) === day).length),
      closed: days.map(day => orders.filter(order => datePart(order.closedAt) === day).length),
      processing: days.map(day => orders.filter(order => {
        const opened = datePart(order.submittedAt);
        const closed = datePart(order.closedAt);
        return opened && opened <= day && (!closed || closed >= day);
      }).length)
    };
  }

  function statusDistribution(orders = workOrders) {
    const statuses = ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已完成', '已关闭'];
    const counts = countBy(orders, 'status');
    return statuses.map(status => ({ name: status, value: counts[status] || 0 }));
  }

  function teamEfficiency(orders = workOrders) {
    const teams = Array.from(new Set(orders.map(order => order.team).filter(Boolean))).sort();
    return {
      teams,
      hours: teams.map(team => {
        const handled = orders.filter(order => order.team === team && order.closedAt && order.hours != null);
        if (!handled.length) return 0;
        return Number((handled.reduce((sum, order) => sum + Number(order.hours || 0), 0) / handled.length).toFixed(1));
      })
    };
  }

  function deviceStatusTrend() {
    const days = [todayLabel()];
    return {
      days,
      running: [devices.filter(device => device.status === '运行中').length],
      repairing: [devices.filter(device => device.status === '检修中').length],
      abnormal: [devices.filter(device => device.status === '异常' || device.status === '停用').length]
    };
  }

  function deviceTypeDistribution() {
    return Object.entries(countBy(devices, 'type')).map(([name, value]) => ({ name, value }));
  }

  function maintenanceBuckets() {
    const values = [0, 0, 0, 0];
    devices.forEach(device => {
      const days = Number(device.nextMaintenanceDays);
      if (!Number.isFinite(days)) return;
      if (days <= 7) values[0] += 1;
      else if (days <= 15) values[1] += 1;
      else if (days <= 30) values[2] += 1;
      else values[3] += 1;
    });
    return {
      labels: ['0-7天', '8-15天', '16-30天', '30天以上'],
      values
    };
  }

  function alertTypes(orders = workOrders) {
    const rules = [
      { name: '温升', test: /温升|发热|高温/ },
      { name: '振动', test: /振动|偏移|异响/ },
      { name: '电气', test: /电流|开关|配电|变频|报警/ },
      { name: '泄漏', test: /泄漏|压力|密封/ },
      { name: '润滑', test: /润滑|油/ }
    ];
    return {
      labels: rules.map(rule => rule.name),
      values: rules.map(rule => orders.filter(order => rule.test.test(order.fault + order.device)).length)
    };
  }

  function healthScore() {
    const overviewScore = Number(healthOverview.averageScore);
    if (Number.isFinite(overviewScore)) return overviewScore;
    const scores = devices
      .map(device => Number(device.health))
      .filter(value => Number.isFinite(value));
    return scores.length ? Math.round(scores.reduce((sum, value) => sum + value, 0) / scores.length) : null;
  }

  function miniRuntimeTrend() {
    return devices
      .map(device => Number(device.health))
      .filter(value => Number.isFinite(value));
  }

  function knowledgeHitTrend() {
    return {
      days: searchLogs.map(item => item.day),
      hitRate: searchLogs.map(item => item.queries ? Math.round(item.hits / item.queries * 100) : 0),
      missRate: searchLogs.map(item => item.queries ? Math.round((item.queries - item.hits) / item.queries * 100) : 0)
    };
  }

  function knowledgeTypeDistribution() {
    return Object.entries(countBy(knowledgeItems, 'type')).map(([name, value]) => ({ name, value }));
  }

  function knowledgeGraph() {
    const types = Array.from(new Set(knowledgeItems.map(item => item.deviceType).filter(Boolean)));
    const categories = Array.from(new Set(knowledgeItems.map(item => item.type).filter(Boolean)));
    return {
      nodes: [
        { name: '知识库', symbolSize: 42, itemStyle: { color: '#2563eb' } },
        ...types.map(name => ({ name, symbolSize: 30, itemStyle: { color: '#f59e0b' } })),
        ...categories.map(name => ({ name, symbolSize: 28, itemStyle: { color: '#10b981' } }))
      ],
      links: [
        ...types.map(name => ({ source: '知识库', target: name, value: '覆盖' })),
        ...knowledgeItems.map(item => ({ source: item.deviceType, target: item.type, value: String(item.citations) }))
      ]
    };
  }

  function deviceById(id) {
    return devices.find(device => device.id === id || device.backendId === String(id)) || null;
  }

  window.MaintenanceChartData = {
    workOrders,
    devices,
    knowledgeItems,
    searchLogs,
    healthOverview,
    refresh,
    normalizeWorkOrder,
    normalizeDevice,
    normalizeKnowledge,
    countBy,
    orderTrend,
    statusDistribution,
    teamEfficiency,
    deviceStatusTrend,
    deviceTypeDistribution,
    maintenanceBuckets,
    alertTypes,
    healthScore,
    miniRuntimeTrend,
    knowledgeHitTrend,
    knowledgeTypeDistribution,
    knowledgeGraph,
    deviceById
  };
})();
