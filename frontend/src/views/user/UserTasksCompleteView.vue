<template>
  <div class="legacy-static-page min-h-screen text-gray-800">
    <nav class="flex h-14 items-center justify-between bg-[#16428c] px-6 text-white shadow-md">
        <div class="flex items-center space-x-3">
          <i class="fa-solid fa-cube text-2xl"></i>
          <span class="text-xl font-bold">智能设备检修系统</span>
        </div>
        <div class="flex space-x-1 text-sm font-medium">
          <a href="/user/home" class="rounded px-4 py-2 transition hover:bg-white/10">首页</a>
          <a href="/user/workbench" class="rounded px-4 py-2 transition hover:bg-white/10">工作台</a>
          <a href="/user/tasks" class="rounded border-b-2 border-white bg-white/20 px-4 py-2 transition">任务中心</a>
          <a href="/user/knowledge" class="rounded px-4 py-2 transition hover:bg-white/10">AI知识库</a>
          <a href="/user/devices" class="rounded px-4 py-2 transition hover:bg-white/10">设备台账</a>
        </div>
        <div class="flex items-center space-x-5">
          <div class="relative">
            <i class="fa-regular fa-bell text-xl"></i>
            <span class="absolute -right-1 -top-1 flex h-4 w-4 items-center justify-center rounded-full border-2 border-[#16428c] bg-red-500 text-[10px] text-white">0</span>
          </div>
          <div class="flex items-center space-x-2 border-l border-white/20 pl-2">
            <img src="https://api.dicebear.com/7.x/avataaars/svg?seed=Felix" alt="avatar" class="h-8 w-8 rounded-full bg-white">
            <div class="flex flex-col text-xs">
              <span class="text-sm font-bold">张工程师</span>
              <span class="text-white/70">设备管理部 <i class="fa-solid fa-angle-down ml-1"></i></span>
            </div>
          </div>
        </div>
      </nav>
      <main class="space-y-4 p-5">
        <section class="flex items-center justify-between">
          <div>
            <h1 class="text-xl font-extrabold">任务中心</h1>
            <p class="mt-1 text-sm text-gray-500">员工提交和推进工单，管理员端会同步看到真实状态。</p>
          </div>
          <div class="flex gap-2">
            <button id="refreshBtn" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600 hover:bg-blue-50"><i class="fa-solid fa-rotate mr-1.5"></i>刷新</button>
            <button id="openCreateBtn" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700"><i class="fa-solid fa-plus mr-1.5"></i>新增工单</button>
          </div>
        </section>

        <section id="metricGrid" class="grid grid-cols-4 gap-3"></section>

        <section class="rounded-xl border border-gray-100 bg-white shadow-sm">
          <div class="flex flex-wrap items-center gap-3 border-b border-gray-100 p-4">
            <div class="relative min-w-[240px] flex-1">
              <i class="fa-solid fa-magnifying-glass absolute left-3 top-3 text-xs text-gray-400"></i>
              <input id="keywordInput" class="w-full rounded-lg border border-gray-200 py-2 pl-9 pr-3 text-sm outline-none focus:border-blue-400" placeholder="搜索工单编号、设备或故障描述">
            </div>
            <select id="statusFilter" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm text-gray-600 outline-none">
              <option value="">全部状态</option>
              <option>未确认</option><option>处理中</option><option>已关闭</option>
            </select>
            <select id="priorityFilter" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm text-gray-600 outline-none">
              <option value="">全部优先级</option>
              <option>紧急</option><option>高</option><option>中</option><option>低</option>
            </select>
          </div>
          <div class="overflow-x-auto">
            <table class="custom-table min-w-full">
              <thead><tr><th>工单编号</th><th>设备</th><th>故障描述</th><th>优先级</th><th>状态</th><th>负责人</th><th>提交时间</th><th>操作</th></tr></thead>
              <tbody id="orderRows"></tbody>
            </table>
          </div>
          <div id="emptyState" class="hidden border-t border-gray-100 p-10 text-center text-sm text-gray-400">暂无符合条件的工单</div>
          <div class="flex items-center justify-between border-t border-gray-100 px-4 py-3 text-xs text-gray-500">
            <span id="tableSummary">共 0 条</span>
            <span>数据来自后端工单接口</span>
          </div>
        </section>

        <section class="grid grid-cols-2 gap-4">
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

      <div id="detailDrawerBackdrop" class="fixed inset-0 z-40 hidden bg-slate-900/35"></div>
      <aside id="detailDrawer" class="fixed right-0 top-0 z-50 flex h-screen w-full max-w-[760px] translate-x-full flex-col bg-[#f8fafc] shadow-2xl transition-transform duration-300">
        <header class="flex h-14 shrink-0 items-center justify-between border-b border-slate-200 bg-white px-5">
          <div class="min-w-0">
            <div class="text-[11px] font-extrabold uppercase tracking-wide text-blue-600">WORK ORDER COPILOT</div>
            <h2 id="drawerTitle" class="truncate text-base font-extrabold text-slate-900">工单详情</h2>
          </div>
          <button id="closeDetailDrawerBtn" class="flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 hover:text-slate-800" aria-label="关闭工单详情"><i class="fa-solid fa-xmark"></i></button>
        </header>
        <div id="drawerLoading" class="hidden border-b border-blue-100 bg-blue-50 px-5 py-2 text-xs font-bold text-blue-700">正在加载工单详情...</div>
        <div class="flex-1 overflow-y-auto p-5">
          <section class="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
            <div class="flex items-start justify-between gap-4">
              <div class="min-w-0">
                <p id="drawerCode" class="font-mono text-xs font-bold text-slate-400"></p>
                <h3 id="drawerHeadline" class="mt-2 text-xl font-extrabold text-slate-900"></h3>
              </div>
              <div class="flex shrink-0 gap-2">
                <span id="drawerPriorityTag" class="rounded-full border px-3 py-1 text-xs font-bold"></span>
                <span id="drawerStatusTag" class="rounded-full border px-3 py-1 text-xs font-bold"></span>
              </div>
            </div>
            <div class="mt-5 grid grid-cols-2 gap-3 text-sm md:grid-cols-4">
              <div class="rounded-lg border border-blue-100 bg-blue-50 p-3"><span class="text-xs text-slate-500">设备</span><b id="drawerDeviceName" class="mt-1 block truncate"></b></div>
              <div class="rounded-lg border border-slate-100 bg-slate-50 p-3"><span class="text-xs text-slate-500">负责人</span><b id="drawerTeam" class="mt-1 block truncate"></b></div>
              <div class="rounded-lg border border-slate-100 bg-slate-50 p-3"><span class="text-xs text-slate-500">提交时间</span><b id="drawerSubmittedAt" class="mt-1 block truncate"></b></div>
              <div class="rounded-lg border border-slate-100 bg-slate-50 p-3"><span class="text-xs text-slate-500">进度</span><b id="drawerProgressText" class="mt-1 block text-blue-600"></b></div>
            </div>
            <div class="mt-4 h-2 overflow-hidden rounded-full bg-slate-100"><div id="drawerProgressBar" class="h-full rounded-full bg-blue-600"></div></div>
          </section>

          <section class="mt-4 grid gap-4 lg:grid-cols-[1fr_260px]">
            <article class="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
              <h3 class="font-bold text-slate-900">故障描述</h3>
              <p id="drawerFault" class="mt-3 leading-7 text-slate-600"></p>
              <div id="drawerTags" class="mt-4 flex flex-wrap gap-2"></div>

              <h3 class="mt-6 font-bold text-slate-900">现场处理建议</h3>
              <ol class="mt-3 list-decimal space-y-2 rounded-lg border border-slate-100 bg-slate-50 p-4 pl-8 text-sm leading-6 text-slate-600">
                <li>确认设备运行状态和现场风险，必要时先停机、断电并挂牌。</li>
                <li>记录温度、电流、振动、压力或报警码等关键检测值。</li>
                <li>处理完成后补充复测结果，并推进工单状态。</li>
              </ol>

              <section id="drawerCaseUploadPanel" class="mt-6 rounded-lg border border-indigo-100 bg-indigo-50/60 p-4">
                <div class="flex items-start justify-between gap-3">
                  <div>
                    <h3 class="font-bold text-slate-900">经验审核</h3>
                    <p class="mt-1 text-xs text-slate-500">提交后管理员端可审核并入库。</p>
                  </div>
                  <span id="drawerAuditStatusTag" class="rounded-full border border-slate-200 bg-white px-3 py-1 text-xs font-bold text-slate-500">未提交</span>
                </div>
                <textarea id="drawerAuditNote" class="mt-3 h-24 w-full rounded-lg border border-indigo-100 bg-white p-3 text-sm outline-none focus:border-indigo-400 focus:ring-2 focus:ring-indigo-100" placeholder="补充现场处理过程、检测数据、复测结论等"></textarea>
                <div class="mt-3 flex items-center justify-between gap-3">
                  <p id="drawerAuditHint" class="text-xs text-slate-500"></p>
                  <button id="drawerSubmitAuditBtn" class="shrink-0 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-bold text-white hover:bg-indigo-700"><i class="fa-solid fa-paper-plane mr-1.5"></i>提交</button>
                </div>
              </section>
            </article>
            <aside class="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
              <h3 class="font-bold text-slate-900">处理进度</h3>
              <div id="drawerTimeline" class="mt-4 space-y-5 text-sm"></div>
              <div id="drawerStepActionPanel" class="mt-5 rounded-lg border border-blue-100 bg-blue-50/60 p-4"></div>
            </aside>
          </section>
        </div>
      </aside>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_task_center_controller_js from '@/legacy/scripts/task-center-controller.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "task-center-controller.js", source: legacy_task_center_controller_js }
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
    .custom-table th { padding: 12px 14px; background: #f8fafc; color: #64748b; font-size: 12px; text-align: left; }
    .custom-table td { padding: 13px 14px; border-top: 1px solid #f1f5f9; font-size: 13px; }
    .drawer-timeline::before { content: ""; position: absolute; left: 10px; top: 22px; bottom: -20px; width: 2px; background: #dbeafe; }
    .drawer-timeline:last-child::before { display: none; }
</style>
