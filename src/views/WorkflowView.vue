<template>
  <section class="page-section">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header"><span>标准化检修流程</span><el-tag type="warning">固定模板 + 大模型补充</el-tag></div>
      </template>

      <el-steps :active="activeStep" finish-status="success" align-center class="workflow-steps">
        <el-step v-for="step in repairSteps" :key="step.title" :title="step.title" />
      </el-steps>

      <div class="step-detail">
        <div class="risk-label">风险等级：{{ repairSteps[activeStep]?.risk }}</div>
        <h3>{{ repairSteps[activeStep]?.title }}</h3>
        <p>{{ repairSteps[activeStep]?.content }}</p>
        <el-alert :title="repairSteps[activeStep]?.tip" type="warning" show-icon :closable="false" />
        <div class="step-actions">
          <el-button :disabled="activeStep === 0" @click="activeStep--">上一步</el-button>
          <el-button type="primary" :disabled="activeStep === repairSteps.length - 1" @click="activeStep++">下一步</el-button>
        </div>
      </div>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { repairSteps } from '@/mock/data'

const activeStep = ref(0)
</script>

<style scoped>
.workflow-steps {
  margin: 20px 0 30px;
}

.step-detail {
  border: 1px solid #d9e2ec;
  border-radius: 16px;
  padding: 22px;
  background: #f8fbff;
}

.step-detail h3 {
  color: #102a43;
  margin-top: 8px;
}

.step-detail p {
  line-height: 1.8;
  color: #486581;
}

.risk-label {
  display: inline-flex;
  padding: 6px 10px;
  border-radius: 999px;
  background: #fff4e5;
  color: #ad5f00;
  font-size: 13px;
  font-weight: 700;
}

.step-actions {
  margin-top: 18px;
  justify-content: flex-end;
}
</style>
