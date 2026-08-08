<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden text-gray-800">
    <nav class="bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
        <div class="flex items-center space-x-3">
          <i class="fa-solid fa-cube text-2xl"></i>
          <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
        </div>
        <div class="flex space-x-1 text-sm font-medium">
          <a href="/user/home" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">首页</a>
          <a href="/user/workbench" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">工作台</a>
          <a href="/user/tasks" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">任务中心</a>
                <a href="/user/knowledge" class="px-4 py-2 bg-white/20 rounded cursor-pointer border-b-2 border-white transition">智能知识库</a>
          <a href="/user/devices" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">设备台账</a>
        </div>
        <div class="flex items-center gap-2">
          <a href="/user/knowledge" class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20 transition">
            <i class="fa-solid fa-arrow-left mr-1"></i> 返回知识库
          </a>
        </div>
      </nav>

      <main class="flex-1 overflow-y-auto">
        <div class="max-w-[1500px] mx-auto p-5 space-y-4">
          <section class="rounded-2xl border border-blue-100 bg-white shadow-sm overflow-hidden">
            <div class="bg-blue-50/70 px-6 py-5 border-b border-blue-100">
              <div class="text-xs text-gray-500 mb-2">
                <a href="/user/home" class="hover:text-blue-600">首页</a>
                <span class="mx-1">/</span>
                <a href="/user/knowledge" class="hover:text-blue-600">知识库</a>
                <span class="mx-1">/</span>
                <span class="text-blue-600 font-semibold">知识分类</span>
              </div>
              <div class="flex items-start justify-between gap-4">
                <div>
                  <h1 id="categoryTitle" class="text-2xl font-extrabold text-gray-900">知识分类</h1>
                  <p id="categoryDesc" class="mt-2 text-sm text-gray-500">按检修场景组织知识内容，点击条目可查看完整知识。</p>
                </div>
                <div class="rounded-xl bg-white border border-blue-100 px-4 py-3 text-right">
                  <div class="text-xs text-gray-500">当前分类条目</div>
                  <div class="mt-1 text-2xl font-extrabold text-blue-600"><span id="categoryCount">0</span><span class="text-xs ml-1">条</span></div>
                </div>
              </div>
            </div>

            <div class="grid grid-cols-12 min-h-[650px]">
              <aside class="col-span-12 lg:col-span-3 border-r border-gray-100 bg-slate-50/80 p-4">
                <div class="text-xs font-bold text-gray-500 mb-3">分类目录</div>
                <div id="categoryNav" class="space-y-2"></div>
              </aside>

              <section class="col-span-12 lg:col-span-4 border-r border-gray-100 p-4">
                <div class="flex items-center justify-between mb-3">
                  <h2 class="font-bold text-gray-900">知识条目</h2>
                  <span id="selectedCategoryName" class="text-xs text-blue-600"></span>
                </div>
                <div id="knowledgeItemList" class="space-y-3"></div>
              </section>

              <article class="col-span-12 lg:col-span-5 p-5">
                <div id="knowledgeContentPanel" class="h-full"></div>
              </article>
            </div>
          </section>
        </div>
      </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "KnowledgeCategoryCompleteView-inline-2.js", source: "tailwind.config = {\n      theme: {\n        extend: {\n          colors: {\n            primary: '#16428c',\n            secondary: '#3b82f6',\n            bgGray: '#f0f2f5'\n          }\n        }\n      }\n    }" },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "KnowledgeCategoryCompleteView-inline-4.js", source: "const params = new URLSearchParams(location.search);\n    let activeCategoryId = params.get('id') || 'all';\n    let activeKnowledgeId = params.get('knowledgeId') || '';\n    let allKnowledgeItems = [];\n\n    function byId(id) {\n      return document.getElementById(id);\n    }\n\n    function escapeHtml(value) {\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\n        '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;'\n      }[char]));\n    }\n\n    async function loadKnowledgeFromApi() {\n      try {\n        const result = await window.MaintenanceApi.listKnowledge();\n        const rows = result && result.data ? result.data : result;\n        if (Array.isArray(rows)) {\n          allKnowledgeItems = rows.map(item => ({\n            id: String(item.id || ''),\n            title: item.title || '',\n            category: item.device || item.sourceType || '通用设备',\n            fileType: item.type || item.fileType || '',\n            status: item.status || item.reviewStatus || '',\n            parseStatus: item.parseStatus || '',\n            vectorStatus: item.vectorStatus || '',\n            sourceType: item.sourceType || 'UPLOAD',\n            fileUrl: item.fileUrl || '',\n            createdAt: item.createdAt || ''\n          }));\n        }\n      } catch (error) {\n        console.error('加载知识列表失败:', error);\n      }\n    }\n\n    function buckets() {\n      const manualItems = allKnowledgeItems.filter(item =>\n        item.sourceType === 'UPLOAD' && item.fileType === 'PDF'\n      );\n      const caseItems = allKnowledgeItems.filter(item =>\n        item.sourceType === 'AI_FEEDBACK' || item.sourceType === 'CASE'\n      );\n      const flowItems = allKnowledgeItems.filter(item =>\n        item.sourceType === 'SOP' || item.sourceType === 'FLOW'\n      );\n\n      return [\n        {\n          id: 'all',\n          name: '全部知识',\n          icon: 'fa-database',\n          desc: '所有已入库的知识文档。',\n          items: allKnowledgeItems\n        },\n        {\n          id: 'manual',\n          name: '检修手册',\n          icon: 'fa-folder-open',\n          desc: '设备维修手册、操作指南等文档。',\n          items: manualItems\n        },\n        {\n          id: 'case',\n          name: '故障案例',\n          icon: 'fa-folder',\n          desc: '故障处理案例和经验总结。',\n          items: caseItems\n        },\n        {\n          id: 'flow',\n          name: '标准流程',\n          icon: 'fa-folder',\n          desc: '标准操作流程和规范。',\n          items: flowItems\n        }\n      ];\n    }\n\n    function setRoute(categoryId, knowledgeId) {\n      const query = new URLSearchParams({ id: categoryId });\n      if (knowledgeId) query.set('knowledgeId', knowledgeId);\n      history.replaceState(null, '', `knowledge-category.html?${query.toString()}`);\n    }\n\n    function renderNav() {\n      const rows = buckets();\n      byId('categoryNav').innerHTML = rows.map(bucket => {\n        const active = bucket.id === activeCategoryId;\n        return `\n          <button type=\"button\" data-category-id=\"${escapeHtml(bucket.id)}\" class=\"w-full rounded-xl border p-3 text-left transition ${active ? 'border-blue-200 bg-white text-blue-600 shadow-sm' : 'border-transparent bg-white/60 text-gray-600 hover:border-blue-100 hover:bg-white'}\">\n            <div class=\"flex items-center justify-between gap-2\">\n              <span class=\"font-bold text-sm\"><i class=\"fa-solid ${bucket.icon} mr-2\"></i>${escapeHtml(bucket.name)}</span>\n              <span class=\"text-xs\">${bucket.items.length}</span>\n            </div>\n            <p class=\"mt-1 text-[11px] text-gray-400 leading-5\">${escapeHtml(bucket.desc)}</p>\n          </button>\n        `;\n      }).join('');\n    }\n\n    function renderList() {\n      const bucket = buckets().find(item => item.id === activeCategoryId) || buckets()[0];\n      if (!bucket) return;\n      if (!activeKnowledgeId || !bucket.items.some(item => item.id === activeKnowledgeId)) {\n        activeKnowledgeId = bucket.items[0]?.id || '';\n      }\n      byId('categoryTitle').textContent = bucket.name;\n      byId('categoryDesc').textContent = bucket.desc;\n      byId('categoryCount').textContent = bucket.items.length;\n      byId('selectedCategoryName').textContent = bucket.name;\n      byId('knowledgeItemList').innerHTML = bucket.items.map(item => {\n        const active = item.id === activeKnowledgeId;\n        const statusBadge = item.vectorStatus === 'INDEXED'\n          ? '<span class=\"rounded-full bg-green-50 text-green-600 border border-green-100 px-2 py-0.5 text-[10px]\">已索引</span>'\n          : '<span class=\"rounded-full bg-gray-50 text-gray-600 border border-gray-100 px-2 py-0.5 text-[10px]\">未索引</span>';\n        return `\n          <button type=\"button\" data-knowledge-id=\"${escapeHtml(item.id)}\" class=\"w-full rounded-xl border p-4 text-left transition ${active ? 'border-blue-300 bg-blue-50/70 shadow-sm' : 'border-gray-100 bg-white hover:border-blue-200 hover:shadow-sm'}\">\n            <div class=\"flex items-start justify-between gap-2\">\n              <div class=\"min-w-0\">\n                <h3 class=\"font-bold text-gray-900 text-sm leading-6\">${escapeHtml(item.title)}</h3>\n                <p class=\"mt-1 text-xs text-gray-500\">${escapeHtml(item.category)}</p>\n              </div>\n              ${statusBadge}\n            </div>\n            <p class=\"mt-2 text-xs text-gray-400\">${escapeHtml(item.fileType)} · ${escapeHtml(item.createdAt?.slice(0, 10) || '')}</p>\n          </button>\n        `;\n      }).join('') || '<div class=\"rounded-xl border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400\">该分类暂无知识条目。</div>';\n      renderContent();\n    }\n\n    function renderContent() {\n      const item = allKnowledgeItems.find(row => row.id === activeKnowledgeId);\n      const panel = byId('knowledgeContentPanel');\n      if (!item) {\n        panel.innerHTML = '<div class=\"rounded-xl border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400\">请选择左侧知识条目。</div>';\n        return;\n      }\n      panel.innerHTML = `\n        <div class=\"flex items-start justify-between gap-4\">\n          <div>\n            <div class=\"text-xs font-bold text-blue-600\">知识文档</div>\n            <h2 class=\"mt-2 text-xl font-extrabold text-gray-900 leading-8\">${escapeHtml(item.title)}</h2>\n            <div class=\"mt-3 flex flex-wrap gap-2\">\n              <span class=\"rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600\">${escapeHtml(item.fileType)}</span>\n              <span class=\"rounded-full border border-gray-100 bg-gray-50 px-3 py-1 text-xs font-semibold text-gray-600\">${escapeHtml(item.category)}</span>\n              <span class=\"rounded-full border px-3 py-1 text-xs font-semibold ${item.vectorStatus === 'INDEXED' ? 'border-green-100 bg-green-50 text-green-600' : 'border-gray-100 bg-gray-50 text-gray-600'}\">${item.vectorStatus === 'INDEXED' ? '已索引' : '未索引'}</span>\n            </div>\n          </div>\n        </div>\n        <div class=\"mt-6 grid grid-cols-2 gap-4\">\n          <div class=\"rounded-xl border border-gray-100 bg-slate-50 p-4\">\n            <div class=\"text-xs text-gray-500\">文档编号</div>\n            <div class=\"font-bold text-gray-900 mt-1\">${escapeHtml(item.id)}</div>\n          </div>\n          <div class=\"rounded-xl border border-gray-100 bg-slate-50 p-4\">\n            <div class=\"text-xs text-gray-500\">解析状态</div>\n            <div class=\"font-bold text-gray-900 mt-1\">${escapeHtml(item.parseStatus)}</div>\n          </div>\n          <div class=\"rounded-xl border border-gray-100 bg-slate-50 p-4\">\n            <div class=\"text-xs text-gray-500\">向量状态</div>\n            <div class=\"font-bold text-gray-900 mt-1\">${escapeHtml(item.vectorStatus)}</div>\n          </div>\n          <div class=\"rounded-xl border border-gray-100 bg-slate-50 p-4\">\n            <div class=\"text-xs text-gray-500\">上传时间</div>\n            <div class=\"font-bold text-gray-900 mt-1\">${escapeHtml(item.createdAt?.slice(0, 19) || '--')}</div>\n          </div>\n        </div>\n        <div class=\"mt-6 flex gap-2\">\n          <a href=\"knowledge-detail.html?id=${encodeURIComponent(item.id)}\" class=\"rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700\">\n            <i class=\"fa-solid fa-eye mr-1\"></i> 查看详情\n          </a>\n        </div>\n      `;\n    }\n\n    byId('categoryNav').addEventListener('click', function(e) {\n      const btn = e.target.closest('[data-category-id]');\n      if (!btn) return;\n      activeCategoryId = btn.dataset.categoryId;\n      setRoute(activeCategoryId);\n      renderNav();\n      renderList();\n    });\n\n    byId('knowledgeItemList').addEventListener('click', function(e) {\n      const btn = e.target.closest('[data-knowledge-id]');\n      if (!btn) return;\n      activeKnowledgeId = btn.dataset.knowledgeId;\n      setRoute(activeCategoryId, activeKnowledgeId);\n      renderList();\n    });\n\n    async function init() {\n      await loadKnowledgeFromApi();\n      renderNav();\n      renderList();\n    }\n\n    init();" }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

useAutoRefresh(() => window.location.reload(), { intervalMs: 60_000 })

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background:#f0f2f5; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; }
    ::-webkit-scrollbar { width: 6px; height: 6px; }
    ::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 4px; }
</style>
