<template>
  <Teleport to="body">
    <div
      v-if="modelValue && result"
      class="knowledge-preview-overlay"
      role="presentation"
      @click.self="close"
    >
      <section
        class="knowledge-preview-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="knowledge-preview-title"
      >
        <header class="preview-header">
          <div class="min-w-0">
            <div class="preview-kicker">
              <span>{{ result.visual ? '相似图片' : '知识片段' }}</span>
              <span v-if="result.pageNo">第 {{ result.pageNo }} 页</span>
              <span v-if="result.score">匹配度 {{ result.score }}%</span>
            </div>
            <h2 id="knowledge-preview-title" class="preview-title">{{ result.title }}</h2>
          </div>
          <button class="preview-close" type="button" aria-label="关闭预览" @click="close">
            <i class="fa-solid fa-xmark"></i>
          </button>
        </header>

        <div class="preview-body">
          <div v-if="loading" class="preview-state">
            <i class="fa-solid fa-spinner fa-spin mr-2"></i>正在加载相关内容…
          </div>
          <div v-else-if="loadError" class="preview-state preview-error" role="alert">
            <i class="fa-solid fa-triangle-exclamation mr-2"></i>{{ loadError }}
            <button type="button" class="preview-retry" @click="loadPreview">重试</button>
          </div>
          <template v-else>
            <div v-if="imageSrc" class="preview-image-wrap">
              <img :src="imageSrc" :alt="`${result.title} 图片预览`" class="preview-image">
            </div>

            <div class="preview-section">
              <div class="preview-section-title"><i class="fa-solid fa-crosshairs mr-2"></i>相关内容</div>
              <p class="preview-excerpt" v-html="highlightedSnippetHtml"></p>
            </div>

            <div v-if="contextText && !result.visual" class="preview-section">
              <div class="preview-section-title"><i class="fa-solid fa-align-left mr-2"></i>原文上下文</div>
              <div class="preview-context" v-html="highlightedContextHtml"></div>
            </div>

            <div v-if="relatedImageCount" class="preview-section preview-related">
              <div class="preview-section-title"><i class="fa-solid fa-images mr-2"></i>关联图片 {{ relatedImageCount }} 张</div>
            </div>
          </template>
        </div>

        <footer class="preview-footer">
          <button type="button" class="preview-secondary" @click="copyReference">
            <i class="fa-solid fa-link mr-1"></i>复制引用
          </button>
          <div class="flex items-center gap-2">
            <button type="button" class="preview-secondary" @click="close">继续检索</button>
            <button type="button" class="preview-primary" :disabled="!result.documentId" :title="result.documentId ? '打开原文并定位命中页' : '该命中没有关联文档'" @click="openFullDetail">
              <i class="fa-solid fa-book-open mr-1"></i>打开原文定位
            </button>
          </div>
        </footer>
      </section>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, watch, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import { highlightHtml } from '@/utils/textHighlight'

type DataRow = Record<string, unknown>

type PreviewResult = {
  id?: string
  documentId?: string
  chunkId?: string
  imageId?: string
  title: string
  snippet?: string
  highlightedSnippet?: string
  query?: string
  score?: number
  pageNo?: string
  visual?: boolean
  imageUrl?: string
}

const props = defineProps<{
  modelValue: boolean
  result: PreviewResult | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  'open-detail': [result: PreviewResult]
}>()

const loading = ref(false)
const loadError = ref('')
const detail = ref<DataRow | null>(null)
const context = ref<DataRow | null>(null)
const imageSrc = ref('')
let imageRequestVersion = 0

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

const safeSnippet = computed(() => {
  if (props.result?.visual) return '找到与当前问题相似的现场图片。'
  return props.result?.snippet?.trim() || '暂无相关内容，请打开原文查看。'
})

const highlightedSnippetHtml = computed(() => highlightHtml(
  safeSnippet.value,
  props.result?.query,
  'result-highlight'
))

const contextText = computed(() => {
  const data = context.value
  if (!data) {
    const metadata = detail.value?.metadata
    const metadataRow = metadata && typeof metadata === 'object' && !Array.isArray(metadata) ? metadata as DataRow : null
    return rowText(detail.value, ['content', 'summary'], rowText(metadataRow, ['content', 'summary'], ''))
  }
  const chunks = Array.isArray(data.contextChunks) ? data.contextChunks : []
  const lines = chunks.map((item) => {
    const row = item as DataRow
    return rowText(row, ['chunkText', 'text', 'content', 'snippet'], '')
  }).filter(Boolean)
  return lines.join('\n\n') || rowText(data, ['content', 'summary'], '')
})

const highlightedContextHtml = computed(() => highlightHtml(
  contextText.value,
  props.result?.query,
  'result-highlight'
))

const relatedImageCount = computed(() => {
  const images = context.value?.relatedImages
  return Array.isArray(images) ? images.length : 0
})

function close() {
  emit('update:modelValue', false)
}

function openFullDetail() {
  if (props.result) emit('open-detail', props.result)
}

async function copyReference() {
  const result = props.result
  if (!result) return
  const text = `【${result.title}】${result.documentId ? `文档ID：${result.documentId}` : '相似图片结果'}（AI知识库）`
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('引用信息已复制')
  } catch {
    ElMessage.error('浏览器不允许复制，请手动记录文档标题')
  }
}

function clearImage() {
  imageRequestVersion += 1
  if (imageSrc.value.startsWith('blob:')) URL.revokeObjectURL(imageSrc.value)
  imageSrc.value = ''
}

async function loadImage(imageId: string, requestVersion: number) {
  try {
    const response = await api.getKnowledgeImageFile(imageId)
    const blob = response instanceof Blob ? response : new Blob([response as unknown as BlobPart])
    const url = URL.createObjectURL(blob)
    if (requestVersion !== imageRequestVersion || !props.modelValue) {
      URL.revokeObjectURL(url)
      return
    }
    imageSrc.value = url
  } catch {
    // 图片不可用时保留文本预览，不让整个检索卡片失败。
  }
}

async function loadPreview() {
  const result = props.result
  const documentId = result?.documentId?.trim()
  clearImage()
  detail.value = null
  context.value = null
  loadError.value = ''
  if (!props.modelValue || !result) return
  const requestVersion = imageRequestVersion
  const directImageUrl = result.imageUrl?.trim() || ''
  if (/^(https?:|data:image\/|blob:)/i.test(directImageUrl)) imageSrc.value = directImageUrl
  else if (result.imageId?.trim()) void loadImage(result.imageId, requestVersion)
  if (!documentId) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    detail.value = asRow(await api.getKnowledgeDetail(documentId))
    if (result.chunkId?.trim()) {
      context.value = asRow(await api.getKnowledgeChunkContext(documentId, result.chunkId, { before: 2, after: 2 }))
    }
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '命中上下文加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && props.modelValue) close()
}

watch(() => [props.modelValue, props.result], () => { void loadPreview() }, { immediate: true })
window.addEventListener('keydown', handleKeydown)
onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  clearImage()
})
</script>

<style scoped>
.knowledge-preview-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: rgba(15, 23, 42, .46);
  backdrop-filter: blur(5px);
}
.knowledge-preview-card {
  width: min(760px, 100%);
  max-height: min(86vh, 820px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid rgba(148, 163, 184, .38);
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 25px 70px rgba(15, 23, 42, .28);
}
.preview-header, .preview-footer { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 18px 22px; }
.preview-header { border-bottom: 1px solid #eef2f7; }
.preview-footer { border-top: 1px solid #eef2f7; }
.preview-kicker { display: flex; flex-wrap: wrap; gap: 8px; color: #2563eb; font-size: 11px; font-weight: 700; }
.preview-kicker span { border-radius: 999px; background: #eff6ff; padding: 3px 8px; }
.preview-title { margin-top: 7px; overflow: hidden; color: #172033; font-size: 19px; font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
.preview-close { color: #94a3b8; font-size: 20px; transition: color .15s ease; }
.preview-close:hover { color: #1e40af; }
.preview-body { min-height: 220px; overflow-y: auto; padding: 22px; background: #f8fafc; }
.preview-state { padding: 58px 16px; color: #64748b; text-align: center; font-size: 13px; }
.preview-error { color: #dc2626; }
.preview-retry { margin-left: 12px; border-radius: 8px; background: #fee2e2; padding: 5px 10px; color: #b91c1c; font-size: 12px; }
.preview-image-wrap { display: flex; justify-content: center; margin-bottom: 16px; overflow: hidden; border: 1px solid #e2e8f0; border-radius: 12px; background: #fff; }
.preview-image { max-height: 300px; max-width: 100%; object-fit: contain; }
.preview-section { margin-top: 14px; border: 1px solid #e2e8f0; border-radius: 12px; background: #fff; padding: 15px 16px; }
.preview-section:first-of-type { margin-top: 0; }
.preview-section-title { color: #334155; font-size: 12px; font-weight: 800; }
.preview-excerpt { margin-top: 9px; color: #475569; font-size: 13px; line-height: 1.8; white-space: pre-line; }
.preview-excerpt :deep(.result-highlight) { border-radius: 3px; background: #fef3c7; padding: 0 2px; color: #92400e; font-weight: 700; }
.preview-context { margin-top: 9px; color: #334155; font-size: 13px; line-height: 1.9; white-space: pre-line; }
.preview-note { margin-top: 9px; color: #64748b; font-size: 11px; line-height: 1.6; }
.preview-related { background: #f8fafc; }
.preview-secondary, .preview-primary { border-radius: 9px; padding: 8px 13px; font-size: 12px; transition: all .15s ease; }
.preview-secondary { border: 1px solid #e2e8f0; color: #475569; background: #fff; }
.preview-secondary:hover { border-color: #93c5fd; color: #2563eb; }
.preview-primary { background: #2563eb; color: #fff; box-shadow: 0 4px 10px rgba(37, 99, 235, .18); }
.preview-primary:hover { background: #1d4ed8; }
.preview-primary:disabled { cursor: not-allowed; background: #cbd5e1; box-shadow: none; }
@media (max-width: 640px) {
  .knowledge-preview-overlay { padding: 12px; align-items: flex-end; }
  .knowledge-preview-card { max-height: 92vh; border-radius: 16px 16px 0 0; }
  .preview-header, .preview-footer { padding: 15px; }
  .preview-body { padding: 15px; }
  .preview-footer { align-items: stretch; flex-direction: column; }
  .preview-footer > div { justify-content: flex-end; }
}
</style>
