(function () {
  const workOrders = [];
  const devices = [];
  const knowledgeItems = [];
  const searchLogs = [];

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

  function normalizeStatus(value) {
    const status = text(value, '待处理');
    const aliases = {
      PENDING: '待处理',
      PROCESSING: '处理中',
      IN_PROGRESS: '处理中',
      CONFIRMING: '待确认',
      TO_CONFIRM: '待确认',
      CLOSED: '已关闭',
      COMPLETED: '已关闭'
    };
    return aliases[status] || status;
  }

  function normalizeWorkOrder(row = {}) {
    const status = normalizeStatus(row.status);
    const progressByStatus = { '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 };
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
      acceptedAt: text(row.acceptedAt),
      dueAt: text(row.dueAt),
      pausedAt: text(row.pausedAt),
      pauseReason: text(row.pauseReason),
      overdue: Boolean(row.overdue),
      submittedAt: text(row.submitTime || row.submittedAt || row.createdAt),
      closedAt: text(row.finishTime || row.closedAt),
      hours: row.hours === undefined ? null : row.hours,
      progress: Number(row.progress ?? progressByStatus[status] ?? 0)
    };
  }

  function normalizeDeviceStatus(row = {}) {
    const raw = row.deviceStatus ?? row.statusText ?? row.runStatus ?? row.runningStatus ?? row.status;
    if (raw === undefined || raw === null || raw === '') return '运行中';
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
    const healthFromRow = row.health === undefined || row.health === null || row.health === '' ? null : Number(row.health);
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
      health: healthFromRow === null ? (status.includes('异常') ? 45 : status.includes('检修') ? 72 : status.includes('停用') ? 0 : 100) : healthFromRow,
      nextMaintenanceDays: row.nextMaintenanceDays == null ? daysUntil(nextMaintenance) : Number(row.nextMaintenanceDays),
      lastRepair: text(row.lastRepair || row.lastMaintenanceDate || row.lastInspectionAt || row.updatedAt, '--'),
      nextMaintenance,
      risk: row.risk || (status.includes('异常') || status.includes('停用') ? '高' : status.includes('检修') ? '中' : '低'),
      runtime: [status.includes('停用') ? 0 : status.includes('检修') ? 68 : status.includes('异常') ? 42 : 100]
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
    if (!api) return { workOrders, devices, knowledgeItems, searchLogs };
    const orderLoader = localStorage.getItem('role') === 'user' && typeof api.listMyWorkOrders === 'function'
      ? () => api.listMyWorkOrders()
      : () => api.listWorkOrders();
    const [orderResponse, deviceResponse, knowledgeResponse] = await Promise.allSettled([
      orderLoader(),
      api.listDevices(),
      api.listKnowledge()
    ]);
    if (orderResponse.status === 'fulfilled') replaceRows(workOrders, rows(orderResponse.value).map(normalizeWorkOrder));
    if (deviceResponse.status === 'fulfilled') replaceRows(devices, rows(deviceResponse.value).map(normalizeDevice));
    if (knowledgeResponse.status === 'fulfilled') replaceRows(knowledgeItems, rows(knowledgeResponse.value).map(normalizeKnowledge));
    replaceRows(searchLogs, []);
    if (orderResponse.status === 'rejected' && deviceResponse.status === 'rejected') {
      throw orderResponse.reason || deviceResponse.reason;
    }
    return { workOrders, devices, knowledgeItems, searchLogs };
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
    const statuses = ['待处理', '处理中', '待确认', '已关闭'];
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
    return {
      labels: ['0-7天', '8-15天', '16-30天', '30天以上'],
      values: [0, 0, 0, 0]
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
    if (!devices.length) return 0;
    return Math.round(devices.filter(device => device.status === '运行中').length / devices.length * 100);
  }

  function miniRuntimeTrend() {
    return devices.map(device => Number(device.health || 0));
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
