(function () {
  const state = {
    mode: 'text',
    selectedFile: null,
    previewUrl: '',
    recognitionResult: null,
    isSearching: false,
    isRecognizing: false,
    results: [],
    selectedId: '',
    categoryOpenId: 'manual'
  };

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function extractTitleFromSnippet(snippet) {
    if (!snippet) return '';
    // 尝试提取有意义的标题
    // 1. 如果snippet包含"描述:"或"description:"，提取后面的内容作为标题
    const descMatch = snippet.match(/(?:描述|description)[:：]\s*(.{10,50})/i);
    if (descMatch) return descMatch[1].trim();

    // 2. 提取第一行或前50个字符作为标题
    const firstLine = snippet.split('\n')[0].trim();
    if (firstLine.length > 10 && firstLine.length < 80) return firstLine;

    // 3. 截取前50个字符
    if (snippet.length > 50) return snippet.substring(0, 50) + '...';
    return snippet;
  }

  function wait(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
  }

  function fileSize(size) {
    if (!Number.isFinite(size)) return '--';
    if (size > 1024 * 1024) return `${(size / 1024 / 1024).toFixed(2)} MB`;
    return `${Math.max(1, Math.round(size / 1024))} KB`;
  }

  function riskText(level) {
    return window.KnowledgeSearchService?.riskLabel(level) || ({ high: '高', medium: '中', low: '低' }[level] || level);
  }

  function riskClass(level) {
    if (level === 'high') return 'bg-red-50 text-red-600 border-red-100';
    if (level === 'medium') return 'bg-amber-50 text-amber-600 border-amber-100';
    return 'bg-green-50 text-green-600 border-green-100';
  }

  function filterState() {
    return {
      deviceType: byId('deviceTypeFilter')?.value || '',
      faultType: byId('faultTypeFilter')?.value || '',
      riskLevel: byId('riskLevelFilter')?.value || ''
    };
  }

  function allKnowledgeItems() {
    return window.KnowledgeBaseData?.getItems ? window.KnowledgeBaseData.getItems() : (window.KnowledgeBaseData?.items || []);
  }

  function knowledgeLibraries() {
    return window.KnowledgeBaseData?.getLibraries ? window.KnowledgeBaseData.getLibraries() : [];
  }

  function libraryFor(id) {
    return knowledgeLibraries().find(item => String(item.id) === String(id));
  }

  function libraryItemCount(library) {
    if (!library) return 0;
    return allKnowledgeItems().filter(item => {
      if (String(item.knowledgeBaseId || '') === String(library.id)) return true;
      if (library.deviceType && item.deviceType === library.deviceType) return true;
      if (library.name && item.knowledgeBaseName === library.name) return true;
      return false;
    }).length;
  }

  function populateKnowledgeLibraryOptions(selectedId = '') {
    const select = byId('newKnowledgeLibrary');
    if (!select) return;
    const libraries = knowledgeLibraries();
    select.innerHTML = libraries.map(item => `
      <option value="${escapeHtml(item.id)}"${String(item.id) === String(selectedId) ? ' selected' : ''}>${escapeHtml(item.name)} · ${escapeHtml(item.deviceType || '通用设备')}</option>
    `).join('');
  }

  function renderKnowledgeSpaces() {
    const list = byId('knowledge-space-list');
    if (!list) return;
    const libraries = knowledgeLibraries();
    list.innerHTML = libraries.map(item => {
      const count = libraryItemCount(item);
      const isLocal = item.sourceType === 'LOCAL';
      return `
        <li class="group rounded-lg border ${isLocal ? 'border-blue-100 bg-blue-50/70' : 'border-transparent hover:bg-gray-50'} p-2 transition">
          <div class="flex items-center justify-between gap-2">
            <span class="flex min-w-0 items-center gap-2">
              <i class="fa-solid ${isLocal ? 'fa-folder-plus text-blue-500' : 'fa-hard-drive text-blue-500'}"></i>
              <span class="truncate font-medium ${isLocal ? 'text-blue-700' : 'text-gray-700'}">${escapeHtml(item.name)}</span>
            </span>
            <span class="shrink-0 text-xs ${isLocal ? 'text-blue-500' : 'text-gray-400'}">${count}</span>
          </div>
          <div class="mt-1 line-clamp-2 text-[10px] leading-4 text-gray-400">${escapeHtml(item.desc || item.deviceType || '')}</div>
        </li>
      `;
    }).join('') || '<li class="p-2 text-xs text-gray-400">暂无知识库，请先新建。</li>';
    populateKnowledgeLibraryOptions(byId('newKnowledgeLibrary')?.value || libraries[0]?.id || '');
  }

  function setSearchError(message) {
    const feedback = byId('searchFeedback');
    const wrap = byId('searchInputWrap');
    if (!feedback || !wrap) return;
    if (message) {
      feedback.textContent = message;
      feedback.classList.remove('hidden');
      wrap.classList.add('search-field-error');
    } else {
      feedback.textContent = '';
      feedback.classList.add('hidden');
      wrap.classList.remove('search-field-error');
    }
  }

  function setButtonLoading(loading) {
    const button = byId('knowledgeSearchBtn');
    if (!button) return;
    button.disabled = loading;
    button.classList.toggle('opacity-70', loading);
    button.classList.toggle('cursor-not-allowed', loading);
    button.textContent = loading ? '检索中...' : '智能检索';
  }

  function setMode(mode) {
    state.mode = mode;
    const isText = mode === 'text';
    byId('textSearchArea')?.classList.toggle('hidden', !isText);
    byId('imageSearchPanel')?.classList.toggle('hidden', isText);
    byId('imageSearchInfo')?.classList.toggle('hidden', true);
    [
      ['textSearchModeBtn', isText],
      ['imageSearchModeBtn', !isText]
    ].forEach(([id, active]) => {
      const button = byId(id);
      if (!button) return;
      button.classList.toggle('search-tab-active', active);
      button.classList.toggle('bg-white', !active);
      button.classList.toggle('border-gray-200', !active);
      button.classList.toggle('text-gray-600', !active);
    });
    setSearchError('');
  }

  function navigateToKnowledge(params) {
    const target = window.KnowledgeSearchService.buildKnowledgeUrl(params);
    window.location.href = target;
  }

  async function runTextSearch() {
    if (state.isSearching || state.isRecognizing) return;
    const input = byId('knowledgeSearchInput');
    const keyword = input?.value.trim() || '';
    if (!keyword) {
      setSearchError('请输入设备名称、故障现象、工单编号或知识关键词');
      input?.focus();
      return;
    }
    setSearchError('');
    state.isSearching = true;
    setButtonLoading(true);
    await wait(560);
    const search = await window.KnowledgeSearchService.searchKnowledge(keyword, filterState());
    sessionStorage.setItem('aifix:last-knowledge-search', JSON.stringify(search));
    const top = search.results[0];
    setButtonLoading(false);
    state.isSearching = false;
    navigateToKnowledge({
      source: 'text',
      keyword,
      matchedId: top?.item.id || search.matchedId,
      highlight: search.highlight || keyword,
      noExact: search.hasExactMatch ? '' : '1',
      deviceType: filterState().deviceType,
      faultType: filterState().faultType,
      riskLevel: filterState().riskLevel
    });
  }

  function renderSemanticSuggestions() {
    const input = byId('knowledgeSearchInput');
    const panel = byId('semanticSuggestionPanel');
    const list = byId('semanticSuggestionList');
    if (!panel || !list) return;
    const suggestions = window.KnowledgeSearchService.semanticSuggestions(input?.value || '');
    list.innerHTML = suggestions.map(item => `
      <button type="button" data-semantic-keyword="${escapeHtml(item)}" class="rounded-full border border-blue-100 bg-white px-3 py-1 text-xs font-medium text-blue-600 hover:bg-blue-100 transition">${escapeHtml(item)}</button>
    `).join('');
    panel.classList.toggle('hidden');
  }

  function applySemanticKeyword(keyword) {
    const input = byId('knowledgeSearchInput');
    if (!input) return;
    const current = input.value.trim();
    input.value = current && !current.includes(keyword) ? `${current} ${keyword}` : keyword;
    input.focus();
    setSearchError('');
  }

  function setImageError(message) {
    const error = byId('imageError');
    if (!error) return;
    if (message) {
      error.textContent = message;
      error.classList.remove('hidden');
    } else {
      error.textContent = '';
      error.classList.add('hidden');
    }
  }

  function clearImage() {
    state.selectedFile = null;
    state.recognitionResult = null;
    if (state.previewUrl) URL.revokeObjectURL(state.previewUrl);
    state.previewUrl = '';
    const input = byId('imageSearchInput');
    if (input) input.value = '';
    byId('imageEmptyState')?.classList.remove('hidden');
    byId('imagePreviewState')?.classList.add('hidden');
    byId('recognitionSteps')?.classList.add('hidden');
    byId('recognitionResultCard')?.classList.add('hidden');
    setImageError('');
  }

  function renderRecognitionSteps(activeIndex) {
    const container = byId('recognitionSteps');
    if (!container) return;
    const steps = ['上传完成', '图像识别中', '特征提取中', '匹配知识库'];
    container.innerHTML = steps.map((step, index) => {
      const done = index < activeIndex;
      const active = index === activeIndex;
      const cls = done || active ? 'border-blue-200 bg-blue-50 text-blue-600' : 'border-gray-100 bg-white text-gray-400';
      const icon = done ? 'fa-check' : active ? 'fa-spinner fa-spin' : 'fa-circle';
      return `<div class="rounded-lg border ${cls} px-2 py-2"><i class="fa-solid ${icon} mr-1"></i>${step}</div>`;
    }).join('');
    container.classList.remove('hidden');
  }

  function renderRecognitionResult(result) {
    const card = byId('recognitionResultCard');
    if (!card) return;
    card.innerHTML = `
      <div class="flex items-start justify-between gap-3">
        <div>
          <div class="text-xs font-bold text-blue-700 mb-2">识别结果</div>
          <div class="grid grid-cols-2 gap-x-4 gap-y-2 text-xs text-gray-600">
            <div>识别设备：<span class="font-bold text-gray-900">${escapeHtml(result.deviceType)}</span></div>
            <div>置信度：<span class="font-bold text-blue-600">${escapeHtml(result.confidence)}%</span></div>
            <div class="col-span-2">异常特征：${result.abnormalFeatures.map(item => `<span class="mr-1 rounded bg-white px-2 py-0.5 text-blue-600">${escapeHtml(item)}</span>`).join('')}</div>
            <div class="col-span-2">推荐关键词：${result.recommendedKeywords.map(item => `<span class="mr-1 rounded bg-white px-2 py-0.5 text-gray-700">${escapeHtml(item)}</span>`).join('')}</div>
          </div>
        </div>
        <button id="viewRecognizedKnowledgeBtn" type="button" class="shrink-0 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 transition">查看相关知识与处置方案</button>
      </div>
    `;
    card.classList.remove('hidden');
  }

  async function handleImageFile(file) {
    if (state.isRecognizing) return;
    const validation = window.ImageRecognitionService.validateImage(file);
    if (!validation.ok) {
      setImageError(validation.message);
      return;
    }
    clearImage();
    state.selectedFile = file;
    state.previewUrl = URL.createObjectURL(file);
    byId('imagePreview').src = state.previewUrl;
    byId('imageFileName').textContent = file.name;
    byId('imageFileSize').textContent = fileSize(file.size);
    byId('imageEmptyState')?.classList.add('hidden');
    byId('imagePreviewState')?.classList.remove('hidden');
    setImageError('');
    state.isRecognizing = true;
    try {
      const result = await window.ImageRecognitionService.recognize(file, renderRecognitionSteps);
      state.recognitionResult = result;
      renderRecognitionSteps(4);
      renderRecognitionResult(result);
    } catch (error) {
      setImageError(error.message || '图片识别失败，请重新上传图片');
    } finally {
      state.isRecognizing = false;
    }
  }

  function gotoRecognizedKnowledge() {
    const result = state.recognitionResult;
    if (!result) return;
    const keyword = result.faultFeature || result.recommendedKeywords[0] || '';
    navigateToKnowledge({
      source: 'image',
      keyword,
      recognizedDevice: result.deviceType,
      matchedId: result.matchedKnowledgeId,
      highlight: keyword,
      confidence: result.confidence
    });
  }

  function highlightHtml(text, words) {
    let html = escapeHtml(text);
    const unique = [...new Set((words || []).filter(Boolean).map(String))].sort((a, b) => b.length - a.length);
    unique.forEach(word => {
      if (!word.trim()) return;
      const pattern = new RegExp(escapeRegExp(escapeHtml(word)), 'g');
      html = html.replace(pattern, `<span class="knowledge-highlight">${escapeHtml(word)}</span>`);
    });
    return html;
  }

  function escapeRegExp(value) {
    return String(value).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  }

  function renderResultList() {
    const list = byId('knowledgeResultList');
    const count = byId('resultCount');
    if (!list) return;
    count.textContent = `${state.results.length} 条`;
    list.innerHTML = state.results.map(result => {
      const selected = result.item.id === state.selectedId;
      return `
        <button type="button" data-select-knowledge="${escapeHtml(result.item.id)}" class="w-full text-left rounded-xl border p-3 transition ${selected ? 'border-blue-300 bg-white shadow-sm' : 'border-gray-100 bg-white/70 hover:border-blue-200 hover:bg-white'}">
          <div class="flex items-center justify-between gap-2">
            <div class="font-bold text-sm text-gray-900 truncate">${escapeHtml(result.item.title)}</div>
            <span class="shrink-0 rounded-full border px-2 py-0.5 text-[10px] ${riskClass(result.item.riskLevel)}">${riskText(result.item.riskLevel)}</span>
          </div>
          <div class="mt-1 text-xs text-gray-500">${escapeHtml(result.item.category)}</div>
          <div class="mt-2 flex items-center justify-between text-xs">
            <span class="text-blue-600">匹配度 ${result.scorePercent}%</span>
            <span class="text-gray-400">${result.matchedKeywords.slice(0, 2).map(escapeHtml).join(' / ') || '相关知识'}</span>
          </div>
        </button>
      `;
    }).join('');
  }

  async function renderDetail(queryWords = []) {
    const panel = byId('knowledgeDetailPanel');
    const result = state.results.find(item => item.item.id === state.selectedId) || state.results[0];
    if (!panel || !result) {
      if (panel) panel.innerHTML = '<div class="p-8 text-center text-sm text-gray-400">请选择一个知识条目查看详情。</div>';
      return;
    }
    const item = result.item;
    const words = [...queryWords, ...result.matchedKeywords];

    // 判断是否为后端API返回的结果（有viewerUrl或sourceUrl）
    const isApiResult = item.viewerUrl || item.sourceUrl;

    if (isApiResult) {
      // 后端API返回的结果
      const docId = item.documentId || item.id;
      const detailUrl = item.pageNumber
        ? `knowledge-detail.html?id=${encodeURIComponent(docId)}&page=${item.pageNumber}`
        : `knowledge-detail.html?id=${encodeURIComponent(docId)}`;
      const pageLabel = item.pageNumber ? `第 ${item.pageNumber} 页` : '查看原文';

      // 获取chunk上下文
      let contextHtml = '';
      let contextLoaded = false;
      if (item.chunkId && item.documentId) {
        try {
          const token = window.MaintenanceApi ? await window.MaintenanceApi.ensureAuthToken() : (localStorage.getItem('token') || localStorage.getItem('aifix-token'));
          const contextUrl = `/api/knowledge/documents/${item.documentId}/chunks/${item.chunkId}/context?before=2&after=2`;
          const contextResponse = await fetch(contextUrl, {
            headers: token ? { 'Authorization': `Bearer ${token}` } : {}
          });
          if (contextResponse.ok) {
            const contextData = await contextResponse.json();
            const context = contextData.data || contextData;
            if (context.chunks && context.chunks.length > 0) {
              contextLoaded = true;
              contextHtml = `
                <div id="contextPanel" class="mt-4 bg-gray-50 rounded-lg p-4 max-h-[500px] overflow-y-auto">
                  <div class="text-xs font-bold text-gray-500 mb-3">完整上下文（目标段落高亮）</div>
                  ${context.chunks.map(chunk => {
                    const isTarget = chunk.chunkId === item.chunkId || chunk.id === item.chunkId;
                    const chunkText = chunk.chunkText || chunk.text || '';
                    return `<div class="${isTarget ? 'bg-blue-50 border-l-4 border-blue-500 pl-3 py-2 mb-2' : 'py-1 mb-1 text-gray-600'} text-sm leading-6">${escapeHtml(chunkText)}</div>`;
                  }).join('')}
                </div>
              `;
            }
          }
        } catch (error) {
          console.warn('获取chunk上下文失败:', error);
        }
      }

      // 标题：从snippet中提取有意义的标题，或者使用文档标题
      const snippetTitle = extractTitleFromSnippet(item.phenomenon) || item.title || '知识文档';

      panel.innerHTML = `
        <div class="space-y-4">
          <!-- 标题区域 -->
          <div>
            <h2 class="text-lg font-extrabold text-gray-900">${escapeHtml(snippetTitle)}</h2>
            <div class="mt-2 flex flex-wrap gap-2">
              <span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600">${escapeHtml(item.category || '知识库')}</span>
              ${item.pageNumber ? `<span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600"><i class="fa-solid fa-file-pdf mr-1"></i>第 ${item.pageNumber} 页</span>` : ''}
              <span class="rounded-full border px-3 py-1 text-xs font-semibold bg-green-50 text-green-600 border-green-100">匹配度 ${result.scorePercent || 0}%</span>
            </div>
          </div>

          <!-- 命中内容 -->
          <div class="bg-white border border-gray-100 rounded-lg p-4">
            <div class="text-xs font-bold text-gray-500 mb-2">命中内容</div>
            <p class="text-sm leading-7 text-gray-700 whitespace-pre-line">${escapeHtml(item.phenomenon || '暂无摘要')}</p>
          </div>

          <!-- 操作按钮 -->
          <div class="flex gap-2">
            <button id="toggleContextBtn" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 transition" ${!contextLoaded ? 'disabled' : ''}>
              <i class="fa-solid fa-expand mr-1"></i> ${contextLoaded ? '查看详细' : '无上下文'}
            </button>
            <a href="${detailUrl}" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-semibold text-blue-600 hover:bg-blue-50 transition">
              <i class="fa-solid fa-file-pdf mr-1"></i> 原文（${pageLabel}）
            </a>
          </div>

          <!-- 上下文面板（默认隐藏） -->
          <div id="contextContainer" class="hidden">
            ${contextHtml}
          </div>

          <!-- 匹配关键词 -->
          ${result.matchedKeywords.length ? `
          <div>
            <div class="text-xs font-bold text-gray-500 mb-2">匹配关键词</div>
            <div class="flex flex-wrap gap-2">
              ${result.matchedKeywords.map(keyword => `<span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs text-blue-600">${escapeHtml(keyword)}</span>`).join('')}
            </div>
          </div>
          ` : ''}
        </div>
      `;

      // 绑定"查看详细"按钮事件
      const toggleBtn = byId('toggleContextBtn');
      const contextContainer = byId('contextContainer');
      if (toggleBtn && contextContainer && contextLoaded) {
        toggleBtn.addEventListener('click', () => {
          const isHidden = contextContainer.classList.contains('hidden');
          contextContainer.classList.toggle('hidden');
          toggleBtn.innerHTML = isHidden
            ? '<i class="fa-solid fa-compress mr-1"></i> 收起详细'
            : '<i class="fa-solid fa-expand mr-1"></i> 查看详细';
        });
      }
    } else {
      // 本地数据的结果，显示详细信息
      panel.innerHTML = `
        <div class="flex items-start justify-between gap-4">
          <div>
            <h2 class="text-xl font-extrabold text-gray-900">${highlightHtml(item.title, words)}</h2>
            <div class="mt-3 flex flex-wrap gap-2">
              <span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600">${escapeHtml(item.category)}</span>
              <span class="rounded-full border px-3 py-1 text-xs font-semibold ${riskClass(item.riskLevel)}">风险等级：${riskText(item.riskLevel)}</span>
              ${result.matchedKeywords.map(keyword => `<span class="rounded-full border border-gray-100 bg-gray-50 px-3 py-1 text-xs text-gray-600">${escapeHtml(keyword)}</span>`).join('')}
            </div>
          </div>
          <div class="rounded-lg bg-blue-50 px-3 py-2 text-sm font-bold text-blue-600">已为你定位</div>
        </div>
        <div class="mt-5 space-y-5 text-sm leading-7 text-gray-700">
          <section><h3 class="mb-2 font-bold text-gray-900">故障现象</h3><p>${highlightHtml(item.phenomenon || '', words)}</p></section>
          <section><h3 class="mb-2 font-bold text-gray-900">可能原因</h3><ul class="list-disc pl-5 space-y-1">${(item.causes || []).map(row => `<li>${highlightHtml(row, words)}</li>`).join('')}</ul></section>
          <section><h3 class="mb-2 font-bold text-gray-900">排查步骤</h3><ol class="list-decimal pl-5 space-y-1">${(item.troubleshootingSteps || []).map(row => `<li>${highlightHtml(row, words)}</li>`).join('')}</ol></section>
          <section><h3 class="mb-2 font-bold text-gray-900">处理建议</h3><ul class="list-disc pl-5 space-y-1">${(item.solutions || []).map(row => `<li>${highlightHtml(row, words)}</li>`).join('')}</ul></section>
          <section class="grid grid-cols-2 gap-3">
            <div class="rounded-xl border border-gray-100 bg-slate-50 p-4"><h3 class="mb-2 font-bold text-gray-900">关联设备</h3><p>${(item.relatedEquipment || []).map(escapeHtml).join('、') || '暂无'}</p></div>
            <div class="rounded-xl border border-gray-100 bg-slate-50 p-4"><h3 class="mb-2 font-bold text-gray-900">关联工单</h3><p>${(item.relatedOrders || []).map(escapeHtml).join('、') || '暂无'}</p></div>
          </section>
        </div>
      `;
    }
  }

  async function renderKnowledgeResultsFromUrl() {
    const params = new URLSearchParams(window.location.search);
    const source = params.get('source');
    if (!source) return;
    const keyword = params.get('keyword') || params.get('recognizedDevice') || '';
    const filters = {
      deviceType: params.get('deviceType') || '',
      faultType: params.get('faultType') || '',
      riskLevel: params.get('riskLevel') || ''
    };
    const search = await window.KnowledgeSearchService.searchKnowledge(keyword, filters);
    state.results = search.results;
    state.selectedId = params.get('matchedId') || search.matchedId || search.results[0]?.item.id || '';
    if (!state.results.some(result => result.item.id === state.selectedId)) {
      state.selectedId = state.results[0]?.item.id || '';
    }
    const banner = byId('searchSourceBanner');
    if (banner) {
      if (source === 'image') {
        banner.innerHTML = `已识别图片设备为「<b>${escapeHtml(params.get('recognizedDevice') || '设备')}</b>」，并定位到「<b>${escapeHtml(keyword)}</b>」相关处置方案${params.get('confidence') ? `，置信度 ${escapeHtml(params.get('confidence'))}%` : ''}`;
      } else {
        banner.innerHTML = `已根据关键词「<b>${escapeHtml(keyword)}</b>」为你定位到相关知识内容`;
      }
    }
    byId('noExactHint')?.classList.toggle('hidden', params.get('noExact') !== '1' && search.hasExactMatch);
    byId('knowledgeSearchResultSection')?.classList.remove('hidden');
    const input = byId('knowledgeSearchInput');
    if (input && keyword) input.value = keyword;
    renderResultList();
    renderDetail([keyword, params.get('highlight') || '']);
    setTimeout(() => byId('knowledgeSearchResultSection')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 120);
  }

  function categoryBuckets() {
    const rows = allKnowledgeItems();
    const byId = id => rows.find(item => item.id === id);
    const localRows = rows.filter(item => item.sourceType === 'LOCAL_ADDED');
    const buckets = [
      {
        id: 'manual',
        name: '检修手册',
        icon: 'fa-folder-open',
        tone: 'text-blue-500',
        items: ['kb-transformer-temp', 'kb-pump-vibration'].map(byId).filter(Boolean)
      },
      {
        id: 'case',
        name: '故障案例',
        icon: 'fa-folder',
        tone: 'text-sky-500',
        items: ['kb-breaker-refusal', 'kb-order-wo-20260528-0019'].map(byId).filter(Boolean)
      },
      {
        id: 'flow',
        name: '标准流程',
        icon: 'fa-folder',
        tone: 'text-indigo-500',
        items: ['kb-cable-insulation'].map(byId).filter(Boolean)
      },
      {
        id: 'experience',
        name: '经验沉淀',
        icon: 'fa-folder',
        tone: 'text-violet-500',
        items: localRows.length ? localRows : ['kb-order-wo-20260528-0019'].map(byId).filter(Boolean)
      }
    ];
    return buckets.map(bucket => ({
      ...bucket,
      items: [...new Map(bucket.items.map(item => [item.id, item])).values()]
    }));
  }

  function renderCategoryList(activeId = 'manual', options = {}) {
    const list = byId('knowledge-category-list');
    if (!list) return;
    if (Object.prototype.hasOwnProperty.call(options, 'open')) {
      state.categoryOpenId = options.open ? activeId : '';
    } else if (!state.categoryOpenId && activeId) {
      state.categoryOpenId = activeId;
    }
    const buckets = categoryBuckets();
    list.innerHTML = buckets.map(bucket => {
      const active = bucket.id === activeId || bucket.id === state.categoryOpenId;
      const expanded = bucket.id === state.categoryOpenId;
      return `
        <li>
          <button type="button" data-knowledge-category="${escapeHtml(bucket.id)}" class="w-full flex justify-between items-center p-2 ${active ? 'bg-blue-50 text-blue-600 font-medium' : 'hover:bg-blue-50 hover:text-blue-600'} rounded cursor-pointer transition">
            <span class="flex items-center gap-2"><i class="fa-solid ${bucket.icon} ${active ? 'text-blue-500' : bucket.tone}"></i> ${escapeHtml(bucket.name)}</span>
            <span class="flex items-center gap-2 text-xs ${active ? 'text-blue-400' : 'text-gray-400'}">
              <span>${bucket.items.length}</span>
              <i class="fa-solid ${expanded ? 'fa-angle-up' : 'fa-angle-down'} transition-transform"></i>
            </span>
          </button>
          ${expanded ? `
            <div class="mt-2 ml-2 space-y-2 border-l border-blue-100 pl-3">
              ${bucket.items.map(item => `
                <button type="button" data-category-knowledge-id="${escapeHtml(item.id)}" class="w-full rounded-lg border border-blue-100 bg-white p-2 text-left hover:border-blue-300 hover:shadow-sm transition">
                  <div class="flex items-center justify-between gap-2">
                    <span class="text-xs font-bold text-gray-800 truncate">${escapeHtml(item.title)}</span>
                    <span class="shrink-0 rounded-full border px-1.5 py-0.5 text-[10px] ${riskClass(item.riskLevel)}">${riskText(item.riskLevel)}</span>
                  </div>
                  <div class="mt-1 text-[10px] text-gray-500 truncate">${escapeHtml(item.category)}</div>
                  <div class="mt-1 flex flex-wrap gap-1">${(item.keywords || []).slice(0, 3).map(keyword => `<span class="rounded bg-blue-50 px-1.5 py-0.5 text-[10px] text-blue-600">${escapeHtml(keyword)}</span>`).join('')}</div>
                </button>
              `).join('') || '<div class="rounded-lg border border-dashed border-blue-100 bg-white p-3 text-xs text-gray-400">暂无条目，添加知识后会显示在这里。</div>'}
            </div>
          ` : ''}
        </li>
      `;
    }).join('');
    const panel = byId('knowledge-category-detail');
    if (panel && !panel.dataset.hasPreview) {
      panel.classList.add('hidden');
      panel.innerHTML = '';
    }
  }

  function renderCategoryDetail(categoryId) {
    const panel = byId('knowledge-category-detail');
    if (!panel) return;
    const bucket = categoryBuckets().find(item => item.id === categoryId) || categoryBuckets()[0];
    if (!bucket) return;
    panel.classList.remove('hidden');
    panel.innerHTML = `
      <div class="flex items-center justify-between mb-2">
        <div class="text-xs font-bold text-blue-700">${escapeHtml(bucket.name)}</div>
        <span class="text-[10px] text-blue-500">${bucket.items.length} 条</span>
      </div>
      <div class="space-y-2">
        ${bucket.items.map(item => `
          <button type="button" data-category-knowledge-id="${escapeHtml(item.id)}" class="w-full rounded-lg border border-blue-100 bg-white p-2 text-left hover:border-blue-300 hover:shadow-sm transition">
            <div class="flex items-center justify-between gap-2">
              <span class="text-xs font-bold text-gray-800 truncate">${escapeHtml(item.title)}</span>
              <span class="shrink-0 rounded-full border px-1.5 py-0.5 text-[10px] ${riskClass(item.riskLevel)}">${riskText(item.riskLevel)}</span>
            </div>
            <div class="mt-1 text-[10px] text-gray-500 truncate">${escapeHtml(item.category)}</div>
            <div class="mt-1 flex flex-wrap gap-1">${(item.keywords || []).slice(0, 3).map(keyword => `<span class="rounded bg-blue-50 px-1.5 py-0.5 text-[10px] text-blue-600">${escapeHtml(keyword)}</span>`).join('')}</div>
          </button>
        `).join('') || '<div class="rounded-lg border border-dashed border-blue-100 bg-white p-3 text-xs text-gray-400">暂无条目，添加知识后会显示在这里。</div>'}
      </div>
      <div id="categoryKnowledgePreview" class="mt-3"></div>
    `;
    if (bucket.items[0]) renderCategoryKnowledgePreview(bucket.items[0]);
  }

  function renderCategoryKnowledgePreview(item) {
    const panel = byId('knowledge-category-detail');
    if (panel) {
      panel.classList.remove('hidden');
      panel.dataset.hasPreview = 'true';
      if (!byId('categoryKnowledgePreview')) {
        panel.innerHTML = '<div id="categoryKnowledgePreview"></div>';
      }
    }
    const preview = byId('categoryKnowledgePreview');
    if (!preview || !item) return;
    preview.innerHTML = `
      <div class="rounded-xl border border-blue-100 bg-white p-3">
        <div class="flex items-center justify-between gap-2">
          <div class="text-xs font-bold text-gray-900 leading-5">${escapeHtml(item.title)}</div>
          <span class="shrink-0 rounded-full border px-1.5 py-0.5 text-[10px] ${riskClass(item.riskLevel)}">${riskText(item.riskLevel)}</span>
        </div>
        <div class="mt-2 text-[10px] text-gray-500">${escapeHtml(item.category)}</div>
        <div class="mt-3 space-y-2 text-[11px] leading-5 text-gray-600">
          <div>
            <div class="font-bold text-gray-800">故障现象</div>
            <p class="line-clamp-3">${escapeHtml(item.phenomenon)}</p>
          </div>
          <div>
            <div class="font-bold text-gray-800">排查要点</div>
            <ol class="list-decimal pl-4 space-y-0.5">
              ${(item.troubleshootingSteps || []).slice(0, 3).map(step => `<li>${escapeHtml(step)}</li>`).join('')}
            </ol>
          </div>
          <div>
            <div class="font-bold text-gray-800">处理建议</div>
            <p class="line-clamp-2">${escapeHtml((item.solutions || [])[0] || '暂无处理建议')}</p>
          </div>
        </div>
        <button type="button" data-category-open-full="${escapeHtml(item.id)}" class="mt-3 w-full rounded-lg bg-blue-600 px-3 py-2 text-xs font-semibold text-white hover:bg-blue-700 transition">
          查看完整知识内容
        </button>
      </div>
    `;
  }

  function showCategoryResults(categoryId) {
    openKnowledgeCategoryPage(categoryId);
  }

  function openKnowledgeCategoryPage(categoryId) {
    const target = `knowledge-category.html?id=${encodeURIComponent(categoryId || 'manual')}`;
    window.location.href = target;
  }

  function showKnowledgeFromCategory(id) {
    const item = allKnowledgeItems().find(row => row.id === id);
    if (!item) return;
    if (!state.categoryOpenId) {
      const owner = categoryBuckets().find(bucket => bucket.items.some(row => row.id === id));
      if (owner) renderCategoryList(owner.id, { open: true });
    }
    renderCategoryKnowledgePreview(item);
    state.results = [{
      item,
      score: 100,
      scorePercent: 98,
      exact: true,
      matchedKeywords: (item.keywords || []).slice(0, 5)
    }];
    state.selectedId = item.id;
    const banner = byId('searchSourceBanner');
    if (banner) {
      banner.innerHTML = `已从知识分类定位到「<b>${escapeHtml(item.title)}</b>」`;
    }
    byId('knowledgeSearchResultSection')?.classList.remove('hidden');
    byId('noExactHint')?.classList.add('hidden');
    renderResultList();
    renderDetail([item.title, ...(item.keywords || [])]);
    setTimeout(() => byId('knowledgeSearchResultSection')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 80);
  }

  async function openKnowledgeDetailPage(id) {
    const item = allKnowledgeItems().find(row => row.id === id);
    if (!item) return;
    try {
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
        pageNumber: '',
        chunkId: '',
        sourceType: item.category,
        highlights: item.keywords || []
      }));
    } catch (error) {
      console.warn('[智能知识库] 缓存知识详情失败:', error);
    }
    // Legacy/local knowledge used KB-* identifiers, while the detail API only
    // accepts the real backend document id. Resolve the virtual id by title or
    // business code before navigating; never silently open the first document.
    let targetId = String(id);
    let resolvedBackendId = !/^KB-/i.test(targetId);
    if (/^KB-/i.test(targetId) && window.MaintenanceApi?.listKnowledge) {
      try {
      const response = await window.MaintenanceApi.listKnowledge({ reviewStatus: 'APPROVED' });
        const rows = response && response.data !== undefined ? response.data : response;
        const match = Array.isArray(rows)
          ? rows.find(row => String(row.id || '') === targetId
            || String(row.knowledgeCode || row.businessId || '') === targetId
            || String(row.title || '').trim() === String(item.title || '').trim())
          : null;
        if (match?.id != null) {
          targetId = String(match.id);
          resolvedBackendId = true;
        }
      } catch (error) {
        console.warn('[智能知识库] 解析知识详情真实ID失败:', error);
      }
    }

    if (!resolvedBackendId) {
      // A legacy KB-* item that no longer exists in the backend is still
      // useful, but it must not become a fake detail URL. Keep the user on
      // the knowledge page and show the category preview instead.
      showKnowledgeFromCategory(id);
      return;
    }

    const target = `knowledge-detail.html?id=${encodeURIComponent(targetId)}`;
    if (window.LegacyVueNavigate && window.LegacyVueNavigate(target)) return;
    window.location.href = target;
  }

  function setAddKnowledgeFeedback(message, type = 'info') {
    const el = byId('addKnowledgeFeedback');
    if (!el) return;
    el.textContent = message || '';
    el.classList.toggle('hidden', !message);
    el.className = `rounded-lg px-3 py-2 text-xs ${message ? '' : 'hidden'} ${
      type === 'error'
        ? 'bg-red-50 text-red-600 border border-red-100'
        : 'bg-blue-50 text-blue-600 border border-blue-100'
    }`;
  }

  function resetAddKnowledgeForm() {
    byId('addKnowledgeForm')?.reset();
    setAddKnowledgeFeedback('');
    populateKnowledgeLibraryOptions('lib-experience');
  }

  function setAddLibraryFeedback(message, type = 'info') {
    const el = byId('addLibraryFeedback');
    if (!el) return;
    el.textContent = message || '';
    el.classList.toggle('hidden', !message);
    el.className = `rounded-lg px-3 py-2 text-xs ${message ? '' : 'hidden'} ${
      type === 'error'
        ? 'bg-red-50 text-red-600 border border-red-100'
        : 'bg-blue-50 text-blue-600 border border-blue-100'
    }`;
  }

  function resetAddLibraryForm() {
    byId('addLibraryForm')?.reset();
    setAddLibraryFeedback('');
  }

  function collectAddKnowledgePayload() {
    const libraryId = byId('newKnowledgeLibrary')?.value || 'lib-experience';
    const library = libraryFor(libraryId);
    return {
      title: byId('newKnowledgeTitle')?.value.trim(),
      deviceType: byId('newKnowledgeDeviceType')?.value || '通用设备',
      faultType: byId('newKnowledgeFaultType')?.value || '经验知识',
      riskLevel: byId('newKnowledgeRiskLevel')?.value || 'medium',
      keywords: byId('newKnowledgeKeywords')?.value || '',
      phenomenon: byId('newKnowledgePhenomenon')?.value || '',
      causes: byId('newKnowledgeCauses')?.value || '',
      troubleshootingSteps: byId('newKnowledgeSteps')?.value || '',
      solutions: byId('newKnowledgeSolutions')?.value || '',
      relatedOrders: byId('newKnowledgeRelatedOrders')?.value || '',
      relatedEquipment: byId('newKnowledgeDeviceType')?.value || '',
      knowledgeBaseId: libraryId,
      knowledgeBaseName: library?.name || ''
    };
  }

  function collectAddLibraryPayload() {
    return {
      name: byId('newLibraryName')?.value.trim(),
      deviceType: byId('newLibraryDeviceType')?.value || '通用设备',
      owner: byId('newLibraryOwner')?.value.trim() || '设备管理部',
      desc: byId('newLibraryDesc')?.value.trim()
    };
  }

  function prependRecommendedKnowledge(item) {
    const list = byId('recommendedKnowledgeList');
    if (!list || !item) return;
    const row = document.createElement('div');
    row.className = 'flex items-start gap-3 p-3 rounded-lg border border-blue-100 hover:border-blue-200 hover:shadow-sm transition bg-blue-50/40 group';
    row.innerHTML = `
      <div class="bg-white text-blue-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-file-circle-plus"></i></div>
      <div class="flex-1 min-w-0">
        <div class="flex items-center gap-2 mb-1">
          <button type="button" data-select-created-knowledge="${escapeHtml(item.id)}" class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition">${escapeHtml(item.title)}</button>
          <span class="bg-blue-100 text-blue-600 text-[10px] px-1 rounded border border-blue-200">新增</span>
        </div>
        <p class="text-xs text-gray-500 truncate mb-2">${escapeHtml(item.knowledgeBaseName || item.category)} / ${escapeHtml(item.phenomenon)}</p>
        <div class="flex gap-2">${(item.keywords || []).slice(0, 3).map(keyword => `<span class="bg-white text-gray-500 text-[10px] px-2 py-0.5 rounded">${escapeHtml(keyword)}</span>`).join('')}</div>
      </div>
      <div class="shrink-0 text-xs">
        <button type="button" data-select-created-knowledge="${escapeHtml(item.id)}" class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition">查看</button>
      </div>
    `;
    list.prepend(row);
  }

  async function renderCreatedKnowledge(item) {
    const search = await window.KnowledgeSearchService.searchKnowledge(item.title);
    state.results = search.results;
    state.selectedId = item.id;
    byId('knowledgeSearchResultSection')?.classList.remove('hidden');
    byId('noExactHint')?.classList.add('hidden');
    const banner = byId('searchSourceBanner');
    if (banner) {
      banner.innerHTML = `已将「<b>${escapeHtml(item.title)}</b>」添加到本地知识库，并为你定位到该条目`;
    }
    renderResultList();
    renderDetail([item.title, ...(item.keywords || [])]);
    setTimeout(() => byId('knowledgeSearchResultSection')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 80);
  }

  async function submitAddKnowledge(event) {
    event.preventDefault();
    event.stopImmediatePropagation();
    const payload = collectAddKnowledgePayload();
    if (!payload.title) {
      setAddKnowledgeFeedback('请填写知识标题', 'error');
      byId('newKnowledgeTitle')?.focus();
      return;
    }
    if (!payload.keywords) {
      setAddKnowledgeFeedback('请至少填写一个关键词，方便后续检索', 'error');
      byId('newKnowledgeKeywords')?.focus();
      return;
    }
    let created;
    try {
      created = await window.KnowledgeBaseData.addItem(payload);
    } catch (error) {
      setAddKnowledgeFeedback(error.message || '知识保存失败', 'error');
      return;
    }
    setAddKnowledgeFeedback(`已保存「${created.title}」，现在可以直接检索命中。`);
    prependRecommendedKnowledge(created);
    renderCreatedKnowledge(created);
    renderKnowledgeSpaces();
    populateKnowledgeLibraryOptions(created.knowledgeBaseId);
  }

  async function submitAddLibrary(event) {
    event.preventDefault();
    event.stopImmediatePropagation();
    const payload = collectAddLibraryPayload();
    if (!payload.name) {
      setAddLibraryFeedback('请填写知识库名称', 'error');
      byId('newLibraryName')?.focus();
      return;
    }
    let created;
    try {
      created = await window.KnowledgeBaseData.addLibrary(payload);
    } catch (error) {
      setAddLibraryFeedback(error.message || '知识库创建失败', 'error');
      return;
    }
    setAddLibraryFeedback(`已创建「${created.name}」，可以继续在下方添加知识条目。`);
    renderKnowledgeSpaces();
    populateKnowledgeLibraryOptions(created.id);
    byId('addKnowledgePanel')?.classList.remove('hidden');
    const knowledgeDevice = byId('newKnowledgeDeviceType');
    if (knowledgeDevice && created.deviceType) knowledgeDevice.value = created.deviceType;
  }

  function bindEvents() {
    document.addEventListener('click', event => {
      const target = event.target;
      const handled = target.closest('#knowledgeSearchBtn, #textSearchModeBtn, #imageSearchModeBtn, #semanticExpandBtn, #advancedFilterBtn, #openKnowledgeCategoryHome, [data-semantic-keyword], #removeImageBtn, #viewRecognizedKnowledgeBtn, [data-select-knowledge], #toggleAddLibraryBtn, #closeAddLibraryBtn, #resetAddLibraryBtn, #toggleAddKnowledgeBtn, #closeAddKnowledgeBtn, #resetAddKnowledgeBtn, [data-select-created-knowledge], [data-knowledge-category], [data-category-knowledge-id], [data-category-open-full]');
      if (!handled) return;
      event.preventDefault();
      event.stopImmediatePropagation();
      if (handled.id === 'knowledgeSearchBtn') runTextSearch();
      else if (handled.id === 'textSearchModeBtn') setMode('text');
      else if (handled.id === 'imageSearchModeBtn') {
        setMode('image');
        byId('imageSearchInput')?.click();
      }
      else if (handled.id === 'semanticExpandBtn') renderSemanticSuggestions();
      else if (handled.id === 'advancedFilterBtn') byId('advancedFilterPanel')?.classList.toggle('hidden');
      else if (handled.id === 'openKnowledgeCategoryHome') openKnowledgeCategoryPage(state.categoryOpenId || 'manual');
      else if (handled.id === 'toggleAddLibraryBtn') byId('addLibraryPanel')?.classList.toggle('hidden');
      else if (handled.id === 'closeAddLibraryBtn') byId('addLibraryPanel')?.classList.add('hidden');
      else if (handled.id === 'resetAddLibraryBtn') resetAddLibraryForm();
      else if (handled.id === 'toggleAddKnowledgeBtn') byId('addKnowledgePanel')?.classList.toggle('hidden');
      else if (handled.id === 'closeAddKnowledgeBtn') byId('addKnowledgePanel')?.classList.add('hidden');
      else if (handled.id === 'resetAddKnowledgeBtn') resetAddKnowledgeForm();
      else if (handled.id === 'removeImageBtn') clearImage();
      else if (handled.id === 'viewRecognizedKnowledgeBtn') gotoRecognizedKnowledge();
      else if (handled.dataset.semanticKeyword) applySemanticKeyword(handled.dataset.semanticKeyword);
      else if (handled.dataset.knowledgeCategory) showCategoryResults(handled.dataset.knowledgeCategory);
      else if (handled.dataset.categoryKnowledgeId) openKnowledgeDetailPage(handled.dataset.categoryKnowledgeId);
      else if (handled.dataset.categoryOpenFull) openKnowledgeDetailPage(handled.dataset.categoryOpenFull);
      else if (handled.dataset.selectCreatedKnowledge) {
        const item = (window.KnowledgeBaseData.getItems ? window.KnowledgeBaseData.getItems() : window.KnowledgeBaseData.items)
          .find(row => row.id === handled.dataset.selectCreatedKnowledge);
        if (item) renderCreatedKnowledge(item);
      }
      else if (handled.dataset.selectKnowledge) {
        state.selectedId = handled.dataset.selectKnowledge;
        renderResultList();
        renderDetail([new URLSearchParams(location.search).get('keyword') || '']);
        byId('knowledgeDetailPanel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    }, true);

    byId('knowledgeSearchInput')?.addEventListener('keydown', event => {
      if (event.key !== 'Enter') return;
      event.preventDefault();
      event.stopImmediatePropagation();
      runTextSearch();
    }, true);

    byId('imageSearchInput')?.addEventListener('change', event => {
      event.stopImmediatePropagation();
      const file = event.target.files && event.target.files[0];
      if (file) handleImageFile(file);
    }, true);

    const dropZone = byId('imageDropZone');
    dropZone?.addEventListener('click', event => {
      event.preventDefault();
      event.stopPropagation();
      if (event.target.closest('#removeImageBtn')) return;
      byId('imageSearchInput')?.click();
    });
    ['dragenter', 'dragover'].forEach(name => {
      dropZone?.addEventListener(name, event => {
        event.preventDefault();
        dropZone.classList.add('upload-drop-active');
      });
    });
    ['dragleave', 'drop'].forEach(name => {
      dropZone?.addEventListener(name, event => {
        event.preventDefault();
        dropZone.classList.remove('upload-drop-active');
      });
    });
    dropZone?.addEventListener('drop', event => {
      const file = event.dataTransfer?.files?.[0];
      if (file) handleImageFile(file);
    });

    byId('addKnowledgeForm')?.addEventListener('submit', submitAddKnowledge, true);
    byId('addLibraryForm')?.addEventListener('submit', submitAddLibrary, true);
  }

  document.addEventListener('DOMContentLoaded', async () => {
    if (!window.KnowledgeSearchService || !window.ImageRecognitionService) return;
    bindEvents();
    await window.KnowledgeBaseData?.refresh?.();
    setMode('text');
    renderKnowledgeSpaces();
    const pageParams = new URLSearchParams(location.search);
    const selectedLibraryId = pageParams.get('libraryId') || 'lib-experience';
    populateKnowledgeLibraryOptions(selectedLibraryId);
    if (pageParams.get('openAddKnowledge') === '1') {
      byId('addKnowledgePanel')?.classList.remove('hidden');
      const library = libraryFor(selectedLibraryId);
      const deviceSelect = byId('newKnowledgeDeviceType');
      if (library?.deviceType && deviceSelect) deviceSelect.value = library.deviceType;
      setTimeout(() => byId('newKnowledgeTitle')?.focus(), 80);
    }
    renderCategoryList('manual', { open: true });
    setTimeout(() => renderCategoryList(state.categoryOpenId || 'manual', { open: Boolean(state.categoryOpenId) }), 800);
    setTimeout(() => renderCategoryList(state.categoryOpenId || 'manual', { open: Boolean(state.categoryOpenId) }), 1600);
    renderKnowledgeResultsFromUrl();
    window.addEventListener('aifix:knowledge-added', () => {
      renderCategoryList('experience', { open: true });
      renderKnowledgeSpaces();
    });
    window.addEventListener('aifix:knowledge-library-added', event => {
      renderKnowledgeSpaces();
      populateKnowledgeLibraryOptions(event.detail?.id || '');
    });
  });
})();
