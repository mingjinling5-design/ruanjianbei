<template>
  <div class="knowledge-library-create-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />
    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[1180px] mx-auto w-full space-y-5">
        <nav class="text-sm text-gray-500 flex items-center gap-2" aria-label="面包屑">
          <button type="button" class="hover:text-blue-600" @click="router.push({ name: 'UserKnowledge' })">AI知识库</button>
          <i class="fa-solid fa-angle-right text-[10px]"></i>
          <span class="font-bold text-gray-800">创建知识空间</span>
        </nav>

        <section class="grid grid-cols-1 lg:grid-cols-12 gap-5">
          <aside class="lg:col-span-4 rounded-2xl border border-blue-100 bg-white p-5 shadow-sm">
            <div class="flex items-start justify-between gap-4">
              <div>
                <div class="text-xs font-bold tracking-[.16em] text-blue-500">KNOWLEDGE SPACE</div>
                <h1 class="mt-2 text-2xl font-extrabold text-gray-900">创建知识空间</h1>
                <p class="mt-2 text-sm leading-6 text-gray-500">按设备或场景划分检索范围，后续文档会挂载到这里。</p>
              </div>
              <div class="rounded-xl bg-blue-50 px-3 py-2 text-right">
                <div class="text-[11px] text-blue-500">已有空间</div>
                <div class="mt-1 text-xl font-extrabold text-blue-700">{{ libraries.length }}</div>
              </div>
            </div>
            <div class="mt-6 space-y-3">
              <div v-for="library in libraries" :key="String(library.id)" class="rounded-xl border border-gray-100 bg-gray-50/70 p-3">
                <div class="flex items-center justify-between gap-3">
                  <div class="min-w-0 flex items-center gap-2">
                    <i class="fa-solid fa-folder text-blue-500"></i>
                    <span class="truncate text-sm font-bold text-gray-800">{{ rowText(library, ['name'], '未命名空间') }}</span>
                  </div>
                  <span class="shrink-0 rounded-full bg-white px-2 py-1 text-[10px] text-gray-500">{{ Number(library.itemCount || 0) }} 条</span>
                </div>
                <div class="mt-2 text-xs text-gray-400">{{ rowText(library, ['deviceType', 'category'], '通用设备') }}</div>
              </div>
              <div v-if="!loading && libraries.length === 0" class="rounded-xl border border-dashed border-gray-200 p-6 text-center text-xs text-gray-400">还没有知识空间。</div>
              <div v-if="loading" class="py-6 text-center text-xs text-gray-400"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载空间…</div>
            </div>
          </aside>

          <section class="lg:col-span-8 rounded-2xl border border-gray-200 bg-white p-6 shadow-sm md:p-8">
            <div class="border-b border-gray-100 pb-4">
              <h2 class="text-xl font-extrabold text-gray-900">空间信息</h2>
              <p class="mt-1 text-sm text-gray-500">建议名称直接体现设备、型号或故障场景，例如“高压水泵检修空间”。</p>
            </div>
            <form class="mt-6 space-y-5" @submit.prevent="handleSubmit">
              <label class="block">
                <span class="mb-1 block text-xs font-bold text-gray-600">空间名称 <span class="text-red-500">*</span></span>
                <input v-model.trim="form.name" required maxlength="120" type="text" class="field" placeholder="例如：高压水泵检修知识空间">
              </label>
              <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
                <label class="block">
                  <span class="mb-1 block text-xs font-bold text-gray-600">设备类型</span>
                  <select v-model="form.deviceType" class="field">
                    <option v-for="item in deviceTypes" :key="item" :value="item">{{ item }}</option>
                  </select>
                </label>
                <label class="block">
                  <span class="mb-1 block text-xs font-bold text-gray-600">维护班组</span>
                  <input v-model.trim="form.owner" maxlength="80" type="text" class="field" placeholder="例如：电气班组">
                </label>
              </div>
              <label class="block">
                <span class="mb-1 block text-xs font-bold text-gray-600">空间说明</span>
                <textarea v-model.trim="form.description" maxlength="500" rows="5" class="field resize-y" placeholder="说明收录范围、适用设备和典型故障。"></textarea>
              </label>
              <div v-if="error" class="rounded-xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-600" role="alert">{{ error }}</div>
              <div v-if="created" class="rounded-xl border border-green-100 bg-green-50 px-4 py-3 text-sm text-green-700" role="status">
                知识空间“{{ created }}”已创建。现在可以继续添加知识条目。
              </div>
              <div class="flex flex-wrap justify-end gap-3 border-t border-gray-100 pt-5">
                <button type="button" class="secondary-button" @click="router.back()">取消</button>
                <button type="submit" class="primary-button" :disabled="submitting || !form.name">
                  <i v-if="submitting" class="fa-solid fa-spinner fa-spin mr-1"></i>
                  {{ submitting ? '创建中…' : '创建知识空间' }}
                </button>
              </div>
            </form>
          </section>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>
const router = useRouter()
const libraries = ref<DataRow[]>([])
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const created = ref('')
const form = reactive({ name: '', deviceType: '通用设备', owner: '', description: '' })
const deviceTypes = ['通用设备', '变压器', '断路器', '水泵', '电缆']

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
function asRows(value: unknown): DataRow[] {
  const data = unwrap(value)
  if (Array.isArray(data)) return data.filter((item): item is DataRow => Boolean(item) && typeof item === 'object')
  return []
}
async function loadLibraries() {
  loading.value = true
  try {
    libraries.value = asRows(await api.getKnowledgeLibraries())
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '知识空间加载失败。'
  } finally {
    loading.value = false
  }
}
async function handleSubmit() {
  if (!form.name.trim() || submitting.value) return
  submitting.value = true
  error.value = ''
  created.value = ''
  try {
    await api.createKnowledgeLibrary({
      name: form.name.trim(),
      deviceType: form.deviceType,
      owner: form.owner.trim() || '设备管理部',
      description: form.description.trim(),
      knowledgeType: '文本'
    })
    created.value = form.name.trim()
    ElMessage.success('知识空间创建成功')
    form.name = ''
    form.owner = ''
    form.description = ''
    await loadLibraries()
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '知识空间创建失败，请稍后重试。'
  } finally {
    submitting.value = false
  }
}
onMounted(() => { void loadLibraries() })
</script>

<style scoped>
.field { width: 100%; border: 1px solid #dbe2ea; border-radius: 10px; background: #fff; padding: 10px 13px; color: #1f2937; font-size: 13px; outline: none; transition: border-color .15s, box-shadow .15s; }
.field:focus { border-color: #3b82f6; box-shadow: 0 0 0 3px rgba(59,130,246,.12); }
.primary-button, .secondary-button { border-radius: 9px; padding: 9px 15px; font-size: 13px; font-weight: 600; transition: all .15s; }
.primary-button { background: #2563eb; color: #fff; box-shadow: 0 4px 10px rgba(37,99,235,.18); }
.primary-button:hover:not(:disabled) { background: #1d4ed8; }
.primary-button:disabled { cursor: not-allowed; opacity: .55; }
.secondary-button { border: 1px solid #dbe2ea; color: #475569; background: #fff; }
.secondary-button:hover { border-color: #93c5fd; color: #2563eb; }
</style>
