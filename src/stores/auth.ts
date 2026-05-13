import { defineStore } from 'pinia'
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
    login(username: string) {
      this.token = 'mock-token'
      this.username = username || '管理员'
      localStorage.setItem('token', this.token)
      localStorage.setItem('username', this.username)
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
