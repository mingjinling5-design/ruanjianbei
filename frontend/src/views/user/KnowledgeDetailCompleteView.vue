<template>
  <div class="legacy-static-page min-h-screen text-gray-800" :class="{ 'is-iframe-embedded': isEmbedded }">
    <UserTopbar :embedded="isEmbedded" hide-nav :actions="false">
      <template #actions>
        <button id="backPrevious" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20">
          <i class="fa-solid fa-arrow-left mr-1"></i> 返回
        </button>
        <a href="/user/knowledge" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20">
          <i class="fa-solid fa-database mr-1"></i> 知识库
        </a>
      </template>
    </UserTopbar>

      <main class="max-w-[1600px] mx-auto p-4 space-y-4">
        <!-- 文档信息卡片 -->
        <section class="rounded-xl bg-white border border-gray-100 shadow-sm p-5">
          <div class="flex items-start justify-between gap-4">
            <div class="min-w-0 flex-1">
              <div class="flex items-center gap-2 mb-2">
                <span class="text-xs font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded">知识文档</span>
                <span id="fileTypeTag" class="text-xs font-bold text-gray-600 bg-gray-50 px-2 py-0.5 rounded">--</span>
                <span id="vectorTag" class="text-xs font-bold bg-gray-50 px-2 py-0.5 rounded">--</span>
              </div>
              <h1 id="kbTitle" class="text-xl font-extrabold text-gray-900">加载中...</h1>
              <p id="kbSubtitle" class="text-sm text-gray-500 mt-1">--</p>
            </div>
          </div>

          <div class="grid grid-cols-4 gap-3 mt-4">
            <div class="rounded-lg border border-gray-100 p-3">
              <div class="text-xs text-gray-500">文档编号</div>
              <div id="docId" class="font-bold text-gray-900 text-sm mt-0.5">--</div>
            </div>
            <div class="rounded-lg border border-gray-100 p-3">
              <div class="text-xs text-gray-500">文件名</div>
              <div id="fileName" class="font-bold text-gray-900 text-sm mt-0.5 truncate">--</div>
            </div>
            <div class="rounded-lg border border-gray-100 p-3">
              <div class="text-xs text-gray-500">解析状态</div>
              <div id="parseStatus" class="font-bold text-gray-900 text-sm mt-0.5">--</div>
            </div>
            <div class="rounded-lg border border-gray-100 p-3">
              <div class="text-xs text-gray-500">向量状态</div>
              <div id="vectorStatus" class="font-bold text-gray-900 text-sm mt-0.5">--</div>
            </div>
          </div>
        </section>

        <!-- PDF查看器 -->
        <section class="rounded-xl bg-white border border-gray-100 shadow-sm overflow-hidden">
          <div class="px-5 py-3 border-b border-gray-100 flex items-center justify-between">
            <h2 class="font-bold text-gray-900"><i class="fa-solid fa-file-pdf mr-2 text-red-500"></i>文档原文</h2>
            <div class="flex items-center gap-2 text-xs text-gray-500">
              <span id="loadingStatus">正在加载文档...</span>
            </div>
          </div>
          <div id="pdfViewerContainer" class="p-2">
            <div class="pdf-container bg-gray-50">
              <iframe id="pdfViewer" src="" allowfullscreen></iframe>
            </div>
          </div>
          <div id="textContent" class="hidden p-5">
            <pre class="whitespace-pre-wrap text-sm text-gray-700 leading-7 bg-gray-50 p-4 rounded-lg max-h-[800px] overflow-y-auto"></pre>
          </div>
        </section>

        <div id="errorBox" class="hidden rounded-xl border border-red-100 bg-red-50 p-5 text-sm text-red-600"></div>
      </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import UserTopbar from '@/components/user/UserTopbar.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

/** 工作台容器内 iframe 打开时隐藏本页顶部导航，避免工作台内出现第二套标题栏。 */
const isEmbedded = window.self !== window.top

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "KnowledgeDetailCompleteView-inline-3.js", source: "const params = new URLSearchParams(location.search);\r\n    const documentId = params.get('id') || '';\r\n    const pageNumber = params.get('page') || '';\r\n    const chunkId = params.get('chunkId') || '';\r\n    const highlight = params.get('highlight') || '';\r\n\r\n    function byId(id) {\r\n      return document.getElementById(id);\r\n    }\r\n\r\n    function escapeHtml(value) {\r\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n        '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;'\r\n      }[char]));\r\n    }\r\n\r\n    function unwrap(response) {\r\n      return response && typeof response === 'object' && 'data' in response ? response.data : response;\r\n    }\r\n\r\n    // 加载PDF或原文文件\r\n    async function loadPdfViewer(docId) {\r\n      const pdfViewer = byId('pdfViewer');\r\n      const textContent = byId('textContent');\r\n      const pdfViewerContainer = byId('pdfViewerContainer');\r\n      const loadingStatus = byId('loadingStatus');\r\n\r\n      const targetDocId = docId || documentId;\r\n      const token = window.MaintenanceApi ? await window.MaintenanceApi.ensureAuthToken() : (localStorage.getItem('token') || localStorage.getItem('aifix-token'));\r\n\r\n      try {\r\n        loadingStatus.textContent = '正在获取文档文件...';\r\n        const fileUrl = `/api/knowledge/documents/${encodeURIComponent(targetDocId)}/file`;\r\n        const response = await fetch(fileUrl, {\r\n          headers: token ? { 'Authorization': `Bearer ${token}` } : {}\r\n        });\r\n\r\n        if (response.ok) {\r\n          const contentType = response.headers.get('content-type') || '';\r\n          if (contentType.includes('application/pdf')) {\r\n            const blob = await response.blob();\r\n            const blobUrl = URL.createObjectURL(blob);\r\n            const page = pageNumber || '1';\n            pdfViewer.src = `${blobUrl}#page=${encodeURIComponent(page)}&zoom=page-width`;\n            loadingStatus.textContent = pageNumber ? `已定位到第 ${pageNumber} 页` : 'PDF 文档加载完成';\r\n            setTimeout(() => URL.revokeObjectURL(blobUrl), 600000);\r\n            return 'pdf';\r\n          } else if (contentType.includes('text/')) {\r\n            const text = await response.text();\r\n            pdfViewerContainer.classList.add('hidden');\r\n            textContent.classList.remove('hidden');\r\n            textContent.querySelector('pre').textContent = text;\r\n            loadingStatus.textContent = '文本内容加载完成';\r\n            return 'text';\r\n          } else {\r\n            loadingStatus.textContent = '文件格式不支持内联预览';\r\n            return 'unsupported';\r\n          }\r\n        } else {\r\n          console.warn('文件接口返回 HTTP', response.status);\r\n          loadingStatus.textContent = '文件不可用，尝试加载文档片段...';\r\n          return 'unavailable';\r\n        }\r\n      } catch (error) {\r\n        console.error('加载文件失败:', error);\r\n        loadingStatus.textContent = '文件加载失败，尝试加载 chunk 内容...';\r\n        return 'error';\r\n      }\r\n    }\r\n\r\n    // 加载 chunk 真实内容\r\n    async function loadChunkContent(docId, targetChunkId) {\r\n      const textContent = byId('textContent');\r\n      const pdfViewerContainer = byId('pdfViewerContainer');\r\n      const loadingStatus = byId('loadingStatus');\r\n\r\n      if (!targetChunkId) {\r\n        console.warn('无可用 chunkId，跳过 chunk 内容加载');\r\n        return;\r\n      }\r\n\r\n      try {\r\n        loadingStatus.textContent = '正在加载文档原文内容...';\r\n        const response = await window.MaintenanceApi.getKnowledgeChunkContext(docId, targetChunkId, { before: 2, after: 5 });\r\n        const data = unwrap(response) || {};\r\n\r\n        const targetChunk = data.targetChunk || data.target || {};\r\n        const contextChunks = data.contextChunks || data.chunks || [];\r\n        const allChunks = contextChunks.length > 0 ? contextChunks : [targetChunk];\r\n\r\n        // 拼接所有 chunk 的真实正文\r\n        const fullText = allChunks\r\n          .map(chunk => {\r\n            const text = chunk.chunkText || chunk.text || chunk.content || '';\r\n            const section = chunk.sectionTitle ? `[${chunk.sectionTitle}] ` : '';\r\n            const page = chunk.pageNumber ? `(第${chunk.pageNumber}页) ` : '';\r\n            return text ? `${section}${page}${text}` : '';\r\n          })\r\n          .filter(Boolean)\r\n          .join('\\n\\n');\r\n\r\n        if (fullText.trim()) {\r\n          pdfViewerContainer.classList.add('hidden');\r\n          textContent.classList.remove('hidden');\r\n          textContent.querySelector('pre').textContent = fullText;\r\n          loadingStatus.textContent = `已加载 ${allChunks.length} 个文档片段的真实内容`;\r\n        } else {\r\n          loadingStatus.textContent = '文档片段内容为空';\r\n        }\r\n      } catch (error) {\r\n        console.error('加载 chunk 内容失败:', error);\r\n        loadingStatus.textContent = '加载文档片段内容失败：' + error.message;\r\n      }\r\n    }\r\n\r\n    async function loadDetail() {\r\n      if (!documentId) {\r\n        byId('kbTitle').textContent = '无效的文档编号';\r\n        byId('loadingStatus').textContent = '缺少文档编号参数';\r\n        return;\r\n      }\r\n\r\n      // 支持纯数字id和KB-xxx格式\r\n      let actualDocId = documentId;\r\n      if (/^KB-/i.test(documentId)) {\r\n        try {\r\n          const listResult = await window.MaintenanceApi.listKnowledge();\r\n          const listData = listResult && listResult.data ? listResult.data : listResult;\r\n          if (Array.isArray(listData)) {\r\n            const doc = listData[0];\r\n            if (doc) actualDocId = String(doc.id);\r\n          }\r\n        } catch (e) {\r\n          console.warn('查找文档编号失败:', e);\r\n        }\r\n      }\r\n\r\n      // 1. 调用 viewer API 获取文档元数据（包含 defaultChunkId）\r\n      let viewerData = {};\r\n      let defaultChunkId = null;\r\n      let defaultPage = null;\r\n\r\n      try {\r\n        const viewerResponse = await window.MaintenanceApi.getKnowledgeDocumentViewer(actualDocId);\r\n        viewerData = unwrap(viewerResponse) || {};\r\n\r\n        defaultChunkId = viewerData.defaultChunkId || null;\r\n        defaultPage = viewerData.defaultPageNumber || null;\r\n\r\n        // 填充文档信息卡片\r\n        byId('kbTitle').textContent = viewerData.title || '知识文档';\r\n        byId('kbSubtitle').textContent = viewerData.fileName || '';\r\n        byId('fileTypeTag').textContent = viewerData.fileType || 'PDF';\r\n        byId('vectorTag').textContent = viewerData.vectorStatus || '--';\r\n        byId('docId').textContent = viewerData.documentId || actualDocId;\r\n        byId('fileName').textContent = viewerData.fileName || '--';\r\n        byId('parseStatus').textContent = viewerData.parseStatus || '--';\r\n        byId('vectorStatus').textContent = viewerData.vectorStatus || '--';\r\n\r\n        document.title = `${viewerData.title || '知识详情'} - 智能设备检修系统`;\r\n\r\n        console.log('[知识详情] viewer API 返回:', viewerData);\r\n        console.log('[知识详情] defaultChunkId:', defaultChunkId, 'defaultPage:', defaultPage);\r\n      } catch (error) {\r\n        console.warn('viewer API 调用失败，尝试降级:', error);\r\n        // 降级：从列表接口获取基本信息\r\n        try {\r\n          const listResult = await window.MaintenanceApi.listKnowledge();\r\n          const listData = listResult && listResult.data ? listResult.data : listResult;\r\n          if (Array.isArray(listData)) {\r\n            const doc = listData.find(item => String(item.id) === String(actualDocId));\r\n            if (doc) {\r\n              byId('kbTitle').textContent = doc.title || '知识文档';\r\n              byId('fileTypeTag').textContent = doc.fileType || doc.type || 'PDF';\r\n              byId('vectorTag').textContent = doc.vectorStatus || '--';\r\n              byId('docId').textContent = actualDocId;\r\n              byId('fileName').textContent = doc.title || '--';\r\n              byId('parseStatus').textContent = doc.parseStatus || '--';\r\n              byId('vectorStatus').textContent = doc.vectorStatus || '--';\r\n              document.title = `${doc.title} - 智能设备检修系统`;\r\n            }\r\n          }\r\n        } catch (e) {\r\n          console.warn('获取知识列表失败:', e);\r\n        }\r\n      }\r\n\r\n      // 如果 URL 带了 chunkId 参数，优先使用\r\n      const effectiveChunkId = chunkId || defaultChunkId;\r\n\r\n      // 2. 尝试加载 PDF/原文文件\r\n      const fileResult = await loadPdfViewer(actualDocId);\r\n\r\n      // 3. 如果文件不可用或不支持预览，加载 chunk 真实内容\r\n      if (!['pdf', 'text'].includes(fileResult) && effectiveChunkId) {\r\n        await loadChunkContent(actualDocId, effectiveChunkId);\r\n      } else if (fileResult === 'pdf' || fileResult === 'text') {\r\n        // 文件预览加载成功，状态已在 loadPdfViewer 中设置\r\n      } else if (!effectiveChunkId) {\r\n        byId('loadingStatus').textContent = '该文档暂无可预览的原文或文档片段';\r\n      }\r\n    }\r\n\r\n    byId('backPrevious').onclick = () => {\r\n      if (history.length > 1) history.back();\r\n      else location.href = 'ai知识库.html';\r\n    };\r\n\r\n    // 仅刷新文档信息卡片，避免重载 PDF 打断阅读\r\n    window.__refreshKnowledgeDetailMeta = async function () {\r\n      let targetId = documentId;\r\n      if (/^KB-/i.test(documentId)) {\r\n        try {\r\n          const listResult = await window.MaintenanceApi.listKnowledge();\r\n          const listData = listResult && listResult.data ? listResult.data : listResult;\r\n          if (Array.isArray(listData) && listData[0]) targetId = String(listData[0].id);\r\n        } catch (e) { /* 保持原标题 */ }\r\n      }\r\n      try {\r\n        const viewerResponse = await window.MaintenanceApi.getKnowledgeDocumentViewer(targetId);\r\n        const viewerData = unwrap(viewerResponse) || {};\r\n        byId('kbTitle').textContent = viewerData.title || '知识文档';\r\n        byId('kbSubtitle').textContent = viewerData.fileName || '';\r\n        byId('fileTypeTag').textContent = viewerData.fileType || 'PDF';\r\n        byId('vectorTag').textContent = viewerData.vectorStatus || '--';\r\n        byId('docId').textContent = viewerData.documentId || targetId;\r\n        byId('fileName').textContent = viewerData.fileName || '--';\r\n        byId('parseStatus').textContent = viewerData.parseStatus || '--';\r\n        byId('vectorStatus').textContent = viewerData.vectorStatus || '--';\r\n      } catch (error) {\r\n        console.warn('知识详情元数据刷新失败:', error);\r\n      }\r\n    };\r\n\r\n    loadDetail().catch(error => {\r\n      console.error('页面加载异常:', error);\r\n      byId('loadingStatus').textContent = '页面加载异常';\r\n      byId('errorBox').textContent = error.message || '未知错误';\r\n      byId('errorBox').classList.remove('hidden');\r\n    });" }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
  window.setTimeout(() => {
    const backButton = document.getElementById('backPrevious')
    if (backButton) backButton.onclick = () => {
      if (isEmbedded) {
        window.parent.postMessage({ type: 'aifix:open-workbench-route', route: 'knowledge' }, '*')
        return
      }
      void router.push('/user/knowledge')
    }
  }, 0)
})

useAutoRefresh(() => window.__refreshKnowledgeDetailMeta?.(), { intervalMs: 60_000 })

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background:#f0f2f5; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; }
    .pdf-container { position: relative; width: 100%; height: calc(100vh - 220px); min-height: 720px; overflow: hidden; border-radius: 12px; background: #f8fafc; }
    .pdf-container iframe { width: 100%; height: 100%; border: none; display: block; }
    @media (max-width: 768px) { .pdf-container { height: 68vh; min-height: 460px; } }
</style>