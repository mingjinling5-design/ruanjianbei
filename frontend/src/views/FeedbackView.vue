<template>
  <section class="page-section">
    <div class="feedback-grid">
      <el-card v-for="item in feedbackRows" :key="item.id" class="clean-card" shadow="never">
        <div class="section-label">模型纠错</div>
        <h3>{{ item.question }}</h3>
        <p class="muted-text">原回答：{{ item.answer }}</p>
        <el-input v-model="item.fixed" type="textarea" :rows="3" />
        <div class="input-actions feedback-actions">
          <el-button>保存草稿</el-button>
          <el-button type="primary" @click="submit(item)">提交审核</el-button>
        </div>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import type { FeedbackRow } from '@/types'

const feedbackRows = ref<FeedbackRow[]>([])

async function submit(item: FeedbackRow) {
  await api.submitFeedback(item.id, item.fixed)
  ElMessage.success('已提交审核')
}

onMounted(async () => {
  feedbackRows.value = await api.getFeedbackList()
})
</script>

<style scoped>
.feedback-actions {
  margin-top: 14px;
}
</style>
