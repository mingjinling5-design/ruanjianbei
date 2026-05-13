<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: mobileMenuOpen }">
      <div class="brand-block">
        <div class="brand-mark">国</div>
        <div class="brand-copy">
          <div class="brand-title">国企检修智能中台</div>
          <div class="brand-subtitle">Maintenance AI Console</div>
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
          <div class="status-pill"><span class="status-dot" /> 大模型服务在线</div>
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
  background: var(--soe-canvas);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  width: 260px;
  background: #17202a;
  color: #fff;
  z-index: 30;
  display: flex;
  flex-direction: column;
  border-right: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-block {
  min-height: 76px;
  padding: 16px;
  display: flex;
  gap: 12px;
  align-items: center;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-mark {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  background: var(--soe-accent);
  color: #fff;
  font-weight: 800;
  border-radius: 4px;
}

.brand-copy {
  min-width: 0;
}

.brand-title {
  font-weight: 800;
  white-space: nowrap;
}

.brand-subtitle {
  color: rgba(255, 255, 255, 0.56);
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
  border-radius: 4px;
  color: rgba(255, 255, 255, 0.72);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 10px;
  font-size: 14px;
  text-decoration: none;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.nav-item:hover,
.nav-item.router-link-active {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.nav-item.router-link-active {
  box-shadow: inset 3px 0 0 var(--soe-accent);
}

.nav-icon {
  width: 28px;
  height: 28px;
  border-radius: 4px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.08);
}

.sidebar-footer {
  margin-top: auto;
  padding: 14px;
  display: grid;
  gap: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.system-card {
  display: grid;
  gap: 6px;
  color: rgba(255, 255, 255, 0.7);
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 6px;
  padding: 10px;
  font-size: 12px;
}

.system-card strong {
  color: #fff;
  font-size: 13px;
}

.role-switch {
  display: grid;
  gap: 8px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.72);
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
  background: rgba(245, 247, 250, 0.94);
  backdrop-filter: blur(12px);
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
  background: #fff;
  font-size: 13px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--soe-success);
}

.icon-action {
  width: 34px;
  height: 34px;
}

.user-chip,
.mobile-menu-btn {
  border: 1px solid var(--soe-line);
  background: #fff;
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
  border-radius: 4px;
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
    background: rgba(23, 32, 42, 0.48);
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
    background: rgba(255, 255, 255, 0.98);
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
    color: var(--soe-primary);
    font-weight: 700;
  }
}
</style>
