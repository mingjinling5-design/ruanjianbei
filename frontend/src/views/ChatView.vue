<template>
  <section class="page-section chat-layout">
    <aside class="chat-side data-panel">
      <div class="section-label">CONSULTATION</div>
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
          <p class="message-content">
            <template v-for="(segment, index) in parseMessageContent(msg)" :key="`${msg.id}-${index}`">
              <span v-if="segment.type === 'text'">{{ segment.text }}</span>
              <button
                v-else
                type="button"
                class="image-ref"
                :title="imageRefTitle(segment.image)"
                @click="openImagePreview(segment.image)"
              >
                <img :src="resolveImageUrl(segment.image.imageUrl)" :alt="segment.image.title || '图片引用'" />
                <span>查看图片</span>
              </button>
            </template>
          </p>
        </div>
      </div>

      <div class="chat-input-card">
        <el-input
          v-model="chatInput"
          type="textarea"
          :rows="3"
          maxlength="1000"
          show-word-limit
          placeholder="例如：DX-2025 电机控制柜运行时异响，温度升高，报警 E03"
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
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { Promotion, Upload } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import type { ChatImageEvidence } from '@/types'

let messageId = 1
type ChatUiMessage = {
  id: number
  role: 'user' | 'assistant'
  content: string
  imageEvidences?: ChatImageEvidence[]
}

type MessageSegment =
  | { type: 'text'; text: string }
  | { type: 'image'; image: ChatImageEvidence }

const generating = ref(false)
const chatInput = ref('')
const previewImage = ref<ChatImageEvidence | null>(null)
const prompts = [
  'DX-2025 电机控制柜运行时异响，温度升高，报警 E03',
  'VF-800 变频器输出频率不稳定，如何排查？',
  'RB-410 机器人关节运动卡顿，需要停机吗？'
]
const chatMessages = ref<ChatUiMessage[]>([
  { id: messageId++, role: 'assistant', content: '请描述设备型号、故障现象、报警码或上传图片，我将结合知识库给出检修建议。' }
])

function findImageEvidence(msg: ChatUiMessage, imageId: string) {
  return msg.imageEvidences?.find((image) => String(image.imageId) === imageId)
}

function parseMessageContent(msg: ChatUiMessage): MessageSegment[] {
  const segments: MessageSegment[] = []
  const pattern = /\{\{\s*IMG\s*:\s*(\d+)\s*\}\}/g
  let lastIndex = 0
  let match: RegExpExecArray | null

  while ((match = pattern.exec(msg.content)) !== null) {
    if (match.index > lastIndex) {
      segments.push({ type: 'text', text: msg.content.slice(lastIndex, match.index) })
    }

    const image = findImageEvidence(msg, match[1])
    if (image?.imageUrl) {
      segments.push({ type: 'image', image })
    } else {
      segments.push({ type: 'text', text: match[0] })
    }
    lastIndex = pattern.lastIndex
  }

  if (lastIndex < msg.content.length) {
    segments.push({ type: 'text', text: msg.content.slice(lastIndex) })
  }
  return segments.length ? segments : [{ type: 'text', text: msg.content }]
}

function resolveImageUrl(url: string) {
  if (/^(https?:|data:|blob:)/i.test(url) || url.startsWith('/')) return url
  return `/${url.replace(/^\/+/, '')}`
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

function handlePreviewKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && previewImage.value) {
    closeImagePreview()
  }
}

async function sendChat() {
  if (!chatInput.value.trim() || generating.value) return
  const message = chatInput.value
  chatMessages.value.push({ id: messageId++, role: 'user', content: message })
  const reply: ChatUiMessage = { id: messageId++, role: 'assistant', content: '' }
  chatMessages.value.push(reply)
  generating.value = true
  chatInput.value = ''
  try {
    const result = await api.chat({ message })
    const text = result.reply
    reply.imageEvidences = result.images || []
    let i = 0
    const timer = window.setInterval(() => {
      reply.content += text[i] || ''
      i += 1
      if (i >= text.length) {
        window.clearInterval(timer)
        generating.value = false
      }
    }, 22)
  } catch (error) {
    reply.content = error instanceof Error ? error.message : 'AI 瀵硅瘽璇锋眰澶辫触'
    generating.value = false
  }
}

onMounted(() => {
  window.addEventListener('keydown', handlePreviewKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handlePreviewKeydown)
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

.message-content {
  white-space: pre-wrap;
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
