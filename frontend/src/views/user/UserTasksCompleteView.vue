<template>
  <div class="min-h-screen bg-[#f0f2f5] text-gray-800">
    <UserTopbar />

    <main class="mx-auto max-w-[1600px] space-y-4 p-5">
      <!-- 头部动作区 -->
      <section class="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <h1 class="text-xl font-extrabold text-[#16428c]">任务中心</h1>
          <p class="mt-1 text-sm text-gray-500">员工提交和推进工单，管理员端会同步看到真实状态。</p>
        </div>
        <div class="flex gap-3">
          <button
            type="button"
            class="flex items-center rounded-lg border border-[#16428c]/20 bg-white px-4 py-2 text-sm font-bold text-[#16428c] shadow-sm transition-colors hover:bg-[#16428c]/5"
            @click="refreshNow"
          >
            <i class="fa-solid fa-rotate mr-1.5" :class="{ 'fa-spin': loading }"></i>刷新
          </button>
          <button
            type="button"
            class="flex items-center rounded-lg bg-[#16428c] px-4 py-2 text-sm font-bold text-white shadow-sm transition-colors hover:bg-[#123169]"
            @click="openCreateModal"
          >
            <i class="fa-solid fa-plus mr-1.5"></i>新增工单
          </button>
        </div>
      </section>

      <!-- 顶部核心指标區-->
      <section class="grid grid-cols-2 gap-4 md:grid-cols-4">
        <div
          v-for="metric in metrics"
          :key="metric.title"
          class="panel-card flex cursor-pointer items-center gap-4 p-5 transition-all hover:border-[#16428c]/40 hover:shadow-md"
          @click="applyMetricFilter(metric)"
        >
          <div class="flex h-12 w-12 items-center justify-center rounded-full border border-gray-100 bg-gray-50 text-xl">
            <i :class="metric.icon"></i>
          </div>
          <div>
            <div class="mb-1 text-xs font-bold text-gray-500">{{ metric.title }}</div>
            <div class="text-2xl font-black leading-none text-gray-800">{{ metric.value }}</div>
          </div>
        </div>
      </section>

      <!-- 工单业务表格面板 -->
      <section class="panel-card overflow-hidden">
        <div class="flex flex-wrap items-center gap-3 border-b border-gray-100 bg-gray-50/50 p-4">
          <div class="relative min-w-[280px] flex-1">
            <i class="fa-solid fa-magnifying-glass absolute left-3 top-3.5 text-xs text-gray-400"></i>
            <input
              v-model="keyword"
              class="w-full rounded-md border border-gray-300 py-2 pl-9 pr-3 text-sm outline-none transition-shadow focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
              placeholder="搜索工单编号、设备或故障描述"
            />
          </div>
          <select
            v-model="statusFilter"
            class="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-700 outline-none transition-colors hover:border-gray-400 focus:border-[#16428c]"
          >
            <option value="">全部状态</option>
            <option v-for="status in statusOptions" :key="status" :value="status">{{ status }}</option>
          </select>
          <select
            v-model="priorityFilter"
            class="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-700 outline-none transition-colors hover:border-gray-400 focus:border-[#16428c]"
          >
            <option value="">全部优先级</option>
            <option v-for="priority in priorityOptions" :key="priority" :value="priority">{{ priority }}</option>
          </select>
        </div>

        <div class="min-h-[300px] overflow-x-auto">
          <table class="custom-table">
            <thead>
              <tr>
                <th>工单编号</th>
                <th>设备与型号</th>
                <th class="w-1/4">故障描述</th>
                <th>优先级</th>
                <th>状态</th>
                <th>责任班组</th>
                <th>提交时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="order in filteredOrders" :key="order.id">
                <td class="font-mono text-xs font-bold text-gray-500">{{ order.id }}</td>
                <td>
                  <div class="font-bold text-gray-800">{{ order.device }}</div>
                  <div class="mt-0.5 text-xs text-gray-400">{{ order.type || '--' }}</div>
                </td>
                <td class="max-w-[240px] truncate" :title="order.fault">{{ order.fault }}</td>
                <td><span class="tag" :class="priorityClass(order.priority)">{{ order.priority }}</span></td>
                <td><span class="tag" :class="statusClass(order.status)">{{ order.status }}</span></td>
                <td class="text-sm font-medium">{{ order.team }}</td>
                <td class="text-xs text-gray-500">{{ order.submittedAt }}</td>
                <td>
                  <button
                    class="text-xs font-bold text-[#16428c] hover:text-blue-800 hover:underline"
                    @click="openDetail(order)"
                  >
                    查看详情
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-if="!filteredOrders.length" class="flex flex-col items-center justify-center p-12 text-sm text-gray-400">
            <i class="fa-solid fa-folder-open mb-3 text-4xl text-gray-200"></i>
            <p>{{ loadError || '暂无符合条件的工单' }}</p>
          </div>
        </div>

        <div class="flex items-center justify-between border-t border-gray-100 bg-gray-50 px-4 py-3 text-xs text-gray-500">
          <span class="font-bold">共 {{ filteredOrders.length }} 条</span>
          <span>数据来自后端工单接口</span>
        </div>
      </section>

      <!-- 图表分析面板 -->
      <section class="grid grid-cols-1 gap-4 md:grid-cols-2">
        <div class="panel-card p-4">
          <div class="mb-4 flex items-center justify-between">
            <h2 class="border-l-4 border-[#16428c] pl-2 font-bold text-[#16428c]">工单状态分布</h2>
            <span class="rounded bg-gray-100 px-2 py-1 text-xs text-gray-400">实时统计</span>
          </div>
          <div ref="statusChartRef" class="h-60 w-full"></div>
        </div>
        <div class="panel-card p-4">
          <div class="mb-4 flex items-center justify-between">
            <h2 class="border-l-4 border-[#16428c] pl-2 font-bold text-[#16428c]">近期提交趋势</h2>
            <span class="rounded bg-gray-100 px-2 py-1 text-xs text-gray-400">近 7 日数据</span>
          </div>
          <div ref="trendChartRef" class="h-60 w-full"></div>
        </div>
      </section>
    </main>

    <!-- 新增工单弹窗 -->
    <Teleport to="body">
      <div
        v-if="createOpen"
        class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-sm transition-all"
        @click.self="closeCreateModal"
      >
        <form id="createForm" class="flex w-full max-w-2xl flex-col overflow-hidden rounded-lg bg-white shadow-2xl" @submit.prevent="createOrder">
          <div class="flex items-center justify-between bg-[#16428c] px-5 py-4 text-white">
            <div>
              <h2 class="text-lg font-bold">新增工单</h2>
              <p class="mt-1 text-xs text-white/70">提交后管理员端和员工端都会同步显示状态。</p>
            </div>
            <button
              type="button"
              class="flex h-8 w-8 items-center justify-center text-lg text-white/70 transition-colors hover:text-white"
              @click="closeCreateModal"
            >
              <i class="fa-solid fa-xmark"></i>
            </button>
          </div>

          <div class="grid grid-cols-1 gap-5 bg-gray-50/30 p-6 md:grid-cols-2">
            <label class="block text-sm font-bold text-gray-700">
              关联设备
              <select
                v-model="createForm.deviceId"
                required
                class="mt-2 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
              >
                <option value="">请选择设备</option>
                <option v-for="device in devices" :key="device.id" :value="device.id">
                  {{ device.name }} ({{ device.model || device.code || '--' }})
                </option>
              </select>
            </label>

            <label class="block text-sm font-bold text-gray-700">
              优先级
              <select
                v-model="createForm.priority"
                class="mt-2 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
              >
                <option>中</option>
                <option>紧急</option>
                <option>高</option>
                <option>低</option>
              </select>
            </label>

            <label class="block text-sm font-bold text-gray-700 md:col-span-2">
              工单标题
              <input
                v-model="createForm.title"
                required
                class="mt-2 w-full rounded-md border border-gray-300 px-3 py-2 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
                placeholder="例如：空压机运行异响排查"
              />
            </label>

            <label class="block text-sm font-bold text-gray-700 md:col-span-2">
              故障描述
              <textarea
                v-model="createForm.problemDesc"
                required
                class="mt-2 h-24 w-full resize-none rounded-md border border-gray-300 p-3 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
                placeholder="请详细填写现场现象、报警码及相关测试数据"
              ></textarea>
            </label>

            <label class="block text-sm font-bold text-gray-700">
              现场联系亀
              <input
                v-model="createForm.contact"
                class="mt-2 w-full rounded-md border border-gray-300 px-3 py-2 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
                placeholder="当前处理人"
              />
            </label>

            <label class="block text-sm font-bold text-gray-700">
              联系电话
              <input
                v-model="createForm.contactPhone"
                class="mt-2 w-full rounded-md border border-gray-300 px-3 py-2 text-sm font-normal outline-none focus:border-[#16428c] focus:ring-1 focus:ring-[#16428c]"
                placeholder="可退数量"
              />
            </label>
          </div>

          <div class="flex items-center justify-between border-t border-gray-100 bg-gray-50 px-6 py-4">
            <p class="text-sm font-bold text-red-600">{{ createError }}</p>
            <div class="flex gap-3">
              <button
                type="button"
                class="rounded-md border border-gray-300 bg-white px-5 py-2 text-sm font-bold text-gray-600 transition-colors hover:bg-gray-50"
                @click="closeCreateModal"
              >
                取消
              </button>
              <button
                type="submit"
                class="rounded-md bg-[#16428c] px-5 py-2 text-sm font-bold text-white shadow-sm transition-colors hover:bg-[#123169] disabled:opacity-50"
                :disabled="submitting"
              >
                <i v-if="submitting" class="fa-solid fa-spinner fa-spin mr-1"></i>{{ submitting ? '提交中...' : '提交工单' }}
              </button>
            </div>
          </div>
        </form>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import UserTopbar from '@/components/user/UserTopbar.vue'
import { api } from '@/api/modules'
import { normalizeWorkOrderDisplayRow, type WorkOrderDisplayRow } from '@/services/workOrderStatus'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { echarts, type ECharts } from '@/charts/echarts'
import type { DeviceRow } from '@/types'

type DataRow = Record<string, unknown>
type OrderRow = WorkOrderDisplayRow

function normalizeOrder(row: DataRow): OrderRow {
  return normalizeWorkOrderDisplayRow(row)
}

const router = useRouter()
const loading = ref(false)
const loadError = ref('')
const orders = ref<OrderRow[]>([])
const devices = ref<DeviceRow[]>([])

const keyword = ref('')
const statusFilter = ref('')
const priorityFilter = ref('')

const statusOptions = ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已完成', '已关闭']
const priorityOptions = ['紧急', '高', '中', '低']

function unwrapRows(value: unknown): Record<string, unknown>[] {
  const data = value && typeof value === 'object' && 'data' in (value as object) ? (value as { data: unknown }).data : value
  return Array.isArray(data) ? (data as Record<string, unknown>[]) : []
}

async function loadOrders() {
  const rows = unwrapRows(await api.listMyWorkOrders())
  orders.value = rows.map((row) => normalizeOrder(row))
}

async function loadDevices() {
  const rows = unwrapRows(await api.listDevices())
  devices.value = rows as unknown as DeviceRow[]
}

async function refresh() {
  loading.value = true
  loadError.value = ''
  const results = await Promise.allSettled([loadOrders(), loadDevices()])
  if (results[0].status === 'rejected') {
    loadError.value = `工单加载失败：${(results[0].reason as Error)?.message || '未知错误'}`
  }
  if (results[1].status === 'rejected' && createOpen.value) {
    createError.value = `设备列表加载失败：${(results[1].reason as Error)?.message || '未知错误'}`
  }
  loading.value = false
}

const { refreshNow } = useAutoRefresh(refresh)

const filteredOrders = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return orders.value.filter((order) => {
    const hitKeyword = !kw || `${order.id} ${order.device} ${order.fault} ${order.team}`.toLowerCase().includes(kw)
    const hitStatus = !statusFilter.value || order.status === statusFilter.value
    const hitPriority = !priorityFilter.value || order.priority === priorityFilter.value
    return hitKeyword && hitStatus && hitPriority
  })
})

const metrics = computed(() => {
  const counts = orders.value.reduce<Record<string, number>>((acc, order) => {
    acc[order.status] = (acc[order.status] || 0) + 1
    return acc
  }, {})
  return [
    { title: '全部工单', value: orders.value.length, icon: 'fa-solid fa-list-check text-gray-500', statuses: [] },
    { title: '我的待办', value: (counts['待分派'] || 0) + (counts['待接单'] || 0) + (counts['待处理'] || 0), icon: 'fa-solid fa-clock text-orange-500', statuses: ['待分派', '待接单', '待处理'] },
    { title: '处理中工单', value: (counts['处理中'] || 0) + (counts['已暂停'] || 0) + (counts['等待备件'] || 0), icon: 'fa-solid fa-screwdriver-wrench text-blue-500', statuses: ['处理中', '已暂停', '等待备件'] },
    { title: '待确认工单', value: counts['待确认'] || 0, icon: 'fa-solid fa-clipboard-check text-[#16428c]', statuses: ['待确认'] }
  ]
})

function applyMetricFilter(metric: { statuses: string[] }) {
  statusFilter.value = ''
  priorityFilter.value = ''
  if (metric.statuses.length === 1) {
    statusFilter.value = metric.statuses[0]
  } else if (metric.statuses.length > 1) {
    statusFilter.value = metric.statuses.join('|')
  }
}

function statusClass(status: string) {
  return (
    {
      待分派: 'tag-orange',
      待接单: 'tag-orange',
      待处理: 'tag-orange',
      已暂停: 'tag-orange',
      等待备件: 'tag-orange',
      处理中: 'tag-blue',
      待确认: 'tag-blue',
      已完成: 'tag-green',
      已关闭: 'tag-gray'
    }[status] || 'tag-gray'
  )
}

function priorityClass(priority: string) {
  return { 紧急: 'tag-red', 高: 'tag-orange', 中: 'tag-blue', 低: 'tag-gray' }[priority] || 'tag-gray'
}

function openDetail(order: OrderRow) {
  router.push(`/user/workorder-detail?id=${encodeURIComponent(order.backendId || order.id)}`)
}

// ---- 新增工单 ----
const createOpen = ref(false)
const submitting = ref(false)
const createError = ref('')
const createForm = reactive({
  deviceId: '',
  deviceName: '',
  deviceModel: '',
  title: '',
  problemDesc: '',
  priority: '中',
  contact: '',
  contactPhone: ''
})

function openCreateModal() {
  createError.value = ''
  createOpen.value = true
  if (!devices.value.length) void loadDevices()
}

function closeCreateModal() {
  if (submitting.value) return
  createOpen.value = false
}

async function createOrder() {
  if (!createForm.deviceId) {
    createError.value = '请选择一个真实设备后再提交工单。'
    return
  }
  const selected = devices.value.find((device) => String(device.id) === String(createForm.deviceId))
  createError.value = ''
  submitting.value = true
  try {
    await api.createWorkOrder({
      deviceId: createForm.deviceId,
      deviceName: selected?.name || createForm.deviceName || '未关联设备',
      deviceModel: selected?.model || '',
      title: createForm.title.trim(),
      problemDesc: createForm.problemDesc.trim(),
      priority: createForm.priority as never,
      contact: createForm.contact.trim() || '当前用户',
      contactPhone: createForm.contactPhone.trim()
    } as never)
    createOpen.value = false
    ElMessage.success('工单已提交，可在任务中心查看。')
    await refresh()
  } catch (error) {
    createError.value = `工单提交失败：${(error as Error)?.message || '未知错误'}`
  } finally {
    submitting.value = false
  }
}

// ---- 图表 ----
const statusChartRef = ref<HTMLElement | null>(null)
const trendChartRef = ref<HTMLElement | null>(null)
let statusChart: ECharts | null = null
let trendChart: ECharts | null = null

function lastSevenDays() {
  const days: string[] = []
  const labels: string[] = []
  const now = new Date()
  for (let index = 6; index >= 0; index--) {
    const date = new Date(now.getFullYear(), now.getMonth(), now.getDate() - index)
    days.push(`${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`)
    labels.push(`${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`)
  }
  return { days, labels }
}

function renderCharts() {
  if (!statusChartRef.value || !trendChartRef.value) return
  statusChart ||= echarts.init(statusChartRef.value)
  trendChart ||= echarts.init(trendChartRef.value)

  const distribution: Record<string, number> = {}
  orders.value.forEach((order) => {
    distribution[order.status] = (distribution[order.status] || 0) + 1
  })

  statusChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle', itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 12, color: '#64748b' } },
    color: ['#16428c', '#3b82f6', '#f59e0b', '#8b5cf6', '#10b981', '#64748b', '#ef4444', '#0ea5e9'],
    series: [
      {
        type: 'pie',
        radius: ['40%', '65%'],
        center: ['50%', '45%'],
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: Object.entries(distribution).map(([name, value]) => ({ name, value }))
      }
    ]
  })

  const { days, labels } = lastSevenDays()
  const submitted = days.map((day) => orders.value.filter((order) => String(order.submittedAt || '').slice(0, 10) === day).length)

  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '10%', top: '10%', containLabel: true },
    xAxis: { type: 'category', data: labels, axisLine: { lineStyle: { color: '#cbd5e1' } }, axisLabel: { color: '#64748b', fontSize: 11 } },
    yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8' } },
    series: [{ name: '新增工单', type: 'bar', barWidth: '40%', itemStyle: { color: '#16428c', borderRadius: [4, 4, 0, 0] }, data: submitted }]
  })
}

function handleResize() {
  statusChart?.resize()
  trendChart?.resize()
}

watch(filteredOrders, () => {
  renderCharts()
})

onMounted(() => {
  window.addEventListener('resize', handleResize)
  void refresh()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  statusChart?.dispose()
  trendChart?.dispose()
})
</script>

<style scoped>
.panel-card {
  background: #ffffff;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.custom-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
}

.custom-table th {
  padding: 12px 14px;
  background: #f8fafc;
  color: #475569;
  font-size: 13px;
  font-weight: bold;
  text-align: left;
  border-bottom: 1px solid #e2e8f0;
}

.custom-table td {
  padding: 14px;
  border-bottom: 1px solid #f1f5f9;
  font-size: 13px;
  color: #334155;
  transition: background-color 0.2s ease;
}

.custom-table tbody tr:hover td {
  background: #f8fafc;
}

.tag {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 500;
  border: 1px solid transparent;
}

.tag-blue { background: #eff6ff; color: #2563eb; border-color: #bfdbfe; }
.tag-orange { background: #fff7ed; color: #ea580c; border-color: #ffedd5; }
.tag-green { background: #f0fdf4; color: #16a34a; border-color: #dcfce7; }
.tag-red { background: #fef2f2; color: #dc2626; border-color: #fee2e2; }
.tag-gray { background: #f8fafc; color: #64748b; border-color: #e2e8f0; }
</style>
