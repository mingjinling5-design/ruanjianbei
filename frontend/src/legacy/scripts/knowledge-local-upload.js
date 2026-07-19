(function () {
  let lastUploadedKnowledgeId = '';

  function byId(id) {
    return document.getElementById(id);
  }

  function setFeedback(message, type = 'info') {
    const el = byId('formFeedback');
    if (!el) return;
    el.textContent = message || '';
    el.className = `rounded-xl px-4 py-3 text-sm ${message ? '' : 'hidden'} ${
      type === 'error'
        ? 'border border-red-100 bg-red-50 text-red-600'
        : 'border border-blue-100 bg-blue-50 text-blue-700'
    }`;
  }

  function titleFromFileName(fileName) {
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

  function setBusy(busy) {
    const button = byId('localKnowledgeUploadBtn');
    if (!button) return;
    button.disabled = busy;
    button.classList.toggle('opacity-60', busy);
    button.classList.toggle('cursor-not-allowed', busy);
    button.innerHTML = busy
      ? '<i class="fa-solid fa-spinner fa-spin mr-1"></i> 正在上传'
      : '<i class="fa-solid fa-upload mr-1"></i> 上传本地文件';
  }

  async function handleUpload(file) {
    const validation = validateFile(file);
    if (validation) {
      setFeedback(validation, 'error');
      return;
    }

    setBusy(true);
    setFeedback(`正在上传并解析「${file.name}」...`);
    try {
      const titleInput = byId('knowledgeTitle');
      const created = await window.KnowledgeBaseData.uploadLocalFile({
        title: titleInput?.value?.trim() || titleFromFileName(file.name),
        file
      });
      await window.KnowledgeBaseData.refresh();
      lastUploadedKnowledgeId = String(created.id || '');
      if (titleInput && !titleInput.value.trim()) {
        titleInput.value = created.title || titleFromFileName(file.name);
      }
      byId('successText').textContent = `上传成功：「${created.title || titleFromFileName(file.name)}」已提交管理员审核，审核通过后会进入知识库。`;
      byId('successPanel').classList.remove('hidden');
      setFeedback('上传成功，等待管理员审核');
      byId('localUploadHint').textContent = `最近上传：${file.name}`;
    } catch (error) {
      setFeedback(error.message || '上传失败，请稍后重试', 'error');
    } finally {
      setBusy(false);
      const input = byId('localKnowledgeFileInput');
      if (input) input.value = '';
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    const button = byId('localKnowledgeUploadBtn');
    const input = byId('localKnowledgeFileInput');
    if (!button || !input) return;

    button.addEventListener('click', () => input.click());
    input.addEventListener('change', event => {
      const file = event.target.files && event.target.files[0];
      handleUpload(file);
    });

    byId('viewCreatedBtn')?.addEventListener('click', event => {
      if (!lastUploadedKnowledgeId) return;
      event.preventDefault();
      window.location.href = `knowledge-detail.html?id=${encodeURIComponent(lastUploadedKnowledgeId)}`;
    }, true);
  });
})();
