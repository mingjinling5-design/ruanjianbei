<template>
  <section class="not-found-page">
    <main class="not-found-panel">
      <span class="section-label">ROUTE CHECK</span>
      <h1>页面不存在</h1>
      <p>当前地址没有匹配到可用功能入口。可以返回工作台，或切换到对应登录入口重新进入系统。</p>
      <div class="route-info">
        <article>
          <span>当前路径</span>
          <strong>{{ route.fullPath }}</strong>
        </article>
        <article>
          <span>当前身份</span>
          <strong>{{ roleLabel }}</strong>
        </article>
      </div>
      <div class="actions">
        <el-button type="primary" @click="goHome">返回工作台</el-button>
        <el-button @click="goLogin">重新登录</el-button>
      </div>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const role = computed(() => localStorage.getItem('role') || '')
const roleLabel = computed(() => role.value === 'admin' ? '管理员' : role.value === 'user' ? '普通用户' : '未登录')

function goHome() {
  router.push(role.value === 'admin' ? '/admin/overview' : '/user/home')
}

function goLogin() {
  router.push(role.value === 'admin' ? '/admin/login' : '/user/login')
}
</script>

<style scoped>
.not-found-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  background: #f3f6fb;
  color: #0f172a;
}

.not-found-panel {
  width: min(720px, 100%);
  display: grid;
  gap: 18px;
  padding: clamp(24px, 5vw, 42px);
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 18px 42px rgba(15, 23, 42, 0.1);
}

.section-label {
  color: #16428c;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

h1 {
  margin: 0;
  font-size: clamp(34px, 6vw, 58px);
  line-height: 1.05;
}

p {
  max-width: 560px;
  margin: 0;
  color: #64748b;
  line-height: 1.75;
}

.route-info {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 160px;
  gap: 12px;
}

.route-info article {
  min-width: 0;
  display: grid;
  gap: 6px;
  padding: 12px;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #eff6ff;
}

.route-info span {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.route-info strong {
  overflow-wrap: anywhere;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

@media (max-width: 640px) {
  .route-info {
    grid-template-columns: 1fr;
  }

  .actions :deep(.el-button) {
    flex: 1;
  }
}
</style>
