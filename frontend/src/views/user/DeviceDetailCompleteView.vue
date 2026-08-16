<template>
  <div class="legacy-static-page min-h-screen text-gray-800" :class="{ 'is-iframe-embedded': isEmbedded }">
    <UserTopbar :embedded="isEmbedded" hide-nav :actions="false">
      <template #actions>
        <button id="backBtn" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20"><i class="fa-solid fa-arrow-left mr-2"></i>返回设备台账</button>
      </template>
    </UserTopbar>
      <main class="max-w-6xl mx-auto p-6 space-y-5">
        <section class="rounded-2xl bg-white border border-gray-100 shadow-sm p-6">
          <div class="flex justify-between gap-4">
            <div><div class="text-xs font-bold text-blue-600">设备详情</div><h1 id="deviceTitle" class="text-2xl font-extrabold mt-2">1号空压机</h1><p id="deviceCode" class="text-sm text-gray-500 mt-2">AC-001</p></div>
            <span id="riskTag" class="h-fit rounded-full bg-orange-50 border border-orange-100 px-3 py-1 text-sm font-bold text-orange-600">风险中</span>
          </div>
          <div id="deviceCards" class="device-detail-summary grid grid-cols-4 gap-3 mt-6 text-sm"></div>
        </section>
        <section class="grid grid-cols-[1fr_380px] gap-5">
          <article class="rounded-2xl bg-white border border-gray-100 shadow-sm p-6">
            <h2 class="font-bold text-lg">近 7 日运行概览</h2>
            <p class="text-xs text-gray-500 mt-1">依据设备健康度运行序列与近 7 日工单日期对齐展示</p>
            <div id="runChart" class="h-72 mt-4"></div>
          </article>
          <aside class="space-y-5">
            <div class="rounded-2xl bg-white border border-gray-100 shadow-sm p-5">
              <h2 class="font-bold text-lg">历史故障记录</h2>
              <div id="reliabilityStats" class="mt-3 grid grid-cols-2 gap-2 text-xs"></div>
              <ul id="faultHistoryList" class="mt-3 space-y-3 text-sm text-gray-600"></ul>
            </div>
            <div class="rounded-2xl bg-white border border-gray-100 shadow-sm p-5">
              <h2 class="font-bold text-lg">维护计划与我的任务</h2>
              <p class="mt-1 text-xs text-gray-500">管理员维护计划生成工单后，会同步进入责任人的任务中心。</p>
              <div id="maintenancePlanList" class="mt-3 space-y-3 text-sm"></div>
              <div id="deviceMaintenanceOrders" class="mt-3 space-y-2 text-sm"></div>
            </div>
            <div class="rounded-2xl bg-white border border-gray-100 shadow-sm p-5">
              <h2 class="font-bold text-lg">关联知识库</h2>
              <a class="block mt-3 rounded-xl border border-blue-100 bg-blue-50 p-3 text-sm text-blue-700" href="/user/knowledge-category">空压机日常点检规范</a>
            </div>
          </aside>
        </section>
        <section class="grid grid-cols-[1fr_380px] gap-5">
          <article class="rounded-2xl bg-white border border-gray-100 shadow-sm p-6">
            <div class="flex items-center justify-between"><div><h2 class="font-bold text-lg">现场检测数据</h2><p class="text-xs text-gray-500 mt-1">支持温度、振动、电流、压力等检测值与阈值告警</p></div><span id="conditionMode" class="text-xs font-bold text-blue-600">检测数据</span></div>
            <form id="measurementForm" class="device-measurement-form mt-4 grid grid-cols-8 gap-2 text-xs">
              <input id="metricName" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="指标名称，如轴承温度" required>
              <input id="metricCode" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="编码 temperature" required>
              <input id="metricValue" type="number" step="any" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="检测值" required>
              <input id="metricUnit" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="单位 ℃">
              <input id="metricWarningMin" type="number" step="any" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="下限">
              <input id="metricWarningMax" type="number" step="any" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="上限">
              <input id="metricNote" class="rounded-lg border border-gray-200 px-3 py-2" placeholder="检测说明">
              <button class="rounded-lg bg-blue-600 px-3 py-2 font-bold text-white" type="submit">保存检测值</button>
            </form>
            <div id="measurementFeedback" class="mt-2 text-xs text-gray-500"></div>
            <div id="measurementList" class="mt-4 grid grid-cols-2 gap-3"></div>
          </article>
          <aside class="rounded-2xl bg-white border border-gray-100 shadow-sm p-5">
            <h2 class="font-bold text-lg">适配备件物料清单</h2>
            <p class="text-xs text-gray-500 mt-1">显示库存和安全库存，低库存自动提醒</p>
            <div id="deviceBomList" class="mt-3 space-y-3 text-sm"></div>
          </aside>
        </section>
      </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import UserTopbar from '@/components/user/UserTopbar.vue'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_device_condition_controller_js from '@/legacy/scripts/device-condition-controller.js?raw'
import legacy_device_health_display_controller_js from '@/legacy/scripts/device-health-display-controller.js?raw'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

/** 工作台容器内 iframe 打开时隐藏本页顶部导航。 */
const isEmbedded = window.self !== window.top

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "device-condition-controller.js", source: legacy_device_condition_controller_js },
  { name: "DeviceDetailCompleteView-inline-4.js", source: "async function initDeviceDetail() {\r\n      const chartData = window.MaintenanceChartData;\r\n      const id = new URLSearchParams(location.search).get('id') || '';\r\n      try {\r\n        await chartData.refresh();\r\n        const device = chartData.deviceById(id) || chartData.devices.find(item => item.code === id || item.id === id);\r\n        if (!device) throw new Error('未找到对应设备');\r\n        document.getElementById('deviceTitle').textContent = device.name;\r\n        document.getElementById('deviceCode').textContent = device.code || id;\r\n        const health = device.health == null ? null : Number(device.health);\r\n        const risk = device.risk || (health == null ? '待补充测量' : '--');\r\n        document.getElementById('riskTag').textContent = health == null ? '待补充测量' : '风险' + risk;\r\n        document.getElementById('deviceCards').innerHTML = [\r\n          ['设备型号', device.model || device.id],\r\n          ['所属区域', device.area],\r\n          ['运行状态', device.status],\r\n          ['风险等级', risk]\r\n        ].map(row => `<div class=\"rounded-xl bg-gray-50 border border-gray-100 p-3\"><span class=\"text-gray-500\">${row[0]}</span><b class=\"block mt-1\">${row[1] || '--'}</b></div>`).join('');\r\n        const trend = chartData.orderTrend();\r\n        const runtime = Array.isArray(device.runtime) && device.runtime.length\r\n          ? device.runtime\r\n          : [];\r\n        (echarts.getInstanceByDom(document.getElementById('runChart')) || echarts.init(document.getElementById('runChart'))).setOption({\r\n          grid:{left:30,right:20,top:25,bottom:25},\r\n          tooltip:{trigger:'axis'},\r\n          xAxis:{type:'category',data:trend.days.length ? trend.days : [new Date().toISOString().slice(5, 10)]},\r\n          yAxis:{type:'value', min:0, max:100},\r\n          series:[{name:'检测值', type:'line',smooth:true,data:runtime, itemStyle:{color:'#2563eb'}, areaStyle:{color:'rgba(37,99,235,.12)'}}]\r\n        });\r\n      } catch (error) {\r\n        document.getElementById('deviceTitle').textContent = '设备加载失败';\r\n        document.getElementById('deviceCode').textContent = error.message || '未找到对应设备';\r\n        document.getElementById('riskTag').textContent = '无数据';\r\n        document.getElementById('deviceCards').innerHTML = [\r\n          ['设备型号', '--'], ['所属区域', '--'], ['运行状态', '--'], ['风险等级', '--']\r\n        ].map(row => `<div class=\"rounded-xl bg-gray-50 border border-gray-100 p-3\"><span class=\"text-gray-500\">${row[0]}</span><b class=\"block mt-1\">${row[1]}</b></div>`).join('');\r\n      }\r\n    }\r\n    initDeviceDetail();\r\n    window.__refreshDeviceDetail = initDeviceDetail;\r\n    const deviceBackBtn = document.getElementById('backBtn');\r\n    if (deviceBackBtn) deviceBackBtn.addEventListener('click', () => { if (parent && parent !== window) { parent.postMessage({ type: 'aifix:open-workbench-route', route: '设备台账.html' }, '*'); } else { location.href = '设备台账.html'; } });" }
  ,
  { name: "device-health-display-controller.js", source: legacy_device_health_display_controller_js }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})

useAutoRefresh(async () => {
  await window.__refreshDeviceDetail?.()
  await window.__syncDeviceHealth?.()
  await window.__syncDeviceCondition?.()
}, { intervalMs: 60_000 })
</script>

<style>
.legacy-static-page { background:#f0f2f5; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; }
@media (max-width: 760px) {
  main { padding: 14px !important; }
  main > section:first-child { padding: 18px !important; }
  .device-detail-summary { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
  main > section.grid { grid-template-columns: minmax(0, 1fr) !important; }
  main > section.grid > article,
  main > section.grid > aside { min-width: 0; }
  .device-measurement-form { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
  #measurementList { grid-template-columns: minmax(0, 1fr) !important; }
}
</style>
