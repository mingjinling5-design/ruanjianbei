<template>
  <div class="min-h-screen bg-[#f0f2f5] text-slate-800">
    <AdminOperationsNav />

    <main class="mx-auto max-w-[1500px] space-y-5 p-4 md:p-6">
      <header class="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p class="text-xs font-black uppercase tracking-[0.18em] text-blue-600">Preventive maintenance</p>
          <h1 class="mt-1 text-2xl font-black text-slate-900">设备维护计划</h1>
          <p class="mt-1 text-sm text-slate-500">为设备设置周期、工作内容和执行对象；保存后会把具体任务推送到对应账户右上角铃铛。</p>
        </div>
        <div class="flex flex-wrap gap-2">
          <button class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600" @click="runDue">生成到期工单</button>
          <router-link to="/admin/devices" class="rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-bold text-slate-600">返回设备管理</router-link>
        </div>
      </header>

      <section class="grid grid-cols-2 gap-3 md:grid-cols-5">
        <div v-for="card in healthCards" :key="card.label" class="rounded-xl border border-slate-100 bg-white p-4 shadow-sm">
          <span class="text-xs text-slate-500">{{ card.label }}</span>
          <b class="mt-2 block text-2xl text-slate-900">{{ card.value }}</b>
        </div>
      </section>

      <section class="grid gap-5 xl:grid-cols-[420px_1fr]">
        <form class="rounded-xl border border-slate-100 bg-white p-5 shadow-sm" @submit.prevent="savePlan">
          <div class="flex items-start justify-between gap-3">
            <div>
              <h2 class="font-black text-slate-900">{{ form.id ? '编辑维护计划' : '新增维护计划' }}</h2>
              <p class="mt-1 text-xs text-slate-500">分配目标会同步生成账户级铃铛通知。</p>
            </div>
            <button v-if="form.id" type="button" class="text-xs font-bold text-blue-600" @click="resetForm">新增模式</button>
          </div>

          <div class="mt-5 grid gap-3 text-sm">
            <label class="field-label">设备
              <select v-model="form.deviceId" required :disabled="Boolean(form.id)" class="field-input disabled:bg-slate-50">
                <option value="">选择设备</option>
                <option v-for="device in devices" :key="device.id" :value="device.id">{{ device.deviceName || device.name }} · {{ device.deviceModel || device.model || '--' }}</option>
              </select>
            </label>

            <label class="field-label">计划名称
              <input v-model.trim="form.planName" required maxlength="180" class="field-input" placeholder="例如：变频器月度保养">
            </label>

            <div class="grid grid-cols-2 gap-3">
              <label class="field-label">周期天数
                <input v-model.number="form.cycleDays" type="number" min="1" max="3650" required class="field-input">
              </label>
              <label class="field-label">检修等级
                <select v-model="form.inspectionLevel" class="field-input">
                  <option value="A">一级</option>
                  <option value="B">二级</option>
                  <option value="C">三级</option>
                </select>
              </label>
            </div>

            <label class="field-label">下次执行
              <input v-model="form.nextRunAt" type="datetime-local" required class="field-input">
            </label>

            <fieldset class="rounded-xl border border-blue-100 bg-blue-50/60 p-3">
              <legend class="px-1 text-xs font-black text-blue-700">执行对象</legend>
              <div class="mt-1 grid grid-cols-2 gap-2">
                <label :class="['assignment-option', { 'is-selected': form.assignmentType === 'TEAM' }]">
                  <input v-model="form.assignmentType" type="radio" value="TEAM">
                  <span><b>班组</b><small>通知班组全部启用成员</small></span>
                </label>
                <label :class="['assignment-option', { 'is-selected': form.assignmentType === 'USER' }]">
                  <input v-model="form.assignmentType" type="radio" value="USER">
                  <span><b>个人</b><small>通知指定责任人</small></span>
                </label>
              </div>

              <label class="field-label mt-3">维护班组
                <select v-model="form.teamId" :required="form.assignmentType !== 'NONE'" class="field-input" @change="teamChanged">
                  <option value="">选择班组</option>
                  <option v-for="team in activeTeams" :key="team.id" :value="team.id">{{ team.teamName }} · {{ team.activeMemberCount ?? 0 }} 名启用成员</option>
                </select>
              </label>

              <label v-if="form.assignmentType === 'USER'" class="field-label mt-3">个人负责人
                <select v-model="form.assigneeUserId" required class="field-input">
                  <option value="">选择班组内人员</option>
                  <option v-for="user in candidateUsers" :key="user.id" :value="user.id">{{ user.realName || user.name || user.username }} · {{ user.username }}</option>
                </select>
              </label>

              <p class="mt-2 text-[11px] leading-5 text-blue-700/75">
                {{ form.assignmentType === 'TEAM' ? '班组分配会给班组内每个启用账户发送同一条任务提醒。' : form.assignmentType === 'USER' ? '个人分配只会给选中的责任人发送提醒。' : '未分配对象时不能启用自动生成工单。' }}
              </p>
            </fieldset>

            <label class="field-label">优先级
              <select v-model="form.priority" class="field-input">
                <option value="低">低</option>
                <option value="中">中</option>
                <option value="高">高</option>
                <option value="紧急">紧急</option>
              </select>
            </label>

            <label class="field-label">具体工作内容
              <textarea v-model.trim="form.instructions" rows="4" maxlength="1000" class="field-input resize-y" placeholder="例如：检查散热风扇、测量直流母线电压并记录结果"></textarea>
            </label>

            <label class="flex items-start gap-2 text-xs font-bold text-slate-600">
              <input v-model="form.enabled" type="checkbox" class="mt-0.5">
              <span>启用周期任务并自动生成工单</span>
            </label>

            <button :disabled="saving" class="rounded-lg bg-blue-600 px-4 py-2.5 font-bold text-white transition hover:bg-blue-700 disabled:bg-blue-300">
              {{ saving ? '保存中...' : '保存计划并发送提醒' }}
            </button>
          </div>
        </form>

        <article class="overflow-hidden rounded-xl border border-slate-100 bg-white shadow-sm">
          <div class="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 p-4">
            <div>
              <h2 class="font-black text-slate-900">周期计划</h2>
              <p class="mt-1 text-xs text-slate-500">计划、设备保养日期、自动工单和任务提醒保持同步。</p>
            </div>
            <button class="rounded-lg border border-slate-200 px-3 py-2 text-xs font-bold text-slate-600" @click="load">刷新</button>
          </div>
          <div class="overflow-x-auto">
            <table class="w-full min-w-[920px] text-left text-xs">
              <thead><tr class="bg-slate-50 text-slate-500"><th class="px-4 py-3">计划</th><th>设备</th><th>周期</th><th>执行对象</th><th>下次执行</th><th>最近工单</th><th>状态</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="item in plans" :key="item.id" class="border-t border-slate-100 align-top">
                  <td class="px-4 py-3"><b class="text-slate-800">{{ item.plan_name }}</b><p class="mt-1 text-slate-400">{{ inspectionLevelLabel(item.inspection_level) }} · {{ item.priority }}</p></td>
                  <td>{{ item.deviceName || '--' }}</td>
                  <td>{{ item.cycle_days }} 天</td>
                  <td>
                    <span :class="['target-badge', item.assignment_type === 'TEAM' ? 'is-team' : 'is-user']">{{ assignmentLabel(item.assignment_type) }}</span>
                    <p class="mt-1 font-bold text-slate-700">{{ item.assignedTeam || '未设置班组' }}</p>
                    <p class="mt-1 text-slate-400">{{ item.assigneeName || (item.assignment_type === 'TEAM' ? '班组成员共同接收' : '待分配') }}</p>
                  </td>
                  <td>{{ formatDateTime(item.next_run_at) }}</td>
                  <td><router-link v-if="item.lastWorkOrderNo" to="/admin/orders" class="font-bold text-blue-600">{{ item.lastWorkOrderNo }}</router-link><p class="mt-1 text-slate-400">{{ item.lastWorkOrderStatus || '--' }}</p></td>
                  <td :class="Number(item.enabled) === 1 ? 'font-bold text-emerald-600' : 'text-slate-400'">{{ Number(item.enabled) === 1 ? '启用' : '停用' }}</td>
                  <td class="whitespace-nowrap"><button class="font-bold text-blue-600" @click="editPlan(item)">编辑</button><button class="ml-2 font-bold text-red-500" @click="deletePlan(item)">删除</button></td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-if="!plans.length" class="p-10 text-center text-sm text-slate-400">尚未创建预防性维护计划。</div>
        </article>
      </section>

      <section class="rounded-xl border border-slate-100 bg-white p-5 shadow-sm">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div><h2 class="font-black text-slate-900">设备可靠性</h2><p class="mt-1 text-xs text-slate-500">依据标准化维修历史计算平均故障间隔、平均修复时间、停机和重复故障率。</p></div>
          <router-link to="/admin/operations" class="text-xs font-bold text-blue-600">查看运维驾驶舱</router-link>
        </div>
        <div class="mt-4 overflow-x-auto">
          <table class="w-full min-w-[760px] text-left text-xs"><thead><tr class="text-slate-400"><th class="py-2">设备</th><th>故障次数</th><th>平均故障间隔</th><th>平均修复时间</th><th>累计停机</th><th>重复故障率</th></tr></thead><tbody><tr v-for="item in reliabilityDevices" :key="item.deviceId" class="border-t border-slate-100"><td class="py-3 font-bold">{{ item.deviceName }}</td><td>{{ item.failureCount }}</td><td>{{ Number(item.mtbfHours || 0).toFixed(1) }} 小时</td><td>{{ Math.round(Number(item.mttrMinutes || 0)) }} 分钟</td><td>{{ item.downtimeMinutes }} 分钟</td><td>{{ Number(item.repeatFailureRate || 0).toFixed(1) }}%</td></tr></tbody></table>
        </div>
      </section>

      <p v-if="message" class="fixed bottom-5 right-5 z-50 rounded-lg bg-slate-900 px-4 py-3 text-sm text-white shadow-lg">{{ message }}</p>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { requestConfirm as confirmAction } from '@/services/confirmDialog'

const plans = ref<any[]>([])
const devices = ref<any[]>([])
const users = ref<any[]>([])
const teams = ref<any[]>([])
const health = ref<any>({})
const reliability = ref<any>({ devices: [] })
const saving = ref(false)
const message = ref('')

const defaultForm = () => ({
  id: '', deviceId: '', planName: '', cycleDays: 30, inspectionLevel: 'A', nextRunAt: '',
  assignmentType: 'TEAM', teamId: '', assigneeUserId: '', priority: '中', instructions: '', enabled: true
})
const form = reactive<any>(defaultForm())

const healthCards = computed(() => [
  { label: '设备总数', value: health.value.total ?? 0 },
  { label: '健康设备', value: health.value.healthy ?? 0 },
  { label: '需要关注', value: health.value.attention ?? 0 },
  { label: '高风险设备', value: health.value.risk ?? 0 },
  { label: '平均健康度', value: health.value.averageScore ?? '--' }
])
const reliabilityDevices = computed(() => reliability.value.devices || [])
const activeTeams = computed(() => teams.value.filter(team => String(team.status || team.team_status || '').toUpperCase() === 'ACTIVE'))
const candidateUsers = computed(() => users.value.filter(user => String(user.teamId || '') === String(form.teamId) && String(user.roleCode || '').toUpperCase() === 'USER' && isEnabled(user.status)))

function isEnabled(status: unknown) {
  return ![0, '0', '停用', 'DISABLED', 'FALSE'].includes(status as never)
}

async function load() {
  const [planRows, deviceRows, userRows, teamRows, healthData, reliabilityData] = await Promise.all([
    api.listPreventivePlans(), api.listDevices(), api.listUsers(), api.listMaintenanceTeams(), api.getDeviceHealthOverview(), api.getReliabilityOverview()
  ])
  plans.value = planRows as any[]
  devices.value = deviceRows as any[]
  users.value = userRows as any[]
  teams.value = teamRows as any[]
  health.value = healthData || {}
  reliability.value = reliabilityData || { devices: [] }
}

function notify(text: string) {
  message.value = text
  setTimeout(() => { if (message.value === text) message.value = '' }, 3000)
}

function inspectionLevelLabel(value: string) {
  return ({ A: '一级', B: '二级', C: '三级' } as Record<string, string>)[value] || value || '--'
}

function assignmentLabel(value: string) {
  return value === 'TEAM' ? '班组分配' : value === 'USER' ? '个人分配' : '未分配'
}

function formatDateTime(value: unknown) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '--'
}

function resetForm() {
  Object.assign(form, defaultForm())
}

function teamChanged() {
  if (!candidateUsers.value.some(user => String(user.id) === String(form.assigneeUserId))) form.assigneeUserId = ''
}

function editPlan(item: any) {
  Object.assign(form, {
    id: item.id,
    deviceId: String(item.device_id),
    planName: item.plan_name,
    cycleDays: Number(item.cycle_days),
    inspectionLevel: item.inspection_level || 'A',
    nextRunAt: item.next_run_at ? String(item.next_run_at).slice(0, 16) : '',
    assignmentType: item.assignment_type || (item.assignee_user_id ? 'USER' : item.assignee_team_id ? 'TEAM' : 'NONE'),
    teamId: item.assignee_team_id ? String(item.assignee_team_id) : item.teamId ? String(item.teamId) : '',
    assigneeUserId: item.assignee_user_id ? String(item.assignee_user_id) : '',
    priority: item.priority || '中',
    instructions: item.instructions || '',
    enabled: Number(item.enabled) === 1
  })
}

async function savePlan() {
  saving.value = true
  const payload = {
    deviceId: Number(form.deviceId), planName: form.planName, cycleDays: Number(form.cycleDays), inspectionLevel: form.inspectionLevel,
    nextRunAt: form.nextRunAt, assignmentType: form.assignmentType,
    assigneeTeamId: form.assignmentType === 'TEAM' || form.assignmentType === 'USER' ? (form.teamId ? Number(form.teamId) : null) : null,
    assigneeUserId: form.assignmentType === 'USER' && form.assigneeUserId ? Number(form.assigneeUserId) : null,
    priority: form.priority, instructions: form.instructions, enabled: form.enabled ? 1 : 0, autoCreateOrder: form.enabled ? 1 : 0
  }
  try {
    if (form.id) await api.updatePreventivePlan(form.id, payload)
    else await api.createPreventivePlan(payload)
    resetForm()
    await load()
    notify('维护计划已保存，已向对应账户发送铃铛提醒')
  } catch (err) {
    notify(err instanceof Error ? err.message : '计划保存失败')
  } finally {
    saving.value = false
  }
}

async function deletePlan(item: any) {
  if (!await confirmAction(`确认删除计划“${item.plan_name}”吗？`, {
    title: '删除维护计划',
    hint: '删除后该计划不会再自动生成新的维护工单，已经生成的工单不会被删除。',
    confirmLabel: '删除计划'
  })) return
  try { await api.deletePreventivePlan(item.id); await load(); notify('维护计划已删除') }
  catch (err) { notify(err instanceof Error ? err.message : '计划删除失败') }
}

async function runDue() {
  try {
    const result: any = await api.runDuePreventivePlans()
    await load()
    notify(`生成 ${result.createdCount || 0} 条工单，跳过重复 ${result.duplicateRuns || 0} 条`)
  } catch (err) { notify(err instanceof Error ? err.message : '到期计划执行失败') }
}

onMounted(() => { load().catch(err => notify(err instanceof Error ? err.message : '数据加载失败')) })
useAutoRefresh(() => load())
</script>

<style scoped>
.field-label { display: grid; gap: 5px; color: #1d4ed8; font-size: 12px; font-weight: 800; }
.field-input { width: 100%; border: 1px solid #dbe3ef; border-radius: 9px; background: #fff; padding: 9px 11px; color: #1e293b; font-size: 13px; font-weight: 600; outline: none; }
.field-input:focus { border-color: #60a5fa; box-shadow: 0 0 0 3px rgba(96, 165, 250, .16); }
.assignment-option { display: flex; min-height: 64px; align-items: flex-start; gap: 8px; border: 1px solid #dbeafe; border-radius: 9px; background: #fff; padding: 9px; color: #64748b; cursor: pointer; }
.assignment-option.is-selected { border-color: #60a5fa; background: #eff6ff; color: #1d4ed8; }
.assignment-option input { margin-top: 3px; accent-color: #2563eb; }
.assignment-option span { display: grid; gap: 3px; }
.assignment-option b { font-size: 12px; }
.assignment-option small { color: #64748b; font-size: 10px; font-weight: 500; line-height: 1.35; }
.target-badge { display: inline-flex; border-radius: 999px; padding: 3px 7px; font-size: 10px; font-weight: 800; }
.target-badge.is-team { background: #ecfdf5; color: #047857; }
.target-badge.is-user { background: #eff6ff; color: #1d4ed8; }
</style>
