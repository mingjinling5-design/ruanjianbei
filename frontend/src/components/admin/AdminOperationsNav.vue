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

    <div class="admin-workspace-tabbar" aria-label="已打开的管理员页面标签">
      <div class="admin-workspace-heading">
        <span class="admin-workspace-kicker">工作区</span>
        <span class="admin-workspace-count">{{ openTabs.length }} 个标签</span>
      </div>

      <div class="admin-workspace-tab-scroll" role="tablist" aria-label="可切换页面标签">
        <div
          v-for="tab in openTabs"
          :key="tab.key"
          :class="['admin-workspace-tab', { 'is-active': isTabActive(tab) }]"
          role="tab"
          :aria-selected="isTabActive(tab)"
          :tabindex="isTabActive(tab) ? 0 : -1"
          @click="activateTab(tab)"
          @keydown.enter.prevent="activateTab(tab)"
          @keydown.space.prevent="activateTab(tab)"
        >
          <span class="admin-workspace-tab-icon"><i :class="tab.icon" aria-hidden="true"></i></span>
          <span class="admin-workspace-tab-copy">
            <small>
              <span class="admin-workspace-tab-level">{{ tab.level }}</span>
              <template v-if="tab.parentLabel"><span class="admin-workspace-tab-parent">{{ tab.parentLabel }}</span><span class="admin-workspace-tab-divider">/</span></template>
            </small>
            <strong>{{ tab.label }}</strong>
          </span>
          <button type="button" class="admin-workspace-tab-close" :aria-label="`关闭${tab.label}`" @click.stop="closeTab(tab)">
            <i class="fa-solid fa-xmark" aria-hidden="true"></i>
          </button>
        </div>
      </div>

      <div class="admin-workspace-actions">
        <button type="button" title="关闭其他标签" aria-label="关闭其他标签" :disabled="openTabs.length < 2" @click="closeOtherTabs">
          <i class="fa-solid fa-compress" aria-hidden="true"></i>
        </button>
        <button type="button" title="关闭全部标签" aria-label="关闭全部标签" @click="closeAllTabs">
          <i class="fa-solid fa-trash-can" aria-hidden="true"></i>
        </button>
      </div>
    </div>
  </header>
</template>

<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminTopbarActions from '@/components/admin/AdminTopbarActions.vue'
import {
  adminPrimaryItems,
  defaultAdminTab,
  findAdminPrimaryByPath,
  type AdminTabDefinition,
  useAdminTabs
} from '@/stores/adminTabs'

const props = withDefaults(defineProps<{ compactMobile?: boolean }>(), {
  compactMobile: false
})

const route = useRoute()
const router = useRouter()
const { openTabs, ensureAdminTab, closeAdminTab, closeOtherAdminTabs, closeAllAdminTabs } = useAdminTabs()

watch(() => route.path, path => {
  ensureAdminTab(path)
}, { immediate: true })

const activePrimary = computed(() => findAdminPrimaryByPath(route.path))
const activeTabKey = computed(() => openTabs.value.find(tab => tab.to === route.path)?.key || defaultAdminTab.key)

function isPrimaryActive(item: AdminTabDefinition) {
  return activePrimary.value?.key === item.key
}

function openTab(tab: AdminTabDefinition) {
  ensureAdminTab(tab.to)
  if (tab.to !== route.path) void router.push(tab.to)
}

function isTabActive(tab: AdminTabDefinition) {
  return tab.to === route.path
}

function activateTab(tab: AdminTabDefinition) {
  if (tab.to !== route.path) void router.push(tab.to)
}

function closeTab(tab: AdminTabDefinition) {
  const wasActive = isTabActive(tab)
  const next = closeAdminTab(tab.key)
  if (wasActive) void router.push(next.to)
}

function closeOtherTabs() {
  closeOtherAdminTabs(activeTabKey.value)
}

function closeAllTabs() {
  closeAllAdminTabs()
  if (route.path !== defaultAdminTab.to) void router.push(defaultAdminTab.to)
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

.admin-workspace-tabbar {
  display: flex;
  min-height: 48px;
  align-items: flex-end;
  gap: 12px;
  border-bottom: 1px solid #cfd9e6;
  background: #e9eef5;
  padding: 7px 18px 0;
  color: #475569;
}

.admin-workspace-heading {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  justify-content: center;
  align-self: stretch;
  gap: 2px;
  border-right: 1px solid #d0dae6;
  padding: 0 6px 7px 0;
}

.admin-workspace-kicker { color: #1e3a63; font-size: 12px; font-weight: 850; }
.admin-workspace-count { color: #94a3b8; font-size: 10px; white-space: nowrap; }

.admin-workspace-tab-scroll {
  display: flex;
  min-width: 0;
  flex: 1 1 auto;
  align-items: flex-end;
  gap: 5px;
  overflow-x: auto;
  scrollbar-width: none;
}

.admin-workspace-tab-scroll::-webkit-scrollbar { display: none; }

.admin-workspace-tab {
  position: relative;
  display: flex;
  min-width: 156px;
  max-width: 244px;
  min-height: 39px;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
  border: 1px solid #d5deea;
  border-bottom-color: #cfd9e6;
  border-radius: 9px 9px 0 0;
  background: #dfe6ef;
  padding: 6px 8px 7px 10px;
  color: #64748b;
  cursor: pointer;
  outline: none;
  transition: background 150ms ease-out, color 150ms ease-out, border-color 150ms ease-out, transform 150ms ease-out;
}

.admin-workspace-tab:hover { background: #f2f6fb; color: #334155; transform: translateY(-1px); }
.admin-workspace-tab.is-active { border-color: #c3d4e8; border-bottom-color: #fbfdff; background: #fbfdff; color: #1e293b; box-shadow: 0 -2px 0 #3478d4 inset; }
.admin-workspace-tab:focus-visible { box-shadow: 0 0 0 2px #60a5fa, 0 -2px 0 #3478d4 inset; }
.admin-workspace-tab-icon { display: inline-flex; width: 25px; height: 25px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 7px; background: #d2deeb; color: #54708f; font-size: 11px; }
.admin-workspace-tab.is-active .admin-workspace-tab-icon { background: #dceafe; color: #2563eb; }
.admin-workspace-tab-copy { display: grid; min-width: 0; flex: 1 1 auto; gap: 2px; text-align: left; }
.admin-workspace-tab-copy small { display: flex; min-width: 0; align-items: center; gap: 5px; overflow: hidden; color: #94a3b8; font-size: 10px; line-height: 1; white-space: nowrap; }
.admin-workspace-tab-level { color: #2563eb; font-weight: 850; }
.admin-workspace-tab-parent { overflow: hidden; text-overflow: ellipsis; }
.admin-workspace-tab-divider { color: #c0cad7; }
.admin-workspace-tab-copy strong { overflow: hidden; color: inherit; font-size: 12px; font-weight: 850; line-height: 1.2; text-overflow: ellipsis; white-space: nowrap; }
.admin-workspace-tab-close { display: inline-flex; width: 23px; height: 23px; flex: 0 0 auto; align-items: center; justify-content: center; border: 0; border-radius: 6px; background: transparent; color: #94a3b8; cursor: pointer; }
.admin-workspace-tab-close:hover { background: #fee2e2; color: #dc2626; }
.admin-workspace-actions { display: flex; flex: 0 0 auto; align-items: center; gap: 4px; padding-bottom: 7px; }
.admin-workspace-actions button { display: inline-flex; width: 28px; height: 28px; align-items: center; justify-content: center; border: 1px solid #d5deea; border-radius: 6px; background: #f5f8fc; color: #64748b; cursor: pointer; font-size: 11px; }
.admin-workspace-actions button:hover:not(:disabled) { border-color: #a9c7e9; background: #ffffff; color: #2563eb; }
.admin-workspace-actions button:disabled { cursor: not-allowed; opacity: .45; }

.admin-topbar-logo:focus-visible,
.admin-topbar-link:focus-visible,
.admin-workspace-actions button:focus-visible,
.admin-workspace-tab-close:focus-visible {
  outline: 2px solid rgba(255, 255, 255, .9);
  outline-offset: 2px;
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

  .admin-workspace-heading { display: none; }
  .admin-workspace-tabbar { gap: 8px; padding-right: 12px; padding-left: 12px; }
  .admin-workspace-tab { min-width: 148px; }
}

@media (prefers-reduced-motion: reduce) {
  .admin-topbar-link,
  .admin-workspace-tab { transition: none; }
}
</style>
