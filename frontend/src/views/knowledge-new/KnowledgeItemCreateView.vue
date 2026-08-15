<template>
  <div class="knowledge-create-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[800px] mx-auto w-full">

        <div class="text-sm text-gray-500 flex items-center gap-2 mb-6">
          <a @click="$router.push('/user/knowledge')" class="hover:text-blue-600 cursor-pointer">AI知识库</a>
          <i class="fa-solid fa-angle-right text-[10px]"></i>
          <span class="font-bold text-gray-800">新建知识入库</span>
        </div>

        <div class="glass-panel p-8 bg-white shadow-sm border border-gray-200 rounded-xl">
          <h2 class="text-xl font-bold text-gray-800 mb-6 border-b border-gray-100 pb-4">添加知识文档</h2>

          <form class="space-y-5" @submit.prevent="handleSubmit">
            <div>
              <label class="block text-sm font-bold text-gray-700 mb-1">知识标题 <span class="text-red-500">*</span></label>
              <input
                v-model="formData.title"
                type="text"
                class="w-full border border-gray-300 rounded-lg px-4 py-2 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100 transition"
                placeholder="例如：某型号水泵轴承发热处理规范"
                required
              >
            </div>

            <div class="grid grid-cols-2 gap-4">
              <div>
                <label class="block text-sm font-bold text-gray-700 mb-1">关联设备类型</label>
                <select v-model="formData.device" class="w-full border border-gray-300 rounded-lg px-4 py-2 text-sm outline-none focus:border-blue-500 transition">
                  <option value="变压器">变压器</option>
                  <option value="水泵">水泵</option>
                  <option value="断路器">断路器</option>
                  <option value="通用">通用</option>
                </select>
              </div>
              <div>
                <label class="block text-sm font-bold text-gray-700 mb-1">所属知识空间 <span class="text-red-500">*</span></label>
                <select v-model="formData.space" class="w-full border border-gray-300 rounded-lg px-4 py-2 text-sm outline-none focus:border-blue-500 transition" required>
                  <option v-for="space in spaceOptions" :key="space.value" :value="space.value">{{ space.label }}</option>
                </select>
              </div>
            </div>

            <div>
              <label class="block text-sm font-bold text-gray-700 mb-1">上传文档 (支持 PDF, Word, 图片)</label>
              <div
                class="mt-1 flex justify-center px-6 pt-5 pb-6 border-2 border-gray-300 border-dashed rounded-lg hover:border-blue-500 hover:bg-blue-50 transition cursor-pointer"
                @click="triggerUpload"
              >
                <div class="space-y-1 text-center">
                  <i class="fa-solid fa-cloud-arrow-up text-4xl text-gray-400 mb-2"></i>
                  <div class="flex text-sm text-gray-600 justify-center">
                    <span class="relative font-medium text-blue-600 hover:text-blue-500">点击上传文件</span>
                    <p class="pl-1">或将文件拖拽至此</p>
                  </div>
                  <p class="text-xs text-gray-500">PDF, DOCX, PNG up to 50MB</p>
                  <!-- 隐藏文件输入框 -->
                  <input type="file" ref="fileInput" class="hidden" @change="handleFileChange">
                </div>
              </div>
              <div v-if="selectedFile" class="mt-2 text-sm text-blue-600 font-medium flex items-center gap-2">
                <i class="fa-solid fa-file-check"></i> 已选择文件：{{ selectedFile.name }}
              </div>
            </div>

            <div class="pt-4 flex gap-3 justify-end border-t border-gray-100 mt-6">
              <button
                type="button"
                @click="$router.back()"
                class="px-5 py-2 border border-gray-300 text-gray-700 rounded-lg text-sm font-medium hover:bg-gray-50 transition"
              >
                取消
              </button>
              <button
                type="submit"
                :disabled="submitting"
                class="px-5 py-2 bg-blue-600 text-white rounded-lg text-sm font-medium hover:bg-blue-700 transition shadow-sm disabled:opacity-60 disabled:cursor-not-allowed"
              >
                <i class="fa-solid fa-spinner fa-spin mr-1" v-if="submitting"></i>{{ submitting ? '提交中...' : '提交入库解析' }}
              </button>
            </div>
          </form>

        </div>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>

const router = useRouter()

const formData = ref({
  title: '',
  device: '通用',
  space: ''
})

const fileInput = ref<HTMLInputElement | null>(null)
const selectedFile = ref<File | null>(null)
const submitting = ref(false)
const libraries = ref<DataRow[]>([])

const FALLBACK_SPACES = [
  { value: '设备维修手册', label: '设备维修手册' },
  { value: '故障案例库', label: '故障案例库' },
  { value: '标准作业指引', label: '标准作业指引' }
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

const spaceOptions = computed(() => {
  if (libraries.value.length === 0) return FALLBACK_SPACES
  return libraries.value.map((library) => ({
    value: rowText(library, ['id'], ''),
    label: rowText(library, ['name'], '未命名知识空间')
  })).filter((item) => Boolean(item.value))
})

const triggerUpload = () => {
  fileInput.value?.click()
}

function validateDocumentFile(file: File) {
  const name = file.name.toLowerCase()
  const allowed = /\.(pdf|doc|docx|txt|png|jpe?g|webp)$/i.test(name)
  if (!allowed) return '仅支持 PDF / Word / TXT / 图片 (JPG, PNG, WEBP) 格式'
  if (file.size > 50 * 1024 * 1024) return '文件大小不能超过 50MB'
  return ''
}

const handleFileChange = (e: Event) => {
  const target = e.target as HTMLInputElement
  if (target.files && target.files.length > 0) {
    const file = target.files[0]
    const message = validateDocumentFile(file)
    if (message) {
      ElMessage.error(message)
      target.value = ''
      selectedFile.value = null
      return
    }
    selectedFile.value = file
  }
}

const handleSubmit = async () => {
  const title = formData.value.title.trim()
  if (!title) {
    ElMessage.error('请填写知识标题')
    return
  }
  if (submitting.value) return
  submitting.value = true
  try {
    const spaceValue = formData.value.space
    const libraryId = spaceOptions.value.find((item) => item.value === spaceValue) && !/手册|案例|指引/.test(spaceValue)
      ? spaceValue
      : ''
    if (selectedFile.value) {
      const form = new FormData()
      form.append('file', selectedFile.value)
      form.append('title', title)
      if (libraryId) form.append('sourceType', `LIBRARY:${libraryId}`)
      await api.uploadKnowledgeDocument(form)
    } else {
      await api.createKnowledgeItem({
        title,
        device: formData.value.device,
        type: spaceOptions.value.find((item) => item.value === spaceValue)?.label || spaceValue,
        libraryId: libraryId || undefined,
        content: ''
      })
    }
    ElMessage.success('知识已提交，正在解析入库，稍后可在知识库检索到。')
    router.push('/user/knowledge')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '提交失败，请稍后重试。')
  } finally {
    submitting.value = false
  }
}

async function loadLibraries() {
  try {
    const data = unwrap(await api.getKnowledgeLibraries() as unknown)
    libraries.value = Array.isArray(data) ? data.filter((item): item is DataRow => Boolean(item) && typeof item === 'object') : []
    if (libraries.value.length > 0) {
      formData.value.space = rowText(libraries.value[0], ['id'], '')
    }
  } catch {
    // 知识空间加载失败时使用内置分类兜底
    formData.value.space = '设备维修手册'
  }
}

onMounted(() => {
  void loadLibraries()
})
</script>

<style scoped>
.glass-panel {
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
}
</style>
