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
        <div class="max-w-[1280px] mx-auto p-5 space-y-5">
          <section class="rounded-2xl border border-blue-100 bg-white shadow-sm overflow-hidden">
            <div class="bg-blue-50/70 px-6 py-5 border-b border-blue-100">
              <div class="text-xs text-gray-500 mb-2">
                <a href="/user/home" class="hover:text-blue-600">首页</a>
                <span class="mx-1">/</span>
                            <a href="/user/knowledge" class="hover:text-blue-600">智能知识库</a>
                <span class="mx-1">/</span>
                <span class="text-blue-600 font-semibold">创建知识库</span>
              </div>
              <div class="flex items-start justify-between gap-4">
                <div>
                  <h1 class="text-2xl font-extrabold text-gray-900">创建知识库</h1>
                  <p class="mt-2 text-sm text-gray-500">为设备类型、故障场景或班组经验建立独立知识库，后续知识条目会挂载到对应空间。</p>
                </div>
                <div class="rounded-xl bg-white border border-blue-100 px-4 py-3 text-right">
                  <div class="text-xs text-gray-500">已有知识库</div>
                  <div class="mt-1 text-2xl font-extrabold text-blue-600"><span id="libraryCount">0</span><span class="text-xs ml-1">个</span></div>
                </div>
              </div>
            </div>

            <div class="grid grid-cols-12 min-h-[640px]">
              <aside class="col-span-12 lg:col-span-4 border-r border-gray-100 bg-slate-50/80 p-5">
                <div class="flex items-center justify-between mb-4">
                  <div>
                    <h2 class="font-bold text-gray-900">当前知识库</h2>
                    <p class="text-xs text-gray-400 mt-1">系统库和本地新增库都会显示在这里</p>
                  </div>
                  <button id="refreshLibrariesBtn" type="button" class="rounded-lg border border-gray-200 bg-white px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50 transition">
                    <i class="fa-solid fa-rotate-right mr-1"></i> 刷新
                  </button>
                </div>
                <div id="libraryList" class="space-y-3"></div>
              </aside>

              <section class="col-span-12 lg:col-span-8 p-6">
                <div class="max-w-3xl">
                  <div class="mb-5">
                    <h2 class="text-xl font-extrabold text-gray-900">知识库信息</h2>
                    <p class="mt-1 text-sm text-gray-500">建议名称直接体现设备或场景，例如“主变压器油温异常库”“水泵振动检修库”。</p>
                  </div>

                  <form id="createLibraryForm" class="space-y-4">
                    <label class="block">
                      <span class="block text-xs font-bold text-gray-500 mb-1">知识库名称 <span class="text-red-500">*</span></span>
                      <input id="libraryName" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="例如：高压水泵检修知识库">
                    </label>

                    <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">设备类型</span>
                        <select id="libraryDeviceType" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100">
                          <option value="通用设备">通用设备</option>
                          <option value="变压器">变压器</option>
                          <option value="断路器">断路器</option>
                          <option value="水泵">水泵</option>
                          <option value="电缆">电缆</option>
                        </select>
                      </label>
                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">维护班组</span>
                        <input id="libraryOwner" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="例如：电气班组">
                      </label>
                    </div>

                    <label class="block">
                      <span class="block text-xs font-bold text-gray-500 mb-1">知识库说明</span>
                      <textarea id="libraryDesc" rows="5" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="说明该知识库收录范围、适用设备、典型故障和维护要求"></textarea>
                    </label>

                    <div id="formFeedback" class="hidden rounded-xl px-4 py-3 text-sm"></div>

                    <div class="flex flex-wrap items-center gap-3 pt-2">
                      <button id="submitCreateLibraryBtn" type="submit" class="rounded-xl bg-blue-600 px-6 py-3 text-sm font-semibold text-white hover:bg-blue-700 transition shadow-sm">
                        <i class="fa-solid fa-folder-plus mr-1"></i> 创建知识库
                      </button>
                      <button id="resetFormBtn" type="button" class="rounded-xl border border-gray-200 bg-white px-5 py-3 text-sm text-gray-600 hover:bg-gray-50 transition">清空</button>
                            <a href="/user/knowledge" class="rounded-xl border border-blue-100 bg-blue-50 px-5 py-3 text-sm font-semibold text-blue-600 hover:bg-blue-100 transition">返回智能知识库</a>
                    </div>
                  </form>

                  <div id="successPanel" class="hidden mt-6 rounded-2xl border border-green-100 bg-green-50 p-5">
                    <div class="flex items-start gap-3">
                      <div class="h-10 w-10 rounded-full bg-green-100 text-green-600 flex items-center justify-center shrink-0">
                        <i class="fa-solid fa-check"></i>
                      </div>
                      <div class="min-w-0">
                        <div class="font-bold text-green-800">知识库已创建</div>
                        <p id="successText" class="mt-1 text-sm text-green-700"></p>
                        <div class="mt-4 flex flex-wrap gap-3">
                          <button id="goAddKnowledgeBtn" type="button" class="rounded-lg bg-green-600 px-4 py-2 text-sm font-semibold text-white hover:bg-green-700 transition">去添加知识条目</button>
                          <button id="createAnotherBtn" type="button" class="rounded-lg border border-green-200 bg-white px-4 py-2 text-sm font-semibold text-green-700 hover:bg-green-50 transition">继续创建知识库</button>
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              </section>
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
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_knowledge_base_data_js from '@/legacy/scripts/knowledge-base-data.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "KnowledgeLibraryCreateCompleteView-inline-2.js", source: "tailwind.config = {\r\n      theme: {\r\n        extend: {\r\n          colors: {\r\n            primary: '#16428c',\r\n            secondary: '#3b82f6',\r\n            bgGray: '#f0f2f5'\r\n          }\r\n        }\r\n      }\r\n    }" },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "knowledge-base-data.js", source: legacy_knowledge_base_data_js },
  { name: "KnowledgeLibraryCreateCompleteView-inline-5.js", source: "let lastCreatedLibrary = null;\r\n\r\n    function byId(id) {\r\n      return document.getElementById(id);\r\n    }\r\n\r\n    function escapeHtml(value) {\r\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n        '&': '&amp;',\r\n        '<': '&lt;',\r\n        '>': '&gt;',\r\n        '\"': '&quot;',\r\n        \"'\": '&#39;'\r\n      }[char]));\r\n    }\r\n\r\n    function setFeedback(message, type = 'info') {\r\n      const el = byId('formFeedback');\r\n      el.textContent = message || '';\r\n      el.classList.toggle('hidden', !message);\r\n      el.className = `rounded-xl px-4 py-3 text-sm ${message ? '' : 'hidden'} ${\r\n        type === 'error'\r\n          ? 'border border-red-100 bg-red-50 text-red-600'\r\n          : 'border border-blue-100 bg-blue-50 text-blue-700'\r\n      }`;\r\n    }\r\n\r\n    function renderLibraries() {\r\n      const libraries = window.KnowledgeBaseData?.getLibraries ? window.KnowledgeBaseData.getLibraries() : [];\r\n      const rows = window.KnowledgeBaseData?.getItems ? window.KnowledgeBaseData.getItems() : [];\r\n      byId('libraryCount').textContent = libraries.length;\r\n      byId('libraryList').innerHTML = libraries.map(item => {\r\n        const count = rows.filter(row => row.knowledgeBaseId === item.id || row.knowledgeBaseName === item.name || row.deviceType === item.deviceType).length;\r\n        const isLocal = item.sourceType === 'LOCAL';\r\n        return `\r\n          <div class=\"rounded-xl border ${isLocal ? 'border-blue-100 bg-white' : 'border-gray-100 bg-white/80'} p-4\">\r\n            <div class=\"flex items-start justify-between gap-3\">\r\n              <div class=\"min-w-0\">\r\n                <div class=\"flex items-center gap-2\">\r\n                  <i class=\"fa-solid ${isLocal ? 'fa-folder-plus text-blue-500' : 'fa-hard-drive text-blue-500'}\"></i>\r\n                  <div class=\"font-bold text-gray-900 truncate\">${escapeHtml(item.name)}</div>\r\n                </div>\r\n                <div class=\"mt-1 text-xs text-gray-400\">${escapeHtml(item.deviceType || '通用设备')} / ${escapeHtml(item.owner || '系统维护')}</div>\r\n              </div>\r\n              <span class=\"shrink-0 rounded-full ${isLocal ? 'bg-blue-50 text-blue-600' : 'bg-gray-100 text-gray-500'} px-2 py-1 text-[10px] font-semibold\">${count} 条</span>\r\n            </div>\r\n            <p class=\"mt-3 text-xs leading-5 text-gray-500\">${escapeHtml(item.desc || '暂无说明')}</p>\r\n          </div>\r\n        `;\r\n      }).join('') || '<div class=\"rounded-xl border border-dashed border-gray-200 bg-white p-8 text-center text-sm text-gray-400\">暂无知识库</div>';\r\n    }\r\n\r\n    function navigateToAddKnowledge(libraryId) {\n      const target = `knowledge-item-create.html?libraryId=${encodeURIComponent(libraryId || '')}`;\n      window.location.href = target;\n    }\n\r\n    function resetForm() {\r\n      byId('createLibraryForm').reset();\r\n      byId('libraryName').classList.remove('field-error');\r\n      setFeedback('');\r\n      byId('successPanel').classList.add('hidden');\r\n      lastCreatedLibrary = null;\r\n      byId('libraryName').focus();\r\n    }\r\n\r\n    document.addEventListener('DOMContentLoaded', async () => {\r\n      await window.KnowledgeBaseData.refresh();\r\n      renderLibraries();\r\n\r\n      byId('createLibraryForm').addEventListener('submit', async event => {\r\n        event.preventDefault();\r\n        const name = byId('libraryName').value.trim();\r\n        if (!name) {\r\n          byId('libraryName').classList.add('field-error');\r\n          setFeedback('请填写知识库名称', 'error');\r\n          byId('libraryName').focus();\r\n          return;\r\n        }\r\n        byId('libraryName').classList.remove('field-error');\r\n        let created;\r\n        try {\r\n          created = await window.KnowledgeBaseData.addLibrary({\r\n            name,\r\n            deviceType: byId('libraryDeviceType').value,\r\n            owner: byId('libraryOwner').value.trim() || '设备管理部',\r\n            desc: byId('libraryDesc').value.trim()\r\n          });\r\n        } catch (error) {\r\n          setFeedback(error.message || '知识库创建失败', 'error');\r\n          return;\r\n        }\r\n        lastCreatedLibrary = created;\r\n        setFeedback('');\r\n        byId('successText').textContent = `「${created.name}」已保存，返回智能知识库后会出现在知识空间列表中。`;\r\n        byId('successPanel').classList.remove('hidden');\r\n        renderLibraries();\r\n      });\r\n\r\n      byId('resetFormBtn').addEventListener('click', resetForm);\r\n      byId('refreshLibrariesBtn').addEventListener('click', async () => {\r\n        await window.KnowledgeBaseData.refresh();\r\n        renderLibraries();\r\n      });\r\n      byId('createAnotherBtn').addEventListener('click', resetForm);\r\n      byId('goAddKnowledgeBtn').addEventListener('click', () => {\r\n        navigateToAddKnowledge(lastCreatedLibrary?.id || 'lib-experience');\r\n      });\r\n    });" }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
    ::-webkit-scrollbar { width: 6px; height: 6px; }
    ::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 4px; }
    ::-webkit-scrollbar-track { background: transparent; }
    .field-error { border-color: #fca5a5 !important; box-shadow: 0 0 0 3px rgba(248, 113, 113, 0.12); }
</style>
