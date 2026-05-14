<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: mobileMenuOpen }">
      <div class="brand-block">
        <div class="brand-mark">国</div>
        <div class="brand-copy">
          <div class="brand-title">智维中枢</div>
          <div class="brand-subtitle">Maintenance Operations Hub</div>
        </div>
      </div>

      <nav class="nav-list" aria-label="主导航">
        <router-link
          v-for="item in visibleMenus"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          @click="mobileMenuOpen = false"
        >
          <span class="nav-icon"><el-icon><component :is="item.icon" /></el-icon></span>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="sidebar-footer">
        <div class="system-card">
          <span>国产化适配</span>
          <strong>银河麒麟 / LoongArch</strong>
        </div>
        <div class="role-switch">
          <span>当前角色</span>
          <el-select v-model="role" size="small" class="role-select" @change="handleRoleChange">
            <el-option label="维修人员" value="worker" />
            <el-option label="审核员" value="auditor" />
            <el-option label="管理员" value="admin" />
          </el-select>
        </div>
      </div>
    </aside>

    <div v-if="mobileMenuOpen" class="mobile-mask" @click="mobileMenuOpen = false" />

    <main class="main-shell">
      <header class="topbar">
        <button class="mobile-menu-btn" aria-label="打开菜单" @click="mobileMenuOpen = true">
          <el-icon><Menu /></el-icon>
        </button>
        <div class="title-area">
          <div class="page-kicker">{{ route.meta.kicker || 'System' }}</div>
          <h1 class="page-title">{{ route.meta.title || '设备检修系统' }}</h1>
        </div>
        <div class="top-actions">
          <div class="status-pill"><span class="status-dot" /> 业务服务在线</div>
          <el-button :icon="Bell" text class="icon-action" aria-label="消息通知" />
          <el-dropdown trigger="click">
            <button class="user-chip" aria-label="用户菜单">
              <el-avatar :size="30">{{ auth.roleLabel.slice(0, 1) }}</el-avatar>
              <span>{{ auth.roleLabel }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ auth.username }}</el-dropdown-item>
                <el-dropdown-item @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <div class="mobile-tabs" aria-label="移动端快捷导航">
        <router-link
          v-for="item in mobileMenus"
          :key="item.path"
          :to="item.path"
          class="mobile-tab"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.shortLabel }}</span>
        </router-link>
      </div>

      <router-view />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown, Bell, Menu } from '@element-plus/icons-vue'
import { menus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { Role } from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileMenuOpen = ref(false)
const role = ref<Role>(auth.role)

const visibleMenus = computed(() => menus.filter((item) => item.roles.includes(auth.role)))
const mobileMenus = computed(() =>
  visibleMenus.value.slice(0, 5).map((item) => ({
    ...item,
    shortLabel: item.label.replace('智能', '').replace('管理', '')
  }))
)

function handleRoleChange(nextRole: Role) {
  auth.setRole(nextRole)
  const stillAllowed = visibleMenus.value.some((item) => item.path === route.path)
  if (!stillAllowed) {
    router.push('/app/dashboard')
  }
}

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  background: transparent;
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  width: 260px;
  background:
    radial-gradient(circle at 50% 0%, rgba(108, 63, 245, 0.18), transparent 36%),
    linear-gradient(180deg, rgba(255, 250, 245, 0.92), rgba(246, 239, 255, 0.86));
  color: var(--soe-ink);
  z-index: 30;
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--soe-line);
  backdrop-filter: blur(18px);
}

.brand-block {
  min-height: 76px;
  padding: 16px;
  display: flex;
  gap: 12px;
  align-items: center;
  border-bottom: 1px solid var(--soe-line);
}

.brand-mark {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  background:
    linear-gradient(135deg, #6c3ff5, #ff9b6b);
  color: #faf9f5;
  font-weight: 800;
  border-radius: 12px;
  box-shadow: 0 16px 38px rgba(108, 63, 245, 0.22);
}

.brand-copy {
  min-width: 0;
}

.brand-title {
  font-weight: 800;
  white-space: nowrap;
}

.brand-subtitle {
  color: var(--soe-ink-soft);
  font-size: 12px;
  margin-top: 3px;
}

.nav-list {
  padding: 12px;
  display: grid;
  gap: 4px;
  overflow-y: auto;
}

.nav-item {
  min-height: 42px;
  width: 100%;
  border-radius: 10px;
  color: var(--soe-ink-muted);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 10px;
  font-size: 14px;
  text-decoration: none;
  transition: background-color 0.16s ease, color 0.16s ease, transform 0.16s ease;
}

.nav-item:hover,
.nav-item.router-link-active {
  background: rgba(108, 63, 245, 0.11);
  color: var(--soe-ink);
}

.nav-item.router-link-active {
  box-shadow: inset 3px 0 0 var(--soe-primary);
}

.nav-item:hover {
  transform: translateX(2px);
}

.nav-icon {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.58);
}

.sidebar-footer {
  margin-top: auto;
  padding: 14px;
  display: grid;
  gap: 12px;
  border-top: 1px solid var(--soe-line);
}

.system-card {
  display: grid;
  gap: 6px;
  color: var(--soe-ink-muted);
  background: rgba(255, 255, 255, 0.54);
  border: 1px solid var(--soe-line);
  border-radius: 12px;
  padding: 10px;
  font-size: 12px;
}

.system-card strong {
  color: var(--soe-ink);
  font-size: 13px;
}

.role-switch {
  display: grid;
  gap: 8px;
  font-size: 13px;
  color: var(--soe-ink-muted);
}

.role-select {
  width: 100%;
}

.main-shell {
  margin-left: 260px;
  width: calc(100% - 260px);
  min-height: 100vh;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  min-height: 72px;
  padding: 12px 24px;
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  background: rgba(255, 250, 245, 0.78);
  backdrop-filter: blur(18px);
  border-bottom: 1px solid var(--soe-line);
}

.title-area {
  min-width: 0;
}

.page-title {
  margin: 3px 0 0;
  font-size: 24px;
  line-height: 1.25;
  color: var(--soe-ink);
  font-weight: 720;
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-pill {
  min-height: 32px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 0 10px;
  border: 1px solid var(--soe-line);
  border-radius: 999px;
  color: var(--soe-ink-muted);
  background: rgba(255, 255, 255, 0.62);
  font-size: 13px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--soe-success);
  box-shadow: 0 0 16px rgba(90, 193, 122, 0.48);
}

.icon-action {
  width: 34px;
  height: 34px;
}

.user-chip,
.mobile-menu-btn {
  border: 1px solid var(--soe-line);
  background: rgba(255, 255, 255, 0.72);
  color: var(--soe-ink);
}

.user-chip {
  min-height: 36px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border-radius: 999px;
  padding: 3px 10px 3px 3px;
  cursor: pointer;
}

.mobile-menu-btn {
  display: none;
  width: 40px;
  height: 40px;
  border-radius: 10px;
  font-size: 20px;
}

.mobile-tabs {
  display: none;
}

@media (max-width: 860px) {
  .sidebar {
    transform: translateX(-100%);
    transition: transform 0.2s ease;
  }

  .sidebar.open {
    transform: translateX(0);
  }

  .mobile-mask {
    position: fixed;
    inset: 0;
    z-index: 25;
    background: rgba(20, 20, 19, 0.32);
  }

  .main-shell {
    width: 100%;
    margin-left: 0;
  }

  .topbar {
    min-height: 64px;
    padding: 10px 12px;
  }

  .mobile-menu-btn {
    display: inline-grid;
    place-items: center;
    flex: 0 0 auto;
  }

  .page-title {
    font-size: 19px;
  }

  .status-pill,
  .icon-action,
  .user-chip span,
  .user-chip .el-icon {
    display: none;
  }

  .mobile-tabs {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 22;
    display: grid;
    grid-template-columns: repeat(5, minmax(0, 1fr));
    min-height: 62px;
    background: rgba(255, 250, 245, 0.94);
    backdrop-filter: blur(16px);
    border-top: 1px solid var(--soe-line);
  }

  .mobile-tab {
    display: grid;
    place-items: center;
    align-content: center;
    gap: 3px;
    color: var(--soe-ink-muted);
    font-size: 11px;
    text-decoration: none;
  }

  .mobile-tab.router-link-active {
    color: var(--soe-primary-strong);
    font-weight: 700;
  }
}
</style>
