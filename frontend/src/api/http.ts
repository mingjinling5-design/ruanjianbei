import axios from 'axios'
import type { InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 90000
})

function clearAuthSession() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
}

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const payload = response.data
    if (payload && typeof payload === 'object' && 'code' in payload) {
      const code = Number(payload.code)
      if (code !== 200) {
        if (code === 401) {
          clearAuthSession()
        }
        const message = payload.message || '接口请求失败，请稍后重试'
        ElMessage.error(message)
        return Promise.reject(new Error(message))
      }
      return payload.data ?? payload
    }
    return payload?.data ?? payload?.message ?? payload
  },
  (error) => {
    if (error?.response?.status === 401) {
      clearAuthSession()
    }
    const message = error?.response?.data?.message || error?.message || '系统繁忙，请稍后重试'
    ElMessage.error(message)
    return Promise.reject(new Error(message))
  }
)

export default http
