(function () {
  'use strict';

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, char => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[char]));
  }

  function valueOf(row, camel, snake) {
    return row && (row[camel] != null ? row[camel] : row[snake]);
  }

  async function init() {
    const api = window.MaintenanceApi;
    const id = new URLSearchParams(location.search).get('id') || '';
    if (!api || !id) return;
    const feedback = document.getElementById('measurementFeedback');

    async function loadHealthAndMeasurements() {
      let health;
      let measurements;
      try {
        const [healthResponse, measurementsResponse] = await Promise.all([
          api.getDeviceHealth(id),
          api.getDeviceMeasurements(id, { limit: 100 })
        ]);
        health = unwrap(healthResponse) || {};
        measurements = unwrap(measurementsResponse) || [];
        window.AifixOfflineCache?.put(`device-health:${id}`, health);
        window.AifixOfflineCache?.put(`device-measurements:${id}`, measurements);
      } catch (error) {
        health = window.AifixOfflineCache?.get(`device-health:${id}`) || {};
        measurements = window.AifixOfflineCache?.get(`device-measurements:${id}`) || [];
        if (!Object.keys(health).length) throw error;
        if (feedback) feedback.textContent = '当前离线，显示最近缓存的设备检测数据。';
      }
      const scoreValue = health.score === undefined || health.score === null || health.score === '' ? null : Number(health.score);
      const score = Number.isFinite(scoreValue) ? scoreValue : null;
      const riskMap = { low: '低', medium: '中', high: '高' };
      const risk = riskMap[health.riskLevel] || health.riskLevel || '--';
      const riskTag = document.getElementById('riskTag');
      if (riskTag) riskTag.textContent = health.status === 'NO_DATA' ? '待补充测量' : `风险${risk}`;
      const mode = document.getElementById('conditionMode');
      if (mode) mode.textContent = health.dataMode === 'MEASUREMENT' && score !== null ? `真实检测健康度 ${score}` : '待录入真实检测数据';

      if (mode) {
        if (score === null) mode.textContent = health.dataMode === 'MEASUREMENT_UNASSESSED' ? '检测数据暂未形成可判定评分' : '待补充健康数据';
        else if (health.dataMode === 'MEASUREMENT_AND_PROFILE') mode.textContent = '检测指标 + 台账健康度 ' + score;
        else if (health.dataMode === 'PROFILE') mode.textContent = '台账状态健康度 ' + score;
        else mode.textContent = '真实检测健康度 ' + score;
      }

      const rows = Array.isArray(measurements) ? measurements : [];
      const list = document.getElementById('measurementList');
      if (list) {
        list.innerHTML = rows.slice(0, 8).map(row => {
          const quality = valueOf(row, 'quality', 'quality') || 'GOOD';
          const color = quality === 'ALERT' ? 'red' : quality === 'WARNING' ? 'orange' : 'green';
          return `<div class="rounded-xl border border-${color}-100 bg-${color}-50/40 p-3">
            <div class="flex justify-between gap-2"><b>${escapeHtml(valueOf(row, 'metricName', 'metric_name'))}</b><span class="text-${color}-600 text-xs font-bold">${escapeHtml(quality)}</span></div>
            <div class="mt-2 text-xl font-extrabold">${escapeHtml(valueOf(row, 'value', 'metric_value'))} <small class="text-xs text-gray-500">${escapeHtml(row.unit)}</small></div>
            <div class="mt-1 text-[11px] text-gray-400">${escapeHtml(valueOf(row, 'measuredAt', 'measured_at'))} · ${escapeHtml(row.source || 'MANUAL')}${row.note ? ` · ${escapeHtml(row.note)}` : ''}</div>
          </div>`;
        }).join('') || '<div class="col-span-2 rounded-xl border border-dashed border-gray-200 p-6 text-center text-sm text-gray-400">暂无检测值，请录入现场数据。</div>';
      }

      const byTime = rows.slice().reverse();
      const chart = window.echarts && document.getElementById('runChart') ? echarts.getInstanceByDom(document.getElementById('runChart')) || echarts.init(document.getElementById('runChart')) : null;
      if (chart && byTime.length) {
        chart.setOption({
          tooltip: { trigger: 'axis' },
          legend: { top: 0 },
          grid: { left: 42, right: 20, top: 38, bottom: 30 },
          xAxis: { type: 'category', data: byTime.map(row => String(valueOf(row, 'measuredAt', 'measured_at') || '').slice(5, 16)) },
          yAxis: { type: 'value', scale: true },
          series: [{ name: '检测值', type: 'line', smooth: true, data: byTime.map(row => {
            const value = valueOf(row, 'value', 'metric_value');
            if (value === undefined || value === null || value === '') return null;
            const numeric = Number(value);
            return Number.isFinite(numeric) ? numeric : null;
          }), itemStyle: { color: '#2563eb' } }]
        }, true);
      }
    }

    async function loadReliability() {
      const data = unwrap(await api.getDeviceReliability(id)) || {};
      const stats = document.getElementById('reliabilityStats');
      if (stats) stats.innerHTML = [
        ['平均故障间隔', `${data.mtbfHours || 0}h`], ['平均修复时间', `${data.mttrMinutes || 0}min`],
        ['停机', `${data.downtimeMinutes || 0}min`], ['重复故障', `${data.repeatFailureRate || 0}%`]
      ].map(item => `<div class="rounded-lg bg-gray-50 p-2"><span class="text-gray-400">${item[0]}</span><b class="block mt-1 text-gray-700">${item[1]}</b></div>`).join('');
      const list = document.getElementById('faultHistoryList');
      const events = Array.isArray(data.events) ? data.events : [];
      if (list) list.innerHTML = events.slice(0, 5).map(row => `<li class="rounded-xl border border-gray-100 p-3"><b>${escapeHtml(valueOf(row, 'failureMode', 'failure_mode'))}</b><div class="mt-1 text-xs">${escapeHtml(valueOf(row, 'repairAction', 'repair_action'))}</div></li>`).join('') || '<li class="rounded-xl border border-dashed border-gray-200 p-3 text-gray-400">暂无标准化故障历史</li>';
    }

    async function loadBom() {
      const rows = unwrap(await api.getDeviceBom(id)) || [];
      const list = document.getElementById('deviceBomList');
      if (!list) return;
      list.innerHTML = (Array.isArray(rows) ? rows : []).map(row => {
        const stock = Number(valueOf(row, 'stockQuantity', 'stock_quantity') || 0);
        const safety = Number(valueOf(row, 'safetyStock', 'safety_stock') || 0);
        const low = stock <= safety;
        return `<div class="rounded-xl border ${low ? 'border-orange-200 bg-orange-50' : 'border-gray-100'} p-3"><div class="flex justify-between"><b>${escapeHtml(valueOf(row, 'partName', 'part_name'))}</b><span class="text-xs ${low ? 'text-orange-600' : 'text-green-600'}">${low ? '库存不足' : '库存正常'}</span></div><div class="mt-1 text-xs text-gray-500">${escapeHtml(valueOf(row, 'partCode', 'part_code'))} · 库存 ${stock} / 安全库存 ${safety}</div></div>`;
      }).join('') || '<div class="rounded-xl border border-dashed border-gray-200 p-5 text-center text-gray-400">尚未配置设备物料清单</div>';
    }

    async function loadMaintenanceContext() {
      const [planResponse, orderResponse] = await Promise.all([
        api.listPreventivePlans({ deviceId: id }),
        api.listMyWorkOrders()
      ]);
      const plans = unwrap(planResponse) || [];
      const orders = unwrap(orderResponse) || [];
      const planList = document.getElementById('maintenancePlanList');
      if (planList) planList.innerHTML = (Array.isArray(plans) ? plans : []).map(row => `<div class="rounded-xl border border-blue-100 bg-blue-50/50 p-3"><div class="flex justify-between gap-2"><b>${escapeHtml(valueOf(row, 'planName', 'plan_name'))}</b><span class="text-xs font-bold ${Number(row.enabled) === 1 ? 'text-green-600' : 'text-gray-400'}">${Number(row.enabled) === 1 ? '启用' : '停用'}</span></div><div class="mt-1 text-xs text-gray-500">${escapeHtml(valueOf(row, 'inspectionLevel', 'inspection_level'))} 级 · 每 ${escapeHtml(valueOf(row, 'cycleDays', 'cycle_days'))} 天 · 下次 ${escapeHtml(valueOf(row, 'nextRunAt', 'next_run_at'))}</div><div class="mt-1 text-xs text-gray-500">${escapeHtml(row.assignedTeam || '')} · ${escapeHtml(row.assigneeName || '待分派')}</div></div>`).join('') || '<div class="rounded-xl border border-dashed border-gray-200 p-3 text-gray-400">管理员尚未配置维护计划</div>';
      const relevantOrders = (Array.isArray(orders) ? orders : []).filter(row => String(row.deviceId || '') === String(id) && row.source === '预防性维护');
      const orderList = document.getElementById('deviceMaintenanceOrders');
      if (orderList) orderList.innerHTML = relevantOrders.slice(0, 5).map(row => `<a href="/user/workorder-detail?id=${encodeURIComponent(row.code || row.id)}" class="block rounded-xl border border-gray-100 p-3 hover:border-blue-200 hover:bg-blue-50/30"><div class="flex justify-between gap-2"><b>${escapeHtml(row.code || row.id)}</b><span class="text-xs font-bold text-blue-600">${escapeHtml(row.status)}</span></div><div class="mt-1 text-xs text-gray-500">${escapeHtml(row.title || '预防性维护工单')}</div></a>`).join('') || '<div class="text-xs text-gray-400">当前设备暂无分派给你的维护工单</div>';
    }

    const form = document.getElementById('measurementForm');
    if (form) form.addEventListener('submit', async event => {
      event.preventDefault();
      try {
        if (feedback) feedback.textContent = '正在保存现场检测值...';
        const payload = {
          metricName: document.getElementById('metricName').value.trim(),
          metricCode: document.getElementById('metricCode').value.trim(),
          value: Number(document.getElementById('metricValue').value),
          unit: document.getElementById('metricUnit').value.trim(),
          warningMin: document.getElementById('metricWarningMin').value || undefined,
          warningMax: document.getElementById('metricWarningMax').value || undefined,
          note: document.getElementById('metricNote').value.trim(),
          source: 'MANUAL'
        };
        if (!navigator.onLine && window.AifixOfflineQueue) {
          window.AifixOfflineQueue.enqueue({ type: 'device-measurement', deviceId: id, payload });
          if (feedback) feedback.textContent = '当前离线，检测值已保存到同步队列。';
          return;
        }
        await api.addDeviceMeasurement(id, payload);
        if (feedback) feedback.textContent = '检测值已保存，并重新计算设备健康度。';
        await loadHealthAndMeasurements();
      } catch (error) {
        if (feedback) feedback.textContent = `保存失败：${error.message || error}`;
      }
    });

    window.__syncDeviceCondition = async function () {
      await Promise.allSettled([loadHealthAndMeasurements(), loadReliability(), loadBom(), loadMaintenanceContext()]);
    };

    await Promise.allSettled([loadHealthAndMeasurements(), loadReliability(), loadBom(), loadMaintenanceContext()]);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => setTimeout(init, 150));
  else setTimeout(init, 150);
})();
