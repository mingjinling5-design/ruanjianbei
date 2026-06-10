(function () {
  const byId = id => document.getElementById(id);
  const chartData = window.MaintenanceChartData;
  let statusChart;
  let trendChart;
  let drawerOrder = null;
  let drawerAuditRow = null;
  let activeMoreMenuId = '';
  let activeCaseOrder = null;

  const statusFlow = {
    '待处理': { nextStatus: '处理中', nextLabel: '开始现场处理' },
    '处理中': { prevStatus: '待处理', nextStatus: '待确认', prevLabel: '退回待处理', nextLabel: '提交处理结果' },
    '待确认': { prevStatus: '处理中', nextStatus: '已关闭', prevLabel: '退回继续处理', nextLabel: '确认闭环归档' },
    '已关闭': { prevStatus: '待确认', prevLabel: '退回待确认' }
  };

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function statusClass(status) {
    return {
      '未确认': 'border-orange-200 bg-orange-50 text-orange-600',
      '待处理': 'border-orange-200 bg-orange-50 text-orange-600',
      '处理中': 'border-blue-200 bg-blue-50 text-blue-600',
      '待确认': 'border-purple-200 bg-purple-50 text-purple-600',
      '已关闭': 'border-green-200 bg-green-50 text-green-600'
    }[status] || 'border-gray-200 bg-gray-50 text-gray-600';
  }

  function displayStatus(status) {
    return ['待处理', '待确认'].includes(status) ? '未确认' : (status || '--');
  }

  function isClosed(order) {
    return displayStatus(order?.status) === '已关闭';
  }

  function orderKey(order) {
    return String(order?.id || order?.backendId || '');
  }

  function findOrder(id) {
    return chartData.workOrders.find(item => item.id === id || item.backendId === id) || null;
  }

  function closeMoreMenu() {
    activeMoreMenuId = '';
    renderTable();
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

  function unwrap(response) {
    return response && response.data !== undefined ? response.data : response;
  }

  function progress(status) {
    return { '待处理': 20, '处理中': 55, '待确认': 90, '已关闭': 100 }[status] || 0;
  }

  function setDrawerOpen(open) {
    byId('detailDrawer').classList.toggle('translate-x-full', !open);
    byId('detailDrawerBackdrop').classList.toggle('hidden', !open);
    document.body.classList.toggle('overflow-hidden', open);
  }

  function setDrawerLoading(loading) {
    byId('drawerLoading').classList.toggle('hidden', !loading);
  }

  function renderDrawerHeader() {
    byId('drawerTitle').textContent = drawerOrder.id || '工单详情';
    byId('drawerCode').textContent = drawerOrder.id || '';
    byId('drawerHeadline').textContent = `${drawerOrder.device || '--'}：${drawerOrder.fault || '--'}`;
    byId('drawerDeviceName').textContent = drawerOrder.device || '--';
    byId('drawerTeam').textContent = drawerOrder.team || '--';
    byId('drawerSubmittedAt').textContent = drawerOrder.submittedAt || '--';
    byId('drawerProgressText').textContent = `${drawerOrder.progress}%`;
    byId('drawerProgressBar').style.width = `${drawerOrder.progress}%`;
    byId('drawerPriorityTag').textContent = drawerOrder.priority || '--';
    byId('drawerPriorityTag').className = `rounded-full border px-3 py-1 text-xs font-bold ${priorityClass(drawerOrder.priority)}`;
    byId('drawerStatusTag').textContent = displayStatus(drawerOrder.status);
    byId('drawerStatusTag').className = `rounded-full border px-3 py-1 text-xs font-bold ${statusClass(displayStatus(drawerOrder.status))}`;
    byId('drawerFault').textContent = drawerOrder.fault || '--';
    byId('drawerTags').innerHTML = String(drawerOrder.fault || '').split(/[，、；;]/).map(item => item.trim()).filter(Boolean).slice(0, 6)
      .map(item => `<span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs text-blue-600">${escapeHtml(item)}</span>`).join('');
  }

  function renderDrawerTimeline() {
    const steps = [
      ['工单创建', drawerOrder.submittedAt || '--', 0],
      ['现场处理', drawerOrder.status === '待处理' ? '等待开始' : '处理中', 30],
      ['结果确认', ['待确认', '已关闭'].includes(drawerOrder.status) ? '已提交' : '等待提交', 70],
      ['闭环归档', drawerOrder.status === '已关闭' ? '已归档' : '等待归档', 100]
    ];
    byId('drawerTimeline').innerHTML = steps.map((step, index) => {
      const done = drawerOrder.progress >= step[2];
      return `<div class="drawer-timeline relative pl-8">
        <span class="absolute left-0 top-1 flex h-5 w-5 items-center justify-center rounded-full text-[10px] ${done ? 'bg-blue-600 text-white' : 'bg-gray-200 text-gray-500'}">${index + 1}</span>
        <b class="${done ? 'text-blue-700' : 'text-gray-500'}">${step[0]}</b>
        <p class="mt-1 text-xs text-gray-400">${escapeHtml(step[1])}</p>
      </div>`;
    }).join('');
  }

  function renderDrawerStepAction() {
    const action = statusFlow[drawerOrder.status] || {};
    byId('drawerStepActionPanel').innerHTML = `
      <p class="text-xs leading-5 text-blue-700">状态变更会同步到后端，管理员端和员工端会看到一致结果。</p>
      <div class="mt-3 grid grid-cols-2 gap-2">
        <button id="drawerRollbackStepBtn" class="rounded-lg border px-3 py-2 text-sm font-bold ${action.prevStatus ? 'border-orange-200 bg-white text-orange-600 hover:bg-orange-50' : 'cursor-not-allowed border-gray-200 bg-gray-100 text-gray-400'}" ${action.prevStatus ? '' : 'disabled'}><i class="fa-solid fa-arrow-rotate-left mr-1.5"></i>${action.prevLabel || '不可回退'}</button>
        <button id="drawerConfirmNextStepBtn" class="rounded-lg px-3 py-2 text-sm font-bold ${action.nextStatus ? 'bg-blue-600 text-white hover:bg-blue-700' : 'cursor-not-allowed border border-gray-200 bg-gray-100 text-gray-400'}" ${action.nextStatus ? '' : 'disabled'}><i class="fa-solid fa-check mr-1.5"></i>${action.nextLabel || '已完成归档'}</button>
      </div>`;
    byId('drawerRollbackStepBtn').addEventListener('click', () => action.prevStatus && updateDrawerStatus(action.prevStatus));
    byId('drawerConfirmNextStepBtn').addEventListener('click', () => action.nextStatus && updateDrawerStatus(action.nextStatus));
  }

  function renderDrawerAudit() {
    const status = drawerAuditRow?.status || '未提交';
    const styles = {
      '待审核': 'border-orange-200 bg-orange-50 text-orange-600',
      '已通过': 'border-green-200 bg-green-50 text-green-600',
      '已驳回': 'border-red-200 bg-red-50 text-red-600'
    };
    byId('drawerAuditStatusTag').textContent = status;
    byId('drawerAuditStatusTag').className = `rounded-full border px-3 py-1 text-xs font-bold ${styles[status] || 'border-slate-200 bg-white text-slate-500'}`;
    byId('drawerAuditHint').textContent = drawerAuditRow
      ? `最近提交：${drawerAuditRow.submitTime || '--'}，审核状态：${status}`
      : '填写处理记录后可提交管理员审核。';
  }

  async function loadDrawerAudit() {
    try {
      const rows = unwrap(await window.MaintenanceApi.listExperienceSubmissions({ keyword: drawerOrder.id }));
      drawerAuditRow = Array.isArray(rows) ? rows.find(item => item.relatedOrder === drawerOrder.id) || null : null;
      renderDrawerAudit();
    } catch (error) {
      byId('drawerAuditHint').textContent = error.message || '审核状态加载失败';
    }
  }

  function syncDrawerOrder(nextOrder) {
    drawerOrder = { ...nextOrder, progress: Number(nextOrder.progress ?? progress(nextOrder.status)) };
    const index = chartData.workOrders.findIndex(item => item.id === drawerOrder.id || item.backendId === drawerOrder.backendId);
    if (index >= 0) chartData.workOrders[index] = { ...chartData.workOrders[index], ...drawerOrder };
  }

  async function updateDrawerStatus(nextStatus) {
    if (!drawerOrder) return;
    const targetId = drawerOrder.backendId || drawerOrder.id;
    try {
      const response = nextStatus === '已关闭'
        ? await window.MaintenanceApi.closeWorkOrder(targetId)
        : await window.MaintenanceApi.updateWorkOrder(targetId, { status: nextStatus });
      syncDrawerOrder({ ...drawerOrder, ...chartData.normalizeWorkOrder(unwrap(response)), status: nextStatus, progress: progress(nextStatus) });
      renderDrawerHeader();
      renderDrawerTimeline();
      renderDrawerStepAction();
      renderMetrics();
      renderTable();
      renderCharts();
    } catch (error) {
      byId('drawerStepActionPanel').insertAdjacentHTML('beforeend', `<p class="mt-2 text-xs text-red-600">${escapeHtml(error.message || '状态更新失败')}</p>`);
    }
  }

  async function submitDrawerAudit() {
    if (!drawerOrder) return;
    try {
      const process = byId('drawerAuditNote').value.trim() || `当前工单状态：${drawerOrder.status}，处理进度：${drawerOrder.progress}%。`;
      await window.MaintenanceApi.updateWorkOrder(drawerOrder.backendId || drawerOrder.id, { record: process });
      drawerAuditRow = unwrap(await window.MaintenanceApi.submitExperience({
        title: `${drawerOrder.device} ${drawerOrder.fault}处理复盘`,
        deviceName: drawerOrder.device,
        deviceModel: drawerOrder.type,
        faultPhenomenon: drawerOrder.fault,
        process,
        summary: '现场人员已完成处理记录提交，等待管理员审核。',
        relatedOrder: drawerOrder.id
      }));
      renderDrawerAudit();
      byId('drawerAuditHint').textContent = '已提交到管理员端经验审核。';
    } catch (error) {
      byId('drawerAuditHint').textContent = error.message || '提交审核失败';
    }
  }

  function prepareCaseForm(order, mode = 'detail') {
    activeCaseOrder = order;
    const note = byId('drawerAuditNote');
    if (note) {
      const defaultText = [
        `关联工单：${order.id}`,
        `设备：${order.device || '--'}`,
        `故障现象：${order.fault || '--'}`,
        '',
        '经典案例处理过程：'
      ].join('\n');
      note.value = mode === 'menu' || !note.value.trim() ? defaultText : note.value;
    }
    const hint = byId('drawerAuditHint');
    if (hint) hint.textContent = '已预填工单信息，请补充经典案例处理过程后提交管理员审核。';
    byId('drawerCaseUploadPanel')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  async function openDetail(id) {
    setDrawerOpen(true);
    setDrawerLoading(true);
    byId('drawerTitle').textContent = id;
    byId('drawerHeadline').textContent = '正在加载工单';
    byId('drawerFault').textContent = '';
    try {
      const cached = chartData.workOrders.find(item => item.id === id || item.backendId === id);
      const row = cached || chartData.normalizeWorkOrder(unwrap(await window.MaintenanceApi.getWorkOrderDetail(id)));
      syncDrawerOrder(row);
      renderDrawerHeader();
      renderDrawerTimeline();
      renderDrawerStepAction();
      renderDrawerAudit();
      await loadDrawerAudit();
      if (activeCaseOrder && orderKey(activeCaseOrder) === orderKey(drawerOrder)) {
        prepareCaseForm(drawerOrder, 'menu');
      }
    } catch (error) {
      byId('drawerHeadline').textContent = '工单加载失败';
      byId('drawerFault').textContent = error.message || '未找到对应工单。';
    } finally {
      setDrawerLoading(false);
    }
  }

  async function openCaseUpload(id) {
    const cached = findOrder(id);
    activeCaseOrder = cached || { id };
    await openDetail(id);
    if (drawerOrder) prepareCaseForm(drawerOrder, 'menu');
  }

  async function cancelOrder(id) {
    const order = findOrder(id);
    if (!order || isClosed(order)) return;
    const confirmed = window.confirm(`确认撤单 ${order.id} 吗？撤单后工单将进入已关闭状态。`);
    if (!confirmed) return;
    const targetId = order.backendId || order.id;
    try {
      const response = await window.MaintenanceApi.closeWorkOrder(targetId, { record: '员工端撤单，工单关闭。' });
      const normalized = chartData.normalizeWorkOrder(unwrap(response));
      const index = chartData.workOrders.findIndex(item => item.id === order.id || item.backendId === order.backendId);
      if (index >= 0) chartData.workOrders[index] = { ...chartData.workOrders[index], ...normalized, status: '已关闭', progress: 100 };
      if (drawerOrder && (drawerOrder.id === order.id || drawerOrder.backendId === order.backendId)) {
        syncDrawerOrder(chartData.workOrders[index]);
        renderDrawerHeader();
        renderDrawerTimeline();
        renderDrawerStepAction();
      }
      activeMoreMenuId = '';
      renderMetrics();
      renderTable();
      renderCharts();
    } catch (error) {
      window.alert(`撤单失败：${error.message || '未知错误'}`);
    }
  }

  function filteredRows() {
    const keyword = byId('keywordInput').value.trim();
    const status = byId('statusFilter').value;
    const priority = byId('priorityFilter').value;
    return chartData.workOrders.filter(order => {
      const haystack = `${order.id} ${order.device} ${order.fault} ${order.team}`;
      return (!keyword || haystack.includes(keyword)) && (!status || displayStatus(order.status) === status) && (!priority || order.priority === priority);
    });
  }

  function renderMetrics() {
    const counts = chartData.countBy(chartData.workOrders, item => displayStatus(item.status));
    const items = [
      ['全部工单', chartData.workOrders.length, 'text-blue-600 bg-blue-50'],
      ['未确认', counts['未确认'] || 0, 'text-orange-600 bg-orange-50'],
      ['处理中', counts['处理中'] || 0, 'text-indigo-600 bg-indigo-50'],
      ['已关闭', counts['已关闭'] || 0, 'text-green-600 bg-green-50']
    ];
    byId('metricGrid').innerHTML = items.map(item => `<div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm"><div class="text-xs font-bold text-gray-500">${item[0]}</div><div class="mt-2 text-3xl font-extrabold ${item[2]} inline-block rounded-lg px-2">${item[1]}</div></div>`).join('');
  }

  function renderTable() {
    const rows = filteredRows();
    byId('orderRows').innerHTML = rows.map(order => {
      const key = orderKey(order);
      const closed = isClosed(order);
      const menuOpen = activeMoreMenuId === key;
      return `<tr>
      <td class="font-mono text-xs text-gray-500">${escapeHtml(order.id)}</td>
      <td><b>${escapeHtml(order.device)}</b><div class="mt-1 text-xs text-gray-400">${escapeHtml(order.type)}</div></td>
      <td class="max-w-[340px] truncate">${escapeHtml(order.fault)}</td>
      <td><span class="rounded border px-2 py-1 text-xs font-bold ${priorityClass(order.priority)}">${escapeHtml(order.priority)}</span></td>
      <td><span class="rounded border px-2 py-1 text-xs font-bold ${statusClass(displayStatus(order.status))}">${escapeHtml(displayStatus(order.status))}</span></td>
      <td>${escapeHtml(order.team)}</td><td class="text-xs text-gray-500">${escapeHtml(order.submittedAt)}</td>
      <td>
        <div class="relative flex items-center gap-2 whitespace-nowrap">
          <button data-action="view" data-order-id="${escapeHtml(order.id)}" class="font-bold text-blue-600 hover:underline">查看</button>
          <button data-action="cancel" data-order-id="${escapeHtml(order.id)}" class="${closed ? 'cursor-not-allowed text-gray-300' : 'font-bold text-red-500 hover:underline'}" ${closed ? 'disabled' : ''}>撤单</button>
          <button data-action="more" data-order-id="${escapeHtml(order.id)}" class="rounded border border-gray-200 px-2 py-1 text-xs font-bold text-gray-600 hover:bg-gray-50">更多</button>
          <div class="${menuOpen ? '' : 'hidden'} absolute right-0 top-8 z-30 w-40 rounded-lg border border-gray-100 bg-white p-1 text-left shadow-lg">
            <button data-action="case-upload" data-order-id="${escapeHtml(order.id)}" class="block w-full rounded-md px-3 py-2 text-left text-xs font-bold text-gray-700 hover:bg-blue-50 hover:text-blue-700">反馈的经典案例上传</button>
          </div>
        </div>
      </td>
    </tr>`;
    }).join('');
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
    const displayCounts = chartData.countBy(chartData.workOrders, item => displayStatus(item.status));
    const displayDistribution = ['未确认', '处理中', '已关闭'].map(status => ({ name: status, value: displayCounts[status] || 0 }));
    const trend = chartData.orderTrend();
    statusChart ||= echarts.init(byId('statusChart'));
    trendChart ||= echarts.init(byId('trendChart'));
    statusChart.setOption({ tooltip: { trigger: 'item' }, legend: { bottom: 0 }, series: [{ type: 'pie', radius: ['44%', '68%'], data: displayDistribution.length ? displayDistribution : distribution }] });
    trendChart.setOption({ tooltip: { trigger: 'axis' }, grid: { left: 35, right: 18, top: 15, bottom: 25 }, xAxis: { type: 'category', data: trend.days }, yAxis: { type: 'value', minInterval: 1 }, series: [{ name: '提交工单', type: 'line', smooth: true, data: trend.submitted, itemStyle: { color: '#2563eb' } }] });
  }

  function renderDevices() {
    const deviceSelect = byId('createDevice');
    deviceSelect.disabled = chartData.devices.length === 0;
    deviceSelect.innerHTML = chartData.devices.length
      ? chartData.devices.map(item => `<option value="${escapeHtml(item.backendId || item.id)}" data-name="${escapeHtml(item.name)}" data-model="${escapeHtml(item.model)}">${escapeHtml(item.name)} / ${escapeHtml(item.model)}</option>`).join('')
      : '<option value="">暂无可用设备，请联系管理员新增或启用设备</option>';
  }

  async function loadOrders() {
    const response = await window.MaintenanceApi.listWorkOrders();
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
    if (!button) return;
    const action = button.dataset.action || 'view';
    const id = button.dataset.orderId;
    if (action === 'view') openDetail(id);
    if (action === 'cancel') cancelOrder(id);
    if (action === 'more') {
      activeMoreMenuId = activeMoreMenuId === id ? '' : id;
      renderTable();
    }
    if (action === 'case-upload') {
      activeMoreMenuId = '';
      renderTable();
      openCaseUpload(id);
    }
  });
  document.addEventListener('click', event => {
    if (!event.target.closest('[data-action="more"]') && !event.target.closest('[data-action="case-upload"]')) {
      if (activeMoreMenuId) closeMoreMenu();
    }
  });
  ['keywordInput', 'statusFilter', 'priorityFilter'].forEach(id => byId(id).addEventListener(id === 'keywordInput' ? 'input' : 'change', renderTable));
  byId('refreshBtn').addEventListener('click', refresh);
  byId('openCreateBtn').addEventListener('click', openCreateModal);
  byId('closeCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('cancelCreateBtn').addEventListener('click', () => toggleModal(false));
  byId('createForm').addEventListener('submit', createOrder);
  byId('closeDetailDrawerBtn').addEventListener('click', () => setDrawerOpen(false));
  byId('detailDrawerBackdrop').addEventListener('click', () => setDrawerOpen(false));
  byId('drawerSubmitAuditBtn').addEventListener('click', submitDrawerAudit);
  window.addEventListener('keydown', event => {
    if (event.key === 'Escape') setDrawerOpen(false);
  });
  window.addEventListener('resize', () => { if (typeof echarts !== 'undefined') { statusChart?.resize(); trendChart?.resize(); } });
  refresh().catch(error => { byId('emptyState').textContent = `工单加载失败：${error.message || '未知错误'}`; byId('emptyState').classList.remove('hidden'); });
})();
