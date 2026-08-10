(function () {
  const byId = id => document.getElementById(id);
  const queryId = new URLSearchParams(location.search).get('id') || '';
  const statusClass = {
    '待分派': 'border-gray-200 bg-gray-50 text-gray-600',
    '待接单': 'border-cyan-200 bg-cyan-50 text-cyan-700',
    '待处理': 'border-orange-200 bg-orange-50 text-orange-600',
    '处理中': 'border-blue-200 bg-blue-50 text-blue-600',
    '已暂停': 'border-orange-200 bg-orange-50 text-orange-700',
    '等待备件': 'border-orange-200 bg-orange-50 text-orange-700',
    '待确认': 'border-purple-200 bg-purple-50 text-purple-600',
    '已完成': 'border-green-200 bg-green-50 text-green-600',
    '已关闭': 'border-green-200 bg-green-50 text-green-600'
  };
  const priorityClass = {
    '紧急': 'border-red-200 bg-red-50 text-red-600',
    '高': 'border-orange-200 bg-orange-50 text-orange-600',
    '中': 'border-yellow-200 bg-yellow-50 text-yellow-700',
    '低': 'border-green-200 bg-green-50 text-green-600'
  };
  const statusFlow = {
    '待处理': { nextStatus: '处理中', nextLabel: '开始现场处理' },
    '处理中': { prevStatus: '待处理', nextStatus: '待确认', prevLabel: '退回待处理', nextLabel: '提交处理结果' },
    '待确认': { prevLabel: '等待管理员确认', nextLabel: '等待管理员闭环' },
    '已关闭': {}
  };
  let order = null;
  let auditRow = null;
  let auditSubmitting = false;

  function unwrap(response) {
    return response && response.data !== undefined ? response.data : response;
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function progress(status, explicit) {
    return window.AifixWorkOrderStatus?.progress(status, explicit, order?.acceptedAt) ?? ({ '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 }[status] ?? (Number.isFinite(Number(explicit)) ? Math.min(100, Math.max(0, Number(explicit))) : 0));
  }

  function goToTaskCenter() {
    if (parent && parent !== window) {
      parent.postMessage({ type: 'aifix:open-workbench-route', route: '任务中心.html#orders' }, '*');
      return;
    }
    location.href = '任务中心.html#orders';
  }

  function renderHeader() {
    byId('title').textContent = `${order.device}：${order.fault}`;
    byId('code').textContent = order.id;
    byId('deviceName').textContent = order.device;
    byId('team').textContent = order.team;
    byId('submittedAt').textContent = order.submittedAt || '--';
    byId('progressText').textContent = `${order.progress}%`;
    byId('progressBar').style.width = `${order.progress}%`;
    byId('priorityTag').textContent = order.priority;
    byId('priorityTag').className = `rounded-full border px-3 py-1 text-sm font-bold ${priorityClass[order.priority] || priorityClass['中']}`;
    byId('statusTag').textContent = order.status;
    byId('statusTag').className = `rounded-full border px-3 py-1 text-sm font-bold ${statusClass[order.status] || ''}`;
    byId('fault').textContent = order.fault;
    byId('tags').innerHTML = order.fault.split(/[，,、；;]/).map(item => item.trim()).filter(Boolean).slice(0, 6)
      .map(item => `<span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs text-blue-600">${escapeHtml(item)}</span>`).join('');
    const auditButton = byId('submitAuditBtn');
    const canSubmitAudit = Boolean(order.acceptedAt)
      && ['处理中', '待确认', '已暂停', '已完成', '已关闭'].includes(order.status);
    if (auditButton) {
      auditButton.disabled = !canSubmitAudit;
      auditButton.classList.toggle('opacity-50', !canSubmitAudit);
      auditButton.classList.toggle('cursor-not-allowed', !canSubmitAudit);
      auditButton.title = canSubmitAudit ? '' : '请先接单并开始处理后再提交经验审核';
    }
    if (!canSubmitAudit && byId('auditHint')) {
      byId('auditHint').textContent = '请先接单并完成现场处理，再提交经验审核。';
    }
  }

  function renderKnowledge() {
    const rows = window.MaintenanceChartData.knowledgeItems
      .filter(item => {
        const status = String(item.reviewStatus || item.status || '').trim().toUpperCase();
        return status === 'APPROVED' || item.status === '已通过';
      })
      .slice(0, 3);
    byId('knowledgeLinks').innerHTML = rows.length ? rows.map(item => `
      <a href="knowledge-detail.html?id=${encodeURIComponent(item.id)}" class="rounded-lg border border-blue-100 bg-blue-50/60 p-3 text-blue-700 hover:bg-blue-50">${escapeHtml(item.title)}</a>
    `).join('') : '<p class="col-span-3 rounded-lg border border-dashed border-gray-200 p-4 text-center text-gray-400">暂无已审核知识条目</p>';
  }

  function renderTimeline() {
    const steps = [
      ['工单创建', order.submittedAt || '--', 0],
      ['现场处理', order.status === '待处理' ? '等待开始' : '处理中', 30],
      ['结果确认', ['待确认', '已关闭'].includes(order.status) ? '已提交' : '等待提交', 70],
      ['闭环归档', order.status === '已关闭' ? '已归档' : '等待归档', 100]
    ];
    byId('timeline').innerHTML = steps.map((step, index) => {
      const done = order.progress >= step[2];
      return `<div class="timeline relative pl-8">
        <span class="absolute left-0 top-1 flex h-5 w-5 items-center justify-center rounded-full text-[10px] ${done ? 'bg-blue-600 text-white' : 'bg-gray-200 text-gray-500'}">${index + 1}</span>
        <b class="${done ? 'text-blue-700' : 'text-gray-500'}">${step[0]}</b>
        <p class="mt-1 text-xs text-gray-400">${escapeHtml(step[1])}</p>
      </div>`;
    }).join('');
  }

  function renderStepAction() {
    const action = statusFlow[order.status] || {};
    byId('stepActionPanel').innerHTML = `
      <p class="text-xs leading-5 text-blue-700">维修人员提交处理结果后进入待确认，只有管理员可以确认闭环，双方看到同一状态。</p>
      <div class="mt-3 grid grid-cols-2 gap-2">
        <button id="rollbackStepBtn" class="rounded-lg border px-3 py-2 text-sm font-bold ${action.prevStatus ? 'border-orange-200 bg-white text-orange-600 hover:bg-orange-50' : 'cursor-not-allowed border-gray-200 bg-gray-100 text-gray-400'}" ${action.prevStatus ? '' : 'disabled'}><i class="fa-solid fa-arrow-rotate-left mr-1.5"></i>${action.prevLabel || '不可回退'}</button>
        <button id="confirmNextStepBtn" class="rounded-lg px-3 py-2 text-sm font-bold ${action.nextStatus ? 'bg-blue-600 text-white hover:bg-blue-700' : 'cursor-not-allowed border border-gray-200 bg-gray-100 text-gray-400'}" ${action.nextStatus ? '' : 'disabled'}><i class="fa-solid fa-check mr-1.5"></i>${action.nextLabel || '已完成归档'}</button>
      </div>`;
    byId('rollbackStepBtn').addEventListener('click', () => action.prevStatus && updateStatus(action.prevStatus));
    byId('confirmNextStepBtn').addEventListener('click', () => {
      if (!action.nextStatus) return;
      if (order.status === '处理中' && action.nextStatus === '待确认') submitProcessingResult();
      else updateStatus(action.nextStatus);
    });
  }

  function mergeUpdatedOrder(response, fallbackStatus) {
    const rawResponse = unwrap(response) || {};
    const serverOrder = window.MaintenanceChartData.normalizeWorkOrder(rawResponse);
    const acceptedAt = serverOrder.acceptedAt || order.acceptedAt;
    const hasServerStatus = rawResponse && typeof rawResponse === 'object'
      && String(rawResponse.status || '').trim() !== '';
    const status = hasServerStatus
      ? serverOrder.status
      : window.AifixWorkOrderStatus?.normalize(fallbackStatus, acceptedAt) || fallbackStatus;
    order = {
      ...order,
      ...serverOrder,
      status,
      acceptedAt,
      progress: window.AifixWorkOrderStatus?.progress(status, serverOrder.progress, acceptedAt) ?? progress(status, serverOrder.progress)
    };
    renderHeader();
    renderTimeline();
    renderStepAction();
  }

  async function updateStatus(nextStatus, extraPayload = {}) {
    const targetId = order.backendId || order.id;
    try {
      const response = nextStatus === '已关闭'
        ? await window.MaintenanceApi.closeWorkOrder(targetId, extraPayload)
        : nextStatus === '处理中'
          ? await window.MaintenanceApi.acceptWorkOrder(targetId)
          : await window.MaintenanceApi.updateWorkOrder(targetId, { status: nextStatus, ...extraPayload });
      mergeUpdatedOrder(response, nextStatus);
      return true;
    } catch (error) {
      byId('stepActionPanel').insertAdjacentHTML('beforeend', `<p class="mt-2 text-xs text-red-600">${escapeHtml(error.message || '状态更新失败')}</p>`);
      return false;
    }
  }

  async function submitProcessingResult() {
    const process = byId('auditNote').value.trim() || `当前工单状态：${order.status}，处理进度：${order.progress}%。现场处理结果待管理员确认。`;
    const updated = await updateStatus('待确认', {
      record: process,
      finalResult: process
    });
    if (updated) byId('auditHint').textContent = '处理结果已提交，管理员端工单监管将同步显示为待确认。';
  }

  function renderAudit() {
    const status = auditRow?.status || '未提交';
    const styles = {
      '待审核': 'border-orange-200 bg-orange-50 text-orange-600',
      '已通过': 'border-green-200 bg-green-50 text-green-600',
      '已驳回': 'border-red-200 bg-red-50 text-red-600'
    };
    byId('auditStatusTag').textContent = status;
    byId('auditStatusTag').className = `rounded-full border px-3 py-1 text-xs font-bold ${styles[status] || 'border-gray-200 bg-white text-gray-500'}`;
    if (auditRow) byId('auditHint').textContent = `最近提交：${auditRow.submitTime || '--'}，管理员审核状态：${status}`;
  }

  async function loadAudit() {
    try {
      const rows = unwrap(await window.MaintenanceApi.listExperienceSubmissions({ keyword: order.id }));
      auditRow = Array.isArray(rows) ? rows.find(item => item.relatedOrder === order.id) || null : null;
      renderAudit();
    } catch (error) {
      byId('auditHint').textContent = error.message || '审核状态加载失败';
    }
  }

  async function submitAudit() {
    const canSubmitAudit = Boolean(order?.acceptedAt)
      && ['处理中', '待确认', '已暂停', '已完成', '已关闭'].includes(order?.status);
    if (!canSubmitAudit) {
      byId('auditHint').textContent = '请先接单并完成现场处理，再提交经验审核。';
      return;
    }
    if (auditSubmitting) return;
    auditSubmitting = true;
    const submitButton = byId('submitAuditBtn');
    if (submitButton) {
      submitButton.disabled = true;
      submitButton.textContent = '提交中...';
    }
    byId('auditHint').textContent = '正在同步处理结果并提交经验审核...';
    try {
      const process = byId('auditNote').value.trim() || `当前工单状态：${order.status}，处理进度：${order.progress}%。`;
      const statusPayload = order.status === '处理中'
        ? { status: '待确认', record: process, finalResult: process }
        : { record: process, finalResult: process };
      const response = await window.MaintenanceApi.updateWorkOrder(order.backendId || order.id, statusPayload);
      if (statusPayload.status) mergeUpdatedOrder(response, statusPayload.status);
      auditRow = unwrap(await window.MaintenanceApi.submitExperience({
        title: `${order.device} ${order.fault}处理复盘`,
        deviceName: order.device,
        deviceModel: order.type,
        faultPhenomenon: order.fault,
        process,
        summary: '现场人员已完成处理记录提交，等待管理员审核。',
        relatedOrder: order.id,
        source: '工单'
      }));
      renderAudit();
      byId('auditHint').textContent = '已提交到管理员端经验审核，并同步更新工单处理结果。';
    } catch (error) {
      byId('auditHint').textContent = error.message || '提交审核失败';
    } finally {
      auditSubmitting = false;
      if (submitButton) submitButton.textContent = '提交经验审核';
      renderHeader();
    }
  }

  async function init() {
    if (!queryId) return goToTaskCenter();
    try {
      await window.MaintenanceChartData.refresh();
      const cached = window.MaintenanceChartData.workOrders.find(item => item.id === queryId || item.backendId === queryId);
      const row = cached || window.MaintenanceChartData.normalizeWorkOrder(unwrap(await window.MaintenanceApi.getWorkOrderDetail(queryId)));
      order = { ...row, progress: progress(row.status, row.progress) };
      renderHeader();
      renderKnowledge();
      renderTimeline();
      renderStepAction();
      await loadAudit();
    } catch (error) {
      byId('title').textContent = '工单加载失败';
      byId('fault').textContent = error.message || '未找到对应工单。';
    }
  }

  byId('taskCenterBtn')?.addEventListener('click', goToTaskCenter);
  byId('backBtn')?.addEventListener('click', () => history.length > 1 ? history.back() : goToTaskCenter());
  byId('submitAuditBtn')?.addEventListener('click', submitAudit);
  init();
})();
