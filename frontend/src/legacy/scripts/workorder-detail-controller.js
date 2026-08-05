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
  let sopTemplate = null;
  let sopSteps = [];
  let sopStartedAt = null;

  function unwrap(response) {
    return response && response.data !== undefined ? response.data : response;
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function progress(status, explicit) {
    return window.AifixWorkOrderStatus?.progress(status, explicit) ?? ({ '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 }[status] ?? (Number.isFinite(Number(explicit)) ? Math.min(100, Math.max(0, Number(explicit))) : 0));
  }

  function goToTaskCenter() {
    const target = encodeURIComponent('任务中心.html#orders');
    if (parent && parent !== window) parent.location.hash = '#/' + target;
    else location.href = '任务中心.html#orders';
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

  function localDateTimeNow() {
    const date = new Date();
    const pad = value => String(value).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
  }

  function parseSopSteps(template) {
    if (!template) return [];
    if (Array.isArray(template.contentJson)) return template.contentJson;
    try {
      const parsed = JSON.parse(template.contentJson || '[]');
      return Array.isArray(parsed) ? parsed : [];
    } catch (error) {
      return [];
    }
  }

  function renderSop() {
    const status = byId('sopStatusTag');
    const meta = byId('sopMeta');
    const stepsContainer = byId('sopSteps');
    const submitButton = byId('submitSopBtn');
    const hint = byId('sopHint');
    if (!status || !meta || !stepsContainer || !submitButton || !hint) return;

    if (!sopTemplate) {
      status.textContent = '未加载';
      status.className = 'rounded-full border border-gray-200 bg-white px-2.5 py-1 text-[11px] font-bold text-gray-500';
      meta.textContent = '请选择检修等级并加载匹配的标准作业指引。';
      stepsContainer.innerHTML = '';
      submitButton.classList.add('hidden');
      hint.textContent = '';
      return;
    }

    status.textContent = '已加载';
    status.className = 'rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-[11px] font-bold text-emerald-700';
    meta.textContent = `${sopTemplate.title || sopTemplate.templateCode || '标准作业模板'} · ${sopTemplate.deviceModel || order.type || '--'} · ${sopTemplate.inspectionLevel || '--'}级 · ${sopSteps.length} 步`;
    stepsContainer.innerHTML = sopSteps.map((step, index) => {
      const id = escapeHtml(step.id || `step-${index + 1}`);
      const title = escapeHtml(step.title || `步骤 ${index + 1}`);
      const content = escapeHtml(step.content || '');
      const risk = escapeHtml(step.risk || step.riskLevel || '中');
      const safetyChecks = Array.isArray(step.safetyChecks) ? step.safetyChecks : [];
      const measurements = Array.isArray(step.measurementFields) ? step.measurementFields : [];
      return `<article class="rounded-lg border border-emerald-100 bg-white p-3" data-sop-step="${id}">
        <div class="flex items-start gap-2">
          <span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-xs font-bold text-emerald-700">${index + 1}</span>
          <div class="min-w-0 flex-1">
            <div class="flex items-center justify-between gap-2"><b class="text-sm text-gray-800">${title}</b><span class="rounded-full bg-gray-50 px-2 py-0.5 text-[10px] text-gray-500">风险：${risk}</span></div>
            <p class="mt-1 text-xs leading-5 text-gray-600">${content}</p>
            <label class="mt-2 flex items-center gap-2 text-xs font-semibold text-emerald-700"><input type="checkbox" data-sop-complete class="rounded border-emerald-300 text-emerald-600"> 已完成此步骤</label>
            ${safetyChecks.length ? `<div class="mt-2 rounded-md border border-amber-100 bg-amber-50 p-2"><div class="text-[11px] font-bold text-amber-700">安全确认（必填）</div>${safetyChecks.map(check => `<label class="mt-1 flex items-center gap-2 text-[11px] text-amber-800"><input type="checkbox" data-sop-safety class="rounded border-amber-300 text-amber-600"> ${escapeHtml(check)}</label>`).join('')}</div>` : ''}
            ${measurements.length ? `<div class="mt-2 grid gap-2">${measurements.map((field, fieldIndex) => `<label class="text-[11px] text-gray-500">${escapeHtml(field.name || `检测值 ${fieldIndex + 1}`)}${field.unit ? `（${escapeHtml(field.unit)}）` : ''}<input data-sop-measurement data-name="${escapeHtml(field.name || `检测值 ${fieldIndex + 1}`)}" data-code="${escapeHtml(field.code || `sop_metric_${fieldIndex + 1}`)}" data-unit="${escapeHtml(field.unit || '')}" data-warning-min="${escapeHtml(field.warningMin ?? '')}" data-warning-max="${escapeHtml(field.warningMax ?? '')}" type="text" class="mt-1 w-full rounded border border-gray-200 px-2 py-1 text-xs outline-none focus:border-emerald-400" placeholder="填写检测结果"${field.required ? ' required' : ''}></label>`).join('')}</div>` : ''}
          </div>
        </div>
      </article>`;
    }).join('');
    submitButton.classList.remove('hidden');
    hint.textContent = '所有必填步骤和安全确认完成后，才允许提交执行记录。';
  }

  async function loadSopTemplate() {
    const level = byId('sopLevelSelect')?.value || 'A';
    const status = byId('sopStatusTag');
    const hint = byId('sopHint');
    const model = order?.type || order?.deviceModel || '';
    if (!model) {
      if (hint) hint.textContent = '当前工单没有设备型号，无法匹配对应的标准作业指引。';
      return;
    }
    status.textContent = '加载中';
    if (hint) hint.textContent = `正在加载 ${model} 的 ${level} 级检修模板...`;
    try {
      const response = await window.MaintenanceApi.getSopTemplate(model, level);
      sopTemplate = unwrap(response);
      window.AifixOfflineCache?.put(`sop:${model}:${level}`, sopTemplate);
      sopSteps = parseSopSteps(sopTemplate);
      sopStartedAt = localDateTimeNow();
      renderSop();
    } catch (error) {
      sopTemplate = window.AifixOfflineCache?.get(`sop:${model}:${level}`) || null;
      sopSteps = parseSopSteps(sopTemplate);
      renderSop();
      if (hint) hint.textContent = sopTemplate ? '当前离线，已加载最近缓存的标准作业指引。' : (error.message || '未找到匹配的标准作业指引，请联系管理员配置。');
    }
  }

  async function submitSop() {
    if (!sopTemplate || !sopSteps.length) return;
    const cards = Array.from(document.querySelectorAll('[data-sop-step]'));
    const executed = cards.map(card => {
      const stepId = card.getAttribute('data-sop-step') || '';
      const complete = card.querySelector('[data-sop-complete]');
      const safetyInputs = Array.from(card.querySelectorAll('[data-sop-safety]'));
      const measurements = Array.from(card.querySelectorAll('[data-sop-measurement]')).map(input => ({
        name: input.dataset.name || '',
        code: input.dataset.code || '',
        unit: input.dataset.unit || '',
        warningMin: input.dataset.warningMin || undefined,
        warningMax: input.dataset.warningMax || undefined,
        value: input.value.trim()
      }));
      return {
        id: stepId,
        completed: Boolean(complete?.checked),
        safetyConfirmed: safetyInputs.length === 0 || safetyInputs.every(input => input.checked),
        measurements
      };
    });
    const incomplete = executed.find(step => !step.completed || !step.safetyConfirmed);
    const hint = byId('sopHint');
    if (incomplete) {
      if (hint) hint.textContent = '仍有必填步骤或安全确认未完成，请逐项检查后再提交。';
      return;
    }
    const submitButton = byId('submitSopBtn');
    submitButton.disabled = true;
    submitButton.textContent = '提交中...';
    try {
      const sopPayload = {
        templateId: sopTemplate.id,
        workOrderNo: order.id,
        startedAt: sopStartedAt,
        completedAt: localDateTimeNow(),
        recordStatus: 1,
        result: {
          deviceModel: sopTemplate.deviceModel || order.type,
          inspectionLevel: sopTemplate.inspectionLevel,
          steps: executed,
          submittedAt: localDateTimeNow()
        }
      };
      if (!navigator.onLine && window.AifixOfflineQueue) {
        window.AifixOfflineQueue.enqueue({ type: 'sop-record', payload: sopPayload });
        if (hint) hint.textContent = '当前离线，标准作业指引执行记录已保存到同步队列。';
        byId('sopStatusTag').textContent = '待同步';
        return;
      }
      const response = await window.MaintenanceApi.submitSopRecord(sopPayload);
      const record = unwrap(response) || {};
      if (order.deviceId && typeof window.MaintenanceApi.addDeviceMeasurement === 'function') {
        const measurementTasks = executed.flatMap(step => step.measurements || [])
          .filter(item => item.value !== '' && Number.isFinite(Number(item.value)))
          .map(item => window.MaintenanceApi.addDeviceMeasurement(order.deviceId, {
            metricName: item.name || item.code,
            metricCode: item.code || String(item.name || 'sop_metric').replace(/\s+/g, '_'),
            value: Number(item.value),
            unit: item.unit,
            warningMin: item.warningMin,
            warningMax: item.warningMax,
            source: 'SOP'
          }));
        await Promise.allSettled(measurementTasks);
      }
      if (hint) hint.textContent = `标准作业指引执行记录已提交：${record.recordNo || record.id || '成功'}。`;
      byId('sopStatusTag').textContent = '已提交';
      byId('sopStatusTag').className = 'rounded-full border border-green-200 bg-green-50 px-2.5 py-1 text-[11px] font-bold text-green-700';
    } catch (error) {
      if (hint) hint.textContent = error.message || '标准作业指引执行记录提交失败';
    } finally {
      submitButton.disabled = false;
      submitButton.textContent = '提交标准作业指引执行记录';
    }
  }

  function mergeUpdatedOrder(response, fallbackStatus) {
    order = {
      ...order,
      ...window.MaintenanceChartData.normalizeWorkOrder(unwrap(response)),
      status: fallbackStatus,
      progress: progress(fallbackStatus)
    };
    renderHeader();
    renderTimeline();
    renderStepAction();
  }

  async function updateStatus(nextStatus, extraPayload = {}) {
    const targetId = order.backendId || order.id;
    try {
      const response = nextStatus === '已关闭'
        ? await window.MaintenanceApi.closeWorkOrder(targetId)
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
      renderSop();
      await loadSopTemplate();
      await loadAudit();
    } catch (error) {
      byId('title').textContent = '工单加载失败';
      byId('fault').textContent = error.message || '未找到对应工单。';
    }
  }

  byId('taskCenterBtn').addEventListener('click', goToTaskCenter);
  byId('backBtn').addEventListener('click', () => history.length > 1 ? history.back() : goToTaskCenter());
  byId('submitAuditBtn').addEventListener('click', submitAudit);
  byId('loadSopBtn')?.addEventListener('click', loadSopTemplate);
  byId('sopLevelSelect')?.addEventListener('change', loadSopTemplate);
  byId('submitSopBtn')?.addEventListener('click', submitSop);
  init();
})();
