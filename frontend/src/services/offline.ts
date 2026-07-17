type OfflineOperation = {
  id?: string
  type: 'maintenance-event' | 'device-measurement' | 'sop-record' | 'work-order-update'
  workOrderId?: string
  deviceId?: string
  payload: Record<string, unknown>
  createdAt?: string
  attempts?: number
  lastAttemptAt?: string
  lastError?: string
}

const QUEUE_KEY = 'aifix:offline-operation-queue'
const CACHE_PREFIX = 'aifix:offline-cache:'

function readQueue(): OfflineOperation[] {
  try {
    const rows = JSON.parse(localStorage.getItem(QUEUE_KEY) || '[]')
    return Array.isArray(rows) ? rows : []
  } catch {
    return []
  }
}

function writeQueue(rows: OfflineOperation[]) {
  const saved = rows.slice(-200)
  localStorage.setItem(QUEUE_KEY, JSON.stringify(saved))
  window.dispatchEvent(new CustomEvent('aifix-offline-queue-change', { detail: { count: saved.length } }))
}

async function request(path: string, method: string, payload: Record<string, unknown>, operationId?: string) {
  const token = localStorage.getItem('token') || ''
  const response = await fetch(path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...(operationId ? { 'X-Idempotency-Key': operationId } : {}) },
    body: JSON.stringify(payload)
  })
  if (!response.ok) {
    let message = `HTTP ${response.status}`
    try { message = (await response.json())?.message || message } catch { /* non-json response */ }
    throw new Error(message)
  }
}

let flushing: Promise<void> | null = null
async function flush() {
  if (flushing) return flushing
  if (!navigator.onLine) return
  flushing = (async () => {
    const queue = readQueue()
    const remaining: OfflineOperation[] = []
    for (const item of queue) {
      try {
        if (item.type === 'maintenance-event') await request(`/api/work-orders/${encodeURIComponent(item.workOrderId || '')}/maintenance-event`, 'POST', item.payload, item.id)
        else if (item.type === 'device-measurement') await request(`/api/devices/${encodeURIComponent(item.deviceId || '')}/measurements`, 'POST', item.payload, item.id)
        else if (item.type === 'sop-record') await request('/api/sop/record', 'POST', item.payload, item.id)
        else if (item.type === 'work-order-update') await request(`/api/work-orders/${encodeURIComponent(item.workOrderId || '')}`, 'PUT', item.payload, item.id)
      } catch (error) {
        remaining.push({ ...item, attempts: Number(item.attempts || 0) + 1, lastAttemptAt: new Date().toISOString(), lastError: error instanceof Error ? error.message : String(error) })
      }
    }
    writeQueue(remaining)
  })().finally(() => { flushing = null })
  return flushing
}

function installStatusBanner() {
  const banner = document.createElement('div')
  banner.id = 'aifix-offline-banner'
  banner.style.cssText = 'display:none;position:fixed;left:50%;bottom:16px;transform:translateX(-50%);z-index:9999;padding:8px 14px;border-radius:10px;background:#92400e;color:#fff;font-size:12px;font-weight:700;box-shadow:0 8px 24px rgba(0,0,0,.18)'
  document.body.appendChild(banner)
  const update = () => {
    const count = readQueue().length
    if (!navigator.onLine || count) {
      banner.style.display = 'block'
      const failed = readQueue().filter(item => item.lastError).length
      banner.textContent = navigator.onLine ? `${failed ? `${failed} 条同步失败，点击重试` : `正在同步 ${count} 条离线记录`}` : `离线检修模式 · ${count} 条记录等待同步`
      banner.title = readQueue().find(item => item.lastError)?.lastError || '点击后立即重试同步'
    } else {
      banner.style.display = 'none'
    }
  }
  window.addEventListener('online', () => { update(); void flush().then(update) })
  window.addEventListener('offline', update)
  window.addEventListener('aifix-offline-queue-change', update)
  banner.addEventListener('click', () => { if (navigator.onLine) void flush().then(update) })
  update()
}

declare global {
  interface Window {
    AifixOfflineQueue?: {
      enqueue: (operation: OfflineOperation) => void
      flush: () => Promise<void>
      count: () => number
      list: () => OfflineOperation[]
      remove: (id: string) => void
    }
    AifixOfflineCache?: {
      put: (key: string, value: unknown) => void
      get: <T = unknown>(key: string) => T | null
    }
  }
}

export function installOfflineSupport() {
  window.AifixOfflineQueue = {
    enqueue(operation) {
      const queue = readQueue()
      queue.push({ ...operation, id: crypto.randomUUID(), createdAt: new Date().toISOString() })
      writeQueue(queue)
    },
    flush,
    count: () => readQueue().length,
    list: () => readQueue(),
    remove: (id: string) => writeQueue(readQueue().filter(item => item.id !== id))
  }
  window.AifixOfflineCache = {
    put(key, value) {
      try { localStorage.setItem(CACHE_PREFIX + key, JSON.stringify({ value, updatedAt: new Date().toISOString() })) } catch { /* quota full */ }
    },
    get<T>(key: string): T | null {
      try { return JSON.parse(localStorage.getItem(CACHE_PREFIX + key) || 'null')?.value ?? null } catch { return null }
    }
  }
  if ('serviceWorker' in navigator && import.meta.env.PROD) {
    navigator.serviceWorker.register('/sw.js').catch(() => undefined)
  }
  if (document.readyState === 'loading') window.addEventListener('DOMContentLoaded', installStatusBanner, { once: true })
  else installStatusBanner()
  if (navigator.onLine) void flush()
}
