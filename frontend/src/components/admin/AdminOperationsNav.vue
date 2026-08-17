<template>
  <header :class="['admin-topbar', { 'is-compact': props.compactMobile }]">
    <nav class="admin-topbar-inner" aria-label="管理员端主导航">
      <button type="button" class="admin-topbar-logo" aria-label="打开管理总览" @click="openTab(defaultAdminTab)">
        <i class="fa-solid fa-cube" aria-hidden="true"></i>
        <span>智能设备检修系统</span>
      </button>

      <div class="admin-topbar-links" role="tablist" aria-label="管理员端主导航">
        <button
          v-for="item in adminPrimaryItems"
          :key="item.key"
          type="button"
          :class="['admin-topbar-link admin-primary-tab admin-tab', { 'is-current': isPrimaryActive(item) }]"
          :data-view="item.view"
          role="tab"
          :aria-selected="isPrimaryActive(item)"
          @click="openTab(item)"
        >
          <span>{{ item.label }}</span>
        </button>
      </div>

      <div class="admin-topbar-action-slot">
        <slot name="actions">
          <AdminTopbarActions />
        </slot>
      </div>
    </nav>

    <nav v-if="showContextbar" class="admin-contextbar" aria-label="当前位置">
      <button
        type="button"
        class="admin-contextbar-back"
        :disabled="!backTarget"
        @click="goBack"
      >
        <i class="fa-solid fa-angle-left" aria-hidden="true"></i>
        <span>{{ backLabel }}</span>
      </button>

      <span class="admin-contextbar-divider" aria-hidden="true"></span>

      <ol class="admin-breadcrumb">
        <li v-for="(crumb, index) in breadcrumbs" :key="`${crumb.label}-${index}`">
          <button
            v-if="crumb.to"
            type="button"
            class="admin-breadcrumb-link"
            @click="navigateTo(crumb.to)"
          >
            {{ crumb.label }}
          </button>
          <span v-else class="admin-breadcrumb-current">{{ crumb.label }}</span>
          <i v-if="index < breadcrumbs.length - 1" class="fa-solid fa-angle-right" aria-hidden="true"></i>
        </li>
      </ol>
    </nav>
  </header>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminTopbarActions from '@/components/admin/AdminTopbarActions.vue'
import {
  adminPrimaryItems,
  defaultAdminTab,
  findAdminPrimaryByPath,
  findAdminTabByPath,
  type AdminTabDefinition
} from '@/stores/adminTabs'

const props = withDefaults(defineProps<{ compactMobile?: boolean }>(), {
  compactMobile: false
})

const route = useRoute()
const router = useRouter()

const activePrimary = computed(() => findAdminPrimaryByPath(route.path))
const activePage = computed(() => findAdminTabByPath(route.path) || activePrimary.value || defaultAdminTab)
const subpageLabel = computed(() => String(route.meta.adminSubpage || ''))
const detailIdentifier = computed(() => {
  const value = route.params.id || route.query.code || route.query.workOrderNo || route.query.id
  return Array.isArray(value) ? String(value[0] || '') : String(value || '')
})
/** 一级页面直接使用主导航，只有二级页/详情页才显示上下文返回栏。 */
const showContextbar = computed(() => activePage.value.level !== '一级' || Boolean(subpageLabel.value) || Boolean(detailIdentifier.value))

const parentPage = computed(() => {
  if (activePage.value.level !== '二级') return undefined
  return adminPrimaryItems.find(item => item.label === activePage.value.parentLabel)
})

const backTarget = computed(() => {
  if (detailIdentifier.value && activePrimary.value?.key === 'orders') return '/admin/orders'
  if (parentPage.value) return parentPage.value.to
  return route.path === defaultAdminTab.to ? '' : defaultAdminTab.to
})

const backLabel = computed(() => {
  if (detailIdentifier.value && activePrimary.value?.key === 'orders') return '返回工单监管'
  if (parentPage.value) return `返回${parentPage.value.label}`
  return '返回管理总览'
})

const breadcrumbs = computed(() => {
  const items: Array<{ label: string; to?: string }> = []
  const current = activePage.value

  items.push({
    label: '运维管理',
    to: route.path === defaultAdminTab.to && !detailIdentifier.value ? undefined : defaultAdminTab.to
  })

  if (parentPage.value) {
    items.push({ label: parentPage.value.label, to: parentPage.value.to })
  } else if (current.key !== defaultAdminTab.key) {
    items.push({ label: current.label, to: detailIdentifier.value ? current.to : undefined })
  } else if (!detailIdentifier.value) {
    items.push({ label: current.label })
  }

  if (subpageLabel.value) items.push({ label: subpageLabel.value, to: detailIdentifier.value ? route.path : undefined })
  if (detailIdentifier.value) items.push({ label: detailIdentifier.value })
  if ((parentPage.value || detailIdentifier.value) && !subpageLabel.value) {
    const last = items[items.length - 1]
    if (!detailIdentifier.value && last?.label !== current.label) items.push({ label: current.label })
  }

  return items
})

function isPrimaryActive(item: AdminTabDefinition) {
  return activePrimary.value?.key === item.key
}

function openTab(tab: AdminTabDefinition) {
  if (tab.to !== route.path) void router.push(tab.to)
}

function navigateTo(path: string) {
  if (path !== route.path) void router.push(path)
}

function goBack() {
  if (backTarget.value) void router.push(backTarget.value)
}
</script>

<style>
.admin-topbar {
  position: relative;
  z-index: 40;
  flex: 0 0 auto;
  background: #16428c;
  color: #f8fbff;
  box-shadow: 0 3px 10px rgba(22, 66, 140, .2);
}

.admin-topbar-inner {
  display: flex;
  min-width: 0;
  min-height: 64px;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 0 24px;
}

.admin-topbar-logo {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 11px;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
  font: inherit;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: .02em;
  text-align: left;
  white-space: nowrap;
}

.admin-topbar-logo i { font-size: 22px; }

.admin-topbar-links {
  display: flex;
  min-width: 0;
  flex: 1 1 auto;
  align-self: stretch;
  align-items: center;
  justify-content: center;
  gap: 3px;
  overflow-x: auto;
  scrollbar-width: none;
}

.admin-topbar-links::-webkit-scrollbar { display: none; }

.admin-topbar-link {
  display: inline-flex;
  height: 40px;
  flex: 0 0 auto;
  align-items: center;
  border: 0;
  border-radius: 7px;
  background: transparent;
  padding: 0 16px;
  color: rgba(248, 251, 255, .8);
  cursor: pointer;
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
  transition: background-color .18s ease, color .18s ease;
  white-space: nowrap;
}

.admin-topbar-link:hover,
.admin-topbar-link:focus-visible {
  background: rgba(248, 251, 255, .12);
  color: #ffffff;
  outline: none;
}

.admin-topbar-link.is-current,
.admin-topbar-link.active {
  background: rgba(248, 251, 255, .18);
  box-shadow: inset 0 -2px 0 #ffffff;
  color: #ffffff;
}

.admin-topbar-action-slot {
  display: flex;
  min-width: 0;
  flex: 0 0 auto;
  align-items: center;
  gap: 12px;
}

.admin-contextbar {
  display: flex;
  min-height: 58px;
  min-width: 0;
  align-items: center;
  gap: 12px;
  border-bottom: 1px solid #dbe3ee;
  background: #ffffff;
  padding: 0 24px;
  color: #475569;
}

.admin-contextbar-back {
  display: inline-flex;
  min-height: 36px;
  flex: 0 0 auto;
  align-items: center;
  gap: 7px;
  border: 1px solid #cbd7e6;
  border-radius: 7px;
  background: #ffffff;
  padding: 0 11px;
  color: #263b57;
  cursor: pointer;
  font: inherit;
  font-size: 14px;
  font-weight: 800;
  transition: border-color 180ms ease, background-color 180ms ease, color 180ms ease, transform 120ms ease;
  white-space: nowrap;
}

.admin-contextbar-back i {
  color: #8ba0b9;
  font-size: 12px;
}

.admin-contextbar-back:hover:not(:disabled) {
  border-color: #9eb8d9;
  background: #f7faff;
  color: #16428c;
}

.admin-contextbar-back:active:not(:disabled) { transform: translateY(1px); }
.admin-contextbar-back:disabled { cursor: default; opacity: .52; }

.admin-contextbar-divider {
  width: 1px;
  height: 20px;
  flex: 0 0 auto;
  background: #d7e0eb;
}

.admin-breadcrumb {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 0;
  overflow-x: auto;
  margin: 0;
  padding: 4px 0;
  list-style: none;
  scrollbar-width: none;
}

.admin-breadcrumb::-webkit-scrollbar { display: none; }

.admin-breadcrumb li {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
  color: #4f6683;
  font-size: 14px;
  white-space: nowrap;
}

.admin-breadcrumb li + li { margin-left: 8px; }
.admin-breadcrumb li > i { color: #95a8bf; font-size: 12px; }

.admin-breadcrumb-link {
  border: 0;
  background: transparent;
  padding: 7px 0;
  color: #4f6683;
  cursor: pointer;
  font: inherit;
  transition: color 180ms ease;
}

.admin-breadcrumb-link:hover { color: #16428c; }

.admin-breadcrumb-current {
  display: inline-flex;
  min-height: 30px;
  align-items: center;
  border: 1px solid #cfe0fa;
  border-radius: 7px;
  background: #eef5ff;
  padding: 0 10px;
  color: #1455d9;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.admin-topbar-logo:focus-visible,
.admin-topbar-link:focus-visible,
.admin-contextbar-back:focus-visible,
.admin-breadcrumb-link:focus-visible {
  outline: 2px solid rgba(255, 255, 255, .9);
  outline-offset: 2px;
}

.admin-contextbar-back:focus-visible,
.admin-breadcrumb-link:focus-visible {
  outline-color: #2563eb;
}

@media (max-width: 1120px) {
  .admin-topbar-inner { gap: 12px; padding: 0 16px; }
  .admin-topbar-logo span { display: none; }
  .admin-topbar-link { padding: 0 11px; }
}

@media (max-width: 900px) {
  .admin-topbar-links { justify-content: flex-start; }
}

@media (max-width: 640px) {
  .admin-topbar-inner {
    flex-wrap: wrap;
    gap: 8px;
    padding: 10px 12px 8px;
  }

  .admin-topbar-logo {
    flex: 1 0 auto;
    font-size: 16px;
  }

  .admin-topbar-logo span { display: inline; }
  .admin-topbar-action-slot { margin-left: auto; }
  .admin-topbar-links {
    order: 3;
    min-height: 36px;
    flex: 1 0 100%;
    justify-content: flex-start;
  }

  .admin-topbar-link {
    height: 36px;
    padding: 0 10px;
    font-size: 12px;
  }

  .admin-contextbar {
    min-height: 54px;
    gap: 10px;
    padding: 0 12px;
  }

  .admin-contextbar-back {
    min-height: 34px;
    padding: 0 10px;
    font-size: 13px;
  }

  .admin-contextbar-divider { height: 22px; }
  .admin-breadcrumb li { gap: 8px; font-size: 14px; }
  .admin-breadcrumb li + li { margin-left: 8px; }
  .admin-breadcrumb-current { min-height: 32px; padding: 0 10px; }
}

@media (prefers-reduced-motion: reduce) {
  .admin-topbar-link,
  .admin-contextbar-back,
  .admin-breadcrumb-link { transition: none; }
}
</style>
