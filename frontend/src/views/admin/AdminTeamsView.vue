<template>
  <div class="min-h-screen bg-[#f0f2f5] text-gray-800">
    <AdminOperationsNav compact-mobile />
    <main class="mx-auto max-w-7xl space-y-5 p-6">
      <header class="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 class="text-xl font-black text-slate-900">维修班组设置</h1>
          <p class="mt-1 text-sm text-slate-500">统一维护真实班组、专业方向和成员归属，工单分派只允许选择同一班组内的启用维修人员。</p>
        </div>
        <div class="flex gap-2">
          <button class="rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-gray-600" @click="load">刷新</button>
          <router-link to="/admin/users" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600">用户权限</router-link>
          <button class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white shadow-sm hover:bg-blue-700" @click="newTeam">
            <i class="fa-solid fa-plus mr-1.5"></i>新建班组
          </button>
        </div>
      </header>

      <section class="grid grid-cols-2 gap-3 md:grid-cols-4">
        <div v-for="card in metrics" :key="card.label" class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
          <span class="text-xs text-gray-500">{{ card.label }}</span><b class="mt-2 block text-2xl text-slate-900">{{ card.value }}</b>
        </div>
      </section>

      <section class="grid gap-5 lg:grid-cols-[360px_1fr]">
        <article class="rounded-xl border border-gray-100 bg-white shadow-sm">
          <div class="flex items-center justify-between border-b border-gray-100 p-4">
            <div><h2 class="font-bold">班组清单</h2><p class="mt-1 text-xs text-gray-500">停用班组不会出现在工单分派中。</p></div>
            <button class="rounded-lg bg-blue-600 px-3 py-2 text-xs font-bold text-white" @click="newTeam">新增班组</button>
          </div>
          <div class="divide-y divide-gray-100">
            <button v-for="team in teams" :key="team.id" class="block w-full p-4 text-left transition hover:bg-blue-50/50" :class="selected?.id === team.id ? 'bg-blue-50' : ''" @click="selectTeam(team)">
              <div class="flex items-center justify-between gap-3"><b>{{ team.teamName }}</b><span class="rounded-full border px-2 py-1 text-[11px] font-bold" :class="team.status === 'ACTIVE' ? 'border-green-200 bg-green-50 text-green-700' : 'border-gray-200 bg-gray-50 text-gray-500'">{{ team.status === 'ACTIVE' ? '启用' : '停用' }}</span></div>
              <p class="mt-2 text-xs text-gray-500">{{ team.teamCode }} · {{ team.specialty || '综合检修' }}</p>
              <p class="mt-1 text-xs text-gray-400">{{ team.memberCount || 0 }} 名成员，其中 {{ team.activeMemberCount || 0 }} 名启用</p>
            </button>
            <div v-if="!teams.length" class="p-8 text-center text-sm text-gray-400">
              暂无班组，点击“新增班组”创建第一个班组。
            </div>
          </div>
        </article>

        <div class="space-y-5">
          <form ref="teamFormCard" class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm" @submit.prevent="saveTeam">
            <div class="flex items-center justify-between"><div><h2 class="font-bold">{{ form.id ? '编辑班组' : '新增班组' }}</h2><p class="mt-1 text-xs text-gray-500">班组名称修改后，成员资料与未闭环工单会同步更新。</p></div><button v-if="form.id" type="button" class="text-xs font-bold text-blue-600" @click="newTeam">新增模式</button></div>
            <div class="mt-4 grid gap-3 md:grid-cols-2">
              <label class="text-xs font-bold text-blue-700">班组编码<input ref="teamCodeInput" v-model.trim="form.teamCode" required maxlength="32" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm uppercase" placeholder="例如 MECHANICAL"><small class="mt-1 block font-normal text-slate-400">2–32 位字母、数字、下划线或横线，保存时自动转为大写。</small></label>
              <label class="text-xs font-bold text-blue-700">班组名称<input v-model.trim="form.teamName" required maxlength="120" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" placeholder="例如 机修班组"></label>
              <label class="text-xs font-bold text-blue-700">专业方向<input v-model.trim="form.specialty" maxlength="120" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" placeholder="机械、电气、仪控等"></label>
              <label class="text-xs font-bold text-blue-700">状态<select v-model="form.status" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm"><option value="ACTIVE">启用</option><option value="DISABLED">停用</option></select></label>
              <label class="text-xs font-bold text-blue-700 md:col-span-2">职责说明<textarea v-model.trim="form.description" rows="3" maxlength="500" class="mt-1 w-full rounded-lg border border-gray-200 p-3 text-sm" placeholder="说明负责设备、专业范围或值班要求"></textarea></label>
            </div>
            <div class="mt-4 flex justify-between gap-3 border-t border-gray-100 pt-4">
              <button v-if="form.id" type="button" class="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm font-bold text-red-600" @click="deleteTeam">删除班组</button><span v-else></span>
              <button :disabled="saving" class="rounded-lg bg-blue-600 px-5 py-2 text-sm font-bold text-white disabled:bg-blue-300">{{ saving ? '保存中...' : '保存班组' }}</button>
            </div>
          </form>

          <article class="rounded-xl border border-gray-100 bg-white shadow-sm">
            <div class="flex flex-wrap items-end justify-between gap-3 border-b border-gray-100 p-4">
              <div><h2 class="font-bold">班组成员</h2><p class="mt-1 text-xs text-gray-500">一个维修人员只能归属一个班组，转入后会自动从原班组移出。</p></div>
              <div v-if="selected" class="flex w-full flex-col gap-2 sm:w-auto sm:flex-row">
                <select v-model="memberUserId" class="w-full min-w-0 rounded-lg border border-gray-200 px-3 py-2 text-sm sm:min-w-56"><option value="">选择待加入维修人员</option><option v-for="user in availableUsers" :key="user.id" :value="user.id">{{ user.realName || user.name || user.username }} · {{ user.groupName || '未分组' }}</option></select>
                <button :disabled="!memberUserId || selected.status !== 'ACTIVE'" class="w-full shrink-0 rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white disabled:bg-gray-300 sm:w-auto" @click="addMember">加入班组</button>
              </div>
            </div>
            <div v-if="selected?.members?.length" class="overflow-x-auto">
              <table class="w-full text-left text-xs"><thead><tr class="bg-slate-50 text-gray-500"><th class="px-4 py-3">维修人员</th><th>账号</th><th>联系方式</th><th>状态</th><th class="text-right">操作</th></tr></thead><tbody><tr v-for="member in selected.members" :key="member.id" class="border-t border-gray-100"><td class="px-4 py-3 font-bold">{{ member.realName || member.username }}</td><td>{{ member.username }}</td><td>{{ member.phone || member.email || '--' }}</td><td :class="member.status === '启用' ? 'text-green-600' : 'text-red-500'">{{ member.status }}</td><td class="text-right"><button :disabled="memberBusy === String(member.id)" class="font-bold text-red-500 disabled:cursor-wait disabled:opacity-50" @click="removeMember(member)">{{ memberBusy === String(member.id) ? '同步中…' : '移出' }}</button></td></tr></tbody></table>
            </div>
            <div v-else class="p-10 text-center text-sm text-gray-400">{{ selected ? '该班组暂无成员。' : '请先选择或创建班组。' }}</div>
          </article>
        </div>
      </section>
      <p v-if="message" class="fixed bottom-6 right-6 rounded-lg border bg-white px-4 py-3 text-sm font-bold shadow-lg" :class="error ? 'border-red-200 text-red-600' : 'border-green-200 text-green-700'">{{ message }}</p>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { requestConfirm as confirmAction } from '@/services/confirmDialog'

const teams = ref<any[]>([])
const users = ref<any[]>([])
const selected = ref<any | null>(null)
const memberUserId = ref('')
const saving = ref(false)
const memberBusy = ref('')
const message = ref('')
const error = ref(false)
const teamFormCard = ref<HTMLFormElement | null>(null)
const teamCodeInput = ref<HTMLInputElement | null>(null)
const form = reactive({ id: '', teamCode: '', teamName: '', specialty: '', description: '', status: 'ACTIVE' })

const metrics = computed(() => [
  { label: '班组总数', value: teams.value.length },
  { label: '启用班组', value: teams.value.filter(item => item.status === 'ACTIVE').length },
  { label: '维修人员', value: teams.value.reduce((sum, item) => sum + Number(item.memberCount || 0), 0) },
  { label: '未分组人员', value: maintenanceUsers.value.filter(user => !user.teamId).length },
])
const maintenanceUsers = computed(() => users.value.filter(user => String(user.roleCode || '').toUpperCase() === 'USER'))
const availableUsers = computed(() => maintenanceUsers.value.filter(user => String(user.teamId || '') !== String(selected.value?.id || '')))

function normalizeTeam(item: any) {
  return {
    ...item,
    id: Number(item.id),
    teamCode: item.teamCode || item.team_code || '',
    teamName: item.teamName || item.team_name || '',
    status: item.status || item.team_status || 'ACTIVE',
    memberCount: Number(item.memberCount ?? item.member_count ?? item.members?.length ?? 0),
    activeMemberCount: Number(item.activeMemberCount ?? item.active_member_count ?? 0),
    members: Array.isArray(item.members) ? item.members : [],
  }
}
async function load() {
  const selectedId = selected.value?.id
  const [teamRows, userRows] = await Promise.all([api.listMaintenanceTeams({ includeDisabled: true }), api.listUsers()])
  teams.value = (Array.isArray(teamRows) ? teamRows : []).map(normalizeTeam)
  users.value = Array.isArray(userRows) ? userRows : []
  selected.value = teams.value.find(item => item.id === selectedId) || teams.value[0] || null
  if (selected.value) fillForm(selected.value)
}
function fillForm(team: any) { Object.assign(form, { id: String(team.id), teamCode: team.teamCode, teamName: team.teamName, specialty: team.specialty || '', description: team.description || '', status: team.status || 'ACTIVE' }) }
function selectTeam(team: any) { selected.value = team; memberUserId.value = ''; fillForm(team) }
async function refreshSelectedTeam(teamId: number) {
  const fresh = normalizeTeam(await api.getMaintenanceTeam(teamId))
  const index = teams.value.findIndex(item => item.id === fresh.id)
  if (index >= 0) teams.value[index] = fresh
  if (selected.value?.id === fresh.id) {
    selected.value = fresh
    fillForm(fresh)
  }
}
async function newTeam() {
  selected.value = null
  memberUserId.value = ''
  Object.assign(form, { id: '', teamCode: '', teamName: '', specialty: '', description: '', status: 'ACTIVE' })
  await nextTick()
  teamFormCard.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  teamCodeInput.value?.focus()
}
function notify(text: string, failed = false) { message.value = text; error.value = failed; window.setTimeout(() => { if (message.value === text) message.value = '' }, 3000) }
async function saveTeam() {
  const teamCode = form.teamCode.trim().toUpperCase()
  const teamName = form.teamName.trim()
  if (!/^[A-Z0-9_-]{2,32}$/.test(teamCode)) {
    notify('班组编码需为 2–32 位字母、数字、下划线或横线', true)
    teamCodeInput.value?.focus()
    return
  }
  if (!teamName) {
    notify('班组名称不能为空', true)
    return
  }
  saving.value = true
  try {
    form.teamCode = teamCode
    form.teamName = teamName
    const creating = !form.id
    const payload = { teamCode, teamName, specialty: form.specialty, description: form.description, status: form.status }
    const saved: any = form.id ? await api.updateMaintenanceTeam(form.id, payload) : await api.createMaintenanceTeam(payload)
    await load()
    const savedId = Number(saved?.id || form.id)
    if (savedId) { const team = teams.value.find(item => item.id === savedId); if (team) selectTeam(team) }
    notify(creating ? `班组“${teamName}”已创建` : '班组设置已保存')
  } catch (err) { notify(err instanceof Error ? err.message : '班组保存失败', true) }
  finally { saving.value = false }
}
async function deleteTeam() {
  if (!form.id || !await confirmAction(`确认删除班组“${form.teamName}”吗？`, {
    title: '删除班组',
    hint: '删除后班组将从分派和用户归属列表中移除，请先确认没有未闭环工单依赖该班组。',
    confirmLabel: '删除班组'
  })) return
  try { await api.deleteMaintenanceTeam(form.id); newTeam(); await load(); notify('班组已删除') }
  catch (err) { notify(err instanceof Error ? err.message : '班组删除失败', true) }
}
async function addMember() {
  if (!selected.value || !memberUserId.value) return
  memberBusy.value = String(memberUserId.value)
  try {
    const teamId = selected.value.id
    await api.updateUser(memberUserId.value, { teamId, groupName: selected.value.teamName, roleCode: 'USER' })
    memberUserId.value = ''
    await load()
    await refreshSelectedTeam(teamId)
    notify('维修人员已加入班组')
  }
  catch (err) { notify(err instanceof Error ? err.message : '成员加入失败', true) }
  finally { memberBusy.value = '' }
}
async function removeMember(member: any) {
  if (!selected.value || memberBusy.value) return
  const teamId = selected.value.id
  memberBusy.value = String(member.id)
  try {
    await api.updateUser(member.id, { teamId: null, groupName: '未分组', roleCode: 'USER' })
    await load()
    await refreshSelectedTeam(teamId)
    notify('维修人员已移出班组，当前班组成员已同步')
  }
  catch (err) { notify(err instanceof Error ? err.message : '成员移出失败', true) }
  finally { memberBusy.value = '' }
}
onMounted(() => { load().catch(err => notify(err instanceof Error ? err.message : '班组数据加载失败', true)) })
useAutoRefresh(() => load())
</script>
