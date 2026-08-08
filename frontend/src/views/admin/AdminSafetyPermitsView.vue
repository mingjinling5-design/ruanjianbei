<template>
  <div class="min-h-screen bg-[#f0f2f5] text-gray-800">
    <AdminOperationsNav />
    <main class="mx-auto max-w-7xl space-y-5 p-6">
      <header class="flex flex-wrap items-end justify-between gap-3"><div><h1 class="text-xl font-black text-slate-900">安全作业许可证复核</h1><p class="mt-1 text-sm text-slate-500">归入审核中心，确保操作人与复核人分离，高风险作业批准后才能执行。</p></div><router-link to="/admin/audit" class="rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-bold text-blue-600">返回审核中心</router-link></header>

      <section class="grid gap-5 lg:grid-cols-[1fr_400px]">
        <article class="rounded-xl border border-gray-100 bg-white shadow-sm">
          <div class="flex flex-wrap items-center justify-between gap-3 border-b border-gray-100 p-4"><div class="flex gap-2"><button v-for="item in filters" :key="item.value" class="rounded-lg px-3 py-2 text-xs font-bold" :class="status === item.value ? 'bg-blue-600 text-white' : 'border border-gray-200 text-gray-600'" @click="status = item.value; load()">{{ item.label }}</button></div><button class="rounded-lg border border-gray-200 px-3 py-2 text-xs font-bold text-gray-600" @click="load()">刷新</button></div>
          <div class="divide-y divide-gray-100"><button v-for="permit in permits" :key="permit.id" class="block w-full p-4 text-left transition hover:bg-blue-50/50" :class="selected?.id === permit.id ? 'bg-blue-50' : ''" @click="selected = permit; resetReview()"><div class="flex items-center justify-between gap-3"><b>{{ permit.permit_no || permit.permitNo }}</b><span class="rounded-full border px-2 py-1 text-[11px] font-bold" :class="statusClass(permit.permit_status)">{{ statusLabel(permit.permit_status) }}</span></div><p class="mt-2 text-sm text-gray-600">{{ permit.workOrderTitle || permit.work_order_no }} · {{ permit.deviceName || '未关联设备' }}</p><p class="mt-1 text-xs text-gray-400">操作人 {{ permit.operatorName || permit.operator_id }} · 风险 {{ permit.risk_level || 'MEDIUM' }} · {{ permit.submitted_at || permit.created_at }}</p></button></div>
          <div v-if="!permits.length" class="p-12 text-center text-sm text-gray-400">当前筛选下没有安全许可证。</div>
        </article>

        <aside class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
          <template v-if="selected">
            <div class="flex items-start justify-between gap-3"><div><h2 class="font-bold">{{ selected.permit_no }}</h2><p class="mt-1 text-xs text-gray-500">{{ selected.workOrderTitle || selected.work_order_no }}</p></div><span class="rounded-full border px-2 py-1 text-[11px] font-bold" :class="statusClass(selected.permit_status)">{{ statusLabel(selected.permit_status) }}</span></div>
            <dl class="mt-5 grid grid-cols-2 gap-3 text-xs"><div class="rounded-lg bg-slate-50 p-3"><dt class="text-gray-400">能源隔离</dt><dd class="mt-1 font-bold">{{ yesNo(selected.energy_isolated) }}</dd></div><div class="rounded-lg bg-slate-50 p-3"><dt class="text-gray-400">挂牌上锁</dt><dd class="mt-1 font-bold">{{ yesNo(selected.lockout_tagout) }}</dd></div><div class="rounded-lg bg-slate-50 p-3"><dt class="text-gray-400">零能量验证</dt><dd class="mt-1 font-bold">{{ yesNo(selected.zero_energy_verified) }}</dd></div><div class="rounded-lg bg-slate-50 p-3"><dt class="text-gray-400">个人防护装备</dt><dd class="mt-1 font-bold">{{ yesNo(selected.ppe_confirmed) }}</dd></div></dl>
            <div class="mt-4 space-y-2 text-sm text-gray-600"><p><b class="text-gray-800">隔离点：</b>{{ selected.isolation_point || '--' }}</p><p><b class="text-gray-800">锁具编号：</b>{{ selected.lock_tag_no || '--' }}</p><p><b class="text-gray-800">操作人签名：</b>{{ selected.operator_signature || '--' }}</p><p><b class="text-gray-800">现场证据：</b>{{ evidenceText(selected.evidence_json) }}</p></div>
            <template v-if="selected.permit_status === 'PENDING_REVIEW'">
              <label class="mt-5 block text-xs font-bold text-blue-700">复核人签名<input v-model="reviewerSignature" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" placeholder="填写本人签名"></label>
              <label class="mt-3 block text-xs font-bold text-blue-700">驳回原因<textarea v-model="rejectReason" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 p-3 text-sm" placeholder="驳回时必须填写，批准时可留空"></textarea></label>
              <div class="mt-4 grid grid-cols-2 gap-2"><button :disabled="saving" class="rounded-lg bg-amber-600 px-3 py-2 text-sm font-bold text-white disabled:opacity-50" @click="approve">签名并批准</button><button :disabled="saving" class="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm font-bold text-red-600 disabled:opacity-50" @click="reject">驳回整改</button></div>
            </template>
            <p v-if="selected.reject_reason" class="mt-4 rounded-lg border border-red-100 bg-red-50 p-3 text-sm text-red-700">驳回原因：{{ selected.reject_reason }}</p>
          </template>
          <p v-else class="py-16 text-center text-sm text-gray-400">选择左侧许可证查看完整复核信息。</p>
          <p v-if="message" class="mt-3 text-xs" :class="error ? 'text-red-600' : 'text-green-600'">{{ message }}</p>
        </aside>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const filters = [{ label: '待复核', value: 'PENDING_REVIEW' }, { label: '已批准', value: 'APPROVED' }, { label: '已驳回', value: 'REJECTED' }, { label: '全部', value: '' }]
const status = ref('PENDING_REVIEW')
const permits = ref<any[]>([])
const selected = ref<any | null>(null)
const reviewerSignature = ref('')
const rejectReason = ref('')
const saving = ref(false)
const message = ref('')
const error = ref(false)

async function load(reset = true) {
  const rows = await api.listSafetyPermits(status.value ? { status: status.value } : undefined) as any[]
  permits.value = (Array.isArray(rows) ? rows : []).map(row => ({
    ...row,
    permit_status: row.permit_status || row.permitStatus || status.value || 'PENDING_REVIEW',
  }))
  if (!permits.value.some(row => row.id === selected.value?.id)) selected.value = permits.value[0] || null
  if (reset) resetReview()
}
function resetReview() { reviewerSignature.value = ''; rejectReason.value = ''; message.value = ''; error.value = false }
async function approve() { if (!reviewerSignature.value.trim()) return showError('请填写复核人签名'); await submit(async () => api.approveSafetyPermit(selected.value.id, { reviewerSignature: reviewerSignature.value.trim() }), '许可证已批准') }
async function reject() { if (!rejectReason.value.trim()) return showError('请填写明确的驳回原因'); await submit(async () => api.rejectSafetyPermit(selected.value.id, { reviewerSignature: reviewerSignature.value.trim(), reason: rejectReason.value.trim() }), '许可证已驳回整改') }
async function submit(action: () => Promise<unknown>, success: string) { saving.value = true; try { await action(); await load(false); reviewerSignature.value = ''; rejectReason.value = ''; message.value = success; error.value = false } catch (err) { showError(err instanceof Error ? err.message : '复核操作失败') } finally { saving.value = false } }
function showError(text: string) { error.value = true; message.value = text }
function yesNo(value: unknown) { return Number(value) === 1 || value === true ? '已确认' : '未确认' }
function statusLabel(value: string) { return ({ DRAFT: '草稿', PENDING_REVIEW: '待复核', APPROVED: '已批准', REJECTED: '已驳回', CLOSED: '已关闭' } as Record<string, string>)[value] || value }
function statusClass(value: string) { if (value === 'APPROVED') return 'border-green-200 bg-green-50 text-green-700'; if (value === 'REJECTED') return 'border-red-200 bg-red-50 text-red-700'; if (value === 'PENDING_REVIEW') return 'border-amber-200 bg-amber-50 text-amber-700'; return 'border-gray-200 bg-gray-50 text-gray-600' }
function evidenceText(value: unknown) { try { const rows = typeof value === 'string' ? JSON.parse(value) : value; return Array.isArray(rows) ? rows.map(item => item.value || item.url || item.type).filter(Boolean).join('；') || '--' : '--' } catch { return String(value || '--') } }
onMounted(() => { load().catch(err => showError(err.message || '许可证加载失败')) })
useAutoRefresh(() => load(false))
</script>
