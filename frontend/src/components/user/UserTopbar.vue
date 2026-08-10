<template>
  <nav v-if="!embedded" class="user-topbar" aria-label="员工端主导航">
    <RouterLink class="user-topbar-logo" to="/user/home" aria-label="返回首页">
      <i class="fa-solid fa-cube" aria-hidden="true"></i>
      <span>智能设备检修系统</span>
    </RouterLink>

    <div v-if="!hideNav" class="user-topbar-nav" aria-label="用户端主导航">
      <RouterLink
        v-for="item in navItems"
        :key="item.key"
        :to="item.to"
        :class="{ 'is-current': activeKey === item.key }"
      >
        {{ item.label }}
      </RouterLink>
    </div>

    <div class="user-topbar-actions">
      <slot name="actions" />
      <UserTopbarActions v-if="actions" />
    </div>
  </nav>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'

withDefaults(defineProps<{
  /** 以 iframe 嵌入工作台容器时隐藏整条顶部栏，避免工作台内出现第二套标题栏。 */
  embedded?: boolean
  /** 隐藏主导航链接，仅保留 Logo 与右侧操作按钮（详情页用）。 */
  hideNav?: boolean
  /** 是否在右侧渲染用户操作区（通知铃铛、主题切换、账号入口）。 */
  actions?: boolean
}>(), {
  embedded: false,
  hideNav: false,
  actions: true
})

const route = useRoute()

const navItems = [
  { key: 'home', to: '/user/home', label: '首页' },
  { key: 'workbench', to: '/user/workbench', label: '工作台' },
  { key: 'tasks', to: '/user/tasks', label: '任务中心' },
  { key: 'knowledge', to: '/user/knowledge', label: '智能知识库' },
  { key: 'devices', to: '/user/devices', label: '设备台账' }
]

const activeKey = computed(() => {
  const path = route.path
  if (path.startsWith('/user/workbench')) return 'workbench'
  if (path.startsWith('/user/tasks') || path.startsWith('/user/workorder-detail')) return 'tasks'
  if (path.startsWith('/user/knowledge')) return 'knowledge'
  if (path.startsWith('/user/devices') || path.startsWith('/user/device-detail')) return 'devices'
  return 'home'
})
</script>

<style scoped>
.user-topbar {
  z-index: 50;
  position: sticky;
  top: 0;
  display: flex;
  height: 56px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  background: #16428c;
  padding: 0 24px;
  color: oklch(0.98 0.01 255);
  box-shadow: 0 3px 10px oklch(0.3 0.08 258 / 0.2);
}

.user-topbar-logo {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 11px;
  color: inherit;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: .02em;
  text-decoration: none;
}

.user-topbar-logo i {
  font-size: 22px;
}

.user-topbar-nav {
  display: flex;
  min-width: 0;
  align-self: stretch;
  align-items: center;
  gap: 3px;
}

.user-topbar-nav a {
  display: inline-flex;
  height: 40px;
  align-items: center;
  border-radius: 7px;
  padding: 0 16px;
  color: oklch(0.95 0.015 255);
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
  transition: background-color .18s ease;
  white-space: nowrap;
}

.user-topbar-nav a:hover,
.user-topbar-nav a:focus-visible {
  background: oklch(0.98 0.01 255 / 0.12);
  outline: none;
}

.user-topbar-nav a.is-current {
  background: oklch(0.98 0.01 255 / 0.18);
  box-shadow: inset 0 -2px 0 oklch(0.98 0.01 255);
}

.user-topbar-actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 12px;
}

@media (max-width: 1120px) {
  .user-topbar {
    gap: 12px;
    padding: 0 16px;
  }

  .user-topbar-logo span {
    display: none;
  }

  .user-topbar-nav a {
    padding: 0 11px;
  }
}

@media (max-width: 760px) {
  .user-topbar {
    height: auto;
    min-width: 0;
    flex-wrap: wrap;
    gap: 8px 12px;
    padding: 10px 12px;
  }

  .user-topbar-logo {
    flex: 1 1 auto;
  }

  .user-topbar-logo span {
    overflow: hidden;
    font-size: 16px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .user-topbar-nav {
    order: 3;
    display: flex;
    width: 100%;
    min-width: 0;
    align-self: auto;
    flex-wrap: nowrap;
    overflow-x: auto;
    overscroll-behavior-x: contain;
    scrollbar-width: none;
  }

  .user-topbar-nav::-webkit-scrollbar {
    display: none;
  }

  .user-topbar-nav a {
    flex: 0 0 auto;
    height: 36px;
    padding: 0 12px;
  }

  .user-topbar-actions {
    flex: 0 0 auto;
  }
}

@media (prefers-reduced-motion: reduce) {
  .user-topbar-nav a {
    transition: none;
  }
}
</style>
