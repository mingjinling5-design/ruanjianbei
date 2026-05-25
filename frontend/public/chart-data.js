(function () {
  const workOrders = [
    { id: 'WO-20260522-0018', device: '高压水泵 P-101A', type: '泵类设备', fault: '轴承振动异常，温度偏高', priority: '紧急', status: '待处理', team: '机修班组', submittedAt: '2026-05-22 08:42', closedAt: '', hours: null, progress: 20 },
    { id: 'WO-20260522-0015', device: '冷却塔 CT-202', type: '冷却设备', fault: '风机电流偏高，运行噪声增大', priority: '高', status: '处理中', team: '电气班组', submittedAt: '2026-05-22 07:35', closedAt: '', hours: 1.4, progress: 55 },
    { id: 'WO-20260521-0023', device: '空压机 AC-301', type: '压缩设备', fault: '排气温度过高，油位偏低', priority: '中', status: '待确认', team: '动力班组', submittedAt: '2026-05-21 16:10', closedAt: '2026-05-22 09:30', hours: 17.3, progress: 90 },
    { id: 'WO-20260521-0018', device: '1#锅炉给水泵', type: '泵类设备', fault: '机械密封轻微泄漏', priority: '高', status: '已关闭', team: '机修班组', submittedAt: '2026-05-21 14:26', closedAt: '2026-05-21 18:15', hours: 3.8, progress: 100 },
    { id: 'WO-20260520-0031', device: '变压器 T-02', type: '配电设备', fault: '油温升高，红外点检异常', priority: '中', status: '处理中', team: '电气班组', submittedAt: '2026-05-20 11:08', closedAt: '', hours: 5.2, progress: 65 },
    { id: 'WO-20260520-0014', device: '循环水泵 P-203B', type: '泵类设备', fault: '润滑不足，轴承座异响', priority: '低', status: '已关闭', team: '机修班组', submittedAt: '2026-05-20 09:15', closedAt: '2026-05-20 11:05', hours: 1.8, progress: 100 },
    { id: 'WO-20260519-0027', device: '引风机 F-110', type: '通风设备', fault: '联轴器偏移，振动超限', priority: '中', status: '待处理', team: '风机班组', submittedAt: '2026-05-19 18:20', closedAt: '', hours: null, progress: 15 },
    { id: 'WO-20260519-0019', device: '配电柜 GGD-01', type: '配电设备', fault: '分路开关温升异常', priority: '高', status: '待确认', team: '电气班组', submittedAt: '2026-05-19 13:40', closedAt: '2026-05-19 17:20', hours: 3.7, progress: 92 },
    { id: 'WO-20260518-0035', device: '输送带电机 A-03', type: '电机设备', fault: '启动后电流冲击偏大', priority: '高', status: '处理中', team: '电气班组', submittedAt: '2026-05-18 15:05', closedAt: '', hours: 6.1, progress: 70 },
    { id: 'WO-20260518-0022', device: '冷却水泵 P-02', type: '泵类设备', fault: '出口压力波动', priority: '中', status: '已关闭', team: '动力班组', submittedAt: '2026-05-18 10:35', closedAt: '2026-05-18 13:25', hours: 2.8, progress: 100 },
    { id: 'WO-20260517-0021', device: '数控机床 CNC-06', type: '加工设备', fault: '主轴温度报警 E03', priority: '中', status: '已关闭', team: '机加班组', submittedAt: '2026-05-17 16:45', closedAt: '2026-05-17 20:10', hours: 3.4, progress: 100 },
    { id: 'WO-20260517-0012', device: '空压机 AC-302', type: '压缩设备', fault: '排气压力低，疑似滤芯堵塞', priority: '低', status: '已关闭', team: '动力班组', submittedAt: '2026-05-17 09:18', closedAt: '2026-05-17 11:00', hours: 1.7, progress: 100 },
    { id: 'WO-20260516-0032', device: '提升机 E-07', type: '起重设备', fault: '制动器间隙偏大', priority: '高', status: '已关闭', team: '机修班组', submittedAt: '2026-05-16 15:10', closedAt: '2026-05-16 19:40', hours: 4.5, progress: 100 },
    { id: 'WO-20260516-0016', device: '仪表气源阀 V-12', type: '仪表设备', fault: '阀位反馈不稳定', priority: '中', status: '已关闭', team: '仪表班组', submittedAt: '2026-05-16 09:30', closedAt: '2026-05-16 12:05', hours: 2.6, progress: 100 },
    { id: 'WO-20260515-0040', device: '包装线传感器 S-08', type: '仪表设备', fault: '误触发频繁', priority: '低', status: '已关闭', team: '仪表班组', submittedAt: '2026-05-15 17:20', closedAt: '2026-05-15 18:30', hours: 1.2, progress: 100 },
    { id: 'WO-20260515-0029', device: '除尘风机 DF-04', type: '通风设备', fault: '皮带磨损，风量不足', priority: '中', status: '已关闭', team: '风机班组', submittedAt: '2026-05-15 11:15', closedAt: '2026-05-15 15:45', hours: 4.5, progress: 100 },
    { id: 'WO-20260514-0036', device: '液压控制单元 QY-300', type: '液压设备', fault: '压力保持不稳定', priority: '高', status: '已关闭', team: '机修班组', submittedAt: '2026-05-14 14:10', closedAt: '2026-05-14 18:00', hours: 3.8, progress: 100 },
    { id: 'WO-20260514-0011', device: '低压配电柜 MNS-02', type: '配电设备', fault: '母排接头温升', priority: '紧急', status: '已关闭', team: '电气班组', submittedAt: '2026-05-14 08:55', closedAt: '2026-05-14 12:40', hours: 3.8, progress: 100 }
  ];

  const devices = [
    { id: 'P-101A', name: '高压水泵 P-101A', type: '泵类设备', status: '异常', area: '循环水系统一区', health: 62, nextMaintenanceDays: 5, runtime: [76, 74, 70, 68, 65, 63, 62] },
    { id: 'CT-202', name: '冷却塔 CT-202', type: '冷却设备', status: '检修中', area: '冷却站', health: 72, nextMaintenanceDays: 12, runtime: [80, 82, 79, 76, 74, 73, 72] },
    { id: 'AC-301', name: '空压机 AC-301', type: '压缩设备', status: '运行中', area: '动力车间', health: 84, nextMaintenanceDays: 27, runtime: [86, 85, 83, 82, 84, 83, 84] },
    { id: 'T-02', name: '变压器 T-02', type: '配电设备', status: '检修中', area: '配电室', health: 69, nextMaintenanceDays: 8, runtime: [78, 76, 75, 72, 70, 70, 69] },
    { id: 'P-203B', name: '循环水泵 P-203B', type: '泵类设备', status: '运行中', area: '循环水系统二区', health: 91, nextMaintenanceDays: 31, runtime: [88, 89, 90, 91, 92, 91, 91] },
    { id: 'F-110', name: '引风机 F-110', type: '通风设备', status: '异常', area: '锅炉区', health: 58, nextMaintenanceDays: 3, runtime: [67, 65, 63, 61, 60, 59, 58] },
    { id: 'GGD-01', name: '配电柜 GGD-01', type: '配电设备', status: '运行中', area: '配电室', health: 87, nextMaintenanceDays: 21, runtime: [84, 85, 86, 87, 86, 87, 87] },
    { id: 'MOTOR-A03', name: '输送带电机 A-03', type: '电机设备', status: '检修中', area: '包装产线', health: 73, nextMaintenanceDays: 15, runtime: [75, 74, 73, 72, 74, 73, 73] },
    { id: 'CNC-06', name: '数控机床 CNC-06', type: '加工设备', status: '运行中', area: '机加车间', health: 89, nextMaintenanceDays: 44, runtime: [88, 88, 89, 87, 88, 89, 89] },
    { id: 'V-12', name: '仪表气源阀 V-12', type: '仪表设备', status: '运行中', area: '仪表间', health: 93, nextMaintenanceDays: 36, runtime: [91, 92, 92, 93, 93, 92, 93] }
  ];

  const knowledgeItems = [
    { id: 'KB-001', title: '空压机日常点检规范', type: '检修手册', source: '企业设备检修知识库', deviceType: '压缩设备', views: 1328, citations: 42, hit: 96 },
    { id: 'KB-002', title: '旋转设备异常振动排查手册', type: '故障案例', source: '设备维护标准文档', deviceType: '泵类设备', views: 986, citations: 37, hit: 92 },
    { id: 'KB-003', title: '空压机高温报警处理流程', type: '标准流程', source: '安全操作规程', deviceType: '压缩设备', views: 768, citations: 29, hit: 88 },
    { id: 'KB-004', title: '机械密封泄漏处理方案', type: '故障案例', source: '历史检修案例库', deviceType: '泵类设备', views: 654, citations: 24, hit: 84 },
    { id: 'KB-005', title: '轴承润滑管理最佳实践', type: '经验沉淀', source: '一线经验沉淀', deviceType: '通风设备', views: 512, citations: 18, hit: 81 },
    { id: 'KB-006', title: '变频器故障代码排查手册', type: '检修手册', source: '电气设备手册', deviceType: '电机设备', views: 438, citations: 16, hit: 79 }
  ];

  const searchLogs = [
    { day: '05-16', queries: 32, hits: 25 },
    { day: '05-17', queries: 41, hits: 35 },
    { day: '05-18', queries: 38, hits: 30 },
    { day: '05-19', queries: 44, hits: 37 },
    { day: '05-20', queries: 52, hits: 46 },
    { day: '05-21', queries: 48, hits: 41 },
    { day: '05-22', queries: 57, hits: 51 }
  ];

  function clone(value) {
    return JSON.parse(JSON.stringify(value));
  }

  function countBy(items, selector) {
    return items.reduce((acc, item) => {
      const key = typeof selector === 'function' ? selector(item) : item[selector];
      acc[key] = (acc[key] || 0) + 1;
      return acc;
    }, {});
  }

  function daysFromOrders() {
    return Array.from(new Set(workOrders.map(order => order.submittedAt.slice(5, 10)))).sort();
  }

  function orderTrend(orders = workOrders) {
    const days = daysFromOrders();
    return {
      days,
      submitted: days.map(day => orders.filter(order => order.submittedAt.slice(5, 10) === day).length),
      closed: days.map(day => orders.filter(order => order.closedAt && order.closedAt.slice(5, 10) === day).length),
      processing: days.map(day => orders.filter(order => order.submittedAt.slice(5, 10) <= day && (!order.closedAt || order.closedAt.slice(5, 10) >= day)).length)
    };
  }

  function statusDistribution(orders = workOrders) {
    const statuses = ['待处理', '处理中', '待确认', '已关闭'];
    const counts = countBy(orders, 'status');
    return statuses.map(status => ({ name: status, value: counts[status] || 0 }));
  }

  function teamEfficiency(orders = workOrders) {
    const teams = Array.from(new Set(orders.map(order => order.team))).sort();
    return {
      teams,
      hours: teams.map(team => {
        const handled = orders.filter(order => order.team === team && order.hours != null);
        if (!handled.length) return 0;
        return Number((handled.reduce((sum, order) => sum + Number(order.hours || 0), 0) / handled.length).toFixed(1));
      })
    };
  }

  function deviceStatusTrend() {
    const days = daysFromOrders();
    const baseByDay = days.map((day, index) => {
      const open = workOrders.filter(order => order.submittedAt.slice(5, 10) <= day && (!order.closedAt || order.closedAt.slice(5, 10) >= day)).length;
      return { day, open, index };
    });
    return {
      days,
      running: baseByDay.map(item => devices.filter(device => device.status === '运行中').length - Math.min(item.open, 2)),
      repairing: baseByDay.map(item => devices.filter(device => device.status === '检修中').length + Math.min(item.open, 3)),
      abnormal: baseByDay.map(item => devices.filter(device => device.status === '异常').length + Math.max(0, Math.min(item.open - 2, 3)))
    };
  }

  function deviceTypeDistribution() {
    return Object.entries(countBy(devices, 'type')).map(([name, value]) => ({ name, value }));
  }

  function maintenanceBuckets() {
    const buckets = [
      { name: '0-7天', min: 0, max: 7 },
      { name: '8-15天', min: 8, max: 15 },
      { name: '16-30天', min: 16, max: 30 },
      { name: '30天以上', min: 31, max: Infinity }
    ];
    return {
      labels: buckets.map(item => item.name),
      values: buckets.map(item => devices.filter(device => device.nextMaintenanceDays >= item.min && device.nextMaintenanceDays <= item.max).length)
    };
  }

  function alertTypes(orders = workOrders) {
    const rules = [
      { name: '温升', test: /温|热|高温/ },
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
    return Math.round(devices.reduce((sum, device) => sum + device.health, 0) / devices.length);
  }

  function miniRuntimeTrend() {
    return devices.map(device => device.runtime[device.runtime.length - 1]);
  }

  function knowledgeHitTrend() {
    return {
      days: searchLogs.map(item => item.day),
      hitRate: searchLogs.map(item => Math.round((item.hits / item.queries) * 100)),
      missRate: searchLogs.map(item => Math.round(((item.queries - item.hits) / item.queries) * 100))
    };
  }

  function knowledgeTypeDistribution() {
    return Object.entries(countBy(knowledgeItems, 'type')).map(([name, value]) => ({ name, value }));
  }

  function knowledgeGraph() {
    const types = Array.from(new Set(knowledgeItems.map(item => item.deviceType)));
    const categories = Array.from(new Set(knowledgeItems.map(item => item.type)));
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
    return devices.find(device => device.id === id) || devices[0];
  }

  window.MaintenanceChartData = {
    workOrders: clone(workOrders),
    devices: clone(devices),
    knowledgeItems: clone(knowledgeItems),
    searchLogs: clone(searchLogs),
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
