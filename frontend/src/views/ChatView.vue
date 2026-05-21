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
          <p>{{ msg.content }}</p>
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
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { Promotion, Upload } from '@element-plus/icons-vue'
import { api } from '@/api/modules'

let messageId = 1
const generating = ref(false)
const chatInput = ref('DX-2025 电机控制柜运行时异响，温度升高，报警 E03')
const prompts = [
  'E03 报警且温升异常，如何排查？',
  '控制柜散热风扇异响，需要停机吗？',
  '检修完成后归档需要哪些信息？'
]
const chatMessages = ref([
  { id: messageId++, role: 'user', content: 'DX-2025 电机控制柜运行时异响，温度升高，报警 E03' },
  { id: messageId++, role: 'assistant', content: '根据知识库，建议先停机断电，检查轴承润滑状态、温度传感器与控制柜散热通道，并按标准流程记录检修结果。' }
])

async function sendChat() {
  if (!chatInput.value.trim() || generating.value) return
  const message = chatInput.value
  chatMessages.value.push({ id: messageId++, role: 'user', content: message })
  const reply = { id: messageId++, role: 'assistant', content: '' }
  chatMessages.value.push(reply)
  generating.value = true
  chatInput.value = ''
  try {
    const result = await api.chat({ message })
    const text = result.reply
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
