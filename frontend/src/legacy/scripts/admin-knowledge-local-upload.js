(function () {
  const documentStatus = new Map();

  function byId(id) {
    return document.getElementById(id);
  }

  function fileTitle(fileName) {
    return String(fileName || '本地文件知识').replace(/\.[^.]+$/, '');
  }

  function validateFile(file) {
    if (!file) return '请选择要上传的文件';
    if (file.size > 20 * 1024 * 1024) return '上传文件不能超过 20MB';
    if (!/\.(txt|md|pdf|docx)$/i.test(file.name || '')) {
      return '仅支持上传 .txt、.md、.pdf、.docx 文件';
    }
    return '';
  }

  function show(message, type = 'info') {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = `rounded-lg border px-4 py-3 text-sm font-semibold ${styles[type] || styles.info}`;
    el.textContent = message;
    el.classList.remove('hidden');
    clearTimeout(show.timer);
    show.timer = setTimeout(() => el.classList.add('hidden'), 3200);
  }

  function setBusy(busy) {
    const button = document.querySelector('[data-create-type="document"]') || byId('adminKnowledgeUploadBtn');
    if (!button) return;
    button.disabled = busy;
    button.classList.toggle('opacity-60', busy);
    button.classList.toggle('cursor-not-allowed', busy);
    button.innerHTML = busy
      ? '<i class="fa-solid fa-spinner fa-spin mr-1.5"></i>上传中'
      : '<i class="fa-solid fa-upload mr-1.5"></i>上传本地文件';
  }

  function unwrap(response) {
    if (response && Object.prototype.hasOwnProperty.call(response, 'data')) {
      return response.data;
    }
    return response;
  }

  async function request(method, path, data) {
    return unwrap(await window.MaintenanceApi.requestEndpoint(
      { method, path: `/api${path}` },
      { method, data, strict: true }
    ));
  }

  function isPendingStatus(status) {
    const value = String(status || '').toUpperCase();
    return value === 'PENDING' || status === '待审核';
  }

  async function refreshDocumentStatus() {
    try {
      const rows = await request('GET', '/knowledge/documents');
      documentStatus.clear();
      (Array.isArray(rows) ? rows : []).forEach(row => {
        documentStatus.set(String(row.id || ''), row.reviewStatus || row.status || '');
      });
    } catch (error) {
      console.warn('[admin knowledge upload] document status refresh failed:', error);
    }
  }

  function enhanceKnowledgeRows() {
    document.querySelectorAll('[data-knowledge-detail]').forEach(detailButton => {
      const id = String(detailButton.dataset.knowledgeDetail || '');
      const cell = detailButton.closest('td');
      if (!id || !cell || cell.dataset.localAuditEnhanced === 'true') return;

      const status = documentStatus.get(id);
      if (!isPendingStatus(status)) return;
      cell.dataset.localAuditEnhanced = 'true';
      cell.insertAdjacentHTML('afterbegin', `
        <div class="mb-2 flex justify-end gap-1">
          <button type="button" data-admin-knowledge-audit="approve" data-document-id="${id}" class="focus-ring rounded-lg bg-green-600 px-2.5 py-1.5 text-xs font-bold text-white hover:bg-green-700">通过</button>
          <button type="button" data-admin-knowledge-audit="reject" data-document-id="${id}" class="focus-ring rounded-lg bg-red-50 px-2.5 py-1.5 text-xs font-bold text-red-600 hover:bg-red-100">驳回</button>
        </div>
      `);
    });
  }

  async function reloadAndEnhance() {
    await refreshDocumentStatus();
    enhanceKnowledgeRows();
  }

  async function auditKnowledge(button) {
    const id = button.dataset.documentId;
    const action = button.dataset.adminKnowledgeAudit;
    if (!id || !action) return;

    button.disabled = true;
    try {
      if (action === 'approve') {
        await request('POST', `/knowledge/documents/${encodeURIComponent(id)}/approve`);
        show('知识审核通过，已进入解析索引流程', 'success');
      } else {
        await request('POST', `/knowledge/documents/${encodeURIComponent(id)}/reject`, {
          reason: '管理员驳回本地上传知识',
          remark: '管理员在知识库管理中驳回'
        });
        show('已驳回该知识', 'warn');
      }
      byId('refreshBtn')?.click();
      setTimeout(reloadAndEnhance, 800);
    } catch (error) {
      show(`审核失败：${error.message || '请稍后重试'}`, 'error');
    } finally {
      button.disabled = false;
    }
  }

  async function upload(file) {
    const error = validateFile(file);
    if (error) {
      show(error, 'error');
      return;
    }

    const form = new FormData();
    form.append('title', fileTitle(file.name));
    form.append('file', file);

    setBusy(true);
    show(`正在上传并解析「${file.name}」...`);
    try {
      await request('POST', '/knowledge/upload', form);
      show('上传成功，已进入管理员审核流程', 'success');
      byId('refreshBtn')?.click();
      setTimeout(reloadAndEnhance, 800);
    } catch (err) {
      show(`上传失败：${err.message || '请稍后重试'}`, 'error');
    } finally {
      setBusy(false);
      const input = byId('adminKnowledgeFileInput');
      if (input) input.value = '';
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    const button = document.querySelector('[data-create-type="document"]') || byId('adminKnowledgeUploadBtn');
    let input = byId('adminKnowledgeFileInput');
    if (!input) {
      input = document.createElement('input');
      input.type = 'file';
      input.id = 'adminKnowledgeFileInput';
      input.accept = '.txt,.md,.pdf,.docx';
      input.style.display = 'none';
      document.body.appendChild(input);
    }
    if (!button || !input) return;
    button.addEventListener('click', () => input.click());
    input.addEventListener('change', event => {
      upload(event.target.files && event.target.files[0]);
    });

    document.body.addEventListener('click', event => {
      const auditButton = event.target.closest('[data-admin-knowledge-audit]');
      if (auditButton) auditKnowledge(auditButton);
    });

    const tableBody = byId('knowledgeTableBody');
    if (tableBody) {
      new MutationObserver(() => enhanceKnowledgeRows()).observe(tableBody, { childList: true });
    }
    reloadAndEnhance();
  });
})();
