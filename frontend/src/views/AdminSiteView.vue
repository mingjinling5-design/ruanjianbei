<template>
  <section class="admin-shell">
    <nav class="admin-topnav">
      <div class="site-brand">
        <span>管</span>
        <div>
          <strong>智能设备检修系统</strong>
          <small>管理员端</small>
        </div>
      </div>
      <div class="admin-menu">
        <button v-for="item in adminMenus" :key="item.id" :class="{ active: active === item.id }" @click="setActive(item.id)">
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
        </button>
      </div>
      <div class="admin-user">
        <ThemeSwitch />
        <span class="app-avatar">管</span>
        <div>
          <strong>{{ adminUserName }}</strong>
          <small>平台治理中心</small>
        </div>
        <el-button @click="logout">退出</el-button>
      </div>
    </nav>

    <main class="admin-main">
      <header class="admin-commandbar">
        <div>
          <div class="section-label">ADMIN SITE</div>
          <h1>{{ pageTitle }}</h1>
          <p>根据后台实时数据汇总审核、工单、知识库和设备状态。</p>
        </div>
        <div class="quick-admin-links">
          <button @click="setActive('experienceAudit')"><span>待审核</span><strong>{{ experiences.length }}</strong></button>
          <button @click="setActive('orders')"><span>工单</span><strong>{{ orders.length }}</strong></button>
          <button @click="setActive('knowledge')"><span>知识</span><strong>{{ knowledge.length }}</strong></button>
          <button @click="setActive('devices')"><span>设备</span><strong>{{ devices.length }}</strong></button>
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
          <el-table :data="orders" stripe @row-click="viewOrderDetail">
            <el-table-column prop="code" label="工单编号" min-width="160" />
            <el-table-column prop="deviceName" label="设备名称" min-width="160" />
            <el-table-column prop="problemDesc" label="问题描述" min-width="260" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope">
                <el-tag :type="statusType(scope.row.status)">{{ scope.row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" :loading="detailLoading" @click.stop="viewOrderDetail(scope.row)">查看</el-button>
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
          <div class="panel-head">
            <div><div class="section-label">DEVICES</div><h2>设备台账</h2></div>
            <el-button type="primary" @click="openDeviceCreate">新增设备</el-button>
          </div>
          <el-table :data="devices" stripe @row-click="viewDeviceDetail">
            <el-table-column prop="code" label="设备编号" min-width="150" />
            <el-table-column prop="name" label="设备名称" min-width="180" />
            <el-table-column prop="model" label="规格型号" min-width="130" />
            <el-table-column prop="type" label="类型" min-width="130" />
            <el-table-column prop="area" label="所属区域" min-width="160" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope">
                <el-tag :type="deviceStatusType(scope.row.status)">{{ scope.row.status || '未登记' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="level" label="检修等级" width="110" />
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" @click.stop="viewDeviceDetail(scope.row)">查看</el-button>
                <el-button link type="primary" @click.stop="openDeviceEdit(scope.row)">编辑</el-button>
              </template>
            </el-table-column>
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

    <el-dialog v-model="detailDialogOpen" title="工单详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading" class="admin-order-detail">
        <div class="detail-hero">
          <div v-if="selectedOrder">
            <div class="section-label">ORDER DETAIL</div>
            <h2>{{ selectedOrder.title }}</h2>
            <span>{{ selectedOrder.code }} · {{ selectedOrder.submitTime }}</span>
          </div>
          <el-tag v-if="selectedOrder" :type="statusType(selectedOrder.status)" effect="dark">{{ selectedOrder.status }}</el-tag>
        </div>

        <template v-if="selectedOrder">
        <div class="detail-meta">
          <div><span>设备名称</span><strong>{{ selectedOrder.deviceName }}</strong></div>
          <div><span>优先级</span><strong>{{ selectedOrder.priority }}</strong></div>
          <div><span>来源</span><strong>{{ selectedOrder.source }}</strong></div>
          <div><span>诊断来源</span><strong>{{ selectedOrder.diagnosisSource }}</strong></div>
          <div><span>联系人</span><strong>{{ selectedOrder.contact }}</strong></div>
          <div><span>联系电话</span><strong>{{ selectedOrder.contactPhone }}</strong></div>
        </div>

        <div class="detail-block">
          <h3>故障描述</h3>
          <p>{{ selectedOrder.problemDesc }}</p>
          <p>{{ selectedOrder.faultPhenomenon }}</p>
        </div>

        <div class="detail-block">
          <h3>诊断与处理</h3>
          <p><strong>AI 判断：</strong>{{ selectedOrder.aiFaultCause }}</p>
          <p><strong>人工复核：</strong>{{ selectedOrder.manualFaultCause }}</p>
          <p><strong>处理记录：</strong>{{ selectedOrder.record }}</p>
          <p><strong>更换材料：</strong>{{ selectedOrder.replaceMaterials }}</p>
        </div>

        <div class="detail-block">
          <h3>流转记录</h3>
          <el-timeline>
            <el-timeline-item
              v-for="item in selectedOrder.timeline"
              :key="`${item.time}-${item.title}`"
              :timestamp="item.time"
            >
              <strong>{{ item.title }}</strong>
              <p>{{ item.desc }}</p>
            </el-timeline-item>
          </el-timeline>
        </div>
        </template>
        <el-empty v-else description="请选择一条工单" />
      </div>
    </el-dialog>

    <el-dialog v-model="deviceDetailDialogOpen" title="设备详情" width="820px" destroy-on-close>
      <div class="admin-device-detail">
        <div class="detail-hero">
          <div v-if="selectedDevice">
            <div class="section-label">DEVICE DETAIL</div>
            <h2>{{ selectedDevice.name || selectedDevice.model }}</h2>
            <span>{{ selectedDevice.code || selectedDevice.id }} · {{ selectedDevice.location || selectedDevice.area || '未登记位置' }}</span>
          </div>
          <el-tag v-if="selectedDevice" :type="deviceStatusType(selectedDevice.status)" effect="dark">{{ selectedDevice.status || '未登记' }}</el-tag>
        </div>

        <template v-if="selectedDevice">
          <div class="device-detail-layout">
            <div class="device-health-panel">
              <span>健康评分</span>
              <strong>{{ selectedDevice.health || 0 }}</strong>
              <el-progress :percentage="selectedDevice.health || 0" :stroke-width="10" :show-text="false" />
              <em>风险等级：{{ selectedDevice.risk || '未评估' }}</em>
            </div>
            <div class="detail-meta">
              <div><span>设备编号</span><strong>{{ selectedDevice.code || selectedDevice.id }}</strong></div>
              <div><span>规格型号</span><strong>{{ selectedDevice.model }}</strong></div>
              <div><span>设备类型</span><strong>{{ selectedDevice.type }}</strong></div>
              <div><span>检修等级</span><strong>{{ selectedDevice.level || '未登记' }}</strong></div>
              <div><span>使用部门</span><strong>{{ selectedDevice.dept || '未登记' }}</strong></div>
              <div><span>责任人</span><strong>{{ selectedDevice.owner || '未登记' }}</strong></div>
              <div><span>制造商</span><strong>{{ selectedDevice.manufacturer || '未登记' }}</strong></div>
              <div><span>出厂编号</span><strong>{{ selectedDevice.serialNo || '未登记' }}</strong></div>
            </div>
          </div>

          <div class="detail-block">
            <h3>运维信息</h3>
            <p><strong>安装日期：</strong>{{ selectedDevice.installDate || '未登记' }}</p>
            <p><strong>最近检修：</strong>{{ selectedDevice.lastRepair || '未登记' }}</p>
            <p><strong>下次保养：</strong>{{ selectedDevice.nextMaintenance || '未登记' }}</p>
            <p><strong>修改时间：</strong>{{ selectedDevice.updatedAt || '未登记' }}</p>
            <p><strong>保养计划：</strong>{{ selectedDevice.maintenancePlan || '暂无保养计划' }}</p>
          </div>

          <div class="detail-block">
            <h3>设备说明</h3>
            <p>{{ selectedDevice.description || '暂无设备说明。' }}</p>
          </div>

          <div class="detail-block">
            <h3>资料与履历</h3>
            <div class="document-list">
              <span v-for="doc in selectedDevice.documents" :key="doc">{{ doc }}</span>
              <span v-if="!selectedDevice.documents?.length">暂无附件资料</span>
            </div>
            <el-timeline class="device-timeline">
              <el-timeline-item
                v-for="item in selectedDevice.lifecycle"
                :key="`${item.time}-${item.title}`"
                :timestamp="item.time"
              >
                <strong>{{ item.title }}</strong>
                <p>{{ item.desc }}</p>
              </el-timeline-item>
            </el-timeline>
          </div>
        </template>
        <el-empty v-else description="请选择一条设备记录" />
      </div>
    </el-dialog>

    <el-dialog v-model="deviceEditDialogOpen" :title="deviceEditMode === 'create' ? '新增设备' : '编辑设备'" width="760px" destroy-on-close>
      <el-form class="device-edit-form" label-position="top" @submit.prevent>
        <div class="device-edit-grid">
          <el-form-item label="设备编号">
            <el-input v-model="deviceEditForm.code" placeholder="设备编号" />
          </el-form-item>
          <el-form-item label="设备名称">
            <el-input v-model="deviceEditForm.name" placeholder="设备名称" />
          </el-form-item>
          <el-form-item label="规格型号">
            <el-input v-model="deviceEditForm.model" placeholder="规格型号" />
          </el-form-item>
          <el-form-item label="设备类型">
            <el-input v-model="deviceEditForm.type" placeholder="设备类型" />
          </el-form-item>
          <el-form-item label="所属区域">
            <el-input v-model="deviceEditForm.area" placeholder="所属区域" />
          </el-form-item>
          <el-form-item label="使用部门">
            <el-input v-model="deviceEditForm.dept" placeholder="使用部门" />
          </el-form-item>
          <el-form-item label="运行状态">
            <el-select v-model="deviceEditForm.status" class="w-full" placeholder="运行状态">
              <el-option label="运行中" value="运行中" />
              <el-option label="检修中" value="检修中" />
              <el-option label="异常" value="异常" />
              <el-option label="停用" value="停用" />
            </el-select>
          </el-form-item>
          <el-form-item label="检修等级">
            <el-input v-model="deviceEditForm.level" placeholder="检修等级" />
          </el-form-item>
          <el-form-item label="责任人">
            <el-input v-model="deviceEditForm.owner" placeholder="责任人" />
          </el-form-item>
          <el-form-item label="下次保养">
            <el-date-picker v-model="deviceEditForm.nextMaintenance" class="w-full" type="date" value-format="YYYY-MM-DD" placeholder="下次保养" />
          </el-form-item>
        </div>
        <el-form-item label="保养计划">
          <el-input v-model="deviceEditForm.maintenancePlan" type="textarea" :rows="3" placeholder="填写保养计划" />
        </el-form-item>
        <el-form-item label="设备说明">
          <el-input v-model="deviceEditForm.description" type="textarea" :rows="3" placeholder="填写设备说明" />
        </el-form-item>
        <div class="edit-time-note">保存时会自动写入系统当前时间：{{ currentSystemTime }}</div>
        <div class="dialog-actions">
          <el-button @click="deviceEditDialogOpen = false">取消</el-button>
          <el-button type="primary" :loading="deviceEditSaving" @click="saveDeviceEdit">{{ deviceEditMode === 'create' ? '提交新增' : '保存修改' }}</el-button>
        </div>
      </el-form>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import ThemeSwitch from '@/components/ui/ThemeSwitch.vue'
import { adminMenus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { DashboardStat, DeviceRow, ExperienceSubmission, KnowledgeRow, UserRow, WorkOrderDetail, WorkOrderRow, WorkOrderStatus } from '@/types'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const adminPageStorageKey = 'aifix:admin:active-page'
const adminPages = ['overview', 'orders', 'experienceAudit', 'users', 'devices', 'knowledge'] as const
type AdminPage = typeof adminPages[number]
const adminRouteByPage: Record<AdminPage, string> = {
  overview: '/admin/overview',
  orders: '/admin/orders',
  experienceAudit: '/admin/audit',
  users: '/admin/users',
  devices: '/admin/devices',
  knowledge: '/admin/knowledge'
}
const active = computed<AdminPage>(() => {
  const page = String(route.meta.adminPage || 'overview')
  return adminPages.includes(page as AdminPage) ? page as AdminPage : 'overview'
})
const adminUserName = computed(() => {
  const raw = localStorage.getItem('username') || ''
  return raw && raw !== 'admin' ? raw : '系统管理员'
})
const status = ref('全部')
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const keyword = ref('')
const stats = ref<DashboardStat[]>([])
const orders = ref<WorkOrderRow[]>([])
const selectedOrder = ref<WorkOrderDetail>()
const detailDialogOpen = ref(false)
const detailLoading = ref(false)
const experiences = ref<ExperienceSubmission[]>([])
const users = ref<UserRow[]>([])
const devices = ref<DeviceRow[]>([])
const selectedDevice = ref<DeviceRow>()
const deviceDetailDialogOpen = ref(false)
const deviceEditDialogOpen = ref(false)
const deviceEditSaving = ref(false)
const deviceEditMode = ref<'create' | 'edit'>('edit')
const deviceEditForm = ref<Partial<DeviceRow>>({})
const knowledge = ref<KnowledgeRow[]>([])
const fileInput = ref<HTMLInputElement>()
const experienceStatus = ref('全部')
const experienceStatusOptions = ['全部', '待审核', '已通过', '已驳回']
const experienceKeyword = ref('')
const currentSystemTime = ref(formatSystemTime())
let systemTimeTimer: number | undefined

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

async function viewOrderDetail(row: WorkOrderRow) {
  detailDialogOpen.value = true
  detailLoading.value = true
  try {
    selectedOrder.value = await api.getWorkOrderDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

function statusType(value: WorkOrderStatus) {
  if (value === '处理中') return 'warning'
  if (value === '待确认') return 'primary'
  return 'success'
}

function deviceStatusType(value?: string) {
  if (!value) return 'info'
  if (value.includes('检修') || value.includes('停用')) return 'warning'
  if (value.includes('异常')) return 'danger'
  if (value.includes('运行') || value.includes('启用')) return 'success'
  return 'info'
}

function viewDeviceDetail(row: DeviceRow) {
  selectedDevice.value = row
  deviceDetailDialogOpen.value = true
}

function formatSystemTime(date = new Date()) {
  const pad = (value: number) => String(value).padStart(2, '0')
  return [
    date.getFullYear(),
    pad(date.getMonth() + 1),
    pad(date.getDate())
  ].join('-') + ` ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function refreshSystemTime() {
  currentSystemTime.value = formatSystemTime()
}

async function loadDevices() {
  devices.value = await api.getDevices()
}

function openDeviceCreate() {
  refreshSystemTime()
  deviceEditMode.value = 'create'
  deviceEditForm.value = {
    code: `DEV-${Date.now().toString().slice(-6)}`,
    name: '',
    model: '',
    type: '',
    area: '',
    status: '运行中',
    level: 'A',
    dept: '',
    description: ''
  }
  deviceEditDialogOpen.value = true
}

function openDeviceEdit(row: DeviceRow) {
  refreshSystemTime()
  deviceEditMode.value = 'edit'
  deviceEditForm.value = { ...row }
  deviceEditDialogOpen.value = true
}

async function saveDeviceEdit() {
  if (deviceEditMode.value === 'edit' && !deviceEditForm.value.id) return
  const updatedAt = formatSystemTime()
  currentSystemTime.value = updatedAt
  const payload: DeviceRow = {
    ...(deviceEditForm.value as DeviceRow),
    updatedAt
  }
  deviceEditSaving.value = true
  try {
    const saved = deviceEditMode.value === 'create'
      ? await api.createDevice(payload as unknown as Record<string, unknown>)
      : await api.updateDevice(payload.id, payload as unknown as Record<string, unknown>)
    await loadDevices()
    if (selectedDevice.value?.id === saved.id || deviceEditMode.value === 'create') {
      selectedDevice.value = devices.value.find((item) => item.id === saved.id) || saved
    }
    deviceEditDialogOpen.value = false
    ElMessage.success(deviceEditMode.value === 'create' ? '设备已新增，员工端设备台账会同步显示' : '设备信息已更新')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '设备保存失败，请稍后重试')
  } finally {
    deviceEditSaving.value = false
  }
}

async function loadExperiences() {
  experiences.value = await api.getExperienceSubmissions({ status: experienceStatus.value, keyword: experienceKeyword.value })
}

async function approveExperience(id: string) {
  await api.approveExperience(id)
  ElMessage.success('审核通过，已纳入知识库')
  await Promise.all([loadExperiences(), api.getKnowledgeList().then((data) => { knowledge.value = data })])
}

async function rejectExperience(id: string) {
  await api.rejectExperience(id)
  ElMessage.warning('已驳回该经验')
  await loadExperiences()
}

async function uploadKnowledge(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  const form = new FormData()
  form.append('title', file.name.replace(/\.[^.]+$/, ''))
  form.append('sourceType', 'ADMIN_UPLOAD')
  form.append('file', file)
  await api.uploadKnowledgeDocument(form)
  ElMessage.success('资料已上传，进入审核流程')
  knowledge.value = await api.getKnowledgeList()
}

async function loadOverview() {
  const data = await api.getAdminOverview() as Record<string, unknown>
  stats.value = [
    { label: '普通用户', value: String(data.users ?? 0), trend: '真实账号数量' },
    { label: '设备台账', value: String(data.devices ?? 0), trend: '真实设备数量' },
    { label: '知识文档', value: String(data.knowledge ?? 0), trend: '含待审核资料' },
    { label: '待审核', value: String(data.pendingAudit ?? 0), trend: '员工提交待处理' }
  ]
}

function setActive(page: string) {
  if (adminPages.includes(page as AdminPage)) {
    localStorage.setItem(adminPageStorageKey, page)
    router.push(adminRouteByPage[page as AdminPage])
  }
}

function logout() {
  localStorage.removeItem(adminPageStorageKey)
  auth.logout()
  router.push('/admin/login')
}

onMounted(async () => {
  refreshSystemTime()
  systemTimeTimer = window.setInterval(refreshSystemTime, 1000)
  await Promise.all([
    loadOverview(),
    loadOrders(),
    loadExperiences(),
    api.getUsers().then((data) => { users.value = data }),
    loadDevices(),
    api.getKnowledgeList().then((data) => { knowledge.value = data })
  ])
})

onBeforeUnmount(() => {
  if (systemTimeTimer) {
    window.clearInterval(systemTimeTimer)
  }
})
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f0f2f5;
  color: #0f172a;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Microsoft YaHei", sans-serif;
}

.admin-topnav {
  min-height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 0 24px;
  background: #16428c;
  color: #fff;
  box-shadow: 0 8px 22px rgba(22, 66, 140, 0.18);
  position: relative;
  z-index: 10;
}

.site-brand {
  display: flex;
  gap: 12px;
  align-items: center;
  min-width: max-content;
}

.site-brand span {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-weight: 900;
}

.site-brand strong,
.site-brand small,
.admin-user strong,
.admin-user small {
  display: block;
}

.site-brand strong {
  font-size: 20px;
}

.site-brand small {
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
}

.admin-menu,
.admin-user {
  display: flex;
  align-items: center;
}

.admin-menu {
  flex: 1;
  justify-content: center;
  gap: 4px;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.admin-menu::-webkit-scrollbar {
  display: none;
}

.admin-menu button {
  min-height: 36px;
  border: 0;
  border-bottom: 2px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: rgba(255, 255, 255, 0.88);
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  font-weight: 800;
  white-space: nowrap;
}

.admin-menu button:hover,
.admin-menu button.active {
  color: #fff;
  background: rgba(255, 255, 255, 0.16);
  border-bottom-color: #fff;
}

.admin-user {
  gap: 10px;
  min-width: max-content;
  padding-left: 12px;
  border-left: 1px solid rgba(255, 255, 255, 0.2);
}

.admin-user .app-avatar {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-size: 14px;
  font-weight: 900;
}

.admin-user small {
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
}

.admin-user :deep(.el-button) {
  border-color: rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}

.admin-main {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px;
}

.admin-commandbar {
  min-height: 112px;
  margin-bottom: 16px;
  padding: 16px;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.admin-commandbar h1 {
  margin: 4px 0 0;
  font-size: 24px;
  color: #0f172a;
}

.admin-commandbar p {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 13px;
}

.quick-admin-links {
  min-width: min(520px, 50%);
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.quick-admin-links button {
  min-height: 64px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
  color: #0f172a;
  padding: 8px 10px;
  text-align: left;
}

.quick-admin-links span,
.quick-admin-links strong {
  display: block;
}

.quick-admin-links span {
  color: #64748b;
  font-size: 11px;
  font-weight: 900;
}

.quick-admin-links strong {
  margin-top: 4px;
  font-size: 20px;
}

.admin-content {
  padding: 0;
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
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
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
  color: #64748b;
  font-style: normal;
  line-height: 1.7;
}

.metric-card strong {
  font-size: 34px;
  color: #0f172a;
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
  color: #64748b;
  line-height: 1.7;
}

.audit-detail p {
  margin: 0;
}

.audit-detail strong {
  color: #0f172a;
}

.admin-order-detail,
.admin-device-detail {
  display: grid;
  gap: 18px;
  color: #0f172a;
}

.detail-hero {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e5e7eb;
}

.detail-hero h2 {
  margin: 6px 0;
  font-size: 22px;
  line-height: 1.35;
}

.detail-hero span,
.detail-meta span,
.detail-block p {
  color: #64748b;
}

.detail-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.detail-meta div {
  min-height: 72px;
  display: grid;
  align-content: center;
  gap: 6px;
  padding: 12px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #eff6ff;
}

.detail-meta strong {
  font-size: 15px;
}

.detail-block {
  display: grid;
  gap: 8px;
}

.detail-block h3 {
  margin: 0;
  font-size: 16px;
}

.detail-block p {
  margin: 0;
  line-height: 1.75;
}

.detail-block strong {
  color: #0f172a;
}

.device-detail-layout {
  display: grid;
  grid-template-columns: minmax(180px, 0.46fr) minmax(0, 1fr);
  gap: 12px;
  align-items: stretch;
}

.device-health-panel {
  min-height: 180px;
  display: grid;
  align-content: center;
  gap: 12px;
  padding: 16px;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #f8fafc;
}

.device-health-panel span,
.device-health-panel em {
  color: #64748b;
  font-size: 12px;
  font-style: normal;
}

.device-health-panel strong {
  font-size: 42px;
  line-height: 1;
  color: #16428c;
}

.document-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.document-list span {
  border: 1px solid #dbeafe;
  border-radius: 999px;
  background: #eff6ff;
  color: #16428c;
  padding: 5px 10px;
  font-size: 12px;
  font-weight: 700;
}

.device-timeline {
  margin-top: 10px;
}

.device-edit-form {
  display: grid;
  gap: 12px;
}

.device-edit-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 12px;
}

.edit-time-note {
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #eff6ff;
  color: #16428c;
  padding: 10px 12px;
  font-size: 12px;
  font-weight: 700;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 1080px) {
  .admin-panels,
  .metric-grid,
  .quick-admin-links {
    grid-template-columns: 1fr;
  }

  .admin-topnav {
    min-height: 56px;
    height: auto;
    flex-wrap: wrap;
    padding: 12px;
  }

  .admin-menu {
    order: 3;
    width: 100%;
    justify-content: flex-start;
  }

  .admin-commandbar {
    flex-direction: column;
  }

  .quick-admin-links {
    width: 100%;
    min-width: 0;
  }

  .device-detail-layout {
    grid-template-columns: 1fr;
  }

  .device-edit-grid {
    grid-template-columns: 1fr;
  }
}
</style>
