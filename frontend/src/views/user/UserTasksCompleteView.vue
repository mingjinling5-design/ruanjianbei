<template>
  <div class="legacy-static-page min-h-screen text-gray-800">
    <nav class="user-primary-nav flex h-14 items-center justify-between bg-[#16428c] px-6 text-white shadow-md">
        <div class="flex items-center space-x-3">
          <i class="fa-solid fa-cube text-2xl"></i>
          <span class="text-xl font-bold">智能设备检修系统</span>
        </div>
        <div class="flex space-x-1 text-sm font-medium">
          <a href="/user/home" class="rounded px-4 py-2 transition hover:bg-white/10">首页</a>
          <a href="/user/workbench" class="rounded px-4 py-2 transition hover:bg-white/10">工作台</a>
          <a href="/user/tasks" class="rounded border-b-2 border-white bg-white/20 px-4 py-2 transition">任务中心</a>
          <a href="/user/knowledge" class="rounded px-4 py-2 transition hover:bg-white/10">智能知识库</a>
          <a href="/user/devices" class="rounded px-4 py-2 transition hover:bg-white/10">设备台账</a>
        </div>
        <UserTopbarActions />
      </nav>
      <main class="space-y-4 p-5">
        <section class="task-page-heading flex items-center justify-between">
          <div>
            <h1 class="text-xl font-extrabold">任务中心</h1>
            <p class="mt-1 text-sm text-gray-500">员工提交和推进工单，管理员端会同步看到真实状态。</p>
          </div>
          <div class="flex gap-2">
            <button id="refreshBtn" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600 hover:bg-blue-50"><i class="fa-solid fa-rotate mr-1.5"></i>刷新</button>
            <button id="openCreateBtn" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700"><i class="fa-solid fa-plus mr-1.5"></i>新增工单</button>
          </div>
        </section>

        <section id="metricGrid" class="task-metric-grid grid grid-cols-4 gap-3"></section>

        <section class="rounded-xl border border-gray-100 bg-white shadow-sm">
          <div class="flex flex-wrap items-center gap-3 border-b border-gray-100 p-4">
            <div class="relative min-w-[240px] flex-1">
              <i class="fa-solid fa-magnifying-glass absolute left-3 top-3 text-xs text-gray-400"></i>
              <input id="keywordInput" class="w-full rounded-lg border border-gray-200 py-2 pl-9 pr-3 text-sm outline-none focus:border-blue-400" placeholder="搜索工单编号、设备或故障描述">
            </div>
            <select id="statusFilter" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm text-gray-600 outline-none">
              <option value="">全部状态</option>
              <option>待分派</option><option>待接单</option><option>待处理</option><option>处理中</option><option>已暂停</option><option>等待备件</option><option>待确认</option><option>已完成</option><option>已关闭</option>
            </select>
            <select id="priorityFilter" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm text-gray-600 outline-none">
              <option value="">全部优先级</option>
              <option>紧急</option><option>高</option><option>中</option><option>低</option>
            </select>
          </div>
          <div class="overflow-x-auto">
            <table class="custom-table min-w-full">
              <thead><tr><th>工单编号</th><th>设备</th><th>故障描述</th><th>优先级</th><th>状态</th><th>责任班组</th><th>提交时间</th><th>操作</th></tr></thead>
              <tbody id="orderRows"></tbody>
            </table>
          </div>
          <div id="emptyState" class="hidden border-t border-gray-100 p-10 text-center text-sm text-gray-400">暂无符合条件的工单</div>
          <div class="flex items-center justify-between border-t border-gray-100 px-4 py-3 text-xs text-gray-500">
            <span id="tableSummary">共 0 条</span>
            <span>数据来自后端工单接口</span>
          </div>
        </section>

        <section class="task-chart-grid grid grid-cols-2 gap-4">
          <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
            <div class="mb-3 flex items-center justify-between"><h2 class="font-bold">工单状态分布</h2><span class="text-xs text-gray-400">实时统计</span></div>
            <div id="statusChart" class="h-52"></div>
          </div>
          <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
            <div class="mb-3 flex items-center justify-between"><h2 class="font-bold">提交趋势</h2><span class="text-xs text-gray-400">按真实提交日期</span></div>
            <div id="trendChart" class="h-52"></div>
          </div>
        </section>
      </main>

      <div id="createModal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/35 p-4">
        <form id="createForm" class="w-full max-w-2xl rounded-xl bg-white p-5 shadow-xl">
          <div class="flex items-center justify-between">
            <div><h2 class="text-lg font-extrabold">新增工单</h2><p class="mt-1 text-xs text-gray-500">提交后管理员端和员工端都会同步显示。</p></div>
            <button id="closeCreateBtn" type="button" class="h-8 w-8 text-gray-400 hover:text-gray-700"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div class="mt-5 grid grid-cols-2 gap-3">
            <label class="text-xs font-bold text-gray-600">设备<select id="createDevice" required class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm font-normal outline-none"></select></label>
            <label class="text-xs font-bold text-gray-600">优先级<select id="createPriority" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm font-normal outline-none"><option>中</option><option>紧急</option><option>高</option><option>低</option></select></label>
            <label class="col-span-2 text-xs font-bold text-gray-600">工单标题<input id="createTitle" required class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm font-normal outline-none" placeholder="例如：空压机运行异响排查"></label>
            <label class="col-span-2 text-xs font-bold text-gray-600">故障描述<textarea id="createProblem" required class="mt-1 h-24 w-full rounded-lg border border-gray-200 p-3 text-sm font-normal outline-none" placeholder="填写现场现象、报警码和已记录的数据"></textarea></label>
            <label class="text-xs font-bold text-gray-600">责任人<input id="createContact" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm font-normal outline-none" placeholder="当前处理人"></label>
            <label class="text-xs font-bold text-gray-600">联系电话<input id="createPhone" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm font-normal outline-none" placeholder="可选"></label>
          </div>
          <p id="createFeedback" class="mt-3 text-xs text-red-600" aria-live="polite"></p>
          <div class="mt-5 flex justify-end gap-2"><button id="cancelCreateBtn" type="button" class="rounded-lg border border-gray-200 px-4 py-2 text-sm text-gray-600">取消</button><button id="createSubmitBtn" type="submit" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-blue-300">提交工单</button></div>
        </form>
      </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import legacy_task_center_controller_js from '@/legacy/scripts/task-center-controller.js?raw'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "notification-center.js", source: legacy_notification_center_js },
  { name: "task-center-controller.js", source: legacy_task_center_controller_js }
]

declare global {
  interface Window {
    AifixTaskCenter?: { refresh: () => void | Promise<unknown> }
  }
}

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})

useAutoRefresh(() => window.AifixTaskCenter?.refresh?.())
</script>

<style>
.legacy-static-page { background: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
    .custom-table th { padding: 12px 14px; background: #f8fafc; color: #64748b; font-size: 12px; text-align: left; }
    .custom-table td { padding: 13px 14px; border-top: 1px solid #f1f5f9; font-size: 13px; }
    @media (max-width: 760px) {
      main { padding: 14px !important; }
      .task-page-heading { align-items: flex-start; flex-direction: column; gap: 12px; }
      .task-page-heading > div:last-child { display: flex; width: 100%; }
      .task-page-heading button { flex: 1 1 0; }
      .task-metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
      .task-chart-grid { grid-template-columns: minmax(0, 1fr) !important; }
      #createForm .grid-cols-2 { grid-template-columns: minmax(0, 1fr) !important; }
      #createForm .col-span-2 { grid-column: 1 / -1 !important; }
    }
</style>
