<template>
  <div class="knowledge-search-result-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8">
      <div class="max-w-[1400px] mx-auto w-full space-y-4">

        <!-- 顶部简易搜索条 -->
        <div class="glass-panel p-4 flex items-center justify-between gap-4">
          <div class="text-sm text-gray-500 flex items-center gap-2 shrink-0">
            <a @click="$router.push('/user/knowledge')" class="hover:text-blue-600 cursor-pointer">AI知识库</a>
            <i class="fa-solid fa-angle-right text-[10px]"></i>
            <span class="font-bold text-gray-800">检索结果</span>
          </div>
          <div class="flex-1 max-w-2xl flex items-center bg-gray-50 border border-gray-200 rounded-lg px-3 py-1.5 focus-within:border-blue-400 focus-within:ring-1 focus-within:ring-blue-400 transition">
            <i class="fa-solid fa-magnifying-glass text-gray-400"></i>
            <input
              v-model="searchQuery"
              type="text"
              class="flex-1 bg-transparent border-none outline-none px-3 text-sm text-gray-800"
              placeholder="重新检索知识..."
              @keyup.enter="handleSearch"
            >
            <button @click="handleSearch" class="bg-blue-600 text-white text-xs px-3 py-1.5 rounded hover:bg-blue-700">
              <i class="fa-solid fa-spinner fa-spin mr-1" v-if="searching"></i>检索
            </button>
          </div>
        </div>

        <!-- 结果列表区 -->
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          <!-- 侧边栏筛选 -->
          <aside class="col-span-3 glass-panel p-4 space-y-4">
            <div class="font-bold text-gray-800 text-sm border-b border-gray-100 pb-2">高级筛选</div>
            <div class="space-y-3">
              <label class="block text-xs text-gray-600">设备类型
                <select v-model="filters.deviceType" @change="handleSearch" class="mt-1 w-full rounded-md border border-gray-200 px-2 py-1.5 text-sm outline-none focus:border-blue-400">
                  <option value="">全部</option>
                  <option value="变压器">变压器</option>
                  <option value="水泵">水泵</option>
                </select>
              </label>
              <label class="block text-xs text-gray-600">知识分类
                <select v-model="filters.category" @change="handleSearch" class="mt-1 w-full rounded-md border border-gray-200 px-2 py-1.5 text-sm outline-none focus:border-blue-400">
                  <option value="">全部</option>
                  <option value="手册">维修手册</option>
                  <option value="案例">故障案例</option>
                </select>
              </label>
            </div>
          </aside>

          <!-- 主结果区 -->
          <div class="col-span-9 space-y-4">
            <div class="text-sm text-gray-500 flex items-center justify-between">
              <span v-if="!searching">找到 {{ results.length }} 条关于 <span class="text-blue-600 font-bold">"{{ searchQuery }}"</span> 的知识。</span>
              <span v-else class="text-blue-500"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在检索知识库…</span>
              <div class="flex gap-2">
                <span class="text-xs bg-white border border-gray-200 px-2 py-1 rounded shadow-sm text-gray-600 cursor-pointer hover:bg-gray-50">按相关度排序</span>
              </div>
            </div>

            <div v-if="searchError" class="glass-panel p-4 text-center text-sm text-red-500" role="alert">
              <i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ searchError }}
            </div>

            <!-- 检索结果卡片 -->
            <div
              v-for="res in results"
              :key="res.id"
              class="glass-panel p-5 hover:border-blue-300 transition group cursor-pointer"
              @click="openResult(res)"
            >
              <div class="flex justify-between items-start mb-2">
                <h3 class="text-lg font-bold text-blue-700 group-hover:underline decoration-blue-400 underline-offset-4">{{ res.title }}</h3>
                <span class="bg-blue-50 text-blue-600 text-[10px] px-2 py-1 rounded border border-blue-100 font-bold tracking-wide">匹配度 {{ res.score }}%</span>
              </div>
              <img
                v-if="res.imageUrl"
                :src="res.imageUrl"
                :alt="res.title"
                class="w-full max-h-52 object-cover rounded-lg border border-gray-100 mb-3"
                loading="lazy"
              >
              <p class="text-sm text-gray-600 leading-relaxed mb-3" v-html="res.highlightedSnippet"></p>
              <div class="flex items-center gap-3 text-xs text-gray-400">
                <span class="bg-gray-100 px-2 py-0.5 rounded text-gray-600">
                  <i class="fa-solid" :class="res.icon"></i> {{ res.type }}
                </span>
                <span v-if="res.device">设备：{{ res.device }}</span>
                <span v-else-if="res.pageNo">第 {{ res.pageNo }} 页</span>
                <span v-if="res.date">更新于 {{ res.date }}</span>
              </div>
            </div>

            <div v-if="results.length === 0 && !searching && !searchError" class="glass-panel p-12 text-center text-gray-400">
              暂无匹配的知识结果。
            </div>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>

type SearchResult = {
  id: string
  documentId: string
  chunkId: string
  imageId: string
  title: string
  snippet: string
  score: number
  pageNo: string
  type: string
  device: string
  date: string
  imageUrl: string
  highlights: unknown[]
  icon: string
  highlightedSnippet: string
}

const route = useRoute()
const router = useRouter()

const SESSION_KEY = 'aifix:knowledge-search-session'

const searchQuery = ref('')
const filters = ref({ deviceType: '', category: '' })
const results = ref<SearchResult[]>([])
const searching = ref(false)
const searchError = ref('')
let session: { query: string; mode: string; results: DataRow[] } | null = null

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

function escapeHtml(value: unknown) {
  return String(value ?? '').replace(/[&<>"']/g, (char) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[char] as string)
}

function escapeRegExp(value: string) {
  return String(value).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function truncateText(text: string, max = 220) {
  const value = String(text || '')
  return value.length > max ? `${value.slice(0, max)}…` : value
}

function displayScore(row: DataRow) {
  const raw = Number(row.rerankScore ?? row.score ?? row.retrievalScore ?? row.matchScore ?? 0)
  const percent = raw > 1 ? raw : raw * 100
  return Math.max(0, Math.min(99, Math.round(percent)))
}

function imageUrlFor(row: DataRow) {
  const direct = rowText(row, ['imageUrl', 'url', 'src'], '')
  if (direct) return direct
  const sourceType = rowText(row, ['sourceType', 'type', 'fileType'], '')
  const candidate = rowText(row, ['sourceUrl'], '')
  const isImageEvidence = /^IMAGE/i.test(sourceType) || /\.(png|jpe?g|webp)$/i.test(candidate)
  return isImageEvidence ? candidate : ''
}

function normalizeSearchResults(payload: unknown): DataRow[] {
  const data = unwrap(payload)
  const raw = Array.isArray(data) ? data as unknown[] : Array.isArray((data as DataRow)?.results) ? (data as DataRow).results as unknown[] : []
  return raw.map((item, index) => {
    const row = item as DataRow
    const sourceType = rowText(row, ['sourceType', 'type', 'fileType'], 'RAG')
    return {
      id: rowText(row, ['documentId', 'id'], `search-${index}`),
      documentId: rowText(row, ['documentId'], ''),
      chunkId: rowText(row, ['chunkId', 'chunk_id'], ''),
      imageId: rowText(row, ['imageId', 'image_id'], ''),
      title: rowText(row, ['title', 'documentTitle', 'fileName', 'source'], '知识检索结果'),
      snippet: truncateText(rowText(row, ['snippet', 'desc', 'summary', 'content', 'text'], '后端返回了该知识片段，可打开原文继续查看。')),
      score: displayScore(row),
      pageNo: rowText(row, ['pageNumber', 'pageNo', 'page'], ''),
      type: sourceType,
      device: rowText(row, ['device', 'deviceName', 'deviceModel'], ''),
      date: String(rowText(row, ['createdAt', 'updatedAt'], '')).slice(0, 10),
      imageUrl: imageUrlFor(row),
      highlights: Array.isArray(row.highlights) ? row.highlights : []
    }
  })
}

function iconFor(item: DataRow) {
  const type = String(item.type || '')
  if (/PDF/i.test(type)) return 'fa-file-pdf'
  if (/案例|CASE/i.test(type) || String(item.title || '').includes('案例')) return 'fa-triangle-exclamation'
  if (/指引|SOP|规程/i.test(type)) return 'fa-clipboard-check'
  return 'fa-file-lines'
}

function highlightSnippet(text: string, query: string) {
  if (!text) return '暂无摘要内容。'
  const keywords = Array.from(new Set([
    query,
    ...query.split(/[\s,，、;；/|]+/).filter((word) => word.length >= 2)
  ])).sort((a, b) => b.length - a.length)
  let html = escapeHtml(text)
  for (const word of keywords) {
    if (!word.trim()) continue
    const pattern = new RegExp(escapeRegExp(escapeHtml(word)), 'g')
    html = html.replace(pattern, `<span class="bg-yellow-100 text-yellow-800 font-bold px-1 rounded">${escapeHtml(word)}</span>`)
  }
  return html
}

function matchesLocalFilters(row: DataRow): boolean {
  const deviceType = filters.value.deviceType.trim()
  const category = filters.value.category.trim()
  const haystack = `${row.title || ''}${row.snippet || ''}${row.type || ''}${row.device || ''}`
  if (deviceType && !haystack.includes(deviceType)) return false
  if (category === '手册' && !/PDF|DOCX|手册|规范|指南/i.test(haystack)) return false
  if (category === '案例' && !/案例|CASE/i.test(haystack)) return false
  return true
}

function applyFilters(raw: DataRow[]) {
  results.value = raw.filter(matchesLocalFilters).map((item) => ({
    ...item,
    icon: iconFor(item),
    highlightedSnippet: highlightSnippet(String(item.snippet || ''), searchQuery.value)
  })) as SearchResult[]
}

function openResult(res: SearchResult) {
  const targetId = res.documentId || res.id
  if (!targetId || /^(search-|img-)/.test(targetId)) return
  router.push({ name: 'KnowledgeDetail', query: { id: targetId } })
}

const handleSearch = async () => {
  const query = searchQuery.value.trim()
  if (!query) {
    searchError.value = '请输入检索关键词。'
    return
  }
  searchError.value = ''
  // 图片/多模态检索结果由总览页计算后带至本页，直接本地筛选即可。
  if (session && session.query === query && session.mode !== 'text') {
    applyFilters(session.results)
    return
  }
  searching.value = true
  try {
    const payload: Record<string, unknown> = {
      query,
      mode: 'hybrid',
      searchTypes: ['vector', 'keyword', 'exact'],
      topK: 10,
      withHighlights: true
    }
    if (filters.value.deviceType) payload.deviceModel = filters.value.deviceType
    const data = await api.searchKnowledge(payload)
    session = { query, mode: 'text', results: normalizeSearchResults(data) }
    applyFilters(session.results)
  } catch (error) {
    searchError.value = error instanceof Error ? error.message : '知识检索失败，请稍后重试。'
    results.value = []
  } finally {
    searching.value = false
  }
}

function restoreSession() {
  try {
    const parsed = JSON.parse(sessionStorage.getItem(SESSION_KEY) || 'null')
    if (parsed && typeof parsed === 'object' && Array.isArray(parsed.results)) {
      session = {
        query: String(parsed.query || ''),
        mode: String(parsed.mode || 'text'),
        results: parsed.results as DataRow[]
      }
    }
  } catch {
    session = null
  }
}

onMounted(() => {
  const rawQuery = route.query.q
  searchQuery.value = Array.isArray(rawQuery) ? String(rawQuery[0] ?? '') : String(rawQuery ?? '')
  restoreSession()
  if (!searchQuery.value) return
  if (session && session.query === searchQuery.value) {
    applyFilters(session.results)
    return
  }
  void handleSearch()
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
