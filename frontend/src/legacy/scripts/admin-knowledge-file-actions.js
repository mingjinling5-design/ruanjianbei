(function () {
  let activePreviewUrl = '';

  function documentId() {
    return String(document.getElementById('knowledgeDetailFileLink')?.dataset.documentId || '').trim();
  }

  function revokePreviewUrl() {
    if (activePreviewUrl) URL.revokeObjectURL(activePreviewUrl);
    activePreviewUrl = '';
  }

  function fileName(file, id) {
    return String(file.fileName || `knowledge-document-${id}`).replace(/[\\/:*?"<>|]/g, '_');
  }

  function isType(file, pattern) {
    const value = `${file.contentType || ''} ${file.fileName || ''} ${file.blob?.type || ''}`.toLowerCase();
    return pattern.test(value);
  }

  function previewContainer() {
    return document.getElementById('knowledgeDetailPreview');
  }

  function showFeedback(message, type) {
    const feedback = document.getElementById('feedback');
    if (!feedback) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    feedback.className = `rounded-lg border px-4 py-3 text-sm font-semibold ${styles[type] || styles.info}`;
    feedback.textContent = message;
    feedback.classList.remove('hidden');
  }

  async function loadFile(id) {
    if (!window.MaintenanceApi?.getKnowledgeDocumentFile) {
      throw new Error('文件服务未初始化，请刷新页面后重试');
    }
    return window.MaintenanceApi.getKnowledgeDocumentFile(id);
  }

  async function previewFile(id) {
    const container = previewContainer();
    if (!container) return;
    container.textContent = '正在加载原文件预览…';

    const file = await loadFile(id);
    revokePreviewUrl();

    if (isType(file, /application\/pdf|\.pdf(?:\s|$)/)) {
      activePreviewUrl = URL.createObjectURL(file.blob);
      const iframe = document.createElement('iframe');
      iframe.src = activePreviewUrl;
      iframe.title = '知识库原文件预览';
      iframe.className = 'h-[65vh] min-h-96 w-full rounded-lg border border-slate-200 bg-white';
      container.replaceChildren(iframe);
    } else if (isType(file, /^image\/|\.(png|jpe?g|bmp|webp)(?:\s|$)/)) {
      activePreviewUrl = URL.createObjectURL(file.blob);
      const image = document.createElement('img');
      image.src = activePreviewUrl;
      image.alt = fileName(file, id);
      image.className = 'max-h-[65vh] w-full object-contain';
      container.replaceChildren(image);
    } else if (isType(file, /^text\/|\.(txt|md|csv|json|xml)(?:\s|$)/)) {
      const text = await file.blob.text();
      container.textContent = text || '文件内容为空。';
    } else {
      container.textContent = '该文件格式无法由浏览器直接呈现。上方仍会保留系统已解析的文本摘要；请使用“下载原文件”获取完整内容。';
    }

    container.scrollIntoView({ behavior: 'smooth', block: 'start' });
    showFeedback('原文件预览已加载', 'success');
  }

  async function downloadFile(id) {
    const file = await loadFile(id);
    const url = URL.createObjectURL(file.blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName(file, id);
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 0);
    showFeedback('原文件已开始下载', 'success');
  }

  document.addEventListener('click', async function (event) {
    const target = event.target instanceof Element ? event.target : null;
    if (!target) return;

    const downloadButton = target.closest('#knowledgeDetailFileLink[data-document-id]');
    const previewButton = target.closest('#knowledgeDetailOpenViewer');
    const id = documentId();
    if (!id || (!downloadButton && !previewButton)) return;

    event.preventDefault();
    const button = downloadButton || previewButton;
    if (button.dataset.loading === 'true') return;
    button.dataset.loading = 'true';
    button.setAttribute('aria-busy', 'true');

    try {
      if (downloadButton) await downloadFile(id);
      else await previewFile(id);
    } catch (error) {
      const message = error instanceof Error ? error.message : '文件加载失败，请稍后重试';
      const container = previewContainer();
      if (previewButton && container) container.textContent = `文件预览失败：${message}`;
      showFeedback(message, 'error');
    } finally {
      delete button.dataset.loading;
      button.removeAttribute('aria-busy');
    }
  });

  window.addEventListener('beforeunload', revokePreviewUrl);
})();
