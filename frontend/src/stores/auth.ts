import { defineStore } from 'pinia'
import { api } from '@/api/modules'
import type { Role } from '@/types'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    role: (localStorage.getItem('role') as Role) || 'user',
    username: localStorage.getItem('username') || '普通用户'
  }),
  getters: {
    roleLabel: (state) => ({ user: '普通用户', admin: '管理员' }[state.role])
  },
  actions: {
    async login(username: string, password = '', portal: Role = 'user') {
      const result = await api.login({ username, password, portal })
      const payload = (result as { data?: Record<string, unknown> } | null)?.data
      const authData = (payload && typeof payload === 'object' ? payload : result) as Record<string, unknown>
      const token = String(authData.token ?? '')
      if (!token) {
        throw new Error('登录成功但未获取到有效 Token')
      }

      const roleList = Array.isArray(authData.roles) ? authData.roles : []
      const primaryRole = roleList.length > 0 ? String(roleList[0]) : ''
      const roleValue = String(authData.role ?? primaryRole ?? portal).toLowerCase()
      const normalizedRole: Role = ['admin', 'administrator'].includes(roleValue) ? 'admin' : 'user'
      if (normalizedRole !== portal) {
        throw new Error(portal === 'admin' ? '该账号不是管理员账号，请使用普通用户入口登录' : '该账号不是普通用户账号，请使用管理员入口登录')
      }
      const resolvedUsername = String(authData.username ?? '')

      this.token = token
      this.username = resolvedUsername || (normalizedRole === 'admin' ? '管理员' : '普通用户')
      this.role = normalizedRole

      localStorage.setItem('token', this.token)
      localStorage.setItem('username', this.username)
      localStorage.setItem('role', this.role)
    },
    setRole(role: Role) {
      this.role = role
      localStorage.setItem('role', role)
    },
    logout() {
      this.token = ''
      localStorage.removeItem('token')
      localStorage.removeItem('username')
      localStorage.removeItem('role')
    }
  }
})
