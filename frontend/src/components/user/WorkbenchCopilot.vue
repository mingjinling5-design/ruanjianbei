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
      <button class="copilot-icon-button" type="button" title="历史对话记录" aria-label="打开历史对话记录" @click="historyOpen = true">
        <i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i>
      </button>
    </header>

    <div class="copilot-context-wrap">
      <div class="copilot-context-pill">
        <span class="copilot-context-label">上下文：</span>
        <i class="fa-solid fa-microchip" aria-hidden="true"></i>
        <select v-model="selectedDeviceId" aria-label="当前设备" @change="handleDeviceChange">
          <option v-for="device in devices" :key="deviceKey(device)" :value="deviceKey(device)">
            {{ deviceDisplayName(device) }}
          </option>
          <option v-if="!devices.length" value="">暂无可用设备</option>
        </select>
        <span class="copilot-context-divider" aria-hidden="true"></span>
        <span class="copilot-risk" :class="{ 'is-high': isHighRisk }">
          <i class="fa-solid fa-fire" aria-hidden="true"></i>{{ isHighRisk ? '高风险' : '常规风险' }}
        </span>
      </div>
    </div>

    <div ref="chatScroller" class="copilot-chat-stream" aria-live="polite">
      <section class="copilot-proactive">
        <div class="copilot-turn-label">
          <span><i class="fa-solid fa-robot" aria-hidden="true"></i></span>
          <strong>主动推送</strong>
        </div>
        <div class="copilot-bubble copilot-assistant-bubble">
          <h3>{{ greeting }}，已为您聚合今日焦点任务。</h3>
          <p v-if="focusOrder">当前设备有需要关注的工单，请优先核实：</p>
          <p v-else>当前设备暂无进行中的工单，可以直接描述故障现象开始检索。</p>
          <button v-if="focusOrder" class="copilot-alert-row" type="button" @click="openWorkOrder(focusOrder)">
            <i class="fa-solid fa-circle-exclamation" aria-hidden="true"></i>
            <span>{{ deviceModel }} {{ orderProblem(focusOrder) }}</span>
            <i class="fa-solid fa-arrow-up-right-from-square" aria-hidden="true"></i>
          </button>
        </div>
      </section>

      <section v-if="!messages.length && focusOrder" class="copilot-bootstrap-turn">
        <div class="copilot-user-turn">
          <span>我</span>
          <div>调出这个设备的工单，{{ orderProblem(focusOrder) }}，该怎么查？</div>
        </div>

        <div class="copilot-turn-label">
          <span><i class="fa-solid fa-sparkles" aria-hidden="true"></i></span>
          <strong>已检索设备知识与工单信息</strong>
        </div>
        <div class="copilot-bubble copilot-assistant-bubble">
          <div v-if="bootstrapReferences.length" class="copilot-source-strip" aria-label="关联资料">
            <button v-for="reference in bootstrapReferences" :key="reference.id" type="button" @click="openReference(reference)">
              <i :class="reference.icon" aria-hidden="true"></i>
              <span><strong>{{ reference.title }}</strong><small>{{ reference.subtitle }}</small></span>
            </button>
          </div>
          <p class="copilot-answer">{{ bootstrapAnswer }}</p>
          <div class="copilot-sop-card">
            <div class="copilot-sop-heading">
              <span>SOP 步骤 1</span>
              <strong>{{ sopTitle }}</strong>
            </div>
            <p><b>安全提示：</b>{{ sopDescription }}</p>
            <div class="copilot-sop-actions">
              <button type="button" :disabled="Boolean(sopFeedback) || streaming" @click="submitSopFeedback('检查结果正常')">
                <i class="fa-solid fa-check" aria-hidden="true"></i>检查结果正常
              </button>
              <button type="button" :disabled="Boolean(sopFeedback) || streaming" @click="submitSopFeedback('检查发现异常')">
                <i class="fa-solid fa-xmark" aria-hidden="true"></i>检查发现异常
              </button>
            </div>
            <p v-if="sopFeedback" class="copilot-sop-result"><i class="fa-solid fa-circle-check" aria-hidden="true"></i>已反馈：{{ sopFeedback }}</p>
          </div>
        </div>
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
            <strong>{{ message.loading ? '正在检索与分析' : '检修建议' }}</strong>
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
            <p v-else class="copilot-answer">{{ message.content }}</p>
            <div v-if="!message.loading && message.content" class="copilot-answer-actions">
              <button type="button" @click="copyAnswer(message.content)"><i class="fa-regular fa-copy" aria-hidden="true"></i>复制</button>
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
          <div><h3>会话历史记录</h3><p>保存在当前浏览器中</p></div>
          <button type="button" aria-label="关闭历史对话" @click="historyOpen = false"><i class="fa-solid fa-xmark" aria-hidden="true"></i></button>
        </header>
        <div class="copilot-history-list">
          <button class="copilot-new-chat" type="button" @click="startNewConversation"><i class="fa-solid fa-plus" aria-hidden="true"></i>新建对话</button>
          <p v-if="!historyRecords.length" class="copilot-history-empty">发送消息后，会话会自动保存在这里。</p>
          <button v-for="record in historyRecords" :key="record.id" type="button" @click="restoreConversation(record)">
            <strong>{{ record.title }}</strong><small>{{ formatHistoryTime(record.savedAt) }}</small>
          </button>
        </div>
      </section>
    </Transition>
  </aside>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { api } from '@/api/modules'
import type { ChatReferenceEvidence } from '@/types'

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
  backendId?: string
}

const MESSAGE_STORAGE_KEY = 'aifix:workbench-copilot:messages'
const HISTORY_STORAGE_KEY = 'aifix:workbench-copilot:history'
const CONVERSATION_STORAGE_KEY = 'aifix-chat-conversation-id'
const DEVICE_STORAGE_KEY = 'workbench-chat-device-id'

const devices = ref<DataRow[]>([])
const workOrders = ref<DataRow[]>([])
const knowledgeDocuments = ref<DataRow[]>([])
const selectedDeviceId = ref(localStorage.getItem(DEVICE_STORAGE_KEY) || '')
const messages = ref<CopilotMessage[]>(readStoredMessages())
const historyRecords = ref<HistoryRecord[]>(readStoredHistory())
const conversationId = ref(localStorage.getItem(CONVERSATION_STORAGE_KEY) || '')
const draft = ref('')
const attachments = ref<UploadedAttachment[]>([])
const loadingContext = ref(false)
const contextError = ref('')
const chatError = ref('')
const streaming = ref(false)
const historyOpen = ref(false)
const sopFeedback = ref('')
const chatScroller = ref<HTMLElement | null>(null)
const chatInput = ref<HTMLTextAreaElement | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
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
const isHighRisk = computed(() => {
  const priority = rowText(focusOrder.value, ['priority'], '')
  const problem = orderProblem(focusOrder.value)
  return priority.includes('高') || /过流|短路|泄漏|高温|超温|停机|报警|故障/.test(problem)
})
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
const bootstrapReferences = computed<CopilotReference[]>(() => {
  const documentReferences = relatedKnowledge.value.map(documentReference)
  const orderReference = focusOrder.value ? workOrderReference(focusOrder.value) : null
  return [...documentReferences, ...(orderReference ? [orderReference] : [])]
})
const bootstrapAnswer = computed(() => {
  const problem = orderProblem(focusOrder.value)
  if (/E001|过流/i.test(problem)) {
    return `已关联当前工单。${problem}通常需要优先核对电机侧短路、负载突变及逆变模块状态。请依据关联手册逐项检查，并把现场结果反馈给我。`
  }
  return `已关联当前工单。当前故障现象为“${problem}”。请先完成安全隔离，再根据关联资料核对供电、负载、连接与保护状态。`
})
const sopTitle = computed(() => /E001|过流/i.test(orderProblem(focusOrder.value)) ? '测量 U/V/W 输出端电阻' : '确认设备状态与安全隔离')
const sopDescription = computed(() => /E001|过流/i.test(orderProblem(focusOrder.value))
  ? '操作前必须断电并执行上锁挂牌。脱开电机侧端子后，测量输出端相间电阻是否平衡。'
  : '确认设备已停机并完成能量隔离，记录面板代码、指示灯状态和现场异常现象。')
const canSend = computed(() => !streaming.value && (Boolean(draft.value.trim()) || attachments.value.some((attachment) => attachment.status === 'ready')))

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

function workOrderReference(order: DataRow): CopilotReference {
  const code = orderCode(order)
  return {
    id: `workorder:${code}`,
    title: code,
    subtitle: '已关联工单信息',
    route: `workorders/${encodeURIComponent(code)}`,
    icon: 'fa-solid fa-file-invoice'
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
  sopFeedback.value = ''
  messages.value.push({
    id: createId('system'),
    role: 'system',
    content: `已切换到 ${deviceDisplayName(currentDevice.value || {})}，工单与知识上下文已更新。`
  })
  void scrollToBottom()
}

function submitSopFeedback(result: string) {
  if (sopFeedback.value || streaming.value) return
  sopFeedback.value = result
  draft.value = `SOP 步骤 1 已完成，${result}。请结合当前工单继续给出下一步排查建议。`
  void sendMessage()
}

function setMessage(id: string, patch: Partial<CopilotMessage>) {
  const index = messages.value.findIndex((message) => message.id === id)
  if (index >= 0) messages.value[index] = { ...messages.value[index], ...patch }
}

function setMessageReferences(id: string, references: Array<string | ChatReferenceEvidence> | undefined) {
  if (!references?.length) return
  setMessage(id, { references: references.map(mapChatReference) })
}

async function sendMessage() {
  if (streaming.value) {
    abortController?.abort()
    return
  }
  const readyAttachments = attachments.value.filter((attachment) => attachment.status === 'ready')
  const question = draft.value.trim() || `请结合附件 ${readyAttachments.map((attachment) => attachment.name).join('、')} 分析当前设备问题。`
  if (!question) return

  chatError.value = ''
  messages.value.push({ id: createId('user'), role: 'user', content: question })
  const assistantId = createId('assistant')
  messages.value.push({ id: assistantId, role: 'assistant', content: '', loading: true })
  draft.value = ''
  streaming.value = true
  abortController = new AbortController()
  await scrollToBottom()

  try {
    const result = await api.streamChat({
      message: question,
      conversationId: conversationId.value || undefined,
      deviceId: rowText(currentDevice.value, ['id', 'deviceId'], '') || undefined,
      deviceName: deviceName.value,
      deviceModel: deviceModel.value
    }, {
      signal: abortController.signal,
      onSession(session) {
        if (session.conversationId) {
          conversationId.value = session.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, session.conversationId)
        }
        setMessageReferences(assistantId, session.references)
      },
      onDelta(content) {
        const current = messages.value.find((message) => message.id === assistantId)
        setMessage(assistantId, { content: `${current?.content || ''}${content}`, loading: true })
        void scrollToBottom()
      },
      onDone(event) {
        if (event.conversationId) {
          conversationId.value = event.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, event.conversationId)
        }
        if (event.answer) setMessage(assistantId, { content: event.answer })
        setMessageReferences(assistantId, event.references)
      }
    })
    const current = messages.value.find((message) => message.id === assistantId)
    setMessage(assistantId, {
      content: current?.content || result.reply || '已完成检索，但本轮未返回可展示的文本结果。',
      loading: false,
      references: current?.references?.length ? current.references : result.references?.map(mapChatReference)
    })
    if (result.conversationId) {
      conversationId.value = result.conversationId
      localStorage.setItem(CONVERSATION_STORAGE_KEY, result.conversationId)
    }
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
    abortController = null
    archiveCurrentConversation()
    await scrollToBottom()
  }
}

async function selectFiles(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = Array.from(input.files || [])
  input.value = ''
  for (const file of selected) {
    const attachment: UploadedAttachment = { localId: createId('attachment'), name: file.name, status: 'uploading' }
    attachments.value.push(attachment)
    try {
      const form = new FormData()
      form.append('file', file)
      const record = asRow(await (api.uploadAttachment(form) as Promise<unknown>))
      const backendId = rowText(record, ['id', 'attachmentId', 'fileId'], '')
      const index = attachments.value.findIndex((item) => item.localId === attachment.localId)
      if (index >= 0) attachments.value[index] = { ...attachments.value[index], backendId, status: backendId ? 'ready' : 'error' }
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
    selectedDeviceId.value = deviceKey(devices.value[0] || {})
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

function readStoredHistory(): HistoryRecord[] {
  try {
    const parsed = JSON.parse(localStorage.getItem(HISTORY_STORAGE_KEY) || '[]')
    return Array.isArray(parsed) ? parsed.filter((record) => record && Array.isArray(record.messages)).slice(0, 12) : []
  } catch {
    return []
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

function startNewConversation() {
  archiveCurrentConversation()
  messages.value = []
  conversationId.value = ''
  sopFeedback.value = ''
  chatError.value = ''
  localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  historyOpen.value = false
  void nextTick(() => chatInput.value?.focus())
}

function restoreConversation(record: HistoryRecord) {
  messages.value = record.messages.map((message) => ({ ...message, loading: false }))
  selectedDeviceId.value = record.deviceId || selectedDeviceId.value
  conversationId.value = record.id.startsWith('local:') ? '' : record.id
  historyOpen.value = false
  void scrollToBottom()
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

watch(messages, (value) => {
  localStorage.setItem(MESSAGE_STORAGE_KEY, JSON.stringify(value.map((message) => ({ ...message, loading: false })).slice(-30)))
}, { deep: true })

watch(historyRecords, (value) => {
  localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(value.slice(0, 12)))
}, { deep: true })

onMounted(() => {
  window.addEventListener('aifix:focus-copilot-input', focusInput)
  void loadContext()
  if (messages.value.length) void scrollToBottom()
})

onBeforeUnmount(() => {
  abortController?.abort()
  window.removeEventListener('aifix:focus-copilot-input', focusInput)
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
.copilot-context-wrap { z-index: 3; display: flex; min-height: 66px; flex: 0 0 auto; align-items: center; justify-content: center; padding: 10px 18px; }
.copilot-context-pill { display: flex; max-width: 100%; align-items: center; gap: 8px; border: 1px solid oklch(0.88 0.035 255); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 8px 14px; box-shadow: 0 3px 8px oklch(0.42 0.04 255 / 0.08); color: oklch(0.42 0.03 255); font-size: 12px; }
.copilot-context-pill > i { color: oklch(0.56 0.2 262); }
.copilot-context-label { color: oklch(0.55 0.025 250); }
.copilot-context-pill select { min-width: 0; max-width: 190px; border: 0; appearance: auto; background: transparent; color: oklch(0.32 0.035 255); font: inherit; font-weight: 800; outline: none; cursor: pointer; }
.copilot-context-divider { width: 1px; height: 15px; background: oklch(0.84 0.015 250); }
.copilot-risk { display: inline-flex; align-items: center; gap: 4px; color: oklch(0.51 0.1 75); font-weight: 800; white-space: nowrap; }
.copilot-risk.is-high { color: oklch(0.55 0.2 28); }
.copilot-chat-stream { flex: 1 1 auto; overflow-y: auto; padding: 10px 22px 26px; scroll-behavior: smooth; }
.copilot-proactive, .copilot-bootstrap-turn, .copilot-assistant-turn { margin-bottom: 24px; }
.copilot-turn-label { display: flex; align-items: center; gap: 9px; margin: 0 0 9px 4px; color: oklch(0.44 0.025 250); font-size: 12px; }
.copilot-turn-label > span { display: inline-flex; width: 24px; height: 24px; align-items: center; justify-content: center; border-radius: 8px; background: oklch(0.92 0.04 255); color: oklch(0.55 0.19 263); font-size: 10px; }
.copilot-bubble { border: 1px solid oklch(0.89 0.012 250); border-radius: 18px; background: oklch(0.995 0.004 250); padding: 18px; box-shadow: 0 4px 12px oklch(0.35 0.03 250 / 0.06); }
.copilot-assistant-bubble h3 { margin: 0 0 7px; color: oklch(0.3 0.035 255); font-size: 15px; line-height: 1.5; }
.copilot-assistant-bubble > p { margin: 0; color: oklch(0.53 0.025 250); font-size: 13px; line-height: 1.65; }
.copilot-alert-row { display: flex; width: 100%; align-items: center; gap: 10px; margin-top: 14px; border: 1px solid oklch(0.88 0.07 25); border-radius: 10px; background: oklch(0.96 0.025 25); padding: 11px 12px; color: oklch(0.48 0.16 25); text-align: left; cursor: pointer; }
.copilot-alert-row:hover, .copilot-alert-row:focus-visible { border-color: oklch(0.72 0.14 25); outline: none; }
.copilot-alert-row span { min-width: 0; flex: 1; overflow: hidden; font-size: 13px; font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
.copilot-alert-row i:last-child { font-size: 10px; opacity: .65; }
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
.copilot-answer { color: oklch(0.35 0.03 255) !important; font-size: 13px !important; line-height: 1.8 !important; white-space: pre-wrap; }
.copilot-sop-card { margin-top: 16px; border: 1px solid oklch(0.87 0.04 255); border-radius: 12px; background: oklch(0.975 0.013 250); padding: 13px; }
.copilot-sop-heading { display: flex; align-items: center; gap: 9px; }
.copilot-sop-heading span { border-radius: 5px; background: oklch(0.56 0.2 263); padding: 3px 7px; color: oklch(0.98 0.01 260); font-size: 10px; font-weight: 800; }
.copilot-sop-heading strong { color: oklch(0.32 0.03 255); font-size: 12px; }
.copilot-sop-card > p { margin: 10px 0 12px; color: oklch(0.46 0.025 250); font-size: 11px; line-height: 1.65; }
.copilot-sop-card > p b { color: oklch(0.53 0.18 28); }
.copilot-sop-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.copilot-sop-actions button { border: 1px solid oklch(0.84 0.018 250); border-radius: 8px; background: oklch(0.995 0.004 250); padding: 8px; color: oklch(0.4 0.03 250); font-size: 11px; font-weight: 750; cursor: pointer; }
.copilot-sop-actions button:first-child i { color: oklch(0.59 0.16 150); }
.copilot-sop-actions button:last-child i { color: oklch(0.58 0.19 28); }
.copilot-sop-actions button:hover:not(:disabled), .copilot-sop-actions button:focus-visible:not(:disabled) { border-color: oklch(0.68 0.1 260); background: oklch(0.96 0.025 255); outline: none; }
.copilot-sop-actions button:disabled { cursor: not-allowed; opacity: .55; }
.copilot-sop-result { color: oklch(0.48 0.14 150) !important; font-weight: 700; }
.copilot-system-message { display: flex; align-items: center; gap: 7px; margin: 14px auto 20px; color: oklch(0.57 0.025 250); font-size: 11px; text-align: center; }
.copilot-thinking { display: flex; flex-direction: column; gap: 8px; padding: 4px 0; }
.copilot-thinking span { height: 10px; border-radius: 5px; background: oklch(0.92 0.022 255); animation: copilotPulse 1.2s ease-in-out infinite; }
.copilot-thinking span:nth-child(1) { width: 82%; }.copilot-thinking span:nth-child(2) { width: 64%; animation-delay: .1s; }.copilot-thinking span:nth-child(3) { width: 46%; animation-delay: .2s; }
.copilot-answer-actions { display: flex; gap: 12px; margin-top: 13px; border-top: 1px solid oklch(0.93 0.009 250); padding-top: 10px; }
.copilot-answer-actions button { border: 0; background: transparent; color: oklch(0.54 0.04 255); font-size: 11px; cursor: pointer; }
.copilot-answer-actions button:hover { color: oklch(0.49 0.17 263); }
.copilot-error { display: flex; align-items: flex-start; gap: 7px; margin: -8px 0 18px; border-radius: 9px; background: oklch(0.96 0.025 25); padding: 10px; color: oklch(0.5 0.17 25); font-size: 11px; }
.copilot-composer { flex: 0 0 auto; border-top: 1px solid oklch(0.9 0.012 250); background: oklch(0.995 0.004 250); padding: 14px 18px 18px; }
.copilot-quick-actions { display: flex; gap: 8px; margin-bottom: 11px; overflow-x: auto; }
.copilot-quick-actions button { flex: 0 0 auto; border: 1px solid oklch(0.87 0.018 250); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 7px 12px; color: oklch(0.4 0.035 255); font-size: 11px; font-weight: 700; cursor: pointer; }
.copilot-quick-actions button:hover, .copilot-quick-actions button:focus-visible { border-color: oklch(0.72 0.08 260); color: oklch(0.48 0.17 263); outline: none; }
.copilot-attachments { display: flex; gap: 7px; overflow-x: auto; margin-bottom: 9px; }
.copilot-attachments button { display: grid; grid-template-columns: auto minmax(0, 1fr); column-gap: 6px; min-width: 150px; border: 1px solid oklch(0.88 0.02 250); border-radius: 8px; background: oklch(0.975 0.009 250); padding: 7px 9px; text-align: left; }
.copilot-attachments i { grid-row: span 2; align-self: center; color: oklch(0.56 0.17 263); }.copilot-attachments span, .copilot-attachments small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }.copilot-attachments span { color: oklch(0.38 0.03 255); font-size: 10px; }.copilot-attachments small { color: oklch(0.62 0.02 250); font-size: 9px; }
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
.copilot-drawer-enter-active, .copilot-drawer-leave-active { transition: transform .22s cubic-bezier(.16, 1, .3, 1), opacity .18s ease; }.copilot-drawer-enter-from, .copilot-drawer-leave-to { opacity: 0; transform: translateX(100%); }
@keyframes copilotPulse { 0%, 100% { opacity: .45; } 50% { opacity: 1; } }
@media (prefers-reduced-motion: reduce) { .copilot-thinking span, .copilot-drawer-enter-active, .copilot-drawer-leave-active { animation: none; transition: none; }.copilot-chat-stream { scroll-behavior: auto; } }
@media (max-width: 1180px) { .copilot-shell { width: 420px; }.copilot-context-pill select { max-width: 150px; } }
</style>
