<template>
  <div class="knowledge-category-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />
    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[1400px] mx-auto w-full space-y-4">
        <nav class="text-sm text-gray-500 flex items-center gap-2" aria-label="面包屑">
          <button type="button" class="hover:text-blue-600" @click="router.push({ name: 'UserKnowledge' })">AI知识库</button>
          <i class="fa-solid fa-angle-right text-[10px]"></i>
          <span class="font-bold text-gray-800">{{ activeCategoryName }}</span>
        </nav>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-12 lg:h-[75vh]">
          <aside class="panel flex flex-col overflow-hidden lg:col-span-3">
            <div class="border-b border-gray-100 bg-gray-50 p-4 font-bold text-gray-800">知识空间目录</div>
            <div v-if="loading" class="flex flex-1 items-center justify-center text-xs text-gray-400"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载分类…</div>
            <div v-else class="flex-1 space-y-1 overflow-y-auto p-2">
              <button v-for="cat in categories" :key="cat.id" type="button" class="category-button" :class="activeCategoryId === cat.id ? 'active' : ''" @click="selectCategory(cat)">
                <span><i class="fa-solid mr-2" :class="[cat.icon, activeCategoryId === cat.id ? 'text-blue-500' : 'text-gray-400']"></i>{{ cat.name }}</span>
                <span class="text-xs">{{ cat.countStr }}</span>
              </button>
              <div v-if="categories.length === 0" class="py-8 text-center text-xs text-gray-400">暂无知识空间。</div>
            </div>
          </aside>

          <section class="panel flex flex-col overflow-hidden lg:col-span-9">
            <header class="flex flex-wrap items-center justify-between gap-3 border-b border-gray-100 bg-white p-4">
              <div><h1 class="font-extrabold text-gray-800">{{ activeCategoryName }}</h1><p class="mt-1 text-xs text-gray-400">{{ totalItems }} 条已审核知识</p></div>
              <div class="flex flex-wrap gap-2">
                <input v-model.trim="filterText" type="search" placeholder="过滤文档…" class="filter-input">
                <button type="button" class="primary-small" @click="goCreate"><i class="fa-solid fa-plus mr-1"></i>添加知识</button>
              </div>
            </header>
            <div class="flex-1 space-y-2 overflow-y-auto bg-gray-50 p-4">
              <div v-if="loadError" class="rounded-xl border border-red-100 bg-red-50 p-5 text-center text-sm text-red-600" role="alert">
                <i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ loadError }}<button type="button" class="ml-3 rounded bg-white px-3 py-1 text-xs" @click="loadData">重试</button>
              </div>
              <div v-else-if="loading" class="py-16 text-center text-xs text-gray-400"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载文档列表…</div>
              <template v-else>
                <button v-for="doc in documentList" :key="doc.id" type="button" class="document-row" @click="openPreview(doc.raw)">
                  <span class="flex min-w-0 items-center gap-4">
                    <span class="text-2xl" :class="doc.iconColor"><i class="fa-solid" :class="doc.icon"></i></span>
                    <span class="min-w-0 text-left"><span class="block truncate text-sm font-bold text-gray-800">{{ doc.title }}</span><span class="mt-1 block text-xs text-gray-500">{{ doc.date }} · {{ doc.size }}</span></span>
                  </span>
                  <span class="flex shrink-0 items-center gap-3"><span class="status-pill">{{ doc.status }}</span><i class="fa-solid fa-angle-right text-gray-400"></i></span>
                </button>
                <div v-if="documentList.length === 0" class="py-16 text-center text-xs text-gray-400">该分类下暂无匹配知识。</div>
              </template>
            </div>
          </section>
        </div>
      </div>
    </main>
    <KnowledgePreviewModal v-model="previewOpen" :result="previewResult" @open-detail="openFullDetail" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'
import KnowledgePreviewModal from '@/components/user/KnowledgePreviewModal.vue'

type DataRow = Record<string, unknown>
type PreviewResult = { id?: string; documentId?: string; chunkId?: string; imageId?: string; title: string; snippet?: string; score?: number; pageNo?: string; visual?: boolean; imageUrl?: string }
const router = useRouter()
const route = useRoute()
const activeCategoryId = ref('all')
const activeCategoryName = ref('全部知识')
const filterText = ref('')
const loading = ref(true)
const loadError = ref('')
const libraries = ref<DataRow[]>([])
const documents = ref<DataRow[]>([])
const previewOpen = ref(false)
const previewResult = ref<PreviewResult | null>(null)
const buckets = [
  { id: 'manual', name: '设备维修手册', pattern: /手册|PDF|DOCX?|WORD|规范|指南/i, icon: 'fa-book' },
  { id: 'case', name: '故障案例库', pattern: /案例|CASE/i, icon: 'fa-triangle-exclamation' },
  { id: 'sop', name: '标准作业指引', pattern: /指引|SOP|规程|流程|作业/i, icon: 'fa-clipboard-check' }
]

function unwrap(value: unknown): unknown { if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data; return value }
function asRows(value: unknown): DataRow[] { const data = unwrap(value); if (Array.isArray(data)) return data.filter((item): item is DataRow => Boolean(item) && typeof item === 'object'); return [] }
function rowText(row: DataRow | null | undefined, keys: string[], fallback = '') { if (!row) return fallback; for (const key of keys) { const value = row[key]; if (value !== undefined && value !== null && String(value).trim()) return String(value) } return fallback }
function metadata(row: DataRow): DataRow { return row.metadata && typeof row.metadata === 'object' && !Array.isArray(row.metadata) ? row.metadata as DataRow : {} }
function title(row: DataRow) { return rowText(row, ['title', 'fileName', 'name'], '知识文档') }
function sourceType(row: DataRow) { return rowText(row, ['sourceType', 'fileType', 'type'], '') }
function libraryId(row: DataRow) { const match = sourceType(row).match(/^LIBRARY:(\d+)$/); return match?.[1] || rowText(row, ['libraryId'], '') }
function libraryName(row: DataRow) { const id = libraryId(row); const library = libraries.value.find((item) => rowText(item, ['id']) === id); return rowText(library, ['name'], rowText(metadata(row), ['libraryName', 'knowledgeBaseName'], '')) }
function bucket(row: DataRow) { const text = `${sourceType(row)}${title(row)}${rowText(metadata(row), ['knowledgeType', 'category'], '')}`; return buckets.find((item) => item.pattern.test(text)) }
function belongs(row: DataRow, id: string, name: string) { if (id === 'all') return true; if (/^\d+$/.test(id)) return libraryId(row) === id; return bucket(row)?.name === name }
function countFor(id: string, name: string) { return documents.value.filter((row) => belongs(row, id, name)).length }
const categories = computed(() => [
  { id: 'all', name: '全部知识', countStr: String(documents.value.length), icon: 'fa-layer-group' },
  ...libraries.value.map((item) => { const id = rowText(item, ['id']); const name = rowText(item, ['name'], '未命名空间'); return { id, name, countStr: String(countFor(id, name)), icon: 'fa-folder' } }),
  ...buckets.filter((item) => !libraries.value.some((library) => rowText(library, ['name']) === item.name)).map((item) => ({ id: item.id, name: item.name, countStr: String(countFor(item.id, item.name)), icon: item.icon }))
])
const totalItems = computed(() => documentList.value.length)
const documentList = computed(() => documents.value.filter((doc) => belongs(doc, activeCategoryId.value, activeCategoryName.value)).filter((doc) => !filterText.value || `${title(doc)}${rowText(doc, ['fileName'])}`.toLowerCase().includes(filterText.value.toLowerCase())).map((doc) => {
  const type = sourceType(doc)
  const pdf = /PDF/i.test(type)
  const caseDoc = /案例|CASE/i.test(type) || /案例/.test(title(doc))
  const meta = metadata(doc)
  const bytes = Number(rowText(meta, ['size'], ''))
  return { id: rowText(doc, ['id', 'documentId']), raw: doc, title: title(doc), date: rowText(doc, ['createdAt', 'updatedAt'], '').slice(0, 10) || '未知时间', size: Number.isFinite(bytes) && bytes > 0 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : '--', icon: pdf ? 'fa-file-pdf' : 'fa-file-lines', iconColor: pdf ? 'text-red-500' : caseDoc ? 'text-orange-500' : 'text-blue-500', status: /PENDING|待审核/i.test(rowText(doc, ['reviewStatus', 'status', 'vectorStatus'])) ? '待审核' : '已索引' }
}).filter((doc) => Boolean(doc.id)))
function selectCategory(cat: { id: string; name: string }) { activeCategoryId.value = cat.id; activeCategoryName.value = cat.name; router.replace({ name: 'KnowledgeCategory', query: { category: cat.id } }) }
function goCreate() { router.push({ name: 'KnowledgeItemCreate', query: /^\d+$/.test(activeCategoryId.value) ? { libraryId: activeCategoryId.value } : {} }) }
function openPreview(doc: DataRow) { previewResult.value = { documentId: rowText(doc, ['id', 'documentId']), chunkId: rowText(doc, ['chunkId']), title: title(doc), snippet: rowText(doc, ['summary', 'content'], rowText(metadata(doc), ['summary', 'content'], '')), score: 0, pageNo: rowText(doc, ['pageNumber', 'pageNo']) }; previewOpen.value = true }
function openFullDetail(result: PreviewResult) { previewOpen.value = false; router.push({ name: 'KnowledgeDetail', query: { id: result.documentId, chunkId: result.chunkId || undefined, page: result.pageNo || undefined, highlight: result.snippet?.slice(0, 180) || undefined } }) }
async function loadData() { loading.value = true; loadError.value = ''; try { const [docs, libs] = await Promise.all([api.getKnowledgeList({ reviewStatus: 'APPROVED' }), api.getKnowledgeLibraries()]); documents.value = asRows(docs); libraries.value = asRows(libs); const requested = String(route.query.category || 'all'); const active = categories.value.find((item) => item.id === requested) || categories.value[0]; if (active) { activeCategoryId.value = active.id; activeCategoryName.value = active.name } } catch (reason) { loadError.value = reason instanceof Error ? reason.message : '知识数据加载失败，请稍后重试。' } finally { loading.value = false } }
onMounted(() => { void loadData() })
</script>

<style scoped>
.panel { border: 1px solid #e5e7eb; border-radius: 14px; background: #fff; box-shadow: 0 1px 3px rgba(15,23,42,.04); }
.category-button { display: flex; width: 100%; align-items: center; justify-content: space-between; border-radius: 9px; padding: 11px 12px; color: #64748b; font-size: 13px; text-align: left; transition: all .15s; }
.category-button:hover { background: #f8fafc; color: #2563eb; }
.category-button.active { border: 1px solid #dbeafe; background: #eff6ff; color: #1d4ed8; font-weight: 700; }
.filter-input { border: 1px solid #dbe2ea; border-radius: 8px; padding: 7px 10px; font-size: 12px; outline: none; }
.filter-input:focus { border-color: #60a5fa; box-shadow: 0 0 0 3px rgba(59,130,246,.1); }
.primary-small { border-radius: 8px; background: #2563eb; padding: 8px 11px; color: #fff; font-size: 12px; }
.primary-small:hover { background: #1d4ed8; }
.document-row { display: flex; width: 100%; align-items: center; justify-content: space-between; gap: 14px; border: 1px solid #e5e7eb; border-radius: 11px; background: #fff; padding: 14px; box-shadow: 0 1px 2px rgba(15,23,42,.02); transition: all .15s; }
.document-row:hover { border-color: #93c5fd; box-shadow: 0 5px 14px rgba(37,99,235,.08); }
.status-pill { border: 1px solid #dcfce7; border-radius: 999px; background: #f0fdf4; padding: 3px 8px; color: #16a34a; font-size: 10px; }
</style>
