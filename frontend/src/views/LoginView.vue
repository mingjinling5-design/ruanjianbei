<template>
  <section class="login-page">
    <main class="login-center">
      <div class="brand-symbol" aria-hidden="true">
        <span />
        <span />
        <span />
        <span />
      </div>

      <h1>欢迎回来</h1>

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
        <el-button type="primary" size="large" class="full-btn" :loading="loading" @click="handleLogin">
          继续
        </el-button>
      </el-form>

      <div class="helper-row">
        <span>没有账号？</span>
        <button type="button">联系管理员</button>
      </div>

      <div class="divider"><span>或</span></div>

      <div class="sso-list">
        <button v-for="item in ssoOptions" :key="item.label" type="button" class="sso-button">
          <span class="sso-dot">{{ item.short }}</span>
          <span>{{ item.label }}</span>
        </button>
      </div>
    </main>

    <footer class="login-footer">
      <a href="#">使用条款</a>
      <span>|</span>
      <a href="#">隐私政策</a>
    </footer>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: 'admin', password: '123456' })
const loading = ref(false)

const ssoOptions = [
  { label: '继续使用统一身份认证', short: '统' },
  { label: '继续使用短信验证码', short: '短' }
]

async function handleLogin() {
  if (loading.value) return
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    router.push('/app/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-rows: 1fr auto;
  background:
    radial-gradient(circle at 50% 8%, rgba(204, 120, 92, 0.08), transparent 32%),
    #faf9f5;
  color: #141413;
}

.login-center {
  width: min(100% - 32px, 360px);
  align-self: center;
  justify-self: center;
  display: grid;
  justify-items: center;
}

.brand-symbol {
  position: relative;
  width: 44px;
  height: 44px;
  margin-bottom: 30px;
}

.brand-symbol span {
  position: absolute;
  inset: 18px 3px;
  border-radius: 999px;
  background: #141413;
  transform-origin: center;
}

.brand-symbol span:nth-child(2) {
  transform: rotate(45deg);
}

.brand-symbol span:nth-child(3) {
  transform: rotate(90deg);
}

.brand-symbol span:nth-child(4) {
  transform: rotate(135deg);
}

h1 {
  margin: 0 0 28px;
  font-family: Georgia, "Times New Roman", "Microsoft YaHei", serif;
  font-size: 32px;
  font-weight: 400;
  line-height: 1.15;
  color: #141413;
}

.login-form {
  width: 100%;
}

.login-form :deep(.el-form-item__label) {
  color: #3d3d3a;
  font-weight: 500;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 48px;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 0 0 1px #e6dfd8 inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #cc785c inset;
}

.full-btn {
  width: 100%;
  min-height: 48px;
  margin-top: 4px;
  border-radius: 8px;
  background: #cc785c;
  border-color: #cc785c;
  font-weight: 600;
}

.full-btn:hover,
.full-btn:focus {
  background: #a9583e;
  border-color: #a9583e;
}

.helper-row {
  margin-top: 18px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #6c6a64;
  font-size: 14px;
}

.helper-row button,
.login-footer a {
  padding: 0;
  border: 0;
  background: transparent;
  color: #cc785c;
  font: inherit;
  cursor: pointer;
  text-decoration: none;
}

.divider {
  width: 100%;
  margin: 26px 0 18px;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 12px;
  color: #8e8b82;
  font-size: 13px;
}

.divider::before,
.divider::after {
  content: "";
  height: 1px;
  background: #e6dfd8;
}

.sso-list {
  width: 100%;
  display: grid;
  gap: 10px;
}

.sso-button {
  min-height: 48px;
  width: 100%;
  padding: 0 14px;
  display: grid;
  grid-template-columns: 28px 1fr 28px;
  align-items: center;
  gap: 10px;
  border: 1px solid #e6dfd8;
  border-radius: 8px;
  background: #fff;
  color: #252523;
  font-size: 14px;
  cursor: pointer;
}

.sso-button:hover {
  background: #f5f0e8;
}

.sso-dot {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  background: #efe9de;
  color: #3d3d3a;
  font-size: 13px;
  font-weight: 700;
}

.login-footer {
  min-height: 56px;
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 10px;
  color: #8e8b82;
  font-size: 13px;
}

@media (max-width: 520px) {
  .login-center {
    width: min(100% - 28px, 360px);
  }

  .brand-symbol {
    margin-bottom: 24px;
  }

  h1 {
    font-size: 30px;
  }
}
</style>
