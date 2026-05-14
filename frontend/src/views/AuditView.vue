<template>
  <section class="page-section">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>审核管理</span>
          <el-radio-group v-model="auditType" size="small" @change="loadRows">
            <el-radio-button label="全部" />
            <el-radio-button label="文档" />
            <el-radio-button label="案例" />
            <el-radio-button label="修正" />
          </el-radio-group>
        </div>
      </template>

      <el-table v-loading="loading" :data="auditRows" stripe>
        <el-table-column prop="title" label="审核内容" min-width="220" />
        <el-table-column prop="type" label="类型" width="120" />
        <el-table-column prop="submitter" label="提交人" width="120" />
        <el-table-column prop="time" label="提交时间" width="160" />
        <el-table-column prop="status" label="状态" width="120" />
        <el-table-column label="操作" width="190">
          <template #default="scope">
            <el-button link type="success" @click="approve(scope.row.id)">通过</el-button>
            <el-button link type="danger" @click="reject(scope.row.id)">驳回</el-button>
            <el-button link>详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import type { AuditRow } from '@/types'

const auditType = ref('全部')
const loading = ref(false)
const auditRows = ref<AuditRow[]>([])

async function loadRows() {
  loading.value = true
  try {
    auditRows.value = await api.getAuditList({ type: auditType.value })
  } finally {
    loading.value = false
  }
}

async function approve(id: string) {
  await api.approveAudit(id)
  ElMessage.success('已通过审核')
  await loadRows()
}

async function reject(id: string) {
  await api.rejectAudit(id, '资料信息不完整')
  ElMessage.warning('已驳回')
  await loadRows()
}

onMounted(loadRows)
</script>
