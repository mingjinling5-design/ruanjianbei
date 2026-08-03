<template>
  <div ref="root" class="admin-topbar-actions">
    <button type="button" class="admin-notification-button" aria-label="打开通知中心" @click="navigate('/admin/announcements')">
      <i class="fa-regular fa-bell" aria-hidden="true"></i>
    </button>

    <div class="admin-account-root">
      <button
        type="button"
        class="admin-account-trigger-shared"
        aria-haspopup="menu"
        :aria-expanded="menuOpen"
        @click.stop="menuOpen = !menuOpen"
      >
        <span class="admin-account-avatar" aria-hidden="true">{{ initial }}</span>
        <span class="admin-account-copy">
          <strong>{{ displayName }}</strong>
          <small>平台治理中心 <i class="fa-solid fa-angle-down" :class="{ 'rotate-180': menuOpen }" aria-hidden="true"></i></small>
        </span>
      </button>

      <div v-if="menuOpen" class="admin-account-menu-shared" role="menu" aria-label="平台治理中心菜单">
        <div class="admin-account-menu-head-shared">
          <span class="admin-account-avatar is-light" aria-hidden="true">{{ initial }}</span>
          <span><strong>{{ displayName }}</strong><small>平台治理中心</small></span>
        </div>
        <button type="button" role="menuitem" @click="navigate('/admin/announcements')">
          <i class="fa-solid fa-bullhorn" aria-hidden="true"></i>
          <span><b>通知公告</b><small>发布与管理全系统公告</small></span>
        </button>
        <button type="button" role="menuitem" @click="navigate('/admin/profile')">
          <i class="fa-regular fa-user" aria-hidden="true"></i>
          <span><b>个人中心</b><small>账号资料与安全</small></span>
        </button>
        <button type="button" role="menuitem" @click="navigate('/admin/settings')">
          <i class="fa-solid fa-sliders" aria-hidden="true"></i>
          <span><b>系统设置</b><small>全局参数、通知与运维策略</small></span>
        </button>
        <div class="admin-account-menu-divider-shared"></div>
        <button type="button" role="menuitem" class="is-danger" @click="logout">
          <i class="fa-solid fa-arrow-right-from-bracket" aria-hidden="true"></i>
          <span><b>退出登录</b><small>安全退出管理后台</small></span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const root = ref<HTMLElement | null>(null)
const menuOpen = ref(false)
const displayName = ref(resolveAdminName())
const initial = computed(() => displayName.value.trim().slice(0, 1) || '管')

function resolveAdminName() {
  const savedName = localStorage.getItem('admin_name') || ''
  const username = localStorage.getItem('username') || ''
  return savedName || (username && username !== 'admin' ? username : '系统管理员')
}

function navigate(path: string) {
  menuOpen.value = false
  if (path !== router.currentRoute.value.path) void router.push(path)
}

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  menuOpen.value = false
  void router.replace('/admin/login')
}

function handleOutsideClick(event: MouseEvent) {
  if (menuOpen.value && !root.value?.contains(event.target as Node)) menuOpen.value = false
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') menuOpen.value = false
}

onMounted(() => {
  document.addEventListener('click', handleOutsideClick)
  document.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleOutsideClick)
  document.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped>
.admin-topbar-actions { display: flex; align-items: center; gap: 12px; }

.admin-notification-button {
  position: relative;
  display: flex;
  width: 40px;
  height: 40px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: #f8fbff;
  cursor: pointer;
  font-size: 18px;
  transition: background 150ms ease-out;
}

.admin-notification-button:hover { background: rgba(255, 255, 255, .1); }

.admin-account-root {
  position: relative;
  border-left: 1px solid rgba(255, 255, 255, .2);
  padding-left: 12px;
}

.admin-account-trigger-shared {
  display: flex;
  align-items: center;
  gap: 9px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  padding: 5px 8px;
  color: #f8fbff;
  cursor: pointer;
  text-align: left;
  transition: background 150ms ease-out;
}

.admin-account-trigger-shared:hover { background: rgba(255, 255, 255, .1); }

.admin-account-avatar {
  display: flex;
  width: 34px;
  height: 34px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  border: 1px solid rgba(255, 255, 255, .28);
  border-radius: 999px;
  background: rgba(255, 255, 255, .16);
  color: #fbfdff;
  font-size: 13px;
  font-weight: 900;
}

.admin-account-avatar.is-light {
  border-color: #cbdcff;
  background: #eaf1ff;
  color: #16428c;
}

.admin-account-copy { display: flex; min-width: 112px; flex-direction: column; }
.admin-account-copy strong { font-size: 13px; line-height: 1.25; }
.admin-account-copy small { margin-top: 2px; color: rgba(248, 251, 255, .7); font-size: 11px; }
.admin-account-copy i { margin-left: 4px; transition: transform 160ms cubic-bezier(.16, 1, .3, 1); }
.rotate-180 { transform: rotate(180deg); }

.admin-notification-button:focus-visible,
.admin-account-trigger-shared:focus-visible { outline: 2px solid rgba(255, 255, 255, .82); outline-offset: 2px; }

.admin-account-menu-shared {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  z-index: 120;
  width: 292px;
  overflow: hidden;
  border: 1px solid #dbe3ef;
  border-radius: 14px;
  background: #ffffff;
  box-shadow: 0 18px 42px rgba(15, 23, 42, .18);
  color: #334155;
}

.admin-account-menu-head-shared {
  display: flex;
  align-items: center;
  gap: 10px;
  border-bottom: 1px solid #e8edf5;
  background: #f5f8fd;
  padding: 14px;
}

.admin-account-menu-head-shared strong,
.admin-account-menu-head-shared small { display: block; }
.admin-account-menu-head-shared strong { color: #0f172a; font-size: 13px; font-weight: 900; }
.admin-account-menu-head-shared small { margin-top: 2px; color: #64748b; font-size: 11px; }

.admin-account-menu-shared > button {
  display: grid;
  width: 100%;
  grid-template-columns: 34px 1fr;
  align-items: center;
  gap: 10px;
  border: 0;
  background: transparent;
  padding: 10px 14px;
  color: #334155;
  cursor: pointer;
  text-align: left;
  transition: background 150ms ease-out, color 150ms ease-out;
}

.admin-account-menu-shared > button:hover { background: #eff6ff; color: #16428c; }
.admin-account-menu-shared > button:focus-visible { outline: 2px solid #2563eb; outline-offset: -2px; }
.admin-account-menu-shared > button > i { display: flex; width: 30px; height: 30px; align-items: center; justify-content: center; border-radius: 8px; background: #f1f5f9; color: #47617f; }
.admin-account-menu-shared > button b,
.admin-account-menu-shared > button small { display: block; }
.admin-account-menu-shared > button b { color: inherit; font-size: 13px; font-weight: 900; }
.admin-account-menu-shared > button small { margin-top: 2px; color: #94a3b8; font-size: 11px; }
.admin-account-menu-shared > button.is-danger { color: #c2413a; }
.admin-account-menu-shared > button.is-danger:hover { background: #fef2f2; }
.admin-account-menu-divider-shared { height: 1px; margin: 4px 0; background: #e8edf5; }

@media (max-width: 1120px) {
  .admin-account-copy { display: none; }
}

@media (max-width: 640px) {
  .admin-account-trigger-shared { padding-right: 0; padding-left: 0; }
  .admin-account-root { padding-left: 8px; }
  .admin-account-menu-shared { right: -4px; width: min(292px, calc(100vw - 24px)); }
}

@media (prefers-reduced-motion: reduce) {
  .admin-notification-button,
  .admin-account-trigger-shared,
  .admin-account-copy i,
  .admin-account-menu-shared > button { transition: none; }
}
</style>
