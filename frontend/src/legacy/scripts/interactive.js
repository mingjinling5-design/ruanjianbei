(function () {
  const pageRoutes = {
    '首页': '1.html',
    '工作台': '工作台.html',
    '任务中心': '任务中心.html',
    '智能知识库': 'ai知识库.html',
    '工单中心': '任务中心.html#orders',
    '设备台账': '设备台账.html'
  };
  const workorderReturnKey = 'workorder-detail-return';

  const skipSelectors = [
    '#attachBtn',
    '#sendBtn',
    '#clearChatBtn',
    '#quoteOrderBtn',
    '#viewDeviceBtn',
    '#viewWorkOrderBtn',
    '#locateChatBtn',
    '.reference-toggle',
    '.knowledge-title',
    '.copy-btn',
    '.like-btn',
    '.dislike-btn',
    '.feedback-option',
    '.attachment-name',
    '.attachment-remove',
    '.device-tab',
    '.task-tab',
    '#knowledgeSearchBtn',
    '#textSearchModeBtn',
    '#imageSearchModeBtn',
    '#imageSearchPanel',
    '#imageDropZone',
    '#imageEmptyState',
    '#imagePreviewState',
    '#imagePreview',
    '#imageFileName',
    '#imageFileSize',
    '#imageError',
    '#recognitionSteps',
    '#recognitionResultCard',
    '#semanticExpandBtn',
    '#advancedFilterBtn',
    '#uploadKnowledgeBtn',
    '#knowledgeUploadInput',
    '#imageSearchInput',
    '[data-knowledge-link]',
    '[data-viewer]',
    '[data-quote]',
    '[data-kb-ref]',
    '[data-kb-chat-action]',
    '[data-open-tab]',
    '[data-order-detail]'
  ].join(',');

  injectInteractionStyles();

  function injectInteractionStyles() {
    if (document.getElementById('globalInteractionStyles')) return;
    const style = document.createElement('style');
    style.id = 'globalInteractionStyles';
    style.textContent = `
      .section-highlight {
        animation: globalSectionPulse 1.2s ease-out;
        box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.18), 0 12px 30px rgba(37, 99, 235, 0.12) !important;
        border-color: rgba(59, 130, 246, 0.55) !important;
      }
      html {
        scroll-behavior: smooth;
      }
      button,
      a[href],
      [role="button"],
      .cursor-pointer {
        -webkit-tap-highlight-color: transparent;
      }
      button:focus-visible,
      a[href]:focus-visible,
      [role="button"]:focus-visible,
      input:focus-visible,
      select:focus-visible,
      textarea:focus-visible {
        outline: 2px solid rgba(37, 99, 235, 0.6);
        outline-offset: 2px;
      }
      button:active,
      [role="button"]:active {
        transform: translateY(1px);
      }
      button:disabled,
      [aria-disabled="true"] {
        cursor: not-allowed;
        opacity: 0.55;
      }
      .cursor-pointer[role="button"] {
        user-select: none;
      }
      .inline-action-status {
        display: inline-flex;
        align-items: center;
        min-height: 22px;
        border-radius: 999px;
        padding: 0 8px;
        background: #eff6ff;
        color: #2563eb;
        border: 1px solid #bfdbfe;
        font-size: 11px;
        font-weight: 700;
        margin-left: 8px;
        vertical-align: middle;
      }
      .is-selected-action {
        color: #2563eb !important;
        background: #eff6ff !important;
        border-color: #bfdbfe !important;
      }
      @keyframes globalSectionPulse {
        0% { background-color: rgba(239, 246, 255, 0.95); }
        100% { background-color: transparent; }
      }
      @media (prefers-reduced-motion: reduce) {
        html { scroll-behavior: auto; }
        .section-highlight { animation: none; }
        button:active,
        [role="button"]:active { transform: none; }
      }
    `;
    document.head.appendChild(style);
  }

  function textOf(element) {
    return (element.innerText || element.textContent || '').replace(/\s+/g, ' ').trim();
  }

  function escapeHtml(text) {
    return String(text).replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
  }

  function legacyRouteUrl(route) {
    const decoded = decodeURIComponent(String(route || ''));
    const [path, hash = ''] = decoded.split('#');
    const hashPart = hash ? `#${hash}` : '';
    const detailMatch = path.match(/^(workorders|devices|knowledge|attachments)\/(.+)$/);
    if (detailMatch) {
      const pages = {
        workorders: 'workorder-detail.html',
        devices: 'device-detail.html',
        knowledge: 'knowledge-detail.html',
        attachments: 'attachment-detail.html'
      };
      return `${pages[detailMatch[1]]}?id=${encodeURIComponent(detailMatch[2])}${hashPart}`;
    }
    if (path === 'workorders/new') return '任务中心.html#orders';
    if (path.endsWith('.html')) return `${path}${hashPart}`;
    return `工作台.html${hashPart}`;
  }

  function routeTo(route) {
    location.href = legacyRouteUrl(route);
  }

  function currentPageName() {
    const parts = location.pathname.replace(/\\/g, '/').split('/');
    return decodeURIComponent(parts[parts.length - 1] || '1.html');
  }

  function currentScrollTop() {
    const main = document.querySelector('main');
    return main ? main.scrollTop : (document.scrollingElement ? document.scrollingElement.scrollTop : window.scrollY);
  }

  function rememberWorkorderReturn(orderId, sourceElement) {
    const row = sourceElement && sourceElement.closest('[id], tr, article, li');
    const rowId = row && row.id ? row.id : '';
    sessionStorage.setItem(workorderReturnKey, JSON.stringify({
      page: currentPageName(),
      hash: location.hash.replace(/^#/, ''),
      scrollTop: currentScrollTop(),
      rowId,
      orderId,
      savedAt: Date.now()
    }));
  }

  function restoreWorkorderReturn() {
    let state = null;
    try {
      state = JSON.parse(sessionStorage.getItem(workorderReturnKey) || 'null');
    } catch {
      state = null;
    }
    if (!state || state.page !== currentPageName() || Date.now() - Number(state.savedAt || 0) > 10 * 60 * 1000) return;
    window.setTimeout(() => {
      const main = document.querySelector('main');
      if (main) main.scrollTop = Number(state.scrollTop || 0);
      else window.scrollTo(0, Number(state.scrollTop || 0));
      const target = state.rowId ? document.getElementById(state.rowId) : null;
      if (target) {
        target.classList.add('section-highlight');
        window.setTimeout(() => target.classList.remove('section-highlight'), 1200);
      }
      sessionStorage.removeItem(workorderReturnKey);
    }, 180);
  }

  function navigateToPage(page) {
    routeTo(encodeURIComponent(page));
  }

  function scrollToSection(id) {
    const el = document.getElementById(id);
    if (!el) return false;
    el.scrollIntoView({ behavior: 'smooth', block: 'center' });
    el.classList.add('section-highlight');
    setTimeout(() => el.classList.remove('section-highlight'), 1200);
    return true;
  }

  function findSectionByKeywords(keywords) {
    const candidates = Array.from(document.querySelectorAll('section, .bg-white, .rounded-xl, main > div, aside'));
    return candidates.find(node => keywords.some(keyword => textOf(node).includes(keyword)));
  }

  function scrollToKeywords(keywords, fallbackId) {
    if (fallbackId && scrollToSection(fallbackId)) return true;
    const section = findSectionByKeywords(keywords);
    if (!section) return false;
    if (!section.id) section.id = `section-${Date.now()}`;
    return scrollToSection(section.id);
  }

  function showInlineStatus(element, message) {
    const container = element.parentElement || element;
    let status = container.querySelector(':scope > .inline-action-status');
    if (!status) {
      status = document.createElement('span');
      status.className = 'inline-action-status';
      element.insertAdjacentElement('afterend', status);
    }
    status.textContent = message;
    setTimeout(() => status.remove(), 1300);
  }

  function activeInputValue() {
    const focused = document.activeElement;
    if (focused && (focused.tagName === 'INPUT' || focused.tagName === 'TEXTAREA')) return focused.value.trim();
    const input = document.querySelector('input[type="text"], input[type="search"], textarea');
    return input ? input.value.trim() : '';
  }

  async function downloadBackendReport(title) {
    if (!window.MaintenanceApi?.exportData) throw new Error('导出接口不可用');
    const data = await window.MaintenanceApi.exportData({ scope: title || 'current-view' });
    const content = JSON.stringify(data && data.data !== undefined ? data.data : data, null, 2);
    const blob = new Blob([content], { type: 'application/json;charset=utf-8' });
    const link = document.createElement('a');
    link.href = URL.createObjectURL(blob);
    link.download = `${title || '导出结果'}-${Date.now()}.json`;
    link.click();
    URL.revokeObjectURL(link.href);
  }

  function routeByLabel(label, sourceElement) {
    const rowText = textOf(sourceElement.closest('tr, li, article, .bg-white, .rounded-xl') || sourceElement);
    if (/工单|待办|告警|处理|任务/.test(label + rowText)) {
      const matched = rowText.match(/WO-\d{8,}-?\d*/i);
      if (matched) {
        rememberWorkorderReturn(matched[0], sourceElement);
        routeTo('workorders/' + encodeURIComponent(matched[0]));
        return true;
      }
      const target = /告警|预警|健康|设备/.test(label + rowText)
        ? '任务中心.html#warnings'
        : /重点|任务/.test(label + rowText)
          ? '任务中心.html#focus'
          : /近期|工单/.test(label + rowText)
            ? '任务中心.html#orders'
            : '任务中心.html#todo';
      routeTo(encodeURIComponent(target));
      return true;
    }
    if (/设备|台账|健康|空压机|水泵|电机|配电柜|CNC/.test(label + rowText)) {
      const id = rowText.includes('2号空压机') ? 'AC-002' : rowText.includes('输送带') ? 'MOTOR-A03' : rowText.includes('冷却水泵') ? 'PUMP-P02' : rowText.includes('配电柜') ? 'GGD-01' : rowText.includes('CNC') ? 'CNC-06' : 'AC-001';
      routeTo('devices/' + id);
      return true;
    }
    if (/知识|案例|规范|手册|标准|引用/.test(label + rowText)) {
      const id = rowText.includes('振动') ? 'KB-002' : rowText.includes('高温') || rowText.includes('过热') ? 'KB-003' : 'KB-001';
      routeTo('knowledge/' + id);
      return true;
    }
    return false;
  }

  function applySearch(element) {
    const query = activeInputValue() || '设备异常';
    const target = findSectionByKeywords(['检索结果', '搜索结果', '知识推荐', '工单列表', '设备列表']) || document.querySelector('main');
    if (target) {
      if (!target.id) target.id = 'search-result-area';
      scrollToSection(target.id);
    }
    const input = document.activeElement && (document.activeElement.tagName === 'INPUT' || document.activeElement.tagName === 'TEXTAREA')
      ? document.activeElement
      : document.querySelector('input[type="text"], input[type="search"], textarea');
    if (input && !input.value.trim()) input.value = query;
    showInlineStatus(element, `已检索：${escapeHtml(query).slice(0, 16)}`);
  }

  function handleAction(element, event) {
    if (element.closest(skipSelectors)) return;
    const label = textOf(element) || element.getAttribute('title') || '操作';
    const href = element.getAttribute && element.getAttribute('href');

    if (href && href !== '#') {
      const page = decodeURIComponent(href.split('/').pop());
      if (Object.values(pageRoutes).includes(page)) return;
    }
    if (event) event.preventDefault();

    if (/搜索|检索|查询/.test(label)) {
      applySearch(element);
    } else if (/语义扩展/.test(label)) {
      const input = document.querySelector('input[type="text"], textarea');
      if (input) {
        input.value = `${input.value || '空压机异常振动'} 可能原因 处理步骤 安全提醒`;
        input.focus();
      }
      showInlineStatus(element, '已补充关键词');
    } else if (/高级筛选|筛选/.test(label)) {
      const filterArea = findSectionByKeywords(['筛选', '状态', '分类', '设备类型']) || element.closest('.bg-white, .rounded-xl');
      if (filterArea) {
        if (!filterArea.id) filterArea.id = 'filter-area';
        scrollToSection(filterArea.id);
      }
      element.classList.toggle('is-selected-action');
      showInlineStatus(element, '筛选已启用');
    } else if (/导出|下载/.test(label)) {
      downloadBackendReport(label)
        .then(() => showInlineStatus(element, '已下载'))
        .catch(error => showInlineStatus(element, error.message || '导出失败'));
    } else if (/新增|新建|创建|发起工单/.test(label)) {
      routeTo('workorders/new');
    } else if (/提交|保存|确认|通过|驳回|完成|处理/.test(label)) {
      element.classList.toggle('is-selected-action');
      element.dataset.done = element.dataset.done === 'true' ? 'false' : 'true';
      showInlineStatus(element, element.dataset.done === 'true' ? '已记录' : '已取消');
    } else if (/刷新|重置|同步/.test(label)) {
      showInlineStatus(element, '已刷新');
      const main = document.querySelector('main');
      if (main && !main.id) main.id = 'main-content';
      if (main) scrollToSection(main.id);
    } else if (/更多|全部|查看|详情|历史|档案|引用|知识|设备|工单|告警|待办|入口|看板|报表|评估|绩效/.test(label)) {
      if (!routeByLabel(label, element)) {
        scrollToKeywords([label.replace(/更多|查看|全部/g, '').trim(), '数据', '列表', '推荐'], undefined);
      }
    } else {
      element.classList.toggle('is-selected-action');
      showInlineStatus(element, '已选择');
    }
  }

  function hydrateExistingControls() {
    document.querySelectorAll('button, a[href="#"], .cursor-pointer').forEach(element => {
      if (element.closest(skipSelectors)) return;
      if (element.tagName === 'A' && element.getAttribute('href') !== '#') return;
      element.setAttribute('role', element.getAttribute('role') || 'button');
      element.setAttribute('tabindex', element.getAttribute('tabindex') || '0');
    });
  }

  document.addEventListener('click', event => {
    const target = event.target.closest('button, a, .cursor-pointer');
    if (!target) return;
    if (target.closest(skipSelectors)) return;
    if (target.tagName === 'A') {
      const href = target.getAttribute('href');
      if (href && href !== '#') return;
    }
    handleAction(target, event);
  });

  document.addEventListener('keydown', event => {
    if (event.key === 'Enter' && event.target.matches('input[type="text"]:not(#chatInput), input[type="search"]')) {
      event.preventDefault();
      applySearch(event.target);
    }
    if ((event.key === 'Enter' || event.key === ' ') && event.target.classList.contains('cursor-pointer')) {
      handleAction(event.target, event);
    }
  });

  document.addEventListener('DOMContentLoaded', () => {
    hydrateExistingControls();
    restoreWorkorderReturn();
  });
})();
