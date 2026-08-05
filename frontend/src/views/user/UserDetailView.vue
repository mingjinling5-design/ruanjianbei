<template>
  <section class="detail-page">
    <nav class="detail-topbar">
      <div class="brand">
        <span>检</span>
        <div>
          <strong>智能设备检修系统</strong>
          <small>{{ pageTitle }}</small>
        </div>
      </div>
      <div class="detail-actions">
        <el-button @click="goBack">返回</el-button>
        <el-button type="primary" :loading="loading" @click="loadData">刷新</el-button>
      </div>
    </nav>

    <main class="detail-main">
      <el-alert
        v-if="error"
        class="detail-alert"
        type="error"
        :title="error"
        show-icon
        :closable="false"
      />

      <el-skeleton v-if="loading" :rows="8" animated />

      <el-empty v-else-if="!hasContent" description="暂无可展示的数据">
        <el-button type="primary" @click="goBack">返回工作台</el-button>
      </el-empty>

      <section v-else-if="detailKind === 'workorder'" class="detail-card">
        <div class="hero-row">
          <div>
            <span class="section-label">工单</span>
            <h1>{{ workOrder.title || workOrder.problemDesc || '工单详情' }}</h1>
            <p>{{ workOrder.code || workOrder.id }} / {{ workOrder.deviceName || '未关联设备' }}</p>
          </div>
          <el-tag size="large" :type="statusType(workOrder.status)">{{ workOrder.status || '未设置' }}</el-tag>
        </div>

        <div class="info-grid">
          <article><span>优先级</span><strong>{{ workOrder.priority || '--' }}</strong></article>
          <article><span>来源</span><strong>{{ workOrder.source || '--' }}</strong></article>
          <article><span>提交时间</span><strong>{{ workOrder.submitTime || '--' }}</strong></article>
          <article><span>联系人</span><strong>{{ workOrder.contact || '--' }}</strong></article>
        </div>

        <div class="detail-block">
          <h2>故障现象</h2>
          <p>{{ workOrder.faultPhenomenon || workOrder.problemDesc || '未填写故障现象。' }}</p>
        </div>
        <div class="detail-block">
          <h2>智能判断</h2>
          <p>{{ workOrder.aiFaultCause || '暂无 智能判断。' }}</p>
        </div>
        <div class="detail-block">
          <h2>人工处理记录</h2>
          <p>{{ workOrder.manualFaultCause || workOrder.record || '暂无处理记录。' }}</p>
        </div>

        <el-timeline v-if="workOrder.timeline?.length" class="detail-timeline">
          <el-timeline-item v-for="item in workOrder.timeline" :key="`${item.time}-${item.title}`" :timestamp="item.time">
            <strong>{{ item.title }}</strong>
            <p>{{ item.desc }}</p>
          </el-timeline-item>
        </el-timeline>

        <div class="footer-actions">
          <el-button type="primary" @click="quoteToWorkbench">带入工作台对话</el-button>
          <el-button :disabled="workOrder.status === '已关闭'" @click="closeWorkOrder">标记闭环</el-button>
        </div>
      </section>

      <section v-else-if="detailKind === 'device'" class="detail-card">
        <div class="hero-row">
          <div>
            <span class="section-label">设备</span>
            <h1>{{ device.name || device.model || '设备详情' }}</h1>
            <p>{{ device.code || device.id }} / {{ device.area || '未登记区域' }}</p>
          </div>
          <el-progress type="dashboard" :percentage="device.health ?? 0" :color="healthColor" />
        </div>

        <div class="info-grid">
          <article><span>型号</span><strong>{{ device.model || '--' }}</strong></article>
          <article><span>类型</span><strong>{{ device.type || '--' }}</strong></article>
          <article><span>状态</span><strong>{{ device.status || '--' }}</strong></article>
          <article><span>下次保养</span><strong>{{ device.nextMaintenance || '--' }}</strong></article>
        </div>

        <div class="detail-block">
          <h2>设备说明</h2>
          <p>{{ device.description || '暂无设备说明。' }}</p>
        </div>
        <div class="detail-block">
          <h2>保养计划</h2>
          <p>{{ device.maintenancePlan || '暂无保养计划。' }}</p>
        </div>

        <div v-if="device.documents?.length" class="document-list">
          <span v-for="doc in device.documents" :key="doc">{{ doc }}</span>
        </div>

        <el-timeline v-if="device.lifecycle?.length" class="detail-timeline">
          <el-timeline-item v-for="item in device.lifecycle" :key="`${item.time}-${item.title}`" :timestamp="item.time">
            <strong>{{ item.title }}</strong>
            <p>{{ item.desc }}</p>
          </el-timeline-item>
        </el-timeline>
      </section>

      <section v-else-if="detailKind === 'knowledge'" class="detail-card">
        <div class="hero-row">
          <div>
            <span class="section-label">知识管理</span>
            <h1>{{ knowledge.title || '知识详情' }}</h1>
            <p>{{ knowledge.device || knowledge.source || '知识库' }} / {{ knowledge.type || '文档' }}</p>
          </div>
          <el-tag size="large">{{ knowledge.status || '待确认' }}</el-tag>
        </div>

        <div class="info-grid">
          <article><span>文档编号</span><strong>{{ knowledge.id || '--' }}</strong></article>
          <article><span>分类</span><strong>{{ knowledge.type || '--' }}</strong></article>
          <article><span>关联设备</span><strong>{{ knowledge.device || '--' }}</strong></article>
          <article><span>状态</span><strong>{{ knowledge.status || '--' }}</strong></article>
        </div>

        <div class="detail-block">
          <h2>内容预览</h2>
          <p>{{ knowledge.content || knowledge.summary || knowledge.description || '该知识条目暂无可内联预览的正文，可打开原文或回到知识库继续检索。' }}</p>
        </div>

        <div class="footer-actions">
          <el-button type="primary" @click="openKnowledgeFile">打开原文</el-button>
          <el-button @click="router.push('/user/knowledge')">返回知识库</el-button>
        </div>
      </section>

      <section v-else-if="detailKind === 'category'" class="detail-card">
        <div class="hero-row">
          <div>
            <span class="section-label">知识分类</span>
            <h1>知识分类浏览</h1>
            <p>按类型、设备和关键词筛选当前知识库数据。</p>
          </div>
          <el-input v-model="categoryKeyword" class="category-search" placeholder="搜索标题 / 设备 / 类型" clearable />
        </div>

        <el-segmented v-model="categoryFilter" :options="categoryOptions" />
        <el-table :data="filteredKnowledge" stripe empty-text="该分类暂无知识条目">
          <el-table-column prop="title" label="标题" min-width="220" />
          <el-table-column prop="device" label="设备" min-width="150" />
          <el-table-column prop="type" label="类型" width="120" />
          <el-table-column prop="status" label="状态" width="120" />
          <el-table-column label="操作" width="120">
            <template #default="scope">
              <el-button link type="primary" @click="openKnowledge(scope.row.id)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section v-else class="detail-card">
        <div class="hero-row">
          <div>
            <span class="section-label">附件</span>
            <h1>{{ attachment.name || attachment.fileName || attachment.originalName || '附件详情' }}</h1>
            <p>{{ attachment.contentType || attachment.type || '未知类型' }}</p>
          </div>
          <el-tag size="large">{{ formatSize(attachment.size || attachment.fileSize) }}</el-tag>
        </div>

        <div class="info-grid">
          <article><span>附件编号</span><strong>{{ attachment.id || id || '--' }}</strong></article>
          <article><span>文件类型</span><strong>{{ attachment.contentType || attachment.type || '--' }}</strong></article>
          <article><span>文件大小</span><strong>{{ formatSize(attachment.size || attachment.fileSize) }}</strong></article>
          <article><span>上传时间</span><strong>{{ attachment.createdAt || attachment.uploadTime || '--' }}</strong></article>
        </div>

        <div class="footer-actions">
          <el-button type="danger" @click="deleteAttachment">删除附件记录</el-button>
          <el-button @click="goBack">返回</el-button>
        </div>
      </section>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import { requestConfirm as confirmAction } from '@/services/confirmDialog'
import { normalizeWorkOrderRow } from '@/services/workOrderStatus'
import type { DeviceRow, KnowledgeRow, WorkOrderDetail, WorkOrderStatus } from '@/types'

type DetailKind = 'workorder' | 'device' | 'knowledge' | 'category' | 'attachment'

const route = useRoute()
const router = useRouter()
const detailKind = computed<DetailKind>(() => String(route.meta.detailType || 'workorder') as DetailKind)
const id = computed(() => String(route.query.id || route.query.documentId || ''))
const loading = ref(false)
const error = ref('')
const workOrder = ref<Partial<WorkOrderDetail>>({})
const device = ref<Partial<DeviceRow>>({})
const knowledge = ref<Record<string, unknown> & Partial<KnowledgeRow>>({})
const attachment = ref<Record<string, unknown>>({})
const categoryRows = ref<KnowledgeRow[]>([])
const categoryKeyword = ref('')
const categoryFilter = ref('全部')

const pageTitle = computed(() => ({
  workorder: '工单详情',
  device: '设备详情',
  knowledge: '知识详情',
  category: '知识分类',
  attachment: '附件详情'
}[detailKind.value]))

const hasContent = computed(() => {
  if (detailKind.value === 'category') return categoryRows.value.length > 0
  const target = detailKind.value === 'workorder'
    ? workOrder.value
    : detailKind.value === 'device'
      ? device.value
      : detailKind.value === 'knowledge'
        ? knowledge.value
        : attachment.value
  return Object.keys(target).length > 0
})

const healthColor = computed(() => {
  const value = Number(device.value.health || 0)
  if (value < 60) return '#dc2626'
  if (value < 75) return '#f59e0b'
  return '#16a34a'
})

const categoryOptions = computed(() => {
  const types = Array.from(new Set(categoryRows.value.map((item) => item.type || '未分类')))
  return ['全部', ...types]
})

const filteredKnowledge = computed(() => {
  const keyword = categoryKeyword.value.trim()
  return categoryRows.value.filter((item) => {
    const hitCategory = categoryFilter.value === '全部' || item.type === categoryFilter.value
    const hitKeyword = !keyword || `${item.title}${item.device}${item.type}${item.status}`.includes(keyword)
    return hitCategory && hitKeyword
  })
})

watch(() => route.fullPath, () => loadData())

onMounted(() => {
  loadData()
})

async function loadData() {
  loading.value = true
  error.value = ''
  try {
    if (detailKind.value === 'workorder') {
      if (!id.value) throw new Error('缺少工单 ID')
      workOrder.value = normalizeWorkOrderRow(await api.getWorkOrderDetail(id.value) as any)
    } else if (detailKind.value === 'device') {
      if (!id.value) throw new Error('缺少设备 ID')
      device.value = await api.getDeviceDetail(id.value)
    } else if (detailKind.value === 'knowledge') {
      if (!id.value) throw new Error('缺少知识 ID')
      knowledge.value = await api.getKnowledgeDetail(id.value) as Record<string, unknown> & Partial<KnowledgeRow>
    } else if (detailKind.value === 'category') {
      categoryRows.value = await api.getKnowledgeList({ reviewStatus: 'APPROVED' })
      categoryFilter.value = String(route.query.id || '全部')
      if (!categoryOptions.value.includes(categoryFilter.value)) categoryFilter.value = '全部'
    } else {
      if (!id.value) throw new Error('缺少附件编号')
      attachment.value = await api.getAttachmentDetail(id.value) as Record<string, unknown>
    }
  } catch (err) {
    error.value = err instanceof Error ? err.message : '数据加载失败'
  } finally {
    loading.value = false
  }
}

function statusType(value?: WorkOrderStatus | string) {
  if (value === '处理中') return 'warning'
  if (value === '待确认') return 'primary'
  if (value === '已关闭') return 'success'
  return 'info'
}

function goBack() {
  const fallback = detailKind.value === 'category' || detailKind.value === 'knowledge'
    ? '/user/knowledge'
    : detailKind.value === 'device'
      ? '/user/devices'
      : '/user/tasks'
  if (window.history.length > 1) router.back()
  else router.push(fallback)
}

function quoteToWorkbench() {
  const text = `请基于工单 ${workOrder.value.code || workOrder.value.id} 分析：${workOrder.value.problemDesc || workOrder.value.faultPhenomenon || workOrder.value.title || ''}`
  localStorage.setItem('workbench-chat-draft', text)
  router.push('/user/workbench')
}

async function closeWorkOrder() {
  if (!id.value) return
  try {
    await api.closeWorkOrder(id.value, { record: '管理员或检修人员在详情页标记闭环' })
    ElMessage.success('工单已标记闭环')
    await loadData()
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '工单闭环失败')
  }
}

function openKnowledgeFile() {
  if (!id.value) return
  window.open(api.getKnowledgeDocumentFileUrl(id.value), '_blank')
}

function openKnowledge(rowId: string) {
  router.push({ path: '/user/knowledge-detail', query: { id: rowId } })
}

function formatSize(value: unknown) {
  const size = Number(value || 0)
  if (!Number.isFinite(size) || size <= 0) return '--'
  if (size >= 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  return `${Math.max(1, Math.round(size / 1024))} KB`
}

async function deleteAttachment() {
  if (!id.value) return
  const confirmed = await confirmAction('确认删除该附件记录？', {
    title: '删除附件记录',
    hint: '删除后员工端将无法继续查看该附件记录，请确认当前附件已不再需要。',
    confirmLabel: '删除附件'
  })
  if (!confirmed) return
  try {
    await api.deleteAttachment(id.value)
    ElMessage.success('附件记录已删除')
    router.push('/user/workbench')
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '附件删除失败')
  }
}
</script>

<style scoped>
.detail-page {
  min-height: 100vh;
  background: #f3f6fb;
  color: #0f172a;
}

.detail-topbar {
  min-height: 60px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 24px;
  background: #16428c;
  color: #fff;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand > span {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.16);
  font-weight: 900;
}

.brand strong,
.brand small {
  display: block;
}

.brand small {
  color: rgba(255, 255, 255, 0.74);
  margin-top: 2px;
}

.detail-actions {
  display: flex;
  gap: 8px;
}

.detail-main {
  width: min(1120px, calc(100% - 32px));
  margin: 24px auto;
  display: grid;
  gap: 16px;
}

.detail-card {
  display: grid;
  gap: 18px;
  padding: 22px;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 14px 34px rgba(15, 23, 42, 0.08);
}

.hero-row {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  align-items: flex-start;
  border-bottom: 1px solid #e5e7eb;
  padding-bottom: 18px;
}

.section-label {
  color: #16428c;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.hero-row h1 {
  margin: 8px 0;
  font-size: clamp(24px, 4vw, 36px);
  line-height: 1.15;
  text-wrap: balance;
}

.hero-row p,
.detail-block p,
.detail-timeline p {
  margin: 0;
  color: #64748b;
  line-height: 1.75;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.info-grid article {
  min-height: 76px;
  display: grid;
  align-content: center;
  gap: 6px;
  padding: 12px;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #eff6ff;
}

.info-grid span {
  color: #64748b;
  font-size: 12px;
}

.info-grid strong {
  word-break: break-word;
}

.detail-block {
  display: grid;
  gap: 8px;
}

.detail-block h2 {
  margin: 0;
  font-size: 17px;
}

.document-list,
.footer-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.document-list span {
  border: 1px solid #dbeafe;
  border-radius: 999px;
  background: #eff6ff;
  color: #16428c;
  padding: 6px 10px;
  font-size: 12px;
  font-weight: 700;
}

.category-search {
  width: min(360px, 100%);
}

.detail-alert {
  border-radius: 8px;
}

@media (max-width: 820px) {
  .detail-topbar,
  .hero-row {
    flex-direction: column;
  }

  .detail-actions {
    width: 100%;
  }

  .detail-actions :deep(.el-button) {
    flex: 1;
  }

  .info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
