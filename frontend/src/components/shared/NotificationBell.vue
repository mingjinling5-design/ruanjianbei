<template>
  <div ref="root" class="notification-bell">
    <button
      type="button"
      class="notification-trigger"
      aria-label="打开通知中心"
      aria-haspopup="dialog"
      :aria-expanded="open"
      @click.stop="toggle"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M18 9a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4" /></svg>
      <span v-if="unreadCount" class="notification-count">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
    </button>

    <section v-if="open" class="notification-panel" role="dialog" aria-label="通知中心">
      <header class="notification-panel-head">
        <div><strong>通知中心</strong><span>{{ unreadCount }} 条未读任务提醒</span></div>
        <button type="button" class="notification-close" aria-label="关闭通知中心" @click="open = false">×</button>
      </header>
      <div class="notification-panel-list">
        <div v-if="loading" class="notification-empty">正在读取通知…</div>
        <div v-else-if="!notifications.length" class="notification-empty">暂无通知</div>
        <template v-else>
          <button
            v-for="item in notifications.slice(0, 8)"
            :key="String(item.id)"
            type="button"
            :class="['notification-item', { 'is-unread': isUnread(item) }]"
            @click="openNotification(item)"
          >
            <span :class="['notification-dot', severityClass(item.severity)]"></span>
            <span class="notification-item-copy">
              <strong>{{ item.title || '系统通知' }}</strong>
              <span>{{ item.message || '暂无通知内容' }}</span>
              <small>{{ notificationType(item) }} · {{ formatTime(item.createdAt || item.updatedAt) }}</small>
            </span>
          </button>
        </template>
      </div>
      <footer class="notification-panel-foot">
        <button type="button" :disabled="!unreadCount || markingAll" @click="markAllRead">{{ markingAll ? '处理中…' : '全部标记已读' }}</button>
        <button type="button" class="notification-manage" @click="goToNotifications">查看通知中心</button>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/api/modules'
import type { NotificationRow } from '@/types'

const props = withDefaults(defineProps<{ admin?: boolean }>(), { admin: false })
const router = useRouter()
const root = ref<HTMLElement | null>(null)
const open = ref(false)
const loading = ref(false)
const markingAll = ref(false)
const notifications = ref<NotificationRow[]>([])
let timer: number | undefined

const unreadCount = computed(() => notifications.value.filter(isUnread).length)

function isUnread(item: NotificationRow) {
  return !['READ', 'HANDLED', 'DONE', 'CLOSED'].includes(String(item.status || '').toUpperCase())
}

function severityClass(value?: string) {
  const text = String(value || '').toUpperCase()
  return /HIGH|URGENT|CRITICAL/.test(text) ? 'is-high' : /LOW|INFO/.test(text) ? 'is-low' : 'is-medium'
}

function notificationType(item: NotificationRow) {
  if (item.type === 'MAINTENANCE_PLAN') return item.notificationType === 'WORK_ORDER' ? '维护工单' : '维护计划'
  if (item.type === 'ANNOUNCEMENT') return '通知公告'
  return '系统提醒'
}

function formatTime(value?: string) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '--'
}

async function load() {
  loading.value = true
  try {
    const result = await api.listNotifications()
    notifications.value = Array.isArray(result) ? result : []
  } catch {
    notifications.value = []
  } finally {
    loading.value = false
  }
}

function toggle() {
  open.value = !open.value
  if (open.value) void load()
}

async function openNotification(item: NotificationRow) {
  if (isUnread(item)) {
    try {
      await api.markNotificationRead(String(item.id))
      item.status = 'READ'
    } catch { /* keep the notification visible when the read request fails */ }
  }
  const record = item as NotificationRow & { actionPath?: string; workOrderId?: string | number }
  const path = props.admin
    ? item.type === 'ANNOUNCEMENT' ? '/admin/announcements' : item.type === 'MAINTENANCE_PLAN' && record.workOrderId ? '/admin/orders' : '/admin/overview'
    : item.type === 'ANNOUNCEMENT' ? `/user/announcements?notificationId=${encodeURIComponent(String(item.id))}` : record.actionPath || (record.workOrderId ? '/user/tasks' : '/user/announcements')
  open.value = false
  void router.push(path)
}

async function markAllRead() {
  markingAll.value = true
  try {
    for (const item of notifications.value.filter(isUnread)) {
      await api.markNotificationRead(String(item.id))
      item.status = 'READ'
    }
  } finally {
    markingAll.value = false
  }
}

function goToNotifications() {
  open.value = false
  void router.push(props.admin ? '/admin/announcements' : '/user/announcements')
}

function handleOutsideClick(event: MouseEvent) {
  if (open.value && !root.value?.contains(event.target as Node)) open.value = false
}

onMounted(() => {
  void load()
  timer = window.setInterval(() => { void load() }, 60000)
  document.addEventListener('click', handleOutsideClick)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
  document.removeEventListener('click', handleOutsideClick)
})
</script>

<style scoped>
.notification-bell { position: relative; }
.notification-trigger { position: relative; display: flex; width: 40px; height: 40px; align-items: center; justify-content: center; border: 0; border-radius: 9px; background: transparent; color: #f8fbff; cursor: pointer; }
.notification-trigger:hover { background: rgba(255, 255, 255, .1); }
.notification-trigger:focus-visible { outline: 2px solid rgba(255,255,255,.85); outline-offset: 2px; }
.notification-trigger svg { width: 21px; height: 21px; fill: none; stroke: currentColor; stroke-linecap: round; stroke-linejoin: round; stroke-width: 1.9; }
.notification-count { position: absolute; top: -2px; right: -3px; min-width: 17px; height: 17px; display: flex; align-items: center; justify-content: center; border: 2px solid #16428c; border-radius: 999px; background: #ef4444; padding: 0 3px; color: #fff; font-size: 9px; font-weight: 900; }
.notification-panel { position: absolute; top: calc(100% + 10px); right: 0; z-index: 120; width: min(390px, calc(100vw - 24px)); overflow: hidden; border: 1px solid #dbe3ef; border-radius: 14px; background: #fff; color: #0f172a; box-shadow: 0 24px 60px rgba(15,23,42,.22); }
.notification-panel-head, .notification-panel-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 13px 14px; background: #f8fafc; }
.notification-panel-head { border-bottom: 1px solid #e8edf5; }
.notification-panel-head strong, .notification-panel-head span { display: block; }
.notification-panel-head strong { font-size: 14px; font-weight: 900; }
.notification-panel-head span { margin-top: 2px; color: #64748b; font-size: 11px; }
.notification-close { width: 28px; height: 28px; border: 1px solid #dbe3ef; border-radius: 7px; background: #fff; color: #64748b; cursor: pointer; font-size: 18px; line-height: 1; }
.notification-panel-list { max-height: 420px; overflow-y: auto; padding: 8px; }
.notification-item { display: flex; width: 100%; gap: 9px; border: 1px solid transparent; border-radius: 10px; background: #fff; padding: 10px; color: #334155; cursor: pointer; text-align: left; }
.notification-item:hover { border-color: #bfdbfe; background: #eff6ff; }
.notification-item:not(:last-child) { margin-bottom: 5px; }
.notification-item-copy { display: grid; min-width: 0; gap: 3px; }
.notification-item-copy strong { overflow: hidden; color: #1e293b; font-size: 12px; font-weight: 900; text-overflow: ellipsis; white-space: nowrap; }
.notification-item-copy span { color: #64748b; font-size: 11px; line-height: 1.5; }
.notification-item-copy small { color: #94a3b8; font-size: 10px; }
.notification-dot { width: 8px; height: 8px; flex: 0 0 auto; margin-top: 5px; border-radius: 999px; background: #94a3b8; }
.notification-item.is-unread .notification-dot { background: #f59e0b; }
.notification-dot.is-high { background: #ef4444 !important; }
.notification-dot.is-low { background: #22c55e !important; }
.notification-empty { padding: 34px 12px; color: #94a3b8; text-align: center; font-size: 12px; }
.notification-panel-foot { justify-content: flex-end; border-top: 1px solid #e8edf5; }
.notification-panel-foot button { border: 1px solid #dbe3ef; border-radius: 7px; background: #fff; padding: 7px 9px; color: #64748b; cursor: pointer; font-size: 11px; font-weight: 800; }
.notification-panel-foot button:disabled { cursor: not-allowed; opacity: .45; }
.notification-panel-foot .notification-manage { border-color: #2563eb; background: #2563eb; color: #fff; }
@media (max-width: 640px) { .notification-panel { right: -8px; width: min(360px, calc(100vw - 20px)); } }
</style>
