<template>
  <section class="admin-shell">
    <aside class="admin-sidebar">
      <div class="site-brand">
        <span>管</span>
        <div>
          <strong>管理员网页</strong>
          <small>独立管理站点</small>
        </div>
      </div>
      <nav>
        <button v-for="item in adminMenus" :key="item.id" :class="{ active: active === item.id }" @click="setActive(item.id)">
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
        </button>
      </nav>
    </aside>

    <main>
      <header class="admin-topbar">
        <div>
          <div class="section-label">ADMIN SITE</div>
          <h1>{{ pageTitle }}</h1>
        </div>
        <div class="top-actions">
          <ThemeSwitch />
          <el-button @click="logout">退出</el-button>
        </div>
      </header>

      <section v-if="active === 'overview'" class="admin-content">
        <div class="metric-grid">
          <article v-for="item in stats" :key="item.label" class="metric-card">
            <span>{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
            <em>{{ item.trend }}</em>
          </article>
        </div>
        <div class="admin-panels">
          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">ORDERS</div><h2>最近工单</h2></div>
              <el-button link type="primary" @click="setActive('orders')">查看全部</el-button>
            </div>
            <el-table :data="orders.slice(0, 5)" stripe>
              <el-table-column prop="code" label="工单编号" min-width="160" />
              <el-table-column prop="deviceName" label="设备" min-width="160" />
              <el-table-column prop="status" label="状态" width="110" />
            </el-table>
          </section>
          <section class="admin-panel">
            <div class="section-label">RULE</div>
            <h2>管理员只做平台管理</h2>
            <p>管理员网页不包含注册入口，不混入普通用户工作台；普通用户网页也看不到用户、设备、知识库管理入口。</p>
          </section>
        </div>
      </section>

      <section v-if="active === 'orders'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">ORDER CONTROL</div><h2>工单监管</h2></div>
            <div class="filters">
              <el-segmented v-model="status" :options="statusOptions" @change="loadOrders" />
              <el-input v-model="keyword" placeholder="搜索编号 / 设备 / 问题" clearable @change="loadOrders" />
            </div>
          </div>
          <el-table :data="orders" stripe>
            <el-table-column prop="code" label="工单编号" min-width="160" />
            <el-table-column prop="deviceName" label="设备名称" min-width="160" />
            <el-table-column prop="problemDesc" label="问题描述" min-width="260" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column label="操作" width="150">
              <template #default>
                <el-button link type="primary">查看</el-button>
                <el-button link>分派</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'experienceAudit'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">EXPERIENCE AUDIT</div><h2>经验审核</h2></div>
            <div class="filters">
              <el-tag v-if="localAuditPendingCount" type="warning" effect="plain">工单提交 {{ localAuditPendingCount }} 条待审核</el-tag>
              <el-segmented v-model="experienceStatus" :options="experienceStatusOptions" @change="loadExperiences" />
              <el-input v-model="experienceKeyword" placeholder="搜索标题 / 设备 / 提交人" clearable @change="loadExperiences" />
            </div>
          </div>
          <el-table :data="experiences" stripe>
            <el-table-column prop="title" label="经验标题" min-width="220" />
            <el-table-column prop="deviceName" label="设备" min-width="160" />
            <el-table-column prop="submitter" label="提交人" width="110" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column type="expand">
              <template #default="scope">
                <div class="audit-detail">
                  <p><strong>故障现象：</strong>{{ scope.row.faultPhenomenon }}</p>
                  <p><strong>处理过程：</strong>{{ scope.row.process }}</p>
                  <p><strong>经验总结：</strong>{{ scope.row.summary }}</p>
                  <p><strong>大模型原输出：</strong>{{ scope.row.aiOriginal }}</p>
                  <p><strong>人工修正：</strong>{{ scope.row.manualCorrection }}</p>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="scope">
                <el-button link type="success" :disabled="scope.row.status !== '待审核'" @click="approveExperience(scope.row.id)">通过</el-button>
                <el-button link type="danger" :disabled="scope.row.status !== '待审核'" @click="rejectExperience(scope.row.id)">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'users'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head"><div><div class="section-label">USERS</div><h2>普通用户管理</h2></div><el-button type="primary">新增用户</el-button></div>
          <el-table :data="users" stripe>
            <el-table-column prop="name" label="姓名" />
            <el-table-column prop="phone" label="手机号" />
            <el-table-column prop="status" label="状态" />
            <el-table-column label="操作"><template #default><el-button link type="primary">编辑</el-button><el-button link type="danger">停用</el-button></template></el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'devices'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head"><div><div class="section-label">DEVICES</div><h2>设备管理</h2></div><el-button type="primary">新增设备</el-button></div>
          <el-table :data="devices" stripe>
            <el-table-column prop="model" label="设备型号" />
            <el-table-column prop="type" label="类型" />
            <el-table-column prop="level" label="检修等级" />
            <el-table-column label="操作"><template #default><el-button link type="primary">维护</el-button></template></el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'knowledge'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">KNOWLEDGE</div><h2>知识库管理</h2></div>
            <div>
              <input ref="fileInput" class="hidden-file" type="file" accept=".pdf,.doc,.docx,.txt" @change="uploadKnowledge" />
              <el-button type="primary" @click="fileInput?.click()">上传资料</el-button>
            </div>
          </div>
          <el-table :data="knowledge" stripe>
            <el-table-column prop="title" label="资料名称" min-width="220" />
            <el-table-column prop="device" label="关联设备" />
            <el-table-column prop="type" label="类型" />
            <el-table-column prop="status" label="状态" />
          </el-table>
        </section>
      </section>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import ThemeSwitch from '@/components/ui/ThemeSwitch.vue'
import { adminMenus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { DashboardStat, DeviceRow, ExperienceSubmission, KnowledgeRow, UserRow, WorkOrderRow } from '@/types'

const router = useRouter()
const auth = useAuthStore()
const adminPageStorageKey = 'aifix:admin:active-page'
const adminPages = ['overview', 'orders', 'experienceAudit', 'users', 'devices', 'knowledge'] as const
type AdminPage = typeof adminPages[number]
const readSavedAdminPage = (): AdminPage => {
  const saved = localStorage.getItem(adminPageStorageKey)
  return adminPages.includes(saved as AdminPage) ? saved as AdminPage : 'overview'
}
const active = ref<AdminPage>(readSavedAdminPage())
const status = ref('全部')
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const keyword = ref('')
const stats = ref<DashboardStat[]>([])
const orders = ref<WorkOrderRow[]>([])
const experiences = ref<ExperienceSubmission[]>([])
const users = ref<UserRow[]>([])
const devices = ref<DeviceRow[]>([])
const knowledge = ref<KnowledgeRow[]>([])
const fileInput = ref<HTMLInputElement>()
const experienceStatus = ref('全部')
const experienceStatusOptions = ['全部', '待审核', '已通过', '已驳回']
const experienceKeyword = ref('')
const workorderAuditStorageKey = 'aifix:workorder-review-submissions'
const localAuditPendingCount = ref(0)

const pageTitle = computed(() => ({
  overview: '管理总览',
  orders: '工单监管',
  experienceAudit: '经验审核',
  users: '用户管理',
  devices: '设备管理',
  knowledge: '知识库'
}[active.value]))

async function loadOrders() {
  orders.value = await api.getWorkOrders({ status: status.value, keyword: keyword.value })
}

async function loadExperiences() {
  const localRowsAll = readLocalAuditRows()
  localAuditPendingCount.value = localRowsAll.filter((item) => item.status === '待审核').length
  const [apiRows, localRows] = await Promise.all([
    api.getExperienceSubmissions({ status: experienceStatus.value, keyword: experienceKeyword.value }),
    Promise.resolve(filterExperienceRows(localRowsAll))
  ])
  experiences.value = [...localRows, ...apiRows]
}

async function approveExperience(id: string) {
  if (updateLocalAuditStatus(id, '已通过')) {
    const row = readLocalAuditRows().find((item) => item.id === id)
    if (row) {
      knowledge.value = [{
        id: `kb-${Date.now()}`,
        title: row.title,
        device: row.deviceName,
        type: '工单复盘',
        status: '已入库'
      }, ...knowledge.value]
    }
    ElMessage.success('审核通过，已纳入知识库')
    await loadExperiences()
    return
  }
  await api.approveExperience(id)
  ElMessage.success('审核通过，已纳入知识库')
  await Promise.all([loadExperiences(), api.getKnowledgeList().then((data) => { knowledge.value = data })])
}

async function rejectExperience(id: string) {
  if (updateLocalAuditStatus(id, '已驳回')) {
    ElMessage.warning('已驳回该经验')
    await loadExperiences()
    return
  }
  await api.rejectExperience(id)
  ElMessage.warning('已驳回该经验')
  await loadExperiences()
}

function readLocalAuditRows(): ExperienceSubmission[] {
  try {
    const rows = JSON.parse(localStorage.getItem(workorderAuditStorageKey) || '[]')
    return Array.isArray(rows) ? rows as ExperienceSubmission[] : []
  } catch {
    return []
  }
}

function writeLocalAuditRows(rows: ExperienceSubmission[]) {
  localStorage.setItem(workorderAuditStorageKey, JSON.stringify(rows))
}

function filterExperienceRows(rows: ExperienceSubmission[]) {
  const statusHit = (item: ExperienceSubmission) => experienceStatus.value === '全部' || item.status === experienceStatus.value
  const keyword = experienceKeyword.value.trim()
  const keywordHit = (item: ExperienceSubmission) => !keyword || `${item.title}${item.deviceName}${item.faultPhenomenon}${item.submitter}${item.relatedOrder || ''}`.includes(keyword)
  return rows.filter((item) => statusHit(item) && keywordHit(item))
}

function updateLocalAuditStatus(id: string, status: ExperienceSubmission['status']) {
  const rows = readLocalAuditRows()
  const index = rows.findIndex((item) => item.id === id)
  if (index === -1) return false
  rows[index] = { ...rows[index], status }
  writeLocalAuditRows(rows)
  return true
}

async function uploadKnowledge(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  const result = await api.uploadDocument(file)
  ElMessage.success(result.message)
  knowledge.value = await api.getKnowledgeList()
}

function setActive(page: string) {
  if (adminPages.includes(page as AdminPage)) {
    active.value = page as AdminPage
  }
}

function logout() {
  localStorage.removeItem(adminPageStorageKey)
  auth.logout()
  router.push('/admin/login')
}

watch(active, (page) => {
  localStorage.setItem(adminPageStorageKey, page)
})

onMounted(async () => {
  const dashboard = await api.getDashboard()
  stats.value = dashboard.stats
  await Promise.all([
    loadOrders(),
    loadExperiences(),
    api.getUsers().then((data) => { users.value = data }),
    api.getDevices().then((data) => { devices.value = data }),
    api.getKnowledgeList().then((data) => { knowledge.value = data })
  ])
  window.addEventListener('storage', loadExperiences)
})

onUnmounted(() => {
  window.removeEventListener('storage', loadExperiences)
})
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 248px 1fr;
  background: var(--soe-canvas);
  color: var(--soe-ink);
}

.admin-sidebar {
  padding: 18px;
  border-right: 1px solid rgba(91, 140, 255, 0.22);
  background: var(--soe-sidebar-admin);
}

.site-brand {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 24px;
}

.site-brand span {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--soe-primary);
  color: var(--soe-primary-text);
  font-weight: 900;
}

.site-brand small {
  display: block;
  margin-top: 4px;
  color: var(--soe-ink-muted);
}

nav {
  display: grid;
  gap: 8px;
}

nav button {
  min-height: 42px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: transparent;
  color: var(--soe-ink-muted);
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 12px;
}

nav button.active {
  color: var(--soe-ink);
  background: rgba(91, 140, 255, 0.13);
  border-color: rgba(91, 140, 255, 0.48);
}

.admin-topbar {
  min-height: 76px;
  padding: 16px 22px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid var(--soe-line);
  background: var(--soe-topbar-admin);
  backdrop-filter: blur(14px);
}

.admin-topbar h1 {
  margin: 4px 0 0;
  font-size: 24px;
}

.admin-content {
  padding: 22px;
  display: grid;
  gap: 16px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.metric-card,
.admin-panel {
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-panel-admin);
  box-shadow: var(--soe-ring);
}

.metric-card {
  min-height: 140px;
  padding: 16px;
  display: grid;
  align-content: space-between;
}

.metric-card span,
.metric-card em,
.admin-panel p {
  color: var(--soe-ink-muted);
  font-style: normal;
  line-height: 1.7;
}

.metric-card strong {
  font-size: 34px;
}

.admin-panels {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(300px, 0.7fr);
  gap: 16px;
}

.admin-panel {
  padding: 16px;
}

.panel-head,
.filters,
.top-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.hidden-file {
  display: none;
}

.audit-detail {
  padding: 12px 18px;
  display: grid;
  gap: 8px;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.audit-detail p {
  margin: 0;
}

.audit-detail strong {
  color: var(--soe-ink);
}

@media (max-width: 1080px) {
  .admin-shell,
  .admin-panels,
  .metric-grid {
    grid-template-columns: 1fr;
  }
}
</style>
