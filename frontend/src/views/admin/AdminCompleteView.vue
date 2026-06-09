<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden">
    <nav class="app-topbar bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
        <div class="flex items-center space-x-3">
          <i class="fa-solid fa-cube text-2xl"></i>
          <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
        </div>
        <div class="admin-top-menu mx-4 flex flex-1 min-w-0 justify-center space-x-1 overflow-x-auto text-sm font-medium">
          <button class="admin-tab active px-4 py-2 rounded cursor-pointer transition" data-view="overview">
            <span>管理总览</span><span id="countOverview" class="hidden">--</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="audit">
            <span>审核中心</span><span id="countAudit" class="hidden">0</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="orders">
            <span>工单监管</span><span id="countOrders" class="hidden">0</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="knowledge">
            <span>知识库管理</span><span id="countKnowledge" class="hidden">0</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="devices">
            <span>设备管理</span><span id="countDevices" class="hidden">0</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="users">
            <span>用户权限</span><span id="countUsers" class="hidden">0</span>
          </button>
          <button class="admin-tab px-4 py-2 rounded cursor-pointer transition" data-view="logs">
            <span>系统日志</span><span id="countLogs" class="hidden">0</span>
          </button>
        </div>
        <div class="flex items-center space-x-5">
          <div class="relative cursor-pointer hover:text-gray-200">
            <i class="fa-regular fa-bell text-xl"></i>
            <span id="navAuditBadge" class="absolute -top-1 -right-1 bg-red-500 text-white text-[10px] min-w-4 h-4 px-1 flex items-center justify-center rounded-full border-2 border-primary">0</span>
          </div>
          <div class="flex items-center space-x-2 pl-2 border-l border-white/20">
            <span class="app-avatar" aria-hidden="true">管</span>
            <div class="text-xs flex flex-col">
              <span class="font-bold text-sm" data-current-admin-name>系统管理员</span>
              <span class="text-white/70">平台治理中心 <i class="fa-solid fa-angle-down ml-1"></i></span>
            </div>
          </div>
        </div>
      </nav>

      <main class="admin-shell flex-1 flex flex-col gap-3 p-4 overflow-hidden">
        <section class="admin-content flex-1 overflow-y-auto space-y-3 pr-1">
          <div class="hidden" aria-hidden="true">
            <span id="viewTitle"></span>
            <span id="viewSubtitle"></span>
            <span id="countOverview"></span>
            <span id="countAudit"></span>
            <span id="countOrders"></span>
            <span id="countKnowledge"></span>
            <span id="countDevices"></span>
            <span id="countUsers"></span>
            <span id="countLogs"></span>
            <span id="quickPending"></span>
            <span id="quickOpenOrders"></span>
            <span id="quickOverdue"></span>
            <span id="quickAbnormal"></span>
            <span id="metricPending"></span>
            <span id="metricOpenOrders"></span>
            <span id="metricOverdueOrders"></span>
            <span id="metricKnowledge"></span>
            <span id="metricAbnormal"></span>
            <span id="metricClosureRate"></span>
            <span id="navAuditBadge"></span>
          </div>
          <div id="feedback" class="hidden rounded-lg border px-4 py-3 text-sm font-semibold"></div>

          <section id="overview" class="section-view active fade-in space-y-4">
            <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-12 gap-4">
              <button type="button" data-jump="audit" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">待审核经验</span>
                  <span class="metric-icon bg-orange-50 text-orange-500"><i class="fa-solid fa-stamp"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricPending">0</span><span class="ml-1 text-sm font-bold text-slate-400">条</span></div>
                <p class="mt-2 text-xs text-slate-500">进入审核中心处理，经验通过后可沉淀为知识</p>
              </button>
              <button type="button" data-jump="orders" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">打开工单</span>
                  <span class="metric-icon bg-blue-50 text-blue-500"><i class="fa-solid fa-screwdriver-wrench"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricOpenOrders">0</span><span class="ml-1 text-sm font-bold text-slate-400">单</span></div>
                <p class="mt-2 text-xs text-slate-500">聚焦待处理、处理中、待确认的闭环风险</p>
              </button>
              <button type="button" data-jump="orders" data-order-clear-filter="true" data-order-sla-filter="risk" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">SLA风险</span>
                  <span class="metric-icon bg-rose-50 text-rose-500"><i class="fa-solid fa-stopwatch"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricOverdueOrders">0</span><span class="ml-1 text-sm font-bold text-slate-400">单</span></div>
                <p class="mt-2 text-xs text-slate-500">超时或临近超时工单</p>
              </button>
              <button type="button" data-jump="knowledge" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">知识条目</span>
                  <span class="metric-icon bg-emerald-50 text-emerald-500"><i class="fa-solid fa-layer-group"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricKnowledge">0</span><span class="ml-1 text-sm font-bold text-slate-400">条</span></div>
                <p class="mt-2 text-xs text-slate-500">含已入库知识与待审核知识</p>
              </button>
              <button type="button" data-jump="devices" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">异常设备</span>
                  <span class="metric-icon bg-red-50 text-red-500"><i class="fa-solid fa-triangle-exclamation"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricAbnormal">0</span><span class="ml-1 text-sm font-bold text-slate-400">台</span></div>
                <p class="mt-2 text-xs text-slate-500">状态异常或健康分低于 70</p>
              </button>
              <button type="button" data-jump="orders" class="metric-card text-left p-4 xl:col-span-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-500">工单闭环率</span>
                  <span class="metric-icon bg-indigo-50 text-indigo-500"><i class="fa-solid fa-circle-check"></i></span>
                </div>
                <div class="mt-3 text-3xl font-black text-slate-900"><span id="metricClosureRate">0</span><span class="ml-1 text-sm font-bold text-slate-400">%</span></div>
                <p class="mt-2 text-xs text-slate-500">已关闭工单 / 全部工单</p>
              </button>
            </div>

            <div id="overviewPulse" class="grid grid-cols-1 md:grid-cols-3 gap-3"></div>

            <div class="grid grid-cols-1 xl:grid-cols-3 gap-4">
              <div class="xl:col-span-2 bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <div>
                    <h3 class="font-black text-slate-900">优先处置队列</h3>
                    <p class="mt-1 text-xs text-slate-500">按超时、优先级和进度综合排序。</p>
                  </div>
                  <span id="priorityQueueBasis" class="chip chip-gray">--</span>
                </div>
                <div id="priorityQueueList" class="grid grid-cols-1 lg:grid-cols-2 gap-3"></div>
              </div>
              <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <h3 class="font-black text-slate-900">数据口径</h3>
                  <span class="chip chip-blue">今日</span>
                </div>
                <div id="dataQualityPanel" class="space-y-3"></div>
              </div>
            </div>

            <div class="grid grid-cols-1 xl:grid-cols-2 gap-4">
              <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <div>
                    <h3 class="font-black text-slate-900">班组负载</h3>
                    <p class="mt-1 text-xs text-slate-500">按未闭环工单、SLA风险和平均进度评估。</p>
                  </div>
                  <span id="teamLoadBasis" class="chip chip-gray">--</span>
                </div>
                <div id="teamLoadPanel" class="space-y-3"></div>
              </div>
              <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <div>
                    <h3 class="font-black text-slate-900">风险热区</h3>
                    <p class="mt-1 text-xs text-slate-500">按区域聚合异常设备和相关未闭环工单。</p>
                  </div>
                  <span id="riskHotspotBasis" class="chip chip-gray">--</span>
                </div>
                <div id="riskHotspotPanel" class="space-y-3"></div>
              </div>
            </div>

            <div class="grid grid-cols-1 xl:grid-cols-3 gap-4">
              <div class="xl:col-span-2 bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <h3 class="font-black text-slate-900">待处理事项</h3>
                  <button class="text-sm font-bold text-blue-600 hover:text-blue-700" data-jump="audit">去审核 <i class="fa-solid fa-angle-right ml-1"></i></button>
                </div>
                <div id="overviewTodoList" class="space-y-2"></div>
              </div>
              <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <div class="flex items-center justify-between mb-3">
                  <h3 class="font-black text-slate-900">治理建议</h3>
                  <span class="chip chip-blue">自动汇总</span>
                </div>
                <div id="overviewAdvice" class="space-y-3"></div>
              </div>
            </div>
          </section>

          <section id="audit" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="flex flex-col lg:flex-row gap-3 lg:items-end lg:justify-between">
                <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 flex-1">
                  <label class="text-xs font-bold text-blue-700">审核状态
                    <select id="auditStatusFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部</option>
                      <option value="待审核">待审核</option>
                      <option value="已通过">已通过</option>
                      <option value="已驳回">已驳回</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">提交来源
                    <select id="auditSourceFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部</option>
                      <option value="工单">工单</option>
                      <option value="知识">知识</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">关键字
                    <input id="auditKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="设备、工单、提交人">
                  </label>
                </div>
                <button id="auditClearBtn" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">清空筛选</button>
              </div>
            </div>
            <div class="flex flex-col gap-3 rounded-xl border border-blue-100 bg-blue-50/60 p-3 sm:flex-row sm:items-center sm:justify-between">
              <div class="flex flex-wrap items-center gap-2 text-sm">
                <label class="inline-flex items-center gap-2 font-bold text-blue-800">
                  <input id="auditSelectAll" type="checkbox" class="h-4 w-4 rounded border-blue-300 text-blue-600">
                  全选当前结果
                </label>
                <span id="auditSelectionCount" class="text-xs font-bold text-blue-600">已选择 0 项</span>
                <button id="auditClearSelectionBtn" type="button" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold">清空选择</button>
              </div>
              <div class="flex flex-wrap gap-2">
                <button type="button" data-audit-batch-action="approve" class="focus-ring btn-primary rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-check mr-1.5"></i>批量通过</button>
                <button type="button" data-audit-batch-action="reject" class="focus-ring btn-quiet rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-ban mr-1.5"></i>批量驳回</button>
                <button type="button" data-audit-batch-action="delete" class="focus-ring btn-danger rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-trash mr-1.5"></i>批量删除</button>
              </div>
            </div>
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="overflow-x-auto">
                <table class="table w-full">
                  <thead>
                    <tr>
                      <th class="w-12">选择</th>
                      <th>提交内容</th>
                      <th>关联工单</th>
                      <th>提交人</th>
                      <th>时间</th>
                      <th>状态</th>
                      <th class="text-right">操作</th>
                    </tr>
                  </thead>
                  <tbody id="auditTableBody"></tbody>
                </table>
              </div>
            </div>
          </section>

          <section id="orders" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="mb-3 flex items-center justify-between gap-3">
                <div>
                  <h3 class="font-black text-slate-900">工单监管</h3>
                  <p class="mt-1 text-sm text-slate-500">仅展示数据库中的真实工单。</p>
                </div>
                <button type="button" data-create-type="order" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>新增工单</button>
              </div>
              <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-5 gap-3">
                <label class="text-xs font-bold text-blue-700">工单状态
                  <select id="orderStatusFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700">责任班组
                  <select id="orderTeamFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700">优先级
                  <select id="orderPriorityFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700">SLA状态
                  <select id="orderSlaFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                    <option value="risk">SLA风险</option>
                    <option value="overdue">已超时</option>
                    <option value="near">临近超时</option>
                    <option value="normal">响应正常</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700 md:col-span-2 xl:col-span-1">搜索
                  <input id="orderKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="工单编号、设备、故障描述">
                </label>
              </div>
            </div>
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="overflow-x-auto">
                <table class="table w-full">
                  <thead>
                    <tr>
                      <th>工单编号</th>
                      <th>设备与故障</th>
                      <th>优先级</th>
                      <th>状态</th>
                      <th>责任班组</th>
                      <th>响应状态</th>
                      <th>进度</th>
                      <th class="text-right">操作</th>
                    </tr>
                  </thead>
                  <tbody id="ordersTableBody"></tbody>
                </table>
              </div>
            </div>
          </section>

          <section id="knowledge" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="flex flex-col lg:flex-row gap-3 lg:items-end lg:justify-between">
                <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 flex-1">
                  <label class="text-xs font-bold text-blue-700">知识库
                    <select id="knowledgeLibraryFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部知识库</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">风险等级
                    <select id="knowledgeRiskFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部</option>
                      <option value="high">高</option>
                      <option value="medium">中</option>
                      <option value="low">低</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">搜索知识
                    <input id="knowledgeKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="标题、关键词、分类">
                  </label>
                </div>
                <div class="flex gap-2">
                  <button type="button" data-create-type="library" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-folder-plus mr-1.5"></i>创建知识库</button>
                  <button type="button" data-create-type="document" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-file-arrow-up mr-1.5"></i>上传文件</button>
                  <button type="button" data-create-type="knowledge" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>增加知识</button>
                  <input id="adminKnowledgeFileInput" type="file" class="hidden" accept=".txt,.md,.pdf,.docx">
                  <button id="adminKnowledgeUploadBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-upload mr-1.5"></i>上传本地文件</button>
                </div>
              </div>
            </div>
            <div class="grid grid-cols-1 xl:grid-cols-3 gap-4">
              <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
                <h3 class="font-black text-slate-900 mb-3">知识库目录</h3>
                <div id="libraryList" class="space-y-2"></div>
              </div>
              <div class="xl:col-span-2 bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
                <div class="overflow-x-auto">
                  <table class="table w-full">
                    <thead>
                      <tr>
                        <th>知识标题</th>
                        <th>分类</th>
                        <th>风险</th>
                        <th>关键词</th>
                        <th class="text-right">操作</th>
                      </tr>
                    </thead>
                    <tbody id="knowledgeTableBody"></tbody>
                  </table>
                </div>
              </div>
            </div>
          </section>

          <section id="devices" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="mb-3 flex items-center justify-between gap-3">
                <div>
                  <h3 class="font-black text-slate-900">设备台账</h3>
                  <p class="mt-1 text-sm text-slate-500">新增设备会直接写入后台数据库。</p>
                </div>
                <button type="button" data-create-type="device" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>新增设备</button>
              </div>
              <div class="grid grid-cols-1 md:grid-cols-4 gap-3">
                <label class="text-xs font-bold text-blue-700">设备类型
                  <select id="deviceTypeFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700">设备状态
                  <select id="deviceStatusFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                  </select>
                </label>
                <label class="text-xs font-bold text-blue-700 md:col-span-2">搜索设备
                  <input id="deviceKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="名称、编号、区域">
                </label>
              </div>
            </div>
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="overflow-x-auto">
                <table class="table w-full">
                  <thead>
                    <tr>
                      <th>设备</th>
                      <th>类型</th>
                      <th>区域</th>
                      <th>状态</th>
                      <th>健康分</th>
                      <th>下次保养</th>
                      <th class="text-right">操作</th>
                    </tr>
                  </thead>
                  <tbody id="devicesTableBody"></tbody>
                </table>
              </div>
            </div>
          </section>

          <section id="users" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3">
                <div>
                  <h3 class="font-black text-slate-900">用户与权限</h3>
                  <p class="mt-1 text-sm text-slate-500">账号新增与启停状态均写入后台数据库。</p>
                </div>
                <div class="flex w-full flex-col gap-2 sm:flex-row lg:w-auto">
                  <input id="userKeyword" class="w-full lg:w-72 rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="搜索姓名、角色">
                  <button type="button" data-create-type="user" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold whitespace-nowrap"><i class="fa-solid fa-user-plus mr-1.5"></i>新增用户</button>
                </div>
              </div>
            </div>
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="overflow-x-auto">
                <table class="table w-full">
                  <thead>
                    <tr>
                      <th>用户</th>
                      <th>部门</th>
                      <th>角色</th>
                      <th>权限范围</th>
                      <th>状态</th>
                      <th class="text-right">操作</th>
                    </tr>
                  </thead>
                  <tbody id="usersTableBody"></tbody>
                </table>
              </div>
            </div>
          </section>

          <section id="logs" class="section-view fade-in space-y-4">
            <div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <h3 class="font-black text-slate-900">系统日志</h3>
              <p class="mt-1 text-sm text-slate-500">记录写入后台的审核、刷新、导出与权限操作。</p>
            </div>
            <div id="logList" class="space-y-2"></div>
          </section>
        </section>
      </main>

      <div id="orderDetailModal" class="fixed inset-0 z-[55] hidden items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" aria-labelledby="orderDetailTitle">
        <div class="max-h-[90vh] w-full max-w-4xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">
          <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-6 py-5">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span id="orderDetailCode" class="font-mono text-xs font-bold text-blue-600"></span>
                <span id="orderDetailStatusChip" class="chip chip-gray"></span>
              </div>
              <h3 id="orderDetailTitle" class="mt-2 text-xl font-black text-slate-900">工单详情</h3>
              <p id="orderDetailSubtitle" class="mt-1 text-sm text-slate-500"></p>
            </div>
            <button type="button" data-order-detail-close class="focus-ring btn-quiet flex h-9 w-9 items-center justify-center rounded-lg" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div class="grid gap-5 p-6 lg:grid-cols-[1fr_310px]">
            <div class="space-y-5">
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">基础信息</h4>
                <div class="mt-3 grid grid-cols-2 gap-3 text-sm">
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">设备名称</span><b id="orderDetailDevice" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">优先级</span><b id="orderDetailPriority" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">责任班组</span><b id="orderDetailTeam" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">提交时间</span><b id="orderDetailSubmitTime" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">联系人</span><b id="orderDetailContact" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">联系电话</span><b id="orderDetailPhone" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">来源</span><b id="orderDetailSource" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">诊断来源</span><b id="orderDetailDiagnosisSource" class="mt-1 block text-slate-900"></b></div>
                </div>
              </section>
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">故障内容</h4>
                <p id="orderDetailProblem" class="mt-2 text-sm leading-6 text-slate-700"></p>
              </section>
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">诊断明细</h4>
                <div class="mt-2 space-y-2 text-sm leading-6 text-slate-700">
                  <p class="rounded-lg border border-blue-100 bg-blue-50/60 p-3"><strong class="text-slate-900">AI 判断：</strong><span id="orderDetailAiCause"></span></p>
                  <p class="rounded-lg border border-gray-100 bg-slate-50 p-3"><strong class="text-slate-900">人工复核：</strong><span id="orderDetailManualCause"></span></p>
                  <p class="rounded-lg border border-gray-100 bg-slate-50 p-3"><strong class="text-slate-900">更换材料：</strong><span id="orderDetailMaterials"></span></p>
                </div>
              </section>
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">处理补充说明</h4>
                <p id="orderDetailRecord" class="mt-2 whitespace-pre-wrap rounded-lg border border-indigo-100 bg-indigo-50/60 p-4 text-sm leading-6 text-slate-700"></p>
              </section>
              <section>
                <div class="flex items-center justify-between gap-3">
                  <h4 class="text-xs font-black uppercase text-slate-400">任务进度</h4>
                  <span id="orderDetailProgressText" class="text-sm font-black text-blue-600"></span>
                </div>
                <div class="mt-3 h-2 overflow-hidden rounded-full bg-slate-100"><div id="orderDetailProgressBar" class="h-full rounded-full bg-blue-600 transition-all duration-300"></div></div>
                <div id="orderDetailTimeline" class="mt-4 grid grid-cols-4 gap-2 text-center text-xs"></div>
              </section>
            </div>
            <form id="orderAssignmentForm" class="space-y-4 rounded-lg border border-blue-100 bg-blue-50/50 p-4">
              <div>
                <h4 class="font-black text-slate-900">任务分配</h4>
                <p class="mt-1 text-xs leading-5 text-slate-500">保存后员工端与管理员端同步更新。</p>
              </div>
              <label class="block text-xs font-bold text-blue-700">责任班组
                <select id="orderAssignTeam" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm outline-none focus:border-blue-500">
                  <option>未分配</option><option>机修班组</option><option>电气班组</option><option>仪控班组</option><option>综合检修班组</option>
                </select>
              </label>
              <label class="block text-xs font-bold text-blue-700">任务状态
                <select id="orderAssignStatus" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm outline-none focus:border-blue-500">
                  <option>待处理</option><option>处理中</option><option>待确认</option><option>已关闭</option>
                </select>
              </label>
              <label class="block text-xs font-bold text-blue-700">管理员补充
                <textarea id="orderAssignRecord" rows="5" class="mt-1 w-full rounded-lg border border-gray-200 bg-white p-3 text-sm leading-5 outline-none focus:border-blue-500" placeholder="补充派工要求、处理进展或复核意见"></textarea>
              </label>
              <button id="orderAssignmentSubmit" type="submit" class="focus-ring btn-primary w-full rounded-lg px-4 py-2.5 text-sm font-bold"><i class="fa-solid fa-floppy-disk mr-1.5"></i>保存任务安排</button>
            </form>
          </div>
        </div>
      </div>

      <div id="auditDetailModal" class="fixed inset-0 z-[56] hidden items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" aria-labelledby="auditDetailTitle">
        <div class="max-h-[90vh] w-full max-w-4xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">
          <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-6 py-5">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span id="auditDetailCode" class="font-mono text-xs font-bold text-blue-600"></span>
                <span id="auditDetailStatusChip" class="chip chip-gray"></span>
              </div>
              <h3 id="auditDetailTitle" class="mt-2 text-xl font-black text-slate-900">审核详情</h3>
              <p id="auditDetailSubtitle" class="mt-1 text-sm text-slate-500"></p>
            </div>
            <button type="button" data-audit-detail-close class="focus-ring btn-quiet flex h-9 w-9 items-center justify-center rounded-lg" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div class="grid gap-5 p-6 lg:grid-cols-[1fr_300px]">
            <div class="space-y-5">
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">基础信息</h4>
                <div class="mt-3 grid grid-cols-2 gap-3 text-sm">
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">设备</span><b id="auditDetailDevice" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">关联工单</span><b id="auditDetailOrder" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">提交人</span><b id="auditDetailSubmitter" class="mt-1 block text-slate-900"></b></div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3"><span class="text-slate-500">提交时间</span><b id="auditDetailSubmitTime" class="mt-1 block text-slate-900"></b></div>
                </div>
              </section>
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">AI 与人工校正</h4>
                <div class="mt-3 space-y-3 text-sm leading-6">
                  <p class="rounded-lg border border-blue-100 bg-blue-50/60 p-3"><strong class="text-slate-900">AI 判断：</strong><span id="auditDetailAiCause"></span></p>
                  <p class="rounded-lg border border-gray-100 bg-slate-50 p-3"><strong class="text-slate-900">人工校正：</strong><span id="auditDetailManualCause"></span></p>
                </div>
              </section>
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">补充说明</h4>
                <p id="auditDetailRecord" class="mt-2 whitespace-pre-wrap rounded-lg border border-gray-100 bg-slate-50 p-4 text-sm leading-6 text-slate-700"></p>
              </section>
            </div>
            <aside class="space-y-3 rounded-lg border border-blue-100 bg-blue-50/40 p-4">
              <div>
                <h4 class="font-black text-slate-900">审核操作</h4>
                <p class="mt-1 text-xs leading-5 text-slate-500">操作顺序与员工端保持一致。</p>
              </div>
              <button type="button" data-audit-detail-action="approve" class="focus-ring btn-primary w-full rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-circle-check mr-1.5"></i>通过</button>
              <button type="button" data-audit-detail-action="reject" class="focus-ring btn-quiet w-full rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-circle-xmark mr-1.5"></i>驳回</button>
              <button type="button" data-audit-detail-delete class="focus-ring btn-danger w-full rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-trash mr-1.5"></i>删除</button>
            </aside>
          </div>
        </div>
      </div>

      <div id="knowledgeDetailModal" class="fixed inset-0 z-[57] hidden items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" aria-labelledby="knowledgeDetailTitle">
        <div class="max-h-[90vh] w-full max-w-5xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">
          <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-6 py-5">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span id="knowledgeDetailCode" class="font-mono text-xs font-bold text-blue-600"></span>
                <span id="knowledgeDetailType" class="chip chip-gray"></span>
              </div>
              <h3 id="knowledgeDetailTitle" class="mt-2 text-xl font-black text-slate-900">知识详情</h3>
              <p id="knowledgeDetailSubtitle" class="mt-1 text-sm text-slate-500"></p>
            </div>
            <button type="button" data-knowledge-detail-close class="focus-ring btn-quiet flex h-9 w-9 items-center justify-center rounded-lg" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div class="grid gap-5 p-6 lg:grid-cols-[1fr_300px]">
            <div class="space-y-5">
              <section>
                <h4 class="text-xs font-black uppercase text-slate-400">预览内容</h4>
                <div id="knowledgeDetailPreview" class="mt-3 min-h-64 whitespace-pre-wrap rounded-lg border border-gray-100 bg-slate-50 p-4 text-sm leading-7 text-slate-700"></div>
              </section>
            </div>
            <aside class="space-y-3 rounded-lg border border-blue-100 bg-blue-50/40 p-4">
              <div class="rounded-lg border border-gray-100 bg-white p-3 text-sm">
                <span class="text-slate-500">知识 ID</span>
                <b id="knowledgeDetailBusinessId" class="mt-1 block text-slate-900"></b>
              </div>
              <div class="rounded-lg border border-gray-100 bg-white p-3 text-sm">
                <span class="text-slate-500">分类</span>
                <b id="knowledgeDetailCategory" class="mt-1 block text-slate-900"></b>
              </div>
              <div class="rounded-lg border border-gray-100 bg-white p-3 text-sm">
                <span class="text-slate-500">所属知识库</span>
                <b id="knowledgeDetailLibrary" class="mt-1 block text-slate-900"></b>
              </div>
              <div class="rounded-lg border border-gray-100 bg-white p-3 text-sm">
                <span class="text-slate-500">来源 / 风险</span>
                <div class="mt-2 flex flex-wrap gap-2">
                  <span id="knowledgeDetailSource" class="chip chip-gray"></span>
                  <span id="knowledgeDetailRisk" class="chip chip-gray"></span>
                </div>
              </div>
              <div class="rounded-lg border border-gray-100 bg-white p-3 text-sm">
                <span class="text-slate-500">关键词</span>
                <div id="knowledgeDetailKeywords" class="mt-2 flex flex-wrap gap-1"></div>
              </div>
              <button id="knowledgeDetailOpenViewer" type="button" class="focus-ring btn-primary w-full rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-up-right-and-down-left-from-center mr-1.5"></i>打开完整预览</button>
              <a id="knowledgeDetailFileLink" class="focus-ring btn-quiet hidden w-full rounded-lg px-4 py-2 text-center text-sm font-bold" target="_blank" rel="noopener"><i class="fa-solid fa-download mr-1.5"></i>下载原文件</a>
            </aside>
          </div>
        </div>
      </div>

      <div id="deviceDetailModal" class="fixed inset-0 z-[56] hidden items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" aria-labelledby="deviceDetailTitle">
        <div class="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">
          <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-6 py-5">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span id="deviceDetailCode" class="font-mono text-xs font-bold text-blue-600"></span>
                <span id="deviceDetailStatusChip" class="chip chip-gray"></span>
              </div>
              <h3 id="deviceDetailTitle" class="mt-2 text-xl font-black text-slate-900">设备详情</h3>
              <p id="deviceDetailSubtitle" class="mt-1 text-sm text-slate-500"></p>
            </div>
            <button type="button" data-device-detail-close class="focus-ring btn-quiet flex h-9 w-9 items-center justify-center rounded-lg" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div id="deviceDetailBody" class="space-y-5 p-6">
            <div class="rounded-lg border border-dashed border-slate-200 bg-slate-50 p-6 text-sm text-slate-500">正在加载设备详情...</div>
          </div>
        </div>
      </div>

      <div id="deleteConfirmModal" class="fixed inset-0 z-[60] hidden items-center justify-center bg-slate-950/45 p-4" role="dialog" aria-modal="true" aria-labelledby="deleteConfirmTitle">
        <div class="w-full max-w-md overflow-hidden rounded-xl border border-red-100 bg-white shadow-2xl">
          <div class="flex gap-4 px-6 pt-6">
            <span class="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-red-50 text-red-600">
              <i class="fa-solid fa-triangle-exclamation"></i>
            </span>
            <div>
              <h3 id="deleteConfirmTitle" class="text-base font-black text-slate-900">确认删除审核记录</h3>
              <p id="deleteConfirmMessage" class="mt-2 text-sm leading-6 text-slate-600"></p>
            </div>
          </div>
          <div class="mx-6 mt-5 rounded-lg border border-red-100 bg-red-50 px-4 py-3 text-xs leading-5 text-red-700">
            删除后记录将从审核列表移除，请确认所选内容无须继续保留。
          </div>
          <div class="mt-6 flex justify-end gap-2 border-t border-gray-100 bg-slate-50 px-6 py-4">
            <button type="button" data-delete-confirm-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button>
            <button id="deleteConfirmSubmit" type="button" class="focus-ring btn-danger rounded-lg px-4 py-2 text-sm font-bold">
              <i class="fa-solid fa-trash mr-1.5"></i>确认删除
            </button>
          </div>
        </div>
      </div>

      <div id="createModal" class="fixed inset-0 z-50 hidden items-center justify-center bg-slate-950/30 p-4">
        <div class="w-full max-w-xl rounded-xl border border-gray-100 bg-white shadow-xl">
          <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4">
            <div>
              <h3 id="createModalTitle" class="font-black text-slate-900">新增数据</h3>
              <p id="createModalSubtitle" class="mt-1 text-xs text-slate-500">提交后直接写入后台数据库。</p>
            </div>
            <button type="button" data-modal-close class="focus-ring btn-quiet flex h-9 w-9 items-center justify-center rounded-lg" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <form id="createForm" class="space-y-4 p-5">
            <div id="createFields" class="grid grid-cols-1 gap-3 sm:grid-cols-2"></div>
            <div class="flex justify-end gap-2 border-t border-gray-100 pt-4">
              <button type="button" data-modal-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button>
              <button id="createSubmitBtn" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-check mr-1.5"></i>提交</button>
            </div>
          </form>
        </div>
      </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_admin_knowledge_local_upload_js from '@/legacy/scripts/admin-knowledge-local-upload.js?raw'

const router = useRouter()
const route = useRoute()
const adminView = String(route.meta.adminView || 'overview')

let cleanupLegacyNavigation: (() => void) | undefined

const adminDeviceDetailScript = `
document.addEventListener('DOMContentLoaded', function() {
  const modal = document.getElementById('deviceDetailModal');
  const body = document.getElementById('deviceDetailBody');
  const title = document.getElementById('deviceDetailTitle');
  const subtitle = document.getElementById('deviceDetailSubtitle');
  const code = document.getElementById('deviceDetailCode');
  const statusChip = document.getElementById('deviceDetailStatusChip');
  if (!modal || !body || !title || !subtitle || !code || !statusChip) return;

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function pick(value, fallback) {
    return value === undefined || value === null || value === '' ? (fallback || '--') : value;
  }

  function normalizeText(value) {
    return String(value || '').replace(/\\s+/g, ' ').trim();
  }

  function normalizeNumber(value) {
    if (value === undefined || value === null || value === '') return null;
    const numeric = Number(String(value).replace(/[^\\d.-]/g, ''));
    return Number.isFinite(numeric) ? numeric : null;
  }

  function statusClass(status) {
    const text = String(status || '');
    if (text.includes('异常')) return 'chip-orange';
    if (text.includes('停用')) return 'chip-red';
    if (text.includes('检修')) return 'chip-blue';
    if (text.includes('运行') || text.includes('启用')) return 'chip-green';
    return 'chip-gray';
  }

  function riskLabel(detail) {
    if (detail.risk) return detail.risk;
    const health = normalizeNumber(detail.health);
    if (health === null) return '--';
    if (health < 70) return '高';
    if (health < 85) return '中';
    return '低';
  }

  function extractRowSummary(row) {
    const cells = Array.from(row.children || []);
    const firstCell = cells[0] || null;
    const meta = normalizeText(firstCell && firstCell.querySelector('.mt-1') ? firstCell.querySelector('.mt-1').textContent : '');
    const metaParts = meta.split(/\\s*(?:路|·|\\/|\\|)\\s*/).map(function(part) { return normalizeText(part); }).filter(Boolean);
    return {
      id: metaParts[0] || '',
      code: metaParts[0] || '',
      source: metaParts[1] || '设备台账',
      name: normalizeText(firstCell && firstCell.querySelector('.font-bold') ? firstCell.querySelector('.font-bold').textContent : ''),
      type: normalizeText(cells[1] ? cells[1].textContent : ''),
      area: normalizeText(cells[2] ? cells[2].textContent : ''),
      status: normalizeText(cells[3] ? cells[3].textContent : ''),
      health: normalizeNumber(cells[4] ? cells[4].textContent : ''),
      nextMaintenanceDays: normalizeNumber(cells[5] ? cells[5].textContent : '')
    };
  }

  function normalizeDetail(payload, summary) {
    const detail = payload && typeof payload === 'object' ? payload : {};
    return {
      id: normalizeText(detail.id || detail.deviceCode || detail.code || summary.id),
      code: normalizeText(detail.deviceCode || detail.code || detail.id || summary.code || summary.id),
      name: normalizeText(detail.deviceName || detail.name || summary.name),
      type: normalizeText(detail.category || detail.type || summary.type),
      area: normalizeText(detail.area || detail.region || detail.manufacturer || summary.area),
      model: normalizeText(detail.deviceModel || detail.model || detail.specification || ''),
      manufacturer: normalizeText(detail.manufacturer || detail.vendor || ''),
      department: normalizeText(detail.department || detail.dept || detail.useDepartment || detail.ownerDepartment || ''),
      owner: normalizeText(detail.owner || detail.keeper || detail.manager || detail.principal || ''),
      location: normalizeText(detail.location || detail.installationLocation || ''),
      status: normalizeText(detail.deviceStatus || detail.statusText || detail.status || summary.status),
      health: detail.health == null ? summary.health : normalizeNumber(detail.health),
      risk: normalizeText(detail.riskLevel || detail.risk || ''),
      nextMaintenanceDays: detail.nextMaintenanceDays == null ? summary.nextMaintenanceDays : normalizeNumber(detail.nextMaintenanceDays),
      nextMaintenanceDate: normalizeText(detail.nextMaintenanceDate || detail.nextMaintenance || ''),
      lastMaintenance: normalizeText(detail.lastMaintenanceDate || detail.lastRepair || detail.lastInspectionDate || ''),
      purchaseDate: normalizeText(detail.purchaseDate || detail.buyDate || ''),
      description: normalizeText(detail.description || detail.deviceDesc || ''),
      source: summary.source || '设备台账'
    };
  }

  function openModal() {
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
  }

  function renderLoading(summary) {
    title.textContent = summary.name || '设备详情';
    subtitle.textContent = [summary.type, summary.area, summary.source].filter(Boolean).join(' / ');
    code.textContent = summary.code || summary.id || '--';
    statusChip.textContent = pick(summary.status, '未登记');
    statusChip.className = 'chip ' + statusClass(summary.status);
    body.innerHTML = '<div class="rounded-lg border border-dashed border-slate-200 bg-slate-50 p-6 text-sm text-slate-500">正在加载设备详情...</div>';
  }

  function renderDetail(detail, extraMessage) {
    const cards = [
      ['设备编号', detail.code || detail.id],
      ['设备类型', detail.type],
      ['所属区域', detail.area],
      ['运行状态', detail.status],
      ['健康分', detail.health == null ? '--' : detail.health],
      ['风险等级', riskLabel(detail)],
      ['下次保养', detail.nextMaintenanceDate || (detail.nextMaintenanceDays == null ? '--' : String(detail.nextMaintenanceDays) + ' 天')],
      ['最近维护', detail.lastMaintenance],
      ['设备型号', detail.model],
      ['使用部门', detail.department],
      ['责任人', detail.owner],
      ['安装位置', detail.location]
    ];

    title.textContent = detail.name || '设备详情';
    subtitle.textContent = [detail.type, detail.area, detail.source].filter(Boolean).join(' / ');
    code.textContent = detail.code || detail.id || '--';
    statusChip.textContent = pick(detail.status, '未登记');
    statusChip.className = 'chip ' + statusClass(detail.status);

    body.innerHTML =
      (extraMessage
        ? '<div class="rounded-lg border border-orange-100 bg-orange-50 px-4 py-3 text-sm text-orange-700">' + escapeHtml(extraMessage) + '</div>'
        : '') +
      '<div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">' +
      cards.map(function(item) {
        return '<div class="rounded-lg border border-gray-100 bg-slate-50 p-4">' +
          '<span class="text-xs font-bold text-slate-500">' + escapeHtml(item[0]) + '</span>' +
          '<div class="mt-2 text-sm font-semibold text-slate-900">' + escapeHtml(pick(item[1], '--')) + '</div>' +
        '</div>';
      }).join('') +
      '</div>' +
      '<section class="rounded-lg border border-gray-100 bg-white p-5">' +
        '<h4 class="text-xs font-black uppercase text-slate-400">补充说明</h4>' +
        '<div class="mt-3 space-y-3 text-sm leading-6 text-slate-700">' +
          '<p><strong class="text-slate-900">厂商/站点：</strong>' + escapeHtml(pick(detail.manufacturer, '--')) + '</p>' +
          '<p><strong class="text-slate-900">采购日期：</strong>' + escapeHtml(pick(detail.purchaseDate, '--')) + '</p>' +
          '<p><strong class="text-slate-900">设备描述：</strong>' + escapeHtml(pick(detail.description, '暂无设备描述。')) + '</p>' +
        '</div>' +
      '</section>';
  }

  async function openDeviceDetail(summary) {
    renderLoading(summary);
    openModal();
    try {
      const response = await window.MaintenanceApi.getDeviceDetail(summary.id);
      const payload = response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
      renderDetail(normalizeDetail(payload, summary), '');
    } catch (error) {
      renderDetail(
        normalizeDetail({}, summary),
        error && error.message ? error.message : '设备详情加载失败，当前展示的是列表摘要信息。'
      );
    }
  }

  document.addEventListener('click', function(event) {
    const trigger = event.target.closest('#devicesTableBody [data-inspect-label]');
    if (!trigger) return;
    const row = trigger.closest('tr');
    if (!row) return;
    event.preventDefault();
    event.stopPropagation();
    openDeviceDetail(extractRowSummary(row));
  }, true);

  modal.addEventListener('click', function(event) {
    if (event.target === modal || event.target.closest('[data-device-detail-close]')) {
      closeModal();
    }
  });

  document.addEventListener('keydown', function(event) {
    if (event.key === 'Escape' && !modal.classList.contains('hidden')) {
      closeModal();
    }
  });
});
`

const adminDeviceEditScript = `
document.addEventListener('DOMContentLoaded', function() {
  const tableBody = document.getElementById('devicesTableBody');
  if (!tableBody || !window.MaintenanceApi) return;

  let activeId = '';
  let modal = document.getElementById('adminDeviceEditModal');
  if (!modal) {
    modal = document.createElement('div');
    modal.id = 'adminDeviceEditModal';
    modal.className = 'fixed inset-0 z-[70] hidden items-center justify-center bg-slate-900/40 px-4';
    modal.innerHTML = [
      '<div class="w-full max-w-3xl rounded-xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4">',
      '    <div>',
      '      <h3 class="text-base font-black text-slate-900">编辑设备</h3>',
      '      <p class="mt-1 text-xs text-slate-500">修改后将立即写入设备台账。</p>',
      '    </div>',
      '    <button type="button" data-admin-device-edit-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700">',
      '      <i class="fa-solid fa-xmark"></i>',
      '    </button>',
      '  </div>',
      '  <form id="adminDeviceEditForm" class="grid gap-3 px-5 py-4 sm:grid-cols-2">',
      '    <label class="text-xs font-bold text-blue-700">设备编号',
      '      <input name="deviceCode" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">设备名称',
      '      <input name="deviceName" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">规格型号',
      '      <input name="deviceModel" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">设备分类',
      '      <input name="category" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">所属区域',
      '      <input name="area" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">使用部门',
      '      <input name="department" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">运行状态',
      '      <select name="runningStatus" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '        <option value="运行中">运行中</option>',
      '        <option value="检修中">检修中</option>',
      '        <option value="异常">异常</option>',
      '        <option value="停用">停用</option>',
      '      </select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">最近检修',
      '      <input name="lastInspectionAt" type="date" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">下次保养',
      '      <input name="nextMaintenanceAt" type="date" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">备注',
      '      <textarea name="description" rows="4" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '  </form>',
      '  <div id="adminDeviceEditMessage" class="hidden border-t border-gray-100 px-5 py-3 text-xs font-semibold"></div>',
      '  <div class="flex items-center justify-end gap-2 border-t border-gray-100 px-5 py-4">',
      '    <button type="button" data-admin-device-edit-close class="focus-ring rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-slate-600 hover:bg-slate-50">取消</button>',
      '    <button type="submit" form="adminDeviceEditForm" class="focus-ring rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700">保存</button>',
      '  </div>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
  }

  const form = document.getElementById('adminDeviceEditForm');
  const message = document.getElementById('adminDeviceEditMessage');

  function showMessage(text, type) {
    if (!message) return;
    const styles = {
      success: 'border-green-100 bg-green-50 text-green-700',
      error: 'border-red-100 bg-red-50 text-red-700',
      info: 'border-blue-100 bg-blue-50 text-blue-700'
    };
    message.className = 'border-t px-5 py-3 text-xs font-semibold ' + (styles[type] || styles.info);
    message.textContent = text;
    message.classList.remove('hidden');
  }

  function hideMessage() {
    if (message) message.classList.add('hidden');
  }

  function openModal() {
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    hideMessage();
  }

  function extractRowSummary(row) {
    const cells = Array.from(row.children || []);
    return {
      id: cells[0] ? cells[0].textContent.trim() : '',
      code: cells[0] ? cells[0].textContent.trim() : '',
      name: cells[1] ? cells[1].textContent.trim() : '',
      type: cells[2] ? cells[2].textContent.trim() : '',
      area: cells[4] ? cells[4].textContent.trim() : '',
      status: cells[6] ? cells[6].textContent.trim() : ''
    };
  }

  function normalizeDate(value) {
    if (!value) return '';
    const text = String(value).trim();
    return text.length >= 10 ? text.slice(0, 10) : text;
  }

  function fillForm(detail, summary) {
    form.elements.deviceCode.value = detail.deviceCode || summary.code || detail.id || '';
    form.elements.deviceName.value = detail.deviceName || summary.name || '';
    form.elements.deviceModel.value = detail.deviceModel || '';
    form.elements.category.value = detail.category || summary.type || '';
    form.elements.area.value = detail.area || detail.manufacturer || summary.area || '';
    form.elements.department.value = detail.department || detail.dept || '';
    form.elements.runningStatus.value = detail.runningStatus || detail.deviceStatus || detail.status || summary.status || '运行中';
    form.elements.lastInspectionAt.value = normalizeDate(detail.lastInspectionAt || detail.lastRepair || '');
    form.elements.nextMaintenanceAt.value = normalizeDate(detail.nextMaintenanceAt || detail.nextMaintenance || '');
    form.elements.description.value = detail.description || '';
  }

  async function openEditor(summary) {
    const id = summary.id;
    if (!id) {
      showMessage('未找到设备标识。', 'error');
      openModal();
      return;
    }
    activeId = id;
    openModal();
    showMessage('正在加载设备详情...', 'info');
    try {
      const response = await window.MaintenanceApi.getDeviceDetail(id);
      const payload = response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
      fillForm(payload || {}, summary);
      hideMessage();
    } catch (error) {
      fillForm({}, summary);
      showMessage(error && error.message ? error.message : '加载设备详情失败。', 'error');
    }
  }

  function ensureEditButtons() {
    Array.from(tableBody.querySelectorAll('tr')).forEach(function(row) {
      const actionCell = row.lastElementChild;
      if (!actionCell || actionCell.querySelector('[data-device-edit]')) return;
      const button = document.createElement('button');
      button.type = 'button';
      button.dataset.deviceEdit = 'true';
      button.className = 'ml-2 focus-ring rounded-md border border-blue-200 bg-blue-50 px-3 py-1 text-xs font-bold text-blue-600 hover:bg-blue-100';
      button.textContent = '编辑';
      actionCell.appendChild(button);
    });
  }

  tableBody.addEventListener('click', function(event) {
    const button = event.target.closest('[data-device-edit]');
    if (!button) return;
    event.preventDefault();
    event.stopPropagation();
    const row = button.closest('tr');
    if (!row) return;
    openEditor(extractRowSummary(row));
  }, true);

  modal.addEventListener('click', function(event) {
    if (event.target === modal || event.target.closest('[data-admin-device-edit-close]')) {
      closeModal();
    }
  });

  document.addEventListener('keydown', function(event) {
    if (event.key === 'Escape' && !modal.classList.contains('hidden')) {
      closeModal();
    }
  });

  form.addEventListener('submit', async function(event) {
    event.preventDefault();
    if (!activeId) return;
    const payload = Object.fromEntries(new FormData(form).entries());
    const normalized = {
      deviceCode: payload.deviceCode,
      deviceName: payload.deviceName,
      deviceModel: payload.deviceModel,
      category: payload.category,
      area: payload.area,
      department: payload.department,
      runningStatus: payload.runningStatus,
      status: payload.runningStatus,
      lastInspectionAt: payload.lastInspectionAt,
      nextMaintenanceAt: payload.nextMaintenanceAt,
      description: payload.description
    };
    try {
      await window.MaintenanceApi.updateDevice(activeId, normalized);
      showMessage('设备已保存，正在刷新列表。', 'success');
      const refreshBtn = document.getElementById('refreshBtn');
      if (refreshBtn) refreshBtn.click();
      window.setTimeout(closeModal, 400);
    } catch (error) {
      showMessage(error && error.message ? error.message : '保存失败。', 'error');
    }
  });

  ensureEditButtons();
  new MutationObserver(ensureEditButtons).observe(tableBody, { childList: true, subtree: true });
});
`;

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "admin-knowledge-local-upload.js", source: legacy_admin_knowledge_local_upload_js },
  { name: "admin-device-edit.js", source: adminDeviceEditScript },
  { name: "AdminCompleteView-inline-3.js", source: "function resolveAdminUserName() {\n      const raw = localStorage.getItem('username') || '';\n      if (!raw || raw === 'admin') return '系统管理员';\n      return raw;\n    }\n    document.addEventListener('DOMContentLoaded', function() {\n      document.querySelectorAll('[data-current-admin-name]').forEach(function(node) {\n        node.textContent = resolveAdminUserName();\n      });\n    });\n    tailwind.config = {\n      theme: {\r\n        extend: {\r\n          colors: {\r\n            primary: '#16428c',\r\n            adminBlue: '#5b8cff',\r\n            bgGray: '#f0f2f5'\r\n          }\r\n        }\r\n      }\r\n    };" },
  { name: "AdminCompleteView-inline-4.js", source: "const state = {\r\n      activeView: 'overview',\r\n      audits: [],\r\n      workOrders: [],\r\n      devices: [],\r\n      knowledgeItems: [],\r\n      libraries: [],\r\n      users: [],\r\n      logs: []\r\n    };\r\n    const selectedAuditIds = new Set();\r\n    let auditBatchBusy = false;\r\n    let deleteConfirmResolve = null;\r\n    let activeOrderDetail = null;\r\n    let activeAuditDetail = null;\r\n\r\n    const SLA_HOURS = { '紧急': 4, '高': 12, '中': 36, '低': 72 };\r\n\r\n    function byId(id) {\r\n      return document.getElementById(id);\r\n    }\r\n\r\n    function escapeHtml(value) {\r\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n        '&': '&amp;',\r\n        '<': '&lt;',\r\n        '>': '&gt;',\r\n        '\"': '&quot;',\r\n        \"'\": '&#39;'\r\n      }[char]));\r\n    }\r\n\r\n    function nowText() {\r\n      return new Date().toLocaleString('zh-CN', { hour12: false });\r\n    }\r\n\r\n    function parseDateTime(value) {\r\n      if (!value) return null;\r\n      const normalized = String(value).trim().replace(' ', 'T');\r\n      const withSeconds = normalized.length === 16 ? `${normalized}:00` : normalized;\r\n      return new Date(`${withSeconds}+08:00`);\r\n    }\r\n\r\n    function hoursBetween(start, end) {\r\n      const startDate = parseDateTime(start);\r\n      const endDate = end ? parseDateTime(end) : new Date();\r\n      if (!startDate || Number.isNaN(startDate.getTime()) || Number.isNaN(endDate.getTime())) return 0;\r\n      return Math.max(0, (endDate.getTime() - startDate.getTime()) / 36e5);\r\n    }\r\n\r\n    function formatHours(hours) {\r\n      if (hours >= 24) return `${(hours / 24).toFixed(1)} 天`;\r\n      return `${hours.toFixed(1)} 小时`;\r\n    }\r\n\r\n    function orderSlaInfo(order) {\r\n      const limit = SLA_HOURS[order.priority] || 48;\r\n      const elapsed = order.closedAt ? Number(order.hours || hoursBetween(order.submittedAt, order.closedAt)) : hoursBetween(order.submittedAt);\r\n      if (order.status === '已关闭') {\r\n        return {\r\n          label: elapsed > limit ? '超时闭环' : '按时闭环',\r\n          chip: elapsed > limit ? 'chip-orange' : 'chip-green',\r\n          detail: `${formatHours(elapsed)} / ${limit} 小时`,\r\n          overdue: false,\r\n          risk: false,\r\n          elapsed,\r\n          limit\r\n        };\r\n      }\r\n      const remaining = limit - elapsed;\r\n      if (remaining < 0) {\r\n        return {\r\n          label: '已超时',\r\n          chip: 'chip-red',\r\n          detail: `超出 ${formatHours(Math.abs(remaining))}`,\r\n          overdue: true,\r\n          risk: true,\r\n          elapsed,\r\n          limit\r\n        };\r\n      }\r\n      if (remaining <= Math.max(2, limit * 0.2)) {\r\n        return {\r\n          label: '临近超时',\r\n          chip: 'chip-orange',\r\n          detail: `剩余 ${formatHours(remaining)}`,\r\n          overdue: false,\r\n          risk: true,\r\n          elapsed,\r\n          limit\r\n        };\r\n      }\r\n      return {\r\n        label: '响应正常',\r\n        chip: 'chip-blue',\r\n        detail: `剩余 ${formatHours(remaining)}`,\r\n        overdue: false,\r\n        risk: false,\r\n        elapsed,\r\n        limit\r\n      };\r\n    }\r\n\r\n    function priorityRank(value) {\r\n      return { '紧急': 4, '高': 3, '中': 2, '低': 1 }[value] || 0;\r\n    }\r\n\r\n    function normalizeRisk(value) {\r\n      const map = { high: '高', medium: '中', low: '低', 高: '高', 中: '中', 低: '低' };\r\n      return map[value] || value || '中';\r\n    }\r\n\r\n    function statusChip(status) {\r\n      if (['待审核', '待处理', '紧急', '异常'].includes(status)) return 'chip-orange';\r\n      if (['已通过', '已关闭', '运行中', '启用'].includes(status)) return 'chip-green';\r\n      if (['已驳回', '停用'].includes(status)) return 'chip-red';\r\n      if (['处理中', '检修中', '管理员'].includes(status)) return 'chip-blue';\r\n      return 'chip-gray';\r\n    }\r\n\r\n    function matchesSlaFilter(filter, sla) {\r\n      if (!filter) return true;\r\n      if (filter === 'risk') return sla.risk;\r\n      if (filter === 'overdue') return sla.overdue;\r\n      if (filter === 'near') return sla.risk && !sla.overdue;\r\n      if (filter === 'normal') return !sla.risk && sla.label !== '按时闭环' && sla.label !== '超时闭环';\r\n      return true;\r\n    }\r\n\r\n    function deviceForOrder(order) {\r\n      const orderName = String(order.device || '');\r\n      return state.devices.find(device => {\r\n        const deviceName = String(device.name || '');\r\n        const deviceId = String(device.id || '');\r\n        return (deviceId && orderName.includes(deviceId))\r\n          || (deviceName && orderName.includes(deviceName))\r\n          || (deviceName && deviceName.includes(orderName));\r\n      });\r\n    }\r\n\r\n    function orderArea(order) {\r\n      const device = deviceForOrder(order);\r\n      return device && device.area ? device.area : '未登记区域';\r\n    }\r\n\r\n    function showFeedback(message, type = 'info') {\r\n      const el = byId('feedback');\r\n      const styles = {\r\n        info: 'border-blue-200 bg-blue-50 text-blue-700',\r\n        success: 'border-green-200 bg-green-50 text-green-700',\r\n        warn: 'border-orange-200 bg-orange-50 text-orange-700',\r\n        error: 'border-red-200 bg-red-50 text-red-700'\r\n      };\r\n      el.className = `rounded-lg border px-4 py-3 text-sm font-semibold ${styles[type] || styles.info}`;\r\n      el.textContent = message;\r\n      el.classList.remove('hidden');\r\n      clearTimeout(showFeedback.timer);\r\n      showFeedback.timer = setTimeout(() => el.classList.add('hidden'), 2600);\r\n    }\r\n\r\n    async function adminRequest(method, path, data) {\r\n      const response = await window.MaintenanceApi.requestEndpoint(\r\n        { method, path: `/api${path}` },\r\n        { method, data, strict: true }\r\n      );\r\n      return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;\r\n    }\r\n\r\n    async function addLog(action, detail) {\r\n      try {\r\n        const row = await adminRequest('POST', '/admin/logs', { action, detail });\r\n        state.logs.unshift(normalizeLog(row));\r\n        state.logs = state.logs.slice(0, 100);\r\n        renderLogs();\r\n      } catch (error) {\r\n        console.warn('[admin] 日志写入失败:', error);\r\n      }\r\n    }\r\n\r\n    function normalizeDevice(item) {\r\n      return {\r\n        id: String(item.id || item.deviceCode || ''),\r\n        code: item.deviceCode || item.code || '',\r\n        name: item.name || item.deviceName || item.id || '未命名设备',\r\n        type: item.type || item.category || '未分类设备',\r\n        status: Number(item.status) === 0 ? '停用' : (item.deviceStatus || item.statusText || '运行中'),\r\n        area: item.area || item.region || item.manufacturer || '未登记区域',\r\n        health: item.health == null ? null : Number(item.health),\r\n        nextMaintenanceDays: item.nextMaintenanceDays == null ? null : Number(item.nextMaintenanceDays),\r\n        source: '设备台账'\r\n      };\r\n    }\r\n\r\n    function normalizeAudit(item) {\r\n      return {\r\n        id: String(item.id || ''),\r\n        title: item.title || '待审核知识',\r\n        device: item.device || item.relatedDevice || '未关联设备',\r\n        aiOriginal: '',\r\n        process: item.process || '',\r\n        manualCorrection: item.manualCorrection || item.summary || '',\r\n        submitter: item.submitter || '现场人员',\r\n        submitTime: item.submitTime || item.time || item.createdAt || '',\r\n        status: item.status || '待审核',\r\n        relatedOrder: item.relatedOrder || item.orderId || '',\r\n        source: item.source || '知识'\r\n      };\r\n    }\r\n\r\n    function normalizeOrder(item) {\r\n      const progressByStatus = { '待处理': 20, '处理中': 55, '待确认': 85, '已关闭': 100 };\r\n      return {\r\n        id: String(item.code || item.id || ''),\r\n        databaseId: item.id,\r\n        title: item.title || '未命名工单',\r\n        device: item.deviceName || item.device || '未关联设备',\r\n        fault: item.problemDesc || item.faultPhenomenon || item.title || '未填写故障描述',\r\n        record: item.record || '',\r\n        priority: item.priority || '中',\r\n        status: item.status || '待处理',\r\n        team: item.team || item.contact || '未分配',\r\n        progress: item.progress == null ? (progressByStatus[item.status] || 0) : Number(item.progress),\r\n        submittedAt: item.submitTime || item.submittedAt || item.createdAt || '',\r\n        closedAt: item.finishTime || item.closedAt || ''\r\n      };\r\n    }\r\n\r\n    function parseMetadata(value) {\r\n      if (!value) return {};\r\n      if (typeof value === 'object') return value;\r\n      try {\r\n        return JSON.parse(value);\r\n      } catch {\r\n        return {};\r\n      }\r\n    }\r\n\r\n    function knowledgeTypeLabel(value) {\r\n      const normalized = String(value || '').trim().toUpperCase();\r\n      const map = {\r\n        TEXT: '文本',\r\n        CASE: '案例',\r\n        SOP: '规程',\r\n        FAQ: '问答',\r\n        FAULT: '故障',\r\n        DEVICE: '设备',\r\n        SAFETY: '安全',\r\n        DOCUMENT: '文档',\r\n        UPLOAD: '文档'\r\n      };\r\n      return map[normalized] || String(value || '文本');\r\n    }\r\n\r\n    function normalizeKnowledge(item) {\r\n      const sourceType = item.sourceType || item.type || 'TEXT';\r\n      const libraryMatch = /^LIBRARY:(.+)$/.exec(sourceType);\r\n      const metadata = parseMetadata(item.metadata || item.metadataJson);\r\n      return {\r\n        id: String(item.id || ''),\r\n        businessId: item.knowledgeCode || item.businessId || metadata.knowledgeCode || '',\r\n        title: item.title || '未命名知识',\r\n        category: knowledgeTypeLabel(metadata.knowledgeType || item.knowledgeType || sourceType),\r\n        type: item.fileType || item.type || sourceType,\r\n        source: sourceType,\r\n        status: item.reviewStatus || item.status || '',\r\n        risk: '',\r\n        keywords: Array.isArray(metadata.keywords) ? metadata.keywords : [],\r\n        libraryId: libraryMatch ? libraryMatch[1] : ''\r\n      };\r\n    }\r\n\r\n    function normalizeLibrary(item) {\r\n      return {\r\n        id: String(item.id || ''),\r\n        name: item.name || '未命名知识库',\r\n        description: item.description || item.desc || '',\r\n        category: knowledgeTypeLabel(item.knowledgeType || item.category),\r\n        codePrefix: item.codePrefix || '',\r\n        count: Number(item.itemCount || item.count || 0)\r\n      };\r\n    }\r\n\r\n    function normalizeUser(item) {\r\n      return {\r\n        id: String(item.id || ''),\r\n        name: item.name || item.username || '未命名用户',\r\n        department: item.department || '-',\r\n        role: item.role || '普通用户',\r\n        scope: item.scope || '-',\r\n        status: item.status || '停用'\r\n      };\r\n    }\r\n\r\n    function normalizeLog(item) {\r\n      return {\r\n        id: String(item.id || ''),\r\n        action: item.action || '系统操作',\r\n        detail: item.detail || '',\r\n        time: item.time || item.createdAt || ''\r\n      };\r\n    }\r\n\r\n    async function loadData() {\r\n      const [audits, workOrders, devices, knowledgeItems, libraries, users, logs] = await Promise.all([\r\n        adminRequest('GET', '/experiences'),\r\n        adminRequest('GET', '/work-orders'),\r\n        adminRequest('GET', '/devices'),\r\n        adminRequest('GET', '/knowledge/documents'),\r\n        adminRequest('GET', '/knowledge/libraries'),\r\n        adminRequest('GET', '/users'),\r\n        adminRequest('GET', '/admin/logs')\r\n      ]);\r\n      state.audits = (Array.isArray(audits) ? audits : []).map(normalizeAudit);\r\n      const availableAuditIds = new Set(state.audits.map(item => String(item.id)));\r\n      Array.from(selectedAuditIds).forEach(id => {\r\n        if (!availableAuditIds.has(id)) selectedAuditIds.delete(id);\r\n      });\r\n      state.workOrders = (Array.isArray(workOrders) ? workOrders : []).map(normalizeOrder);\r\n      state.devices = (Array.isArray(devices) ? devices : []).map(normalizeDevice);\r\n      state.knowledgeItems = (Array.isArray(knowledgeItems) ? knowledgeItems : []).map(normalizeKnowledge);\r\n      state.libraries = (Array.isArray(libraries) ? libraries : []).map(normalizeLibrary);\r\n      state.users = (Array.isArray(users) ? users : []).map(normalizeUser);\r\n      state.logs = (Array.isArray(logs) ? logs : []).map(normalizeLog);\r\n      updateCounters();\r\n    }\r\n\r\n    function updateCounters() {\r\n      const pending = state.audits.filter(item => item.status === '待审核').length;\r\n      const openOrders = state.workOrders.filter(item => item.status !== '已关闭').length;\r\n      const closedOrders = state.workOrders.filter(item => item.status === '已关闭' || item.closedAt).length;\r\n      const closureRate = state.workOrders.length ? Math.round((closedOrders / state.workOrders.length) * 100) : 0;\r\n      const slaRiskOrders = state.workOrders.filter(item => item.status !== '已关闭' && orderSlaInfo(item).risk).length;\r\n      const abnormal = state.devices.filter(item => item.status === '异常' || Number(item.health) < 70).length;\r\n      byId('navAuditBadge').textContent = pending;\r\n      byId('countAudit').textContent = pending;\r\n      byId('countOrders').textContent = state.workOrders.length;\r\n      byId('countKnowledge').textContent = state.knowledgeItems.length;\r\n      byId('countDevices').textContent = state.devices.length;\r\n      byId('countUsers').textContent = state.users.length;\r\n      byId('countLogs').textContent = state.logs.length;\r\n      byId('countOverview').textContent = `${pending + openOrders} 项`;\r\n      byId('quickPending').textContent = pending;\r\n      byId('quickOpenOrders').textContent = openOrders;\r\n      byId('quickOverdue').textContent = slaRiskOrders;\r\n      byId('quickAbnormal').textContent = abnormal;\r\n      byId('metricPending').textContent = pending;\r\n      byId('metricOpenOrders').textContent = openOrders;\r\n      byId('metricOverdueOrders').textContent = slaRiskOrders;\r\n      byId('metricKnowledge').textContent = state.knowledgeItems.length;\r\n      byId('metricAbnormal').textContent = abnormal;\r\n      byId('metricClosureRate').textContent = closureRate;\r\n    }\r\n\r\n    function emptyRow(colspan, text) {\r\n      return `<tr><td colspan=\"${colspan}\" class=\"text-center text-slate-400 py-8\">${escapeHtml(text)}</td></tr>`;\r\n    }\r\n\r\n    function renderOverview() {\r\n      const pendingAudits = state.audits.filter(item => item.status === '待审核').slice(0, 4);\r\n      const openOrders = state.workOrders.filter(item => item.status !== '已关闭').slice(0, 4);\r\n      const pendingCount = state.audits.filter(item => item.status === '待审核').length;\r\n      const openOrderCount = state.workOrders.filter(item => item.status !== '已关闭').length;\r\n      const abnormalCount = state.devices.filter(item => item.status === '异常' || Number(item.health) < 70).length;\r\n      const openSlaRows = state.workOrders\r\n        .filter(item => item.status !== '已关闭')\r\n        .map(item => ({ ...item, sla: orderSlaInfo(item) }));\r\n      const overdueOrders = openSlaRows.filter(item => item.sla.overdue);\r\n      const slaRiskOrders = openSlaRows.filter(item => item.sla.risk);\r\n      const nearSlaOrders = slaRiskOrders.filter(item => !item.sla.overdue);\r\n      const closedOrders = state.workOrders.filter(item => item.status === '已关闭');\r\n      const closureRate = state.workOrders.length ? Math.round((closedOrders.length / state.workOrders.length) * 100) : 0;\r\n      const avgClosedHours = closedOrders.length ? (closedOrders.reduce((sum, item) => sum + Number(item.hours || 0), 0) / closedOrders.length).toFixed(1) : '0.0';\r\n      const avgHealth = state.devices.length ? Math.round(state.devices.reduce((sum, item) => sum + Number(item.health || 0), 0) / state.devices.length) : 0;\r\n      const pulse = [\r\n        {\r\n          label: '经验审核节奏',\r\n          status: pendingCount ? `${pendingCount} 条待处理` : '已清空',\r\n          desc: pendingCount ? '优先审核可复用的现场经验，减少知识沉淀延迟。' : '当前没有待审核经验，可以关注知识分类质量。',\r\n          chip: pendingCount ? 'chip-orange' : 'chip-green',\r\n          icon: 'fa-clipboard-check',\r\n          view: 'audit'\r\n        },\r\n        {\r\n          label: '工单闭环压力',\r\n          status: overdueOrders.length ? `${overdueOrders.length} 单超时` : (slaRiskOrders.length ? `${slaRiskOrders.length} 单SLA风险` : `${openOrderCount} 单打开`),\r\n          desc: overdueOrders.length ? '先处理已超出 SLA 的高优先级工单，再看待确认项。' : (slaRiskOrders.length ? '优先处理临近 SLA 的紧急和高优先级工单。' : '跟踪处理中与待确认工单，避免现场处理停滞。'),\r\n          chip: overdueOrders.length ? 'chip-red' : (slaRiskOrders.length ? 'chip-orange' : (openOrderCount ? 'chip-blue' : 'chip-green')),\r\n          icon: 'fa-list-check',\r\n          view: 'orders'\r\n        },\r\n        {\r\n          label: '设备健康风险',\r\n          status: abnormalCount ? `${abnormalCount} 台异常` : '状态稳定',\r\n          desc: abnormalCount ? '建议先看健康分低于 70 的设备和异常区域。' : '设备健康状态正常，按计划巡检即可。',\r\n          chip: abnormalCount ? 'chip-red' : 'chip-green',\r\n          icon: 'fa-heart-pulse',\r\n          view: 'devices'\r\n        }\r\n      ];\r\n      byId('overviewPulse').innerHTML = pulse.map(item => `\r\n        <button type=\"button\" class=\"rounded-xl border border-gray-100 bg-white p-4 text-left shadow-sm hover:border-blue-200 hover:bg-blue-50/40 transition\" data-jump=\"${item.view}\">\r\n          <div class=\"flex items-center justify-between gap-3\">\r\n            <span class=\"chip ${item.chip}\">${escapeHtml(item.status)}</span>\r\n            <i class=\"fa-solid ${item.icon} text-blue-500\"></i>\r\n          </div>\r\n          <div class=\"mt-3 font-black text-slate-900\">${escapeHtml(item.label)}</div>\r\n          <p class=\"mt-1 text-sm leading-6 text-slate-500\">${escapeHtml(item.desc)}</p>\r\n        </button>\r\n      `).join('');\r\n\r\n      const priorityRows = openSlaRows\r\n        .sort((a, b) => Number(b.sla.overdue) - Number(a.sla.overdue)\r\n          || Number(b.sla.risk) - Number(a.sla.risk)\r\n          || priorityRank(b.priority) - priorityRank(a.priority)\r\n          || Number(a.progress || 0) - Number(b.progress || 0))\r\n        .slice(0, 4);\r\n      byId('priorityQueueBasis').textContent = `${slaRiskOrders.length} 单风险 / ${openOrderCount} 打开`;\r\n      byId('priorityQueueList').innerHTML = priorityRows.length ? priorityRows.map(item => `\r\n            <button type=\"button\" data-order-detail=\"${escapeHtml(item.databaseId || item.id)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\r\n          <div class=\"flex items-center justify-between gap-3\">\r\n            <span class=\"chip ${statusChip(item.priority)}\">${escapeHtml(item.priority)}</span>\r\n            <span class=\"chip ${item.sla.chip}\">${escapeHtml(item.sla.label)}</span>\r\n          </div>\r\n          <div class=\"mt-2 font-black text-slate-900\">${escapeHtml(item.device)}</div>\r\n          <p class=\"mt-1 line-clamp-2 text-xs leading-5 text-slate-500\">${escapeHtml(item.fault)}</p>\r\n          <div class=\"mt-3 flex items-center justify-between text-xs text-slate-500\">\r\n            <span>${escapeHtml(item.team)}</span>\r\n            <span>${escapeHtml(item.sla.detail)}</span>\r\n          </div>\r\n        </button>\r\n      `).join('') : '<div class=\"rounded-lg border border-gray-100 bg-slate-50 p-5 text-sm text-slate-500\">当前没有未关闭工单。</div>';\r\n\r\n      const dataQuality = [\r\n        { label: '统计时间', value: nowText(), note: '数据库实时加载口径' },\r\n        { label: 'SLA风险', value: `${slaRiskOrders.length} 单`, note: `超时 ${overdueOrders.length} 单，临近 ${nearSlaOrders.length} 单` },\r\n        { label: '闭环质量', value: `${closureRate}%`, note: `${closedOrders.length}/${state.workOrders.length} 单已关闭，均值 ${avgClosedHours} 小时` },\r\n        { label: '设备健康', value: `${avgHealth} 分`, note: `${abnormalCount} 台异常或健康分低于 70` },\r\n        { label: '知识覆盖', value: `${state.knowledgeItems.length} 条`, note: `${state.libraries.length} 个知识库目录` }\r\n      ];\r\n      byId('dataQualityPanel').innerHTML = dataQuality.map(item => `\r\n        <div class=\"rounded-lg border border-gray-100 bg-slate-50 p-3\">\r\n          <div class=\"flex items-center justify-between gap-3\">\r\n            <span class=\"text-xs font-bold text-slate-500\">${escapeHtml(item.label)}</span>\r\n            <strong class=\"text-sm text-slate-900\">${escapeHtml(item.value)}</strong>\r\n          </div>\r\n          <p class=\"mt-1 text-xs leading-5 text-slate-500\">${escapeHtml(item.note)}</p>\r\n        </div>\r\n      `).join('');\r\n\r\n      const teamRows = Array.from(openSlaRows.reduce((map, item) => {\r\n        const row = map.get(item.team) || { name: item.team, open: 0, risk: 0, overdue: 0, progress: 0 };\r\n        row.open += 1;\r\n        row.risk += item.sla.risk ? 1 : 0;\r\n        row.overdue += item.sla.overdue ? 1 : 0;\r\n        row.progress += Number(item.progress || 0);\r\n        map.set(item.team, row);\r\n        return map;\r\n      }, new Map()).values())\r\n        .map(item => ({\r\n          ...item,\r\n          avgProgress: item.open ? Math.round(item.progress / item.open) : 0\r\n        }))\r\n        .sort((a, b) => b.overdue - a.overdue || b.risk - a.risk || b.open - a.open || a.avgProgress - b.avgProgress);\r\n      byId('teamLoadBasis').textContent = teamRows.length ? `${teamRows.length} 个班组` : '暂无负载';\r\n      byId('teamLoadPanel').innerHTML = teamRows.length ? teamRows.map(item => {\r\n        const loadWidth = Math.max(6, Math.min(100, item.avgProgress));\r\n        const chip = item.overdue ? 'chip-red' : (item.risk ? 'chip-orange' : 'chip-blue');\r\n        const label = item.overdue ? `${item.overdue} 单超时` : (item.risk ? `${item.risk} 单风险` : `${item.open} 单打开`);\r\n        return `\r\n          <button type=\"button\" data-jump=\"orders\" data-order-clear-filter=\"true\" data-order-team-filter=\"${escapeHtml(item.name)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\r\n            <div class=\"flex items-center justify-between gap-3\">\r\n              <div class=\"font-black text-slate-900\">${escapeHtml(item.name)}</div>\r\n              <span class=\"chip ${chip}\">${escapeHtml(label)}</span>\r\n            </div>\r\n            <div class=\"mt-3 flex items-center gap-3\">\r\n              <div class=\"h-2 flex-1 overflow-hidden rounded-full bg-white border border-gray-100\">\r\n                <div class=\"h-full rounded-full bg-blue-600\" style=\"width:${loadWidth}%\"></div>\r\n              </div>\r\n              <span class=\"text-xs font-bold text-slate-500\">${escapeHtml(item.avgProgress)}%</span>\r\n            </div>\r\n            <p class=\"mt-2 text-xs text-slate-500\">${escapeHtml(item.open)} 单未闭环，平均进度 ${escapeHtml(item.avgProgress)}%</p>\r\n          </button>\r\n        `;\r\n      }).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">当前没有未闭环工单。</div>';\r\n\r\n      const hotspotMap = new Map();\r\n      const ensureHotspot = area => {\r\n        const key = area || '未登记区域';\r\n        if (!hotspotMap.has(key)) hotspotMap.set(key, { area: key, devices: 0, open: 0, risk: 0, overdue: 0, healthSum: 0, healthCount: 0 });\r\n        return hotspotMap.get(key);\r\n      };\r\n      state.devices.forEach(device => {\r\n        const row = ensureHotspot(device.area || '未登记区域');\r\n        row.healthSum += Number(device.health || 0);\r\n        row.healthCount += 1;\r\n        if (device.status === '异常' || Number(device.health) < 70) row.devices += 1;\r\n      });\r\n      openSlaRows.forEach(order => {\r\n        const row = ensureHotspot(orderArea(order));\r\n        row.open += 1;\r\n        row.risk += order.sla.risk ? 1 : 0;\r\n        row.overdue += order.sla.overdue ? 1 : 0;\r\n      });\r\n      const hotspotRows = Array.from(hotspotMap.values())\r\n        .map(item => ({\r\n          ...item,\r\n          avgHealth: item.healthCount ? Math.round(item.healthSum / item.healthCount) : 0,\r\n          score: item.overdue * 4 + item.risk * 3 + item.devices * 2 + item.open\r\n        }))\r\n        .filter(item => item.score > 0)\r\n        .sort((a, b) => b.score - a.score || a.avgHealth - b.avgHealth)\r\n        .slice(0, 5);\r\n      byId('riskHotspotBasis').textContent = hotspotRows.length ? `${hotspotRows.length} 个区域` : '暂无风险';\r\n      byId('riskHotspotPanel').innerHTML = hotspotRows.length ? hotspotRows.map(item => {\r\n        const chip = item.overdue ? 'chip-red' : (item.risk || item.devices ? 'chip-orange' : 'chip-blue');\r\n        const label = item.overdue ? `${item.overdue} 单超时` : (item.risk ? `${item.risk} 单SLA风险` : `${item.devices} 台异常`);\r\n        const healthWidth = Math.max(6, Math.min(100, item.avgHealth || 0));\r\n        return `\r\n          <button type=\"button\" data-jump=\"devices\" data-device-keyword=\"${escapeHtml(item.area)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\r\n            <div class=\"flex items-center justify-between gap-3\">\r\n              <div class=\"font-black text-slate-900\">${escapeHtml(item.area)}</div>\r\n              <span class=\"chip ${chip}\">${escapeHtml(label)}</span>\r\n            </div>\r\n            <div class=\"mt-2 grid grid-cols-3 gap-2 text-xs text-slate-500\">\r\n              <span>打开 ${escapeHtml(item.open)} 单</span>\r\n              <span>异常 ${escapeHtml(item.devices)} 台</span>\r\n              <span>健康 ${escapeHtml(item.avgHealth || '-')} 分</span>\r\n            </div>\r\n            <div class=\"mt-3 h-2 overflow-hidden rounded-full bg-white border border-gray-100\">\r\n              <div class=\"h-full rounded-full ${item.avgHealth < 70 ? 'bg-red-500' : 'bg-blue-600'}\" style=\"width:${healthWidth}%\"></div>\r\n            </div>\r\n          </button>\r\n        `;\r\n      }).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">当前没有区域级风险。</div>';\r\n\r\n      const items = pendingAudits.map(item => ({\r\n        type: '经验审核',\r\n        chip: 'chip-orange',\r\n        action: '立即审核',\r\n        title: item.title,\r\n        desc: `${item.submitter} 提交，关联 ${item.relatedOrder || '知识库'}`,\r\n        view: 'audit'\r\n      })).concat(openOrders.map(item => ({\r\n        type: '工单监管',\r\n        chip: 'chip-blue',\r\n        action: '查看工单',\r\n        title: `${item.device}：${item.fault}`,\r\n        desc: `${item.team}，进度 ${item.progress || 0}%`,\r\n        view: 'orders'\r\n      })));\r\n      byId('overviewTodoList').innerHTML = items.length ? items.map(item => `\r\n        <button class=\"w-full text-left rounded-lg border border-gray-100 bg-slate-50 hover:bg-blue-50 hover:border-blue-200 p-3 transition\" data-jump=\"${item.view}\">\r\n          <div class=\"flex items-center justify-between gap-3\">\r\n            <span class=\"chip ${item.chip}\">${escapeHtml(item.type)}</span>\r\n            <span class=\"text-xs font-bold text-blue-600\">${escapeHtml(item.action)} <i class=\"fa-solid fa-angle-right ml-1\"></i></span>\r\n          </div>\r\n          <div class=\"mt-2 font-bold text-slate-900\">${escapeHtml(item.title)}</div>\r\n          <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.desc)}</div>\r\n        </button>\r\n      `).join('') : '<div class=\"rounded-lg border border-gray-100 bg-slate-50 p-5 text-sm text-slate-500\">暂无待处理事项，当前治理状态稳定。</div>';\r\n\r\n      const pendingKnowledgeCount = state.knowledgeItems.filter(item => ['PENDING', '待审核'].includes(item.status)).length;\r\n      const advice = [\r\n        abnormalCount ? `有 ${abnormalCount} 台设备处于异常或低健康分，建议优先复核设备台账。` : '设备健康状态正常，保持周期保养节奏。',\r\n        pendingKnowledgeCount ? `有 ${pendingKnowledgeCount} 条知识等待审核，建议检查分类与内容质量。` : '暂无待审核知识条目，可继续沉淀现场经验。',\r\n        state.audits.some(item => item.status === '待审核') ? '存在待审核经验，审核通过后可进入 AI 知识库复用。' : '经验审核已清空，可以关注工单闭环质量。'\r\n      ];\r\n      byId('overviewAdvice').innerHTML = advice.map((text, index) => `\r\n        <div class=\"flex gap-3 rounded-lg bg-slate-50 border border-gray-100 p-3\">\r\n          <span class=\"w-6 h-6 rounded-full bg-blue-100 text-blue-600 flex items-center justify-center text-xs font-black shrink-0\">${index + 1}</span>\r\n          <p class=\"text-sm text-slate-600 leading-6\">${escapeHtml(text)}</p>\r\n        </div>\r\n      `).join('');\r\n    }\r\n\r\n    function filteredAudits() {\r\n      const status = byId('auditStatusFilter').value;\r\n      const source = byId('auditSourceFilter').value;\r\n      const keyword = byId('auditKeyword').value.trim().toLowerCase();\r\n      return state.audits.filter(item => {\r\n        const text = `${item.title} ${item.device} ${item.submitter} ${item.relatedOrder} ${item.process} ${item.manualCorrection}`.toLowerCase();\r\n        return (!status || item.status === status)\r\n          && (!source || item.source === source)\r\n          && (!keyword || text.includes(keyword));\r\n      });\r\n    }\r\n\r\n            function renderAudits() {\r\n      const rows = filteredAudits();\r\n      byId('auditTableBody').innerHTML = rows.length ? rows.map(item => `\r\n        <tr>\r\n          <td><input type=\"checkbox\" data-audit-select=\"${escapeHtml(item.id)}\" class=\"h-4 w-4 rounded border-blue-300 text-blue-600\" ${selectedAuditIds.has(String(item.id)) ? 'checked' : ''}></td>\r\n          <td>\r\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.title)}</div>\r\n            <div class=\"mt-1 text-xs text-slate-500 max-w-xl leading-5\">${escapeHtml(item.process || item.manualCorrection || item.aiOriginal || '??????')}</div>\r\n          </td>\r\n          <td>\r\n            <div class=\"font-bold text-blue-600\">${escapeHtml(item.relatedOrder || '-')}</div>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.device)}</div>\r\n          </td>\r\n          <td>${escapeHtml(item.submitter)}</td>\r\n          <td>${escapeHtml(item.submitTime)}</td>\r\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\r\n          <td class=\"text-right whitespace-nowrap\">\r\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-detail=\"${escapeHtml(item.id)}\">??</button>\r\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-action=\"approve\" data-id=\"${escapeHtml(item.id)}\">??</button>\r\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-action=\"reject\" data-id=\"${escapeHtml(item.id)}\">??</button>\r\n            <button class=\"focus-ring btn-danger rounded-lg px-3 py-1.5 text-xs font-bold\" data-audit-delete=\"${escapeHtml(item.id)}\">??</button>\r\n          </td>\r\n        </tr>\r\n      `).join('') : emptyRow(7, '???????????');\r\n      updateAuditSelectionState(rows);\r\n    }\r\n\r\n    function closeAuditDetail() {\r\n      byId('auditDetailModal').classList.add('hidden');\r\n      byId('auditDetailModal').classList.remove('flex');\r\n      activeAuditDetail = null;\r\n    }\r\n\r\n    function openAuditDetail(id) {\r\n      const audit = state.audits.find(item => String(item.id) === String(id));\r\n      if (!audit) {\r\n        showFeedback('?????????????????', 'warn');\r\n        return;\r\n      }\r\n      activeAuditDetail = audit;\r\n      byId('auditDetailCode').textContent = audit.relatedOrder || audit.id;\r\n      byId('auditDetailTitle').textContent = audit.title || '????';\r\n      byId('auditDetailSubtitle').textContent = audit.submitTime || audit.source || '??????';\r\n      byId('auditDetailStatusChip').textContent = audit.status || '???';\r\n      byId('auditDetailStatusChip').className = `chip ${statusChip(audit.status)}`;\r\n      byId('auditDetailDevice').textContent = audit.device || '?????';\r\n      byId('auditDetailOrder').textContent = audit.relatedOrder || '-';\r\n      byId('auditDetailSubmitter').textContent = audit.submitter || '-';\r\n      byId('auditDetailSubmitTime').textContent = audit.submitTime || '-';\r\n      byId('auditDetailAiCause').textContent = audit.aiOriginal || audit.process || '?? AI ??';\r\n      byId('auditDetailManualCause').textContent = audit.manualCorrection || audit.summary || '??????';\r\n      byId('auditDetailRecord').textContent = audit.record || audit.process || audit.manualCorrection || '??????';\r\n      byId('auditDetailModal').classList.remove('hidden');\r\n      byId('auditDetailModal').classList.add('flex');\r\n    }\r\n\r\n    function renderOrderFilters() {\r\n      setOptions('orderStatusFilter', uniqueOptions(state.workOrders, 'status'));\r\n      setOptions('orderTeamFilter', uniqueOptions(state.workOrders, 'team'));\r\n      setOptions('orderPriorityFilter', uniqueOptions(state.workOrders, 'priority'));\r\n    }\r\n\r\n    function filteredOrders() {\r\n      const status = byId('orderStatusFilter').value;\r\n      const team = byId('orderTeamFilter').value;\r\n      const priority = byId('orderPriorityFilter').value;\r\n      const slaFilter = byId('orderSlaFilter').value;\r\n      const keyword = byId('orderKeyword').value.trim().toLowerCase();\r\n      return state.workOrders.filter(item => {\r\n        const sla = orderSlaInfo(item);\r\n        const text = `${item.id} ${item.device} ${item.fault} ${item.team} ${item.priority}`.toLowerCase();\r\n        return (!status || item.status === status)\r\n          && (!team || item.team === team)\r\n          && (!priority || item.priority === priority)\r\n          && matchesSlaFilter(slaFilter, sla)\r\n          && (!keyword || text.includes(keyword));\r\n      });\r\n    }\r\n\r\n    function renderOrders() {\r\n      const rows = filteredOrders();\r\n      byId('ordersTableBody').innerHTML = rows.length ? rows.map(item => {\r\n        const sla = orderSlaInfo(item);\r\n        return `\r\n        <tr>\r\n          <td class=\"font-bold text-blue-600\">${escapeHtml(item.id)}</td>\r\n          <td>\r\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.device)}</div>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.fault)}</div>\r\n            <div class=\"mt-1 text-xs leading-5 text-indigo-600\">${escapeHtml(item.record || '暂无处理补充说明')}</div>\r\n          </td>\r\n          <td><span class=\"chip ${statusChip(item.priority)}\">${escapeHtml(item.priority)}</span></td>\r\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\r\n          <td>${escapeHtml(item.team)}</td>\r\n          <td>\r\n            <span class=\"chip ${sla.chip}\">${escapeHtml(sla.label)}</span>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(sla.detail)}</div>\r\n          </td>\r\n          <td>\r\n            <div class=\"w-28 h-2 bg-gray-100 rounded-full overflow-hidden\"><div class=\"h-full bg-blue-600 rounded-full\" style=\"width:${Number(item.progress) || 0}%\"></div></div>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${Number(item.progress) || 0}%</div>\r\n          </td>\r\n          <td class=\"text-right\"><button type=\"button\" data-order-detail=\"${escapeHtml(item.databaseId || item.id)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">查看</button></td>\r\n        </tr>\r\n      `;\r\n      }).join('') : emptyRow(8, '没有符合条件的工单');\r\n    }\r\n\r\n    function findOrderByKey(key) {\r\n      return state.workOrders.find(item => String(item.databaseId || item.id) === String(key) || String(item.id) === String(key));\r\n    }\r\n\r\n    function orderDetailValue(order, raw, keys, fallback = '-') {\r\n      for (const key of keys) {\r\n        const value = raw && raw[key] !== undefined && raw[key] !== null && raw[key] !== '' ? raw[key] : order && order[key];\r\n        if (value !== undefined && value !== null && value !== '') return value;\r\n      }\r\n      return fallback;\r\n    }\r\n\r\n    function buildOrderTimeline(order, raw) {\r\n      if (Array.isArray(raw?.timeline) && raw.timeline.length) return raw.timeline;\r\n      const steps = [\r\n        { title: '创建工单', desc: orderDetailValue(order, raw, ['submittedAt', 'submitTime', 'createdAt'], '已提交') },\r\n        { title: '责任分配', desc: orderDetailValue(order, raw, ['team', 'contact'], '未分配') },\r\n        { title: '现场处理', desc: orderDetailValue(order, raw, ['record'], '等待补充处理记录') },\r\n        { title: order?.status === '已关闭' ? '闭环完成' : '继续跟进', desc: orderDetailValue(order, raw, ['closedAt', 'finishTime'], order?.status || '待处理') }\r\n      ];\r\n      return steps.map((item, index) => ({ time: index === 0 ? order?.submittedAt : '', title: item.title, desc: item.desc }));\r\n    }\r\n\r\n    function renderOrderDetail(order, raw = {}) {\r\n      if (!order) return;\r\n      activeOrderDetail = { order, raw };\r\n      const status = orderDetailValue(order, raw, ['status'], '待处理');\r\n      const priority = orderDetailValue(order, raw, ['priority'], '中');\r\n      const team = orderDetailValue(order, raw, ['team', 'contact'], '未分配');\r\n      const progress = Number(orderDetailValue(order, raw, ['progress'], order.progress || 0)) || 0;\r\n      const title = orderDetailValue(order, raw, ['title'], `${order.device} 工单`);\r\n      const device = orderDetailValue(order, raw, ['deviceName', 'device'], order.device);\r\n      const fault = orderDetailValue(order, raw, ['problemDesc', 'faultPhenomenon', 'fault'], order.fault);\r\n      const contact = orderDetailValue(order, raw, ['contact'], team);\r\n      const phone = orderDetailValue(order, raw, ['contactPhone'], '');\r\n      const submittedAt = orderDetailValue(order, raw, ['submittedAt', 'submitTime', 'createdAt'], order.submittedAt || '-');\r\n      const source = orderDetailValue(order, raw, ['source'], '人工创建');\r\n      const diagnosisSource = orderDetailValue(order, raw, ['diagnosisSource'], '-');\r\n      const aiCause = orderDetailValue(order, raw, ['aiFaultCause', 'aiJudgement'], '');\r\n      const manualCause = orderDetailValue(order, raw, ['manualFaultCause'], '');\r\n      const materials = orderDetailValue(order, raw, ['replaceMaterials'], '');\r\n      const record = [\r\n        orderDetailValue(order, raw, ['record'], '暂无处理补充说明'),\r\n      ].filter(Boolean).join('\\n');\r\n\r\n      byId('orderDetailCode').textContent = order.id;\r\n      byId('orderDetailStatusChip').className = `chip ${statusChip(status)}`;\r\n      byId('orderDetailStatusChip').textContent = status;\r\n      byId('orderDetailTitle').textContent = title;\r\n      byId('orderDetailSubtitle').textContent = `${device} · ${priority}优先级 · ${contact}`;\r\n      byId('orderDetailProblem').textContent = fault;\r\n      byId('orderDetailRecord').textContent = record;\r\n      byId('orderDetailDevice').textContent = device;\r\n      byId('orderDetailPriority').textContent = priority;\r\n      byId('orderDetailTeam').textContent = team;\r\n      byId('orderDetailSubmitTime').textContent = submittedAt;\r\n      byId('orderDetailContact').textContent = contact || '-';\r\n      byId('orderDetailPhone').textContent = phone || '-';\r\n      byId('orderDetailSource').textContent = source;\r\n      byId('orderDetailDiagnosisSource').textContent = diagnosisSource;\r\n      byId('orderDetailAiCause').textContent = aiCause || '暂无 AI 判断';\r\n      byId('orderDetailManualCause').textContent = manualCause || '暂无人工复核';\r\n      byId('orderDetailMaterials').textContent = materials || '暂无更换材料';\r\n      byId('orderDetailProgressText').textContent = `${progress}%`;\r\n      byId('orderDetailProgressBar').style.width = `${Math.min(100, Math.max(0, progress))}%`;\r\n      byId('orderAssignTeam').value = team;\r\n      byId('orderAssignStatus').value = status;\r\n      byId('orderAssignRecord').value = orderDetailValue(order, raw, ['record'], '');\r\n      byId('orderDetailTimeline').innerHTML = buildOrderTimeline(order, raw).map(item => `\r\n        <div class=\"rounded-lg border border-gray-100 bg-slate-50 p-2\">\r\n          <div class=\"font-black text-slate-900\">${escapeHtml(item.title)}</div>\r\n          <div class=\"mt-1 text-slate-500\">${escapeHtml(item.time || item.desc || '-')}</div>\r\n          ${item.time && item.desc ? `<div class=\"mt-1 text-slate-400\">${escapeHtml(item.desc)}</div>` : ''}\r\n        </div>\r\n      `).join('');\r\n    }\r\n\r\n    async function openOrderDetail(key) {\r\n      const order = findOrderByKey(key);\r\n      if (!order) {\r\n        showFeedback('未找到这条工单，请刷新后重试。', 'warn');\r\n        return;\r\n      }\r\n      byId('orderDetailModal').classList.remove('hidden');\r\n      byId('orderDetailModal').classList.add('flex');\r\n      renderOrderDetail(order);\r\n      const detailId = order.databaseId || order.id;\r\n      try {\r\n        const detail = await adminRequest('GET', `/work-orders/${encodeURIComponent(detailId)}`);\r\n        renderOrderDetail({ ...order, ...normalizeOrder(detail) }, detail);\r\n      } catch (error) {\r\n        showFeedback(`已显示列表详情，完整详情加载失败：${error.message}`, 'warn');\r\n      }\r\n    }\r\n\r\n    function closeOrderDetail() {\r\n      byId('orderDetailModal').classList.add('hidden');\r\n      byId('orderDetailModal').classList.remove('flex');\r\n      activeOrderDetail = null;\r\n    }\r\n\r\n    async function saveOrderAssignment(event) {\r\n      event.preventDefault();\r\n      if (!activeOrderDetail?.order) return;\r\n      const order = activeOrderDetail.order;\r\n      const detailId = order.databaseId || order.id;\r\n      const submit = byId('orderAssignmentSubmit');\r\n      const payload = {\r\n        contact: byId('orderAssignTeam').value,\r\n        team: byId('orderAssignTeam').value,\r\n        status: byId('orderAssignStatus').value,\r\n        record: byId('orderAssignRecord').value.trim()\r\n      };\r\n      submit.disabled = true;\r\n      try {\r\n        const updated = await adminRequest('PUT', `/work-orders/${encodeURIComponent(detailId)}`, payload);\r\n        await addLog('工单分配', `${order.id}：${payload.team} / ${payload.status}`);\r\n        await loadData();\r\n        renderAll();\r\n        const freshOrder = findOrderByKey(detailId) || { ...order, ...payload };\r\n        renderOrderDetail({ ...freshOrder, ...normalizeOrder(updated) }, updated);\r\n        showFeedback(`已保存工单 ${order.id} 的任务安排`, 'success');\r\n      } catch (error) {\r\n        showFeedback(`保存任务安排失败：${error.message}`, 'error');\r\n      } finally {\r\n        submit.disabled = false;\r\n      }\r\n    }\r\n\r\n    function renderKnowledgeFilters() {\r\n      const select = byId('knowledgeLibraryFilter');\r\n      const current = select.value;\r\n      select.innerHTML = '<option value=\"\">全部知识库</option>' + state.libraries.map(item => `<option value=\"${escapeHtml(item.id)}\">${escapeHtml(item.name)} (${escapeHtml(item.count || 0)})</option>`).join('');\r\n      select.value = state.libraries.some(item => item.id === current) ? current : '';\r\n    }\r\n\r\n    function filteredKnowledge() {\r\n      const libraryId = byId('knowledgeLibraryFilter').value;\r\n      const risk = byId('knowledgeRiskFilter').value;\r\n      const keyword = byId('knowledgeKeyword').value.trim().toLowerCase();\r\n      return state.knowledgeItems.filter(item => {\r\n        const riskValue = item.riskLevel || item.risk || '';\r\n        const text = `${item.title} ${item.category} ${item.faultType} ${(item.keywords || []).join(' ')} ${item.type || ''}`.toLowerCase();\r\n        return (!libraryId || item.knowledgeBaseId === libraryId || item.libraryId === libraryId)\r\n          && (!risk || riskValue === risk)\r\n          && (!keyword || text.includes(keyword));\r\n      });\r\n    }\r\n\r\n            function renderKnowledge() {\r\n      const rows = filteredKnowledge();\r\n      byId('libraryList').innerHTML = state.libraries.length ? state.libraries.map(item => `\r\n        <button type=\"button\" data-library-filter=\"${escapeHtml(item.id)}\" class=\"block w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left transition hover:border-blue-200 hover:bg-blue-50\">\r\n          <div class=\"flex items-center justify-between gap-3\">\r\n            <div class=\"font-bold text-slate-900\"><i class=\"fa-solid fa-folder text-blue-500 mr-2\"></i>${escapeHtml(item.name)}</div>\r\n            <span class=\"text-xs font-bold text-blue-600\">${escapeHtml(item.count || 0)}</span>\r\n          </div>\r\n          <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.description || `${item.category || '??'}???????? ${item.codePrefix || '-'}`)}</div>\r\n        </button>\r\n      `).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">????????</div>';\r\n      byId('knowledgeTableBody').innerHTML = rows.length ? rows.slice(0, 80).map(item => {\r\n        const keywords = Array.isArray(item.keywords) ? item.keywords.slice(0, 4) : [];\r\n        return `\r\n          <tr>\r\n            <td>\r\n              <div class=\"font-bold text-slate-900\">${escapeHtml(item.title)}</div>\r\n              <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.businessId || item.knowledgeBaseName || item.source || 'AI???')}</div>\r\n            </td>\r\n            <td>${escapeHtml(item.category || item.type || '-')}</td>\r\n            <td><span class=\"chip ${statusChip(normalizeRisk(item.riskLevel || item.risk))}\">${escapeHtml(normalizeRisk(item.riskLevel || item.risk))}</span></td>\r\n            <td>${keywords.map(word => `<span class=\"chip chip-gray mr-1 mb-1\">${escapeHtml(word)}</span>`).join('') || '<span class=\"text-slate-400\">-</span>'}</td>\r\n            <td class=\"text-right\"><button type=\"button\" data-knowledge-detail=\"${escapeHtml(item.id)}\" data-knowledge-title=\"${escapeHtml(item.title)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">??</button></td>\r\n          </tr>\r\n        `;\r\n      }).join('') : emptyRow(5, '???????????');\r\n    }\r\n\r\n    function closeKnowledgeDetail() {\r\n      byId('knowledgeDetailModal').classList.add('hidden');\r\n      byId('knowledgeDetailModal').classList.remove('flex');\r\n    }\r\n\r\n    async function openKnowledgeDetail(id, title) {\r\n      if (!id) {\r\n        showFeedback('?????????? ID????????', 'warn');\r\n        return;\r\n      }\r\n      const localItem = state.knowledgeItems.find(item => String(item.id) === String(id)) || {};\r\n      const previewEl = byId('knowledgeDetailPreview');\r\n      const viewerButton = byId('knowledgeDetailOpenViewer');\r\n      const fileLink = byId('knowledgeDetailFileLink');\r\n      byId('knowledgeDetailCode').textContent = localItem.businessId || id;\r\n      byId('knowledgeDetailTitle').textContent = title || localItem.title || '????';\r\n      byId('knowledgeDetailSubtitle').textContent = '??????????...';\r\n      byId('knowledgeDetailType').textContent = localItem.category || knowledgeTypeLabel(localItem.type);\r\n      byId('knowledgeDetailCategory').textContent = localItem.category || knowledgeTypeLabel(localItem.type);\r\n      byId('knowledgeDetailBusinessId').textContent = localItem.businessId || id;\r\n      byId('knowledgeDetailLibrary').textContent = localItem.libraryId ? `??? ${localItem.libraryId}` : '??????';\r\n      byId('knowledgeDetailSource').textContent = localItem.source || localItem.type || '??';\r\n      byId('knowledgeDetailRisk').textContent = normalizeRisk(localItem.riskLevel || localItem.risk);\r\n      byId('knowledgeDetailKeywords').innerHTML = (localItem.keywords || []).map(word => `<span class=\"chip chip-gray\">${escapeHtml(word)}</span>`).join('') || '<span class=\"text-slate-400\">?????</span>';\r\n      previewEl.textContent = '???...';\r\n      fileLink.classList.add('hidden');\r\n      viewerButton.onclick = () => {\r\n        previewEl.scrollIntoView({ behavior: 'smooth', block: 'start' });\r\n        showFeedback('????????????', 'info');\r\n      };\r\n      byId('knowledgeDetailModal').classList.remove('hidden');\r\n      byId('knowledgeDetailModal').classList.add('flex');\r\n      try {\r\n        const detail = await adminRequest('GET', `/knowledge/documents/${encodeURIComponent(id)}`);\r\n        const viewer = await window.MaintenanceApi.getKnowledgeDocumentViewer(id).catch(() => null);\r\n        const metadata = parseMetadata(detail?.metadata || detail?.metadataJson);\r\n        const libraryMatch = /^LIBRARY:(.+)$/.exec(detail?.sourceType || localItem.source || '');\r\n        const library = state.libraries.find(item => String(item.id) === String(libraryMatch?.[1] || localItem.libraryId));\r\n        const keywords = Array.isArray(metadata.keywords) ? metadata.keywords : (localItem.keywords || []);\r\n        byId('knowledgeDetailCode').textContent = detail?.knowledgeCode || localItem.businessId || id;\r\n        byId('knowledgeDetailTitle').textContent = detail?.title || title || localItem.title || '????';\r\n        byId('knowledgeDetailSubtitle').textContent = detail?.createdAt || detail?.updatedAt || '???????';\r\n        byId('knowledgeDetailType').textContent = knowledgeTypeLabel(metadata.knowledgeType || detail?.knowledgeType || detail?.sourceType || localItem.type);\r\n        byId('knowledgeDetailCategory').textContent = knowledgeTypeLabel(metadata.knowledgeType || detail?.knowledgeType || detail?.sourceType || localItem.type);\r\n        byId('knowledgeDetailBusinessId').textContent = detail?.knowledgeCode || localItem.businessId || id;\r\n        byId('knowledgeDetailLibrary').textContent = library ? library.name : (libraryMatch?.[1] ? `??? ${libraryMatch[1]}` : '??????');\r\n        byId('knowledgeDetailSource').textContent = detail?.sourceType || localItem.source || localItem.type || '??';\r\n        byId('knowledgeDetailRisk').textContent = normalizeRisk(detail?.riskLevel || detail?.risk || localItem.risk);\r\n        byId('knowledgeDetailKeywords').innerHTML = keywords.length ? keywords.map(word => `<span class=\"chip chip-gray\">${escapeHtml(word)}</span>`).join('') : '<span class=\"text-slate-400\">?????</span>';\r\n        previewEl.textContent = viewer?.text || viewer?.content || detail?.content || detail?.summary || detail?.description || '?????????????????????????';\r\n        fileLink.href = window.MaintenanceApi.getKnowledgeDocumentFileUrl(id);\r\n        fileLink.classList.remove('hidden');\r\n        showFeedback('????????????', 'success');\r\n      } catch (error) {\r\n        byId('knowledgeDetailSubtitle').textContent = '??????';\r\n        previewEl.textContent = error.message || '??????';\r\n        showFeedback(`?????????${error.message}`, 'error');\r\n      }\r\n    }\r\n\r\n    function renderDeviceFilters() {\r\n      setOptions('deviceTypeFilter', uniqueOptions(state.devices, 'type'));\r\n      setOptions('deviceStatusFilter', uniqueOptions(state.devices, 'status'));\r\n    }\r\n\r\n    function filteredDevices() {\r\n      const type = byId('deviceTypeFilter').value;\r\n      const status = byId('deviceStatusFilter').value;\r\n      const keyword = byId('deviceKeyword').value.trim().toLowerCase();\r\n      return state.devices.filter(item => {\r\n        const text = `${item.id} ${item.name} ${item.type} ${item.area} ${item.status}`.toLowerCase();\r\n        return (!type || item.type === type)\r\n          && (!status || item.status === status)\r\n          && (!keyword || text.includes(keyword));\r\n      });\r\n    }\r\n\r\n    function renderDevices() {\r\n      const rows = filteredDevices();\r\n      byId('devicesTableBody').innerHTML = rows.length ? rows.map(item => `\r\n        <tr>\r\n          <td>\r\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.id)} · ${escapeHtml(item.source || '设备台账')}</div>\r\n          </td>\r\n          <td>${escapeHtml(item.type)}</td>\r\n          <td>${escapeHtml(item.area || '-')}</td>\r\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\r\n          <td>\r\n            <div class=\"font-bold ${Number(item.health) < 70 ? 'text-red-600' : 'text-green-600'}\">${escapeHtml(item.health ?? '-')}</div>\r\n          </td>\r\n          <td>${escapeHtml(item.nextMaintenanceDays ?? '-')} 天</td>\r\n          <td class=\"text-right\"><button type=\"button\" data-inspect-label=\"设备 ${escapeHtml(item.name)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">查看</button></td>\r\n        </tr>\r\n      `).join('') : emptyRow(7, '没有符合条件的设备');\r\n    }\r\n\r\n    function filteredUsers() {\r\n      const keyword = byId('userKeyword').value.trim().toLowerCase();\r\n      return state.users.filter(item => {\r\n        const text = `${item.name} ${item.department} ${item.role} ${item.scope} ${item.status}`.toLowerCase();\r\n        return !keyword || text.includes(keyword);\r\n      });\r\n    }\r\n\r\n    function renderUsers() {\r\n      const rows = filteredUsers();\r\n      byId('usersTableBody').innerHTML = rows.length ? rows.map(item => `\r\n        <tr>\r\n          <td>\r\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\r\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.id)}</div>\r\n          </td>\r\n          <td>${escapeHtml(item.department)}</td>\r\n          <td><span class=\"chip ${item.role === '管理员' ? 'chip-blue' : 'chip-gray'}\">${escapeHtml(item.role)}</span></td>\r\n          <td class=\"max-w-lg text-slate-600\">${escapeHtml(item.scope)}</td>\r\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\r\n          <td class=\"text-right\">\r\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold\" data-user-toggle=\"${escapeHtml(item.id)}\">${item.status === '启用' ? '停用' : '启用'}</button>\r\n          </td>\r\n        </tr>\r\n      `).join('') : emptyRow(6, '没有符合条件的用户');\r\n    }\r\n\r\n    function renderLogs() {\r\n      byId('logList').innerHTML = state.logs.length ? state.logs.map(item => `\r\n        <div class=\"bg-white border border-gray-100 rounded-xl shadow-sm p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2\">\r\n          <div>\r\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.action)}</div>\r\n            <div class=\"mt-1 text-sm text-slate-500\">${escapeHtml(item.detail)}</div>\r\n          </div>\r\n          <div class=\"text-xs font-bold text-slate-400\">${escapeHtml(item.time)}</div>\r\n        </div>\r\n      `).join('') : '<div class=\"bg-white border border-gray-100 rounded-xl shadow-sm p-8 text-center text-slate-500\">暂无系统日志。</div>';\r\n      byId('countLogs').textContent = state.logs.length;\r\n    }\r\n\r\n    function renderAll() {\r\n      renderOverview();\r\n      renderAudits();\r\n      renderOrderFilters();\r\n      renderOrders();\r\n      renderKnowledgeFilters();\r\n      renderKnowledge();\r\n      renderDeviceFilters();\r\n      renderDevices();\r\n      renderUsers();\r\n      renderLogs();\r\n    }\r\n\r\n    function setActiveView(view) {\r\n      state.activeView = view;\r\n      document.querySelectorAll('.admin-tab').forEach(tab => tab.classList.toggle('active', tab.dataset.view === view));\r\n      document.querySelectorAll('.section-view').forEach(panel => panel.classList.toggle('active', panel.id === view));\r\n      const titles = {\r\n        overview: ['管理总览', '根据后台实时数据汇总审核、工单、知识库和设备状态。'],\r\n        audit: ['审核中心', '审核员工提交的处理经验，通过后可沉淀为知识案例。'],\r\n        orders: ['工单监管', '查看当前工单状态、责任班组和处理进度。'],\r\n        knowledge: ['知识库管理', '管理知识库目录、知识原文与新增知识入口。'],\r\n        devices: ['设备管理', '监管设备台账、异常状态与保养风险。'],\r\n        users: ['用户权限', '维护管理员、班组负责人和普通用户的前端权限状态。'],\r\n        logs: ['系统日志', '查看管理员在当前浏览器中的操作记录。']\r\n      };\r\n      byId('viewTitle').textContent = titles[view][0];\r\n      byId('viewSubtitle').textContent = titles[view][1];\r\n      history.replaceState(null, '', `#${view}`);\r\n    }\r\n\r\n    function currentRowsForExport() {\r\n      if (state.activeView === 'audit') return filteredAudits().map(item => ({\r\n        标题: item.title, 设备: item.device, 关联工单: item.relatedOrder, 提交人: item.submitter, 状态: item.status, 时间: item.submitTime\r\n      }));\r\n      if (state.activeView === 'orders') return filteredOrders().map(item => {\r\n        const sla = orderSlaInfo(item);\r\n        return {\r\n          工单编号: item.id,\r\n          设备: item.device,\r\n          故障: item.fault,\r\n          优先级: item.priority,\r\n          状态: item.status,\r\n          班组: item.team,\r\n          响应状态: sla.label,\r\n          SLA口径: sla.detail,\r\n          进度: item.progress\r\n        };\r\n      });\r\n      if (state.activeView === 'knowledge') return filteredKnowledge().map(item => ({\r\n        标题: item.title, 分类: item.category || item.type, 风险: normalizeRisk(item.riskLevel || item.risk), 关键词: (item.keywords || []).join('|')\r\n      }));\r\n      if (state.activeView === 'devices') return filteredDevices().map(item => ({\r\n        编号: item.id, 名称: item.name, 类型: item.type, 区域: item.area, 状态: item.status, 健康分: item.health, 下次保养天数: item.nextMaintenanceDays\r\n      }));\r\n      if (state.activeView === 'users') return filteredUsers().map(item => ({\r\n        编号: item.id, 姓名: item.name, 部门: item.department, 角色: item.role, 权限: item.scope, 状态: item.status\r\n      }));\r\n      return [{\r\n        待审核经验: byId('metricPending').textContent,\r\n        打开工单: byId('metricOpenOrders').textContent,\r\n        SLA风险: byId('metricOverdueOrders').textContent,\r\n        知识条目: byId('metricKnowledge').textContent,\r\n        异常设备: byId('metricAbnormal').textContent,\r\n        工单闭环率: `${byId('metricClosureRate').textContent}%`\r\n      }];\r\n    }\r\n\r\n    function exportCurrentView() {\r\n      const rows = currentRowsForExport();\r\n      if (!rows.length) {\r\n        showFeedback('当前页没有可导出的数据', 'warn');\r\n        return;\r\n      }\r\n      const headers = Object.keys(rows[0]);\r\n      const csv = '\\ufeff' + [\r\n        headers.join(','),\r\n        ...rows.map(row => headers.map(header => `\"${String(row[header] ?? '').replace(/\"/g, '\"\"')}\"`).join(','))\r\n      ].join('\\n');\r\n      const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });\r\n      const url = URL.createObjectURL(blob);\r\n      const link = document.createElement('a');\r\n      link.href = url;\r\n      link.download = `管理员端-${state.activeView}-${Date.now()}.csv`;\r\n      link.click();\r\n      URL.revokeObjectURL(url);\r\n      showFeedback('已导出当前页面数据', 'success');\r\n      addLog('导出数据', `${byId('viewTitle').textContent}，${rows.length} 条`);\r\n    }\r\n\r\n    function applyShortcutFilters(source) {\r\n      let orderChanged = false;\r\n      if (source.dataset.orderClearFilter === 'true') {\r\n        ['orderStatusFilter', 'orderTeamFilter', 'orderPriorityFilter', 'orderSlaFilter', 'orderKeyword'].forEach(id => {\r\n          if (byId(id)) byId(id).value = '';\r\n        });\r\n        orderChanged = true;\r\n      }\r\n      const orderFilterMap = {\r\n        orderStatusFilter: 'orderStatusFilter',\r\n        orderTeamFilter: 'orderTeamFilter',\r\n        orderPriorityFilter: 'orderPriorityFilter',\r\n        orderSlaFilter: 'orderSlaFilter',\r\n        orderKeyword: 'orderKeyword'\r\n      };\r\n      Object.entries(orderFilterMap).forEach(([dataKey, inputId]) => {\r\n        if (source.dataset[dataKey] !== undefined && byId(inputId)) {\r\n          byId(inputId).value = source.dataset[dataKey];\r\n          orderChanged = true;\r\n        }\r\n      });\r\n      if (orderChanged) renderOrders();\r\n\r\n      if (source.dataset.deviceKeyword !== undefined && byId('deviceKeyword')) {\r\n        byId('deviceKeyword').value = source.dataset.deviceKeyword;\r\n        renderDevices();\r\n      }\r\n    }\r\n\r\n            const createConfigs = {\r\n      order: {\r\n        title: '????',\r\n        subtitle: '??????????????',\r\n        path: '/work-orders',\r\n        fields: [\r\n          { name: 'deviceName', label: '????', required: true },\r\n          { name: 'title', label: '????', required: true },\r\n          { name: 'problemDesc', label: '????', type: 'textarea', required: true, full: true },\r\n          { name: 'priority', label: '???', type: 'select', options: ['??', '?', '?', '?'] },\r\n          { name: 'contact', label: '???' }\r\n        ]\r\n      },\r\n      device: {\r\n        title: '????',\r\n        subtitle: '????????????',\r\n        path: '/devices',\r\n        fields: [\r\n          { name: 'deviceCode', label: '????', required: true },\r\n          { name: 'deviceName', label: '????', required: true },\r\n          { name: 'deviceModel', label: '????', required: true },\r\n          { name: 'category', label: '????' },\r\n          { name: 'manufacturer', label: '?????' },\r\n          { name: 'description', label: '??', type: 'textarea', full: true }\r\n        ]\r\n      },\r\n      library: {\r\n        title: '?????',\r\n        subtitle: '?????????????????',\r\n        path: '/knowledge/libraries',\r\n        fields: [\r\n          { name: 'name', label: '?????', required: true },\r\n          { name: 'category', label: '????', type: 'select', options: ['??', '??', '??', '??', '??', '??', '??', '??'] },\r\n          { name: 'description', label: '??', type: 'textarea', full: true }\r\n        ]\r\n      },\r\n      knowledge: {\r\n        title: '????',\r\n        subtitle: '?????????????',\r\n        path: '/knowledge/items',\r\n        fields: [\r\n          { name: 'title', label: '????', required: true },\r\n          { name: 'knowledgeType', label: '????', type: 'select', options: ['??', '??', '??', '??', '??', '??', '??', '??'] },\r\n          { name: 'libraryId', label: '??? ID' },\r\n          { name: 'deviceId', label: '???? ID' },\r\n          { name: 'content', label: '????', type: 'textarea', required: true, full: true }\r\n        ]\r\n      },\r\n      document: {\r\n        title: '????',\r\n        subtitle: '??????????????????????',\r\n        path: '/knowledge/documents',\r\n        fields: [\r\n          { name: 'title', label: '????', required: true },\r\n          { name: 'libraryId', label: '?????', type: 'select', options: [] },\r\n          { name: 'deviceId', label: '???? ID' },\r\n          { name: 'sourceType', label: '????', type: 'select', options: ['????', '??', '??', '??', '??', '??', '??', '??'] },\r\n          { name: 'file', label: '????', type: 'file', required: true, full: true, accept: '.pdf,.doc,.docx,.txt,.png,.jpg,.jpeg,.bmp,.webp' }\r\n        ]\r\n      },\r\n      user: {\r\n        title: '????',\r\n        subtitle: '????????????????????',\r\n        path: '/admin/users',\r\n        fields: [\r\n          { name: 'username', label: '????', required: true },\r\n          { name: 'password', label: '????', type: 'password', required: true },\r\n          { name: 'realName', label: '??' },\r\n          { name: 'phone', label: '???' },\r\n          { name: 'email', label: '??', type: 'email', full: true }\r\n        ]\r\n      }\r\n    };\r\n\r\n    let activeCreateType = '';\r\n\r\n    function createOptionMarkup(option) {\r\n      const value = typeof option === 'object' ? option.value : option;\r\n      const label = typeof option === 'object' ? option.label : option;\r\n      return `<option value=\"${escapeHtml(value)}\">${escapeHtml(label)}</option>`;\r\n    }\r\n\r\n    function renderCreateField(field) {\r\n      const classes = 'mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none';\r\n      const required = field.required ? ' required' : '';\r\n      const accept = field.accept ? ` accept=\"${escapeHtml(field.accept)}\"` : '';\r\n      let control = `<input name=\"${field.name}\" type=\"${field.type || 'text'}\" class=\"${classes}\"${required}${accept}>`;\r\n      if (field.type === 'textarea') control = `<textarea name=\"${field.name}\" rows=\"4\" class=\"${classes}\"${required}></textarea>`;\r\n      if (field.type === 'select') {\r\n        control = `<select name=\"${field.name}\" class=\"${classes}\">${(field.options || []).map(createOptionMarkup).join('')}</select>`;\r\n      }\r\n      return `<label class=\"text-xs font-bold text-blue-700 ${field.full ? 'sm:col-span-2' : ''}\">${escapeHtml(field.label)}${control}</label>`;\r\n    }\r\n\r\n    function openCreateModal(type) {\r\n      const config = createConfigs[type];\r\n      if (!config) return;\r\n      activeCreateType = type;\r\n      const fields = config.fields.map(field => {\r\n        if (type === 'document' && field.name === 'libraryId') {\r\n          return {\r\n            ...field,\r\n            options: [\r\n              { value: '', label: '??????' },\r\n              ...state.libraries.map(library => ({\r\n                value: String(library.id),\r\n                label: `${library.name} ? ${library.category || '???'}`\r\n              }))\r\n            ]\r\n          };\r\n        }\r\n        return field;\r\n      });\r\n      byId('createModalTitle').textContent = config.title;\r\n      byId('createModalSubtitle').textContent = config.subtitle;\r\n      byId('createFields').innerHTML = fields.map(renderCreateField).join('');\r\n      byId('createModal').classList.remove('hidden');\r\n      byId('createModal').classList.add('flex');\r\n      byId('createFields').querySelector('input, textarea, select')?.focus();\r\n    }\r\n\r\n    function closeCreateModal() {\r\n      byId('createModal').classList.add('hidden');\r\n      byId('createModal').classList.remove('flex');\r\n      byId('createForm').reset();\r\n      activeCreateType = '';\r\n    }\r\n\r\n    async function submitCreateForm(event) {\r\n      event.preventDefault();\r\n      const config = createConfigs[activeCreateType];\r\n      if (!config) return;\r\n      const form = event.currentTarget;\r\n      const submit = byId('createSubmitBtn');\r\n      const formData = new FormData(form);\r\n      const payload = Object.fromEntries(formData.entries());\r\n      submit.disabled = true;\r\n      try {\r\n        if (activeCreateType === 'document') {\r\n          const file = form.querySelector('input[type=\"file\"]')?.files?.[0];\r\n          if (!file) {\r\n            showFeedback('????????', 'warn');\r\n            return;\r\n          }\r\n          const libraryId = String(payload.libraryId || '').trim();\r\n          const sourceMap = { ????: 'UPLOAD', ??: 'TEXT', ??: 'CASE', ??: 'SOP', ??: 'FAQ', ??: 'FAULT', ??: 'DEVICE', ??: 'SAFETY' };\r\n          const sourceType = libraryId ? `LIBRARY:${libraryId}` : (sourceMap[payload.sourceType] || String(payload.sourceType || 'UPLOAD').trim() || 'UPLOAD');\r\n          await window.MaintenanceApi.uploadKnowledgeDocument({\r\n            title: payload.title,\r\n            sourceType,\r\n            deviceId: payload.deviceId ? Number(payload.deviceId) : undefined,\r\n            file\r\n          });\r\n        } else {\r\n          await adminRequest('POST', config.path, payload);\r\n        }\r\n        await addLog(config.title, payload.title || payload.name || payload.deviceName || payload.username || '');\r\n        closeCreateModal();\r\n        await loadData();\r\n        renderAll();\r\n        showFeedback(`${config.title}??`, 'success');\r\n      } catch (error) {\r\n        showFeedback(`${config.title}???${error.message}`, 'error');\r\n      } finally {\r\n        submit.disabled = false;\r\n      }\r\n    }\r\n\r\n    async function toggleUser(user) {\r\n      const nextStatus = user.status === '启用' ? '停用' : '启用';\r\n      try {\r\n        await adminRequest('PATCH', `/users/${encodeURIComponent(user.id)}/status`, { status: nextStatus });\r\n        await loadData();\r\n        renderAll();\r\n        showFeedback(`${user.name} 已${nextStatus}`, 'success');\r\n      } catch (error) {\r\n        showFeedback(`调整用户状态失败：${error.message}`, 'error');\r\n      }\r\n    }\r\n\r\n            function bindEvents() {\r\n      document.querySelectorAll('.admin-tab').forEach(tab => {\r\n        tab.addEventListener('click', () => setActiveView(tab.dataset.view));\r\n      });\r\n      document.body.addEventListener('click', event => {\r\n        const jump = event.target.closest('[data-jump]');\r\n        if (jump) {\r\n          setActiveView(jump.dataset.jump);\r\n          applyShortcutFilters(jump);\r\n        }\r\n        const auditAction = event.target.closest('[data-audit-action]');\r\n        if (auditAction) {\r\n          handleAudit(auditAction.dataset.id, auditAction.dataset.auditAction === 'approve' ? '???' : '???');\r\n        }\r\n        const auditDetail = event.target.closest('[data-audit-detail]');\r\n        if (auditDetail) {\r\n          openAuditDetail(auditDetail.dataset.auditDetail);\r\n        }\r\n        const auditBatchAction = event.target.closest('[data-audit-batch-action]');\r\n        if (auditBatchAction) handleBatchAudit(auditBatchAction.dataset.auditBatchAction);\r\n        const auditDelete = event.target.closest('[data-audit-delete]');\r\n        if (auditDelete) deleteAudit(auditDelete.dataset.auditDelete);\r\n        if (event.target.closest('[data-delete-confirm-close]')) closeDeleteConfirm(false);\r\n        const userToggle = event.target.closest('[data-user-toggle]');\r\n        if (userToggle) {\r\n          const user = state.users.find(item => item.id === userToggle.dataset.userToggle);\r\n          if (user) toggleUser(user);\r\n        }\r\n        const createButton = event.target.closest('[data-create-type]');\r\n        if (createButton) openCreateModal(createButton.dataset.createType);\r\n        if (event.target.closest('[data-modal-close]')) closeCreateModal();\r\n        const libraryFilter = event.target.closest('[data-library-filter]');\r\n        if (libraryFilter) {\r\n          byId('knowledgeLibraryFilter').value = libraryFilter.dataset.libraryFilter;\r\n          renderKnowledge();\r\n        }\r\n        const knowledgeDetail = event.target.closest('[data-knowledge-detail]');\r\n        if (knowledgeDetail) {\r\n          openKnowledgeDetail(knowledgeDetail.dataset.knowledgeDetail, knowledgeDetail.dataset.knowledgeTitle);\r\n        }\r\n        if (event.target.closest('[data-knowledge-detail-close]')) closeKnowledgeDetail();\r\n        if (event.target.closest('[data-audit-detail-close]')) closeAuditDetail();\r\n        const auditDetailAction = event.target.closest('[data-audit-detail-action]');\r\n        if (auditDetailAction && activeAuditDetail) {\r\n          if (auditDetailAction.dataset.auditDetailAction === 'approve') handleAudit(activeAuditDetail.id, '???');\r\n          if (auditDetailAction.dataset.auditDetailAction === 'reject') handleAudit(activeAuditDetail.id, '???');\r\n        }\r\n        const auditDetailDelete = event.target.closest('[data-audit-detail-delete]');\r\n        if (auditDetailDelete && activeAuditDetail) deleteAudit(activeAuditDetail.id);\r\n        const inspect = event.target.closest('[data-inspect-label]');\r\n        if (inspect) {\r\n          showFeedback(`${inspect.dataset.inspectLabel} ??????????????????????`, 'info');\r\n        }\r\n        const orderDetail = event.target.closest('[data-order-detail]');\r\n        if (orderDetail) {\r\n          openOrderDetail(orderDetail.dataset.orderDetail);\r\n        }\r\n        if (event.target.closest('[data-order-detail-close]')) closeOrderDetail();\r\n      });\r\n      byId('orderDetailModal').addEventListener('click', event => {\r\n        if (event.target === byId('orderDetailModal')) closeOrderDetail();\r\n      });\r\n      byId('auditDetailModal').addEventListener('click', event => {\r\n        if (event.target === byId('auditDetailModal')) closeAuditDetail();\r\n      });\r\n      byId('knowledgeDetailModal').addEventListener('click', event => {\r\n        if (event.target === byId('knowledgeDetailModal')) closeKnowledgeDetail();\r\n      });\r\n      byId('orderAssignmentForm').addEventListener('submit', saveOrderAssignment);\r\n      ['auditStatusFilter', 'auditSourceFilter', 'auditKeyword'].forEach(id => byId(id).addEventListener('input', renderAudits));\r\n      byId('auditTableBody').addEventListener('change', event => {\r\n        const checkbox = event.target.closest('[data-audit-select]');\r\n        if (!checkbox) return;\r\n        if (checkbox.checked) selectedAuditIds.add(checkbox.dataset.auditSelect);\r\n        else selectedAuditIds.delete(checkbox.dataset.auditSelect);\r\n        updateAuditSelectionState();\r\n      });\r\n      byId('auditSelectAll').addEventListener('change', event => {\r\n        filteredAudits().forEach(item => {\r\n          if (event.target.checked) selectedAuditIds.add(String(item.id));\r\n          else selectedAuditIds.delete(String(item.id));\r\n        });\r\n        renderAudits();\r\n      });\r\n      byId('auditClearSelectionBtn').addEventListener('click', () => {\r\n        selectedAuditIds.clear();\r\n        renderAudits();\r\n      });\r\n      byId('deleteConfirmSubmit').addEventListener('click', () => closeDeleteConfirm(true));\r\n      byId('deleteConfirmModal').addEventListener('click', event => {\r\n        if (event.target === byId('deleteConfirmModal')) closeDeleteConfirm(false);\r\n      });\r\n      document.addEventListener('keydown', event => {\r\n        if (event.key === 'Escape' && !byId('deleteConfirmModal').classList.contains('hidden')) closeDeleteConfirm(false);\r\n        if (event.key === 'Escape' && !byId('orderDetailModal').classList.contains('hidden')) closeOrderDetail();\r\n        if (event.key === 'Escape' && !byId('auditDetailModal').classList.contains('hidden')) closeAuditDetail();\r\n        if (event.key === 'Escape' && !byId('knowledgeDetailModal').classList.contains('hidden')) closeKnowledgeDetail();\r\n      });\r\n      byId('auditClearBtn').addEventListener('click', () => {\r\n        byId('auditStatusFilter').value = '';\r\n        byId('auditSourceFilter').value = '';\r\n        byId('auditKeyword').value = '';\r\n        renderAudits();\r\n      });\r\n      ['orderStatusFilter', 'orderTeamFilter', 'orderPriorityFilter', 'orderSlaFilter', 'orderKeyword'].forEach(id => byId(id).addEventListener('input', renderOrders));\r\n      ['knowledgeLibraryFilter', 'knowledgeRiskFilter', 'knowledgeKeyword'].forEach(id => byId(id).addEventListener('input', renderKnowledge));\r\n      ['deviceTypeFilter', 'deviceStatusFilter', 'deviceKeyword'].forEach(id => byId(id).addEventListener('input', renderDevices));\r\n      byId('userKeyword').addEventListener('input', renderUsers);\r\n      byId('refreshBtn').addEventListener('click', async () => {\r\n        try {\r\n          await loadData();\r\n          renderAll();\r\n          showFeedback('???????????', 'success');\r\n          addLog('????', '????????????????????');\r\n        } catch (error) {\r\n          showFeedback(`?????${error.message}`, 'error');\r\n        }\r\n      });\r\n      byId('exportBtn').addEventListener('click', exportCurrentView);\r\n      byId('createForm').addEventListener('submit', submitCreateForm);\r\n    }\r\n\r\n    async function bootstrap() {\r\n      bindEvents();\r\n      const hashView = location.hash.replace('#', '');\r\n      if (hashView && byId(hashView)) setActiveView(hashView);\r\n      try {\r\n        await loadData();\r\n        renderAll();\r\n        setInterval(async () => {\r\n          if (document.hidden) return;\r\n          try {\r\n            await loadData();\r\n            renderAll();\r\n          } catch (error) {\r\n            console.warn('[admin] auto refresh failed:', error);\r\n          }\r\n        }, 10000);\r\n      } catch (error) {\r\n        showFeedback(`管理员端数据加载失败：${error.message}`, 'error');\r\n      }\r\n    }\r\n\r\n    bootstrap();" },
  { name: "admin-device-detail.js", source: adminDeviceDetailScript }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  const nextHash = `#${adminView}`
  if (window.location.hash !== nextHash) {
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${nextHash}`)
  }

  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background: oklch(96.8% 0.011 255); font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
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
    .app-topbar button { color: #ffffff; }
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
      flex-shrink: 0;
    }
    ::-webkit-scrollbar { width: 6px; height: 6px; }
    ::-webkit-scrollbar-thumb { background: #cbd5e1; border-radius: 4px; }
    ::-webkit-scrollbar-track { background: transparent; }
    .admin-tab { color: #ffffff; border-bottom: 2px solid transparent; min-width: max-content; }
    .admin-tab:hover { background: rgba(255,255,255,0.1); color: #ffffff; }
    .admin-tab.active { background: rgba(255,255,255,0.2); color: #ffffff; border-bottom-color: #ffffff; }
    .section-view { display: none; }
    .section-view.active { display: block; }
    .admin-commandbar { background: oklch(99% 0.004 255); }
    .quick-link { border: 1px solid #e5e7eb; background: #f8fafc; transition: 160ms ease-out; }
    .quick-link:hover { background: #eff6ff; border-color: #bfdbfe; }
    .quick-link strong { color: #0f172a; font-size: 18px; line-height: 1; }
    .metric-card { border: 1px solid #e5e7eb; background: oklch(99% 0.004 255); border-radius: 12px; transition: 160ms ease-out; }
    .metric-card[data-jump] { cursor: pointer; }
    .metric-card[data-jump]:hover { border-color: #bfdbfe; transform: translateY(-1px); box-shadow: 0 10px 24px rgba(15, 23, 42, 0.06); }
    .metric-card[data-jump]:focus-visible { outline: 2px solid #5b8cff; outline-offset: 2px; }
    .metric-icon { width: 36px; height: 36px; border-radius: 10px; display: inline-flex; align-items: center; justify-content: center; }
    .table th { background: #f8fafc; color: #64748b; font-size: 12px; font-weight: 700; padding: 11px 14px; border-bottom: 1px solid #e5e7eb; text-align: left; white-space: nowrap; }
    .table td { color: #334155; font-size: 13px; padding: 12px 14px; border-bottom: 1px solid #f1f5f9; vertical-align: top; }
    .table tr:hover td { background: #f8fafc; }
    .chip { display: inline-flex; align-items: center; gap: 4px; border-radius: 999px; padding: 3px 9px; font-size: 12px; font-weight: 700; border: 1px solid transparent; white-space: nowrap; }
    .chip-blue { background: #eff6ff; color: #2563eb; border-color: #bfdbfe; }
    .chip-green { background: #ecfdf5; color: #059669; border-color: #bbf7d0; }
    .chip-orange { background: #fff7ed; color: #ea580c; border-color: #fed7aa; }
    .chip-red { background: #fef2f2; color: #dc2626; border-color: #fecaca; }
    .chip-gray { background: #f8fafc; color: #64748b; border-color: #e2e8f0; }
    .btn-primary { background: #2563eb; color: #fff; }
    .btn-primary:hover { background: #1d4ed8; }
    .btn-quiet { background: #ffffff; color: #334155; border: 1px solid #dbe3ef; }
    .btn-quiet:hover { background: #f8fafc; color: #1d4ed8; border-color: #bfdbfe; }
    .btn-danger { background: #fff7ed; color: #c2410c; border: 1px solid #fed7aa; }
    .btn-danger:hover { background: #ffedd5; }
    .focus-ring:focus-visible { outline: 2px solid #5b8cff; outline-offset: 2px; }
    .fade-in { animation: fadeIn 160ms ease-out; }
    .admin-top-menu { scrollbar-width: none; }
    .admin-top-menu::-webkit-scrollbar { display: none; }
    @keyframes fadeIn { from { opacity: 0; transform: translateY(3px); } to { opacity: 1; transform: translateY(0); } }
    @media (max-width: 980px) {
      .legacy-static-page { overflow: auto; }
      nav { height: auto !important; padding: 12px !important; flex-wrap: wrap; gap: 12px; }
      .admin-top-menu { width: 100%; order: 3; margin-left: 0; margin-right: 0; }
      .admin-shell { flex-direction: column; overflow: visible; }
      .admin-content { overflow: visible; }
    }
</style>
