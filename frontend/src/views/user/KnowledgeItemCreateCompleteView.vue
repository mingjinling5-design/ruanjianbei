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
        <div class="max-w-[1320px] mx-auto p-5 space-y-5">
          <section class="rounded-2xl border border-blue-100 bg-white shadow-sm overflow-hidden">
            <div class="bg-blue-50/70 px-6 py-5 border-b border-blue-100">
              <div class="text-xs text-gray-500 mb-2">
                <a href="/user/home" class="hover:text-blue-600">首页</a>
                <span class="mx-1">/</span>
                            <a href="/user/knowledge" class="hover:text-blue-600">智能知识库</a>
                <span class="mx-1">/</span>
                <span class="text-blue-600 font-semibold">新增知识</span>
              </div>
              <div class="flex items-start justify-between gap-4">
                <div>
                  <h1 class="text-2xl font-extrabold text-gray-900">新增知识条目</h1>
                        <p class="mt-2 text-sm text-gray-500">把现场经验、故障处置、检修步骤保存到指定知识库，保存后可被检索和智能对话引用。</p>
                </div>
                <div class="flex gap-2 shrink-0">
                  <a href="/user/knowledge-library-create" class="rounded-xl border border-blue-100 bg-white px-4 py-3 text-sm font-semibold text-blue-600 hover:bg-blue-50 transition">
                    <i class="fa-solid fa-folder-plus mr-1"></i> 创建知识库
                  </a>
                  <button id="refreshLibrariesBtn" type="button" class="rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white hover:bg-blue-700 transition">
                    <i class="fa-solid fa-rotate-right mr-1"></i> 刷新知识库
                  </button>
                </div>
              </div>
            </div>

            <div class="grid grid-cols-12 min-h-[680px]">
              <aside class="col-span-12 lg:col-span-4 border-r border-gray-100 bg-slate-50/80 p-5">
                <div class="flex items-center justify-between mb-4">
                  <div>
                    <h2 class="font-bold text-gray-900">可选知识库</h2>
                    <p class="text-xs text-gray-400 mt-1">点击刷新可读取刚创建的知识库</p>
                  </div>
                  <div class="rounded-full bg-white px-3 py-1 text-xs text-gray-500 border border-gray-100">
                    <span id="libraryCount">0</span> 个
                  </div>
                </div>
                <div id="libraryList" class="space-y-3"></div>
              </aside>

              <section class="col-span-12 lg:col-span-8 p-6">
                <div class="max-w-4xl">
                  <form id="createKnowledgeForm" class="space-y-4">
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
                      <label class="block md:col-span-2">
                        <span class="block text-xs font-bold text-gray-500 mb-1">所属知识库 <span class="text-red-500">*</span></span>
                        <div class="flex gap-2">
                          <select id="knowledgeLibrary" class="flex-1 rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100"></select>
                          <button id="refreshSelectBtn" type="button" class="rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm text-gray-600 hover:bg-gray-50 transition">
                            <i class="fa-solid fa-rotate-right mr-1"></i> 刷新
                          </button>
                        </div>
                      </label>

                      <label class="block md:col-span-2">
                        <span class="block text-xs font-bold text-gray-500 mb-1">知识标题 <span class="text-red-500">*</span></span>
                        <input id="knowledgeTitle" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="例如：高压水泵轴承振动异常处理经验">
                      </label>

                      <div class="md:col-span-2 rounded-2xl border border-dashed border-blue-200 bg-blue-50/60 p-4">
                        <div class="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
                          <div class="min-w-0">
                            <div class="flex items-center gap-2 text-sm font-bold text-blue-800">
                              <i class="fa-solid fa-file-arrow-up"></i>
                              <span>本地上传文件</span>
                            </div>
                            <p id="localUploadHint" class="mt-1 text-xs leading-5 text-blue-700">支持 .txt / .md / .pdf / .docx，上传后自动解析文本并保存为知识。</p>
                          </div>
                          <div class="flex shrink-0 flex-wrap items-center gap-2">
                            <input id="localKnowledgeFileInput" type="file" class="hidden" accept=".txt,.md,.pdf,.docx">
                            <button id="localKnowledgeUploadBtn" type="button" class="rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 transition">
                              <i class="fa-solid fa-upload mr-1"></i> 上传本地文件
                            </button>
                          </div>
                        </div>
                      </div>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">设备类型</span>
                        <select id="knowledgeDeviceType" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100">
                          <option value="泵类设备">泵类设备</option>
                          <option value="冷却设备">冷却设备</option>
                          <option value="压缩设备">压缩设备</option>
                          <option value="配电设备">配电设备</option>
                          <option value="电机设备">电机设备</option>
                          <option value="通风设备">通风设备</option>
                          <option value="通用设备">通用设备</option>
                        </select>
                      </label>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">故障分类</span>
                        <select id="knowledgeFaultType" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100">
                          <option value="温度异常">温度异常</option>
                          <option value="动作异常">动作异常</option>
                          <option value="振动异常">振动异常</option>
                          <option value="绝缘问题">绝缘问题</option>
                          <option value="经验知识">经验知识</option>
                        </select>
                      </label>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">风险等级</span>
                        <select id="knowledgeRiskLevel" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100">
                          <option value="high">高风险</option>
                          <option value="medium" selected>中风险</option>
                          <option value="low">低风险</option>
                        </select>
                      </label>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">关联工单</span>
                        <input id="knowledgeRelatedOrders" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="例如：WO-20260529-0026，可选">
                      </label>

                      <label class="block md:col-span-2">
                        <span class="block text-xs font-bold text-gray-500 mb-1">关键词 <span class="text-red-500">*</span></span>
                        <input id="knowledgeKeywords" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="用逗号分隔，例如：P-101A,振动,轴承,联轴器">
                      </label>

                      <label class="block md:col-span-2">
                        <span class="block text-xs font-bold text-gray-500 mb-1">故障现象</span>
                        <textarea id="knowledgePhenomenon" rows="3" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="描述现场现象、告警、测量值或异常状态"></textarea>
                      </label>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">可能原因</span>
                        <textarea id="knowledgeCauses" rows="5" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="每行一条"></textarea>
                      </label>

                      <label class="block">
                        <span class="block text-xs font-bold text-gray-500 mb-1">排查步骤</span>
                        <textarea id="knowledgeSteps" rows="5" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="每行一条"></textarea>
                      </label>

                      <label class="block md:col-span-2">
                        <span class="block text-xs font-bold text-gray-500 mb-1">处理建议</span>
                        <textarea id="knowledgeSolutions" rows="4" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100" placeholder="每行一条，保存后会进入知识库正文"></textarea>
                      </label>
                    </div>

                    <div id="formFeedback" class="hidden rounded-xl px-4 py-3 text-sm"></div>

                    <div class="flex flex-wrap items-center gap-3 pt-2">
                      <button id="submitKnowledgeBtn" type="submit" class="rounded-xl bg-blue-600 px-6 py-3 text-sm font-semibold text-white hover:bg-blue-700 transition shadow-sm">
                        <i class="fa-solid fa-floppy-disk mr-1"></i> 保存知识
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
                        <div class="font-bold text-green-800">知识已保存</div>
                        <p id="successText" class="mt-1 text-sm text-green-700"></p>
                        <div class="mt-4 flex flex-wrap gap-3">
                          <button id="viewCreatedBtn" type="button" class="rounded-lg bg-green-600 px-4 py-2 text-sm font-semibold text-white hover:bg-green-700 transition">查看知识详情</button>
                          <button id="createAnotherBtn" type="button" class="rounded-lg border border-green-200 bg-white px-4 py-2 text-sm font-semibold text-green-700 hover:bg-green-50 transition">继续新增</button>
                            <a href="/user/knowledge" class="rounded-lg border border-green-200 bg-white px-4 py-2 text-sm font-semibold text-green-700 hover:bg-green-50 transition">返回智能知识库</a>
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
import legacy_knowledge_local_upload_js from '@/legacy/scripts/knowledge-local-upload.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "KnowledgeItemCreateCompleteView-inline-2.js", source: "tailwind.config = {\r\n      theme: {\r\n        extend: {\r\n          colors: {\r\n            primary: '#16428c',\r\n            secondary: '#3b82f6',\r\n            bgGray: '#f0f2f5'\r\n          }\r\n        }\r\n      }\r\n    }" },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "knowledge-base-data.js", source: legacy_knowledge_base_data_js },
  { name: "KnowledgeItemCreateCompleteView-inline-5.js", source: "const params = new URLSearchParams(location.search);\r\n    let lastCreatedKnowledge = null;\r\n\r\n    function byId(id) {\r\n      return document.getElementById(id);\r\n    }\r\n\r\n    function escapeHtml(value) {\r\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n        '&': '&amp;',\r\n        '<': '&lt;',\r\n        '>': '&gt;',\r\n        '\"': '&quot;',\r\n        \"'\": '&#39;'\r\n      }[char]));\r\n    }\r\n\r\n    function setFeedback(message, type = 'info') {\r\n      const el = byId('formFeedback');\r\n      el.textContent = message || '';\r\n      el.classList.toggle('hidden', !message);\r\n      el.className = `rounded-xl px-4 py-3 text-sm ${message ? '' : 'hidden'} ${\r\n        type === 'error'\r\n          ? 'border border-red-100 bg-red-50 text-red-600'\r\n          : 'border border-blue-100 bg-blue-50 text-blue-700'\r\n      }`;\r\n    }\r\n\r\n    function libraries() {\r\n      return window.KnowledgeBaseData?.getLibraries ? window.KnowledgeBaseData.getLibraries() : [];\r\n    }\r\n\r\n    function items() {\r\n      return window.KnowledgeBaseData?.getItems ? window.KnowledgeBaseData.getItems() : [];\r\n    }\r\n\r\n    function selectedLibrary() {\r\n      return libraries().find(item => item.id === byId('knowledgeLibrary').value);\r\n    }\r\n\r\n    function renderLibraries(selectedId = '') {\r\n      const rows = libraries();\r\n      const knowledgeRows = items();\r\n      byId('libraryCount').textContent = rows.length;\r\n      const preferredId = selectedId || byId('knowledgeLibrary').value || params.get('libraryId') || 'lib-experience';\r\n      byId('knowledgeLibrary').innerHTML = rows.map(item => `\r\n        <option value=\"${escapeHtml(item.id)}\"${item.id === preferredId ? ' selected' : ''}>${escapeHtml(item.name)} · ${escapeHtml(item.deviceType || '通用设备')}</option>\r\n      `).join('');\r\n      const active = selectedLibrary();\r\n      if (active?.deviceType) byId('knowledgeDeviceType').value = active.deviceType;\r\n\r\n      byId('libraryList').innerHTML = rows.map(item => {\r\n        const count = knowledgeRows.filter(row => row.knowledgeBaseId === item.id || row.knowledgeBaseName === item.name || row.deviceType === item.deviceType).length;\r\n        const isActive = item.id === byId('knowledgeLibrary').value;\r\n        return `\r\n          <button type=\"button\" data-select-library=\"${escapeHtml(item.id)}\" class=\"w-full rounded-xl border ${isActive ? 'border-blue-200 bg-blue-50' : 'border-gray-100 bg-white hover:border-blue-100 hover:bg-blue-50/40'} p-4 text-left transition\">\r\n            <div class=\"flex items-start justify-between gap-3\">\r\n              <div class=\"min-w-0\">\r\n                <div class=\"flex items-center gap-2\">\r\n                  <i class=\"fa-solid ${item.sourceType === 'LOCAL' ? 'fa-folder-plus text-blue-500' : 'fa-hard-drive text-blue-500'}\"></i>\r\n                  <div class=\"font-bold ${isActive ? 'text-blue-700' : 'text-gray-900'} truncate\">${escapeHtml(item.name)}</div>\r\n                </div>\r\n                <div class=\"mt-1 text-xs text-gray-400\">${escapeHtml(item.deviceType || '通用设备')} / ${escapeHtml(item.owner || '系统维护')}</div>\r\n              </div>\r\n              <span class=\"shrink-0 rounded-full ${isActive ? 'bg-white text-blue-600' : 'bg-gray-100 text-gray-500'} px-2 py-1 text-[10px] font-semibold\">${count} 条</span>\r\n            </div>\r\n            <p class=\"mt-3 line-clamp-2 text-xs leading-5 text-gray-500\">${escapeHtml(item.desc || '暂无说明')}</p>\r\n          </button>\r\n        `;\r\n      }).join('') || '<div class=\"rounded-xl border border-dashed border-gray-200 bg-white p-8 text-center text-sm text-gray-400\">暂无知识库，请先创建。</div>';\r\n    }\r\n\r\n    function splitLines(value) {\r\n      return String(value || '').split(/\\n+/).map(item => item.trim()).filter(Boolean);\r\n    }\r\n\r\n    function collectPayload() {\r\n      const library = selectedLibrary();\r\n      return {\r\n        title: byId('knowledgeTitle').value.trim(),\r\n        deviceType: byId('knowledgeDeviceType').value,\r\n        faultType: byId('knowledgeFaultType').value,\r\n        riskLevel: byId('knowledgeRiskLevel').value,\r\n        keywords: byId('knowledgeKeywords').value,\r\n        phenomenon: byId('knowledgePhenomenon').value,\r\n        causes: splitLines(byId('knowledgeCauses').value),\r\n        troubleshootingSteps: splitLines(byId('knowledgeSteps').value),\r\n        solutions: splitLines(byId('knowledgeSolutions').value),\r\n        relatedOrders: byId('knowledgeRelatedOrders').value,\r\n        relatedEquipment: byId('knowledgeDeviceType').value,\r\n        knowledgeBaseId: library?.id || 'lib-experience',\r\n        knowledgeBaseName: library?.name || '现场经验知识库'\r\n      };\r\n    }\r\n\r\n    function cacheDetail(item) {\r\n      try {\r\n        sessionStorage.setItem(`aifix:knowledge-detail:${item.id}`, JSON.stringify({\r\n          id: item.id,\r\n          title: item.title,\r\n          fileName: `${item.title}.html`,\r\n          fileType: '知识条目',\r\n          type: item.knowledgeBaseName || item.category,\r\n          status: 'LOCAL_ADDED',\r\n          vectorStatus: 'INDEXED',\r\n          snippet: item.phenomenon,\r\n          summary: item.phenomenon,\r\n          sourceType: item.category,\r\n          highlights: item.keywords || [],\r\n          item\r\n        }));\r\n      } catch {\r\n        // sessionStorage is best-effort for local demo details.\r\n      }\r\n    }\r\n\r\n    function navigateToDetail(id) {\n      const target = `knowledge-detail.html?id=${encodeURIComponent(id)}`;\n      window.location.href = target;\n    }\n\r\n    function resetForm(keepLibrary = true) {\r\n      const libraryId = keepLibrary ? byId('knowledgeLibrary').value : '';\r\n      byId('createKnowledgeForm').reset();\r\n      byId('knowledgeTitle').classList.remove('field-error');\r\n      byId('knowledgeKeywords').classList.remove('field-error');\r\n      setFeedback('');\r\n      byId('successPanel').classList.add('hidden');\r\n      lastCreatedKnowledge = null;\r\n      renderLibraries(libraryId);\r\n      byId('knowledgeTitle').focus();\r\n    }\r\n\r\n    document.addEventListener('DOMContentLoaded', async () => {\r\n      await window.KnowledgeBaseData.refresh();\r\n      renderLibraries(params.get('libraryId') || 'lib-experience');\r\n\r\n      byId('knowledgeLibrary').addEventListener('change', () => renderLibraries(byId('knowledgeLibrary').value));\r\n      byId('refreshLibrariesBtn').addEventListener('click', async () => {\r\n        await window.KnowledgeBaseData.refresh();\r\n        renderLibraries(byId('knowledgeLibrary').value);\r\n      });\r\n      byId('refreshSelectBtn').addEventListener('click', async () => {\r\n        await window.KnowledgeBaseData.refresh();\r\n        renderLibraries(byId('knowledgeLibrary').value);\r\n      });\r\n      byId('resetFormBtn').addEventListener('click', () => resetForm(true));\r\n      byId('createAnotherBtn').addEventListener('click', () => resetForm(true));\r\n\r\n      document.addEventListener('click', event => {\r\n        const button = event.target.closest('[data-select-library]');\r\n        if (!button) return;\r\n        byId('knowledgeLibrary').value = button.dataset.selectLibrary;\r\n        renderLibraries(button.dataset.selectLibrary);\r\n      });\r\n\r\n      byId('createKnowledgeForm').addEventListener('submit', async event => {\r\n        event.preventDefault();\r\n        const payload = collectPayload();\r\n        byId('knowledgeTitle').classList.toggle('field-error', !payload.title);\r\n        byId('knowledgeKeywords').classList.toggle('field-error', !payload.keywords);\r\n        if (!payload.title) {\r\n          setFeedback('请填写知识标题', 'error');\r\n          byId('knowledgeTitle').focus();\r\n          return;\r\n        }\r\n        if (!payload.keywords) {\r\n          setFeedback('请至少填写一个关键词，方便后续检索', 'error');\r\n          byId('knowledgeKeywords').focus();\r\n          return;\r\n        }\r\n        let created;\r\n        try {\r\n          created = await window.KnowledgeBaseData.addItem(payload);\r\n        } catch (error) {\r\n          setFeedback(error.message || '知识保存失败', 'error');\r\n          return;\r\n        }\r\n        lastCreatedKnowledge = created;\r\n        cacheDetail(created);\r\n        setFeedback('');\r\n        byId('successText').textContent = `「${created.title}」已保存到「${created.knowledgeBaseName}」，现在可以在知识库检索和 智能对话中引用。`;\r\n        byId('successPanel').classList.remove('hidden');\r\n        renderLibraries(created.knowledgeBaseId);\r\n      });\r\n\r\n      byId('viewCreatedBtn').addEventListener('click', () => {\r\n        if (lastCreatedKnowledge) navigateToDetail(lastCreatedKnowledge.id);\r\n      });\r\n    });" },
  { name: "knowledge-local-upload.js", source: legacy_knowledge_local_upload_js }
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
