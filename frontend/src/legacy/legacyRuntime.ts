import type { Router } from 'vue-router'
import { echarts } from '@/charts/echarts'

declare global {
  interface Window {
    echarts?: typeof echarts
    LegacyVueNavigate?: (target: string) => boolean
    __renderHomeDashboard?: () => Promise<void>
    __syncHealthDashboard?: () => void
    __refreshKnowledgeCategory?: () => Promise<void>
    __refreshDeviceDetail?: () => Promise<void>
    __syncDeviceHealth?: () => Promise<void>
    __syncDeviceCondition?: () => Promise<void>
    __refreshAttachmentDetail?: () => Promise<void>
    __refreshKnowledgeDetailMeta?: () => Promise<void>
  }
}

type LegacyEventRecord = {
  target: EventTarget
  type: string
  listener: EventListenerOrEventListenerObject | null
  options?: boolean | AddEventListenerOptions
}

type LegacyScope = {
  active: boolean
  cleaned: boolean
  listeners: LegacyEventRecord[]
  intervals: number[]
  timeouts: number[]
  frames: number[]
}

type LegacyNavigationSession = {
  scriptCleanups: Set<() => void>
}

let currentNavigationSession: LegacyNavigationSession | null = null
let currentRecordingScope: LegacyScope | null = null
let activeScopeCount = 0
let globalsPatched = false
let originalAddEventListener: typeof EventTarget.prototype.addEventListener
let originalSetInterval: typeof window.setInterval
let originalSetTimeout: typeof window.setTimeout
let originalRequestAnimationFrame: typeof window.requestAnimationFrame | undefined

const pageRoutes: Record<string, string> = {
  '1.html': '/user/home',
  '工作台.html': '/user/workbench',
  '任务中心.html': '/user/tasks',
  'ai知识库.html': '/user/knowledge',
  '设备台账.html': '/user/devices',
  '工单中心.html': '/user/tasks',
  'workorder-detail.html': '/user/workorder-detail',
  'device-detail.html': '/user/device-detail',
  'knowledge-detail.html': '/user/knowledge-detail',
  'knowledge-category.html': '/user/knowledge-category',
  'knowledge-item-create.html': '/user/knowledge-item-create',
  'knowledge-library-create.html': '/user/knowledge-library-create',
  'attachment-detail.html': '/user/attachment-detail'
}

function legacyTargetToRoute(target: string) {
  const url = new URL(target, window.location.href)
  const fileName = decodeURIComponent(url.pathname.split('/').pop() || '')
  const path = pageRoutes[fileName]
  if (path) {
    return {
      path,
      query: Object.fromEntries(url.searchParams.entries()),
      hash: url.hash
    }
  }
  // 应用内部绝对路径（如 /user/knowledge）也走 SPA 路由，避免整页跳转造成“套娃”。
  if (url.pathname.startsWith('/user/')) {
    return {
      path: url.pathname,
      query: Object.fromEntries(url.searchParams.entries()),
      hash: url.hash
    }
  }
  return null
}

const isEmbeddedFrame = () => window.self !== window.top

/** 工作台容器内 iframe 中点击链接时，把目标路由交还给父级工作台以标签页打开，自身保持原位，避免套娃。 */
function delegateToParentWorkbench(target: string) {
  window.parent.postMessage({ type: 'aifix:open-workbench-route', route: target }, '*')
}

function rewriteLocationAssignments(source: string) {
  return source
    .replace(/location\.href\s*=\s*legacyRouteUrl\(route\);/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate(legacyRouteUrl(route))) return; location.href = legacyRouteUrl(route);")
    .replace(/window\.location\.href\s*=\s*target;/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate(target)) return; window.location.href = target;")
    .replace(/window\.location\.href\s*=\s*this\.dataset\.url;/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate(this.dataset.url)) return; window.location.href = this.dataset.url;")
    .replace(/window\.location\.href\s*=\s*`knowledge-detail\.html\?id=\$\{encodeURIComponent\(id\)\}`;/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate(`knowledge-detail.html?id=${encodeURIComponent(id)}`)) return; window.location.href = `knowledge-detail.html?id=${encodeURIComponent(id)}`;")
    .replace(/location\.href\s*=\s*`workorder-detail\.html\?id=\$\{encodeURIComponent\(id\)\}`;/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate(`workorder-detail.html?id=${encodeURIComponent(id)}`)) return; location.href = `workorder-detail.html?id=${encodeURIComponent(id)}`;")
    .replace(/location\.href\s*=\s*'任务中心\.html#orders';/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate('任务中心.html#orders')) return; location.href = '任务中心.html#orders';")
    .replace(/location\.href\s*=\s*'设备台账\.html';/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate('设备台账.html')) return; location.href = '设备台账.html';")
    .replace(/location\.href\s*=\s*'ai知识库\.html';/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate('ai知识库.html')) return; location.href = 'ai知识库.html';")
    .replace(/location\.href\s*=\s*'工作台\.html';/g, "if (window.LegacyVueNavigate && window.LegacyVueNavigate('工作台.html')) return; location.href = '工作台.html';")
}

function patchLegacyGlobals() {
  if (globalsPatched) return
  globalsPatched = true
  originalAddEventListener = EventTarget.prototype.addEventListener
  originalSetInterval = window.setInterval
  originalSetTimeout = window.setTimeout
  originalRequestAnimationFrame = window.requestAnimationFrame

  EventTarget.prototype.addEventListener = function patchedAddEventListener(
    type: string,
    listener: EventListenerOrEventListenerObject | null,
    options?: boolean | AddEventListenerOptions
  ) {
    const scope = currentRecordingScope
    if (!scope || scope.cleaned || !listener) {
      return originalAddEventListener.call(this, type, listener, options)
    }
    const wrappedListener = wrapLegacyListener(scope, listener)
    scope.listeners.push({ target: this, type, listener: wrappedListener, options })
    return originalAddEventListener.call(this, type, wrappedListener, options)
  }

  window.setInterval = ((handler: TimerHandler, timeout?: number, ...args: unknown[]) => {
    const scope = currentRecordingScope
    const scopedHandler = scope && !scope.cleaned ? wrapLegacyTimerHandler(scope, handler) : handler
    const id = originalSetInterval(scopedHandler, timeout, ...args)
    if (scope && !scope.cleaned) scope.intervals.push(id)
    return id
  }) as typeof window.setInterval

  window.setTimeout = ((handler: TimerHandler, timeout?: number, ...args: unknown[]) => {
    const scope = currentRecordingScope
    const scopedHandler = scope && !scope.cleaned ? wrapLegacyTimerHandler(scope, handler) : handler
    const id = originalSetTimeout(scopedHandler, timeout, ...args)
    if (scope && !scope.cleaned) scope.timeouts.push(id)
    return id
  }) as typeof window.setTimeout

  const requestAnimationFrameRef = originalRequestAnimationFrame
  if (requestAnimationFrameRef) {
    window.requestAnimationFrame = ((callback: FrameRequestCallback) => {
      const scope = currentRecordingScope
      const scopedCallback = scope && !scope.cleaned
        ? ((time: DOMHighResTimeStamp) => runWithLegacyScope(scope, () => callback(time)))
        : callback
      const id = requestAnimationFrameRef.call(window, scopedCallback)
      if (scope && !scope.cleaned) scope.frames.push(id)
      return id
    }) as typeof window.requestAnimationFrame
  }
}

function restoreLegacyGlobalsIfIdle() {
  if (!globalsPatched || activeScopeCount > 0) return
  EventTarget.prototype.addEventListener = originalAddEventListener
  window.setInterval = originalSetInterval
  window.setTimeout = originalSetTimeout
  if (originalRequestAnimationFrame) {
    window.requestAnimationFrame = originalRequestAnimationFrame
  }
  globalsPatched = false
}

function runWithLegacyScope<T>(scope: LegacyScope, callback: () => T) {
  if (scope.cleaned) return callback()
  const previousScope = currentRecordingScope
  currentRecordingScope = scope
  try {
    return callback()
  } finally {
    currentRecordingScope = previousScope
  }
}

function wrapLegacyListener(scope: LegacyScope, listener: EventListenerOrEventListenerObject) {
  if (typeof listener === 'function') {
    return function wrappedLegacyListener(this: EventTarget, event: Event) {
      return runWithLegacyScope(scope, () => listener.call(this, event))
    }
  }

  return {
    handleEvent(event: Event) {
      return runWithLegacyScope(scope, () => listener.handleEvent(event))
    }
  }
}

function wrapLegacyTimerHandler(scope: LegacyScope, handler: TimerHandler) {
  if (typeof handler !== 'function') return handler
  return ((...args: unknown[]) => runWithLegacyScope(scope, () => handler(...args))) as TimerHandler
}

function createLegacyScope() {
  const scope: LegacyScope = {
    active: true,
    cleaned: false,
    listeners: [],
    intervals: [],
    timeouts: [],
    frames: []
  }

  activeScopeCount += 1
  patchLegacyGlobals()

  const cleanup = () => {
    if (scope.cleaned) return
    scope.cleaned = true
    scope.active = false
    scope.listeners.forEach(({ target, type, listener, options }) => {
      target.removeEventListener(type, listener, options)
    })
    scope.intervals.forEach(id => window.clearInterval(id))
    scope.timeouts.forEach(id => window.clearTimeout(id))
    scope.frames.forEach(id => window.cancelAnimationFrame(id))
    scope.listeners = []
    scope.intervals = []
    scope.timeouts = []
    scope.frames = []
    activeScopeCount = Math.max(0, activeScopeCount - 1)
    restoreLegacyGlobalsIfIdle()
  }

  return { scope, cleanup }
}

export function installLegacyNavigation(router: Router) {
  const navigationSession: LegacyNavigationSession = {
    scriptCleanups: new Set()
  }
  currentNavigationSession = navigationSession
  window.echarts = echarts
  window.LegacyVueNavigate = (target: string) => {
    const route = legacyTargetToRoute(target)
    if (!route) return false
    if (isEmbeddedFrame()) {
      delegateToParentWorkbench(target)
      return true
    }
    router.push(route)
    return true
  }

  const handleClick = (event: MouseEvent) => {
    const anchor = (event.target as Element | null)?.closest?.('a[href]') as HTMLAnchorElement | null
    if (!anchor) return
    const rawHref = anchor.getAttribute('href') || ''
    if (!rawHref || rawHref === '#' || /^(https?:|mailto:|tel:)/i.test(rawHref)) return
    const route = legacyTargetToRoute(rawHref)
    if (!route) return
    event.preventDefault()
    if (isEmbeddedFrame()) {
      delegateToParentWorkbench(rawHref)
      return
    }
    router.push(route)
  }

  document.addEventListener('click', handleClick, true)
  return () => {
    document.removeEventListener('click', handleClick, true)
    navigationSession.scriptCleanups.forEach(cleanup => cleanup())
    navigationSession.scriptCleanups.clear()
    if (currentNavigationSession === navigationSession) {
      currentNavigationSession = null
      window.LegacyVueNavigate = undefined
    }
  }
}

export function runLegacyScripts(scripts: Array<{ name: string; source: string }>, options: { domReady?: boolean } = {}) {
  const { scope, cleanup: cleanupLegacyScope } = createLegacyScope()
  const navigationSession = currentNavigationSession
  navigationSession?.scriptCleanups.add(cleanupLegacyScope)
  const cleanup = () => {
    cleanupLegacyScope()
    navigationSession?.scriptCleanups.delete(cleanupLegacyScope)
  }
  window.echarts = echarts
  runWithLegacyScope(scope, () => {
    scripts.forEach(({ name, source }) => {
      try {
        const patchedSource = rewriteLocationAssignments(source)
        const run = new Function(`${patchedSource}\n//# sourceURL=${name}`)
        run()
      } catch (error) {
        console.error(`[legacy:${name}]`, error)
      }
    })

    if (options.domReady !== false) {
      window.setTimeout(() => {
        document.dispatchEvent(new Event('DOMContentLoaded', { bubbles: true, cancelable: true }))
      }, 0)
    }
  })

  return cleanup
}
