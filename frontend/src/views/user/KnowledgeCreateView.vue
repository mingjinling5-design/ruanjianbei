<template>
  <section class="knowledge-create-page">
    <nav class="create-topbar">
      <div class="brand">
        <span>检</span>
        <div>
          <strong>智能设备检修系统</strong>
          <small>{{ pageTitle }}</small>
        </div>
      </div>
      <div class="topbar-actions">
        <el-button @click="goBack">返回知识库</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">提交</el-button>
      </div>
    </nav>

    <main class="create-main">
      <section class="intro-panel">
        <span class="section-label">KNOWLEDGE FLOW</span>
        <h1>{{ pageTitle }}</h1>
        <p>{{ introText }}</p>
        <div class="flow-steps">
          <article v-for="step in flowSteps" :key="step.title">
            <b>{{ step.index }}</b>
            <div>
              <strong>{{ step.title }}</strong>
              <small>{{ step.desc }}</small>
            </div>
          </article>
        </div>
      </section>

      <section class="form-panel">
        <el-alert
          v-if="loadError"
          class="form-alert"
          type="error"
          :title="loadError"
          show-icon
          :closable="false"
        />

        <el-skeleton v-if="loading" :rows="6" animated />

        <el-form v-else label-position="top" class="create-form" @submit.prevent="submitForm">
          <template v-if="createMode === 'item'">
            <div class="form-grid">
              <el-form-item label="知识标题">
                <el-input v-model.trim="itemForm.title" maxlength="80" show-word-limit placeholder="例如：DX-2025 E03 温升异常处理步骤" />
              </el-form-item>
              <el-form-item label="归属知识库">
                <el-select v-model="itemForm.libraryId" placeholder="选择知识库" filterable>
                  <el-option v-for="library in libraries" :key="library.id" :label="library.name" :value="library.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="关联设备">
                <el-select v-model="itemForm.device" placeholder="选择或输入设备型号" filterable allow-create default-first-option>
                  <el-option v-for="device in deviceOptions" :key="device.value" :label="device.label" :value="device.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="知识类型">
                <el-select v-model="itemForm.type" placeholder="选择类型">
                  <el-option label="案例" value="案例" />
                  <el-option label="SOP" value="SOP" />
                  <el-option label="PDF" value="PDF" />
                  <el-option label="DOCX" value="DOCX" />
                </el-select>
              </el-form-item>
            </div>
            <el-form-item label="来源说明">
              <el-input v-model.trim="itemForm.source" maxlength="60" placeholder="例如：现场工单 WO-20260516-001 / 班组经验复盘" />
            </el-form-item>
            <el-form-item label="摘要">
              <el-input v-model.trim="itemForm.summary" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="说明适用场景、故障现象和结论。" />
            </el-form-item>
            <el-form-item label="正文内容">
              <el-input v-model.trim="itemForm.content" type="textarea" :rows="8" maxlength="3000" show-word-limit placeholder="填写排查步骤、安全提醒、处理记录和复核结果。" />
            </el-form-item>
          </template>

          <template v-else>
            <div class="form-grid">
              <el-form-item label="知识库名称">
                <el-input v-model.trim="libraryForm.name" maxlength="40" show-word-limit placeholder="例如：高压泵站专项库" />
              </el-form-item>
              <el-form-item label="分类">
                <el-select v-model="libraryForm.category" placeholder="选择分类" filterable allow-create>
                  <el-option label="文档" value="文档" />
                  <el-option label="案例" value="案例" />
                  <el-option label="规程" value="规程" />
                  <el-option label="设备专题" value="设备专题" />
                </el-select>
              </el-form-item>
              <el-form-item label="负责人">
                <el-input v-model.trim="libraryForm.owner" maxlength="30" placeholder="例如：设备管理部" />
              </el-form-item>
              <el-form-item label="可见范围">
                <el-radio-group v-model="libraryForm.visibility">
                  <el-radio-button label="班组可见" />
                  <el-radio-button label="全员可见" />
                </el-radio-group>
              </el-form-item>
            </div>
            <el-form-item label="说明">
              <el-input v-model.trim="libraryForm.description" type="textarea" :rows="6" maxlength="600" show-word-limit placeholder="说明该知识库覆盖的设备、资料类型和审核要求。" />
            </el-form-item>
          </template>

          <div class="form-footer">
            <el-button @click="goBack">取消</el-button>
            <el-button native-type="submit" type="primary" :loading="submitting">提交并进入流程</el-button>
          </div>
        </el-form>
      </section>
    </main>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import type { DeviceRow } from '@/types'

type CreateMode = 'item' | 'library'
type KnowledgeLibrary = {
  id: string
  name: string
  category?: string
  description?: string
  itemCount?: number
}

const RECENT_KNOWLEDGE_STORAGE_KEY = 'aifix-created-knowledge-items'
const route = useRoute()
const router = useRouter()
const createMode = computed<CreateMode>(() => String(route.meta.createType || 'item') === 'library' ? 'library' : 'item')
const loading = ref(false)
const submitting = ref(false)
const loadError = ref('')
const libraries = ref<KnowledgeLibrary[]>([])
const devices = ref<DeviceRow[]>([])

const itemForm = reactive({
  title: '',
  libraryId: '',
  device: '',
  type: '案例',
  source: '',
  summary: '',
  content: ''
})

const libraryForm = reactive({
  name: '',
  category: '设备专题',
  owner: '设备管理部',
  visibility: '全员可见',
  description: ''
})

const pageTitle = computed(() => createMode.value === 'library' ? '创建知识库' : '创建知识条目')
const introText = computed(() => createMode.value === 'library'
  ? '为某类设备、故障或标准作业建立可持续维护的资料空间，后续条目可继续归档到该知识库。'
  : '将现场工单、班组经验或检修步骤沉淀为结构化知识，提交后进入审核和入库流程。')

const flowSteps = computed(() => [
  { index: '01', title: '录入', desc: createMode.value === 'library' ? '填写知识库边界和负责人' : '填写标题、设备、类型和正文' },
  { index: '02', title: '提交', desc: '写入接口或 Mock 数据层' },
  { index: '03', title: '复核', desc: '管理员审核后进入正式知识库' }
])

const deviceOptions = computed(() => devices.value.map((device) => ({
  label: `${device.name || device.model} / ${device.type || '未分类'}`,
  value: device.model || device.name || device.id
})))

onMounted(() => {
  loadOptions()
})

async function loadOptions() {
  loading.value = true
  loadError.value = ''
  try {
    const [libraryRows, deviceRows] = await Promise.all([
      api.getKnowledgeLibraries(),
      api.getDevices()
    ])
    libraries.value = normalizeLibraries(libraryRows)
    devices.value = Array.isArray(deviceRows) ? deviceRows : []
    if (!itemForm.libraryId && libraries.value.length) itemForm.libraryId = libraries.value[0].id
    if (!itemForm.device && deviceOptions.value.length) itemForm.device = deviceOptions.value[0].value
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '初始化创建页面失败'
  } finally {
    loading.value = false
  }
}

function normalizeLibraries(value: unknown): KnowledgeLibrary[] {
  if (!Array.isArray(value)) return []
  return value.map((item) => {
    const row = item as Record<string, unknown>
    return {
      id: String(row.id || row.libraryId || ''),
      name: String(row.name || row.title || '未命名知识库'),
      category: row.category ? String(row.category) : undefined,
      description: row.description ? String(row.description) : undefined,
      itemCount: Number(row.itemCount || 0)
    }
  }).filter((item) => item.id)
}

function validateForm() {
  if (createMode.value === 'library') {
    if (!libraryForm.name) return '请输入知识库名称'
    if (!libraryForm.category) return '请选择知识库分类'
    if (!libraryForm.description) return '请输入知识库说明'
    return ''
  }
  if (!itemForm.title) return '请输入知识标题'
  if (!itemForm.libraryId) return '请选择归属知识库'
  if (!itemForm.device) return '请选择或输入关联设备'
  if (!itemForm.summary) return '请输入知识摘要'
  if (!itemForm.content) return '请输入正文内容'
  return ''
}

async function submitForm() {
  const message = validateForm()
  if (message) {
    ElMessage.warning(message)
    return
  }
  submitting.value = true
  try {
    if (createMode.value === 'library') {
      const created = await api.createKnowledgeLibrary({ ...libraryForm })
      const row = created as { id?: string; category?: string }
      ElMessage.success('知识库已创建')
      router.push({ path: '/user/knowledge-category', query: { id: row.category || '全部' } })
      return
    }
    const created = await api.createKnowledgeItem({ ...itemForm })
    const row = created as { id?: string }
    rememberCreatedKnowledge({
      id: row.id || `local-${Date.now()}`,
      title: itemForm.title,
      device: itemForm.device,
      type: itemForm.type,
      status: '待审核',
      source: itemForm.source || '本地创建'
    })
    ElMessage.success('知识条目已提交审核')
    router.push(row.id ? { path: '/user/knowledge-detail', query: { id: row.id } } : '/user/knowledge')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '提交失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.push('/user/knowledge')
}

function rememberCreatedKnowledge(row: Record<string, unknown>) {
  try {
    const current = JSON.parse(localStorage.getItem(RECENT_KNOWLEDGE_STORAGE_KEY) || '[]')
    const rows = Array.isArray(current) ? current.filter((item) => item && typeof item === 'object') : []
    const next = [row, ...rows.filter((item) => String((item as Record<string, unknown>).id) !== String(row.id))].slice(0, 20)
    localStorage.setItem(RECENT_KNOWLEDGE_STORAGE_KEY, JSON.stringify(next))
  } catch {
    localStorage.setItem(RECENT_KNOWLEDGE_STORAGE_KEY, JSON.stringify([row]))
  }
}
</script>

<style scoped>
.knowledge-create-page {
  min-height: 100vh;
  background: #f3f6fb;
  color: #0f172a;
}

.create-topbar {
  min-height: 60px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 24px;
  background: #16428c;
  color: #fff;
}

.brand,
.topbar-actions,
.flow-steps article,
.form-footer {
  display: flex;
  align-items: center;
}

.brand {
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
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.74);
}

.topbar-actions,
.form-footer {
  gap: 8px;
}

.create-main {
  width: min(1180px, calc(100% - 32px));
  margin: 24px auto;
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.intro-panel,
.form-panel {
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 14px 34px rgba(15, 23, 42, 0.08);
}

.intro-panel {
  display: grid;
  gap: 14px;
  padding: 22px;
}

.section-label {
  color: #16428c;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.intro-panel h1 {
  margin: 0;
  font-size: 30px;
  line-height: 1.15;
}

.intro-panel p,
.flow-steps small {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

.flow-steps {
  display: grid;
  gap: 10px;
  margin-top: 6px;
}

.flow-steps article {
  gap: 10px;
  padding: 12px;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #eff6ff;
}

.flow-steps b {
  color: #16428c;
  font-size: 13px;
}

.flow-steps strong,
.flow-steps small {
  display: block;
}

.form-panel {
  padding: 22px;
}

.form-alert {
  margin-bottom: 14px;
  border-radius: 8px;
}

.create-form {
  display: grid;
  gap: 4px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 14px;
}

.form-footer {
  justify-content: flex-end;
  margin-top: 8px;
}

.form-panel :deep(.el-input__wrapper),
.form-panel :deep(.el-textarea__inner) {
  border-radius: 8px;
}

.form-panel :deep(.el-form-item__label) {
  color: #334155;
  font-weight: 800;
}

@media (max-width: 880px) {
  .create-topbar {
    align-items: stretch;
    flex-direction: column;
  }

  .topbar-actions :deep(.el-button) {
    flex: 1;
  }

  .create-main,
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
