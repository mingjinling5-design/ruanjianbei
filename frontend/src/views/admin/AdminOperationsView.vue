<template>
  <div class="min-h-screen bg-[#f0f2f5] text-gray-800">
    <AdminOperationsNav />
    <main class="mx-auto max-w-7xl space-y-5 p-6">
      <header class="flex flex-wrap items-end justify-between gap-3"><div><h1 class="text-xl font-black text-slate-900">运维驾驶舱</h1><p class="mt-1 text-sm text-slate-500">集中查看风险和待办，详细操作进入对应业务模块。</p></div><div class="flex items-center gap-2"><span class="rounded-full border px-3 py-1.5 text-xs font-bold" :class="systemUp ? 'border-green-200 bg-green-50 text-green-700' : 'border-orange-200 bg-orange-50 text-orange-700'">{{ systemUp ? '系统运行正常' : '存在降级能力' }}</span><button class="rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-gray-600" @click="load">刷新</button></div></header>

      <section class="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-6">
        <router-link v-for="card in summaryCards" :key="card.label" :to="card.to" class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm transition hover:border-blue-200 hover:bg-blue-50/30"><span class="text-xs text-gray-500">{{ card.label }}</span><b class="mt-2 block text-2xl" :class="card.tone">{{ card.value }}</b><small class="mt-2 block text-gray-400">{{ card.hint }}</small></router-link>
      </section>

      <section class="grid gap-5 lg:grid-cols-[1fr_360px]">
        <article class="rounded-xl border border-gray-100 bg-white shadow-sm"><div class="flex items-center justify-between border-b border-gray-100 px-5 py-4"><div><h2 class="font-bold">优先处理</h2><p class="mt-1 text-xs text-gray-500">按现场安全、服务时限和库存风险排序。</p></div></div><div class="divide-y divide-gray-100"><router-link v-for="task in priorityTasks" :key="task.key" :to="task.to" class="flex items-center justify-between gap-4 px-5 py-4 transition hover:bg-slate-50"><div class="min-w-0"><div class="flex items-center gap-2"><span class="rounded-full px-2 py-1 text-[11px] font-bold" :class="task.badgeClass">{{ task.badge }}</span><b class="truncate">{{ task.title }}</b></div><p class="mt-2 truncate text-xs text-gray-500">{{ task.description }}</p></div><i class="fa-solid fa-angle-right text-gray-300"></i></router-link><div v-if="!priorityTasks.length" class="p-10 text-center text-sm text-gray-400">暂无需要立即处理的运维风险。</div></div></article>

        <aside class="space-y-5">
          <section class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm"><h2 class="font-bold">业务入口</h2><div class="mt-4 grid grid-cols-2 gap-2"><router-link v-for="item in entries" :key="item.to" :to="item.to" class="rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm font-bold text-slate-700 transition hover:border-blue-200 hover:bg-blue-50 hover:text-blue-700"><i :class="item.icon" class="mr-2 text-blue-500"></i>{{ item.label }}</router-link></div></section>
          <section class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm"><div class="flex items-center justify-between"><h2 class="font-bold">LoongArch 本地推理</h2><router-link to="/admin/settings" class="text-xs font-bold text-blue-600">系统设置</router-link></div><dl class="mt-4 space-y-3 text-sm"><div class="flex justify-between"><dt class="text-gray-500">运行模式</dt><dd class="font-bold">{{ localInference.mode || '--' }}</dd></div><div class="flex justify-between"><dt class="text-gray-500">系统架构</dt><dd>{{ localInference.architecture || '--' }}</dd></div><div class="flex justify-between"><dt class="text-gray-500">本地服务</dt><dd :class="localInference.remoteAvailable ? 'text-green-600' : 'text-orange-600'">{{ localInference.remoteAvailable ? '可用' : '规则降级可用' }}</dd></div></dl></section>
        </aside>
      </section>

      <section class="grid gap-5 lg:grid-cols-2">
        <article class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm"><div class="flex items-center justify-between"><div><h2 class="font-bold">设备健康风险</h2><p class="mt-1 text-xs text-gray-500">只根据有效测量值判断风险，缺少测量的数据单独提示。</p></div><router-link to="/admin/devices" class="text-xs font-bold text-blue-600">设备管理</router-link></div><div class="mt-4 divide-y divide-gray-100"><div v-for="item in riskyDevices" :key="item.deviceId" class="flex items-center justify-between py-3 text-sm"><div><b>{{ item.deviceName }}</b><p class="mt-1 text-xs text-gray-400">{{ item.deviceCode }} · {{ item.recommendation }}</p></div><div class="text-right"><b :class="Number(item.score) < 60 ? 'text-red-600' : 'text-orange-600'">{{ item.score }}</b><p class="mt-1 text-xs text-gray-400">{{ item.measurementCount || 0 }} 项测量指标</p></div></div><p v-if="!riskyDevices.length && !noDataDevices.length" class="py-8 text-center text-sm text-gray-400">当前没有基于真实测量值的健康风险。</p><div v-if="noDataDevices.length" class="my-3 rounded-lg border border-slate-200 bg-slate-50 px-3 py-3 text-xs text-slate-600"><div class="flex items-center justify-between gap-3"><b>待补充测量</b><span>{{ noDataDevices.length }} 台</span></div><p class="mt-1">这些设备没有有效测量记录，未参与健康评分，也不被直接标记为高风险。</p></div></div></article>
        <article class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm"><div class="flex items-center justify-between"><div><h2 class="font-bold">高频故障模式</h2><p class="mt-1 text-xs text-gray-500">用于调整预防性维护周期和备件储备。</p></div><router-link to="/admin/devices/maintenance" class="text-xs font-bold text-blue-600">维护计划</router-link></div><div class="mt-4 divide-y divide-gray-100"><div v-for="item in failureModes" :key="`${item.failureMode}-${item.failureComponent}`" class="flex items-center justify-between py-3 text-sm"><div><b>{{ item.failureMode }}</b><p class="mt-1 text-xs text-gray-400">{{ item.failureComponent || '未标记部件' }}</p></div><div class="text-right"><b>{{ item.count }} 次</b><p class="mt-1 text-xs text-gray-400">停机 {{ item.downtimeMinutes || 0 }} 分钟</p></div></div><p v-if="!failureModes.length" class="py-8 text-center text-sm text-gray-400">暂无标准化故障历史。</p></div></article>
      </section>
      <p v-if="message" class="fixed bottom-5 right-5 rounded-lg bg-slate-800 px-4 py-3 text-sm text-white shadow-lg">{{ message }}</p>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { normalizeWorkOrderRow } from '@/services/workOrderStatus'

const health = ref<any>({ devices: [] }), reliability = ref<any>({ devices: [], failureModes: [] }), permits = ref<any[]>([]), parts = ref<any[]>([]), plans = ref<any[]>([]), orders = ref<any[]>([]), localInference = ref<any>({}), message = ref('')
const lowStock = computed(() => parts.value.filter(item => Number(item.stock_quantity) <= Number(item.safety_stock)))
const overdueOrders = computed(() => orders.value.filter(item => item.overdue || (item.dueAt && new Date(item.dueAt).getTime() < Date.now() && !['已关闭', '已完成'].includes(item.status))))
const duePlans = computed(() => plans.value.filter(item => Number(item.enabled) === 1 && new Date(item.next_run_at).getTime() <= Date.now()))
const riskyDevices = computed(() => (health.value.devices || []).filter((item: any) => ['RISK', 'ATTENTION'].includes(item.status)).sort((a: any, b: any) => Number(a.score) - Number(b.score)).slice(0, 6))
const noDataDevices = computed(() => (health.value.devices || []).filter((item: any) => item.status === 'NO_DATA'))
const failureModes = computed(() => (reliability.value.failureModes || []).slice(0, 6))
const systemUp = computed(() => !String(localInference.value.mode || '').includes('FALLBACK'))
const summaryCards = computed(() => [
  { label: '高风险设备', value: health.value.risk || 0, hint: '进入设备管理', tone: 'text-red-600', to: '/admin/devices' },
  { label: '待复核许可', value: permits.value.length, hint: '进入审核中心', tone: 'text-amber-600', to: '/admin/audit/permits' },
  { label: '服务时限超时', value: overdueOrders.value.length, hint: '进入工单分派', tone: 'text-red-600', to: '/admin/orders/dispatch' },
  { label: '低库存备件', value: lowStock.value.length, hint: '进入备件管理', tone: 'text-orange-600', to: '/admin/spare-parts' },
  { label: '到期维护计划', value: duePlans.value.length, hint: '进入维护计划', tone: 'text-blue-600', to: '/admin/devices/maintenance' },
  { label: '待补充测量', value: health.value.noData ?? noDataDevices.value.length, hint: '不计入风险判断', tone: 'text-slate-600', to: '/admin/devices' },
  { label: '平均健康度', value: health.value.averageScore ?? '--', hint: '仅统计有效测量', tone: 'text-green-600', to: '/admin/devices' }
])
const priorityTasks = computed(() => [
  ...permits.value.slice(0, 3).map(item => ({ key: `permit-${item.id}`, badge: '安全许可', badgeClass: 'bg-amber-50 text-amber-700', title: item.workOrderTitle || item.work_order_no, description: `${item.deviceName || '设备'} · 操作人 ${item.operatorName || item.operator_id}`, to: '/admin/audit/permits' })),
  ...overdueOrders.value.slice(0, 3).map(item => ({ key: `order-${item.id}`, badge: '时限', badgeClass: 'bg-red-50 text-red-700', title: item.title, description: `${item.code || item.workOrderNo || item.id} · 截止 ${item.dueAt}`, to: '/admin/orders/dispatch' })),
  ...lowStock.value.slice(0, 3).map(item => ({ key: `part-${item.id}`, badge: '低库存', badgeClass: 'bg-orange-50 text-orange-700', title: item.part_name, description: `${item.part_code} · 库存 ${item.stock_quantity} / 安全库存 ${item.safety_stock}`, to: '/admin/spare-parts' }))
].slice(0, 8))
const entries = [{ label: '工单分派', to: '/admin/orders/dispatch', icon: 'fa-solid fa-people-arrows' }, { label: '许可复核', to: '/admin/audit/permits', icon: 'fa-solid fa-shield-halved' }, { label: '备件管理', to: '/admin/spare-parts', icon: 'fa-solid fa-boxes-stacked' }, { label: '维护计划', to: '/admin/devices/maintenance', icon: 'fa-solid fa-calendar-check' }]
async function load() { try { const rows = await Promise.all([api.getDeviceHealthOverview(), api.getReliabilityOverview(), api.listSafetyPermits({ status: 'PENDING_REVIEW' }), api.listSpareParts(), api.listPreventivePlans(), api.getWorkOrders(), api.getLocalInferenceHealth()]); health.value = rows[0] as any; reliability.value = rows[1] as any; permits.value = rows[2] as any; parts.value = rows[3] as any; plans.value = rows[4] as any; orders.value = (Array.isArray(rows[5]) ? rows[5] : []).map((row: any) => normalizeWorkOrderRow(row)); localInference.value = rows[6] as any; } catch (err) { message.value = err instanceof Error ? err.message : '驾驶舱数据加载失败' } }
onMounted(load)
useAutoRefresh(() => load())
</script>
