import { createRouter, createWebHashHistory } from 'vue-router'
import AuthSiteView from '@/views/AuthSiteView.vue'
import UserSiteView from '@/views/UserSiteView.vue'
import AdminSiteView from '@/views/AdminSiteView.vue'
import type { Role } from '@/types'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/user/login' },
    { path: '/user/login', name: 'UserLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'user' } },
    { path: '/user/register', name: 'UserRegister', component: AuthSiteView, meta: { mode: 'register', public: true, portal: 'user' } },
    { path: '/user/forgot', name: 'UserForgot', component: AuthSiteView, meta: { mode: 'forgot', public: true, portal: 'user' } },
    { path: '/user', name: 'UserSite', component: UserSiteView, meta: { role: 'user' } },
    { path: '/admin/login', name: 'AdminLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'admin' } },
    { path: '/admin', name: 'AdminSite', component: AdminSiteView, meta: { role: 'admin' } },
    { path: '/:pathMatch(.*)*', redirect: '/user/login' }
  ]
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  const token = localStorage.getItem('token')
  const role = localStorage.getItem('role') as Role | null
  const requiredRole = to.meta.role as Role | undefined
  if (!token) return requiredRole === 'admin' ? '/admin/login' : '/user/login'
  if (requiredRole && role !== requiredRole) return role === 'admin' ? '/admin' : '/user'
  return true
})

export default router
