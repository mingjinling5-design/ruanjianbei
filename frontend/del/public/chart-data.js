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
    const progressByStatus = { '待处理': 20, '处理中': 55, '待确认': 90, '已关闭': 100 };
    return {
      id: text(row.code || row.workOrderNo || row.id),
      backendId: text(row.id),
      device: text(row.deviceName || row.device, '未关联设备'),
      type: text(row.deviceModel || row.type),
      fault: text(row.problemDesc || row.fault || row.title, '未填写故障描述'),
      priority: text(row.priority, '中'),
      status,
      team: text(row.contact || row.team, '未分派'),
      submittedAt: text(row.submitTime || row.submittedAt || row.createdAt),
      closedAt: text(row.finishTime || row.closedAt),
      hours: row.hours === undefined ? null : row.hours,
      progress: Number(row.progress ?? progressByStatus[status] ?? 0)
    };
  }

  function normalizeDevice(row = {}) {
    const enabled = Number(row.status) === 1 || row.status === true || row.status === '启用' || row.status === '运行中';
    return {
      id: text(row.deviceCode || row.code || row.id),
      backendId: text(row.id),
      code: text(row.deviceCode || row.code || row.id),
      name: text(row.deviceName || row.name || row.model, '未命名设备'),
      model: text(row.deviceModel || row.model, '--'),
      type: text(row.type || row.category, '设备'),
      status: enabled ? '运行中' : '停用',
      area: text(row.area || row.manufacturer, '未分配'),
      dept: text(row.dept || row.department, '--'),
      health: enabled ? 100 : 0,
      nextMaintenanceDays: Number.POSITIVE_INFINITY,
      lastRepair: text(row.lastRepair, '--'),
      nextMaintenance: text(row.nextMaintenance, '--'),
      risk: enabled ? '低' : '高',
      runtime: [enabled ? 100 : 0]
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
    const [orderResponse, deviceResponse, knowledgeResponse] = await Promise.allSettled([
      api.listWorkOrders(),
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
