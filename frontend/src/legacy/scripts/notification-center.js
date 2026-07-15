(function() {
  const CENTER_ID = 'aifix-notification-center';
  const STYLE_ID = 'aifix-notification-center-style';
  let notifications = [];
  let loading = false;
  let initialized = false;
  let currentTrigger = null;
  let outsideClickHandler = null;
  let pendingLoadTimer = null;
  let activeFilter = 'all';

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function normalizeRows(response) {
    const payload = response && response.data !== undefined ? response.data : response;
    if (Array.isArray(payload)) return payload;
    if (payload && Array.isArray(payload.records)) return payload.records;
    if (payload && Array.isArray(payload.rows)) return payload.rows;
    return [];
  }

  function isUnread(item) {
    const status = String(item.status || '').toUpperCase();
    return !['HANDLED', 'READ', 'DONE', 'CLOSED'].includes(status);
  }

  function severityClass(value) {
    const text = String(value || '').toUpperCase();
    if (/HIGH|URGENT|CRITICAL|SEVERE/.test(text)) return 'is-high';
    if (/LOW|INFO/.test(text)) return 'is-low';
    return 'is-medium';
  }

  function severityLabel(value) {
    const text = String(value || '').toUpperCase();
    if (/HIGH|URGENT|CRITICAL|SEVERE/.test(text)) return '高优先级';
    if (/LOW|INFO/.test(text)) return '提醒';
    return '普通';
  }

  function timeText(value) {
    if (!value) return '--';
    const raw = String(value).replace('T', ' ');
    return raw.length > 19 ? raw.slice(0, 19) : raw;
  }

  function injectStyle() {
    if (document.getElementById(STYLE_ID)) return;
    const style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent = `
      .aifix-notification-trigger { position: relative; border-radius: 999px; outline: none; }
      .aifix-notification-trigger:focus-visible { box-shadow: 0 0 0 3px rgba(255,255,255,.28); }
      .aifix-notification-center {
        position: fixed;
        top: 62px;
        right: 18px;
        z-index: 9999;
        width: min(390px, calc(100vw - 24px));
        max-height: min(620px, calc(100vh - 84px));
        display: none;
        overflow: hidden;
        border: 1px solid rgba(203, 213, 225, .9);
        border-radius: 12px;
        background: #fff;
        color: #0f172a;
        box-shadow: 0 24px 60px rgba(15, 23, 42, .22);
      }
      .aifix-notification-center.open { display: flex; flex-direction: column; }
      .aifix-notification-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        padding: 14px 16px;
        border-bottom: 1px solid #e5e7eb;
        background: #f8fafc;
      }
      .aifix-notification-head strong { display: block; font-size: 15px; font-weight: 900; }
      .aifix-notification-head span { display: block; margin-top: 2px; color: #64748b; font-size: 12px; }
      .aifix-notification-close {
        width: 32px;
        height: 32px;
        border: 1px solid #dbe3ef;
        border-radius: 8px;
        background: #fff;
        color: #334155;
        cursor: pointer;
      }
      .aifix-notification-filters {
        display: flex;
        gap: 4px;
        padding: 10px 12px 8px;
        border-bottom: 1px solid #eef2f7;
        background: #fff;
        overflow-x: auto;
      }
      .aifix-notification-filter {
        min-height: 30px;
        border: 1px solid transparent;
        border-radius: 8px;
        background: transparent;
        color: #64748b;
        padding: 0 10px;
        cursor: pointer;
        font-size: 12px;
        font-weight: 800;
        white-space: nowrap;
      }
      .aifix-notification-filter:hover { background: #f1f5f9; color: #1e3a5f; }
      .aifix-notification-filter.active { border-color: #bfdbfe; background: #eff6ff; color: #1d4ed8; }
      .aifix-notification-list { min-height: 120px; overflow-y: auto; padding: 8px; }
      .aifix-notification-item {
        width: 100%;
        display: grid;
        gap: 6px;
        margin: 0 0 8px;
        padding: 12px;
        border: 1px solid #e5e7eb;
        border-radius: 10px;
        background: #fff;
        text-align: left;
        cursor: pointer;
        transition: border-color 150ms ease, background 150ms ease, opacity 150ms ease;
      }
      .aifix-notification-item:hover { border-color: #bfdbfe; background: #eff6ff; }
      .aifix-notification-item:focus-visible { outline: 2px solid #5b8cff; outline-offset: 2px; }
      .aifix-notification-item.is-read { opacity: .68; }
      .aifix-notification-item.is-announcement { border-color: #dbeafe; background: #f8fbff; }
      .aifix-notification-title { display: flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 900; }
      .aifix-notification-dot { width: 8px; height: 8px; border-radius: 999px; background: #f59e0b; flex: 0 0 auto; }
      .aifix-notification-dot.is-high { background: #ef4444; }
      .aifix-notification-dot.is-low { background: #22c55e; }
      .aifix-notification-message { margin: 0; color: #475569; font-size: 12px; line-height: 1.6; word-break: break-word; }
      .aifix-notification-meta { display: flex; flex-wrap: wrap; gap: 6px; color: #94a3b8; font-size: 11px; }
      .aifix-notification-empty { padding: 36px 16px; color: #64748b; text-align: center; font-size: 13px; }
      .aifix-notification-foot {
        display: flex;
        justify-content: flex-end;
        gap: 8px;
        padding: 10px 12px;
        border-top: 1px solid #e5e7eb;
        background: #f8fafc;
      }
      .aifix-notification-foot button {
        min-height: 32px;
        border: 1px solid #dbe3ef;
        border-radius: 8px;
        background: #fff;
        color: #2563eb;
        padding: 0 10px;
        cursor: pointer;
        font-size: 12px;
        font-weight: 800;
      }
      .aifix-notification-foot [data-notification-manage] { margin-right: auto; border-color: #2563eb; background: #2563eb; color: #fff; }
      .aifix-notification-foot [data-notification-manage]:hover { background: #1d4ed8; }
      @media (max-width: 560px) {
        .aifix-notification-center { top: 58px; right: 12px; left: 12px; width: auto; }
      }
    `;
    document.head.appendChild(style);
  }

  function ensureCenter() {
    let center = document.getElementById(CENTER_ID);
    if (center) return center;
    center = document.createElement('section');
    center.id = CENTER_ID;
    center.className = 'aifix-notification-center';
    center.setAttribute('aria-live', 'polite');
    center.innerHTML = `
      <header class="aifix-notification-head">
        <div><strong>通知中心</strong><span data-notification-summary>正在加载通知</span></div>
        <button class="aifix-notification-close" type="button" aria-label="关闭通知">×</button>
      </header>
      <nav class="aifix-notification-filters" aria-label="通知筛选">
        <button type="button" class="aifix-notification-filter active" data-notification-filter="all">全部</button>
        <button type="button" class="aifix-notification-filter" data-notification-filter="unread">未读</button>
        <button type="button" class="aifix-notification-filter" data-notification-filter="announcement">通知公告</button>
        <button type="button" class="aifix-notification-filter" data-notification-filter="system">系统提醒</button>
      </nav>
      <div class="aifix-notification-list" data-notification-list></div>
      <footer class="aifix-notification-foot">
        <button type="button" data-notification-manage style="display:none">发布公告</button>
        <button type="button" data-notification-refresh>刷新</button>
        <button type="button" data-notification-read-all>全部已读</button>
      </footer>
    `;
    document.body.appendChild(center);
    center.querySelector('.aifix-notification-close').addEventListener('click', closeCenter);
    center.querySelector('[data-notification-refresh]').addEventListener('click', () => loadNotifications(true));
    center.querySelector('[data-notification-read-all]').addEventListener('click', markAllRead);
    center.querySelectorAll('[data-notification-filter]').forEach(function(button) {
      button.addEventListener('click', function() {
        activeFilter = this.getAttribute('data-notification-filter') || 'all';
        center.querySelectorAll('[data-notification-filter]').forEach(function(item) {
          item.classList.toggle('active', item === button);
        });
        renderCenter();
      });
    });
    const manageButton = center.querySelector('[data-notification-manage]');
    const isAdmin = String(localStorage.getItem('role') || '').toLowerCase() === 'admin';
    if (manageButton && isAdmin) {
      manageButton.style.display = '';
      manageButton.addEventListener('click', function() {
        window.location.href = '/admin/announcements#announcements';
      });
    }
    return center;
  }

  function candidateTriggers() {
    return Array.from(document.querySelectorAll('.fa-bell, [title="通知"], [aria-label="通知"]'))
      .map(function(node) {
        return node.closest('button, .relative, [title="通知"], [aria-label="通知"]') || node;
      })
      .filter(function(node, index, arr) {
        return node && arr.indexOf(node) === index;
      });
  }

  function updateBadges() {
    const unread = notifications.filter(isUnread).length;
    const value = unread > 99 ? '99+' : String(unread);
    const badges = Array.from(document.querySelectorAll('#nav-alert-count, #navAuditBadge'));
    candidateTriggers().forEach(function(trigger) {
      let badge = trigger.querySelector('.aifix-notification-badge');
      if (!badge) badge = trigger.querySelector('span');
      if (badge && !badges.includes(badge)) badges.push(badge);
    });
    badges.forEach(function(badge) {
      badge.textContent = value;
      badge.classList.toggle('hidden', unread === 0);
      badge.style.display = unread === 0 ? 'none' : '';
    });
  }

  function renderCenter() {
    const center = ensureCenter();
    const list = center.querySelector('[data-notification-list]');
    const summary = center.querySelector('[data-notification-summary]');
    const unread = notifications.filter(isUnread).length;
    summary.textContent = loading ? '正在加载通知' : `${unread} 条未读 / 共 ${notifications.length} 条`;

    if (loading) {
      list.innerHTML = '<div class="aifix-notification-empty">正在读取通知...</div>';
      return;
    }

    const visible = notifications.filter(function(item) {
      if (activeFilter === 'unread') return isUnread(item);
      if (activeFilter === 'announcement') return String(item.type || '').toUpperCase() === 'ANNOUNCEMENT';
      if (activeFilter === 'system') return String(item.type || '').toUpperCase() !== 'ANNOUNCEMENT';
      return true;
    });

    if (!visible.length) {
      const emptyText = activeFilter === 'unread' ? '没有未读消息' : activeFilter === 'announcement' ? '暂无通知公告' : activeFilter === 'system' ? '暂无系统提醒' : '暂无通知';
      list.innerHTML = '<div class="aifix-notification-empty">' + emptyText + '</div>';
      return;
    }

    list.innerHTML = visible.slice(0, 50).map(function(item) {
      const read = !isUnread(item);
      const severity = severityClass(item.severity || item.level || item.priority);
      const announcement = String(item.type || '').toUpperCase() === 'ANNOUNCEMENT';
      return `
        <button type="button" class="aifix-notification-item ${read ? 'is-read' : ''} ${announcement ? 'is-announcement' : ''}" data-notification-id="${escapeHtml(item.id)}">
          <div class="aifix-notification-title">
            <span class="aifix-notification-dot ${severity}"></span>
            <span>${escapeHtml(item.title || item.type || '系统通知')}</span>
          </div>
          <p class="aifix-notification-message">${escapeHtml(item.message || item.content || item.description || '暂无通知内容')}</p>
          <div class="aifix-notification-meta">
            <span>${escapeHtml(announcement ? '通知公告' : '系统提醒')}</span>
            <span>${escapeHtml(severityLabel(item.severity || item.level || item.priority))}</span>
            <span>${escapeHtml(read ? '已读' : '未读')}</span>
            <span>${escapeHtml(timeText(item.createdAt || item.updatedAt || item.handledAt))}</span>
          </div>
        </button>
      `;
    }).join('');

    list.querySelectorAll('[data-notification-id]').forEach(function(button) {
      button.addEventListener('click', function() {
        markOneRead(this.getAttribute('data-notification-id'));
      });
    });
  }

  async function loadNotifications(force) {
    if (loading && !force) return;
    loading = true;
    renderCenter();
    try {
      const api = window.MaintenanceApi || window.AifixNotificationApi;
      if (!api?.listNotifications) throw new Error('Notification API is unavailable');
      notifications = normalizeRows(await api.listNotifications());
    } catch (error) {
      console.warn('[notification-center] load failed:', error);
      notifications = [];
      const center = ensureCenter();
      center.querySelector('[data-notification-list]').innerHTML = '<div class="aifix-notification-empty">通知加载失败，请稍后重试</div>';
      center.querySelector('[data-notification-summary]').textContent = '加载失败';
    } finally {
      loading = false;
      updateBadges();
      renderCenter();
    }
  }

  async function markOneRead(id) {
    if (!id) return;
    const item = notifications.find(row => String(row.id) === String(id));
    if (!item || !isUnread(item)) return;
    try {
      const api = window.MaintenanceApi || window.AifixNotificationApi;
      await api.markNotificationRead(id);
      item.status = 'HANDLED';
      item.handledAt = new Date().toISOString();
      updateBadges();
      renderCenter();
    } catch (error) {
      console.warn('[notification-center] mark read failed:', error);
    }
  }

  async function markAllRead() {
    const unreadItems = notifications.filter(function(item) {
      if (!isUnread(item)) return false;
      if (activeFilter === 'announcement') return String(item.type || '').toUpperCase() === 'ANNOUNCEMENT';
      if (activeFilter === 'system') return String(item.type || '').toUpperCase() !== 'ANNOUNCEMENT';
      return true;
    });
    for (const item of unreadItems) {
      await markOneRead(item.id);
    }
  }

  function openCenter(trigger) {
    currentTrigger = trigger;
    trigger.setAttribute('aria-expanded', 'true');
    ensureCenter().classList.add('open');
    loadNotifications(false);
  }

  function closeCenter() {
    ensureCenter().classList.remove('open');
    if (currentTrigger) currentTrigger.setAttribute('aria-expanded', 'false');
    currentTrigger = null;
  }

  function toggleCenter(trigger) {
    const center = ensureCenter();
    if (center.classList.contains('open') && currentTrigger === trigger) {
      closeCenter();
    } else {
      openCenter(trigger);
    }
  }

  function bindTriggers() {
    candidateTriggers().forEach(function(trigger) {
      if (trigger.dataset.notificationCenterBound === '1') return;
      trigger.dataset.notificationCenterBound = '1';
      trigger.classList.add('aifix-notification-trigger');
      trigger.setAttribute('role', trigger.getAttribute('role') || 'button');
      trigger.setAttribute('tabindex', trigger.getAttribute('tabindex') || '0');
      trigger.setAttribute('aria-label', '打开通知中心');
      trigger.setAttribute('aria-haspopup', 'dialog');
      trigger.setAttribute('aria-expanded', 'false');
      trigger.addEventListener('click', function(event) {
        event.preventDefault();
        event.stopPropagation();
        toggleCenter(trigger);
      });
      trigger.addEventListener('keydown', function(event) {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          toggleCenter(trigger);
        }
      });
    });
  }

  function destroy() {
    if (outsideClickHandler) {
      document.removeEventListener('click', outsideClickHandler);
      outsideClickHandler = null;
    }
    if (pendingLoadTimer) {
      window.clearTimeout(pendingLoadTimer);
      pendingLoadTimer = null;
    }
    const center = document.getElementById(CENTER_ID);
    if (center) center.remove();
    initialized = false;
    currentTrigger = null;
  }

  function init() {
    if (initialized) return destroy;
    initialized = true;
    injectStyle();
    ensureCenter();
    bindTriggers();
    outsideClickHandler = function(event) {
      const center = document.getElementById(CENTER_ID);
      if (!center || !center.classList.contains('open')) return;
      if (center.contains(event.target)) return;
      if (event.target.closest('.aifix-notification-trigger')) return;
      closeCenter();
    };
    document.addEventListener('click', outsideClickHandler);
    pendingLoadTimer = window.setTimeout(() => {
      pendingLoadTimer = null;
      loadNotifications(false);
    }, 150);
    return destroy;
  }

  window.AifixNotificationCenter = { init, destroy, refresh: () => loadNotifications(true) };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
