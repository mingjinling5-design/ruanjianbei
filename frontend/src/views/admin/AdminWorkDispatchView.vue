<template>
  <div class="min-h-screen bg-[#f0f2f5] text-gray-800">
    <AdminOperationsNav />
    <main class="mx-auto max-w-7xl space-y-5 p-6">
      <header class="flex flex-wrap items-end justify-between gap-3">
        <div><h1 class="text-xl font-black text-slate-900">工单分派与时限</h1><p class="mt-1 text-sm text-slate-500">在工单监管模块完成真实人员分派、转派、计划时间和流转追踪。</p></div>
        <router-link to="/admin/orders" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600">返回工单监管</router-link>
      </header>

      <section class="grid gap-5 lg:grid-cols-[420px_1fr]">
        <form class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm" @submit.prevent="assignOrder">
          <h2 class="font-bold">分派或转派</h2>
          <div class="mt-4 grid gap-3 text-sm">
            <label class="text-xs font-bold text-blue-700">工单<select v-model="form.workOrderId" required class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" @change="loadHistory"><option value="">选择待处理工单</option><option v-for="item in dispatchableOrders" :key="item.id" :value="item.id">{{ item.code || item.workOrderNo || item.id }} · {{ item.title }}</option></select></label>
            <label class="text-xs font-bold text-blue-700">责任班组<select v-model="form.teamId" required class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" @change="teamChanged"><option value="">选择启用班组</option><option v-for="team in activeTeams" :key="team.id" :value="team.id">{{ team.teamName }} · {{ team.activeMemberCount || 0 }} 人可用</option></select></label>
            <div class="rounded-lg border border-slate-200 bg-slate-50 p-1" role="group" aria-label="分派对象">
              <button type="button" class="w-1/2 rounded-md px-3 py-2 text-xs font-bold transition" :class="form.assignmentType === 'USER' ? 'bg-white text-blue-700 shadow-sm' : 'text-slate-500 hover:text-slate-700'" :aria-pressed="form.assignmentType === 'USER'" @click="setAssignmentType('USER')">个人</button>
              <button type="button" class="w-1/2 rounded-md px-3 py-2 text-xs font-bold transition" :class="form.assignmentType === 'TEAM' ? 'bg-white text-blue-700 shadow-sm' : 'text-slate-500 hover:text-slate-700'" :aria-pressed="form.assignmentType === 'TEAM'" @click="setAssignmentType('TEAM')">整个班组</button>
            </div>
            <p class="-mt-1 text-[11px] leading-5 text-slate-500">个人分派会直接指定责任人；班组分派会让班组成员在任务中心查看并接单。</p>
            <label class="text-xs font-bold text-blue-700">责任人<select v-model="form.assigneeUserId" :required="form.assignmentType === 'USER'" :disabled="form.assignmentType === 'TEAM'" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm disabled:cursor-not-allowed disabled:bg-slate-100" @change="assigneeChanged"><option value="">{{ form.assignmentType === 'TEAM' ? '班组成员接单后自动记录责任人' : '选择班组内启用维修人员' }}</option><option v-for="user in candidateUsers" :key="user.id" :value="user.id">{{ user.realName || user.name || user.username }} · {{ userWorkloadCount(user.id) }} 条未闭环</option></select><span v-if="form.assignmentType === 'USER' && form.teamId && !candidateUsers.length" class="mt-1 block text-[11px] text-orange-600">该班组没有启用维修人员，请先前往班组设置添加成员。</span></label>
            <div v-if="form.assignmentType === 'USER' && form.assigneeUserId" class="rounded-lg border border-blue-100 bg-blue-50/60 p-3 text-xs">
              <div class="flex items-center justify-between gap-3"><span class="font-bold text-slate-700">{{ selectedUser?.realName || selectedUser?.name || selectedUser?.username }} 的当前工单</span><b class="text-blue-700">{{ selectedUserOpenOrders.length }} 条未闭环</b></div>
              <ul v-if="selectedUserOpenOrders.length" class="mt-2 space-y-2 text-slate-600"><li v-for="order in selectedUserOpenOrders.slice(0, 4)" :key="order.id" class="flex items-start justify-between gap-3 border-t border-blue-100 pt-2"><span class="min-w-0 truncate">{{ order.code || order.workOrderNo || order.id }} · {{ order.title }}</span><span class="shrink-0 text-slate-500">{{ order.status }}<br><span v-if="order.dueAt">截止 {{ order.dueAt }}</span></span></li></ul>
              <p v-else class="mt-2 text-slate-500">当前没有未闭环工单，可以优先分配。</p>
              <p v-if="selectedUserOpenOrders.length > 4" class="mt-2 text-slate-500">还有 {{ selectedUserOpenOrders.length - 4 }} 条，详见工单监管。</p>
            </div>
            <div v-else-if="form.assignmentType === 'TEAM' && form.teamId" class="rounded-lg border border-blue-100 bg-blue-50/60 p-3 text-xs">
              <div class="flex items-center justify-between gap-3"><span class="font-bold text-slate-700">{{ selectedTeam?.teamName || selectedTeam?.team_name }} 的当前工单</span><b class="text-blue-700">{{ selectedTeamOpenOrders.length }} 条未闭环</b></div>
              <p class="mt-2 text-slate-600">{{ selectedTeamMemberCount }} 名启用成员可见，班组成员接单后会自动成为责任人。</p>
              <ul v-if="selectedTeamOpenOrders.length" class="mt-2 space-y-2 text-slate-600"><li v-for="order in selectedTeamOpenOrders.slice(0, 3)" :key="order.id" class="flex items-start justify-between gap-3 border-t border-blue-100 pt-2"><span class="min-w-0 truncate">{{ order.code || order.workOrderNo || order.id }} · {{ order.title }}</span><span class="shrink-0 text-slate-500">{{ order.status }}</span></li></ul>
              <p v-else class="mt-2 text-slate-500">当前没有未闭环班组工单。</p>
            </div>
            <div class="grid grid-cols-2 gap-3"><label class="text-xs font-bold text-blue-700">计划开始<input v-model="form.plannedStartAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm"></label><label class="text-xs font-bold text-blue-700">服务时限截止<input v-model="form.dueAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm"></label></div>
            <label class="text-xs font-bold text-blue-700">分派说明<textarea v-model="form.comment" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 p-3 text-sm" placeholder="填写处理要求、交接原因或时限说明"></textarea></label>
            <button :disabled="saving" class="rounded-lg bg-blue-600 px-4 py-2.5 font-bold text-white disabled:bg-blue-300">{{ saving ? '正在分派...' : '确认分派' }}</button>
          </div>
          <p v-if="message" class="mt-3 text-xs" :class="error ? 'text-red-600' : 'text-green-600'">{{ message }}</p>
        </form>

        <article class="rounded-xl border border-gray-100 bg-white shadow-sm">
          <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4"><div><h2 class="font-bold">打开工单</h2><p class="mt-1 text-xs text-gray-500">共 {{ openOrders.length }} 条，可点击行查看流转记录。</p></div><button class="rounded-lg border border-gray-200 px-3 py-2 text-xs font-bold text-gray-600" @click="load">刷新</button></div>
          <div class="overflow-x-auto"><table class="w-full text-left text-xs"><thead><tr class="bg-slate-50 text-slate-500"><th class="px-4 py-3">工单</th><th>状态</th><th>责任人</th><th>服务时限</th><th>操作</th></tr></thead><tbody><tr v-for="item in openOrders" :key="item.id" class="border-t border-gray-100"><td class="px-4 py-3"><b>{{ item.code || item.workOrderNo || item.id }}</b><p class="mt-1 text-gray-500">{{ item.title }}</p><p v-if="item.status === '待确认'" class="mt-1 max-w-md text-gray-400">{{ item.finalResult || item.record || '维修人员已提交结果，等待管理员确认' }}</p><p v-if="item.status === '待确认' && permitsFor(item).length" class="mt-1 text-amber-600">有 {{ permitsFor(item).length }} 个安全许可证未关闭</p></td><td>{{ item.status }}</td><td>{{ item.assigneeName || item.assignedTeam || item.contact || '未分派' }}</td><td :class="item.overdue ? 'font-bold text-red-600' : 'text-gray-500'">{{ item.dueAt || '--' }}</td><td><div class="flex flex-wrap items-center gap-2"><button v-if="item.status === '待确认'" :disabled="closingId === String(item.id)" class="font-bold text-green-600 disabled:cursor-wait disabled:opacity-50" @click="confirmClosure(item)">{{ closingId === String(item.id) ? '闭环中…' : '确认闭环' }}</button><button v-if="approvedPermitsFor(item).length" :disabled="permitClosingId === String(item.id)" class="font-bold text-amber-600 disabled:cursor-wait disabled:opacity-50" @click.stop="closeApprovedPermits(item)">{{ permitClosingId === String(item.id) ? '关闭中…' : '关闭安全许可证' }}</button><button v-else-if="item.status !== '待确认'" class="font-bold text-blue-600" @click="chooseOrder(item)">选择</button></div></td></tr></tbody></table></div>
          <div v-if="!openOrders.length" class="p-10 text-center text-sm text-gray-400">暂无需要分派的打开工单。</div>
        </article>
      </section>

      <section class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
        <h2 class="font-bold">流转记录</h2>
        <div v-if="history.length" class="mt-4 divide-y divide-gray-100"><div v-for="event in history" :key="event.id" class="grid gap-2 py-3 text-sm md:grid-cols-[170px_1fr_1fr]"><span class="text-gray-400">{{ event.createdAt }}</span><b>{{ actionLabel(event.action) }}<span v-if="event.toUserName"> · {{ event.toUserName }}</span></b><span class="text-gray-500">{{ event.actorName }}<span v-if="event.comment"> · {{ event.comment }}</span></span></div></div>
        <p v-else class="mt-4 text-sm text-gray-400">选择工单后查看分派、接单、暂停和恢复记录。</p>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { requestConfirm as confirmAction } from '@/services/confirmDialog'
import { normalizeWorkOrderRow, normalizeWorkOrderStatus } from '@/services/workOrderStatus'

const orders = ref<any[]>([])
const route = useRoute()
const users = ref<any[]>([])
const teams = ref<any[]>([])
const history = ref<any[]>([])
const saving = ref(false)
const closingId = ref('')
const permitClosingId = ref('')
const activePermitsByOrder = ref<Record<string, any[]>>({})
const message = ref('')
const error = ref(false)
type AssignmentType = 'USER' | 'TEAM'
const activePermitStatuses = new Set(['DRAFT', 'PENDING_REVIEW', 'APPROVED'])

const form = reactive({ assignmentType: 'USER' as AssignmentType, workOrderId: '', teamId: '', assigneeUserId: '', assignedTeam: '', plannedStartAt: '', dueAt: '', comment: '' })
const openOrders = computed(() => orders.value.filter(item => !['已关闭', '已完成'].includes(item.status)))
const dispatchableOrders = computed(() => openOrders.value.filter(item => item.status !== '待确认'))
const activeTeams = computed(() => teams.value.filter(team => (team.status || team.team_status || 'ACTIVE') === 'ACTIVE'))
const enabledUsers = computed(() => users.value.filter(user => ![0, '0', 'DISABLED', '停用'].includes(user.status) && (!user.roleCode || user.roleCode === 'USER')))
const candidateUsers = computed(() => {
  if (!form.teamId || !activeTeams.value.length) return enabledUsers.value
  return enabledUsers.value.filter(user => String(user.teamId || '') === String(form.teamId))
})
const selectedUser = computed(() => users.value.find(user => String(user.id) === String(form.assigneeUserId)))
const selectedTeam = computed(() => activeTeams.value.find(team => String(team.id) === String(form.teamId)))
const selectedUserOpenOrders = computed(() => {
  if (!form.assigneeUserId) return []
  return openOrders.value.filter(item => String(item.assignedUserId || item.assigneeUserId || '') === String(form.assigneeUserId))
})
const selectedTeamOpenOrders = computed(() => {
  if (!form.teamId) return []
  const teamName = String(selectedTeam.value?.teamName || selectedTeam.value?.team_name || '')
  return openOrders.value.filter(item => {
    const assignedTeam = String(item.assignedTeam || item.assigned_team || '')
    if (teamName && assignedTeam === teamName) return true
    const assignedUserId = item.assignedUserId || item.assigneeUserId
    const user = users.value.find(row => String(row.id) === String(assignedUserId))
    return user?.teamId != null && String(user.teamId) === String(form.teamId)
  })
})
const selectedTeamMemberCount = computed(() => candidateUsers.value.length)
const userWorkloadCount = (userId: unknown) => openOrders.value.filter(item => String(item.assignedUserId || item.assigneeUserId || '') === String(userId)).length
function permitStatus(permit: any) {
  return String(permit?.permit_status || permit?.permitStatus || '').toUpperCase()
}
function permitsFor(item: any) {
  return activePermitsByOrder.value[String(item.id)] || []
}
function approvedPermitsFor(item: any) {
  return permitsFor(item).filter(permit => permitStatus(permit) === 'APPROVED')
}
async function refreshClosurePermits(rows: any[]) {
  const candidates = rows.filter(item => item.status === '待确认')
  const results = await Promise.allSettled(candidates.map(item => api.listSafetyPermits({ workOrderId: item.id })))
  const next: Record<string, any[]> = {}
  results.forEach((result, index) => {
    if (result.status !== 'fulfilled') return
    const permits = Array.isArray(result.value) ? result.value : []
    const active = permits.filter(permit => activePermitStatuses.has(permitStatus(permit)))
    if (active.length) next[String(candidates[index].id)] = active
  })
  activePermitsByOrder.value = next
}

async function load() {
  const [orderResult, userResult, teamResult] = await Promise.allSettled([
    api.getWorkOrders(),
    api.listUsers(),
    api.listMaintenanceTeams()
  ])

  // 工单列表是页面的核心数据，不能因为人员或班组接口暂时失败而
  // 阻断工单刷新。否则闭环接口已经成功，页面仍会继续显示旧工单。
  if (orderResult.status === 'rejected') {
    throw orderResult.reason
  }

  const orderRows = orderResult.value
  orders.value = Array.isArray(orderRows) ? orderRows.map((row) => normalizeWorkOrderRow(row)) : []
  void refreshClosurePermits(orders.value)

  if (userResult.status === 'fulfilled') {
    users.value = Array.isArray(userResult.value) ? userResult.value : []
  } else {
    console.warn('[工单监管] 人员列表刷新失败，保留已有人员数据', userResult.reason)
  }

  if (teamResult.status === 'fulfilled') {
    teams.value = Array.isArray(teamResult.value) ? teamResult.value : []
  } else {
    console.warn('[工单监管] 班组列表刷新失败，保留已有班组数据', teamResult.reason)
  }
}
async function loadHistory() {
  history.value = []
  if (!form.workOrderId) return
  try {
    history.value = await api.getAssignmentHistory(form.workOrderId) as any[]
  } catch (err) {
    error.value = true
    message.value = err instanceof Error ? `工单已加载，但流转记录暂时不可用：${err.message}` : '流转记录暂时不可用'
  }
}
function setAssignmentType(type: AssignmentType) {
  form.assignmentType = type
  if (type === 'TEAM') {
    form.assigneeUserId = ''
  } else if (form.teamId && !candidateUsers.value.some(user => String(user.id) === String(form.assigneeUserId))) {
    form.assigneeUserId = ''
  }
}
function chooseOrder(item: any) {
  const user = users.value.find(row => String(row.id) === String(item.assignedUserId))
  form.assignmentType = item.assignedUserId ? 'USER' : item.assignedTeam ? 'TEAM' : 'USER'
  form.workOrderId = String(item.id)
  form.teamId = user?.teamId ? String(user.teamId) : String(activeTeams.value.find(team => (team.teamName || team.team_name) === item.assignedTeam)?.id || '')
  form.assigneeUserId = item.assignedUserId ? String(item.assignedUserId) : ''
  form.assignedTeam = item.assignedTeam || user?.groupName || ''
  form.plannedStartAt = item.plannedStartAt ? String(item.plannedStartAt).slice(0, 16) : ''
  form.dueAt = item.dueAt ? String(item.dueAt).slice(0, 16) : ''
  void loadHistory()
}
function teamChanged() {
  const team = activeTeams.value.find(item => String(item.id) === String(form.teamId))
  form.assignedTeam = team?.teamName || team?.team_name || ''
  if (form.assignmentType === 'TEAM' || !candidateUsers.value.some(user => String(user.id) === String(form.assigneeUserId))) form.assigneeUserId = ''
}
function assigneeChanged() {
  const user = users.value.find(item => String(item.id) === String(form.assigneeUserId))
  if (!user) return
  form.assignmentType = 'USER'
  if (user.teamId) form.teamId = String(user.teamId)
  form.assignedTeam = user.groupName || user.group || form.assignedTeam
}
async function assignOrder() {
  saving.value = true; message.value = ''; error.value = false
  try {
    await api.assignWorkOrder(form.workOrderId, { ...form, assignmentType: form.assignmentType, teamId: Number(form.teamId) || undefined, assigneeUserId: form.assignmentType === 'USER' ? Number(form.assigneeUserId) : undefined })
    let refreshed = true
    try { await load() } catch { refreshed = false }
    await loadHistory()
    error.value = false
    message.value = refreshed
      ? (form.assignmentType === 'TEAM' ? '工单已分派给整个班组，成员可在任务中心接单。' : '工单已分派，责任人可在任务中心接单。')
      : '工单已分派成功，但列表刷新失败，请点击“刷新”重新拉取最新状态。'
  } catch (err) { error.value = true; message.value = err instanceof Error ? err.message : '工单分派失败' }
  finally { saving.value = false }
}
async function confirmClosure(item: any) {
  if (!await confirmAction(`确认工单 ${item.code || item.id} 的维修结果并完成设备维护闭环吗？`, {
    title: '确认工单闭环',
    hint: '确认后工单将进入已关闭，设备最近检修时间和运行状态会同步更新；如有安全许可证，请先完成许可证关闭。',
    confirmLabel: '确认闭环',
    tone: 'warning'
  })) return
  if (closingId.value) return
  closingId.value = String(item.id)
  message.value = ''; error.value = false
  try {
    const permits = await api.listSafetyPermits({ workOrderId: item.id })
    const activePermits = (Array.isArray(permits) ? permits : []).filter(permit => activePermitStatuses.has(permitStatus(permit)))
    if (activePermits.length) {
      activePermitsByOrder.value = { ...activePermitsByOrder.value, [String(item.id)]: activePermits }
      const approvedCount = activePermits.filter(permit => permitStatus(permit) === 'APPROVED').length
      error.value = true
      message.value = approvedCount
        ? `工单暂不能闭环：仍有 ${approvedCount} 个已批准安全许可证未关闭，请先点击“关闭安全许可证”。`
        : '工单暂不能闭环：安全许可证仍在草稿或复核流程中，请先完成许可证闭环。'
      return
    }
    const closedOrder = await api.closeWorkOrder(item.id, {
      record: item.record || item.finalResult || '管理员已确认维修结果并闭环'
    })

    // 先同步本地状态，再刷新关联数据。即使人员/班组接口短暂异常，
    // 已成功闭环的工单也会立即从“待处理”列表中消失。
    orders.value = orders.value.map((order) => {
      if (String(order.id) !== String(item.id)) return order
      return normalizeWorkOrderRow({
        ...order,
        ...(closedOrder || {}),
        id: order.id,
        status: normalizeWorkOrderStatus((closedOrder as any)?.status || '已关闭')
      })
    })
    if (String(form.workOrderId) === String(item.id)) Object.assign(form, { assignmentType: 'USER' as AssignmentType, workOrderId: '', teamId: '', assigneeUserId: '', assignedTeam: '', plannedStartAt: '', dueAt: '', comment: '' })
    history.value = []
    try {
      await load()
      message.value = '工单已闭环，设备最近检修日期和运行状态已同步。'
    } catch {
      message.value = '工单已闭环，但列表刷新失败，请点击“刷新”确认最新状态。'
    }
  } catch (err) { error.value = true; message.value = err instanceof Error ? err.message : '工单闭环失败' }
  finally { closingId.value = '' }
}
async function closeApprovedPermits(item: any) {
  const permits = approvedPermitsFor(item)
  if (!permits.length || permitClosingId.value) return
  if (!await confirmAction(`确认关闭工单 ${item.code || item.id} 关联的 ${permits.length} 个安全许可证吗？`, {
    title: '关闭安全许可证',
    hint: '关闭后现场作业许可证将结束，之后才能继续确认工单闭环。',
    confirmLabel: '关闭许可证',
    tone: 'warning'
  })) return
  permitClosingId.value = String(item.id)
  message.value = ''; error.value = false
  try {
    for (const permit of permits) {
      await api.closeSafetyPermit(permit.id, { notes: '现场作业结束，管理员确认前关闭安全许可证' })
    }
    const next = { ...activePermitsByOrder.value }
    delete next[String(item.id)]
    activePermitsByOrder.value = next
    message.value = '安全许可证已关闭，请再次点击“确认闭环”完成工单归档。'
  } catch (err) {
    error.value = true
    message.value = err instanceof Error ? err.message : '安全许可证关闭失败'
    await refreshClosurePermits(orders.value)
  } finally {
    permitClosingId.value = ''
  }
}
function actionLabel(action: string) { return ({ ASSIGN: '分派', TRANSFER: '转派', ACCEPT: '接单', PAUSE: '暂停', RESUME: '恢复', AUTO_ASSIGN: '自动分派' } as Record<string, string>)[action] || action }
onMounted(() => {
  load().then(() => {
    const requested = Array.isArray(route.query.orderId) ? route.query.orderId[0] : route.query.orderId
    if (!requested) return
    const target = orders.value.find(item => String(item.id) === String(requested) || String(item.code || item.workOrderNo || '') === String(requested))
    if (target) chooseOrder(target)
  }).catch(err => { error.value = true; message.value = err.message || '数据加载失败' })
})
useAutoRefresh(() => load())
</script>
