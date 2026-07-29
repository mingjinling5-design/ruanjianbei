<template>
  <main class="auth-shell" :class="[`portal-${portal}`, `mode-${mode}`]">
    <section class="brand-side">
      <div class="industrial-backdrop" aria-hidden="true">
        <span class="machine-ring ring-one" />
        <span class="machine-ring ring-two" />
        <span class="machine-line line-one" />
        <span class="machine-line line-two" />
      </div>

      <router-link class="brand" :to="portal === 'admin' ? '/admin/login' : '/user/login'">
        <span class="brand-symbol"><i class="fa-solid fa-cube" /></span>
        <span>智能设备检修系统</span>
      </router-link>

      <div class="hero-content">
        <span class="hero-kicker">
          <i :class="portal === 'admin' ? 'fa-solid fa-shield-halved' : 'fa-solid fa-robot'" />
          {{ portal === 'admin' ? 'ADMIN CONSOLE' : 'USER WORKBENCH' }}
        </span>
        <h1>{{ heroTitle }}<br><strong>{{ heroAccent }}</strong></h1>
        <p>{{ heroSubtitle }}</p>

        <div class="feature-grid">
          <article v-for="feature in features" :key="feature.title" class="feature-card">
            <span :class="['feature-icon', feature.tone]"><i :class="feature.icon" /></span>
            <h2>{{ feature.title }}</h2>
            <p>{{ feature.description }}</p>
          </article>
        </div>
      </div>

      <footer>© 2026 智能设备检修系统. 保留所有权利.</footer>
    </section>

    <section class="form-side">
      <router-link class="mobile-brand" :to="portal === 'admin' ? '/admin/login' : '/user/login'">
        <span class="brand-symbol"><i class="fa-solid fa-cube" /></span>
        <span>智能设备检修系统</span>
      </router-link>

      <div class="auth-card">
        <header class="card-head">
          <span>{{ modeLabel }}</span>
          <h2>{{ title }}</h2>
          <p>{{ panelSubtitle }}</p>
        </header>

        <nav class="portal-tabs" v-if="mode === 'login'" aria-label="登录入口">
          <router-link to="/user/login" :class="{ active: portal === 'user' }">员工入口</router-link>
          <router-link to="/admin/login" :class="{ active: portal === 'admin' }">管理入口</router-link>
        </nav>

        <form class="auth-form" @submit.prevent="submit">
          <template v-if="mode === 'register'">
            <label class="field">
              <span>登录账号</span>
              <div class="input-wrap"><i class="fa-regular fa-user" /><input v-model.trim="form.username" autocomplete="username" placeholder="3-64 位字母、数字或下划线"></div>
            </label>
            <div class="field-row">
              <label class="field"><span>姓名</span><div class="input-wrap"><i class="fa-regular fa-id-card" /><input v-model.trim="form.realName" autocomplete="name" placeholder="真实姓名"></div></label>
              <label class="field"><span>手机号</span><div class="input-wrap"><i class="fa-solid fa-mobile-screen" /><input v-model.trim="form.phone" autocomplete="tel" placeholder="11 位手机号"></div></label>
            </div>
            <label class="field"><span>班组 / 部门</span><div class="input-wrap"><i class="fa-solid fa-people-group" /><input v-model.trim="form.groupName" placeholder="例如：设备管理部一组"></div></label>
            <div class="field-row">
              <label class="field"><span>密码</span><div class="input-wrap"><i class="fa-solid fa-lock" /><input v-model="form.password" type="password" autocomplete="new-password" placeholder="至少 6 位"></div></label>
              <label class="field"><span>确认密码</span><div class="input-wrap"><i class="fa-solid fa-lock" /><input v-model="form.confirmPassword" type="password" autocomplete="new-password" placeholder="再次输入"></div></label>
            </div>
          </template>

          <template v-else-if="mode === 'forgot'">
            <label class="field">
              <span>登录账号</span>
              <div class="input-wrap"><i class="fa-regular fa-user" /><input v-model.trim="form.username" autocomplete="username" placeholder="请输入登录账号"></div>
            </label>
            <label class="field">
              <span>注册手机号</span>
              <div class="input-wrap"><i class="fa-solid fa-mobile-screen" /><input v-model.trim="form.phone" autocomplete="tel" placeholder="请输入注册手机号"></div>
            </label>
          </template>

          <template v-else>
            <label class="field">
              <span>登录账号</span>
              <div class="input-wrap"><i class="fa-regular fa-user" /><input v-model.trim="form.username" autocomplete="username" :placeholder="portal === 'admin' ? '请输入管理员账号' : '请输入工号或账号'"></div>
            </label>
            <label class="field">
              <span>登录密码</span>
              <div class="input-wrap">
                <i class="fa-solid fa-lock" />
                <input v-model="form.password" :type="showPassword ? 'text' : 'password'" autocomplete="current-password" placeholder="请输入密码">
                <button class="password-toggle" type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">
                  <i :class="showPassword ? 'fa-regular fa-eye-slash' : 'fa-regular fa-eye'" />
                </button>
              </div>
            </label>
            <div class="login-options">
              <label class="remember"><input v-model="rememberAccount" type="checkbox"><span>记住账号</span></label>
              <router-link v-if="portal === 'user'" to="/user/forgot">忘记密码？</router-link>
            </div>
          </template>

          <button class="submit-button" type="submit" :disabled="loading">
            <i v-if="loading" class="fa-solid fa-spinner fa-spin" />
            <span>{{ loading ? '正在处理…' : submitText }}</span>
            <i v-if="!loading" class="fa-solid fa-arrow-right" />
          </button>
        </form>

        <div class="auth-actions">
          <template v-if="mode === 'login'">
            <span v-if="portal === 'user'">还没有账号？ <router-link to="/user/register">注册普通用户</router-link></span>
            <span v-else>普通员工请使用 <router-link to="/user/login">员工入口</router-link></span>
          </template>
          <router-link v-else :to="portal === 'admin' ? '/admin/login' : '/user/login'"><i class="fa-solid fa-arrow-left" /> 返回登录</router-link>
        </div>

        <p class="support-line"><i class="fa-regular fa-circle-question" /> 遇到问题？请联系系统管理员协助</p>
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import { useAuthStore } from '@/stores/auth'
import type { Role } from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const showPassword = ref(false)
const rememberAccount = ref(localStorage.getItem('remember-login-account') === 'true')
const portal = computed<Role>(() => (route.path.startsWith('/admin') ? 'admin' : 'user'))
const mode = computed(() => String(route.meta.mode || 'login'))
const form = reactive({
  username: '',
  realName: '',
  phone: '',
  email: '',
  groupName: '',
  password: '',
  confirmPassword: ''
})

const features = computed(() => portal.value === 'admin' ? [
  { icon: 'fa-solid fa-list-check', tone: 'blue', title: '全局工单治理', description: '分派、跟踪与闭环，全流程清晰可见。' },
  { icon: 'fa-solid fa-shield-halved', tone: 'indigo', title: '安全合规审计', description: '许可复核与操作留痕，守住作业底线。' },
  { icon: 'fa-solid fa-chart-line', tone: 'teal', title: '运营数据洞察', description: '设备、人员与质量指标统一分析。' }
] : [
  { icon: 'fa-solid fa-book-atlas', tone: 'blue', title: '知识速查与问答', description: '手册、图纸与经验知识，一问即达。' },
  { icon: 'fa-solid fa-route', tone: 'indigo', title: '报修与全景工单', description: '故障上报、任务处置，全程可视。' },
  { icon: 'fa-solid fa-laptop-medical', tone: 'teal', title: '设备生命周期', description: '状态监测、预测维护与运行分析。' }
])

watch(portal, (nextPortal) => {
  if (mode.value !== 'login') return
  const storageKey = `login-account:${nextPortal}`
  form.username = localStorage.getItem(storageKey) || (import.meta.env.VITE_USE_MOCK === 'true' ? (nextPortal === 'admin' ? 'admin' : 'worker') : '')
  form.password = import.meta.env.VITE_USE_MOCK === 'true' ? '123456' : ''
}, { immediate: true })

watch(mode, (nextMode) => {
  showPassword.value = false
  if (nextMode !== 'login') {
    form.username = ''
    form.realName = ''
    form.phone = ''
    form.email = ''
    form.groupName = ''
    form.password = ''
    form.confirmPassword = ''
  }
}, { immediate: true })

const modeLabel = computed(() => (mode.value === 'register' ? 'CREATE ACCOUNT' : mode.value === 'forgot' ? 'ACCOUNT RECOVERY' : 'SECURE LOGIN'))
const title = computed(() => {
  if (mode.value === 'register') return '创建员工账号'
  if (mode.value === 'forgot') return '找回登录密码'
  return portal.value === 'admin' ? '管理员登录' : '系统登录'
})
const panelSubtitle = computed(() => {
  if (mode.value === 'register') return '填写资料后即可进入维修人员工作台'
  if (mode.value === 'forgot') return '验证账号与预留手机号以继续处理'
  return portal.value === 'admin' ? '进入平台治理与设备运营中心' : '欢迎回到一线维修人员工作台'
})
const submitText = computed(() => (mode.value === 'register' ? '注册并进入系统' : mode.value === 'forgot' ? '提交找回请求' : '登录系统'))
const heroTitle = computed(() => portal.value === 'admin' ? '统筹全局运营' : '智能赋能')
const heroAccent = computed(() => portal.value === 'admin' ? '让设备管理更高效' : '设备维保新纪元')
const heroSubtitle = computed(() => portal.value === 'admin'
  ? '统一管理设备、工单、人员与知识资产，用可信数据支撑每一次运营决策。'
  : '基于 RAG 智能检索技术，融合设备手册与现场经验，让每一次检修都有专家知识相伴。')

async function submit() {
  const validationMessage = validateForm()
  if (validationMessage) {
    ElMessage.warning(validationMessage)
    return
  }

  loading.value = true
  try {
    if (mode.value === 'register') {
      const result = await api.register({
        username: form.username,
        password: form.password,
        realName: form.realName,
        phone: form.phone,
        email: form.email,
        groupName: form.groupName
      })
      auth.token = result.token
      auth.username = result.username
      auth.role = result.role
      localStorage.setItem('token', result.token)
      localStorage.setItem('username', result.username)
      localStorage.setItem('role', result.role)
      ElMessage.success('注册成功，已进入系统')
      await router.push('/user/home')
      return
    }
    if (mode.value === 'forgot') {
      const result = await api.resetPassword({ username: form.username, phone: form.phone })
      const response = result as { message?: string; accepted?: boolean }
      ElMessage.info(response?.message || '找回密码请求已提交，请根据后端返回状态继续处理')
      await router.push('/user/login')
      return
    }
    await auth.login(form.username, form.password, portal.value)
    const accountKey = `login-account:${portal.value}`
    localStorage.setItem('remember-login-account', String(rememberAccount.value))
    if (rememberAccount.value) localStorage.setItem(accountKey, form.username)
    else localStorage.removeItem(accountKey)
    await router.push(portal.value === 'admin' ? '/admin/overview' : '/user/home')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '登录失败，请检查账号和密码')
  } finally {
    loading.value = false
  }
}

function validateForm() {
  if (mode.value === 'register') {
    if (!/^[A-Za-z0-9_@.-]{3,64}$/.test(form.username)) return '请输入 3-64 位登录账号，可包含字母、数字、下划线、点、横线或 @'
    if (!form.realName.trim()) return '请输入姓名'
    if (!/^1[3-9]\d{9}$/.test(form.phone)) return '请输入有效的 11 位手机号'
    if (form.email && !/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(form.email)) return '请输入有效的邮箱地址'
    if (form.password.length < 6 || form.password.length > 64) return '密码长度需在 6 到 64 位之间'
    if (form.password !== form.confirmPassword) return '两次输入的密码不一致'
    return ''
  }
  if (!form.username.trim()) return '请输入登录账号'
  if (mode.value !== 'forgot' && !form.password) return '请输入登录密码'
  if (mode.value === 'forgot' && !/^1[3-9]\d{9}$/.test(form.phone)) return '请输入注册手机号'
  return ''
}
</script>

<style scoped>
.auth-shell {
  --primary: #16428c;
  --primary-dark: #0b285b;
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(560px, 3fr) minmax(430px, 2fr);
  overflow: hidden;
  background: #fff;
  color: #172033;
  font-family: Inter, "PingFang SC", "Microsoft YaHei", sans-serif;
}

.portal-admin { --primary: #173766; --primary-dark: #0b2046; }

.brand-side {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  padding: clamp(34px, 5vw, 72px);
  overflow: hidden;
  background:
    linear-gradient(90deg, rgba(228, 239, 255, .96) 0%, rgba(244, 248, 253, .87) 58%, rgba(255, 255, 255, .76) 100%),
    url('/images/login-industrial.jpg') center / cover no-repeat,
    linear-gradient(140deg, #dceaff, #fff);
}

.industrial-backdrop { position: absolute; inset: 0; opacity: .6; pointer-events: none; }
.industrial-backdrop::before {
  content: ""; position: absolute; inset: 0;
  background:
    linear-gradient(rgba(22, 66, 140, .045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(22, 66, 140, .045) 1px, transparent 1px);
  background-size: 42px 42px;
  mask-image: linear-gradient(to right, transparent, #000 42%, #000);
}
.machine-ring { position: absolute; border: 44px solid rgba(22, 66, 140, .08); border-radius: 50%; box-shadow: 0 0 0 18px rgba(22, 66, 140, .035); }
.ring-one { width: 430px; height: 430px; right: -150px; top: 12%; }
.ring-two { width: 210px; height: 210px; right: 18%; bottom: -80px; border-width: 26px; }
.machine-line { position: absolute; height: 2px; background: linear-gradient(90deg, transparent, rgba(22, 66, 140, .25), transparent); transform: rotate(-32deg); }
.line-one { width: 65%; right: -5%; top: 34%; }
.line-two { width: 45%; right: 5%; top: 65%; }

.brand, .mobile-brand { position: relative; z-index: 2; display: inline-flex; align-items: center; gap: 13px; width: max-content; color: var(--primary); text-decoration: none; font-size: 21px; font-weight: 850; }
.brand-symbol { width: 42px; height: 42px; display: grid; place-items: center; color: var(--primary); }
.brand-symbol i { font-size: 36px; }

.hero-content { position: relative; z-index: 1; width: 100%; max-width: 860px; margin: auto 0; padding: 56px 0 42px; }
.hero-kicker { display: inline-flex; align-items: center; gap: 8px; padding: 7px 13px; border: 1px solid rgba(255,255,255,.9); border-radius: 999px; background: rgba(255,255,255,.66); color: var(--primary); box-shadow: 0 6px 18px rgba(22,66,140,.08); font-size: 12px; font-weight: 850; letter-spacing: .09em; backdrop-filter: blur(10px); }
.hero-content h1 { margin: 25px 0 18px; color: #111827; font-size: clamp(42px, 5vw, 68px); line-height: 1.12; letter-spacing: -.045em; font-weight: 850; }
.hero-content h1 strong { color: var(--primary); font-weight: inherit; }
.hero-content > p { max-width: 690px; margin: 0; color: #526174; font-size: 17px; line-height: 1.85; }

.feature-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; margin-top: 44px; }
.feature-card { min-height: 174px; padding: 20px; border: 1px solid rgba(255,255,255,.8); border-radius: 18px; background: rgba(255,255,255,.7); box-shadow: 0 12px 32px rgba(18,54,108,.08); backdrop-filter: blur(14px); transition: transform .25s ease, box-shadow .25s ease; }
.feature-card:hover { transform: translateY(-4px); box-shadow: 0 18px 38px rgba(18,54,108,.13); }
.feature-icon { width: 42px; height: 42px; display: grid; place-items: center; margin-bottom: 15px; border-radius: 12px; font-size: 18px; }
.feature-icon.blue { background: #e9f2ff; color: #2563eb; }
.feature-icon.indigo { background: #eef0ff; color: #4f46e5; }
.feature-icon.teal { background: #e7f8f5; color: #0f8f7d; }
.feature-card h2 { margin: 0 0 7px; color: #172033; font-size: 15px; }
.feature-card p { margin: 0; color: #718096; font-size: 12px; line-height: 1.65; }
.brand-side footer { position: relative; z-index: 1; color: #7c899a; font-size: 12px; }

.form-side { position: relative; min-height: 100vh; display: grid; place-items: center; padding: 48px clamp(34px, 5vw, 76px); background: #fff; box-shadow: -20px 0 50px rgba(16, 39, 74, .055); }
.mobile-brand { display: none; }
.auth-card { width: min(100%, 410px); }
.mode-register .auth-card { width: min(100%, 520px); }
.portal-tabs { display: grid; grid-template-columns: 1fr 1fr; gap: 5px; margin-bottom: 24px; padding: 5px; border-radius: 12px; background: #f2f5f9; }
.portal-tabs a { padding: 10px 12px; border-radius: 9px; color: #79869a; text-align: center; text-decoration: none; font-size: 13px; font-weight: 750; transition: .2s ease; }
.portal-tabs a.active { background: #fff; color: var(--primary); box-shadow: 0 3px 12px rgba(20,46,86,.1); }
.card-head { margin-bottom: 29px; }
.card-head > span { color: var(--primary); font-size: 11px; font-weight: 850; letter-spacing: .13em; }
.card-head h2 { margin: 9px 0 7px; color: #111827; font-size: 31px; letter-spacing: -.02em; }
.card-head p { margin: 0; color: #8792a3; font-size: 13px; }
.auth-form { display: grid; gap: 19px; }
.field { display: grid; gap: 8px; min-width: 0; }
.field > span { color: #3c4759; font-size: 13px; font-weight: 700; }
.field-row { display: grid; grid-template-columns: 1fr 1fr; gap: 13px; }
.input-wrap { min-height: 50px; display: flex; align-items: center; gap: 12px; padding: 0 14px; border: 1px solid #dce2ea; border-radius: 12px; background: #f8fafc; color: #a1aaba; transition: border-color .2s, box-shadow .2s, background .2s; }
.input-wrap:focus-within { border-color: var(--primary); background: #fff; color: var(--primary); box-shadow: 0 0 0 3px rgba(22,66,140,.1); }
.input-wrap > i { width: 17px; text-align: center; }
.input-wrap input { width: 100%; min-width: 0; padding: 14px 0; border: 0; outline: 0; background: transparent; color: #1e293b; font-size: 14px; }
.input-wrap input::placeholder { color: #a8b0bd; }
.password-toggle { width: 30px; height: 30px; flex: 0 0 auto; border: 0; background: transparent; color: #8792a3; cursor: pointer; }
.login-options { display: flex; align-items: center; justify-content: space-between; margin-top: -3px; font-size: 13px; }
.remember { display: inline-flex; align-items: center; gap: 8px; color: #667085; cursor: pointer; }
.remember input { width: 16px; height: 16px; accent-color: var(--primary); }
.login-options a, .auth-actions a { color: var(--primary); font-weight: 700; text-decoration: none; }
.login-options a:hover, .auth-actions a:hover { text-decoration: underline; }
.submit-button { min-height: 52px; display: flex; align-items: center; justify-content: center; gap: 10px; width: 100%; margin-top: 5px; border: 0; border-radius: 12px; background: var(--primary); color: #fff; box-shadow: 0 12px 24px rgba(22,66,140,.24); cursor: pointer; font-size: 14px; font-weight: 800; transition: transform .18s, background .18s, box-shadow .18s; }
.submit-button i:last-child { margin-left: 3px; font-size: 12px; transition: transform .18s; }
.submit-button:hover:not(:disabled) { background: var(--primary-dark); box-shadow: 0 15px 30px rgba(22,66,140,.3); transform: translateY(-1px); }
.submit-button:hover:not(:disabled) i:last-child { transform: translateX(3px); }
.submit-button:active:not(:disabled) { transform: scale(.99); }
.submit-button:disabled { opacity: .7; cursor: wait; }
.auth-actions { margin-top: 24px; color: #8b95a5; text-align: center; font-size: 13px; }
.auth-actions > a { display: inline-flex; align-items: center; gap: 7px; }
.support-line { margin: 35px 0 0; padding-top: 22px; border-top: 1px solid #edf0f4; color: #9aa3b1; text-align: center; font-size: 12px; }

@media (max-width: 1100px) {
  .auth-shell { grid-template-columns: minmax(470px, 1.25fr) minmax(410px, 1fr); }
  .brand-side { padding: 36px; }
  .feature-grid { grid-template-columns: 1fr; gap: 10px; }
  .feature-card { min-height: 0; display: grid; grid-template-columns: 42px 1fr; column-gap: 13px; padding: 14px; }
  .feature-icon { grid-row: 1 / 3; margin: 0; }
  .feature-card h2 { align-self: end; }
  .feature-card p { align-self: start; }
}

@media (max-width: 850px) {
  .auth-shell { display: block; min-height: 100vh; overflow: auto; background: linear-gradient(145deg, #eef5ff, #fff 48%); }
  .brand-side { display: none; }
  .form-side { min-height: 100vh; padding: 110px 24px 45px; background: transparent; box-shadow: none; }
  .mobile-brand { position: absolute; top: 30px; left: 30px; display: inline-flex; font-size: 17px; }
  .mobile-brand .brand-symbol { width: 36px; height: 36px; }
  .mobile-brand .brand-symbol i { font-size: 26px; }
  .auth-card { padding: 28px; border: 1px solid rgba(255,255,255,.9); border-radius: 22px; background: rgba(255,255,255,.92); box-shadow: 0 20px 60px rgba(22,66,140,.12); }
  .portal-tabs { margin-bottom: 28px; }
}

@media (max-width: 520px) {
  .form-side { padding: 92px 14px 24px; place-items: start center; }
  .mobile-brand { top: 24px; left: 20px; }
  .auth-card { padding: 22px 18px; }
  .card-head h2 { font-size: 27px; }
  .field-row { grid-template-columns: 1fr; }
  .mode-register .form-side { padding-top: 86px; }
}

@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after { scroll-behavior: auto !important; transition-duration: .01ms !important; }
}
</style>
