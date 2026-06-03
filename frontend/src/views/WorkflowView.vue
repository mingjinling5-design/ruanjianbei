<template>
  <section class="page-section workflow-page">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>标准化检修流程</span>
          <el-tag type="warning" effect="plain">固定模板 + 大模型补充</el-tag>
        </div>
      </template>

      <el-steps :active="activeStep" finish-status="success" align-center class="workflow-steps">
        <el-step v-for="step in repairSteps" :key="step.title" :title="step.title" />
      </el-steps>

      <div class="step-detail">
        <div class="risk-label" :class="riskClass">风险等级：{{ repairSteps[activeStep]?.risk }}</div>
        <h3>{{ repairSteps[activeStep]?.title }}</h3>
        <p>{{ repairSteps[activeStep]?.content }}</p>
        <el-alert :title="repairSteps[activeStep]?.tip" type="warning" show-icon :closable="false" />
        <div class="step-actions">
          <el-button :disabled="activeStep === 0" @click="activeStep--">上一步</el-button>
          <el-button type="primary" :disabled="activeStep === repairSteps.length - 1" @click="activeStep++">下一步</el-button>
        </div>
      </div>
    </el-card>

    <aside class="data-panel standard-panel">
      <div class="section-label">STANDARD</div>
      <h3>作业留痕要求</h3>
      <ul>
        <li>停机断电、挂牌上锁必须拍照留证。</li>
        <li>故障码、传感器读数和处理过程需完整归档。</li>
        <li>模型建议仅作为辅助，关键结论需人工审核。</li>
      </ul>
    </aside>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api } from '@/api/modules'
import type { RepairStep } from '@/types'

const activeStep = ref(0)
const repairSteps = ref<RepairStep[]>([])
const riskClass = computed(() => `risk-${repairSteps.value[activeStep.value]?.risk || '低'}`)

onMounted(async () => {
  repairSteps.value = await api.getRepairSteps()
})
</script>

<style scoped>
.workflow-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 16px;
}

.workflow-steps {
  margin: 20px 0 30px;
}

.step-detail {
  border: 1px solid var(--soe-line);
  border-radius: 16px;
  padding: 22px;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.055), rgba(255, 255, 255, 0.02)),
    var(--soe-surface-muted);
}

.step-detail h3 {
  color: var(--soe-ink);
  margin-top: 10px;
  font-size: 24px;
}

.step-detail p {
  line-height: 1.8;
  color: var(--soe-ink-muted);
}

.risk-label {
  display: inline-flex;
  padding: 6px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.045);
  color: var(--soe-ink-muted);
  border: 1px solid var(--soe-line);
  font-size: 13px;
  font-weight: 700;
}

.risk-高 {
  color: var(--soe-danger);
  border-color: rgba(225, 108, 108, 0.32);
  background: rgba(225, 108, 108, 0.08);
}

.risk-中 {
  color: var(--soe-warning);
  border-color: rgba(227, 173, 88, 0.32);
  background: rgba(227, 173, 88, 0.08);
}

.step-actions {
  margin-top: 18px;
  justify-content: flex-end;
}

.standard-panel {
  padding: 18px;
  align-self: start;
}

.standard-panel h3 {
  margin: 8px 0 12px;
}

.standard-panel ul {
  margin: 0;
  padding-left: 18px;
  color: var(--soe-ink-muted);
  line-height: 1.9;
}

@media (max-width: 980px) {
  .workflow-page {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .workflow-steps {
    overflow-x: auto;
    padding-bottom: 8px;
  }

  .workflow-steps :deep(.el-step__title) {
    font-size: 12px;
  }
}
</style>
