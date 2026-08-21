<template>
  <div class="knowledge-search-result-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />
    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[1400px] mx-auto w-full space-y-4">
        <header class="panel flex flex-wrap items-center justify-between gap-4 p-4">
          <nav class="flex shrink-0 items-center gap-2 text-sm text-gray-500" aria-label="面包屑">
            <button type="button" class="hover:text-blue-600" @click="router.push({ name: 'UserKnowledge' })">AI知识库</button>
            <i class="fa-solid fa-angle-right text-[10px]"></i><span class="font-bold text-gray-800">检索结果</span>
          </nav>
          <div class="flex max-w-2xl flex-1 items-center rounded-lg border border-gray-200 bg-gray-50 px-3 py-1.5 focus-within:border-blue-400 focus-within:ring-1 focus-within:ring-blue-400">
            <i class="fa-solid fa-magnifying-glass text-gray-400"></i>
            <input v-model="searchQuery" type="search" class="flex-1 bg-transparent px-3 text-sm outline-none" placeholder="重新检索知识…" @keyup.enter="handleSearch">
            <button type="button" class="rounded bg-blue-600 px-3 py-1.5 text-xs text-white hover:bg-blue-700" :disabled="searching" @click="handleSearch"><i v-if="searching" class="fa-solid fa-spinner fa-spin mr-1"></i>检索</button>
          </div>
        </header>

        <div class="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
          <aside class="panel space-y-4 p-4 lg:col-span-3">
            <div class="border-b border-gray-100 pb-2 text-sm font-bold text-gray-800">高级筛选</div>
            <label class="block text-xs text-gray-600">设备型号
              <select v-model="filters.deviceModel" class="filter-select" @change="handleSearch"><option value="">全部型号</option><option v-for="model in equipmentModels" :key="model.value" :value="model.value">{{ model.value }} · {{ model.label }}</option></select>
            </label>
            <label class="block text-xs text-gray-600">知识空间
              <select v-model="filters.category" class="filter-select" @change="handleSearch"><option value="">全部空间</option><option v-for="item in categoryOptions" :key="item.value" :value="item.value">{{ item.label }}</option></select>
            </label>
            <label class="block text-xs text-gray-600">文件类型
              <select v-model="filters.fileType" class="filter-select" @change="handleSearch"><option value="">全部类型</option><option value="PDF">PDF</option><option value="WORD">Word</option><option value="SPREADSHEET">Excel 表格</option><option value="PRESENTATION">PowerPoint</option><option value="TXT">TXT</option><option value="IMAGE">图片</option></select>
            </label>
            <button type="button" class="clear-filter" @click="clearFilters">清除筛选</button>
            <div class="rounded-xl border border-blue-100 bg-blue-50 p-3 text-xs leading-5 text-blue-700">结果点击后在当前页打开预览，检索条件和结果会保留，不会丢失上下文。</div>
          </aside>

          <section class="space-y-4 lg:col-span-9">
            <div class="flex flex-wrap items-center justify-between gap-2 text-sm text-gray-500">
              <span v-if="!searching">找到 {{ displayedResults.length }} 条关于 <span class="font-bold text-blue-600">“{{ searchQuery || '当前条件' }}”</span> 的知识</span>
              <span v-else class="text-blue-500"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在检索知识库…</span>
              <div class="flex gap-2"><button type="button" class="sort-button" :class="{ active: sortMode === 'relevance' }" @click="sortMode = 'relevance'">按相关度</button><button type="button" class="sort-button" :class="{ active: sortMode === 'recent' }" @click="sortMode = 'recent'">按更新时间</button></div>
            </div>

            <div v-if="searchError" class="panel p-4 text-center text-sm text-red-500" role="alert"><i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ searchError }}<button type="button" class="ml-3 rounded bg-red-50 px-3 py-1 text-xs" @click="handleSearch">重试</button></div>

            <button v-for="res in displayedResults" :key="res.id" type="button" class="result-card panel group w-full p-5 text-left" @click="openResult(res)">
              <div class="mb-2 flex items-start justify-between gap-3">
                <h2 class="min-w-0 truncate text-lg font-extrabold text-blue-700 group-hover:text-blue-800">{{ res.title }}</h2>
                <span class="shrink-0 rounded border border-blue-100 bg-blue-50 px-2 py-1 text-[10px] font-bold tracking-wide text-blue-600">匹配度 {{ res.score }}%</span>
              </div>
              <KnowledgeImageThumb v-if="res.imageId || res.imageUrl" :image-id="res.imageId" :image-url="res.imageUrl" :alt="res.title" class="mb-3" />
              <p class="mb-3 text-sm leading-relaxed text-gray-600" v-html="res.highlightedSnippet"></p>
              <div class="flex flex-wrap items-center gap-3 text-xs text-gray-400"><span class="rounded bg-gray-100 px-2 py-0.5 text-gray-600"><i class="fa-solid" :class="res.icon"></i> {{ res.type }}</span><span v-if="res.device">设备：{{ res.device }}</span><span v-if="res.pageNo">第 {{ res.pageNo }} 页</span><span v-if="res.date">更新于 {{ res.date }}</span><span class="ml-auto text-blue-500 opacity-0 transition group-hover:opacity-100">点击预览 <i class="fa-solid fa-arrow-right ml-1"></i></span></div>
            </button>

            <div v-if="displayedResults.length === 0 && !searching && !searchError" class="panel p-12 text-center text-gray-400">暂无匹配的知识结果，请调整关键词或筛选条件。</div>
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
import KnowledgeImageThumb from '@/components/user/KnowledgeImageThumb.vue'
import { highlightHtml } from '@/utils/textHighlight'

type DataRow = Record<string, unknown>
type SearchResult = { id: string; documentId: string; chunkId: string; imageId: string; title: string; snippet: string; score: number; pageNo: string; type: string; device: string; date: string; imageUrl: string; highlights: unknown[]; icon: string; highlightedSnippet: string; visual?: boolean }
type PreviewResult = { id?: string; documentId?: string; chunkId?: string; imageId?: string; title: string; snippet?: string; highlightedSnippet?: string; query?: string; score?: number; pageNo?: string; visual?: boolean; imageUrl?: string }
type Option = { value: string; label: string }
const route = useRoute()
const router = useRouter()
const SESSION_KEY = 'aifix:knowledge-search-session'
const searchQuery = ref('')
const filters = ref({ deviceModel: '', category: '', fileType: '' })
const results = ref<SearchResult[]>([])
const searching = ref(false)
const searchError = ref('')
const sortMode = ref<'relevance' | 'recent'>('relevance')
const equipmentModels = ref<Array<{ value: string; label: string }>>([])
const libraries = ref<DataRow[]>([])
const previewOpen = ref(false)
const previewResult = ref<PreviewResult | null>(null)

function unwrap(value: unknown): unknown { if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data; return value }
function rowText(row: DataRow | null | undefined, keys: string[], fallback = '') { if (!row) return fallback; for (const key of keys) { const value = row[key]; if (value !== undefined && value !== null && String(value).trim()) return String(value) } return fallback }
function escapeHtml(value: unknown) { return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char] as string) }
function escapeRegExp(value: string) { return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') }
function truncateText(value: string, max = 220) { return value.length > max ? `${value.slice(0, max)}…` : value }
function scoreOf(row: DataRow) {
  const display = Number(row.displayScore ?? NaN)
  if (Number.isFinite(display)) return Math.max(0, Math.min(99, Math.round(display)))
  const rerank = Number(row.rerankScore ?? NaN)
  if (Number.isFinite(rerank)) return Math.max(0, Math.min(99, Math.round(100 / (1 + Math.exp(-rerank)))))
  const raw = Number(row.score ?? row.retrievalScore ?? row.matchScore ?? 0)
  return Math.max(0, Math.min(99, Math.round(raw * 100)))
}
function safeImageUrl(row: DataRow) { const value = rowText(row, ['imageUrl', 'url', 'src'], ''); return /^(https?:|data:image\/|blob:)/i.test(value) ? value : '' }
function iconFor(type: string, title: string) { if (/PDF/i.test(type)) return 'fa-file-pdf'; if (/案例|CASE/i.test(`${type}${title}`)) return 'fa-triangle-exclamation'; if (/SOP|指引|规程|流程/i.test(type)) return 'fa-clipboard-check'; if (/IMAGE/i.test(type)) return 'fa-image'; return 'fa-file-lines' }
function highlightSnippet(text: string, query: string) {
  const clean = text || '暂无摘要内容。'
  return highlightHtml(clean, query, 'result-highlight')
}
function normalize(payload: unknown): SearchResult[] {
  const data = unwrap(payload)
  const raw = data && typeof data === 'object' && Array.isArray((data as DataRow).items) ? (data as DataRow).items as unknown[] : Array.isArray(data) ? data as unknown[] : data && typeof data === 'object' && Array.isArray((data as DataRow).results) ? (data as DataRow).results as unknown[] : []
  return raw.map((item, index) => {
    const row = item as DataRow
    const visual = Boolean(data && typeof data === 'object' && Array.isArray((data as DataRow).items))
      || /^IMAGE/i.test(rowText(row, ['sourceType', 'type', 'fileType'], ''))
    const title = rowText(row, ['title', 'documentTitle', 'fileName', 'sectionTitle', 'source'], visual ? `相似图片 ${index + 1}` : '知识检索结果')
    const snippet = visual ? '找到与问题相似的现场图片。' : truncateText(rowText(row, ['snippet', 'summary', 'content', 'text', 'desc'], '暂无可展示的摘要，可打开预览查看原文。'))
    const sourceType = rowText(row, ['sourceType', 'type', 'fileType'], visual ? 'IMAGE' : 'RAG')
    return { id: rowText(row, ['documentId', 'id'], `${visual ? 'img' : 'search'}-${index}`), documentId: rowText(row, ['documentId'], ''), chunkId: rowText(row, ['chunkId', 'chunk_id'], ''), imageId: rowText(row, ['imageId', 'image_id'], ''), title, snippet, score: scoreOf(row), pageNo: rowText(row, ['pageNumber', 'pageNo', 'page'], ''), type: sourceType, device: rowText(row, ['device', 'deviceName', 'deviceModel'], ''), date: rowText(row, ['createdAt', 'updatedAt'], '').slice(0, 10), imageUrl: safeImageUrl(row), highlights: Array.isArray(row.highlights) ? row.highlights : [], icon: iconFor(sourceType, title), highlightedSnippet: highlightSnippet(snippet, searchQuery.value), visual }
  })
}
const categoryOptions = computed<Option[]>(() => libraries.value.map((row) => ({ value: rowText(row, ['id']), label: rowText(row, ['name'], '未命名空间') })).filter((item) => item.value))
const filteredResults = computed(() => results.value.filter((row) => {
  if (filters.value.category && /^\d+$/.test(filters.value.category) && !row.id.startsWith('img-')) {
    // 分类筛选在请求端生效；这里仅兜底保留视觉命中和已返回的命中。
  }
  if (filters.value.deviceModel && !`${row.device}${row.title}${row.snippet}`.toLowerCase().includes(filters.value.deviceModel.toLowerCase())) return false
  return true
}))
const displayedResults = computed(() => [...filteredResults.value].sort((a, b) => sortMode.value === 'recent' ? b.date.localeCompare(a.date) : b.score - a.score))

function saveSession(query: string, mode: string, list: SearchResult[]) { try { sessionStorage.setItem(SESSION_KEY, JSON.stringify({ query, mode, results: list })) } catch { /* 缓存失败不影响检索 */ } }
function restoreSession(query: string) { try { const raw = JSON.parse(sessionStorage.getItem(SESSION_KEY) || 'null') as { query?: string; results?: DataRow[] } | null; if (raw?.query === query && Array.isArray(raw.results)) { results.value = normalize(raw.results); return true } } catch { /* ignore */ } return false }
function openResult(result: SearchResult) { previewResult.value = { id: result.id, documentId: result.documentId, chunkId: result.chunkId, imageId: result.imageId, title: result.title, snippet: result.snippet, highlightedSnippet: result.highlightedSnippet, query: searchQuery.value, score: result.score, pageNo: result.pageNo, visual: result.visual, imageUrl: result.imageUrl }; previewOpen.value = true }
function openFullDetail(result: PreviewResult) { previewOpen.value = false; if (!result.documentId) return; router.push({ name: 'KnowledgeDetail', query: { id: result.documentId, chunkId: result.chunkId || undefined, page: result.pageNo || undefined, mode: result.visual ? 'image' : undefined, highlight: result.visual ? undefined : result.query || result.snippet?.slice(0, 180) || undefined } }) }
function clearFilters() { filters.value = { deviceModel: '', category: '', fileType: '' }; void handleSearch() }
async function loadFilterOptions() {
  try {
    const [models, libs] = await Promise.all([api.getEquipmentModels(), api.getKnowledgeLibraries()])
    const modelData = unwrap(models)
    equipmentModels.value = Array.isArray(modelData) ? modelData.map((item) => { const row = item as DataRow; return { value: rowText(row, ['value', 'model', 'deviceModel']), label: rowText(row, ['label', 'name', 'deviceName'], rowText(row, ['value'])) } }).filter((item) => item.value) : []
    const libraryData = unwrap(libs)
    libraries.value = Array.isArray(libraryData) ? libraryData.filter((item): item is DataRow => Boolean(item) && typeof item === 'object') : []
  } catch { /* 筛选项不可用时仍可执行基础检索 */ }
}
async function handleSearch() {
  if (searching.value) return
  const query = searchQuery.value.trim()
  if (!query) { searchError.value = '请输入检索关键词。'; return }
  searching.value = true
  searchError.value = ''
  try {
    const payload: DataRow = { query, mode: 'hybrid', searchTypes: ['vector', 'keyword', 'exact'], topK: 12, imageTopK: 6, withHighlights: true }
    if (filters.value.deviceModel) payload.deviceModel = filters.value.deviceModel
    if (/^\d+$/.test(filters.value.category)) payload.sourceType = `LIBRARY:${filters.value.category}`
    if (filters.value.fileType) payload.fileType = filters.value.fileType
    const response = await api.searchKnowledge(payload)
    results.value = normalize(response)
    saveSession(query, 'text', results.value)
    const routeQuery: Record<string, string> = { q: query }
    if (filters.value.deviceModel) routeQuery.deviceModel = filters.value.deviceModel
    if (filters.value.category) routeQuery.libraryId = filters.value.category
    if (filters.value.fileType) routeQuery.fileType = filters.value.fileType
    await router.replace({ name: 'KnowledgeSearchResult', query: routeQuery })
  } catch (reason) { searchError.value = reason instanceof Error ? reason.message : '检索失败，请稍后重试。' }
  finally { searching.value = false }
}
onMounted(async () => {
  searchQuery.value = String(route.query.q || '').trim()
  filters.value = {
    deviceModel: String(route.query.deviceModel || ''),
    category: String(route.query.libraryId || route.query.category || ''),
    fileType: String(route.query.fileType || '')
  }
  await loadFilterOptions()
  const hasRouteFilters = Boolean(filters.value.deviceModel || filters.value.category || filters.value.fileType)
  if (searchQuery.value && (!restoreSession(searchQuery.value) || hasRouteFilters)) void handleSearch()
})
</script>

<style scoped>
.panel { border: 1px solid #e5e7eb; border-radius: 14px; background: #fff; box-shadow: 0 1px 3px rgba(15,23,42,.04); }
.filter-select { display: block; width: 100%; margin-top: 5px; border: 1px solid #e2e8f0; border-radius: 7px; background: #fff; padding: 7px 8px; font-size: 12px; outline: none; }
.filter-select:focus { border-color: #60a5fa; }
.clear-filter { width: 100%; border: 1px solid #e2e8f0; border-radius: 8px; padding: 7px; color: #64748b; font-size: 12px; }
.clear-filter:hover { border-color: #93c5fd; color: #2563eb; }
.sort-button { border: 1px solid #e2e8f0; border-radius: 7px; background: #fff; padding: 5px 9px; color: #64748b; font-size: 11px; }
.sort-button.active { border-color: #bfdbfe; background: #eff6ff; color: #2563eb; font-weight: 700; }
.result-card:hover { border-color: #93c5fd; box-shadow: 0 7px 18px rgba(37,99,235,.08); }
:deep(.result-highlight) { border-radius: 3px; background: #fef3c7; padding: 0 2px; color: #92400e; font-weight: 700; }
</style>
