(function () {
  const byId = id => document.getElementById(id);
  const queryId = new URLSearchParams(location.search).get('id') || '';
  const statusClass = {
    '待处理': 'border-orange-200 bg-orange-50 text-orange-600',
    '处理中': 'border-blue-200 bg-blue-50 text-blue-600',
    '待确认': 'border-purple-200 bg-purple-50 text-purple-600',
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
    '待确认': { prevStatus: '处理中', nextStatus: '已关闭', prevLabel: '退回继续处理', nextLabel: '确认闭环归档' },
    '已关闭': { prevStatus: '待确认', prevLabel: '退回待确认' }
  };
  let order = null;
  let auditRow = null;

  function unwrap(response) {
    return response && response.data !== undefined ? response.data : response;
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function progress(status) {
    return { '待处理': 20, '处理中': 55, '待确认': 90, '已关闭': 100 }[status] || 0;
  }

  function text(value, fallback = '--') {
    const normalized = String(value ?? '').trim();
    return normalized || fallback;
  }

  function summaryField(summary, keys, fallback) {
    for (const key of keys) {
      if (summary && summary[key] !== undefined && summary[key] !== null && String(summary[key]).trim()) {
        return summary[key];
      }
    }
    return fallback;
  }

  function goToTaskCenter() {
    if (parent && parent !== window) parent.location.hash = '#/user';
    else location.href = '/#/user';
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
  }

  function renderKnowledge() {
    const rows = window.MaintenanceChartData.knowledgeItems.slice(0, 3);
    byId('knowledgeLinks').innerHTML = rows.length ? rows.map(item => `
      <a href="knowledge-detail.html?id=${encodeURIComponent(item.id)}&from=user" class="rounded-lg border border-blue-100 bg-blue-50/60 p-3 text-blue-700 hover:bg-blue-50">${escapeHtml(item.title)}</a>
    `).join('') : '<p class="col-span-3 rounded-lg border border-dashed border-gray-200 p-4 text-center text-gray-400">暂无已审核知识条目</p>';
  }

  function renderAiSopLoading() {
    byId('aiSopStatus').textContent = '正在生成';
    byId('aiSopStatus').className = 'rounded-full border border-blue-100 bg-white px-3 py-1 text-xs font-bold text-blue-600';
    byId('aiGuideList').innerHTML = '<div class="col-span-2 rounded-lg border border-blue-100 bg-white p-4 text-sm text-gray-500">正在调用后端生成 SOP 步骤...</div>';
    byId('aiSummaryPanel').innerHTML = '<div class="col-span-2 rounded-lg border border-blue-100 bg-white p-4 text-sm text-gray-500">正在调用后端生成工单总结...</div>';
  }

  function renderAiGuide(steps) {
    const rows = Array.isArray(steps) ? steps : [];
    byId('aiGuideList').innerHTML = rows.length ? rows.slice(0, 6).map((step, index) => `
      <div class="rounded-lg border border-blue-100 bg-white p-3">
        <div class="flex items-center justify-between gap-2">
          <b class="text-blue-700">步骤 ${escapeHtml(step.index || index + 1)}：${escapeHtml(text(step.title, '检修步骤'))}</b>
          <span class="rounded-full border border-orange-100 bg-orange-50 px-2 py-0.5 text-[11px] font-bold text-orange-600">风险 ${escapeHtml(text(step.risk, '中'))}</span>
        </div>
        <p class="mt-2 leading-6 text-gray-600">${escapeHtml(text(step.content, '按标准作业流程执行并记录结果。'))}</p>
        <p class="mt-2 text-xs text-gray-500">${escapeHtml(text(step.tip, '注意现场安全和复测记录。'))}</p>
      </div>
    `).join('') : '<div class="col-span-2 rounded-lg border border-amber-100 bg-amber-50 p-4 text-sm text-amber-700">SOP 接口未返回步骤，请检查 /api/workflow/generate-guide。</div>';
  }

  function renderAiSummary(summary) {
    const fields = [
      ['AI 故障判断', summaryField(summary, ['aiJudgement', 'diagnosis', 'judgement'], '结合设备、故障现象和知识库结果生成判断。')],
      ['最终处理结果', summaryField(summary, ['finalResult', 'result'], '按标准流程完成排查后复测确认。')],
      ['风险提醒', summaryField(summary, ['riskReminder', 'risk'], '处理前确认停机断电、挂牌隔离和温度风险。')],
      ['后续维护建议', summaryField(summary, ['maintenanceAdvice', 'advice'], '后续巡检关注振动、温度、润滑和紧固状态。')]
    ];
    byId('aiSummaryPanel').innerHTML = fields.map(([label, value]) => `
      <div class="rounded-lg border border-slate-100 bg-white p-3">
        <b class="text-gray-800">${escapeHtml(label)}</b>
        <p class="mt-2 leading-6 text-gray-600">${escapeHtml(value)}</p>
      </div>
    `).join('');
  }

  async function loadAiSopAndSummary() {
    renderAiSopLoading();
    const knowledgeSources = window.MaintenanceChartData.knowledgeItems.slice(0, 3).map(item => item.title).filter(Boolean);
    const basis = `${order.device} ${order.type || ''} ${order.fault}。当前状态：${order.status}，责任班组：${order.team || '未分派'}。`;
    const guidePromise = window.MaintenanceApi.generateGuideFromSearch({
      basis,
      deviceName: order.device,
      deviceModel: order.type,
      knowledgeSources
    });
    const summaryPromise = window.MaintenanceApi.generateWorkOrderSummary({
      deviceName: order.device,
      deviceModel: order.type,
      faultPhenomenon: order.fault,
      knowledgeSources,
      completedSteps: ['安全隔离', '参数复核', '部件检查', '复测归档'],
      handler: order.team || '当前用户'
    });
    const [guideResult, summaryResult] = await Promise.allSettled([guidePromise, summaryPromise]);
    if (guideResult.status === 'fulfilled') {
      renderAiGuide(unwrap(guideResult.value));
    } else {
      byId('aiGuideList').innerHTML = `<div class="col-span-2 rounded-lg border border-red-100 bg-red-50 p-4 text-sm text-red-600">${escapeHtml(guideResult.reason?.message || 'SOP 生成失败')}</div>`;
    }
    if (summaryResult.status === 'fulfilled') {
      renderAiSummary(unwrap(summaryResult.value));
    } else {
      byId('aiSummaryPanel').innerHTML = `<div class="col-span-2 rounded-lg border border-red-100 bg-red-50 p-4 text-sm text-red-600">${escapeHtml(summaryResult.reason?.message || '工单总结生成失败')}</div>`;
    }
    const ok = guideResult.status === 'fulfilled' && summaryResult.status === 'fulfilled';
    byId('aiSopStatus').textContent = ok ? '已生成' : '部分生成';
    byId('aiSopStatus').className = `rounded-full border px-3 py-1 text-xs font-bold ${ok ? 'border-green-100 bg-white text-green-600' : 'border-amber-100 bg-white text-amber-600'}`;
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
      <p class="text-xs leading-5 text-blue-700">状态变更会同步到后端，管理员端和员工端将看到一致结果。</p>
      <div class="mt-3 grid grid-cols-2 gap-2">
        <button id="rollbackStepBtn" class="rounded-lg border px-3 py-2 text-sm font-bold ${action.prevStatus ? 'border-orange-200 bg-white text-orange-600 hover:bg-orange-50' : 'cursor-not-allowed border-gray-200 bg-gray-100 text-gray-400'}" ${action.prevStatus ? '' : 'disabled'}><i class="fa-solid fa-arrow-rotate-left mr-1.5"></i>${action.prevLabel || '不可回退'}</button>
        <button id="confirmNextStepBtn" class="rounded-lg px-3 py-2 text-sm font-bold ${action.nextStatus ? 'bg-blue-600 text-white hover:bg-blue-700' : 'cursor-not-allowed border border-gray-200 bg-gray-100 text-gray-400'}" ${action.nextStatus ? '' : 'disabled'}><i class="fa-solid fa-check mr-1.5"></i>${action.nextLabel || '已完成归档'}</button>
      </div>`;
    byId('rollbackStepBtn').addEventListener('click', () => action.prevStatus && updateStatus(action.prevStatus));
    byId('confirmNextStepBtn').addEventListener('click', () => action.nextStatus && updateStatus(action.nextStatus));
  }

  async function updateStatus(nextStatus) {
    const targetId = order.backendId || order.id;
    try {
      const response = nextStatus === '已关闭'
        ? await window.MaintenanceApi.closeWorkOrder(targetId)
        : await window.MaintenanceApi.updateWorkOrder(targetId, { status: nextStatus });
      order = { ...order, ...window.MaintenanceChartData.normalizeWorkOrder(unwrap(response)), status: nextStatus, progress: progress(nextStatus) };
      renderHeader();
      renderTimeline();
      renderStepAction();
    } catch (error) {
      byId('stepActionPanel').insertAdjacentHTML('beforeend', `<p class="mt-2 text-xs text-red-600">${escapeHtml(error.message || '状态更新失败')}</p>`);
    }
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
    try {
      const process = byId('auditNote').value.trim() || `当前工单状态：${order.status}，处理进度：${order.progress}%。`;
      await window.MaintenanceApi.updateWorkOrder(order.backendId || order.id, { record: process });
      auditRow = unwrap(await window.MaintenanceApi.submitExperience({
        title: `${order.device} ${order.fault}处理复盘`,
        deviceName: order.device,
        deviceModel: order.type,
        faultPhenomenon: order.fault,
        process,
        summary: '现场人员已完成处理记录提交，等待管理员审核。',
        relatedOrder: order.id
      }));
      renderAudit();
      byId('auditHint').textContent = '已提交到管理员端经验审核。';
    } catch (error) {
      byId('auditHint').textContent = error.message || '提交审核失败';
    }
  }

  async function init() {
    if (!queryId) return goToTaskCenter();
    try {
      await window.MaintenanceChartData.refresh();
      const cached = window.MaintenanceChartData.workOrders.find(item => item.id === queryId || item.backendId === queryId);
      const row = cached || window.MaintenanceChartData.normalizeWorkOrder(unwrap(await window.MaintenanceApi.getWorkOrderDetail(queryId)));
      order = { ...row, progress: Number(row.progress ?? progress(row.status)) };
      renderHeader();
      renderKnowledge();
      renderTimeline();
      renderStepAction();
      await loadAiSopAndSummary();
      await loadAudit();
    } catch (error) {
      byId('title').textContent = '工单加载失败';
      byId('fault').textContent = error.message || '未找到对应工单。';
    }
  }

  byId('taskCenterBtn').addEventListener('click', goToTaskCenter);
  byId('backBtn').addEventListener('click', goToTaskCenter);
  byId('submitAuditBtn').addEventListener('click', submitAudit);
  init();
})();
