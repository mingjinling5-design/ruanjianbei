(function () {
  const STORAGE_KEY = 'aifix:knowledge-chat-history';
  const state = { sending: false, history: [] };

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

  function nowTime() {
    return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
  }

  function saveHistory() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state.history.slice(-30)));
    } catch {
      // History persistence must never block a real model request.
    }
  }

  function scrollToBottom() {
    const box = byId('knowledgeChatMessages');
    if (box) box.scrollTop = box.scrollHeight;
  }

  function addUserMessage(text) {
    const box = byId('knowledgeChatMessages');
    if (!box) return;
    const node = document.createElement('div');
    node.className = 'flex flex-row-reverse items-start gap-2';
    node.innerHTML = `
      <div class="w-8 h-8 rounded-full bg-blue-100 text-blue-700 flex items-center justify-center font-bold text-xs shrink-0 mt-1">我</div>
      <div class="bg-blue-50 text-blue-900 border border-blue-100 px-3 py-2 rounded-2xl rounded-tr-none shadow-sm max-w-[85%] relative">
        ${escapeHtml(text)}
        <span class="absolute -left-10 bottom-1 text-[10px] text-gray-400">${nowTime()}</span>
      </div>`;
    box.appendChild(node);
    state.history.push({ role: 'user', content: text, time: Date.now() });
    saveHistory();
    scrollToBottom();
  }

  function referenceTitle(item) {
    return item.title || item.documentTitle || item.fileName || '知识库原文';
  }

  function referencePage(item) {
    const page = item.pageNumber ?? item.pageNo ?? item.page;
    return page ? `第 ${page} 页` : '';
  }

  function referenceUrl(item) {
    if (item.viewerUrl) return item.viewerUrl;
    const id = item.documentId ?? item.id;
    if (!id) return '';
    const page = item.pageNumber ?? item.pageNo ?? item.page;
    return `knowledge-detail.html?id=${encodeURIComponent(id)}${page ? `&page=${encodeURIComponent(page)}` : ''}`;
  }

  function renderReferences(container, references, images) {
    const rows = [];
    (Array.isArray(references) ? references : []).forEach(item => rows.push({ ...item, kind: 'text' }));
    (Array.isArray(images) ? images : []).forEach(item => rows.push({ ...item, kind: 'image' }));
    container.innerHTML = rows.length ? rows.slice(0, 6).map(item => {
      const url = referenceUrl(item);
      const page = referencePage(item);
      const label = `${referenceTitle(item)}${page ? ` · ${page}` : ''}`;
      return url
        ? `<a href="${escapeHtml(url)}" class="text-[10px] text-blue-600 bg-blue-50 border border-blue-100 px-2 py-1 rounded hover:bg-blue-100"><i class="fa-solid fa-link"></i> ${escapeHtml(label)}</a>`
        : `<span class="text-[10px] text-gray-600 bg-gray-50 border border-gray-100 px-2 py-1 rounded">${escapeHtml(label)}</span>`;
    }).join('') : '<span class="text-[10px] text-gray-400">本轮未返回知识库引用</span>';
  }

  function createAssistantMessage() {
    const box = byId('knowledgeChatMessages');
    if (!box) return null;
    const node = document.createElement('div');
    node.className = 'flex items-start gap-2';
    node.innerHTML = `
      <div class="w-8 h-8 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold text-xs shrink-0 mt-1 shadow-sm">智</div>
      <div class="bg-white border border-gray-100 text-gray-700 px-3 py-3 rounded-2xl rounded-tl-none shadow-sm max-w-[88%] relative">
        <div class="assistant-status mb-1 text-[10px] font-semibold text-blue-500">正在基于知识库生成...</div>
        <div class="assistant-text whitespace-pre-line text-xs leading-6"></div>
        <div class="assistant-references mt-3 flex flex-wrap gap-2"></div>
        <span class="absolute -right-10 bottom-1 text-[10px] text-gray-400">${nowTime()}</span>
      </div>`;
    box.appendChild(node);
    scrollToBottom();
    return {
      node,
      status: node.querySelector('.assistant-status'),
      text: node.querySelector('.assistant-text'),
      references: node.querySelector('.assistant-references')
    };
  }

  function setSending(sending) {
    state.sending = sending;
    const button = byId('knowledgeChatSendBtn');
    if (!button) return;
    button.disabled = sending;
    button.classList.toggle('opacity-60', sending);
    button.innerHTML = sending
      ? '<i class="fa-solid fa-spinner fa-spin"></i>'
      : '<i class="fa-solid fa-paper-plane"></i>';
  }

  function isFollowUpQuestion(question) {
    const normalized = String(question || '').trim();
    return normalized.length <= 12
      || /^(这|那|它|该|还|是否|多少|哪里|怎么|呢|如果|然后|继续|还有)/.test(normalized);
  }

  async function sendQuestion(questionOverride) {
    if (state.sending) return;
    const input = byId('knowledgeChatInput');
    const question = String(questionOverride || input?.value || '').trim();
    if (!question) {
      input?.focus();
      return;
    }
    if (!window.MaintenanceApi?.sendChatMessage) {
      throw new Error('真实对话接口尚未加载，请刷新页面后重试');
    }

    addUserMessage(question);
    if (input) input.value = '';
    const message = createAssistantMessage();
    if (!message) return;
    setSending(true);

    let references = [];
    let images = [];
    try {
      const previousQuestion = [...state.history]
        .reverse()
        .find(item => item.role === 'user' && item.content && item.content !== question)?.content;
      const retrievalQuestion = previousQuestion && isFollowUpQuestion(question)
        ? `上一轮问题：${previousQuestion}\n当前追问：${question}`
        : question;
      const response = await window.MaintenanceApi.sendChatMessage({
        message: retrievalQuestion,
        conversationId: localStorage.getItem('aifix-chat-conversation-id') || undefined,
        useKnowledge: true
      }, {
        onSession(event) {
          references = Array.isArray(event?.references) ? event.references : references;
          images = Array.isArray(event?.images) ? event.images : images;
          renderReferences(message.references, references, images);
        },
        onDelta(delta) {
          message.text.textContent += delta;
          scrollToBottom();
        },
        onDone(event) {
          references = Array.isArray(event?.references) ? event.references : references;
          images = Array.isArray(event?.images) ? event.images : images;
          if (!message.text.textContent && event?.answer) message.text.textContent = event.answer;
          renderReferences(message.references, references, images);
        }
      });
      const result = response?.data ?? response;
      if (!message.text.textContent) message.text.textContent = result?.content || result?.answer || '';
      if (!message.text.textContent) throw new Error('千问接口没有返回回答内容');
      references = Array.isArray(result?.references) ? result.references : references;
      images = Array.isArray(result?.images) ? result.images : images;
      message.status.textContent = '回答完成';
      message.status.className = 'assistant-status mb-1 text-[10px] font-semibold text-green-600';
      renderReferences(message.references, references, images);
      state.history.push({ role: 'assistant', content: message.text.textContent, references, time: Date.now() });
      saveHistory();
    } catch (error) {
      message.status.textContent = '回答生成失败';
      message.status.className = 'assistant-status mb-1 text-[10px] font-semibold text-red-600';
      message.text.textContent = error?.message || '无法连接问答服务，请检查登录状态和后端日志。';
      message.references.innerHTML = '<span class="text-[10px] text-red-400">未使用本地规则或 mock 回答</span>';
    } finally {
      setSending(false);
      scrollToBottom();
    }
  }

  function quickQuestion(action) {
    const questions = {
      quick: '摩托车发动机火花塞标准间隙和安装扭矩是多少？请依据手册标明页码。',
      summary: '请总结摩托车发动机机油加注量，并区分是否更换精滤芯，标明手册页码。',
      order: '请把摩托车发动机火花塞检查与安装要求整理成工单处理建议，并引用手册页码。',
      recommend: '摩托车发动机进气门和排气门的间隙标准值分别是多少？请标明手册页码。'
    };
    return questions[action] || questions.quick;
  }

  function bindEvents() {
    byId('knowledgeChatSendBtn')?.addEventListener('click', () => sendQuestion());
    byId('knowledgeChatInput')?.addEventListener('keydown', event => {
      if (event.key === 'Enter') {
        event.preventDefault();
        sendQuestion();
      }
    });
    document.addEventListener('click', event => {
      const action = event.target.closest('[data-kb-chat-action]');
      if (!action) return;
      event.preventDefault();
      sendQuestion(quickQuestion(action.dataset.kbChatAction));
    });
    byId('knowledgeChatAttachBtn')?.addEventListener('click', () => {
      const input = byId('knowledgeChatInput');
      if (input) {
        input.placeholder = '该入口仅发送真实文本问答；图片请使用左侧图片检索上传';
        input.focus();
      }
    });
  }

  document.addEventListener('DOMContentLoaded', () => {
    if (byId('knowledgeChatMessages')) bindEvents();
  });
})();
