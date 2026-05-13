<template>
  <section class="page-section chat-layout">
    <div class="chat-panel">
      <div class="chat-message system">
        <strong>智能检修助手</strong>
        <p>请描述设备型号、故障现象、报警码或上传图片，我将结合知识库给出检修建议。</p>
      </div>

      <div v-for="msg in chatMessages" :key="msg.id" class="chat-message" :class="msg.role">
        <strong>{{ msg.role === 'user' ? '维修人员' : '智能助手' }}</strong>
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
        <el-button>上传图片</el-button>
        <el-button type="primary" :loading="generating" @click="sendChat">发送并生成</el-button>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'

let messageId = 1
const generating = ref(false)
const chatInput = ref('DX-2025 电机控制柜运行时异响，温度升高，报警 E03')
const chatMessages = ref([
  { id: messageId++, role: 'user', content: 'DX-2025 电机控制柜运行时异响，温度升高，报警 E03' },
  { id: messageId++, role: 'assistant', content: '根据知识库，建议先停机断电，检查轴承润滑状态、温度传感器与控制柜散热通道，并按标准流程记录检修结果。' }
])

function sendChat() {
  if (!chatInput.value.trim() || generating.value) return
  chatMessages.value.push({ id: messageId++, role: 'user', content: chatInput.value })
  const reply = { id: messageId++, role: 'assistant', content: '' }
  chatMessages.value.push(reply)
  generating.value = true
  const text = '已识别设备型号 DX-2025。疑似故障为轴承润滑不足或温度传感器异常。请执行停机断电、故障码复核、散热通道检查、轴承状态检查、试运行记录五步流程。'
  let i = 0
  const timer = window.setInterval(() => {
    reply.content += text[i] || ''
    i += 1
    if (i >= text.length) {
      window.clearInterval(timer)
      generating.value = false
    }
  }, 28)
  chatInput.value = ''
}
</script>

<style scoped>
.chat-layout {
  display: grid;
  grid-template-rows: 1fr auto;
  gap: 16px;
  height: calc(100vh - 88px);
}

.chat-panel,
.chat-input-card {
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #d9e2ec;
  border-radius: 18px;
  box-shadow: 0 12px 32px rgba(15, 43, 76, 0.06);
}

.chat-panel {
  padding: 18px;
  overflow-y: auto;
  display: grid;
  gap: 14px;
  align-content: start;
}

.chat-message {
  max-width: 78%;
  padding: 14px 16px;
  border-radius: 16px;
  border: 1px solid #d9e2ec;
  background: #fff;
}

.chat-message p {
  margin: 6px 0 0;
  line-height: 1.7;
}

.chat-message.user {
  justify-self: end;
  background: #eaf3ff;
}

.chat-message.assistant,
.chat-message.system {
  justify-self: start;
}

.chat-input-card {
  padding: 16px;
}

.chat-actions {
  margin-top: 12px;
}

@media (max-width: 760px) {
  .chat-layout {
    height: auto;
    min-height: calc(100vh - 80px);
  }

  .chat-panel {
    min-height: 420px;
  }

  .chat-message {
    max-width: 96%;
  }
}
</style>
