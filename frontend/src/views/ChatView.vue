<template>
  <section class="page-section chat-layout">
    <aside class="chat-side data-panel">
      <div class="section-label">智能咨询</div>
      <h2>检修咨询</h2>
      <p>结合设备型号、报警码、历史案例和标准作业流程生成建议，并保留人工复核入口。</p>
      <div class="quick-prompts">
        <button v-for="prompt in prompts" :key="prompt" @click="chatInput = prompt">{{ prompt }}</button>
      </div>
    </aside>

    <main class="chat-main data-panel">
      <div class="chat-panel">
        <div class="chat-message system">
          <strong>检修咨询助手</strong>
          <p>请描述设备型号、故障现象、报警码或上传图片，我将结合知识库给出检修建议。</p>
        </div>

        <div v-for="msg in chatMessages" :key="msg.id" class="chat-message" :class="msg.role">
          <strong>{{ msg.role === 'user' ? '维修人员' : '咨询助手' }}</strong>
          <div class="message-content" v-html="renderMarkdown(cleanMessageContent(msg.content))"></div>
          <div v-if="msg.role === 'assistant' && !msg.streaming" class="knowledge-reference-box">
            <button type="button" @click="msg.referencesOpen = !msg.referencesOpen">
              <span>引用知识库</span>
              <em>{{ msg.referencesOpen ? '收起' : '展开' }}</em>
            </button>
            <div v-if="msg.referencesOpen" class="reference-list">
              <article v-for="item in displayReferences(msg)" :key="`${item.title}-${item.section}-${item.imageUrl || ''}`" class="reference-card">
                <button v-if="item.image" type="button" class="reference-image" @click="openImagePreview(item.image)">
                  <img :src="resolveImageUrl(item.image.imageUrl)" :alt="item.title" />
                </button>
                <div class="reference-card-body">
                  <div class="reference-meta">
                    <b :class="item.kind === 'image' ? 'image' : 'text'">{{ item.kind === 'image' ? '图片' : '文本' }}</b>
                    <span v-if="item.section">{{ item.section }}</span>
                  </div>
                  <strong>{{ item.title }}</strong>
                  <em>{{ item.source }}</em>
                  <p>{{ item.summary }}</p>
                  <button v-if="item.viewerUrl" type="button" class="reference-open" @click="openReference(item.viewerUrl)">查看原文</button>
                </div>
              </article>
              <div v-if="!displayReferences(msg).length" class="reference-empty">本轮未返回可展示的知识库引用。</div>
            </div>
          </div>
        </div>
      </div>

      <div class="chat-input-card">
        <el-input
          v-model="chatInput"
          type="textarea"
          :rows="3"
          maxlength="1000"
          show-word-limit
          placeholder="例如：摩托车发动机火花塞标准间隙和安装扭矩是多少？"
        />
        <div class="input-actions chat-actions">
          <el-button :icon="Upload">上传图片</el-button>
          <el-button type="primary" :icon="Promotion" :loading="generating" @click="sendChat">发送</el-button>
        </div>
      </div>
    </main>

    <div v-if="previewImage" class="image-overlay" @click="closeImagePreview">
      <div class="image-preview" @click.stop>
        <button type="button" class="image-preview-close" @click="closeImagePreview">关闭</button>
        <img :src="resolveImageUrl(previewImage.imageUrl)" :alt="previewImage.title || '图片预览'" />
        <div class="image-preview-meta">
          <strong>{{ previewImage.title || `图片 ${previewImage.imageId}` }}</strong>
          <span v-if="previewImage.pageNo">第 {{ previewImage.pageNo }} 页</span>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Promotion, Upload } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import { createAuthenticatedAssetLoader, isProtectedAssetUrl } from '@/utils/authenticatedAsset'
import { renderMarkdown } from '@/utils/markdown'
import type { ChatImageEvidence, ChatReferenceEvidence } from '@/types'

let messageId = 1
type ChatUiMessage = {
  id: number
  role: 'user' | 'assistant'
  content: string
  streaming?: boolean
  referencesOpen?: boolean
  references?: ReferenceItem[]
  imageEvidences?: ChatImageEvidence[]
}

type ReferenceItem = {
  title: string
  source: string
  section: string
  summary: string
  kind: 'text' | 'image'
  imageUrl?: string
  viewerUrl?: string
  image?: ChatImageEvidence
}

const CHAT_MESSAGES_STORAGE_KEY = 'aifix:chat-view-messages'
const CHAT_CONVERSATION_STORAGE_KEY = 'aifix-chat-conversation-id'
const router = useRouter()
const generating = ref(false)
const chatInput = ref('')
const previewImage = ref<ChatImageEvidence | null>(null)
const authenticatedAssets = createAuthenticatedAssetLoader()
const authenticatedAssetVersion = ref(0)
const prompts = [
  '摩托车发动机火花塞标准间隙和安装扭矩是多少？请依据手册标明页码。',
  '摩托车发动机进气门和排气门的间隙标准值分别是多少？请标明页码。',
  '摩托车发动机安装完成后应加注多少机油？请区分是否更换精滤芯并标明页码。'
]
const chatMessages = ref<ChatUiMessage[]>([
  { id: messageId++, role: 'assistant', content: '请描述设备型号、故障现象、报警码或上传图片，我将结合知识库给出检修建议。' }
])

function cleanMessageContent(content: string) {
  const cleaned = String(content || '')
    .replace(/\r/g, '')
    .replace(/\{\{\s*IMG\s*:\s*[^}]+\s*\}\}/g, '')
    .replace(/\[TXT-[^\]]+\]/g, '')
    .replace(/\n?七、依据[\s\S]*?(?=\n八、参考图片|\n[一二三四五六七八九十]、|$)/g, '')
    .replace(/\n?八、参考图片[\s\S]*$/g, '')
    .replace(/\n?(依据|参考图片|引用知识来源)：[^\n]*/g, '')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  return compactLegacyDiagnostic(cleaned)
    .replace(/^(回复正文|初步判断|可能原因|风险等级|建议检查项|是否需要生成作业指引|下一步建议)：/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

function compactLegacyDiagnostic(content: string) {
  if (!(/[一二三四五六七八九十]+、(初步判断|可能原因|风险等级|建议检查项|下一步建议)/.test(content) || /回复正文：[\s\S]*初步判断：/.test(content))) return content
  const section = (title: string) => {
    const pattern = new RegExp(`(?:^|\\n)[一二三四五六七八九十]+、${title}\\n?([\\s\\S]*?)(?=\\n[一二三四五六七八九十]+、|$)`)
    const match = content.match(pattern)
    return match ? match[1].replace(/\n+/g, ' ').replace(/\s+/g, ' ').trim() : ''
  }
  const truncate = (value: string, limit: number) => value.length > limit ? `${value.slice(0, limit)}...` : value
  const cleanLine = (value: string) => String(value || '')
    .replace(/风险等级：\S+/g, '')
    .replace(/预期结果：.*$/g, '')
    .replace(/检查方法：/g, '')
    .replace(/\s+/g, ' ')
    .trim()
  const firstUseful = content
    .split(/\n+/)
    .map((line) => line.trim())
    .find((line) => line && !/^[一二三四五六七八九十]+、/.test(line) && !/^（/.test(line)) || ''
  const initial = section('初步判断')
  const checks = section('建议检查项')
  const next = section('下一步建议')
  const methods: string[] = []
  const methodPattern = /检查内容：([^。]*?)\s*检查方法：([\s\S]*?)(?=预期结果：|风险等级：|检查内容：|$)/g
  let match: RegExpExecArray | null
  while ((match = methodPattern.exec(checks))) {
    const title = cleanLine(match[1])
    const method = cleanLine(match[2])
    if (method && !/安全停机|冷却|停机与冷却/.test(title + method)) methods.push(method)
  }
  const safety = /运行中|高温|带电|停机|冷却/.test(content)
    ? '先停机、断电或熄火并等待冷却，确认无法误启动后再操作。'
    : truncate(firstUseful || initial, 120)
  if (methods.length) {
    return [
      safety,
      ...methods.slice(0, 6).map((item, index) => `${index + 1}. ${truncate(item, 120)}`),
      next ? `工单记录：${truncate(next, 120)}` : ''
    ].filter(Boolean).join('\n')
  }
  return [safety, truncate(initial || firstUseful, 220)].filter(Boolean).join('\n')
}

function sourceViewerParams(source?: ChatReferenceEvidence['sourceLocation']) {
  const viewerUrl = source?.viewerUrl || ''
  if (!viewerUrl) return {} as Record<string, string>
  try {
    const parsed = new URL(viewerUrl, window.location.origin)
    return {
      documentId: parsed.searchParams.get('documentId') || parsed.searchParams.get('id') || '',
      page: parsed.searchParams.get('page') || '',
      chunkId: parsed.searchParams.get('chunkId') || '',
      imageId: parsed.searchParams.get('imageId') || ''
    }
  } catch {
    return {} as Record<string, string>
  }
}

function buildReferenceViewerUrl(reference: ChatReferenceEvidence | ChatImageEvidence) {
  const source = reference.sourceLocation
  const paramsFromUrl = sourceViewerParams(source)
  const documentId = ('documentId' in reference ? reference.documentId : undefined) || source?.documentId || paramsFromUrl.documentId
  if (!documentId) return ''
  // Static detail pages are archived under frontend/del; references stay inside the official Vue workbench.
  return '/user'
}

function toReferenceItems(references?: Array<string | ChatReferenceEvidence>, images?: ChatImageEvidence[]): ReferenceItem[] {
  const textItems = (references || []).map((reference, index) => {
    if (typeof reference === 'string') {
      return {
        title: reference,
        section: `来源 ${index + 1}`,
        source: '知识库',
        summary: reference,
        kind: 'text' as const
      }
    }
    return {
      title: reference.title || `知识片段 ${reference.chunkId || index + 1}`,
      section: reference.pageNo ? `第 ${reference.pageNo} 页` : (reference.chunkId ? `片段 ${reference.chunkId}` : `来源 ${index + 1}`),
      source: reference.pageNo ? `知识库文档第 ${reference.pageNo} 页` : '知识库文本',
      summary: cleanReferenceSummary(reference.content, '已命中相关文本依据，可在知识库中查看原文。'),
      viewerUrl: buildReferenceViewerUrl(reference),
      kind: 'text' as const
    }
  })
  const imageItems = (images || []).map((image, index) => ({
    title: image.title || `图片 ${image.imageId || index + 1}`,
    section: image.pageNo ? `第 ${image.pageNo} 页` : `图片 ${image.imageId || index + 1}`,
    source: image.pageNo ? `知识库图片，第 ${image.pageNo} 页` : '知识库图片',
    summary: cleanReferenceSummary(image.content || image.sourceLocation?.sectionTitle, '知识库图片原文，点击查看所在文档页面。'),
    kind: 'image' as const,
    imageUrl: image.imageUrl,
    viewerUrl: buildReferenceViewerUrl(image),
    image
  }))
  return [...textItems, ...imageItems]
}

function displayReferences(msg: ChatUiMessage) {
  return msg.references || []
}

function resolveImageUrl(url: string) {
  const value = String(url || '').trim()
  if (!value || /^\{/.test(value)) return ''
  if (/\/api\/knowledge\/images\/\d+$/i.test(value)) return ''
  if (isProtectedAssetUrl(value)) {
    const cached = authenticatedAssets.get(value)
    if (!cached) {
      void authenticatedAssets.load(value).then((loadedUrl) => {
        if (loadedUrl) authenticatedAssetVersion.value += 1
      })
    }
    void authenticatedAssetVersion.value
    return cached
  }
  if (/^(https?:|data:|blob:)/i.test(value) || value.startsWith('/')) return value
  return `/${value.replace(/^\/+/, '')}`
}

function cleanReferenceSummary(value: string | undefined, fallback: string) {
  let text = String(value || '').trim()
  const descriptionMatch = text.match(/(?:^|\n)\s*description\s*[:：]\s*([\s\S]*)$/i)
  if (descriptionMatch) text = descriptionMatch[1].trim()
  text = text
    .replace(/(?:^|\n)\s*(imageType|pageNo|imageIndex|imageUrl|score|vectorId|metadata)\s*[:：].*/gi, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  if (!text || /^\s*[\{\[]/.test(text) || /\b(sourceLocation|metadataJson|bboxJson|relatedChunkIdsJson)\b/i.test(text)) {
    return fallback
  }
  return text.length > 180 ? `${text.slice(0, 180)}...` : text
}

function imageRefTitle(image: ChatImageEvidence) {
  const title = image.title || `图片 ${image.imageId}`
  return image.pageNo ? `${title}，第 ${image.pageNo} 页` : title
}

function openImagePreview(image: ChatImageEvidence) {
  previewImage.value = image
}

function closeImagePreview() {
  previewImage.value = null
}

async function openReference(url: string) {
  if (!url) return
  await router.push(url)
}

function handlePreviewKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && previewImage.value) {
    closeImagePreview()
  }
}

async function sendChat() {
  if (!chatInput.value.trim() || generating.value) return
  const message = chatInput.value
  chatMessages.value.push({ id: messageId++, role: 'user', content: message })
  const reply: ChatUiMessage = { id: messageId++, role: 'assistant', content: '', streaming: true, references: [], referencesOpen: false }
  chatMessages.value.push(reply)
  generating.value = true
  chatInput.value = ''
  try {
    const result = await api.chat({ message, conversationId: localStorage.getItem(CHAT_CONVERSATION_STORAGE_KEY) || undefined })
    const text = result.reply
    if (result.conversationId) localStorage.setItem(CHAT_CONVERSATION_STORAGE_KEY, result.conversationId)
    reply.imageEvidences = result.images || []
    reply.references = toReferenceItems(result.references, result.images)
    let i = 0
    const timer = window.setInterval(() => {
      reply.content += text[i] || ''
      i += 1
      if (i >= text.length) {
        window.clearInterval(timer)
        reply.streaming = false
        generating.value = false
      }
    }, 22)
  } catch (error) {
    reply.content = error instanceof Error ? error.message : '智能对话请求失败'
    reply.streaming = false
    generating.value = false
  }
}

function restoreMessages() {
  try {
    const rows = JSON.parse(localStorage.getItem(CHAT_MESSAGES_STORAGE_KEY) || '[]') as ChatUiMessage[]
    if (Array.isArray(rows) && rows.length) {
      chatMessages.value = rows.map((item) => ({ ...item, streaming: false, referencesOpen: false }))
      messageId = Math.max(...chatMessages.value.map((item) => Number(item.id) || 0), 0) + 1
    }
  } catch {
    localStorage.removeItem(CHAT_MESSAGES_STORAGE_KEY)
  }
}

watch(chatMessages, (rows) => {
  const persistable = rows
    .filter((item) => !item.streaming)
    .slice(-30)
    .map((item) => ({ ...item, referencesOpen: false }))
  localStorage.setItem(CHAT_MESSAGES_STORAGE_KEY, JSON.stringify(persistable))
}, { deep: true })

onMounted(() => {
  restoreMessages()
  window.addEventListener('keydown', handlePreviewKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handlePreviewKeydown)
  authenticatedAssets.revokeAll()
})
</script>

<style scoped>
.chat-layout {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 16px;
  height: calc(100vh - 72px);
}

.chat-side,
.chat-main {
  min-height: 0;
}

.chat-side {
  padding: 18px;
  align-self: start;
}

.chat-side h2 {
  margin: 8px 0;
  font-size: 22px;
}

.chat-side p {
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.quick-prompts {
  margin-top: 18px;
  display: grid;
  gap: 8px;
}

.quick-prompts button {
  min-height: 42px;
  padding: 10px 12px;
  text-align: left;
  border: 1px solid var(--soe-line);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.52);
  color: var(--soe-ink);
  cursor: pointer;
  transition: background-color 0.16s ease, border-color 0.16s ease, transform 0.16s ease;
}

.quick-prompts button:hover {
  transform: translateY(-1px);
  border-color: rgba(69, 220, 180, 0.42);
  background: rgba(69, 220, 180, 0.08);
}

.chat-main {
  display: grid;
  grid-template-rows: 1fr auto;
  overflow: hidden;
}

.chat-panel {
  padding: 18px;
  overflow-y: auto;
  display: grid;
  gap: 14px;
  align-content: start;
}

.chat-message {
  max-width: min(760px, 82%);
  padding: 13px 15px;
  border-radius: 14px;
  border: 1px solid var(--soe-line);
  background: rgba(255, 255, 255, 0.56);
  color: var(--soe-ink);
}

.chat-message p {
  margin: 6px 0 0;
  line-height: 1.7;
  color: var(--soe-ink-muted);
}

.message-content { word-break: break-word; }
.message-content :deep(p) { margin: 0 0 8px; }
.message-content :deep(p:last-child) { margin-bottom: 0; }
.message-content :deep(pre) { overflow-x: auto; margin: 8px 0; border-radius: 8px; background: #0f172a; padding: 11px; color: #e2e8f0; font-size: 12px; line-height: 1.6; white-space: pre; }
.message-content :deep(code) { border-radius: 4px; background: rgba(148, 163, 184, 0.18); padding: 1.5px 5px; font-family: ui-monospace, SFMono-Regular, Consolas, 'Courier New', monospace; font-size: 0.92em; }
.message-content :deep(pre code) { background: transparent; padding: 0; color: inherit; font-size: 12px; }
.message-content :deep(ul), .message-content :deep(ol) { margin: 8px 0 10px; padding-left: 22px; }
.message-content :deep(li) { margin: 3px 0; }
.message-content :deep(strong) { font-weight: 800; }
.message-content :deep(blockquote) { margin: 8px 0; border-left: 3px solid var(--soe-accent); background: rgba(69, 220, 180, 0.08); border-radius: 0 8px 8px 0; padding: 8px 12px; }
.message-content :deep(blockquote p:last-child) { margin-bottom: 0; }
.message-content :deep(h1), .message-content :deep(h2), .message-content :deep(h3), .message-content :deep(h4) { margin: 10px 0 6px; color: var(--soe-ink); line-height: 1.45; }
.message-content :deep(h1) { font-size: 16px; }.message-content :deep(h2) { font-size: 15px; }.message-content :deep(h3) { font-size: 14px; }.message-content :deep(h4) { font-size: 13px; }
.message-content :deep(a) { color: var(--soe-accent); text-decoration: underline; }
.message-content :deep(table) { margin: 8px 0; border-collapse: collapse; font-size: 12px; }
.message-content :deep(th), .message-content :deep(td) { border: 1px solid var(--soe-line); padding: 5px 9px; text-align: left; }
.message-content :deep(th) { background: rgba(148, 163, 184, 0.12); }

.knowledge-reference-box {
  margin-top: 12px;
  border-top: 1px solid var(--soe-line);
  padding-top: 10px;
}

.knowledge-reference-box > button {
  width: 100%;
  min-height: 34px;
  border: 1px solid rgba(69, 220, 180, 0.24);
  border-radius: 8px;
  background: rgba(69, 220, 180, 0.08);
  color: var(--soe-ink);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 10px;
  font-weight: 900;
}

.knowledge-reference-box em {
  color: var(--soe-accent);
  font-style: normal;
  font-size: 12px;
}

.reference-list {
  display: grid;
  gap: 8px;
  margin-top: 10px;
  max-height: 320px;
  overflow-y: auto;
  padding-right: 4px;
}

.reference-card,
.reference-empty {
  padding: 10px;
  border: 1px solid rgba(191, 219, 254, 0.7);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.62);
  box-shadow: 0 8px 18px rgba(15, 23, 42, 0.04);
}

.reference-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.reference-card-body {
  min-width: 0;
  flex: 1;
}

.reference-card strong {
  display: block;
  overflow: hidden;
  color: var(--soe-ink);
  font-size: 13px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reference-card em {
  display: block;
  margin-top: 2px;
  color: var(--soe-ink-soft);
  font-size: 12px;
  font-style: normal;
}

.reference-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 5px;
  flex-wrap: wrap;
}

.reference-meta b,
.reference-meta span {
  min-height: 18px;
  padding: 1px 7px;
  border-radius: 999px;
  background: rgba(148, 163, 184, 0.08);
  color: var(--soe-ink-muted);
  font-size: 10px;
}

.reference-meta b.text {
  border: 1px solid rgba(59, 130, 246, 0.18);
  background: rgba(59, 130, 246, 0.08);
  color: #1d4ed8;
}

.reference-meta b.image {
  border: 1px solid rgba(245, 158, 11, 0.2);
  background: rgba(245, 158, 11, 0.1);
  color: #b45309;
}

.reference-list p {
  display: -webkit-box;
  margin: 6px 0 0;
  overflow: hidden;
  color: var(--soe-ink-muted);
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.reference-open {
  margin-top: 8px;
  min-height: 26px;
  padding: 3px 8px;
  border: 1px solid rgba(59, 130, 246, 0.18);
  border-radius: 6px;
  background: rgba(59, 130, 246, 0.08);
  color: #1d4ed8;
  cursor: pointer;
  font-size: 11px;
  font-weight: 800;
}

.reference-image {
  width: 80px;
  height: 64px;
  flex-shrink: 0;
  padding: 0;
  border: 1px solid var(--soe-line);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
}

.reference-image img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.reference-empty {
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.image-ref {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin: 0 2px;
  padding: 4px 8px;
  border: 0;
  border-radius: 4px;
  background: #e3f2fd;
  color: #1565c0;
  font: inherit;
  line-height: 1;
  cursor: pointer;
  vertical-align: middle;
  transition: background-color 0.16s ease;
}

.image-ref:hover {
  background: #bbdefb;
}

.image-ref img {
  width: 24px;
  height: 24px;
  border-radius: 3px;
  object-fit: cover;
  background: rgba(255, 255, 255, 0.72);
}

.image-overlay {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: rgba(0, 0, 0, 0.8);
}

.image-preview {
  position: relative;
  display: grid;
  gap: 12px;
  justify-items: center;
}

.image-preview img {
  max-width: 90vw;
  max-height: 90vh;
  border-radius: 6px;
  object-fit: contain;
  background: #fff;
}

.image-preview-close {
  position: absolute;
  top: -44px;
  right: 0;
  padding: 7px 12px;
  border: 1px solid rgba(255, 255, 255, 0.42);
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
  cursor: pointer;
}

.image-preview-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  text-align: center;
}

.image-preview-meta span {
  color: rgba(255, 255, 255, 0.72);
}

.chat-message.user {
  justify-self: end;
  background: linear-gradient(180deg, rgba(91, 140, 255, 0.16), rgba(69, 220, 180, 0.08));
  border-color: rgba(91, 140, 255, 0.28);
}

.chat-message.assistant,
.chat-message.system {
  justify-self: start;
}

.chat-input-card {
  padding: 14px;
  border-top: 1px solid var(--soe-line);
  background: rgba(255, 255, 255, 0.42);
}

.chat-actions {
  margin-top: 12px;
}

@media (max-width: 920px) {
  .chat-layout {
    grid-template-columns: 1fr;
    height: auto;
    min-height: calc(100vh - 64px);
  }

  .chat-side {
    order: 2;
  }

  .chat-main {
    min-height: 620px;
  }
}

@media (max-width: 760px) {
  .chat-main {
    min-height: 540px;
  }

  .chat-message {
    max-width: 96%;
  }
}
</style>
