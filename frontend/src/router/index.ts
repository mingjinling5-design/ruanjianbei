import { createRouter, createWebHashHistory } from 'vue-router'
import type { Role } from '@/types'

const AuthSiteView = () => import('@/views/AuthSiteView.vue')
const LegacySiteFrameView = () => import('@/views/LegacySiteFrameView.vue')
const useMockAuth = import.meta.env.VITE_USE_MOCK === 'true'

function clearAuthSession() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
}

function isJwtExpired(token: string) {
  const parts = token.split('.')
  if (parts.length !== 3) return !useMockAuth
  try {
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/'))) as { exp?: number }
    return !payload.exp || Math.floor(Date.now() / 1000) >= Number(payload.exp) - 30
  } catch {
    return true
  }
}

function getAuthSession() {
  const token = localStorage.getItem('token')
  const role = localStorage.getItem('role') as Role | null
  if (!token || (role !== 'user' && role !== 'admin') || isJwtExpired(token)) {
    clearAuthSession()
    return null
  }
  return { token, role }
}

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/user/login' },
    { path: '/user/login', name: 'UserLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'user' } },
    { path: '/user/register', name: 'UserRegister', component: AuthSiteView, meta: { mode: 'register', public: true, portal: 'user' } },
    { path: '/user/forgot', name: 'UserForgot', component: AuthSiteView, meta: { mode: 'forgot', public: true, portal: 'user' } },
    { path: '/user', name: 'UserSite', component: LegacySiteFrameView, meta: { role: 'user', frameSrc: '/工作台.html', frameTitle: '智能设备检修系统 - 普通用户端' } },
    { path: '/admin/login', name: 'AdminLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'admin' } },
    { path: '/admin', name: 'AdminSite', component: LegacySiteFrameView, meta: { role: 'admin', frameSrc: '/admin/index.html', frameTitle: '智能设备检修系统 - 管理员端' } },
    { path: '/:pathMatch(.*)*', redirect: '/user/login' }
  ]
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  const requiredRole = to.meta.role as Role | undefined
  const session = getAuthSession()
  if (!session) return requiredRole === 'admin' ? '/admin/login' : '/user/login'
  if (requiredRole && session.role !== requiredRole) return session.role === 'admin' ? '/admin' : '/user'
  return true
})

export default router
