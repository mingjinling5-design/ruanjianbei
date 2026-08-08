<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden">
    <nav class="user-primary-nav bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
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
            <UserTopbarActions />
        </nav>

        <main class="knowledge-layout flex-1 flex p-4 gap-4 overflow-hidden">
            
            <div class="knowledge-main-column flex-1 overflow-y-auto space-y-4 pr-1">
                
                <div class="bg-white rounded-xl shadow-sm p-4">
                    <h2 class="text-xl font-bold text-gray-800 flex items-center space-x-2 mb-4">
                        <span class="text-secondary">智能知识库</span> <span class="text-gray-400 font-normal">/</span> <span>知识总览与多模态检索</span>
                    </h2>
                    <p class="text-gray-500 text-sm mb-4">沉淀设备检修知识，支持图文语音检索与智能问答，助力快速定位故障与方案复用。</p>
                    
                    <div class="knowledge-metric-grid grid grid-cols-5 gap-4">
                        <div class="bg-blue-50/50 border border-blue-100 rounded-lg p-3 flex items-center gap-3">
                            <div class="w-10 h-10 bg-blue-100 text-blue-500 rounded flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-file-lines"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs">知识条目数</div>
                                <div class="text-xl font-bold text-gray-800"><span id="kb-total">--</span> <span class="text-xs font-normal text-gray-500">条</span></div>
                            </div>
                        </div>
                        <div class="bg-orange-50/50 border border-orange-100 rounded-lg p-3 flex items-center gap-3">
                            <div class="w-10 h-10 bg-orange-100 text-orange-500 rounded flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-list-check"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs">案例库</div>
                                <div class="text-xl font-bold text-gray-800"><span id="kb-case-count">--</span> <span class="text-xs font-normal text-gray-500">条</span></div>
                                <div id="kb-case-basis" class="text-[10px] text-gray-500 mt-0.5">依据类型包含“案例”统计</div>
                            </div>
                        </div>
                        <div class="bg-red-50/50 border border-red-100 rounded-lg p-3 flex items-center gap-3">
                            <div class="w-10 h-10 bg-red-100 text-red-500 rounded flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-suitcase-medical"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs">作业指引</div>
                                <div class="text-xl font-bold text-gray-800"><span id="kb-guide-count">--</span> <span class="text-xs font-normal text-gray-500">条</span></div>
                                <div id="kb-guide-basis" class="text-[10px] text-gray-500 mt-0.5">依据流程/手册类条目统计</div>
                            </div>
                        </div>
                        <div class="bg-indigo-50/50 border border-indigo-100 rounded-lg p-3 flex items-center gap-3">
                            <div class="w-10 h-10 bg-indigo-100 text-indigo-500 rounded flex items-center justify-center text-xl shrink-0"><i class="fa-regular fa-calendar-plus"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs">本周检索</div>
                                <div class="text-xl font-bold text-gray-800"><span id="kb-week-query">--</span> <span class="text-xs font-normal text-gray-500">次</span></div>
                                <div id="kb-week-query-basis" class="text-[10px] text-gray-500 mt-0.5">依据近 7 日检索日志</div>
                            </div>
                        </div>
                        <div class="bg-teal-50/50 border border-teal-100 rounded-lg p-3 flex items-center gap-3">
                            <div class="w-10 h-10 bg-teal-100 text-teal-500 rounded flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-bullseye"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs">知识命中率</div>
                                <div class="text-xl font-bold text-gray-800"><span id="kb-hit-rate">--</span><span class="text-xs font-normal text-gray-800">%</span></div>
                                <div id="kb-hit-basis" class="text-[10px] text-gray-500 mt-0.5">依据命中量/检索量计算</div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="knowledge-browser-grid grid grid-cols-12 gap-4">
                    
                    <div class="col-span-3 space-y-4">
                        <div class="bg-white rounded-xl shadow-sm p-4 border border-gray-100">
                            <div class="flex justify-between items-center mb-3">
                                <h3 class="font-bold text-gray-800 text-sm">知识分类</h3>
                                <RouterLink id="openKnowledgeCategoryHome" to="/user/knowledge-category" class="flex h-6 w-6 items-center justify-center rounded-md text-gray-400 transition hover:bg-blue-50 hover:text-blue-600" title="进入知识分类总览" aria-label="进入知识分类总览">
                                    <i class="fa-solid fa-angle-right text-xs"></i>
                                </RouterLink>
                            </div>
                            <ul id="knowledge-category-list" class="space-y-1 text-sm text-gray-600"></ul>
                            <div id="knowledge-category-detail" class="mt-3 hidden rounded-xl border border-blue-100 bg-blue-50/60 p-3"></div>
                        </div>

                        <div id="knowledge-spaces" class="bg-white rounded-xl shadow-sm p-4 border border-gray-100">
                            <div class="flex justify-between items-center mb-3">
                                <h3 class="font-bold text-gray-800 text-sm">知识空间</h3>
                                <span class="rounded border border-green-100 bg-green-50 px-2 py-0.5 text-xs font-semibold text-green-700">仅展示已审核知识</span>
                            </div>
                            <ul id="knowledge-space-list" class="space-y-1 text-sm text-gray-600"></ul>
                            <div class="mt-2 text-center"><a href="#knowledge-spaces" class="text-blue-500 text-xs hover:underline">查看全部空间 <i class="fa-solid fa-angle-right"></i></a></div>
                        </div>

                    </div>

                    <div class="col-span-9 flex flex-col space-y-4">
                        
                        <div id="multimodalSearchPanel" class="bg-white rounded-xl shadow-sm p-6 border border-gray-100 search-bg relative overflow-hidden min-h-[320px]">
                            <div class="knowledge-search-copy w-3/5 relative z-10">
                                <h3 class="font-bold text-gray-800 text-lg mb-1">多模态智能检索，一站式定位知识与方案</h3>
                                <p class="text-xs text-gray-500 mb-4">输入设备、现象、单号或直接上传图片/语音即可快速搜索</p>
                                
                                <div id="textSearchArea" class="space-y-2">
                                <div id="searchInputWrap" class="flex items-center bg-white border border-blue-200 rounded-lg p-1.5 shadow-sm focus-within:ring-2 focus-within:ring-blue-100 transition">
                                    <i class="fa-solid fa-magnifying-glass text-gray-400 ml-2"></i>
                                    <input id="knowledgeSearchInput" type="text" placeholder="请输入设备名称、故障现象、工单编号或知识关键词..." class="flex-1 text-sm text-gray-700 bg-transparent border-none outline-none px-3 py-2">
                                    <button id="knowledgeSearchBtn" class="bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium px-6 py-2 rounded-md transition">智能检索</button>
                                </div>
                                <div id="searchFeedback" class="hidden text-xs text-red-500"></div>
                                <div class="flex flex-wrap gap-2 text-[11px]">
                                    <button type="button" data-knowledge-example="火花塞标准间隙和安装扭矩是多少？" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">火花塞间隙与扭矩</button>
                                    <button type="button" data-knowledge-example="进气门和排气门的间隙标准值分别是多少？" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">进排气门间隙</button>
                                    <button type="button" data-knowledge-example="发动机机油加注量是多少？" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">机油加注量</button>
                                </div>
                                <div id="semanticSuggestionPanel" class="hidden rounded-xl border border-blue-100 bg-blue-50/70 p-3">
                                    <div class="text-xs font-bold text-blue-700 mb-2">推荐关键词</div>
                                    <div id="semanticSuggestionList" class="flex flex-wrap gap-2"></div>
                                </div>
                                </div>
                                
                                <div class="flex gap-2 mb-4">
                                    <button id="textSearchModeBtn" class="search-tab-active flex items-center gap-1.5 border px-4 py-1.5 rounded-md text-sm transition"><i class="fa-solid fa-font"></i> 文本检索</button>
                                    <button id="imageSearchModeBtn" class="flex items-center gap-1.5 bg-white border border-gray-200 text-gray-600 hover:bg-gray-50 px-4 py-1.5 rounded-md text-sm transition"><i class="fa-regular fa-image"></i> 图片检索</button>
                                    <button id="imageToImageSearchModeBtn" class="flex items-center gap-1.5 bg-white border border-gray-200 text-gray-600 hover:bg-gray-50 px-4 py-1.5 rounded-md text-sm transition"><i class="fa-solid fa-image"></i> 以图搜图</button>
                                    <button id="uploadKnowledgeBtn" class="hidden items-center gap-1.5 bg-white border border-gray-200 text-gray-600 hover:bg-gray-50 px-4 py-1.5 rounded-md text-sm transition" disabled><i class="fa-solid fa-file-pdf"></i> 上传文档</button>
                                    <input id="knowledgeUploadInput" type="file" class="hidden" accept=".pdf,.doc,.docx,.txt,.png,.jpg,.jpeg">
                                    <input id="imageSearchInput" type="file" class="hidden" accept=".png,.jpg,.jpeg,.webp">
                                    <input id="imageToImageSearchInput" type="file" class="hidden" accept=".png,.jpg,.jpeg,.webp">
                                </div>

                                <div class="flex gap-3">
                                    <button id="semanticExpandBtn" class="text-blue-500 text-xs flex items-center gap-1 hover:underline"><i class="fa-solid fa-wand-magic-sparkles"></i> 语义扩展 <i class="fa-solid fa-angle-right"></i></button>
                                    <button id="advancedFilterBtn" class="text-gray-500 text-xs flex items-center gap-1 hover:underline"><i class="fa-solid fa-filter"></i> 高级筛选 <i class="fa-solid fa-angle-right"></i></button>
                                </div>
                                <div id="imageSearchInfo" class="hidden mt-3 rounded-lg border border-cyan-100 bg-cyan-50 px-3 py-2 text-xs text-cyan-700"></div>
                                <div id="imageToImageSearchInfo" class="hidden mt-3 rounded-lg border border-violet-100 bg-violet-50 px-3 py-2 text-xs text-violet-700"></div>
                                <div id="advancedFilterPanel" class="hidden mt-3 grid grid-cols-3 gap-2 rounded-xl border border-gray-100 bg-white/80 p-3">
                                    <label class="text-xs text-gray-500">设备类型
                                        <select id="deviceTypeFilter" class="mt-1 w-full rounded border border-gray-200 bg-white px-2 py-1.5 text-gray-700 outline-none">
                                            <option value="">全部</option>
                                            <option value="变压器">变压器</option>
                                            <option value="断路器">断路器</option>
                                            <option value="水泵">水泵</option>
                                            <option value="电缆">电缆</option>
                                        </select>
                                    </label>
                                    <label class="text-xs text-gray-500">故障分类
                                        <select id="faultTypeFilter" class="mt-1 w-full rounded border border-gray-200 bg-white px-2 py-1.5 text-gray-700 outline-none">
                                            <option value="">全部</option>
                                            <option value="温度异常">温度异常</option>
                                            <option value="动作异常">动作异常</option>
                                            <option value="振动异常">振动异常</option>
                                            <option value="绝缘问题">绝缘问题</option>
                                        </select>
                                    </label>
                                    <label class="text-xs text-gray-500">风险等级
                                        <select id="riskLevelFilter" class="mt-1 w-full rounded border border-gray-200 bg-white px-2 py-1.5 text-gray-700 outline-none">
                                            <option value="">全部</option>
                                            <option value="high">高</option>
                                            <option value="medium">中</option>
                                            <option value="low">低</option>
                                        </select>
                                    </label>
                                    <select id="searchModeSelect" class="hidden"><option value="hybrid">混合检索</option></select>
                                    <select id="fileTypeSelect" class="hidden"><option value="">全部</option></select>
                                    <select id="topKSelect" class="hidden"><option value="10">10 条</option></select>
                                </div>

                                <div id="imageSearchPanel" class="hidden mt-3 space-y-3">
                                    <div id="imageDropZone" class="rounded-xl border border-dashed border-blue-200 bg-white/80 p-4 cursor-pointer transition hover:bg-blue-50">
                                        <div id="imageEmptyState" class="flex items-center gap-3">
                                            <div class="w-11 h-11 rounded-lg bg-blue-50 text-blue-500 flex items-center justify-center text-xl"><i class="fa-regular fa-image"></i></div>
                                            <div>
                                                <div class="text-sm font-semibold text-gray-800">上传设备或故障现场图片，智能识别设备与异常特征</div>
                                                <div class="text-xs text-gray-500 mt-1">支持 JPG / PNG / WEBP，文件不超过 10MB，可点击或拖拽上传</div>
                                            </div>
                                        </div>
                                        <div id="imagePreviewState" class="hidden flex items-center gap-3">
                                            <img id="imagePreview" alt="图片预览" class="w-16 h-16 rounded-lg object-cover border border-blue-100">
                                            <div class="min-w-0 flex-1">
                                                <div id="imageFileName" class="text-sm font-bold text-gray-800 truncate"></div>
                                                <div id="imageFileSize" class="text-xs text-gray-500 mt-1"></div>
                                            </div>
                                            <button id="removeImageBtn" class="rounded-md border border-gray-200 bg-white px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" type="button">删除</button>
                                        </div>
                                    </div>
                                    <div id="imageError" class="hidden text-xs text-red-500"></div>
                                    <div id="recognitionSteps" class="hidden grid grid-cols-4 gap-2 text-xs"></div>
                                    <div id="recognitionResultCard" class="hidden rounded-xl border border-blue-100 bg-blue-50/70 p-3"></div>
                                </div>
                            </div>

                            <div class="knowledge-search-illustration absolute right-4 top-4 bottom-4 w-64">
                                <div class="absolute inset-0 flex items-center justify-center">
                                    <div class="w-32 h-32 bg-blue-100 rounded-full flex items-center justify-center relative shadow-inner">
                                        <i class="fa-solid fa-magnifying-glass text-5xl text-blue-400"></i>
                                        <div class="absolute -right-2 -bottom-2 bg-white rounded-full p-1 shadow"><i class="fa-solid fa-robot text-blue-600 text-xl"></i></div>
                                    </div>
                                </div>
                                <div class="absolute top-8 left-0 bg-white/80 backdrop-blur px-3 py-1.5 rounded-full text-xs text-blue-600 font-bold shadow-sm border border-blue-100">语义理解</div>
                                <div class="absolute top-16 right-0 bg-white/80 backdrop-blur px-3 py-1.5 rounded-full text-xs text-blue-600 font-bold shadow-sm border border-blue-100">知识召回</div>
                                <div class="absolute bottom-16 left-4 bg-white/80 backdrop-blur px-3 py-1.5 rounded-full text-xs text-blue-600 font-bold shadow-sm border border-blue-100">智能排序</div>
                                <div class="absolute bottom-6 right-2 bg-white/80 backdrop-blur px-3 py-1.5 rounded-full text-xs text-blue-600 font-bold shadow-sm border border-blue-100">精准推荐</div>
                                <svg class="absolute inset-0 w-full h-full pointer-events-none opacity-20" viewBox="0 0 256 200">
                                    <path d="M50 50 Q 128 100 128 100" stroke="#3b82f6" stroke-width="2" fill="none" stroke-dasharray="4"/>
                                    <path d="M200 60 Q 128 100 128 100" stroke="#3b82f6" stroke-width="2" fill="none" stroke-dasharray="4"/>
                                    <path d="M60 160 Q 128 100 128 100" stroke="#3b82f6" stroke-width="2" fill="none" stroke-dasharray="4"/>
                                    <path d="M190 170 Q 128 100 128 100" stroke="#3b82f6" stroke-width="2" fill="none" stroke-dasharray="4"/>
                                </svg>
                            </div>
                        </div>

                        <section id="knowledgeSearchResultSection" class="hidden bg-white rounded-xl shadow-sm border border-blue-100 overflow-hidden result-located-pulse">
                            <div class="px-5 py-4 border-b border-gray-100 bg-blue-50/70">
                                <div class="text-xs text-gray-500 mb-2">
                                    <a href="/user/home" class="hover:text-blue-600">首页</a>
                                    <span class="mx-1">/</span>
                                    <a href="/user/knowledge" class="hover:text-blue-600">知识库</a>
                                    <span class="mx-1">/</span>
                                    <span class="text-blue-600 font-semibold">检索结果</span>
                                </div>
                                <div id="searchSourceBanner" class="rounded-lg border border-blue-100 bg-white px-4 py-3 text-sm text-blue-700"></div>
                            </div>
                            <div id="noExactHint" class="hidden mx-5 mt-4 rounded-lg border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-700">
                                未找到完全匹配内容，为你推荐以下相关知识。
                            </div>
                            <div class="grid grid-cols-12 gap-0 min-h-[420px]">
                                <aside class="col-span-12 xl:col-span-4 border-r border-gray-100 bg-slate-50/70 p-4">
                                    <div class="flex items-center justify-between mb-3">
                                        <h3 class="font-bold text-gray-900">匹配结果</h3>
                                        <span id="resultCount" class="text-xs text-gray-500"></span>
                                    </div>
                                    <div id="knowledgeResultList" class="space-y-2 max-h-[520px] overflow-y-auto pr-1"></div>
                                </aside>
                                <article class="col-span-12 xl:col-span-8 p-5">
                                    <div id="knowledgeDetailPanel"></div>
                                </article>
                            </div>
                        </section>

                        <section id="imageToImageSearchResultSection" class="hidden bg-white rounded-xl shadow-sm border border-violet-100 overflow-hidden result-located-pulse">
                            <div class="px-5 py-4 border-b border-gray-100 bg-violet-50/70">
                                <div class="text-xs text-gray-500 mb-2">
                                    <a href="/user/home" class="hover:text-blue-600">首页</a>
                                    <span class="mx-1">/</span>
                                    <a href="/user/knowledge" class="hover:text-blue-600">知识库</a>
                                    <span class="mx-1">/</span>
                                    <span class="text-violet-600 font-semibold">以图搜图结果</span>
                                </div>
                                <div id="imageToImageSearchBanner" class="rounded-lg border border-violet-100 bg-white px-4 py-3 text-sm text-violet-700"></div>
                            </div>
                            <div id="imageToImageResultGrid" class="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-4 gap-4 p-5"></div>
                        </section>
                        <div class="bg-white rounded-xl shadow-sm p-4 border border-gray-100 flex-1">
                            <h3 class="font-bold text-gray-800 text-sm mb-3">推荐知识</h3>
                            <div id="recommendedKnowledgeList" class="space-y-3">
                                <div class="flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group">
                                    <div class="bg-blue-100 text-blue-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-file-lines"></i></div>
                                    <div class="flex-1 min-w-0">
                                        <div class="flex items-center gap-2 mb-1">
                                            <h4 class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition cursor-pointer">离心泵振动故障诊断与处理案例</h4>
                                            <span class="bg-red-100 text-red-500 text-[10px] px-1 rounded border border-red-200">热</span>
                                        </div>
                                        <p class="text-xs text-gray-500 truncate mb-2">本文档基于现场典型案例，系统阐述离心泵振动升高的原因分析、诊断方法与处理措施...</p>
                                        <div class="flex gap-2">
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">离心泵</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">振动</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">故障诊断</span>
                                        </div>
                                    </div>
                                    <div class="flex flex-col items-end justify-between shrink-0 h-full text-xs text-gray-400">
                                        <div class="text-right mb-2">来源：泵类设备库<br>更新：2024-05-15 10:24</div>
                                        <div class="flex gap-2">
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition">查看详情</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-link"></i> 引用</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-plus"></i> 加入方案</button>
                                        </div>
                                    </div>
                                </div>
                                
                                <div class="flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group">
                                    <div class="bg-indigo-100 text-indigo-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-file-shield"></i></div>
                                    <div class="flex-1 min-w-0">
                                        <h4 class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition cursor-pointer mb-1">电机过热报警应急处理流程</h4>
                                        <p class="text-xs text-gray-500 truncate mb-2">详细说明联轴器对中准备、测量方法、校正步骤及验收标准...</p>
                                        <div class="flex gap-2">
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">电机</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">过热</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">应急处理</span>
                                        </div>
                                    </div>
                                    <div class="flex flex-col items-end justify-between shrink-0 h-full text-xs text-gray-400">
                                        <div class="text-right mb-2">来源：电机设备库<br>更新：2024-05-14 16:30</div>
                                        <div class="flex gap-2">
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition">查看详情</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-link"></i> 引用</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-plus"></i> 加入方案</button>
                                        </div>
                                    </div>
                                </div>

                                <div class="flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group">
                                    <div class="bg-teal-100 text-teal-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-clipboard-check"></i></div>
                                    <div class="flex-1 min-w-0">
                                        <h4 class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition cursor-pointer mb-1">联轴器对中标准作业指引</h4>
                                        <p class="text-xs text-gray-500 truncate mb-2">适用于各类低压/高压电机过热报警场景，提供标准应急处置流程与关键检查项...</p>
                                        <div class="flex gap-2">
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">联轴器</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">对中</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">作业指引</span>
                                        </div>
                                    </div>
                                    <div class="flex flex-col items-end justify-between shrink-0 h-full text-xs text-gray-400">
                                        <div class="text-right mb-2">来源：检修作业指引<br>更新：2024-05-13 09:12</div>
                                        <div class="flex gap-2">
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition">查看详情</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-link"></i> 引用</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-plus"></i> 加入方案</button>
                                        </div>
                                    </div>
                                </div>
                                
                                <div class="flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group">
                                    <div class="bg-blue-100 text-blue-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0"><i class="fa-solid fa-chart-simple"></i></div>
                                    <div class="flex-1 min-w-0">
                                        <h4 class="font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition cursor-pointer mb-1">冷却塔风机振动分析方法</h4>
                                        <p class="text-xs text-gray-500 truncate mb-2">介绍冷却塔风机振动信号采集、频谱分析与故障特征识别方法...</p>
                                        <div class="flex gap-2">
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">冷却塔</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">风机</span>
                                            <span class="bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded">振动分析</span>
                                        </div>
                                    </div>
                                    <div class="flex flex-col items-end justify-between shrink-0 h-full text-xs text-gray-400">
                                        <div class="text-right mb-2">来源：风机设备库<br>更新：2024-05-12 11:05</div>
                                        <div class="flex gap-2">
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition">查看详情</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-link"></i> 引用</button>
                                            <button class="text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition"><i class="fa-solid fa-plus"></i> 加入方案</button>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="grid grid-cols-12 gap-4 pb-4">
                    <div class="col-span-12 bg-white rounded-xl shadow-sm p-4 border border-gray-100 flex flex-col h-48">
                        <div class="flex justify-between items-center mb-1">
                            <h3 class="font-bold text-gray-800 text-sm">知识命中趋势 (最近7天)</h3>
                            <div class="flex items-center gap-3 text-xs text-gray-500">
                                <span class="flex items-center gap-1"><span class="w-2 h-2 rounded-full bg-blue-500"></span> 命中率</span>
                                <span class="flex items-center gap-1"><span class="w-2 h-2 rounded-full bg-green-500"></span> 无结果率</span>
                                <div class="border border-gray-200 rounded px-2 py-0.5 ml-2 cursor-pointer bg-gray-50">近7天 <i class="fa-solid fa-angle-down"></i></div>
                            </div>
                        </div>
                        <div id="hit-rate-chart" class="flex-1 w-full"></div>
                    </div>
                </div>
                <div class="grid grid-cols-12 gap-4 pb-4">
                    <div class="col-span-12 bg-white rounded-xl shadow-sm p-4 border border-gray-100">
                        <div class="flex items-center justify-between">
                            <div><h3 class="font-bold text-gray-800 text-sm">真实知识关系图谱</h3><p id="knowledgeGraphMeta" class="mt-1 text-xs text-gray-500">正在加载故障、部件、设备与处理动作关系...</p></div>
                            <div class="flex gap-2"><input id="knowledgeGraphKeyword" class="rounded-lg border border-gray-200 bg-white px-3 py-1.5 text-xs outline-none focus:border-blue-400" placeholder="筛选设备、故障、部件"><button id="refreshKnowledgeGraphBtn" class="rounded-lg border border-blue-200 bg-blue-50 px-3 py-1.5 text-xs font-bold text-blue-600">查询图谱</button></div>
                        </div>
                        <div id="knowledgeGraphChart" class="mt-3 h-80 w-full"></div>
                    </div>
                </div>
            </div>

            <div class="knowledge-side-panel flex flex-col gap-4 shrink-0">
                
                <div id="knowledge-chat" class="knowledge-chat-card bg-white rounded-xl shadow-sm flex flex-col border border-gray-100 flex-1 overflow-hidden">
                    <div class="h-14 border-b border-gray-100 flex items-center justify-between px-4 bg-gray-50/50">
                        <div class="flex items-center gap-2">
                            <div class="w-8 h-8 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold shadow-sm"><i class="fa-solid fa-robot"></i></div>
                            <span class="font-bold text-gray-800">智能知识助手</span>
                            <span class="flex items-center text-[10px] text-green-600 bg-green-50 px-2 py-0.5 rounded-full border border-green-200"><span class="w-1.5 h-1.5 bg-green-500 rounded-full mr-1"></span>已连接知识库</span>
                        </div>
                        <span class="text-[11px] text-gray-400">基于知识库回答</span>
                    </div>

                    <div id="knowledgeChatMessages" class="flex-1 overflow-y-auto p-4 space-y-4 ai-chat-bg text-sm">
                        <div class="flex items-start gap-3">
                                <div class="w-8 h-8 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold text-xs shrink-0 mt-1 shadow-sm">智</div>
                            <div class="chat-welcome-card border border-blue-100 text-gray-700 px-4 py-3 rounded-2xl rounded-tl-none shadow-sm max-w-[92%]">
                                <p class="font-bold text-gray-900 mb-1">你好，我可以读取知识库内容并辅助排查问题。</p>
                                <p class="text-xs leading-5 text-gray-600">请输入设备名称、故障现象、工单编号，或直接描述现场情况。我会先检索知识库，再给出原因判断、排查步骤和可引用的知识原文。</p>
                                <div class="mt-3 grid grid-cols-1 gap-2 text-[11px] text-blue-700">
                                    <button data-kb-chat-action="quick" class="text-left bg-white/70 border border-blue-100 rounded-lg px-3 py-2 hover:bg-blue-50 transition"><i class="fa-solid fa-magnifying-glass mr-1"></i> 摩托车发动机火花塞间隙和安装扭矩是多少？</button>
                                    <button data-kb-chat-action="recommend" class="text-left bg-white/70 border border-blue-100 rounded-lg px-3 py-2 hover:bg-blue-50 transition"><i class="fa-solid fa-lightbulb mr-1"></i> 摩托车发动机进排气门间隙标准是多少？</button>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div class="p-3 bg-white border-t border-gray-100 shrink-0">
                        <div class="flex space-x-2 mb-2 overflow-x-auto pb-1 scrollbar-hide">
                            <button data-kb-chat-action="quick" class="whitespace-nowrap text-[11px] text-blue-600 bg-blue-50 hover:bg-blue-100 px-2.5 py-1 rounded border border-blue-100 transition"><i class="fa-solid fa-bolt"></i> 快速提问</button>
                            <button data-kb-chat-action="summary" class="whitespace-nowrap text-[11px] text-blue-600 bg-blue-50 hover:bg-blue-100 px-2.5 py-1 rounded border border-blue-100 transition"><i class="fa-solid fa-pen-nib"></i> 生成知识摘要</button>
                            <button data-kb-chat-action="order" class="whitespace-nowrap text-[11px] text-blue-600 bg-blue-50 hover:bg-blue-100 px-2.5 py-1 rounded border border-blue-100 transition"><i class="fa-solid fa-clipboard-check"></i> 引用到工单</button>
                            <button data-kb-chat-action="recommend" class="whitespace-nowrap text-[11px] text-blue-600 bg-blue-50 hover:bg-blue-100 px-2.5 py-1 rounded border border-blue-100 transition"><i class="fa-solid fa-lightbulb"></i> 相关知识推荐</button>
                        </div>
                        
                        <div class="flex items-center gap-2 bg-gray-50 border border-gray-200 rounded-xl p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-100 transition">
                            <input id="knowledgeChatInput" type="text" class="flex-1 bg-transparent text-sm text-gray-700 outline-none px-2 min-w-0" placeholder="请输入设备问题、故障现象或工单编号...">
                            <button id="knowledgeVoiceBtn" class="text-gray-400 hover:text-blue-500 px-1.5 shrink-0" title="语音输入"><i class="fa-solid fa-microphone"></i></button>
                            <button id="knowledgeChatAttachBtn" class="text-gray-400 hover:text-blue-500 px-1.5 shrink-0" title="上传附件"><i class="fa-solid fa-paperclip"></i></button>
                            <button id="knowledgeChatSendBtn" class="bg-blue-600 hover:bg-blue-700 text-white w-9 h-9 rounded-lg shrink-0 flex items-center justify-center transition shadow-sm" title="发送"><i class="fa-solid fa-paper-plane"></i></button>
                        </div>
                    </div>
                </div>

            </div>
        </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_knowledge_base_data_js from '@/legacy/scripts/knowledge-base-data.js?raw'
import legacy_knowledge_search_service_js from '@/legacy/scripts/knowledge-search-service.js?raw'
import legacy_image_recognition_service_js from '@/legacy/scripts/image-recognition-service.js?raw'
import legacy_multimodal_search_panel_js from '@/legacy/scripts/multimodal-search-panel.js?raw'
import legacy_knowledge_chat_assistant_js from '@/legacy/scripts/knowledge-chat-assistant.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import legacy_interactive_js from '@/legacy/scripts/interactive.js?raw'
import legacy_knowledge_graph_controller_js from '@/legacy/scripts/knowledge-graph-controller.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined
let cleanupKnowledgeSearch: (() => void) | undefined

function unwrapApiResponse(response: any) {
  return response && typeof response === 'object' && 'data' in response ? response.data : response
}

function parseDocumentMetadata(document: any) {
  if (document?.metadata && typeof document.metadata === 'object') return document.metadata
  try {
    return document?.metadataJson ? JSON.parse(document.metadataJson) : {}
  } catch {
    return {}
  }
}

async function refreshKnowledgeClassification() {
  const api = (window as any).MaintenanceApi
  if (!api?.listKnowledge || !api?.listKnowledgeLibraries) return
  try {
    const [documentResponse, libraryResponse] = await Promise.all([
      api.listKnowledge({ reviewStatus: 'APPROVED' }),
      api.listKnowledgeLibraries()
    ])
    const documents = Array.isArray(unwrapApiResponse(documentResponse)) ? unwrapApiResponse(documentResponse) : []
    const libraries = Array.isArray(unwrapApiResponse(libraryResponse)) ? unwrapApiResponse(libraryResponse) : []
    const categoryCounts = new Map<string, number>()
    documents.forEach((document: any) => {
      const metadata = parseDocumentMetadata(document)
      const category = String(metadata.category || (String(document.fileType || document.type).toUpperCase() === 'PDF' ? '检修手册' : '其他知识'))
      categoryCounts.set(category, (categoryCounts.get(category) || 0) + 1)
    })

    const setText = (id: string, value: string) => {
      const element = document.getElementById(id)
      if (element) element.textContent = value
    }
    setText('kb-total', String(documents.length))
    setText('kb-case-count', String(documents.filter((item: any) => item.reviewStatus === 'APPROVED' || item.status === 'APPROVED').length))
    setText('kb-guide-count', String(documents.filter((item: any) => item.vectorStatus === 'INDEXED').length))
    setText('kb-hit-basis', `覆盖 ${categoryCounts.size} 类真实知识文档`)

    const categoryList = document.getElementById('knowledge-category-list')
    if (categoryList) {
      categoryList.innerHTML = ''
      categoryCounts.forEach((count, name) => {
        const row = document.createElement('li')
        row.className = 'flex justify-between items-center rounded bg-blue-50 p-2 font-medium text-blue-600'
        const label = document.createElement('span')
        label.textContent = name
        const value = document.createElement('span')
        value.className = 'text-xs text-blue-400'
        value.textContent = String(count)
        row.append(label, value)
        categoryList.appendChild(row)
      })
    }

    const recommendedList = document.getElementById('recommendedKnowledgeList')
    if (recommendedList) {
      recommendedList.innerHTML = ''
      documents.slice(0, 8).forEach((item: any) => {
        const id = String(item.id ?? item.documentId ?? '')
        if (!id) return
        const card = document.createElement('article')
        card.className = 'flex items-start gap-3 rounded-lg border border-gray-100 bg-gray-50/50 p-3 transition hover:border-blue-200 hover:shadow-sm'

        const icon = document.createElement('div')
        icon.className = 'flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-blue-100 text-xl text-blue-600'
        icon.innerHTML = '<i class="fa-solid fa-file-lines"></i>'

        const content = document.createElement('div')
        content.className = 'min-w-0 flex-1'
        const title = document.createElement('button')
        title.type = 'button'
        title.dataset.realKnowledgeId = id
        title.className = 'block max-w-full truncate text-left text-sm font-bold text-gray-800 transition hover:text-blue-600'
        title.textContent = String(item.title || item.fileName || `知识文档 ${id}`)
        const meta = document.createElement('p')
        meta.className = 'mt-1 truncate text-xs text-gray-500'
        meta.textContent = `${item.fileType || item.type || '知识文档'} · ${item.parseStatus || '未知'} · ${item.vectorStatus || '未知'}`
        content.append(title, meta)

        const detail = document.createElement('button')
        detail.type = 'button'
        detail.dataset.realKnowledgeId = id
        detail.className = 'shrink-0 rounded border border-blue-200 bg-white px-3 py-1 text-xs font-semibold text-blue-600 transition hover:bg-blue-50'
        detail.textContent = '查看详情'
        card.append(icon, content, detail)
        recommendedList.appendChild(card)
      })
      if (!recommendedList.children.length) {
        recommendedList.innerHTML = '<div class="rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400">暂无可查看的知识文档。</div>'
      }
    }

    const spaceList = document.getElementById('knowledge-space-list')
    if (spaceList) {
      spaceList.innerHTML = ''
      libraries.forEach((library: any) => {
        const row = document.createElement('li')
        row.className = 'rounded-lg border border-blue-100 bg-blue-50/70 p-2'
        const title = document.createElement('div')
        title.className = 'flex items-center justify-between gap-2 font-medium text-blue-700'
        const name = document.createElement('span')
        name.textContent = String(library.name || '未命名知识库')
        const count = document.createElement('span')
        count.className = 'text-xs text-blue-500'
        count.textContent = String(library.itemCount || 0)
        title.append(name, count)
        row.appendChild(title)
        spaceList.appendChild(row)
      })
    }
  } catch (error) {
    console.warn('[knowledge] failed to refresh real classification:', error)
  }
}

function handleKnowledgeExampleClick(event: Event) {
  const target = event.target as HTMLElement | null
  const realKnowledge = target?.closest<HTMLElement>('[data-real-knowledge-id]')
  if (realKnowledge?.dataset.realKnowledgeId) {
    event.preventDefault()
    router.push({ path: '/user/knowledge-detail', query: { id: realKnowledge.dataset.realKnowledgeId } })
    return
  }
  const example = target?.closest<HTMLElement>('[data-knowledge-example]')
  if (!example) return
  const input = document.getElementById('knowledgeSearchInput') as HTMLInputElement | null
  if (!input) return
  input.value = example.dataset.knowledgeExample || ''
  input.dispatchEvent(new Event('input', { bubbles: true }))
  const runSearch = (window as any).__aifixRunKnowledgeSearch
  if (typeof runSearch === 'function') runSearch(input.value)
}

function installKnowledgeSearchController() {
  const api = (window as any).MaintenanceApi
  const button = document.getElementById('knowledgeSearchBtn') as HTMLButtonElement | null
  const input = document.getElementById('knowledgeSearchInput') as HTMLInputElement | null
  const textModeButton = document.getElementById('textSearchModeBtn') as HTMLButtonElement | null
  const imageModeButton = document.getElementById('imageSearchModeBtn') as HTMLButtonElement | null
  const imageInput = document.getElementById('imageSearchInput') as HTMLInputElement | null
  const resultSection = document.getElementById('knowledgeSearchResultSection')
  const resultList = document.getElementById('knowledgeResultList')
  const resultDetail = document.getElementById('knowledgeDetailPanel')
  const resultCount = document.getElementById('resultCount')
  const banner = document.getElementById('searchSourceBanner')
  const noExactHint = document.getElementById('noExactHint')
  const feedback = document.getElementById('searchFeedback')
  const recommended = document.getElementById('recommendedKnowledgeList')
  const imageInfo = document.getElementById('imageSearchInfo')
  const textArea = document.getElementById('textSearchArea')
  const imagePanel = document.getElementById('imageSearchPanel')
  const imageToImageModeButton = document.getElementById('imageToImageSearchModeBtn') as HTMLButtonElement | null
  const imageToImageInput = document.getElementById('imageToImageSearchInput') as HTMLInputElement | null
  const imageToImageInfo = document.getElementById('imageToImageSearchInfo')
  const imageToImageResultSection = document.getElementById('imageToImageSearchResultSection')
  const imageToImageBanner = document.getElementById('imageToImageSearchBanner')
  const imageToImageResultGrid = document.getElementById('imageToImageResultGrid')
  if (!api?.searchKnowledge || !button || !input || !resultList || !resultDetail) return () => undefined

  let imageFile: File | null = null
  let results: any[] = []
  let selectedIndex = 0
  let searching = false

  const escapeHtml = (value: any) => String(value ?? '').replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' } as Record<string, string>)[char])
  const unwrap = (response: any) => response && typeof response === 'object' && 'data' in response ? response.data : response
  const normalize = (payload: any) => {
    const raw = payload && Array.isArray(payload.results) ? payload.results : Array.isArray(payload) ? payload : []
    return raw.map((item: any, index: number) => ({
      id: item.documentId ?? item.id ?? `result-${index}`,
      documentId: item.documentId ?? item.id ?? '',
      chunkId: item.chunkId,
      title: item.title || item.documentTitle || item.source || '知识检索结果',
      snippet: item.snippet || item.summary || item.content || item.text || '后端返回了该知识片段，可打开原文继续查看。',
      score: Number(item.score ?? item.matchScore ?? item.retrievalScore ?? 0),
      pageNumber: item.pageNumber ?? item.pageNo ?? item.page,
      sourceType: item.sourceType || item.type || 'RAG',
      viewerUrl: item.viewerUrl || item.sourceUrl || ''
    }))
  }
  const relevanceLabel = (index: number, score: number) => {
    if (index === 0 || score >= 0.65) return '高相关'
    if (index < 3 || score >= 0.3) return '相关'
    return '参考'
  }
  const setMode = (mode: 'text' | 'image') => {
    const text = mode === 'text'
    textArea?.classList.toggle('hidden', !text)
    imagePanel?.classList.toggle('hidden', text)
    textModeButton?.classList.toggle('search-tab-active', text)
    imageModeButton?.classList.toggle('search-tab-active', !text)
    textModeButton?.classList.toggle('bg-white', !text)
    imageModeButton?.classList.toggle('bg-white', text)
    textModeButton?.classList.toggle('border-gray-200', !text)
    imageModeButton?.classList.toggle('border-gray-200', text)
    input.placeholder = text ? '请输入设备名称、故障现象、工单编号或知识关键词...' : '请补充图片中的设备、现象或故障关键词...'
  }
  const renderDetail = () => {
    const item = results[selectedIndex]
    if (!item) {
      resultDetail.innerHTML = '<div class="p-8 text-center text-sm text-gray-400">暂无可展示的检索结果。</div>'
      return
    }
    const page = item.pageNumber ? `<span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600">第 ${escapeHtml(item.pageNumber)} 页</span>` : ''
    const href = item.viewerUrl || `/user/knowledge-detail?id=${encodeURIComponent(item.documentId || item.id)}${item.pageNumber ? `&page=${encodeURIComponent(item.pageNumber)}` : ''}`
    resultDetail.innerHTML = `<div class="space-y-4"><div><h2 class="text-lg font-extrabold text-gray-900">${escapeHtml(item.title)}</h2><div class="mt-2 flex flex-wrap gap-2"><span class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs font-semibold text-blue-600">${escapeHtml(item.sourceType)}</span>${page}<span class="rounded-full border border-green-100 bg-green-50 px-3 py-1 text-xs font-semibold text-green-600">${relevanceLabel(selectedIndex, item.score)}</span></div></div><div class="rounded-lg border border-gray-100 bg-white p-4"><div class="mb-2 text-xs font-bold text-gray-500">检索到的知识片段</div><p class="whitespace-pre-line text-sm leading-7 text-gray-700">${escapeHtml(item.snippet)}</p></div><a href="${escapeHtml(href)}" class="inline-flex items-center gap-2 rounded-lg border border-blue-200 bg-white px-4 py-2 text-sm font-semibold text-blue-600 hover:bg-blue-50"><i class="fa-solid fa-file-lines"></i> 查看原文${item.pageNumber ? `（第 ${escapeHtml(item.pageNumber)} 页）` : ''}</a></div>`
  }
  const render = (query: string) => {
    resultSection?.classList.remove('hidden')
    resultCount && (resultCount.textContent = `${results.length} 条`)
    if (banner) banner.textContent = results.length ? `已找到 ${results.length} 条与“${query}”相关的知识，按相关性排序。` : `未找到与“${query}”相关的知识。`
    noExactHint?.classList.toggle('hidden', results.length > 0)
    if (noExactHint && !results.length) noExactHint.textContent = '未检索到相关知识，请换一种设备现象或故障关键词再试。'
    resultList.innerHTML = results.length ? results.map((item, index) => `<button type="button" data-search-result-index="${index}" class="w-full rounded-xl border p-3 text-left transition ${index === selectedIndex ? 'border-blue-300 bg-white shadow-sm' : 'border-gray-100 bg-white/70 hover:border-blue-200'}"><div class="flex items-center justify-between gap-2"><div class="truncate text-sm font-bold text-gray-900">${escapeHtml(item.title)}</div><span class="shrink-0 rounded-full border border-blue-100 bg-blue-50 px-2 py-0.5 text-[10px] text-blue-600">${relevanceLabel(index, item.score)}</span></div><div class="mt-1 text-xs text-gray-500">${escapeHtml(item.sourceType)}${item.pageNumber ? ` · 第 ${escapeHtml(item.pageNumber)} 页` : ''}</div><div class="mt-2 line-clamp-2 text-xs leading-5 text-gray-600">${escapeHtml(item.snippet)}</div></button>`).join('') : '<div class="rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400">暂无相关知识</div>'
    if (recommended) recommended.innerHTML = results.length ? results.slice(0, 8).map((item, index) => `<div class="flex items-start gap-3 rounded-lg border border-blue-100 bg-blue-50/40 p-3"><div class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-white text-blue-600"><i class="fa-solid fa-magnifying-glass-chart"></i></div><div class="min-w-0 flex-1"><div class="truncate text-sm font-bold text-gray-800">${escapeHtml(item.title)}</div><p class="mt-1 line-clamp-2 text-xs leading-5 text-gray-600">${escapeHtml(item.snippet)}</p><div class="mt-2 text-[10px] text-gray-500">${relevanceLabel(index, item.score)}${item.pageNumber ? ` · 第 ${escapeHtml(item.pageNumber)} 页` : ''}</div></div></div>`).join('') : '<div class="rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400">暂无相关知识，请调整检索词。</div>'
    renderDetail()
    window.setTimeout(() => resultSection?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 40)
  }
  const runSearch = async (queryOverride?: string) => {
    const query = String(queryOverride ?? input.value ?? '').trim()
    if (!query || searching) {
      if (!query) { if (feedback) { feedback.textContent = '请输入设备名称、故障现象或知识关键词。'; feedback.classList.remove('hidden') }; input.focus() }
      return
    }
    searching = true
    button.disabled = true
    button.classList.add('opacity-70', 'cursor-not-allowed')
    button.innerHTML = '<i class="fa-solid fa-spinner fa-spin mr-1"></i> 检索中...'
    if (feedback) { feedback.textContent = ''; feedback.classList.add('hidden') }
    if (banner) banner.textContent = `正在检索“${query}”...`
    resultSection?.classList.remove('hidden')
    try {
      const payload: any = { query, mode: 'hybrid', searchTypes: ['vector', 'keyword', 'exact'], topK: 10, withHighlights: true }
      let response
      if (imageFile) {
        const form = new FormData()
        form.append('text', query)
        form.append('image', imageFile)
        form.append('topK', '10')
        response = await api.searchKnowledge(form)
      } else response = await api.searchKnowledge(payload)
      results = normalize(unwrap(response))
      selectedIndex = 0
      render(query)
    } catch (error: any) {
      results = []
      render(query)
      if (feedback) { feedback.textContent = error?.message || '知识检索失败，请稍后重试。'; feedback.classList.remove('hidden') }
    } finally {
      searching = false
      button.disabled = false
      button.classList.remove('opacity-70', 'cursor-not-allowed')
      button.innerHTML = '<i class="fa-solid fa-magnifying-glass mr-1"></i> 智能检索'
    }
  }
  const renderImageToImageResults = (response: any) => {
    if (!imageToImageResultSection || !imageToImageResultGrid) return
    imageToImageResultSection.classList.remove('hidden')
    const payload = unwrap(response) || {}
    const items = Array.isArray(payload.items) ? payload.items : []
    const mode = String(payload.mode || 'visual')
    const fallback = Boolean(payload.fallbackUsed)
    const modeLabel = mode === 'description_fallback' ? '描述向量回退' : mode === 'visual_text' ? '视觉+文本融合' : '像素级视觉'
    if (imageToImageBanner) {
      imageToImageBanner.textContent = fallback
        ? `视觉模型暂不可用，已自动回退“图片描述→文本向量”检索，返回 ${items.length} 条相似图片。`
        : `基于${modeLabel}相似度返回 ${items.length} 条相似图片，按分数排序。`
    }
    if (!items.length) {
      imageToImageResultGrid.innerHTML = '<div class="col-span-full rounded-lg border border-dashed border-gray-200 p-10 text-center text-sm text-gray-400">未找到视觉相似图片，请换一张图片或稍后重试。</div>'
      return
    }
    imageToImageResultGrid.innerHTML = items.map((item: any, index: number) => {
      const score = Number(item.score ?? 0)
      const page = item.pageNo ?? item.pageNumber
      const src = item.imageUrl || ''
      const target = src.startsWith('/user/') ? '_self' : '_blank'
      const href = src || (item.documentId ? `/user/knowledge-detail?id=${encodeURIComponent(item.documentId)}${page ? `&page=${encodeURIComponent(page)}` : ''}` : '#')
      const title = item.fileName || item.sectionTitle || `相似图片 ${index + 1}`
      return `<div class="group overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm transition hover:border-violet-200 hover:shadow-md">
        <a href="${escapeHtml(href)}" target="${target}" class="block">
          <div class="relative aspect-[4/3] overflow-hidden bg-gray-100">
            ${src ? `<img src="${escapeHtml(src)}" alt="相似图片 ${index + 1}" class="h-full w-full object-cover transition duration-200 group-hover:scale-105" loading="lazy" onerror="this.style.display='none'">` : '<div class="flex h-full items-center justify-center text-gray-300"><i class="fa-regular fa-image text-3xl"></i></div>'}
            <span class="absolute left-2 top-2 rounded-full bg-black/55 px-2 py-0.5 text-[10px] font-semibold text-white">${(score * 100).toFixed(0)}%</span>
            ${page ? `<span class="absolute right-2 top-2 rounded-full bg-white/85 px-2 py-0.5 text-[10px] font-semibold text-gray-700">第 ${escapeHtml(page)} 页</span>` : ''}
          </div>
          <div class="p-3">
            <div class="truncate text-sm font-bold text-gray-900">${escapeHtml(title)}</div>
            <p class="mt-1 line-clamp-2 text-xs leading-5 text-gray-500">${escapeHtml(item.description || '')}</p>
            <div class="mt-2 flex flex-wrap gap-1 text-[10px] text-gray-400">${item.fileType ? `<span class="rounded bg-gray-50 px-1.5 py-0.5">${escapeHtml(item.fileType)}</span>` : ''}${item.imageType ? `<span class="rounded bg-gray-50 px-1.5 py-0.5">${escapeHtml(item.imageType)}</span>` : ''}</div>
          </div>
        </a>
      </div>`
    }).join('')
    window.setTimeout(() => imageToImageResultSection.scrollIntoView({ behavior: 'smooth', block: 'start' }), 40)
  }
  const runImageToImageSearch = async (file: File) => {
    if (!api?.searchKnowledgeImage || searching) return
    searching = true
    if (imageToImageInfo) { imageToImageInfo.textContent = `正在以图搜图：${file.name}（提取视觉特征并检索相似图片）...`; imageToImageInfo.classList.remove('hidden') }
    if (imageToImageBanner) imageToImageBanner.textContent = '正在提取图片视觉特征并检索相似图片...'
    try {
      const form = new FormData()
      form.append('image', file)
      const query = String(input.value ?? '').trim()
      if (query) form.append('text', query)
      form.append('topK', '12')
      const response = await api.searchKnowledgeImage(form)
      renderImageToImageResults(response)
    } catch (error: any) {
      if (imageToImageInfo) { imageToImageInfo.textContent = `以图搜图失败：${error?.message || '请稍后重试'}；也可使用“图片检索”走描述向量回退。`; imageToImageInfo.classList.remove('hidden') }
      if (imageToImageBanner) imageToImageBanner.textContent = '以图搜图失败，请稍后重试。'
    } finally {
      searching = false
    }
  }
  const onResultClick = (event: Event) => {
    const target = (event.target as HTMLElement).closest<HTMLElement>('[data-search-result-index]')
    if (!target) return
    selectedIndex = Number(target.dataset.searchResultIndex || 0)
    renderDetail()
    resultList.querySelectorAll('[data-search-result-index]').forEach(item => item.classList.remove('border-blue-300', 'bg-white', 'shadow-sm'))
    target.classList.add('border-blue-300', 'bg-white', 'shadow-sm')
  }
  const onPresetSearch = (event: Event) => {
    const query = (event as CustomEvent).detail?.query
    if (query) runSearch(query)
  }
  const onImageChange = () => {
    const file = imageInput?.files?.[0]
    if (!file) return
    imageFile = file
    setMode('image')
    if (imageInfo) { imageInfo.textContent = `已选择图片：${file.name}，点击“智能检索”开始检索`; imageInfo.classList.remove('hidden') }
  }
  const onSearchClick = () => runSearch()
  const onInputKeydown = (event: KeyboardEvent) => { if (event.key === 'Enter') { event.preventDefault(); runSearch() } }
  const onTextModeClick = () => { imageFile = null; setMode('text'); imageInfo?.classList.add('hidden'); input.focus() }
  const onImageModeClick = () => { setMode('image'); imageInput?.click() }

  const onImageToImageChange = () => {
    const file = imageToImageInput?.files?.[0]
    if (!file) return
    imageToImageInput.value = ''
    void runImageToImageSearch(file)
  }
  const onImageToImageModeClick = () => { imageToImageInput?.click() }
  button.addEventListener('click', onSearchClick)
  input.addEventListener('keydown', onInputKeydown)
  textModeButton?.addEventListener('click', onTextModeClick)
  imageModeButton?.addEventListener('click', onImageModeClick)
  imageInput?.addEventListener('change', onImageChange)
  imageToImageModeButton?.addEventListener('click', onImageToImageModeClick)
  imageToImageInput?.addEventListener('change', onImageToImageChange)
  resultList.addEventListener('click', onResultClick)
  window.addEventListener('aifix:knowledge-search', onPresetSearch as EventListener)
  ;(window as any).__aifixRunKnowledgeSearch = runSearch
  setMode('text')
  return () => {
    button.removeEventListener('click', onSearchClick)
    input.removeEventListener('keydown', onInputKeydown)
    textModeButton?.removeEventListener('click', onTextModeClick)
    imageModeButton?.removeEventListener('click', onImageModeClick)
    imageInput?.removeEventListener('change', onImageChange)
    imageToImageModeButton?.removeEventListener('click', onImageToImageModeClick)
    imageToImageInput?.removeEventListener('change', onImageToImageChange)
    resultList.removeEventListener('click', onResultClick)
    window.removeEventListener('aifix:knowledge-search', onPresetSearch as EventListener)
    delete (window as any).__aifixRunKnowledgeSearch
  }
}

const userKnowledgeGovernanceScript = `
(function() {
  const blockedStatusPattern = /PENDING|REJECTED|NOT_INDEXED|UPLOADED|UNKNOWN|待审核|已驳回|未向量化/i;
  const approvedStatusPattern = /APPROVED|PUBLISHED|已入库|已通过/i;
  const indexedStatusPattern = /INDEXED|DONE|SUCCESS|已向量化/i;

  function isAllowedKnowledge(item) {
    if (!item || typeof item !== 'object') return false;
    const status = String(item.status || item.reviewStatus || '');
    const vectorStatus = String(item.vectorStatus || item.parseStatus || '');
    const sourceType = String(item.sourceType || item.type || '');
    if (/FRONTEND_UPLOAD|LOCAL_ADDED/i.test(sourceType)) return false;
    if (blockedStatusPattern.test(status) || blockedStatusPattern.test(vectorStatus)) return false;
    const statusOk = !status || approvedStatusPattern.test(status);
    const vectorOk = !vectorStatus || indexedStatusPattern.test(vectorStatus);
    return statusOk && vectorOk;
  }

  function filterPayload(payload) {
    if (Array.isArray(payload)) return payload.filter(isAllowedKnowledge);
    if (payload && typeof payload === 'object') {
      if (Array.isArray(payload.data)) return Object.assign({}, payload, { data: payload.data.filter(isAllowedKnowledge) });
      if (Array.isArray(payload.results)) return Object.assign({}, payload, { results: payload.results.filter(item => !blockedStatusPattern.test(JSON.stringify(item))) });
    }
    return payload;
  }

  function wrapApi() {
    const api = window.MaintenanceApi;
    if (!api || api.__userKnowledgeGovernanceGuard) return;
    api.__userKnowledgeGovernanceGuard = true;
    ['listKnowledge', 'getKnowledgeList'].forEach(function(name) {
      if (typeof api[name] !== 'function') return;
      const original = api[name];
      api[name] = async function(params) {
        const nextParams = Object.assign({}, params || {}, {
          status: 'APPROVED',
          reviewStatus: 'APPROVED',
          vectorStatus: 'INDEXED'
        });
        return filterPayload(await original.call(this, nextParams));
      };
    });
    if (typeof api.searchKnowledge === 'function') {
      const originalSearch = api.searchKnowledge;
      api.searchKnowledge = async function(payload) {
        return filterPayload(await originalSearch.call(this, payload));
      };
    }
    if (typeof api.uploadKnowledgeDocument === 'function') {
      api.uploadKnowledgeDocument = function() {
        return Promise.reject(new Error('普通用户不能直接上传知识文档，请通过个人经验提交并等待管理员审核。'));
      };
    }
  }

  function hideWriteEntrances() {
    document.querySelectorAll('#uploadKnowledgeBtn, #knowledgeUploadInput, a[href*="knowledge-library-create"], a[href*="knowledge-item-create"]').forEach(function(node) {
      node.classList.add('hidden');
      if ('disabled' in node) node.disabled = true;
      node.setAttribute('aria-hidden', 'true');
      node.setAttribute('tabindex', '-1');
    });
  }

  function scrubKnowledgeCards() {
    ['recommendedKnowledgeList', 'knowledgeResultList'].forEach(function(id) {
      const list = document.getElementById(id);
      if (!list) return;
      Array.from(list.children).forEach(function(child) {
        const text = child.textContent || '';
        if (blockedStatusPattern.test(text)) child.remove();
      });
      if (!list.children.length && id === 'recommendedKnowledgeList') {
        list.innerHTML = '<div class="rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400">暂无已审核且完成向量化的知识。</div>';
      }
    });
  }

  function applyGuard() {
    wrapApi();
    hideWriteEntrances();
    scrubKnowledgeCards();
  }

  applyGuard();
  document.addEventListener('DOMContentLoaded', function() {
    applyGuard();
    const observer = new MutationObserver(applyGuard);
    observer.observe(document.body, { childList: true, subtree: true });
  });
})();
`

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "UserKnowledgeCompleteView-inline-3.js", source: "tailwind.config = {\r\n            theme: {\r\n                extend: {\r\n                    colors: {\r\n                        primary: '#16428c', \r\n                        secondary: '#3b82f6', \r\n                        bgGray: '#f0f2f5',\r\n                    }\r\n                }\r\n            }\r\n        }" },
  { name: "UserKnowledgeCompleteView-inline-4.js", source: "document.addEventListener('DOMContentLoaded', function() {\r\n            const chartData = window.MaintenanceChartData;\r\n            const hitTrend = chartData.knowledgeHitTrend();\r\n            const graph = chartData.knowledgeGraph();\r\n            const knowledgeItems = chartData.knowledgeItems;\r\n            const searchLogs = chartData.searchLogs;\r\n            const typeDistribution = chartData.knowledgeTypeDistribution();\r\n            const formatNumber = value => Number(value || 0).toLocaleString('zh-CN');\r\n            const byId = id => document.getElementById(id);\r\n            const setText = (id, value) => { const el = byId(id); if (el) el.textContent = value; };\r\n            const escapeHtml = value => String(value).replace(/[&<>\"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;' }[char]));\r\n            const setHtml = (id, value) => { const el = byId(id); if (el) el.innerHTML = value; };\r\n            const totalQueries = searchLogs.reduce((sum, item) => sum + item.queries, 0);\r\n            const totalHits = searchLogs.reduce((sum, item) => sum + item.hits, 0);\r\n            const caseCount = knowledgeItems.filter(item => item.type.includes('案例')).length;\r\n            const guideCount = knowledgeItems.filter(item => /流程|手册|规范|指引/.test(item.type + item.title)).length;\r\n            const averageHitRate = totalQueries ? Math.round((totalHits / totalQueries) * 1000) / 10 : 0;\r\n\r\n            setText('kb-total', formatNumber(knowledgeItems.length));\r\n            setText('kb-case-count', formatNumber(caseCount));\r\n            setText('kb-guide-count', formatNumber(guideCount));\r\n            setText('kb-week-query', formatNumber(totalQueries));\r\n            setText('kb-hit-rate', averageHitRate.toFixed(1));\r\n            setText('kb-total-basis', `依据 ${knowledgeItems.length} 条知识记录`);\r\n            setText('kb-case-basis', `类型包含“案例”共 ${caseCount} 条`);\r\n            setText('kb-guide-basis', `流程/手册/规范类共 ${guideCount} 条`);\r\n            setText('kb-week-query-basis', `近 7 日检索 ${totalQueries} 次`);\r\n            setText('kb-hit-basis', `${totalHits}/${totalQueries} 次检索命中`);\r\n\r\n            setHtml('knowledge-category-list', typeDistribution.map((item, index) => `\r\n                <li class=\"flex justify-between items-center p-2 ${index === 0 ? 'bg-blue-50 text-blue-600 font-medium' : 'hover:bg-blue-50 hover:text-blue-600'} rounded cursor-pointer transition\">\r\n                    <span class=\"flex items-center gap-2\"><i class=\"${index === 0 ? 'fa-solid fa-folder-open text-blue-500' : 'fa-regular fa-folder text-gray-400'}\"></i> ${escapeHtml(item.name)}</span>\r\n                    <span class=\"text-xs ${index === 0 ? 'text-blue-400' : 'text-gray-400'}\">${formatNumber(item.value)}</span>\r\n                </li>\r\n            `).join(''));\r\n\r\n            const spaceItems = Object.entries(chartData.countBy(knowledgeItems, 'deviceType'))\r\n                .map(([name, value]) => ({ name, value }))\r\n                .sort((a, b) => b.value - a.value);\r\n            setHtml('knowledge-space-list', spaceItems.map(item => `\r\n                <li class=\"flex justify-between items-center p-2 hover:bg-gray-50 rounded cursor-pointer\">\r\n                    <span class=\"flex items-center gap-2\"><i class=\"fa-solid fa-hard-drive text-blue-500\"></i> ${escapeHtml(item.name)}库</span>\r\n                    <div class=\"flex items-center gap-2\">\r\n                        <span class=\"text-xs text-gray-400\">${formatNumber(item.value)}</span>\r\n                        <span class=\"w-1.5 h-1.5 rounded-full bg-green-500\"></span>\r\n                        <span class=\"text-[10px] text-gray-400\">数据内</span>\r\n                    </div>\r\n                </li>\r\n            `).join(''));\r\n\r\n            // 1. 命中率趋势折线图\r\n            var hitRateChart = echarts.init(document.getElementById('hit-rate-chart'));\r\n            hitRateChart.setOption({\r\n                grid: { top: 20, bottom: 20, left: 30, right: 10 },\r\n                xAxis: { type: 'category', data: hitTrend.days, axisLine: { lineStyle: { color: '#e5e7eb' } }, axisLabel: { color: '#9ca3af', fontSize: 10 } },\r\n                yAxis: { type: 'value', min: 0, max: 100, axisLabel: { formatter: '{value}%', color: '#9ca3af', fontSize: 10 }, splitLine: { lineStyle: { type: 'dashed', color: '#f3f4f6' } } },\r\n                series: [\r\n                    { name: '命中率', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#3b82f6' }, data: hitTrend.hitRate },\r\n                    { name: '无结果率', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#10b981' }, data: hitTrend.missRate }\r\n                ]\r\n            });\r\n\r\n            // 窗口自适应\r\n            window.addEventListener('resize', function() {\r\n                hitRateChart.resize();\r\n            });\r\n        });" },
  { name: "knowledge-base-data.js", source: legacy_knowledge_base_data_js },
  { name: "knowledge-search-service.js", source: legacy_knowledge_search_service_js },
  { name: "image-recognition-service.js", source: legacy_image_recognition_service_js },
  { name: "multimodal-search-panel.js", source: legacy_multimodal_search_panel_js },
  { name: "knowledge-chat-assistant.js", source: legacy_knowledge_chat_assistant_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "notification-center.js", source: legacy_notification_center_js },
  { name: "user-knowledge-governance.js", source: userKnowledgeGovernanceScript },
  { name: "UserKnowledgeCompleteView-inline-11.js", source: "document.addEventListener('DOMContentLoaded', function() {\r\n            const api = window.MaintenanceApi;\r\n            if (!api) return;\r\n\r\n            const byId = id => document.getElementById(id);\r\n            const escapeHtml = value => String(value ?? '').replace(/[&<>\"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;' }[char]));\r\n            const formatNumber = value => Number(value || 0).toLocaleString('zh-CN');\r\n            const state = { documents: [], lastResults: [], mode: 'hybrid', imageFile: null };\r\n\r\n            function unwrap(response) {\r\n                return response && typeof response === 'object' && 'data' in response ? response.data : response;\r\n            }\r\n\r\n            function normalizeDocument(item) {\r\n                return {\r\n                    id: item.id ?? item.documentId ?? item.sourceId ?? '',\r\n                    title: item.title || item.fileName || item.name || '未命名知识文档',\r\n                    device: item.device || item.deviceModel || item.deviceName || '通用设备',\r\n                    type: item.type || item.fileType || item.sourceType || '知识文档',\r\n                    status: item.status || item.reviewStatus || 'UNKNOWN',\r\n                    parseStatus: item.parseStatus || '',\r\n                    vectorStatus: item.vectorStatus || '',\r\n                    fileUrl: item.fileUrl || item.sourceUrl || '',\r\n                    createdAt: item.createdAt || item.updatedAt || ''\r\n                };\r\n            }\r\n\r\n            function normalizeLocalKnowledgeItem(item) {\r\n                return {\r\n                    id: item.id,\r\n                    title: item.title || '本地知识条目',\r\n                    device: item.deviceType || item.relatedEquipment?.[0] || '通用设备',\r\n                    type: item.knowledgeBaseName || item.category || '本地知识库',\r\n                    status: 'APPROVED',\r\n                    parseStatus: 'FORM',\r\n                    vectorStatus: 'INDEXED',\r\n                    createdAt: item.createdAt || item.updatedAt || '',\r\n                    snippet: item.phenomenon || ''\r\n                };\r\n            }\r\n\r\n            function normalizeSearchResults(payload) {\r\n                const raw = payload && Array.isArray(payload.results) ? payload.results : Array.isArray(payload) ? payload : [];\r\n                return raw.map((item, index) => ({\r\n                    id: item.documentId ?? item.id ?? `result-${index}`,\r\n                    chunkId: item.chunkId,\r\n                    imageId: item.imageId,\r\n                    title: item.title || item.documentTitle || item.source || '知识检索结果',\r\n                    snippet: item.snippet || item.summary || item.content || item.text || '后端返回了该知识片段，可打开原文继续查看。',\r\n                    score: item.score ?? item.matchScore ?? item.retrievalScore ?? 0,\r\n                    sourceType: item.sourceType || item.type || 'RAG',\r\n                    pageNumber: item.pageNumber,\r\n                    viewerUrl: item.viewerUrl,\r\n                    sourceUrl: item.sourceUrl,\r\n                    highlights: item.highlights || []\r\n                }));\r\n            }\r\n\r\n            function detailHref(id) {\r\n                return `knowledge-detail.html?id=${encodeURIComponent(id || '')}`;\r\n            }\r\n\r\n            function cacheKnowledgeDetail(id, source) {\r\n                if (!id || !source) return;\r\n                const localItem = window.KnowledgeBaseData?.getItems\r\n                    ? window.KnowledgeBaseData.getItems().find(item => String(item.id) === String(id))\r\n                    : null;\r\n                const cacheSource = localItem ? {\r\n                    id: localItem.id,\r\n                    title: localItem.title,\r\n                    fileName: `${localItem.title}.html`,\r\n                    fileType: '知识条目',\r\n                    type: localItem.knowledgeBaseName || localItem.category,\r\n                    status: 'LOCAL_ADDED',\r\n                    vectorStatus: 'INDEXED',\r\n                    snippet: localItem.phenomenon,\r\n                    summary: localItem.phenomenon,\r\n                    sourceType: localItem.category,\r\n                    highlights: localItem.keywords || [],\r\n                    item: localItem\r\n                } : source;\r\n                try {\r\n                    sessionStorage.setItem(`aifix:knowledge-detail:${id}`, JSON.stringify(cacheSource));\r\n                } catch (error) {\r\n                    console.warn('[智能知识库] 缓存知识详情失败:', error);\r\n                }\r\n            }\r\n\r\n            function statusLabel(status) {\r\n                const map = { APPROVED: '已入库', PENDING: '待审核', REJECTED: '已驳回', UPLOADED: '已上传', INDEXED: '已向量化', NOT_INDEXED: '未向量化' };\r\n                return map[status] || status || '未知';\r\n            }\r\n\r\n            function renderStats(docs) {\r\n                const approved = docs.filter(item => /APPROVED|已入库|PUBLISHED/.test(item.status)).length;\r\n                const vectorized = docs.filter(item => /INDEXED|DONE|SUCCESS/.test(item.vectorStatus)).length;\r\n                const types = new Set(docs.map(item => item.type).filter(Boolean));\r\n                byId('kb-total').textContent = formatNumber(docs.length);\r\n                byId('kb-case-count').textContent = formatNumber(approved);\r\n                byId('kb-guide-count').textContent = formatNumber(vectorized);\r\n                byId('kb-week-query').textContent = formatNumber(state.lastResults.length);\r\n                byId('kb-hit-rate').textContent = docs.length ? Math.round((approved / docs.length) * 1000) / 10 : '0.0';\r\n                byId('kb-total-basis').textContent = `后端 /api/knowledge 返回 ${docs.length} 条`;\r\n                byId('kb-case-basis').textContent = `审核通过 ${approved} 条`;\r\n                byId('kb-guide-basis').textContent = `向量化完成 ${vectorized} 条`;\r\n                byId('kb-week-query-basis').textContent = `最近一次检索命中 ${state.lastResults.length} 条`;\r\n                byId('kb-hit-basis').textContent = `覆盖 ${types.size} 类知识文档`;\r\n            }\r\n\r\n            function renderSideLists(docs) {\r\n                const typeCount = docs.reduce((acc, item) => {\r\n                    const key = item.type || '未知类型';\r\n                    acc[key] = (acc[key] || 0) + 1;\r\n                    return acc;\r\n                }, {});\r\n                byId('knowledge-category-list').innerHTML = Object.entries(typeCount).map(([name, value], index) => `\r\n                    <li class=\"flex justify-between items-center p-2 ${index === 0 ? 'bg-blue-50 text-blue-600 font-medium' : 'hover:bg-blue-50 hover:text-blue-600'} rounded cursor-pointer transition\">\r\n                        <span class=\"flex items-center gap-2\"><i class=\"${index === 0 ? 'fa-solid fa-folder-open text-blue-500' : 'fa-regular fa-folder text-gray-400'}\"></i> ${escapeHtml(name)}</span>\r\n                        <span class=\"text-xs ${index === 0 ? 'text-blue-400' : 'text-gray-400'}\">${formatNumber(value)}</span>\r\n                    </li>\r\n                `).join('') || '<li class=\"p-2 text-xs text-gray-400\">暂无知识分类</li>';\r\n\r\n                const localKnowledgeItems = window.KnowledgeBaseData?.getItems\r\n                    ? window.KnowledgeBaseData.getItems().filter(item => item.sourceType === 'LOCAL_ADDED')\r\n                    : [];\r\n                const libraries = window.KnowledgeBaseData?.getLibraries ? window.KnowledgeBaseData.getLibraries() : [];\r\n                if (libraries.length) {\r\n                    byId('knowledge-space-list').innerHTML = libraries.map(library => {\r\n                        const localCount = localKnowledgeItems.filter(item => item.knowledgeBaseId === library.id || item.knowledgeBaseName === library.name).length;\r\n                        const remoteCount = docs.filter(item => item.device === library.deviceType || item.type === library.deviceType).length;\r\n                        const count = localCount + remoteCount;\r\n                        const isLocal = library.sourceType === 'LOCAL';\r\n                        return `\r\n                            <li class=\"rounded-lg border ${isLocal ? 'border-blue-100 bg-blue-50/70' : 'border-transparent hover:bg-gray-50'} p-2 transition\">\r\n                                <div class=\"flex items-center justify-between gap-2\">\r\n                                    <span class=\"flex min-w-0 items-center gap-2\">\r\n                                        <i class=\"fa-solid ${isLocal ? 'fa-folder-plus text-blue-500' : 'fa-hard-drive text-blue-500'}\"></i>\r\n                                        <span class=\"truncate font-medium ${isLocal ? 'text-blue-700' : 'text-gray-700'}\">${escapeHtml(library.name)}</span>\r\n                                    </span>\r\n                                    <span class=\"shrink-0 text-xs ${isLocal ? 'text-blue-500' : 'text-gray-400'}\">${formatNumber(count)}</span>\r\n                                </div>\r\n                                <div class=\"mt-1 line-clamp-2 text-[10px] leading-4 text-gray-400\">${escapeHtml(library.desc || library.deviceType || '')}</div>\r\n                            </li>\r\n                        `;\r\n                    }).join('');\r\n                } else {\r\n                    const deviceCount = docs.reduce((acc, item) => {\r\n                        const key = item.device || '通用设备';\r\n                        acc[key] = (acc[key] || 0) + 1;\r\n                        return acc;\r\n                    }, {});\r\n                    byId('knowledge-space-list').innerHTML = Object.entries(deviceCount).map(([name, value]) => `\r\n                        <li class=\"flex justify-between items-center p-2 hover:bg-gray-50 rounded cursor-pointer\">\r\n                            <span class=\"flex items-center gap-2\"><i class=\"fa-solid fa-hard-drive text-blue-500\"></i> ${escapeHtml(name)}</span>\r\n                            <div class=\"flex items-center gap-2\">\r\n                                <span class=\"text-xs text-gray-400\">${formatNumber(value)}</span>\r\n                                <span class=\"w-1.5 h-1.5 rounded-full bg-green-500\"></span>\r\n                                <span class=\"text-[10px] text-gray-400\">后端</span>\r\n                            </div>\r\n                        </li>\r\n                    `).join('') || '<li class=\"p-2 text-xs text-gray-400\">暂无知识空间</li>';\r\n                }\r\n\r\n            }\r\n\r\n            function renderDocuments(docs) {\r\n                byId('recommendedKnowledgeList').innerHTML = docs.slice(0, 8).map(item => `\r\n                    <div class=\"flex items-start gap-3 p-3 rounded-lg border border-gray-100 hover:border-blue-200 hover:shadow-sm transition bg-gray-50/50 group\">\r\n                        <div class=\"bg-blue-100 text-blue-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0\"><i class=\"fa-solid fa-file-lines\"></i></div>\r\n                        <div class=\"flex-1 min-w-0\">\r\n                            <div class=\"flex items-center gap-2 mb-1\">\r\n                                <a href=\"${detailHref(item.id)}\" data-knowledge-link data-knowledge-id=\"${escapeHtml(item.id)}\" class=\"knowledge-result-link font-bold text-gray-800 text-sm truncate group-hover:text-blue-600 transition\">${escapeHtml(item.title)}</a>\r\n                                <span class=\"bg-blue-50 text-blue-600 text-[10px] px-1 rounded border border-blue-100\">${statusLabel(item.status)}</span>\r\n                            </div>\r\n                            <p class=\"text-xs text-gray-500 truncate mb-2\">设备：${escapeHtml(item.device)} / 类型：${escapeHtml(item.type)} / 解析：${escapeHtml(item.parseStatus || '未知')} / 向量：${escapeHtml(item.vectorStatus || '未知')}</p>\r\n                            <div class=\"flex gap-2\">\r\n                                <span class=\"bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded\">ID ${escapeHtml(item.id)}</span>\r\n                                <span class=\"bg-gray-100 text-gray-500 text-[10px] px-2 py-0.5 rounded\">${escapeHtml(item.createdAt ? String(item.createdAt).slice(0, 10) : '后端文档')}</span>\r\n                            </div>\r\n                        </div>\r\n                        <div class=\"flex flex-col items-end justify-between shrink-0 h-full text-xs text-gray-400\">\r\n                            <div class=\"text-right mb-2\">来源：/api/knowledge<br>${escapeHtml(statusLabel(item.vectorStatus))}</div>\r\n                            <div class=\"flex gap-2\">\r\n                                <a href=\"${detailHref(item.id)}\" data-knowledge-link data-knowledge-id=\"${escapeHtml(item.id)}\" class=\"text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition\">查看详情</a>\r\n                                <button data-viewer=\"${escapeHtml(item.id)}\" class=\"text-gray-500 border border-gray-200 bg-white hover:bg-gray-50 px-3 py-1 rounded transition\">原文</button>\r\n                                <button data-quote=\"${escapeHtml(item.title)}\" class=\"text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition\"><i class=\"fa-solid fa-link\"></i> 引用</button>\r\n                            </div>\r\n                        </div>\r\n                    </div>\r\n                `).join('') || '<div class=\"rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400\">后端暂无知识文档，请先上传或等待管理员审核入库。</div>';\r\n            }\r\n\r\n            function renderResults(results, query) {\r\n                state.lastResults = results;\r\n                byId('recommendedKnowledgeList').innerHTML = results.map(item => `\r\n                    <div class=\"flex items-start gap-3 p-3 rounded-lg border border-blue-100 hover:shadow-sm transition bg-blue-50/40 group\">\r\n                        <div class=\"bg-white text-blue-600 w-10 h-10 rounded-lg flex items-center justify-center text-xl shrink-0\"><i class=\"fa-solid fa-magnifying-glass-chart\"></i></div>\r\n                        <div class=\"flex-1 min-w-0\">\r\n                            <div class=\"flex items-center gap-2 mb-1\">\r\n                                <a href=\"${detailHref(item.id)}\" data-knowledge-link data-knowledge-id=\"${escapeHtml(item.id)}\" class=\"knowledge-result-link font-bold text-gray-800 text-sm truncate hover:text-blue-600 transition\">${escapeHtml(item.title)}</a>\r\n                                <span class=\"bg-white text-blue-600 text-[10px] px-1 rounded border border-blue-100\">score ${(Number(item.score || 0) * 100).toFixed(0)}</span>\r\n                            </div>\r\n                            <p class=\"text-xs text-gray-600 leading-5 line-clamp-2\">${escapeHtml(item.snippet)}</p>\r\n                            <div class=\"flex gap-2 mt-2\">\r\n                                <span class=\"bg-white text-gray-500 text-[10px] px-2 py-0.5 rounded\">文档 ${escapeHtml(item.id)}</span>\r\n                                ${item.pageNumber ? `<span class=\"bg-white text-gray-500 text-[10px] px-2 py-0.5 rounded\">第 ${escapeHtml(item.pageNumber)} 页</span>` : ''}\r\n                                <span class=\"bg-white text-gray-500 text-[10px] px-2 py-0.5 rounded\">${escapeHtml(item.sourceType)}</span>\r\n                            </div>\r\n                        </div>\r\n                        <div class=\"flex gap-2 shrink-0\">\r\n                            <a href=\"${detailHref(item.id)}\" data-knowledge-link data-knowledge-id=\"${escapeHtml(item.id)}\" class=\"text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition\">查看详情</a>\r\n                            <button data-viewer=\"${escapeHtml(item.id)}\" class=\"text-gray-500 border border-gray-200 bg-white hover:bg-gray-50 px-3 py-1 rounded transition\">原文</button>\r\n                            <button data-quote=\"${escapeHtml(item.title)}：${escapeHtml(item.snippet)}\" class=\"text-blue-500 border border-blue-200 bg-white hover:bg-blue-50 px-3 py-1 rounded transition\"><i class=\"fa-solid fa-link\"></i> 引用</button>\r\n                        </div>\r\n                    </div>\r\n                `).join('') || `<div class=\"rounded-lg border border-dashed border-gray-200 p-8 text-center text-sm text-gray-400\">未检索到“${escapeHtml(query)}”相关知识。</div>`;\r\n                byId('kb-week-query').textContent = formatNumber(results.length);\r\n                byId('kb-week-query-basis').textContent = `检索接口 /api/knowledge/search 返回 ${results.length} 条`;\r\n            }\r\n\r\n            async function loadDeviceModels() {\r\n                const select = byId('deviceTypeFilter');\r\n                if (!select || typeof api.listEquipmentModels !== 'function') return;\r\n                try {\r\n                    const response = await api.listEquipmentModels();\r\n                    const models = unwrap(response) || [];\r\n                    const options = Array.isArray(models) ? models : [];\r\n                    select.innerHTML = '<option value=\"\">全部设备型号</option>' + options.map(item => {\r\n                        const value = item.model || item.deviceModel || item.code || '';\r\n                        const label = item.name || item.deviceName || value;\r\n                        return value ? `<option value=\"${escapeHtml(value)}\">${escapeHtml(value)}${label && label !== value ? ` · ${escapeHtml(label)}` : ''}</option>` : '';\r\n                    }).join('');\r\n                } catch (error) {\r\n                    console.warn('[智能知识库] 设备型号加载失败:', error);\r\n                }\r\n            }\r\n\r\n            async function loadKnowledge(keyword = '') {\r\n                byId('recommendedKnowledgeList').innerHTML = '<div class=\"p-8 text-center text-sm text-gray-400\">正在从 /api/knowledge 加载知识库...</div>';\r\n                await window.KnowledgeBaseData?.refresh?.();\r\n                const response = await api.listKnowledge({ keyword });\r\n                const remoteDocs = (unwrap(response) || []).map(normalizeDocument);\r\n                const localDocs = window.KnowledgeBaseData?.getItems\r\n                    ? window.KnowledgeBaseData.getItems().filter(item => item.sourceType === 'LOCAL_ADDED').map(normalizeLocalKnowledgeItem)\r\n                    : [];\r\n                const docs = localDocs.concat(remoteDocs);\r\n                state.documents = docs;\r\n                renderStats(docs);\r\n                renderSideLists(docs);\r\n                renderDocuments(docs);\r\n            }\r\n\r\n            function setModeButton(active) {\r\n                const activeCls = ['bg-blue-50', 'border-blue-200', 'text-blue-600', 'font-medium'];\r\n                const idleCls = ['bg-white', 'border-gray-200', 'text-gray-600'];\r\n                [\r\n                    { id: 'textSearchModeBtn', active: active === 'text' },\r\n                    { id: 'imageSearchModeBtn', active: active === 'image' }\r\n                ].forEach(item => {\r\n                    const el = byId(item.id);\r\n                    if (!el) return;\r\n                    activeCls.forEach(cls => el.classList.toggle(cls, item.active));\r\n                    idleCls.forEach(cls => el.classList.toggle(cls, !item.active));\r\n                });\r\n            }\r\n\r\n            function semanticExpand() {\r\n                const input = byId('knowledgeSearchInput');\r\n                const raw = input.value.trim();\r\n                const base = raw || '高压水泵振动升高';\r\n                const additions = ['可能原因', '处理步骤', '安全隔离', '历史案例', '检修标准'];\r\n                input.value = `${base} ${additions.filter(item => !base.includes(item)).join(' ')}`.trim();\r\n                input.focus();\r\n            }\r\n\r\n            function buildSearchPayload(query) {\r\n                const mode = byId('searchModeSelect') ? byId('searchModeSelect').value : state.mode;\r\n                const fileType = byId('fileTypeSelect') ? byId('fileTypeSelect').value : '';\r\n                const deviceModel = byId('deviceTypeFilter') ? byId('deviceTypeFilter').value : '';\r\n                const topK = byId('topKSelect') ? Number(byId('topKSelect').value) : 10;\r\n                return {\r\n                    query,\r\n                    deviceModel: deviceModel || undefined,\r\n                    mode,\r\n                    fileType: fileType || undefined,\r\n                    topK,\r\n                    withHighlights: true,\r\n                    searchTypes: mode === 'hybrid' ? ['vector', 'keyword', 'exact'] : [mode]\r\n                };\r\n            }\r\n\r\n            async function runSearch() {\r\n                const query = byId('knowledgeSearchInput').value.trim() || '设备异常 振动 温升 检修';\r\n                byId('recommendedKnowledgeList').innerHTML = '<div class=\"p-8 text-center text-sm text-gray-400\">正在调用统一检索 /api/knowledge/search...</div>';\r\n                let response;\r\n                if (state.imageFile) {\r\n                    const form = new FormData();\r\n                    form.append('text', query);\r\n                    form.append('image', state.imageFile);\r\n                    form.append('topK', String(byId('topKSelect') ? byId('topKSelect').value : 10));\r\n                    const fileType = byId('fileTypeSelect') ? byId('fileTypeSelect').value : '';\r\n                    if (fileType) form.append('fileType', fileType);\r\n                    const deviceModel = byId('deviceTypeFilter') ? byId('deviceTypeFilter').value : '';\r\n                    if (deviceModel) form.append('deviceModel', deviceModel);\r\n                    response = await api.searchKnowledge(form);\r\n                } else {\r\n                    response = await api.searchKnowledge(buildSearchPayload(query));\r\n                }\r\n                renderResults(normalizeSearchResults(unwrap(response)), query);\r\n                addSearchLog(query);\r\n            }\r\n\r\n            function addSearchLog(query) {\r\n                const list = document.querySelector('.col-span-4 ul');\r\n                if (!list) return;\r\n                const now = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });\r\n                list.insertAdjacentHTML('afterbegin', `<li class=\"flex justify-between\"><span class=\"truncate text-gray-500\">${escapeHtml(query)}</span> <span class=\"text-gray-400\">${now}</span></li>`);\r\n                while (list.children.length > 5) list.lastElementChild.remove();\r\n            }\r\n\r\n            byId('knowledgeSearchBtn').addEventListener('click', runSearch);\r\n            byId('knowledgeSearchInput').addEventListener('keydown', event => { if (event.key === 'Enter') runSearch(); });\r\n            byId('textSearchModeBtn').addEventListener('click', () => {\r\n                state.imageFile = null;\r\n                setModeButton('text');\r\n                byId('imageSearchInfo').classList.add('hidden');\r\n                byId('knowledgeSearchInput').placeholder = '请输入设备名称、故障现象、工单编号或知识关键词...';\r\n                byId('knowledgeSearchInput').focus();\r\n            });\r\n            byId('imageSearchModeBtn').addEventListener('click', () => byId('imageSearchInput').click());\r\n            byId('imageSearchInput').addEventListener('change', event => {\r\n                const file = event.target.files && event.target.files[0];\r\n                if (!file) return;\r\n                state.imageFile = file;\r\n                setModeButton('image');\r\n                byId('knowledgeSearchInput').placeholder = '请补充图片中的设备、现象或故障关键词...';\r\n                byId('imageSearchInfo').textContent = `已选择图片：${file.name}，检索时将调用 multipart /api/knowledge/search`;\r\n                byId('imageSearchInfo').classList.remove('hidden');\r\n            });\r\n            byId('uploadKnowledgeBtn').addEventListener('click', () => byId('knowledgeUploadInput').click());\r\n            byId('knowledgeUploadInput').addEventListener('change', async event => {\r\n                const file = event.target.files && event.target.files[0];\r\n                if (!file) return;\r\n                byId('recommendedKnowledgeList').innerHTML = `<div class=\"p-8 text-center text-sm text-gray-400\">正在上传 ${escapeHtml(file.name)} 到 /api/knowledge/documents...</div>`;\r\n                await api.uploadKnowledgeDocument({ title: file.name.replace(/\\.[^.]+$/, ''), sourceType: 'FRONTEND_UPLOAD', file });\r\n                await loadKnowledge();\r\n                event.target.value = '';\r\n            });\r\n            byId('semanticExpandBtn').addEventListener('click', semanticExpand);\r\n            byId('advancedFilterBtn').addEventListener('click', () => byId('advancedFilterPanel').classList.toggle('hidden'));\r\n            byId('searchModeSelect').addEventListener('change', event => { state.mode = event.target.value; });\r\n            document.addEventListener('click', async event => {\r\n                const knowledgeLink = event.target.closest('[data-knowledge-link]');\r\n                const viewerButton = event.target.closest('[data-viewer]');\r\n                const quoteButton = event.target.closest('[data-quote]');\r\n                if (knowledgeLink) {\r\n                    const id = knowledgeLink.dataset.knowledgeId;\r\n                    const source = state.lastResults.find(item => String(item.id) === String(id))\r\n                        || state.documents.find(item => String(item.id) === String(id));\r\n                    cacheKnowledgeDetail(id, source);\r\n                }\r\n                if (viewerButton) {\r\n                    const id = viewerButton.dataset.viewer;\r\n                    const url = `/api/knowledge/documents/${encodeURIComponent(id)}/file`;\r\n                    window.open(url, '_blank');\r\n                }\r\n                if (quoteButton) {\r\n                    const input = document.querySelector('.chat-composer input, .chat-composer textarea') || document.querySelector('input[placeholder*=\"请输入问题\"]');\r\n                    if (input) {\r\n                        input.value = `请基于以下知识进行检修建议：${quoteButton.dataset.quote}`;\r\n                        input.focus();\r\n                    }\r\n                }\r\n            });\r\n\r\n            Promise.all([loadDeviceModels(), loadKnowledge()]).catch(error => {\r\n                console.error(error);\r\n                byId('recommendedKnowledgeList').innerHTML = `<div class=\"rounded-lg border border-red-100 bg-red-50 p-6 text-sm text-red-600\">知识库接口加载失败：${escapeHtml(error.message || error)}</div>`;\r\n            });\r\n        });" },
  { name: "interactive.js", source: legacy_interactive_js },
  { name: "knowledge-graph-controller.js", source: legacy_knowledge_graph_controller_js }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts.filter(({ name }) => ![
    'UserKnowledgeCompleteView-inline-4.js',
    'UserKnowledgeCompleteView-inline-11.js',
    'multimodal-search-panel.js',
    // interactive.js contains a generic text-based fallback that turns any
    // knowledge-related click into the demo ids KB-001/KB-002/KB-003. The
    // knowledge page has its own API-backed click controller, so loading the
    // global fallback here races with the real handler and creates ghost URLs.
    'interactive.js'
  ].includes(name)))
  cleanupKnowledgeSearch = installKnowledgeSearchController()
  const root = document.querySelector<HTMLElement>('.legacy-static-page')
  root?.addEventListener('click', handleKnowledgeExampleClick)
  window.setTimeout(refreshKnowledgeClassification, 400)
})

useAutoRefresh(() => window.location.reload(), { intervalMs: 60_000 })

onBeforeUnmount(() => {
  document.querySelector<HTMLElement>('.legacy-static-page')?.removeEventListener('click', handleKnowledgeExampleClick)
  cleanupLegacyNavigation?.()
  cleanupKnowledgeSearch?.()
})
</script>

<style>
.legacy-static-page { background-color: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
        ::-webkit-scrollbar { width: 6px; height: 6px; }
        ::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 4px; }
        ::-webkit-scrollbar-track { background: transparent; }
        .ai-chat-bg { background: linear-gradient(180deg, #f8faff 0%, #ffffff 100%); }
        .search-bg { background: linear-gradient(to right, #ffffff 50%, #f0f7ff 100%); }
        .knowledge-result-link:focus-visible { outline: 2px solid #2563eb; outline-offset: 3px; border-radius: 8px; }
        .search-field-error { border-color: #fca5a5 !important; box-shadow: 0 0 0 3px rgba(248, 113, 113, 0.12); }
        .search-tab-active { background: #eff6ff; border-color: #bfdbfe; color: #2563eb; font-weight: 600; }
        .upload-drop-active { border-color: #2563eb; background: #eff6ff; }
        .knowledge-highlight { background: #dbeafe; color: #1d4ed8; border-radius: 4px; padding: 0 2px; font-weight: 700; }
        .result-located-pulse { animation: locatePulse 1.2s ease-out 1; }
        @keyframes locatePulse {
            0% { box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.26); }
            100% { box-shadow: 0 0 0 14px rgba(37, 99, 235, 0); }
        }
        .knowledge-layout { min-height: 0; }
        .knowledge-main-column { min-width: 0; }
        .knowledge-side-panel {
            width: min(440px, 34vw);
            min-width: 400px;
            min-height: 0;
        }
        .knowledge-chat-card { min-height: 0; }
        .chat-welcome-card {
            background:
                linear-gradient(135deg, rgba(37, 99, 235, 0.08), rgba(20, 184, 166, 0.05)),
                #ffffff;
        }
        @media (max-width: 1180px) {
            .knowledge-layout { overflow-y: auto; flex-direction: column; }
            .knowledge-main-column { overflow: visible; }
            .knowledge-side-panel { width: 100%; min-width: 0; min-height: 620px; }
            .knowledge-metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
            .knowledge-browser-grid { grid-template-columns: minmax(0, 1fr) !important; }
            .knowledge-browser-grid > * { grid-column: 1 / -1 !important; }
            .knowledge-search-copy { width: calc(100% - 220px) !important; }
        }
        @media (max-width: 760px) {
            .knowledge-layout { padding: 12px !important; }
            .knowledge-search-copy { width: 100% !important; }
            .knowledge-search-illustration { display: none; }
            #searchInputWrap { align-items: stretch; flex-wrap: wrap; }
            #knowledgeSearchInput { min-width: 0; }
            #knowledgeSearchBtn { width: 100%; }
            #advancedFilterPanel { grid-template-columns: minmax(0, 1fr) !important; }
        }
        @media (max-width: 520px) {
            .knowledge-metric-grid { grid-template-columns: minmax(0, 1fr) !important; }
        }
        
        /* 隐藏滚动条但保留滚动功能 (用于快捷指令栏) */
        .scrollbar-hide::-webkit-scrollbar { display: none; }
        .scrollbar-hide { -ms-overflow-style: none; scrollbar-width: none; }
</style>
