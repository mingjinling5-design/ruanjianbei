<template>
  <div class="knowledge-create-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />
    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[840px] mx-auto w-full">
        <nav class="text-sm text-gray-500 flex items-center gap-2 mb-6" aria-label="面包屑">
          <button type="button" class="hover:text-blue-600" @click="router.push({ name: 'UserKnowledge' })">AI知识库</button>
          <i class="fa-solid fa-angle-right text-[10px]"></i>
          <span class="font-bold text-gray-800">新建知识条目</span>
        </nav>

        <section class="rounded-2xl border border-gray-200 bg-white p-6 shadow-sm md:p-8">
          <div class="border-b border-gray-100 pb-4">
            <div class="text-xs font-bold tracking-[.16em] text-blue-500">KNOWLEDGE ITEM</div>
            <h1 class="mt-2 text-xl font-extrabold text-gray-900">添加知识条目</h1>
            <p class="mt-1 text-sm text-gray-500">上传原文或直接录入正文，提交后先进入审核，再参与智能检索。</p>
          </div>

          <form class="mt-6 space-y-5" @submit.prevent="handleSubmit">
            <label class="block">
              <span class="mb-1 block text-sm font-bold text-gray-700">知识标题 <span class="text-red-500">*</span></span>
              <input v-model.trim="formData.title" required maxlength="180" type="text" class="field" placeholder="例如：某型号水泵轴承发热处理规范">
            </label>

            <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
              <label class="block">
                <span class="mb-1 block text-sm font-bold text-gray-700">关联设备类型</span>
                <select v-model="formData.device" class="field">
                  <option v-for="item in deviceTypes" :key="item" :value="item">{{ item }}</option>
                </select>
              </label>
              <label class="block">
                <span class="mb-1 block text-sm font-bold text-gray-700">所属知识空间 <span class="text-red-500">*</span></span>
                <select v-model="formData.space" required class="field">
                  <option v-for="space in spaceOptions" :key="space.value" :value="space.value">{{ space.label }}</option>
                </select>
              </label>
            </div>

            <div>
              <div class="mb-1 flex items-center justify-between gap-3">
                <label class="text-sm font-bold text-gray-700">上传文档</label>
                <span class="text-xs text-gray-400">PDF / Word / TXT / 图片，最大 50MB</span>
              </div>
              <button type="button" class="upload-box" @click="triggerUpload">
                <i class="fa-solid fa-cloud-arrow-up text-3xl text-gray-400"></i>
                <span class="mt-2 text-sm font-semibold text-blue-600">点击上传文件</span>
                <span class="text-xs text-gray-400">也可以直接填写下面的知识正文</span>
              </button>
              <input ref="fileInput" type="file" class="hidden" accept=".pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.md,.png,.jpg,.jpeg,.webp" @change="handleFileChange">
              <div v-if="selectedFile" class="mt-2 flex items-center gap-2 text-sm font-medium text-blue-600">
                <i class="fa-solid fa-file-check"></i>已选择：{{ selectedFile.name }}
                <button type="button" class="text-xs text-gray-400 hover:text-red-500" @click="clearFile">移除</button>
              </div>
            </div>

            <label v-if="!selectedFile" class="block">
              <span class="mb-1 block text-sm font-bold text-gray-700">知识正文 <span class="text-red-500">*</span></span>
              <textarea v-model.trim="formData.content" rows="8" class="field resize-y" placeholder="填写故障现象、判断依据、处理步骤和安全注意事项，内容越完整，检索定位越准确。"></textarea>
              <span class="mt-1 block text-xs text-gray-400">正文会以待审核文本文档保存，不会因为刷新页面丢失。</span>
            </label>

            <div v-if="error" class="rounded-xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-600" role="alert">{{ error }}</div>
            <div v-if="success" class="rounded-xl border border-green-100 bg-green-50 px-4 py-3 text-sm text-green-700" role="status">{{ success }}</div>

            <div class="flex flex-wrap justify-end gap-3 border-t border-gray-100 pt-5">
              <button type="button" class="secondary-button" @click="router.back()">取消</button>
              <button type="submit" class="primary-button" :disabled="submitting || !formData.title || !formData.space || (!selectedFile && !formData.content)">
                <i v-if="submitting" class="fa-solid fa-spinner fa-spin mr-1"></i>{{ submitting ? '提交中…' : '提交入库审核' }}
              </button>
            </div>
          </form>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>
const router = useRouter()
const route = useRoute()
const formData = reactive({ title: '', device: '通用', space: '', content: '' })
const deviceTypes = ['变压器', '水泵', '断路器', '电缆', '通用']
const fileInput = ref<HTMLInputElement | null>(null)
const selectedFile = ref<File | null>(null)
const submitting = ref(false)
const loading = ref(true)
const libraries = ref<DataRow[]>([])
const error = ref('')
const success = ref('')
const fallbackSpaces = [
  { value: '手册', label: '设备维修手册' },
  { value: '案例', label: '故障案例库' },
  { value: 'SOP', label: '标准作业指引' }
]

function unwrap(value: unknown): unknown {
  if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data
  return value
}
function rowText(row: DataRow | null | undefined, keys: string[], fallback = ''): string {
  if (!row) return fallback
  for (const key of keys) {
    const value = row[key]
    if (value !== undefined && value !== null && String(value).trim()) return String(value)
  }
  return fallback
}
const spaceOptions = computed(() => libraries.value.length
  ? libraries.value.map((library) => ({ value: rowText(library, ['id']), label: rowText(library, ['name'], '未命名空间') })).filter((item) => item.value)
  : fallbackSpaces)

function triggerUpload() { fileInput.value?.click() }
function clearFile() {
  selectedFile.value = null
  if (fileInput.value) fileInput.value.value = ''
}
function validateFile(file: File) {
  if (!/\.(pdf|doc|docx|xls|xlsx|ppt|pptx|txt|csv|md|png|jpe?g|webp)$/i.test(file.name)) return '仅支持 PDF、Word、Excel、PowerPoint、TXT/CSV/MD 和图片格式。'
  if (file.size > 50 * 1024 * 1024) return '文件大小不能超过 50MB。'
  return ''
}
function handleFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const reason = validateFile(file)
  if (reason) {
    ElMessage.error(reason)
    clearFile()
    return
  }
  selectedFile.value = file
  formData.content = ''
}
async function handleSubmit() {
  if (submitting.value) return
  const title = formData.title.trim()
  const content = formData.content.trim()
  if (!title || !formData.space || (!selectedFile.value && !content)) {
    error.value = '请填写标题、知识空间，并上传文件或填写正文。'
    return
  }
  submitting.value = true
  error.value = ''
  success.value = ''
  try {
    const libraryId = /^\d+$/.test(formData.space) ? formData.space : ''
    if (selectedFile.value) {
      const payload = new FormData()
      payload.append('file', selectedFile.value)
      payload.append('title', title)
      if (libraryId) payload.append('sourceType', `LIBRARY:${libraryId}`)
      await api.uploadKnowledgeDocument(payload)
    } else {
      await api.createKnowledgeItem({
        title,
        content,
        deviceType: formData.device,
        libraryId: libraryId || undefined,
        knowledgeType: spaceOptions.value.find((item) => item.value === formData.space)?.label || formData.space
      })
    }
    success.value = '知识条目已提交，审核通过并完成解析后即可检索。'
    ElMessage.success('知识条目提交成功')
    formData.title = ''
    formData.content = ''
    clearFile()
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '提交失败，请稍后重试。'
  } finally {
    submitting.value = false
  }
}
async function loadLibraries() {
  loading.value = true
  try {
    const data = unwrap(await api.getKnowledgeLibraries())
    libraries.value = Array.isArray(data) ? data.filter((item): item is DataRow => Boolean(item) && typeof item === 'object') : []
    const requested = String(route.query.libraryId || '')
    formData.space = libraries.value.some((item) => rowText(item, ['id']) === requested)
      ? requested
      : spaceOptions.value[0]?.value || ''
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '知识空间加载失败。'
    formData.space = fallbackSpaces[0].value
  } finally {
    loading.value = false
  }
}
onMounted(() => { void loadLibraries() })
</script>

<style scoped>
.field { width: 100%; border: 1px solid #dbe2ea; border-radius: 10px; background: #fff; padding: 10px 13px; color: #1f2937; font-size: 13px; outline: none; transition: border-color .15s, box-shadow .15s; }
.field:focus { border-color: #3b82f6; box-shadow: 0 0 0 3px rgba(59,130,246,.12); }
.upload-box { display: flex; width: 100%; flex-direction: column; align-items: center; justify-content: center; border: 2px dashed #dbe2ea; border-radius: 12px; padding: 24px; transition: border-color .15s, background .15s; }
.upload-box:hover { border-color: #60a5fa; background: #eff6ff; }
.primary-button, .secondary-button { border-radius: 9px; padding: 9px 15px; font-size: 13px; font-weight: 600; transition: all .15s; }
.primary-button { background: #2563eb; color: #fff; box-shadow: 0 4px 10px rgba(37,99,235,.18); }
.primary-button:hover:not(:disabled) { background: #1d4ed8; }
.primary-button:disabled { cursor: not-allowed; opacity: .55; }
.secondary-button { border: 1px solid #dbe2ea; color: #475569; background: #fff; }
.secondary-button:hover { border-color: #93c5fd; color: #2563eb; }
</style>
