<template>
  <section class="workbench-workspace" aria-label="工作台内容区">
    <div class="workspace-tabbar" role="tablist" aria-label="工作台标签页">
      <div
        v-for="tab in tabs"
        :key="tab.id"
        class="workspace-tab"
        :class="{ 'is-active': activeTabId === tab.id }"
      >
        <button
          :id="`workspace-tab-${tab.id}`"
          class="workspace-tab-trigger"
          type="button"
          role="tab"
          :aria-selected="activeTabId === tab.id"
          :aria-controls="`workspace-panel-${tab.id}`"
          @click="activateTab(tab.id)"
        >
          <i :class="tabIcon(tab.kind)" aria-hidden="true"></i>
          <span class="workspace-tab-title">{{ tab.title }}</span>
        </button>
        <button
          v-if="tab.kind !== 'overview'"
          class="workspace-tab-close"
          type="button"
          :aria-label="`关闭${tab.title}`"
          title="关闭标签页"
          @click.stop="closeTab(tab.id)"
        >
          <i class="fa-solid fa-xmark" aria-hidden="true"></i>
        </button>
      </div>
    </div>

    <div class="workspace-tab-panel" :id="`workspace-panel-${activeTab.id}`" role="tabpanel" :aria-labelledby="`workspace-tab-${activeTab.id}`">
      <section v-show="activeTab.kind === 'overview'" class="workspace-overview">
        <header class="workspace-overview-header">
          <div>
            <p class="workspace-eyebrow">工作台</p>
            <h1>今日运维总览</h1>
          </div>
          <button class="workspace-refresh" type="button" :disabled="overviewLoading" @click="refreshOverview">
            <i class="fa-solid fa-rotate-right" aria-hidden="true"></i>
            {{ overviewLoading ? '同步中' : '刷新数据' }}
          </button>
        </header>

        <p v-if="overviewError" class="workspace-inline-error" role="alert">{{ overviewError }}</p>

        <div class="workspace-metrics" :aria-busy="overviewLoading">
          <button class="workspace-metric workspace-metric-todo" type="button" @click="openTaskFilter('todo')">
            <span class="workspace-metric-icon"><i class="fa-solid fa-list-check" aria-hidden="true"></i></span>
            <span>
              <span class="workspace-metric-label">我的待办</span>
              <strong>{{ todoCount }}</strong><em>项</em>
              <small>待处理、待确认与临近保养</small>
            </span>
          </button>
          <button class="workspace-metric workspace-metric-processing" type="button" @click="openTaskFilter('处理中')">
            <span class="workspace-metric-icon"><i class="fa-solid fa-screwdriver-wrench" aria-hidden="true"></i></span>
            <span>
              <span class="workspace-metric-label">处理中工单</span>
              <strong>{{ processingOrders.length }}</strong><em>单</em>
              <small>来自当前账号可处理工单</small>
            </span>
          </button>
          <button class="workspace-metric workspace-metric-maintenance" type="button" @click="openRoute('devices')">
            <span class="workspace-metric-icon"><i class="fa-solid fa-calendar-check" aria-hidden="true"></i></span>
            <span>
              <span class="workspace-metric-label">待巡检设备</span>
              <strong>{{ dueMaintenanceDevices.length }}</strong><em>台</em>
              <small>15 天内需保养的已登记设备</small>
            </span>
          </button>
        </div>

        <section id="current-workorder" class="workbench-current-order workspace-current-order">
          <div id="workOrderSlide" class="min-w-0 flex-1 transition-all duration-500 ease-out">
            <div class="flex items-center gap-2 mb-1">
              <div class="text-xs font-bold text-blue-600">待处理工单</div>
              <span id="workOrderCounter" class="rounded-full bg-blue-50 px-2 py-0.5 text-[10px] font-bold text-blue-600 border border-blue-100">{{ carouselOrders.length ? `${currentOrderIndex + 1}/${carouselOrders.length}` : '0/0' }}</span>
            </div>
            <h2 id="workOrderTitle" class="font-bold text-gray-900 truncate" :title="currentOrder ? orderTitle(currentOrder) : '暂无待处理工单'">{{ currentOrder ? orderTitle(currentOrder) : '暂无待处理工单' }}</h2>
            <p id="workOrderMeta" class="text-xs text-gray-500 mt-1 truncate" :title="currentOrderMeta">{{ currentOrderMeta }}</p>
            <div class="mt-2 h-1 rounded-full bg-gray-100 overflow-hidden">
              <div id="workOrderProgress" class="h-full rounded-full bg-blue-500 transition-all duration-500" :style="{ width: `${currentOrderProgress}%` }"></div>
            </div>
          </div>
          <div class="workbench-current-order-actions flex items-center gap-2 shrink-0">
            <button id="prevWorkOrderBtn" class="h-9 w-9 rounded-lg border border-gray-200 bg-white text-gray-500 hover:border-blue-200 hover:text-blue-600 disabled:opacity-40" type="button" title="上一条" :disabled="carouselOrders.length < 2" @click="shiftCurrentOrder(-1)"><i class="fa-solid fa-angle-left"></i></button>
            <button id="nextWorkOrderBtn" class="h-9 w-9 rounded-lg border border-gray-200 bg-white text-gray-500 hover:border-blue-200 hover:text-blue-600 disabled:opacity-40" type="button" title="下一条" :disabled="carouselOrders.length < 2" @click="shiftCurrentOrder(1)"><i class="fa-solid fa-angle-right"></i></button>
            <button id="viewWorkOrderBtn" class="rounded-lg border border-blue-100 bg-blue-50 px-3 py-2 text-xs font-bold text-blue-700 hover:bg-blue-100 disabled:opacity-40" type="button" :disabled="!currentOrder" @click="currentOrder && openWorkOrder(currentOrder)">去处理工单</button>
            <button id="locateChatBtn" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs font-bold text-gray-600 hover:border-blue-200 hover:text-blue-600 disabled:opacity-40" type="button" :disabled="!currentOrder" @click="focusCopilot">在 Chat 中处理此工单</button>
          </div>
        </section>

        <div class="workspace-overview-grid">
          <section class="workspace-card workspace-todo-card">
            <header class="workspace-card-header">
              <div>
                <h2>我的待办</h2>
              </div>
              <button type="button" class="workspace-link" @click="openTaskFilter('todo')">全部待办 <i class="fa-solid fa-arrow-right"></i></button>
            </header>
            <div v-if="overviewLoading" class="workspace-loading-lines"><span></span><span></span><span></span></div>
            <ul v-else-if="todoRows.length" class="workspace-list">
              <li v-for="item in todoRows" :key="item.key">
                <button type="button" @click="openTodo(item)">
                  <span class="workspace-list-leading" :class="`is-${item.tone}`"><i :class="item.icon" aria-hidden="true"></i></span>
                  <span class="workspace-list-copy"><strong>{{ item.label }}</strong><small>{{ item.meta }}</small></span>
                  <span class="workspace-count">{{ item.count }}</span>
                </button>
              </li>
            </ul>
            <p v-else class="workspace-empty">当前没有待办事项。</p>
          </section>

          <section class="workspace-card workspace-focus-card">
            <header class="workspace-card-header">
              <div>
                <h2>今日重点工单</h2>
              </div>
              <button type="button" class="workspace-link" @click="openTaskFilter('')">查看全部 <i class="fa-solid fa-arrow-right"></i></button>
            </header>
            <div v-if="overviewLoading" class="workspace-loading-lines"><span></span><span></span><span></span></div>
            <ol v-else-if="focusOrders.length" class="workspace-timeline">
              <li v-for="order in focusOrders" :key="orderIdentity(order)">
                <button type="button" @click="openWorkOrder(order)">
                  <time>{{ displayOrderTime(order) }}</time>
                  <span class="workspace-timeline-dot" aria-hidden="true"></span>
                  <span class="workspace-timeline-copy"><strong>{{ orderTitle(order) }}</strong><small>{{ rowText(order, ['assignedTeam', 'assigneeName', 'contact'], '待分派') }} · {{ rowText(order, ['status'], '待处理') }}</small></span>
                  <i class="fa-solid fa-chevron-right" aria-hidden="true"></i>
                </button>
              </li>
            </ol>
            <p v-else class="workspace-empty">暂无可显示的工单，创建或分派后会自动出现。</p>
          </section>

          <section class="workspace-card workspace-status-card">
            <header class="workspace-card-header">
              <div>
                <h2>处理状态</h2>
              </div>
              <button type="button" class="workspace-link" @click="openTaskFilter('')">查看工单 <i class="fa-solid fa-arrow-right"></i></button>
            </header>
            <div class="workspace-status-stack">
              <button v-for="status in statusRows" :key="status.label" type="button" @click="openTaskFilter(status.label)">
                <span>{{ status.label }}</span><strong>{{ status.count }}</strong>
              </button>
            </div>
          </section>

          <section class="workspace-card workspace-knowledge-card">
            <header class="workspace-card-header">
              <div>
                <h2>近期资料</h2>
              </div>
              <button type="button" class="workspace-link" @click="openRoute('knowledge')">全部资料 <i class="fa-solid fa-arrow-right"></i></button>
            </header>
            <div v-if="overviewLoading" class="workspace-loading-lines"><span></span><span></span><span></span></div>
            <ul v-else-if="recentKnowledge.length" class="workspace-document-list">
              <li v-for="document in recentKnowledge" :key="documentIdentity(document)">
                <button type="button" @click="openKnowledge(document)">
                  <i class="fa-solid fa-file-lines" aria-hidden="true"></i>
                  <span><strong>{{ documentTitle(document) }}</strong><small>{{ rowText(document, ['fileType', 'type', 'sourceType'], '知识文档') }}</small></span>
                  <i class="fa-solid fa-arrow-up-right-from-square" aria-hidden="true"></i>
                </button>
              </li>
            </ul>
            <p v-else class="workspace-empty">知识库暂无可直接预览的文档。</p>
          </section>
        </div>

        <section class="workspace-shortcuts" aria-label="常用入口">
          <button type="button" @click="openTaskFilter('')"><i class="fa-solid fa-clipboard-list"></i><span><strong>工作台任务</strong><small>筛选并处理工单</small></span></button>
          <button type="button" @click="openRoute('devices')"><i class="fa-solid fa-microchip"></i><span><strong>设备台账</strong><small>查看设备与保养计划</small></span></button>
          <button type="button" @click="openRoute('knowledge')"><i class="fa-solid fa-book-open"></i><span><strong>知识资料</strong><small>在左侧直接阅读原文</small></span></button>
        </section>
      </section>

      <section v-if="activeTab.kind !== 'overview'" class="workspace-detail" :class="{ 'is-viewer': activeTab.kind === 'knowledge', 'is-embed': activeTab.kind === 'workorder' && workOrderEmbedded }" :aria-busy="tabLoading">
        <header v-if="activeTab.kind !== 'knowledge' && !(activeTab.kind === 'workorder' && workOrderEmbedded)" class="workspace-detail-header">
          <div>
            <p class="workspace-eyebrow">{{ tabKindLabel(activeTab.kind) }}</p>
            <h1>{{ activeTab.title }}</h1>
          </div>
          <button class="workspace-refresh" type="button" :disabled="tabLoading" @click="reloadActiveTab">
            <i class="fa-solid fa-rotate-right" aria-hidden="true"></i>
            {{ tabLoading ? '加载中' : '刷新' }}
          </button>
        </header>

        <p v-if="tabError" class="workspace-inline-error" role="alert">{{ tabError }}</p>
        <div v-else-if="tabLoading" class="workspace-detail-loading"><i class="fa-solid fa-spinner fa-spin" aria-hidden="true"></i> 正在加载…</div>

        <template v-else-if="activeTab.kind === 'tasks'">
          <div class="workspace-task-toolbar">
            <div>
              <p class="workspace-eyebrow">工作台任务</p>
              <strong>{{ taskFilterLabel }}</strong>
              <small>显示 {{ filteredWorkOrders.length }} / {{ workOrders.length }} 条工单</small>
            </div>
            <label class="workspace-task-filter">
              <span>状态筛选</span>
              <select v-model="taskFilter" aria-label="工单状态筛选">
                <option v-for="option in taskFilterOptions" :key="option.value || 'all'" :value="option.value">{{ option.label }}</option>
              </select>
            </label>
          </div>
          <div class="workspace-table-wrap">
            <table class="workspace-table">
              <thead><tr><th>工单编号</th><th>设备与问题</th><th>状态</th><th>优先级</th><th>提交时间</th><th></th></tr></thead>
              <tbody>
                <tr v-for="order in filteredWorkOrders" :key="orderIdentity(order)">
                  <td class="workspace-code">{{ rowText(order, ['code', 'workOrderNo', 'id'], '—') }}</td>
                  <td><strong>{{ orderTitle(order) }}</strong><small>{{ rowText(order, ['deviceModel', 'type'], '') }}</small></td>
                  <td><span class="workspace-status" :class="statusClass(rowText(order, ['status'], '待处理'))">{{ rowText(order, ['status'], '待处理') }}</span></td>
                  <td>{{ rowText(order, ['priority'], '中') }}</td>
                  <td>{{ rowText(order, ['submitTime', 'createdAt'], '—') }}</td>
                  <td>
                    <div class="workspace-row-actions">
                      <button class="workspace-row-action" type="button" @click="openWorkOrder(order)">查看详情</button>
                      <button class="workspace-row-action workspace-row-action-ref" type="button" title="引用到工作台对话" @click="referenceOrder(order)">引用</button>
                    </div>
                  </td>
                </tr>
                <tr v-if="!filteredWorkOrders.length"><td colspan="6" class="workspace-table-empty">{{ workOrders.length ? '当前筛选条件下暂无工单。' : '暂无当前账号可查看的工单。' }}</td></tr>
              </tbody>
            </table>
          </div>
        </template>

        <template v-else-if="activeTab.kind === 'devices'">
          <div class="workspace-device-grid">
            <button v-for="device in devices" :key="deviceIdentity(device)" class="workspace-device-card" type="button" @click="openDevice(device)">
              <span class="workspace-device-card-icon"><i class="fa-solid fa-microchip" aria-hidden="true"></i></span>
              <span><strong>{{ rowText(device, ['deviceName', 'name', 'deviceCode', 'code'], '未命名设备') }}</strong><small>{{ rowText(device, ['deviceModel', 'model'], '型号待补充') }}</small></span>
              <span class="workspace-device-state">{{ rowText(device, ['runningStatus', 'statusText', 'status'], '运行中') }}</span>
            </button>
            <p v-if="!devices.length" class="workspace-empty">暂无已登记设备。</p>
          </div>
        </template>

        <template v-else-if="activeTab.kind === 'knowledge-list'">
          <div class="workspace-document-grid">
            <button v-for="document in knowledgeDocuments" :key="documentIdentity(document)" class="workspace-document-card" type="button" @click="openKnowledge(document)">
              <i class="fa-solid fa-file-pdf" aria-hidden="true"></i>
              <span><strong>{{ documentTitle(document) }}</strong><small>{{ rowText(document, ['fileName', 'fileType', 'sourceType'], '知识文档') }}</small></span>
              <i class="fa-solid fa-arrow-right" aria-hidden="true"></i>
            </button>
            <p v-if="!knowledgeDocuments.length" class="workspace-empty">暂无已入库资料。</p>
          </div>
        </template>

        <template v-else-if="activeTab.kind === 'workorder'">
          <section class="workspace-detail-embed">
            <header>
              <div>
                <p class="workspace-eyebrow">工单详情</p>
                <h2>{{ rowText(entityData, ['code', 'workOrderNo'], '') || activeTab.title }}</h2>
              </div>
              <div class="workspace-detail-embed-actions">
                <button class="workspace-document-open" type="button" title="刷新工单详情" @click="reloadEmbeddedWorkOrder">
                  <i class="fa-solid fa-rotate-right" aria-hidden="true"></i>刷新详情
                </button>
                <button class="workspace-document-open" type="button" title="返回工作台" @click="closeTab(activeTab.id)">
                  <i class="fa-solid fa-arrow-left" aria-hidden="true"></i>返回工作台
                </button>
              </div>
            </header>
            <iframe
              ref="detailFrame"
              class="workspace-detail-frame"
              :src="workOrderEmbedUrl"
              :title="`${activeTab.title}完整处理页面`"
            ></iframe>
          </section>
        </template>

        <template v-else-if="activeTab.kind === 'device'">
          <div v-if="entityData" class="workspace-entity-layout">
            <section class="workspace-entity-card">
              <div class="workspace-entity-title-row"><h2>{{ rowText(entityData, ['deviceName', 'name', 'deviceCode', 'code'], '设备详情') }}</h2><span class="workspace-status is-running">{{ rowText(entityData, ['runningStatus', 'statusText', 'status'], '运行中') }}</span></div>
              <dl class="workspace-detail-grid">
                <div><dt>设备编号</dt><dd>{{ rowText(entityData, ['deviceCode', 'code', 'id'], '—') }}</dd></div>
                <div><dt>设备型号</dt><dd>{{ rowText(entityData, ['deviceModel', 'model'], '—') }}</dd></div>
                <div><dt>所属区域</dt><dd>{{ rowText(entityData, ['area', 'region', 'manufacturer'], '—') }}</dd></div>
                <div><dt>使用部门</dt><dd>{{ rowText(entityData, ['useDepartment', 'department', 'dept'], '—') }}</dd></div>
                <div><dt>最近检修</dt><dd>{{ rowText(entityData, ['lastInspectionAt', 'lastRepair'], '—') }}</dd></div>
                <div><dt>下次保养</dt><dd>{{ rowText(entityData, ['nextMaintenanceDate', 'nextMaintenance'], '—') }}</dd></div>
              </dl>
              <div class="workspace-rich-detail"><h3>设备说明</h3><p>{{ rowText(entityData, ['description', 'remark'], '暂无补充说明。') }}</p></div>
            </section>
            <section class="workspace-related-card">
              <header><div><h2>相关工单</h2></div><button type="button" class="workspace-link" @click="openTaskFilter('')">全部工单 <i class="fa-solid fa-arrow-right"></i></button></header>
              <ul v-if="relatedOrders.length" class="workspace-document-list">
                <li v-for="order in relatedOrders" :key="orderIdentity(order)"><button type="button" @click="openWorkOrder(order)"><i class="fa-solid fa-clipboard-list"></i><span><strong>{{ orderTitle(order) }}</strong><small>{{ rowText(order, ['status'], '待处理') }}</small></span><i class="fa-solid fa-arrow-up-right-from-square"></i></button></li>
              </ul>
              <p v-else class="workspace-empty">当前没有关联工单。</p>
            </section>
          </div>
        </template>

        <template v-else-if="activeTab.kind === 'knowledge'">
          <section class="workspace-document-viewer">
            <header>
              <div>
                <h2>{{ rowText(documentViewer, ['title', 'fileName'], activeTab.title) }}</h2>
              </div>
              <div class="workspace-document-header-actions">
                <button class="workspace-document-open" type="button" :disabled="tabLoading" title="刷新当前文档" @click="reloadActiveTab"><i class="fa-solid fa-rotate-right" aria-hidden="true"></i>刷新</button>
                <button v-if="documentViewer" class="workspace-document-open" type="button" title="在新窗口打开原始文件" @click="openDocumentInNewTab">
                  <i class="fa-solid fa-arrow-up-right-from-square" aria-hidden="true"></i>新窗口打开原文件
                </button>
              </div>
            </header>
            <p v-if="documentPreviewUrl && documentPreviewMode === 'pdf'" class="workspace-preview-hint"><i class="fa-solid fa-circle-info" aria-hidden="true"></i> 若预览区域为空白，请点击右上角“新窗口打开原文件”。</p>
            <iframe v-if="documentPreviewUrl && documentPreviewMode === 'pdf'" class="workspace-pdf-frame" :src="documentPreviewUrl" :title="`${activeTab.title}原文预览`"></iframe>
            <pre v-else-if="documentPreviewMode === 'text'" class="workspace-text-preview">{{ documentPreviewText }}</pre>
            <div v-else class="workspace-preview-empty"><i class="fa-solid fa-file-circle-exclamation" aria-hidden="true"></i><p>{{ documentPreviewMessage || '该资料暂不支持在当前区域内预览。' }}</p></div>
          </section>
        </template>

        <template v-else-if="activeTab.kind === 'attachment'">
          <section v-if="entityData" class="workspace-entity-card workspace-attachment-card">
            <h2>{{ rowText(entityData, ['originalName', 'fileName', 'name'], activeTab.title) }}</h2>
            <dl class="workspace-detail-grid">
              <div><dt>附件编号</dt><dd>{{ rowText(entityData, ['id'], '—') }}</dd></div>
              <div><dt>文件类型</dt><dd>{{ rowText(entityData, ['contentType', 'fileType'], '—') }}</dd></div>
              <div><dt>上传时间</dt><dd>{{ rowText(entityData, ['createdAt', 'uploadTime'], '—') }}</dd></div>
              <div><dt>关联工单</dt><dd>{{ rowText(entityData, ['workOrderNo', 'workOrderId'], '—') }}</dd></div>
            </dl>
          </section>
        </template>
      </section>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { api } from '@/api/modules'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { normalizeWorkOrderRow, normalizeWorkOrderStatus, workOrderProgress } from '@/services/workOrderStatus'
import {
  AGENT_EVENT_BIND_WORK_ORDER,
  AGENT_EVENT_DRAFT_READY,
  AGENT_EVENT_APPLIED,
  AGENT_EVENT_FAILED,
  AGENT_EVENT_PROGRESS,
  AGENT_EVENT_STARTED,
  dispatchAgentEvent,
  isTrustedAgentMessage,
  parseAgentEventData,
  postAgentEventToFrame
} from '@/services/agentEvents'

type TabKind = 'overview' | 'tasks' | 'devices' | 'knowledge-list' | 'workorder' | 'device' | 'knowledge' | 'attachment'
type DataRow = Record<string, unknown>

type WorkspaceTab = {
  id: string
  kind: TabKind
  title: string
  entityId?: string
  subtitle?: string
  documentPage?: number
}

type TodoRow = {
  key: string
  label: string
  meta: string
  count: number
  tone: 'blue' | 'purple' | 'teal'
  icon: string
  route: string
}

const tabs = ref<WorkspaceTab[]>([
  { id: 'overview', kind: 'overview', title: '工作台', subtitle: '今日运维总览' }
])
const activeTabId = ref('overview')
const overviewLoading = ref(false)
const overviewError = ref('')
const tabLoading = ref(false)
const tabError = ref('')
const workOrders = ref<DataRow[]>([])
const devices = ref<DataRow[]>([])
const knowledgeDocuments = ref<DataRow[]>([])
const entityData = ref<DataRow | null>(null)
const relatedOrders = ref<DataRow[]>([])
const documentViewer = ref<DataRow | null>(null)
const documentPreviewUrl = ref('')
const documentPreviewMode = ref<'pdf' | 'text' | 'unavailable'>('unavailable')
const documentPreviewText = ref('')
const documentPreviewMessage = ref('')
const currentOrderIndex = ref(0)
const taskFilter = ref('')
const taskFilterOptions = [
  { value: '', label: '全部状态' },
  { value: 'todo', label: '待办工单（待处理 / 待确认）' },
  { value: 'pending', label: '待处理类（待分派 / 待接单 / 待处理）' },
  { value: '待分派', label: '待分派' },
  { value: '待接单', label: '待接单' },
  { value: '待处理', label: '待处理' },
  { value: '处理中', label: '处理中' },
  { value: '已暂停', label: '已暂停' },
  { value: '等待备件', label: '等待备件' },
  { value: 'confirming', label: '待确认类' },
  { value: '待确认', label: '待确认' },
  { value: '已完成', label: '已完成' },
  { value: '已关闭', label: '已关闭' }
]
const initialWorkOrderContextBound = ref(false)
const workOrderEmbedded = ref(false)
const workOrderEmbedUrl = ref('')
const detailFrame = ref<HTMLIFrameElement | null>(null)

const activeTab = computed(() => tabs.value.find((tab) => tab.id === activeTabId.value) || tabs.value[0])
const userName = computed(() => {
  const name = localStorage.getItem('username') || ''
  return !name || name === 'worker' ? '维修人员' : name
})

const activeOrders = computed(() => workOrders.value.filter((order) => !['已关闭', '已完成'].includes(rowText(order, ['status'], ''))))
const processingOrders = computed(() => workOrders.value.filter((order) => rowText(order, ['status'], '') === '处理中'))
const confirmingOrders = computed(() => workOrders.value.filter((order) => rowText(order, ['status'], '') === '待确认'))
const pendingOrders = computed(() => workOrders.value.filter((order) => ['待处理', '待分派', '待接单'].includes(rowText(order, ['status'], ''))))
const todoWorkOrders = computed(() => [...pendingOrders.value, ...confirmingOrders.value])
const dueMaintenanceDevices = computed(() => devices.value.filter((device) => maintenanceDays(device) <= 15))
const todoCount = computed(() => pendingOrders.value.length + confirmingOrders.value.length + dueMaintenanceDevices.value.length)
const todoRows = computed<TodoRow[]>(() => [
  { key: 'pending', label: '工单待处理', meta: '打开工单详情后可继续处理', count: pendingOrders.value.length, tone: 'blue', icon: 'fa-solid fa-file-lines', route: 'tasks' },
  { key: 'confirming', label: '处理结果待确认', meta: '等待管理员确认闭环', count: confirmingOrders.value.length, tone: 'purple', icon: 'fa-solid fa-clipboard-check', route: 'tasks' },
  { key: 'maintenance', label: '15 天内巡检保养', meta: '打开设备台账查看保养日期', count: dueMaintenanceDevices.value.length, tone: 'teal', icon: 'fa-regular fa-calendar-check', route: 'devices' }
])
const focusOrders = computed(() => [...activeOrders.value]
  .sort((left, right) => Date.parse(rowText(right, ['dueAt', 'submitTime', 'createdAt'], '')) - Date.parse(rowText(left, ['dueAt', 'submitTime', 'createdAt'], '')))
  .slice(0, 4))
const recentKnowledge = computed(() => [...knowledgeDocuments.value].slice(0, 5))
const statusRows = computed(() => ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已完成', '已关闭'].map((label) => ({
  label,
  count: workOrders.value.filter((order) => rowText(order, ['status'], '') === label).length
})))
const taskFilterLabel = computed(() => taskFilterOptions.find((option) => option.value === taskFilter.value)?.label || '全部状态')
const filteredWorkOrders = computed(() => {
  if (!taskFilter.value) return workOrders.value
  if (taskFilter.value === 'todo') return todoWorkOrders.value
  if (taskFilter.value === 'pending') return pendingOrders.value
  if (taskFilter.value === 'confirming') return confirmingOrders.value
  return workOrders.value.filter((order) => rowText(order, ['status'], '') === taskFilter.value)
})
const carouselOrders = computed(() => pendingOrders.value.length ? pendingOrders.value : activeOrders.value.length ? activeOrders.value : workOrders.value)
const currentOrder = computed(() => {
  if (!carouselOrders.value.length) return null
  const index = Math.min(currentOrderIndex.value, carouselOrders.value.length - 1)
  return carouselOrders.value[index] || null
})
const currentOrderMeta = computed(() => {
  if (!currentOrder.value) return '员工提交或分派工单后将在此处显示'
  return [
    rowText(currentOrder.value, ['code', 'workOrderNo', 'id'], ''),
    rowText(currentOrder.value, ['priority'], ''),
    rowText(currentOrder.value, ['assignedTeam', 'assigneeName', 'contact'], ''),
    rowText(currentOrder.value, ['submitTime', 'createdAt'], '')
  ].filter(Boolean).join(' / ')
})
const currentOrderProgress = computed(() => {
  if (!currentOrder.value) return 0
  const status = normalizeWorkOrderStatus(rowText(currentOrder.value, ['status'], ''), currentOrder.value.acceptedAt || currentOrder.value.accepted_at)
  return workOrderProgress(status, currentOrder.value.progress, currentOrder.value.acceptedAt || currentOrder.value.accepted_at)
})

function unwrap(value: unknown): unknown {
  if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data
  return value
}

function rows(value: unknown): DataRow[] {
  const unwrapped = unwrap(value)
  return Array.isArray(unwrapped) ? unwrapped.filter((item): item is DataRow => Boolean(item) && typeof item === 'object') : []
}

function asRow(value: unknown): DataRow | null {
  const unwrapped = unwrap(value)
  return unwrapped && typeof unwrapped === 'object' && !Array.isArray(unwrapped) ? unwrapped as DataRow : null
}

function rowText(row: DataRow | null | undefined, keys: string[], fallback = ''): string {
  if (!row) return fallback
  for (const key of keys) {
    const value = row[key]
    if (value !== undefined && value !== null && String(value).trim()) return String(value)
  }
  return fallback
}

function entityId(row: DataRow | null | undefined, keys: string[]): string {
  return rowText(row, keys, '')
}

/**
 * 工单详情接口同时接受数据库 ID 和业务工单号，但工作台内部事件必须优先
 * 使用数据库 ID。这样可以避免展示层把 code/id 互换后被错误路由到别的门户。
 */
function workOrderBackendId(order: DataRow | null | undefined): string {
  return entityId(order, ['backendId', 'id', 'workOrderId', 'workOrderNo', 'code'])
}

function orderIdentity(order: DataRow) {
  return entityId(order, ['id', 'workOrderNo', 'code']) || orderTitle(order)
}

function deviceIdentity(device: DataRow) {
  return entityId(device, ['id', 'deviceCode', 'code']) || rowText(device, ['deviceName', 'name'], '设备')
}

function documentIdentity(document: DataRow) {
  return entityId(document, ['id', 'documentId']) || documentTitle(document)
}

function orderTitle(order: DataRow | null | undefined) {
  const device = rowText(order, ['deviceName', 'device'], '')
  const problem = rowText(order, ['problemDesc', 'faultPhenomenon', 'fault', 'title'], '')
  return [device, problem].filter(Boolean).join('：') || rowText(order, ['title', 'code', 'workOrderNo'], '工单详情')
}

function documentTitle(document: DataRow | null | undefined) {
  return rowText(document, ['title', 'fileName', 'name'], '未命名知识资料')
}

function displayOrderTime(order: DataRow) {
  const value = rowText(order, ['dueAt', 'submitTime', 'createdAt'], '')
  const match = value.match(/(?:T|\s)(\d{2}:\d{2})/)
  return match?.[1] || value.slice(5, 10) || '待安排'
}

function maintenanceDays(device: DataRow) {
  const explicit = Number(device.nextMaintenanceDays)
  if (Number.isFinite(explicit)) return explicit
  const raw = rowText(device, ['nextMaintenance', 'nextMaintenanceDate', 'maintenanceDate'], '')
  const timestamp = Date.parse(raw.replace(' ', 'T'))
  if (!Number.isFinite(timestamp)) return Number.POSITIVE_INFINITY
  const start = new Date()
  start.setHours(0, 0, 0, 0)
  return Math.ceil((timestamp - start.getTime()) / 86_400_000)
}

function statusClass(status: string) {
  if (status === '处理中') return 'is-processing'
  if (status === '待确认') return 'is-confirming'
  if (status === '已关闭' || status === '已完成') return 'is-closed'
  if (status === '运行中') return 'is-running'
  return 'is-pending'
}

function tabIcon(kind: TabKind) {
  return {
    overview: 'fa-solid fa-gauge-high',
    tasks: 'fa-solid fa-clipboard-list',
    devices: 'fa-solid fa-microchip',
    'knowledge-list': 'fa-solid fa-book-open',
    workorder: 'fa-solid fa-file-lines',
    device: 'fa-solid fa-microchip',
    knowledge: 'fa-solid fa-file-pdf',
    attachment: 'fa-solid fa-paperclip'
  }[kind]
}

function tabKindLabel(kind: TabKind) {
  return {
    overview: '工作台',
    tasks: '工作台任务',
    devices: '设备台账',
    'knowledge-list': '知识资料',
    workorder: '工单详情',
    device: '设备详情',
    knowledge: '知识原文',
    attachment: '附件详情'
  }[kind]
}

async function loadOverview() {
  overviewLoading.value = true
  overviewError.value = ''
  const requests = await Promise.allSettled([
    api.listMyWorkOrders() as Promise<unknown>,
    api.listDevices() as Promise<unknown>,
    api.listKnowledge({ reviewStatus: 'APPROVED' }) as Promise<unknown>
  ])

  const [ordersResult, devicesResult, knowledgeResult] = requests
  if (ordersResult.status === 'fulfilled') workOrders.value = rows(ordersResult.value).map((row) => normalizeWorkOrderRow(row))
  if (devicesResult.status === 'fulfilled') devices.value = rows(devicesResult.value)
  if (knowledgeResult.status === 'fulfilled') knowledgeDocuments.value = rows(knowledgeResult.value)

  const failure = [ordersResult, devicesResult, knowledgeResult].find((result) => result.status === 'rejected')
  if (failure?.status === 'rejected') {
    overviewError.value = `部分数据暂时无法同步：${failure.reason instanceof Error ? failure.reason.message : '请稍后重试。'}`
  }
  overviewLoading.value = false
  bindInitialWorkOrderContext()
}

function refreshOverview() {
  void loadOverview().then(() => {
    if (activeTab.value.kind !== 'overview') void loadActiveTab()
  })
}

function activateTab(id: string) {
  activeTabId.value = id
}

function closeTab(id: string) {
  const index = tabs.value.findIndex((tab) => tab.id === id)
  if (index < 0 || tabs.value[index].kind === 'overview') return
  const wasActive = activeTabId.value === id
  tabs.value.splice(index, 1)
  if (wasActive) activeTabId.value = tabs.value[Math.max(0, index - 1)]?.id || 'overview'
}

function findOrOpenTab(kind: TabKind, title: string, entity?: string, subtitle?: string, documentPage?: number) {
  const id = entity ? `${kind}:${entity}` : kind
  const existing = tabs.value.find((tab) => tab.id === id)
  if (existing) {
    existing.title = title || existing.title
    if (subtitle) existing.subtitle = subtitle
    if (documentPage) existing.documentPage = documentPage
  } else {
    tabs.value.push({ id, kind, title, entityId: entity, subtitle, documentPage })
  }
  activeTabId.value = id
}

function openWorkOrder(order: DataRow) {
  const id = workOrderBackendId(order)
  if (!id) return
  findOrOpenTab('workorder', rowText(order, ['code', 'workOrderNo'], '工单详情'), id, orderTitle(order))
  openEmbeddedWorkOrder(order)
}

/** 工单列表“引用”按钮：把该工单引用到右侧工作台 Copilot 对话。 */
function referenceOrder(order: DataRow) {
  window.dispatchEvent(new CustomEvent('aifix:reference-work-order', {
    detail: { order },
    bubbles: true,
    cancelable: true
  }))
}

function shiftCurrentOrder(step: number) {
  const total = carouselOrders.value.length
  if (total < 2) return
  currentOrderIndex.value = (currentOrderIndex.value + step + total) % total
}

function focusCopilot() {
  if (currentOrder.value) dispatchBindWorkOrder(currentOrder.value)
  window.dispatchEvent(new CustomEvent('aifix:focus-copilot-input'))
}

function openDevice(device: DataRow) {
  const id = entityId(device, ['id', 'deviceCode', 'code'])
  if (id) findOrOpenTab('device', rowText(device, ['deviceName', 'name', 'deviceCode', 'code'], '设备详情'), id, rowText(device, ['deviceModel', 'model'], '设备台账详情'))
}

function openKnowledge(document: DataRow) {
  const id = entityId(document, ['id', 'documentId'])
  if (id) findOrOpenTab('knowledge', documentTitle(document), id, rowText(document, ['fileName', 'fileType'], '知识库原文'))
}

function matchesReference(row: DataRow, reference: string, keys: string[]) {
  return keys.some((key) => String(row[key] ?? '') === String(reference))
}

function findWorkOrderByReference(reference: string) {
  return workOrders.value.find((order) => matchesReference(order, reference, ['backendId', 'id', 'workOrderId', 'code', 'workOrderNo']))
}

function findDeviceByReference(reference: string) {
  return devices.value.find((device) => matchesReference(device, reference, ['id', 'deviceCode', 'code']))
}

async function resolveWorkOrderRoute(reference: string) {
  let order = findWorkOrderByReference(reference)
  if (!order) {
    try {
      const loadedOrders = rows(await (api.listMyWorkOrders() as Promise<unknown>))
      if (loadedOrders.length) workOrders.value = loadedOrders.map((row) => normalizeWorkOrderRow(row))
      order = findWorkOrderByReference(reference)
    } catch {
      // Keep the detail tab available below so a numeric route can still be loaded directly.
    }
  }
  if (order) {
    openWorkOrder(order)
    return
  }
  const fallback = { id: reference, code: reference }
  findOrOpenTab('workorder', `工单详情 ${reference}`, reference)
  openEmbeddedWorkOrder(fallback)
}

async function resolveDeviceRoute(reference: string) {
  let device = findDeviceByReference(reference)
  if (!device) {
    try {
      const loadedDevices = rows(await (api.listDevices() as Promise<unknown>))
      if (loadedDevices.length) devices.value = loadedDevices
      device = findDeviceByReference(reference)
    } catch {
      // Keep the detail tab available below so a numeric route can still be loaded directly.
    }
  }
  if (device) {
    openDevice(device)
    return
  }
  findOrOpenTab('device', `设备详情 ${reference}`, reference)
}

function openTodo(item: TodoRow) {
  if (item.key === 'maintenance' && dueMaintenanceDevices.value[0]) {
    openDevice(dueMaintenanceDevices.value[0])
    return
  }
  if (item.key === 'pending') {
    openTaskFilter('pending')
    return
  }
  if (item.key === 'confirming') {
    openTaskFilter('confirming')
    return
  }
  openRoute(item.route)
}

/** 打开工作台内的任务列表，并把入口语义对应到明确筛选条件。 */
function openTaskFilter(filter: string) {
  taskFilter.value = filter
  findOrOpenTab('tasks', '工作台任务')
}

function normalizeRoute(rawRoute: string): { kind: TabKind; id?: string; documentPage?: number } | null {
  const raw = decodeURIComponent(String(rawRoute || '')).trim()
  if (!raw) return null
  const direct = raw.replace(/^#\/?/, '').replace(/^\//, '')
  try {
    const url = new URL(raw, window.location.href)
    const documentId = url.searchParams.get('documentId') || ''
    const page = Number(url.searchParams.get('page') || '')
    const documentPage = Number.isFinite(page) && page > 0 ? page : undefined
    if (/\/knowledge\/viewer$/.test(url.pathname) && documentId) return { kind: 'knowledge', id: documentId, documentPage }
    const apiDocument = url.pathname.match(/\/api\/knowledge\/documents\/([^/]+)\/(?:file|viewer)$/)
    if (apiDocument) return { kind: 'knowledge', id: apiDocument[1], documentPage }
  } catch {
    // Continue with route aliases below.
  }
  const detail = direct.match(/^(workorders|devices|knowledge|attachments)\/([^?#]+)/i)
  if (detail && !(detail[1].toLowerCase() === 'knowledge' && detail[2].toLowerCase() === 'viewer')) {
    const kindByGroup: Record<string, TabKind> = { workorders: 'workorder', devices: 'device', knowledge: 'knowledge', attachments: 'attachment' }
    return { kind: kindByGroup[detail[1].toLowerCase()], id: detail[2] }
  }
  if (/^(tasks|任务中心\.html|user\/tasks)([?#]|$)/i.test(direct)) return { kind: 'tasks' }
  if (/^(devices|设备台账\.html|user\/devices)([?#]|$)/i.test(direct)) return { kind: 'devices' }
  if (/^(knowledge|ai知识库\.html|user\/knowledge)([?#]|$)/i.test(direct)) return { kind: 'knowledge-list' }
  if (/^(workbench|工作台\.html|user\/workbench)([?#]|$)/i.test(direct)) return { kind: 'overview' }

  try {
    const url = new URL(raw, window.location.href)
    const id = url.searchParams.get('id') || ''
    const page = Number(url.searchParams.get('page') || '')
    const documentPage = Number.isFinite(page) && page > 0 ? page : undefined
    if (/workorder-detail\.html|\/user\/workorder-detail/.test(url.pathname) && id) return { kind: 'workorder', id }
    if (/device-detail\.html|\/user\/device-detail/.test(url.pathname) && id) return { kind: 'device', id }
    if (/knowledge-detail\.html|\/user\/knowledge-detail/.test(url.pathname) && id) return { kind: 'knowledge', id, documentPage }
    if (/attachment-detail\.html|\/user\/attachment-detail/.test(url.pathname) && id) return { kind: 'attachment', id }
  } catch {
    return null
  }
  return null
}

function openRoute(rawRoute: string) {
  const route = normalizeRoute(rawRoute)
  if (!route) return false
  if (route.kind === 'overview') findOrOpenTab('overview', '工作台')
  if (route.kind === 'tasks') openTaskFilter('')
  if (route.kind === 'devices') findOrOpenTab('devices', '设备台账')
  if (route.kind === 'knowledge-list') findOrOpenTab('knowledge-list', '知识资料')
  if (route.kind === 'workorder' && route.id) void resolveWorkOrderRoute(route.id)
  if (route.kind === 'device' && route.id) void resolveDeviceRoute(route.id)
  if (route.kind === 'knowledge' && route.id) {
    const wasCurrent = activeTabId.value === `knowledge:${route.id}`
    findOrOpenTab('knowledge', `知识资料 ${route.id}`, route.id, undefined, route.documentPage)
    if (wasCurrent) void loadActiveTab()
  }
  if (route.kind === 'attachment' && route.id) findOrOpenTab('attachment', `附件 ${route.id}`, route.id)
  return true
}

/** 新窗口打开原始文件：带 Authorization token 重新拉取文件并以 blob URL 打开。 */
async function openDocumentInNewTab() {
  const id = activeTab.value.entityId
  if (!id) return
  const base = String(import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
  const token = localStorage.getItem('token') || ''
  try {
    const response = await fetch(`${base}/knowledge/documents/${encodeURIComponent(id)}/file`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    })
    if (!response.ok) throw new Error(`文档原文件读取失败：HTTP ${response.status}`)
    const blob = await response.blob()
    window.open(URL.createObjectURL(blob), '_blank')
  } catch (error) {
    tabError.value = error instanceof Error ? error.message : '打开原文件失败，请稍后重试。'
  }
}

async function loadDocumentPreview(id: string, viewer: DataRow | null, documentPage?: number) {
  if (documentPreviewUrl.value) URL.revokeObjectURL(documentPreviewUrl.value.split('#')[0])
  documentPreviewUrl.value = ''
  documentPreviewMode.value = 'unavailable'
  documentPreviewText.value = ''
  documentPreviewMessage.value = ''
  const base = String(import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
  const token = localStorage.getItem('token') || ''
  const response = await fetch(`${base}/knowledge/documents/${encodeURIComponent(id)}/file`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  if (!response.ok) throw new Error(`文档原文件读取失败：HTTP ${response.status}`)
  const contentType = response.headers.get('content-type') || ''
  const blob = await response.blob()
  if (contentType.toLowerCase().includes('application/pdf') && blob.size > 0) {
    const page = Number(documentPage || viewer?.defaultPageNumber || 1) || 1
    documentPreviewMode.value = 'pdf'
    documentPreviewUrl.value = `${URL.createObjectURL(blob)}#page=${page}&zoom=page-width`
    return
  }
  if (contentType.startsWith('text/')) {
    documentPreviewMode.value = 'text'
    documentPreviewText.value = await blob.text()
    return
  }
  documentPreviewMessage.value = blob.size === 0
    ? '原文件为空或暂时不可用，请刷新后重试。'
    : '该文件格式暂不支持内嵌阅读，可从知识资料页面获取原文件。'
}

/** 去处理/查看：在工作台容器内以 iframe 嵌入完整工单处理页面（不离开当前工作台）。 */
function openEmbeddedWorkOrder(order: DataRow) {
  const id = workOrderBackendId(order)
  if (!id) return
  entityData.value = order
  const conversationId = localStorage.getItem('aifix-chat-conversation-id') || ''
  const params = new URLSearchParams({ id: String(id), embedded: '1' })
  if (conversationId) params.set('conversationId', conversationId)
  workOrderEmbedUrl.value = `/user/workorder-detail?${params.toString()}`
  workOrderEmbedded.value = true
  dispatchBindWorkOrder(order)
}

function reloadEmbeddedWorkOrder() {
  try {
    detailFrame.value?.contentWindow?.location.reload()
  } catch {
    // 同源 iframe 失败时保留当前页面，不影响工作台状态。
  }
}

async function loadActiveTab() {
  const tab = activeTab.value
  if (tab.kind === 'overview') return
  // 工单标签页始终是直接挂载的详情页，不再请求/渲染摘要中间页。
  if (tab.kind === 'workorder') {
    tabLoading.value = false
    tabError.value = ''
    if (!workOrderEmbedUrl.value && tab.entityId) {
      openEmbeddedWorkOrder({ id: tab.entityId, code: tab.entityId })
    }
    return
  }
  tabLoading.value = true
  tabError.value = ''
  workOrderEmbedded.value = false
  workOrderEmbedUrl.value = ''
  entityData.value = null
  relatedOrders.value = []
  documentViewer.value = null
  documentPreviewMessage.value = ''
  try {
    if (!workOrders.value.length && !devices.value.length && !knowledgeDocuments.value.length) await loadOverview()
    if (tab.kind === 'tasks' || tab.kind === 'devices' || tab.kind === 'knowledge-list') return
    if (!tab.entityId) throw new Error('缺少需要打开的业务记录编号。')

    if (tab.kind === 'device') {
      try {
        entityData.value = asRow(await (api.getDeviceDetail(tab.entityId) as Promise<unknown>))
      } catch {
        entityData.value = devices.value.find((device) => deviceIdentity(device) === tab.entityId) || null
      }
      if (!entityData.value) throw new Error('未读取到设备详情。')
      tab.title = rowText(entityData.value, ['deviceName', 'name', 'deviceCode', 'code'], tab.title)
      tab.subtitle = rowText(entityData.value, ['deviceModel', 'model'], tab.subtitle || '设备台账详情')
      const targetId = entityId(entityData.value, ['id', 'deviceId', 'deviceCode', 'code'])
      const targetName = rowText(entityData.value, ['deviceName', 'name'], '')
      relatedOrders.value = workOrders.value.filter((order) => entityId(order, ['deviceId']) === targetId || rowText(order, ['deviceName', 'device'], '') === targetName).slice(0, 6)
      return
    }

    if (tab.kind === 'knowledge') {
      const viewer = asRow(await (api.getKnowledgeDocumentViewer(tab.entityId) as Promise<unknown>))
      documentViewer.value = viewer
      if (viewer) {
        tab.title = rowText(viewer, ['title', 'fileName'], tab.title)
        tab.subtitle = rowText(viewer, ['fileName', 'fileType'], tab.subtitle || '知识库原文')
      }
      await loadDocumentPreview(tab.entityId, viewer, tab.documentPage)
      return
    }

    if (tab.kind === 'attachment') {
      entityData.value = asRow(await (api.getAttachmentDetail(tab.entityId) as Promise<unknown>))
      if (!entityData.value) throw new Error('未读取到附件详情。')
      tab.title = rowText(entityData.value, ['originalName', 'fileName', 'name'], tab.title)
    }
  } catch (error) {
    tabError.value = error instanceof Error ? error.message : '读取业务数据失败，请稍后重试。'
  } finally {
    tabLoading.value = false
  }
}

function reloadActiveTab() {
  void loadActiveTab()
}

function handleWorkspaceRoute(event: Event) {
  const route = (event as CustomEvent<{ route?: string }>).detail?.route
  if (route && openRoute(route)) event.preventDefault()
}

/** 工作台容器内 iframe（如工单处理页）点击链接时，把路由交回工作台以标签页打开。 */
function handleEmbeddedRouteMessage(event: MessageEvent) {
  if (event.source === window || !isTrustedAgentMessage(event)) return
  const payload = event.data
  if (!payload || typeof payload !== 'object' || typeof (payload as { type?: string }).type !== 'string') return
  if ((payload as { type?: string }).type === 'aifix:open-workbench-route') {
    const route = (payload as { route?: unknown }).route
    if (typeof route === 'string' && route) openRoute(route)
    return
  }
  // 嵌入的工单详情页完成写操作后通知工作台刷新摘要与详情标签页。
  if ((payload as { type?: string }).type === 'aifix:work-order-updated') {
    void refreshOnWorkOrderUpdated((payload as { workOrderId?: unknown }).workOrderId)
    return
  }
  // 详情页 Agent 状态事件：转发为同窗口 CustomEvent，右侧 Chat 镜像但不重复启动 Agent。
  const parsed = parseAgentEventData(payload)
  if (parsed) {
    dispatchAgentEvent(parsed.type, parsed.payload)
  }
}

/** 工作台打开工单详情后，右侧 Chat 自动绑定当前 workOrderId（只绑定上下文，不自动发送消息）。 */
function dispatchBindWorkOrder(order: DataRow) {
  const backendId = String(order.backendId || entityId(order, ['id', 'workOrderId']) || '')
  if (!backendId) return
  // 统一以服务端数字 id 作为 workOrderId：详情页 URL id、Chat 草案事件、工作台标签页一致。
  window.dispatchEvent(new CustomEvent(AGENT_EVENT_BIND_WORK_ORDER, {
    detail: { order: { ...order, id: backendId, workOrderId: backendId } },
    bubbles: true,
    cancelable: true
  }))
}

/** 首次加载工作台时绑定当前首条待处理工单；轮播切换不静默改写 Chat 上下文。 */
function bindInitialWorkOrderContext() {
  if (initialWorkOrderContextBound.value || activeTab.value.kind !== 'overview') return
  const order = currentOrder.value
  if (!order) return
  dispatchBindWorkOrder(order)
  initialWorkOrderContextBound.value = true
}

function bindActiveWorkOrder() {
  if (activeTab.value.kind !== 'workorder') return
  const id = String(activeTab.value.entityId || '')
  if (!id) return
  const order = entityData.value && String(entityId(entityData.value, ['id', 'workOrderNo', 'code'])) === id
    ? entityData.value
    : findWorkOrderByReference(id)
  if (order) dispatchBindWorkOrder(order)
}

/** 把 Chat（父窗口）的 Agent 草案/状态事件转发给嵌入的详情页 iframe（接收方做来源校验）。 */
function handleAgentEventForward(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const parsed = parseAgentEventData(event.detail)
  if (!parsed || !parsed.payload.workOrderId) return
  if (activeTab.value.kind === 'workorder' && String(activeTab.value.entityId) === String(parsed.payload.workOrderId)) {
    postAgentEventToFrame(detailFrame.value, parsed.type, parsed.payload)
  }
}

/** 工单更新后的即时刷新：概览摘要 + 若当前标签页是该工单则重读详情（嵌入态 iframe 由详情页自身监听刷新，不重建 iframe）。 */
function refreshOnWorkOrderUpdated(rawId: unknown) {
  const workOrderId = rawId == null ? '' : String(rawId)
  if (activeTab.value.kind === 'overview') {
    void loadOverview()
    return
  }
  if (activeTab.value.kind === 'workorder' && workOrderId && String(activeTab.value.entityId) === workOrderId) {
    if (workOrderEmbedded.value) {
      void loadOverview()
      return
    }
    void loadActiveTab()
    return
  }
  void loadOverview()
}

function handleWorkOrderUpdatedEvent(event: Event) {
  const detail = (event as CustomEvent<{ workOrderId?: string }>).detail
  void refreshOnWorkOrderUpdated(detail?.workOrderId)
}

function handleLegacyDocumentLink(event: MouseEvent) {
  const target = event.target instanceof Element ? event.target.closest<HTMLElement>('.knowledge-title[data-url]') : null
  const route = target?.dataset.url || ''
  if (!route || !openRoute(route)) return
  event.preventDefault()
  event.stopImmediatePropagation()
}

watch(activeTabId, () => {
  void loadActiveTab()
})

watch([activeTabId, entityData], () => {
  bindActiveWorkOrder()
})

watch(carouselOrders, (orders) => {
  if (!orders.length || currentOrderIndex.value >= orders.length) currentOrderIndex.value = 0
})

onMounted(() => {
  window.addEventListener('aifix:open-workbench-tab', handleWorkspaceRoute)
  window.addEventListener('message', handleEmbeddedRouteMessage)
  window.addEventListener('aifix:work-order-updated', handleWorkOrderUpdatedEvent)
  window.addEventListener(AGENT_EVENT_STARTED, handleAgentEventForward)
  window.addEventListener(AGENT_EVENT_PROGRESS, handleAgentEventForward)
  window.addEventListener(AGENT_EVENT_DRAFT_READY, handleAgentEventForward)
  window.addEventListener(AGENT_EVENT_APPLIED, handleAgentEventForward)
  window.addEventListener(AGENT_EVENT_FAILED, handleAgentEventForward)
  document.addEventListener('click', handleLegacyDocumentLink, true)
  void loadOverview()
})

// 自动刷新只服务概览页：非 overview 标签（文档预览/工单详情/设备详情等）不做任何自动重载，
// 避免每 30s 重建 documentPreview blob URL 导致 PDF 闪烁、滚动位置丢失与详情页闪断。
useAutoRefresh(async () => {
  if (activeTab.value.kind === 'overview') await loadOverview()
})

onBeforeUnmount(() => {
  window.removeEventListener('aifix:open-workbench-tab', handleWorkspaceRoute)
  window.removeEventListener('message', handleEmbeddedRouteMessage)
  window.removeEventListener('aifix:work-order-updated', handleWorkOrderUpdatedEvent)
  window.removeEventListener(AGENT_EVENT_STARTED, handleAgentEventForward)
  window.removeEventListener(AGENT_EVENT_PROGRESS, handleAgentEventForward)
  window.removeEventListener(AGENT_EVENT_DRAFT_READY, handleAgentEventForward)
  window.removeEventListener(AGENT_EVENT_APPLIED, handleAgentEventForward)
  window.removeEventListener(AGENT_EVENT_FAILED, handleAgentEventForward)
  document.removeEventListener('click', handleLegacyDocumentLink, true)
  if (documentPreviewUrl.value) URL.revokeObjectURL(documentPreviewUrl.value.split('#')[0])
})
</script>

<style scoped>
.workbench-workspace { min-width: 0; }
.workspace-tabbar { position: sticky; top: 0; z-index: 20; display: flex; min-height: 48px; overflow-x: auto; border: 1px solid #dbe5f2; border-radius: 12px 12px 0 0; background: #eef3f9; box-shadow: 0 4px 14px rgba(24, 50, 86, .06); scrollbar-width: thin; }
.workspace-tab { display: flex; flex: 0 0 auto; align-items: stretch; border-right: 1px solid #dbe5f2; background: #eef3f9; }
.workspace-tab.is-active { background: #fff; box-shadow: inset 0 2px 0 #3578e5; }
.workspace-tab-trigger { display: inline-flex; max-width: 230px; align-items: center; gap: 8px; border: 0; background: transparent; padding: 0 12px 0 15px; color: #62718a; font-size: 13px; font-weight: 700; cursor: pointer; }
.workspace-tab.is-active .workspace-tab-trigger { color: #173d82; }
.workspace-tab-title { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.workspace-tab-close { width: 30px; border: 0; background: transparent; color: #91a0b6; cursor: pointer; }
.workspace-tab-close:hover { color: #b42318; background: #fff3f1; }
.workspace-tab-panel { min-height: calc(100vh - 136px); border: 1px solid #dbe5f2; border-top: 0; border-radius: 0 0 12px 12px; background: #fff; }
.workspace-overview, .workspace-detail { padding: 22px; }.workspace-detail.is-viewer, .workspace-detail.is-embed { display: flex; flex-direction: column; padding: 0; height: calc(100vh - 136px); }
.workspace-overview-header, .workspace-detail-header { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 18px; }
.workspace-eyebrow, .workspace-card-kicker { margin: 0 0 5px; color: #3977d8; font-size: 11px; font-weight: 800; letter-spacing: .05em; }
h1, h2, h3, p { margin-top: 0; }
.workspace-overview h1, .workspace-detail h1 { margin-bottom: 4px; color: #182b4d; font-size: 21px; font-weight: 800; }
.workspace-subtitle { margin-bottom: 0; color: #718096; font-size: 13px; line-height: 1.6; }
.workspace-refresh { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 7px; border: 1px solid #c8daf4; border-radius: 8px; background: #f7faff; padding: 8px 11px; color: #2965c5; font-size: 12px; font-weight: 700; cursor: pointer; }
.workspace-refresh:hover:not(:disabled) { background: #eaf2ff; }
.workspace-refresh:disabled { cursor: wait; opacity: .65; }
.workspace-inline-error { margin: -4px 0 16px; border: 1px solid #fed7d1; border-radius: 8px; background: #fff6f4; padding: 9px 12px; color: #b42318; font-size: 12px; }
.workspace-metrics { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; margin-bottom: 16px; }
.workspace-metric { display: flex; min-width: 0; align-items: center; gap: 12px; border: 1px solid #dce7f8; border-radius: 10px; background: #f8fbff; padding: 15px; text-align: left; cursor: pointer; transition: border-color .16s ease, background-color .16s ease; }
.workspace-metric:hover { border-color: #9fc1f4; background: #f2f7ff; }
.workspace-metric-processing { border-color: #e2ddfb; background: #faf9ff; }
.workspace-metric-maintenance { border-color: #cbece7; background: #f6fdfb; }
.workspace-metric-icon { display: inline-flex; width: 39px; height: 39px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 9px; background: #e1efff; color: #3675d7; font-size: 17px; }
.workspace-metric-processing .workspace-metric-icon { background: #ebe8ff; color: #6b61de; }
.workspace-metric-maintenance .workspace-metric-icon { background: #d9f7f1; color: #159887; }
.workspace-metric span > span, .workspace-metric strong, .workspace-metric em, .workspace-metric small { display: inline-block; }
.workspace-metric-label { display: block !important; margin-bottom: 3px; color: #697891; font-size: 12px; font-weight: 700; }
.workspace-metric strong { color: #20365f; font-size: 24px; line-height: 1; }
.workspace-metric em { margin-left: 4px; color: #7d8ba0; font-size: 11px; font-style: normal; }
.workspace-metric small { display: block !important; margin-top: 5px; color: #8794a8; font-size: 10px; white-space: nowrap; }
.workspace-current-order { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 16px; border: 1px solid #cfe0fa; border-radius: 10px; background: #fff; padding: 14px; box-shadow: 0 4px 14px rgba(27, 74, 143, .05); }
.workspace-overview-grid { display: grid; grid-template-columns: .9fr 1.25fr; gap: 14px; }
.workspace-card { min-width: 0; border: 1px solid #e3eaf4; border-radius: 10px; background: #fff; padding: 16px; }
.workspace-card-header, .workspace-related-card > header, .workspace-document-viewer > header { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; margin-bottom: 14px; }
.workspace-card h2, .workspace-related-card h2, .workspace-document-viewer h2 { margin-bottom: 0; color: #263956; font-size: 15px; font-weight: 800; }
.workspace-link, .workspace-row-action { border: 0; background: transparent; color: #3573d1; font-size: 12px; font-weight: 700; cursor: pointer; white-space: nowrap; }
.workspace-link:hover, .workspace-row-action:hover { color: #194c9d; text-decoration: underline; }
.workspace-row-actions { display: flex; align-items: center; gap: 8px; }
.workspace-row-action-ref { color: #1d7f4f; }
.workspace-row-action-ref:hover { color: #0f5c38; }
.workspace-list, .workspace-document-list, .workspace-timeline { margin: 0; padding: 0; list-style: none; }
.workspace-list li + li, .workspace-document-list li + li { border-top: 1px solid #edf1f7; }
.workspace-list button, .workspace-document-list button { display: flex; width: 100%; align-items: center; gap: 10px; border: 0; background: transparent; padding: 11px 0; text-align: left; cursor: pointer; }
.workspace-list button:hover strong, .workspace-document-list button:hover strong { color: #2965c5; }
.workspace-list-leading { display: inline-flex; width: 28px; height: 28px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 7px; background: #edf4ff; color: #3578df; font-size: 12px; }
.workspace-list-leading.is-purple { background: #f0edff; color: #7765d8; }
.workspace-list-leading.is-teal { background: #e3f8f4; color: #168c7e; }
.workspace-list-copy, .workspace-document-list span { min-width: 0; flex: 1; }
.workspace-list-copy strong, .workspace-document-list strong { display: block; overflow: hidden; color: #32445e; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
.workspace-list-copy small, .workspace-document-list small { display: block; overflow: hidden; margin-top: 3px; color: #909db0; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
.workspace-count { display: inline-flex; min-width: 21px; height: 21px; align-items: center; justify-content: center; border-radius: 999px; background: #eef2f8; color: #5e6e85; font-size: 11px; font-weight: 800; }
.workspace-focus-card { grid-column: 2; grid-row: span 2; }
.workspace-timeline { border-left: 1px solid #d9e6f9; }
.workspace-timeline li { position: relative; }
.workspace-timeline button { position: relative; display: grid; width: 100%; grid-template-columns: 49px minmax(0, 1fr) 14px; gap: 9px; align-items: center; border: 0; background: transparent; padding: 11px 4px 11px 13px; text-align: left; cursor: pointer; }
.workspace-timeline button:hover { background: #f8fbff; }
.workspace-timeline time { color: #728197; font-size: 11px; font-weight: 800; }
.workspace-timeline-dot { position: absolute; left: -5px; width: 9px; height: 9px; border: 2px solid #fff; border-radius: 999px; background: #4a87e8; box-shadow: 0 0 0 1px #bdd4f7; }
.workspace-timeline-copy { min-width: 0; }
.workspace-timeline-copy strong { display: block; overflow: hidden; color: #33445e; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
.workspace-timeline-copy small { display: block; overflow: hidden; margin-top: 3px; color: #92a0b1; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
.workspace-timeline button > i { color: #a8b5c6; font-size: 10px; }
.workspace-status-stack { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.workspace-status-stack button { display: flex; align-items: center; justify-content: space-between; border: 1px solid #e6edf7; border-radius: 8px; background: #fbfcff; padding: 10px; color: #697b94; font-size: 12px; cursor: pointer; }
.workspace-status-stack button:hover { border-color: #b8d0f4; background: #f4f8ff; }
.workspace-status-stack strong { color: #293b57; font-size: 17px; }
.workspace-document-list button > i:first-child { color: #ea5f55; font-size: 14px; }
.workspace-document-list button > i:last-child { color: #9aa9bb; font-size: 11px; }
.workspace-shortcuts { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; margin-top: 14px; }
.workspace-shortcuts button { display: flex; align-items: center; gap: 10px; border: 1px solid #e0e8f3; border-radius: 9px; background: #fff; padding: 12px; text-align: left; cursor: pointer; }
.workspace-shortcuts button:hover { border-color: #b6cfee; background: #f8fbff; }
.workspace-shortcuts > button > i { width: 30px; color: #397add; font-size: 17px; text-align: center; }
.workspace-shortcuts strong, .workspace-shortcuts small { display: block; }
.workspace-shortcuts strong { color: #354862; font-size: 12px; }.workspace-shortcuts small { margin-top: 3px; color: #96a2b3; font-size: 10px; }
.workspace-loading-lines { display: grid; gap: 10px; padding: 10px 0; }.workspace-loading-lines span { height: 33px; border-radius: 6px; background: linear-gradient(90deg, #f2f5fa 25%, #fafcff 50%, #f2f5fa 75%); background-size: 220% 100%; animation: workspaceShimmer 1.2s ease infinite; }
.workspace-empty, .workspace-detail-loading, .workspace-preview-empty { margin: 0; color: #8a99ad; font-size: 12px; line-height: 1.65; }
.workspace-detail-loading, .workspace-preview-empty { display: grid; min-height: 230px; place-items: center; align-content: center; gap: 12px; border: 1px dashed #cbd8e9; border-radius: 10px; background: #fbfdff; }
.workspace-detail-loading { display: flex; justify-content: center; }.workspace-preview-empty i { color: #b7c5d8; font-size: 30px; }.workspace-preview-empty p { margin-bottom: 0; }
.workspace-table-wrap { overflow-x: auto; border: 1px solid #e1eaf5; border-radius: 10px; }.workspace-table { width: 100%; min-width: 720px; border-collapse: collapse; }.workspace-table th { background: #f8faff; color: #71809a; font-size: 11px; font-weight: 800; text-align: left; }.workspace-table th, .workspace-table td { padding: 12px 14px; border-bottom: 1px solid #edf1f6; }.workspace-table td { color: #53647a; font-size: 12px; }.workspace-table td strong, .workspace-table td small { display: block; }.workspace-table td strong { color: #30425f; }.workspace-table td small { margin-top: 4px; color: #96a2b3; font-size: 11px; }.workspace-code { color: #788aa3 !important; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11px !important; }.workspace-table-empty { padding: 34px !important; color: #91a0b4 !important; text-align: center; }
.workspace-task-toolbar { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; margin-bottom: 12px; border: 1px solid #e1eaf5; border-radius: 10px; background: #f8fbff; padding: 12px 14px; }.workspace-task-toolbar .workspace-eyebrow { margin-bottom: 4px; }.workspace-task-toolbar strong { display: block; color: #2c4264; font-size: 13px; }.workspace-task-toolbar small { display: block; margin-top: 4px; color: #8d9aae; font-size: 11px; }.workspace-task-filter { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 8px; color: #71809a; font-size: 11px; font-weight: 700; }.workspace-task-filter select { max-width: 250px; border: 1px solid #cbd9ed; border-radius: 7px; background: #fff; padding: 7px 9px; color: #344862; font-size: 12px; outline: none; }.workspace-task-filter select:focus { border-color: #6b9de3; box-shadow: 0 0 0 3px rgba(61, 125, 218, .12); }
.workspace-status { display: inline-flex; border-radius: 999px; padding: 3px 8px; font-size: 11px; font-weight: 800; }.workspace-status.is-processing { background: #eaf2ff; color: #2566c7; }.workspace-status.is-confirming { background: #f0edff; color: #6a56c8; }.workspace-status.is-closed { background: #e8f8ef; color: #1d8c5b; }.workspace-status.is-pending { background: #fff5e8; color: #b46b16; }.workspace-status.is-running { background: #e6faf4; color: #118575; }
.workspace-device-grid, .workspace-document-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }.workspace-device-card, .workspace-document-card { display: flex; min-width: 0; align-items: center; gap: 11px; border: 1px solid #e0e8f2; border-radius: 10px; background: #fff; padding: 13px; text-align: left; cursor: pointer; }.workspace-device-card:hover, .workspace-document-card:hover { border-color: #a9c6ef; background: #f9fbff; }.workspace-device-card-icon { display: inline-flex; width: 34px; height: 34px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 8px; background: #e8f1ff; color: #3978d9; }.workspace-device-card > span:nth-child(2), .workspace-document-card > span { min-width: 0; flex: 1; }.workspace-device-card strong, .workspace-device-card small, .workspace-document-card strong, .workspace-document-card small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }.workspace-device-card strong, .workspace-document-card strong { color: #344762; font-size: 13px; }.workspace-device-card small, .workspace-document-card small { margin-top: 4px; color: #93a1b3; font-size: 11px; }.workspace-device-state { color: #168b7a; font-size: 11px; font-weight: 700; white-space: nowrap; }.workspace-document-card > i:first-child { color: #e85f56; font-size: 19px; }.workspace-document-card > i:last-child { color: #9aa9bc; font-size: 11px; }
.workspace-entity-layout { display: grid; grid-template-columns: minmax(0, 1.5fr) minmax(250px, .8fr); gap: 14px; }.workspace-entity-card, .workspace-related-card, .workspace-document-viewer { border: 1px solid #e0e8f2; border-radius: 10px; background: #fff; padding: 18px; }.workspace-entity-title-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 18px; }.workspace-entity-title-row h2 { margin: 0; color: #263954; font-size: 17px; line-height: 1.45; }.workspace-entity-title-actions { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 8px; }.workspace-entity-action { display: inline-flex; align-items: center; gap: 6px; border: 1px solid #c8daf4; border-radius: 8px; background: #f7faff; padding: 7px 11px; color: #2965c5; font-size: 12px; font-weight: 700; cursor: pointer; white-space: nowrap; }.workspace-entity-action:hover { background: #eaf2ff; }.workspace-detail-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 1px; margin: 0; overflow: hidden; border: 1px solid #e8eef6; border-radius: 9px; background: #e8eef6; }.workspace-detail-grid > div { min-width: 0; background: #fff; padding: 11px; }.workspace-detail-grid dt { margin-bottom: 5px; color: #92a0b3; font-size: 11px; }.workspace-detail-grid dd { overflow: hidden; margin: 0; color: #3d4f69; font-size: 12px; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }.workspace-rich-detail { margin-top: 15px; }.workspace-rich-detail h3 { margin-bottom: 6px; color: #61738b; font-size: 12px; }.workspace-rich-detail p { margin-bottom: 0; color: #465975; font-size: 13px; line-height: 1.75; white-space: pre-wrap; }.workspace-related-card > header { margin-bottom: 5px; }.workspace-document-viewer { display: flex; flex: 1 1 auto; min-height: 0; flex-direction: column; border: 0; border-radius: 0; padding: 0; overflow: hidden; }.workspace-document-viewer > header { align-items: center; margin: 0; border-bottom: 1px solid #e6edf5; padding: 15px 18px; }.workspace-document-viewer > header p { margin: 4px 0 0; color: #8b99aa; font-size: 11px; }.workspace-document-header-actions { display: flex; flex: 0 0 auto; align-items: center; gap: 8px; }.workspace-document-open { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 6px; border: 1px solid #c8daf4; border-radius: 8px; background: #f7faff; padding: 7px 10px; color: #2965c5; font-size: 12px; font-weight: 700; cursor: pointer; white-space: nowrap; }.workspace-document-open:hover:not(:disabled) { background: #eaf2ff; }.workspace-document-open:disabled { cursor: wait; opacity: .65; }.workspace-pdf-frame { display: block; width: 100%; flex: 1 1 auto; min-height: 0; border: 0; background: #5a6066; }.workspace-text-preview { flex: 1 1 auto; min-height: 0; overflow: auto; margin: 0; padding: 22px; background: #fbfcfe; color: #35465f; font: 13.5px/1.85 ui-monospace, SFMono-Regular, Menlo, monospace; white-space: pre-wrap; }.workspace-document-viewer .workspace-preview-empty { flex: 1 1 auto; min-height: 0; border: 0; border-radius: 0; }.workspace-detail-embed { display: flex; flex: 1 1 auto; min-height: 0; flex-direction: column; }.workspace-detail-embed > header { display: flex; flex: 0 0 auto; align-items: center; justify-content: space-between; gap: 10px; border-bottom: 1px solid #e6edf5; padding: 13px 18px; }.workspace-detail-embed h2 { margin: 0; color: #263954; font-size: 15px; font-weight: 800; }.workspace-detail-embed > header p { margin: 4px 0 0; color: #8b99aa; font-size: 11px; }.workspace-detail-frame { display: block; width: 100%; flex: 1 1 auto; min-height: 0; border: 0; background: #f8fafc; }
 .workspace-detail-embed-actions { display: flex; flex: 0 0 auto; align-items: center; gap: 8px; }
.workspace-preview-hint { display: flex; align-items: center; gap: 6px; flex: 0 0 auto; margin: 0; border-bottom: 1px solid #edf1f7; background: #fbfdff; padding: 7px 18px; color: #8391a5; font-size: 11px; }.workspace-preview-hint i { color: #5b8bdc; }
@keyframes workspaceShimmer { to { background-position: -220% 0; } }
@media (max-width: 1280px) { .workspace-overview-grid { grid-template-columns: 1fr 1fr; }.workspace-focus-card { grid-column: auto; grid-row: auto; }.workspace-entity-layout { grid-template-columns: 1fr; } }
@media (max-width: 900px) { .workspace-metrics, .workspace-overview-grid, .workspace-shortcuts, .workspace-device-grid, .workspace-document-grid { grid-template-columns: 1fr; }.workspace-current-order { align-items: stretch; flex-direction: column; }.workbench-current-order-actions { flex-wrap: wrap; }.workspace-card { min-height: auto; }.workspace-detail-grid { grid-template-columns: 1fr; }.workspace-pdf-frame, .workspace-text-preview, .workspace-detail-frame { min-height: 520px; height: 65vh; }.workspace-detail.is-viewer, .workspace-detail.is-embed { height: auto; }.workspace-overview, .workspace-detail { padding: 15px; } }
@media (max-width: 560px) { .workspace-overview-header, .workspace-detail-header { flex-direction: column; }.workspace-refresh { width: 100%; justify-content: center; }.workspace-tab-trigger { max-width: 165px; }.workspace-status-stack { grid-template-columns: 1fr; }.workspace-document-viewer > header { align-items: flex-start; flex-direction: column; }.workspace-document-meta { justify-content: flex-start; } }
</style>
