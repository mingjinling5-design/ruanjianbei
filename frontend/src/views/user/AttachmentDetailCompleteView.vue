<template>
  <div class="legacy-static-page min-h-screen text-gray-800" :class="{ 'is-iframe-embedded': isEmbedded }">
    <UserTopbar :embedded="isEmbedded" hide-nav :actions="false">
      <template #actions>
        <button id="backBtn" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20"><i class="fa-solid fa-arrow-left mr-2"></i>返回工作台</button>
      </template>
    </UserTopbar>
      <main class="max-w-4xl mx-auto p-6">
        <section class="rounded-2xl bg-white border border-gray-100 shadow-sm p-7">
          <div class="text-xs font-bold text-blue-600">附件预览</div>
          <h1 id="fileName" class="text-2xl font-extrabold mt-2">附件加载中</h1>
          <div class="grid grid-cols-3 gap-3 mt-6 text-sm" id="fileMeta"></div>
          <div id="previewBox" class="mt-6 rounded-2xl border border-dashed border-blue-200 bg-blue-50 p-8 text-center text-blue-700">
            <i class="fa-solid fa-file-lines text-5xl"></i>
            <p class="font-bold mt-3">文件卡片预览</p>
            <p class="text-sm mt-2">当前页面展示后端附件信息。图片类文件可在真实对象地址存在时显示预览。</p>
          </div>
        </section>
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

/** 工作台容器内 iframe 打开时隐藏本页顶部导航。 */
const isEmbedded = window.self !== window.top

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "AttachmentDetailCompleteView-inline-3.js", source: "function unwrap(response) {\r\n      return response && response.data !== undefined ? response.data : response;\r\n    }\r\n\r\n    function renderFile(file) {\r\n      fileName.textContent = file.name || file.fileName || file.originalName || file.id || '--';\r\n      const size = Number(file.size || file.fileSize || 0);\r\n      fileMeta.innerHTML = [\r\n        ['文件类型', file.type || file.contentType || file.fileType || '未知类型'],\r\n        ['文件大小', size ? `${Math.max(1, Math.round(size / 1024))} KB` : '--'],\r\n        ['选择时间', file.selectedAt || file.createdAt || file.uploadTime || '--']\r\n      ].map(row => `<div class=\"rounded-xl bg-gray-50 border border-gray-100 p-3\"><span class=\"text-gray-500\">${row[0]}</span><b class=\"block mt-1\">${row[1]}</b></div>`).join('');\r\n    }\r\n\r\n    async function initAttachmentDetail() {\r\n      const id = new URLSearchParams(location.search).get('id') || '';\r\n      try {\r\n        if (!id) throw new Error('缺少附件ID');\r\n        const file = unwrap(await window.MaintenanceApi.getAttachmentDetail(id));\r\n        renderFile({ id, ...(file || {}) });\r\n      } catch (error) {\r\n        renderFile({ id, name: '附件加载失败', type: error.message || '未找到附件', size: 0, selectedAt: '--' });\r\n      }\r\n    }\r\n\r\n    initAttachmentDetail();\r\n    window.__refreshAttachmentDetail = initAttachmentDetail;\r\n    const attachmentBackBtn = document.getElementById('backBtn');\r\n    if (attachmentBackBtn) attachmentBackBtn.onclick = () => { if (parent && parent !== window) { parent.postMessage({ type: 'aifix:open-workbench-route', route: '工作台.html' }, '*'); } else { location.href = '工作台.html'; } };" }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

useAutoRefresh(() => window.__refreshAttachmentDetail?.(), { intervalMs: 60_000 })

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background:#f0f2f5; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; }
</style>
