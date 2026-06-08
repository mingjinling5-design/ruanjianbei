import type { Router } from 'vue-router'
import * as echarts from 'echarts'

declare global {
  interface Window {
    echarts?: typeof echarts
    LegacyVueNavigate?: (target: string) => boolean
  }
}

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
  if (!path) return null
  return {
    path,
    query: Object.fromEntries(url.searchParams.entries()),
    hash: url.hash
  }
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

export function installLegacyNavigation(router: Router) {
  window.echarts = echarts
  window.LegacyVueNavigate = (target: string) => {
    const route = legacyTargetToRoute(target)
    if (!route) return false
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
    router.push(route)
  }

  document.addEventListener('click', handleClick, true)
  return () => document.removeEventListener('click', handleClick, true)
}

export function runLegacyScripts(scripts: Array<{ name: string; source: string }>, options: { domReady?: boolean } = {}) {
  window.echarts = echarts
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
}
