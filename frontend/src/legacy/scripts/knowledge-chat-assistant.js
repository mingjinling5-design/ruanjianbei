(function () {
  const STORAGE_KEY = 'aifix:knowledge-chat-history';
  const BACKEND_ENDPOINT = window.AIFIX_KNOWLEDGE_CHAT_ENDPOINT || '';
  const state = { sending: false, history: [], lastResults: [] };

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

  function allItems() {
    return window.KnowledgeBaseData?.getItems ? window.KnowledgeBaseData.getItems() : (window.KnowledgeBaseData?.items || []);
  }

  function riskText(level) {
    return { high: '高', medium: '中', low: '低' }[level] || level || '未知';
  }

  function loadHistory() {
    try {
      state.history = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]').slice(-20);
    } catch {
      state.history = [];
    }
  }

  function saveHistory() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state.history.slice(-30)));
    } catch {
      // Local demo storage may be full. The chat should still work.
    }
  }

  function scrollToBottom() {
    const box = byId('knowledgeChatMessages');
    if (box) box.scrollTop = box.scrollHeight;
  }

  function routeToKnowledge(id, item) {
    if (item) {
      sessionStorage.setItem(`aifix:knowledge-detail:${id}`, JSON.stringify({
        id: item.id,
        title: item.title,
        fileName: `${item.title}.html`,
        fileType: '知识条目',
        type: item.category,
        status: item.sourceType === 'LOCAL_ADDED' ? 'LOCAL_ADDED' : 'INDEXED',
        vectorStatus: 'INDEXED',
        snippet: item.phenomenon,
        summary: item.phenomenon,
        sourceType: item.category,
        highlights: item.keywords || []
      }));
    }
    window.location.href = `knowledge-detail.html?id=${encodeURIComponent(id)}`;
  }

  function classifyIntent(question) {
    const text = String(question || '');
    if (/^(你好|您好|hi|hello|在吗|你是谁)/i.test(text.trim())) return 'greeting';
    if (/继续|展开|详细|再说|补充|还有/.test(text)) return 'followup';
    if (/风险|危险|严重|能不能运行|是否停机|报警/.test(text)) return 'risk';
    if (/原因|为什么|导致|根因|判断/.test(text)) return 'cause';
    if (/步骤|怎么处理|如何处理|流程|先做什么|下一步|排查/.test(text)) return 'steps';
    if (/总结|摘要|归纳|简述/.test(text)) return 'summary';
    if (/工单|记录|归档|怎么写|引用到工单/.test(text)) return 'order';
    if (/推荐|相关知识|还有哪些|相似/.test(text)) return 'recommend';
    return 'general';
  }

  function effectiveQuestion(question, intent) {
    if (intent !== 'followup') return question;
    const lastUser = [...state.history].reverse().find(row => row.role === 'user');
    const lastAssistant = [...state.history].reverse().find(row => row.role === 'assistant');
    return `${lastUser?.content || ''} ${lastAssistant?.topic || ''} ${question}`.trim();
  }

  async function searchKnowledge(question, intent) {
    const query = effectiveQuestion(question, intent);
    if (window.KnowledgeSearchService?.searchKnowledge) {
      const result = await window.KnowledgeSearchService.searchKnowledge(query);
      state.lastResults = result.results.slice(0, 4);
      return state.lastResults;
    }
    state.lastResults = allItems().slice(0, 4).map((item, index) => ({
      item,
      scorePercent: 90 - index * 8,
      matchedKeywords: (item.keywords || []).slice(0, 3)
    }));
    return state.lastResults;
  }

  function numbered(title, rows) {
    const list = rows && rows.length ? rows : ['知识库暂未记录该部分内容，请补充现场数据后再判断。'];
    return [title].concat(list.map((item, index) => `${index + 1}. ${item}`));
  }

  async function buildLocalReply(question) {
    const intent = classifyIntent(question);
    if (intent === 'greeting') {
      return {
        text: [
          '我在，可以直接问设备故障、处理步骤、风险判断或工单写法。',
          '我会先检索知识库，再结合上下文给出回答。比如可以问：“主变压器油温过高先查哪里？”'
        ].join('\n'),
        refs: []
      };
    }

    const results = await searchKnowledge(question, intent);
    const top = results[0]?.item;
    if (!top) {
      return {
        text: '知识库里暂时没有命中内容。你可以换一个设备名称、故障现象、工单编号，或者先添加知识条目后再提问。',
        refs: []
      };
    }

    const matched = results[0].matchedKeywords || top.keywords || [];
    const causes = (top.causes || []).slice(0, 5);
    const steps = (top.troubleshootingSteps || []).slice(0, 6);
    const solutions = (top.solutions || []).slice(0, 5);
    const titleLine = `我查到最相关的知识是《${top.title}》。`;
    const metaLine = `分类：${top.category}；风险等级：${riskText(top.riskLevel)}；匹配度：${results[0].scorePercent || 90}%。`;
    const hitLine = matched.length ? `命中关键词：${matched.slice(0, 5).join('、')}。` : '';

    let body;
    if (intent === 'risk') {
      body = [
        `风险判断：建议按“${riskText(top.riskLevel)}风险”处理。`,
        '如果现场已经出现持续升温、明显异响、保护报警、振动快速升高或油渍扩大，应先降载、隔离或停机确认。',
        '',
        ...numbered('优先确认：', steps.slice(0, 4)),
        '',
        ...numbered('处理建议：', solutions.slice(0, 3))
      ];
    } else if (intent === 'cause') {
      body = [
        `判断方向：围绕《${top.title}》中的故障现象，先做数据复核，再判断部件或系统原因。`,
        '',
        `故障现象：${top.phenomenon || '知识库未记录故障现象。'}`,
        '',
        ...numbered('可能原因：', causes),
        '',
        '建议补充现场数据：温度、振动、压力、电流、报警码、照片和发生时间。'
      ];
    } else if (intent === 'steps' || intent === 'followup') {
      body = [
        `处理逻辑：先保证安全，再复核现象，最后按部件逐项排查。`,
        '',
        ...numbered('建议排查步骤：', steps),
        '',
        ...numbered('处理建议：', solutions)
      ];
    } else if (intent === 'summary') {
      body = [
        '知识摘要：',
        `1. 主要现象：${top.phenomenon || '暂无现象记录。'}`,
        `2. 主要原因：${causes.slice(0, 3).join('；') || '暂无原因记录。'}`,
        `3. 关键步骤：${steps.slice(0, 3).join('；') || '暂无步骤记录。'}`,
        `4. 处置建议：${solutions.slice(0, 2).join('；') || '暂无建议记录。'}`
      ];
    } else if (intent === 'order') {
      body = [
        '可写入工单的处理建议：',
        `故障现象：${top.phenomenon || '按现场实际现象填写。'}`,
        `初步判断：${causes.slice(0, 2).join('；') || '待现场复核。'}`,
        `处理过程：${steps.slice(0, 4).join('；') || '按规程检查。'}`,
        `处理结论：${solutions.slice(0, 2).join('；') || '处理后复测确认。'}`,
        '附件建议：上传现场照片、检测值、报警截图和复测记录。'
      ];
    } else if (intent === 'recommend') {
      body = [
        '为你推荐以下相关知识：',
        ...results.map((result, index) => `${index + 1}. 《${result.item.title}》：${result.item.category}，匹配度 ${result.scorePercent || 90}%。`),
        '',
        '可以点击下方引用条目查看完整原文。'
      ];
    } else {
      body = [
        `故障现象：${top.phenomenon || '知识库未记录故障现象。'}`,
        '',
        ...numbered('可能原因：', causes.slice(0, 4)),
        '',
        ...numbered('建议排查步骤：', steps.slice(0, 5)),
        '',
        ...numbered('处理建议：', solutions.slice(0, 4))
      ];
    }

    const refs = results;
    const related = results.length > 1
      ? `还可参考：${results.slice(1).map(result => `《${result.item.title}》`).join('、')}。`
      : '当前问题已定位到一个主要知识条目。';
    const text = [titleLine, metaLine, hitLine, '', ...body, '', related, '你可以继续追问“为什么？”“下一步怎么做？”或“整理成工单”。']
      .filter(Boolean)
      .join('\n');
    return { text, refs, topic: top.title };
  }

  async function callBackendAssistant(question) {
    if (!BACKEND_ENDPOINT) return null;
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), 8000);
    try {
      const headers = { 'Content-Type': 'application/json' };
      const token = localStorage.getItem('token') || localStorage.getItem('aifix-token');
      if (token) headers.Authorization = `Bearer ${token}`;
      const response = await fetch(BACKEND_ENDPOINT, {
        method: 'POST',
        headers,
        signal: controller.signal,
        body: JSON.stringify({
          question,
          history: state.history.slice(-10),
            knowledgeCandidates: (await searchKnowledge(question, classifyIntent(question))).map(result => ({
            id: result.item.id,
            title: result.item.title,
            category: result.item.category,
            riskLevel: result.item.riskLevel,
            phenomenon: result.item.phenomenon,
            causes: result.item.causes,
            troubleshootingSteps: result.item.troubleshootingSteps,
            solutions: result.item.solutions,
            scorePercent: result.scorePercent
          }))
        })
      });
      const payload = await response.json().catch(() => null);
      if (!response.ok) throw new Error(payload?.message || `HTTP ${response.status}`);
      const data = payload?.data || payload;
      if (!data?.answer && !data?.text) return null;
      const localRefs = state.lastResults;
      return {
        text: data.answer || data.text,
        refs: Array.isArray(data.references)
          ? data.references.map(ref => {
              const item = allItems().find(row => String(row.id) === String(ref.id)) || ref;
              return { item, scorePercent: ref.scorePercent || ref.score || 90, matchedKeywords: item.keywords || [] };
            })
          : localRefs,
        topic: data.topic || localRefs[0]?.item?.title || '',
        trust: data.trust || null
      };
    } catch (error) {
      console.warn('[KnowledgeChat] backend unavailable, fallback to local:', error);
      return null;
    } finally {
      window.clearTimeout(timer);
    }
  }

  function addUserMessage(text) {
    const box = byId('knowledgeChatMessages');
    if (!box) return;
    const node = document.createElement('div');
    node.className = 'flex flex-row-reverse items-start gap-2';
    node.innerHTML = `
      <img src="https://api.dicebear.com/7.x/avataaars/svg?seed=Felix" class="w-8 h-8 rounded-full bg-white border border-gray-200">
      <div class="bg-blue-50 text-blue-900 border border-blue-100 px-3 py-2 rounded-2xl rounded-tr-none shadow-sm max-w-[85%] relative">
        ${escapeHtml(text)}
        <span class="absolute -left-10 bottom-1 text-[10px] text-gray-400">${nowTime()}</span>
      </div>
    `;
    box.appendChild(node);
    state.history.push({ role: 'user', content: text, time: Date.now() });
    saveHistory();
    scrollToBottom();
  }

  function addAssistantMessage(text, refs, options = {}) {
    const box = byId('knowledgeChatMessages');
    if (!box) return;
    const node = document.createElement('div');
    node.className = 'flex items-start gap-2';
    node.innerHTML = `
      <div class="w-8 h-8 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold text-xs shrink-0 mt-1 shadow-sm">AI</div>
      <div class="bg-white border border-gray-100 text-gray-700 px-3 py-3 rounded-2xl rounded-tl-none shadow-sm max-w-[85%] relative">
        <div class="assistant-text whitespace-pre-line text-xs leading-6"></div>
                    ${options.trust ? `<div class="mt-2 rounded-lg border ${options.trust.requiresHumanConfirmation ? 'border-orange-200 bg-orange-50 text-orange-700' : 'border-green-200 bg-green-50 text-green-700'} px-2 py-1.5 text-[10px]"><b>AI可信度 ${escapeHtml(options.trust.confidence)}%</b> · 风险 ${escapeHtml(options.trust.riskLevel)} · 证据 ${escapeHtml(options.trust.evidenceCount)} 条${options.trust.requiresHumanConfirmation ? '<br><b>执行前需要人工确认</b>' : ''}${Array.isArray(options.trust.warnings) && options.trust.warnings.length ? `<ul class="mt-1 list-disc pl-4">${options.trust.warnings.map(item => `<li>${escapeHtml(item)}</li>`).join('')}</ul>` : ''}</div>` : ''}
        <div class="mt-3 flex flex-wrap gap-2">
          ${(refs || []).slice(0, 4).map(ref => `
            <button data-kb-ref="${escapeHtml(ref.item.id)}" class="text-[10px] text-blue-600 bg-blue-50 border border-blue-100 px-1.5 py-0.5 rounded hover:bg-blue-100">
              <i class="fa-solid fa-link"></i> ${escapeHtml(ref.item.title)}
            </button>
          `).join('')}
        </div>
        <span class="absolute -right-10 bottom-1 text-[10px] text-gray-400">${nowTime()}</span>
      </div>
    `;
    box.appendChild(node);
    const textNode = node.querySelector('.assistant-text');
    let index = 0;
    const timer = window.setInterval(() => {
      index += 5;
      textNode.textContent = text.slice(0, index);
      scrollToBottom();
      if (index >= text.length) {
        window.clearInterval(timer);
        textNode.textContent = text;
      }
    }, 10);
    state.history.push({ role: 'assistant', content: text, refs: (refs || []).map(ref => ref.item.id), topic: options.topic || refs?.[0]?.item?.title || '', time: Date.now() });
    saveHistory();
    scrollToBottom();
  }

  function setSending(sending) {
    state.sending = sending;
    const button = byId('knowledgeChatSendBtn');
    if (!button) return;
    button.disabled = sending;
    button.classList.toggle('opacity-60', sending);
    button.innerHTML = sending ? '<i class="fa-solid fa-spinner fa-spin"></i>' : '<i class="fa-solid fa-paper-plane"></i>';
  }

  async function sendQuestion(questionOverride) {
    if (state.sending) return;
    const input = byId('knowledgeChatInput');
    const question = (questionOverride || input?.value || '').trim();
    if (!question) {
      input?.focus();
      return;
    }
    addUserMessage(question);
    if (input) input.value = '';
    setSending(true);
    const backendReply = await callBackendAssistant(question);
    const reply = backendReply || await buildLocalReply(question);
    addAssistantMessage(reply.text, reply.refs, { topic: reply.topic, trust: reply.trust });
    setSending(false);
  }

  function handleQuickAction(action) {
    const map = {
      quick: '高压水泵振动升高且轴承温度偏高，优先排查什么？',
      summary: '请总结主变压器油温过高的原因和处理步骤',
      order: '请把水泵振动异常的知识整理成工单处理建议',
      recommend: '根据冷却塔风机电流偏高，推荐相关知识和排查步骤'
    };
    sendQuestion(map[action] || map.quick);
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
      const ref = event.target.closest('[data-kb-ref]');
      if (action) {
        event.preventDefault();
        handleQuickAction(action.dataset.kbChatAction);
      }
      if (ref) {
        event.preventDefault();
        const item = allItems().find(row => row.id === ref.dataset.kbRef);
        routeToKnowledge(ref.dataset.kbRef, item);
      }
    });
    byId('knowledgeChatAttachBtn')?.addEventListener('click', () => {
      addAssistantMessage('当前知识助手已支持文本连续对话。图片或文档可以先通过左侧“图片检索 / 上传文档”进入知识库，再回到这里基于识别结果继续提问。后续接入后端多模态接口时，可通过 window.AIFIX_KNOWLEDGE_CHAT_ENDPOINT 统一处理附件。', []);
    });
  }

  document.addEventListener('DOMContentLoaded', () => {
    if (!byId('knowledgeChatMessages')) return;
    loadHistory();
    bindEvents();
  });
})();
