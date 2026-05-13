<template>
  <section class="login-page">
    <div class="login-card">
      <div class="section-label">SYSTEM ACCESS</div>
      <h1>设备检修知识检索与作业系统</h1>
      <p>面向国企设备运维场景，提供多模态检索、标准化作业、案例沉淀与模型纠错闭环。</p>

      <el-form label-position="top" class="login-form">
        <el-form-item label="账号">
          <el-input v-model="form.username" placeholder="请输入账号" size="large" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" placeholder="请输入密码" size="large" show-password />
        </el-form-item>
        <el-button type="primary" size="large" class="full-btn" @click="handleLogin">登录系统</el-button>
      </el-form>
    </div>

    <div class="login-info-panel">
      <div class="panel-title">国产化部署目标</div>
      <p>前端打包为 dist，可部署到银河麒麟服务器 Nginx；后端 Spring Boot 打包 jar，在 LoongArch JDK 环境运行。</p>
      <div class="info-stat"><strong>10</strong><span>核心页面</span></div>
      <div class="info-stat"><strong>3</strong><span>权限角色</span></div>
      <div class="info-stat"><strong>4</strong><span>业务闭环</span></div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: 'admin', password: '123456' })

function handleLogin() {
  auth.login(form.username)
  router.push('/app/dashboard')
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  padding: 24px;
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(320px, 0.8fr);
  gap: 20px;
  align-items: center;
  background:
    radial-gradient(circle at 20% 0%, rgba(47, 128, 237, 0.12), transparent 28%),
    linear-gradient(180deg, #f8fbff 0%, #edf3f9 100%);
}

.login-card,
.login-info-panel {
  border-radius: 22px;
  border: 1px solid #d9e2ec;
  box-shadow: 0 18px 50px rgba(15, 43, 76, 0.1);
}

.login-card {
  background: rgba(255, 255, 255, 0.94);
  padding: clamp(26px, 5vw, 56px);
}

.login-card h1 {
  max-width: 760px;
  margin: 14px 0;
  font-size: clamp(32px, 5vw, 58px);
  line-height: 1.12;
  color: #0f2b4c;
}

.login-card p {
  max-width: 640px;
  color: #486581;
  line-height: 1.8;
}

.login-form {
  max-width: 440px;
  margin-top: 28px;
}

.full-btn {
  width: 100%;
}

.login-info-panel {
  min-height: 540px;
  padding: 30px;
  display: grid;
  align-content: center;
  gap: 18px;
  background: #0f2b4c;
  color: #fff;
}

.panel-title {
  font-size: 24px;
  font-weight: 800;
}

.login-info-panel p {
  color: rgba(255, 255, 255, 0.7);
  line-height: 1.8;
}

.info-stat {
  padding: 18px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.info-stat strong {
  font-size: 42px;
}

@media (max-width: 860px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-info-panel {
    min-height: auto;
  }
}
</style>
