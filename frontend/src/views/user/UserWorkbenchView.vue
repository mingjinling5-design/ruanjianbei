<!--
  Official ordinary-user competition entry.
  /#/user is routed here from src/router/index.ts and must stay on this Vue workbench.
  Do not replace it with legacy/UserSiteView.vue or legacy/WorkbenchHtmlView.vue.
-->
<template>
  <section class="workbench-page">
    <nav class="workbench-topbar">
      <div class="brand">
        <el-icon :size="26"><Box /></el-icon>
        <span>智能设备检修系统</span>
      </div>

      <div class="topbar-menu" aria-label="普通用户导航">
        <a v-for="item in navItems" :key="item.label" :href="item.href" :class="{ active: item.active }" @click.prevent="scrollWorkbenchSection(item.target)">{{ item.label }}</a>
      </div>

      <div class="topbar-actions">
        <button class="icon-button" title="通知">
          <el-icon :size="21"><Bell /></el-icon>
          <span>8</span>
        </button>
        <button class="user-chip" title="当前用户">
          <span class="app-avatar">{{ userInitial }}</span>
          <span>
            <strong>{{ userName }}</strong>
            <small>现场检修人员</small>
          </span>
        </button>
      </div>
    </nav>

    <main class="workbench-main">
      <div class="dashboard-scroll">
        <section class="hero-card">
          <div class="hero-content">
            <div>
              <h1><span>工作台</span><em>/</em>今日运维总览</h1>
              <p>{{ userName }}，早上好！专注设备健康与运维执行，保障生产稳定运行。</p>
            </div>
          </div>

          <div class="metric-grid">
            <article v-for="metric in metrics" :key="metric.label" :class="['metric-card', metric.tone]">
              <div class="metric-icon">
                <el-icon :size="25"><component :is="metric.icon" /></el-icon>
              </div>
              <div>
                <span>{{ metric.label }}</span>
                <strong>{{ metric.value }} <small>{{ metric.unit }}</small></strong>
                <p>{{ metric.basis }}</p>
              </div>
            </article>
          </div>

          <img class="hero-image" src="https://images.unsplash.com/photo-1581091226825-a6a2a5aee158?ixlib=rb-4.0.3&auto=format&fit=crop&w=500&q=80" alt="" />
        </section>

        <section id="current-workorder" class="current-order">
          <div class="order-slide">
            <div class="order-kicker">
              <span>PENDING WORK ORDERS</span>
              <b>{{ currentOrderCounter }}</b>
            </div>
            <h2>{{ currentOrderTitle }}</h2>
            <p>{{ currentOrderMeta }}</p>
            <div class="progress-track">
              <div :style="{ width: `${currentOrderProgress}%` }"></div>
            </div>
          </div>
          <div class="order-actions">
            <button class="square-button" title="上一条" @click="switchCurrentOrder(-1)">
              <el-icon><ArrowLeft /></el-icon>
            </button>
            <button class="square-button" title="下一条" @click="switchCurrentOrder(1)">
              <el-icon><ArrowRight /></el-icon>
            </button>
            <button class="soft-button primary" @click="viewCurrentWorkOrder">查看工单详情</button>
            <button class="soft-button" @click="scrollToChat">转到对话</button>
          </div>
        </section>

        <div class="content-grid">
          <section class="column narrow">
            <article class="panel fill">
              <header>
                <h3>我的待办 <b>{{ formatNumber(totalTodo) }}</b></h3>
                <a href="/#/user" @click.prevent="scrollWorkbenchSection('current-workorder')">全部待办 <el-icon><ArrowRight /></el-icon></a>
              </header>
              <ul class="todo-list">
                <li v-for="item in todoItems" :key="item.label">
                  <span :class="item.color"></span>
                  <div>
                    <strong>{{ item.label }}</strong>
                    <small>{{ item.desc }}</small>
                  </div>
                  <b>{{ item.count }}</b>
                </li>
              </ul>
            </article>

            <article class="panel fill">
              <header>
                <h3>知识推荐</h3>
                <a href="/#/user" @click.prevent="scrollWorkbenchSection('chat-assistant')">更多 <el-icon><ArrowRight /></el-icon></a>
              </header>
              <ul class="knowledge-list">
                <li v-for="item in recommendedKnowledge" :key="item.id">
                  <strong>{{ item.title }}</strong>
                  <small>{{ item.type }} / {{ item.deviceType }}</small>
                </li>
              </ul>
            </article>
          </section>

          <section class="column middle">
            <article class="panel fill">
              <header>
                <h3>今日重点任务</h3>
                <a href="/#/user" @click.prevent="scrollWorkbenchSection('current-workorder')">更多 <el-icon><ArrowRight /></el-icon></a>
              </header>
              <div class="timeline">
                <div v-for="(item, index) in focusTasks" :key="item.time" :class="{ muted: index > 1 }">
                  <span></span>
                  <b>{{ item.time }}</b>
                  <strong>{{ item.title }}</strong>
                  <em>{{ item.team }}</em>
                </div>
              </div>
              <a class="panel-link" href="/#/user" @click.prevent="scrollWorkbenchSection('current-workorder')">查看任务明细 <el-icon><ArrowRight /></el-icon></a>
            </article>

            <article class="panel chart-panel">
              <header>
                <h3>快捷数据看板</h3>
                <small>{{ chartBasis }}</small>
              </header>
              <div class="chart-row">
                <div>
                  <span>工单处理趋势 (近7天)</span>
                  <div ref="trendChartRef" class="chart"></div>
                </div>
                <i></i>
                <div>
                  <span>工单状态分布</span>
                  <div ref="pieChartRef" class="chart"></div>
                </div>
              </div>
            </article>
          </section>

          <section class="column wide">
            <article class="panel fill">
              <header>
                <h3>设备告警</h3>
                <a href="/#/user" @click.prevent="scrollWorkbenchSection('current-workorder')">更多 <el-icon><ArrowRight /></el-icon></a>
              </header>
              <ul class="alert-list">
                <li v-for="order in warningOrders" :key="order.id">
                  <span>{{ order.code }}</span>
                  <strong>{{ order.title || order.fault }}</strong>
                  <b :class="statusClass(order.status)">{{ order.status }}</b>
                </li>
              </ul>
              <a class="panel-link" href="/#/user" @click.prevent="scrollWorkbenchSection('current-workorder')">查看全部告警 <el-icon><ArrowRight /></el-icon></a>
            </article>

            <article class="panel chart-panel single-chart">
              <span class="chart-title">设备告警趋势分布</span>
              <small>{{ alertChartBasis }}</small>
              <div ref="barChartRef" class="chart"></div>
            </article>
          </section>
        </div>

        <section class="quick-links">
          <strong>常用入口</strong>
          <a v-for="item in quickLinks" :key="item.label" :href="item.href" @click.prevent="scrollWorkbenchSection(item.target)">
            <span :class="item.tone"><el-icon><component :is="item.icon" /></el-icon></span>
            <span><b>{{ item.label }}</b><small>{{ item.desc }}</small></span>
          </a>
        </section>
      </div>

      <aside id="chat-assistant" class="chat-assistant">
        <section id="device-info" class="device-context">
          <div class="assistant-head">
            <div class="assistant-title">
              <span><el-icon><ChatDotRound /></el-icon></span>
              <div>
                <h2>智能对话助手</h2>
                <p>基于设备台账、知识库与工单信息进行辅助检修</p>
              </div>
              <b><i></i>已连接知识库</b>
            </div>
            <div class="assistant-actions">
              <button @click="refreshContext"><el-icon><Refresh /></el-icon>刷新上下文</button>
              <button class="blue" @click="viewCurrentDevice"><el-icon><View /></el-icon>查看设备详情</button>
              <button @click="clearChat"><el-icon><Delete /></el-icon>清空对话</button>
            </div>
          </div>

          <div class="device-grid">
            <label>
              <span>当前设备</span>
              <select v-model="selectedDeviceId" @change="rememberDevice">
                <option v-for="device in devicesForSelect" :key="device.id" :value="device.id">{{ device.name }}</option>
              </select>
            </label>
            <div>
              <div class="meta-head">
                <span>设备上下文</span>
                <small>{{ contextUpdatedAt }}</small>
              </div>
              <div class="device-meta">
                <span v-for="item in deviceMeta" :key="item.label" :class="item.tone">
                  <small>{{ item.label }}</small>
                  <b>{{ item.value }}</b>
                </span>
              </div>
            </div>
          </div>
        </section>

        <section ref="chatMessagesRef" class="chat-messages">
          <div v-if="!chatMessages.length" class="system-message">已载入当前设备上下文，可直接描述故障现象。</div>
          <article v-for="message in chatMessages" :key="message.id" :class="['chat-message', message.role]">
            <span class="chat-avatar">{{ message.role === 'user' ? '我' : 'AI' }}</span>
            <div>
              <small v-if="message.role === 'user'">{{ currentDevice.name }} / {{ currentDevice.model }}</small>
              <p>{{ message.content }}</p>
              <div v-if="message.references?.length || message.images?.length" class="reference-list">
                <button v-for="ref in message.references" :key="referenceKey(ref)" @click="openKnowledge(ref)">
                  <small>文本</small>{{ referenceLabel(ref) }}
                </button>
                <button v-for="image in message.images" :key="`image-${image.imageId}`" @click="openKnowledge(image)">
                  <small>图片</small>{{ imageLabel(image) }}
                </button>
              </div>
              <div v-if="message.role === 'assistant' && !message.content.startsWith('AI 问答接口调用失败')" class="message-actions">
                <button type="button" :disabled="feedbackSubmittingId === message.id" @click="submitAiFeedback(message)">
                  <el-icon><Finished /></el-icon>{{ feedbackSubmittingId === message.id ? '提交中' : '提交AI反馈' }}
                </button>
              </div>
            </div>
          </article>
          <div v-if="streaming" class="system-message">AI 正在整理检修建议<span class="typing-cursor">...</span></div>
        </section>

        <section id="chat-input-area" class="chat-input-area">
          <div v-if="selectedFiles.length" class="attachment-list">
            <span v-for="(file, index) in selectedFiles" :key="`${file.name}-${index}`">
              <el-icon><Paperclip /></el-icon>{{ file.name }}
              <button title="移除附件" @click="removeFile(index)">x</button>
            </span>
          </div>
          <textarea v-model="chatDraft" rows="3" placeholder="请输入设备问题、故障现象或检修需求..." @keydown.enter.exact.prevent="sendQuestion"></textarea>
          <div class="input-actions">
            <div>
              <input ref="fileInputRef" type="file" multiple accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.csv" @change="handleFiles" />
              <button class="square-button" title="选择附件" @click="fileInputRef?.click()"><el-icon><Paperclip /></el-icon></button>
              <button class="soft-button primary" @click="quoteCurrentOrder"><el-icon><Document /></el-icon>引用当前工单</button>
            </div>
            <button class="send-button" :disabled="sendDisabled" @click="sendQuestion"><el-icon><Promotion /></el-icon>发送</button>
          </div>
        </section>
      </aside>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import {
  ArrowLeft,
  ArrowRight,
  Bell,
  Box,
  ChatDotRound,
  Collection,
  Cpu,
  DataAnalysis,
  Delete,
  Document,
  Finished,
  House,
  Monitor,
  Paperclip,
  PieChart,
  Promotion,
  Refresh,
  Tickets,
  Tools,
  TrendCharts,
  View,
  WarningFilled
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import type { ChatImageEvidence, ChatReferenceEvidence } from '@/types'

type WorkbenchOrder = {
  id: string
  code: string
  title: string
  deviceName: string
  problemDesc: string
  submitTime: string
  status: string
  priority: string
  source: string
  backendId?: string
  device?: string
  fault?: string
  team?: string
  submittedAt?: string
  closedAt?: string
  hours?: number | null
  progress?: number
}

type WorkbenchDevice = {
  id: string
  model: string
  type: string
  level: string
  backendId?: string
  code?: string
  name: string
  area: string
  status: string
  health: number
  nextMaintenanceDays: number
  risk: string
}

type WorkbenchKnowledge = {
  id: string
  title: string
  device: string
  type: string
  status: string
  source?: string
  deviceType?: string
  citations?: number
}

type ChatMessage = {
  id: string
  role: 'user' | 'assistant'
  content: string
  questionText?: string
  conversationId?: string
  messageId?: string
  references?: ChatReferenceEvidence[]
  images?: ChatImageEvidence[]
}

const DEVICE_STORAGE_KEY = 'workbench-chat-device-id'
const DRAFT_STORAGE_KEY = 'workbench-chat-draft'
const CHAT_MESSAGES_STORAGE_KEY = 'workbench-chat-messages'
const WORKORDER_RETURN_KEY = 'workorder-detail-return'

const navItems = [
  { label: '首页', href: '/#/user', active: false, target: 'top' },
  { label: '工作台', href: '/#/user', active: true, target: 'top' },
  { label: '任务中心', href: '/#/user', active: false, target: 'current-workorder' },
  { label: 'AI知识库', href: '/#/user', active: false, target: 'chat-assistant' },
  { label: '设备台账', href: '/#/user', active: false, target: 'device-info' }
]

const focusTasks = [
  { time: '08:30', title: '1#循环水泵巡检更换', team: '机修班组' },
  { time: '10:00', title: '冷却塔风机维护保养', team: '电气班组' },
  { time: '13:30', title: '2#引风机联轴器对中', team: '机修班组' },
  { time: '15:30', title: '3#变压器油样取样', team: '试验班组' }
]

const quickLinks = [
  { label: '系统能力总览', desc: '了解平台核心能力', href: '/#/user', icon: Monitor, tone: 'blue', target: 'top' },
  { label: '数据报表中心', desc: '多维度统计分析报表', href: '/#/user', icon: TrendCharts, tone: 'indigo', target: 'top' },
  { label: '设备健康评估', desc: '设备健康趋势分析', href: '/#/user', icon: Cpu, tone: 'teal', target: 'device-info' },
  { label: '检修绩效看板', desc: '团队绩效/KPI', href: '/#/user', icon: DataAnalysis, tone: 'blue', target: 'current-workorder' }
]

const userName = computed(() => {
  const raw = localStorage.getItem('username') || ''
  return raw && raw !== 'worker' ? raw : '维修人员'
})
const userInitial = computed(() => userName.value.slice(0, 1) || '维')

const workOrders = ref<WorkbenchOrder[]>([])
const devices = ref<WorkbenchDevice[]>([])
const knowledgeItems = ref<WorkbenchKnowledge[]>([])
const selectedDeviceId = ref('')
const currentOrderIndex = ref(0)
const contextUpdatedAt = ref('未刷新')
const chatDraft = ref(localStorage.getItem(DRAFT_STORAGE_KEY) || '')
const chatMessages = ref<ChatMessage[]>(readChatMessages())
const selectedFiles = ref<File[]>([])
const streaming = ref(false)
const feedbackSubmittingId = ref('')
const fileInputRef = ref<HTMLInputElement>()
const chatMessagesRef = ref<HTMLElement>()
const trendChartRef = ref<HTMLElement>()
const pieChartRef = ref<HTMLElement>()
const barChartRef = ref<HTMLElement>()
let trendChart: echarts.ECharts | null = null
let pieChart: echarts.ECharts | null = null
let barChart: echarts.ECharts | null = null
let resizeHandler: (() => void) | null = null
let orderTicker: number | undefined

const pendingOrders = computed(() => {
  const rows = workOrders.value.filter((order) => ['待处理', '处理中', '待确认'].includes(String(order.status)))
  return rows.length ? rows : workOrders.value
})
const currentOrder = computed(() => pendingOrders.value[currentOrderIndex.value] || null)
const currentOrderCounter = computed(() => pendingOrders.value.length ? `${currentOrderIndex.value + 1}/${pendingOrders.value.length}` : '0/0')
const currentOrderTitle = computed(() => {
  const order = currentOrder.value
  if (!order) return '暂无待处理工单'
  return `${order.device || order.deviceName}：${order.fault || order.problemDesc || order.title}`
})
const currentOrderMeta = computed(() => {
  const order = currentOrder.value
  if (!order) return '员工提交工单后将在此处显示'
  return `${order.code || order.id} / ${order.priority} / ${order.team || '未分派'} / ${order.submittedAt || order.submitTime || '--'}`
})
const currentOrderProgress = computed(() => Number(currentOrder.value?.progress || progressByStatus(currentOrder.value?.status) || 0))

const processingOrders = computed(() => workOrders.value.filter((order) => String(order.status) === '处理中').length)
const confirmingOrders = computed(() => workOrders.value.filter((order) => String(order.status) === '待确认').length)
const todoPendingOrders = computed(() => workOrders.value.filter((order) => String(order.status) === '待处理').length)
const dueInspectionDevices = computed(() => devices.value.filter((device) => Number(device.nextMaintenanceDays) <= 15))
const alertDevices = computed(() => devices.value.filter((device) => Number(device.health) < 75 || ['异常', '待检修', '停用'].includes(device.status)))
const totalTodo = computed(() => todoItems.value.reduce((sum, item) => sum + item.count, 0))
const todoItems = computed(() => [
  { label: '待处理工单', desc: '需要尽快接单处理', count: todoPendingOrders.value, color: 'red' },
  { label: '待确认工单', desc: '等待复核闭环', count: confirmingOrders.value, color: 'blue' },
  { label: '设备告警', desc: '健康分低于阈值', count: alertDevices.value.length, color: 'orange' },
  { label: '待巡检设备', desc: '15 天内保养计划', count: dueInspectionDevices.value.length, color: 'teal' }
])
const metrics = computed(() => [
  { label: '我的待办', value: formatNumber(totalTodo.value), unit: '项', basis: `${todoPendingOrders.value} 单待处理 + ${confirmingOrders.value} 单待确认 + ${alertDevices.value.length} 条设备告警 + ${dueInspectionDevices.value.length} 台待巡检`, tone: 'blue', icon: Tickets },
  { label: '处理中工单', value: formatNumber(processingOrders.value), unit: '单', basis: `状态为“处理中”共 ${processingOrders.value}/${workOrders.value.length} 单`, tone: 'indigo', icon: Tools },
  { label: '待巡检设备', value: formatNumber(dueInspectionDevices.value.length), unit: '台', basis: `nextMaintenanceDays <= 15 共 ${dueInspectionDevices.value.length} 台`, tone: 'teal', icon: Finished },
  { label: '设备告警', value: formatNumber(alertDevices.value.length), unit: '条', basis: `健康分 < 75 共 ${alertDevices.value.length}/${devices.value.length} 台`, tone: 'orange', icon: WarningFilled }
])
const chartBasis = computed(() => `依据工单池 ${workOrders.value.length} 单，近7天聚合`)
const alertChartBasis = computed(() => `依据设备台账 ${devices.value.length} 台`)
const recommendedKnowledge = computed(() => [...knowledgeItems.value].slice(0, 5))
const warningOrders = computed(() => {
  const rows = workOrders.value.filter((order) => ['待处理', '处理中', '待确认'].includes(String(order.status))).slice(0, 5)
  return rows.length ? rows : workOrders.value.slice(0, 5)
})
const devicesForSelect = computed(() => devices.value.length ? devices.value : [emptyDevice()])
const currentDevice = computed(() => devicesForSelect.value.find((item) => item.id === selectedDeviceId.value) || devicesForSelect.value[0])
const deviceMeta = computed(() => [
  { label: '型号', value: currentDevice.value.model || '--', tone: 'plain' },
  { label: '状态', value: currentDevice.value.status || '--', tone: ['异常', '待检修', '停用'].includes(currentDevice.value.status) ? 'danger' : currentDevice.value.status === '待点检' ? 'warning' : 'success' },
  { label: '区域', value: currentDevice.value.area || '--', tone: 'plain' },
  { label: '风险', value: currentDevice.value.risk || '--', tone: currentDevice.value.risk === '高' ? 'danger' : currentDevice.value.risk === '中' ? 'warning' : 'success' }
])
const sendDisabled = computed(() => streaming.value || (!chatDraft.value.trim() && !selectedFiles.value.length))

watch(chatDraft, (value) => localStorage.setItem(DRAFT_STORAGE_KEY, value))
watch(chatMessages, (value) => localStorage.setItem(CHAT_MESSAGES_STORAGE_KEY, JSON.stringify(value.slice(-30))), { deep: true })
watch([workOrders, devices], () => {
  nextTick(() => renderCharts())
}, { deep: true })

onMounted(async () => {
  await loadWorkbenchData()
  restoreDeviceSelection()
  syncCurrentOrderDevice(false)
  refreshContext()
  renderCharts()
  resizeHandler = () => {
    trendChart?.resize()
    pieChart?.resize()
    barChart?.resize()
  }
  window.addEventListener('resize', resizeHandler)
  orderTicker = window.setInterval(() => switchCurrentOrder(1, false), 10000)
  scrollChatToBottom()
})

onBeforeUnmount(() => {
  if (resizeHandler) window.removeEventListener('resize', resizeHandler)
  if (orderTicker) window.clearInterval(orderTicker)
  trendChart?.dispose()
  pieChart?.dispose()
  barChart?.dispose()
})

async function loadWorkbenchData() {
  const [ordersResult, devicesResult, knowledgeResult] = await Promise.allSettled([
    api.getWorkOrders(),
    api.getDevices(),
    api.listKnowledge?.() ?? api.getKnowledgeList()
  ])
  if (ordersResult.status === 'fulfilled') workOrders.value = rows(ordersResult.value).map(normalizeOrder)
  if (devicesResult.status === 'fulfilled') devices.value = rows(devicesResult.value).map(normalizeDevice)
  if (knowledgeResult.status === 'fulfilled') knowledgeItems.value = rows(knowledgeResult.value).map(normalizeKnowledge)
}

function rows(value: unknown): Record<string, unknown>[] {
  if (Array.isArray(value)) return value.filter(isRecord)
  if (value && typeof value === 'object' && Array.isArray((value as { data?: unknown }).data)) {
    return (value as { data: unknown[] }).data.filter(isRecord)
  }
  return []
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return Boolean(value && typeof value === 'object')
}

function normalizeOrder(row: Record<string, unknown>): WorkbenchOrder {
  const status = normalizeStatus(row.status)
  return {
    id: text(row.id || row.backendId || row.code),
    code: text(row.code || row.workOrderNo || row.id),
    title: text(row.title || row.problemDesc || row.fault, '未填写故障描述'),
    deviceName: text(row.deviceName || row.device, '未关联设备'),
    problemDesc: text(row.problemDesc || row.fault || row.title, '未填写故障描述'),
    submitTime: text(row.submitTime || row.submittedAt || row.createdAt, '--'),
    status,
    priority: text(row.priority, '中'),
    source: text(row.source, '人工创建'),
    backendId: text(row.backendId || row.id),
    device: text(row.deviceName || row.device, '未关联设备'),
    fault: text(row.problemDesc || row.fault || row.title, '未填写故障描述'),
    team: text(row.contact || row.team, '未分派'),
    submittedAt: text(row.submitTime || row.submittedAt || row.createdAt, '--'),
    closedAt: text(row.finishTime || row.closedAt),
    hours: row.hours == null ? null : Number(row.hours),
    progress: Number(row.progress ?? progressByStatus(status))
  }
}

function normalizeDevice(row: Record<string, unknown>): WorkbenchDevice {
  const rawStatus = row.status
  const enabled = rawStatus === true || Number(rawStatus) === 1 || ['启用', '运行中', '正常'].includes(String(rawStatus))
  const status = text(row.statusText || (typeof rawStatus === 'string' && Number.isNaN(Number(rawStatus)) ? rawStatus : enabled ? '运行中' : '停用'), enabled ? '运行中' : '停用')
  const health = Number(row.health ?? row.healthScore ?? (enabled ? 100 : 0))
  return {
    id: text(row.deviceCode || row.code || row.id),
    backendId: text(row.id),
    code: text(row.deviceCode || row.code || row.id),
    name: text(row.deviceName || row.name || row.model, '未命名设备'),
    model: text(row.deviceModel || row.model, '--'),
    type: text(row.type || row.category, '设备'),
    area: text(row.area || row.manufacturer || row.location, '未分配'),
    status,
    level: text(row.level),
    health,
    nextMaintenanceDays: Number(row.nextMaintenanceDays ?? Number.POSITIVE_INFINITY),
    risk: text(row.risk || riskFromHealth(health), riskFromHealth(health))
  }
}

function normalizeKnowledge(row: Record<string, unknown>): WorkbenchKnowledge {
  return {
    id: text(row.id),
    title: text(row.title || row.name, '未命名知识条目'),
    device: text(row.device || row.deviceType || row.deviceModel, '通用'),
    type: text(row.fileType || row.type || row.sourceType, '知识文档'),
    status: text(row.reviewStatus || row.status),
    source: text(row.sourceType || row.libraryName, '知识库'),
    deviceType: text(row.deviceType || row.deviceModel || row.device, '通用'),
    citations: Number(row.citations || row.hit || 0)
  }
}

function normalizeStatus(value: unknown) {
  const status = text(value, '待处理')
  const aliases: Record<string, string> = {
    PENDING: '待处理',
    PROCESSING: '处理中',
    IN_PROGRESS: '处理中',
    CONFIRMING: '待确认',
    TO_CONFIRM: '待确认',
    CLOSED: '已关闭',
    COMPLETED: '已关闭',
    已完成: '已关闭'
  }
  return aliases[status] || status
}

function progressByStatus(status?: unknown) {
  const map: Record<string, number> = { 待处理: 20, 处理中: 55, 待确认: 90, 已关闭: 100 }
  return map[String(status || '')] || 0
}

function riskFromHealth(health: number) {
  if (health < 60) return '高'
  if (health < 75) return '中'
  return '低'
}

function text(value: unknown, fallback = '') {
  return value === undefined || value === null || value === '' ? fallback : String(value)
}

function formatNumber(value: number | string) {
  return Number(value || 0).toLocaleString('zh-CN')
}

function switchCurrentOrder(step: number, shouldSyncDevice = true) {
  if (!pendingOrders.value.length) return
  currentOrderIndex.value = (currentOrderIndex.value + step + pendingOrders.value.length) % pendingOrders.value.length
  if (shouldSyncDevice) syncCurrentOrderDevice(true)
}

function syncCurrentOrderDevice(shouldLocate: boolean) {
  const order = currentOrder.value
  if (!order) return
  const deviceName = order.device || order.deviceName || ''
  const matched = devices.value.find((item) => deviceName.includes(item.name) || item.name.includes(deviceName) || deviceName.includes(item.model))
  if (matched) selectedDeviceId.value = matched.id
  if (shouldLocate) scrollToChat()
}

function restoreDeviceSelection() {
  const stored = localStorage.getItem(DEVICE_STORAGE_KEY)
  if (stored && devicesForSelect.value.some((item) => item.id === stored)) {
    selectedDeviceId.value = stored
    return
  }
  selectedDeviceId.value = devicesForSelect.value[0]?.id || ''
}

function rememberDevice() {
  localStorage.setItem(DEVICE_STORAGE_KEY, selectedDeviceId.value)
  refreshContext()
}

function refreshContext() {
  contextUpdatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  localStorage.setItem(DEVICE_STORAGE_KEY, selectedDeviceId.value)
}

function viewCurrentDevice() {
  const device = currentDevice.value
  if (!device?.id) return
  window.location.href = `/device-detail.html?id=${encodeURIComponent(device.backendId || device.id)}&from=user`
}

function viewCurrentWorkOrder() {
  const order = currentOrder.value
  if (!order?.id) return
  sessionStorage.setItem(WORKORDER_RETURN_KEY, JSON.stringify({ url: '/#/user', hash: 'current-workorder', label: '返回工作台' }))
  window.location.href = `/workorder-detail.html?id=${encodeURIComponent(order.backendId || order.id)}&from=user`
}

function scrollToChat() {
  document.getElementById('chat-assistant')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
}

function scrollWorkbenchSection(target?: string) {
  if (!target || target === 'top') {
    document.querySelector('.dashboard-scroll')?.scrollTo({ top: 0, behavior: 'smooth' })
    return
  }
  document.getElementById(target)?.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

function quoteCurrentOrder() {
  const order = currentOrder.value
  if (!order) return
  chatDraft.value = `请根据当前工单：${order.device || order.deviceName}运行时出现${order.fault || order.problemDesc || order.title}，帮我分析可能原因并给出检修处理步骤。`
}

function handleFiles(event: Event) {
  const input = event.target as HTMLInputElement
  selectedFiles.value = [...selectedFiles.value, ...Array.from(input.files || [])]
  input.value = ''
}

function removeFile(index: number) {
  selectedFiles.value.splice(index, 1)
}

async function sendQuestion() {
  if (sendDisabled.value) return
  const question = chatDraft.value.trim() || `请结合附件：${selectedFiles.value.map((file) => file.name).join('、')}，分析当前设备故障。`
  chatMessages.value.push({ id: `user-${Date.now()}`, role: 'user', content: question })
  chatDraft.value = ''
  selectedFiles.value = []
  streaming.value = true
  scrollChatToBottom()
  try {
    const result = await api.sendChatMessage({
      message: buildQuestionWithContext(question),
      deviceId: currentDevice.value.backendId || currentDevice.value.id,
      deviceName: currentDevice.value.name,
      deviceModel: currentDevice.value.model
    })
    chatMessages.value.push({
      id: `assistant-${Date.now()}`,
      role: 'assistant',
      content: result.reply || 'AI 已返回证据，但未返回可展示的回答正文。请检查 /api/ai/chat 的 done 事件。',
      questionText: question,
      conversationId: result.conversationId,
      messageId: result.messageId,
      references: normalizeReferences(result.references),
      images: result.images || []
    })
  } catch (error) {
    const message = error instanceof Error ? error.message : 'AI 问答接口调用失败'
    chatMessages.value.push({
      id: `assistant-${Date.now()}`,
      role: 'assistant',
      content: `AI 问答接口调用失败，未生成本地替代回答。\n\n错误信息：${message}\n\n请先确认后端 /api/ai/chat、模型 Key、知识库检索和 SSE 返回状态。`
    })
    ElMessage.error(message)
  } finally {
    streaming.value = false
    scrollChatToBottom()
  }
}

function buildQuestionWithContext(question: string) {
  const device = currentDevice.value
  return `当前设备：${device.name}，型号 ${device.model}，区域 ${device.area}，状态 ${device.status}，风险等级 ${device.risk}。\n现场问题：${question}`
}

function normalizeReferences(refs: Array<string | ChatReferenceEvidence> = []) {
  const seen = new Set<string>()
  return refs
    .map((item) => typeof item === 'string' ? { title: item, content: item } : item)
    .filter((ref) => {
      const key = referenceKey(ref)
      if (seen.has(key)) return false
      seen.add(key)
      return true
    })
}

function referenceKey(ref: ChatReferenceEvidence) {
  return `${ref.evidenceType || 'TEXT'}:${ref.imageId || ref.chunkId || ref.documentId || ref.title || ref.content || 'ref'}`
}

function referenceLabel(ref: ChatReferenceEvidence) {
  const pageText = ref.pageNo || ref.sourceLocation?.pageNumber ? ` 第 ${ref.pageNo || ref.sourceLocation?.pageNumber} 页` : ''
  return `${ref.title || ref.sourceLocation?.fileName || ref.content || '知识库引用'}${pageText}`
}

function imageLabel(image: ChatImageEvidence) {
  const pageText = image.pageNo || image.sourceLocation?.pageNumber ? ` 第 ${image.pageNo || image.sourceLocation?.pageNumber} 页` : ''
  return `${image.title || image.sourceLocation?.fileName || `图片 ${image.imageId}`}${pageText}`
}

function sourceViewerParams(viewerUrl?: string) {
  if (!viewerUrl) return {} as Record<string, string>
  try {
    const parsed = new URL(viewerUrl, window.location.origin)
    return {
      documentId: parsed.searchParams.get('documentId') || parsed.searchParams.get('id') || '',
      page: parsed.searchParams.get('page') || '',
      chunkId: parsed.searchParams.get('chunkId') || '',
      imageId: parsed.searchParams.get('imageId') || '',
      anchor: parsed.searchParams.get('anchor') || ''
    }
  } catch {
    return {}
  }
}

function openKnowledge(ref: ChatReferenceEvidence | ChatImageEvidence) {
  const source = ref.sourceLocation
  const paramsFromUrl = sourceViewerParams(source?.viewerUrl)
  const docId = ('documentId' in ref ? ref.documentId : undefined) || source?.documentId || paramsFromUrl.documentId
  if (!docId) {
    if (source?.sourceUrl) window.location.href = source.sourceUrl
    return
  }
  const params = new URLSearchParams({ id: String(docId) })
  const page = ref.pageNo || source?.pageNumber || paramsFromUrl.page
  const chunkId = ('chunkId' in ref ? ref.chunkId : undefined) || source?.chunkId || paramsFromUrl.chunkId
  const imageId = ('imageId' in ref ? ref.imageId : undefined) || source?.imageId || paramsFromUrl.imageId
  const anchor = paramsFromUrl.anchor
  if (page) params.set('page', String(page))
  if (chunkId) params.set('chunkId', String(chunkId))
  if (imageId) params.set('imageId', String(imageId))
  if (anchor) params.set('anchor', anchor)
  params.set('from', 'user')
  window.location.href = `/knowledge-detail.html?${params.toString()}`
}

async function submitAiFeedback(message: ChatMessage) {
  if (feedbackSubmittingId.value || message.role !== 'assistant') return
  const questionText = message.questionText || latestUserQuestionBefore(message.id) || '用户通过工作台提交的AI反馈'
  feedbackSubmittingId.value = message.id
  try {
    await api.submitAiFeedback({
      conversationId: message.conversationId,
      messageId: message.messageId || message.id,
      deviceId: currentDevice.value.backendId || undefined,
      questionText,
      originalAnswer: message.content,
      correctedAnswer: `${message.content}\n\n现场反馈：请审核该回答的引用原文、图片证据和检修步骤是否准确，可沉淀为知识库经验。`,
      feedbackType: 'OTHER',
      severity: 'MEDIUM',
      tags: ['答辩演示', currentDevice.value.model || currentDevice.value.name].filter(Boolean),
      expectedSources: collectSourceLabels(message)
    })
    ElMessage.success('AI反馈已提交审核队列，可到管理员端“审核中心”处理')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : 'AI反馈提交失败')
  } finally {
    feedbackSubmittingId.value = ''
  }
}

function latestUserQuestionBefore(messageId: string) {
  const index = chatMessages.value.findIndex((item) => item.id === messageId)
  const rows = index >= 0 ? chatMessages.value.slice(0, index) : chatMessages.value
  return [...rows].reverse().find((item) => item.role === 'user')?.content
}

function collectSourceLabels(message: ChatMessage) {
  const textSources = (message.references || []).map(referenceLabel)
  const imageSources = (message.images || []).map(imageLabel)
  return [...textSources, ...imageSources].slice(0, 20)
}

function clearChat() {
  chatMessages.value = []
  localStorage.removeItem(CHAT_MESSAGES_STORAGE_KEY)
  localStorage.removeItem('aifix-chat-conversation-id')
}

function readChatMessages(): ChatMessage[] {
  try {
    const rows = JSON.parse(localStorage.getItem(CHAT_MESSAGES_STORAGE_KEY) || '[]')
    return Array.isArray(rows) ? rows : []
  } catch {
    return []
  }
}

async function scrollChatToBottom() {
  await nextTick()
  if (chatMessagesRef.value) chatMessagesRef.value.scrollTop = chatMessagesRef.value.scrollHeight
}

function statusClass(status: unknown) {
  const value = String(status)
  if (value === '待处理') return 'danger'
  if (value === '处理中') return 'info'
  if (value === '待确认') return 'warning'
  return 'success'
}

function emptyDevice(): WorkbenchDevice {
  return { id: '', model: '--', type: '设备', level: '--', name: '暂无可用设备', area: '--', status: '未登记', health: 0, nextMaintenanceDays: Number.POSITIVE_INFINITY, risk: '--' }
}

function renderCharts() {
  if (!trendChartRef.value || !pieChartRef.value || !barChartRef.value) return
  trendChart ||= echarts.init(trendChartRef.value)
  pieChart ||= echarts.init(pieChartRef.value)
  barChart ||= echarts.init(barChartRef.value)
  const trend = orderTrend()
  trendChart.setOption({
    grid: { left: 28, right: 8, top: 24, bottom: 22 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trend.days, axisLabel: { fontSize: 10 }, axisLine: { lineStyle: { color: '#dbe3ef' } } },
    yAxis: { type: 'value', minInterval: 1, axisLabel: { fontSize: 10 }, splitLine: { lineStyle: { color: '#edf2f7' } } },
    series: [
      { name: '新建工单', type: 'line', smooth: true, symbolSize: 6, data: trend.submitted, itemStyle: { color: '#3b82f6' } },
      { name: '关闭工单', type: 'line', smooth: true, symbolSize: 6, data: trend.closed, itemStyle: { color: '#10b981' } }
    ]
  })
  pieChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 10 } },
    series: [{ type: 'pie', radius: ['46%', '70%'], center: ['50%', '43%'], label: { fontSize: 10 }, data: statusDistribution() }]
  })
  const alerts = alertTypes()
  barChart.setOption({
    grid: { left: 28, right: 10, top: 30, bottom: 24 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: alerts.labels, axisLabel: { fontSize: 10 }, axisLine: { lineStyle: { color: '#dbe3ef' } } },
    yAxis: { type: 'value', minInterval: 1, axisLabel: { fontSize: 10 }, splitLine: { lineStyle: { color: '#edf2f7' } } },
    series: [{ type: 'bar', data: alerts.values, barWidth: 18, itemStyle: { color: '#3b82f6', borderRadius: [4, 4, 0, 0] } }]
  })
}

function orderTrend() {
  const days = Array.from(new Set(workOrders.value.map((order) => datePart(order.submittedAt || order.submitTime)).filter(Boolean))).sort().slice(-7)
  const effectiveDays = days.length ? days : [new Date().toISOString().slice(5, 10)]
  return {
    days: effectiveDays,
    submitted: effectiveDays.map((day) => workOrders.value.filter((order) => datePart(order.submittedAt || order.submitTime) === day).length),
    closed: effectiveDays.map((day) => workOrders.value.filter((order) => datePart(order.closedAt) === day).length)
  }
}

function statusDistribution() {
  const statuses = ['待处理', '处理中', '待确认', '已关闭']
  return statuses.map((name) => ({ name, value: workOrders.value.filter((order) => String(order.status) === name).length }))
}

function alertTypes() {
  const rules = [
    { name: '温升', test: /温升|发热|高温/ },
    { name: '振动', test: /振动|偏移|异响/ },
    { name: '电气', test: /电流|开关|配电|变频|报警|E03/ },
    { name: '泄漏', test: /泄漏|渗漏|压力|密封/ },
    { name: '润滑', test: /润滑|油/ }
  ]
  return {
    labels: rules.map((rule) => rule.name),
    values: rules.map((rule) => workOrders.value.filter((order) => rule.test.test(`${order.fault}${order.problemDesc}${order.title}${order.device}${order.deviceName}`)).length)
  }
}

function datePart(value?: unknown) {
  return text(value).slice(5, 10)
}
</script>

<style scoped>
.workbench-page {
  height: 100vh;
  overflow: hidden;
  background: #f0f2f5;
  color: #1f2937;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Microsoft YaHei", sans-serif;
}

.workbench-page * {
  box-sizing: border-box;
  letter-spacing: 0;
}

.workbench-topbar {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  background: #16428c;
  color: #fff;
  box-shadow: 0 8px 22px rgba(22, 66, 140, 0.18);
  position: relative;
  z-index: 10;
}

.brand,
.topbar-menu,
.topbar-actions,
.user-chip,
.assistant-title,
.assistant-actions,
.order-actions,
.input-actions,
.quick-links,
.quick-links a {
  display: flex;
  align-items: center;
}

.brand {
  gap: 12px;
  font-size: 20px;
  font-weight: 800;
}

.topbar-menu {
  gap: 4px;
  font-size: 14px;
  font-weight: 800;
}

.topbar-menu a {
  min-height: 36px;
  padding: 0 16px;
  display: inline-flex;
  align-items: center;
  color: #fff;
  text-decoration: none;
  border-radius: 8px;
  border-bottom: 2px solid transparent;
}

.topbar-menu a:hover {
  background: rgba(255, 255, 255, 0.1);
}

.topbar-menu a.active {
  background: rgba(255, 255, 255, 0.2);
  border-bottom-color: #fff;
}

.topbar-actions {
  gap: 20px;
}

button {
  font-family: inherit;
  cursor: pointer;
}

.icon-button {
  width: 34px;
  height: 34px;
  position: relative;
  display: grid;
  place-items: center;
  border: 0;
  background: transparent;
  color: #fff;
}

.icon-button span {
  position: absolute;
  top: 0;
  right: 0;
  width: 16px;
  height: 16px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  background: #ef4444;
  border: 2px solid #16428c;
  font-size: 10px;
  font-weight: 800;
}

.user-chip {
  gap: 10px;
  padding-left: 14px;
  border: 0;
  border-left: 1px solid rgba(255, 255, 255, 0.2);
  background: transparent;
  color: #fff;
  text-align: left;
}

.app-avatar,
.chat-avatar {
  width: 32px;
  height: 32px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  font-size: 14px;
  font-weight: 900;
  flex-shrink: 0;
}

.app-avatar {
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  border: 1px solid rgba(255, 255, 255, 0.28);
}

.user-chip strong,
.user-chip small {
  display: block;
}

.user-chip strong {
  font-size: 14px;
}

.user-chip small {
  margin-top: 2px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.7);
}

.workbench-main {
  height: calc(100vh - 56px);
  display: flex;
  overflow: hidden;
}

.dashboard-scroll {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  padding: 16px;
}

.hero-card,
.current-order,
.panel,
.quick-links {
  background: #fff;
  border: 1px solid #eef2f7;
  border-radius: 12px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.hero-card {
  position: relative;
  overflow: hidden;
  padding: 20px;
}

.hero-content,
.metric-grid {
  position: relative;
  z-index: 1;
}

.hero-card h1 {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #1f2937;
  font-size: 20px;
  line-height: 1.3;
}

.hero-card h1 span {
  color: #3b82f6;
}

.hero-card h1 em {
  color: #9ca3af;
  font-style: normal;
  font-weight: 400;
}

.hero-card p {
  margin: 6px 0 0;
  color: #6b7280;
  font-size: 14px;
}

.hero-image {
  position: absolute;
  inset: 0 0 0 auto;
  width: 33%;
  height: 100%;
  object-fit: cover;
  opacity: 0.18;
  pointer-events: none;
  mask-image: linear-gradient(90deg, transparent, #000);
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-top: 18px;
}

.metric-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 16px;
  border-radius: 8px;
  border: 1px solid;
}

.metric-card > div:last-child {
  min-width: 0;
  text-align: right;
}

.metric-icon {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  flex-shrink: 0;
}

.metric-card span,
.metric-card p,
.panel header small,
.meta-head small {
  color: #6b7280;
  font-size: 12px;
}

.metric-card > div > span {
  font-size: 14px;
  font-weight: 700;
}

.metric-card strong {
  display: block;
  margin-top: 4px;
  color: #1f2937;
  font-size: 24px;
  line-height: 1;
}

.metric-card small {
  font-size: 12px;
  color: #6b7280;
  font-weight: 400;
}

.metric-card p {
  margin: 7px 0 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.metric-card.blue { background: rgba(239, 246, 255, 0.8); border-color: #dbeafe; }
.metric-card.blue .metric-icon { background: #dbeafe; color: #3b82f6; }
.metric-card.indigo { background: rgba(238, 242, 255, 0.8); border-color: #e0e7ff; }
.metric-card.indigo .metric-icon { background: #e0e7ff; color: #6366f1; }
.metric-card.teal { background: rgba(240, 253, 250, 0.8); border-color: #ccfbf1; }
.metric-card.teal .metric-icon { background: #ccfbf1; color: #14b8a6; }
.metric-card.orange { background: rgba(fff7ed, 0.8); background: rgba(255, 247, 237, 0.8); border-color: #fed7aa; }
.metric-card.orange .metric-icon { background: #ffedd5; color: #f97316; }

.current-order {
  margin-top: 16px;
  padding: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-color: #dbeafe;
}

.order-slide {
  min-width: 0;
  flex: 1;
}

.order-kicker {
  display: flex;
  align-items: center;
  gap: 8px;
}

.order-kicker span {
  color: #2563eb;
  font-size: 12px;
  font-weight: 900;
}

.order-kicker b {
  border-radius: 999px;
  padding: 2px 8px;
  background: #eff6ff;
  color: #2563eb;
  border: 1px solid #dbeafe;
  font-size: 10px;
}

.current-order h2 {
  margin: 6px 0 0;
  color: #111827;
  font-size: 16px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.current-order p {
  margin: 5px 0 0;
  color: #6b7280;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.progress-track {
  height: 4px;
  margin-top: 10px;
  border-radius: 999px;
  background: #f3f4f6;
  overflow: hidden;
}

.progress-track div {
  height: 100%;
  border-radius: 999px;
  background: #3b82f6;
  transition: width 0.3s ease;
}

.order-actions {
  gap: 8px;
  flex-shrink: 0;
}

.square-button,
.soft-button,
.send-button,
.assistant-actions button {
  min-height: 36px;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  background: #fff;
  color: #4b5563;
  font-size: 12px;
  font-weight: 800;
  transition: 0.18s ease;
}

.square-button {
  width: 36px;
  display: inline-grid;
  place-items: center;
}

.soft-button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0 12px;
}

.soft-button:hover,
.square-button:hover,
.assistant-actions button:hover {
  border-color: #bfdbfe;
  color: #2563eb;
  background: #eff6ff;
}

.soft-button.primary {
  border-color: #dbeafe;
  background: #eff6ff;
  color: #1d4ed8;
}

.content-grid {
  display: grid;
  grid-template-columns: 3fr 5fr 4fr;
  gap: 16px;
  margin-top: 16px;
}

.column {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.panel {
  padding: 16px;
}

.panel.fill {
  flex: 1;
}

.panel header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.panel h3 {
  margin: 0;
  color: #1f2937;
  font-size: 14px;
}

.panel h3 b {
  display: inline-flex;
  min-width: 18px;
  height: 18px;
  align-items: center;
  justify-content: center;
  margin-left: 4px;
  padding: 0 5px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
}

.panel a,
.panel-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #3b82f6;
  text-decoration: none;
  font-size: 12px;
  font-weight: 700;
}

.todo-list,
.knowledge-list,
.alert-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.todo-list li {
  display: grid;
  grid-template-columns: 8px 1fr auto;
  align-items: center;
  gap: 10px;
  color: #4b5563;
}

.todo-list li > span {
  width: 8px;
  height: 8px;
  border-radius: 999px;
}

.todo-list .red { background: #ef4444; }
.todo-list .blue { background: #3b82f6; }
.todo-list .orange { background: #f97316; }
.todo-list .teal { background: #14b8a6; }

.todo-list strong,
.knowledge-list strong,
.alert-list strong {
  display: block;
  color: #374151;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.todo-list small,
.knowledge-list small {
  display: block;
  margin-top: 2px;
  color: #9ca3af;
  font-size: 11px;
}

.todo-list b {
  color: #111827;
  font-size: 13px;
}

.knowledge-list {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.timeline {
  position: relative;
  margin-left: 8px;
  padding: 8px 0 2px 14px;
  border-left: 2px solid #dbeafe;
}

.timeline div {
  min-height: 32px;
  position: relative;
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) auto;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
}

.timeline div:last-child {
  margin-bottom: 0;
}

.timeline span {
  position: absolute;
  left: -20px;
  top: 10px;
  width: 10px;
  height: 10px;
  border-radius: 999px;
  background: #3b82f6;
  border: 2px solid #fff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.12);
}

.timeline .muted span {
  background: #d1d5db;
}

.timeline b {
  color: #6b7280;
  font-size: 12px;
}

.timeline strong {
  color: #374151;
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.timeline em {
  color: #9ca3af;
  font-size: 12px;
  font-style: normal;
}

.panel-link {
  justify-content: center;
  width: 100%;
  margin-top: 12px;
}

.chart-panel {
  height: 220px;
  display: flex;
  flex-direction: column;
}

.chart-row {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 10px;
}

.chart-row > div {
  flex: 1;
  min-width: 0;
  position: relative;
}

.chart-row > i {
  width: 1px;
  margin: 8px 4px;
  background: #f3f4f6;
}

.chart-row span,
.chart-title {
  position: absolute;
  top: 0;
  left: 0;
  z-index: 1;
  color: #6b7280;
  font-size: 10px;
  font-style: normal;
}

.chart {
  width: 100%;
  height: 100%;
  padding-top: 16px;
}

.single-chart {
  position: relative;
}

.single-chart small {
  position: absolute;
  top: 16px;
  right: 16px;
  color: #9ca3af;
  font-size: 10px;
}

.alert-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  font-size: 12px;
}

.alert-list li {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
}

.alert-list span {
  color: #9ca3af;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.alert-list b {
  border-radius: 4px;
  padding: 2px 6px;
  font-size: 10px;
  font-weight: 800;
}

.alert-list b.danger { color: #ef4444; background: #fef2f2; border: 1px solid #fee2e2; }
.alert-list b.info { color: #3b82f6; background: #eff6ff; border: 1px solid #dbeafe; }
.alert-list b.warning { color: #d97706; background: #fffbeb; border: 1px solid #fde68a; }
.alert-list b.success { color: #16a34a; background: #f0fdf4; border: 1px solid #dcfce7; }

.quick-links {
  min-height: 84px;
  margin-top: 16px;
  padding: 16px;
  gap: 32px;
}

.quick-links > strong {
  color: #1f2937;
  font-size: 14px;
  flex-shrink: 0;
}

.quick-links a {
  flex: 1;
  min-width: 0;
  gap: 12px;
  color: inherit;
  text-decoration: none;
}

.quick-links a > span:first-child {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  font-size: 18px;
  flex-shrink: 0;
}

.quick-links .blue { color: #3b82f6; background: #eff6ff; }
.quick-links .indigo { color: #6366f1; background: #eef2ff; }
.quick-links .teal { color: #14b8a6; background: #f0fdfa; }

.quick-links b,
.quick-links small {
  display: block;
}

.quick-links b {
  color: #1f2937;
  font-size: 14px;
}

.quick-links small {
  margin-top: 2px;
  color: #9ca3af;
  font-size: 10px;
}

.chat-assistant {
  width: 52vw;
  min-width: 560px;
  max-width: 780px;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  background: #fff;
  border-left: 1px solid #e5e7eb;
  box-shadow: -6px 0 24px rgba(15, 23, 42, 0.06);
  z-index: 1;
}

.device-context {
  padding: 16px 20px;
  border-bottom: 1px solid #f3f4f6;
  background: #f8fafc;
}

.assistant-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.assistant-title {
  align-items: flex-start;
  gap: 12px;
}

.assistant-title > span {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: #2563eb;
  color: #fff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.12);
}

.assistant-title h2 {
  margin: 0;
  color: #111827;
  font-size: 18px;
}

.assistant-title p {
  margin: 5px 0 0;
  color: #6b7280;
  font-size: 12px;
}

.assistant-title b {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 2px;
  padding: 3px 8px;
  border-radius: 999px;
  border: 1px solid #bbf7d0;
  background: #f0fdf4;
  color: #15803d;
  font-size: 10px;
  white-space: nowrap;
}

.assistant-title b i {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: #22c55e;
}

.assistant-actions {
  flex-wrap: wrap;
  gap: 8px;
  justify-content: flex-end;
}

.assistant-actions button {
  min-height: 32px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0 10px;
  background: #fff;
}

.assistant-actions .blue {
  border-color: #dbeafe;
  background: #eff6ff;
  color: #1d4ed8;
}

.device-grid {
  display: grid;
  grid-template-columns: minmax(220px, 280px) 1fr;
  gap: 12px;
  align-items: end;
  margin-top: 16px;
}

.device-grid label > span,
.meta-head span {
  display: block;
  margin-bottom: 5px;
  color: #6b7280;
  font-size: 11px;
  font-weight: 900;
}

.device-grid select {
  width: 100%;
  height: 40px;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  background: #fff;
  padding: 0 12px;
  outline: none;
  color: #1f2937;
  font-size: 14px;
  font-weight: 700;
}

.device-grid select:focus {
  border-color: #3b82f6;
  box-shadow: 0 0 0 3px #dbeafe;
}

.meta-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.device-meta {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  font-size: 12px;
}

.device-meta span {
  min-width: 0;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  background: #fff;
  padding: 8px 10px;
  color: #4b5563;
}

.device-meta small,
.device-meta b {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.device-meta small {
  color: #9ca3af;
  font-size: 10px;
}

.device-meta b {
  margin-top: 2px;
  color: #1f2937;
}

.device-meta .success { color: #15803d; background: #f0fdf4; border-color: #bbf7d0; }
.device-meta .success b { color: #15803d; }
.device-meta .warning { color: #c2410c; background: #fff7ed; border-color: #fed7aa; }
.device-meta .warning b { color: #c2410c; }
.device-meta .danger { color: #b91c1c; background: #fef2f2; border-color: #fecaca; }
.device-meta .danger b { color: #b91c1c; }

.chat-messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px;
  background: linear-gradient(180deg, #f8faff 0%, #fff 100%);
}

.system-message {
  width: fit-content;
  max-width: 86%;
  margin: 0 auto 14px;
  padding: 6px 12px;
  border-radius: 999px;
  background: #eff6ff;
  color: #2563eb;
  border: 1px solid #dbeafe;
  font-size: 12px;
  font-weight: 700;
}

.chat-message {
  display: flex;
  gap: 10px;
  margin-bottom: 18px;
}

.chat-message.user {
  flex-direction: row-reverse;
}

.chat-avatar {
  background: #eff6ff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
}

.chat-message.user .chat-avatar {
  background: #2563eb;
  color: #fff;
  border-color: #2563eb;
}

.chat-message > div {
  max-width: min(82%, 620px);
}

.chat-message small {
  display: block;
  margin-bottom: 6px;
  color: #3b82f6;
  font-size: 11px;
  font-weight: 900;
}

.chat-message p {
  margin: 0;
  white-space: pre-wrap;
  border-radius: 12px;
  padding: 12px 14px;
  background: #fff;
  border: 1px solid #e5e7eb;
  color: #374151;
  line-height: 1.65;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
}

.chat-message.user p {
  background: #2563eb;
  color: #fff;
  border-color: #2563eb;
}

.reference-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.reference-list button {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  border: 1px solid #dbeafe;
  border-radius: 6px;
  background: #eff6ff;
  color: #1d4ed8;
  padding: 5px 8px;
  font-size: 11px;
  font-weight: 800;
}

.chat-input-area {
  padding: 16px;
  background: #fff;
  border-top: 1px solid #f3f4f6;
}

.attachment-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.attachment-list span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 220px;
  padding: 4px 8px;
  border-radius: 999px;
  border: 1px solid #dbeafe;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 700;
}

.attachment-list button {
  border: 0;
  background: transparent;
  color: #3b82f6;
  font-weight: 900;
}

.chat-input-area textarea {
  width: 100%;
  resize: none;
  border-radius: 12px;
  border: 1px solid #e5e7eb;
  background: #f9fafb;
  padding: 12px 14px;
  outline: none;
  color: #374151;
  font-size: 14px;
  line-height: 1.55;
}

.chat-input-area textarea:focus {
  border-color: #3b82f6;
  background: #fff;
  box-shadow: 0 0 0 3px #dbeafe;
}

.input-actions {
  justify-content: space-between;
  margin-top: 12px;
}

.input-actions > div {
  display: flex;
  gap: 8px;
}

.input-actions input {
  display: none;
}

.send-button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0 16px;
  border-color: #2563eb;
  background: #2563eb;
  color: #fff;
  font-size: 14px;
  box-shadow: 0 1px 2px rgba(37, 99, 235, 0.18);
}

.send-button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.typing-cursor {
  display: inline-block;
  animation: blink 0.8s steps(2, start) infinite;
}

@keyframes blink {
  50% { opacity: 0; }
}

@media (max-width: 1180px) {
  .workbench-main {
    flex-direction: column;
    overflow-y: auto;
  }

  .dashboard-scroll {
    overflow: visible;
  }

  .chat-assistant {
    width: 100%;
    min-width: 0;
    max-width: none;
    min-height: 760px;
    border-left: 0;
    border-top: 1px solid #e5e7eb;
  }
}

@media (max-width: 900px) {
  .workbench-topbar {
    height: auto;
    min-height: 56px;
    flex-wrap: wrap;
    gap: 10px;
    padding: 12px 16px;
  }

  .topbar-menu {
    order: 3;
    width: 100%;
    overflow-x: auto;
  }

  .metric-grid,
  .content-grid,
  .device-meta {
    grid-template-columns: 1fr;
  }

  .device-grid {
    grid-template-columns: 1fr;
  }

  .quick-links {
    flex-wrap: wrap;
    gap: 16px;
  }
}
</style>
