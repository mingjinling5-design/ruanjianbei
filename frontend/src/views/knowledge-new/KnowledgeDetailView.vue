<template>
  <div class="knowledge-detail-page h-screen flex flex-col overflow-hidden bg-[#e5e7eb] text-gray-800">
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6">
      <div class="max-w-[1400px] mx-auto w-full space-y-4">
        <header class="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <div class="flex flex-wrap items-center justify-between gap-4">
            <div class="flex min-w-0 items-center gap-4">
              <button type="button" class="back-button" @click="router.back()">
                <i class="fa-solid fa-arrow-left mr-1"></i>返回
              </button>
              <div class="h-6 w-px bg-gray-200"></div>
              <div class="min-w-0">
                <div class="flex flex-wrap items-center gap-2">
                  <span class="rounded border border-blue-100 bg-blue-50 px-2 py-0.5 text-[10px] font-bold text-blue-600">{{ documentInfo.category }}</span>
                  <h1 class="truncate text-lg font-extrabold text-gray-800">{{ documentInfo.title }}</h1>
                </div>
                <div class="mt-1 text-xs text-gray-400">
                  文档 ID：{{ documentInfo.docId }} · {{ documentInfo.status }}
                  <span v-if="documentInfo.pageNumber"> · 已定位到第 {{ documentInfo.pageNumber }} 页</span>
                </div>
              </div>
            </div>
            <div class="flex flex-wrap gap-2">
              <button type="button" class="secondary-button" @click="copyReference">
                <i class="fa-solid fa-link mr-1"></i>复制引用
              </button>
              <button type="button" class="primary-button" @click="downloadOriginalFile">
                <i class="fa-solid fa-download mr-1"></i>下载原文
              </button>
            </div>
          </div>
        </header>

        <section class="viewer-shell overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
          <div class="flex flex-wrap items-center justify-between gap-3 border-b border-gray-200 bg-gray-50 p-3 text-xs text-gray-600">
            <div class="flex min-w-0 items-center gap-2">
              <i class="fa-solid fa-file-lines text-blue-500"></i>
              <span class="truncate">{{ documentInfo.fileName || '原文文件' }}</span>
              <span v-if="documentInfo.fileType" class="rounded bg-white px-2 py-0.5 text-[10px] font-bold text-gray-500">{{ fileTypeLabel(documentInfo.fileType) }}</span>
            </div>
            <div class="flex items-center gap-3">
              <span v-if="documentInfo.pageNumber" class="location-badge">已定位第 {{ documentInfo.pageNumber }} 页</span>
              <span v-if="readerKind === 'pdf'" class="text-emerald-600"><i class="fa-solid fa-book-open mr-1"></i>PDF 原文阅读</span>
              <span v-else-if="readerKind === 'word'" class="text-blue-600"><i class="fa-solid fa-file-word mr-1"></i>Word 正文阅读</span>
              <span v-else-if="readerKind === 'spreadsheet'" class="text-emerald-600"><i class="fa-solid fa-file-excel mr-1"></i>表格正文阅读</span>
              <span v-else-if="readerKind === 'presentation'" class="text-orange-600"><i class="fa-solid fa-file-powerpoint mr-1"></i>演示文稿阅读</span>
              <span v-else-if="readerKind === 'image'" class="text-violet-600"><i class="fa-solid fa-image mr-1"></i>图片原文</span>
              <span v-else-if="readerKind === 'text'" class="text-slate-600"><i class="fa-solid fa-file-lines mr-1"></i>TXT 正文</span>
              <span v-else>在线预览</span>
            </div>
          </div>

          <div v-if="loading" class="viewer-state">
            <i class="fa-solid fa-spinner fa-spin mr-2"></i>正在加载原文…
          </div>
          <div v-else-if="loadError" class="viewer-state error-state" role="alert">
            <div><i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ loadError }}</div>
            <button type="button" class="retry-button" @click="loadDetail">重试</button>
          </div>
          <div v-else-if="readerKind === 'pdf' && pdfUrl" class="pdf-container">
            <iframe :src="pdfUrl" :title="`${documentInfo.title} 原文`" allowfullscreen></iframe>
          </div>
          <article v-else-if="readerKind === 'word' && documentContent" class="word-document">
            <div class="word-document-heading">
              <div class="word-document-label">WORD DOCUMENT</div>
              <h2>{{ documentInfo.title }}</h2>
              <div class="word-document-meta">{{ documentInfo.fileName }} · {{ documentInfo.status }}</div>
            </div>
            <div class="word-content">
              <template v-for="(paragraph, index) in wordParagraphs" :key="`${index}-${paragraph}`">
                <div v-if="!paragraph" class="word-spacer"></div>
                <p v-else :class="{ 'word-heading': isWordHeading(paragraph, index) }" v-html="highlightHtml(paragraph)"></p>
              </template>
            </div>
          </article>
          <article v-else-if="readerKind === 'spreadsheet' && documentContent" class="spreadsheet-document">
            <div class="office-document-heading"><span>EXCEL 表格</span><strong>{{ documentInfo.title }}</strong></div>
            <div class="spreadsheet-scroll">
              <table>
                <tbody>
                  <tr v-for="(row, rowIndex) in spreadsheetRows" :key="`row-${rowIndex}`">
                    <td v-for="(cell, cellIndex) in row" :key="`cell-${rowIndex}-${cellIndex}`" v-html="highlightHtml(cell)"></td>
                  </tr>
                </tbody>
              </table>
            </div>
          </article>
          <article v-else-if="readerKind === 'presentation' && documentContent" class="presentation-document">
            <div class="office-document-heading"><span>POWERPOINT</span><strong>{{ documentInfo.title }}</strong></div>
            <div v-for="(slide, slideIndex) in presentationSlides" :key="`slide-${slideIndex}`" class="presentation-slide">
              <div class="slide-number">第 {{ slideIndex + 1 }} 页</div>
              <p v-for="(paragraph, paragraphIndex) in slide" :key="`slide-${slideIndex}-${paragraphIndex}`" v-html="highlightHtml(paragraph)"></p>
            </div>
          </article>
          <article v-else-if="readerKind === 'text' && documentContent" class="text-document">
            <div class="text-document-heading">
              <span>TXT 正文</span><strong>{{ documentInfo.title }}</strong>
            </div>
            <pre v-html="highlightHtml(documentContent)"></pre>
          </article>
          <div v-else-if="readerKind === 'image' && imageUrl" class="image-document">
            <img :src="imageUrl" :alt="documentInfo.title">
            <div>{{ documentInfo.fileName || '图片原文' }}</div>
          </div>
          <div v-else-if="documentContent" class="text-fallback">
            <div class="fallback-note">
              <i class="fa-solid fa-circle-info mr-1"></i>
              当前文件格式暂未提供专用阅读器，以下为解析后的正文；如需原始排版请下载原文。
            </div>
            <pre v-html="highlightHtml(documentContent)"></pre>
          </div>
          <div v-else class="viewer-state">
            <i class="fa-solid fa-file-circle-question mr-2"></i>
            {{ fileError || '该文档暂无可在线预览的原文，请下载原文件查看。' }}
          </div>
        </section>

        <section v-if="contextText" class="document-context rounded-xl border border-amber-100 bg-amber-50/70 p-4">
          <div class="mb-2 text-xs font-bold text-amber-900">
            <i class="fa-solid fa-location-crosshairs mr-1"></i>命中片段（辅助定位，不替代原文）
          </div>
          <p class="whitespace-pre-line text-sm leading-7 text-amber-950/80" v-html="highlightHtml(contextText)"></p>
          <div v-if="fileError" class="mt-2 text-xs text-amber-700">{{ fileError }}</div>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import { highlightHtml as renderHighlightHtml, highlightTerms as extractHighlightTerms } from '@/utils/textHighlight'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>
type DocumentInfo = {
  docId: string
  title: string
  fileName: string
  fileType: string
  category: string
  status: string
  pageNumber: string
}

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const loadError = ref('')
const fileError = ref('')
const documentContent = ref('')
const contextText = ref('')
const activeChunkId = ref('')
const highlightText = ref('')
const readerKind = ref<'pdf' | 'word' | 'spreadsheet' | 'presentation' | 'text' | 'image' | 'unknown'>('unknown')
const pdfUrl = ref('')
const pdfObjectUrl = ref('')
const imageUrl = ref('')
const documentInfo = ref<DocumentInfo>({
  docId: '',
  title: '知识文档',
  fileName: '',
  fileType: '',
  category: '知识库',
  status: '--',
  pageNumber: ''
})

function unwrap(value: unknown): unknown {
  if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data
  return value
}

function asRow(value: unknown): DataRow | null {
  const data = unwrap(value)
  return data && typeof data === 'object' && !Array.isArray(data) ? data as DataRow : null
}

function rowText(row: DataRow | null | undefined, keys: string[], fallback = ''): string {
  if (!row) return fallback
  for (const key of keys) {
    const value = row[key]
    if (value !== undefined && value !== null && String(value).trim()) return String(value)
  }
  return fallback
}

function routeValue(key: string): string {
  const value = route.query[key]
  return Array.isArray(value) ? String(value[0] || '') : String(value || '')
}

function escapeHtml(value: unknown) {
  return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char] as string)
}

function escapeRegExp(value: string) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

const highlightTerms = computed(() => {
  return extractHighlightTerms(highlightText.value)
})

function highlightHtml(value: unknown) {
  return renderHighlightHtml(value, highlightText.value, 'document-hit')
}

function documentId() {
  return routeValue('id')
}

function isVisualSearch() {
  return /^(image|visual)$/i.test(routeValue('mode')) || /^(1|true)$/i.test(routeValue('visual'))
}

function categoryFor(doc: DataRow | null) {
  const metadata = doc?.metadata && typeof doc.metadata === 'object' && !Array.isArray(doc.metadata)
    ? doc.metadata as DataRow
    : null
  const category = rowText(metadata, ['category', 'libraryName', 'knowledgeBaseName'], '')
  if (category) return category
  const type = rowText(doc, ['fileType', 'type', 'sourceType'], '')
  if (/案例|CASE/i.test(type)) return '故障案例库'
  if (/SOP|指引|规程|流程/i.test(type)) return '标准作业指引'
  return '设备维修手册'
}

function statusLabel(value: string) {
  if (/INDEXED|SUCCESS|DONE|APPROVED|COMPLETED/i.test(value)) return '已完成'
  if (/PENDING|PROCESSING/i.test(value)) return '处理中'
  if (/FAILED|ERROR/i.test(value)) return '处理失败'
  return value || '--'
}

function fileTypeLabel(value: string) {
  const normalized = value.toUpperCase()
  if (normalized.includes('PDF')) return 'PDF'
  if (normalized.includes('WORD') || normalized.includes('MSWORD') || normalized.includes('DOC')) return 'Word'
  if (normalized.includes('SPREADSHEET') || normalized.includes('EXCEL') || normalized.includes('XLS')) return 'Excel 表格'
  if (normalized.includes('PRESENTATION') || normalized.includes('POWERPOINT') || normalized.includes('PPT')) return 'PowerPoint'
  if (normalized.includes('TXT') || normalized.includes('TEXT') || normalized.includes('CSV') || normalized.includes('MARKDOWN')) return '文本'
  if (normalized.includes('IMAGE') || normalized.includes('PNG') || normalized.includes('JPG') || normalized.includes('JPEG')) return '图片'
  return value
}

function detectFileKind(contentType = ''): 'pdf' | 'word' | 'spreadsheet' | 'presentation' | 'text' | 'image' | 'unknown' {
  const mediaType = contentType.toLowerCase()
  if (mediaType.includes('application/pdf')) return 'pdf'
  if (mediaType.startsWith('image/')) return 'image'
  if (mediaType.includes('text/')) return 'text'
  const type = `${documentInfo.value.fileType} ${documentInfo.value.fileName} ${contentType}`.toLowerCase()
  if (type.includes('pdf')) return 'pdf'
  if (type.includes('spreadsheet') || type.includes('excel') || type.includes('spreadsheetml') || /\.(xlsx?|ods)$/i.test(documentInfo.value.fileName)) return 'spreadsheet'
  if (type.includes('presentation') || type.includes('powerpoint') || type.includes('presentationml') || /\.(pptx?|odp)$/i.test(documentInfo.value.fileName)) return 'presentation'
  if (type.includes('word') || type.includes('docx') || type.includes('msword') || type.includes('wordprocessingml') || /\.(docx?|odt)$/i.test(documentInfo.value.fileName)) return 'word'
  if (type.includes('image') || /\.(png|jpe?g|webp|bmp|gif)$/i.test(documentInfo.value.fileName)) return 'image'
  if (type.includes('txt') || type.includes('csv') || type.includes('markdown') || /\.(txt|md|csv)$/i.test(documentInfo.value.fileName)) return 'text'
  return 'unknown'
}

const wordParagraphs = computed(() => {
  const normalized = documentContent.value.replace(/\r\n?/g, '\n')
  if (!normalized) return []
  return normalized.split('\n').map((line) => line.trim())
})

const spreadsheetRows = computed(() => documentContent.value.replace(/\r\n?/g, '\n').split('\n').filter((line) => line.trim()).map((line) => line.split('\t')))
const presentationSlides = computed(() => documentContent.value.replace(/\r\n?/g, '\n').split(/\n{2,}/).map((slide) => slide.split('\n').map((line) => line.trim()).filter(Boolean)).filter((slide) => slide.length))

function isWordHeading(paragraph: string, index: number) {
  return index === 0 || (/^(第[一二三四五六七八九十百]+[章节篇]|\d+(?:\.\d+)*[、.．])/.test(paragraph) && paragraph.length <= 80)
}

function contextRows(value: DataRow | null): DataRow[] {
  if (!value) return []
  const target = asRow(value.targetChunk) || asRow(value.target)
  const chunks = Array.isArray(value.contextChunks)
    ? value.contextChunks.filter((item): item is DataRow => Boolean(item) && typeof item === 'object')
    : []
  if (chunks.length) return chunks
  return target ? [target] : []
}

function collectContext(value: DataRow | null) {
  return contextRows(value).map((chunk) => {
    const text = rowText(chunk, ['chunkText', 'text', 'content', 'snippet'], '')
    if (!text) return ''
    const section = rowText(chunk, ['sectionTitle', 'section', 'heading'], '')
    const page = rowText(chunk, ['pageNumber', 'pageNo', 'page'], '')
    const prefix = [section, page ? `第${page}页` : ''].filter(Boolean).join(' · ')
    return prefix ? `[${prefix}] ${text}` : text
  }).filter(Boolean).join('\n\n')
}

function contextPage(value: DataRow | null) {
  const target = value ? (asRow(value.targetChunk) || asRow(value.target)) : null
  const first = target || contextRows(value)[0]
  return rowText(first, ['pageNumber', 'pageNo', 'page'], '')
}

function clearPdfUrl() {
  if (pdfObjectUrl.value) URL.revokeObjectURL(pdfObjectUrl.value)
  pdfObjectUrl.value = ''
  pdfUrl.value = ''
  imageUrl.value = ''
}

async function loadOriginalFile(id: string, page: string) {
  const token = localStorage.getItem('token') || localStorage.getItem('aifix-token')
  const response = await fetch(api.getKnowledgeDocumentFileUrl(id), {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  if (!response.ok) {
    fileError.value = `原文接口返回 HTTP ${response.status}`
    return
  }

  const contentType = (response.headers.get('content-type') || '').toLowerCase()
  const kind = detectFileKind(contentType)
  readerKind.value = kind

  if (kind === 'pdf') {
    const blob = await response.blob()
    const rawUrl = URL.createObjectURL(blob)
    pdfObjectUrl.value = rawUrl
    const targetPage = page || '1'
    const pdfSearch = (highlightTerms.value[1] || highlightTerms.value[0] || '').slice(0, 80)
    const searchFragment = pdfSearch ? `&search=${encodeURIComponent(pdfSearch)}` : ''
    pdfUrl.value = `${rawUrl}#page=${encodeURIComponent(targetPage)}&zoom=page-width${searchFragment}`
    return
  }

  if (kind === 'image') {
    const blob = await response.blob()
    const rawUrl = URL.createObjectURL(blob)
    pdfObjectUrl.value = rawUrl
    imageUrl.value = rawUrl
    return
  }

  if (kind === 'word' || kind === 'spreadsheet' || kind === 'presentation') {
    try {
      const parsedResponse = await fetch(api.getKnowledgeDocumentTextUrl(id), {
        headers: token ? { Authorization: `Bearer ${token}` } : {}
      })
      if (parsedResponse.ok) documentContent.value = await parsedResponse.text()
    } catch {
      // 解析正文接口不可用时保留详情接口或命中上下文的正文
    }
    if (!documentContent.value) documentContent.value = contextText.value
    if (!documentContent.value) fileError.value = '办公文档已获取，但后端没有返回可排版的正文内容。'
    return
  }

  if (kind === 'text') {
    documentContent.value = await response.text()
    return
  }

  fileError.value = '当前文件格式不支持浏览器内嵌预览，请下载原文查看。'
}

async function loadDetail() {
  const id = documentId()
  clearPdfUrl()
  loading.value = true
  loadError.value = ''
  fileError.value = ''
  documentContent.value = ''
  contextText.value = ''
  activeChunkId.value = routeValue('chunkId')
  highlightText.value = routeValue('highlight')
  readerKind.value = 'unknown'
  documentInfo.value = {
    docId: id,
    title: '知识文档',
    fileName: '',
    fileType: '',
    category: '知识库',
    status: '--',
    pageNumber: ''
  }

  if (!id) {
    loadError.value = '缺少文档 ID，无法加载知识详情。'
    loading.value = false
    return
  }

  let detail: DataRow | null = null
  let viewer: DataRow | null = null
  try { detail = asRow(await api.getKnowledgeDetail(id)) } catch { /* viewer/file 接口仍可继续 */ }
  try { viewer = asRow(await api.getKnowledgeDocumentViewer(id)) } catch { /* 兼容旧数据 */ }

  const base = viewer || detail
  const metadata = detail?.metadata && typeof detail.metadata === 'object' && !Array.isArray(detail.metadata)
    ? detail.metadata as DataRow
    : null
  const fileName = rowText(viewer, ['fileName'], rowText(detail, ['fileName'], ''))
  documentInfo.value.title = rowText(viewer, ['title'], rowText(detail, ['title', 'name'], fileName || '知识文档'))
  documentInfo.value.fileName = fileName || id
  documentInfo.value.fileType = rowText(viewer, ['fileType', 'mimeType'], rowText(detail, ['fileType', 'type'], ''))
  documentInfo.value.category = categoryFor(base)
  documentInfo.value.status = statusLabel(rowText(viewer, ['vectorStatus', 'parseStatus', 'status'], rowText(detail, ['vectorStatus', 'parseStatus', 'status'], '')))
  documentContent.value = rowText(detail, ['content', 'text', 'summary'], rowText(metadata, ['content', 'text', 'summary'], ''))
  document.title = `${documentInfo.value.title} - 智能设备检修系统`

  const requestedPage = routeValue('page') || routeValue('pageNumber')
  const defaultChunkId = rowText(viewer, ['defaultChunkId', 'chunkId'], '')
  const chunkId = activeChunkId.value || defaultChunkId
  let context: DataRow | null = null
  if (chunkId) {
    activeChunkId.value = chunkId
    try {
      context = asRow(await api.getKnowledgeChunkContext(id, chunkId, { before: 2, after: 5 }))
      contextText.value = isVisualSearch() ? '' : collectContext(context)
    } catch {
      fileError.value = '命中片段接口暂时不可用，仍可直接阅读原文。'
    }
  }

  documentInfo.value.pageNumber = requestedPage || contextPage(context) || rowText(viewer, ['defaultPageNumber', 'pageNumber'], '')

  try {
    await loadOriginalFile(id, documentInfo.value.pageNumber)
  } catch (reason) {
    fileError.value = reason instanceof Error ? reason.message : '原文加载失败，请下载原文件查看。'
  }

  if (!detail && !viewer && !pdfUrl.value && !documentContent.value && !contextText.value) {
    loadError.value = fileError.value || '知识详情加载失败，请稍后重试。'
  }
  loading.value = false
  if (highlightText.value && String(readerKind.value) !== 'pdf') {
    await nextTick()
    document.querySelector('.knowledge-detail-page .document-hit')?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }
}

async function copyReference() {
  try {
    await navigator.clipboard.writeText(`【${documentInfo.value.title}】文档ID：${documentInfo.value.docId}（AI知识库）`)
    ElMessage.success('引用信息已复制')
  } catch {
    ElMessage.error('浏览器不允许复制，请手动记录文档 ID')
  }
}

async function downloadOriginalFile() {
  if (!documentInfo.value.docId) return
  try {
    const token = localStorage.getItem('token') || localStorage.getItem('aifix-token')
    const response = await fetch(api.getKnowledgeDocumentFileUrl(documentInfo.value.docId), {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    })
    if (!response.ok) throw new Error(`原文下载失败（${response.status}）`)
    const blob = await response.blob()
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = documentInfo.value.fileName || `${documentInfo.value.docId}.bin`
    document.body.appendChild(anchor)
    anchor.click()
    anchor.remove()
    URL.revokeObjectURL(url)
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '原文下载失败，请稍后重试。')
  }
}

onMounted(() => { void loadDetail() })
onBeforeUnmount(() => { clearPdfUrl() })
</script>

<style scoped>
.back-button, .secondary-button, .primary-button, .retry-button { border-radius: 8px; font-size: 12px; transition: all .15s; }
.back-button { padding: 6px 9px; color: #64748b; }
.back-button:hover { background: #f1f5f9; color: #2563eb; }
.secondary-button { border: 1px solid #e2e8f0; background: #fff; padding: 7px 11px; color: #475569; }
.secondary-button:hover { border-color: #93c5fd; color: #2563eb; }
.primary-button { background: #2563eb; padding: 7px 11px; color: #fff; box-shadow: 0 3px 8px rgba(37,99,235,.18); }
.primary-button:hover { background: #1d4ed8; }
.retry-button { margin-top: 12px; background: #eff6ff; padding: 7px 12px; color: #2563eb; }
.viewer-shell { min-height: 70vh; }
.location-badge { border-radius: 999px; background: #ecfdf5; padding: 4px 8px; color: #047857; font-size: 10px; font-weight: 700; }
.viewer-state { display: flex; min-height: 420px; align-items: center; justify-content: center; flex-direction: column; padding: 32px; color: #94a3b8; font-size: 13px; text-align: center; }
.error-state { color: #dc2626; }
.pdf-container { width: 100%; height: calc(100vh - 240px); min-height: 720px; background: #f8fafc; padding: 8px; }
.pdf-container iframe { display: block; width: 100%; height: 100%; border: 0; border-radius: 8px; background: #fff; }
.word-document { min-height: 720px; background: #eef1f5; padding: 34px 24px 50px; }
.word-document-heading, .word-content { width: min(850px, 100%); margin: 0 auto; background: #fff; }
.word-document-heading { border-bottom: 1px solid #d9dee7; padding: 48px 68px 24px; }
.word-document-label { color: #2563eb; font-size: 10px; font-weight: 800; letter-spacing: .18em; }
.word-document-heading h2 { margin-top: 12px; color: #1f2937; font-family: Georgia, 'Times New Roman', serif; font-size: 26px; font-weight: 700; line-height: 1.35; }
.word-document-meta { margin-top: 12px; color: #94a3b8; font-size: 11px; }
.word-content { min-height: 550px; padding: 30px 68px 60px; color: #293241; font-family: Calibri, 'Microsoft YaHei', Arial, sans-serif; font-size: 15px; line-height: 1.95; }
.word-content p { margin: 0 0 14px; text-indent: 2em; white-space: pre-wrap; }
.word-content .word-heading { margin-top: 22px; margin-bottom: 10px; color: #1f2937; font-size: 17px; font-weight: 700; text-indent: 0; }
.word-spacer { height: 10px; }
.office-document-heading { display: flex; align-items: baseline; gap: 12px; width: min(1100px, 100%); margin: 0 auto 14px; color: #64748b; font-size: 10px; font-weight: 800; letter-spacing: .12em; }
.office-document-heading strong { color: #1f2937; font-size: 17px; letter-spacing: 0; }
.spreadsheet-document { min-height: 620px; background: #f8fafc; padding: 28px; }
.spreadsheet-scroll { width: min(1100px, 100%); margin: 0 auto; overflow: auto; border: 1px solid #dbe3ee; border-radius: 9px; background: #fff; }
.spreadsheet-scroll table { min-width: 760px; width: 100%; border-collapse: collapse; color: #334155; font-size: 12px; }
.spreadsheet-scroll td { min-width: 110px; border-right: 1px solid #e2e8f0; border-bottom: 1px solid #e2e8f0; padding: 10px 12px; line-height: 1.65; vertical-align: top; white-space: pre-wrap; }
.spreadsheet-scroll tr:first-child td { background: #eff6ff; color: #1e3a8a; font-weight: 700; }
.presentation-document { min-height: 620px; background: #e9eef5; padding: 28px; }
.presentation-slide { position: relative; width: min(900px, 100%); min-height: 220px; margin: 0 auto 20px; border: 1px solid #d5ddea; border-radius: 10px; background: #fff; padding: 46px 60px 40px; box-shadow: 0 8px 20px rgba(15,23,42,.08); }
.presentation-slide .slide-number { position: absolute; top: 14px; right: 18px; color: #94a3b8; font-size: 10px; }
.presentation-slide p { margin: 0 0 14px; color: #293241; font-size: 16px; line-height: 1.8; }
.text-document { min-height: 600px; background: #f8fafc; padding: 24px; }
.text-document-heading { display: flex; align-items: baseline; gap: 12px; width: min(900px, 100%); margin: 0 auto 12px; color: #64748b; font-size: 11px; }
.text-document-heading strong { color: #1f2937; font-size: 16px; }
.text-document pre { width: min(900px, 100%); min-height: 540px; margin: 0 auto; overflow-x: auto; border: 1px solid #e2e8f0; border-radius: 8px; background: #fff; padding: 28px; color: #334155; font-family: Consolas, 'Microsoft YaHei', monospace; font-size: 13px; line-height: 1.9; white-space: pre-wrap; }
.image-document { display: flex; min-height: 620px; align-items: center; justify-content: center; flex-direction: column; gap: 12px; background: #f8fafc; padding: 30px; color: #64748b; font-size: 11px; }
.image-document img { display: block; max-width: min(100%, 1000px); max-height: calc(100vh - 300px); border: 1px solid #e2e8f0; border-radius: 10px; background: #fff; object-fit: contain; box-shadow: 0 8px 24px rgba(15,23,42,.08); }
.text-fallback { min-height: 500px; background: #f8fafc; padding: 18px; }
.fallback-note { margin: 0 auto 12px; max-width: 900px; border: 1px solid #fde68a; border-radius: 9px; background: #fffbeb; padding: 9px 12px; color: #92400e; font-size: 12px; }
.text-fallback pre { max-width: 900px; min-height: 450px; margin: 0 auto; overflow-x: auto; border: 1px solid #e5e7eb; border-radius: 8px; background: #fff; padding: 28px; color: #334155; font: inherit; font-size: 13px; line-height: 1.9; white-space: pre-wrap; }
.document-context { max-width: 1000px; }
:deep(.document-hit) { border-radius: 3px; background: #fde68a; color: #78350f; padding: 0 2px; box-shadow: 0 0 0 1px rgba(245,158,11,.18); }
@media (max-width: 768px) {
  .pdf-container { height: 68vh; min-height: 460px; padding: 4px; }
  .word-document { padding: 12px 8px 24px; }
  .word-document-heading { padding: 28px 24px 18px; }
  .word-document-heading h2 { font-size: 21px; }
  .word-content { padding: 22px 24px 36px; font-size: 14px; }
  .spreadsheet-document, .presentation-document { padding: 16px 8px 24px; }
  .presentation-slide { padding: 40px 24px 28px; }
  .presentation-slide p { font-size: 14px; }
  .text-document { padding: 12px 8px 24px; }
  .text-document pre { padding: 18px; }
  .image-document { min-height: 460px; padding: 18px; }
  .text-fallback { padding: 10px; }
  .text-fallback pre { padding: 18px; }
}
</style>
