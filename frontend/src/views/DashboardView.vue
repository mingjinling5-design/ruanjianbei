<template>
  <section class="page-section">
    <div class="stat-grid">
      <article v-for="stat in dashboardStats" :key="stat.label" class="stat-card">
        <span>{{ stat.label }}</span>
        <strong>{{ stat.value }}</strong>
        <em>{{ stat.trend }}</em>
      </article>
    </div>

    <div class="two-column">
      <el-card class="clean-card" shadow="never">
        <template #header>
          <div class="card-header"><span>近七日检修趋势</span><el-tag size="small">ECharts 预留</el-tag></div>
        </template>
        <div class="chart-placeholder">
          <div v-for="(bar, index) in [42, 58, 36, 72, 66, 84, 61]" :key="index" class="bar" :style="{ height: bar + '%' }" />
        </div>
      </el-card>

      <el-card class="clean-card" shadow="never">
        <template #header>
          <div class="card-header"><span>待处理事项</span><el-button link type="primary">查看全部</el-button></div>
        </template>
        <div class="todo-list">
          <div v-for="todo in todos" :key="todo.title" class="todo-item">
            <el-tag :type="todo.type" size="small">{{ todo.status }}</el-tag>
            <span>{{ todo.title }}</span>
            <small>{{ todo.time }}</small>
          </div>
        </div>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { dashboardStats, todos } from '@/mock/data'
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 18px;
  display: grid;
  gap: 8px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #d9e2ec;
  border-radius: 18px;
  box-shadow: 0 12px 32px rgba(15, 43, 76, 0.06);
}

.stat-card span,
.stat-card em {
  color: #627d98;
  font-style: normal;
}

.stat-card strong {
  font-size: 30px;
  color: #0f2b4c;
}

.chart-placeholder {
  height: 280px;
  display: flex;
  align-items: end;
  gap: 12px;
  padding: 18px;
  background: linear-gradient(180deg, #f8fbff, #edf4fb);
  border-radius: 14px;
}

.bar {
  flex: 1;
  min-width: 18px;
  background: linear-gradient(180deg, #2f80ed, #0f2b4c);
  border-radius: 8px 8px 0 0;
}

.todo-list {
  display: grid;
  gap: 12px;
}

.todo-item {
  display: grid;
  grid-template-columns: auto 1fr auto;
  gap: 12px;
  align-items: center;
  padding: 12px;
  border: 1px solid #e5edf5;
  border-radius: 12px;
}

@media (max-width: 1080px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }

  .todo-item {
    grid-template-columns: 1fr;
  }
}
</style>
