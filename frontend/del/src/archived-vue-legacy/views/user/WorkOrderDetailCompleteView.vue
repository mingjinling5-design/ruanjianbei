<template>
  <div class="legacy-static-page min-h-screen text-gray-800">
    <nav class="h-14 bg-[#16428c] text-white px-6 flex items-center justify-between shadow-md">
        <div class="flex items-center gap-3"><i class="fa-solid fa-cube text-2xl"></i><span class="font-bold text-xl">智能设备检修系统</span></div>
        <div class="flex items-center gap-2">
          <button id="taskCenterBtn" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20"><i class="fa-solid fa-layer-group mr-2"></i>任务中心</button>
          <button id="backBtn" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20"><i class="fa-solid fa-arrow-left mr-2"></i>返回来源</button>
        </div>
      </nav>

      <main class="mx-auto max-w-6xl space-y-5 p-6">
        <section class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <div class="flex items-start justify-between gap-4">
            <div>
              <div class="text-xs font-bold text-blue-600">WORK ORDER DETAIL</div>
              <h1 id="title" class="mt-2 text-2xl font-extrabold">正在加载工单</h1>
              <p id="code" class="mt-2 text-sm text-gray-500"></p>
            </div>
            <div class="flex gap-2">
              <span id="priorityTag" class="rounded-full border px-3 py-1 text-sm font-bold"></span>
              <span id="statusTag" class="rounded-full border px-3 py-1 text-sm font-bold"></span>
            </div>
          </div>
          <div class="mt-6 grid grid-cols-4 gap-3 text-sm">
            <div class="rounded-lg border border-blue-100 bg-blue-50 p-3"><span class="text-gray-500">设备名称</span><b id="deviceName" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">责任班组</span><b id="team" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">提交时间</span><b id="submittedAt" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">处理进度</span><b id="progressText" class="mt-1 block text-blue-600"></b></div>
          </div>
          <div class="mt-5 h-2 overflow-hidden rounded-full bg-gray-100"><div id="progressBar" class="h-full rounded-full bg-blue-600"></div></div>
        </section>

        <section class="grid grid-cols-[1fr_360px] gap-5">
          <article class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <h2 class="text-lg font-bold">故障描述</h2>
            <p id="fault" class="mt-3 leading-8 text-gray-600"></p>
            <div id="tags" class="mt-4 flex flex-wrap gap-2"></div>

            <h2 class="mt-8 text-lg font-bold">现场处理建议</h2>
            <div class="mt-3 rounded-lg border border-gray-100 bg-slate-50 p-4 text-sm leading-7 text-gray-600">
              <ol class="list-decimal space-y-2 pl-5">
                <li>确认设备当前运行状态和现场风险，必要时先停机、断电并挂牌隔离。</li>
                <li>记录温度、电流、振动、压力或报警码等关键检测值。</li>
                <li>按设备类型逐项复核机械、电气、润滑和冷却部件。</li>
                <li>处理完成后补充复测结果，并推进工单状态。</li>
              </ol>
            </div>

            <h2 class="mt-8 text-lg font-bold">关联知识</h2>
            <div id="knowledgeLinks" class="mt-3 grid grid-cols-3 gap-3 text-sm"></div>

            <section class="mt-8 rounded-xl border border-indigo-100 bg-indigo-50/50 p-5">
              <div class="flex items-start justify-between gap-4">
                <div>
                  <h2 class="text-lg font-bold">提交经验审核</h2>
                  <p class="mt-1 text-sm text-gray-600">管理员审核通过后，此次处理记录会进入员工端知识库。</p>
                </div>
                <span id="auditStatusTag" class="rounded-full border border-gray-200 bg-white px-3 py-1 text-xs font-bold text-gray-500">未提交</span>
              </div>
              <label class="mt-4 block text-sm font-bold text-gray-700" for="auditNote">处理补充说明</label>
              <textarea id="auditNote" class="mt-2 h-24 w-full rounded-lg border border-indigo-100 bg-white p-3 text-sm text-gray-700 outline-none focus:border-indigo-400 focus:ring-2 focus:ring-indigo-100" placeholder="补充现场处理过程、检测数据、复测结论等"></textarea>
              <div class="mt-3 flex items-center justify-between gap-3">
                <p id="auditHint" class="text-xs text-gray-500">提交后，管理员可在经验审核中查看、通过或驳回。</p>
                <button id="submitAuditBtn" class="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-bold text-white hover:bg-indigo-700"><i class="fa-solid fa-paper-plane mr-1.5"></i>提交管理员审核</button>
              </div>
            </section>
          </article>
          <aside class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <h2 class="text-lg font-bold">处理进度</h2>
            <div id="timeline" class="mt-4 space-y-5 text-sm"></div>
            <div id="stepActionPanel" class="mt-6 rounded-lg border border-blue-100 bg-blue-50/60 p-4"></div>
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
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_workorder_detail_controller_js from '@/legacy/scripts/workorder-detail-controller.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "workorder-detail-controller.js", source: legacy_workorder_detail_controller_js }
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
.legacy-static-page { background: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
    .timeline::before { content: ""; position: absolute; left: 10px; top: 22px; bottom: -20px; width: 2px; background: #dbeafe; }
    .timeline:last-child::before { display: none; }
</style>
