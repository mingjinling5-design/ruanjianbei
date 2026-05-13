<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: mobileMenuOpen }">
      <div class="brand-block">
        <div class="brand-mark">智</div>
        <div>
          <div class="brand-title">国企检修智库</div>
          <div class="brand-subtitle">Maintenance AI System</div>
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
        <div class="env-badge">LoongArch / 银河麒麟适配预留</div>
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
        <div>
          <div class="page-kicker">{{ route.meta.kicker || 'System' }}</div>
          <h1 class="page-title">{{ route.meta.title || '设备检修系统' }}</h1>
        </div>
        <div class="top-actions">
          <el-tag type="success" effect="plain">云端大模型在线</el-tag>
          <el-avatar :size="36">{{ auth.roleLabel.slice(0, 1) }}</el-avatar>
        </div>
      </header>

      <router-view />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Menu } from '@element-plus/icons-vue'
import { menus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { Role } from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileMenuOpen = ref(false)
const role = ref<Role>(auth.role)

const visibleMenus = computed(() => menus.filter((item) => item.roles.includes(auth.role)))

function handleRoleChange(nextRole: Role) {
  auth.setRole(nextRole)
  const stillAllowed = visibleMenus.value.some((item) => item.path === route.path)
  if (!stillAllowed) {
    router.push('/app/dashboard')
  }
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  background:
    radial-gradient(circle at 10% 0%, rgba(21, 71, 135, 0.08), transparent 30%),
    linear-gradient(180deg, #f8fbff 0%, #eef3f8 100%);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  width: 272px;
  background: #0f2b4c;
  color: #fff;
  z-index: 30;
  display: flex;
  flex-direction: column;
  border-right: 1px solid rgba(255, 255, 255, 0.12);
}

.brand-block {
  min-height: 88px;
  padding: 20px;
  display: flex;
  gap: 12px;
  align-items: center;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
}

.brand-mark {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  background: #c8102e;
  color: #fff;
  font-weight: 800;
  border-radius: 12px;
}

.brand-title {
  font-weight: 800;
  letter-spacing: 0.04em;
}

.brand-subtitle {
  color: rgba(255, 255, 255, 0.56);
  font-size: 12px;
  margin-top: 4px;
}

.nav-list {
  padding: 14px;
  display: grid;
  gap: 6px;
  overflow-y: auto;
}

.nav-item {
  min-height: 44px;
  width: 100%;
  border-radius: 12px;
  color: rgba(255, 255, 255, 0.76);
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 12px;
  cursor: pointer;
  font-size: 14px;
  text-decoration: none;
  transition: 0.18s ease;
}

.nav-item:hover,
.nav-item.router-link-active {
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}

.nav-item.router-link-active {
  box-shadow: inset 3px 0 0 #c8102e;
}

.nav-icon {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.1);
}

.sidebar-footer {
  margin-top: auto;
  padding: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
}

.env-badge {
  color: rgba(255, 255, 255, 0.72);
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 10px;
  padding: 10px;
  font-size: 12px;
  margin-bottom: 12px;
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
  margin-left: 272px;
  width: calc(100% - 272px);
  min-height: 100vh;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  min-height: 88px;
  padding: 18px 28px;
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  background: rgba(248, 251, 255, 0.88);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid #d9e2ec;
}

.page-title {
  margin: 4px 0 0;
  font-size: clamp(22px, 2.4vw, 32px);
  color: #102a43;
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.mobile-menu-btn {
  display: none;
  width: 44px;
  height: 44px;
  border: 1px solid #ccd6e0;
  border-radius: 12px;
  background: #fff;
  font-size: 20px;
}

@media (max-width: 760px) {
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
    background: rgba(15, 43, 76, 0.42);
  }

  .main-shell {
    width: 100%;
    margin-left: 0;
  }

  .topbar {
    padding: 14px 16px;
  }

  .mobile-menu-btn {
    display: inline-grid;
    place-items: center;
  }

  .top-actions .el-tag {
    display: none;
  }
}
</style>
