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
      this.token = result.token
      this.username = result.username || (result.role === 'admin' ? '管理员' : '普通用户')
      this.role = result.role || this.role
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
