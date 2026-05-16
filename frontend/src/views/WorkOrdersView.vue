<template>
  <section class="page-section orders-page">
    <section class="data-panel order-command">
      <div>
        <div class="section-label">{{ isAdmin ? 'ADMIN ORDERS' : 'MY ORDERS' }}</div>
        <h2>{{ isAdmin ? '工单监管台' : '我的工单' }}</h2>
        <p>{{ isAdmin ? '统一查看现场工单状态、AI 诊断来源、派工进度和关闭记录。' : '从维修对话或人工录入创建工单，跟踪处理、确认和归档。' }}</p>
      </div>
      <div class="command-actions">
        <el-segmented v-model="activeStatus" :options="statusOptions" @change="loadRows" />
        <el-button type="primary" :icon="Plus" @click="createDialogOpen = true">新建工单</el-button>
      </div>
    </section>

    <div class="orders-grid">
      <section class="data-panel orders-list">
        <div class="card-header">
          <div>
            <div class="section-label">QUEUE</div>
            <h3>{{ isAdmin ? '全量工单列表' : '当前用户工单' }}</h3>
          </div>
          <el-input v-model="keyword" clearable placeholder="搜索工单号 / 设备 / 人员" class="order-search" @change="loadRows" />
        </div>

        <el-table v-loading="loading" :data="rows" stripe @row-click="openDetail">
          <el-table-column prop="code" label="工单编号" min-width="160" />
          <el-table-column prop="title" label="问题概述" min-width="210" />
          <el-table-column prop="device" label="设备" min-width="160" />
          <el-table-column prop="priority" label="优先级" width="96">
            <template #default="scope">
              <el-tag :type="priorityType(scope.row.priority)" effect="plain">{{ scope.row.priority }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="110">
            <template #default="scope">
              <el-tag :type="statusType(scope.row.status)">{{ scope.row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="submitTime" label="提交时间" min-width="150" />
          <el-table-column label="操作" width="122">
            <template #default="scope">
              <el-button link type="primary" @click.stop="openDetail(scope.row)">查看</el-button>
              <el-button v-if="isAdmin" link>派工</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <aside class="data-panel order-detail">
        <template v-if="detail">
          <div class="detail-head">
            <div>
              <div class="section-label">DETAIL</div>
              <h3>{{ detail.title }}</h3>
            </div>
            <el-tag :type="statusType(detail.status)">{{ detail.status }}</el-tag>
          </div>

          <dl class="info-list">
            <div><dt>工单编号</dt><dd>{{ detail.code }}</dd></div>
            <div><dt>设备名称</dt><dd>{{ detail.device }}</dd></div>
            <div><dt>提交人员</dt><dd>{{ detail.requester }}</dd></div>
            <div><dt>联系电话</dt><dd>{{ detail.phone }}</dd></div>
            <div><dt>处理人员</dt><dd>{{ detail.assignee }}</dd></div>
            <div><dt>诊断来源</dt><dd>{{ detail.source }}</dd></div>
          </dl>

          <div class="detail-block">
            <h4>问题描述</h4>
            <p>{{ detail.faultDesc }}</p>
          </div>

          <div class="detail-block">
            <h4>AI 诊断建议</h4>
            <p>{{ detail.aiConclusion }}</p>
            <div class="reference-list">
              <span v-for="item in detail.diagnosisSource" :key="item">{{ item }}</span>
            </div>
          </div>

          <div class="detail-block">
            <h4>处理留痕</h4>
            <div class="timeline">
              <div v-for="item in detail.timeline" :key="`${item.time}-${item.title}`" class="timeline-item">
                <span>{{ item.time }}</span>
                <strong>{{ item.title }}</strong>
                <p>{{ item.desc }}</p>
              </div>
            </div>
          </div>
        </template>
        <el-empty v-else description="请选择一条工单" />
      </aside>
    </div>

    <el-dialog v-model="createDialogOpen" title="新建工单" width="560px">
      <el-form label-position="top">
        <el-form-item label="设备名称">
          <el-input v-model="form.device" placeholder="例如 DX-2025 电机控制柜" />
        </el-form-item>
        <el-form-item label="问题描述">
          <el-input v-model="form.faultDesc" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="描述故障现象、报警码、图片结论或现场环境" />
        </el-form-item>
        <div class="form-grid compact">
          <el-form-item label="联系人">
            <el-input v-model="form.contact" />
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="form.phone" />
          </el-form-item>
        </div>
        <div class="form-grid compact">
          <el-form-item label="优先级">
            <el-select v-model="form.priority">
              <el-option label="高" value="高" />
              <el-option label="中" value="中" />
              <el-option label="低" value="低" />
            </el-select>
          </el-form-item>
          <el-form-item label="生成方式">
            <el-select v-model="form.source">
              <el-option label="人工创建" value="人工创建" />
              <el-option label="AI 生成" value="AI 生成" />
            </el-select>
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="createDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="createOrder">提交</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import type { WorkOrderDetail, WorkOrderPriority, WorkOrderRow, WorkOrderStatus } from '@/types'

const route = useRoute()
const router = useRouter()
const isAdmin = computed(() => route.path.startsWith('/admin'))
const basePath = computed(() => (isAdmin.value ? '/admin' : '/user'))
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const activeStatus = ref('全部')
const keyword = ref('')
const loading = ref(false)
const submitting = ref(false)
const createDialogOpen = ref(false)
const rows = ref<WorkOrderRow[]>([])
const detail = ref<WorkOrderDetail>()
const form = reactive({
  device: 'DX-2025 电机控制柜',
  faultDesc: '设备运行时温升异常，面板出现 E03 报警。',
  contact: '张工',
  phone: '13800001111',
  priority: '高' as WorkOrderPriority,
  source: 'AI 生成' as '人工创建' | 'AI 生成'
})

function statusType(status: WorkOrderStatus) {
  return status === '已关闭' ? 'success' : status === '待确认' ? 'warning' : 'primary'
}

function priorityType(priority: WorkOrderPriority) {
  return priority === '高' ? 'danger' : priority === '中' ? 'warning' : 'info'
}

async function loadRows() {
  loading.value = true
  try {
    rows.value = await api.getWorkOrders({ status: activeStatus.value, keyword: keyword.value })
    if (!detail.value && rows.value[0]) {
      await loadDetail(String(route.params.id || rows.value[0].id), false)
    }
  } finally {
    loading.value = false
  }
}

async function loadDetail(id: string, syncUrl = true) {
  detail.value = await api.getWorkOrderDetail(id)
  if (syncUrl && route.params.id !== id) {
    router.push(`${basePath.value}/orders/${id}`)
  }
}

function openDetail(row: WorkOrderRow) {
  loadDetail(row.id)
}

async function createOrder() {
  submitting.value = true
  try {
    const created = await api.createWorkOrder({ ...form })
    ElMessage.success(`${created.code} 已创建`)
    createDialogOpen.value = false
    await loadRows()
    await loadDetail(created.id)
  } finally {
    submitting.value = false
  }
}

watch(
  () => route.params.id,
  (id) => {
    if (typeof id === 'string') loadDetail(id, false)
  }
)

onMounted(loadRows)
</script>

<style scoped>
.orders-page {
  display: grid;
  gap: 16px;
}

.order-command {
  padding: 18px;
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
}

.order-command h2 {
  margin: 6px 0 8px;
  font-size: 24px;
}

.order-command p {
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.command-actions {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}

.orders-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(340px, 0.75fr);
  gap: 16px;
  align-items: start;
}

.orders-list,
.order-detail {
  padding: 16px;
}

.order-search {
  width: 280px;
}

.detail-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: start;
}

.detail-head h3,
.orders-list h3 {
  margin: 4px 0 0;
  font-size: 18px;
}

.info-list {
  margin: 16px 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.info-list div {
  padding: 10px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-surface-muted);
}

.info-list dt {
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.info-list dd {
  margin: 5px 0 0;
  color: var(--soe-ink);
  font-weight: 700;
}

.detail-block {
  padding: 12px 0;
  border-top: 1px solid var(--soe-line);
}

.detail-block h4 {
  margin: 0 0 8px;
}

.detail-block p {
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.reference-list {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.reference-list span {
  padding: 6px 9px;
  border: 1px solid var(--soe-line);
  border-radius: 999px;
  color: var(--soe-accent);
  background: rgba(69, 220, 180, 0.08);
  font-size: 12px;
}

.timeline {
  display: grid;
  gap: 10px;
}

.timeline-item {
  display: grid;
  grid-template-columns: 54px 1fr;
  gap: 4px 10px;
  padding: 10px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-surface-muted);
}

.timeline-item span {
  grid-row: span 2;
  color: var(--soe-accent);
  font-weight: 800;
  font-size: 12px;
}

.timeline-item p {
  margin: 0;
  color: var(--soe-ink-muted);
}

.compact {
  gap: 12px;
}

@media (max-width: 1120px) {
  .orders-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .order-command {
    align-items: stretch;
    flex-direction: column;
  }

  .command-actions,
  .order-search {
    width: 100%;
  }

  .info-list,
  .form-grid.compact {
    grid-template-columns: 1fr;
  }
}
</style>
