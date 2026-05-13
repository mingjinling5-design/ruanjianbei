<template>
  <section class="page-section">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>审核管理</span>
          <el-radio-group v-model="auditType" size="small">
            <el-radio-button label="全部" />
            <el-radio-button label="文档" />
            <el-radio-button label="案例" />
            <el-radio-button label="修正" />
          </el-radio-group>
        </div>
      </template>

      <el-table :data="auditRows" stripe>
        <el-table-column prop="title" label="审核内容" min-width="220" />
        <el-table-column prop="type" label="类型" width="120" />
        <el-table-column prop="submitter" label="提交人" width="120" />
        <el-table-column prop="time" label="提交时间" width="160" />
        <el-table-column label="操作" width="190">
          <template #default>
            <el-button link type="success">通过</el-button>
            <el-button link type="danger">驳回</el-button>
            <el-button link>详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { auditRows } from '@/mock/data'

const auditType = ref('全部')
</script>
