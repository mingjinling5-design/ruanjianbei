<template>
  <div class="quality-page">
    <header class="quality-topbar">
      <RouterLink class="brand-link" to="/admin/overview">
        <span class="brand-mark"><i class="fa-solid fa-cube" /></span>
        <span><strong>智能设备检修系统</strong><small>质量回归</small></span>
      </RouterLink>
      <nav aria-label="管理员导航">
        <RouterLink to="/admin/overview">管理总览</RouterLink>
        <RouterLink to="/admin/knowledge">知识库管理</RouterLink>
        <RouterLink class="active" to="/admin/quality">质量回归</RouterLink>
        <RouterLink to="/admin/operations">运维驾驶舱</RouterLink>
      </nav>
    </header>

    <main class="quality-main">
      <section class="page-heading">
        <div>
          <p class="eyebrow">检索质量与可观测性</p>
          <h1>质量回归</h1>
          <p>查看已归档的检索用例结果。运行由后端脚本发起，服务端重新计算通过率，页面不接受手工修改。</p>
        </div>
        <el-button type="primary" :loading="loading" @click="loadRuns">
          <el-icon><Refresh /></el-icon>刷新记录
        </el-button>
      </section>

      <el-alert v-if="errorMessage" class="quality-alert" type="error" :closable="false" show-icon :title="errorMessage" />

      <el-skeleton v-if="loading && !runs.length" :rows="8" animated />

      <template v-else-if="runs.length">
        <section class="latest-strip" aria-label="最新评测摘要">
          <div class="latest-status">
            <span :class="['status-dot', statusClass(latestRun?.status)]" />
            <div><small>最新结果</small><strong>{{ statusLabel(latestRun?.status) }}</strong></div>
          </div>
          <dl>
            <div><dt>通过用例</dt><dd>{{ latestRun?.passed ?? 0 }} / {{ latestRun?.total ?? 0 }}</dd></div>
            <div><dt>通过率</dt><dd>{{ percent(latestRun?.passRate) }}</dd></div>
            <div><dt>验收门槛</dt><dd>{{ percent(latestRun?.minPassRate) }}</dd></div>
            <div><dt>完成时间</dt><dd>{{ formatDate(latestRun?.finishedAt) }}</dd></div>
          </dl>
        </section>

        <section class="content-grid">
          <article class="runs-panel">
            <div class="panel-heading">
              <div><p class="eyebrow">运行历史</p><h2>回归记录</h2></div>
              <span>{{ runs.length }} 次</span>
            </div>
            <div class="table-scroll">
              <table>
                <thead><tr><th>运行时间</th><th>状态</th><th>通过</th><th>通过率</th></tr></thead>
                <tbody>
                  <tr
                    v-for="run in runs"
                    :key="run.runId"
                    :class="{ selected: selectedRunId === run.runId }"
                    tabindex="0"
                    @click="selectRun(run.runId)"
                    @keydown.enter="selectRun(run.runId)"
                  >
                    <td><strong>{{ formatDate(run.finishedAt) }}</strong><small>{{ run.runId }}</small></td>
                    <td><el-tag :type="tagType(run.status)" effect="light">{{ statusLabel(run.status) }}</el-tag></td>
                    <td>{{ run.passed }} / {{ run.total }}</td>
                    <td>{{ percent(run.passRate) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </article>

          <article class="detail-panel">
            <div class="panel-heading detail-heading">
              <div><p class="eyebrow">用例明细</p><h2>{{ selectedDetail?.run.runId || '选择一条记录' }}</h2></div>
              <el-segmented v-model="caseFilter" :options="caseFilterOptions" size="small" />
            </div>

            <el-skeleton v-if="detailLoading" :rows="6" animated />
            <div v-else-if="selectedDetail" class="detail-body">
              <div class="run-meta">
                <span>用例来源：{{ selectedDetail.run.caseSource || '未记录' }}</span>
                <span>失败：{{ selectedDetail.run.failed }}</span>
                <span>平均门槛：{{ percent(selectedDetail.run.minPassRate) }}</span>
              </div>
              <el-table :data="filteredCases" height="520" stripe empty-text="当前筛选没有用例">
                <el-table-column prop="caseId" label="用例" min-width="210">
                  <template #default="scope">
                    <strong class="case-title">{{ scope.row.title || scope.row.caseId }}</strong>
                    <small class="case-id">{{ scope.row.caseId }}</small>
                  </template>
                </el-table-column>
                <el-table-column label="结果" width="88">
                  <template #default="scope">
                    <el-tag :type="scope.row.passed ? 'success' : 'danger'" effect="light">{{ scope.row.passed ? '通过' : '失败' }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="latencyMs" label="耗时" width="92">
                  <template #default="scope">{{ scope.row.latencyMs ?? 0 }} ms</template>
                </el-table-column>
                <el-table-column label="失败原因" min-width="250">
                  <template #default="scope">
                    <span :class="scope.row.passed ? 'muted' : 'failure-text'">{{ scope.row.failureReason || '无' }}</span>
                  </template>
                </el-table-column>
              </el-table>
            </div>
            <el-empty v-else description="请选择一条回归记录" />
          </article>
        </section>
      </template>

      <el-empty v-else description="暂无质量回归记录">
        <template #description>
          <p>从 backend 目录运行 run-quality-regression.ps1 后，记录会自动显示在这里。</p>
        </template>
      </el-empty>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'

type QualityRun = {
  runId: string
  status: string
  caseSource?: string
  total: number
  passed: number
  failed: number
  passRate: number
  minPassRate: number
  finishedAt?: string
}

type QualityCase = {
  caseId: string
  title?: string
  passed: boolean
  failureReason?: string
  latencyMs?: number
}

type QualityRunDetail = { run: QualityRun; cases: QualityCase[] }

const runs = ref<QualityRun[]>([])
const selectedRunId = ref('')
const selectedDetail = ref<QualityRunDetail | null>(null)
const loading = ref(false)
const detailLoading = ref(false)
const errorMessage = ref('')
const caseFilter = ref<'all' | 'failed' | 'passed'>('all')
const caseFilterOptions = [
  { label: '全部', value: 'all' },
  { label: '仅失败', value: 'failed' },
  { label: '仅通过', value: 'passed' }
]

const latestRun = computed(() => runs.value[0])
const filteredCases = computed(() => {
  const cases = selectedDetail.value?.cases || []
  if (caseFilter.value === 'failed') return cases.filter(item => !item.passed)
  if (caseFilter.value === 'passed') return cases.filter(item => item.passed)
  return cases
})

function percent(value?: number) {
  const normalized = Number(value)
  return Number.isFinite(normalized) ? `${(normalized * 100).toFixed(normalized === 1 ? 0 : 1)}%` : '--'
}

function formatDate(value?: string) {
  if (!value) return '--'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false
  }).format(date)
}

function statusLabel(status?: string) {
  if (status === 'PASS') return '通过'
  if (status === 'FAIL') return '未通过'
  return status === 'ERROR' ? '运行异常' : '未知'
}

function tagType(status?: string) {
  if (status === 'PASS') return 'success'
  if (status === 'FAIL') return 'danger'
  return 'warning'
}

function statusClass(status?: string) {
  return status === 'PASS' ? 'is-pass' : status === 'FAIL' ? 'is-fail' : 'is-error'
}

async function selectRun(runId: string) {
  if (!runId || detailLoading.value) return
  selectedRunId.value = runId
  detailLoading.value = true
  errorMessage.value = ''
  try {
    selectedDetail.value = await http.get(`/eval/runs/${encodeURIComponent(runId)}`) as unknown as QualityRunDetail
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '评测详情加载失败'
  } finally {
    detailLoading.value = false
  }
}

async function loadRuns() {
  loading.value = true
  errorMessage.value = ''
  try {
    runs.value = await http.get('/eval/runs', { params: { limit: 20 } }) as unknown as QualityRun[]
    const target = runs.value.some(run => run.runId === selectedRunId.value)
      ? selectedRunId.value
      : runs.value[0]?.runId
    if (target) await selectRun(target)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '质量回归记录加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(loadRuns)
</script>

<style scoped>
.quality-page { min-height: 100vh; background: #f4f7fb; color: #172033; }
.quality-topbar { min-height: 56px; display: flex; align-items: center; justify-content: space-between; gap: 24px; padding: 0 24px; background: #183f8f; color: #f8faff; box-shadow: 0 4px 14px rgba(20, 48, 103, .18); }
.brand-link { display: flex; align-items: center; gap: 10px; color: inherit; text-decoration: none; }
.brand-mark { font-size: 22px; }
.brand-link strong, .brand-link small { display: block; }
.brand-link strong { font-size: 15px; font-weight: 800; }
.brand-link small { margin-top: 1px; color: #c9d7f5; font-size: 11px; }
.quality-topbar nav { display: flex; align-items: center; gap: 4px; overflow-x: auto; }
.quality-topbar nav a { padding: 8px 12px; border-radius: 8px; color: #dce7fc; font-size: 13px; font-weight: 700; text-decoration: none; white-space: nowrap; transition: background 160ms ease-out, color 160ms ease-out; }
.quality-topbar nav a:hover, .quality-topbar nav a.active { background: rgba(248, 250, 255, .12); color: #f8faff; }
.quality-main { width: min(1480px, calc(100% - 32px)); margin: 0 auto; padding: 24px 0 40px; }
.page-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 18px; }
.eyebrow { margin: 0 0 5px; color: #5272ad; font-size: 11px; font-weight: 800; letter-spacing: .08em; text-transform: uppercase; }
.page-heading h1, .panel-heading h2 { margin: 0; color: #16233a; }
.page-heading h1 { font-size: 26px; line-height: 1.2; }
.page-heading > div > p:last-child { max-width: 72ch; margin: 8px 0 0; color: #607089; font-size: 13px; line-height: 1.65; }
.quality-alert { margin-bottom: 16px; }
.latest-strip { display: grid; grid-template-columns: 230px minmax(0, 1fr); align-items: stretch; margin-bottom: 16px; overflow: hidden; border: 1px solid #dce4ef; border-radius: 12px; background: #fbfdff; box-shadow: 0 6px 18px rgba(30, 55, 96, .06); }
.latest-status { display: flex; align-items: center; gap: 12px; padding: 18px 20px; border-right: 1px solid #e3e9f2; background: #f7faff; }
.status-dot { width: 12px; height: 12px; border-radius: 50%; box-shadow: 0 0 0 5px rgba(72, 108, 174, .1); }
.status-dot.is-pass { background: #1f9d68; box-shadow: 0 0 0 5px rgba(31, 157, 104, .12); }
.status-dot.is-fail { background: #d34c4c; box-shadow: 0 0 0 5px rgba(211, 76, 76, .12); }
.status-dot.is-error { background: #c88722; box-shadow: 0 0 0 5px rgba(200, 135, 34, .12); }
.latest-status small, .latest-status strong { display: block; }
.latest-status small { color: #728097; font-size: 11px; }
.latest-status strong { margin-top: 3px; font-size: 18px; }
.latest-strip dl { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); margin: 0; }
.latest-strip dl div { padding: 17px 18px; }
.latest-strip dt { color: #75839a; font-size: 11px; }
.latest-strip dd { margin: 5px 0 0; color: #1c2a43; font-size: 15px; font-weight: 800; }
.content-grid { display: grid; grid-template-columns: minmax(300px, .72fr) minmax(0, 1.8fr); gap: 16px; align-items: start; }
.runs-panel, .detail-panel { min-width: 0; border: 1px solid #dce4ef; border-radius: 12px; background: #fbfdff; box-shadow: 0 6px 18px rgba(30, 55, 96, .06); }
.panel-heading { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 16px 18px; border-bottom: 1px solid #e5ebf3; }
.panel-heading h2 { max-width: 42ch; overflow: hidden; font-size: 16px; text-overflow: ellipsis; white-space: nowrap; }
.panel-heading > span { color: #78869b; font-size: 12px; font-weight: 700; }
.table-scroll { max-height: 620px; overflow: auto; }
table { width: 100%; border-collapse: collapse; font-size: 12px; }
th { position: sticky; top: 0; z-index: 1; padding: 10px 12px; background: #f1f5fa; color: #65738a; text-align: left; font-weight: 800; }
td { padding: 12px; border-top: 1px solid #edf1f6; color: #44526a; }
tbody tr { cursor: pointer; transition: background 160ms ease-out; }
tbody tr:hover, tbody tr.selected { background: #edf4ff; }
tbody tr:focus-visible { outline: 2px solid #3575d3; outline-offset: -2px; }
td strong, td small { display: block; }
td strong { color: #27364f; }
td small { max-width: 230px; margin-top: 3px; overflow: hidden; color: #8a96a8; text-overflow: ellipsis; white-space: nowrap; }
.detail-body { padding: 0 16px 16px; }
.run-meta { display: flex; flex-wrap: wrap; gap: 8px 18px; padding: 12px 2px; color: #6c7a90; font-size: 11px; }
.case-title, .case-id { display: block; }
.case-title { color: #2a3850; font-size: 12px; }
.case-id { margin-top: 3px; color: #8a96a8; font-size: 10px; }
.failure-text { color: #b33b3b; font-size: 12px; }
.muted { color: #8a96a8; }
@media (max-width: 980px) {
  .quality-topbar { align-items: flex-start; flex-direction: column; padding: 12px 16px; }
  .quality-topbar nav { width: 100%; }
  .quality-main { width: min(100% - 24px, 1480px); padding-top: 18px; }
  .content-grid { grid-template-columns: 1fr; }
  .latest-strip { grid-template-columns: 1fr; }
  .latest-status { border-right: 0; border-bottom: 1px solid #e3e9f2; }
}
@media (max-width: 640px) {
  .page-heading { align-items: stretch; flex-direction: column; }
  .latest-strip dl { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .detail-heading { align-items: flex-start; flex-direction: column; }
}
</style>
