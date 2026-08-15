<template>
  <div class="knowledge-category-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[1400px] mx-auto w-full space-y-4">

        <div class="text-sm text-gray-500 flex items-center gap-2 mb-4">
          <a @click="$router.push('/user/knowledge')" class="hover:text-blue-600 cursor-pointer">AI知识库</a>
          <i class="fa-solid fa-angle-right text-[10px]"></i>
          <span class="font-bold text-gray-800">{{ activeCategoryName }}</span>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 h-[75vh]">
          <!-- 左侧目录树 -->
          <aside class="col-span-3 glass-panel p-0 overflow-hidden flex flex-col">
            <div class="p-4 border-b border-gray-100 font-bold text-gray-800 bg-gray-50">全部分类目录</div>
            <div v-if="loading" class="flex-1 flex items-center justify-center text-xs text-gray-400">
              <i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载分类…
            </div>
            <div v-else class="flex-1 overflow-y-auto p-2 space-y-1">
              <button
                v-for="cat in categories"
                :key="cat.id"
                @click="selectCategory(cat)"
                class="w-full text-left p-3 rounded-lg flex justify-between transition"
                :class="activeCategoryId === cat.id ? 'bg-blue-50 text-blue-700 font-bold border border-blue-100' : 'text-gray-600 hover:bg-gray-50'"
              >
                <span>
                  <i class="fa-solid mr-2" :class="[cat.icon, activeCategoryId === cat.id ? 'text-blue-500' : 'text-gray-400']"></i>
                  {{ cat.name }}
                </span>
                <span class="text-xs" :class="activeCategoryId === cat.id ? 'text-blue-400' : 'text-gray-400'">{{ cat.countStr }}</span>
              </button>
              <div v-if="categories.length === 0" class="py-6 text-center text-xs text-gray-400">暂无知识分类，请先新建知识空间。</div>
            </div>
          </aside>

          <!-- 右侧文档列表 -->
          <section class="col-span-9 glass-panel flex flex-col overflow-hidden">
            <div class="p-4 border-b border-gray-100 flex justify-between items-center bg-white">
              <h2 class="font-bold text-gray-800">当前分类条目 ({{ totalItems }})</h2>
              <div class="flex gap-2">
                <input
                  v-model="filterText"
                  type="text"
                  placeholder="过滤文档..."
                  class="border border-gray-200 rounded-md px-3 py-1.5 text-sm outline-none focus:border-blue-400"
                >
                <button
                  @click="$router.push('/user/knowledge-item-create')"
                  class="bg-blue-600 text-white px-4 py-1.5 rounded-md text-sm hover:bg-blue-700 shadow-sm"
                >
                  <i class="fa-solid fa-plus mr-1"></i>上传文档
                </button>
              </div>
            </div>

            <div class="flex-1 overflow-y-auto p-4 space-y-2 bg-gray-50">
              <div v-if="loading" class="py-16 text-center text-xs text-gray-400">
                <i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载文档列表…
              </div>
              <div v-else-if="loadError" class="py-16 text-center text-sm text-red-500" role="alert">
                <i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ loadError }}
              </div>
              <template v-else>
                <div
                  v-for="doc in documentList"
                  :key="doc.id"
                  class="bg-white border border-gray-200 p-4 rounded-lg flex items-center justify-between hover:border-blue-300 transition cursor-pointer shadow-sm"
                  @click="$router.push({ name: 'KnowledgeDetail', query: { id: doc.id } })"
                >
                  <div class="flex items-center gap-4">
                    <div class="text-2xl" :class="doc.iconColor"><i class="fa-solid" :class="doc.icon"></i></div>
                    <div>
                      <h3 class="font-bold text-gray-800 text-sm">{{ doc.title }}</h3>
                      <div class="text-xs text-gray-500 mt-1">上传于 {{ doc.date }} · 大小: {{ doc.size }}</div>
                    </div>
                  </div>
                  <div class="flex items-center gap-3">
                    <span class="bg-green-50 text-green-600 border border-green-100 text-xs px-2 py-0.5 rounded-full">{{ doc.status }}</span>
                    <i class="fa-solid fa-angle-right text-gray-400"></i>
                  </div>
                </div>
                <div v-if="documentList.length === 0" class="py-16 text-center text-xs text-gray-400">
                  该分类下暂无知识文档，点击右上角"上传文档"新建条目。
                </div>
              </template>
            </div>
          </section>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>

const activeCategoryId = ref('all')
const activeCategoryName = ref('全部分类')
const filterText = ref('')
const loading = ref(true)
const loadError = ref('')

const categories = ref<Array<{ id: string; name: string; icon: string; countStr: string }>>([])
const libraries = ref<DataRow[]>([])
const documents = ref<DataRow[]>([])

function unwrap(value: unknown): unknown {
  if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data
  return value
}

function asRows(value: unknown): DataRow[] {
  const data = unwrap(value)
  if (Array.isArray(data)) return data.filter((item): item is DataRow => Boolean(item) && typeof item === 'object')
  if (data && typeof data === 'object' && Array.isArray((data as DataRow).results)) {
    return ((data as DataRow).results as unknown[]).filter((item): item is DataRow => Boolean(item) && typeof item === 'object')
  }
  return []
}

function rowText(row: DataRow | null | undefined, keys: string[], fallback = ''): string {
  if (!row) return fallback
  for (const key of keys) {
    const value = row[key]
    if (value !== undefined && value !== null && String(value).trim()) return String(value)
  }
  return fallback
}

function docMetadata(doc: DataRow): DataRow {
  const metadata = doc.metadata
  return metadata && typeof metadata === 'object' && !Array.isArray(metadata) ? metadata as DataRow : {}
}

function docTitle(doc: DataRow) {
  return rowText(doc, ['title', 'fileName', 'name'], '知识文档')
}

function docType(doc: DataRow) {
  return rowText(doc, ['fileType', 'type', 'sourceType'], '知识文档')
}

function docDate(doc: DataRow) {
  return String(rowText(doc, ['createdAt', 'updatedAt'], '')).slice(0, 10)
}

function docCategory(doc: DataRow) {
  const metadata = docMetadata(doc)
  const fromMetadata = rowText(metadata, ['category', 'libraryName'], '')
  if (fromMetadata) return fromMetadata
  const type = docType(doc)
  if (/案例|CASE/i.test(type)) return '故障案例库'
  if (/指引|SOP|规程|流程/i.test(type)) return '标准作业指引'
  return '设备维修手册'
}

function formatCount(value: number) {
  if (!Number.isFinite(value)) return '0'
  if (value >= 1000) return `${(value / 1000).toFixed(1)}k`
  return String(value)
}

function iconForLibrary(library: DataRow) {
  const category = rowText(library, ['category', 'knowledgeType'], '')
  if (/文档|手册|PDF/i.test(category)) return 'fa-book'
  if (/案例/i.test(category)) return 'fa-triangle-exclamation'
  if (/规程|指引|流程/i.test(category)) return 'fa-clipboard-check'
  return 'fa-folder'
}

function rebuildCategories() {
  const list: Array<{ id: string; name: string; icon: string; countStr: string }> = [
    { id: 'all', name: '全部知识', icon: 'fa-layer-group', countStr: formatCount(documents.value.length) }
  ]
  for (const library of libraries.value) {
    const id = rowText(library, ['id'], '')
    const name = rowText(library, ['name'], '未命名空间')
    const itemCount = Number(library.itemCount ?? 0)
    const count = Number.isFinite(itemCount) && itemCount > 0
      ? itemCount
      : documents.value.filter((doc) => docCategory(doc) === name).length
    list.push({ id, name, icon: iconForLibrary(library), countStr: formatCount(count) })
  }
  categories.value = list
}

const totalItems = computed(() => {
  if (activeCategoryId.value === 'all') return String(documents.value.length)
  const active = categories.value.find((item) => item.id === activeCategoryId.value)
  return active ? String(documents.value.filter((doc) => docCategory(doc) === active.name).length) : '0'
})

const documentList = computed(() => {
  let list = documents.value
  if (activeCategoryId.value !== 'all') {
    const active = categories.value.find((item) => item.id === activeCategoryId.value)
    const activeName = active ? active.name : ''
    list = list.filter((doc) => activeName && (docCategory(doc) === activeName || docTitle(doc).includes(activeName)))
  }
  const keyword = filterText.value.trim()
  if (keyword) {
    list = list.filter((doc) => `${docTitle(doc)}${rowText(doc, ['fileName'], '')}`.includes(keyword))
  }
  return list.map((doc) => {
    const type = docType(doc)
    let icon = 'fa-file-lines'
    let iconColor = 'text-blue-500'
    if (/PDF/i.test(type)) {
      icon = 'fa-file-pdf'; iconColor = 'text-red-500'
    } else if (/DOCX?|WORD/i.test(type)) {
      icon = 'fa-file-word'; iconColor = 'text-blue-500'
    } else if (/案例|CASE/i.test(type)) {
      icon = 'fa-file-lines'; iconColor = 'text-orange-500'
    }
    const vectorStatus = rowText(doc, ['vectorStatus', 'parseStatus'], '')
    const status = /INDEXED|SUCCESS|DONE/i.test(vectorStatus) ? '已索引向量' : /待审核|PENDING/i.test(vectorStatus) ? '待审核' : vectorStatus || '已收录'
    const metadata = docMetadata(doc)
    const size = rowText(metadata, ['size'], '')
    return {
      id: rowText(doc, ['id', 'documentId'], ''),
      title: docTitle(doc),
      date: docDate(doc) || '未知时间',
      size: size ? (Number(size) > 1024 * 1024 ? `${(Number(size) / 1024 / 1024).toFixed(1)} MB` : `${Math.max(1, Math.round(Number(size) / 1024))} KB`) : '--',
      icon,
      iconColor,
      status
    }
  }).filter((item) => Boolean(item.id))
})

const selectCategory = (cat: { id: string; name: string }) => {
  activeCategoryId.value = cat.id
  activeCategoryName.value = cat.name
}

async function loadData() {
  loading.value = true
  loadError.value = ''
  try {
    const [documentResult, libraryResult] = await Promise.allSettled([
      api.getKnowledgeList({ reviewStatus: 'APPROVED' }) as Promise<unknown>,
      api.getKnowledgeLibraries() as Promise<unknown>
    ])
    if (documentResult.status === 'fulfilled') documents.value = asRows(documentResult.value)
    if (libraryResult.status === 'fulfilled') libraries.value = asRows(libraryResult.value)
    if (documentResult.status === 'rejected' && libraryResult.status === 'rejected') {
      loadError.value = '知识数据加载失败，请稍后重试。'
    }
    rebuildCategories()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadData()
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
