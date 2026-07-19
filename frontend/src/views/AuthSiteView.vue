<template>
  <section class="auth-page" :class="portal">
    <nav class="auth-topbar">
      <div class="brand-mark">
        <span class="brand-icon">智</span>
        <strong>智能设备检修系统</strong>
      </div>
      <div class="portal-switch">
        <router-link :class="{ active: portal === 'user' }" to="/user/login">普通用户登录</router-link>
        <router-link :class="{ active: portal === 'admin' }" to="/admin/login">管理员登录</router-link>
      </div>
    </nav>

    <main class="auth-main">
      <section class="auth-intro">
        <div class="section-kicker">{{ portal === 'admin' ? 'ADMIN CONSOLE' : 'USER WORKBENCH' }}</div>
        <h1>{{ heroTitle }}</h1>
        <p>{{ heroSubtitle }}</p>
        <div class="quick-stats">
          <article>
            <span>真实登录</span>
              <strong>安全令牌</strong>
          </article>
          <article>
            <span>入口隔离</span>
            <strong>{{ portal === 'admin' ? '管理端' : '员工端' }}</strong>
          </article>
          <article>
            <span>页面体系</span>
              <strong>新版界面</strong>
          </article>
        </div>
      </section>

      <aside class="auth-panel">
        <div class="panel-head">
          <div>
            <span>{{ modeLabel }}</span>
            <h2>{{ title }}</h2>
          </div>
          <em>{{ portal === 'admin' ? '平台治理中心' : '维修人员工作台' }}</em>
        </div>

        <el-form class="auth-form" label-position="top" @submit.prevent="submit">
          <template v-if="mode === 'register'">
            <el-form-item label="登录账号">
              <el-input v-model.trim="form.username" size="large" placeholder="3-64 位字母、数字或下划线" autocomplete="username" />
            </el-form-item>
            <el-form-item label="姓名">
              <el-input v-model.trim="form.realName" size="large" placeholder="请输入真实姓名" autocomplete="name" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model.trim="form.phone" size="large" placeholder="请输入 11 位手机号" autocomplete="tel" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model.trim="form.email" size="large" placeholder="可选，用于账号找回" autocomplete="email" />
            </el-form-item>
            <el-form-item label="班组/部门">
              <el-input v-model.trim="form.groupName" size="large" placeholder="例如：设备管理部一组" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="form.password" size="large" show-password placeholder="至少 6 位，建议包含字母和数字" autocomplete="new-password" />
            </el-form-item>
            <el-form-item label="确认密码">
              <el-input v-model="form.confirmPassword" size="large" show-password placeholder="再次输入密码" autocomplete="new-password" />
            </el-form-item>
          </template>

          <template v-else-if="mode === 'forgot'">
            <el-form-item label="登录账号">
              <el-input v-model="form.username" size="large" placeholder="请输入登录账号" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="form.phone" size="large" placeholder="请输入注册手机号" />
            </el-form-item>
          </template>

          <template v-else>
            <el-form-item label="登录账号">
              <el-input v-model="form.username" size="large" :placeholder="portal === 'admin' ? 'admin' : 'worker'" />
            </el-form-item>
            <el-form-item label="登录密码">
              <el-input v-model="form.password" size="large" show-password placeholder="123456" />
            </el-form-item>
          </template>

          <el-button native-type="submit" type="primary" size="large" class="submit-btn" :loading="loading">
            {{ submitText }}
          </el-button>
        </el-form>

        <div class="auth-actions">
          <router-link v-if="portal === 'user' && mode !== 'register'" to="/user/register">注册普通用户</router-link>
          <router-link v-if="portal === 'user' && mode !== 'forgot'" to="/user/forgot">忘记密码</router-link>
          <router-link v-if="mode !== 'login'" :to="portal === 'admin' ? '/admin/login' : '/user/login'">返回登录</router-link>
        </div>
      </aside>
    </main>
  </section>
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
const portal = computed<Role>(() => (route.path.startsWith('/admin') ? 'admin' : 'user'))
const mode = computed(() => String(route.meta.mode || 'login'))
const form = reactive({
  username: 'worker',
  realName: '',
  phone: '13800001111',
  email: '',
  groupName: '',
  password: '123456',
  confirmPassword: ''
})

watch(portal, (nextPortal, previousPortal) => {
  const previousDefault = previousPortal === 'admin' ? 'admin' : 'worker'
  if (!previousPortal || form.username === previousDefault) {
    form.username = nextPortal === 'admin' ? 'admin' : 'worker'
  }
}, { immediate: true })

watch(mode, (nextMode) => {
  if (nextMode === 'register') {
    form.username = ''
    form.realName = ''
    form.phone = ''
    form.email = ''
    form.groupName = ''
    form.password = ''
    form.confirmPassword = ''
  } else if (nextMode === 'login') {
    form.confirmPassword = ''
  }
}, { immediate: true })

const modeLabel = computed(() => (mode.value === 'register' ? 'REGISTER' : mode.value === 'forgot' ? 'RESET PASSWORD' : 'LOGIN'))
const title = computed(() => {
  if (mode.value === 'register') return '注册普通用户'
  if (mode.value === 'forgot') return '找回密码'
  return portal.value === 'admin' ? '管理员登录' : '普通用户登录'
})
const submitText = computed(() => (mode.value === 'register' ? '注册并进入' : mode.value === 'forgot' ? '发送重置链接' : '登录'))
const heroTitle = computed(() => portal.value === 'admin' ? '统一监管工单、设备、用户和知识库。' : '从智能对话到工单闭环，一线维修只进这一页。')
const heroSubtitle = computed(() => portal.value === 'admin'
  ? '管理员端只处理平台治理任务，不混入普通用户工作台。'
  : '普通用户端聚焦现场检修、知识检索、智能问答和个人经验沉淀。')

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
      router.push('/user/home')
      return
    }
    if (mode.value === 'forgot') {
      const result = await api.resetPassword({ username: form.username, phone: form.phone })
      const response = result as { message?: string; accepted?: boolean }
      ElMessage.info(response?.message || '找回密码请求已提交，请根据后端返回状态继续处理')
      router.push('/user/login')
      return
    }
    await auth.login(form.username, form.password, portal.value)
    router.push(portal.value === 'admin' ? '/admin/overview' : '/user/home')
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
.auth-page {
  min-height: 100vh;
  background: #f0f2f5;
  color: #0f172a;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Microsoft YaHei", sans-serif;
}

.auth-topbar {
  height: 56px;
  padding: 0 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #16428c;
  color: #fff;
  box-shadow: 0 8px 22px rgba(22, 66, 140, 0.18);
}

.brand-mark,
.portal-switch,
.quick-stats {
  display: flex;
  align-items: center;
}

.brand-mark {
  gap: 12px;
}

.brand-icon {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.16);
  font-weight: 900;
}

.brand-mark strong {
  font-size: 20px;
  letter-spacing: 0;
}

.portal-switch {
  gap: 4px;
  font-size: 14px;
  font-weight: 800;
}

.portal-switch a {
  min-height: 36px;
  display: inline-flex;
  align-items: center;
  padding: 0 14px;
  border-radius: 8px;
  color: rgba(255, 255, 255, 0.82);
  text-decoration: none;
}

.portal-switch a:hover,
.portal-switch a.active {
  color: #fff;
  background: rgba(255, 255, 255, 0.16);
}

.auth-main {
  min-height: calc(100vh - 56px);
  display: grid;
  grid-template-columns: minmax(0, 1fr) 430px;
  gap: 24px;
  align-items: center;
  padding: clamp(24px, 5vw, 56px);
}

.auth-intro,
.auth-panel {
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 14px 36px rgba(15, 23, 42, 0.08);
}

.auth-intro {
  min-height: 430px;
  padding: clamp(28px, 5vw, 54px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  overflow: hidden;
  position: relative;
}

.auth-intro::after {
  content: "";
  position: absolute;
  inset: auto -80px -120px auto;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  background: rgba(59, 130, 246, 0.1);
}

.section-kicker,
.panel-head span {
  color: #2563eb;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.auth-intro h1 {
  max-width: 760px;
  margin: 14px 0 12px;
  font-size: clamp(34px, 5vw, 58px);
  line-height: 1.08;
  letter-spacing: 0;
}

.auth-intro p {
  max-width: 660px;
  margin: 0;
  color: #64748b;
  font-size: 16px;
  line-height: 1.8;
}

.quick-stats {
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 34px;
}

.quick-stats article {
  min-width: 148px;
  padding: 14px;
  border: 1px solid #dbeafe;
  border-radius: 10px;
  background: #eff6ff;
}

.quick-stats span {
  display: block;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.quick-stats strong {
  display: block;
  margin-top: 8px;
  color: #1d4ed8;
  font-size: 20px;
}

.auth-panel {
  padding: 26px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 22px;
}

.panel-head h2 {
  margin: 8px 0 0;
  font-size: 26px;
}

.panel-head em {
  margin-top: 2px;
  padding: 6px 10px;
  border: 1px solid #bfdbfe;
  border-radius: 999px;
  background: #eff6ff;
  color: #2563eb;
  font-size: 12px;
  font-style: normal;
  font-weight: 900;
  white-space: nowrap;
}

.auth-form {
  display: grid;
  gap: 2px;
}

.submit-btn {
  width: 100%;
  min-height: 46px;
  margin-top: 8px;
  border-color: #2563eb;
  background: #2563eb;
  color: #fff;
  font-weight: 900;
}

.submit-btn:hover {
  border-color: #1d4ed8;
  background: #1d4ed8;
}

.auth-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 18px;
}

.auth-actions a {
  color: #2563eb;
  text-decoration: none;
  font-size: 13px;
  font-weight: 800;
}

.auth-actions a:hover {
  color: #1d4ed8;
  text-decoration: underline;
}

.auth-panel :deep(.el-form-item__label) {
  color: #334155;
  font-weight: 800;
}

.auth-panel :deep(.el-input__wrapper) {
  min-height: 44px;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 0 0 1px #dbe3ef inset;
}

.auth-panel :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #2563eb inset, 0 0 0 3px rgba(37, 99, 235, 0.12);
}

.auth-panel :deep(.el-input__inner) {
  color: #0f172a;
  font-weight: 700;
}

@media (max-width: 900px) {
  .auth-topbar {
    height: auto;
    min-height: 56px;
    padding: 12px;
    flex-wrap: wrap;
    gap: 12px;
  }

  .portal-switch {
    width: 100%;
    overflow-x: auto;
  }

  .auth-main {
    grid-template-columns: 1fr;
    padding: 16px;
  }

  .auth-intro {
    min-height: auto;
  }
}
</style>
