<template>
  <section class="page-section">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>知识库管理</span>
          <div class="header-actions">
            <el-input v-model="keyword" placeholder="搜索手册 / 案例 / 设备型号" clearable class="search-input" />
            <el-button type="primary">上传手册</el-button>
          </div>
        </div>
      </template>

      <el-table :data="knowledgeRows" stripe>
        <el-table-column prop="title" label="资料名称" min-width="180" />
        <el-table-column prop="device" label="关联设备" min-width="150" />
        <el-table-column prop="type" label="类型" width="120" />
        <el-table-column prop="status" label="状态" width="120">
          <template #default="scope">
            <el-tag :type="scope.row.status === '已入库' ? 'success' : 'warning'">{{ scope.row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190">
          <template #default>
            <el-button link type="primary">查看</el-button>
            <el-button link>编辑</el-button>
            <el-button link type="danger">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { knowledgeRows } from '@/mock/data'

const keyword = ref('')
</script>

<style scoped>
.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.search-input {
  width: 260px;
}

@media (max-width: 760px) {
  .search-input {
    width: 100%;
  }
}
</style>
