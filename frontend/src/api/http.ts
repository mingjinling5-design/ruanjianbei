import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response.data?.data ?? response.data?.message ?? response.data,
  (error) => {
    ElMessage.error(error?.response?.data?.message || '接口请求失败，请稍后重试')
    return Promise.reject(error)
  }
)

export default http
