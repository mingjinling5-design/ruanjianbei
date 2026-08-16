(function () {
  'use strict';

  function text(value, fallback = '--') {
    return value === undefined || value === null || value === '' ? fallback : String(value);
  }

  function scoreOf(device) {
    const score = Number(device && device.health);
    return Number.isFinite(score) ? score : null;
  }

  function findCondition(chartData, device) {
    const rows = chartData.healthOverview && Array.isArray(chartData.healthOverview.devices)
      ? chartData.healthOverview.devices
      : [];
    return rows.find(row => String(row.deviceId) === String(device.backendId) || String(row.deviceCode) === String(device.code)) || null;
  }

  function riskLabel(condition, score) {
    const riskMap = { low: '低', medium: '中', high: '高' };
    if (score === null) return '待补充测量';
    return riskMap[condition && condition.riskLevel] || text(condition && condition.riskLevel, score < 60 ? '高' : score < 85 ? '中' : '低');
  }

  async function render() {
    const chartData = window.MaintenanceChartData;
    const id = new URLSearchParams(location.search).get('id') || '';
    if (!chartData || !id) return;
    const device = chartData.deviceById(id) || chartData.devices.find(item => item.code === id || item.id === id);
    if (!device) return;
    const condition = findCondition(chartData, device);
    const score = scoreOf(device);
    const risk = riskLabel(condition, score);

    document.getElementById('riskTag').textContent = score === null ? '待补充测量' : `风险${risk}`;
    document.getElementById('deviceCards').innerHTML = [
      ['设备型号', device.model || device.id],
      ['所属区域', device.area],
      ['运行状态', device.status],
      ['风险等级', risk]
    ].map(row => `<div class="rounded-xl bg-gray-50 border border-gray-100 p-3"><span class="text-gray-500">${row[0]}</span><b class="block mt-1">${text(row[1])}</b></div>`).join('');

    const chartNode = document.getElementById('runChart');
    if (!chartNode || !window.echarts) return;
    const chart = window.echarts.getInstanceByDom(chartNode) || window.echarts.init(chartNode);
    let measurementRows = [];
    try {
      const api = window.MaintenanceApi;
      const response = api && typeof api.getDeviceMeasurements === 'function'
        ? await api.getDeviceMeasurements(id, { limit: 100 })
        : [];
      const payload = response && response.data !== undefined ? response.data : response;
      measurementRows = Array.isArray(payload) ? payload : [];
    } catch (error) {
      measurementRows = [];
    }
    const runtimeRows = measurementRows.map(row => {
      const rawValue = row.value ?? row.metric_value;
      const value = Number(rawValue);
      return {
        value,
        measuredAt: row.measuredAt ?? row.measured_at ?? ''
      };
    }).filter(row => Number.isFinite(row.value));
    const runtime = runtimeRows.length
      ? runtimeRows
      : (Array.isArray(device.runtime) ? device.runtime
        .filter(value => Number.isFinite(Number(value)))
        .map((value, index) => ({ value: Number(value), measuredAt: `测量${index + 1}` })) : []);
    chart.setOption({
      grid: { left: 30, right: 20, top: 25, bottom: 25 },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: runtime.map((row, index) => row.measuredAt ? String(row.measuredAt).slice(5, 16) : `测量${index + 1}`) },
      yAxis: { type: 'value', min: 0, max: 100 },
      graphic: runtime.length ? [] : [{ type: 'text', left: 'center', top: 'middle', style: { text: '暂无有效健康趋势数据', fill: '#94a3b8', fontSize: 14 } }],
      series: [{ name: '检测值', type: 'line', smooth: true, data: runtime.map(row => row.value), itemStyle: { color: '#2563eb' }, areaStyle: { color: 'rgba(37,99,235,.12)' } }]
    }, true);
  }

  document.addEventListener('DOMContentLoaded', function () {
    const chartData = window.MaintenanceChartData;
    window.__syncDeviceHealth = render;
    let attempts = 0;
    function waitForRefresh() {
      if (chartData && chartData.healthOverview && (chartData.healthOverview.loaded || attempts >= 200)) {
        render();
        return;
      }
      attempts += 1;
      window.setTimeout(waitForRefresh, 50);
    }
    waitForRefresh();
  });
})();
