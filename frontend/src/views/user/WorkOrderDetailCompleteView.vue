<template>
  <div class="legacy-static-page min-h-screen text-gray-800">
    <nav class="workorder-detail-nav h-14 bg-[#16428c] text-white px-6 flex items-center justify-between shadow-md">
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
              <div class="text-xs font-bold text-blue-600">工单详情</div>
              <h1 id="title" class="mt-2 text-2xl font-extrabold">正在加载工单</h1>
              <p id="code" class="mt-2 text-sm text-gray-500"></p>
            </div>
            <div class="flex gap-2">
              <span id="priorityTag" class="rounded-full border px-3 py-1 text-sm font-bold"></span>
              <span id="statusTag" class="rounded-full border px-3 py-1 text-sm font-bold"></span>
            </div>
          </div>
          <div class="workorder-detail-summary mt-6 grid grid-cols-4 gap-3 text-sm">
            <div class="rounded-lg border border-blue-100 bg-blue-50 p-3"><span class="text-gray-500">设备名称</span><b id="deviceName" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">责任班组</span><b id="team" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">提交时间</span><b id="submittedAt" class="mt-1 block"></b></div>
            <div class="rounded-lg border border-gray-100 bg-gray-50 p-3"><span class="text-gray-500">处理进度</span><b id="progressText" class="mt-1 block text-blue-600"></b></div>
          </div>
          <div class="mt-5 h-2 overflow-hidden rounded-full bg-gray-100"><div id="progressBar" class="h-full rounded-full bg-blue-600"></div></div>
          <div class="mt-4 flex flex-wrap items-center gap-2">
            <button id="acceptOrderBtn" type="button" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white">接单</button>
            <button id="pauseOrderBtn" type="button" class="rounded-lg border border-orange-200 bg-orange-50 px-4 py-2 text-sm font-bold text-orange-700">暂停工单</button>
            <button id="resumeOrderBtn" type="button" class="hidden rounded-lg border border-green-200 bg-green-50 px-4 py-2 text-sm font-bold text-green-700">恢复工单</button>
            <button id="voiceWorkOrderBtn" type="button" class="rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-gray-600"><i class="fa-solid fa-microphone mr-1.5"></i>语音填写处理说明</button>
            <span id="assignmentHint" class="text-xs text-gray-500"></span>
          </div>
          <div id="assignmentHistoryList" class="mt-3 hidden rounded-lg border border-gray-100 bg-gray-50 p-3 text-xs text-gray-500"></div>
        </section>

        <section class="workorder-detail-layout grid grid-cols-[1fr_360px] gap-5">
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
            <div id="knowledgeLinks" class="workorder-knowledge-links mt-3 grid grid-cols-3 gap-3 text-sm"></div>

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

            <section class="mt-8 rounded-xl border border-blue-100 bg-blue-50/40 p-5">
              <h2 class="text-lg font-bold">故障与维修历史归档</h2>
              <p class="mt-1 text-xs text-gray-500">形成平均故障间隔、平均修复时间、停机时间和重复故障率指标。</p>
              <div class="mt-4 grid grid-cols-2 gap-3 text-sm">
                <input id="failureMode" autocomplete="off" class="rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" placeholder="故障模式，如轴承振动" />
                <input id="failureComponent" autocomplete="off" class="rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" placeholder="故障部件" />
                <textarea id="rootCause" autocomplete="off" class="col-span-2 h-20 rounded-lg border border-blue-100 bg-white p-3 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" placeholder="根本原因"></textarea>
                <textarea id="repairAction" autocomplete="off" class="col-span-2 h-20 rounded-lg border border-blue-100 bg-white p-3 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" placeholder="维修动作与复测结果"></textarea>
                <label class="text-xs text-gray-500">停机开始<input id="downtimeStartedAt" autocomplete="off" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"></label>
                <label class="text-xs text-gray-500">设备恢复<input id="restoredAt" autocomplete="off" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"></label>
                <label class="text-xs text-gray-500">维修开始<input id="repairStartedAt" autocomplete="off" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"></label>
                <label class="text-xs text-gray-500">维修完成<input id="repairCompletedAt" autocomplete="off" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"></label>
                <select id="maintenanceEffectiveness" autocomplete="off" class="rounded-lg border border-blue-100 bg-white px-3 py-2 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"><option value="RESOLVED">已解决</option><option value="PARTIAL">部分解决</option><option value="MONITORING">持续观察</option><option value="FAILED">未解决</option></select>
                <label class="flex items-center gap-2 text-xs text-gray-600"><input id="repeatFailure" type="checkbox" class="disabled:cursor-not-allowed">属于重复故障</label>
                <button id="saveMaintenanceEventBtn" type="button" class="rounded-lg bg-blue-600 px-4 py-2 font-bold text-white disabled:cursor-not-allowed disabled:bg-slate-400">归档维修历史</button>
              </div>
              <p id="maintenanceEventHint" aria-live="polite" class="mt-2 text-xs text-gray-500">请先接单，使工单进入“处理中”状态，再填写并归档维修历史。</p>
            </section>

            <section class="mt-8 rounded-xl border border-teal-100 bg-teal-50/40 p-5">
              <h2 class="text-lg font-bold">备件领用与退库</h2>
              <p class="mt-1 text-xs text-gray-500">仅可操作管理员为当前设备配置的物料清单备件，库存流水自动关联本工单。</p>
              <div class="mt-4 grid grid-cols-2 gap-3 text-sm">
                <select id="workOrderSparePart" class="rounded-lg border border-teal-100 bg-white px-3 py-2"><option value="">正在加载设备物料清单...</option></select>
                <select id="workOrderInventoryType" class="rounded-lg border border-teal-100 bg-white px-3 py-2"><option value="OUT">领用出库</option><option value="RETURN">剩余退库</option></select>
                <input id="workOrderInventoryQuantity" type="number" min="0.001" step="0.001" value="1" class="rounded-lg border border-teal-100 bg-white px-3 py-2" placeholder="数量">
                <input id="workOrderInventoryNote" class="rounded-lg border border-teal-100 bg-white px-3 py-2" placeholder="用途、安装位置或退库原因">
                <button id="saveWorkOrderInventoryBtn" type="button" class="col-span-2 rounded-lg bg-teal-600 px-4 py-2 font-bold text-white">登记备件流水</button>
              </div>
              <p id="workOrderInventoryHint" class="mt-2 text-xs text-gray-500"></p>
              <div id="workOrderInventoryHistory" class="mt-3 divide-y divide-teal-100 text-xs text-gray-600"></div>
            </section>
          </article>
          <aside class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <section class="mb-5 rounded-xl border border-amber-100 bg-amber-50/60 p-4">
              <div class="flex justify-between gap-3"><div><h2 class="text-lg font-bold">安全作业许可证</h2><p class="mt-1 text-xs text-gray-600">提交前必须完成隔离、挂牌、零能量验证和现场证据。</p></div><span id="safetyPermitStatus" class="h-fit rounded-full border border-gray-200 bg-white px-2 py-1 text-[11px] font-bold text-gray-500">未创建</span></div>
              <div class="mt-3 space-y-2 text-xs text-amber-900">
                <label class="flex items-center gap-2"><input id="energyIsolated" type="checkbox">设备已停机断电并隔离能源</label>
                <label class="flex items-center gap-2"><input id="lockoutTagout" type="checkbox">挂牌上锁已经完成</label>
                <label class="flex items-center gap-2"><input id="zeroEnergyVerified" type="checkbox">已验电、泄压并验证零能量</label>
                <label class="flex items-center gap-2"><input id="ppeConfirmed" type="checkbox">个人防护装备与现场防护符合要求</label>
              </div>
              <input id="isolationPoint" class="mt-3 w-full rounded-lg border border-amber-100 bg-white px-3 py-2 text-xs" placeholder="能源隔离点/开关编号">
              <input id="lockTagNo" class="mt-2 w-full rounded-lg border border-amber-100 bg-white px-3 py-2 text-xs" placeholder="挂牌或锁具编号">
              <input id="operatorSignature" class="mt-2 w-full rounded-lg border border-amber-100 bg-white px-3 py-2 text-xs" placeholder="操作人签名">
              <input id="safetyEvidence" class="mt-2 w-full rounded-lg border border-amber-100 bg-white px-3 py-2 text-xs" placeholder="现场照片URL或证据说明">
              <button id="submitSafetyPermitBtn" type="button" class="mt-3 w-full rounded-lg bg-amber-600 px-3 py-2 text-sm font-bold text-white">创建并提交许可证</button>
              <button id="closeSafetyPermitBtn" type="button" class="mt-2 hidden w-full rounded-lg border border-amber-200 bg-white px-3 py-2 text-sm font-bold text-amber-700">作业结束并关闭许可证</button>
              <p id="safetyPermitHint" class="mt-2 text-[11px] leading-5 text-gray-500"></p>
            </section>
            <section class="rounded-xl border border-emerald-100 bg-emerald-50/50 p-4">
              <div class="flex items-start justify-between gap-3">
                <div>
                  <h2 class="text-lg font-bold">标准作业指引</h2>
                  <p class="mt-1 text-xs leading-5 text-gray-600">按设备型号和检修等级加载标准作业指引，完成安全确认后提交执行记录。</p>
                </div>
                <span id="sopStatusTag" class="rounded-full border border-gray-200 bg-white px-2.5 py-1 text-[11px] font-bold text-gray-500">未加载</span>
              </div>
              <div class="mt-3 grid grid-cols-[1fr_auto] gap-2">
                <select id="sopLevelSelect" class="rounded-lg border border-emerald-100 bg-white px-3 py-2 text-sm text-gray-700 outline-none focus:border-emerald-400">
                  <option value="A">一级检修</option>
                  <option value="B">二级检修</option>
                  <option value="C">三级检修</option>
                </select>
                <button id="loadSopBtn" type="button" class="rounded-lg bg-emerald-600 px-3 py-2 text-xs font-bold text-white hover:bg-emerald-700">加载作业指引</button>
              </div>
              <p id="sopMeta" class="mt-2 text-[11px] text-gray-500">等待选择检修等级</p>
              <div id="sopSteps" class="mt-3 space-y-3"></div>
              <button id="submitSopBtn" type="button" class="mt-4 hidden w-full rounded-lg bg-emerald-600 px-3 py-2 text-sm font-bold text-white hover:bg-emerald-700">提交作业指引执行记录</button>
              <p id="sopHint" class="mt-2 text-[11px] leading-5 text-gray-500"></p>
            </section>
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
import legacy_workorder_operations_controller_js from '@/legacy/scripts/workorder-operations-controller.js?raw'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "workorder-detail-controller.js", source: legacy_workorder_detail_controller_js },
  { name: "workorder-operations-controller.js", source: legacy_workorder_operations_controller_js }
]

declare global {
  interface Window {
    AifixWorkOrderDetail?: { refresh: () => void | Promise<unknown> }
  }
}

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})

useAutoRefresh(() => window.AifixWorkOrderDetail?.refresh?.())
</script>

<style>
.legacy-static-page { background: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
    .timeline::before { content: ""; position: absolute; left: 10px; top: 22px; bottom: -20px; width: 2px; background: #dbeafe; }
    .timeline:last-child::before { display: none; }
    @media (max-width: 760px) {
      .workorder-detail-nav { height: auto !important; min-width: 0; flex-wrap: wrap; gap: 10px; padding: 10px 12px !important; }
      .workorder-detail-nav > :first-child { min-width: 0; flex: 1 1 150px; }
      .workorder-detail-nav > :first-child span { font-size: 16px !important; line-height: 1.35; }
      .workorder-detail-nav > :last-child { flex: 0 0 auto; }
      .workorder-detail-nav button { padding: 8px 10px !important; }
      main { padding: 14px !important; }
      main > section:first-child { padding: 18px !important; }
      .workorder-detail-summary { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
      .workorder-detail-layout { grid-template-columns: minmax(0, 1fr) !important; }
      .workorder-detail-layout > article,
      .workorder-detail-layout > aside { min-width: 0; padding: 18px !important; }
      .workorder-knowledge-links { grid-template-columns: minmax(0, 1fr) !important; }
      .workorder-detail-layout article .grid-cols-2 { grid-template-columns: minmax(0, 1fr) !important; }
      .workorder-detail-layout article .col-span-2 { grid-column: 1 / -1 !important; }
      #submitAuditBtn { flex: 0 0 auto; }
    }
</style>
