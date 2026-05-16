<template>
  <section class="site-shell user-site">
    <aside class="site-sidebar">
      <div class="site-brand">
        <span>维</span>
        <div>
          <strong>普通用户网页</strong>
          <small>维修人员工作站</small>
        </div>
      </div>
      <nav>
        <button v-for="item in userMenus" :key="item.id" :class="{ active: active === item.id }" @click="active = item.id">
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
        </button>
      </nav>
    </aside>

    <main class="site-main">
      <header class="site-topbar">
        <div>
          <div class="section-label">USER PORTAL</div>
          <h1>{{ pageTitle }}</h1>
        </div>
        <div class="top-actions">
          <el-button :icon="Plus" type="primary" @click="openCreate('人工创建')">新建工单</el-button>
          <el-button @click="logout">退出</el-button>
        </div>
      </header>

      <section v-if="active === 'home'" class="home-grid">
        <article class="hero-panel">
          <div class="section-label">HOME</div>
          <h2>设备维修 AI 工单系统</h2>
          <p>普通用户只保留工作台和工单管理。登录、注册、找回密码独立于管理员网页。</p>
          <el-button type="primary" @click="active = 'workspace'">进入工作台</el-button>
        </article>
        <article v-for="stat in stats" :key="stat.label" class="stat-card">
          <span>{{ stat.label }}</span>
          <strong>{{ stat.value }}</strong>
          <em>{{ stat.trend }}</em>
        </article>
      </section>

      <section v-if="active === 'workspace'" class="workspace-grid">
        <div class="tool-panel">
          <div class="tool-list">
            <button :class="{ active: workspaceTab === 'chat' }" @click="workspaceTab = 'chat'">智能对话</button>
            <button :class="{ active: workspaceTab === 'create' }" @click="workspaceTab = 'create'">新建工单</button>
            <button :class="{ active: workspaceTab === 'knowledge' }" @click="workspaceTab = 'knowledge'">AI 知识库</button>
            <button :class="{ active: workspaceTab === 'text' }" @click="workspaceTab = 'text'">初始文字</button>
            <button :class="{ active: workspaceTab === 'upload' }" @click="workspaceTab = 'upload'">上传资料</button>
          </div>
        </div>

        <div class="workspace-panel">
          <template v-if="workspaceTab === 'chat'">
            <div class="chat-history">
              <div v-for="msg in chatMessages" :key="msg.id" class="chat-bubble" :class="msg.role">
                <strong>{{ msg.role === 'user' ? '我' : 'AI 助手' }}</strong>
                <p>{{ msg.content }}</p>
              </div>
            </div>
            <div class="chat-input">
              <el-input v-model="chatInput" type="textarea" :rows="3" placeholder="描述设备名称、故障现象、报警码，可直接生成工单" />
              <div class="input-actions">
                <el-button :icon="Upload">上传图片</el-button>
                <el-button type="primary" :loading="chatting" @click="sendChat">发送</el-button>
                <el-button type="primary" plain @click="openCreate('AI 生成')">智能生成工单</el-button>
              </div>
            </div>
          </template>

          <template v-if="workspaceTab === 'create'">
            <OrderForm :loading="creating" @submit="createOrder" />
          </template>

          <template v-if="workspaceTab === 'knowledge'">
            <div class="panel-head">
              <div>
                <div class="section-label">AI KNOWLEDGE</div>
                <h2>AI 知识库</h2>
              </div>
              <el-input v-model="knowledgeKeyword" placeholder="搜索知识库" class="mini-input" @change="loadKnowledge" />
            </div>
            <div class="knowledge-list">
              <article v-for="item in knowledge" :key="item.id">
                <strong>{{ item.title }}</strong>
                <span>{{ item.device }} / {{ item.type }} / {{ item.status }}</span>
              </article>
            </div>
          </template>

          <template v-if="workspaceTab === 'text'">
            <div class="plain-card">
              <div class="section-label">INITIAL TEXT</div>
              <h2>初始文字</h2>
              <p>这里可填写设备故障的原始描述，例如设备名称、问题概述、报警码、现场环境、联系人等，然后交给 AI 生成工单。</p>
              <el-input v-model="draftText" type="textarea" :rows="8" />
            </div>
          </template>

          <template v-if="workspaceTab === 'upload'">
            <div class="plain-card">
              <div class="section-label">UPLOAD</div>
              <h2>上传图片或资料</h2>
              <el-upload drag action="#" :auto-upload="false">
                <div class="upload-title">上传图片 / 维修资料 / 结果附件</div>
                <div class="upload-tip">用于故障识别、结果记录或知识库补充</div>
              </el-upload>
            </div>
          </template>
        </div>
      </section>

      <section v-if="active === 'orders'" class="orders-grid">
        <div class="orders-table">
          <div class="panel-head">
            <div>
              <div class="section-label">ORDERS</div>
              <h2>我的工单</h2>
            </div>
            <div class="filters">
              <el-segmented v-model="status" :options="statusOptions" @change="loadOrders" />
              <el-input v-model="keyword" placeholder="日期 / 问题描述" clearable @change="loadOrders" />
            </div>
          </div>
          <el-table :data="orders" stripe @row-click="selectOrder">
            <el-table-column prop="code" label="工单编号" min-width="160" />
            <el-table-column prop="problemDesc" label="问题描述" min-width="240" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope"><el-tag :type="statusType(scope.row.status)">{{ scope.row.status }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="130">
              <template #default="scope">
                <el-button link type="primary" @click.stop="selectOrder(scope.row)">查看</el-button>
                <el-button link :disabled="scope.row.status === '已关闭'">撤单</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <OrderDetail v-if="detail" :detail="detail" />
      </section>
    </main>

    <el-dialog v-model="createOpen" title="新建工单" width="620px">
      <OrderForm :loading="creating" :source="createSource" @submit="createOrder" />
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, defineComponent, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Upload } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import { userMenus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { CreateWorkOrderRequest, DashboardStat, KnowledgeRow, WorkOrderDetail, WorkOrderRow, WorkOrderSource, WorkOrderStatus } from '@/types'

const router = useRouter()
const auth = useAuthStore()
const active = ref('workspace')
const workspaceTab = ref('chat')
const status = ref('全部')
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const keyword = ref('')
const orders = ref<WorkOrderRow[]>([])
const detail = ref<WorkOrderDetail>()
const stats = ref<DashboardStat[]>([])
const knowledge = ref<KnowledgeRow[]>([])
const knowledgeKeyword = ref('')
const chatInput = ref('DX-2025 控制柜运行 2 小时后出现 E03 报警，温度升高。')
const draftText = ref('设备名称：DX-2025 电机控制柜\n问题描述：温升异常，报警 E03\n联系人：张工')
const chatting = ref(false)
const creating = ref(false)
const createOpen = ref(false)
const createSource = ref<WorkOrderSource>('人工创建')
let messageId = 1
const chatMessages = ref([
  { id: messageId++, role: 'assistant', content: '请描述设备名称、问题现象、报警码和现场图片。我可以帮你生成工单。' }
])

const pageTitle = computed(() => ({ home: '首页', workspace: '工作台', orders: '工单管理' }[active.value]))

function statusType(value: WorkOrderStatus) {
  return value === '已关闭' ? 'success' : value === '待确认' ? 'warning' : 'primary'
}

function openCreate(source: WorkOrderSource) {
  createSource.value = source
  createOpen.value = true
}

async function loadOrders() {
  orders.value = await api.getWorkOrders({ status: status.value, keyword: keyword.value })
  if (!detail.value && orders.value[0]) detail.value = await api.getWorkOrderDetail(orders.value[0].id)
}

async function loadKnowledge() {
  knowledge.value = await api.getKnowledgeList({ keyword: knowledgeKeyword.value })
}

async function selectOrder(row: WorkOrderRow) {
  detail.value = await api.getWorkOrderDetail(row.id)
}

async function sendChat() {
  if (!chatInput.value.trim()) return
  const message = chatInput.value
  chatMessages.value.push({ id: messageId++, role: 'user', content: message })
  chatting.value = true
  try {
    const result = await api.chat({ message })
    chatMessages.value.push({ id: messageId++, role: 'assistant', content: `${result.reply}\n参考：${result.references.join('、')}` })
  } finally {
    chatting.value = false
  }
}

async function createOrder(data: CreateWorkOrderRequest) {
  creating.value = true
  try {
    const created = await api.createWorkOrder({ ...data, source: data.source || createSource.value })
    ElMessage.success(`${created.code} 已创建`)
    createOpen.value = false
    active.value = 'orders'
    await loadOrders()
    detail.value = created
  } finally {
    creating.value = false
  }
}

function logout() {
  auth.logout()
  router.push('/user/login')
}

const OrderForm = defineComponent({
  props: { loading: Boolean, source: { type: String, default: '人工创建' } },
  emits: ['submit'],
  setup(props, { emit }) {
    const form = reactive<CreateWorkOrderRequest>({
      deviceName: 'DX-2025 电机控制柜',
      problemDesc: '运行后温升异常，报警 E03。',
      contact: '张工',
      contactPhone: '13800001111',
      contactEmail: 'zhang@example.com',
      priority: '高',
      source: props.source as WorkOrderSource
    })
    return () => h('div', { class: 'order-form' }, [
      h('div', { class: 'form-grid' }, [
        h('label', ['设备名称', h('input', { value: form.deviceName, onInput: (e: Event) => { form.deviceName = (e.target as HTMLInputElement).value } })]),
        h('label', ['优先级', h('select', { value: form.priority, onChange: (e: Event) => { form.priority = (e.target as HTMLSelectElement).value as CreateWorkOrderRequest['priority'] } }, [
          h('option', { value: '高' }, '高'),
          h('option', { value: '中' }, '中'),
          h('option', { value: '低' }, '低')
        ])])
      ]),
      h('label', ['问题描述', h('textarea', { value: form.problemDesc, rows: 4, onInput: (e: Event) => { form.problemDesc = (e.target as HTMLTextAreaElement).value } })]),
      h('div', { class: 'form-grid' }, [
        h('label', ['联系电话', h('input', { value: form.contactPhone, onInput: (e: Event) => { form.contactPhone = (e.target as HTMLInputElement).value } })]),
        h('label', ['邮箱', h('input', { value: form.contactEmail, onInput: (e: Event) => { form.contactEmail = (e.target as HTMLInputElement).value } })])
      ]),
      h('label', ['联系人', h('input', { value: form.contact, onInput: (e: Event) => { form.contact = (e.target as HTMLInputElement).value } })]),
      h('button', { class: 'native-primary', disabled: props.loading, onClick: () => emit('submit', form) }, props.loading ? '提交中...' : '提交工单')
    ])
  }
})

const OrderDetail = defineComponent({
  props: { detail: { type: Object, required: true } },
  setup(props) {
    return () => {
      const item = props.detail as WorkOrderDetail
      return h('aside', { class: 'order-detail' }, [
        h('div', { class: 'panel-head' }, [h('div', [h('div', { class: 'section-label' }, 'DETAIL'), h('h2', item.title)]), h('span', { class: 'detail-status' }, item.status)]),
        h('div', { class: 'info-grid' }, [
          ['设备名称', item.deviceName], ['问题描述', item.problemDesc], ['创建时间', item.submitTime], ['工单状态', item.status],
          ['记录', item.record], ['联系电话/邮箱', `${item.contactPhone} / ${item.contactEmail}`], ['完成时间', item.finishTime || '未完成']
        ].map(([label, value]) => h('div', [h('span', label), h('strong', value)]))),
        h('div', { class: 'detail-section' }, [h('h3', '基本信息下面'), h('p', `故障路径：${item.faultPath}`), h('p', `故障现象：${item.faultPhenomenon}`), h('p', `AI 生成故障原因：${item.aiFaultCause}`), h('p', `人工编辑原因：${item.manualFaultCause}`), h('p', `诊断来源：${item.diagnosisSource}`)]),
        h('div', { class: 'detail-section' }, [h('h3', '再往下画面'), h('p', `追加信息：${item.replaceMaterials}`), h('p', `结果图片 / 附件：${item.resultImages.join('、') || '可上传'}`)])
      ])
    }
  }
})

onMounted(async () => {
  const dashboard = await api.getDashboard()
  stats.value = dashboard.stats
  await Promise.all([loadOrders(), loadKnowledge()])
})
</script>

<style scoped>
.site-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 248px 1fr;
  background: #0d1117;
  color: var(--soe-ink);
}

.site-sidebar {
  padding: 18px;
  border-right: 1px solid var(--soe-line);
  background: #101820;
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
  background: var(--soe-accent);
  color: #071018;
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

nav button,
.tool-list button {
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

nav button.active,
.tool-list button.active {
  color: var(--soe-ink);
  background: rgba(69, 220, 180, 0.1);
  border-color: rgba(69, 220, 180, 0.4);
}

.site-main {
  min-width: 0;
}

.site-topbar {
  min-height: 76px;
  padding: 16px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--soe-line);
  background: rgba(13, 17, 23, 0.82);
  position: sticky;
  top: 0;
  z-index: 5;
}

.site-topbar h1 {
  margin: 4px 0 0;
  font-size: 24px;
}

.top-actions,
.input-actions,
.filters,
.panel-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.home-grid,
.workspace-grid,
.orders-grid {
  padding: 22px;
}

.home-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.hero-panel,
.stat-card,
.tool-panel,
.workspace-panel,
.orders-table,
.order-detail {
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: linear-gradient(180deg, rgba(23, 34, 45, 0.96), rgba(16, 24, 33, 0.94));
  box-shadow: var(--soe-ring);
}

.hero-panel {
  grid-column: span 2;
  padding: 22px;
}

.hero-panel h2 {
  margin: 8px 0;
  font-size: 32px;
}

.hero-panel p {
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.stat-card {
  min-height: 150px;
  padding: 16px;
  display: grid;
  align-content: space-between;
}

.stat-card span,
.stat-card em {
  color: var(--soe-ink-muted);
  font-style: normal;
}

.stat-card strong {
  font-size: 34px;
}

.workspace-grid {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 14px;
}

.tool-panel,
.workspace-panel,
.orders-table,
.order-detail {
  padding: 16px;
}

.tool-list {
  display: grid;
  gap: 8px;
}

.chat-history {
  min-height: 340px;
  display: grid;
  align-content: start;
  gap: 12px;
  margin-bottom: 14px;
}

.chat-bubble {
  max-width: 760px;
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.045);
}

.chat-bubble.user {
  justify-self: end;
  background: rgba(69, 220, 180, 0.08);
}

.chat-bubble p,
.plain-card p,
.detail-section p {
  color: var(--soe-ink-muted);
  line-height: 1.7;
  white-space: pre-line;
}

.mini-input {
  width: 260px;
}

.knowledge-list {
  display: grid;
  gap: 10px;
}

.knowledge-list article {
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
}

.knowledge-list span {
  display: block;
  margin-top: 6px;
  color: var(--soe-ink-muted);
}

.orders-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(360px, 0.75fr);
  gap: 14px;
}

.orders-table .panel-head {
  justify-content: space-between;
  margin-bottom: 14px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.info-grid div {
  padding: 10px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.04);
}

.info-grid span {
  display: block;
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.info-grid strong {
  display: block;
  margin-top: 6px;
}

.detail-status {
  color: var(--soe-accent);
  font-weight: 900;
}

.detail-section {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--soe-line);
}

.order-form {
  display: grid;
  gap: 12px;
}

.order-form label {
  display: grid;
  gap: 6px;
  color: var(--soe-ink-muted);
  font-weight: 800;
}

.order-form input,
.order-form textarea,
.order-form select {
  width: 100%;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: rgba(7, 12, 18, 0.7);
  color: var(--soe-ink);
  padding: 10px;
}

.native-primary {
  min-height: 42px;
  border: 0;
  border-radius: 8px;
  background: var(--soe-primary);
  color: #071018;
  font-weight: 900;
  cursor: pointer;
}

@media (max-width: 1120px) {
  .site-shell,
  .workspace-grid,
  .orders-grid {
    grid-template-columns: 1fr;
  }

  .site-sidebar {
    position: static;
  }
}

@media (max-width: 760px) {
  .home-grid,
  .info-grid {
    grid-template-columns: 1fr;
  }

  .hero-panel {
    grid-column: auto;
  }
}
</style>
