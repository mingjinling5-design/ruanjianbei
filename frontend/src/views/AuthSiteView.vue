<template>
  <section class="auth-site" :class="portal">
    <aside class="auth-visual">
      <div class="brand">
        <span>{{ portal === 'admin' ? '管' : '维' }}</span>
        <div>
          <strong>{{ portal === 'admin' ? '管理员网页' : '普通用户网页' }}</strong>
          <small>{{ portal === 'admin' ? 'Maintenance Admin Site' : 'Maintenance User Site' }}</small>
        </div>
      </div>
      <div class="visual-copy">
        <p>{{ portal === 'admin' ? 'ADMIN ONLY' : 'USER PORTAL' }}</p>
        <h1>{{ portal === 'admin' ? '统一监管工单、用户、设备和知识库。' : '从智能对话到工单闭环，一线维修只进这一页。' }}</h1>
      </div>
      <div class="switch-links">
        <router-link to="/user/login">普通用户登录</router-link>
        <router-link to="/admin/login">管理员登录</router-link>
      </div>
    </aside>

    <main class="auth-card">
      <div class="auth-theme">
        <ThemeSwitch />
      </div>
      <div>
        <div class="section-label">{{ modeLabel }}</div>
        <h2>{{ title }}</h2>
      </div>

      <el-form label-position="top" @submit.prevent>
        <template v-if="mode === 'register'">
          <el-form-item label="姓名">
            <el-input v-model="form.username" size="large" placeholder="请输入姓名" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="form.phone" size="large" placeholder="请输入手机号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" size="large" show-password placeholder="设置登录密码" />
          </el-form-item>
        </template>

        <template v-else-if="mode === 'forgot'">
          <el-form-item label="手机号">
            <el-input v-model="form.phone" size="large" placeholder="请输入注册手机号" />
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="账号">
            <el-input v-model="form.username" size="large" :placeholder="portal === 'admin' ? 'admin' : 'worker'" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" size="large" show-password placeholder="123456" />
          </el-form-item>
        </template>

        <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submit">
          {{ submitText }}
        </el-button>
      </el-form>

      <div class="auth-actions">
        <router-link v-if="portal === 'user' && mode !== 'register'" to="/user/register">注册普通用户</router-link>
        <router-link v-if="portal === 'user' && mode !== 'forgot'" to="/user/forgot">忘记密码</router-link>
        <router-link v-if="mode !== 'login'" :to="portal === 'admin' ? '/admin/login' : '/user/login'">返回登录</router-link>
      </div>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import ThemeSwitch from '@/components/ui/ThemeSwitch.vue'
import { useAuthStore } from '@/stores/auth'
import type { Role } from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const portal = computed<Role>(() => (route.path.startsWith('/admin') ? 'admin' : 'user'))
const mode = computed(() => String(route.meta.mode || 'login'))
const form = reactive({ username: 'worker', phone: '13800001111', password: '123456' })

const modeLabel = computed(() => (mode.value === 'register' ? 'REGISTER' : mode.value === 'forgot' ? 'RESET PASSWORD' : 'LOGIN'))
const title = computed(() => {
  if (mode.value === 'register') return '注册普通用户'
  if (mode.value === 'forgot') return '找回密码'
  return portal.value === 'admin' ? '管理员登录' : '普通用户登录'
})
const submitText = computed(() => (mode.value === 'register' ? '注册并进入' : mode.value === 'forgot' ? '发送重置链接' : '登录'))

async function submit() {
  loading.value = true
  try {
    if (mode.value === 'register') {
      const result = await api.register({ username: form.username, phone: form.phone, password: form.password })
      auth.token = result.token
      auth.username = result.username
      auth.role = result.role
      localStorage.setItem('token', result.token)
      localStorage.setItem('username', result.username)
      localStorage.setItem('role', result.role)
      router.push('/user')
      return
    }
    if (mode.value === 'forgot') {
      await api.resetPassword({ phone: form.phone })
      ElMessage.success('重置链接已发送')
      router.push('/user/login')
      return
    }
    await auth.login(portal.value === 'admin' ? 'admin' : form.username, form.password, portal.value)
    router.push(portal.value === 'admin' ? '/admin' : '/user')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-site {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(420px, 1.1fr) minmax(360px, 0.7fr);
  gap: 18px;
  padding: 22px;
  background:
    linear-gradient(var(--soe-grid-line-a) 1px, transparent 1px),
    linear-gradient(90deg, var(--soe-grid-line-b) 1px, transparent 1px),
    var(--soe-canvas);
  background-size: 40px 40px;
}

.auth-visual,
.auth-card {
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-panel);
  box-shadow: var(--soe-ring);
}

.auth-visual {
  padding: clamp(28px, 5vw, 64px);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  overflow: hidden;
}

.auth-site.user .auth-visual {
  background:
    radial-gradient(circle at 75% 22%, rgba(69, 220, 180, 0.16), transparent 34%),
    var(--soe-panel);
}

.auth-site.admin .auth-visual {
  background:
    radial-gradient(circle at 75% 22%, rgba(91, 140, 255, 0.18), transparent 34%),
    var(--soe-panel-admin);
}

.brand {
  display: flex;
  gap: 12px;
  align-items: center;
}

.brand span {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--soe-primary), var(--soe-accent));
  color: var(--soe-primary-text);
  font-weight: 900;
}

.brand strong,
.brand small {
  display: block;
}

.brand small {
  margin-top: 4px;
  color: var(--soe-ink-muted);
}

.visual-copy {
  max-width: 720px;
}

.visual-copy p {
  color: var(--soe-accent);
  font-weight: 900;
  letter-spacing: 0.12em;
}

.visual-copy h1 {
  margin: 14px 0 0;
  font-size: clamp(36px, 5vw, 72px);
  line-height: 1.05;
  letter-spacing: 0;
}

.switch-links,
.auth-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.switch-links a,
.auth-actions a {
  color: var(--soe-accent);
  text-decoration: none;
  font-weight: 800;
}

.auth-card {
  align-self: center;
  padding: 28px;
}

.auth-theme {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 18px;
}

.auth-card h2 {
  margin: 8px 0 24px;
  font-size: 28px;
}

.submit-btn {
  width: 100%;
  min-height: 48px;
  margin-top: 8px;
}

.auth-actions {
  margin-top: 18px;
}

@media (max-width: 880px) {
  .auth-site {
    grid-template-columns: 1fr;
  }
}
</style>
