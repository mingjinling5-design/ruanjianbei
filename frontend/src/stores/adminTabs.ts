import { ref } from 'vue'

export type AdminTabLevel = '一级' | '二级'

export interface AdminTabDefinition {
  key: string
  view: string
  label: string
  to: string
  icon: string
  level: AdminTabLevel
  parentLabel?: string
  relatedPaths?: string[]
}

export const adminPrimaryItems: AdminTabDefinition[] = [
  { key: 'overview', view: 'overview', label: '管理总览', to: '/admin/overview', icon: 'fa-solid fa-gauge-high', level: '一级', relatedPaths: ['/admin/operations'] },
  { key: 'audit', view: 'audit', label: '审核中心', to: '/admin/audit', icon: 'fa-solid fa-stamp', level: '一级', relatedPaths: ['/admin/audit/permits'] },
  { key: 'orders', view: 'orders', label: '工单监管', to: '/admin/orders', icon: 'fa-solid fa-clipboard-check', level: '一级', relatedPaths: ['/admin/orders/dispatch'] },
  { key: 'knowledge', view: 'knowledge', label: '知识库管理', to: '/admin/knowledge', icon: 'fa-solid fa-book-open', level: '一级' },
  { key: 'devices', view: 'devices', label: '设备管理', to: '/admin/devices', icon: 'fa-solid fa-gears', level: '一级', relatedPaths: ['/admin/spare-parts', '/admin/devices/maintenance'] },
  { key: 'users', view: 'users', label: '用户权限', to: '/admin/users', icon: 'fa-solid fa-users-gear', level: '一级', relatedPaths: ['/admin/users/teams'] },
  { key: 'logs', view: 'logs', label: '系统日志', to: '/admin/logs', icon: 'fa-solid fa-clock-rotate-left', level: '一级' }
]

export const adminSecondaryItems: AdminTabDefinition[] = [
  { key: 'operations', view: 'operations', label: '运维驾驶舱', to: '/admin/operations', icon: 'fa-solid fa-industry', level: '二级', parentLabel: '管理总览' },
  { key: 'permits', view: 'permits', label: '安全许可', to: '/admin/audit/permits', icon: 'fa-solid fa-shield-halved', level: '二级', parentLabel: '审核中心' },
  { key: 'dispatch', view: 'dispatch', label: '工单分派', to: '/admin/orders/dispatch', icon: 'fa-solid fa-user-clock', level: '二级', parentLabel: '工单监管' },
  { key: 'spare-parts', view: 'spare-parts', label: '备件管理', to: '/admin/spare-parts', icon: 'fa-solid fa-boxes-stacked', level: '二级', parentLabel: '设备管理' },
  { key: 'maintenance', view: 'maintenance', label: '维护计划', to: '/admin/devices/maintenance', icon: 'fa-solid fa-calendar-check', level: '二级', parentLabel: '设备管理' },
  { key: 'teams', view: 'teams', label: '班组设置', to: '/admin/users/teams', icon: 'fa-solid fa-people-group', level: '二级', parentLabel: '用户权限' }
]

const adminUtilityItems: AdminTabDefinition[] = [
  { key: 'announcements', view: 'announcements', label: '通知公告', to: '/admin/announcements', icon: 'fa-solid fa-bullhorn', level: '二级', parentLabel: '账户中心' },
  { key: 'settings', view: 'settings', label: '系统设置', to: '/admin/settings', icon: 'fa-solid fa-sliders', level: '二级', parentLabel: '账户中心' },
  { key: 'profile', view: 'profile', label: '个人中心', to: '/admin/profile', icon: 'fa-regular fa-user', level: '二级', parentLabel: '账户中心' }
]

export const adminTabDefinitions = [...adminPrimaryItems, ...adminSecondaryItems, ...adminUtilityItems]
export const defaultAdminTab = adminPrimaryItems[0]

const storageKey = 'soe-admin-open-tabs-v2'
const openTabs = ref<AdminTabDefinition[]>(loadStoredTabs())

function loadStoredTabs() {
  if (typeof window === 'undefined') return [defaultAdminTab]
  try {
    const stored = JSON.parse(window.localStorage.getItem(storageKey) || '[]')
    if (!Array.isArray(stored)) return [defaultAdminTab]
    const known = new Map(adminTabDefinitions.map(item => [item.key, item]))
    const valid = stored
      .map(item => known.get(String(item?.key || '')))
      .filter((item): item is AdminTabDefinition => Boolean(item))
    return valid.length ? dedupe(valid) : [defaultAdminTab]
  } catch {
    return [defaultAdminTab]
  }
}

function dedupe(items: AdminTabDefinition[]) {
  const seen = new Set<string>()
  return items.filter(item => {
    if (seen.has(item.key)) return false
    seen.add(item.key)
    return true
  }).slice(-24)
}

function persist() {
  if (typeof window === 'undefined') return
  window.localStorage.setItem(storageKey, JSON.stringify(openTabs.value.map(item => ({ key: item.key }))))
}

export function findAdminTabByPath(path: string) {
  return adminTabDefinitions.find(item => item.to === path)
}

export function findAdminPrimaryByPath(path: string) {
  return adminPrimaryItems.find(item => {
    if (item.to === path || path.startsWith(`${item.to}/`)) return true
    return (item.relatedPaths || []).some(relatedPath => path === relatedPath || path.startsWith(`${relatedPath}/`))
  })
}

export function useAdminTabs() {
  function ensureAdminTab(path: string) {
    const definition = findAdminTabByPath(path)
    if (!definition) return undefined
    if (!openTabs.value.some(item => item.key === definition.key)) {
      openTabs.value = dedupe([...openTabs.value, definition])
      persist()
    }
    return definition
  }

  function closeAdminTab(key: string) {
    const index = openTabs.value.findIndex(item => item.key === key)
    if (index < 0) return defaultAdminTab
    const next = openTabs.value[index + 1] || openTabs.value[index - 1] || defaultAdminTab
    const remaining = openTabs.value.filter(item => item.key !== key)
    openTabs.value = remaining.length ? remaining : [defaultAdminTab]
    persist()
    return next
  }

  function closeOtherAdminTabs(key: string) {
    const active = openTabs.value.find(item => item.key === key) || defaultAdminTab
    openTabs.value = [active]
    persist()
  }

  function closeAllAdminTabs() {
    openTabs.value = [defaultAdminTab]
    persist()
  }

  return {
    openTabs,
    ensureAdminTab,
    closeAdminTab,
    closeOtherAdminTabs,
    closeAllAdminTabs
  }
}
