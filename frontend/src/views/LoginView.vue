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
        <h2>让现场检修、知识沉淀和审核流转跑在一张工作台上。</h2>
        <p>智维中枢面向国企设备运维场景，辅助一线人员快速查询手册、提交案例，并让审核与管理过程清晰留痕。</p>
      </div>

      <AnimatedCharactersLoginPanel
        :is-typing="typingField !== ''"
        :is-password-active="typingField === 'password' && Boolean(form.password)"
      />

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
            <button
              v-for="item in rolePresets"
              :key="item.username"
              type="button"
              :class="{ active: form.username === item.username }"
              @click="applyPreset(item.username)"
            >
              {{ item.label }}
            </button>
          </div>
          <el-form-item label="账号">
            <el-input
              v-model="form.username"
              placeholder="请输入账号"
              size="large"
              autocomplete="username"
              @focus="typingField = 'account'"
              @blur="typingField = ''"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              placeholder="请输入密码"
              size="large"
              show-password
              autocomplete="current-password"
              @focus="typingField = 'password'"
              @blur="typingField = ''"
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
import AnimatedCharactersLoginPanel from '@/components/ui/AnimatedCharactersLoginPanel.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: 'admin', password: '123456' })
const loading = ref(false)
const typingField = ref<'account' | 'password' | ''>('')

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
    radial-gradient(circle at 8% 4%, rgba(232, 215, 84, 0.18), transparent 24%),
    radial-gradient(circle at 92% 12%, rgba(108, 63, 245, 0.13), transparent 30%),
    linear-gradient(180deg, #fffaf1, #f7f1ff 48%, #fff7f2);
  background-size: 32px 32px, 32px 32px, auto, auto, auto;
  color: #2d2d2d;
}

.product-panel {
  position: relative;
  align-self: stretch;
  min-height: calc(100vh - 56px);
  padding: clamp(28px, 4vw, 56px);
  display: flex;
  flex-direction: column;
  gap: clamp(14px, 2.1vh, 22px);
  overflow: hidden;
  border: 1px solid rgba(188, 193, 188, 0.72);
  border-radius: 32px;
  background:
    radial-gradient(circle at 78% 18%, rgba(255, 155, 107, 0.28), transparent 31%),
    radial-gradient(circle at 12% 82%, rgba(232, 215, 84, 0.18), transparent 26%),
    linear-gradient(135deg, #7b50ff, #6238e8 46%, #4f2ac7);
  box-shadow: 0 38px 100px rgba(63, 43, 150, 0.24);
}

.product-panel::before {
  content: "";
  position: absolute;
  inset: 18px;
  border: 1px solid rgba(255, 255, 255, 0.14);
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
  background: rgba(255, 255, 255, 0.16);
  color: #fffaf1;
  font-weight: 800;
  box-shadow: 0 18px 42px rgba(20, 20, 19, 0.18);
}

.product-name {
  font-size: 20px;
  font-weight: 800;
  color: #fffaf1;
}

.product-subtitle {
  margin-top: 3px;
  color: rgba(255, 250, 241, 0.68);
  font-size: 12px;
  font-weight: 650;
}

.product-copy {
  position: relative;
  max-width: 620px;
  padding: clamp(18px, 3vh, 34px) 0 0;
}

.product-kicker {
  margin-bottom: 18px;
  color: rgba(255, 250, 241, 0.72);
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
}

.product-copy h2 {
  max-width: 580px;
  margin: 0;
  font-family: Georgia, "Times New Roman", "Microsoft YaHei", serif;
  font-size: clamp(34px, 4.4vw, 60px);
  font-weight: 400;
  line-height: 1.04;
  color: #fffaf1;
}

.product-copy p {
  max-width: 520px;
  margin: 22px 0 0;
  color: rgba(255, 250, 241, 0.78);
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
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.14);
  backdrop-filter: blur(12px);
}

.capability-item span {
  color: #e8d754;
  font-size: 22px;
  font-weight: 800;
}

.capability-item strong {
  color: rgba(255, 250, 241, 0.86);
  font-size: 13px;
}

.status-card {
  position: relative;
  margin-top: auto;
  padding: 16px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  border-radius: 18px;
  background: rgba(45, 35, 96, 0.64);
  color: #fffaf1;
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
  color: rgba(255, 250, 241, 0.72);
  font-size: 13px;
  line-height: 1.7;
}

.login-center {
  width: min(100% - 32px, 390px);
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
  border: 1px solid rgba(255, 255, 255, 0.84);
  border-radius: 24px;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.92), rgba(255, 249, 241, 0.84));
  box-shadow:
    0 32px 90px rgba(84, 57, 178, 0.16),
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
  background: linear-gradient(135deg, #6c3ff5, #ff9b6b);
  box-shadow:
    0 16px 40px rgba(108, 63, 245, 0.24),
    0 0 0 1px rgba(255, 255, 255, 0.58);
}

.brand-symbol span {
  position: absolute;
  inset: 21px 8px;
  border-radius: 999px;
  background: #fffaf1;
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
  color: #6c3ff5;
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
  color: #2d2d2d;
}

.login-heading p {
  max-width: 300px;
  margin: 12px 0 26px;
  color: #675f6c;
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
  border: 1px solid rgba(108, 63, 245, 0.16);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.58);
  color: #5a5362;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.role-presets button:hover {
  border-color: #6c3ff5;
  color: #2d2d2d;
}

.role-presets button.active {
  border-color: rgba(108, 63, 245, 0.78);
  background: #6c3ff5;
  color: #fffaf1;
  box-shadow: 0 10px 24px rgba(108, 63, 245, 0.18);
}

.login-form :deep(.el-form-item__label) {
  color: #2d2d2d;
  font-weight: 700;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 50px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow:
    0 0 0 1px rgba(108, 63, 245, 0.14) inset,
    0 10px 28px rgba(108, 63, 245, 0.06);
}

.login-form :deep(.el-input__inner) {
  color: #2d2d2d;
  font-weight: 650;
}

.login-form :deep(.el-input__inner::placeholder) {
  color: #81768f;
  font-weight: 500;
}

.login-form :deep(.el-input__password),
.login-form :deep(.el-input__suffix),
.login-form :deep(.el-input__suffix-inner) {
  color: #514760;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1px #6c3ff5 inset,
    0 0 0 4px rgba(108, 63, 245, 0.13),
    0 12px 30px rgba(108, 63, 245, 0.1);
}

.full-btn {
  width: 100%;
  min-height: 50px;
  margin-top: 6px;
  border-radius: 12px;
  background: #6c3ff5;
  border-color: #6c3ff5;
  box-shadow: 0 16px 34px rgba(108, 63, 245, 0.24);
  font-weight: 700;
}

.full-btn:hover,
.full-btn:focus {
  background: #5831d6;
  border-color: #5831d6;
}

.helper-row {
  margin-top: 18px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #675f6c;
  font-size: 14px;
}

.helper-row button,
.login-footer a {
  padding: 0;
  border: 0;
  background: transparent;
  color: #6c3ff5;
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
  color: #81768f;
  font-size: 13px;
}

.divider::before,
.divider::after {
  content: "";
  height: 1px;
  background: rgba(108, 63, 245, 0.14);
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
  border: 1px solid rgba(108, 63, 245, 0.14);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.72);
  color: #2d2d2d;
  font-size: 14px;
  font-weight: 650;
  cursor: pointer;
  box-shadow: 0 8px 24px rgba(20, 20, 19, 0.035);
  transition: transform 0.16s ease, background-color 0.16s ease, border-color 0.16s ease;
}

.sso-button:hover {
  transform: translateY(-1px);
  border-color: rgba(108, 63, 245, 0.34);
  background: #fff;
}

.sso-dot {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  background: #f2edff;
  color: #6c3ff5;
  font-size: 13px;
  font-weight: 700;
}

.login-footer {
  min-height: 56px;
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 10px;
  color: #756a82;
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
    padding: 24px 0 0;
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
