<template>
  <div class="knowledge-overview-page h-screen flex flex-col overflow-hidden bg-[#f0f2f5] text-gray-800">
    <!-- 顶部导航栏 (沿用项目已有组件) -->
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6 lg:p-8 space-y-6">
      <div class="max-w-[1600px] mx-auto w-full space-y-6">

        <!-- 多模态检索面板 -->
        <section class="flex flex-col items-center justify-center py-8">
          <h1 class="text-2xl font-bold text-gray-800 mb-6 tracking-wide flex items-center gap-2">
            <span class="text-blue-500">AI知识库</span>
            <span class="text-gray-400 font-normal">/</span>
            <span>多模态知识智能检索</span>
          </h1>

          <div class="w-full max-w-3xl relative">
            <!-- 搜索框本体 -->
            <div class="glass-panel search-glow flex items-center p-2 bg-white rounded-2xl border-gray-200 relative z-10 transition-all duration-300">
              <div class="px-4 text-gray-400">
                <i class="fa-solid fa-magnifying-glass"></i>
              </div>

              <!-- 图片预览标签 (选中图片后显示) -->
              <div v-if="imagePreviewUrl" class="flex items-center gap-2 bg-blue-50 pl-1 pr-2 py-1 rounded-lg border border-blue-100 mr-2 shrink-0 animate-fade-in">
                <img :src="imagePreviewUrl" class="w-8 h-8 object-cover rounded-md border border-blue-200" alt="预览">
                <span class="text-xs font-medium text-blue-700 max-w-[100px] truncate">{{ imageFile?.name }}</span>
                <button @click="clearImage" class="text-blue-400 hover:text-red-500 ml-1 transition" title="移除图片">
                  <i class="fa-solid fa-xmark"></i>
                </button>
              </div>

              <!-- 文本输入 -->
              <input
                v-model="searchQuery"
                type="text"
                class="flex-1 bg-transparent border-none outline-none text-gray-800 placeholder-gray-400 text-lg h-12"
                :placeholder="imageFile ? '请补充图片中的设备或故障特征...' : '输入设备名称、故障现象、型号，或上传现场图片...'"
                @keyup.enter="handleSearch"
              >

              <div class="flex items-center gap-2 pr-2 shrink-0">
                <!-- 隐藏的文件选择器 -->
                <input
                  type="file"
                  ref="fileInputRef"
                  class="hidden"
                  accept="image/png, image/jpeg, image/webp"
                  @change="handleImageSelected"
                >
                <button
                  @click="triggerImageUpload"
                  class="p-2 rounded-xl text-gray-400 hover:text-blue-600 hover:bg-blue-50 transition tooltip"
                  title="以图搜图"
                >
                  <i class="fa-regular fa-image text-lg"></i>
                </button>
                <button
                  type="button"
                  @click="openAdvancedFilter"
                  class="p-2 rounded-xl text-gray-400 hover:text-blue-600 hover:bg-blue-50 transition tooltip"
                  title="高级筛选"
                  :aria-expanded="advancedFilterOpen"
                >
                  <i class="fa-solid fa-sliders text-lg"></i>
                </button>
                <button
                  @click="handleSearch"
                  class="px-6 py-2.5 rounded-lg bg-blue-600 text-white font-medium hover:bg-blue-700 transition shadow-sm"
                >
                  <i class="fa-solid fa-spinner fa-spin mr-1" v-if="searching"></i>智能检索
                </button>
              </div>
            </div>

            <!-- 检索错误提示 -->
            <div v-if="searchError" class="mt-2 text-center text-xs text-red-500">{{ searchError }}</div>

            <!-- 高级筛选：保持在检索框下方，避免跳转后丢失输入上下文 -->
            <div v-if="advancedFilterOpen" class="advanced-filter-panel mt-4">
              <div class="advanced-filter-heading">
                <span><i class="fa-solid fa-sliders mr-2 text-blue-500"></i>高级筛选</span>
                <button type="button" class="clear-advanced-filter" @click="clearAdvancedFilters">清除筛选</button>
              </div>
              <div class="advanced-filter-grid">
                <label class="filter-field">
                  <span>设备型号</span>
                  <select v-model="advancedFilters.deviceModel" class="filter-select">
                    <option value="">全部型号</option>
                    <option v-for="model in equipmentModels" :key="model.value" :value="model.value">{{ model.value }} · {{ model.label }}</option>
                  </select>
                </label>
                <label class="filter-field">
                  <span>知识空间</span>
                  <select v-model="advancedFilters.libraryId" class="filter-select">
                    <option value="">全部空间</option>
                    <option v-for="library in libraries" :key="rowText(library, ['id'])" :value="rowText(library, ['id'])">{{ rowText(library, ['name'], '未命名空间') }}</option>
                  </select>
                </label>
                <label class="filter-field">
                  <span>文件类型</span>
                  <select v-model="advancedFilters.fileType" class="filter-select">
                    <option value="">全部类型</option>
                    <option value="PDF">PDF</option>
                    <option value="WORD">Word</option>
                    <option value="SPREADSHEET">Excel 表格</option>
                    <option value="PRESENTATION">PowerPoint</option>
                    <option value="TXT">TXT</option>
                    <option value="IMAGE">图片</option>
                  </select>
                </label>
              </div>
            </div>
          </div>
        </section>

        <!-- 指标卡区 -->
        <section class="grid grid-cols-2 md:grid-cols-5 gap-4">
          <div v-for="metric in metrics" :key="metric.label" class="glass-panel p-3 border flex items-center gap-3" :class="[metric.border, metric.wrapperBg]">
            <div class="w-10 h-10 rounded flex items-center justify-center text-xl shrink-0" :class="[metric.bg, metric.color]">
              <i class="fa-solid" :class="metric.icon"></i>
            </div>
            <div>
              <div class="text-gray-500 text-xs">{{ metric.label }}</div>
              <div class="text-xl font-bold text-gray-800">
                {{ metric.value }} <span class="text-xs font-normal text-gray-500">{{ metric.unit }}</span>
              </div>
            </div>
          </div>
        </section>

        <!-- 核心三栏布局 -->
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start pb-6">

          <!-- 左侧：知识空间导航 -->
          <aside class="col-span-3 glass-panel p-4 flex flex-col h-[500px]">
            <div class="flex items-center justify-between mb-4">
              <h2 class="font-bold text-gray-800 text-sm">知识空间导航</h2>
              <button @click="$router.push({ name: 'KnowledgeItemCreate' })" class="text-xs text-blue-600 hover:bg-blue-50 px-2 py-1 rounded transition" title="上传知识文档，提交后由管理员审核">
                <i class="fa-solid fa-upload mr-1"></i>上传知识
              </button>
            </div>
            <div class="relative mb-3">
              <i class="fa-solid fa-search absolute left-3 top-1/2 -translate-y-1/2 text-gray-400 text-xs"></i>
              <input v-model="spaceFilter" type="text" class="w-full bg-gray-50 border border-gray-200 rounded-lg pl-8 pr-3 py-2 text-sm text-gray-700 outline-none focus:border-blue-400 focus:ring-2 focus:ring-blue-100 transition" placeholder="过滤分类...">
            </div>
            <div v-if="loadingDocs" class="flex-1 flex items-center justify-center text-xs text-gray-400">
              <i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载知识空间…
            </div>
            <div v-else-if="loadError" class="flex-1 flex items-center justify-center px-4 text-center text-xs text-red-500" role="alert">
              {{ loadError }}
            </div>
            <div v-else class="flex-1 overflow-y-auto space-y-1 pr-1">
              <button
                v-for="cat in categories"
                :key="cat.id"
                class="w-full text-left p-2 rounded transition flex items-center justify-between group"
                :class="activeCategoryId === cat.id ? 'bg-blue-50 text-blue-600 font-medium' : 'text-gray-600 hover:bg-blue-50 hover:text-blue-600'"
                @click="selectCategory(cat)"
              >
                <div class="flex items-center gap-2">
                  <i class="fa-solid w-4 text-center transition group-hover:text-blue-500" :class="activeCategoryId === cat.id ? 'fa-folder-open text-blue-500' : 'fa-folder text-gray-400'"></i>
                  <span class="text-sm">{{ cat.name }}</span>
                </div>
                <span class="text-xs" :class="activeCategoryId === cat.id ? 'text-blue-400' : 'text-gray-400'">{{ cat.countStr }}</span>
              </button>
              <div v-if="categories.length === 0" class="py-6 text-center text-xs text-gray-400">暂无知识空间，点击右上角"新建"创建。</div>
            </div>
          </aside>

          <!-- 中间：推荐知识 -->
          <section class="col-span-6 glass-panel p-4 h-[500px] overflow-y-auto">
            <div class="flex items-center justify-between mb-2">
              <h2 class="font-bold text-gray-800 text-sm flex items-center gap-2">推荐知识</h2>
              <div class="flex gap-1 bg-white rounded-lg p-0.5 border border-gray-200 shadow-sm">
                <button
                  class="px-3 py-1 rounded-md text-xs transition"
                  :class="activeTab === 'latest' ? 'font-bold bg-blue-50 text-blue-600 border border-blue-100' : 'font-medium text-gray-500 hover:text-blue-600'"
                  @click="activeTab = 'latest'"
                >最新上传</button>
                <button
                  class="px-3 py-1 rounded-md text-xs transition"
                  :class="activeTab === 'hot' ? 'font-bold bg-blue-50 text-blue-600 border border-blue-100' : 'font-medium text-gray-500 hover:text-blue-600'"
                  @click="activeTab = 'hot'"
                >高频调用</button>
              </div>
            </div>

            <div class="space-y-3 mt-2">
              <div v-for="rec in recommendations" :key="rec.id" class="flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group cursor-pointer" @click="openDetail(rec.id)">
                <div class="w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0" :class="[rec.iconBg, rec.iconColor]">
                  <i class="fa-solid" :class="rec.icon"></i>
                </div>
                <div class="flex-1 min-w-0">
                  <div class="flex items-center gap-2 mb-1">
                    <h4 class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition">{{ rec.title }}</h4>
                    <span class="bg-blue-50 text-blue-600 text-[10px] px-1 rounded border border-blue-100">高频</span>
                  </div>
                  <p v-if="rec.summary" class="text-xs text-gray-500 truncate mb-2">{{ rec.summary }}</p>
                </div>
              </div>
              <div v-if="loadingDocs" class="py-10 text-center text-xs text-gray-400">
                <i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载推荐知识…
              </div>
              <div v-else-if="recommendations.length === 0" class="py-10 text-center text-xs text-gray-400">
                暂无可推荐的知识文档，请先新建条目或上传文档。
              </div>
            </div>
          </section>

          <!-- 右侧：关联知识图谱 -->
          <aside class="col-span-3 glass-panel p-4 flex flex-col h-[500px]">
            <div class="flex items-center justify-between mb-4">
              <h2 class="font-bold text-gray-800 text-sm">关联知识图谱</h2>
              <button class="text-gray-400 hover:text-blue-600 transition"><i class="fa-solid fa-expand text-sm"></i></button>
            </div>

            <div class="flex-1 bg-gray-50/80 rounded-xl border border-gray-200 relative overflow-hidden flex items-center justify-center">
              <div class="absolute inset-0 opacity-50" style="background-image: radial-gradient(#d1d5db 1px, transparent 1px); background-size: 20px 20px;"></div>

              <!-- 真实知识图谱 (echarts 渲染 getKnowledgeGraph 数据) -->
              <div ref="graphRef" class="absolute inset-0 z-10"></div>

              <div v-if="graphState !== 'ready'" class="absolute inset-0 z-20 flex items-center justify-center bg-white/85 px-6 text-center text-xs text-gray-500" aria-live="polite">
                <span v-if="graphState === 'loading'"><i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载知识关系图谱…</span>
                <span v-else>{{ graphMessage }}</span>
              </div>

              <div class="absolute bottom-4 left-4 text-xs font-medium text-gray-500 bg-white/90 px-2 py-1 rounded shadow-sm border border-gray-200 z-20">
                <span class="inline-block w-2 h-2 rounded-full bg-blue-600 mr-1"></span>核心设备
                <span class="inline-block w-2 h-2 rounded-full bg-blue-400 ml-2 mr-1"></span>故障现象
              </div>
            </div>
          </aside>

        </div>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { echarts, type ECharts } from '@/charts/echarts'
import type { ECElementEvent } from 'echarts/core'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

const router = useRouter()

// === 多模态检索状态 ===
const searchQuery = ref('')
const fileInputRef = ref<HTMLInputElement | null>(null)
const imageFile = ref<File | null>(null)
const imagePreviewUrl = ref<string>('')
const searching = ref(false)
const searchError = ref('')

const triggerImageUpload = () => {
  fileInputRef.value?.click()
}

const handleImageSelected = (event: Event) => {
  const target = event.target as HTMLInputElement
  if (target.files && target.files.length > 0) {
    const file = target.files[0]
    const validation = validateImageFile(file)
    if (!validation.ok) {
      searchError.value = validation.message
      target.value = ''
      return
    }
    searchError.value = ''
    imageFile.value = file
    // 生成本地预览地址
    if (imagePreviewUrl.value) URL.revokeObjectURL(imagePreviewUrl.value)
    imagePreviewUrl.value = URL.createObjectURL(file)
  }
}

const clearImage = () => {
  imageFile.value = null
  if (imagePreviewUrl.value) URL.revokeObjectURL(imagePreviewUrl.value)
  imagePreviewUrl.value = ''
  if (fileInputRef.value) fileInputRef.value.value = ''
}

// === 图片校验 (10MB / JPG-PNG-WEBP) ===
function validateImageFile(file: File) {
  if (!/^image\/(png|jpe?g|webp)$/i.test(file.type)) {
    return { ok: false, message: '仅支持 JPG / PNG / WEBP 格式的图片' }
  }
  if (file.size > 10 * 1024 * 1024) {
    return { ok: false, message: '图片大小不能超过 10MB' }
  }
  return { ok: true, message: '' }
}

// === 真实数据 ===
type DataRow = Record<string, unknown>

const documents = ref<DataRow[]>([])
const libraries = ref<DataRow[]>([])
const equipmentModels = ref<Array<{ value: string; label: string }>>([])
const loadingDocs = ref(true)
const loadError = ref('')
const activeCategoryId = ref('all')
const spaceFilter = ref('')
const activeTab = ref<'latest' | 'hot'>('latest')
const advancedFilterOpen = ref(false)
const advancedFilters = ref({ deviceModel: '', libraryId: '', fileType: '' })

const SESSION_KEY = 'aifix:knowledge-search-session'
const STATS_KEY = 'aifix:knowledge-search-stats'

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
  if (metadata && typeof metadata === 'object' && !Array.isArray(metadata)) return metadata as DataRow
  return {}
}

function docId(doc: DataRow) {
  return rowText(doc, ['id', 'documentId', 'sourceId', 'knowledgeCode'], '')
}

function docTitle(doc: DataRow) {
  return rowText(doc, ['title', 'fileName', 'name'], '知识文档')
}

function docType(doc: DataRow) {
  return rowText(doc, ['fileType', 'type', 'sourceType'], '知识文档')
}

function docSummary(doc: DataRow) {
  const metadata = docMetadata(doc)
  return rowText(metadata, ['summary', 'snippet', 'content'], rowText(doc, ['summary', 'content', 'snippet'], ''))
}

function docDate(doc: DataRow) {
  return rowText(doc, ['createdAt', 'updatedAt', 'createTime'], '')
}

function docLibraryName(doc: DataRow) {
  const metadata = docMetadata(doc)
  const fromMetadata = rowText(metadata, ['libraryName', 'knowledgeBaseName'], '')
  if (fromMetadata) return fromMetadata
  const sourceType = String(doc.sourceType ?? '')
  const libraryMatch = sourceType.match(/^LIBRARY:(\d+)$/)
  if (libraryMatch) {
    const library = libraries.value.find((item) => rowText(item, ['id']) === libraryMatch[1])
    if (library) return rowText(library, ['name'], '')
  }
  return ''
}

function docCategory(doc: DataRow) {
  const metadata = docMetadata(doc)
  const fromMetadata = rowText(metadata, ['category'], '')
  if (fromMetadata) return fromMetadata
  const knowledgeType = rowText(metadata, ['knowledgeType'], '')
  if (knowledgeType && CATEGORY_BUCKETS) {
    const bucket = CATEGORY_BUCKETS.find((item) => item.pattern.test(knowledgeType))
    if (bucket) return bucket.name
  }
  const type = docType(doc)
  if (/案例|CASE/i.test(type)) return '故障案例库'
  if (/指引|SOP|规程|流程/i.test(type)) return '标准作业指引(SOP)'
  return '设备维修手册'
}

function formatCount(value: number) {
  if (!Number.isFinite(value)) return '0'
  if (value >= 10000) return `${(value / 1000).toFixed(1)}k`
  if (value >= 1000) return `${(value / 1000).toFixed(1)}k`
  return String(value)
}

function formatNumber(value: number) {
  if (!Number.isFinite(value)) return '0'
  return value.toLocaleString('zh-CN')
}

// === 指标卡 5 项 ===
const searchStats = ref({ weekSearches: 0, hitRate: 0 })

function readLocalSearchStats() {
  try {
    const parsed = JSON.parse(localStorage.getItem(STATS_KEY) || '[]')
    const entries: Array<{ day: string; total: number; hit: number }> = Array.isArray(parsed) ? parsed : []
    const today = new Date()
    const weekStart = new Date(today.getTime() - 6 * 24 * 60 * 60 * 1000).toISOString().slice(0, 10)
    const recent = entries.filter((entry) => entry && entry.day >= weekStart)
    const weekSearches = recent.reduce((sum, entry) => sum + (Number(entry.total) || 0), 0)
    const hits = recent.reduce((sum, entry) => sum + (Number(entry.hit) || 0), 0)
    return { weekSearches, hitRate: weekSearches > 0 ? Math.round((hits / weekSearches) * 1000) / 10 : 0 }
  } catch {
    return { weekSearches: 0, hitRate: 0 }
  }
}

function recordSearchStat(hit: boolean) {
  try {
    const today = new Date().toISOString().slice(0, 10)
    const parsed = JSON.parse(localStorage.getItem(STATS_KEY) || '[]')
    const entries: Array<{ day: string; total: number; hit: number }> = Array.isArray(parsed) ? parsed : []
    const current = entries.find((entry) => entry && entry.day === today) || { day: today, total: 0, hit: 0 }
    current.total += 1
    if (hit) current.hit += 1
    const merged = [current, ...entries.filter((entry) => entry && entry.day !== today)].slice(0, 14)
    localStorage.setItem(STATS_KEY, JSON.stringify(merged))
    const local = readLocalSearchStats()
    if (searchStats.value.weekSearches === 0) searchStats.value.weekSearches = local.weekSearches
    if (searchStats.value.hitRate === 0) searchStats.value.hitRate = local.hitRate
  } catch {
    // 本地统计失败不影响检索主流程
  }
}

function firstNumber(record: DataRow | null | undefined, keys: string[]): number | null {
  if (!record) return null
  for (const key of keys) {
    const value = record[key]
    if (value === undefined || value === null || value === '') continue
    const number = Number(value)
    if (Number.isFinite(number)) return number
  }
  return null
}

async function loadSearchStats() {
  try {
    const overview = unwrap(await api.getUserOverview()) as DataRow | null
    const week = firstNumber(overview, ['knowledgeWeekSearches', 'weekSearchCount', 'weekQueryCount', 'searchWeekCount'])
    const rate = firstNumber(overview, ['knowledgeHitRate', 'hitRate', 'searchHitRate'])
    if (week !== null) searchStats.value.weekSearches = week
    if (rate !== null) searchStats.value.hitRate = rate
  } catch {
    // 后端暂无统计接口时使用本地真实检索行为统计
  }
  const local = readLocalSearchStats()
  if (searchStats.value.weekSearches === 0) searchStats.value.weekSearches = local.weekSearches
  if (searchStats.value.hitRate === 0) searchStats.value.hitRate = local.hitRate
}

const caseCount = computed(() => documents.value.filter((doc) => /案例|CASE/i.test(`${docType(doc)}${docTitle(doc)}`)).length)
const guideCount = computed(() => documents.value.filter((doc) => /流程|指引|规程|手册|SOP|作业/i.test(`${docType(doc)}${docTitle(doc)}`)).length)

const metrics = computed(() => [
  { label: '知识条目数', value: formatNumber(documents.value.length), unit: '条', icon: 'fa-file-lines', color: 'text-blue-500', bg: 'bg-blue-100', border: 'border-blue-100', wrapperBg: 'bg-blue-50/50' },
  { label: '案例库', value: formatNumber(caseCount.value), unit: '条', icon: 'fa-list-check', color: 'text-orange-500', bg: 'bg-orange-100', border: 'border-orange-100', wrapperBg: 'bg-orange-50/50' },
  { label: '作业指引', value: formatNumber(guideCount.value), unit: '条', icon: 'fa-suitcase-medical', color: 'text-red-500', bg: 'bg-red-100', border: 'border-red-100', wrapperBg: 'bg-red-50/50' },
  { label: '本周检索', value: formatNumber(searchStats.value.weekSearches), unit: '次', icon: 'fa-calendar-plus', color: 'text-indigo-500', bg: 'bg-indigo-100', border: 'border-indigo-100', wrapperBg: 'bg-indigo-50/50' },
  { label: '知识命中率', value: searchStats.value.hitRate.toFixed(1), unit: '%', icon: 'fa-bullseye', color: 'text-teal-500', bg: 'bg-teal-100', border: 'border-teal-100', wrapperBg: 'bg-teal-50/50' }
])

// === 分类侧栏与知识空间 ===
const CATEGORY_BUCKETS = [
  { name: '设备维修手册', pattern: /手册|PDF|DOCX?|WORD|规范|指南/i },
  { name: '故障案例库', pattern: /案例|CASE/i },
  { name: '标准作业指引(SOP)', pattern: /指引|SOP|规程|流程|作业/i }
]

function bucketFor(doc: DataRow) {
  const text = `${docType(doc)}${docTitle(doc)}${docCategory(doc)}`
  const bucket = CATEGORY_BUCKETS.find((item) => item.pattern.test(text))
  return bucket ? bucket.name : '设备维修手册'
}

const categories = computed(() => {
  const list: Array<{ id: string; name: string; countStr: string }> = [
    { id: 'all', name: '全部知识空间', countStr: formatCount(documents.value.length) }
  ]
  const usedNames = new Set<string>()
  for (const library of libraries.value) {
    const id = rowText(library, ['id'], '')
    const name = rowText(library, ['name'], '未命名知识空间')
    const matched = documents.value.filter((doc) => docLibraryName(doc) === name || docCategory(doc) === name || String(doc.sourceType || '') === `LIBRARY:${id}`).length
    list.push({ id, name, countStr: formatCount(matched) })
    usedNames.add(name)
  }
  for (const bucket of CATEGORY_BUCKETS) {
    if (usedNames.has(bucket.name)) continue
    list.push({
      id: bucket.name,
      name: bucket.name,
      countStr: formatCount(documents.value.filter((doc) => bucket.pattern.test(`${docType(doc)}${docTitle(doc)}`)).length)
    })
  }
  const filter = spaceFilter.value.trim()
  return filter ? list.filter((item) => item.name.includes(filter)) : list
})

// === 推荐知识 ===
const recommendations = computed(() => {
  const filtered = activeCategoryId.value === 'all'
    ? documents.value
    : documents.value.filter((doc) => {
        const active = libraries.value.find((library) => rowText(library, ['id']) === activeCategoryId.value)
        const activeName = active ? rowText(active, ['name']) : ''
        const bucket = CATEGORY_BUCKETS.find((item) => item.name === activeCategoryId.value)
        if (bucket) return bucket.pattern.test(`${docType(doc)}${docTitle(doc)}`)
        if (activeName) return docLibraryName(doc) === activeName || docCategory(doc) === activeName || bucketFor(doc) === activeName
        return docCategory(doc) === activeCategoryId.value || bucketFor(doc) === activeCategoryId.value
      })
  const sorted = [...filtered].sort((a, b) => {
    if (activeTab.value === 'hot') {
      const aIndexed = /INDEXED|SUCCESS|DONE/i.test(rowText(a, ['vectorStatus', 'parseStatus'], '')) ? 1 : 0
      const bIndexed = /INDEXED|SUCCESS|DONE/i.test(rowText(b, ['vectorStatus', 'parseStatus'], '')) ? 1 : 0
      if (aIndexed !== bIndexed) return bIndexed - aIndexed
    }
    return String(docDate(b)).localeCompare(String(docDate(a)))
  })
  return sorted.slice(0, 5).map((doc) => {
    const type = docType(doc)
    let iconBg = 'bg-blue-100'
    let iconColor = 'text-blue-600'
    let icon = 'fa-file-lines'
    if (/案例|CASE/i.test(type)) {
      iconBg = 'bg-orange-100'; iconColor = 'text-orange-600'; icon = 'fa-triangle-exclamation'
    } else if (/指引|SOP|规程|流程|作业/i.test(type)) {
      iconBg = 'bg-teal-100'; iconColor = 'text-teal-600'; icon = 'fa-clipboard-check'
    } else if (/PDF/i.test(type)) {
      iconBg = 'bg-red-100'; iconColor = 'text-red-600'; icon = 'fa-file-pdf'
    }
    return { id: docId(doc), title: docTitle(doc), summary: docSummary(doc), iconBg, iconColor, icon }
  }).filter((item) => Boolean(item.id))
})

function selectCategory(category: { id: string }) {
  activeCategoryId.value = category.id
}

function openDetail(id: string) {
  if (!id) return
  router.push({ name: 'KnowledgeDetail', query: { id } })
}

// === 检索 ===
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
  return /^(https?:|data:image\/|blob:)/i.test(direct) ? direct : ''
}

function normalizeSearchResults(payload: unknown, mode: 'text' | 'image'): DataRow[] {
  const data = unwrap(payload)
  if (mode === 'image' && data && typeof data === 'object' && Array.isArray((data as DataRow).items)) {
    return ((data as DataRow).items as unknown[]).map((item, index) => {
      const row = item as DataRow
      const imageId = rowText(row, ['imageId', 'id'], '')
      return {
        id: `img-${imageId || index}`,
        documentId: rowText(row, ['documentId', 'document_id'], ''),
        imageId,
        chunkId: rowText(row, ['chunkId', 'chunk_id'], ''),
        pageNo: rowText(row, ['pageNo', 'pageNumber', 'page'], ''),
        title: rowText(row, ['fileName', 'sectionTitle', 'title'], `相似图片 ${index + 1}`),
        snippet: '找到与问题相似的现场图片。',
        score: displayScore(row),
        sourceType: rowText(row, ['fileType', 'sourceType'], 'IMAGE'),
        imageUrl: imageUrlFor(row),
        visual: true
      }
    })
  }
  const results = Array.isArray(data) ? data as unknown[] : Array.isArray((data as DataRow)?.results) ? (data as DataRow).results as unknown[] : []
  return results.map((item, index) => {
    const row = item as DataRow
    const sourceType = rowText(row, ['sourceType', 'type', 'fileType'], 'RAG')
    const sourceUrl = rowText(row, ['sourceUrl', 'fileUrl'], '')
    return {
      id: rowText(row, ['documentId', 'id'], `search-${index}`),
      documentId: rowText(row, ['documentId'], ''),
      chunkId: rowText(row, ['chunkId', 'chunk_id'], ''),
      imageId: rowText(row, ['imageId', 'image_id'], ''),
      title: rowText(row, ['title', 'documentTitle', 'fileName', 'source'], '知识检索结果'),
      snippet: truncateText(rowText(row, ['snippet', 'desc', 'summary', 'content', 'text'], '暂无可展示的正文片段，可打开原文继续查看。')),
      score: displayScore(row),
      pageNumber: rowText(row, ['pageNumber', 'pageNo', 'page'], ''),
      sourceType,
      viewerUrl: rowText(row, ['viewerUrl'], sourceUrl),
      imageUrl: imageUrlFor(row),
      highlights: Array.isArray(row.highlights) ? row.highlights : []
    }
  })
}

function saveSession(query: string, mode: 'text' | 'image', results: DataRow[]) {
  try {
    sessionStorage.setItem(SESSION_KEY, JSON.stringify({ query, mode, results }))
  } catch {
    // 会话缓存失败不影响跳转
  }
}

const handleSearch = async () => {
  if (searching.value) return
  const query = searchQuery.value.trim()
  if (!query && !imageFile.value) {
    searchError.value = '请输入设备名称、故障现象或关键词，或上传现场图片后检索。'
    return
  }
  searchError.value = ''
  searching.value = true
  try {
    let payload: unknown
    let mode: 'text' | 'image'
    if (imageFile.value) {
      const validation = validateImageFile(imageFile.value)
      if (!validation.ok) {
        searchError.value = validation.message
        return
      }
      const form = new FormData()
      if (query) form.append('text', query)
      form.append('image', imageFile.value)
      form.append('topK', '12')
      if (advancedFilters.value.deviceModel) form.append('deviceModel', advancedFilters.value.deviceModel)
      mode = 'image'
      payload = await api.searchKnowledgeImage(form)
    } else {
      mode = 'text'
      const searchPayload: DataRow = {
        query,
        mode: 'hybrid',
        searchTypes: ['vector', 'keyword', 'exact'],
        topK: 10,
        withHighlights: true
      }
      if (advancedFilters.value.deviceModel) searchPayload.deviceModel = advancedFilters.value.deviceModel
      if (advancedFilters.value.libraryId) searchPayload.sourceType = `LIBRARY:${advancedFilters.value.libraryId}`
      if (advancedFilters.value.fileType) searchPayload.fileType = advancedFilters.value.fileType
      payload = await api.searchKnowledge(searchPayload)
    }
    const results = normalizeSearchResults(payload, mode)
    recordSearchStat(results.length > 0)
    saveSession(query || '图片检索', mode, results)
    const routeQuery: Record<string, string> = { q: query || '图片检索' }
    if (advancedFilters.value.deviceModel) routeQuery.deviceModel = advancedFilters.value.deviceModel
    if (advancedFilters.value.libraryId) routeQuery.libraryId = advancedFilters.value.libraryId
    if (advancedFilters.value.fileType) routeQuery.fileType = advancedFilters.value.fileType
    router.push({ name: 'KnowledgeSearchResult', query: routeQuery })
  } catch (error) {
    searchError.value = error instanceof Error ? error.message : '检索失败，请稍后重试。'
    ElMessage.error(searchError.value)
  } finally {
    searching.value = false
  }
}

const openAdvancedFilter = () => {
  advancedFilterOpen.value = !advancedFilterOpen.value
}

const clearAdvancedFilters = () => {
  advancedFilters.value = { deviceModel: '', libraryId: '', fileType: '' }
}

// === 知识图谱 ===
const graphRef = ref<HTMLElement | null>(null)
const graphState = ref<'loading' | 'ready' | 'empty' | 'error'>('loading')
const graphMessage = ref('')
let graphChart: ECharts | null = null

const GRAPH_TYPE_COLORS: Record<string, string> = {
  DEVICE: '#2563eb',
  FAULT: '#3b82f6',
  COMPONENT: '#f59e0b',
  ACTION: '#ef4444',
  DOCUMENT: '#9ca3af'
}

function typeLabel(type: string) {
  return { DOCUMENT: '文档', DEVICE: '设备', FAULT: '故障', COMPONENT: '部件', ACTION: '动作' }[String(type || '').toUpperCase()] || '实体'
}

function renderGraph(nodes: DataRow[], edges: DataRow[]) {
  if (!graphRef.value) return
  graphChart = graphChart || echarts.init(graphRef.value)
  const degree = new Map<string, number>()
  for (const edge of edges) {
    const source = String(edge.source ?? '')
    const target = String(edge.target ?? '')
    degree.set(source, (degree.get(source) || 0) + 1)
    degree.set(target, (degree.get(target) || 0) + 1)
  }
  const nodeData = nodes.map((node) => {
    const id = String(node.id ?? '')
    const name = rowText(node, ['name', 'normalizedName'], '未命名实体')
    const type = String(node.type || '')
    const size = Math.min(27, 16 + Math.min(9, (degree.get(id) || 0) * 1.5))
    return {
      id,
      name,
      type,
      typeLabel: typeLabel(type),
      documentId: rowText(node, ['documentId'], ''),
      symbol: 'circle',
      symbolSize: size,
      itemStyle: {
        color: GRAPH_TYPE_COLORS[String(type).toUpperCase()] || '#64748b',
        borderColor: '#ffffff',
        borderWidth: 1.5
      }
    }
  })
  const linkData = edges.map((edge) => ({
    source: String(edge.source ?? ''),
    target: String(edge.target ?? ''),
    predicate: rowText(edge, ['predicate'], '')
  }))
  graphChart.setOption({
    animationDuration: 350,
    animationDurationUpdate: 450,
    tooltip: {
      trigger: 'item',
      confine: true,
      backgroundColor: 'rgba(255,255,255,.97)',
      borderColor: '#d1d5db',
      borderWidth: 1,
      textStyle: { color: '#374151', fontSize: 11 },
      formatter: (params: { dataType?: string; data?: { name?: string; typeLabel?: string } }) => {
        if (!params || params.dataType !== 'node' || !params.data) return ''
        return `<div style="line-height:1.8"><strong>${params.data.name || ''}</strong><br/>类型：${params.data.typeLabel || '实体'}</div>`
      }
    },
    series: [{
      type: 'graph',
      layout: 'force',
      roam: true,
      draggable: true,
      force: { repulsion: 160, edgeLength: [70, 140], gravity: 0.08, friction: 0.2 },
      data: nodeData,
      links: linkData,
      label: { show: true, position: 'right', distance: 6, color: '#4b5563', fontSize: 10 },
      lineStyle: { color: '#d1d5db', width: 1.2, opacity: 0.7, curveness: 0.06 },
      emphasis: {
        focus: 'adjacency',
        itemStyle: { borderColor: '#1d4ed8', borderWidth: 2 },
        lineStyle: { color: '#93c5fd', opacity: 0.9, width: 1.5 },
        label: { color: '#111827', fontWeight: 'bold' }
      }
    }]
  }, true)
  graphChart.off('click')
  graphChart.on('click', (params: ECElementEvent) => {
    const data = params.data as { documentId?: string } | undefined
    if (params.dataType === 'node' && data?.documentId) {
      openDetail(data.documentId)
    }
  })
}

function onWindowResize() {
  graphChart?.resize()
}

async function loadGraph() {
  graphState.value = 'loading'
  graphMessage.value = ''
  try {
    const payload = unwrap(await api.getKnowledgeGraph({ limit: 200 })) as DataRow | null
    const nodes = Array.isArray(payload?.nodes) ? payload.nodes as DataRow[] : []
    const edges = Array.isArray(payload?.edges) ? payload.edges as DataRow[] : []
    if (!nodes.length) {
      graphState.value = 'empty'
      graphMessage.value = '暂无可展示的知识关系，请先审核并解析知识文档。'
      return
    }
    renderGraph(nodes, edges)
    graphState.value = 'ready'
  } catch {
    graphState.value = 'error'
    graphMessage.value = '知识图谱加载失败，请稍后重试。'
  }
}

// === 数据加载 ===
async function loadFilterOptions() {
  try {
    const result = await api.getEquipmentModels()
    equipmentModels.value = asRows(result).map((row) => ({
      value: rowText(row, ['value', 'model', 'deviceModel', 'code']),
      label: rowText(row, ['label', 'name', 'deviceName'], rowText(row, ['value', 'model', 'deviceModel', 'code']))
    })).filter((item) => item.value)
  } catch {
    // 筛选项不可用时不影响基础检索
  }
}

async function loadData() {
  loadingDocs.value = true
  loadError.value = ''
  try {
    const [documentResult, libraryResult] = await Promise.allSettled([
      api.getKnowledgeList({ reviewStatus: 'APPROVED' }) as Promise<unknown>,
      api.getKnowledgeLibraries() as Promise<unknown>
    ])
    if (documentResult.status === 'fulfilled') documents.value = asRows(documentResult.value)
    if (libraryResult.status === 'fulfilled') libraries.value = asRows(libraryResult.value)
    if (documentResult.status === 'rejected' || libraryResult.status === 'rejected') {
      loadError.value = '部分知识数据暂时不可用，可刷新页面重试。'
    }
  } finally {
    loadingDocs.value = false
  }
}

onMounted(() => {
  void loadData()
  void loadFilterOptions()
  void loadSearchStats()
  void loadGraph()
  window.addEventListener('resize', onWindowResize)
})

onBeforeUnmount(() => {
  if (imagePreviewUrl.value) URL.revokeObjectURL(imagePreviewUrl.value)
  window.removeEventListener('resize', onWindowResize)
  graphChart?.dispose()
  graphChart = null
})
</script>

<style scoped>
.glass-panel {
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
}

.search-glow:focus-within {
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.15);
  border-color: #3b82f6;
}

.advanced-filter-panel {
  border: 1px solid #dbeafe;
  border-radius: 14px;
  background: #f8fbff;
  padding: 14px;
  box-shadow: 0 8px 22px rgba(37, 99, 235, .07);
}
.advanced-filter-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #334155;
  font-size: 12px;
  font-weight: 700;
}
.advanced-filter-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 12px;
}
.filter-field {
  display: block;
  color: #64748b;
  font-size: 11px;
}
.filter-select {
  display: block;
  width: 100%;
  margin-top: 5px;
  border: 1px solid #dbe3ee;
  border-radius: 8px;
  background: #fff;
  padding: 8px 9px;
  color: #334155;
  font-size: 12px;
  outline: none;
}
.filter-select:focus { border-color: #60a5fa; box-shadow: 0 0 0 2px rgba(96, 165, 250, .13); }
.clear-advanced-filter {
  color: #64748b;
  font-size: 11px;
}
.clear-advanced-filter:hover { color: #2563eb; }

@media (max-width: 640px) {
  .advanced-filter-grid { grid-template-columns: 1fr; }
}

@keyframes fadeIn {
  from { opacity: 0; transform: scale(0.95); }
  to { opacity: 1; transform: scale(1); }
}
.animate-fade-in {
  animation: fadeIn 0.2s ease-out forwards;
}
</style>
