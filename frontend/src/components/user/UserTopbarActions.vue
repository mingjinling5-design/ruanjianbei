<template>
  <div ref="root" class="user-topbar-actions">
    <button type="button" class="notification-button" aria-label="打开通知中心">
      <i class="fa-regular fa-bell text-xl"></i>
      <span id="nav-alert-count" class="notification-badge hidden">0</span>
    </button>

    <div class="account-wrap">
      <button
        type="button"
        class="account-trigger"
        aria-haspopup="menu"
        :aria-expanded="menuOpen"
        @click.stop="menuOpen = !menuOpen"
      >
        <span class="account-avatar">
          <img v-if="avatarObjectUrl" :src="avatarObjectUrl" alt="" />
          <template v-else>{{ initial }}</template>
        </span>
        <span class="account-copy">
          <strong>{{ displayName }}</strong>
          <small>员工工作中心 <i class="fa-solid fa-angle-down" :class="{ 'rotate-180': menuOpen }"></i></small>
        </span>
      </button>

      <div v-if="menuOpen" class="account-menu" role="menu" aria-label="员工工作中心菜单">
        <div class="account-menu-head">
          <span class="account-avatar is-light">
            <img v-if="avatarObjectUrl" :src="avatarObjectUrl" alt="" />
            <template v-else>{{ initial }}</template>
          </span>
          <span><strong>{{ displayName }}</strong><small>{{ groupName }}</small></span>
        </div>
        <button type="button" role="menuitem" @click="navigate('/user/announcements')">
          <i class="fa-solid fa-bullhorn"></i><span><b>公告与消息</b><small>查看系统公告和未读提醒</small></span>
        </button>
        <button type="button" role="menuitem" @click="navigate('/user/profile')">
          <i class="fa-regular fa-user"></i><span><b>个人中心</b><small>维护联系方式和个人资料</small></span>
        </button>
        <button type="button" role="menuitem" @click="navigate('/user/settings')">
          <i class="fa-solid fa-sliders"></i><span><b>偏好设置</b><small>通知方式、免打扰和账号安全</small></span>
        </button>
        <div class="menu-divider"></div>
        <button type="button" role="menuitem" class="is-danger" @click="logout">
          <i class="fa-solid fa-arrow-right-from-bracket"></i><span><b>退出登录</b><small>安全退出员工工作台</small></span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/api/modules'

const router = useRouter()
const root = ref<HTMLElement | null>(null)
const menuOpen = ref(false)
const displayName = ref(localStorage.getItem('user_display_name') || localStorage.getItem('username') || '维修人员')
const groupName = ref(localStorage.getItem('user_group_name') || '维修班组')
const avatarObjectUrl = ref('')
const initial = computed(() => displayName.value.trim().slice(0, 1) || '维')

function replaceAvatarObjectUrl(nextUrl = '') {
  if (avatarObjectUrl.value) URL.revokeObjectURL(avatarObjectUrl.value)
  avatarObjectUrl.value = nextUrl
}

async function loadAvatar() {
  try {
    const blob = await api.getCurrentAvatar()
    replaceAvatarObjectUrl(URL.createObjectURL(blob))
  } catch {
    replaceAvatarObjectUrl()
  }
}

async function loadProfile() {
  try {
    const profile = await api.getCurrentProfile()
    displayName.value = profile.name || profile.username || displayName.value
    groupName.value = profile.groupName || groupName.value
    localStorage.setItem('user_display_name', displayName.value)
    localStorage.setItem('user_group_name', groupName.value)
    if (profile.avatarUrl) await loadAvatar()
    else replaceAvatarObjectUrl()
  } catch {
    // 保留本地缓存，避免顶部账号区因接口短暂不可用而闪烁。
  }
}

function navigate(path: string) {
  menuOpen.value = false
  void router.push(path)
}

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  menuOpen.value = false
  void router.replace('/user/login')
}

function handleOutsideClick(event: MouseEvent) {
  if (menuOpen.value && !root.value?.contains(event.target as Node)) menuOpen.value = false
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') menuOpen.value = false
}

function handleProfileUpdated(event: Event) {
  const detail = (event as CustomEvent<{ name?: string; groupName?: string; avatarUrl?: string }>).detail || {}
  if (detail.name) displayName.value = detail.name
  if (detail.groupName) groupName.value = detail.groupName
  if (detail.avatarUrl) void loadAvatar()
}

onMounted(() => {
  document.addEventListener('click', handleOutsideClick)
  document.addEventListener('keydown', handleKeydown)
  window.addEventListener('aifix:user-profile-updated', handleProfileUpdated)
  void loadProfile()
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleOutsideClick)
  document.removeEventListener('keydown', handleKeydown)
  window.removeEventListener('aifix:user-profile-updated', handleProfileUpdated)
  replaceAvatarObjectUrl()
})
</script>

<style scoped>
.user-topbar-actions { display: flex; align-items: center; gap: 12px; }
.notification-button { position: relative; display: flex; width: 40px; height: 40px; align-items: center; justify-content: center; border-radius: 9px; color: oklch(98% 0.005 255); transition: background 150ms ease-out; }
.notification-button:hover { background: rgba(255, 255, 255, .1); }
.notification-button:focus-visible, .account-trigger:focus-visible { outline: 2px solid rgba(255, 255, 255, .82); outline-offset: 2px; }
.notification-badge { position: absolute; top: -2px; right: -2px; min-width: 17px; height: 17px; align-items: center; justify-content: center; border: 2px solid #16428c; border-radius: 999px; background: #ef4444; padding: 0 3px; color: #fefcfc; font-size: 10px; font-weight: 800; }
.notification-badge:not(.hidden) { display: flex; }
.account-wrap { position: relative; border-left: 1px solid rgba(255, 255, 255, .2); padding-left: 12px; }
.account-trigger { display: flex; align-items: center; gap: 9px; border-radius: 9px; padding: 5px 8px; color: #f8fbff; text-align: left; transition: background 150ms ease-out; }
.account-trigger:hover { background: rgba(255, 255, 255, .1); }
.account-avatar { display: flex; width: 34px; height: 34px; flex: 0 0 auto; align-items: center; justify-content: center; border: 1px solid rgba(255, 255, 255, .28); border-radius: 999px; background: rgba(255, 255, 255, .16); color: #fbfdff; font-size: 13px; font-weight: 900; }
.account-avatar img { width: 100%; height: 100%; border-radius: inherit; object-fit: cover; }
.account-avatar.is-light { border-color: #cbdcff; background: #eaf1ff; color: #16428c; }
.account-copy { display: flex; flex-direction: column; min-width: 112px; }
.account-copy strong { font-size: 13px; line-height: 1.25; }
.account-copy small { margin-top: 2px; color: rgba(248, 251, 255, .7); font-size: 11px; }
.account-copy i { margin-left: 4px; transition: transform 160ms cubic-bezier(.16, 1, .3, 1); }
.account-menu { position: absolute; top: calc(100% + 10px); right: 0; z-index: 120; width: 292px; overflow: hidden; border: 1px solid #dbe3ef; border-radius: 14px; background: #fbfdff; color: #0f172a; box-shadow: 0 24px 60px rgba(15, 23, 42, .22); animation: menu-in 160ms cubic-bezier(.16, 1, .3, 1); }
.account-menu-head { display: flex; align-items: center; gap: 10px; padding: 14px; border-bottom: 1px solid #e8edf5; background: #f5f8fd; }
.account-menu-head > span:last-child { min-width: 0; }
.account-menu-head strong { display: block; overflow: hidden; color: #0f172a; font-size: 13px; font-weight: 900; text-overflow: ellipsis; white-space: nowrap; }
.account-menu-head small { display: block; margin-top: 2px; color: #64748b; font-size: 11px; }
.account-menu > button { width: 100%; display: grid; grid-template-columns: 34px 1fr; align-items: center; gap: 10px; padding: 10px 14px; color: #334155; text-align: left; transition: background 150ms ease-out, color 150ms ease-out; }
.account-menu > button:hover { background: #eff6ff; color: #16428c; }
.account-menu > button:focus-visible { outline: 2px solid #2563eb; outline-offset: -2px; }
.account-menu > button > i { display: flex; width: 30px; height: 30px; align-items: center; justify-content: center; border-radius: 8px; background: #f1f5f9; color: #47617f; }
.account-menu b { display: block; font-size: 13px; font-weight: 900; }
.account-menu small { display: block; margin-top: 2px; color: #94a3b8; font-size: 11px; }
.account-menu > button.is-danger { color: #c2413a; }
.account-menu > button.is-danger:hover { background: #fef2f2; }
.menu-divider { height: 1px; margin: 4px 0; background: #e8edf5; }
@keyframes menu-in { from { opacity: 0; transform: translateY(-5px) scale(.98); } to { opacity: 1; transform: translateY(0) scale(1); } }
@media (max-width: 900px) { .account-copy { display: none; } }
@media (prefers-reduced-motion: reduce) { .account-menu { animation: none; } .account-copy i { transition: none; } }
</style>
