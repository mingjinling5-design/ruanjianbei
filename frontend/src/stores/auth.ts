import { defineStore } from 'pinia'
import { api } from '@/api/modules'
import type { Role } from '@/types'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    role: (localStorage.getItem('role') as Role) || 'admin',
    username: localStorage.getItem('username') || '管理员'
  }),
  getters: {
    roleLabel: (state) => ({ worker: '维修人员', auditor: '审核员', admin: '管理员' }[state.role])
  },
  actions: {
    async login(username: string, password = '') {
      const result = await api.login({ username, password })
      this.token = result.token
      this.username = result.username || '管理员'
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
    }
  }
})
