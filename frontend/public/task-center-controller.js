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
      '待处理': 'border-orange-200 bg-orange-50 text-orange-600',
      '处理中': 'border-blue-200 bg-blue-50 text-blue-600',
      '待确认': 'border-purple-200 bg-purple-50 text-purple-600',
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
    byId('emptyState').classList.toggle('hidden', rows.length > 0);
    byId('tableSummary').textContent = `共 ${rows.length} 条`;
  }

  function renderCharts() {
    const distribution = chartData.statusDistribution();
    const trend = chartData.orderTrend();
    statusChart ||= echarts.init(byId('statusChart'));
    trendChart ||= echarts.init(byId('trendChart'));
    statusChart.setOption({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: [{ type: 'pie', radius: ['44%', '68%'], data: distribution }] });
    trendChart.setOption({ tooltip: { trigger: 'axis' }, grid: { left: 35, right: 18, top: 15, bottom: 25 }, xAxis: { type: 'category', data: trend.days }, yAxis: { type: 'value', minInterval: 1 }, series: [{ name: '提交工单', type: 'line', smooth: true, data: trend.submitted, itemStyle: { color: '#2563eb' } }] });
  }

  function renderDevices() {
    byId('createDevice').innerHTML = chartData.devices.length
      ? chartData.devices.map(item => `<option value="${escapeHtml(item.backendId || item.id)}" data-name="${escapeHtml(item.name)}" data-model="${escapeHtml(item.model)}">${escapeHtml(item.name)} / ${escapeHtml(item.model)}</option>`).join('')
      : '<option value="">暂无设备，请联系管理员新增</option>';
  }

  async function refresh() {
    await chartData.refresh();
    renderMetrics();
    renderTable();
    renderCharts();
    renderDevices();
  }

  function toggleModal(show) {
    byId('createModal').classList.toggle('hidden', !show);
    byId('createModal').classList.toggle('flex', show);
    byId('createFeedback').textContent = '';
  }

  async function createOrder(event) {
    event.preventDefault();
    const deviceOption = byId('createDevice').selectedOptions[0];
    if (!deviceOption?.value) return byId('createFeedback').textContent = '请先联系管理员新增设备。';
    try {
      await window.MaintenanceApi.createWorkOrder({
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
      byId('createForm').reset();
      toggleModal(false);
      await refresh();
    } catch (error) {
      byId('createFeedback').textContent = error.message || '工单提交失败';
    }
  }

  byId('orderRows').addEventListener('click', event => {
    const button = event.target.closest('[data-order-id]');
    if (button) openDetail(button.dataset.orderId);
  });
  ['keywordInput', 'statusFilter', 'priorityFilter'].forEach(id => byId(id).addEventListener(id === 'keywordInput' ? 'input' : 'change', renderTable));
  byId('refreshBtn').addEventListener('click', refresh);
  byId('openCreateBtn').addEventListener('click', () => toggleModal(true));
  byId('closeCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('cancelCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('createForm').addEventListener('submit', createOrder);
  window.addEventListener('resize', () => { statusChart?.resize(); trendChart?.resize(); });
  refresh().catch(error => { byId('emptyState').textContent = error.message || '工单加载失败'; byId('emptyState').classList.remove('hidden'); });
})();
