<template>
  <div class="device-ledger min-h-screen bg-slate-100 text-slate-800">
    <nav class="user-primary-nav device-ledger-nav">
      <RouterLink class="device-ledger-logo" to="/user/home" aria-label="返回员工首页">
        <i class="fa-solid fa-cube" aria-hidden="true"></i>
        <span>智能设备检修系统</span>
      </RouterLink>

      <div class="device-ledger-nav-links" aria-label="员工端主导航">
        <RouterLink to="/user/home">首页</RouterLink>
        <RouterLink to="/user/workbench">工作台</RouterLink>
        <RouterLink to="/user/tasks">任务中心</RouterLink>
        <RouterLink to="/user/knowledge">智能知识库</RouterLink>
        <RouterLink class="is-current" to="/user/devices">设备台账</RouterLink>
      </div>

      <UserTopbarActions />
    </nav>

    <main class="device-ledger-main grid min-h-0 flex-1 grid-cols-[minmax(0,1fr)_420px] gap-4 overflow-hidden p-4">
      <section class="flex min-h-0 min-w-0 flex-col gap-4 overflow-hidden">
        <header class="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div class="flex flex-wrap items-start justify-between gap-4">
            <div>
              <div class="text-xs font-black tracking-[0.08em] text-blue-600">设备台账</div>
              <h1 class="mt-2 text-2xl font-black text-slate-950">设备台账</h1>
              <p class="mt-2 max-w-3xl text-sm leading-6 text-slate-500">
                查看已登记设备的运行状态、保养时间和档案详情。新增、编辑和停用设备由管理员端维护。
              </p>
            </div>
            <div class="device-ledger-actions flex flex-wrap items-center gap-2">
              <button type="button" class="btn-secondary" :disabled="loading" @click="loadDevices">
                <i class="fa-solid fa-rotate-right" :class="{ 'fa-spin': loading }"></i>
                刷新
              </button>
              <button type="button" class="btn-secondary" :disabled="!filteredDevices.length" @click="exportCsv">
                <i class="fa-solid fa-download"></i>
                导出
              </button>
            </div>
          </div>
          <div class="device-metrics mt-5 grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-5">
            <div v-for="item in metrics" :key="item.label" class="metric-card">
              <div :class="['metric-icon', item.iconClass]"><i :class="item.icon"></i></div>
              <div>
                <div class="text-xs font-bold text-slate-500">{{ item.label }}</div>
                <div class="mt-1 text-2xl font-black text-slate-950">{{ item.value }}</div>
                <div class="mt-1 text-[11px] leading-4 text-slate-400">{{ item.note }}</div>
              </div>
            </div>
          </div>
        </header>

        <section class="device-ledger-table-panel flex min-h-0 flex-1 flex-col rounded-xl border border-slate-200 bg-white shadow-sm">
          <div class="device-filter-grid grid gap-3 border-b border-slate-100 p-4">
            <label class="field-label">
              <span>设备名称/编号</span>
              <div class="relative">
                <i class="fa-solid fa-magnifying-glass absolute left-3 top-3 text-xs text-slate-400"></i>
                <input v-model.trim="filters.keyword" class="field-control pl-9" placeholder="搜索名称、编号、型号、区域">
              </div>
            </label>
            <label class="field-label">
              <span>设备类型</span>
              <select v-model="filters.type" class="field-control">
                <option value="">全部类型</option>
                <option v-for="type in typeOptions" :key="type" :value="type">{{ type }}</option>
              </select>
            </label>
            <label class="field-label">
              <span>运行状态</span>
              <select v-model="filters.status" class="field-control">
                <option value="">全部状态</option>
                <option v-for="status in statusOptions" :key="status" :value="status">{{ status }}</option>
              </select>
            </label>
            <label class="field-label">
              <span>所属区域</span>
              <select v-model="filters.area" class="field-control">
                <option value="">全部区域</option>
                <option v-for="area in areaOptions" :key="area" :value="area">{{ area }}</option>
              </select>
            </label>
            <div class="flex items-end">
              <button type="button" class="btn-secondary h-10" @click="resetFilters">
                <i class="fa-solid fa-eraser"></i>
                重置
              </button>
            </div>
          </div>

          <div v-if="error" class="mx-4 mt-4 rounded-lg border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
            {{ error }}
          </div>

          <div class="device-table-scroll min-h-0 flex-1 overflow-auto">
            <table class="device-table min-w-full">
              <thead>
                <tr>
                  <th>设备</th>
                  <th>类型/型号</th>
                  <th>区域</th>
                  <th>状态</th>
                  <th>健康分</th>
                  <th>下次保养</th>
                  <th>更新时间</th>
                  <th class="text-right">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-if="loading">
                  <td colspan="8" class="py-12 text-center text-sm text-slate-400">正在加载设备台账...</td>
                </tr>
                <tr v-else-if="!filteredDevices.length">
                  <td colspan="8" class="py-12 text-center text-sm text-slate-400">暂无符合条件的设备。</td>
                </tr>
                <template v-else>
                  <tr
                    v-for="device in filteredDevices"
                    :key="device.id"
                    :class="{ selected: selectedId === device.id }"
                    tabindex="0"
                    @click="selectDevice(device)"
                    @keydown.enter.prevent="selectDevice(device)"
                  >
                    <td>
                      <div class="font-bold text-slate-950">{{ device.name }}</div>
                      <div class="mt-1 font-mono text-xs text-slate-400">{{ device.code || device.id }}</div>
                    </td>
                    <td>
                      <div>{{ device.type }}</div>
                      <div class="mt-1 text-xs text-slate-400">{{ device.model }}</div>
                    </td>
                    <td>{{ device.area }}</td>
                    <td><span :class="['status-chip', statusClass(device.status)]">{{ device.status }}</span></td>
                    <td>
                      <span :class="['font-black', healthTextClass(device)]">{{ formatHealth(device.health) }}</span>
                    </td>
                    <td>{{ maintenanceText(device) }}</td>
                    <td>{{ formatDateTime(device.updatedAt) }}</td>
                    <td class="text-right">
                      <button type="button" class="row-action" @click.stop="selectDevice(device)">
                        查看详情
                      </button>
                    </td>
                  </tr>
                </template>
              </tbody>
            </table>
          </div>

          <footer class="device-ledger-footer flex items-center justify-between border-t border-slate-100 px-4 py-3 text-xs text-slate-500">
            <span>共 {{ filteredDevices.length }} 台 / 台账 {{ devices.length }} 台</span>
            <span>最近刷新：{{ refreshedAt || '--' }}</span>
          </footer>
        </section>
      </section>

      <aside class="flex min-h-0 flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div class="border-b border-slate-100 p-5">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <div class="text-xs font-black tracking-[0.08em] text-blue-600">设备详情</div>
              <h2 class="mt-2 truncate text-xl font-black text-slate-950">{{ activeDevice?.name || '设备详情' }}</h2>
              <p class="mt-1 truncate text-sm text-slate-500">{{ activeDevice ? [activeDevice.code, activeDevice.type, activeDevice.area].filter(Boolean).join(' / ') : '从左侧台账选择一台设备' }}</p>
            </div>
            <span v-if="activeDevice" :class="['status-chip', statusClass(activeDevice.status)]">{{ activeDevice.status }}</span>
          </div>
        </div>

        <div v-if="!activeDevice" class="flex flex-1 flex-col items-center justify-center gap-3 p-8 text-center text-slate-400">
          <i class="fa-solid fa-server text-4xl text-slate-300"></i>
          <div class="text-sm font-bold text-slate-500">暂未选择设备</div>
          <p class="text-xs leading-5">点击台账中的“查看详情”或整行记录，可以查看设备档案。</p>
        </div>

        <div v-else class="min-h-0 flex-1 overflow-y-auto p-5">
          <div v-if="detailLoading" class="mb-4 rounded-lg border border-blue-100 bg-blue-50 px-4 py-3 text-sm text-blue-700">
            正在读取设备完整档案...
          </div>
          <div v-if="detailError" class="mb-4 rounded-lg border border-orange-100 bg-orange-50 px-4 py-3 text-sm text-orange-700">
            {{ detailError }}，当前展示列表摘要信息。
          </div>

          <div class="grid grid-cols-2 gap-3">
            <div v-for="item in detailCards" :key="item.label" class="detail-card">
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
          </div>

          <section class="mt-5 rounded-lg border border-slate-100 bg-slate-50 p-4">
            <h3 class="text-sm font-black text-slate-950">档案说明</h3>
            <p class="mt-3 whitespace-pre-line text-sm leading-6 text-slate-600">{{ activeDevice.description || '暂无设备描述。' }}</p>
          </section>

          <section class="mt-5 rounded-lg border border-slate-100 bg-white p-4">
            <div class="flex items-center justify-between">
              <h3 class="text-sm font-black text-slate-950">生命周期记录</h3>
              <span class="text-xs text-slate-400">{{ lifecycle.length }} 条</span>
            </div>
            <ol class="mt-4 space-y-3">
              <li v-for="item in lifecycle" :key="`${item.time}-${item.title}`" class="relative pl-5">
                <span class="absolute left-0 top-1.5 h-2 w-2 rounded-full bg-blue-500"></span>
                <div class="text-sm font-bold text-slate-800">{{ item.title }}</div>
                <div class="mt-1 text-xs text-slate-400">{{ item.time || '--' }}</div>
                <p class="mt-1 text-xs leading-5 text-slate-500">{{ item.desc }}</p>
              </li>
            </ol>
          </section>
        </div>
      </aside>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { api } from '@/api/modules'
import type { DeviceRow } from '@/types'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

type DevicePayload = DeviceRow & Record<string, unknown>

declare global {
  interface Window {
    AifixNotificationApi?: {
      listNotifications: (params?: Record<string, unknown>) => Promise<unknown>
      markNotificationRead: (id: string) => Promise<unknown>
    }
    AifixNotificationCenter?: {
      init: () => void | (() => void)
      destroy: () => void
      refresh: () => void
    }
  }
}

type NormalizedDevice = {
  id: string
  code: string
  name: string
  model: string
  type: string
  area: string
  department: string
  status: string
  health: number | null
  healthDataMode: string
  healthBasis: string
  nextMaintenanceDays: number | null
  nextMaintenance: string
  lastRepair: string
  updatedAt: string
  manufacturer: string
  owner: string
  location: string
  installDate: string
  risk: string
  description: string
  lifecycle: Array<{ time: string; title: string; desc: string }>
  raw: DevicePayload
}

const devices = ref<NormalizedDevice[]>([])
const selectedId = ref('')
const detailDevice = ref<NormalizedDevice | null>(null)
const loading = ref(false)
const detailLoading = ref(false)
const error = ref('')
const detailError = ref('')
const refreshedAt = ref('')
let detailRequestSerial = 0

const filters = reactive({
  keyword: '',
  type: '',
  status: '',
  area: ''
})


function firstText(...values: unknown[]) {
  const found = values.find(value => value !== undefined && value !== null && String(value).trim() !== '')
  return found === undefined ? '' : String(found).trim()
}

function toNumber(value: unknown) {
  if (value === undefined || value === null || value === '') return null
  const numeric = Number(String(value).replace(/[^\d.-]/g, ''))
  return Number.isFinite(numeric) ? numeric : null
}

function normalizeStatus(value: unknown) {
  if (value === 0 || value === '0') return '停用'
  if (value === 2 || value === '2') return '检修中'
  if (value === 3 || value === '3') return '异常'
  const text = firstText(value, '未知')
  const upper = text.toUpperCase()
  const map: Record<string, string> = {
    ENABLED: '运行中',
    ENABLE: '运行中',
    RUNNING: '运行中',
    NORMAL: '运行中',
    DISABLED: '停用',
    STOPPED: '停用',
    REPAIRING: '检修中',
    MAINTENANCE: '检修中',
    FAULT: '异常',
    ABNORMAL: '异常',
    ERROR: '异常'
  }
  if (map[upper]) return map[upper]
  if (/停用/.test(text)) return '停用'
  if (/检修|维修|维护/.test(text)) return '检修中'
  if (/异常|故障|告警/.test(text)) return '异常'
  if (/启用|正常|运行/.test(text)) return '运行中'
  return text
}

function parseDate(value: unknown) {
  const text = firstText(value)
  if (!text || text === '--') return null
  const date = new Date(text.length <= 10 ? `${text}T00:00:00` : text.replace(' ', 'T'))
  return Number.isNaN(date.getTime()) ? null : date
}

function daysUntil(value: unknown) {
  const date = parseDate(value)
  if (!date) return null
  const now = new Date()
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  return Math.ceil((date.getTime() - today.getTime()) / 86400000)
}

function unwrapRows(payload: unknown) {
  if (Array.isArray(payload)) return payload as DevicePayload[]
  if (payload && typeof payload === 'object') {
    const record = payload as Record<string, unknown>
    if (Array.isArray(record.data)) return record.data as DevicePayload[]
    if (Array.isArray(record.records)) return record.records as DevicePayload[]
    if (Array.isArray(record.list)) return record.list as DevicePayload[]
  }
  return []
}

function normalizeDevice(row: DevicePayload): NormalizedDevice {
  const status = normalizeStatus(row.deviceStatus ?? row.statusText ?? row.runningStatus ?? row.status)
  const nextMaintenance = firstText(row.nextMaintenance, row.nextMaintenanceDate, row.nextMaintenanceAt, row.maintenanceDate)
  const explicitDays = toNumber(row.nextMaintenanceDays)
  const health = toNumber(row.health)
  const code = firstText(row.deviceCode, row.code, row.id)
  const lifecycle = Array.isArray(row.lifecycle)
    ? row.lifecycle as Array<{ time: string; title: string; desc: string }>
    : [
        { time: firstText(row.installDate, row.createdAt), title: '设备登记', desc: '设备已纳入台账。' },
        { time: firstText(row.lastRepair, row.lastMaintenanceDate, row.lastInspectionAt), title: '最近维护', desc: firstText(row.record, row.maintenancePlan, '暂无维护补充说明。') },
        { time: nextMaintenance, title: '下次保养', desc: nextMaintenance ? '按计划进行巡检或保养。' : '暂未登记下次保养计划。' }
      ].filter(item => item.time || item.title)

  return {
    id: String(row.id ?? code),
    code,
    name: firstText(row.deviceName, row.name, row.model, code, '未命名设备'),
    model: firstText(row.deviceModel, row.model, row.specification, '--'),
    type: firstText(row.type, row.category, row.deviceType, '未分类设备'),
    area: firstText(row.area, row.region, row.manufacturer, '未登记区域'),
    department: firstText(row.department, row.dept, row.useDepartment, row.ownerDepartment, '--'),
    status,
    health,
    healthDataMode: firstText(row.healthDataMode, row.dataMode),
    healthBasis: firstText(row.healthBasis, row.healthDescription),
    nextMaintenanceDays: explicitDays ?? daysUntil(nextMaintenance),
    nextMaintenance,
    lastRepair: firstText(row.lastRepair, row.lastMaintenanceDate, row.lastInspectionAt, '--'),
    updatedAt: firstText(row.updatedAt, row.updateTime, row.modifiedAt, row.createdAt),
    manufacturer: firstText(row.manufacturer, row.vendor, '--'),
    owner: firstText(row.owner, row.keeper, row.manager, row.principal, '--'),
    location: firstText(row.location, row.installationLocation, row.area, '--'),
    installDate: firstText(row.installDate, row.purchaseDate, row.buyDate, '--'),
    risk: firstText(row.risk, row.riskLevel, ''),
    description: firstText(row.description, row.deviceDesc, row.remark, ''),
    lifecycle,
    raw: row
  }
}

function isAbnormal(device: NormalizedDevice) {
  return device.status === '异常' || device.status === '停用' || (device.health !== null && device.health < 70)
}

const activeDevice = computed(() => {
  if (!selectedId.value) return null
  const isVisible = filteredDevices.value.some(device => device.id === selectedId.value)
  if (!isVisible) return null
  return detailDevice.value?.id === selectedId.value
    ? detailDevice.value
    : devices.value.find(device => device.id === selectedId.value) || null
})

const filteredDevices = computed(() => {
  const keyword = filters.keyword.toLowerCase()
  return devices.value.filter(device => {
    const searchable = `${device.code} ${device.name} ${device.model} ${device.type} ${device.area} ${device.department} ${device.status}`.toLowerCase()
    return (!keyword || searchable.includes(keyword))
      && (!filters.type || device.type === filters.type)
      && (!filters.status || device.status === filters.status)
      && (!filters.area || device.area === filters.area)
  })
})

const typeOptions = computed(() => unique(devices.value.map(device => device.type)))
const statusOptions = computed(() => unique(devices.value.map(device => device.status)))
const areaOptions = computed(() => unique(devices.value.map(device => device.area)))

const abnormalCount = computed(() => devices.value.filter(isAbnormal).length)
const runningCount = computed(() => devices.value.filter(device => device.status === '运行中').length)
const repairingCount = computed(() => devices.value.filter(device => device.status === '检修中').length)
const dueCount = computed(() => devices.value.filter(device => device.nextMaintenanceDays !== null && device.nextMaintenanceDays >= 0 && device.nextMaintenanceDays <= 15).length)
const unknownHealthCount = computed(() => devices.value.filter(device => device.health === null).length)

const metrics = computed(() => [
  { label: '设备总数', value: devices.value.length, note: '后端设备台账', icon: 'fa-solid fa-server', iconClass: 'bg-blue-50 text-blue-600' },
  { label: '在运行', value: runningCount.value, note: '状态为运行中', icon: 'fa-solid fa-circle-play', iconClass: 'bg-emerald-50 text-emerald-600' },
  { label: '检修中', value: repairingCount.value, note: '状态为检修中', icon: 'fa-solid fa-screwdriver-wrench', iconClass: 'bg-orange-50 text-orange-600' },
  { label: '异常/停用', value: abnormalCount.value, note: '异常、停用或低健康分', icon: 'fa-solid fa-triangle-exclamation', iconClass: 'bg-red-50 text-red-600' },
  { label: '临近保养', value: dueCount.value, note: '15天内到期', icon: 'fa-regular fa-calendar-check', iconClass: 'bg-cyan-50 text-cyan-600' }
])

const detailCards = computed(() => {
  const device = activeDevice.value
  if (!device) return []
  return [
    { label: '设备编号', value: device.code || device.id },
    { label: '规格型号', value: device.model },
    { label: '所属区域', value: device.area },
    { label: '使用部门', value: device.department },
    { label: '健康分', value: formatHealth(device.health) },
    { label: '评分依据', value: healthSourceText(device) },
    { label: '风险等级', value: device.risk || riskLabel(device) },
    { label: '最近检修', value: formatDate(device.lastRepair) },
    { label: '下次保养', value: maintenanceText(device) },
    { label: '责任人', value: device.owner },
    { label: '安装位置', value: device.location },
    { label: '生产厂商', value: device.manufacturer },
    { label: '更新时间', value: formatDateTime(device.updatedAt) }
  ]
})

const lifecycle = computed(() => activeDevice.value?.lifecycle || [])

function unique(values: string[]) {
  return Array.from(new Set(values.filter(Boolean))).sort((a, b) => a.localeCompare(b, 'zh-CN'))
}

function formatHealth(value: number | null) {
  return value === null ? '未登记' : `${value}`
}

function riskLabel(device: NormalizedDevice) {
  if (device.health === null) return device.status === '异常' || device.status === '停用' ? '待补充测量' : '--'
  if (isAbnormal(device)) return '高'
  if (device.health !== null && device.health < 85) return '中'
  return '低'
}

function healthTextClass(device: NormalizedDevice) {
  if (device.health === null) return 'text-slate-500'
  return isAbnormal(device) ? 'text-red-600' : 'text-emerald-600'
}

function statusClass(status: string) {
  if (status === '异常') return 'chip-red'
  if (status === '停用') return 'chip-gray'
  if (status === '检修中') return 'chip-orange'
  if (status === '运行中' || status === '启用') return 'chip-green'
  return 'chip-blue'
}

function maintenanceText(device: NormalizedDevice) {
  const date = formatDate(device.nextMaintenance)
  if (date !== '--' && device.nextMaintenanceDays !== null) {
    if (device.nextMaintenanceDays < 0) return date + '（已超期 ' + Math.abs(device.nextMaintenanceDays) + ' 天）'
    if (device.nextMaintenanceDays === 0) return date + '（今天到期）'
    return date + '（' + device.nextMaintenanceDays + ' 天后）'
  }
  if (device.nextMaintenanceDays !== null) {
    if (device.nextMaintenanceDays < 0) return `已超期 ${Math.abs(device.nextMaintenanceDays)} 天`
    if (device.nextMaintenanceDays === 0) return '今天到期'
    return `${device.nextMaintenanceDays} 天后`
  }
  return formatDate(device.nextMaintenance)
}

function healthSourceText(device: NormalizedDevice) {
  if (device.healthDataMode === 'MEASUREMENT_AND_PROFILE') return '检测指标 + 台账字段'
  if (device.healthDataMode === 'MEASUREMENT') return '最新真实检测指标'
  if (device.healthDataMode === 'PROFILE') return '运行状态/检修/保养台账'
  return device.health === null ? '待补充真实数据' : '实际设备数据'
}

function formatDate(value: string) {
  if (!value || value === '--') return '--'
  return value.slice(0, 10)
}

function formatDateTime(value: string) {
  if (!value) return '--'
  const date = new Date(value.replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return value.slice(0, 19)
  return date.toLocaleString('zh-CN', { hour12: false })
}

function resetFilters() {
  filters.keyword = ''
  filters.type = ''
  filters.status = ''
  filters.area = ''
}

async function loadDevices() {
  detailRequestSerial += 1
  detailLoading.value = false
  loading.value = true
  error.value = ''
  detailError.value = ''
  try {
    const [deviceResponse, healthResponse] = await Promise.allSettled([
      api.listDevices(),
      api.getDeviceHealthOverview()
    ])
    if (deviceResponse.status === 'rejected') throw deviceResponse.reason
    const healthPayload = healthResponse.status === 'fulfilled' && healthResponse.value && typeof healthResponse.value === 'object'
      ? healthResponse.value as Record<string, unknown>
      : null
    const healthRows = healthPayload && Array.isArray(healthPayload.devices) ? healthPayload.devices as Array<Record<string, unknown>> : []
    const healthByKey = new Map<string, Record<string, unknown>>()
    healthRows.forEach(row => {
      ;[row.deviceId, row.deviceCode].forEach(key => {
        if (key !== undefined && key !== null && key !== '') healthByKey.set(String(key), row)
      })
    })
    const rows = unwrapRows(deviceResponse.value).map(normalizeDevice)
    rows.forEach(device => {
      const condition = healthByKey.get(String(device.id)) || healthByKey.get(String(device.code))
      if (!condition || condition.score === undefined || condition.score === null) return
      const score = Number(condition.score)
      if (Number.isFinite(score)) {
        device.health = score
        device.risk = String(condition.riskLevel || '')
        device.healthDataMode = firstText(condition.dataMode)
        device.healthBasis = firstText(condition.healthBasis)
      }
    })
    devices.value = rows
    refreshedAt.value = new Date().toLocaleString('zh-CN', { hour12: false })
    const nextDevice = rows.find(device => device.id === selectedId.value) || rows[0] || null
    selectedId.value = nextDevice?.id || ''
    detailDevice.value = nextDevice
  } catch (err) {
    error.value = err instanceof Error ? err.message : '设备台账加载失败'
  } finally {
    loading.value = false
  }
}

async function selectDevice(device: NormalizedDevice) {
  const requestSerial = ++detailRequestSerial
  selectedId.value = device.id
  detailDevice.value = device
  detailError.value = ''
  detailLoading.value = true
  try {
    const payload = await api.getDeviceDetail(device.id)
    if (requestSerial !== detailRequestSerial) return
    const rows = unwrapRows(payload)
    const raw = rows[0] || (payload as DevicePayload)
    const normalized = normalizeDevice({ ...device.raw, ...raw, healthDataMode: device.healthDataMode, healthBasis: device.healthBasis })
    if (normalized.health === null) normalized.health = device.health
    if (!normalized.risk) normalized.risk = device.risk
    if (!normalized.healthDataMode) normalized.healthDataMode = device.healthDataMode
    if (!normalized.healthBasis) normalized.healthBasis = device.healthBasis
    detailDevice.value = normalized
  } catch (err) {
    if (requestSerial !== detailRequestSerial) return
    detailError.value = err instanceof Error ? err.message : '设备详情加载失败'
  } finally {
    if (requestSerial === detailRequestSerial) detailLoading.value = false
  }
}

function exportCsv() {
  const headers = ['设备编号', '设备名称', '设备类型', '规格型号', '所属区域', '使用部门', '运行状态', '健康分', '下次保养', '更新时间']
  const rows = filteredDevices.value.map(device => [
    device.code || device.id,
    device.name,
    device.type,
    device.model,
    device.area,
    device.department,
    device.status,
    formatHealth(device.health),
    maintenanceText(device),
    formatDateTime(device.updatedAt)
  ])
  const csv = '\ufeff' + [headers, ...rows]
    .map(row => row.map(value => `"${String(value ?? '').replace(/"/g, '""')}"`).join(','))
    .join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `员工端设备台账_${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

function installNotificationCenter() {
  window.AifixNotificationApi = {
    listNotifications: params => api.listNotifications(params),
    markNotificationRead: id => api.markNotificationRead(id)
  }

  if (!window.AifixNotificationCenter) {
    const run = new Function(`${legacy_notification_center_js}\n//# sourceURL=notification-center.js`)
    run()
  } else {
    window.AifixNotificationCenter.init()
  }
}

onMounted(() => {
  loadDevices()
  installNotificationCenter()
})

useAutoRefresh(() => loadDevices())

  watch(filteredDevices, visibleDevices => {
    if (selectedId.value && !visibleDevices.some(device => device.id === selectedId.value)) {
      detailRequestSerial += 1
      selectedId.value = ''
      detailDevice.value = null
      detailLoading.value = false
      detailError.value = ''
    }
  })

onBeforeUnmount(() => {
  window.AifixNotificationCenter?.destroy()
  window.AifixNotificationApi = undefined
})
</script>

<style scoped>
.device-ledger {
  display: flex;
  min-height: 100dvh;
  flex-direction: column;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
}

.device-ledger-nav {
  z-index: 50;
  display: flex;
  min-height: 64px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  background: #16428c;
  padding: 0 24px;
  color: #f8fbff;
  box-shadow: 0 3px 10px rgba(22, 66, 140, .2);
}

.device-ledger-logo {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 11px;
  color: inherit;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: .02em;
  text-decoration: none;
  white-space: nowrap;
}

.device-ledger-logo i { font-size: 22px; }

.device-ledger-nav-links {
  display: flex;
  min-width: 0;
  flex: 1 1 auto;
  align-self: stretch;
  align-items: center;
  justify-content: center;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
}

.device-ledger-nav-links::-webkit-scrollbar { display: none; }
.device-ledger-nav-links a { display: inline-flex; min-height: 36px; flex: 0 0 auto; align-items: center; border-radius: 7px; padding: 0 13px; color: rgba(248, 251, 255, .8); font-size: 13px; font-weight: 700; text-decoration: none; transition: background 150ms ease-out, color 150ms ease-out; }
.device-ledger-nav-links a:hover { background: rgba(255, 255, 255, .1); color: #ffffff; }
.device-ledger-nav-links a.is-current,
.device-ledger-nav-links a.router-link-exact-active { background: rgba(255, 255, 255, .18); color: #ffffff; box-shadow: inset 0 -2px 0 #ffffff; }
.device-ledger-logo:focus-visible,
.device-ledger-nav-links a:focus-visible { outline: 2px solid rgba(255, 255, 255, .9); outline-offset: 2px; }

.device-ledger-main,
.device-ledger-main > section,
.device-ledger-main > aside,
.device-ledger-table-panel,
.device-table-scroll { width: 100%; min-width: 0; }

.device-filter-grid { grid-template-columns: minmax(220px, 1fr) repeat(3, minmax(140px, .72fr)) auto; }

.btn-secondary {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border: 1px solid #dbe3ef;
  border-radius: 8px;
  background: #ffffff;
  padding: 9px 14px;
  color: #334155;
  font-size: 13px;
  font-weight: 800;
  transition: 150ms ease-out;
}

.btn-secondary:hover:not(:disabled) {
  border-color: #bfdbfe;
  background: #eff6ff;
  color: #1d4ed8;
}

.btn-secondary:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.metric-card {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 94px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #f8fafc;
  padding: 14px;
}

.metric-icon {
  display: inline-flex;
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  font-size: 18px;
}

.field-label {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 6px;
  color: #2563eb;
  font-size: 12px;
  font-weight: 800;
}

.field-control {
  height: 40px;
  width: 100%;
  border: 1px solid #dbe3ef;
  border-radius: 8px;
  background: #ffffff;
  padding: 0 12px;
  color: #334155;
  font-size: 13px;
  outline: none;
}

.field-control:focus {
  border-color: #60a5fa;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.08);
}

.device-table th {
  border-bottom: 1px solid #e5e7eb;
  background: #f8fafc;
  padding: 12px 14px;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
  text-align: left;
  white-space: nowrap;
}

.device-table td {
  border-bottom: 1px solid #f1f5f9;
  padding: 13px 14px;
  color: #334155;
  font-size: 13px;
  vertical-align: middle;
}

.device-table tbody tr {
  cursor: pointer;
}

.device-table tbody tr:focus-visible { outline: 2px solid #60a5fa; outline-offset: -2px; }

.device-table tbody tr:hover td,
.device-table tbody tr.selected td {
  background: #eff6ff;
}

.row-action {
  border: 1px solid #bfdbfe;
  border-radius: 7px;
  background: #eff6ff;
  padding: 6px 10px;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 800;
}

.status-chip {
  display: inline-flex;
  align-items: center;
  border: 1px solid transparent;
  border-radius: 999px;
  padding: 3px 9px;
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

.chip-green {
  border-color: #bbf7d0;
  background: #ecfdf5;
  color: #059669;
}

.chip-orange {
  border-color: #fed7aa;
  background: #fff7ed;
  color: #ea580c;
}

.chip-red {
  border-color: #fecaca;
  background: #fef2f2;
  color: #dc2626;
}

.chip-gray {
  border-color: #e2e8f0;
  background: #f8fafc;
  color: #64748b;
}

.chip-blue {
  border-color: #bfdbfe;
  background: #eff6ff;
  color: #2563eb;
}

.detail-card {
  border: 1px solid #e5e7eb;
  border-radius: 9px;
  background: #f8fafc;
  padding: 12px;
}

.detail-card span {
  display: block;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.detail-card strong {
  display: block;
  margin-top: 8px;
  color: #0f172a;
  font-size: 13px;
  line-height: 1.45;
}

@media (max-width: 1180px) {
  .device-ledger-main {
    grid-template-columns: 1fr;
    height: auto;
    overflow: visible;
  }

  .device-ledger-main > aside {
    min-height: 460px;
  }

  .device-ledger-footer {
    flex-wrap: wrap;
    gap: 6px 12px;
  }
}

@media (max-width: 900px) {
  .device-ledger-nav { gap: 12px; padding: 0 16px; }
  .device-ledger-nav-links { justify-content: flex-start; }
  .device-filter-grid { grid-template-columns: repeat(2, minmax(180px, 1fr)); }
}

@media (max-width: 640px) {
  .device-ledger-nav { flex-wrap: wrap; gap: 8px; padding: 10px 12px 8px; }
  .device-ledger-logo { flex: 1 0 auto; font-size: 16px; }
  .device-ledger-nav-links { order: 3; flex: 1 0 100%; min-height: 36px; justify-content: flex-start; }
  .device-ledger-nav-links a { padding: 0 10px; font-size: 12px; }
  .device-ledger-main { padding: 10px; }
  .device-ledger-actions { width: 100%; }
  .device-ledger-actions .btn-secondary { flex: 1 1 120px; justify-content: center; }
  .device-ledger-footer { align-items: flex-start; flex-direction: column; }
  .device-table { min-width: 820px; }
  .device-ledger-main aside .grid.grid-cols-2 { grid-template-columns: 1fr; }
}

@media (max-width: 560px) {
  .device-filter-grid { grid-template-columns: 1fr; }
  .device-ledger-main > aside { min-height: 400px; }
}

@media (prefers-reduced-motion: reduce) {
  .device-ledger-nav-links a,
  .btn-secondary { transition: none; }
}
</style>
