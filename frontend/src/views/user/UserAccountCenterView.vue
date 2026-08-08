<template>
  <div class="account-page min-h-screen bg-slate-100 text-slate-800">
    <nav class="sticky top-0 z-50 flex h-14 items-center justify-between bg-[#16428c] px-6 text-white shadow-md">
      <div class="flex items-center gap-3">
        <i class="fa-solid fa-cube text-2xl"></i>
        <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
      </div>
      <div class="flex items-center gap-1 text-sm font-medium">
        <RouterLink v-for="item in navItems" :key="item.path" :to="item.path" class="rounded px-4 py-2 transition hover:bg-white/10">{{ item.label }}</RouterLink>
      </div>
      <UserTopbarActions />
    </nav>

    <main class="mx-auto grid max-w-[1440px] grid-cols-[230px_minmax(0,1fr)] gap-5 p-5">
      <aside class="self-start rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
        <div class="px-3 pb-3 pt-2">
          <div class="text-[11px] font-black uppercase tracking-[0.16em] text-blue-600">员工工作中心</div>
          <p class="mt-2 text-xs leading-5 text-slate-500">管理消息、资料和个人偏好。</p>
        </div>
        <RouterLink v-for="item in accountNav" :key="item.path" :to="item.path" class="account-nav-item" :class="{ active: activeView === item.id }">
          <i :class="item.icon"></i><span><b>{{ item.label }}</b><small>{{ item.note }}</small></span>
        </RouterLink>
      </aside>

      <section class="min-w-0">
        <header class="mb-4 flex flex-col gap-3 rounded-xl border border-slate-200 bg-white px-5 py-4 shadow-sm sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 class="text-xl font-black text-slate-950">{{ currentTitle }}</h1>
            <p class="mt-1 text-sm text-slate-500">{{ currentSubtitle }}</p>
          </div>
          <button v-if="activeView === 'announcements'" type="button" class="secondary-button" :disabled="notificationLoading" @click="loadNotifications">
            <i class="fa-solid fa-rotate-right" :class="{ 'fa-spin': notificationLoading }"></i>刷新消息
          </button>
        </header>

        <div v-if="feedback.message" class="mb-4 rounded-lg border px-4 py-3 text-sm font-bold" :class="feedbackClass">{{ feedback.message }}</div>

        <section v-if="activeView === 'announcements'" class="rounded-xl border border-slate-200 bg-white shadow-sm">
          <div class="flex flex-col gap-3 border-b border-slate-100 px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
            <div class="flex flex-wrap gap-2">
              <button v-for="filter in notificationFilters" :key="filter.id" type="button" class="filter-button" :class="{ active: notificationFilter === filter.id }" :aria-pressed="notificationFilter === filter.id" @click="notificationFilter = filter.id">{{ filter.label }} <span>{{ filter.count }}</span></button>
            </div>
            <button type="button" class="secondary-button" :disabled="!unreadNotifications.length" @click="markAllRead"><i class="fa-regular fa-circle-check"></i>全部已读</button>
          </div>
          <div v-if="notificationLoading" class="py-20 text-center text-sm text-slate-400"><i class="fa-solid fa-circle-notch fa-spin mr-2"></i>正在读取消息...</div>
          <div v-else-if="!filteredNotifications.length" class="py-20 text-center">
            <span class="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-slate-50 text-slate-400"><i class="fa-regular fa-bell-slash"></i></span>
            <p class="mt-3 text-sm font-bold text-slate-600">{{ emptyNotificationState.title }}</p><p class="mt-1 text-xs text-slate-400">{{ emptyNotificationState.description }}</p>
          </div>
          <div v-else class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_360px]">
            <div class="divide-y divide-slate-100">
              <button v-for="item in filteredNotifications" :key="String(item.id)" type="button" class="notification-row" :class="{ unread: isUnread(item), selected: selectedNotification?.id === item.id }" :aria-label="`${notificationKindLabel(item)}：${item.title || '系统消息'}`" @click="openNotification(item)">
                <span class="notification-icon" :class="severityClass(item.severity)"><i :class="notificationIcon(item)"></i></span>
                <span class="min-w-0 flex-1 text-left">
                  <span class="flex flex-wrap items-center gap-2"><b class="text-sm text-slate-900">{{ item.title || '系统消息' }}</b><em v-if="isUnread(item)" class="unread-chip">未读</em><em class="type-chip">{{ notificationKindLabel(item) }}</em></span>
                  <span class="mt-1.5 block max-w-[78ch] text-xs leading-5 text-slate-500">{{ item.message || '暂无消息内容' }}</span>
                  <span class="mt-2 flex flex-wrap gap-3 text-[11px] text-slate-400"><span>{{ priorityLabel(item.severity) }}</span><span>{{ notificationAudience(item) }}</span><span>{{ timeText(item.createdAt || item.updatedAt) }}</span></span>
                </span>
                <span class="notification-action"><span>查看详情</span><i class="fa-solid fa-chevron-right text-xs"></i></span>
              </button>
            </div>

            <article v-if="selectedNotification" class="notification-detail m-4 rounded-xl border border-blue-100 bg-blue-50/50 p-4 lg:sticky lg:top-20 lg:m-0 lg:self-start">
              <div class="flex items-start justify-between gap-3">
                <div>
                  <span class="type-chip">{{ notificationKindLabel(selectedNotification) }}</span>
                  <p class="mt-2 text-[11px] text-slate-500">{{ priorityLabel(selectedNotification.severity) }} · {{ timeText(selectedNotification.createdAt || selectedNotification.updatedAt) }}</p>
                </div>
                <button type="button" class="detail-close" aria-label="关闭消息详情" @click="closeNotificationDetail"><i class="fa-solid fa-xmark"></i></button>
              </div>
              <h2 class="mt-4 text-base font-black leading-6 text-slate-950">{{ selectedNotification.title || '系统消息' }}</h2>
              <p class="mt-4 whitespace-pre-wrap text-sm leading-6 text-slate-700">{{ selectedNotification.message || '暂无详细内容' }}</p>
              <dl class="mt-5 grid gap-3 border-t border-blue-100 pt-4 text-xs sm:grid-cols-2 lg:grid-cols-1">
                <div v-if="selectedNotification.publisherName"><dt class="text-slate-400">发布人</dt><dd class="mt-1 font-bold text-slate-700">{{ selectedNotification.publisherName }}</dd></div>
                <div v-if="selectedNotification.audience"><dt class="text-slate-400">可见范围</dt><dd class="mt-1 font-bold text-slate-700">{{ selectedNotification.audience === 'ALL' ? '全体员工' : selectedNotification.audience }}</dd></div>
                <div v-if="selectedNotification.deviceName"><dt class="text-slate-400">关联设备</dt><dd class="mt-1 font-bold text-slate-700">{{ selectedNotification.deviceName }}</dd></div>
                <div v-if="selectedNotification.planName"><dt class="text-slate-400">维护计划</dt><dd class="mt-1 font-bold text-slate-700">{{ selectedNotification.planName }}</dd></div>
                <div v-if="selectedNotification.assignmentType"><dt class="text-slate-400">分派对象</dt><dd class="mt-1 font-bold text-slate-700">{{ selectedNotification.assignmentType === 'TEAM' ? '整个班组' : '个人' }}</dd></div>
                <div v-if="selectedNotification.workOrderId"><dt class="text-slate-400">关联工单</dt><dd class="mt-1 font-bold text-slate-700">#{{ selectedNotification.workOrderId }}</dd></div>
              </dl>
              <div v-if="relatedNotificationPath(selectedNotification)" class="mt-5 border-t border-blue-100 pt-4">
                <p class="text-xs text-slate-500">需要继续处理时，再打开关联业务页面。</p>
                <button type="button" class="secondary-button mt-3 w-full" @click="goToRelatedNotification(selectedNotification)"><i class="fa-solid fa-arrow-up-right-from-square"></i>{{ relatedNotificationLabel(selectedNotification) }}</button>
              </div>
            </article>
          </div>
        </section>

        <section v-if="activeView === 'profile'" class="grid gap-4 xl:grid-cols-[300px_minmax(0,1fr)]">
          <aside class="self-start rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <div class="flex items-center gap-4">
              <span class="profile-avatar">
                <img v-if="avatarObjectUrl" :src="avatarObjectUrl" alt="个人头像" />
                <template v-else>{{ profileInitial }}</template>
              </span>
              <div class="min-w-0"><h2 class="truncate text-lg font-black text-slate-950">{{ profile.name || profile.username }}</h2><p class="mt-1 text-sm text-slate-500">{{ profile.groupName || '维修班组' }}</p></div>
            </div>
            <input ref="avatarInput" class="hidden" type="file" accept="image/jpeg,image/png,image/webp,image/gif" @change="uploadAvatar" />
            <button type="button" class="secondary-button mt-4 w-full" :disabled="avatarUploading" @click="avatarInput?.click()">
              <i class="fa-solid" :class="avatarUploading ? 'fa-circle-notch fa-spin' : 'fa-camera'"></i>{{ avatarUploading ? '正在上传...' : '更换个人头像' }}
            </button>
            <p class="mt-2 text-center text-[11px] leading-5 text-slate-400">支持 JPG、PNG、WebP、GIF，文件不超过 2 MB</p>
            <dl class="mt-5 space-y-3 text-sm">
              <div class="rounded-lg bg-slate-50 p-3"><dt class="text-xs font-bold text-slate-400">登录账号</dt><dd class="mt-1 font-black text-slate-800">{{ profile.username || '--' }}</dd></div>
              <div class="rounded-lg bg-slate-50 p-3"><dt class="text-xs font-bold text-slate-400">账号角色</dt><dd class="mt-1 font-black text-slate-800">{{ profile.role || '维修人员' }}</dd></div>
              <div class="rounded-lg bg-slate-50 p-3"><dt class="text-xs font-bold text-slate-400">最近登录</dt><dd class="mt-1 font-black text-slate-800">{{ timeText(profile.lastLoginAt) }}</dd></div>
            </dl>
          </aside>
          <form class="rounded-xl border border-slate-200 bg-white p-5 shadow-sm" @submit.prevent="saveProfile">
            <div><h2 class="font-black text-slate-950">基本资料</h2><p class="mt-1 text-sm text-slate-500">姓名和联系方式会用于工单协作与消息送达。</p></div>
            <div class="mt-5 grid gap-4 sm:grid-cols-2">
              <label class="field-label">姓名<input v-model.trim="profile.name" maxlength="40" required /></label>
              <label class="field-label">所属班组<input :value="profile.groupName" disabled /></label>
              <label class="field-label">手机号<input v-model.trim="profile.phone" maxlength="11" placeholder="请输入 11 位手机号" /></label>
              <label class="field-label">邮箱<input v-model.trim="profile.email" type="email" placeholder="name@example.com" /></label>
            </div>
            <div class="mt-6 flex justify-end border-t border-slate-100 pt-4"><button type="submit" class="primary-button" :disabled="profileSaving"><i class="fa-solid fa-floppy-disk"></i>{{ profileSaving ? '保存中...' : '保存个人资料' }}</button></div>
          </form>
        </section>

        <section v-if="activeView === 'settings'" class="space-y-4">
          <form class="rounded-xl border border-slate-200 bg-white shadow-sm" @submit.prevent="savePreferences">
            <div class="border-b border-slate-100 px-5 py-4"><h2 class="font-black text-slate-950">消息偏好</h2><p class="mt-1 text-sm text-slate-500">选择需要接收的消息类型和免打扰时间。</p></div>
            <div class="grid gap-3 p-5 lg:grid-cols-2">
              <label class="setting-row"><span><b>系统公告</b><small>维护安排、制度更新和安全通知</small></span><input v-model="preferences.announcementEnabled" type="checkbox" /></label>
              <label class="setting-row"><span><b>工单动态</b><small>分派、状态变更和待确认提醒</small></span><input v-model="preferences.workOrderEnabled" type="checkbox" /></label>
              <label class="setting-row"><span><b>设备维护</b><small>保养到期、健康异常和巡检提醒</small></span><input v-model="preferences.maintenanceEnabled" type="checkbox" /></label>
              <label class="setting-row"><span><b>邮件通知</b><small>同时发送到个人资料中的邮箱</small></span><input v-model="preferences.emailEnabled" type="checkbox" /></label>
              <label class="setting-row lg:col-span-2"><span><b>免打扰时段</b><small>时段内仅保留紧急通知</small></span><input v-model="preferences.quietHoursEnabled" type="checkbox" /></label>
              <div v-if="preferences.quietHoursEnabled" class="grid gap-3 rounded-lg bg-slate-50 p-4 sm:grid-cols-2 lg:col-span-2">
                <label class="field-label">开始时间<input v-model="preferences.quietStart" type="time" /></label><label class="field-label">结束时间<input v-model="preferences.quietEnd" type="time" /></label>
              </div>
            </div>
            <div class="flex justify-end border-t border-slate-100 px-5 py-4"><button type="submit" class="primary-button" :disabled="preferenceSaving"><i class="fa-solid fa-check"></i>{{ preferenceSaving ? '保存中...' : '保存消息偏好' }}</button></div>
          </form>

          <form class="rounded-xl border border-slate-200 bg-white shadow-sm" @submit.prevent="changePassword">
            <div class="border-b border-slate-100 px-5 py-4"><h2 class="font-black text-slate-950">账号安全</h2><p class="mt-1 text-sm text-slate-500">修改密码后当前登录会失效，需要重新登录。</p></div>
            <div class="grid gap-4 p-5 md:grid-cols-3">
              <label class="field-label">当前密码<input v-model="passwordForm.currentPassword" type="password" required /></label>
              <label class="field-label">新密码<input v-model="passwordForm.newPassword" type="password" minlength="6" required /></label>
              <label class="field-label">确认新密码<input v-model="passwordForm.confirmPassword" type="password" minlength="6" required /></label>
            </div>
            <div class="flex justify-end border-t border-slate-100 px-5 py-4"><button type="submit" class="secondary-button" :disabled="passwordSaving"><i class="fa-solid fa-key"></i>{{ passwordSaving ? '更新中...' : '更新登录密码' }}</button></div>
          </form>
        </section>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/modules'
import type { CurrentUserProfile, NotificationRow, UserNotificationPreferences } from '@/types'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const route = useRoute()
const router = useRouter()
const activeView = computed(() => String(route.meta.userAccountView || 'announcements'))
const navItems = [
  { path: '/user/home', label: '首页' }, { path: '/user/workbench', label: '工作台' }, { path: '/user/tasks', label: '任务中心' }, { path: '/user/knowledge', label: '智能知识库' }, { path: '/user/devices', label: '设备台账' }
]
const accountNav = [
  { id: 'announcements', path: '/user/announcements', label: '公告与消息', note: '集中处理未读提醒', icon: 'fa-solid fa-bullhorn' },
  { id: 'profile', path: '/user/profile', label: '个人中心', note: '资料与联系方式', icon: 'fa-regular fa-user' },
  { id: 'settings', path: '/user/settings', label: '偏好设置', note: '通知与账号安全', icon: 'fa-solid fa-sliders' }
]
const titles: Record<string, [string, string]> = {
  announcements: ['公告与消息', '查看系统公告、工单动态和设备维护提醒。'],
  profile: ['个人中心', '维护用于协作和消息送达的个人资料。'],
  settings: ['偏好设置', '配置消息接收方式、免打扰时段和登录密码。']
}
const currentTitle = computed(() => titles[activeView.value]?.[0] || titles.announcements[0])
const currentSubtitle = computed(() => titles[activeView.value]?.[1] || titles.announcements[1])

const feedback = reactive({ message: '', type: 'success' })
const feedbackClass = computed(() => feedback.type === 'error' ? 'border-red-200 bg-red-50 text-red-700' : feedback.type === 'warn' ? 'border-orange-200 bg-orange-50 text-orange-700' : 'border-emerald-200 bg-emerald-50 text-emerald-700')
let feedbackTimer = 0
function showFeedback(message: string, type = 'success') {
  feedback.message = message; feedback.type = type
  window.clearTimeout(feedbackTimer)
  feedbackTimer = window.setTimeout(() => { feedback.message = '' }, 3200)
}

const notifications = ref<NotificationRow[]>([])
const selectedNotification = ref<NotificationRow | null>(null)
const notificationLoading = ref(false)
type NotificationFilter = 'all' | 'unread' | 'announcement' | 'maintenance' | 'workOrder'
const notificationFilter = ref<NotificationFilter>('all')
const isUnread = (item: NotificationRow) => !['HANDLED', 'READ', 'DONE', 'CLOSED'].includes(String(item.status || '').toUpperCase())
function notificationKind(item: NotificationRow) {
  if (item.type === 'ANNOUNCEMENT') return 'announcement'
  if (item.type === 'MAINTENANCE_PLAN' && item.notificationType === 'WORK_ORDER') return 'workOrder'
  if (item.type === 'MAINTENANCE_PLAN') return 'maintenance'
  return 'system'
}
function notificationKindLabel(item: NotificationRow) {
  return ({ announcement: '通知公告', maintenance: '维护计划', workOrder: '工单提醒', system: '系统提醒' } as Record<string, string>)[notificationKind(item)]
}
function notificationIcon(item: NotificationRow) {
  return ({ announcement: 'fa-solid fa-bullhorn', maintenance: 'fa-solid fa-calendar-check', workOrder: 'fa-solid fa-screwdriver-wrench', system: 'fa-solid fa-bell' } as Record<string, string>)[notificationKind(item)]
}
function notificationAudience(item: NotificationRow) {
  if (item.type === 'ANNOUNCEMENT') return item.publisherName || '系统发布'
  if (item.deviceName) return item.deviceName
  return item.assignmentType === 'TEAM' ? '班组任务' : '个人任务'
}
const unreadNotifications = computed(() => notifications.value.filter(isUnread))
const filteredNotifications = computed(() => notifications.value.filter(item => {
  if (notificationFilter.value === 'unread') return isUnread(item)
  if (notificationFilter.value === 'announcement') return notificationKind(item) === 'announcement'
  if (notificationFilter.value === 'maintenance') return notificationKind(item) === 'maintenance'
  if (notificationFilter.value === 'workOrder') return notificationKind(item) === 'workOrder'
  return true
}))
const notificationFilters = computed(() => [
  { id: 'all' as NotificationFilter, label: '全部', count: notifications.value.length },
  { id: 'unread' as NotificationFilter, label: '未读', count: unreadNotifications.value.length },
  { id: 'announcement' as NotificationFilter, label: '通知公告', count: notifications.value.filter(item => notificationKind(item) === 'announcement').length },
  { id: 'maintenance' as NotificationFilter, label: '维护计划', count: notifications.value.filter(item => notificationKind(item) === 'maintenance').length },
  { id: 'workOrder' as NotificationFilter, label: '工单提醒', count: notifications.value.filter(item => notificationKind(item) === 'workOrder').length }
])
const emptyNotificationState = computed(() => {
  const copy: Record<NotificationFilter, { title: string; description: string }> = {
    all: { title: '当前没有消息', description: '新公告、维护计划和工单提醒会在这里集中展示' },
    unread: { title: '没有未读消息', description: '新的任务提醒会在右上角铃铛处提示' },
    announcement: { title: '暂无通知公告', description: '管理员发布的系统公告会显示在这里' },
    maintenance: { title: '暂无维护计划提醒', description: '分配给你的个人或班组维护计划会显示在这里' },
    workOrder: { title: '暂无工单提醒', description: '维护计划生成工单后，会在这里提示处理' }
  }
  return copy[notificationFilter.value]
})

async function loadNotifications() {
  notificationLoading.value = true
  try {
    notifications.value = await api.listNotifications()
    if (selectedNotification.value) {
      selectedNotification.value = notifications.value.find(item => String(item.id) === String(selectedNotification.value?.id)) || null
    }
    selectNotificationFromRoute()
  } catch (error) { showFeedback((error as Error).message || '消息加载失败', 'error') } finally { notificationLoading.value = false }
}
async function markRead(item: NotificationRow) {
  if (!isUnread(item)) return
  try { await api.markNotificationRead(String(item.id)); item.status = 'HANDLED' } catch (error) { showFeedback((error as Error).message || '标记已读失败', 'error') }
}
async function markAllRead() { for (const item of [...unreadNotifications.value]) await markRead(item) }
async function openNotification(item: NotificationRow) {
  await markRead(item)
  selectedNotification.value = item
  if (item.type === 'ANNOUNCEMENT' && String(route.query.notificationId || '') !== String(item.id)) {
    await router.replace({ query: { ...route.query, notificationId: String(item.id) } })
  }
}
function closeNotificationDetail() {
  selectedNotification.value = null
  if (!route.query.notificationId) return
  const query = { ...route.query }
  delete query.notificationId
  void router.replace({ query })
}
function relatedNotificationPath(item: NotificationRow) {
  if (item.type === 'ANNOUNCEMENT') return ''
  return item.actionPath || (item.workOrderId ? `/user/workorder-detail?id=${encodeURIComponent(String(item.workOrderId))}` : item.taskId || item.planId ? '/user/tasks' : '')
}
function relatedNotificationLabel(item: NotificationRow) {
  return item.workOrderId ? '查看关联工单' : '进入任务中心'
}
async function goToRelatedNotification(item: NotificationRow) {
  const path = relatedNotificationPath(item)
  if (path) await router.push(path)
}
function selectNotificationFromRoute() {
  const notificationId = String(route.query.notificationId || '')
  if (!notificationId) return
  const item = notifications.value.find(row => String(row.id) === notificationId)
  if (!item) return
  selectedNotification.value = item
  void markRead(item)
}

const profile = reactive<CurrentUserProfile>({ id: '', username: '', name: '', phone: '', email: '', groupName: '', role: '' })
const profileSaving = ref(false)
const avatarInput = ref<HTMLInputElement | null>(null)
const avatarUploading = ref(false)
const avatarObjectUrl = ref('')
const profileInitial = computed(() => String(profile.name || profile.username || '维').slice(0, 1))
function replaceAvatarObjectUrl(nextUrl = '') {
  if (avatarObjectUrl.value) URL.revokeObjectURL(avatarObjectUrl.value)
  avatarObjectUrl.value = nextUrl
}
async function loadAvatar() {
  if (!profile.avatarUrl) { replaceAvatarObjectUrl(); return }
  try { replaceAvatarObjectUrl(URL.createObjectURL(await api.getCurrentAvatar())) } catch { replaceAvatarObjectUrl() }
}
async function loadProfile() {
  try { Object.assign(profile, await api.getCurrentProfile()); await loadAvatar() } catch (error) { showFeedback((error as Error).message || '个人资料加载失败', 'error') }
}
async function uploadAvatar(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 2 * 1024 * 1024) { showFeedback('头像图片不能超过 2 MB', 'warn'); input.value = ''; return }
  if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) { showFeedback('请选择 JPG、PNG、WebP 或 GIF 图片', 'warn'); input.value = ''; return }
  avatarUploading.value = true
  try {
    const saved = await api.uploadCurrentAvatar(file)
    Object.assign(profile, saved)
    await loadAvatar()
    window.dispatchEvent(new CustomEvent('aifix:user-profile-updated', { detail: { name: profile.name || profile.username, groupName: profile.groupName, avatarUrl: profile.avatarUrl } }))
    showFeedback('个人头像已更新。')
  } catch (error) { showFeedback((error as Error).message || '头像上传失败', 'error') } finally { avatarUploading.value = false; input.value = '' }
}
async function saveProfile() {
  profileSaving.value = true
  try {
    const saved = await api.updateCurrentProfile({ realName: profile.name, phone: profile.phone || '', email: profile.email || '' })
    Object.assign(profile, saved)
    localStorage.setItem('user_display_name', saved.name || saved.username)
    localStorage.setItem('user_group_name', saved.groupName || '维修班组')
    window.dispatchEvent(new CustomEvent('aifix:user-profile-updated', { detail: { name: saved.name || saved.username, groupName: saved.groupName || '维修班组', avatarUrl: saved.avatarUrl } }))
    showFeedback('个人资料已保存。')
  } catch (error) { showFeedback((error as Error).message || '个人资料保存失败', 'error') } finally { profileSaving.value = false }
}

const preferences = reactive<UserNotificationPreferences>({ announcementEnabled: true, workOrderEnabled: true, maintenanceEnabled: true, emailEnabled: false, quietHoursEnabled: false, quietStart: '22:00', quietEnd: '07:00' })
const preferenceSaving = ref(false)
async function loadPreferences() {
  try { Object.assign(preferences, await api.getNotificationPreferences()) } catch (error) { showFeedback((error as Error).message || '消息偏好加载失败', 'error') }
}
async function savePreferences() {
  preferenceSaving.value = true
  try { Object.assign(preferences, await api.updateNotificationPreferences({ ...preferences })); showFeedback('消息偏好已保存。') } catch (error) { showFeedback((error as Error).message || '消息偏好保存失败', 'error') } finally { preferenceSaving.value = false }
}

const passwordForm = reactive({ currentPassword: '', newPassword: '', confirmPassword: '' })
const passwordSaving = ref(false)
async function changePassword() {
  if (passwordForm.newPassword !== passwordForm.confirmPassword) { showFeedback('两次输入的新密码不一致。', 'warn'); return }
  passwordSaving.value = true
  try {
    await api.changeCurrentPassword({ currentPassword: passwordForm.currentPassword, newPassword: passwordForm.newPassword })
    localStorage.removeItem('token'); localStorage.removeItem('username'); localStorage.removeItem('role')
    await router.replace('/user/login')
  } catch (error) { showFeedback((error as Error).message || '密码修改失败', 'error') } finally { passwordSaving.value = false }
}

function timeText(value?: string) { return value ? String(value).replace('T', ' ').slice(0, 19) : '--' }
function severityClass(value?: string) { const text = String(value || '').toUpperCase(); return /URGENT|CRITICAL|HIGH/.test(text) ? 'high' : /LOW|INFO/.test(text) ? 'low' : 'medium' }
function priorityLabel(value?: string) { const text = String(value || '').toUpperCase(); return /URGENT|CRITICAL/.test(text) ? '紧急' : text === 'HIGH' ? '重要' : text === 'LOW' ? '一般' : '普通' }

onMounted(() => {
  void Promise.all([loadNotifications(), loadProfile(), loadPreferences()])
})
useAutoRefresh(() => loadNotifications())
watch(activeView, () => { window.scrollTo({ top: 0, behavior: 'auto' }) })
watch(() => route.query.notificationId, selectNotificationFromRoute)
onBeforeUnmount(() => { window.clearTimeout(feedbackTimer); replaceAvatarObjectUrl() })
</script>

<style scoped>
.account-nav-item { display: grid; grid-template-columns: 34px 1fr; align-items: center; gap: 10px; border-radius: 9px; padding: 10px 11px; color: #475569; transition: background 150ms ease-out, color 150ms ease-out; }
.account-nav-item:hover { background: #f1f5f9; color: #16428c; }
.account-nav-item.active { background: #eff6ff; color: #16428c; }
.account-nav-item > i { display: flex; width: 30px; height: 30px; align-items: center; justify-content: center; border-radius: 8px; background: #f1f5f9; }
.account-nav-item.active > i { background: #dbeafe; color: #2563eb; }
.account-nav-item b, .account-nav-item small { display: block; }
.account-nav-item b { font-size: 13px; font-weight: 900; }.account-nav-item small { margin-top: 2px; color: #94a3b8; font-size: 11px; }
.primary-button, .secondary-button { display: inline-flex; min-height: 38px; align-items: center; justify-content: center; gap: 7px; border-radius: 8px; padding: 0 14px; font-size: 13px; font-weight: 800; transition: background 150ms ease-out, border-color 150ms ease-out; }
.primary-button { background: #2563eb; color: #fbfdff; }.primary-button:hover { background: #1d4ed8; }
.secondary-button { border: 1px solid #dbe3ef; background: #fbfdff; color: #315276; }.secondary-button:hover { border-color: #bfdbfe; background: #eff6ff; color: #1d4ed8; }
.primary-button:disabled, .secondary-button:disabled { cursor: not-allowed; opacity: .55; }
.filter-button { min-height: 32px; border: 1px solid transparent; border-radius: 8px; padding: 0 10px; color: #64748b; font-size: 12px; font-weight: 800; }.filter-button:hover { background: #f1f5f9; }.filter-button.active { border-color: #bfdbfe; background: #eff6ff; color: #1d4ed8; }.filter-button span { margin-left: 4px; color: #94a3b8; }
.notification-row { display: flex; width: 100%; align-items: flex-start; gap: 13px; padding: 17px 20px; transition: background 150ms ease-out, box-shadow 150ms ease-out; }.notification-row:hover { background: #f8fafc; }.notification-row.unread { background: #f8fbff; }.notification-row.selected { background: #eff6ff; box-shadow: inset 0 0 0 1px #bfdbfe; }
.notification-icon { display: flex; width: 38px; height: 38px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 10px; background: #eff6ff; color: #2563eb; }.notification-icon.high { background: #fef2f2; color: #dc2626; }.notification-icon.low { background: #ecfdf5; color: #059669; }
.notification-action { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 7px; align-self: center; color: #2563eb; font-size: 11px; font-weight: 800; opacity: 1; }
.notification-detail { box-shadow: 0 8px 24px rgba(37, 99, 235, .08); }.detail-close { display: inline-flex; width: 28px; height: 28px; align-items: center; justify-content: center; border-radius: 7px; color: #64748b; }.detail-close:hover { background: #dbeafe; color: #1d4ed8; }
.profile-avatar { display: flex; width: 64px; height: 64px; flex: 0 0 auto; align-items: center; justify-content: center; overflow: hidden; border-radius: 16px; background: #1d4ed8; color: #fbfdff; font-size: 24px; font-weight: 900; box-shadow: inset 0 0 0 1px rgba(255,255,255,.18); }
.profile-avatar img { width: 100%; height: 100%; object-fit: cover; }
.unread-chip, .type-chip { border-radius: 999px; padding: 2px 7px; font-size: 10px; font-style: normal; font-weight: 800; }.unread-chip { background: #dbeafe; color: #1d4ed8; }.type-chip { background: #f1f5f9; color: #64748b; }
.field-label { color: #1d4ed8; font-size: 12px; font-weight: 800; }.field-label input { display: block; width: 100%; margin-top: 6px; border: 1px solid #dbe3ef; border-radius: 8px; background: #fbfdff; padding: 9px 11px; color: #1e293b; font-size: 13px; font-weight: 500; outline: none; }.field-label input:focus { border-color: #60a5fa; box-shadow: 0 0 0 3px rgba(96, 165, 250, .13); }.field-label input:disabled { background: #f1f5f9; color: #64748b; }
.setting-row { display: flex; min-height: 72px; align-items: center; justify-content: space-between; gap: 16px; border: 1px solid #e8edf5; border-radius: 10px; background: #f8fafc; padding: 13px 14px; }.setting-row b, .setting-row small { display: block; }.setting-row b { color: #1e293b; font-size: 13px; font-weight: 900; }.setting-row small { margin-top: 4px; color: #64748b; font-size: 11px; }.setting-row input[type="checkbox"] { width: 19px; height: 19px; flex: 0 0 auto; accent-color: #2563eb; }
@media (max-width: 900px) { main { grid-template-columns: 1fr; }.account-page nav > div:nth-child(2) { display: none; } }
@media (max-width: 640px) { .notification-row { padding: 15px 14px; }.notification-action span { display: none; }.notification-action { opacity: 1; } }
</style>
