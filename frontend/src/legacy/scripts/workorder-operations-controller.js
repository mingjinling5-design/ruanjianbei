(function () {
  'use strict';
  const byId = id => document.getElementById(id);
  const queryId = new URLSearchParams(location.search).get('id') || '';
  let detail = null;
  let permit = null;
  let bomParts = [];
  let maintenanceEventHydrated = false;
  let actionBusy = false;

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function normalizeAcceptedOrder(value) {
    const row = value && typeof value === 'object' ? value : {};
    const acceptedAt = row.acceptedAt || row.accepted_at || row.acceptedTime || row.accepted_time || '';
    const normalized = acceptedAt && !row.acceptedAt ? { ...row, acceptedAt } : row;
    const status = window.AifixWorkOrderStatus?.normalize
      ? window.AifixWorkOrderStatus.normalize(normalized.status, acceptedAt)
      : String(normalized.status || '').trim();
    return { ...normalized, status };
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
  }

  function setHint(id, message, error) {
    const node = byId(id);
    if (!node) return;
    node.textContent = message;
    node.className = `mt-2 text-xs ${error ? 'text-red-600' : 'text-gray-500'}`;
  }

  const maintenanceFieldIds = [
    'failureMode', 'failureComponent', 'rootCause', 'repairAction',
    'downtimeStartedAt', 'restoredAt', 'repairStartedAt', 'repairCompletedAt',
    'maintenanceEffectiveness', 'repeatFailure'
  ];

  function maintenanceValue(event, camelCase, snakeCase) {
    return event && event[camelCase] != null ? event[camelCase] : event?.[snakeCase];
  }

  function toDateTimeLocal(value) {
    const raw = String(value == null ? '' : value).trim().replace(' ', 'T');
    if (!raw || /^000[0-1]-/.test(raw)) return '';
    const match = raw.match(/^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2})/);
    return match ? match[1] : '';
  }

  function clearMaintenanceForm() {
    maintenanceFieldIds.forEach(id => {
      const node = byId(id);
      if (!node) return;
      if (node.type === 'checkbox') node.checked = false;
      else if (node.tagName === 'SELECT') node.selectedIndex = 0;
      else node.value = '';
    });
  }

  function renderMaintenanceEvent(event) {
    if (maintenanceEventHydrated) return;
    maintenanceEventHydrated = true;
    if (!event) {
      clearMaintenanceForm();
      return;
    }
    [
      ['failureMode', 'failureMode', 'failure_mode'],
      ['failureComponent', 'failureComponent', 'failure_component'],
      ['rootCause', 'rootCause', 'root_cause'],
      ['repairAction', 'repairAction', 'repair_action']
    ].forEach(([id, camelCase, snakeCase]) => {
      const node = byId(id);
      if (node) node.value = String(maintenanceValue(event, camelCase, snakeCase) || '');
    });
    ['downtimeStartedAt', 'restoredAt', 'repairStartedAt', 'repairCompletedAt'].forEach(id => {
      const node = byId(id);
      const snakeCase = id.replace(/[A-Z]/g, letter => `_${letter.toLowerCase()}`);
      if (node) node.value = toDateTimeLocal(maintenanceValue(event, id, snakeCase));
    });
    const effectiveness = maintenanceValue(event, 'effectiveness', 'effectiveness');
    if (effectiveness && byId('maintenanceEffectiveness')) byId('maintenanceEffectiveness').value = String(effectiveness);
    const repeatFailure = maintenanceValue(event, 'repeatFailure', 'repeat_failure');
    if (byId('repeatFailure')) byId('repeatFailure').checked = repeatFailure === true || Number(repeatFailure) === 1;
  }

  function setMaintenanceFormAvailability(status, acceptedAt) {
    const normalizedStatus = window.AifixWorkOrderStatus?.normalize
      ? window.AifixWorkOrderStatus.normalize(status, acceptedAt)
      : status;
    const editable = normalizedStatus === '\u5904\u7406\u4e2d' && Boolean(acceptedAt);
    maintenanceFieldIds.forEach(id => {
      const node = byId(id);
      if (node) node.disabled = !editable;
    });
    const button = byId('saveMaintenanceEventBtn');
    if (button) button.disabled = !editable;
    if (editable) {
      setHint('maintenanceEventHint', '工单已接单并进入处理中，请填写维修结果后归档维修历史。');
      return;
    }
    if (normalizedStatus === '\u5f85\u786e\u8ba4') {
      setHint('maintenanceEventHint', '\u7ef4\u4fee\u7ed3\u679c\u5df2\u63d0\u4ea4\uff0c\u5386\u53f2\u8bb0\u5f55\u5df2\u5f52\u6863\uff0c\u7b49\u5f85\u7ba1\u7406\u5458\u786e\u8ba4\u3002');
    } else if (acceptedAt && ['\u5f85\u63a5\u5355', '\u5f85\u5206\u6d3e'].includes(normalizedStatus)) {
      setHint('maintenanceEventHint', '\u68c0\u6d4b\u5230\u5de5\u5355\u5df2\u63a5\u5355\u4f46\u72b6\u6001\u672a\u540c\u6b65\uff0c\u8bf7\u5148\u70b9\u51fb\u201c\u63a5\u5355\u201d\u4fee\u590d\u72b6\u6001\u3002');
    } else {
      setHint('maintenanceEventHint', '\u8bf7\u5148\u63a5\u5355\uff0c\u4f7f\u5de5\u5355\u8fdb\u5165\u201c\u5904\u7406\u4e2d\u201d\u72b6\u6001\uff0c\u518d\u5f52\u6863\u7ef4\u4fee\u5386\u53f2\u3002');
    }
  }

  function currentName() {
    return localStorage.getItem('user_display_name') || localStorage.getItem('username') || '';
  }

  async function refreshDetail() {
    try {
      detail = normalizeAcceptedOrder(unwrap(await window.MaintenanceApi.getWorkOrderDetail(queryId)));
      window.AifixOfflineCache?.put(`work-order:${queryId}`, detail);
    } catch (error) {
      detail = normalizeAcceptedOrder(window.AifixOfflineCache?.get(`work-order:${queryId}`) || null);
      if (!detail) throw error;
      setHint('assignmentHint', '当前使用离线缓存工单，联网后将自动同步现场记录。');
    }
    const status = detail.status || '';
    const accept = byId('acceptOrderBtn');
    const pause = byId('pauseOrderBtn');
    const resume = byId('resumeOrderBtn');
    if (accept) accept.classList.toggle('hidden', status !== '待接单');
    if (pause) pause.classList.toggle('hidden', status !== '处理中');
    if (resume) resume.classList.toggle('hidden', status !== '已暂停');
    const assignee = detail.assigneeName || detail.assignedTeam || detail.contact || '未分派';
    const due = detail.dueAt ? `，截止 ${detail.dueAt}` : '';
    const hint = byId('assignmentHint');
    if (hint) hint.textContent = `责任人：${assignee}${due}${detail.overdue ? '（已超时）' : ''}`;
    renderMaintenanceEvent(detail.maintenanceEvent || detail.maintenance_event);
    setMaintenanceFormAvailability(status, detail.acceptedAt);
  }

  async function loadPermit() {
    const rows = unwrap(await window.MaintenanceApi.listSafetyPermits({ workOrderId: queryId })) || [];
    permit = Array.isArray(rows) && rows.length ? rows[0] : null;
    const tag = byId('safetyPermitStatus');
    if (!tag) return;
    const labels = { DRAFT: '草稿', PENDING_REVIEW: '待复核', APPROVED: '已批准', REJECTED: '已驳回', CLOSED: '已关闭' };
    tag.textContent = permit ? (labels[permit.permit_status || permit.permitStatus] || permit.permit_status || permit.permitStatus) : '未创建';
    const submitButton = byId('submitSafetyPermitBtn');
    const closeButton = byId('closeSafetyPermitBtn');
    const status = permit && (permit.permit_status || permit.permitStatus);
    if (submitButton) {
      submitButton.disabled = ['PENDING_REVIEW', 'APPROVED', 'CLOSED'].includes(status);
      submitButton.textContent = status === 'REJECTED' ? '整改后重新提交许可证' : status === 'DRAFT' ? '提交许可证复核' : '创建并提交许可证';
    }
    if (closeButton) closeButton.classList.toggle('hidden', status !== 'APPROVED');
    if (permit) {
      byId('energyIsolated').checked = Number(permit.energy_isolated) === 1;
      byId('lockoutTagout').checked = Number(permit.lockout_tagout) === 1;
      byId('zeroEnergyVerified').checked = Number(permit.zero_energy_verified) === 1;
      byId('ppeConfirmed').checked = Number(permit.ppe_confirmed) === 1;
      byId('isolationPoint').value = permit.isolation_point || '';
      byId('lockTagNo').value = permit.lock_tag_no || '';
      byId('operatorSignature').value = permit.operator_signature || currentName();
      let evidences = permit.evidence_json || [];
      try { if (typeof evidences === 'string') evidences = JSON.parse(evidences); } catch { evidences = []; }
      byId('safetyEvidence').value = Array.isArray(evidences) && evidences[0] ? evidences[0].value || '' : '';
      const rejected = status === 'REJECTED' ? `驳回原因：${permit.reject_reason || '请按复核意见整改'}。` : '';
      setHint('safetyPermitHint', `许可证 ${permit.permit_no || permit.permitNo} 已保存。${status === 'PENDING_REVIEW' ? '请联系管理员完成复核。' : rejected}`);
    }
  }

  async function submitPermit() {
    const payload = {
      workOrderId: queryId,
      riskLevel: 'HIGH',
      energyIsolated: byId('energyIsolated').checked,
      lockoutTagout: byId('lockoutTagout').checked,
      zeroEnergyVerified: byId('zeroEnergyVerified').checked,
      ppeConfirmed: byId('ppeConfirmed').checked,
      isolationPoint: byId('isolationPoint').value.trim(),
      lockTagNo: byId('lockTagNo').value.trim(),
      operatorSignature: byId('operatorSignature').value.trim() || currentName(),
      evidences: [{ type: 'FIELD_EVIDENCE', value: byId('safetyEvidence').value.trim() }]
    };
    if (!payload.evidences[0].value) return setHint('safetyPermitHint', '请填写现场照片URL或证据说明。', true);
    try {
      setHint('safetyPermitHint', '正在创建安全许可证...');
      if (!permit) permit = unwrap(await window.MaintenanceApi.createSafetyPermit(payload));
      else if (['DRAFT', 'REJECTED'].includes(permit.permit_status || permit.permitStatus)) {
        permit = unwrap(await window.MaintenanceApi.updateSafetyPermit(permit.id, payload));
      }
      const id = permit.id;
      permit = unwrap(await window.MaintenanceApi.submitSafetyPermit(id, payload));
      await loadPermit();
    } catch (error) {
      setHint('safetyPermitHint', error.message || '安全许可证提交失败', true);
    }
  }

  async function closePermit() {
    if (!permit) return;
    const confirmed = window.AifixConfirm?.open
      ? await window.AifixConfirm.open('确认现场作业结束并关闭该安全许可证吗？', {
        title: '关闭安全作业许可证',
        hint: '关闭后才能提交维修结果并完成工单闭环，当前许可证将结束现场作业状态。',
        confirmLabel: '关闭许可证',
        tone: 'warning'
      })
      : false;
    if (!confirmed) return;
    try {
      permit = unwrap(await window.MaintenanceApi.closeSafetyPermit(permit.id, { notes: '现场作业结束，许可证关闭' }));
      await loadPermit();
    } catch (error) {
      setHint('safetyPermitHint', error.message || '许可证关闭失败', true);
    }
  }

  async function loadAssignmentHistory() {
    const target = byId('assignmentHistoryList');
    if (!target) return;
    try {
      const rows = unwrap(await window.MaintenanceApi.getAssignmentHistory(queryId)) || [];
      target.classList.toggle('hidden', !rows.length);
      target.innerHTML = rows.map(row => `<p>${escapeHtml(row.createdAt || '')} · ${escapeHtml(row.actorName || '')} · ${escapeHtml(row.action || '')}${row.toUserName ? ` → ${escapeHtml(row.toUserName)}` : ''}${row.comment ? ` · ${escapeHtml(row.comment)}` : ''}</p>`).join('');
    } catch {
      target.classList.add('hidden');
    }
  }

  async function acceptOrder() {
    if (actionBusy) return;
    actionBusy = true;
    const button = byId('acceptOrderBtn');
    if (button) button.disabled = true;
    setHint('assignmentHint', '正在接单并同步工单状态...');
    try {
      await window.MaintenanceApi.acceptWorkOrder(queryId);
      setHint('assignmentHint', '接单成功，工单已进入处理中。');
      await refreshDetail();
      setTimeout(() => location.reload(), 300);
    } catch (error) {
      setHint('assignmentHint', error.message || '接单失败', true);
    } finally {
      actionBusy = false;
      if (button) button.disabled = false;
    }
  }

  async function pauseOrder() {
    const reason = window.AifixPrompt?.open
      ? await window.AifixPrompt.open('请输入暂停原因，例如等待备件、等待停机窗口：', '', {
        title: '暂停工单',
        inputLabel: '暂停原因',
        placeholder: '例如：等待备件、等待停机窗口',
        hint: '暂停原因会写入工单流转记录，恢复处理时仍可继续使用当前工单。'
      })
      : null;
    if (!reason) return;
    if (actionBusy) return;
    actionBusy = true;
    const button = byId('pauseOrderBtn');
    if (button) button.disabled = true;
    setHint('assignmentHint', '正在保存暂停状态...');
    try {
      await window.MaintenanceApi.pauseWorkOrder(queryId, reason);
      await refreshDetail();
      setHint('assignmentHint', '工单已暂停。');
    } catch (error) {
      setHint('assignmentHint', error.message || '暂停失败', true);
    } finally {
      actionBusy = false;
      if (button) button.disabled = false;
    }
  }

  async function resumeOrder() {
    if (actionBusy) return;
    actionBusy = true;
    const button = byId('resumeOrderBtn');
    if (button) button.disabled = true;
    setHint('assignmentHint', '正在恢复工单状态...');
    try {
      await window.MaintenanceApi.resumeWorkOrder(queryId);
      await refreshDetail();
      setHint('assignmentHint', '工单已恢复处理。');
    } catch (error) {
      setHint('assignmentHint', error.message || '恢复失败', true);
    } finally {
      actionBusy = false;
      if (button) button.disabled = false;
    }
  }

  async function saveMaintenanceEvent() {
    const saveButton = byId('saveMaintenanceEventBtn');
    if (saveButton?.disabled) {
      setHint('maintenanceEventHint', '请先接单，使工单进入“处理中”状态，再归档维修历史。', true);
      return;
    }
    const payload = {
      failureMode: byId('failureMode').value.trim(),
      failureComponent: byId('failureComponent').value.trim(),
      rootCause: byId('rootCause').value.trim(),
      repairAction: byId('repairAction').value.trim(),
      repeatFailure: byId('repeatFailure').checked,
      effectiveness: byId('maintenanceEffectiveness').value,
      downtimeStartedAt: byId('downtimeStartedAt').value || undefined,
      restoredAt: byId('restoredAt').value || undefined,
      repairStartedAt: byId('repairStartedAt').value || undefined,
      repairCompletedAt: byId('repairCompletedAt').value || undefined,
      record: byId('auditNote')?.value.trim() || byId('repairAction').value.trim(),
      finalResult: byId('auditNote')?.value.trim() || byId('repairAction').value.trim(),
      submitForConfirmation: true
    };
    if (!payload.failureMode || !payload.repairAction) return setHint('maintenanceEventHint', '请填写故障模式和维修动作。', true);
    if (actionBusy) return;
    actionBusy = true;
    if (saveButton) saveButton.disabled = true;
    try {
      if (!navigator.onLine && window.AifixOfflineQueue) {
        window.AifixOfflineQueue.enqueue({ type: 'maintenance-event', workOrderId: queryId, payload });
        return setHint('maintenanceEventHint', '当前离线，维修历史已保存到同步队列。');
      }
      const result = unwrap(await window.MaintenanceApi.saveMaintenanceEvent(queryId, payload)) || {};
      setHint('maintenanceEventHint', `已归档并提交管理员确认：平均修复时间 ${result.mttrMinutes || 0} 分钟，平均故障间隔 ${result.mtbfHours || 0} 小时。`);
      setTimeout(() => location.reload(), 450);
    } catch (error) {
      setHint('maintenanceEventHint', error.message || '维修历史归档失败', true);
    } finally {
      actionBusy = false;
      if (saveButton) setMaintenanceFormAvailability(detail?.status || '', detail?.acceptedAt);
    }
  }

  async function loadInventoryHistory() {
    const partId = byId('workOrderSparePart')?.value;
    const target = byId('workOrderInventoryHistory');
    if (!target) return;
    if (!partId) {
      target.innerHTML = '';
      return;
    }
    try {
      const rows = unwrap(await window.MaintenanceApi.inventoryTransactions(partId, { limit: 50 })) || [];
      target.innerHTML = rows.length ? rows.map(row => {
        const label = row.transactionType === 'RETURN' ? '退库' : row.transactionType === 'OUT' ? '领用' : row.transactionType;
        return `<div class="py-2"><div class="flex justify-between gap-3"><b>${escapeHtml(label)} ${escapeHtml(row.quantity)}</b><span>${escapeHtml(row.beforeQuantity)} → ${escapeHtml(row.afterQuantity)}</span></div><p class="mt-1 text-gray-400">${escapeHtml(row.createdAt || '')}${row.note ? ` · ${escapeHtml(row.note)}` : ''}</p></div>`;
      }).join('') : '<p class="py-3 text-gray-400">当前工单尚无该备件的领用或退库记录。</p>';
    } catch (error) {
      target.innerHTML = `<p class="py-3 text-red-500">${escapeHtml(error.message || '库存流水加载失败')}</p>`;
    }
  }

  async function loadWorkOrderSpareParts(options = {}) {
    const preserveHint = Boolean(options.preserveHint);
    const select = byId('workOrderSparePart');
    const previousPartId = select?.value || '';
    if (!select || !detail?.deviceId) {
      if (select) select.innerHTML = '<option value="">工单未关联设备</option>';
      return false;
    }
    try {
      bomParts = unwrap(await window.MaintenanceApi.getDeviceBom(detail.deviceId)) || [];
      select.innerHTML = bomParts.length
        ? `<option value="">选择设备物料清单中的备件</option>${bomParts.map(item => `<option value="${escapeHtml(item.sparePartId)}">${escapeHtml(item.partCode)} · ${escapeHtml(item.partName)}（库存 ${escapeHtml(item.stockQuantity)}）</option>`).join('')}`
        : '<option value="">管理员尚未为该设备配置物料清单</option>';
      if (previousPartId && bomParts.some(item => String(item.sparePartId) === previousPartId)) select.value = previousPartId;
      select.disabled = !bomParts.length;
      byId('saveWorkOrderInventoryBtn').disabled = !bomParts.length;
      if (!preserveHint) {
        setHint('workOrderInventoryHint', bomParts.length ? '请选择备件并登记实际领用或退库数量。' : '请联系管理员先在“备件与设备物料清单”中配置适配备件。');
      }
      return true;
    } catch (error) {
      select.innerHTML = '<option value="">设备物料清单加载失败</option>';
      setHint('workOrderInventoryHint', error.message || '设备物料清单加载失败', true);
      return false;
    }
  }

  async function saveInventoryTransaction() {
    const partId = byId('workOrderSparePart')?.value;
    const quantity = Number(byId('workOrderInventoryQuantity')?.value || 0);
    if (!partId) return setHint('workOrderInventoryHint', '请选择管理员已配置的设备物料清单中的备件。', true);
    if (!(quantity > 0)) return setHint('workOrderInventoryHint', '领用或退库数量必须大于 0。', true);
    try {
      const type = byId('workOrderInventoryType').value;
      await window.MaintenanceApi.inventoryTransaction(partId, {
        transactionType: type,
        quantity,
        workOrderId: queryId,
        note: byId('workOrderInventoryNote').value.trim()
      });
      byId('workOrderInventoryNote').value = '';
      const successMessage = type === 'RETURN' ? '退库已登记，管理员库存已同步。' : '领用已登记，管理员库存已同步。';
      const partsReloaded = await loadWorkOrderSpareParts({ preserveHint: true });
      await loadInventoryHistory();
      if (partsReloaded) setHint('workOrderInventoryHint', successMessage);
    } catch (error) {
      setHint('workOrderInventoryHint', error.message || '备件流水登记失败', true);
    }
  }

  function startVoiceInput() {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) return setHint('assignmentHint', '当前浏览器不支持语音识别，可继续使用键盘填写。', true);
    const recognition = new Recognition();
    recognition.lang = 'zh-CN';
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    setHint('assignmentHint', '正在听取语音，请描述现场处理过程...');
    recognition.onresult = event => {
      const text = event.results[0][0].transcript;
      const target = byId('auditNote');
      target.value = `${target.value ? target.value + '\n' : ''}${text}`;
      setHint('assignmentHint', '语音内容已写入处理补充说明。');
    };
    recognition.onerror = event => setHint('assignmentHint', `语音识别失败：${event.error}`, true);
    recognition.start();
  }

  async function init() {
    if (!queryId || !window.MaintenanceApi) return;
    byId('acceptOrderBtn')?.addEventListener('click', acceptOrder);
    byId('pauseOrderBtn')?.addEventListener('click', pauseOrder);
    byId('resumeOrderBtn')?.addEventListener('click', resumeOrder);
    byId('submitSafetyPermitBtn')?.addEventListener('click', submitPermit);
    byId('closeSafetyPermitBtn')?.addEventListener('click', closePermit);
    byId('saveMaintenanceEventBtn')?.addEventListener('click', saveMaintenanceEvent);
    byId('workOrderSparePart')?.addEventListener('change', loadInventoryHistory);
    byId('saveWorkOrderInventoryBtn')?.addEventListener('click', saveInventoryTransaction);
    byId('voiceWorkOrderBtn')?.addEventListener('click', startVoiceInput);
    await refreshDetail();
    await Promise.allSettled([loadPermit(), loadAssignmentHistory(), loadWorkOrderSpareParts()]);
  }

  window.AifixWorkOrderDetail = {
    refresh: async () => {
      await refreshDetail();
      await Promise.allSettled([loadPermit(), loadAssignmentHistory(), loadWorkOrderSpareParts()]);
    }
  };

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => setTimeout(init, 180));
  else setTimeout(init, 180);
})();
