import type { Role } from '@/types'

const TOKEN_KEY = 'token'

export function isDevAutoLoginEnabled() {
  const value = String(import.meta.env.VITE_DEV_AUTO_LOGIN ?? '').toLowerCase()
  if (value === 'true') return true
  if (value === 'false') return false
  return import.meta.env.DEV
}

export function clearDevAuthToken() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem('username')
  localStorage.removeItem('role')
}

export async function ensureDevAuthToken(role: Role = 'user') {
  if (!isDevAutoLoginEnabled()) {
    return localStorage.getItem(TOKEN_KEY) || ''
  }

  const existing = localStorage.getItem(TOKEN_KEY)
  const existingRole = localStorage.getItem('role')
  if (existing && existingRole === role && !isJwtExpired(existing)) {
    return existing
  }

  const response = await fetch(devAuthUrl(role), { method: 'POST' })
  const payload = await response.json().catch(() => null)
  if (!response.ok) {
    throw new Error(payload?.message || `Dev auth failed: HTTP ${response.status}`)
  }

  const data = payload?.data || payload
  const token = String(data?.token || '')
  if (!token) {
    throw new Error('Dev auth did not return a token')
  }

  const resolvedRole = String(data?.role || role).toLowerCase() === 'admin' ? 'admin' : 'user'
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem('username', String(data?.username || resolvedRole))
  localStorage.setItem('role', resolvedRole)
  return token
}

function devAuthUrl(role: Role) {
  const base = String(import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
  const endpoint = String(import.meta.env.VITE_DEV_AUTH_ENDPOINT || '/dev/auth/token')
  const normalizedEndpoint = endpoint.startsWith('/') ? endpoint : `/${endpoint}`
  return `${base}${normalizedEndpoint}?role=${encodeURIComponent(role)}`
}

function isJwtExpired(token: string) {
  const parts = token.split('.')
  if (parts.length !== 3) return true
  try {
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')))
    return !payload.exp || Math.floor(Date.now() / 1000) >= Number(payload.exp) - 30
  } catch {
    return true
  }
}
