<template>
  <div class="knowledge-detail-page h-screen flex flex-col overflow-hidden bg-[#e5e7eb] text-gray-800">
    <UserTopbar />

    <main class="flex-1 overflow-y-auto p-4 md:p-6">
      <div class="max-w-[1200px] mx-auto w-full space-y-4">

        <!-- 详情页头部 -->
        <div class="bg-white rounded-xl shadow-sm p-4 flex items-center justify-between border border-gray-200">
          <div class="flex items-center gap-4">
            <button @click="$router.back()" class="text-gray-500 hover:bg-gray-100 px-3 py-1.5 rounded-lg transition">
              <i class="fa-solid fa-arrow-left mr-1"></i>返回
            </button>
            <div class="h-6 w-px bg-gray-200"></div>
            <div>
              <div class="flex items-center gap-2 mb-1">
                <span class="text-[10px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded border border-blue-100">{{ documentInfo.category }}</span>
                <h1 class="text-lg font-bold text-gray-800">{{ documentInfo.title }}</h1>
              </div>
              <div class="text-xs text-gray-400">文档ID: {{ documentInfo.docId }} · 向量化状态: {{ documentInfo.status }}</div>
            </div>
          </div>
          <div class="flex gap-2">
            <button class="bg-white border border-gray-200 text-gray-600 px-3 py-1.5 rounded text-sm hover:bg-gray-50 shadow-sm" @click="copyReference"><i class="fa-solid fa-link"></i> 复制引用</button>
            <button class="bg-blue-600 text-white px-3 py-1.5 rounded text-sm hover:bg-blue-700 shadow-sm" @click="openOriginalFile"><i class="fa-solid fa-download"></i> 下载原文</button>
          </div>
        </div>

        <!-- 文档阅读器区域 -->
        <div class="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden flex flex-col h-[75vh]">
          <div class="bg-gray-50 border-b border-gray-200 p-2 flex items-center justify-between text-xs text-gray-600 shrink-0">
            <div class="flex items-center gap-2 ml-2">
              <i class="fa-solid fa-file-pdf text-red-500"></i>
              <span>{{ documentInfo.fileName }}</span>
            </div>
            <div class="flex items-center gap-4 mr-2">
              <span v-if="documentInfo.pageNumber">第 {{ documentInfo.pageNumber }} 页</span>
              <span v-else>在线预览</span>
              <div class="flex gap-1">
                <button class="p-1 hover:bg-gray-200 rounded"><i class="fa-solid fa-minus"></i></button>
                <span>100%</span>
                <button class="p-1 hover:bg-gray-200 rounded"><i class="fa-solid fa-plus"></i></button>
              </div>
            </div>
          </div>

          <!-- 文档内容区 -->
          <div class="flex-1 bg-gray-100 p-6 overflow-y-auto flex justify-center">
            <div v-if="loading" class="py-20 text-center text-sm text-gray-400">
              <i class="fa-solid fa-spinner fa-spin mr-1"></i>正在加载文档内容…
            </div>
            <div v-else-if="loadError" class="py-20 text-center text-sm text-red-500" role="alert">
              <i class="fa-solid fa-triangle-exclamation mr-1"></i>{{ loadError }}
            </div>
            <!-- 文档内容区/Iframe 容器 (内容来自 viewer/chunk 真实接口) -->
            <div v-else class="bg-white shadow-md w-full max-w-[800px] min-h-[1100px] p-12 text-gray-800">
              <h2 class="text-2xl font-bold text-center mb-8 border-b-2 border-gray-800 pb-4">{{ documentInfo.title }}</h2>
              <div class="space-y-6 text-sm leading-relaxed whitespace-pre-line">
                <p v-if="documentContent">{{ documentContent }}</p>
                <p v-else class="text-gray-400">该文档暂无在线预览内容，可点击右上角"下载原文"查看原始文件。</p>
              </div>
            </div>
          </div>
        </div>

      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import UserTopbar from '@/components/user/UserTopbar.vue'

type DataRow = Record<string, unknown>

const route = useRoute()

const documentInfo = ref({
  docId: '',
  title: '知识文档',
  fileName: '',
  category: '知识库',
  status: '--',
  pageNumber: ''
})
const documentContent = ref('')
const loading = ref(true)
const loadError = ref('')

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

function docMetadata(doc: DataRow): DataRow {
  const metadata = doc.metadata
  return metadata && typeof metadata === 'object' && !Array.isArray(metadata) ? metadata as DataRow : {}
}

function docCategory(doc: DataRow) {
  const metadata = docMetadata(doc)
  const fromMetadata = rowText(metadata, ['category'], '')
  if (fromMetadata) return fromMetadata
  const type = rowText(doc, ['fileType', 'type', 'sourceType'], '')
  if (/案例|CASE/i.test(type)) return '故障案例库'
  if (/指引|SOP|规程|流程/i.test(type)) return '标准作业指引'
  if (/手册|PDF/i.test(type)) return '设备维修手册'
  return '知识库'
}

const copyReference = async () => {
  const text = `【${documentInfo.value.title}】文档ID：${documentInfo.value.docId}（AI知识库）`
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('引用信息已复制')
  } catch {
    ElMessage.error('浏览器未允许复制，请手动复制文档ID')
  }
}

const openOriginalFile = () => {
  if (!documentInfo.value.docId) return
  window.open(api.getKnowledgeDocumentFileUrl(documentInfo.value.docId), '_blank', 'noopener')
}

function collectChunkContent(record: DataRow | null) {
  if (!record) return ''
  const chunks = Array.isArray(record.chunks) ? record.chunks as unknown[] : []
  if (!chunks.length) return ''
  return chunks.map((item) => {
    const row = item as DataRow
    return rowText(row, ['chunkText', 'text', 'content', 'snippet'], '')
  }).filter(Boolean).join('\n\n')
}

async function loadDetail() {
  const id = Array.isArray(route.query.id) ? String(route.query.id[0]) : String(route.query.id || '')
  if (!id) {
    loadError.value = '缺少文档ID，无法加载知识详情。'
    loading.value = false
    return
  }
  loading.value = true
  loadError.value = ''
  documentInfo.value.docId = id
  try {
    const detail = asRow(await api.getKnowledgeDetail(id) as unknown)
    const fileName = rowText(detail, ['fileName'], '')
    documentInfo.value.title = rowText(detail, ['title'], fileName || '知识文档')
    documentInfo.value.fileName = fileName || `${id}.pdf`
    documentInfo.value.category = detail ? docCategory(detail) : '知识库'
    const status = rowText(detail, ['vectorStatus', 'status'], '')
    documentInfo.value.status = /INDEXED|SUCCESS|DONE/i.test(status) ? '已完成' : status || '--'
    const summary = rowText(detail, ['content', 'summary', 'snippet'], '')
    if (summary) documentContent.value = summary

    // 通过 viewer 元数据补充原文件地址与默认 chunk，再拉取 chunk 上下文展示真实内容。
    try {
      const viewer = asRow(await api.getKnowledgeDocumentViewer(id) as unknown)
      const viewerFile = rowText(viewer, ['fileName'], '')
      if (viewerFile && !documentInfo.value.fileName.includes(viewerFile)) documentInfo.value.fileName = viewerFile
      const pageNumber = rowText(viewer, ['defaultPageNumber', 'pageNumber'], '')
      if (pageNumber) documentInfo.value.pageNumber = pageNumber
      const chunkId = rowText(viewer, ['defaultChunkId', 'chunkId'], '')
      if (chunkId) {
        const context = asRow(await api.getKnowledgeChunkContext(id, chunkId, { before: 2, after: 2 }) as unknown)
        const chunkText = collectChunkContent(context)
        if (chunkText) documentContent.value = chunkText
      }
    } catch {
      // viewer 不可用时保留 detail 接口返回的摘要内容
    }
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '知识详情加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadDetail()
})
</script>
