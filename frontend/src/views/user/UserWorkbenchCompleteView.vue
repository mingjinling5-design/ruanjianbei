<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden">
    <nav class="user-primary-nav app-topbar bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
            <div class="flex items-center space-x-3">
                <i class="fa-solid fa-cube text-2xl"></i>
                <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
            </div>
            
            <div class="topbar-menu flex space-x-1 text-sm font-medium">
                <a href="/user/home" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">首页</a>
                <a href="/user/workbench" class="px-4 py-2 bg-white/20 rounded cursor-pointer border-b-2 border-white transition">工作台</a>
                <a href="/user/tasks" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">任务中心</a>
                <a href="/user/knowledge" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">智能知识库</a>
                <a href="/user/devices" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">设备台账</a>
            </div>

            <UserTopbarActions />
        </nav>

        <main class="flex-1 flex overflow-hidden">
            
            <div class="flex-1 overflow-y-auto p-4 space-y-4">
                
                <div class="bg-white rounded-xl shadow-sm p-5 relative overflow-hidden">
                    <div class="flex justify-between items-center mb-4 relative z-10">
                        <div>
                            <h2 class="text-xl font-bold text-gray-800 flex items-center space-x-2">
                                <span class="text-secondary">工作台</span> <span class="text-gray-400 font-normal">/</span> <span>今日运维总览</span>
                            </h2>
                            <p class="text-gray-500 text-sm mt-1"><span data-current-user-name>维修人员</span>，早上好！专注设备健康与运维执行，保障生产稳定运行。</p>
                        </div>
                    </div>

                    <div class="workbench-summary grid grid-cols-4 gap-4 relative z-10">
                        <div class="workbench-metric bg-blue-50/80 border border-blue-100 rounded-lg p-4 flex justify-between items-center">
                            <div class="w-12 h-12 bg-blue-100 text-blue-500 rounded-lg flex items-center justify-center text-2xl shadow-sm"><i class="fa-solid fa-clipboard-list"></i></div>
                            <div class="text-right">
                                <div class="text-gray-500 text-sm font-medium">我的待办</div>
                                <div class="text-2xl font-bold text-gray-800"><span id="desk-todo-total">--</span> <span class="text-xs font-normal text-gray-500">项</span></div>
                                <div id="desk-todo-basis" class="text-xs text-gray-500 mt-1">依据待处理工单与预警</div>
                            </div>
                        </div>
                        <div class="workbench-metric bg-indigo-50/80 border border-indigo-100 rounded-lg p-4 flex justify-between items-center">
                            <div class="w-12 h-12 bg-indigo-100 text-indigo-500 rounded-lg flex items-center justify-center text-2xl shadow-sm"><i class="fa-solid fa-wrench"></i></div>
                            <div class="text-right">
                                <div class="text-gray-500 text-sm font-medium">处理中工单</div>
                                <div class="text-2xl font-bold text-gray-800"><span id="desk-processing-orders">--</span> <span class="text-xs font-normal text-gray-500">单</span></div>
                                <div id="desk-processing-basis" class="text-xs text-gray-500 mt-1">依据工单状态统计</div>
                            </div>
                        </div>
                        <div class="workbench-metric bg-teal-50/80 border border-teal-100 rounded-lg p-4 flex justify-between items-center">
                            <div class="w-12 h-12 bg-teal-100 text-teal-500 rounded-lg flex items-center justify-center text-2xl shadow-sm"><i class="fa-solid fa-clipboard-check"></i></div>
                            <div class="text-right">
                                <div class="text-gray-500 text-sm font-medium">待巡检设备</div>
                                <div class="text-2xl font-bold text-gray-800"><span id="desk-inspection-devices">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="desk-inspection-basis" class="text-xs text-gray-500 mt-1">依据 15 天内保养计划</div>
                            </div>
                        </div>
                        <div class="workbench-metric bg-orange-50/80 border border-orange-100 rounded-lg p-4 flex justify-between items-center">
                            <div class="w-12 h-12 bg-orange-100 text-orange-500 rounded-lg flex items-center justify-center text-2xl shadow-sm"><i class="fa-solid fa-triangle-exclamation"></i></div>
                            <div class="text-right">
                                <div class="text-gray-500 text-sm font-medium">设备告警</div>
                                <div class="text-2xl font-bold text-gray-800"><span id="desk-device-alerts">--</span> <span class="text-xs font-normal text-gray-500">条</span></div>
                                <div id="desk-device-alert-basis" class="text-xs text-gray-500 mt-1">依据健康分低于 75</div>
                            </div>
                        </div>
                    </div>
                    
                    <div class="absolute right-0 top-0 h-full w-1/3 pointer-events-none opacity-20">
                        <img src="https://images.unsplash.com/photo-1581091226825-a6a2a5aee158?ixlib=rb-4.0.3&auto=format&fit=crop&w=500&q=80" class="object-cover w-full h-full mask-image-gradient">
                    </div>
                </div>

                <section id="current-workorder" class="workbench-current-order bg-white rounded-xl shadow-sm p-4 border border-blue-100 flex items-center justify-between gap-4">
                    <div id="workOrderSlide" class="min-w-0 flex-1 transition-all duration-500 ease-out">
                        <div class="flex items-center gap-2 mb-1">
                            <div class="text-xs font-bold text-blue-600">待处理工单</div>
                            <span id="workOrderCounter" class="rounded-full bg-blue-50 px-2 py-0.5 text-[10px] font-bold text-blue-600 border border-blue-100">--</span>
                        </div>
                        <h3 id="workOrderTitle" class="font-bold text-gray-900 truncate">待办工单</h3>
                        <p id="workOrderMeta" class="text-xs text-gray-500 mt-1 truncate">正在加载待办工单...</p>
                        <div class="mt-2 h-1 rounded-full bg-gray-100 overflow-hidden">
                            <div id="workOrderProgress" class="h-full rounded-full bg-blue-500 transition-all duration-500" style="width:0%"></div>
                        </div>
                    </div>
                    <div class="workbench-current-order-actions flex items-center gap-2 shrink-0">
                        <button id="prevWorkOrderBtn" class="h-9 w-9 rounded-lg border border-gray-200 bg-white text-gray-500 hover:border-blue-200 hover:text-blue-600" title="上一条"><i class="fa-solid fa-angle-left"></i></button>
                        <button id="nextWorkOrderBtn" class="h-9 w-9 rounded-lg border border-gray-200 bg-white text-gray-500 hover:border-blue-200 hover:text-blue-600" title="下一条"><i class="fa-solid fa-angle-right"></i></button>
                        <button id="viewWorkOrderBtn" class="rounded-lg border border-blue-100 bg-blue-50 px-3 py-2 text-xs font-bold text-blue-700 hover:bg-blue-100">查看工单详情</button>
                        <button id="locateChatBtn" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs font-bold text-gray-600 hover:border-blue-200 hover:text-blue-600">转到对话</button>
                    </div>
                </section>

                <div class="workbench-content-grid grid grid-cols-12 gap-4">
                    
                    <div class="col-span-3 flex flex-col gap-4">
                        <div class="bg-white rounded-xl shadow-sm p-4 flex-1 border border-gray-100">
                            <div class="flex justify-between items-center mb-4">
                                <h3 class="font-bold text-gray-800 text-sm">我的待办 <span id="desk-todo-badge" class="bg-red-500 text-white text-[10px] px-1.5 rounded-full ml-1">--</span></h3>
                                <a href="/user/tasks#todo" class="text-blue-500 text-xs hover:underline">全部待办 <i class="fa-solid fa-angle-right"></i></a>
                            </div>
                            <ul id="desk-todo-list" class="space-y-3 text-sm text-gray-600"></ul>
                        </div>
                        <div class="bg-white rounded-xl shadow-sm p-4 flex-1 border border-gray-100">
                            <div class="flex justify-between items-center mb-3">
                                <h3 class="font-bold text-gray-800 text-sm">知识推荐</h3>
                                <a href="/user/knowledge" class="text-blue-500 text-xs hover:underline">更多 <i class="fa-solid fa-angle-right"></i></a>
                            </div>
                            <ul id="desk-knowledge-list" class="space-y-3 text-xs text-gray-600"></ul>
                        </div>
                    </div>

                    <div class="col-span-5 flex flex-col gap-4">
                        <div class="bg-white rounded-xl shadow-sm p-4 flex-1 border border-gray-100 flex flex-col">
                            <div class="flex justify-between items-center mb-4">
                                <h3 class="font-bold text-gray-800 text-sm">今日重点任务</h3>
                                <a href="/user/tasks#focus" class="text-blue-500 text-xs hover:underline">更多 <i class="fa-solid fa-angle-right"></i></a>
                            </div>
                            <div class="relative border-l-2 border-blue-100 ml-2 space-y-4 flex-1 pt-2">
                                <div class="relative pl-4">
                                    <div class="absolute -left-[5px] top-1 w-2.5 h-2.5 bg-blue-500 rounded-full border-2 border-white shadow-sm"></div>
                                    <div class="flex items-center text-sm"><span class="text-gray-500 font-bold w-12 text-xs">08:30</span> <span class="font-medium text-gray-700 flex-1 ml-1 truncate">1#循环水泵巡检更换</span> <span class="text-xs text-gray-400">机修班组</span></div>
                                </div>
                                <div class="relative pl-4">
                                    <div class="absolute -left-[5px] top-1 w-2.5 h-2.5 bg-blue-500 rounded-full border-2 border-white shadow-sm"></div>
                                    <div class="flex items-center text-sm"><span class="text-gray-500 font-bold w-12 text-xs">10:00</span> <span class="font-medium text-gray-700 flex-1 ml-1 truncate">冷却塔风机维护保养</span> <span class="text-xs text-gray-400">电气班组</span></div>
                                </div>
                                <div class="relative pl-4">
                                    <div class="absolute -left-[5px] top-1 w-2.5 h-2.5 bg-gray-300 rounded-full border-2 border-white"></div>
                                    <div class="flex items-center text-sm"><span class="text-gray-400 font-bold w-12 text-xs">13:30</span> <span class="font-medium text-gray-700 flex-1 ml-1 truncate">2#引风机联轴器对中</span> <span class="text-xs text-gray-400">机修班组</span></div>
                                </div>
                                <div class="relative pl-4">
                                    <div class="absolute -left-[5px] top-1 w-2.5 h-2.5 bg-gray-300 rounded-full border-2 border-white"></div>
                                    <div class="flex items-center text-sm"><span class="text-gray-400 font-bold w-12 text-xs">15:30</span> <span class="font-medium text-gray-700 flex-1 ml-1 truncate">3#变压器油样取样</span> <span class="text-xs text-gray-400">试验班组</span></div>
                                </div>
                            </div>
                            <div class="text-center mt-2"><a href="/user/tasks#focus" class="text-xs text-blue-500 hover:underline">查看任务明细 <i class="fa-solid fa-angle-right"></i></a></div>
                        </div>
                        
                        <div class="bg-white rounded-xl shadow-sm p-4 h-[330px] flex flex-col border border-gray-100">
                            <div class="flex items-center justify-between gap-3 mb-3">
                                <h3 class="font-bold text-gray-800 text-sm">快捷数据看板</h3>
                                <span id="desk-chart-basis" class="shrink-0 whitespace-nowrap rounded-full bg-gray-50 px-2 py-1 text-[9px] font-semibold text-gray-400">工单统计</span>
                            </div>
                            <div class="grid flex-1 min-h-0 grid-rows-[minmax(0,1fr)_112px] gap-3">
                                <section class="flex min-w-0 flex-col">
                                    <div class="flex items-center justify-between gap-2">
                                        <span class="text-[11px] font-bold text-gray-600">工单处理趋势</span>
                                        <span class="rounded-full bg-blue-50 px-2 py-0.5 text-[9px] font-bold text-blue-600">近 7 天</span>
                                    </div>
                                    <div class="mt-1 min-h-0 flex-1" id="chart-trend"></div>
                                </section>
                                <section class="flex min-w-0 flex-col border-t border-gray-100 pt-3">
                                    <div class="flex items-center justify-between gap-2"><span class="text-[11px] font-bold text-gray-600">工单状态分布</span><span class="text-[9px] text-gray-400">实时结构</span></div>
                                    <div class="mt-1 grid min-h-0 flex-1 grid-cols-[86px_minmax(0,1fr)] items-center gap-3">
                                        <div class="h-full min-h-0" id="chart-pie"></div>
                                        <div id="desk-status-legend" class="space-y-2"></div>
                                    </div>
                                </section>
                            </div>
                        </div>
                    </div>

                    <div class="col-span-4 flex flex-col gap-4">
                        <div class="bg-white rounded-xl shadow-sm p-4 flex-1 border border-gray-100 flex flex-col">
                            <div class="flex justify-between items-center mb-4">
                                <h3 class="font-bold text-gray-800 text-sm">设备告警</h3>
                                <a href="/user/tasks#warnings" class="text-blue-500 text-xs hover:underline">更多 <i class="fa-solid fa-angle-right"></i></a>
                            </div>
                            <ul class="space-y-3 text-xs flex-1">
                                <li class="flex items-center justify-between">
                                    <span class="text-gray-400 w-[110px] truncate">WO-20250516-0012</span>
                                    <span class="text-gray-700 font-medium truncate flex-1 px-2">1#冷却水泵振动异常</span>
                                    <span class="text-red-500 bg-red-50 px-1.5 py-0.5 rounded text-[10px] border border-red-100 shrink-0">待处理</span>
                                </li>
                                <li class="flex items-center justify-between">
                                    <span class="text-gray-400 w-[110px] truncate">WO-20250516-0309</span>
                                    <span class="text-gray-700 font-medium truncate flex-1 px-2">变频器过流故障</span>
                                    <span class="text-blue-500 bg-blue-50 px-1.5 py-0.5 rounded text-[10px] border border-blue-100 shrink-0">处理中</span>
                                </li>
                                <li class="flex items-center justify-between">
                                    <span class="text-gray-400 w-[110px] truncate">WO-20250515-0023</span>
                                    <span class="text-gray-700 font-medium truncate flex-1 px-2">2#风机轴承温升高</span>
                                    <span class="text-blue-500 bg-blue-50 px-1.5 py-0.5 rounded text-[10px] border border-blue-100 shrink-0">处理中</span>
                                </li>
                                <li class="flex items-center justify-between">
                                    <span class="text-gray-400 w-[110px] truncate">WO-20250515-0016</span>
                                    <span class="text-gray-700 font-medium truncate flex-1 px-2">空压机泄漏报警</span>
                                    <span class="text-green-600 bg-green-50 px-1.5 py-0.5 rounded text-[10px] border border-green-100 shrink-0">已完成</span>
                                </li>
                                <li class="flex items-center justify-between">
                                    <span class="text-gray-400 w-[110px] truncate">WO-20250514-0031</span>
                                    <span class="text-gray-700 font-medium truncate flex-1 px-2">备用泵超温高</span>
                                    <span class="text-green-600 bg-green-50 px-1.5 py-0.5 rounded text-[10px] border border-green-100 shrink-0">已完成</span>
                                </li>
                            </ul>
                            <div class="text-center mt-2"><a href="/user/tasks#warnings" class="text-xs text-blue-500 hover:underline">查看全部告警 <i class="fa-solid fa-angle-right"></i></a></div>
                        </div>
                        
                        <div class="bg-white rounded-xl shadow-sm p-4 h-[220px] flex flex-col border border-gray-100 relative">
                            <span class="absolute text-[10px] text-gray-500 top-4 left-4 z-10">设备告警趋势分布</span>
                            <span id="desk-alert-chart-basis" class="absolute text-[10px] text-gray-400 top-4 right-4 z-10">依据设备台账</span>
                            <div class="w-full h-full pt-4" id="chart-bar"></div>
                        </div>
                    </div>
                </div>
                
                <div class="bg-white rounded-xl shadow-sm p-4 border border-gray-100 mb-6">
                     <div class="flex items-center">
                         <span class="font-bold text-gray-800 text-sm mr-8 shrink-0">常用入口</span>
                         <div class="flex justify-around flex-1">
                             <a href="/user/home" class="flex items-center gap-3 hover:opacity-80 transition no-underline" aria-label="系统能力总览">
                                 <div class="text-blue-500 bg-blue-50 w-10 h-10 rounded-full flex items-center justify-center text-lg"><i class="fa-solid fa-shield-halved"></i></div>
                                 <div><div class="text-sm font-bold text-gray-800">系统能力总览</div><div class="text-[10px] text-gray-400">了解平台核心能力</div></div>
                             </a>
                             <a href="/user/home#dashboard-summary" class="flex items-center gap-3 hover:opacity-80 transition no-underline" aria-label="数据报表中心">
                                 <div class="text-indigo-500 bg-indigo-50 w-10 h-10 rounded-full flex items-center justify-center text-lg"><i class="fa-solid fa-chart-line"></i></div>
                                 <div><div class="text-sm font-bold text-gray-800">数据报表中心</div><div class="text-[10px] text-gray-400">多维度统计分析报表</div></div>
                             </a>
                             <a href="/user/devices" class="flex items-center gap-3 hover:opacity-80 transition no-underline" aria-label="设备健康评估">
                                 <div class="text-teal-500 bg-teal-50 w-10 h-10 rounded-full flex items-center justify-center text-lg"><i class="fa-solid fa-heart-pulse"></i></div>
                                 <div><div class="text-sm font-bold text-gray-800">设备健康评估</div><div class="text-[10px] text-gray-400">设备健康趋势分析</div></div>
                             </a>
                             <a href="/user/tasks#orders" class="flex items-center gap-3 hover:opacity-80 transition no-underline" aria-label="检修绩效看板">
                                 <div class="text-blue-500 bg-blue-50 w-10 h-10 rounded-full flex items-center justify-center text-lg"><i class="fa-solid fa-mobile-screen"></i></div>
                            <div><div class="text-sm font-bold text-gray-800">检修绩效看板</div><div class="text-[10px] text-gray-400">团队绩效指标</div></div>
                             </a>
                         </div>
                     </div>
                </div>
            </div>

            <aside id="chat-assistant" class="workbench-chat-panel bg-white border-l border-gray-200 flex flex-col shrink-0 shadow-[-6px_0_24px_rgba(15,23,42,0.06)] z-10">
                <div id="device-info" class="border-b border-gray-100 bg-slate-50 px-5 py-4">
                    <div class="flex flex-wrap items-start justify-between gap-4">
                        <div class="flex items-start gap-3">
                            <div class="w-10 h-10 rounded-xl bg-blue-600 text-white flex items-center justify-center font-bold shadow-sm"><i class="fa-solid fa-robot"></i></div>
                            <div>
                                <div class="flex items-center gap-2">
                                    <h2 class="font-bold text-gray-900 text-lg">智能对话助手</h2>
                                    <span class="flex items-center text-[10px] text-green-700 bg-green-50 px-2 py-0.5 rounded-full border border-green-200"><span class="w-1.5 h-1.5 bg-green-500 rounded-full mr-1"></span>已连接知识库</span>
                                </div>
                                <p class="text-xs text-gray-500 mt-1">基于设备台账、知识库与工单信息进行辅助检修</p>
                            </div>
                        </div>
                        <div class="flex flex-wrap items-center gap-2">
                            <button id="refreshContextBtn" class="h-8 rounded-lg border border-gray-200 bg-white px-3 text-xs font-medium text-gray-600 transition hover:border-blue-200 hover:bg-blue-50 hover:text-blue-600" title="刷新当前设备上下文"><i class="fa-solid fa-rotate-right mr-1"></i>刷新上下文</button>
                            <button id="viewDeviceBtn" class="h-8 rounded-lg border border-blue-100 bg-blue-50 px-3 text-xs font-medium text-blue-700 transition hover:bg-blue-100"><i class="fa-regular fa-eye mr-1"></i>查看设备详情</button>
                            <button id="clearChatBtn" class="h-8 rounded-lg border border-gray-200 bg-white px-3 text-xs font-medium text-gray-600 transition hover:border-red-200 hover:bg-red-50 hover:text-red-600"><i class="fa-regular fa-trash-can mr-1"></i>清空对话</button>
                        </div>
                    </div>

                    <div class="mt-4 grid grid-cols-[minmax(220px,280px)_1fr] gap-3 items-end">
                        <label class="block">
                            <span class="mb-1 block text-[11px] font-bold text-gray-500">当前设备</span>
                            <select id="deviceSelect" class="h-10 w-full rounded-lg border border-gray-200 bg-white px-3 text-sm font-medium text-gray-800 outline-none transition focus:border-blue-500 focus:ring-2 focus:ring-blue-100">
                                <option value="DX-2025">DX-2025 电机控制柜</option>
                                <option value="RB-410">RB-410 机器人关节</option>
                                <option value="VF-800">VF-800 变频器</option>
                            </select>
                        </label>
                        <div>
                            <div class="mb-1 flex items-center justify-between gap-2">
                                <span class="text-[11px] font-bold text-gray-500">设备上下文</span>
                                <span id="contextUpdatedAt" class="text-[11px] text-gray-400">未刷新</span>
                            </div>
                            <div id="deviceMeta" class="grid grid-cols-4 gap-2 text-xs"></div>
                        </div>
                    </div>
                </div>

                <div id="chatMessages" class="flex-1 overflow-y-auto p-5 space-y-5 ai-chat-bg text-sm"></div>

                <div id="chat-input-area" class="p-4 bg-white border-t border-gray-100">
                    <div id="attachment-area" class="hidden flex flex-wrap gap-2 mb-3"></div>
                    <div class="mb-2 flex flex-wrap gap-2 text-[11px]">
                        <button type="button" data-workbench-example="摩托车发动机火花塞标准间隙和安装扭矩是多少？请依据维修手册标明页码。" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">火花塞间隙与扭矩</button>
                        <button type="button" data-workbench-example="摩托车发动机进气门和排气门的间隙标准值分别是多少？请标明手册页码。" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">进排气门间隙</button>
                        <button type="button" data-workbench-example="摩托车发动机安装完成后应加注多少机油？请区分是否更换精滤芯并标明页码。" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-blue-700 hover:bg-blue-100">机油加注量</button>
                    </div>
                    <textarea id="chatInput" rows="3" class="w-full resize-none rounded-xl border border-gray-200 bg-gray-50 px-4 py-3 text-sm text-gray-700 outline-none transition focus:border-blue-500 focus:bg-white focus:ring-2 focus:ring-blue-100" placeholder="请输入设备问题、故障现象或检修需求..."></textarea>
                    <div class="flex items-center justify-between mt-3">
                        <div class="flex items-center gap-2">
                            <input id="fileInput" type="file" multiple class="hidden" accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.csv">
                            <button id="attachBtn" class="h-9 w-9 rounded-lg border border-gray-200 bg-white text-gray-500 hover:text-blue-600 hover:border-blue-200 hover:bg-blue-50 transition" title="选择附件"><i class="fa-solid fa-paperclip"></i></button>
                            <button id="quoteOrderBtn" class="h-9 rounded-lg border border-blue-100 bg-blue-50 px-3 text-xs font-medium text-blue-700 hover:bg-blue-100 transition"><i class="fa-solid fa-file-lines mr-1"></i>引用当前工单</button>
                        </div>
                        <div class="flex items-center gap-2">
                            <button id="smartWorkOrderBtn" type="button" class="h-9 rounded-lg border border-emerald-200 bg-emerald-50 px-3 text-xs font-bold text-emerald-700 hover:bg-emerald-100"><i class="fa-solid fa-wand-magic-sparkles mr-1"></i>生成并提交智能工单</button>
                            <button id="sendBtn" class="h-9 rounded-lg bg-blue-600 px-4 text-sm font-bold text-white hover:bg-blue-700 transition shadow-sm"><i class="fa-solid fa-paper-plane mr-1"></i>发送</button>
                        </div>
                    </div>
                    <div id="smartWorkOrderStatus" class="mt-2 hidden text-xs"></div>
                </div>
            </aside>

        </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import { createAuthenticatedAssetLoader, isProtectedAssetUrl } from '@/utils/authenticatedAsset'
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import legacy_knowledge_base_data_js from '@/legacy/scripts/knowledge-base-data.js?raw'
import legacy_knowledge_search_service_js from '@/legacy/scripts/knowledge-search-service.js?raw'
import legacy_interactive_js from '@/legacy/scripts/interactive.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined
let protectedImageObserver: MutationObserver | undefined
const authenticatedAssets = createAuthenticatedAssetLoader()

function selectMotorcycleEngineByDefault(force = false) {
  const select = document.getElementById('deviceSelect') as HTMLSelectElement | null
  if (!select || (!force && localStorage.getItem('workbench-chat-device-id'))) return
  const option = Array.from(select.options).find(item => item.textContent?.includes('摩托车发动机'))
  if (!option) return
  select.value = option.value
  select.dispatchEvent(new Event('change', { bubbles: true }))
}

function setSmartWorkOrderStatus(message: string, success: boolean) {
  const status = document.getElementById('smartWorkOrderStatus')
  if (!status) return
  status.textContent = message
  status.className = `mt-2 text-xs ${success ? 'text-emerald-600' : 'text-red-600'}`
}

async function submitSmartWorkOrderFromWorkbench() {
  const api = (window as any).MaintenanceApi
  const input = document.getElementById('chatInput') as HTMLTextAreaElement | null
  const select = document.getElementById('deviceSelect') as HTMLSelectElement | null
  const button = document.getElementById('smartWorkOrderBtn') as HTMLButtonElement | null
  const faultPhenomenon = input?.value.trim() || ''
  if (!api?.generateWorkOrderSummary || !api?.submitSmartWorkOrder) {
    setSmartWorkOrderStatus('真实智能工单接口尚未加载，请刷新页面后重试。', false)
    return
  }
  if (!faultPhenomenon) {
    setSmartWorkOrderStatus('请先输入故障现象或点击一个经典示例。', false)
    input?.focus()
    return
  }
  const deviceId = Number(select?.value || 0) || undefined
  const deviceName = select?.selectedOptions[0]?.textContent?.trim() || '摩托车发动机'
  button?.setAttribute('disabled', 'true')
  setSmartWorkOrderStatus('正在生成工单总结...', true)
  try {
    const summaryResponse = await api.generateWorkOrderSummary({
      deviceId,
      deviceName,
      deviceModel: deviceName,
      faultPhenomenon,
      knowledgeSources: [],
      completedSteps: []
    })
    const summary = summaryResponse?.data ?? summaryResponse
    if (summary?.generationMode !== 'LLM') {
      throw new Error('千问未成功生成工单总结，本次未提交，避免规则文本冒充 AI 工单。')
    }
    const orderResponse = await api.submitSmartWorkOrder({
      ...summary,
      deviceId,
      deviceName,
      deviceModel: deviceName,
      faultPhenomenon,
      title: `${deviceName} 智能检修工单`,
      source: '智能分析 + 知识库'
    })
    const order = orderResponse?.data ?? orderResponse
    setSmartWorkOrderStatus(`智能工单已真实入库：${order?.workOrderNo || order?.code || order?.id || '已创建'}`, true)
  } catch (error) {
    setSmartWorkOrderStatus(error instanceof Error ? error.message : '智能工单创建失败', false)
  } finally {
    button?.removeAttribute('disabled')
  }
}

function handleWorkbenchEnhancementClick(event: Event) {
  const target = event.target as HTMLElement | null
  const example = target?.closest<HTMLElement>('[data-workbench-example]')
  if (example) {
    selectMotorcycleEngineByDefault(true)
    const input = document.getElementById('chatInput') as HTMLTextAreaElement | null
    if (input) {
      input.value = example.dataset.workbenchExample || ''
      input.dispatchEvent(new Event('input', { bubbles: true }))
      input.focus()
    }
    return
  }
  if (target?.closest('#smartWorkOrderBtn')) void submitSmartWorkOrderFromWorkbench()
}

function hydrateProtectedImages(root: ParentNode) {
  root.querySelectorAll<HTMLImageElement>('img[data-role="reference-image"]').forEach((image) => {
    if ((image.getAttribute('src') || '').startsWith('blob:')) return
    const sourceUrl = image.dataset.authenticatedSource || image.getAttribute('src') || ''
    if (!isProtectedAssetUrl(sourceUrl) || image.dataset.authenticatedPending === 'true') return

    image.dataset.authenticatedSource = sourceUrl
    image.dataset.authenticatedPending = 'true'
    void authenticatedAssets.load(sourceUrl).then((objectUrl) => {
      if (objectUrl && image.isConnected) image.src = objectUrl
    }).finally(() => {
      delete image.dataset.authenticatedPending
    })
  })
}

const workbenchChartLayoutScript = `
document.addEventListener('DOMContentLoaded', async function() {
  const chartData = window.MaintenanceChartData;
  if (!chartData || !window.echarts) return;
  try { await chartData.refresh(); } catch (error) { console.warn('[workbench] chart layout refresh failed:', error); }
  window.setTimeout(function() {
    const trendNode = document.getElementById('chart-trend');
    const pieNode = document.getElementById('chart-pie');
    const legendNode = document.getElementById('desk-status-legend');
    if (!trendNode || !pieNode || !legendNode) return;
    const trend = chartData.orderTrend();
    const statusItems = chartData.statusDistribution();
    const totalOrders = chartData.workOrders.length;
    const basisNode = document.getElementById('desk-chart-basis');
    if (basisNode) basisNode.textContent = totalOrders + ' 单 · 近 7 天';
    const colors = ['#3b82f6', '#8b5cf6', '#06b6d4', '#10b981'];
    const trendChart = echarts.getInstanceByDom(trendNode) || echarts.init(trendNode);
    const pieChart = echarts.getInstanceByDom(pieNode) || echarts.init(pieNode);

    trendChart.setOption({
      animationDuration: 360,
      tooltip: { trigger: 'axis', confine: true, textStyle: { fontSize: 11 } },
      legend: { data: ['新建工单', '处理中'], top: 0, right: 4, itemWidth: 9, itemHeight: 9, itemGap: 12, textStyle: { fontSize: 10, color: '#64748b' } },
      grid: { left: 4, right: 10, top: 28, bottom: 3, containLabel: true },
      xAxis: { type: 'category', boundaryGap: false, data: trend.days, axisTick: { show: false }, axisLine: { lineStyle: { color: '#dbe3ef' } }, axisLabel: { color: '#94a3b8', fontSize: 9, margin: 9, hideOverlap: true } },
      yAxis: { type: 'value', minInterval: 1, axisLine: { show: false }, axisTick: { show: false }, splitLine: { lineStyle: { type: 'dashed', color: '#edf2f7' } }, axisLabel: { color: '#94a3b8', fontSize: 9 } },
      series: [
        { name: '新建工单', type: 'line', smooth: 0.35, symbol: 'circle', symbolSize: 6, showSymbol: true, lineStyle: { width: 2.5, color: '#3b82f6' }, itemStyle: { color: '#3b82f6', borderColor: '#ffffff', borderWidth: 1.5 }, emphasis: { focus: 'series' }, data: trend.submitted },
        { name: '处理中', type: 'line', smooth: 0.35, symbol: 'circle', symbolSize: 6, showSymbol: true, lineStyle: { width: 2.5, color: '#10b981' }, itemStyle: { color: '#10b981', borderColor: '#ffffff', borderWidth: 1.5 }, emphasis: { focus: 'series' }, data: trend.processing }
      ]
    }, true);

    pieChart.setOption({
      animationDuration: 360,
      tooltip: { trigger: 'item', confine: true, formatter: '{b}<br/>{c} 单 · {d}%', textStyle: { fontSize: 11 } },
      legend: { show: false },
      series: [{
        type: 'pie',
        radius: ['54%', '76%'],
        center: ['50%', '52%'],
        silent: false,
        avoidLabelOverlap: true,
        label: { show: true, position: 'center', formatter: '总数\\n' + totalOrders, fontSize: 13, lineHeight: 18, fontWeight: 800, color: '#334155' },
        labelLine: { show: false },
        itemStyle: { borderColor: '#ffffff', borderWidth: 2 },
        emphasis: { scaleSize: 4 },
        data: statusItems.map(function(item, index) { return { value: item.value, name: item.name, itemStyle: { color: colors[index] } }; })
      }]
    }, true);

    legendNode.innerHTML = statusItems.map(function(item, index) {
      const percent = totalOrders ? Math.round((item.value / totalOrders) * 100) : 0;
      return '<div class="flex items-center justify-between gap-2 text-[10px]">' +
        '<span class="flex min-w-0 items-center gap-2 text-gray-500"><i class="h-2 w-2 shrink-0 rounded-full" style="background:' + colors[index] + '"></i><b class="truncate font-medium">' + item.name + '</b></span>' +
        '<span class="shrink-0 font-bold text-gray-700">' + item.value + '<em class="ml-1 font-normal not-italic text-gray-400">' + percent + '%</em></span>' +
      '</div>';
    }).join('');
    trendChart.resize();
    pieChart.resize();
  }, 160);
});
`

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "notification-center.js", source: legacy_notification_center_js },
  { name: "knowledge-base-data.js", source: legacy_knowledge_base_data_js },
  { name: "knowledge-search-service.js", source: legacy_knowledge_search_service_js },
  { name: "UserWorkbenchCompleteView-inline-6.js", source: "function resolveWorkbenchUserName() {\n            const raw = localStorage.getItem('username') || '';\n            if (!raw || raw === 'worker') return '维修人员';\n            return raw;\n        }\n        document.addEventListener('DOMContentLoaded', function() {\n            const name = resolveWorkbenchUserName();\n            document.querySelectorAll('[data-current-user-name]').forEach(function(node) {\n                node.textContent = name;\n            });\n        });\n        window.tailwind = window.tailwind || {};\n        tailwind.config = {\n            theme: {\n                extend: {\n                    colors: {\n                        primary: '#16428c', \n                        secondary: '#3b82f6', \n                        bgGray: '#f0f2f5', \n                    }\n                }\n            }\n        }" },
  { name: "UserWorkbenchCompleteView-inline-7.js", source: "document.addEventListener('DOMContentLoaded', async function() {\n            const chartData = window.MaintenanceChartData;\n            try {\n                await chartData.refresh();\n            } catch (error) {\n                console.warn('Failed to refresh workbench charts:', error);\n            }\n            const trend = chartData.orderTrend();\n            const statusItems = chartData.statusDistribution();\n            const alertStats = chartData.alertTypes();\n            const totalOrders = chartData.workOrders.length;\n            const colors = ['#3b82f6', '#8b5cf6', '#06b6d4', '#10b981'];\n            const byId = id => document.getElementById(id);\n            const setText = (id, value) => { const el = byId(id); if (el) el.textContent = value; };\n            const setHtml = (id, value) => { const el = byId(id); if (el) el.innerHTML = value; };\n            const formatNumber = value => Number(value || 0).toLocaleString('zh-CN');\n            const escapeHtml = value => String(value).replace(/[&<>\"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;' }[char]));\n            const statusCount = status => chartData.workOrders.filter(order => order.status === status).length;\n            const pendingOrders = statusCount('待处理');\n            const processingOrders = statusCount('处理中');\n            const confirmingOrders = statusCount('待确认');\n            const dueInspectionDevices = chartData.devices.filter(device => device.nextMaintenanceDays <= 15);\n            const alertDevices = chartData.devices.filter(device => device.health < 75);\n            const todoItems = [\n                { label: '工单待处理', count: pendingOrders, icon: 'fa-solid fa-file-lines text-blue-400', hot: true },\n                { label: '处理结果待确认', count: confirmingOrders, icon: 'fa-solid fa-clipboard-check text-indigo-400', hot: true },\n                { label: '设备告警', count: alertDevices.length, icon: 'fa-solid fa-triangle-exclamation text-orange-400', hot: true },\n                { label: '15天内巡检保养', count: dueInspectionDevices.length, icon: 'fa-regular fa-calendar-check text-teal-400', hot: dueInspectionDevices.length > 0 }\n            ];\n            const totalTodo = todoItems.reduce((sum, item) => sum + item.count, 0);\n\n            setText('desk-todo-total', formatNumber(totalTodo));\n            setText('desk-processing-orders', formatNumber(processingOrders));\n            setText('desk-inspection-devices', formatNumber(dueInspectionDevices.length));\n            setText('desk-device-alerts', formatNumber(alertDevices.length));\n            setText('desk-todo-badge', formatNumber(totalTodo));\n            setText('desk-todo-basis', `${pendingOrders} 单待处理 + ${confirmingOrders} 单待确认 + ${alertDevices.length} 条设备告警 + ${dueInspectionDevices.length} 台待巡检`);\n            setText('desk-processing-basis', `状态为“处理中”共 ${processingOrders}/${totalOrders} 单`);\n            setText('desk-inspection-basis', `nextMaintenanceDays <= 15 共 ${dueInspectionDevices.length} 台`);\n            setText('desk-device-alert-basis', `健康分 < 75 共 ${alertDevices.length}/${chartData.devices.length} 台`);\n            setText('desk-chart-basis', `依据工单池 ${totalOrders} 单，近7天聚合`);\n            setText('desk-alert-chart-basis', `依据设备台账 ${chartData.devices.length} 台`);\n            setHtml('desk-todo-list', todoItems.map(item => `\n                <li class=\"flex justify-between items-center cursor-pointer hover:bg-gray-50 p-1.5 rounded transition\">\n                    <span class=\"flex items-center gap-2 text-gray-700\"><i class=\"${item.icon}\"></i> ${escapeHtml(item.label)}</span>\n                    <span class=\"${item.hot ? 'bg-red-500 text-white' : 'bg-gray-200 text-gray-500'} text-xs w-5 h-5 flex items-center justify-center rounded-full\">${formatNumber(item.count)}</span>\n                </li>\n            `).join(''));\n            setHtml('desk-knowledge-list', [...chartData.knowledgeItems]\n                .sort((a, b) => b.views - a.views)\n                .slice(0, 5)\n                .map(item => `\n                    <li class=\"flex justify-between items-center cursor-pointer hover:text-blue-500 transition\">\n                        <span class=\"truncate pr-2 w-4/5 text-gray-700\">${escapeHtml(item.title)}</span>\n                        <span class=\"text-gray-400\">${formatNumber(item.views)}</span>\n                    </li>\n                `).join(''));\n\n            // ---- 1. 工单处理趋势 (折线图) ----\n            var trendChart = echarts.init(document.getElementById('chart-trend'));\n            trendChart.setOption({\n                tooltip: { trigger: 'axis', textStyle: { fontSize: 10 } },\n                grid: { left: '2%', right: '4%', bottom: '0%', top: '10%', containLabel: true },\n                legend: { data: ['新建工单', '处理中'], itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 10, color: '#6b7280' }, top: 0, right: 0 },\n                xAxis: { type: 'category', boundaryGap: false, data: trend.days, axisLine: { lineStyle: { color: '#e5e7eb' } }, axisLabel: { color: '#9ca3af', fontSize: 9 } },\n                yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#f3f4f6' } }, axisLabel: { color: '#9ca3af', fontSize: 9 } },\n                series: [\n                    { name: '新建工单', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#3b82f6' }, data: trend.submitted },\n                    { name: '处理中', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#10b981' }, data: trend.processing }\n                ]\n            });\n\n            // ---- 2. 工单状态分布 (环形图) ----\n            var pieChart = echarts.init(document.getElementById('chart-pie'));\n            pieChart.setOption({\n                tooltip: { trigger: 'item', textStyle: { fontSize: 10 } },\n                legend: { top: 'center', right: 0, orient: 'vertical', icon: 'circle', itemWidth: 6, itemHeight: 6, textStyle: { fontSize: 10, color: '#6b7280' } },\n                series: [{\n                    type: 'pie', radius: ['50%', '70%'], center: ['35%', '50%'], avoidLabelOverlap: false,\n                    label: { show: true, position: 'center', formatter: `总数\\n${totalOrders}`, fontSize: 12, fontWeight: 'bold', color: '#374151' },\n                    labelLine: { show: false },\n                    data: statusItems.map((item, index) => ({\n                        value: item.value,\n                        name: `${item.name} ${item.value} (${Math.round((item.value / totalOrders) * 100)}%)`,\n                        itemStyle: { color: colors[index] }\n                    }))\n                }]\n            });\n\n            // ---- 3. 设备告警分布 (柱状图) ----\n            var barChart = echarts.init(document.getElementById('chart-bar'));\n            barChart.setOption({\n                tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, textStyle: { fontSize: 10 } },\n                grid: { left: '2%', right: '4%', bottom: '0%', top: '15%', containLabel: true },\n                xAxis: { type: 'category', data: alertStats.labels, axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: '#9ca3af', fontSize: 9 } },\n                yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#f3f4f6' } }, axisLabel: { color: '#9ca3af', fontSize: 9 } },\n                series: [{\n                    name: '告警数', type: 'bar', barWidth: '40%',\n                    itemStyle: { color: function(params) { var colorList = ['#ef4444', '#f59e0b', '#3b82f6', '#10b981', '#9ca3af']; return colorList[params.dataIndex]; }, borderRadius: [2, 2, 0, 0] },\n                    data: alertStats.values,\n                    label: { show: true, position: 'top', fontSize: 9, color: '#6b7280' }\n                }]\n            });\n\n            // 窗口调整时重绘图表\n            window.addEventListener('resize', function() {\n                trendChart.resize(); pieChart.resize(); barChart.resize();\n            });\n        });" },
  { name: "UserWorkbenchCompleteView-inline-8.js", source: "document.addEventListener('DOMContentLoaded', async function() {\n            try {\n                await window.MaintenanceChartData.refresh();\n            } catch (error) {\n                console.warn('Failed to refresh workbench context:', error);\n            }\n            const emptyDevice = { id: '', name: '暂无可用设备', model: '--', status: '未登记', area: '--', risk: '--' };\n            const mapDevice = item => ({\n                id: String(item.id || item.deviceCode || ''),\n                name: item.name || item.deviceName || '未命名设备',\n                model: item.model || item.deviceModel || '--',\n                status: item.status || '未登记',\n                area: item.area || item.category || '--',\n                risk: item.risk || (String(item.status).includes('停用') ? '高' : '低')\n            });\n            let devices = window.MaintenanceChartData.devices.map(mapDevice);\n            if (!devices.length) devices = [emptyDevice];\n\n            async function loadDevicesFromApi() {\n                try {\n                    await window.MaintenanceChartData.refresh();\n                    devices = window.MaintenanceChartData.devices.map(mapDevice);\n                    if (!devices.length) devices = [emptyDevice];\n                    deviceSelect.innerHTML = devices.map(d => `<option value=\"${d.id}\">${d.name}</option>`).join('');\n                    const storedDeviceId = localStorage.getItem(DEVICE_STORAGE_KEY);\n                    if (storedDeviceId && devices.some(d => d.id === storedDeviceId)) {\n                        deviceSelect.value = storedDeviceId;\n                    }\n                    updateDeviceMeta(false);\n                } catch (error) {\n                    console.warn('Failed to load devices from API:', error);\n                }\n            }\n            const pendingOrders = window.MaintenanceChartData.workOrders\n                .filter(order => !order.closedAt)\n                .sort((a, b) => String(b.submittedAt).localeCompare(String(a.submittedAt)));\n            let currentOrderIndex = 0;\n            let currentOrder = pendingOrders[0] || window.MaintenanceChartData.workOrders[0] || null;\n            const references = [];\n\n            const deviceSelect = document.getElementById('deviceSelect');\n            const deviceMeta = document.getElementById('deviceMeta');\n            const chatMessages = document.getElementById('chatMessages');\n            const chatInput = document.getElementById('chatInput');\n            const sendBtn = document.getElementById('sendBtn');\n            const clearChatBtn = document.getElementById('clearChatBtn');\n            const quoteOrderBtn = document.getElementById('quoteOrderBtn');\n            const viewDeviceBtn = document.getElementById('viewDeviceBtn');\n            const viewWorkOrderBtn = document.getElementById('viewWorkOrderBtn');\n            const locateChatBtn = document.getElementById('locateChatBtn');\n            const prevWorkOrderBtn = document.getElementById('prevWorkOrderBtn');\n            const nextWorkOrderBtn = document.getElementById('nextWorkOrderBtn');\n            const workOrderCounter = document.getElementById('workOrderCounter');\n            const workOrderTitle = document.getElementById('workOrderTitle');\n            const workOrderMeta = document.getElementById('workOrderMeta');\n            const workOrderProgress = document.getElementById('workOrderProgress');\n            const workOrderSlide = document.getElementById('workOrderSlide');\n            const refreshContextBtn = document.getElementById('refreshContextBtn');\n            const contextUpdatedAt = document.getElementById('contextUpdatedAt');\n            const attachBtn = document.getElementById('attachBtn');\n            const fileInput = document.getElementById('fileInput');\n            const fileList = document.getElementById('attachment-area');\n            const DEVICE_STORAGE_KEY = 'workbench-chat-device-id';\n            const DRAFT_STORAGE_KEY = 'workbench-chat-draft';\n            const CHAT_MESSAGES_STORAGE_KEY = 'workbench-chat-messages';\n            const WORKORDER_RETURN_KEY = 'workorder-detail-return';\n            let selectedFiles = [];\n            let streaming = false;\n            let streamTimer = null;\n            const conversationHistory = [];\n\n            function legacyRouteUrl(route) {\n                const decoded = decodeURIComponent(String(route || ''));\n                const [path, hash = ''] = decoded.split('#');\n                const hashPart = hash ? `#${hash}` : '';\n                const detailMatch = path.match(/^(workorders|devices|knowledge|attachments)\\/(.+)$/);\n                if (detailMatch) {\n                    const pages = {\n                        workorders: 'workorder-detail.html',\n                        devices: 'device-detail.html',\n                        knowledge: 'knowledge-detail.html',\n                        attachments: 'attachment-detail.html'\n                    };\n                    return `${pages[detailMatch[1]]}?id=${encodeURIComponent(detailMatch[2])}${hashPart}`;\n                }\n                if (path === 'workorders/new') return `任务中心.html#orders`;\n                if (path.endsWith('.html')) return `${path}${hashPart}`;\n                return `工作台.html${hashPart}`;\n            }\n\n            function routeTo(route) {\n                location.href = legacyRouteUrl(route);\n            }\n\n            function rememberCurrentWorkorderReturn(orderId) {\n                const main = document.querySelector('main');\n                sessionStorage.setItem(WORKORDER_RETURN_KEY, JSON.stringify({\n                    page: '工作台.html',\n                    hash: 'current-workorder',\n                    scrollTop: main ? main.scrollTop : (document.scrollingElement ? document.scrollingElement.scrollTop : window.scrollY),\n                    rowId: 'current-workorder',\n                    orderId,\n                    savedAt: Date.now()\n                }));\n            }\n\n            function scrollToSection(id) {\n                const el = document.getElementById(id);\n                if (!el) return;\n                el.scrollIntoView({ behavior: 'smooth', block: 'center' });\n                location.hash = id;\n                el.classList.add('section-highlight');\n                window.setTimeout(() => el.classList.remove('section-highlight'), 1200);\n            }\n\n            function showInlineStatus(button, text) {\n                let status = button.parentElement.querySelector('.inline-status');\n                if (!status) {\n                    status = document.createElement('span');\n                    status.className = 'inline-status';\n                    button.insertAdjacentElement('afterend', status);\n                }\n                status.textContent = text;\n                window.setTimeout(() => {\n                    if (status) status.remove();\n                }, 1400);\n            }\n\n            function updateSendState() {\n                const disabled = streaming || (!chatInput.value.trim() && selectedFiles.length === 0);\n                sendBtn.disabled = disabled;\n                sendBtn.classList.toggle('opacity-60', disabled);\n                sendBtn.classList.toggle('cursor-not-allowed', disabled);\n            }\n\n            function currentDevice() {\n                return devices.find(item => item.id === deviceSelect.value) || devices[0];\n            }\n\n            function symptomsFromOrder(order) {\n                return String(order.fault || '').split(/[，,、]/).map(item => item.trim()).filter(Boolean);\n            }\n\n            function syncCurrentOrderDevice(shouldLocate) {\n                const targetDevice = devices.find(item => currentOrder && (item.name === currentOrder.device || currentOrder.device.includes(item.name) || item.name.includes(currentOrder.device)));\n                if (targetDevice) {\n                    deviceSelect.value = targetDevice.id;\n                    updateDeviceMeta(shouldLocate);\n                }\n            }\n\n            function renderCurrentOrder(shouldSyncDevice) {\n                if (!currentOrder) {\n                    workOrderCounter.textContent = '0/0';\n                    workOrderTitle.textContent = '暂无待处理工单';\n                    workOrderMeta.textContent = '员工提交工单后将在此处显示';\n                    workOrderProgress.style.width = '0%';\n                    prevWorkOrderBtn.disabled = true;\n                    nextWorkOrderBtn.disabled = true;\n                    quoteOrderBtn.disabled = true;\n                    viewWorkOrderBtn.disabled = true;\n                    return;\n                }\n                const total = pendingOrders.length || 1;\n                const progress = Math.min(Number(currentOrder.progress || 0), 100);\n                workOrderCounter.textContent = `${currentOrderIndex + 1}/${total}`;\n                workOrderTitle.textContent = `${currentOrder.device}：${currentOrder.fault}`;\n                workOrderMeta.textContent = `${currentOrder.id} / ${currentOrder.priority} / ${currentOrder.team} / ${currentOrder.submittedAt}`;\n                workOrderProgress.style.width = `${progress}%`;\n                prevWorkOrderBtn.disabled = total <= 1;\n                nextWorkOrderBtn.disabled = total <= 1;\n                prevWorkOrderBtn.classList.toggle('opacity-50', total <= 1);\n                nextWorkOrderBtn.classList.toggle('opacity-50', total <= 1);\n                if (shouldSyncDevice) syncCurrentOrderDevice(false);\n            }\n\n            function switchCurrentOrder(step, shouldSyncDevice = true, animate = true) {\n                if (!pendingOrders.length) return;\n                const applyNext = () => {\n                    currentOrderIndex = (currentOrderIndex + step + pendingOrders.length) % pendingOrders.length;\n                    currentOrder = pendingOrders[currentOrderIndex];\n                    renderCurrentOrder(shouldSyncDevice);\n                };\n                if (!animate || !workOrderSlide || pendingOrders.length <= 1) {\n                    applyNext();\n                    return;\n                }\n                workOrderSlide.classList.add('opacity-0', '-translate-y-1');\n                window.setTimeout(() => {\n                    applyNext();\n                    window.requestAnimationFrame(() => {\n                        workOrderSlide.classList.remove('opacity-0', '-translate-y-1');\n                    });\n                }, 180);\n            }\n\n            let workOrderTicker = null;\n            function restartWorkOrderTicker() {\n                if (workOrderTicker) window.clearInterval(workOrderTicker);\n                if (pendingOrders.length > 1) {\n                    workOrderTicker = window.setInterval(() => switchCurrentOrder(1, false, true), 10000);\n                }\n            }\n\n            function rememberSelection() {\n                localStorage.setItem(DEVICE_STORAGE_KEY, deviceSelect.value);\n            }\n\n            function restoreChatState() {\n                const storedDeviceId = localStorage.getItem(DEVICE_STORAGE_KEY);\n                if (storedDeviceId && devices.some(item => item.id === storedDeviceId)) {\n                    deviceSelect.value = storedDeviceId;\n                }\n                chatInput.value = localStorage.getItem(DRAFT_STORAGE_KEY) || '';\n            }\n\n            function updateDeviceMeta(shouldLocate) {\n                const device = currentDevice();\n                const riskClass = device.risk === '高' ? 'text-red-700 bg-red-50 border-red-200' : device.risk === '中' ? 'text-orange-700 bg-orange-50 border-orange-200' : 'text-green-700 bg-green-50 border-green-200';\n                const statusClass = device.status === '异常' || device.status === '待检修' ? 'text-red-700 bg-red-50 border-red-200' : device.status === '待点检' ? 'text-orange-700 bg-orange-50 border-orange-200' : 'text-green-700 bg-green-50 border-green-200';\n                deviceMeta.innerHTML = `\n                    <span class=\"rounded-lg border border-gray-200 bg-white px-3 py-2 text-gray-600\"><span class=\"block text-[10px] text-gray-400\">型号</span><b class=\"text-gray-800\">${device.model}</b></span>\n                    <span class=\"rounded-lg border ${statusClass} px-3 py-2\"><span class=\"block text-[10px] opacity-70\">状态</span><b>${device.status}</b></span>\n                    <span class=\"rounded-lg border border-gray-200 bg-white px-3 py-2 text-gray-600\"><span class=\"block text-[10px] text-gray-400\">区域</span><b class=\"text-gray-800\">${device.area}</b></span>\n                    <span class=\"rounded-lg border ${riskClass} px-3 py-2\"><span class=\"block text-[10px] opacity-70\">风险</span><b>${device.risk}</b></span>\n                `;\n                contextUpdatedAt.textContent = `已刷新 ${nowTime()}`;\n                rememberSelection();\n                if (shouldLocate) scrollToSection('device-info');\n            }\n\n            function nowTime() {\n                return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false });\n            }\n\n            function scrollToBottom() {\n                chatMessages.scrollTop = chatMessages.scrollHeight;\n            }\n\n            function readPersistedChatMessages() {\n                try {\n                    const rows = JSON.parse(localStorage.getItem(CHAT_MESSAGES_STORAGE_KEY) || '[]');\n                    return Array.isArray(rows) ? rows.slice(-30) : [];\n                } catch {\n                    return [];\n                }\n            }\n\n            function writePersistedChatMessages(rows) {\n                localStorage.setItem(CHAT_MESSAGES_STORAGE_KEY, JSON.stringify((rows || []).slice(-30)));\n            }\n\n            function persistChatMessage(entry) {\n                const rows = readPersistedChatMessages();\n                rows.push(Object.assign({ time: Date.now(), deviceId: currentDevice().id }, entry));\n                writePersistedChatMessages(rows);\n            }\n\n            function restorePersistedChatMessages() {\n                const rows = readPersistedChatMessages();\n                if (!rows.length) return false;\n                rows.forEach(row => {\n                    if (row.role === 'user') {\n                        addUserMessage(row.content || '', { persist: false });\n                    } else if (row.role === 'assistant') {\n                        addAssistantMessage(row.content || '', {\n                            instant: true,\n                            persist: false,\n                            references: Array.isArray(row.references) ? row.references : []\n                        });\n                    }\n                });\n                return true;\n            }\n\n            function escapeHtml(text) {\n                return String(text).replace(/[&<>\"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;' }[char]));\n            }\n\n            function cleanAssistantText(text) {\n                const cleaned = String(text || '')\n                    .replace(/\\r/g, '')\n                    .replace(/\\{\\{\\s*IMG\\s*:\\s*[^}]+\\s*\\}\\}/g, '')\n                    .replace(/\\[TXT-[^\\]]+\\]/g, '')\n                    .replace(/\\n?七、依据[\\s\\S]*?(?=\\n八、参考图片|\\n[一二三四五六七八九十]、|$)/g, '')\n                    .replace(/\\n?八、参考图片[\\s\\S]*$/g, '')\n                    .replace(/\\n?(依据|参考图片|引用知识来源)：[^\\n]*/g, '')\n                    .replace(/[ \\t]+\\n/g, '\\n')\n                    .replace(/\\n{3,}/g, '\\n\\n')\n                    .trim();\n                return compactLegacyDiagnostic(cleaned)\n                    .replace(/^(回复正文|初步判断|可能原因|风险等级|建议检查项|是否需要生成作业指引|下一步建议)：/gm, '')\n                    .replace(/\\n{3,}/g, '\\n\\n')\n                    .trim();\n            }\n\n            function compactLegacyDiagnostic(text) {\n                if (!(/[一二三四五六七八九十]+、(初步判断|可能原因|风险等级|建议检查项|下一步建议)/.test(text) || /回复正文：[\\s\\S]*初步判断：/.test(text))) return text;\n                const section = (title) => {\n                    const pattern = new RegExp('(?:^|\\\\n)[一二三四五六七八九十]+、' + title + '\\\\n?([\\\\s\\\\S]*?)(?=\\\\n[一二三四五六七八九十]+、|$)');\n                    const match = text.match(pattern);\n                    return match ? match[1].replace(/\\n+/g, ' ').replace(/\\s+/g, ' ').trim() : '';\n                };\n                const truncate = (value, limit) => value.length > limit ? `${value.slice(0, limit)}...` : value;\n                const cleanLine = (value) => String(value || '')\n                    .replace(/风险等级：\\S+/g, '')\n                    .replace(/预期结果：.*$/g, '')\n                    .replace(/检查方法：/g, '')\n                    .replace(/\\s+/g, ' ')\n                    .trim();\n                const firstUseful = text\n                    .split(/\\n+/)\n                    .map(line => line.trim())\n                    .find(line => line && !/^[一二三四五六七八九十]+、/.test(line) && !/^（/.test(line)) || '';\n                const initial = section('初步判断');\n                const checks = section('建议检查项');\n                const next = section('下一步建议');\n                const methods = [];\n                const methodPattern = /检查内容：([^。]*?)\\s*检查方法：([\\s\\S]*?)(?=预期结果：|风险等级：|检查内容：|$)/g;\n                let match;\n                while ((match = methodPattern.exec(checks))) {\n                    const title = cleanLine(match[1]);\n                    const method = cleanLine(match[2]);\n                    if (method && !/安全停机|冷却|停机与冷却/.test(title + method)) methods.push(method);\n                }\n                const safety = /运行中|高温|带电|停机|冷却/.test(text)\n                    ? '先停机、断电或熄火并等待冷却，确认无法误启动后再操作。'\n                    : truncate(firstUseful || initial, 120);\n                if (methods.length) {\n                    return [\n                        safety,\n                        ...methods.slice(0, 6).map((item, index) => `${index + 1}. ${truncate(item, 120)}`),\n                        next ? `工单记录：${truncate(next, 120)}` : ''\n                    ].filter(Boolean).join('\\n');\n                }\n                return [safety, truncate(initial || firstUseful, 220)].filter(Boolean).join('\\n');\n            }\n\n            function resolveReferenceImageUrl(url) {\n                const value = String(url || '').trim();\n                if (!value || /^\\{/.test(value)) return '';\n                if (/\\/api\\/knowledge\\/images\\/\\d+$/i.test(value)) return '';\n                if (/^(https?:|data:|blob:)/i.test(value) || value.startsWith('/')) return value;\n                return `/${value.replace(/^\\/+/, '')}`;\n            }\n\n            function cleanReferenceSummary(value, fallback) {\n                let text = String(value || '').trim();\n                const descriptionMatch = text.match(/(?:^|\\n)\\s*description\\s*[:：]\\s*([\\s\\S]*)$/i);\n                if (descriptionMatch) text = descriptionMatch[1].trim();\n                text = text\n                    .replace(/(?:^|\\n)\\s*(imageType|pageNo|imageIndex|imageUrl|score|vectorId|metadata)\\s*[:：].*/gi, '')\n                    .replace(/\\n{3,}/g, '\\n\\n')\n                    .trim();\n                if (!text || /^\\s*[\\{\\[]/.test(text) || /\\b(sourceLocation|metadataJson|bboxJson|relatedChunkIdsJson)\\b/i.test(text)) {\n                    return fallback;\n                }\n                return text.length > 180 ? `${text.slice(0, 180)}...` : text;\n            }\n\n            function sourceViewerParams(source) {\n                const viewerUrl = source && source.viewerUrl ? String(source.viewerUrl) : '';\n                if (!viewerUrl) return {};\n                try {\n                    const parsed = new URL(viewerUrl, location.origin);\n                    return {\n                        documentId: parsed.searchParams.get('documentId') || parsed.searchParams.get('id'),\n                        page: parsed.searchParams.get('page'),\n                        chunkId: parsed.searchParams.get('chunkId'),\n                        imageId: parsed.searchParams.get('imageId')\n                    };\n                } catch {\n                    return {};\n                }\n            }\n\n            function buildReferenceViewerUrl(item) {\n                const source = item.sourceLocation || {};\n                if (source.viewerUrl) {\n                    const viewerParams = sourceViewerParams(source);\n                    if (viewerParams.documentId) {\n                        const params = new URLSearchParams({ id: String(viewerParams.documentId) });\n                        if (viewerParams.page) params.set('page', String(viewerParams.page));\n                        if (viewerParams.chunkId) params.set('chunkId', String(viewerParams.chunkId));\n                        if (viewerParams.imageId) params.set('imageId', String(viewerParams.imageId));\n                        return `knowledge-detail.html?${params.toString()}`;\n                    }\n                }\n                const viewerParams = sourceViewerParams(source);\n                const docId = item.documentId || source.documentId || viewerParams.documentId;\n                const chunkId = item.chunkId || source.chunkId || viewerParams.chunkId;\n                const imageId = item.imageId || source.imageId || viewerParams.imageId;\n                const page = item.pageNo || item.pageNumber || source.pageNumber || viewerParams.page;\n                if (docId) {\n                    const params = new URLSearchParams({ id: String(docId) });\n                    if (page) params.set('page', String(page));\n                    if (chunkId) params.set('chunkId', String(chunkId));\n                    if (imageId) params.set('imageId', String(imageId));\n                    return `knowledge-detail.html?${params.toString()}`;\n                }\n                return '';\n            }\n\n            function normalizeAssistantReferences(textRefs, imageRefs) {\n                const textItems = (Array.isArray(textRefs) ? textRefs : []).map((item, index) => {\n                    if (typeof item === 'string') {\n                        return { title: item, source: '知识库', section: `来源 ${index + 1}`, summary: item, kind: 'text' };\n                    }\n                    const sourceLocation = item.sourceLocation || {};\n                    const page = item.pageNo || item.pageNumber || sourceLocation.pageNumber;\n                    const chunkId = item.chunkId || sourceLocation.chunkId;\n                    return {\n                        id: item.id || chunkId || `TXT-${index + 1}`,\n                        documentId: item.documentId || sourceLocation.documentId,\n                        chunkId,\n                        pageNumber: page,\n                        title: item.title || sourceLocation.fileName || `知识片段 ${chunkId || index + 1}`,\n                        source: page ? `知识库文档第 ${page} 页` : '知识库文本',\n                        section: page ? `第 ${page} 页` : (chunkId ? `片段 ${chunkId}` : `来源 ${index + 1}`),\n                        summary: cleanReferenceSummary(item.content || item.summary, '已命中相关文本依据，可在知识库中查看原文。'),\n                        viewerUrl: buildReferenceViewerUrl(item),\n                        sourceLocation,\n                        raw: item.raw,\n                        kind: 'text'\n                    };\n                });\n                const imageItems = (Array.isArray(imageRefs) ? imageRefs : []).map((item, index) => {\n                    const sourceLocation = item.sourceLocation || {};\n                    const page = item.pageNo || item.pageNumber || sourceLocation.pageNumber;\n                    const imageId = item.imageId || sourceLocation.imageId;\n                    const imageUrl = resolveReferenceImageUrl(item.imageUrl || item.url || item.src || sourceLocation.sourceUrl);\n                    return {\n                        id: item.id || imageId || `IMG-${index + 1}`,\n                        documentId: item.documentId || sourceLocation.documentId,\n                        imageId,\n                        pageNumber: page,\n                        title: item.title || sourceLocation.fileName || `图片 ${imageId || index + 1}`,\n                        source: page ? `知识库图片，第 ${page} 页` : '知识库图片',\n                        section: page ? `第 ${page} 页` : `图片 ${imageId || index + 1}`,\n                        summary: cleanReferenceSummary(item.content || item.summary || sourceLocation.sectionTitle, '知识库图片原文，点击查看所在文档页面。'),\n                        imageUrl,\n                        viewerUrl: buildReferenceViewerUrl(item),\n                        sourceLocation,\n                        raw: item.raw,\n                        kind: 'image'\n                    };\n                });\n                return textItems.concat(imageItems);\n            }\n\n            function unwrapApiData(response) {\n                return response && typeof response === 'object' && 'data' in response ? response.data : response;\n            }\n\n            async function enrichReferenceCards(container, refs) {\n                if (!container || !window.MaintenanceApi || typeof window.MaintenanceApi.getKnowledgeImage !== 'function') return;\n                const cards = Array.from(container.querySelectorAll('[data-ref-index]'));\n                await Promise.all(cards.map(async card => {\n                    const ref = refs[Number(card.dataset.refIndex)];\n                    if (!ref || ref.kind !== 'image' || !ref.imageId) return;\n                    try {\n                        const data = unwrapApiData(await window.MaintenanceApi.getKnowledgeImage(ref.imageId)) || {};\n                        const imageUrl = resolveReferenceImageUrl(data.imageUrl || ref.imageUrl);\n                        const image = card.querySelector('[data-role=\"reference-image\"]');\n                        if (imageUrl && image) {\n                            image.src = imageUrl;\n                            image.classList.remove('hidden');\n                        }\n                        const title = data.sectionTitle || data.chapterTitle || data.fileName || ref.title;\n                        const titleButton = card.querySelector('[data-role=\"reference-title\"]');\n                        if (titleButton && title) titleButton.textContent = title;\n                        const openButton = card.querySelector('[data-role=\"reference-open\"]');\n                        if (openButton && !openButton.dataset.url) {\n                            const viewerUrl = buildReferenceViewerUrl(Object.assign({}, ref, data));\n                            if (viewerUrl) openButton.dataset.url = viewerUrl;\n                        }\n                        const summary = cleanReferenceSummary(data.description || data.sectionTitle || data.chapterTitle, ref.summary);\n                        const summaryNode = card.querySelector('[data-role=\"reference-summary\"]');\n                        if (summaryNode && summary) summaryNode.textContent = summary;\n                    } catch (error) {\n                        console.warn('[Workbench] image reference hydrate failed:', error);\n                    }\n                }));\n            }\n\n            function addSystemMessage(text) {\n                const node = document.createElement('div');\n                node.className = 'flex justify-center';\n                node.innerHTML = `<div class=\"max-w-[88%] rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-xs text-blue-700\">${escapeHtml(text)}</div>`;\n                chatMessages.appendChild(node);\n                scrollToBottom();\n            }\n\n            function addUserMessage(text, options = {}) {\n                const device = currentDevice();\n                const node = document.createElement('div');\n                node.className = 'flex flex-row-reverse items-start gap-3';\n                node.innerHTML = `\n                    <span class=\"chat-avatar\">我</span>\n                    <div class=\"bg-blue-50 text-blue-900 border border-blue-100 px-4 py-3 rounded-2xl rounded-tr-none shadow-sm max-w-[82%] relative text-sm leading-relaxed\">\n                        <div class=\"mb-2 text-[11px] text-blue-500 font-bold\">${device.name} / ${device.model}</div>\n                        ${escapeHtml(text)}\n                        ${selectedFiles.length ? `<div class=\"mt-2 flex flex-wrap gap-1\">${selectedFiles.map(file => `<span class=\"text-[10px] bg-white border border-blue-100 rounded px-2 py-0.5\"><i class=\"fa-solid fa-paperclip\"></i> ${escapeHtml(file.name)}</span>`).join('')}</div>` : ''}\n                        <span class=\"absolute -left-10 bottom-1 text-[10px] text-gray-400\">${nowTime()}</span>\n                    </div>\n                `;\n                chatMessages.appendChild(node);\n                if (options.persist !== false) {\n                    persistChatMessage({ role: 'user', content: text });\n                }\n                scrollToBottom();\n            }\n\n            function classifyQuestion(question) {\n                if (/^(你好|您好|hi|hello|在吗|你是谁)/i.test(question.trim())) return 'greeting';\n                if (/风险|危险|能不能运行|是否停机|严重|报警/.test(question)) return 'risk';\n                if (/原因|为什么|可能|导致|根因/.test(question)) return 'cause';\n                if (/步骤|怎么处理|如何处理|流程|先做什么|下一步|排查/.test(question)) return 'steps';\n                if (/工单|记录|总结|怎么写|归档/.test(question)) return 'record';\n                if (/知识|依据|引用|手册|规范|标准/.test(question)) return 'knowledge';\n                if (/附件|图片|照片|文件|报告/.test(question)) return 'attachment';\n                if (/继续|详细|展开|再说|补充|还有/.test(question)) return conversationHistory.at(-1)?.intent || 'steps';\n                return 'general';\n            }\n\n            function buildDeviceContext() {\n                const device = currentDevice();\n                const files = selectedFiles.length ? `本轮包含附件：${selectedFiles.map(file => file.name).join('、')}。` : '本轮未附加现场文件。';\n                const last = conversationHistory.length ? `上一轮主题：${conversationHistory.at(-1).intent}。` : '这是当前会话的开始。';\n                return `当前设备：${device.name}，型号 ${device.model}，区域 ${device.area}，状态 ${device.status}，风险等级 ${device.risk}。${files}${last}`;\n            }\n\n            function buildReply(question) {\n                const device = currentDevice();\n                const risk = device.risk === '高' || /温度|振动|异常|报警/.test(question) ? '高' : '中';\n                const intent = classifyQuestion(question);\n                const context = buildDeviceContext();\n                conversationHistory.push({ role: 'user', content: question, intent, deviceId: device.id, time: Date.now() });\n                const commonHeader = `我已结合你的描述和当前设备上下文分析。\\n${context}\\n`;\n                const replies = {\n                    greeting: [\n                        '我在。你可以直接描述故障现象，比如“1号空压机振动变大，温度升高”，也可以先选择设备、上传照片或引用当前工单。',\n                        '',\n                        '我会按设备型号、风险等级、历史案例和知识库资料给出排查建议。'\n                    ],\n                    risk: [\n                        commonHeader,\n                        `风险判断：当前按“${risk}风险”处理。若现场已出现持续升温、明显异响、振动加剧或保护报警，不建议继续带负荷运行。`,\n                        '',\n                        '建议动作：',\n                        '1. 先降低负载或停机观察，确认人员安全。',\n                        '2. 记录温度、振动、压力和报警码。',\n                        '3. 若温度持续上升或轴承座明显发热，立即停机并挂牌。',\n                        '4. 复核冷却、润滑、联轴器和地脚螺栓状态。',\n                        '',\n                        '你可以继续问：“哪些数据必须记录？”或者“停机后先检查哪里？”'\n                    ],\n                    cause: [\n                        commonHeader,\n                        '可能原因优先级：',\n                        '1. 机械松动：地脚螺栓松动、基础刚性不足，会导致振动逐步升高。',\n                        '2. 对中偏差：联轴器不对中会叠加振动和轴承温升。',\n                        '3. 轴承问题：轴承磨损、间隙异常或润滑不足会产生异响和发热。',\n                        '4. 冷却效率下降：冷却器堵塞、风道积尘或风扇异常会导致排气温度偏高。',\n                        '5. 长期高负载：持续高负荷运行会放大温度和振动问题。',\n                        '',\n                        '建议你下一步补充：振动值、轴承温度、运行负载、润滑油状态。'\n                    ],\n                    steps: [\n                        commonHeader,\n                        `根据当前工单描述，${device.name}存在异常振动和排气温度偏高两个主要现象。建议先从安全停机确认开始，随后依次检查地脚螺栓、联轴器对中情况、轴承温升、润滑油状态以及冷却系统。`,\n                        '',\n                        '检修处理步骤：',\n                        '1. 安全确认：停机、断电、挂牌，并确认压力释放和现场隔离。',\n                        '2. 现象复核：记录振动幅值、排气温度、运行噪声和报警时间。',\n                        '3. 机械部件检查：检查地脚螺栓、联轴器对中、轴承间隙与异常磨损。',\n                        '4. 润滑系统检查：确认油位、油质、油路、过滤器和润滑周期。',\n                        '5. 冷却系统检查：清理冷却器、风道和滤网，确认风扇运行状态。',\n                        '6. 处理建议：对松动件紧固，对不对中部位校正，对异常轴承或变质润滑油安排更换。',\n                        '7. 工单补充：记录检测值、处理动作、附件照片和复测结果。'\n                    ],\n                    record: [\n                        commonHeader,\n                        '建议工单记录这样写：',\n                        '',\n                        `设备：${device.name} / ${device.model}`,\n                        '故障现象：运行中出现异常振动、温度升高、噪声增大。',\n                        '初步判断：疑似联轴器对中偏差、轴承润滑不足或冷却系统效率下降。',\n                        '已执行动作：停机断电挂牌，复核温度和振动，检查地脚螺栓、联轴器、轴承与润滑系统。',\n                        '处理结论：按现场检测结果填写紧固、校正、清理、润滑或更换情况。',\n                        '后续建议：试运行 30 分钟，持续观察温度、振动和噪声变化。'\n                    ],\n                    knowledge: [\n                        commonHeader,\n                        '我会优先读取后端知识库中已审核通过的条目，并根据当前设备与故障描述返回可追溯的引用。',\n                        '',\n                        '你可以展开下方“引用知识库”，点击标题进入知识库详情页。'\n                    ],\n                    attachment: [\n                        commonHeader,\n                        selectedFiles.length\n                            ? `我看到本轮附件包括：${selectedFiles.map(file => file.name).join('、')}。如果是图片，建议重点查看油迹、裂纹、温度标牌、报警码和部件磨损位置；如果是文档，建议核对检测值、时间、设备编号和处理记录。`\n                            : '当前还没有附件。你可以点击回形针上传故障图片、巡检记录、PDF、Word、Excel 或 TXT 文件。',\n                        '',\n                        '上传后点击附件名称可以进入附件预览页，便于核对文件类型、大小和用途。'\n                    ],\n                    general: [\n                        commonHeader,\n                        '我可以继续帮你做三件事：',\n                        '1. 判断可能原因：适合你只描述了现象，还不确定从哪里查。',\n                        '2. 给出处理步骤：适合现场准备开始排查。',\n                        '3. 整理工单记录：适合已经处理完，需要写清过程和结论。',\n                        '',\n                        '你可以直接问：“可能原因是什么？”、“下一步先查哪里？”或“帮我整理工单记录”。'\n                    ]\n                };\n                const reply = (replies[intent] || replies.general).join('\\n');\n                conversationHistory.push({ role: 'assistant', content: reply, intent, deviceId: device.id, time: Date.now() });\n                return reply;\n            }\n\n            function searchKnowledgeForQuestion(question) {\n                const keyword = `${question} ${currentDevice().name} ${currentDevice().model} ${currentOrder ? currentOrder.title || '' : ''}`;\n                if (window.KnowledgeSearchService && typeof window.KnowledgeSearchService.searchKnowledge === 'function') {\n                    return window.KnowledgeSearchService.searchKnowledge(keyword).results.slice(0, 4);\n                }\n                return [];\n            }\n\n            function riskText(level) {\n                return { high: '高', medium: '中', low: '低' }[level] || level || '未知';\n            }\n\n            function buildKnowledgeGroundedReply(question) {\n                const device = currentDevice();\n                const intent = classifyQuestion(question);\n                const context = buildDeviceContext();\n                const matches = searchKnowledgeForQuestion(question);\n                const top = matches[0] && matches[0].item;\n                if (!top) {\n                    const fallback = buildReply(question);\n                    return { text: fallback, refs: [] };\n                }\n                const causes = (top.causes || []).slice(0, 4);\n                const steps = (top.troubleshootingSteps || []).slice(0, 6);\n                const solutions = (top.solutions || []).slice(0, 5);\n                const matched = matches.map(result => result.item);\n                const intro = [\n                    `我已读取知识库并匹配到《${top.title}》。`,\n                    `当前设备上下文：${device.name}，型号 ${device.model}，区域 ${device.area}，状态 ${device.status}。`,\n                    `匹配分类：${top.category || '知识库条目'}，风险等级：${riskText(top.riskLevel)}，匹配度约 ${matches[0].scorePercent || 90}%。`\n                ];\n                const focusLine = intent === 'risk'\n                    ? `风险判断：按知识库内容，此类问题建议按“${riskText(top.riskLevel)}风险”处理，若现场出现持续升温、明显异响、保护报警或振动加剧，应先降载或停机隔离。`\n                    : `结论：建议优先围绕“${(matches[0].matchedKeywords || top.keywords || []).slice(0, 3).join('、') || top.title}”进行排查。`;\n                const text = [\n                    ...intro,\n                    '',\n                    focusLine,\n                    '',\n                    '知识库原文要点：',\n                    `故障现象：${top.phenomenon || '知识库暂未记录故障现象。'}`,\n                    '',\n                    '可能原因：',\n                    ...(causes.length ? causes : ['知识库暂未记录可能原因。']).map((item, index) => `${index + 1}. ${item}`),\n                    '',\n                    '建议排查步骤：',\n                    ...(steps.length ? steps : ['按设备规程复核现场状态。']).map((item, index) => `${index + 1}. ${item}`),\n                    '',\n                    '处理建议：',\n                    ...(solutions.length ? solutions : ['处理后记录复测结果并关闭工单。']).map((item, index) => `${index + 1}. ${item}`),\n                    '',\n                    matched.length > 1 ? `同时可参考：${matched.slice(1).map(item => `《${item.title}》`).join('、')}。` : '当前问题已命中最相关知识条目。',\n                    '你可以展开下方“引用知识库”，点击条目查看完整原文。'\n                ].join('\\n');\n                conversationHistory.push({ role: 'user', content: question, intent, deviceId: device.id, time: Date.now() });\n                conversationHistory.push({ role: 'assistant', content: text, intent, deviceId: device.id, time: Date.now(), knowledgeIds: matched.map(item => item.id) });\n                return {\n                    text,\n                    refs: matches.map(result => ({\n                        id: result.item.id,\n                        title: result.item.title,\n                        source: result.item.category || '知识库',\n                        section: `匹配度 ${result.scorePercent || 90}%`,\n                        summary: result.item.phenomenon || (result.item.solutions || [])[0] || '点击查看完整知识原文。',\n                        raw: result.item\n                    }))\n                };\n            }\n\n            function addAssistantMessage(fullText, streamOptions) {\n                const node = document.createElement('div');\n                node.className = 'flex items-start gap-3';\n                node.innerHTML = `\n                    <div class=\"w-8 h-8 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold text-xs shrink-0 mt-1 shadow-sm\">智</div>\n                    <div class=\"bg-white border border-gray-100 text-gray-700 px-4 py-4 rounded-2xl rounded-tl-none shadow-sm max-w-[86%] relative text-sm leading-relaxed\">\n                        <div class=\"font-bold text-gray-800 mb-2\">智能检修分析</div>\n                        <div class=\"assistant-text whitespace-pre-line\"></div>\n                        <div class=\"thinking mt-2 text-xs font-bold text-blue-600\">正在思考中<span class=\"typing-cursor\">|</span></div>\n                        <div class=\"assistant-after hidden mt-4 space-y-3\">\n                            <div class=\"reference-box\">\n                                <button class=\"reference-toggle w-full flex justify-between items-center rounded-lg border border-blue-100 bg-blue-50 px-3 py-2 text-xs font-bold text-blue-700 hover:bg-blue-100 transition\">\n                                    <span><i class=\"fa-solid fa-link mr-1\"></i>引用知识库</span><span class=\"reference-label\">展开</span>\n                                </button>\n                                <div class=\"reference-list hidden mt-2 max-h-80 space-y-2 overflow-y-auto pr-1\"></div>\n                            </div>\n                            <div class=\"flex flex-wrap gap-2 text-xs\">\n                                <button class=\"copy-btn rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-gray-500 hover:text-blue-600 hover:border-blue-200\"><i class=\"fa-regular fa-copy mr-1\"></i>复制</button>\n                                <button class=\"like-btn feedback-btn rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-gray-500 hover:text-blue-600 hover:border-blue-200\"><i class=\"fa-regular fa-thumbs-up mr-1\"></i>点赞</button>\n                                <button class=\"dislike-btn feedback-btn rounded-lg border border-gray-200 bg-white px-2.5 py-1.5 text-gray-500 hover:text-blue-600 hover:border-blue-200\"><i class=\"fa-regular fa-thumbs-down mr-1\"></i>点踩</button>\n                            </div>\n                            <div class=\"feedback-panel hidden rounded-xl border border-gray-100 bg-gray-50 p-3\">\n                                <div class=\"text-xs font-bold text-gray-700 mb-2\">这条回复哪里出了问题？</div>\n                                <div class=\"grid grid-cols-2 gap-2 text-xs\">\n                                    ${['答非所问', '步骤不清晰', '引用资料不准确', '缺少安全提醒'].map(item => `<button class=\"feedback-option rounded-lg border border-gray-200 bg-white px-2 py-1.5 text-gray-500 hover:border-blue-200\">${item}</button>`).join('')}\n                                </div>\n                            </div>\n                        </div>\n                        <span class=\"absolute -right-10 bottom-1 text-[10px] text-gray-400\">${nowTime()}</span>\n                    </div>\n                `;\n                chatMessages.appendChild(node);\n                const textNode = node.querySelector('.assistant-text');\n                const thinking = node.querySelector('.thinking');\n                const after = node.querySelector('.assistant-after');\n                streaming = true;\n                sendBtn.disabled = true;\n                sendBtn.classList.add('opacity-60', 'cursor-not-allowed');\n                sendBtn.innerHTML = '<i class=\"fa-solid fa-spinner fa-spin mr-1\"></i>请求中';\n\n                function finish(finalText) {\n                    const content = cleanAssistantText(finalText || textNode.textContent || '');\n                    const messageRefs = streamOptions && Array.isArray(streamOptions.references) ? streamOptions.references : [];\n                    textNode.textContent = content;\n                    streaming = false;\n                    sendBtn.disabled = false;\n                    sendBtn.classList.remove('opacity-60', 'cursor-not-allowed');\n                    sendBtn.innerHTML = '<i class=\"fa-solid fa-paper-plane mr-1\"></i>发送';\n                    thinking.classList.add('hidden');\n                    after.classList.remove('hidden');\n                    bindAssistantActions(node, content, messageRefs);\n                    if (!streamOptions || streamOptions.persist !== false) {\n                        persistChatMessage({ role: 'assistant', content, references: messageRefs });\n                    }\n                    updateSendState();\n                    scrollToBottom();\n                }\n\n                if (streamOptions && streamOptions.instant) {\n                    finish(fullText);\n                    return node;\n                }\n\n                if (streamOptions && typeof streamOptions.request === 'function') {\n                    sendBtn.innerHTML = '<i class=\"fa-solid fa-spinner fa-spin mr-1\"></i>输出中';\n                    streamOptions.request({\n                        onSession(event) {\n                            streamOptions.references = normalizeAssistantReferences(event && event.references, event && event.images);\n                        },\n                        onDelta(delta) {\n                            textNode.textContent += delta;\n                            scrollToBottom();\n                        },\n                        onDone(event) {\n                            streamOptions.references = normalizeAssistantReferences(event && event.references, event && event.images);\n                            if (!textNode.textContent && event && event.answer) {\n                                textNode.textContent = event.answer;\n                            }\n                        }\n                    }).then(result => {\n                        const data = result && result.data ? result.data : result;\n                        streamOptions.references = normalizeAssistantReferences(data && data.references, data && data.images);\n                        finish(textNode.textContent || (data && data.content) || '');\n                    }).catch(error => {\n                        finish(error && error.message ? error.message : '聊天接口请求失败，请检查后端服务和登录状态。');\n                    });\n                    scrollToBottom();\n                    return node;\n                }\n\n                let index = 0;\n                streamTimer = window.setInterval(function() {\n                    index += 2;\n                    textNode.textContent = fullText.slice(0, index);\n                    scrollToBottom();\n                    if (index >= fullText.length) {\n                        window.clearInterval(streamTimer);\n                        streamTimer = null;\n                        finish(fullText);\n                    }\n                }, 18);\n                scrollToBottom();\n                return node;\n            }\n\n            function bindAssistantActions(node, fullText, messageReferences) {\n                const refToggle = node.querySelector('.reference-toggle');\n                const refList = node.querySelector('.reference-list');\n                const refLabel = node.querySelector('.reference-label');\n                const refs = Array.isArray(messageReferences) ? messageReferences : [];\n                refList.id = 'knowledge-references';\n                refList.innerHTML = refs.length ? refs.map((item, index) => `\n                    <article class=\"rounded-lg border border-blue-50 bg-white p-3 shadow-sm\" data-ref-index=\"${index}\">\n                        <div class=\"flex items-start gap-3\">\n                            ${item.kind === 'image' ? `<img data-role=\"reference-image\" src=\"${escapeHtml(resolveReferenceImageUrl(item.imageUrl))}\" alt=\"${escapeHtml(item.title)}\" class=\"${resolveReferenceImageUrl(item.imageUrl) ? '' : 'hidden'} h-16 w-20 shrink-0 rounded-md border border-gray-100 bg-white object-contain\">` : ''}\n                            <div class=\"min-w-0 flex-1\">\n                                <div class=\"mb-1 flex flex-wrap items-center gap-1.5\">\n                                    <span class=\"${item.kind === 'image' ? 'bg-amber-50 text-amber-700 border-amber-100' : 'bg-blue-50 text-blue-700 border-blue-100'} rounded-full border px-2 py-0.5 text-[10px] font-bold\">${item.kind === 'image' ? '图片' : '文本'}</span>\n                                    ${item.section ? `<span class=\"rounded-full bg-gray-50 px-2 py-0.5 text-[10px] font-semibold text-gray-500\">${escapeHtml(item.section)}</span>` : ''}\n                                </div>\n                                <button class=\"knowledge-title block max-w-full truncate text-left text-sm font-bold text-gray-900 hover:text-blue-600\" data-role=\"reference-title\" data-url=\"${escapeHtml(item.viewerUrl || '')}\" data-kb=\"${escapeHtml(item.id || `KB-00${index + 1}`)}\">${escapeHtml(item.title)}</button>\n                                <div class=\"mt-0.5 truncate text-[11px] text-gray-400\">${escapeHtml(item.source || '知识库')}</div>\n                                <p data-role=\"reference-summary\" class=\"mt-1.5 text-xs leading-5 text-gray-600\" style=\"display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;\">${escapeHtml(item.summary || '点击查看完整知识原文。')}</p>\n                                <button class=\"knowledge-title mt-2 rounded-md border border-blue-100 bg-blue-50 px-2 py-1 text-[11px] font-bold text-blue-700 hover:bg-blue-100\" data-role=\"reference-open\" data-url=\"${escapeHtml(item.viewerUrl || '')}\" data-kb=\"${escapeHtml(item.id || `KB-00${index + 1}`)}\">查看原文</button>\n                            </div>\n                        </div>\n                    </article>\n                `).join('') : '<div class=\"rounded-lg border border-dashed border-gray-200 bg-white p-3 text-xs text-gray-400\">本轮未返回可展示的知识库引用。</div>';\n                enrichReferenceCards(refList, refs);\n                refToggle.addEventListener('click', function() {\n                    refList.classList.toggle('hidden');\n                    refLabel.textContent = refList.classList.contains('hidden') ? '展开' : '收起';\n                    if (!refList.classList.contains('hidden')) scrollToSection('knowledge-references');\n                    scrollToBottom();\n                });\n                refList.querySelectorAll('.knowledge-title').forEach(button => {\n                    button.addEventListener('click', function() {\n                        if (this.dataset.url) {\n                            window.location.href = this.dataset.url;\n                            return;\n                        }\n                        const ref = refs.find(item => String(item.id || '') === String(this.dataset.kb));\n                        if (ref && ref.raw) {\n                            sessionStorage.setItem(`aifix:knowledge-detail:${ref.raw.id}`, JSON.stringify({\n                                id: ref.raw.id,\n                                title: ref.raw.title,\n                                fileName: `${ref.raw.title}.html`,\n                                fileType: '知识条目',\n                                type: ref.raw.category,\n                                status: ref.raw.sourceType === 'LOCAL_ADDED' ? 'LOCAL_ADDED' : 'INDEXED',\n                                vectorStatus: 'INDEXED',\n                                snippet: ref.raw.phenomenon,\n                                summary: ref.raw.phenomenon,\n                                sourceType: ref.raw.category,\n                                highlights: ref.raw.keywords || []\n                            }));\n                        }\n                        routeTo('knowledge/' + this.dataset.kb);\n                    });\n                });\n                node.querySelector('.copy-btn').addEventListener('click', async function() {\n                    await navigator.clipboard.writeText(fullText);\n                    const original = this.innerHTML;\n                    this.innerHTML = '<i class=\"fa-solid fa-check mr-1\"></i>已复制';\n                    window.setTimeout(() => { this.innerHTML = original; }, 1200);\n                });\n                node.querySelector('.like-btn').addEventListener('click', function() {\n                    this.classList.add('active');\n                    node.querySelector('.dislike-btn').classList.remove('active');\n                    node.dataset.feedback = 'liked';\n                });\n                node.querySelector('.dislike-btn').addEventListener('click', function() {\n                    this.classList.add('active');\n                    node.querySelector('.like-btn').classList.remove('active');\n                    node.dataset.feedback = 'disliked';\n                    node.querySelector('.feedback-panel').classList.toggle('hidden');\n                    scrollToBottom();\n                });\n                node.querySelectorAll('.feedback-option').forEach(button => {\n                    button.addEventListener('click', function() {\n                        this.classList.toggle('selected');\n                    });\n                });\n            }\n\n            function renderFiles() {\n                fileList.innerHTML = '';\n                fileList.classList.toggle('hidden', selectedFiles.length === 0);\n                selectedFiles.forEach((file, index) => {\n                    const id = file.backendId || file.id || `pending-${index}`;\n                    const chip = document.createElement('span');\n                    chip.className = 'inline-flex max-w-[220px] items-center gap-2 rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs text-blue-700';\n                    chip.innerHTML = `<i class=\"fa-solid fa-paperclip\"></i><button class=\"attachment-name truncate hover:underline\" data-id=\"${id}\">${escapeHtml(file.name)}</button><button class=\"attachment-remove text-blue-400 hover:text-red-500\" title=\"删除附件\">×</button>`;\n                    chip.querySelector('.attachment-name').addEventListener('click', async function() {\n                        try {\n                            if (!file.backendId && !file.id) {\n                                this.disabled = true;\n                                this.textContent = '上传中...';\n                                const form = new FormData();\n                                form.append('file', file);\n                                const response = await window.MaintenanceApi.uploadAttachment(form);\n                                const data = response && response.data !== undefined ? response.data : response;\n                                file.backendId = String(data.id || data.attachmentId || data.fileId || '');\n                                if (!file.backendId) throw new Error('附件上传成功但未返回ID');\n                            }\n                            routeTo('attachments/' + (file.backendId || file.id));\n                        } catch (error) {\n                            this.textContent = file.name;\n                            showInlineStatus(attachBtn, error.message || '附件上传失败');\n                        } finally {\n                            this.disabled = false;\n                        }\n                    });\n                    chip.querySelector('.attachment-remove').addEventListener('click', function() {\n                        selectedFiles.splice(index, 1);\n                        renderFiles();\n                        updateSendState();\n                    });\n                    fileList.appendChild(chip);\n                });\n            }\n\n            async function uploadPendingAttachments() {\n                const uploaded = [];\n                for (const file of selectedFiles) {\n                    if (!file.backendId && !file.id) {\n                        const form = new FormData();\n                        form.append('file', file);\n                        const response = await window.MaintenanceApi.uploadAttachment(form);\n                        const data = response && response.data !== undefined ? response.data : response;\n                        file.backendId = String(data.id || data.attachmentId || data.fileId || '');\n                        if (!file.backendId) throw new Error('附件上传成功但未返回ID');\n                    }\n                    uploaded.push({\n                        id: file.backendId || file.id,\n                        name: file.name,\n                        type: file.type || '',\n                        size: file.size || 0\n                    });\n                }\n                return uploaded;\n            }\n\n            async function sendQuestion() {\n                if (streaming) return;\n                const question = chatInput.value.trim();\n                if (!question && selectedFiles.length === 0) {\n                    scrollToSection('chat-input-area');\n                    chatInput.focus();\n                    return;\n                }\n                let attachments = [];\n                try {\n                    attachments = await uploadPendingAttachments();\n                    renderFiles();\n                } catch (error) {\n                    showInlineStatus(attachBtn, error.message || '附件上传失败');\n                    return;\n                }\n                const finalQuestion = question || `请结合附件：${attachments.map(file => file.name).join('、')}，分析当前设备故障。`;\n                addUserMessage(finalQuestion);\n                chatInput.value = '';\n                updateSendState();\n\n                const device = currentDevice();\n                const payload = {\n                    message: finalQuestion,\n                    conversationId: localStorage.getItem('aifix-chat-conversation-id') || undefined,\n                    deviceId: device.id,\n                    deviceName: device.name,\n                    deviceModel: device.model,\n                    deviceStatus: device.status,\n                    deviceArea: device.area,\n                    attachments\n                };\n\n                addAssistantMessage('', {\n                    request: (handlers) => window.MaintenanceApi.sendChatMessage(payload, handlers)\n                });\n            }\n\n            attachBtn.addEventListener('click', () => fileInput.click());\n            fileInput.addEventListener('change', function(event) {\n                selectedFiles = selectedFiles.concat(Array.from(event.target.files || []));\n                fileInput.value = '';\n                renderFiles();\n                updateSendState();\n                scrollToSection('attachment-area');\n            });\n            sendBtn.addEventListener('click', sendQuestion);\n\n            chatInput.addEventListener('keydown', function(event) {\n                if (event.key === 'Enter' && !event.shiftKey) {\n                    event.preventDefault();\n                    sendQuestion();\n                }\n            });\n            chatInput.addEventListener('input', function() {\n                localStorage.setItem(DRAFT_STORAGE_KEY, chatInput.value);\n                updateSendState();\n            });\n            quoteOrderBtn.addEventListener('click', function() {\n                if (!currentOrder) {\n                    showInlineStatus(quoteOrderBtn, '暂无工单');\n                    return;\n                }\n                syncCurrentOrderDevice(true);\n                const symptoms = symptomsFromOrder(currentOrder);\n                chatInput.value = `请根据当前工单：${currentOrder.device}运行时出现${symptoms.join('、') || currentOrder.fault}，帮我分析可能原因并给出检修处理步骤。`;\n                localStorage.setItem(DRAFT_STORAGE_KEY, chatInput.value);\n                updateSendState();\n                scrollToSection('current-workorder');\n                window.setTimeout(() => {\n                    scrollToSection('chat-input-area');\n                    chatInput.focus();\n                }, 520);\n            });\n            clearChatBtn.addEventListener('click', function() {\n                if (streamTimer) window.clearInterval(streamTimer);\n                streaming = false;\n                conversationHistory.length = 0;\n                localStorage.removeItem('demo-chat-conversation-id');\n                localStorage.removeItem('aifix-chat-conversation-id');\n                localStorage.removeItem(CHAT_MESSAGES_STORAGE_KEY);\n                localStorage.removeItem(DRAFT_STORAGE_KEY);\n                chatInput.value = '';\n                chatMessages.innerHTML = '';\n                addSystemMessage(`对话已清空，当前设备仍为 ${currentDevice().name}。`);\n                const original = clearChatBtn.innerHTML;\n                clearChatBtn.innerHTML = '<i class=\"fa-solid fa-check mr-1\"></i>已清空';\n                window.setTimeout(() => { clearChatBtn.innerHTML = original; }, 1200);\n                updateSendState();\n            });\n            deviceSelect.addEventListener('change', function() {\n                updateDeviceMeta(true);\n                addSystemMessage(`已切换到 ${currentDevice().name}，设备上下文已更新。`);\n            });\n            refreshContextBtn.addEventListener('click', function() {\n                updateDeviceMeta(false);\n                addSystemMessage(`${currentDevice().name} 的设备上下文已刷新，可以继续输入故障现象。`);\n                showInlineStatus(refreshContextBtn, '已刷新');\n            });\n            prevWorkOrderBtn.addEventListener('click', () => {\n                switchCurrentOrder(-1, true, true);\n                restartWorkOrderTicker();\n            });\n            nextWorkOrderBtn.addEventListener('click', () => {\n                switchCurrentOrder(1, true, true);\n                restartWorkOrderTicker();\n            });\n            viewDeviceBtn.addEventListener('click', () => routeTo('devices/' + currentDevice().id));\n            viewWorkOrderBtn.addEventListener('click', () => {\n                if (!currentOrder) {\n                    showInlineStatus(viewWorkOrderBtn, '暂无工单');\n                    return;\n                }\n                rememberCurrentWorkorderReturn(currentOrder.id);\n                routeTo('workorders/' + currentOrder.id);\n            });\n            locateChatBtn.addEventListener('click', () => scrollToSection('chat-assistant'));\n\n            loadDevicesFromApi();\n            restoreChatState();\n            renderCurrentOrder(false);\n            restartWorkOrderTicker();\n            updateDeviceMeta(false);\n            if (!restorePersistedChatMessages()) {\n                addSystemMessage(`已加载 ${currentDevice().name} 的设备上下文。你可以直接描述故障现象，也可以引用当前工单。`);\n            }\n            updateSendState();\n        });" },
  { name: "workbench-chart-layout.js", source: workbenchChartLayoutScript },
  { name: "interactive.js", source: legacy_interactive_js }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
  const root = document.querySelector<HTMLElement>('.legacy-static-page')
  root?.addEventListener('click', handleWorkbenchEnhancementClick)
  window.setTimeout(selectMotorcycleEngineByDefault, 350)
  if (root) {
    hydrateProtectedImages(root)
    protectedImageObserver = new MutationObserver(() => hydrateProtectedImages(root))
    protectedImageObserver.observe(root, { childList: true, subtree: true, attributes: true, attributeFilter: ['src'] })
  }
})

onBeforeUnmount(() => {
  document.querySelector<HTMLElement>('.legacy-static-page')?.removeEventListener('click', handleWorkbenchEnhancementClick)
  protectedImageObserver?.disconnect()
  authenticatedAssets.revokeAll()
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background-color: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
        /* Keep the dashboard and assistant split stable across desktop resolutions. */
        .workbench-chat-panel {
            width: 36%;
            min-width: 0;
            max-width: none;
        }
        ::-webkit-scrollbar { width: 6px; height: 6px; }
        ::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 4px; }
        ::-webkit-scrollbar-track { background: transparent; }
        .ai-chat-bg { background: linear-gradient(180deg, #f8faff 0%, #ffffff 100%); }
        .scrollbar-hide::-webkit-scrollbar { display: none; }
        .scrollbar-hide { -ms-overflow-style: none; scrollbar-width: none; }
        .typing-cursor { display: inline-block; animation: blink 0.8s steps(2, start) infinite; }
        .feedback-option.selected { border-color: #3b82f6; background: #eff6ff; color: #1d4ed8; }
        .feedback-btn.active { color: #2563eb; background: #eff6ff; border-color: #bfdbfe; }
        .app-topbar {
            height: 56px;
            display: flex;
            align-items: center;
            justify-content: space-between;
            padding: 0 24px;
            background: #16428c;
            color: #ffffff;
            box-shadow: 0 8px 22px rgba(22, 66, 140, 0.18);
        }
        .app-topbar a { color: #ffffff; text-decoration: none; }
        .topbar-menu { display: flex; gap: 4px; font-size: 14px; font-weight: 700; }
        .topbar-user { display: flex; align-items: center; gap: 10px; padding-left: 10px; border-left: 1px solid rgba(255,255,255,0.2); }
        .app-avatar {
            width: 32px;
            height: 32px;
            display: inline-flex;
            align-items: center;
            justify-content: center;
            border-radius: 999px;
            background: rgba(255,255,255,0.16);
            color: #ffffff;
            border: 1px solid rgba(255,255,255,0.28);
            font-size: 14px;
            font-weight: 900;
        }
        .chat-avatar {
            width: 32px;
            height: 32px;
            display: inline-flex;
            align-items: center;
            justify-content: center;
            border-radius: 999px;
            background: #eff6ff;
            color: #2563eb;
            border: 1px solid #bfdbfe;
            font-size: 14px;
            font-weight: 900;
            flex-shrink: 0;
        }
        .section-highlight {
            animation: sectionPulse 1.2s ease-out;
            box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.18), 0 12px 30px rgba(37, 99, 235, 0.12) !important;
            border-color: rgba(59, 130, 246, 0.55) !important;
        }
        .inline-status {
            display: inline-flex;
            align-items: center;
            min-height: 22px;
            border-radius: 999px;
            padding: 0 8px;
            background: #eff6ff;
            color: #2563eb;
            border: 1px solid #bfdbfe;
            font-size: 11px;
            font-weight: 700;
        }
        @keyframes blink { 50% { opacity: 0; } }
        @keyframes sectionPulse {
            0% { background-color: rgba(239, 246, 255, 0.92); }
            100% { background-color: transparent; }
        }
        @media (max-width: 1180px) {
            main { flex-direction: column; overflow-y: auto; }
            main > div:first-child { min-height: 720px; }
            aside { width: 100% !important; min-width: 0 !important; max-width: none !important; min-height: 760px; }
            .workbench-summary { grid-template-columns: repeat(2, minmax(0, 1fr)) !important; }
            .workbench-content-grid { grid-template-columns: minmax(0, 1fr) !important; }
            .workbench-content-grid > * { grid-column: 1 / -1 !important; }
        }
        @media (max-width: 760px) {
            nav { height: auto !important; padding: 12px !important; flex-wrap: wrap; gap: 12px; }
            nav .flex.space-x-1 { overflow-x: auto; width: 100%; }
            .workbench-current-order { align-items: stretch !important; flex-direction: column; }
            .workbench-current-order-actions { width: 100%; flex-wrap: wrap; }
            .workbench-current-order-actions button:not([class*="w-9"]) { flex: 1 1 auto; }
            aside .grid.grid-cols-\[220px_1fr\] { grid-template-columns: 1fr !important; }
            #deviceMeta { grid-template-columns: 1fr !important; }
        }
        @media (max-width: 560px) {
            .workbench-summary { grid-template-columns: minmax(0, 1fr) !important; }
            .workbench-metric { min-height: 112px; }
        }
</style>
