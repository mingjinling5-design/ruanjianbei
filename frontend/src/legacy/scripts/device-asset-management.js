(function () {
  const state = {
    page: 1,
    pageSize: Number(localStorage.getItem('aifix:device-page-size') || 10),
    total: 0,
    rows: [],
    selected: new Set(),
    editingId: '',
    cardFilter: '',
    columns: JSON.parse(localStorage.getItem('aifix:device-columns') || 'null') || {
      code: true,
      name: true,
      type: true,
      model: true,
      area: true,
      department: true,
      runningStatus: true,
      lastInspectionAt: true,
      nextMaintenanceAt: true,
      actions: true
    }
  };

  const columnDefs = [
    ['code', '设备编号'],
    ['name', '设备名称'],
    ['type', '设备类型'],
    ['model', '规格型号'],
    ['area', '所属区域'],
    ['department', '使用部门'],
    ['runningStatus', '运行状态'],
    ['lastInspectionAt', '最近检修'],
    ['nextMaintenanceAt', '下次保养'],
    ['actions', '操作']
  ];

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;',
      '<': '&lt;',
      '>': '&gt;',
      '"': '&quot;',
      "'": '&#39;'
    }[char]));
  }

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  async function api(method, path, options = {}) {
    return unwrap(await window.MaintenanceApi.requestEndpoint(
      { method, path: `/api${path}` },
      { method, data: options.data, params: options.params, strict: true }
    ));
  }

  function show(message, type = 'info') {
    const el = byId('deviceActionFeedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-100 bg-blue-50 text-blue-700',
      success: 'border-green-100 bg-green-50 text-green-700',
      warn: 'border-orange-100 bg-orange-50 text-orange-700',
      error: 'border-red-100 bg-red-50 text-red-600'
    };
    el.textContent = message || '';
    el.className = `mb-3 rounded-lg border px-3 py-2 text-xs ${message ? '' : 'hidden'} ${styles[type] || styles.info}`;
  }

  function normalizeRow(row) {
    return {
      id: String(row.id || ''),
      code: row.deviceCode || row.code || '',
      name: row.deviceName || row.name || '',
      type: row.type || row.category || '',
      model: row.model || row.deviceModel || '',
      area: row.area || row.manufacturer || '',
      department: row.department || row.dept || '',
      runningStatus: row.runningStatus || (Number(row.status) === 0 ? '停用' : '运行中'),
      lastInspectionAt: row.lastInspectionAt || row.lastRepair || '',
      nextMaintenanceAt: row.nextMaintenanceAt || row.nextMaintenance || '',
      attachmentOriginalName: row.attachmentOriginalName || '',
      attachmentUrl: row.attachmentUrl || ''
    };
  }

  function statusBadge(status) {
    if (status === '检修中') return 'border-orange-200 bg-orange-50 text-orange-600';
    if (status === '异常') return 'border-red-200 bg-red-50 text-red-600';
    if (status === '停用') return 'border-gray-200 bg-gray-50 text-gray-500';
    return 'border-green-200 bg-green-50 text-green-600';
  }

  function validateDateRange(startId, endId, label) {
    const start = byId(startId)?.value || '';
    const end = byId(endId)?.value || '';
    if (start && !/^\d{4}-\d{2}-\d{2}$/.test(start)) return `${label}开始日期格式不正确`;
    if (end && !/^\d{4}-\d{2}-\d{2}$/.test(end)) return `${label}结束日期格式不正确`;
    if (start && end && start > end) return `${label}开始日期不能晚于结束日期`;
    return '';
  }

  function validateFilters() {
    const keyword = byId('deviceKeywordInput')?.value.trim() || '';
    if (keyword.length > 80) return '设备名称/编号不能超过 80 个字符';
    return validateDateRange('deviceLastInspectionStart', 'deviceLastInspectionEnd', '最近检修')
      || validateDateRange('deviceNextMaintenanceStart', 'deviceNextMaintenanceEnd', '下次保养');
  }

  function params() {
    const runningStatus = state.cardFilter || byId('deviceRunningStatusFilter')?.value || '';
    return {
      page: state.page,
      pageSize: state.pageSize,
      keyword: byId('deviceKeywordInput')?.value.trim() || '',
      type: byId('deviceTypeFilter')?.value || '',
      area: byId('deviceAreaFilter')?.value || '',
      department: byId('deviceDeptFilter')?.value || '',
      runningStatus,
      lastInspectionStart: byId('deviceLastInspectionStart')?.value || '',
      lastInspectionEnd: byId('deviceLastInspectionEnd')?.value || '',
      nextMaintenanceStart: byId('deviceNextMaintenanceStart')?.value || '',
      nextMaintenanceEnd: byId('deviceNextMaintenanceEnd')?.value || ''
    };
  }

  async function load() {
    const error = validateFilters();
    if (error) {
      show(error, 'error');
      return;
    }
    try {
      const [pageData, stats] = await Promise.all([
        api('GET', '/devices', { params: params() }),
        api('GET', '/devices/statistics', { params: params() })
      ]);
      state.rows = (pageData.records || []).map(normalizeRow);
      state.total = Number(pageData.total || 0);
      state.page = Number(pageData.page || state.page);
      state.pageSize = Number(pageData.pageSize || state.pageSize);
      state.selected.clear();
      renderTable();
      renderPager();
      renderSummary(stats);
      renderCharts(stats);
      refreshFilterOptions();
    } catch (error) {
      show(`查询失败：${error.message || '请稍后重试'}`, 'error');
    }
  }

  function visibleColumns() {
    return columnDefs.filter(([key]) => state.columns[key]);
  }

  function renderTable() {
    const table = byId('device-table');
    if (!table) return;
    const cols = visibleColumns();
    table.innerHTML = `
      <thead>
        <tr>
          <th><input id="deviceSelectAll" type="checkbox"></th>
          ${cols.map(([, label]) => `<th>${escapeHtml(label)}</th>`).join('')}
        </tr>
      </thead>
      <tbody>
        ${state.rows.map(row => `
          <tr data-device-id="${escapeHtml(row.id)}">
            <td><input data-device-select="${escapeHtml(row.id)}" type="checkbox" ${state.selected.has(row.id) ? 'checked' : ''}></td>
            ${cols.map(([key]) => renderCell(row, key)).join('')}
          </tr>
        `).join('') || `<tr><td colspan="${cols.length + 1}" class="py-8 text-center text-gray-400">没有符合条件的设备</td></tr>`}
      </tbody>
    `;
    byId('deviceSelectAll')?.addEventListener('change', event => {
      if (event.target.checked) state.rows.forEach(row => state.selected.add(row.id));
      else state.selected.clear();
      renderTable();
      renderSelection();
    });
    table.querySelectorAll('[data-device-select]').forEach(input => {
      input.addEventListener('change', event => {
        const id = event.target.dataset.deviceSelect;
        if (event.target.checked) state.selected.add(id);
        else state.selected.delete(id);
        renderSelection();
      });
    });
    renderSelection();
  }

  function renderCell(row, key) {
    if (key === 'runningStatus') {
      return `<td><span class="${statusBadge(row.runningStatus)} rounded border px-2 py-0.5 text-xs">${escapeHtml(row.runningStatus)}</span></td>`;
    }
    if (key === 'actions') {
      return `<td class="space-x-2 text-xs">
        <button data-device-action="view" data-id="${row.id}" class="text-blue-600 hover:underline">查看</button>
        <button data-device-action="edit" data-id="${row.id}" class="text-blue-600 hover:underline">编辑</button>
        <button data-device-action="history" data-id="${row.id}" class="text-blue-600 hover:underline">履历</button>
        <button data-device-action="more" data-id="${row.id}" class="text-blue-600 hover:underline">更多</button>
      </td>`;
    }
    return `<td>${escapeHtml(row[key] || '--')}</td>`;
  }

  function renderSelection() {
    let bar = byId('deviceBatchBar');
    if (bar) bar.remove();
  }

  function renderPager() {
    const totalPages = Math.max(1, Math.ceil(state.total / state.pageSize));
    const holder = byId('device-table-total')?.parentElement;
    if (!holder) return;
    holder.innerHTML = `
      <div id="device-table-total">共 ${state.total} 条 / 台账 ${state.total} 台</div>
      <div class="flex items-center space-x-2">
        <button id="devicePrevPage" class="w-7 h-7 border border-gray-200 rounded bg-white ${state.page <= 1 ? 'text-gray-300' : 'text-gray-600'}">‹</button>
        <button class="w-7 h-7 border border-brandBlue bg-brandBlue text-white rounded">${state.page}</button>
        <button id="deviceNextPage" class="w-7 h-7 border border-gray-200 rounded bg-white ${state.page >= totalPages ? 'text-gray-300' : 'text-gray-600'}">›</button>
        <select id="devicePageSize" class="border border-gray-200 rounded py-1 px-2 bg-white text-gray-600 outline-none">
          ${[10, 20, 50, 100].map(size => `<option value="${size}" ${size === state.pageSize ? 'selected' : ''}>${size} 条/页</option>`).join('')}
        </select>
        <span>跳至</span>
        <input id="deviceJumpPage" type="number" min="1" max="${totalPages}" class="w-12 border border-gray-200 rounded py-1 text-center outline-none" value="${state.page}">
        <span>页 / ${totalPages}</span>
      </div>
    `;
    byId('devicePrevPage')?.addEventListener('click', () => { if (state.page > 1) { state.page -= 1; load(); } });
    byId('deviceNextPage')?.addEventListener('click', () => { if (state.page < totalPages) { state.page += 1; load(); } });
    byId('devicePageSize')?.addEventListener('change', event => {
      state.pageSize = Number(event.target.value);
      localStorage.setItem('aifix:device-page-size', String(state.pageSize));
      state.page = 1;
      load();
    });
    byId('deviceJumpPage')?.addEventListener('keydown', event => {
      if (event.key !== 'Enter') return;
      const next = Math.max(1, Math.min(totalPages, Number(event.target.value || 1)));
      state.page = next;
      load();
    });
  }

  function renderSummary(stats) {
    const cards = stats?.cards || {};
    setText('device-total-count', cards.total || 0);
    setText('device-running-count', cards.running || 0);
    setText('device-repairing-count', cards.repairing || 0);
    setText('device-abnormal-count', cards.abnormalOrStopped || 0);
    setText('device-maintenance-count', cards.maintenanceDue || 0);
    setText('device-total-basis', `设备档案共 ${cards.total || 0} 台，数据来自后端`);
    setText('device-running-basis', `状态包含“运行”共 ${cards.running || 0} 台`);
    setText('device-repairing-basis', `状态包含“检修”共 ${cards.repairing || 0} 台`);
    setText('device-abnormal-basis', `异常/停用状态共 ${cards.abnormalOrStopped || 0} 台`);
    setText('device-maintenance-basis', `15 天内保养计划共 ${cards.maintenanceDue || 0} 台`);
  }

  function setText(id, value) {
    const el = byId(id);
    if (el) el.textContent = String(value);
  }

  function renderCharts(stats) {
    if (!window.echarts || !stats) return;
    renderChart('chart-status-trend', {
      tooltip: { trigger: 'item' },
      xAxis: { type: 'category', data: (stats.statusOverview || []).map(item => item.name) },
      yAxis: { type: 'value' },
      series: [{ type: 'bar', data: (stats.statusOverview || []).map(item => item.value), itemStyle: { color: '#2563eb' } }]
    }, item => {
      state.cardFilter = item.name === '异常/停用' ? '异常' : item.name;
      state.page = 1;
      load();
    });
    renderChart('chart-type-pie', {
      tooltip: { trigger: 'item' },
      series: [{ type: 'pie', radius: ['50%', '75%'], data: stats.typeDistribution || [] }]
    }, item => {
      byId('deviceTypeFilter').value = item.name;
      state.page = 1;
      load();
    });
    renderChart('chart-expire-bar', {
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: (stats.maintenanceDueDistribution || []).map(item => item.name) },
      yAxis: { type: 'value' },
      series: [{ type: 'bar', data: (stats.maintenanceDueDistribution || []).map(item => item.value), itemStyle: { color: '#3b82f6' } }]
    });
  }

  function renderChart(id, option, clickHandler) {
    const el = byId(id);
    if (!el) return;
    const chart = window.echarts.getInstanceByDom(el) || window.echarts.init(el);
    chart.setOption(option, true);
    chart.off('click');
    if (clickHandler) chart.on('click', clickHandler);
  }

  function refreshFilterOptions() {
    fillSelect('deviceTypeFilter', unique('type'));
    fillSelect('deviceAreaFilter', unique('area'));
    fillSelect('deviceDeptFilter', unique('department'));
    fillSelect('deviceRunningStatusFilter', ['运行中', '检修中', '异常', '停用']);
  }

  function unique(key) {
    return Array.from(new Set(state.rows.map(row => row[key]).filter(Boolean))).sort((a, b) => a.localeCompare(b, 'zh-CN'));
  }

  function fillSelect(id, values) {
    const select = byId(id);
    if (!select) return;
    const current = select.value;
    select.innerHTML = '<option value="">请选择</option>' + values.map(value => `<option value="${escapeHtml(value)}">${escapeHtml(value)}</option>`).join('');
    if (values.includes(current)) select.value = current;
  }

  function validateDevicePayload(payload) {
    const required = [
      ['deviceCode', '设备编号不能为空'],
      ['deviceName', '设备名称不能为空'],
      ['category', '设备类型不能为空'],
      ['area', '所属区域不能为空']
    ];
    for (const [key, message] of required) {
      if (!String(payload[key] || '').trim()) return message;
    }
    if (payload.lastInspectionAt && !/^\d{4}-\d{2}-\d{2}$/.test(payload.lastInspectionAt)) return '最近检修日期格式不正确';
    if (payload.nextMaintenanceAt && !/^\d{4}-\d{2}-\d{2}$/.test(payload.nextMaintenanceAt)) return '下次保养日期格式不正确';
    return '';
  }

  function collectFormPayload() {
    return {
      deviceCode: byId('newDeviceCode')?.value.trim() || '',
      deviceName: byId('newDeviceName')?.value.trim() || '',
      category: byId('newDeviceType')?.value.trim() || '',
      deviceModel: byId('newDeviceModel')?.value.trim() || '--',
      area: byId('newDeviceArea')?.value.trim() || '',
      department: byId('newDeviceDept')?.value.trim() || '',
      runningStatus: byId('newDeviceStatus')?.value || '运行中',
      lastInspectionAt: byId('newDeviceLastRepair')?.value || '',
      nextMaintenanceAt: byId('newDeviceNextMaintenance')?.value || ''
    };
  }

  function openForm(row) {
    const panel = byId('addDevicePanel');
    panel?.classList.remove('hidden');
    state.editingId = row?.id || '';
    setText('deviceFormTitle', state.editingId ? '编辑设备' : '新增设备');
    byId('newDeviceCode').value = row?.code || '';
    byId('newDeviceName').value = row?.name || '';
    byId('newDeviceType').value = row?.type || '';
    byId('newDeviceModel').value = row?.model || '';
    byId('newDeviceArea').value = row?.area || '';
    byId('newDeviceDept').value = row?.department || '';
    byId('newDeviceStatus').value = row?.runningStatus || '运行中';
    byId('newDeviceLastRepair').value = row?.lastInspectionAt || '';
    byId('newDeviceNextMaintenance').value = row?.nextMaintenanceAt || '';
  }

  async function submitForm(event) {
    event.preventDefault();
    event.stopImmediatePropagation();
    const payload = collectFormPayload();
    const error = validateDevicePayload(payload);
    if (error) {
      show(error, 'error');
      return;
    }
    try {
      const saved = state.editingId
        ? await api('PUT', `/devices/${encodeURIComponent(state.editingId)}`, { data: payload })
        : await api('POST', '/devices', { data: payload });
      const file = byId('newDeviceAttachment')?.files?.[0];
      if (file && saved.id) await uploadAttachment(saved.id, file);
      show(state.editingId ? '设备已更新' : '设备已新增', 'success');
      state.editingId = '';
      byId('addDeviceForm')?.reset();
      byId('addDevicePanel')?.classList.add('hidden');
      load();
    } catch (error) {
      show(`保存失败：${error.message || '请稍后重试'}`, 'error');
    }
  }

  async function uploadAttachment(id, file) {
    if (file.size > 20 * 1024 * 1024) throw new Error('附件不能超过 20MB');
    const form = new FormData();
    form.append('file', file);
    await api('POST', `/devices/${encodeURIComponent(id)}/attachments`, { data: form });
  }

  async function batch(action) {
    const ids = Array.from(state.selected);
    if (!ids.length) {
      show('请先选择设备', 'error');
      return;
    }
    if (action === 'export') {
      exportLedger('csv', ids);
      return;
    }
    if (action === 'edit') {
      const department = window.AifixPrompt?.open
        ? await window.AifixPrompt.open('请输入选中设备的使用部门。', '', {
          title: '批量编辑使用部门',
          inputLabel: '使用部门',
          placeholder: '例如：动力车间',
          hint: '保存后会同步更新当前选中的设备台账。'
        })
        : null;
      if (!department) return;
      await batchRequest('edit', { department });
      return;
    }
    if (action === 'status') {
      const runningStatus = window.AifixPrompt?.open
        ? await window.AifixPrompt.open('请选择或输入选中设备的新运行状态。', '运行中', {
          title: '批量修改运行状态',
          inputLabel: '运行状态',
          placeholder: '运行中 / 检修中 / 异常 / 停用',
          hint: '状态会同步影响设备台账、健康风险和维护提醒。'
        })
        : null;
      if (!runningStatus) return;
      await batchRequest('status', { runningStatus });
      return;
    }
    const confirmed = action === 'delete' && window.AifixConfirm?.open
      ? await window.AifixConfirm.open(`确认删除选中的 ${ids.length} 台设备？`, {
        title: '批量删除设备',
        hint: '删除后设备会从设备台账中移除，相关历史数据将按系统归档策略保留。',
        confirmLabel: `删除 ${ids.length} 台设备`
      })
      : false;
    if (confirmed) {
      await batchRequest('delete', {});
    }
  }

  async function batchRequest(action, payload) {
    try {
      await api('POST', '/devices/batch', { data: { action, ids: Array.from(state.selected), payload } });
      show('批量操作成功', 'success');
      load();
    } catch (error) {
      show(`批量操作失败：${error.message || '请稍后重试'}`, 'error');
    }
  }

  function exportLedger(format = 'csv', ids = []) {
    const query = new URLSearchParams({ ...params(), format });
    if (ids.length) query.set('ids', ids.join(','));
    const token = localStorage.getItem('token') || '';
    fetch(`/api/devices/export?${query.toString()}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    }).then(response => {
      if (!response.ok) throw new Error('导出失败');
      return response.blob();
    }).then(blob => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `设备台账.${format}`;
      link.click();
      URL.revokeObjectURL(url);
      show('导出台账成功', 'success');
    }).catch(error => show(error.message || '导出失败', 'error'));
  }

  function injectControls() {
    const formTitle = byId('addDevicePanel')?.querySelector('h3');
    if (formTitle) formTitle.id = 'deviceFormTitle';
    const form = byId('addDeviceForm');
    if (form && !byId('newDeviceAttachment')) {
      form.insertAdjacentHTML('beforeend', `
        <input id="newDeviceAttachment" type="file" class="col-span-3 rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs" accept=".jpg,.jpeg,.png,.webp,.pdf,.doc,.docx,.xls,.xlsx,.txt,.md">
      `);
    }
    byId('addDeviceBtn')?.classList.remove('hidden');
    byId('addDeviceBtn')?.addEventListener('click', event => {
      event.preventDefault();
      event.stopImmediatePropagation();
      openForm(null);
    }, true);
    form?.addEventListener('submit', submitForm, true);
  }

  function bindEvents() {
    byId('deviceQueryBtn')?.addEventListener('click', event => {
      event.preventDefault();
      state.page = 1;
      state.cardFilter = '';
      load();
    }, true);
    byId('deviceResetBtn')?.addEventListener('click', event => {
      event.preventDefault();
      ['deviceKeywordInput', 'deviceTypeFilter', 'deviceAreaFilter', 'deviceStatusFilter', 'deviceDeptFilter', 'deviceRunningStatusFilter', 'deviceLastInspectionStart', 'deviceLastInspectionEnd', 'deviceNextMaintenanceStart', 'deviceNextMaintenanceEnd']
        .forEach(id => { const el = byId(id); if (el) el.value = ''; });
      state.page = 1;
      state.cardFilter = '';
      load();
    }, true);
    byId('exportDeviceBtn')?.addEventListener('click', event => {
      event.preventDefault();
      exportLedger('csv');
    }, true);
    byId('deviceExportXlsxBtn')?.addEventListener('click', () => exportLedger('xlsx'));
    byId('deviceColumnBtn')?.addEventListener('click', configureColumns);
    ['deviceRunningStatusFilter', 'deviceLastInspectionStart', 'deviceLastInspectionEnd', 'deviceNextMaintenanceStart', 'deviceNextMaintenanceEnd']
      .forEach(id => byId(id)?.addEventListener('change', () => { state.page = 1; load(); }));
    byId('device-table')?.addEventListener('click', event => {
      const action = event.target.closest('[data-device-action]');
      if (!action) return;
      event.preventDefault();
      const row = state.rows.find(item => item.id === action.dataset.id);
      if (!row) return;
      if (action.dataset.deviceAction === 'edit') openForm(row);
      else show(`${action.textContent}：${row.name}`, 'info');
    }, true);
    document.body.addEventListener('click', event => {
      const button = event.target.closest('[data-batch-device]');
      if (button) batch(button.dataset.batchDevice);
    });
    document.querySelectorAll('[id$="-count"]').forEach(cardValue => {
      const card = cardValue.closest('.rounded-xl');
      if (!card || card.dataset.deviceCardBound) return;
      card.dataset.deviceCardBound = 'true';
      card.classList.add('cursor-pointer');
    });
    byId('device-running-count')?.closest('.rounded-xl')?.addEventListener('click', () => { state.cardFilter = '运行中'; state.page = 1; load(); });
    byId('device-repairing-count')?.closest('.rounded-xl')?.addEventListener('click', () => { state.cardFilter = '检修中'; state.page = 1; load(); });
    byId('device-abnormal-count')?.closest('.rounded-xl')?.addEventListener('click', () => { state.cardFilter = '异常'; state.page = 1; load(); });
    byId('device-total-count')?.closest('.rounded-xl')?.addEventListener('click', () => { state.cardFilter = ''; state.page = 1; load(); });
  }

  function configureColumns() {
    const text = columnDefs.map(([key, label]) => `${state.columns[key] ? '1' : '0'} ${label}`).join('\n');
    const next = window.AifixPrompt?.open
      ? window.AifixPrompt.open(`列设置：输入要显示的列名，用逗号分隔。\n当前：\n${text}`, columnDefs.filter(([key]) => state.columns[key]).map(([, label]) => label).join(','), {
        title: '配置设备台账列',
        inputLabel: '显示列',
        placeholder: '例如：设备编号,设备名称,运行状态',
        hint: '仅调整当前账号的列表显示，不会修改设备台账数据。'
      })
      : Promise.resolve(null);
    // configureColumns is synchronous because it is bound to a legacy click;
    // the custom prompt returns a Promise, so handle the update in one place.
    if (next && typeof next.then === 'function') {
      next.then(applyColumns);
      return;
    }
    applyColumns(next);
    function applyColumns(value) {
      if (value == null) return;
      const wanted = value.split(/[,，]/).map(item => item.trim()).filter(Boolean);
      columnDefs.forEach(([key, label]) => { state.columns[key] = wanted.includes(label); });
      if (!state.columns.actions) state.columns.actions = true;
      localStorage.setItem('aifix:device-columns', JSON.stringify(state.columns));
      renderTable();
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    setTimeout(() => {
      injectControls();
      bindEvents();
      load();
      setInterval(() => {
        if (!document.hidden) load();
      }, 30000);
    }, 120);
  });
})();
