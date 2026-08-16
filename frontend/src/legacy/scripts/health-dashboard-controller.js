(function () {
  'use strict';

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, char => ({
      '&': '&amp;',
      '<': '&lt;',
      '>': '&gt;',
      '"': '&quot;',
      "'": '&#39;'
    }[char]));
  }

  function setText(id, value) {
    const node = document.getElementById(id);
    if (node) node.textContent = String(value == null ? '--' : value);
  }

  function scoreOf(device) {
    const value = Number(device && device.health);
    return Number.isFinite(value) ? value : null;
  }

  function daysOf(device) {
    const value = Number(device && device.nextMaintenanceDays);
    return Number.isFinite(value) ? value : null;
  }

  function updateHealthRing(score) {
    const node = document.getElementById('hero-health-ring');
    if (!node || !window.echarts) return;
    const chart = window.echarts.getInstanceByDom(node) || window.echarts.init(node);
    const hasScore = Number.isFinite(Number(score));
    const value = hasScore ? Math.max(0, Math.min(100, Number(score))) : 0;
    chart.setOption({
      series: [{
        type: 'pie',
        radius: ['80%', '100%'],
        avoidLabelOverlap: false,
        hoverAnimation: false,
        label: { show: false },
        labelLine: { show: false },
        data: [
          { value, itemStyle: { color: hasScore ? '#2563eb' : '#cbd5e1' } },
          { value: hasScore ? 100 - value : 100, itemStyle: { color: '#e5e7eb' } }
        ]
      }]
    }, true);
  }

  function severityFor(score, dueDays) {
    if (score === null) {
      return dueDays !== null && dueDays <= 15
        ? { label: '临近保养', wrap: 'bg-yellow-50/60 border-yellow-100', iconWrap: 'bg-yellow-100 text-yellow-600', icon: 'fa-calendar-check', tag: 'bg-yellow-500', bar: 'bg-yellow-500' }
        : { label: '待补充测量', wrap: 'bg-slate-50 border-slate-200', iconWrap: 'bg-slate-100 text-slate-500', icon: 'fa-clipboard-question', tag: 'bg-slate-500', bar: 'bg-slate-400' };
    }
    if (score < 65) return { label: '严重', wrap: 'bg-red-50/60 border-red-100', iconWrap: 'bg-red-100 text-red-500', icon: 'fa-triangle-exclamation', tag: 'bg-red-500', bar: 'bg-red-500' };
    if (score < 80) return { label: '警告', wrap: 'bg-orange-50/60 border-orange-100', iconWrap: 'bg-orange-100 text-orange-500', icon: 'fa-bell', tag: 'bg-orange-500', bar: 'bg-orange-500' };
    return { label: dueDays !== null && dueDays <= 15 ? '临近保养' : '注意', wrap: 'bg-yellow-50/60 border-yellow-100', iconWrap: 'bg-yellow-100 text-yellow-600', icon: 'fa-circle-exclamation', tag: 'bg-yellow-500', bar: 'bg-yellow-500' };
  }

  function renderWarningList(devices, measuredCount, noDataCount) {
    const list = document.getElementById('device-warning-list');
    if (!list) return;
    const rows = devices
      .map(device => ({ device, score: scoreOf(device), dueDays: daysOf(device) }))
      .filter(item => (item.score !== null && item.score < 85) || (item.dueDays !== null && item.dueDays <= 15))
      .sort((a, b) => (a.score === null ? 101 : a.score) - (b.score === null ? 101 : b.score) || (a.dueDays === null ? 9999 : a.dueDays) - (b.dueDays === null ? 9999 : b.dueDays))
      .slice(0, 3);

    document.getElementById('device-warning-basis')?.replaceChildren(document.createTextNode(`依据：${measuredCount} 台有有效测量，${noDataCount} 台待补充测量；保养提醒按台账日期计算`));
    document.getElementById('device-warning-basis')?.replaceChildren(document.createTextNode('依据已计算健康分和台账保养日期；缺少检测与完整台账数据的设备不参与评分'));
    if (!rows.length && !noDataCount) {
      list.innerHTML = '<li class="rounded-lg border border-dashed border-gray-200 p-6 text-center text-xs text-gray-400">暂无基于真实测量值的健康预警。</li>';
      return;
    }

    const markup = rows.map(({ device, score, dueDays }) => {
      const severity = severityFor(score, dueDays);
      const dueLabel = dueDays === null ? '未配置保养日期' : dueDays < 0 ? `已逾期 ${Math.abs(dueDays)} 天` : `${dueDays} 天后保养`;
      const healthLabel = score === null ? '健康分暂无有效测量' : `健康分 ${score}`;
      const bar = score === null ? '' : `<div class="mt-2 h-1.5 rounded-full bg-white/70 overflow-hidden"><div class="h-full ${severity.bar}" style="width:${Math.max(8, Math.min(100, score))}%"></div></div>`;
      return `<li class="${severity.wrap} rounded-lg border p-3">
        <div class="flex items-start gap-3">
          <div class="${severity.iconWrap} w-8 h-8 rounded-full flex items-center justify-center shrink-0 mt-0.5"><i class="fa-solid ${severity.icon}"></i></div>
          <div class="flex-1 min-w-0">
            <div class="flex justify-between items-center mb-0.5 gap-2"><span class="text-gray-800 text-sm font-bold truncate">${escapeHtml(device.name)}</span><span class="text-[10px] text-gray-400 shrink-0">${escapeHtml(dueLabel)}</span></div>
            <div class="text-xs text-gray-500 truncate">${escapeHtml(healthLabel)}，区域：${escapeHtml(device.area)}</div>
          </div>
          <span class="${severity.tag} text-white text-[10px] px-1.5 py-0.5 rounded shrink-0">${severity.label}</span>
        </div>
        ${bar}
      </li>`;
    });
    if (noDataCount && !rows.some(item => item.score === null)) {
      markup.push(`<li class="rounded-lg border border-dashed border-slate-200 bg-slate-50 p-3 text-xs text-slate-500">${noDataCount} 台设备没有有效测量值，未参与健康评分或风险判断。</li>`);
    }
    list.innerHTML = markup.join('');
  }

  function updateTodoHealthCount(criticalCount, warningCount, openOrderCount) {
    const total = document.getElementById('todo-total-count');
    const list = document.getElementById('todo-list');
    const item = list ? Array.from(list.children).find(node => node.textContent.includes('设备健康预警')) : null;
    const healthCount = criticalCount + warningCount;
    if (item) {
      const spans = item.querySelectorAll('span');
      const badge = spans[spans.length - 1];
      if (badge) {
        badge.textContent = String(healthCount);
        badge.className = `${healthCount ? 'bg-red-500 text-white' : 'bg-gray-200 text-gray-500'} text-xs min-w-6 h-6 px-1.5 flex items-center justify-center rounded-full font-bold`;
      }
      const basis = Array.from(item.querySelectorAll('div')).find(node => node.textContent.includes('健康分'));
      if (basis) basis.textContent = '有效测量健康分 < 80';
    }
    if (total && list) {
      const counts = Array.from(list.children).map(node => {
        const spans = node.querySelectorAll('span');
        const badge = spans[spans.length - 1];
        return badge ? Number(badge.textContent) : 0;
      }).filter(value => Number.isFinite(value));
      total.textContent = String(counts.reduce((sum, value) => sum + value, 0));
    }
    setText('todo-basis', `依据：${openOrderCount} 单未关闭工单，${healthCount} 台有真实测量预警设备`);
  }

  document.addEventListener('DOMContentLoaded', function () {
    const chartData = window.MaintenanceChartData;
    if (!chartData) return;
    if (window.__syncHealthDashboard) {
      window.__syncHealthDashboard();
      return;
    }
    let attempts = 0;
    function sync() {
      if (chartData.healthOverview && !chartData.healthOverview.loaded && attempts < 200) {
        attempts += 1;
        window.setTimeout(sync, 50);
        return;
      }
    const devices = Array.isArray(chartData.devices) ? chartData.devices : [];
    const scores = devices.map(scoreOf).filter(value => value !== null);
    const score = chartData.healthScore();
    const noDataCount = devices.filter(device => scoreOf(device) === null).length;
    const criticalCount = scores.filter(value => value < 65).length;
    const warningCount = scores.filter(value => value >= 65 && value < 80).length;
    const maintenanceCount = devices.filter(device => {
      const days = daysOf(device);
      return days !== null && days <= 15;
    }).length;
    const openOrderCount = chartData.workOrders.filter(order => !order.closedAt).length;

    setText('hero-health-score', score === null ? '--' : score);
    setText('hero-health-basis', scores.length ? `有测量 ${scores.length}/${devices.length} 台` : '暂无有效测量');
    setText('hero-health-basis', scores.length ? '已纳入真实检测或台账健康分' : '暂无可计算健康分');
    setText('alert-critical-count', criticalCount);
    setText('alert-warning-count', warningCount);
    setText('alert-maintenance-count', maintenanceCount);
    setText('nav-alert-count', openOrderCount + criticalCount + maintenanceCount);
    updateHealthRing(score);
    renderWarningList(devices, scores.length, noDataCount);
    updateTodoHealthCount(criticalCount, warningCount, openOrderCount);
    }
    window.__syncHealthDashboard = sync;
    sync();
  });
})();
