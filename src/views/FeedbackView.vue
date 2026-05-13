<template>
  <section class="page-section">
    <div class="feedback-grid">
      <el-card v-for="item in feedbackRows" :key="item.question" class="clean-card" shadow="never">
        <div class="section-label">模型纠错</div>
        <h3>{{ item.question }}</h3>
        <p class="muted-text">原回答：{{ item.answer }}</p>
        <el-input type="textarea" :rows="3" :model-value="item.fixed" />
        <div class="input-actions feedback-actions">
          <el-button>保存草稿</el-button>
          <el-button type="primary">提交审核</el-button>
        </div>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { feedbackRows } from '@/mock/data'
</script>

<style scoped>
.feedback-actions {
  margin-top: 14px;
}
</style>
