(function () {
  const byId = id => document.getElementById(id);
  const chartData = window.MaintenanceChartData;
  let statusChart;
  let trendChart;

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function statusClass(status) {
    return {
      '待分派': 'border-gray-200 bg-gray-50 text-gray-600',
      '待接单': 'border-cyan-200 bg-cyan-50 text-cyan-700',
      '待处理': 'border-orange-200 bg-orange-50 text-orange-600',
      '处理中': 'border-blue-200 bg-blue-50 text-blue-600',
      '已暂停': 'border-orange-200 bg-orange-50 text-orange-700',
      '等待备件': 'border-orange-200 bg-orange-50 text-orange-700',
      '待确认': 'border-purple-200 bg-purple-50 text-purple-600',
      '已完成': 'border-green-200 bg-green-50 text-green-600',
      '已关闭': 'border-green-200 bg-green-50 text-green-600'
    }[status] || 'border-gray-200 bg-gray-50 text-gray-600';
  }

  function priorityClass(priority) {
    return {
      '紧急': 'border-red-200 bg-red-50 text-red-600',
      '高': 'border-orange-200 bg-orange-50 text-orange-600',
      '中': 'border-yellow-200 bg-yellow-50 text-yellow-700',
      '低': 'border-green-200 bg-green-50 text-green-600'
    }[priority] || 'border-gray-200 bg-gray-50 text-gray-600';
  }

  function responseRows(response) {
    const value = response && response.data !== undefined ? response.data : response;
    return Array.isArray(value) ? value : [];
  }

  function replaceRows(target, rows) {
    target.splice(0, target.length, ...rows);
  }

  function showCreateFeedback(message, tone = 'error') {
    const feedback = byId('createFeedback');
    feedback.textContent = message || '';
    feedback.className = `mt-3 text-xs ${tone === 'success' ? 'text-green-600' : 'text-red-600'}`;
  }

  function openDetail(id) {
    if (parent && parent !== window) parent.location.hash = '#/workorders/' + encodeURIComponent(id);
    else location.href = `workorder-detail.html?id=${encodeURIComponent(id)}`;
  }

  function filteredRows() {
    const keyword = byId('keywordInput').value.trim();
    const status = byId('statusFilter').value;
    const priority = byId('priorityFilter').value;
    return chartData.workOrders.filter(order => {
      const haystack = `${order.id} ${order.device} ${order.fault} ${order.team}`;
      return (!keyword || haystack.includes(keyword)) && (!status || order.status === status) && (!priority || order.priority === priority);
    });
  }

  function renderMetrics() {
    const counts = chartData.countBy(chartData.workOrders, 'status');
    const items = [
      ['全部工单', chartData.workOrders.length, 'text-blue-600 bg-blue-50'],
      ['待处理', counts['待处理'] || 0, 'text-orange-600 bg-orange-50'],
      ['处理中', counts['处理中'] || 0, 'text-indigo-600 bg-indigo-50'],
      ['待确认', counts['待确认'] || 0, 'text-purple-600 bg-purple-50']
    ];
    byId('metricGrid').innerHTML = items.map(item => `<div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm"><div class="text-xs font-bold text-gray-500">${item[0]}</div><div class="mt-2 text-3xl font-extrabold ${item[2]} inline-block rounded-lg px-2">${item[1]}</div></div>`).join('');
  }

  function renderTable() {
    const rows = filteredRows();
    byId('orderRows').innerHTML = rows.map(order => `<tr>
      <td class="font-mono text-xs text-gray-500">${escapeHtml(order.id)}</td>
      <td><b>${escapeHtml(order.device)}</b><div class="mt-1 text-xs text-gray-400">${escapeHtml(order.type)}</div></td>
      <td class="max-w-[340px] truncate">${escapeHtml(order.fault)}</td>
      <td><span class="rounded border px-2 py-1 text-xs font-bold ${priorityClass(order.priority)}">${escapeHtml(order.priority)}</span></td>
      <td><span class="rounded border px-2 py-1 text-xs font-bold ${statusClass(order.status)}">${escapeHtml(order.status)}</span></td>
      <td>${escapeHtml(order.team)}</td><td class="text-xs text-gray-500">${escapeHtml(order.submittedAt)}</td>
      <td><button data-order-id="${escapeHtml(order.id)}" class="font-bold text-blue-600 hover:underline">查看详情</button></td>
    </tr>`).join('');
    byId('emptyState').textContent = '暂无符合条件的工单';
    byId('emptyState').classList.toggle('hidden', rows.length > 0);
    byId('tableSummary').textContent = `共 ${rows.length} 条`;
  }

  function renderCharts() {
    if (typeof echarts === 'undefined') {
      console.warn('[task-center] echarts CDN 未加载，跳过图表渲染');
      return;
    }
    const distribution = chartData.statusDistribution();
    const trend = chartData.orderTrend();
    statusChart ||= echarts.init(byId('statusChart'));
    trendChart ||= echarts.init(byId('trendChart'));
    statusChart.setOption({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: [{ type: 'pie', radius: ['44%', '68%'], data: distribution }] });
    trendChart.setOption({ tooltip: { trigger: 'axis' }, grid: { left: 35, right: 18, top: 15, bottom: 25 }, xAxis: { type: 'category', data: trend.days }, yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#e5e7eb' } } }, series: [{ name: '提交工单', type: 'bar', barMaxWidth: 26, data: trend.submitted, itemStyle: { color: '#2563eb', borderRadius: [6, 6, 0, 0] } }] });
  }

  function renderDevices() {
    const deviceSelect = byId('createDevice');
    deviceSelect.disabled = chartData.devices.length === 0;
    deviceSelect.innerHTML = chartData.devices.length
      ? chartData.devices.map(item => `<option value="${escapeHtml(item.backendId || item.id)}" data-name="${escapeHtml(item.name)}" data-model="${escapeHtml(item.model)}">${escapeHtml(item.name)} / ${escapeHtml(item.model)}</option>`).join('')
      : '<option value="">暂无可用设备，请联系管理员新增或启用设备</option>';
  }

  async function loadOrders() {
    const response = await window.MaintenanceApi.listMyWorkOrders();
    replaceRows(chartData.workOrders, responseRows(response).map(chartData.normalizeWorkOrder));
  }

  async function loadDevices() {
    const response = await window.MaintenanceApi.listDevices();
    replaceRows(chartData.devices, responseRows(response).map(chartData.normalizeDevice));
  }

  async function refresh() {
    const [ordersResult, devicesResult] = await Promise.allSettled([loadOrders(), loadDevices()]);
    renderMetrics();
    renderTable();
    renderCharts();
    renderDevices();
    if (ordersResult.status === 'rejected') {
      byId('emptyState').textContent = `工单加载失败：${ordersResult.reason?.message || '未知错误'}`;
      byId('emptyState').classList.remove('hidden');
      throw ordersResult.reason;
    }
    if (devicesResult.status === 'rejected' && !byId('createModal').classList.contains('hidden')) {
      showCreateFeedback(`设备列表加载失败：${devicesResult.reason?.message || '未知错误'}`);
    }
  }

  function toggleModal(show) {
    byId('createModal').classList.toggle('hidden', !show);
    byId('createModal').classList.toggle('flex', show);
    showCreateFeedback('');
  }

  async function openCreateModal() {
    toggleModal(true);
    const deviceSelect = byId('createDevice');
    if (!chartData.devices.length) {
      deviceSelect.disabled = true;
      deviceSelect.innerHTML = '<option value="">设备加载中...</option>';
    }
    try {
      await loadDevices();
      renderDevices();
      if (!chartData.devices.length) {
        showCreateFeedback('当前没有可用设备，无法提交工单。请先在管理员端新增或启用设备。');
      }
    } catch (error) {
      renderDevices();
      showCreateFeedback(`设备列表加载失败：${error.message || '未知错误'}`);
    }
  }

  async function createOrder(event) {
    event.preventDefault();
    const deviceOption = byId('createDevice').selectedOptions[0];
    if (!deviceOption?.value) return showCreateFeedback('请选择一个真实设备后再提交工单。');
    const submitButton = event.submitter || byId('createForm').querySelector('button[type="submit"], button:not([type])');
    if (submitButton) submitButton.disabled = true;
    showCreateFeedback('');
    try {
      const createResponse = await window.MaintenanceApi.createWorkOrder({
        deviceId: deviceOption.value,
        deviceName: deviceOption.dataset.name,
        deviceModel: deviceOption.dataset.model,
        title: byId('createTitle').value.trim(),
        problemDesc: byId('createProblem').value.trim(),
        priority: byId('createPriority').value,
        contact: byId('createContact').value.trim() || '当前用户',
        contactPhone: byId('createPhone').value.trim(),
        status: '待处理'
      });
      await loadOrders();
      renderMetrics();
      renderTable();
      renderCharts();
      byId('createForm').reset();
      toggleModal(false);
      if (!chartData.workOrders.some(order => order.backendId === String(createResponse?.data?.id))) {
        await refresh();
      }
    } catch (error) {
      showCreateFeedback(`工单提交失败：${error.message || '未知错误'}`);
    } finally {
      if (submitButton) submitButton.disabled = false;
    }
  }

  byId('orderRows').addEventListener('click', event => {
    const button = event.target.closest('[data-order-id]');
    if (button) openDetail(button.dataset.orderId);
  });
  ['keywordInput', 'statusFilter', 'priorityFilter'].forEach(id => byId(id).addEventListener(id === 'keywordInput' ? 'input' : 'change', renderTable));
  byId('refreshBtn').addEventListener('click', refresh);
  byId('openCreateBtn').addEventListener('click', openCreateModal);
  byId('closeCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('cancelCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('createForm').addEventListener('submit', createOrder);
  window.AifixTaskCenter = { refresh };
  window.addEventListener('resize', () => { if (typeof echarts !== 'undefined') { statusChart?.resize(); trendChart?.resize(); } });
  refresh().catch(error => { byId('emptyState').textContent = `工单加载失败：${error.message || '未知错误'}`; byId('emptyState').classList.remove('hidden'); });
})();
