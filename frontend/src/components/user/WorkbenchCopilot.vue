<template>
  <aside id="chat-assistant" class="copilot-shell" aria-label="检修 Copilot">
    <header class="copilot-header">
      <div class="copilot-brand">
        <span class="copilot-brand-icon"><i class="fa-solid fa-sparkles" aria-hidden="true"></i></span>
        <div>
          <h2>检修 Copilot</h2>
          <p><span class="copilot-online-dot" aria-hidden="true"></span>{{ serviceStatus }}</p>
        </div>
      </div>
      <div class="copilot-header-actions">
        <button class="copilot-icon-button" type="button" title="新对话" aria-label="新对话" @click="startNewConversation">
          <i class="fa-solid fa-plus" aria-hidden="true"></i>
        </button>
        <button class="copilot-icon-button" type="button" title="历史对话记录" aria-label="打开历史对话记录" @click="openHistory">
          <i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i>
        </button>
      </div>
    </header>

    <div class="copilot-context-wrap">
      <div class="copilot-context-pill">
        <span class="copilot-context-label">上下文：</span>
        <i class="fa-solid fa-microchip" aria-hidden="true"></i>
        <select v-model="selectedDeviceId" aria-label="当前设备" @change="handleDeviceChange">
          <option v-for="(device, index) in devices" :key="`${deviceKey(device)}-${index}`" :value="deviceKey(device)">
            {{ deviceDisplayName(device) }}
          </option>
          <option v-if="!devices.length" value="">暂无可用设备</option>
        </select>
        <span class="copilot-context-divider" aria-hidden="true"></span>
        <button v-if="!referencedOrder" class="copilot-order-ref" type="button" title="从任务中心选择工单引用到当前对话" @click="openOrderHistory">
          <i class="fa-solid fa-file-invoice" aria-hidden="true"></i>引用工单
        </button>
        <button v-else class="copilot-order-chip" type="button" :title="orderCode(referencedOrder)" aria-label="打开引用工单" @click="openWorkOrder(referencedOrder)">
          <i class="fa-solid fa-file-invoice" aria-hidden="true"></i>工单：{{ shortOrderCode(referencedOrder) }}
          <span class="copilot-order-chip-remove" title="取消引用工单" aria-label="取消引用工单" @click.stop="referencedOrder = null"><i class="fa-solid fa-xmark" aria-hidden="true"></i></span>
        </button>
      </div>
    </div>

    <div ref="chatScroller" class="copilot-chat-stream" aria-live="polite">
      <section v-if="!messages.length" class="copilot-welcome" aria-label="欢迎">
        <div class="copilot-welcome-icon"><i class="fa-solid fa-wrench" aria-hidden="true"></i></div>
        <h3>{{ greeting }}，我是检修 Copilot</h3>
        <p v-if="!devices.length">暂无可用设备，请先在设备台账中登记设备。</p>
        <p v-else-if="!selectedDeviceId">请先选择设备，再开始对话：</p>
        <p v-else>已就绪，可结合{{ deviceModel }}的知识库与现场工单给出检修建议。</p>

        <div v-if="devices.length" class="copilot-welcome-device">
          <label for="copilot-welcome-device">当前设备</label>
          <select id="copilot-welcome-device" v-model="selectedDeviceId" aria-label="选择当前设备" @change="handleDeviceChange">
            <option v-for="(device, index) in devices" :key="`${deviceKey(device)}-${index}`" :value="deviceKey(device)">
              {{ deviceDisplayName(device) }}
            </option>
          </select>
        </div>

        <template v-if="selectedDeviceId">
          <div class="copilot-welcome-suggestions">
            <button v-for="suggestion in welcomeSuggestions" :key="suggestion" type="button" @click="sendQuestion(suggestion)">
              <i class="fa-solid fa-circle-question" aria-hidden="true"></i>{{ suggestion }}
            </button>
          </div>

          <div v-if="recommendedOrders.length" class="copilot-welcome-orders" aria-label="推荐工单">
            <button v-for="order in recommendedOrders" :key="orderCode(order)" type="button" :title="orderCode(order)" @click="useRecommendedOrder(order)">
              <i class="fa-solid fa-file-invoice" aria-hidden="true"></i>
              <span><strong>推荐工单：{{ shortOrderCode(order) }}</strong><small>{{ orderProblem(order) }}</small></span>
              <i class="fa-solid fa-arrow-up-right-from-square" aria-hidden="true"></i>
            </button>
          </div>
        </template>
      </section>

      <template v-for="message in messages" :key="message.id">
        <div v-if="message.role === 'system'" class="copilot-system-message">
          <i class="fa-solid fa-circle-info" aria-hidden="true"></i>{{ message.content }}
        </div>
        <section v-else-if="message.role === 'user'" class="copilot-user-turn">
          <span>我</span>
          <div>{{ message.content }}</div>
        </section>
        <section v-else class="copilot-assistant-turn">
          <div class="copilot-turn-label">
            <span><i class="fa-solid fa-sparkles" aria-hidden="true"></i></span>
            <strong>{{ message.loading ? (message.content ? '正在检索与分析' : LOADING_STAGES[loadingStageIndex]) : '检修建议' }}</strong>
          </div>
          <div class="copilot-bubble copilot-assistant-bubble">
            <div v-if="message.references?.length" class="copilot-source-strip" aria-label="回答引用资料">
              <button v-for="reference in message.references" :key="reference.id" type="button" @click="openReference(reference)">
                <i :class="reference.icon" aria-hidden="true"></i>
                <span><strong>{{ reference.title }}</strong><small>{{ reference.subtitle }}</small></span>
              </button>
            </div>
            <div v-if="message.loading && !message.content" class="copilot-thinking" aria-label="正在生成回答">
              <span></span><span></span><span></span>
            </div>
            <div v-else class="copilot-answer" v-html="renderMarkdown(message.content)"></div>
            <div v-if="!message.loading && message.content" class="copilot-answer-actions">
              <button type="button" @click="copyAnswer(message.content)"><i class="fa-regular fa-copy" aria-hidden="true"></i>复制</button>
              <button type="button" :disabled="Boolean(message.feedback)" :class="{ 'is-submitted': message.feedback === 'like' }" @click="submitLike(message)">
                <i class="fa-regular fa-thumbs-up" aria-hidden="true"></i>{{ message.feedback === 'like' ? '已反馈' : '有帮助' }}
              </button>
              <button type="button" :disabled="Boolean(message.feedback)" :class="{ 'is-submitted': message.feedback === 'dislike' }" @click="openDislikeDialog(message)">
                <i class="fa-regular fa-thumbs-down" aria-hidden="true"></i>{{ message.feedback === 'dislike' ? '已反馈' : '需改进' }}
              </button>
              <button v-if="focusOrder" type="button" @click="openWorkOrder(focusOrder)"><i class="fa-regular fa-file-lines" aria-hidden="true"></i>查看工单</button>
            </div>
          </div>
        </section>
      </template>

      <p v-if="chatError" class="copilot-error" role="alert"><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i>{{ chatError }}</p>
    </div>

    <footer class="copilot-composer">
      <div class="copilot-quick-actions">
        <button type="button" @click="openManual"><i class="fa-solid fa-book" aria-hidden="true"></i>调用手册</button>
        <button type="button" @click="openOrderHistory"><i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i>查历史工单</button>
      </div>

      <div v-if="attachments.length" class="copilot-attachments">
        <button v-for="attachment in attachments" :key="attachment.localId" type="button" :disabled="!attachment.backendId" @click="openAttachment(attachment)">
          <i :class="attachment.status === 'uploading' ? 'fa-solid fa-spinner fa-spin' : attachment.status === 'error' ? 'fa-solid fa-circle-exclamation' : 'fa-solid fa-paperclip'" aria-hidden="true"></i>
          <span>{{ attachment.name }}</span>
          <small>{{ attachment.status === 'uploading' ? '上传中' : attachment.status === 'error' ? '上传失败' : '已上传' }}</small>
        </button>
      </div>

      <p v-if="attachmentNotice" class="copilot-attachment-notice" role="note">
        <i class="fa-solid fa-circle-info" aria-hidden="true"></i>{{ attachmentNotice }}
      </p>

      <div class="copilot-input-shell" :class="{ 'has-error': Boolean(chatError) }">
        <textarea
          ref="chatInput"
          v-model="draft"
          rows="3"
          :disabled="streaming"
          placeholder="点击上方按钮反馈结果，或直接输入设备问题…"
          @keydown.enter.exact.prevent="sendMessage"
        ></textarea>
        <div class="copilot-input-actions">
          <div>
            <input ref="fileInput" class="copilot-file-input" type="file" multiple accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.csv" @change="selectFiles">
            <button class="copilot-attach-button" type="button" title="添加附件" aria-label="添加附件" :disabled="streaming" @click="fileInput?.click()">
              <i class="fa-solid fa-paperclip" aria-hidden="true"></i>
            </button>
          </div>
          <button class="copilot-send-button" type="button" :disabled="!canSend" title="发送" aria-label="发送消息" @click="sendMessage">
            <i :class="streaming ? 'fa-solid fa-square' : 'fa-solid fa-arrow-up'" aria-hidden="true"></i>
          </button>
        </div>
      </div>
    </footer>

    <Transition name="copilot-drawer">
      <section v-if="historyOpen" class="copilot-history" aria-label="历史对话">
        <header>
          <div><h3>会话历史记录</h3><p>优先从账号会话恢复，本地缓存用于离线兜底</p></div>
          <button type="button" aria-label="关闭历史对话" @click="historyOpen = false"><i class="fa-solid fa-xmark" aria-hidden="true"></i></button>
        </header>
        <div class="copilot-history-list">
          <button class="copilot-new-chat" type="button" @click="startNewConversation"><i class="fa-solid fa-plus" aria-hidden="true"></i>新建对话</button>
          <p v-if="!historyRecords.length" class="copilot-history-empty">发送消息后，会话会自动保存在这里。</p>
          <div v-for="record in historyRecords" :key="record.id" class="copilot-history-row">
            <button type="button" class="copilot-history-open" @click="restoreConversation(record)">
              <strong>{{ record.title }}</strong><small>{{ formatHistoryTime(record.savedAt) }}</small>
            </button>
            <div class="copilot-history-actions">
              <button type="button" title="重命名" aria-label="重命名会话" @click="renameConversation(record)"><i class="fa-solid fa-pen" aria-hidden="true"></i></button>
              <button type="button" title="删除" aria-label="删除会话" @click="deleteConversation(record)"><i class="fa-solid fa-trash" aria-hidden="true"></i></button>
            </div>
          </div>
        </div>
      </section>
    </Transition>

    <el-dialog v-model="dislikeOpen" title="反馈改进意见" width="420px" append-to-body>
      <div class="copilot-feedback-body">
        <p class="copilot-feedback-tip">该回答需要改进的地方（单选）：</p>
        <el-radio-group v-model="dislikeType" class="copilot-feedback-types">
          <el-radio v-for="option in FEEDBACK_CATEGORIES" :key="option.value" :value="option.value">{{ option.label }}</el-radio>
        </el-radio-group>
        <el-input
          v-model="dislikeCorrected"
          type="textarea"
          :rows="4"
          maxlength="2000"
          show-word-limit
          placeholder="可选：补充你认为正确的答案或说明"
        />
      </div>
      <template #footer>
        <el-button @click="dislikeOpen = false">取消</el-button>
        <el-button type="primary" :loading="dislikeSubmitting" @click="submitDislike">提交反馈</el-button>
      </template>
    </el-dialog>
  </aside>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/modules'
import { renderMarkdown } from '@/utils/markdown'
import type { AiFeedbackCategory, AiFeedbackSubmitRequest, ChatReferenceEvidence } from '@/types'

type DataRow = Record<string, unknown>
type MessageRole = 'user' | 'assistant' | 'system'

type CopilotReference = {
  id: string
  title: string
  subtitle: string
  route: string
  icon: string
}

type CopilotMessage = {
  id: string
  role: MessageRole
  content: string
  loading?: boolean
  references?: CopilotReference[]
  question?: string
  backendMessageId?: string
  feedback?: 'like' | 'dislike'
}

type HistoryRecord = {
  id: string
  title: string
  deviceId: string
  savedAt: number
  messages: CopilotMessage[]
}

type UploadedAttachment = {
  localId: string
  name: string
  status: 'uploading' | 'ready' | 'error'
  kind: 'image' | 'file'
  backendId?: string
  imageUrl?: string
}

const MESSAGE_STORAGE_KEY = 'aifix:workbench-copilot:messages'
const HISTORY_STORAGE_KEY = 'aifix:workbench-copilot:history'
const CONVERSATION_STORAGE_KEY = 'aifix-chat-conversation-id'
const DEVICE_STORAGE_KEY = 'workbench-chat-device-id'
const REFERENCED_ORDER_STORAGE_KEY = 'aifix:workbench-copilot:referenced-order'

const FEEDBACK_CATEGORIES: Array<{ value: AiFeedbackCategory; label: string }> = [
  { value: 'FACT_ERROR', label: '事实错误' },
  { value: 'SOURCE_ERROR', label: '来源错误' },
  { value: 'STEP_MISSING', label: '步骤缺失' },
  { value: 'SAFETY_RISK', label: '安全风险' },
  { value: 'FORMAT_ISSUE', label: '格式问题' },
  { value: 'RETRIEVAL_MISS', label: '检索遗漏' },
  { value: 'OTHER', label: '其他' }
]

const LOADING_STAGES = ['正在搜索设备台账…', '正在匹配历史工单…', '正在阅读维修手册…']
let loadingStageTimer: number | null = null
const loadingStageIndex = ref(0)

function startLoadingCarousel() {
  stopLoadingCarousel()
  loadingStageIndex.value = 0
  loadingStageTimer = window.setInterval(() => {
    loadingStageIndex.value = (loadingStageIndex.value + 1) % LOADING_STAGES.length
  }, 2000)
}

function stopLoadingCarousel() {
  if (loadingStageTimer !== null) {
    window.clearInterval(loadingStageTimer)
    loadingStageTimer = null
  }
}

const devices = ref<DataRow[]>([])
const workOrders = ref<DataRow[]>([])
const knowledgeDocuments = ref<DataRow[]>([])
const selectedDeviceId = ref(localStorage.getItem(DEVICE_STORAGE_KEY) || '')
const messages = ref<CopilotMessage[]>(readStoredMessages())
const historyRecords = ref<HistoryRecord[]>(readStoredHistory())
const conversationId = ref(localStorage.getItem(CONVERSATION_STORAGE_KEY) || '')
const draft = ref('')
const attachments = ref<UploadedAttachment[]>([])
const attachmentNotice = ref('')
const loadingContext = ref(false)
const contextError = ref('')
const chatError = ref('')
const streaming = ref(false)
const historyOpen = ref(false)
const referencedOrder = ref<DataRow | null>(readStoredReferencedOrder())
const chatScroller = ref<HTMLElement | null>(null)
const chatInput = ref<HTMLTextAreaElement | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const dislikeOpen = ref(false)
const dislikeTarget = ref<CopilotMessage | null>(null)
const dislikeType = ref<AiFeedbackCategory>('OTHER')
const dislikeCorrected = ref('')
const dislikeSubmitting = ref(false)
let abortController: AbortController | null = null

const currentDevice = computed(() => devices.value.find((device) => deviceKey(device) === selectedDeviceId.value) || devices.value[0] || null)
const deviceModel = computed(() => rowText(currentDevice.value, ['deviceModel', 'model', 'deviceCode', 'code'], '当前设备'))
const deviceName = computed(() => rowText(currentDevice.value, ['deviceName', 'name', 'deviceCode', 'code'], deviceModel.value))
const relatedOrders = computed(() => {
  const device = currentDevice.value
  if (!device) return workOrders.value
  const id = rowText(device, ['id', 'deviceId'], '')
  const name = deviceName.value
  return workOrders.value.filter((order) => {
    return (id && rowText(order, ['deviceId'], '') === id) || rowText(order, ['deviceName', 'device'], '') === name
  })
})
const focusOrder = computed(() => relatedOrders.value.find((order) => !isClosedOrder(order)) || relatedOrders.value[0] || workOrders.value.find((order) => !isClosedOrder(order)) || workOrders.value[0] || null)
const serviceStatus = computed(() => contextError.value ? '业务数据连接异常' : loadingContext.value ? '正在连接业务数据' : '模型服务在线')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 11) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 19) return '下午好'
  return '晚上好'
})
const relatedKnowledge = computed(() => {
  const keywords = [deviceModel.value, deviceName.value].filter((value) => value && value !== '当前设备')
  const matches = knowledgeDocuments.value.filter((document) => {
    const text = `${rowText(document, ['title', 'fileName'], '')} ${rowText(document, ['deviceModel', 'deviceType'], '')}`.toLowerCase()
    return keywords.some((keyword) => text.includes(keyword.toLowerCase()))
  })
  return (matches.length ? matches : knowledgeDocuments.value).slice(0, 2)
})
const BASE_WELCOME_QUESTIONS = [
  '如何更换火花塞？',
  '发动机安装有哪些步骤？'
]
const EXTRA_WELCOME_QUESTIONS = [
  '气门间隙标准值是多少？',
  '机油加注量是多少？'
]
const recommendedOrders = computed<DataRow[]>(() => {
  const candidates = relatedOrders.value.length ? relatedOrders.value : workOrders.value
  const active = candidates.filter((order) => !isClosedOrder(order))
  return (active.length ? active : candidates).slice(0, 2)
})
const welcomeSuggestions = computed(() => {
  // 有推荐工单时只保留两个问题位，其余换成推荐工单卡片。
  return recommendedOrders.value.length
    ? BASE_WELCOME_QUESTIONS
    : [...BASE_WELCOME_QUESTIONS, ...EXTRA_WELCOME_QUESTIONS]
})
// 有附件时必须全部上传完成（且成功）才能发送，避免携带半成品附件或与 uploading 竞态。
const canSend = computed(() => !streaming.value && (Boolean(draft.value.trim()) || (attachments.value.length > 0 && attachments.value.every((attachment) => attachment.status === 'ready'))))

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

function deviceKey(device: DataRow) {
  return rowText(device, ['id', 'deviceId', 'deviceCode', 'code'], deviceDisplayName(device))
}

function deviceDisplayName(device: DataRow) {
  const model = rowText(device, ['deviceModel', 'model', 'deviceCode', 'code'], '')
  const name = rowText(device, ['deviceName', 'name'], model || '未命名设备')
  return model && !name.includes(model) ? `${model} ${name}` : name
}

function orderProblem(order: DataRow | null | undefined) {
  return rowText(order, ['problemDesc', 'faultPhenomenon', 'fault', 'title'], '设备状态待核实')
}

function orderCode(order: DataRow | null | undefined) {
  return rowText(order, ['code', 'workOrderNo', 'id'], '当前工单')
}

/** 工单号过长时省略显示，例如 WO20260808225215A737DA4B -> WO2026…A737DA4B。 */
function shortOrderCode(order: DataRow | null | undefined) {
  const code = orderCode(order)
  if (code.length <= 12) return code
  return `${code.slice(0, 6)}…${code.slice(-6)}`
}

/** 任务中心工单列表“引用”按钮：把工单引用到当前对话。 */
function onReferenceWorkOrder(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const detail = event.detail
  const order = detail && typeof detail === 'object' && !Array.isArray(detail) ? (detail as { order?: DataRow }).order : undefined
  if (!order) return
  if (referencedOrder.value) {
    messages.value.push({
      id: createId('system'),
      role: 'system',
      content: `当前对话已引用工单 ${orderCode(referencedOrder.value)}，请先取消当前引用后再引用新工单。`
    })
    void scrollToBottom()
    return
  }
  referencedOrder.value = order
}

function isClosedOrder(order: DataRow) {
  return /已关闭|已完成|CLOSED|COMPLETED/i.test(rowText(order, ['status'], ''))
}

function documentReference(document: DataRow): CopilotReference {
  const id = rowText(document, ['id', 'documentId'], '')
  const title = rowText(document, ['title', 'fileName'], '知识资料')
  const type = rowText(document, ['fileType', 'sourceType'], '知识文档')
  return {
    id: `document:${id || title}`,
    title,
    subtitle: rowText(document, ['sectionTitle', 'fileName'], type),
    route: id ? `/knowledge/viewer?documentId=${encodeURIComponent(id)}` : 'knowledge',
    icon: type.toUpperCase().includes('PDF') ? 'fa-solid fa-file-pdf' : 'fa-solid fa-file-lines'
  }
}

function mapChatReference(reference: string | ChatReferenceEvidence, index: number): CopilotReference {
  if (typeof reference === 'string') {
    const matched = knowledgeDocuments.value.find((document) => rowText(document, ['title', 'fileName', 'id'], '') === reference)
    return matched ? documentReference(matched) : {
      id: `reference:${index}:${reference}`,
      title: reference,
      subtitle: '知识库引用',
      route: 'knowledge',
      icon: 'fa-solid fa-file-lines'
    }
  }
  const location = reference.sourceLocation
  const documentId = String(reference.documentId ?? location?.documentId ?? '')
  const page = reference.pageNo ?? location?.pageNumber
  const viewerUrl = location?.viewerUrl
  const route = viewerUrl || (documentId ? `/knowledge/viewer?documentId=${encodeURIComponent(documentId)}${page ? `&page=${page}` : ''}` : 'knowledge')
  return {
    id: `reference:${reference.chunkId ?? reference.imageId ?? documentId ?? index}`,
    title: reference.title || location?.fileName || `知识资料 ${index + 1}`,
    subtitle: location?.sectionTitle || (page ? `第 ${page} 页` : '知识库引用'),
    route,
    icon: reference.evidenceType === 'IMAGE' ? 'fa-solid fa-image' : 'fa-solid fa-file-lines'
  }
}

function dispatchWorkspaceRoute(route: string) {
  window.dispatchEvent(new CustomEvent('aifix:open-workbench-tab', {
    detail: { route },
    bubbles: true,
    cancelable: true
  }))
}

function openReference(reference: CopilotReference) {
  dispatchWorkspaceRoute(reference.route)
}

function openWorkOrder(order: DataRow) {
  dispatchWorkspaceRoute(`workorders/${encodeURIComponent(orderCode(order))}`)
}

function openManual() {
  const document = relatedKnowledge.value[0] || knowledgeDocuments.value[0]
  if (document) {
    openReference(documentReference(document))
    return
  }
  dispatchWorkspaceRoute('knowledge')
}

function openOrderHistory() {
  dispatchWorkspaceRoute('tasks')
}

function openAttachment(attachment: UploadedAttachment) {
  if (attachment.backendId) dispatchWorkspaceRoute(`attachments/${encodeURIComponent(attachment.backendId)}`)
}

function handleDeviceChange() {
  localStorage.setItem(DEVICE_STORAGE_KEY, selectedDeviceId.value)
  referencedOrder.value = null
  if (messages.value.length) {
    // 会话进行中切换设备：归档并清空当前会话，重新在该设备下开启对话，
    // 不再往对话里自动插入“已切换到…”消息。
    archiveCurrentConversation()
    messages.value = []
    conversationId.value = ''
    localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  }
  void nextTick(() => chatInput.value?.focus())
}

/** 欢迎界面的建议问题：直接填入并发送，与输入框发送走同一链路。 */
function sendQuestion(question: string) {
  if (streaming.value) return
  draft.value = question
  void sendMessage()
}

/** 点击推荐工单：自动选中工单所属设备并引用该工单，再在工作台打开。 */
function useRecommendedOrder(order: DataRow) {
  const deviceId = rowText(order, ['deviceId'], '')
  if (deviceId && devices.value.some((device) => deviceKey(device) === deviceId)) {
    selectedDeviceId.value = deviceId
    localStorage.setItem(DEVICE_STORAGE_KEY, deviceId)
  }
  referencedOrder.value = order
  openWorkOrder(order)
}

function setMessage(id: string, patch: Partial<CopilotMessage>) {
  const index = messages.value.findIndex((message) => message.id === id)
  if (index >= 0) messages.value[index] = { ...messages.value[index], ...patch }
}

function setMessageReferences(id: string, references: Array<string | ChatReferenceEvidence> | undefined) {
  // 空数组同样生效：done 无引用时必须清除旧引用（如 session 或历史会话残留）。
  if (!references?.length) {
    setMessage(id, { references: [] })
    return
  }
  setMessage(id, { references: references.map(mapChatReference) })
}

async function sendMessage() {
  if (streaming.value) {
    abortController?.abort()
    return
  }
  if (attachments.value.length && !attachments.value.every((attachment) => attachment.status === 'ready')) {
    chatError.value = attachments.value.some((attachment) => attachment.status === 'uploading')
      ? '附件仍在上传中，请等待上传完成后再发送。'
      : '部分附件上传失败，请重新添加后再发送。'
    return
  }
  if (!canSend.value) return
  const readyAttachments = attachments.value.filter((attachment) => attachment.status === 'ready')
  const question = draft.value.trim() || `请结合附件 ${readyAttachments.map((attachment) => attachment.name).join('、')} 分析当前设备问题。`
  if (!question) return

  chatError.value = ''
  attachmentNotice.value = ''
  messages.value.push({ id: createId('user'), role: 'user', content: question })
  const assistantId = createId('assistant')
  messages.value.push({ id: assistantId, role: 'assistant', content: '', loading: true, question })
  draft.value = ''
  streaming.value = true
  startLoadingCarousel()
  abortController = new AbortController()
  await scrollToBottom()

  try {
    const result = await api.streamChat({
      message: question,
      conversationId: conversationId.value || undefined,
      deviceId: rowText(currentDevice.value, ['id', 'deviceId'], '') || undefined,
      deviceName: deviceName.value,
      deviceModel: deviceModel.value,
      workOrderId: referencedOrder.value ? rowText(referencedOrder.value, ['id', 'workOrderId'], '') || undefined : undefined,
      imageUrls: readyAttachments
        .filter((attachment) => attachment.kind === 'image')
        .map((attachment) => attachment.imageUrl)
        .filter((url): url is string => Boolean(url))
    }, {
      signal: abortController.signal,
      onSession(session) {
        if (session.conversationId) {
          conversationId.value = session.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, session.conversationId)
        }
        if (session.messageId) setMessage(assistantId, { backendMessageId: session.messageId })
        setMessageReferences(assistantId, session.references)
      },
      onDelta(content) {
        // 首个内容到达后停止加载文案轮播，进入回答展示。
        stopLoadingCarousel()
        const current = messages.value.find((message) => message.id === assistantId)
        setMessage(assistantId, { content: `${current?.content || ''}${content}`, loading: true })
        void scrollToBottom()
      },
      onDone(event) {
        if (event.conversationId) {
          conversationId.value = event.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, event.conversationId)
        }
        if (event.messageId) setMessage(assistantId, { backendMessageId: event.messageId })
        if (event.answer) setMessage(assistantId, { content: event.answer })
        setMessageReferences(assistantId, event.references)
      }
    })
    const current = messages.value.find((message) => message.id === assistantId)
    // 请求完成时以最终返回的引用为准（modules.ts 中 done 已覆盖 session 引用），
    // 不得再次优先恢复旧引用；引用数量随实际使用证据变化。
    const finalReferences = result.references?.length
      ? result.references.map(mapChatReference)
      : current?.references?.length
        ? current.references
        : []
    setMessage(assistantId, {
      content: current?.content || result.reply || '已完成检索，但本轮未返回可展示的文本结果。',
      loading: false,
      references: finalReferences
    })
    if (result.conversationId) {
      conversationId.value = result.conversationId
      localStorage.setItem(CONVERSATION_STORAGE_KEY, result.conversationId)
    }
    if (result.messageId) setMessage(assistantId, { backendMessageId: result.messageId })
  } catch (error) {
    if ((error as Error)?.name === 'AbortError') {
      setMessage(assistantId, { content: '已停止生成。', loading: false })
    } else {
      const message = error instanceof Error ? error.message : '对话请求失败，请稍后重试。'
      chatError.value = message
      setMessage(assistantId, { content: `暂时无法完成分析：${message}`, loading: false })
    }
  } finally {
    streaming.value = false
    stopLoadingCarousel()
    abortController = null
    archiveCurrentConversation()
    void loadServerHistory()
    await scrollToBottom()
  }
}

/** 旧会话（部署前持久化）消息没有 question 字段，回退到对话中最近的用户提问。 */
function latestQuestionBefore(message: CopilotMessage): string {
  const index = messages.value.findIndex((item) => item.id === message.id)
  for (let cursor = index - 1; cursor >= 0; cursor -= 1) {
    const candidate = messages.value[cursor]
    if (candidate.role === 'user') return candidate.content
    if (candidate.question) return candidate.question
  }
  return ''
}

function feedbackPayload(message: CopilotMessage, correctedAnswer: string, feedbackType: AiFeedbackCategory): AiFeedbackSubmitRequest {
  const rawDeviceId = rowText(currentDevice.value, ['id', 'deviceId'], '')
  return {
    conversationId: conversationId.value || undefined,
    messageId: message.backendMessageId || undefined,
    deviceId: /^\d+$/.test(rawDeviceId) ? Number(rawDeviceId) : undefined,
    questionText: (message.question || latestQuestionBefore(message) || '用户通过工作台提交的AI反馈').slice(0, 1000),
    originalAnswer: message.content.slice(0, 5000),
    correctedAnswer: (correctedAnswer.trim() || message.content).slice(0, 5000),
    feedbackType,
    severity: 'MEDIUM',
    tags: [],
    expectedSources: []
  }
}

/** 点赞：直接提交，分类 OTHER、严重度 MEDIUM，修正答案兜底为原始回答。 */
async function submitLike(message: CopilotMessage) {
  if (message.feedback) return
  try {
    await api.submitAiFeedback(feedbackPayload(message, message.content, 'OTHER'))
    message.feedback = 'like'
    ElMessage.success('感谢反馈，已记录')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '反馈提交失败，请稍后重试')
  }
}

function openDislikeDialog(message: CopilotMessage) {
  dislikeTarget.value = message
  dislikeType.value = 'OTHER'
  dislikeCorrected.value = ''
  dislikeOpen.value = true
}

/** 点踩：弹窗收集分类与可选修正文本，修正答案为空时兜底为原始回答。 */
async function submitDislike() {
  const message = dislikeTarget.value
  if (!message || dislikeSubmitting.value) return
  dislikeSubmitting.value = true
  try {
    await api.submitAiFeedback(feedbackPayload(message, dislikeCorrected.value, dislikeType.value))
    message.feedback = 'dislike'
    dislikeOpen.value = false
    ElMessage.success('感谢反馈，已记录')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '反馈提交失败，请稍后重试')
  } finally {
    dislikeSubmitting.value = false
  }
}

function isImageFile(file: File) {
  return /^image\//i.test(file.type) || /\.(png|jpe?g|gif|webp|bmp|svg|heic|avif|tiff?)$/i.test(file.name)
}

function attachmentImageUrl(record: DataRow | null): string | undefined {
  const url = rowText(record, ['url', 'fileUrl'], '')
  if (!url || !/^(https?:|data:)/i.test(url)) {
    try {
      return url ? new URL(url, window.location.origin).href : undefined
    } catch {
      return undefined
    }
  }
  return url
}

async function selectFiles(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = Array.from(input.files || [])
  input.value = ''
  attachmentNotice.value = ''
  for (const file of selected) {
    const attachment: UploadedAttachment = { localId: createId('attachment'), name: file.name, status: 'uploading', kind: isImageFile(file) ? 'image' : 'file' }
    if (attachment.kind === 'file') {
      attachmentNotice.value = '文档附件暂不支持对话分析，仅图片附件会随消息发送。'
    }
    attachments.value.push(attachment)
    try {
      const form = new FormData()
      form.append('file', file)
      const record = asRow(await (api.uploadAttachment(form) as Promise<unknown>))
      const backendId = rowText(record, ['id', 'attachmentId', 'fileId'], '')
      const index = attachments.value.findIndex((item) => item.localId === attachment.localId)
      if (index >= 0) attachments.value[index] = { ...attachments.value[index], backendId, imageUrl: attachmentImageUrl(record), status: backendId ? 'ready' : 'error' }
    } catch {
      const index = attachments.value.findIndex((item) => item.localId === attachment.localId)
      if (index >= 0) attachments.value[index] = { ...attachments.value[index], status: 'error' }
    }
  }
}

async function copyAnswer(content: string) {
  try {
    await navigator.clipboard.writeText(content)
  } catch {
    chatError.value = '浏览器未允许复制，请手动选择文本。'
  }
}

async function loadContext() {
  loadingContext.value = true
  contextError.value = ''
  const results = await Promise.allSettled([
    api.listDevices() as Promise<unknown>,
    api.listMyWorkOrders() as Promise<unknown>,
    api.listKnowledge({ reviewStatus: 'APPROVED' }) as Promise<unknown>
  ])
  const [deviceResult, orderResult, knowledgeResult] = results
  if (deviceResult.status === 'fulfilled') devices.value = rows(deviceResult.value)
  if (orderResult.status === 'fulfilled') workOrders.value = rows(orderResult.value)
  if (knowledgeResult.status === 'fulfilled') knowledgeDocuments.value = rows(knowledgeResult.value)
  if (!selectedDeviceId.value || !devices.value.some((device) => deviceKey(device) === selectedDeviceId.value)) {
    // 自动选择时优先选中绑定了已审核知识文档的设备（如 VF-800 维修手册），
    // 避免选中无知识的测试/占位设备导致检索错库、回答不带引用。
    const docDeviceIds = new Set(
      knowledgeDocuments.value
        .map((doc) => String(rowText(doc, ['deviceId'], '')).trim())
        .filter(Boolean)
    )
    const preferred = devices.value.find((device) => docDeviceIds.has(String(rowText(device, ['id'], '')).trim()))
    selectedDeviceId.value = deviceKey(preferred || devices.value[0] || {})
  }
  if (results.some((result) => result.status === 'rejected')) contextError.value = '部分业务数据暂时不可用，可刷新页面重试。'
  loadingContext.value = false
}

function createId(prefix: string) {
  return `${prefix}:${Date.now()}:${Math.random().toString(36).slice(2, 8)}`
}

function readStoredMessages(): CopilotMessage[] {
  try {
    const parsed = JSON.parse(localStorage.getItem(MESSAGE_STORAGE_KEY) || '[]')
    return Array.isArray(parsed) ? parsed.filter((message) => message && typeof message === 'object').map((message) => ({ ...message, loading: false })).slice(-30) : []
  } catch {
    return []
  }
}

/** 刷新后引用工单与对话一同恢复。 */
function readStoredReferencedOrder(): DataRow | null {
  try {
    const parsed = JSON.parse(localStorage.getItem(REFERENCED_ORDER_STORAGE_KEY) || 'null')
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed as DataRow : null
  } catch {
    return null
  }
}

function readStoredHistory(): HistoryRecord[] {
  try {
    const parsed = JSON.parse(localStorage.getItem(HISTORY_STORAGE_KEY) || '[]')
    return Array.isArray(parsed) ? parsed.filter((record) => record && Array.isArray(record.messages)).slice(0, 12) : []
  } catch {
    return []
  }
}

function historyRecordFromServer(value: DataRow): HistoryRecord | null {
  const id = rowText(value, ['conversationId', 'id'], '')
  if (!id) return null
  const updatedAt = rowText(value, ['updatedAt', 'createdAt'], '')
  const parsedTime = updatedAt ? Date.parse(updatedAt) : Date.now()
  return {
    id,
    title: rowText(value, ['title'], '新建对话'),
    deviceId: '',
    savedAt: Number.isFinite(parsedTime) ? parsedTime : Date.now(),
    messages: []
  }
}

async function loadServerHistory() {
  try {
    const serverRows = rows(await api.listChatSessions() as unknown)
    const records = serverRows.map(historyRecordFromServer).filter((record): record is HistoryRecord => Boolean(record))
    historyRecords.value = records
  } catch {
    // API unavailable: keep the localStorage history as an offline fallback.
  }
}

function archiveCurrentConversation() {
  const firstUser = messages.value.find((message) => message.role === 'user')
  if (!firstUser) return
  const id = conversationId.value || `local:${selectedDeviceId.value || 'device'}`
  const record: HistoryRecord = {
    id,
    title: firstUser.content.slice(0, 26) || `${deviceModel.value} 检修对话`,
    deviceId: selectedDeviceId.value,
    savedAt: Date.now(),
    messages: messages.value.map((message) => ({ ...message, loading: false }))
  }
  const existingIndex = historyRecords.value.findIndex((item) => item.id === id)
  if (existingIndex >= 0) historyRecords.value.splice(existingIndex, 1)
  historyRecords.value.unshift(record)
  historyRecords.value = historyRecords.value.slice(0, 12)
}

async function startNewConversation() {
  archiveCurrentConversation()
  messages.value = []
  conversationId.value = ''
  let serverConversationCreated = false
  try {
    const created = asRow(await api.createChatSession({ title: '新建对话' }) as unknown)
    const createdId = rowText(created, ['conversationId'], '')
    if (createdId) {
      conversationId.value = createdId
      localStorage.setItem(CONVERSATION_STORAGE_KEY, createdId)
      serverConversationCreated = true
    }
  } catch {
    // The first message can still create a session through the chat endpoint.
  }
  chatError.value = ''
  referencedOrder.value = null
  if (!serverConversationCreated) localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  historyOpen.value = false
  void nextTick(() => chatInput.value?.focus())
}

async function restoreConversation(record: HistoryRecord) {
  let restoredMessages = record.messages
  if (!record.id.startsWith('local:')) {
    try {
      const detail = asRow(await api.getChatSession(record.id) as unknown)
      const remoteMessages = detail && Array.isArray(detail.messages) ? detail.messages : []
      restoredMessages = remoteMessages.map((message) => {
        const row = message as DataRow
        const role = rowText(row, ['role'], 'assistant') as MessageRole
        return {
          id: rowText(row, ['messageId', 'id'], createId(role)),
          role: role === 'user' || role === 'system' ? role : 'assistant',
          content: rowText(row, ['content'], ''),
          time: rowText(row, ['createdAt'], '')
        } as CopilotMessage
      }).filter((message) => message.content)
    } catch {
      // Keep the local snapshot when a server session cannot be read.
    }
  }
  messages.value = restoredMessages.map((message) => ({ ...message, loading: false }))
  selectedDeviceId.value = record.deviceId || selectedDeviceId.value
  conversationId.value = record.id.startsWith('local:') ? '' : record.id
  if (conversationId.value) localStorage.setItem(CONVERSATION_STORAGE_KEY, conversationId.value)
  else localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  historyOpen.value = false
  void scrollToBottom()
}

async function openHistory() {
  historyOpen.value = true
  await loadServerHistory()
}

async function renameConversation(record: HistoryRecord) {
  const title = window.prompt('请输入新的会话名称', record.title)?.trim()
  if (!title || title === record.title) return
  if (!record.id.startsWith('local:')) {
    try {
      await api.renameChatSession(record.id, { title })
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '会话重命名失败')
      return
    }
  }
  record.title = title.slice(0, 100)
  historyRecords.value = [...historyRecords.value]
}

async function deleteConversation(record: HistoryRecord) {
  try {
    await ElMessageBox.confirm('删除后将无法从账号恢复该会话，确定继续吗？', '删除会话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (!record.id.startsWith('local:')) {
    try {
      await api.deleteChatSession(record.id)
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '会话删除失败')
      return
    }
  }
  historyRecords.value = historyRecords.value.filter((item) => item.id !== record.id)
  if (conversationId.value === record.id) {
    messages.value = []
    conversationId.value = ''
    localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  }
}

function formatHistoryTime(timestamp: number) {
  const date = new Date(timestamp)
  const today = new Date()
  if (date.toDateString() === today.toDateString()) return `今天 ${date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })}`
  return date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })
}

async function scrollToBottom() {
  await nextTick()
  if (chatScroller.value) chatScroller.value.scrollTop = chatScroller.value.scrollHeight
}

function focusInput() {
  chatInput.value?.focus()
}

/** 跨标签页同步：其他标签写入 localStorage 后重读本地缓存的会话数据。 */
function syncFromStorage() {
  messages.value = readStoredMessages()
  historyRecords.value = readStoredHistory()
  referencedOrder.value = readStoredReferencedOrder()
  const storedDeviceId = localStorage.getItem(DEVICE_STORAGE_KEY)
  if (storedDeviceId !== null) selectedDeviceId.value = storedDeviceId
}

function onStorageChange(event: StorageEvent) {
  if (event.key === null
    || event.key === MESSAGE_STORAGE_KEY
    || event.key === HISTORY_STORAGE_KEY
    || event.key === REFERENCED_ORDER_STORAGE_KEY
    || event.key === DEVICE_STORAGE_KEY) {
    syncFromStorage()
  }
}

watch(messages, (value) => {
  localStorage.setItem(MESSAGE_STORAGE_KEY, JSON.stringify(value.map((message) => ({ ...message, loading: false })).slice(-30)))
}, { deep: true })

watch(historyRecords, (value) => {
  localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(value.slice(0, 12)))
}, { deep: true })

watch(referencedOrder, (value) => {
  if (value) {
    localStorage.setItem(REFERENCED_ORDER_STORAGE_KEY, JSON.stringify(value))
  } else {
    localStorage.removeItem(REFERENCED_ORDER_STORAGE_KEY)
  }
})

onMounted(() => {
  window.addEventListener('aifix:focus-copilot-input', focusInput)
  window.addEventListener('aifix:reference-work-order', onReferenceWorkOrder)
  window.addEventListener('storage', onStorageChange)
  void loadContext()
  void loadServerHistory()
  if (messages.value.length) void scrollToBottom()
})

onBeforeUnmount(() => {
  abortController?.abort()
  stopLoadingCarousel()
  window.removeEventListener('aifix:focus-copilot-input', focusInput)
  window.removeEventListener('aifix:reference-work-order', onReferenceWorkOrder)
  window.removeEventListener('storage', onStorageChange)
})
</script>

<style scoped>
.copilot-shell {
  position: relative;
  display: flex;
  width: clamp(420px, 36vw, 560px);
  min-width: 0;
  flex: 0 0 auto;
  flex-direction: column;
  overflow: hidden;
  border-left: 1px solid oklch(0.9 0.012 250);
  background: oklch(0.985 0.006 250);
  box-shadow: -5px 0 18px oklch(0.34 0.04 250 / 0.06);
}
.copilot-header {
  z-index: 4;
  display: flex;
  min-height: 74px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid oklch(0.91 0.01 250);
  background: oklch(0.995 0.004 250);
  padding: 13px 22px;
}
.copilot-brand { display: flex; align-items: center; gap: 13px; }
.copilot-brand-icon { display: inline-flex; width: 42px; height: 42px; align-items: center; justify-content: center; border-radius: 12px; background: oklch(0.58 0.21 265); color: oklch(0.98 0.01 260); box-shadow: 0 6px 12px oklch(0.49 0.18 265 / 0.18); }
.copilot-brand h2 { margin: 0; color: oklch(0.27 0.035 255); font-size: 17px; font-weight: 800; letter-spacing: .01em; }
.copilot-brand p { display: flex; align-items: center; gap: 6px; margin: 4px 0 0; color: oklch(0.53 0.025 250); font-size: 11px; font-weight: 650; }
.copilot-online-dot { width: 7px; height: 7px; border-radius: 50%; background: oklch(0.68 0.17 155); }
.copilot-icon-button { display: inline-flex; width: 36px; height: 36px; align-items: center; justify-content: center; border: 0; border-radius: 9px; background: transparent; color: oklch(0.51 0.025 250); font-size: 17px; cursor: pointer; }
.copilot-icon-button:hover, .copilot-icon-button:focus-visible { background: oklch(0.94 0.012 250); color: oklch(0.45 0.12 260); outline: none; }
.copilot-header-actions { display: flex; align-items: center; gap: 6px; }
.copilot-context-wrap { z-index: 3; display: flex; min-height: 66px; flex: 0 0 auto; align-items: center; justify-content: center; padding: 10px 18px; }
.copilot-context-pill { display: flex; max-width: 100%; align-items: center; gap: 8px; border: 1px solid oklch(0.88 0.035 255); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 8px 14px; box-shadow: 0 3px 8px oklch(0.42 0.04 255 / 0.08); color: oklch(0.42 0.03 255); font-size: 12px; }
.copilot-context-pill > i { color: oklch(0.56 0.2 262); }
.copilot-context-divider { width: 1px; height: 15px; background: oklch(0.84 0.015 250); }
.copilot-order-ref { display: inline-flex; align-items: center; gap: 5px; border: 1px solid oklch(0.82 0.04 260); border-radius: 999px; background: oklch(0.955 0.02 260); padding: 4px 10px; color: oklch(0.46 0.15 262); font: inherit; font-size: 11px; font-weight: 800; white-space: nowrap; cursor: pointer; }
.copilot-order-ref:hover, .copilot-order-ref:focus-visible { border-color: oklch(0.66 0.14 263); color: oklch(0.42 0.17 263); outline: none; }
.copilot-order-ref i { font-size: 10px; }
.copilot-order-chip { display: inline-flex; align-items: center; gap: 5px; border: 1px solid oklch(0.86 0.02 250); border-radius: 999px; background: oklch(0.965 0.008 250); padding: 4px 8px; color: oklch(0.42 0.03 255); font: inherit; font-size: 11px; font-weight: 800; white-space: nowrap; cursor: pointer; }
.copilot-order-chip:hover, .copilot-order-chip:focus-visible { border-color: oklch(0.72 0.08 260); color: oklch(0.48 0.17 263); outline: none; }
.copilot-order-chip > i { font-size: 10px; color: oklch(0.56 0.2 262); }
.copilot-order-chip-remove { display: inline-flex; width: 15px; height: 15px; align-items: center; justify-content: center; border-radius: 50%; color: oklch(0.6 0.03 250); font-size: 9px; }
.copilot-order-chip-remove:hover { background: oklch(0.9 0.03 250); color: oklch(0.5 0.16 25); }
.copilot-context-label { color: oklch(0.55 0.025 250); }
.copilot-context-pill select { min-width: 0; max-width: 190px; border: 0; appearance: auto; background: transparent; color: oklch(0.32 0.035 255); font: inherit; font-weight: 800; outline: none; cursor: pointer; }
.copilot-context-divider { width: 1px; height: 15px; background: oklch(0.84 0.015 250); }
.copilot-chat-stream { flex: 1 1 auto; overflow-y: auto; padding: 10px 22px 26px; scroll-behavior: smooth; }
.copilot-assistant-turn { margin-bottom: 24px; }
.copilot-turn-label { display: flex; align-items: center; gap: 9px; margin: 0 0 9px 4px; color: oklch(0.44 0.025 250); font-size: 12px; }
.copilot-turn-label > span { display: inline-flex; width: 24px; height: 24px; align-items: center; justify-content: center; border-radius: 8px; background: oklch(0.92 0.04 255); color: oklch(0.55 0.19 263); font-size: 10px; }
.copilot-bubble { border: 1px solid oklch(0.89 0.012 250); border-radius: 18px; background: oklch(0.995 0.004 250); padding: 18px; box-shadow: 0 4px 12px oklch(0.35 0.03 250 / 0.06); }
.copilot-assistant-bubble h3 { margin: 0 0 7px; color: oklch(0.3 0.035 255); font-size: 15px; line-height: 1.5; }
.copilot-assistant-bubble > p { margin: 0; color: oklch(0.53 0.025 250); font-size: 13px; line-height: 1.65; }
.copilot-welcome { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 44vh; padding: 26px 18px 40px; text-align: center; }
.copilot-welcome-icon { display: inline-flex; width: 58px; height: 58px; align-items: center; justify-content: center; margin-bottom: 16px; border-radius: 18px; background: oklch(0.58 0.21 265); color: oklch(0.98 0.01 260); font-size: 24px; box-shadow: 0 8px 18px oklch(0.49 0.18 265 / 0.22); }
.copilot-welcome h3 { margin: 0 0 10px; color: oklch(0.3 0.035 255); font-size: 17px; font-weight: 800; }
.copilot-welcome > p { max-width: 300px; margin: 0 auto 16px; color: oklch(0.53 0.025 250); font-size: 12.5px; line-height: 1.7; }
.copilot-welcome-device { display: flex; align-items: center; gap: 9px; margin-bottom: 18px; border: 1px solid oklch(0.88 0.035 255); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 7px 10px 7px 16px; box-shadow: 0 3px 8px oklch(0.42 0.04 255 / 0.08); }
.copilot-welcome-device label { color: oklch(0.55 0.025 250); font-size: 12px; font-weight: 700; white-space: nowrap; }
.copilot-welcome-device select { min-width: 0; max-width: 210px; border: 0; background: transparent; color: oklch(0.32 0.035 255); font: inherit; font-size: 12.5px; font-weight: 800; outline: none; cursor: pointer; }
.copilot-welcome-suggestions { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; width: 100%; max-width: 330px; }
.copilot-welcome-suggestions button { display: flex; align-items: center; gap: 8px; border: 1px solid oklch(0.88 0.035 255); border-radius: 11px; background: oklch(0.995 0.004 250); padding: 11px 12px; color: oklch(0.4 0.035 255); font-size: 12px; font-weight: 700; text-align: left; cursor: pointer; transition: border-color .18s ease, background .18s ease; }
.copilot-welcome-suggestions button:hover, .copilot-welcome-suggestions button:focus-visible { border-color: oklch(0.72 0.08 260); background: oklch(0.96 0.025 255); outline: none; }
.copilot-welcome-suggestions button i { color: oklch(0.56 0.2 262); font-size: 12px; }
.copilot-welcome-orders { display: flex; flex-direction: column; gap: 8px; width: 100%; max-width: 330px; margin-top: 14px; }
.copilot-welcome-orders button { display: flex; min-width: 0; align-items: center; gap: 9px; border: 1px solid oklch(0.88 0.07 25); border-radius: 11px; background: oklch(0.97 0.02 25); padding: 11px 12px; text-align: left; cursor: pointer; transition: border-color .18s ease, background .18s ease; }
.copilot-welcome-orders button:hover, .copilot-welcome-orders button:focus-visible { border-color: oklch(0.72 0.14 25); background: oklch(0.955 0.03 25); outline: none; }
.copilot-welcome-orders button > i:first-child { color: oklch(0.55 0.17 25); font-size: 14px; }
.copilot-welcome-orders button > i:last-child { color: oklch(0.55 0.17 25); font-size: 10px; opacity: .65; }
.copilot-welcome-orders button span { min-width: 0; flex: 1 1 auto; }
.copilot-welcome-orders button strong, .copilot-welcome-orders button small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.copilot-welcome-orders button strong { color: oklch(0.38 0.05 25); font-size: 12px; }
.copilot-welcome-orders button small { margin-top: 3px; color: oklch(0.55 0.04 25); font-size: 10.5px; }
.copilot-user-turn { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; margin: 0 0 24px; }
.copilot-user-turn > span { margin-right: 4px; color: oklch(0.59 0.02 250); font-size: 11px; font-weight: 700; }
.copilot-user-turn > div { max-width: 88%; border-radius: 18px 5px 18px 18px; background: oklch(0.57 0.21 263); padding: 12px 16px; color: oklch(0.98 0.01 260); font-size: 13px; line-height: 1.65; box-shadow: 0 4px 10px oklch(0.5 0.17 263 / 0.16); }
.copilot-source-strip { display: flex; gap: 9px; overflow-x: auto; margin: -2px 0 14px; border-bottom: 1px solid oklch(0.93 0.009 250); padding: 0 0 13px; }
.copilot-source-strip button { display: flex; min-width: 160px; max-width: 205px; align-items: flex-start; gap: 9px; border: 1px solid oklch(0.89 0.015 250); border-radius: 10px; background: oklch(0.975 0.007 250); padding: 10px; text-align: left; cursor: pointer; }
.copilot-source-strip button:hover, .copilot-source-strip button:focus-visible { border-color: oklch(0.73 0.09 260); background: oklch(0.96 0.025 255); outline: none; }
.copilot-source-strip button > i { margin-top: 2px; color: oklch(0.57 0.2 265); font-size: 14px; }
.copilot-source-strip button > i.fa-file-pdf { color: oklch(0.58 0.19 28); }
.copilot-source-strip button span { min-width: 0; }
.copilot-source-strip strong, .copilot-source-strip small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.copilot-source-strip strong { color: oklch(0.32 0.03 255); font-size: 12px; }
.copilot-source-strip small { margin-top: 4px; color: oklch(0.58 0.02 250); font-size: 10px; }
.copilot-answer { color: oklch(0.35 0.03 255) !important; font-size: 13px !important; line-height: 1.8 !important; word-break: break-word; }
.copilot-answer :deep(p) { margin: 0 0 10px; }
.copilot-answer :deep(p:last-child) { margin-bottom: 0; }
.copilot-answer :deep(pre) { overflow-x: auto; margin: 10px 0; border-radius: 8px; background: oklch(0.16 0.02 250); padding: 12px; color: oklch(0.92 0.01 250); font-size: 12px; line-height: 1.6; white-space: pre; }
.copilot-answer :deep(code) { border-radius: 4px; background: oklch(0.93 0.012 250); padding: 1.5px 5px; font-family: ui-monospace, SFMono-Regular, Consolas, 'Courier New', monospace; font-size: 0.92em; }
.copilot-answer :deep(pre code) { background: transparent; padding: 0; color: inherit; font-size: 12px; }
.copilot-answer :deep(ul), .copilot-answer :deep(ol) { margin: 8px 0 10px; padding-left: 22px; }
.copilot-answer :deep(li) { margin: 3px 0; }
.copilot-answer :deep(strong) { color: oklch(0.27 0.035 255); font-weight: 800; }
.copilot-answer :deep(blockquote) { margin: 10px 0; border-left: 3px solid oklch(0.66 0.13 262); background: oklch(0.955 0.02 260); border-radius: 0 8px 8px 0; padding: 8px 12px; color: oklch(0.45 0.04 255); }
.copilot-answer :deep(blockquote p:last-child) { margin-bottom: 0; }
.copilot-answer :deep(h1), .copilot-answer :deep(h2), .copilot-answer :deep(h3), .copilot-answer :deep(h4) { margin: 12px 0 8px; color: oklch(0.3 0.035 255); line-height: 1.45; }
.copilot-answer :deep(h1) { font-size: 15px; }.copilot-answer :deep(h2) { font-size: 14.5px; }.copilot-answer :deep(h3) { font-size: 14px; }.copilot-answer :deep(h4) { font-size: 13.5px; }
.copilot-answer :deep(a) { color: oklch(0.5 0.16 262); text-decoration: underline; }
.copilot-answer :deep(table) { margin: 10px 0; border-collapse: collapse; font-size: 12px; }
.copilot-answer :deep(th), .copilot-answer :deep(td) { border: 1px solid oklch(0.88 0.015 250); padding: 6px 10px; text-align: left; }
.copilot-answer :deep(th) { background: oklch(0.955 0.015 250); }
.copilot-system-message { display: flex; align-items: center; gap: 7px; margin: 14px auto 20px; color: oklch(0.57 0.025 250); font-size: 11px; text-align: center; }
.copilot-thinking { display: flex; flex-direction: column; gap: 8px; padding: 4px 0; }
.copilot-thinking span { height: 10px; border-radius: 5px; background: oklch(0.92 0.022 255); animation: copilotPulse 1.2s ease-in-out infinite; }
.copilot-thinking span:nth-child(1) { width: 82%; }.copilot-thinking span:nth-child(2) { width: 64%; animation-delay: .1s; }.copilot-thinking span:nth-child(3) { width: 46%; animation-delay: .2s; }
.copilot-answer-actions { display: flex; gap: 12px; margin-top: 13px; border-top: 1px solid oklch(0.93 0.009 250); padding-top: 10px; }
.copilot-answer-actions button { border: 0; background: transparent; color: oklch(0.54 0.04 255); font-size: 11px; cursor: pointer; }
.copilot-answer-actions button:hover { color: oklch(0.49 0.17 263); }
.copilot-answer-actions button:disabled { cursor: not-allowed; opacity: .45; }
.copilot-answer-actions button:disabled:hover { color: oklch(0.54 0.04 255); }
.copilot-answer-actions button.is-submitted { color: oklch(0.55 0.15 262); }
.copilot-feedback-body { padding: 2px 0; }
.copilot-feedback-body :global(.copilot-feedback-tip) { margin: 0 0 10px; color: oklch(0.45 0.03 255); font-size: 12.5px; line-height: 1.6; }
.copilot-feedback-body :global(.copilot-feedback-types) { display: flex; flex-direction: column; align-items: flex-start; gap: 6px; margin-bottom: 14px; }
.copilot-error { display: flex; align-items: flex-start; gap: 7px; margin: -8px 0 18px; border-radius: 9px; background: oklch(0.96 0.025 25); padding: 10px; color: oklch(0.5 0.17 25); font-size: 11px; }
.copilot-composer { flex: 0 0 auto; border-top: 1px solid oklch(0.9 0.012 250); background: oklch(0.995 0.004 250); padding: 14px 18px 18px; }
.copilot-quick-actions { display: flex; gap: 8px; margin-bottom: 11px; overflow-x: auto; }
.copilot-quick-actions button { flex: 0 0 auto; border: 1px solid oklch(0.87 0.018 250); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 7px 12px; color: oklch(0.4 0.035 255); font-size: 11px; font-weight: 700; cursor: pointer; }
.copilot-quick-actions button:hover, .copilot-quick-actions button:focus-visible { border-color: oklch(0.72 0.08 260); color: oklch(0.48 0.17 263); outline: none; }
.copilot-attachments { display: flex; gap: 7px; overflow-x: auto; margin-bottom: 9px; }
.copilot-attachments button { display: grid; grid-template-columns: auto minmax(0, 1fr); column-gap: 6px; min-width: 150px; border: 1px solid oklch(0.88 0.02 250); border-radius: 8px; background: oklch(0.975 0.009 250); padding: 7px 9px; text-align: left; }
.copilot-attachments i { grid-row: span 2; align-self: center; color: oklch(0.56 0.17 263); }.copilot-attachments span, .copilot-attachments small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }.copilot-attachments span { color: oklch(0.38 0.03 255); font-size: 10px; }.copilot-attachments small { color: oklch(0.62 0.02 250); font-size: 9px; }
.copilot-attachment-notice { display: flex; align-items: flex-start; gap: 6px; margin: 0 0 9px; color: oklch(0.5 0.05 60); font-size: 10.5px; line-height: 1.5; }
.copilot-attachment-notice i { margin-top: 1px; color: oklch(0.58 0.14 70); font-size: 11px; }
.copilot-input-shell { border: 1px solid oklch(0.84 0.02 250); border-radius: 14px; background: oklch(0.98 0.006 250); transition: border-color .18s ease, box-shadow .18s ease, background .18s ease; }
.copilot-input-shell:focus-within { border-color: oklch(0.65 0.14 263); background: oklch(0.995 0.004 250); box-shadow: 0 0 0 3px oklch(0.91 0.045 260); }
.copilot-input-shell.has-error { border-color: oklch(0.73 0.13 25); }
.copilot-input-shell textarea { display: block; width: 100%; min-height: 76px; resize: none; border: 0; background: transparent; padding: 13px 14px 6px; color: oklch(0.34 0.03 255); font: inherit; font-size: 13px; line-height: 1.55; outline: none; }
.copilot-input-shell textarea::placeholder { color: oklch(0.67 0.02 250); }
.copilot-input-actions { display: flex; align-items: center; justify-content: space-between; padding: 5px 9px 9px; }
.copilot-file-input { display: none; }
.copilot-attach-button, .copilot-send-button { display: inline-flex; width: 36px; height: 36px; align-items: center; justify-content: center; border: 0; border-radius: 9px; cursor: pointer; }
.copilot-attach-button { background: transparent; color: oklch(0.62 0.025 250); font-size: 17px; }.copilot-attach-button:hover:not(:disabled) { background: oklch(0.94 0.02 255); color: oklch(0.52 0.17 263); }
.copilot-send-button { background: oklch(0.57 0.21 263); color: oklch(0.98 0.01 260); font-size: 15px; box-shadow: 0 4px 9px oklch(0.5 0.17 263 / 0.17); }.copilot-send-button:hover:not(:disabled) { background: oklch(0.51 0.21 263); }.copilot-send-button:disabled { cursor: not-allowed; opacity: .42; box-shadow: none; }
.copilot-history { position: absolute; inset: 0; z-index: 30; display: flex; flex-direction: column; background: oklch(0.995 0.004 250); box-shadow: -7px 0 20px oklch(0.35 0.03 250 / 0.1); }
.copilot-history > header { display: flex; min-height: 72px; align-items: center; justify-content: space-between; border-bottom: 1px solid oklch(0.91 0.01 250); padding: 13px 18px; }
.copilot-history h3, .copilot-history p { margin: 0; }.copilot-history h3 { color: oklch(0.3 0.03 255); font-size: 15px; }.copilot-history header p { margin-top: 3px; color: oklch(0.62 0.02 250); font-size: 10px; }.copilot-history header button { display: inline-flex; width: 32px; height: 32px; align-items: center; justify-content: center; border: 0; border-radius: 8px; background: transparent; color: oklch(0.55 0.025 250); cursor: pointer; }.copilot-history header button:hover { background: oklch(0.95 0.015 25); color: oklch(0.55 0.18 25); }
.copilot-history-list { flex: 1; overflow-y: auto; padding: 12px; }.copilot-history-list > button { display: flex; width: 100%; align-items: center; justify-content: space-between; gap: 12px; border: 0; border-radius: 9px; background: transparent; padding: 11px 12px; color: oklch(0.38 0.03 255); text-align: left; cursor: pointer; }.copilot-history-list > button:hover { background: oklch(0.95 0.018 255); }.copilot-history-list strong { overflow: hidden; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }.copilot-history-list small { color: oklch(0.64 0.02 250); font-size: 10px; white-space: nowrap; }.copilot-history-list .copilot-new-chat { justify-content: center; margin-bottom: 10px; border: 1px solid oklch(0.82 0.04 260); color: oklch(0.48 0.16 263); font-weight: 800; }.copilot-history-empty { margin: 30px 16px; color: oklch(0.64 0.02 250); font-size: 12px; text-align: center; }
.copilot-history-row { display: flex; align-items: stretch; gap: 4px; margin-bottom: 3px; border-radius: 9px; }.copilot-history-row:hover { background: oklch(0.95 0.018 255); }.copilot-history-open { display: flex; min-width: 0; flex: 1; flex-direction: column; gap: 4px; border: 0; background: transparent; padding: 11px 12px; color: oklch(0.38 0.03 255); text-align: left; cursor: pointer; }.copilot-history-open small { color: oklch(0.64 0.02 250); font-size: 10px; }.copilot-history-actions { display: flex; align-items: center; gap: 2px; padding-right: 6px; }.copilot-history-actions button { width: 28px; height: 28px; border: 0; border-radius: 6px; background: transparent; color: oklch(0.6 0.02 250); cursor: pointer; }.copilot-history-actions button:hover { background: oklch(0.9 0.03 255); color: oklch(0.48 0.16 263); }.copilot-history-actions button:last-child:hover { color: oklch(0.55 0.18 25); }
.copilot-drawer-enter-active, .copilot-drawer-leave-active { transition: transform .22s cubic-bezier(.16, 1, .3, 1), opacity .18s ease; }.copilot-drawer-enter-from, .copilot-drawer-leave-to { opacity: 0; transform: translateX(100%); }
@keyframes copilotPulse { 0%, 100% { opacity: .45; } 50% { opacity: 1; } }
@media (prefers-reduced-motion: reduce) { .copilot-thinking span, .copilot-drawer-enter-active, .copilot-drawer-leave-active { animation: none; transition: none; }.copilot-chat-stream { scroll-behavior: auto; } }
@media (max-width: 1180px) { .copilot-shell { width: 420px; }.copilot-context-pill select { max-width: 150px; } }
</style>
