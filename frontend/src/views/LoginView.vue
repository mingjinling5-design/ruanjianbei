<template>
  <section class="login-page">
    <aside class="product-panel">
      <div class="product-brand">
        <div class="product-mark" aria-hidden="true">维</div>
        <div>
          <div class="product-name">智维中枢</div>
          <div class="product-subtitle">Maintenance Operations Hub</div>
        </div>
      </div>

      <div class="product-copy">
        <div class="product-kicker">MAINTENANCE OPERATIONS</div>
        <h2>让检修经验、知识台账和现场处置形成闭环。</h2>
        <p>面向国企设备运维场景，统一承载检修咨询、资料检索、维修手册解析、案例沉淀和审核流转。</p>
      </div>

      <div class="capability-grid">
        <div v-for="item in capabilities" :key="item.label" class="capability-item">
          <span>{{ item.value }}</span>
          <strong>{{ item.label }}</strong>
        </div>
      </div>

      <div class="status-card">
        <div>
          <span class="status-dot" />
          <strong>本地服务接口就绪</strong>
        </div>
        <p>已适配问答接口、PDF 手册上传和临时演示数据，后端完成后可平滑切换。</p>
      </div>
    </aside>

    <main class="login-center">
      <div class="login-card">
        <div class="brand-symbol" aria-hidden="true">
          <span />
          <span />
          <span />
          <span />
        </div>

        <div class="login-heading">
          <div class="login-kicker">智维中枢</div>
          <h1>欢迎回来</h1>
          <p>登录设备检修工作台，继续处理知识库、审核流和现场咨询。</p>
        </div>

        <el-form label-position="top" class="login-form" @submit.prevent>
          <div class="role-presets" aria-label="演示账号">
            <button v-for="item in rolePresets" :key="item.username" type="button" @click="applyPreset(item.username)">
              {{ item.label }}
            </button>
          </div>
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

const capabilities = [
  { value: '诊断', label: '辅助研判' },
  { value: 'PDF', label: '手册解析' },
  { value: '闭环', label: '审核留痕' }
]

const rolePresets = [
  { label: '维修人员', username: 'worker' },
  { label: '审核员', username: 'auditor' },
  { label: '管理员', username: 'admin' }
]

function applyPreset(username: string) {
  form.username = username
  form.password = '123456'
}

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
  grid-template-columns: minmax(420px, 0.95fr) minmax(390px, 0.72fr);
  grid-template-rows: 1fr auto;
  gap: 24px;
  padding: 28px;
  background:
    linear-gradient(rgba(28, 31, 29, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(28, 31, 29, 0.03) 1px, transparent 1px),
    radial-gradient(circle at 50% 6%, rgba(95, 104, 98, 0.14), transparent 31%),
    radial-gradient(circle at 12% 82%, rgba(28, 31, 29, 0.08), transparent 28%),
    #f3f4f2;
  background-size: 32px 32px, 32px 32px, auto, auto, auto;
  color: #141413;
}

.product-panel {
  position: relative;
  align-self: stretch;
  min-height: calc(100vh - 56px);
  padding: clamp(28px, 4vw, 56px);
  display: grid;
  align-content: space-between;
  overflow: hidden;
  border: 1px solid rgba(188, 193, 188, 0.72);
  border-radius: 32px;
  background:
    radial-gradient(circle at 76% 18%, rgba(95, 104, 98, 0.2), transparent 32%),
    radial-gradient(circle at 10% 88%, rgba(20, 20, 19, 0.14), transparent 30%),
    linear-gradient(135deg, rgba(255, 255, 255, 0.72), rgba(231, 233, 230, 0.76));
  box-shadow: 0 38px 100px rgba(39, 43, 40, 0.12);
}

.product-panel::before {
  content: "";
  position: absolute;
  inset: 18px;
  border: 1px solid rgba(20, 20, 19, 0.06);
  border-radius: 24px;
  pointer-events: none;
}

.product-brand {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
}

.product-mark {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  background: #141413;
  color: #f3f4f2;
  font-weight: 800;
  box-shadow: 0 18px 42px rgba(20, 20, 19, 0.18);
}

.product-name {
  font-size: 20px;
  font-weight: 800;
  color: #141413;
}

.product-subtitle {
  margin-top: 3px;
  color: #746d65;
  font-size: 12px;
  font-weight: 650;
}

.product-copy {
  position: relative;
  max-width: 620px;
  padding: 9vh 0;
}

.product-kicker {
  margin-bottom: 18px;
  color: #68716a;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
}

.product-copy h2 {
  max-width: 580px;
  margin: 0;
  font-family: Georgia, "Times New Roman", "Microsoft YaHei", serif;
  font-size: clamp(38px, 5vw, 68px);
  font-weight: 400;
  line-height: 1.04;
  color: #141413;
}

.product-copy p {
  max-width: 520px;
  margin: 22px 0 0;
  color: #514c46;
  font-size: 16px;
  line-height: 1.8;
}

.capability-grid {
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.capability-item {
  min-height: 96px;
  padding: 16px;
  display: grid;
  align-content: space-between;
  border: 1px solid rgba(188, 193, 188, 0.78);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.48);
  backdrop-filter: blur(12px);
}

.capability-item span {
  color: #5f6862;
  font-size: 22px;
  font-weight: 800;
}

.capability-item strong {
  color: #3d3d3a;
  font-size: 13px;
}

.status-card {
  position: relative;
  margin-top: 14px;
  padding: 16px;
  border: 1px solid rgba(216, 206, 194, 0.78);
  border-radius: 18px;
  background: rgba(20, 20, 19, 0.88);
  color: #f3f4f2;
}

.status-card div {
  display: flex;
  align-items: center;
  gap: 9px;
}

.status-dot {
  width: 9px;
  height: 9px;
  border-radius: 999px;
  background: #5db872;
  box-shadow: 0 0 16px rgba(93, 184, 114, 0.74);
}

.status-card p {
  margin: 8px 0 0;
  color: #c9c4bb;
  font-size: 13px;
  line-height: 1.7;
}

.login-center {
  width: min(100% - 32px, 360px);
  align-self: center;
  justify-self: center;
  display: grid;
  justify-items: center;
}

.login-card {
  position: relative;
  width: 100%;
  padding: 34px 30px 30px;
  display: grid;
  justify-items: center;
  border: 1px solid rgba(230, 223, 216, 0.88);
  border-radius: 24px;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.82), rgba(245, 240, 232, 0.78));
  box-shadow:
    0 32px 90px rgba(61, 61, 58, 0.12),
    0 1px 0 rgba(255, 255, 255, 0.9) inset;
  backdrop-filter: blur(18px);
}

.login-card::before {
  content: "";
  position: absolute;
  inset: 0 0 auto;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.96), transparent);
}

.brand-symbol {
  position: relative;
  width: 46px;
  height: 46px;
  margin-bottom: 22px;
  border-radius: 16px;
  background: #141413;
  box-shadow:
    0 16px 40px rgba(20, 20, 19, 0.18),
    0 0 0 1px rgba(20, 20, 19, 0.08);
}

.brand-symbol span {
  position: absolute;
  inset: 21px 8px;
  border-radius: 999px;
  background: #f3f4f2;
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

.login-heading {
  display: grid;
  justify-items: center;
  text-align: center;
}

.login-kicker {
  margin-bottom: 8px;
  color: #68716a;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
}

h1 {
  margin: 0;
  font-family: Georgia, "Times New Roman", "Microsoft YaHei", serif;
  font-size: 34px;
  font-weight: 400;
  line-height: 1.15;
  color: #141413;
}

.login-heading p {
  max-width: 300px;
  margin: 12px 0 26px;
  color: #5b5650;
  font-size: 14px;
  line-height: 1.7;
}

.login-form {
  width: 100%;
}

.role-presets {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-bottom: 16px;
}

.role-presets button {
  min-height: 34px;
  border: 1px solid rgba(188, 193, 188, 0.78);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.58);
  color: #555c57;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.role-presets button:hover {
  border-color: #5f6862;
  color: #1c1f1d;
}

.login-form :deep(.el-form-item__label) {
  color: #252523;
  font-weight: 700;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 50px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow:
    0 0 0 1px #d8cec2 inset,
    0 10px 28px rgba(20, 20, 19, 0.04);
}

.login-form :deep(.el-input__inner) {
  color: #141413;
  font-weight: 650;
}

.login-form :deep(.el-input__inner::placeholder) {
  color: #7a736a;
  font-weight: 500;
}

.login-form :deep(.el-input__password),
.login-form :deep(.el-input__suffix),
.login-form :deep(.el-input__suffix-inner) {
  color: #3d3d3a;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1px #5f6862 inset,
    0 0 0 4px rgba(95, 104, 98, 0.13),
    0 12px 30px rgba(95, 104, 98, 0.1);
}

.full-btn {
  width: 100%;
  min-height: 50px;
  margin-top: 6px;
  border-radius: 12px;
  background: #5f6862;
  border-color: #5f6862;
  box-shadow: 0 16px 34px rgba(95, 104, 98, 0.22);
  font-weight: 700;
}

.full-btn:hover,
.full-btn:focus {
  background: #3f4742;
  border-color: #3f4742;
}

.helper-row {
  margin-top: 18px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #5b5650;
  font-size: 14px;
}

.helper-row button,
.login-footer a {
  padding: 0;
  border: 0;
  background: transparent;
  color: #5f6862;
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
  color: #746d65;
  font-size: 13px;
}

.divider::before,
.divider::after {
  content: "";
  height: 1px;
  background: #d6dad4;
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
  border: 1px solid #d8cec2;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.72);
  color: #252523;
  font-size: 14px;
  font-weight: 650;
  cursor: pointer;
  box-shadow: 0 8px 24px rgba(20, 20, 19, 0.035);
  transition: transform 0.16s ease, background-color 0.16s ease, border-color 0.16s ease;
}

.sso-button:hover {
  transform: translateY(-1px);
  border-color: #cbbdaf;
  background: #fff;
}

.sso-dot {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  background: #e6e9e4;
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
  color: #6c6a64;
  font-size: 13px;
}

@media (max-width: 520px) {
  .login-center {
    width: min(100% - 28px, 360px);
  }

  .brand-symbol {
    margin-bottom: 20px;
  }

  h1 {
    font-size: 30px;
  }
}

@media (max-width: 980px) {
  .login-page {
    grid-template-columns: 1fr;
    padding: 16px;
  }

  .product-panel {
    min-height: auto;
    gap: 24px;
    padding: 24px;
  }

  .product-copy {
    padding: 24px 0 6px;
  }

  .product-copy h2 {
    font-size: 36px;
  }

  .login-center {
    width: min(100%, 390px);
    margin: 0 auto;
  }
}

@media (max-width: 640px) {
  .capability-grid {
    grid-template-columns: 1fr;
  }
}
</style>
