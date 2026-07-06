<template>
  <div class="legacy-static-page min-h-screen text-gray-800">
    <nav class="h-14 bg-[#16428c] text-white px-6 flex items-center justify-between shadow-md">
        <div class="flex items-center gap-3"><i class="fa-solid fa-cube text-2xl"></i><span class="font-bold text-xl">智能设备检修系统</span></div>
        <button id="backBtn" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20"><i class="fa-solid fa-arrow-left mr-2"></i>返回设备台账</button>
      </nav>
      <main class="max-w-6xl mx-auto p-6 space-y-5">
        <section class="rounded-2xl bg-white border border-gray-100 shadow-sm p-6">
          <div class="flex justify-between gap-4">
            <div><div class="text-xs font-bold text-blue-600">DEVICE DETAIL</div><h1 id="deviceTitle" class="text-2xl font-extrabold mt-2">1号空压机</h1><p id="deviceCode" class="text-sm text-gray-500 mt-2">AC-001</p></div>
            <span id="riskTag" class="h-fit rounded-full bg-orange-50 border border-orange-100 px-3 py-1 text-sm font-bold text-orange-600">风险中</span>
          </div>
          <div id="deviceCards" class="grid grid-cols-4 gap-3 mt-6 text-sm"></div>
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
              <ul class="mt-3 space-y-3 text-sm text-gray-600">
                <li class="rounded-xl border border-gray-100 p-3">2026-05-12 异常振动，已完成紧固复核。</li>
                <li class="rounded-xl border border-gray-100 p-3">2026-04-28 温度偏高，清理冷却风道。</li>
              </ul>
            </div>
            <div class="rounded-2xl bg-white border border-gray-100 shadow-sm p-5">
              <h2 class="font-bold text-lg">关联知识库</h2>
              <a class="block mt-3 rounded-xl border border-blue-100 bg-blue-50 p-3 text-sm text-blue-700" href="/user/knowledge-detail?id=KB-001">空压机日常点检规范</a>
            </div>
          </aside>
        </section>
      </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "DeviceDetailCompleteView-inline-4.js", source: "async function initDeviceDetail() {\r\n      const chartData = window.MaintenanceChartData;\r\n      const id = new URLSearchParams(location.search).get('id') || '';\r\n      try {\r\n        await chartData.refresh();\r\n        const device = chartData.deviceById(id) || chartData.devices.find(item => item.code === id || item.id === id);\r\n        if (!device) throw new Error('未找到对应设备');\r\n        document.getElementById('deviceTitle').textContent = device.name;\r\n        document.getElementById('deviceCode').textContent = device.code || id;\r\n        const health = Number(device.health || 0);\r\n        const risk = device.risk || (health < 70 ? '高' : health < 85 ? '中' : '低');\r\n        document.getElementById('riskTag').textContent = '风险' + risk;\r\n        document.getElementById('deviceCards').innerHTML = [\r\n          ['设备型号', device.model || device.id],\r\n          ['所属区域', device.area],\r\n          ['运行状态', device.status],\r\n          ['风险等级', risk]\r\n        ].map(row => `<div class=\"rounded-xl bg-gray-50 border border-gray-100 p-3\"><span class=\"text-gray-500\">${row[0]}</span><b class=\"block mt-1\">${row[1] || '--'}</b></div>`).join('');\r\n        const trend = chartData.orderTrend();\r\n        const runtime = Array.isArray(device.runtime) && device.runtime.length\r\n          ? device.runtime\r\n          : Array(Math.max(trend.days.length, 1)).fill(health);\r\n        echarts.init(document.getElementById('runChart')).setOption({\r\n          grid:{left:30,right:20,top:25,bottom:25},\r\n          tooltip:{trigger:'axis'},\r\n          xAxis:{type:'category',data:trend.days.length ? trend.days : [new Date().toISOString().slice(5, 10)]},\r\n          yAxis:{type:'value', min:0, max:100},\r\n          series:[{name:'健康度', type:'line',smooth:true,data:runtime, itemStyle:{color:'#2563eb'}, areaStyle:{color:'rgba(37,99,235,.12)'}}]\r\n        });\r\n      } catch (error) {\r\n        document.getElementById('deviceTitle').textContent = '设备加载失败';\r\n        document.getElementById('deviceCode').textContent = error.message || '未找到对应设备';\r\n        document.getElementById('riskTag').textContent = '无数据';\r\n        document.getElementById('deviceCards').innerHTML = [\r\n          ['设备型号', '--'], ['所属区域', '--'], ['运行状态', '--'], ['风险等级', '--']\r\n        ].map(row => `<div class=\"rounded-xl bg-gray-50 border border-gray-100 p-3\"><span class=\"text-gray-500\">${row[0]}</span><b class=\"block mt-1\">${row[1]}</b></div>`).join('');\r\n      }\r\n    }\r\n    initDeviceDetail();\r\n    document.getElementById('backBtn').addEventListener('click', () => { parent && parent !== window ? parent.location.hash = '#/' + encodeURIComponent('设备台账.html') : location.href = '设备台账.html'; });" }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background:#f0f2f5; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; }
@media (max-width: 768px) {
  .legacy-static-page nav {
    height: auto;
    min-height: 56px;
    flex-wrap: wrap;
    gap: 12px;
    padding: 12px 16px;
  }

  .legacy-static-page main {
    padding: 16px;
  }

  .legacy-static-page section.grid {
    grid-template-columns: 1fr;
  }

  #deviceCards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
