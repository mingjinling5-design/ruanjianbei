<template>
  <section class="login-page">
    <div class="login-shell">
      <div class="login-brand">
        <div class="brand-mark">国</div>
        <span>国企检修智能中台</span>
      </div>

      <div class="login-card">
        <div class="section-label">SECURE ACCESS</div>
        <h1>登录系统</h1>
        <p>面向设备运维、知识沉淀、审核流转和智能辅助检修的统一工作台。</p>

        <el-form label-position="top" class="login-form" @submit.prevent>
          <el-form-item label="账号">
            <el-input v-model="form.username" placeholder="请输入账号" size="large" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              placeholder="请输入密码"
              size="large"
              show-password
              autocomplete="current-password"
            />
          </el-form-item>
          <el-button type="primary" size="large" class="full-btn" @click="handleLogin">
            进入工作台
          </el-button>
        </el-form>

        <div class="login-footer">
          <span>演示账号：admin</span>
          <span>国产化环境可部署</span>
        </div>
      </div>
    </div>

    <aside class="login-info-panel">
      <div class="panel-header">
        <span class="panel-kicker">TODAY</span>
        <strong>设备检修态势</strong>
      </div>
      <div class="insight-grid">
        <div class="insight-item">
          <span>待处理工单</span>
          <strong>24</strong>
          <em>较昨日 -8%</em>
        </div>
        <div class="insight-item">
          <span>知识命中率</span>
          <strong>91.6%</strong>
          <em>已审核语料</em>
        </div>
      </div>
      <div class="timeline">
        <div v-for="item in timeline" :key="item.title" class="timeline-item">
          <span>{{ item.time }}</span>
          <strong>{{ item.title }}</strong>
          <p>{{ item.desc }}</p>
        </div>
      </div>
    </aside>
  </section>
</template>

<script setup lang="ts">
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: 'admin', password: '123456' })

const timeline = [
  { time: '09:20', title: 'DX-2025 控制柜预警', desc: '温升异常，已匹配二级检修流程。' },
  { time: '10:05', title: '案例审核通过', desc: 'E03 报警处理案例已入库。' },
  { time: '11:30', title: '模型回答复核', desc: '2 条反馈进入审核队列。' }
]

function handleLogin() {
  auth.login(form.username)
  router.push('/app/dashboard')
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(420px, 0.95fr) minmax(360px, 0.7fr);
  background: #fff;
}

.login-shell {
  min-height: 100vh;
  display: grid;
  grid-template-rows: auto 1fr;
  padding: 28px;
}

.login-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-weight: 800;
  color: var(--soe-ink);
}

.brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 4px;
  background: var(--soe-accent);
  color: #fff;
}

.login-card {
  width: min(100%, 420px);
  align-self: center;
  justify-self: center;
}

.login-card h1 {
  margin: 12px 0 8px;
  font-size: 34px;
  line-height: 1.18;
  color: var(--soe-ink);
}

.login-card p {
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.login-form {
  margin-top: 28px;
}

.full-btn {
  width: 100%;
}

.login-footer {
  margin-top: 18px;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.login-info-panel {
  min-height: 100vh;
  padding: 32px;
  display: grid;
  align-content: center;
  gap: 18px;
  background:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    #17202a;
  background-size: 28px 28px;
  color: #fff;
}

.panel-header {
  display: grid;
  gap: 8px;
}

.panel-kicker {
  color: rgba(255, 255, 255, 0.52);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.panel-header strong {
  font-size: 26px;
}

.insight-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.insight-item,
.timeline {
  border: 1px solid rgba(255, 255, 255, 0.12);
  background: rgba(255, 255, 255, 0.06);
  border-radius: 6px;
}

.insight-item {
  padding: 16px;
  display: grid;
  gap: 8px;
}

.insight-item span,
.insight-item em {
  color: rgba(255, 255, 255, 0.62);
  font-style: normal;
  font-size: 13px;
}

.insight-item strong {
  font-size: 30px;
}

.timeline {
  display: grid;
  padding: 8px 0;
}

.timeline-item {
  padding: 14px 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.timeline-item:last-child {
  border-bottom: 0;
}

.timeline-item span {
  color: rgba(255, 255, 255, 0.54);
  font-size: 12px;
}

.timeline-item strong {
  display: block;
  margin-top: 6px;
}

.timeline-item p {
  margin: 6px 0 0;
  color: rgba(255, 255, 255, 0.66);
  line-height: 1.6;
}

@media (max-width: 880px) {
  .login-page {
    grid-template-columns: 1fr;
    background: #f8fafc;
  }

  .login-shell {
    min-height: auto;
    padding: 20px;
  }

  .login-card {
    margin: 56px 0 24px;
    padding: 20px;
    background: #fff;
    border: 1px solid var(--soe-line);
    border-radius: 8px;
  }

  .login-info-panel {
    min-height: auto;
    padding: 20px;
  }
}

@media (max-width: 520px) {
  .login-card {
    width: 100%;
  }

  .login-footer,
  .insight-grid {
    grid-template-columns: 1fr;
    display: grid;
  }
}
</style>
