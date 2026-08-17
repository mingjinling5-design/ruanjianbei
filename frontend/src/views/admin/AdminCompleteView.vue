<template>
  <div class="legacy-static-page h-screen min-h-0 flex flex-col overflow-hidden">
    <AdminOperationsNav>
      <template #actions>
        <div class="flex items-center gap-3">
          <button id="adminNotificationTrigger" type="button" class="relative flex h-10 w-10 items-center justify-center rounded-lg text-white transition hover:bg-white/10" aria-label="打开通知中心">
            <i class="fa-regular fa-bell text-xl"></i>
            <span id="navAuditBadge" class="absolute -top-1 -right-1 bg-red-500 text-white text-[10px] min-w-4 h-4 px-1 flex items-center justify-center rounded-full border-2 border-primary">0</span>
          </button>
          <div class="admin-account-wrap relative border-l border-white/20 pl-3">
            <button id="adminAccountMenuTrigger" type="button" class="admin-account-trigger flex items-center gap-2 rounded-lg px-2 py-1.5 text-left text-white transition hover:bg-white/10" aria-haspopup="menu" aria-expanded="false">
              <span class="app-avatar" aria-hidden="true">管</span>
              <span class="hidden text-xs sm:flex sm:flex-col">
                <span class="text-sm font-bold" data-current-admin-name>系统管理员</span>
                <span class="text-white/70">平台治理中心 <i id="adminAccountChevron" class="fa-solid fa-angle-down ml-1 transition-transform"></i></span>
              </span>
            </button>
            <div id="adminAccountMenu" class="admin-account-menu hidden" role="menu" aria-label="平台治理中心菜单">
              <div class="admin-account-menu-head">
                <span class="app-avatar app-avatar-dark" aria-hidden="true">管</span>
                <div><strong data-current-admin-name>系统管理员</strong><small>平台治理中心</small></div>
              </div>
              <button type="button" role="menuitem" data-admin-view="announcements"><i class="fa-solid fa-bullhorn"></i><span><b>通知公告</b><small>发布与管理全系统公告</small></span></button>
              <button type="button" role="menuitem" data-admin-view="settings"><i class="fa-solid fa-sliders"></i><span><b>系统设置</b><small>全局参数、通知与运维策略</small></span></button>
              <button type="button" role="menuitem" data-admin-view="profile"><i class="fa-regular fa-user"></i><span><b>个人中心</b><small>账号资料与安全</small></span></button>
              <div class="admin-account-menu-divider"></div>
              <button type="button" role="menuitem" data-account-command="logout" class="is-danger"><i class="fa-solid fa-arrow-right-from-bracket"></i><span><b>退出登录</b><small>安全退出管理后台</small></span></button>
            </div>
          </div>
        </div>
      </template>
    </AdminOperationsNav>

      <main class="admin-shell min-h-0 flex-1 flex flex-col gap-3 overflow-hidden p-4">
        <section class="admin-content min-h-0 min-w-0 flex-1 overflow-y-auto space-y-3 pr-1">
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
          </div>
          <div id="feedback" class="hidden rounded-lg border px-4 py-3 text-sm font-semibold"></div>
          <div class="flex flex-col gap-3 rounded-xl border border-gray-100 bg-white px-4 py-3 shadow-sm lg:flex-row lg:items-center lg:justify-between">
            <div>
              <h2 id="viewTitleText" class="text-base font-black text-slate-900">管理员工作台</h2>
              <p id="viewSubtitleText" class="mt-1 text-xs text-slate-500">审核、工单、知识库、设备、用户和日志使用同一套后台数据。</p>
            </div>
            <div class="flex flex-wrap gap-2">
              <button id="refreshBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">
                <i class="fa-solid fa-rotate mr-1.5"></i>刷新数据
              </button>
              <button id="exportBtn" type="button" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold">
                <i class="fa-solid fa-file-export mr-1.5"></i>导出当前页
              </button>
            </div>
          </div>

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
              <span class="text-xs font-bold text-slate-500">时限风险</span>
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
                    <p class="mt-1 text-xs text-slate-500">按未闭环工单、时限风险和平均进度评估。</p>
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
            <div class="flex flex-col gap-3 rounded-xl border border-amber-100 bg-amber-50/70 p-4 sm:flex-row sm:items-center sm:justify-between">
              <div><h3 class="font-black text-amber-900">高风险作业许可</h3><p class="mt-1 text-sm text-amber-800/70">安全许可证采用操作人、复核人分离流程，和经验审核分别处理。</p></div>
              <a href="/admin/audit/permits" class="focus-ring rounded-lg bg-amber-600 px-4 py-2 text-sm font-bold text-white"><i class="fa-solid fa-shield-halved mr-1.5"></i>许可证复核</a>
            </div>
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
                <div class="flex gap-2"><a href="/admin/orders/dispatch" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-people-arrows mr-1.5"></i>分派与时限</a><button type="button" data-create-type="order" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>新增工单</button></div>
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
                <label class="text-xs font-bold text-blue-700">服务时限状态
                  <select id="orderSlaFilter" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                    <option value="">全部</option>
                    <option value="risk">时限风险</option>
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
            <div class="grid grid-cols-2 gap-3 xl:grid-cols-4">
              <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">知识总量</span>
                  <i class="fa-solid fa-layer-group text-blue-500"></i>
                </div>
                <div id="knowledgeMetricTotal" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">知识条目</div>
              </div>
              <div class="rounded-xl border border-orange-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">审核中</span>
                  <i class="fa-solid fa-hourglass-half text-orange-500"></i>
                </div>
                <div id="knowledgeMetricPending" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">待审核</div>
              </div>
              <div class="rounded-xl border border-green-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">已通过</span>
                  <i class="fa-solid fa-circle-check text-green-500"></i>
                </div>
                <div id="knowledgeMetricApproved" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">已通过</div>
              </div>
              <div class="rounded-xl border border-blue-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">知识库</span>
                  <i class="fa-solid fa-folder-tree text-blue-500"></i>
                </div>
                <div id="knowledgeMetricLibraries" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">知识库</div>
              </div>
            </div>

            <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
              <div class="flex flex-col gap-4 xl:flex-row xl:items-end xl:justify-between">
                <div class="grid flex-1 grid-cols-1 gap-3 md:grid-cols-3">
                  <label class="text-xs font-bold text-blue-700">知识库
                    <select id="knowledgeLibraryFilter" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部知识库</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">审核状态
                    <select id="knowledgeRiskFilter" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部状态</option>
                      <option value="pending">待审核</option>
                      <option value="approved">已通过</option>
                      <option value="rejected">已驳回</option>
                      <option value="unknown">未标注</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">搜索知识
                    <input id="knowledgeKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="标题、关键词、分类">
                  </label>
                </div>
                <div class="flex flex-wrap gap-2">
                  <button id="knowledgeClearFilters" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-filter-circle-xmark mr-1.5"></i>清空筛选</button>
                  <button type="button" data-create-type="library" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-folder-plus mr-1.5"></i>创建知识库</button>
                  <button type="button" data-create-type="document" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-file-arrow-up mr-1.5"></i>上传文件</button>
                  <button type="button" data-create-type="knowledge" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>增加知识</button>
                </div>
              </div>
            </div>

            <div class="grid grid-cols-1 gap-4 2xl:grid-cols-[360px_minmax(0,1fr)]">
              <aside class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <div>
                    <h3 class="font-black text-slate-900">知识库目录</h3>
                    <p id="knowledgeCurrentLibraryName" class="mt-1 text-xs font-semibold text-slate-500">全部知识库</p>
                  </div>
                  <span id="knowledgeLibraryTotalChip" class="chip chip-blue">-- 个</span>
                </div>
                <div id="adminLibraryToolbar" class="mt-3 flex items-center justify-between gap-2 rounded-lg border border-blue-100 bg-blue-50/60 px-3 py-2">
                  <span class="text-xs font-bold text-blue-700">目录维护</span>
                  <div class="flex items-center gap-2">
                    <button type="button" data-admin-library-edit-current class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold"><i class="fa-solid fa-pen mr-1"></i>编辑选中</button>
                    <button type="button" data-admin-library-delete-current class="focus-ring btn-danger rounded-lg px-3 py-1.5 text-xs font-bold"><i class="fa-solid fa-trash mr-1"></i>删除选中</button>
                  </div>
                </div>
                <div id="libraryList" class="mt-3 max-h-[540px] space-y-2 overflow-y-auto pr-1"></div>
              </aside>

              <div class="min-w-0 space-y-3">
                <div class="grid grid-cols-1 gap-3 md:grid-cols-3">
                  <div class="rounded-xl border border-orange-100 bg-orange-50/60 px-4 py-3">
                    <div id="knowledgeStatusPending" class="text-lg font-black text-orange-700">--</div>
                    <div class="text-xs font-bold text-orange-700">待审核</div>
                  </div>
                  <div class="rounded-xl border border-green-100 bg-green-50/70 px-4 py-3">
                    <div id="knowledgeStatusApproved" class="text-lg font-black text-green-700">--</div>
                    <div class="text-xs font-bold text-green-700">已通过</div>
                  </div>
                  <div class="rounded-xl border border-red-100 bg-red-50/70 px-4 py-3">
                    <div id="knowledgeStatusRejected" class="text-lg font-black text-red-700">--</div>
                    <div class="text-xs font-bold text-red-700">已驳回</div>
                  </div>
                </div>

                <div class="rounded-xl border border-gray-100 bg-white shadow-sm">
                  <div class="flex flex-col gap-3 border-b border-gray-100 px-4 py-3 md:flex-row md:items-center md:justify-between">
                    <div>
                      <h3 class="font-black text-slate-900">知识条目</h3>
                      <p class="mt-1 text-xs font-semibold text-slate-500"><span id="knowledgeFilteredCount">--</span> 条当前结果</p>
                    </div>
                  </div>
                  <div class="overflow-x-auto">
                    <table class="table w-full">
                      <thead>
                        <tr>
                          <th>知识标题</th>
                          <th>分类</th>
                          <th>状态</th>
                          <th>关键词</th>
                          <th class="text-right">操作</th>
                        </tr>
                      </thead>
                      <tbody id="knowledgeTableBody"></tbody>
                    </table>
                  </div>
                </div>
              </div>
            </div>
          </section>

          <section id="devices" class="section-view fade-in space-y-4">
            <div class="device-management-card bg-white border border-gray-100 rounded-xl shadow-sm p-4">
              <div class="device-management-toolbar mb-3 flex flex-wrap items-start justify-between gap-3">
                <div>
                  <h3 class="font-black text-slate-900">设备台账</h3>
                  <p class="mt-1 text-sm text-slate-500">新增设备会直接写入后台数据库。</p>
                </div>
                <div class="device-management-actions flex flex-wrap gap-2"><a href="/admin/devices/maintenance" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-calendar-check mr-1.5"></i>维护计划</a><a href="/admin/spare-parts" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-boxes-stacked mr-1.5"></i>备件与设备物料清单</a><button type="button" data-create-type="device" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-plus mr-1.5"></i>新增设备</button></div>
              </div>
              <div class="device-management-filters grid grid-cols-1 gap-3 md:grid-cols-4">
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
            <div class="device-management-table-panel bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="device-management-table-wrap overflow-x-auto">
                <table class="device-management-table table w-full">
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
            <div class="grid grid-cols-2 gap-3 xl:grid-cols-4">
              <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">用户总量</span>
                  <i class="fa-solid fa-users text-blue-500"></i>
                </div>
                <div id="userMetricTotal" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">全部用户</div>
              </div>
              <div class="rounded-xl border border-green-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">已启用</span>
                  <i class="fa-solid fa-user-check text-green-500"></i>
                </div>
                <div id="userMetricEnabled" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">启用账号</div>
              </div>
              <div class="rounded-xl border border-blue-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">管理员</span>
                  <i class="fa-solid fa-user-shield text-blue-500"></i>
                </div>
                <div id="userMetricAdmins" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">管理员</div>
              </div>
              <div class="rounded-xl border border-orange-100 bg-white p-4 shadow-sm">
                <div class="flex items-center justify-between gap-3">
                  <span class="text-xs font-black text-slate-400">维修班组</span>
                  <i class="fa-solid fa-people-group text-orange-500"></i>
                </div>
                <div id="userMetricGroups" class="mt-3 text-2xl font-black text-slate-900">--</div>
                <div class="mt-1 text-xs font-bold text-slate-500">用户分组</div>
              </div>
            </div>

            <div class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
              <div class="flex flex-col gap-4 xl:flex-row xl:items-end xl:justify-between">
                <div class="grid flex-1 grid-cols-1 gap-3 md:grid-cols-4">
                  <label class="text-xs font-bold text-blue-700">分组
                    <select id="userGroupFilter" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部分组</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">角色
                    <select id="userRoleFilter" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部角色</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">状态
                    <select id="userStatusFilter" class="mt-1 w-full rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                      <option value="">全部状态</option>
                      <option value="启用">启用</option>
                      <option value="停用">停用</option>
                    </select>
                  </label>
                  <label class="text-xs font-bold text-blue-700">搜索用户
                    <input id="userKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="姓名、账号、分组、角色">
                  </label>
                </div>
                <div class="flex flex-wrap gap-2">
                  <button id="userClearFilters" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-filter-circle-xmark mr-1.5"></i>清空筛选</button>
                  <a href="/admin/users/teams" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold whitespace-nowrap"><i class="fa-solid fa-people-group mr-1.5"></i>班组设置</a>
                  <button type="button" data-create-type="user" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold whitespace-nowrap"><i class="fa-solid fa-user-plus mr-1.5"></i>新增用户</button>
                </div>
              </div>
            </div>

            <div class="bg-white border border-gray-100 rounded-xl shadow-sm overflow-hidden">
              <div class="flex flex-col gap-2 border-b border-gray-100 px-4 py-3 md:flex-row md:items-center md:justify-between">
                <div>
                  <h3 class="font-black text-slate-900">用户权限清单</h3>
                  <p class="mt-1 text-xs font-semibold text-slate-500"><span id="userFilteredCount">--</span> 个当前结果</p>
                </div>
              </div>
              <div class="overflow-x-auto">
                <table class="table w-full">
                  <thead>
                    <tr>
                      <th>用户信息</th>
                      <th>分组</th>
                      <th>角色</th>
                      <th>权限范围</th>
                      <th>联系方式</th>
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

          <section id="announcements" class="section-view fade-in space-y-4">
            <div class="admin-account-center-layout">
              <aside class="admin-account-sidebar">
                <div class="admin-account-sidebar-intro"><div class="admin-account-sidebar-kicker">管理员工作中心</div><p>管理公告、资料和平台偏好。</p></div>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="announcements"><i class="fa-solid fa-bullhorn"></i><span><b>通知公告</b><small>发布与管理全系统公告</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="profile"><i class="fa-regular fa-user"></i><span><b>个人中心</b><small>资料与账号安全</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="settings"><i class="fa-solid fa-sliders"></i><span><b>偏好设置</b><small>全局参数与平台策略</small></span></button>
              </aside>
              <div class="admin-account-center-content">
            <div class="flex flex-col gap-3 rounded-xl border border-gray-100 bg-white px-5 py-4 shadow-sm lg:flex-row lg:items-center lg:justify-between">
              <div>
                <div class="flex items-center gap-2">
                  <span class="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-50 text-blue-700"><i class="fa-solid fa-bullhorn"></i></span>
                  <div>
                    <h3 class="font-black text-slate-900">通知公告</h3>
                    <p class="mt-0.5 text-sm text-slate-500">统一发布系统通知、维护安排、安全提醒和制度公告。</p>
                  </div>
                </div>
              </div>
              <div class="grid grid-cols-3 gap-2 text-center text-xs">
                <div class="rounded-lg bg-slate-50 px-4 py-2"><b id="announcementPublishedCount" class="block text-base text-slate-900">0</b><span class="text-slate-500">已发布</span></div>
                <div class="rounded-lg bg-slate-50 px-4 py-2"><b id="announcementDraftCount" class="block text-base text-slate-900">0</b><span class="text-slate-500">草稿</span></div>
                <div class="rounded-lg bg-slate-50 px-4 py-2"><b id="announcementTotalCount" class="block text-base text-slate-900">0</b><span class="text-slate-500">全部</span></div>
              </div>
            </div>

            <div class="grid gap-4 xl:grid-cols-[420px_minmax(0,1fr)]">
              <form id="announcementForm" class="self-start rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                <input id="announcementId" type="hidden" />
                <div class="flex items-start justify-between gap-3">
                  <div>
                    <h3 id="announcementFormTitle" class="font-black text-slate-900">新建公告</h3>
                    <p class="mt-1 text-xs leading-5 text-slate-500">可先保存草稿，确认内容和受众后再发布。</p>
                  </div>
                  <span id="announcementEditBadge" class="chip chip-blue hidden">编辑中</span>
                </div>
                <div class="mt-5 space-y-4">
                  <label class="block text-xs font-bold text-blue-700">公告标题
                    <input id="announcementTitle" required maxlength="120" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2.5 text-sm outline-none focus:border-blue-500" placeholder="清晰说明这条公告的主题" />
                  </label>
                  <label class="block text-xs font-bold text-blue-700">公告内容
                    <textarea id="announcementContent" required maxlength="4000" rows="7" class="mt-1 w-full resize-y rounded-lg border border-gray-200 px-3 py-2.5 text-sm leading-6 outline-none focus:border-blue-500" placeholder="填写影响范围、时间安排和需要执行的事项"></textarea>
                    <span class="mt-1 flex justify-between text-[11px] font-normal text-slate-400"><span>建议包含时间、影响与联系人</span><span id="announcementContentCount">0 / 4000</span></span>
                  </label>
                  <div class="grid grid-cols-2 gap-3">
                    <label class="text-xs font-bold text-blue-700">公告类型
                      <select id="announcementCategory" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                        <option value="NOTICE">一般通知</option><option value="MAINTENANCE">维护安排</option><option value="POLICY">制度政策</option><option value="SECURITY">安全提醒</option>
                      </select>
                    </label>
                    <label class="text-xs font-bold text-blue-700">优先级
                      <select id="announcementPriority" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                        <option value="LOW">低</option><option value="MEDIUM" selected>普通</option><option value="HIGH">重要</option><option value="URGENT">紧急</option>
                      </select>
                    </label>
                    <label class="text-xs font-bold text-blue-700">接收范围
                      <select id="announcementAudience" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                        <option value="ALL">全部用户</option><option value="USER">普通用户</option><option value="ADMIN">管理员</option>
                      </select>
                    </label>
                    <label class="text-xs font-bold text-blue-700">有效期至
                      <input id="announcementExpiresAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" />
                    </label>
                  </div>
                </div>
                <div id="announcementFormError" class="mt-4 hidden rounded-lg border border-red-100 bg-red-50 px-3 py-2 text-sm font-bold text-red-700"></div>
                <div class="mt-5 flex flex-wrap justify-end gap-2 border-t border-gray-100 pt-4">
                  <button id="announcementResetBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">清空</button>
                  <button type="submit" data-announcement-submit="draft" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-regular fa-floppy-disk mr-1.5"></i>保存草稿</button>
                  <button type="submit" data-announcement-submit="publish" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-paper-plane mr-1.5"></i>立即发布</button>
                </div>
              </form>

              <div class="min-w-0 rounded-xl border border-gray-100 bg-white shadow-sm">
                <div class="flex flex-col gap-3 border-b border-gray-100 px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
                  <div><h3 class="font-black text-slate-900">公告记录</h3><p class="mt-1 text-xs text-slate-500">草稿、已发布和已撤回公告均在此管理。</p></div>
                  <div class="flex gap-2">
                    <select id="announcementStatusFilter" class="rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                      <option value="ALL">全部状态</option><option value="PUBLISHED">已发布</option><option value="DRAFT">草稿</option><option value="WITHDRAWN">已撤回</option>
                    </select>
                    <button id="announcementRefreshBtn" type="button" class="focus-ring btn-quiet rounded-lg px-3 py-2 text-sm font-bold" aria-label="刷新公告"><i class="fa-solid fa-rotate"></i></button>
                  </div>
                </div>
                <div id="announcementList" class="max-h-[640px] overflow-y-auto p-3">
                  <div class="py-16 text-center text-sm text-slate-400">正在加载公告...</div>
                </div>
              </div>
            </div>
              </div>
            </div>
          </section>

          <section id="profile" class="section-view fade-in space-y-4">
            <div class="admin-account-center-layout">
              <aside class="admin-account-sidebar">
                <div class="admin-account-sidebar-intro"><div class="admin-account-sidebar-kicker">管理员工作中心</div><p>管理公告、资料和平台偏好。</p></div>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="announcements"><i class="fa-solid fa-bullhorn"></i><span><b>通知公告</b><small>发布与管理全系统公告</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="profile"><i class="fa-regular fa-user"></i><span><b>个人中心</b><small>资料与账号安全</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="settings"><i class="fa-solid fa-sliders"></i><span><b>偏好设置</b><small>全局参数与平台策略</small></span></button>
              </aside>
              <div class="admin-account-center-content">
            <div class="grid gap-4 xl:grid-cols-[320px_1fr]">
              <aside class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                <div class="flex items-center gap-4">
                  <span id="adminProfileAvatar" class="flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl bg-blue-700 text-2xl font-black text-white">管</span>
                  <div>
                    <h3 id="adminProfileDisplayName" class="text-lg font-black text-slate-900">系统管理员</h3>
                    <p id="adminProfileDisplayMeta" class="mt-1 text-sm text-slate-500">平台治理中心 / 信息技术部</p>
                  </div>
                </div>
                <input id="adminProfileAvatarInput" type="file" accept="image/jpeg,image/png,image/webp,image/gif" class="hidden" />
                <button id="adminProfileAvatarButton" type="button" class="focus-ring btn-quiet mt-4 w-full rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-camera mr-1.5"></i>更换管理员头像</button>
                <p class="mt-2 text-center text-[11px] leading-5 text-slate-400">支持 JPG、PNG、WebP、GIF，文件不超过 2 MB</p>
                <div class="mt-5 grid gap-2 text-sm">
                  <div class="rounded-lg border border-blue-100 bg-blue-50/70 p-3">
                    <span class="text-xs font-bold text-blue-700">账号状态</span>
                    <b class="mt-1 block text-slate-900">已启用</b>
                  </div>
                  <div class="rounded-lg border border-gray-100 bg-slate-50 p-3">
                    <span class="text-xs font-bold text-slate-500">最近保存</span>
                    <b id="adminProfileSavedAt" class="mt-1 block text-slate-900">尚未保存</b>
                  </div>
                </div>
              </aside>

              <form id="adminProfileForm" class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                <div class="mb-4">
                  <h3 class="font-black text-slate-900">个人中心</h3>
                  <p class="mt-1 text-sm text-slate-500">维护管理员展示信息，保存后会同步到顶部账号区域。</p>
                </div>
                <div class="grid grid-cols-1 gap-3 md:grid-cols-2">
                  <label class="text-xs font-bold text-blue-700">登录账号
                    <input id="adminProfileUsername" name="username" disabled class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-500" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">姓名
                    <input id="adminProfileName" name="name" required maxlength="24" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="请输入姓名" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">手机号
                    <input id="adminProfilePhone" name="phone" maxlength="11" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="请输入 11 位手机号" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">邮箱
                    <input id="adminProfileEmail" name="email" type="email" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="name@example.com" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">部门
                    <input id="adminProfileDepartment" name="department" maxlength="32" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="请输入部门" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">岗位
                    <input id="adminProfileRoleTitle" name="roleTitle" maxlength="32" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="例如：平台管理员" />
                  </label>
                </div>
                <div id="adminProfileError" class="mt-4 hidden rounded-lg border border-red-100 bg-red-50 px-3 py-2 text-sm font-bold text-red-700"></div>
                <div class="mt-5 flex flex-wrap justify-end gap-2 border-t border-gray-100 pt-4">
                  <button id="adminProfileResetBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">重置</button>
                  <button id="adminProfileSaveBtn" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-floppy-disk mr-1.5"></i>保存个人信息</button>
                </div>
              </form>
            </div>

            <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
              <div class="mb-4 flex items-center justify-between gap-3">
                <div>
                  <h3 class="font-black text-slate-900">账号安全</h3>
                  <p class="mt-1 text-sm text-slate-500">修改后当前登录会失效，请使用新密码重新登录。</p>
                </div>
              </div>
              <form id="adminPasswordForm" class="grid grid-cols-1 gap-3 md:grid-cols-3">
                <input id="adminOldPassword" type="password" class="rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="当前密码" />
                <input id="adminNewPassword" type="password" class="rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="新密码不少于 6 位" />
                <div class="flex gap-2">
                  <input id="adminConfirmPassword" type="password" class="min-w-0 flex-1 rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="确认新密码" />
                  <button id="adminPasswordSaveBtn" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold">更新</button>
                </div>
              </form>
            </div>
              </div>
            </div>
          </section>

          <section id="settings" class="section-view fade-in space-y-4">
            <div class="admin-account-center-layout">
              <aside class="admin-account-sidebar">
                <div class="admin-account-sidebar-intro"><div class="admin-account-sidebar-kicker">管理员工作中心</div><p>管理公告、资料和平台偏好。</p></div>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="announcements"><i class="fa-solid fa-bullhorn"></i><span><b>通知公告</b><small>发布与管理全系统公告</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="profile"><i class="fa-regular fa-user"></i><span><b>个人中心</b><small>资料与账号安全</small></span></button>
                <button type="button" class="admin-account-sidebar-link" data-admin-sidebar-view="settings"><i class="fa-solid fa-sliders"></i><span><b>偏好设置</b><small>全局参数与平台策略</small></span></button>
              </aside>
              <div class="admin-account-center-content">
            <form id="adminSettingsForm" class="space-y-4">
              <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                <div class="mb-4">
                  <h3 class="font-black text-slate-900">系统设置中心</h3>
                  <p class="mt-1 text-sm text-slate-500">集中配置系统身份、访问策略、通知提醒、数据展示和运维计划。</p>
                </div>
                <div class="mb-5 grid gap-3 lg:grid-cols-2">
                  <label class="text-xs font-bold text-blue-700">系统名称
                    <input id="settingSystemName" maxlength="40" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="智能设备检修系统" />
                  </label>
                  <label class="text-xs font-bold text-blue-700">支持联系方式
                    <input id="settingSupportContact" maxlength="80" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" placeholder="运维电话或邮箱" />
                  </label>
                  <label class="flex items-center justify-between gap-3 rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm">
                    <span><b class="block text-slate-900">开放用户注册</b><small class="text-slate-500">允许新用户从登录页自主注册</small></span>
                    <input id="settingAllowRegistration" type="checkbox" class="h-5 w-5 accent-blue-600" />
                  </label>
                  <label class="flex items-center justify-between gap-3 rounded-lg border border-orange-100 bg-orange-50/60 p-3 text-sm">
                    <span><b class="block text-slate-900">维护模式</b><small class="text-slate-500">开启后仅管理员可继续访问系统</small></span>
                    <input id="settingMaintenanceMode" type="checkbox" class="h-5 w-5 accent-orange-600" />
                  </label>
                </div>
                <div class="mb-3 flex items-center gap-2"><span class="h-px flex-1 bg-gray-100"></span><b class="text-xs text-slate-500">消息提醒策略</b><span class="h-px flex-1 bg-gray-100"></span></div>
                <div class="grid gap-3 lg:grid-cols-3">
                  <label class="flex items-center justify-between gap-3 rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm">
                    <span><b class="block text-slate-900">工单提醒</b><small class="text-slate-500">新工单创建时通知管理员</small></span>
                    <input id="settingNotifyWorkOrder" type="checkbox" class="h-5 w-5 accent-blue-600" />
                  </label>
                  <label class="flex items-center justify-between gap-3 rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm">
                    <span><b class="block text-slate-900">经验审核提醒</b><small class="text-slate-500">有新经验提交时提醒</small></span>
                    <input id="settingNotifyExperience" type="checkbox" class="h-5 w-5 accent-blue-600" />
                  </label>
                  <label class="flex items-center justify-between gap-3 rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm">
                    <span><b class="block text-slate-900">系统异常提醒</b><small class="text-slate-500">接口或任务异常时提醒</small></span>
                    <input id="settingNotifySystemError" type="checkbox" class="h-5 w-5 accent-blue-600" />
                  </label>
                </div>
              </div>

              <div class="grid gap-4 xl:grid-cols-2">
                <section class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                  <h3 class="font-black text-slate-900">系统参数</h3>
                  <div class="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <label class="text-xs font-bold text-blue-700">会话超时时间
                      <select id="settingSessionTimeout" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                        <option value="30">30 分钟</option>
                        <option value="60">1 小时</option>
                        <option value="120">2 小时</option>
                        <option value="240">4 小时</option>
                      </select>
                    </label>
                    <label class="text-xs font-bold text-blue-700">列表每页条数
                      <input id="settingPageSize" type="number" min="10" max="100" step="10" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" />
                    </label>
                    <label class="flex items-center justify-between gap-3 rounded-lg border border-gray-100 bg-slate-50 p-3 text-sm sm:col-span-2">
                  <span><b class="block text-slate-900">智能诊断默认启用</b><small class="text-slate-500">新工单进入时自动触发辅助判断</small></span>
                      <input id="settingEnableAIDiagnosis" type="checkbox" class="h-5 w-5 accent-blue-600" />
                    </label>
                  </div>
                </section>

                <section class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                  <h3 class="font-black text-slate-900">维护策略</h3>
                  <div class="mt-4 grid gap-3">
                    <label class="text-xs font-bold text-blue-700">日志保留天数
                      <input id="settingLogRetentionDays" type="number" min="7" max="365" step="1" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500" />
                    </label>
                    <label class="text-xs font-bold text-blue-700">备份计划
                      <select id="settingBackupSchedule" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:border-blue-500">
                        <option value="daily">每日 02:00</option>
                        <option value="weekly">每周日 02:00</option>
                        <option value="manual">仅手动备份</option>
                      </select>
                    </label>
                    <div class="flex flex-wrap gap-2 pt-1">
                      <button id="settingBackupNowBtn" type="button" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-box-archive mr-1.5"></i>立即备份</button>
                      <button id="settingCleanLogsBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-broom mr-1.5"></i>清理日志</button>
                    </div>
                  </div>
                </section>
              </div>

              <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
                <div class="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
                  <div id="adminSettingsSummary" class="text-sm text-slate-600">当前设置尚未加载。</div>
                  <div class="flex flex-wrap justify-end gap-2">
                    <button id="adminSettingsResetBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">恢复默认</button>
                    <button id="adminSettingsSaveBtn" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-floppy-disk mr-1.5"></i>保存设置</button>
                  </div>
                </div>
              </div>
            </form>
              </div>
            </div>
          </section>
        </section>
      </main>

      <div id="orderDetailModal" class="fixed inset-0 z-[55] hidden items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" aria-labelledby="orderDetailTitle">
        <div class="max-h-[92vh] w-full max-w-6xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">
          <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-6 py-5">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span id="orderDetailCode" class="font-mono text-xs font-bold text-blue-600"></span>
                <span id="orderDetailStatusChip" class="chip chip-gray"></span>
              </div>
              <h3 id="orderDetailTitle" class="mt-2 text-xl font-black text-slate-900">工单详情</h3>
              <p id="orderDetailSubtitle" class="mt-1 text-sm text-slate-500"></p>
              <div class="mt-2 flex flex-wrap items-center gap-2 text-xs text-slate-500">
                <span id="orderDetailReviewChip" class="chip chip-orange">待复检</span>
                <span><i class="fa-solid fa-rotate mr-1 text-blue-500"></i>最后同步：<b id="orderDetailSyncedAt" class="font-semibold text-slate-700">正在同步</b></span>
              </div>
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
              <p class="rounded-lg border border-blue-100 bg-blue-50/60 p-3"><strong class="text-slate-900">智能判断：</strong><span id="orderDetailAiCause"></span></p>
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

              <section class="border-t border-gray-100 pt-5">
                <div class="flex items-center justify-between gap-3">
                  <h4 class="text-xs font-black text-slate-500"><i class="fa-solid fa-list-check mr-2 text-blue-500"></i>SOP 作业规程</h4>
                  <span id="orderDetailSopSummary" class="text-xs font-bold text-slate-500">暂无步骤</span>
                </div>
                <div id="orderDetailSop" class="mt-3 space-y-2"></div>
              </section>

              <section class="border-t border-gray-100 pt-5">
                <h4 class="text-xs font-black text-slate-500"><i class="fa-solid fa-camera-retro mr-2 text-blue-500"></i>故障现象与影像凭证</h4>
                <p id="orderDetailFaultPhenomenon" class="mt-3 whitespace-pre-wrap text-sm leading-6 text-slate-700"></p>
                <div id="orderDetailEvidence" class="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3"></div>
              </section>

              <section class="border-t border-gray-100 pt-5">
                <h4 class="text-xs font-black text-slate-500"><i class="fa-solid fa-pen-to-square mr-2 text-blue-500"></i>实际处置与根因归档</h4>
                <div id="orderDetailDisposal" class="mt-3 grid gap-3 sm:grid-cols-2"></div>
              </section>

              <section class="border-t border-gray-100 pt-5">
                <div class="flex items-center justify-between gap-3">
                  <h4 class="text-xs font-black text-slate-500"><i class="fa-solid fa-boxes-stacked mr-2 text-blue-500"></i>备件领退登记</h4>
                  <span id="orderDetailPartsSummary" class="text-xs font-bold text-slate-500">暂无流水</span>
                </div>
                <div id="orderDetailParts" class="mt-3 overflow-hidden rounded-lg border border-gray-100"></div>
              </section>

              <section class="border-t border-gray-100 pt-5">
                <div class="flex items-center justify-between gap-3">
                  <h4 class="text-xs font-black text-slate-500"><i class="fa-solid fa-clock-rotate-left mr-2 text-blue-500"></i>AI 与人工修订留痕</h4>
                  <span class="text-xs text-slate-400">保留修改前后版本</span>
                </div>
                <div id="orderDetailRevisions" class="mt-3 space-y-2"></div>
              </section>
            </div>
            <div class="space-y-4">
            <form id="orderReviewForm" class="space-y-4 rounded-lg border border-amber-200 bg-amber-50/60 p-4">
              <div>
                <div class="flex items-center justify-between gap-2">
                  <h4 class="font-black text-slate-900">人工复检</h4>
                  <span id="orderReviewStatusText" class="chip chip-orange">待复检</span>
                </div>
                <p class="mt-1 text-xs leading-5 text-slate-500">AI 结果可由管理员修正，保存后自动记录修改字段、修改人和时间。</p>
              </div>
              <label class="block text-xs font-bold text-amber-800">复检意见
                <textarea id="orderReviewComment" rows="4" class="mt-1 w-full rounded-lg border border-amber-200 bg-white p-3 text-sm leading-5 outline-none focus:border-amber-500" placeholder="填写核对依据、修正说明或退回原因"></textarea>
              </label>
              <div class="grid grid-cols-2 gap-2">
                <button id="orderReviewReopen" type="button" class="focus-ring btn-quiet rounded-lg px-3 py-2 text-xs font-bold">标记待复检</button>
                <button id="orderReviewConfirm" type="submit" class="focus-ring rounded-lg bg-amber-600 px-3 py-2 text-xs font-bold text-white hover:bg-amber-700"><i class="fa-solid fa-check mr-1"></i>确认人工复检</button>
              </div>
            </form>
            <form id="orderAssignmentForm" class="space-y-4 rounded-lg border border-blue-100 bg-blue-50/50 p-4">
              <div>
                <h4 class="font-black text-slate-900">任务分配</h4>
              <p class="mt-1 text-xs leading-5 text-slate-500">状态与处理记录会同步；班组和责任人请在“工单分派与时限”中维护。</p>
              </div>
              <label class="block text-xs font-bold text-blue-700">责任班组
                <select id="orderAssignTeam" disabled class="mt-1 w-full rounded-lg border border-gray-200 bg-gray-50 px-3 py-2 text-sm text-gray-500">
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
            <h4 class="text-xs font-black text-slate-400">智能判断与人工校正</h4>
                <div class="mt-3 space-y-3 text-sm leading-6">
              <p class="rounded-lg border border-blue-100 bg-blue-50/60 p-3"><strong class="text-slate-900">智能判断：</strong><span id="auditDetailAiCause"></span></p>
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
              <span class="text-slate-500">知识编号</span>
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

      <div id="deleteConfirmModal" class="fixed inset-0 z-[80] hidden items-center justify-center bg-slate-950/55 p-5" role="alertdialog" aria-modal="true" aria-labelledby="deleteConfirmTitle" aria-describedby="deleteConfirmMessage">
        <div id="deleteConfirmPanel" class="w-full max-w-lg scale-[0.97] overflow-hidden rounded-2xl border border-slate-200 bg-white opacity-0 shadow-[0_28px_80px_rgba(15,23,42,0.28)] transition duration-200 ease-out">
          <div class="flex items-start gap-5 border-b border-slate-100 px-7 py-6">
            <span class="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-red-50 text-lg text-red-600 ring-1 ring-red-100">
              <i class="fa-solid fa-trash-can"></i>
            </span>
            <div class="min-w-0 flex-1">
              <div class="text-[11px] font-black uppercase tracking-[0.18em] text-red-600">高风险操作</div>
              <h3 id="deleteConfirmTitle" class="mt-1.5 text-xl font-black tracking-tight text-slate-900">确认删除所选数据</h3>
              <p id="deleteConfirmMessage" class="mt-2 max-w-[56ch] text-sm leading-6 text-slate-600"></p>
            </div>
            <button type="button" data-delete-confirm-close class="focus-ring btn-quiet flex h-9 w-9 shrink-0 items-center justify-center rounded-lg" aria-label="关闭确认框"><i class="fa-solid fa-xmark"></i></button>
          </div>
          <div class="px-7 py-5">
            <div class="flex items-start gap-3 rounded-xl border border-slate-200 bg-slate-50 px-4 py-3.5">
              <span class="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-white text-slate-500 ring-1 ring-slate-200"><i class="fa-solid fa-shield-halved text-xs"></i></span>
              <div>
                <div class="text-xs font-black text-slate-800">操作影响</div>
                <p id="deleteConfirmHint" class="mt-1 text-xs leading-5 text-slate-500">删除后数据将从当前管理列表移除，请确认不再需要保留。</p>
              </div>
            </div>
          </div>
          <div class="flex flex-col-reverse gap-3 border-t border-slate-100 bg-slate-50/80 px-7 py-4 sm:flex-row sm:justify-end">
            <button type="button" data-delete-confirm-close class="focus-ring btn-quiet min-w-24 rounded-lg px-5 py-2.5 text-sm font-bold">取消</button>
            <button id="deleteConfirmSubmit" type="button" class="focus-ring btn-danger min-w-32 rounded-lg px-5 py-2.5 text-sm font-bold shadow-sm">
              <i class="fa-solid fa-trash mr-1.5"></i><span id="deleteConfirmSubmitLabel">确认删除</span>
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
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import legacy_admin_knowledge_file_actions_js from '@/legacy/scripts/admin-knowledge-file-actions.js?raw'
import legacy_admin_knowledge_local_upload_js from '@/legacy/scripts/admin-knowledge-local-upload.js?raw'

const router = useRouter()
const route = useRoute()
const adminView = String(route.meta.adminView || 'overview')
const adminRoutePaths: Record<string, string> = {
  overview: '/admin/overview',
  audit: '/admin/audit',
  orders: '/admin/orders',
  knowledge: '/admin/knowledge',
  devices: '/admin/devices',
  users: '/admin/users',
  announcements: '/admin/announcements',
  profile: '/admin/profile',
  settings: '/admin/settings',
  logs: '/admin/logs'
}

let cleanupLegacyNavigation: (() => void) | undefined
let cleanupAdminTabRouting: (() => void) | undefined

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
    const numericId = row.dataset.deviceId || ((meta.match(/(\\d+)\\s*·/) || [])[1] || '');
    const codeNode = firstCell && firstCell.querySelector('[data-device-code]');
    return {
      id: numericId,
      code: normalizeText(codeNode ? codeNode.textContent : (metaParts.length > 2 ? metaParts[0] : '')),
      source: metaParts[metaParts.length - 1] || '设备台账',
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
      id: normalizeText(detail.id || detail.deviceId || detail.deviceCode || detail.code || summary.id),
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
      nextMaintenanceDate: normalizeText(detail.nextMaintenanceAt || detail.nextMaintenanceDate || detail.nextMaintenance || ''),
      lastMaintenance: normalizeText(detail.lastInspectionAt || detail.lastMaintenanceDate || detail.lastRepair || detail.lastInspectionDate || ''),
      updatedAt: normalizeText(detail.updatedAt || detail.updateTime || detail.modifiedAt || ''),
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
      ['最近检修', detail.lastMaintenance],
      ['设备型号', detail.model],
      ['使用部门', detail.department],
      ['责任人', detail.owner],
      ['安装位置', detail.location],
      ['更新时间', detail.updatedAt]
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

watch(() => String(route.meta.adminView || ''), (view) => {
  if (!view) return
  window.setTimeout(() => {
    const tab = document.querySelector<HTMLElement>(`.admin-primary-tab[data-view="${view}"]`)
    if (tab && !tab.classList.contains('active')) tab.click()
  }, 0)
})

const adminDeviceEditScript = `
document.addEventListener('DOMContentLoaded', function() {
  const tableBody = document.getElementById('devicesTableBody');
  if (!tableBody || !window.MaintenanceApi) return;

  let activeId = '';
  let previousBodyOverflow = '';
  let modal = document.getElementById('adminDeviceEditModal');
  if (!modal) {
    modal = document.createElement('div');
    modal.id = 'adminDeviceEditModal';
    modal.className = 'admin-device-edit-modal fixed inset-0 z-[70] hidden items-center justify-center bg-slate-900/40 px-4 py-4';
    modal.innerHTML = [
      '<div class="admin-device-edit-panel flex w-full max-w-3xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="admin-device-edit-header flex shrink-0 items-center justify-between gap-3 border-b border-gray-100 px-5 py-4">',
      '    <div>',
      '      <h3 class="text-base font-black text-slate-900">编辑设备</h3>',
      '      <p class="mt-1 text-xs text-slate-500">修改后将立即写入设备台账。</p>',
      '    </div>',
      '    <button type="button" data-admin-device-edit-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700">',
      '      <i class="fa-solid fa-xmark"></i>',
      '    </button>',
      '  </div>',
      '  <div class="admin-device-edit-body min-h-0 flex-1 overflow-y-auto">',
      '  <div id="adminDeviceHealthSummary" class="admin-device-health-summary mx-5 mt-4 rounded-lg border border-blue-100 bg-blue-50/60 px-4 py-3">',
      '    <div class="flex items-center justify-between gap-3">',
      '      <span class="text-xs font-bold text-blue-800">健康度（自动计算）</span>',
      '      <span class="text-[11px] text-blue-600">依据检测指标及台账状态、检修、保养</span>',
      '    </div>',
      '    <div class="mt-2 flex items-baseline gap-3">',
      '      <strong id="adminDeviceHealthScore" class="text-2xl font-black text-slate-900">--</strong>',
      '      <span id="adminDeviceHealthStatus" class="text-xs font-bold text-slate-500">待补充测量</span>',
      '      <span id="adminDeviceHealthBasis" class="text-xs text-slate-500">暂无有效检测数据</span>',
      '    </div>',
      '  </div>',
      '  <form id="adminDeviceEditForm" class="admin-device-edit-form grid gap-3 px-5 py-4 sm:grid-cols-2">',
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
      '    <label class="text-xs font-bold text-blue-700">下次保养',
      '      <input name="nextMaintenanceAt" type="date" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">最后更新时间',
      '      <input name="updatedAt" class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-500 focus:outline-none" readonly>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">补充说明',
      '      <textarea name="description" rows="4" maxlength="1000" placeholder="补充设备用途、风险提示、维护要求等信息" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '      <span class="mt-1 block text-[11px] font-normal text-slate-400">保存后写入设备档案，员工端刷新设备台账即可同步查看。</span>',
      '    </label>',
      '  </form>',
      '  </div>',
      '  <div id="adminDeviceEditMessage" class="admin-device-edit-message hidden shrink-0 border-t border-gray-100 px-5 py-3 text-xs font-semibold"></div>',
      '  <div class="admin-device-edit-footer flex shrink-0 flex-wrap items-center justify-end gap-2 border-t border-gray-100 px-5 py-4">',
      '    <button type="button" data-admin-device-edit-close class="focus-ring rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-slate-600 hover:bg-slate-50">取消</button>',
      '    <button type="submit" form="adminDeviceEditForm" class="focus-ring rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700">保存</button>',
      '  </div>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
  }

  const form = document.getElementById('adminDeviceEditForm');
  const message = document.getElementById('adminDeviceEditMessage');
  const healthScore = document.getElementById('adminDeviceHealthScore');
  const healthStatus = document.getElementById('adminDeviceHealthStatus');
  const healthBasis = document.getElementById('adminDeviceHealthBasis');

  function showMessage(text, type) {
    if (!message) return;
    const styles = {
      success: 'border-green-100 bg-green-50 text-green-700',
      error: 'border-red-100 bg-red-50 text-red-700',
      info: 'border-blue-100 bg-blue-50 text-blue-700'
    };
    message.className = 'admin-device-edit-message shrink-0 border-t px-5 py-3 text-xs font-semibold ' + (styles[type] || styles.info);
    message.textContent = text;
    message.classList.remove('hidden');
  }

  function hideMessage() {
    if (message) message.classList.add('hidden');
  }

  function normalizeDeviceId(value) {
    const text = String(value == null ? '' : value).trim();
    return /^\\d+$/.test(text) && Number(text) > 0 ? text : '';
  }

  function setHealthSummary(health) {
    const score = health && Number.isFinite(Number(health.score)) ? Math.round(Number(health.score)) : null;
    const statusLabels = { HEALTHY: '健康', ATTENTION: '需要关注', RISK: '高风险', NO_DATA: '待补充测量' };
    const status = statusLabels[String(health && health.status || '').toUpperCase()] || '待补充测量';
    const count = Number(health && health.measurementCount || 0);
    const factorCount = Number(health && health.profileFactorCount || 0);
    const dataMode = String(health && health.dataMode || '');
    if (healthScore) healthScore.textContent = score == null ? '--' : score + ' 分';
    if (healthStatus) healthStatus.textContent = status;
    if (healthBasis) healthBasis.textContent = count > 0 ? '已纳入 ' + count + ' 项最新指标' : '暂无有效检测数据';
    if (healthBasis) {
      if (score == null) healthBasis.textContent = count > 0 ? '检测数据暂未形成可判定评分' : factorCount > 0 ? '台账信息不完整，暂无法判定' : '暂无可计算数据';
      else if (dataMode === 'PROFILE') healthBasis.textContent = '依据运行状态、最近检修、下次保养计算';
      else if (dataMode === 'MEASUREMENT_AND_PROFILE') healthBasis.textContent = '检测指标 70% + 台账状态/检修/保养 30%';
      else healthBasis.textContent = '依据最新真实检测指标计算';
    }
    if (healthScore) healthScore.className = 'text-2xl font-black ' + (score == null ? 'text-slate-900' : score < 60 ? 'text-red-600' : score < 85 ? 'text-orange-600' : 'text-green-600');
    if (healthStatus) healthStatus.className = 'text-xs font-bold ' + (status === '高风险' ? 'text-red-600' : status === '需要关注' ? 'text-orange-600' : status === '健康' ? 'text-green-600' : 'text-slate-500');
  }

  function openModal() {
    previousBodyOverflow = document.body.style.overflow;
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = previousBodyOverflow;
    hideMessage();
  }

  function extractRowSummary(row) {
    const cells = Array.from(row.children || []);
    const deviceCell = cells[0];
    const textFrom = (selector, fallback) => {
      const value = deviceCell && deviceCell.querySelector(selector);
      return value ? value.textContent.trim() : fallback;
    };
    const id = normalizeDeviceId(row.dataset.deviceId || row.dataset.id || (cells[0] && cells[0].textContent.match(/(\d+)\s*·/) || [])[1]);
    return {
      id,
      code: textFrom('[data-device-code]', ''),
      name: textFrom('[data-device-name]', deviceCell && deviceCell.querySelector('.font-bold') ? deviceCell.querySelector('.font-bold').textContent.trim() : ''),
      type: cells[1] ? cells[1].textContent.trim() : '',
      area: cells[2] ? cells[2].textContent.trim() : '',
      status: cells[3] ? cells[3].textContent.trim() : ''
    };
  }

  function normalizeDate(value) {
    if (!value) return '';
    const text = String(value).trim();
    return text.length >= 10 ? text.slice(0, 10) : text;
  }

  function normalizeDateTime(value) {
    if (!value) return '';
    return String(value).trim().replace('T', ' ').slice(0, 19);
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
    form.elements.updatedAt.value = normalizeDateTime(detail.updatedAt || detail.updateTime || detail.modifiedAt || '');
    form.elements.description.value = detail.description || '';
  }

  async function openEditor(summary) {
    const id = normalizeDeviceId(summary.id);
    if (!id) {
      showMessage('设备标识无效，请从设备台账重新打开。', 'error');
      openModal();
      return;
    }
    activeId = id;
    openModal();
    setHealthSummary(null);
    showMessage('正在加载设备详情...', 'info');
    try {
      const response = await window.MaintenanceApi.getDeviceDetail(id);
      const payload = response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
      fillForm(payload || {}, summary);
      try {
        const healthResponse = await window.MaintenanceApi.getDeviceHealth(id);
        const healthPayload = healthResponse && Object.prototype.hasOwnProperty.call(healthResponse, 'data') ? healthResponse.data : healthResponse;
        setHealthSummary(healthPayload || null);
      } catch {
        setHealthSummary(null);
      }
      hideMessage();
    } catch (error) {
      fillForm({}, summary);
      setHealthSummary(null);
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
    const systemTime = new Date().toISOString();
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
      description: payload.description,
      updatedAt: systemTime,
      updateTime: systemTime,
      modifiedAt: systemTime
    };
    try {
      const id = normalizeDeviceId(activeId);
      if (!id) {
        showMessage('设备标识无效，请关闭后从设备台账重新打开。', 'error');
        return;
      }
      await window.MaintenanceApi.updateDevice(id, normalized);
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

const adminOrderEditScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  const root = document.querySelector('.legacy-static-page') || document.body;
  const tableBody = document.getElementById('ordersTableBody');
  let mode = 'create';
  let activeId = '';
  let lastDetailKey = '';
  let devices = [];
  let deviceLoadPromise = null;
  let lastAutoTitle = '';

  const statuses = ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已完成', '已关闭'];
  const priorities = ['紧急', '高', '中', '低'];
  const teams = ['未分配', '机修班组', '电气班组', '仪控班组', '综合检修班组'];
  const sources = [{ value: '人工创建', label: '人工创建' }, { value: 'AI 生成', label: '智能生成' }];

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function firstText() {
    for (let index = 0; index < arguments.length; index += 1) {
      const value = arguments[index];
      if (value !== undefined && value !== null && String(value).trim() !== '') return String(value).trim();
    }
    return '';
  }

  function setSelectValue(select, value) {
    if (!select) return;
    const text = String(value || '').trim();
    if (text && !Array.from(select.options).some(function(option) { return option.value === text; })) {
      select.add(new Option(text, text));
    }
    select.value = text || select.options[0]?.value || '';
  }

  function progressByStatus(status, acceptedAt) {
    const normalized = window.AifixWorkOrderStatus?.normalize(status, acceptedAt) || status;
    return window.AifixWorkOrderStatus?.progress(normalized, undefined, acceptedAt) ?? ({ '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 }[normalized] || 0);
  }

  function statusChipClass(status) {
    const normalized = window.AifixWorkOrderStatus?.normalize(status) || status;
    if (['待分派', '待接单', '待处理', '已暂停', '等待备件', '紧急'].includes(normalized)) return 'chip-orange';
    if (['已关闭', '已完成'].includes(normalized)) return 'chip-green';
    if (['处理中', '待确认'].includes(normalized)) return 'chip-blue';
    if (normalized === '已驳回') return 'chip-red';
    return 'chip-gray';
  }

  function showPageFeedback(message, type) {
    const el = document.getElementById('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showPageFeedback.timer);
    showPageFeedback.timer = window.setTimeout(function() { el.classList.add('hidden'); }, 2600);
  }

  let modal = document.getElementById('adminOrderEditModal');
  if (!modal) {
    modal = document.createElement('div');
    modal.id = 'adminOrderEditModal';
    modal.className = 'fixed inset-0 z-[75] hidden items-center justify-center bg-slate-900/45 p-4';
    modal.innerHTML = [
      '<div class="max-h-[92vh] w-full max-w-4xl overflow-y-auto rounded-xl border border-gray-100 bg-white shadow-2xl">',
      '  <div class="flex items-start justify-between gap-4 border-b border-gray-100 px-5 py-4">',
      '    <div>',
      '      <h3 id="adminOrderEditTitle" class="text-base font-black text-slate-900">编辑工单</h3>',
      '      <p id="adminOrderEditSubtitle" class="mt-1 text-xs text-slate-500">保存后同步管理员端与员工端工单池。</p>',
      '    </div>',
      '    <button type="button" data-admin-order-edit-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700" aria-label="关闭">',
      '      <i class="fa-solid fa-xmark"></i>',
      '    </button>',
      '  </div>',
      '  <form id="adminOrderEditForm" class="grid gap-3 px-5 py-4 sm:grid-cols-2">',
      '    <label class="text-xs font-bold text-blue-700">关联设备',
      '      <select name="deviceId" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"><option value="">正在加载设备台账...</option></select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">设备名称',
      '      <input name="deviceName" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none" required>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">规格型号',
      '      <input name="deviceModel" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">设备类型',
      '      <input name="deviceCategory" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">生产厂商/站点',
      '      <input name="deviceManufacturer" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">所属区域',
      '      <input name="deviceArea" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">使用部门',
      '      <input name="deviceDepartment" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">运行状态',
      '      <input name="deviceRunningStatus" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">最近检修',
      '      <input name="deviceLastInspectionAt" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">下次保养',
      '      <input name="deviceNextMaintenanceAt" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm text-slate-600 focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">设备说明',
      '      <textarea name="deviceDescription" rows="2" readonly class="mt-1 w-full rounded-lg border border-gray-200 bg-slate-50 px-3 py-2 text-sm leading-6 text-slate-600 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">工单标题',
      '      <input name="title" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">任务状态',
      '      <select name="status" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">优先级',
      '      <select name="priority" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">责任班组（请在工单分派页面维护）',
      '      <select name="contact" disabled class="mt-1 w-full rounded-lg border border-gray-200 bg-gray-50 px-3 py-2 text-sm text-gray-500"></select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">来源',
      '      <select name="source" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">联系电话',
      '      <input name="contactPhone" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">联系邮箱',
      '      <input name="contactEmail" type="email" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">故障描述',
      '      <textarea name="problemDesc" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none" required></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">故障现象',
      '      <textarea name="faultPhenomenon" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">智能判断',
      '      <textarea name="aiFaultCause" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">人工复核',
      '      <textarea name="manualFaultCause" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">根因说明',
      '      <textarea name="rootCauseNarrative" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none" placeholder="人工核对后的根因说明"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">实际处置过程',
      '      <textarea name="repairActionNarrative" rows="4" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none" placeholder="实际操作、复测参数和备件批次"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">维修结果',
      '      <textarea name="repairResult" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">验证结果',
      '      <textarea name="verificationResult" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">人工确认人',
      '      <input name="confirmedBy" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">诊断来源',
      '      <input name="diagnosisSource" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700">更换材料',
      '      <input name="replaceMaterials" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">',
      '    </label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">处理补充说明',
      '      <textarea name="record" rows="4" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea>',
      '    </label>',
      '  </form>',
      '  <div id="adminOrderEditMessage" class="hidden border-t border-gray-100 px-5 py-3 text-xs font-semibold"></div>',
      '  <div class="flex items-center justify-end gap-2 border-t border-gray-100 px-5 py-4">',
      '    <button type="button" data-admin-order-edit-close class="focus-ring rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-bold text-slate-600 hover:bg-slate-50">取消</button>',
      '    <button id="adminOrderEditSubmit" type="submit" form="adminOrderEditForm" class="focus-ring rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700"><i class="fa-solid fa-floppy-disk mr-1.5"></i>保存</button>',
      '  </div>',
      '</div>'
    ].join('');
    root.appendChild(modal);
  }

  const form = document.getElementById('adminOrderEditForm');
  const message = document.getElementById('adminOrderEditMessage');
  const submit = document.getElementById('adminOrderEditSubmit');

  if (!form || !message || !submit) return;

  form.elements.status.innerHTML = statuses.map(function(item) { return '<option value="' + escapeHtml(item) + '">' + escapeHtml(item) + '</option>'; }).join('');
  form.elements.priority.innerHTML = priorities.map(function(item) { return '<option value="' + escapeHtml(item) + '">' + escapeHtml(item) + '</option>'; }).join('');
  form.elements.contact.innerHTML = teams.map(function(item) { return '<option value="' + escapeHtml(item) + '">' + escapeHtml(item) + '</option>'; }).join('');
    form.elements.source.innerHTML = sources.map(function(item) { return '<option value="' + escapeHtml(item.value) + '">' + escapeHtml(item.label) + '</option>'; }).join('');

  function showMessage(text, type) {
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
    message.classList.add('hidden');
  }

  function openModal() {
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
    window.setTimeout(function() {
      const first = form.querySelector('input, textarea, select');
      if (first) first.focus();
    }, 0);
  }

  function closeModal() {
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    hideMessage();
    form.reset();
    activeId = '';
  }

  function normalizeDevice(item) {
    const source = item || {};
    return {
      id: String(source.id || source.deviceId || ''),
      code: firstText(source.deviceCode, source.code),
      name: firstText(source.deviceName, source.name),
      model: firstText(source.model, source.deviceModel),
      category: firstText(source.type, source.category),
      manufacturer: firstText(source.manufacturer),
      area: firstText(source.area, source.region, source.manufacturer),
      department: firstText(source.department, source.dept),
      runningStatus: firstText(source.runningStatus, source.statusText, source.deviceStatus, Number(source.status) === 0 ? '停用' : ''),
      lastInspectionAt: firstText(source.lastInspectionAt, source.lastRepair),
      nextMaintenanceAt: firstText(source.nextMaintenanceAt, source.nextMaintenance),
      description: firstText(source.description, source.deviceDescription, source.remark)
    };
  }

  function findDevice(id) {
    const key = String(id || '');
    return devices.find(function(device) { return key && String(device.id) === key; }) || null;
  }

  function renderDeviceOptions(selectedId) {
    const select = form.elements.deviceId;
    if (!select) return;
    const current = String(selectedId || select.value || '');
    const options = ['<option value="">请选择设备台账中的设备</option>'];
    devices.forEach(function(device) {
      const label = [device.name || '未命名设备', device.code || device.id, device.model].filter(Boolean).join(' · ');
      options.push('<option value="' + escapeHtml(device.id) + '">' + escapeHtml(label) + '</option>');
    });
    if (current && !findDevice(current)) {
      options.push('<option value="' + escapeHtml(current) + '">当前工单关联设备（详情未加载）</option>');
    }
    select.innerHTML = options.join('');
    select.value = current;
    select.required = mode === 'create';
  }

  function setReadOnly(name, readOnly) {
    const node = form.elements[name];
    if (!node) return;
    node.readOnly = readOnly;
    node.classList.toggle('bg-slate-50', readOnly);
    node.classList.toggle('text-slate-600', readOnly);
    node.classList.toggle('bg-white', !readOnly);
  }

  function setDeviceFieldState(device) {
    const linked = Boolean(device);
    ['deviceName', 'deviceModel', 'deviceCategory', 'deviceManufacturer', 'deviceArea', 'deviceDepartment',
      'deviceRunningStatus', 'deviceLastInspectionAt', 'deviceNextMaintenanceAt', 'deviceDescription']
      .forEach(function(name) { setReadOnly(name, linked); });
    form.elements.deviceName.required = !linked;
  }

  function applyDeviceFields(device) {
    if (!device) {
      setDeviceFieldState(null);
      ['deviceCategory', 'deviceManufacturer', 'deviceArea', 'deviceDepartment', 'deviceRunningStatus',
        'deviceLastInspectionAt', 'deviceNextMaintenanceAt', 'deviceDescription'].forEach(function(name) {
        if (form.elements[name]) form.elements[name].value = '';
      });
      return;
    }
    form.elements.deviceName.value = device.name || '';
    form.elements.deviceModel.value = device.model || '';
    form.elements.deviceCategory.value = device.category || '';
    form.elements.deviceManufacturer.value = device.manufacturer || '';
    form.elements.deviceArea.value = device.area || '';
    form.elements.deviceDepartment.value = device.department || '';
    form.elements.deviceRunningStatus.value = device.runningStatus || '';
    form.elements.deviceLastInspectionAt.value = device.lastInspectionAt || '';
    form.elements.deviceNextMaintenanceAt.value = device.nextMaintenanceAt || '';
    form.elements.deviceDescription.value = device.description || '';
    const autoTitle = device.name ? device.name + ' 故障工单' : '';
    if (autoTitle && (!form.elements.title.value.trim() || form.elements.title.value === lastAutoTitle)) {
      form.elements.title.value = autoTitle;
    }
    lastAutoTitle = autoTitle;
    setDeviceFieldState(device);
  }

  async function loadDevices() {
    if (deviceLoadPromise) return deviceLoadPromise;
    deviceLoadPromise = window.MaintenanceApi.getDevices()
      .then(function(response) {
        const rows = unwrap(response);
        devices = (Array.isArray(rows) ? rows : []).map(normalizeDevice).filter(function(device) { return device.id; });
        renderDeviceOptions(form.elements.deviceId.value);
        applyDeviceFields(findDevice(form.elements.deviceId.value));
        return devices;
      })
      .catch(function(error) {
        showMessage(error && error.message ? error.message : '设备台账加载失败，请稍后重试。', 'error');
        throw error;
      })
      .finally(function() { deviceLoadPromise = null; });
    return deviceLoadPromise;
  }

  form.elements.deviceId.addEventListener('change', function() {
    const device = findDevice(form.elements.deviceId.value);
    if (!device) lastAutoTitle = '';
    applyDeviceFields(device);
  });

  function fillForm(data) {
    renderDeviceOptions(data.deviceId || '');
    form.elements.deviceId.value = data.deviceId || '';
    form.elements.deviceName.value = firstText(data.deviceName, data.device);
    form.elements.deviceModel.value = firstText(data.deviceModel, data.model);
    form.elements.deviceCategory.value = firstText(data.deviceCategory, data.category);
    form.elements.deviceManufacturer.value = firstText(data.deviceManufacturer, data.manufacturer);
    form.elements.deviceArea.value = firstText(data.deviceArea, data.area);
    form.elements.deviceDepartment.value = firstText(data.deviceDepartment, data.department);
    form.elements.deviceRunningStatus.value = firstText(data.deviceRunningStatus, data.runningStatus);
    form.elements.deviceLastInspectionAt.value = firstText(data.deviceLastInspectionAt, data.lastInspectionAt);
    form.elements.deviceNextMaintenanceAt.value = firstText(data.deviceNextMaintenanceAt, data.nextMaintenanceAt);
    form.elements.deviceDescription.value = firstText(data.deviceDescription, data.description);
    form.elements.title.value = firstText(data.title, firstText(data.deviceName, data.device) ? firstText(data.deviceName, data.device) + ' 故障工单' : '');
    setSelectValue(form.elements.status, firstText(data.status, '待处理'));
    setSelectValue(form.elements.priority, firstText(data.priority, '中'));
    setSelectValue(form.elements.contact, firstText(data.contact, data.team, '未分配'));
    setSelectValue(form.elements.source, firstText(data.source, '人工创建'));
    form.elements.contactPhone.value = firstText(data.contactPhone);
    form.elements.contactEmail.value = firstText(data.contactEmail);
    form.elements.problemDesc.value = firstText(data.problemDesc, data.fault, data.faultPhenomenon);
    form.elements.faultPhenomenon.value = firstText(data.faultPhenomenon, data.problemDesc, data.fault);
    form.elements.aiFaultCause.value = firstText(data.aiFaultCause, data.aiJudgement);
    form.elements.manualFaultCause.value = firstText(data.manualFaultCause);
    form.elements.rootCauseNarrative.value = firstText(data.rootCauseNarrative, data.manualFaultCause);
    form.elements.repairActionNarrative.value = firstText(data.repairActionNarrative, data.record);
    form.elements.repairResult.value = firstText(data.repairResult, data.finalResult);
    form.elements.verificationResult.value = firstText(data.verificationResult);
    form.elements.confirmedBy.value = firstText(data.confirmedBy);
    form.elements.diagnosisSource.value = firstText(data.diagnosisSource, data.source === 'AI 生成' ? '大模型知识库查询' : '人工诊断');
    form.elements.replaceMaterials.value = firstText(data.replaceMaterials);
    form.elements.record.value = firstText(data.record);
    applyDeviceFields(findDevice(form.elements.deviceId.value));
    setDeviceFieldState(findDevice(form.elements.deviceId.value));
  }

  function queryDefaults() {
    const params = new URLSearchParams(window.location.search);
    return {
      deviceId: params.get('deviceId') || '',
      title: params.get('title') || '',
      problemDesc: params.get('content') || '',
      faultPhenomenon: params.get('content') || '',
      status: '待处理',
      priority: '中',
      contact: '未分配',
      source: '人工创建',
      diagnosisSource: '人工诊断'
    };
  }

  function snapshotFromPayload(data) {
    const metadata = data && data.metadata;
    const parsed = typeof metadata === 'string' ? (() => {
      try { return JSON.parse(metadata); } catch { return {}; }
    })() : metadata;
    return parsed && typeof parsed === 'object' && parsed.deviceSnapshot && typeof parsed.deviceSnapshot === 'object'
      ? parsed.deviceSnapshot
      : {};
  }

  function normalizeDetail(detail, summary) {
    const data = detail && typeof detail === 'object' ? detail : {};
    const base = summary || {};
    const snapshot = snapshotFromPayload(data);
    return {
      id: firstText(data.id, data.databaseId, base.id),
      code: firstText(data.code, data.workOrderNo, base.code, base.id),
      deviceId: firstText(data.deviceId, base.deviceId),
      title: firstText(data.title, base.title),
      deviceName: firstText(data.deviceName, data.device, base.deviceName, base.device),
      deviceModel: firstText(data.deviceModel, data.model, base.deviceModel),
      deviceCategory: firstText(data.deviceCategory, snapshot.category),
      deviceManufacturer: firstText(data.deviceManufacturer, snapshot.manufacturer),
      deviceArea: firstText(data.deviceArea, snapshot.area),
      deviceDepartment: firstText(data.deviceDepartment, snapshot.department),
      deviceRunningStatus: firstText(data.deviceRunningStatus, snapshot.runningStatus),
      deviceLastInspectionAt: firstText(data.deviceLastInspectionAt, snapshot.lastInspectionAt),
      deviceNextMaintenanceAt: firstText(data.deviceNextMaintenanceAt, snapshot.nextMaintenanceAt),
      deviceDescription: firstText(data.deviceDescription, snapshot.description),
      problemDesc: firstText(data.problemDesc, data.fault, base.problemDesc, base.fault),
      faultPhenomenon: firstText(data.faultPhenomenon, data.problemDesc, base.faultPhenomenon, base.problemDesc, base.fault),
      status: window.AifixWorkOrderStatus?.normalize(
        firstText(data.status, base.status, '待处理'),
        firstText(data.acceptedAt, base.acceptedAt)
      ) || firstText(data.status, base.status, '待处理'),
      priority: firstText(data.priority, base.priority, '中'),
      contact: firstText(data.assignedTeam, data.contact, data.team, base.assignedTeam, base.contact, base.team, '未分配'),
      contactPhone: firstText(data.contactPhone, base.contactPhone),
      contactEmail: firstText(data.contactEmail, base.contactEmail),
      source: firstText(data.source, base.source, '人工创建'),
      aiFaultCause: firstText(data.aiFaultCause, data.aiJudgement, base.aiFaultCause),
      manualFaultCause: firstText(data.manualFaultCause, base.manualFaultCause),
      rootCauseNarrative: firstText(data.rootCauseNarrative, base.rootCauseNarrative),
      repairActionNarrative: firstText(data.repairActionNarrative, base.repairActionNarrative),
      repairResult: firstText(data.repairResult, data.finalResult, base.repairResult),
      verificationResult: firstText(data.verificationResult, base.verificationResult),
      confirmedBy: firstText(data.confirmedBy, base.confirmedBy),
      diagnosisSource: firstText(data.diagnosisSource, base.diagnosisSource),
      replaceMaterials: firstText(data.replaceMaterials, base.replaceMaterials),
      record: firstText(data.record, base.record)
    };
  }

  function extractRowSummary(row) {
    const cells = Array.from(row.children || []);
    const detail = row.querySelector('[data-order-detail]');
    const deviceCell = cells[1] || null;
    const device = deviceCell?.querySelector('.font-bold')?.textContent?.trim() || '';
    const fault = deviceCell?.querySelector('.text-slate-500')?.textContent?.trim() || '';
    const record = deviceCell?.querySelector('.text-indigo-600')?.textContent?.trim() || '';
    return {
      id: detail?.dataset.orderDetail || cells[0]?.textContent?.trim() || '',
      code: cells[0]?.textContent?.trim() || '',
      title: device ? device + ' 故障工单' : '',
      deviceName: device,
      problemDesc: fault,
      fault,
      record: record === '暂无处理补充说明' ? '' : record,
      priority: cells[2]?.textContent?.trim() || '中',
      status: cells[3]?.textContent?.trim() || '待处理',
      contact: cells[4]?.textContent?.trim() || '未分配'
    };
  }

  function openCreate() {
    mode = 'create';
    activeId = '';
    document.getElementById('adminOrderEditTitle').textContent = '新增工单';
    document.getElementById('adminOrderEditSubtitle').textContent = '创建后会写入真实工单列表，并同步到员工端。';
    lastAutoTitle = '';
    fillForm(queryDefaults());
    hideMessage();
    openModal();
    void loadDevices();
  }

  async function openEdit(id, summary) {
    mode = 'edit';
    activeId = id || summary?.id || '';
    document.getElementById('adminOrderEditTitle').textContent = '编辑工单';
    document.getElementById('adminOrderEditSubtitle').textContent = firstText(summary?.code, summary?.id, activeId);
    fillForm(normalizeDetail({}, summary));
    openModal();
    void loadDevices();
    showMessage('正在加载工单详情...', 'info');
    try {
      const detail = unwrap(await window.MaintenanceApi.getWorkOrderDetail(activeId));
      fillForm(normalizeDetail(detail, summary));
      hideMessage();
    } catch (error) {
      showMessage(error && error.message ? error.message : '工单详情加载失败，当前展示列表摘要。', 'error');
    }
  }

  function ensureOrderEditButtons() {
    if (!tableBody) return;
    Array.from(tableBody.querySelectorAll('tr')).forEach(function(row) {
      const detailButton = row.querySelector('[data-order-detail]');
      if (!detailButton) return;
      const actionCell = detailButton.closest('td') || row.lastElementChild;
      if (!actionCell || actionCell.querySelector('[data-order-edit]')) return;
      const button = document.createElement('button');
      button.type = 'button';
      button.dataset.orderEdit = detailButton.dataset.orderDetail || '';
      button.className = 'ml-2 focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex';
      button.textContent = '编辑';
      actionCell.appendChild(button);
    });
  }

  function ensureDetailEditButton() {
    const closeButton = document.querySelector('[data-order-detail-close]');
    if (!closeButton || document.querySelector('[data-order-detail-edit]')) return;
    const button = document.createElement('button');
    button.type = 'button';
    button.dataset.orderDetailEdit = 'true';
    button.className = 'focus-ring btn-primary rounded-lg px-3 py-2 text-xs font-bold';
    button.innerHTML = '<i class="fa-solid fa-pen-to-square mr-1.5"></i>编辑';
    closeButton.parentElement.insertBefore(button, closeButton);
  }

  function refreshLists() {
    const refreshBtn = document.getElementById('refreshBtn');
    if (refreshBtn) refreshBtn.click();
  }

  function syncVisibleDetail(payload) {
    const detailModal = document.getElementById('orderDetailModal');
    if (!detailModal || detailModal.classList.contains('hidden')) return;
    const acceptedAt = firstText(payload.acceptedAt, form.elements.acceptedAt?.value);
    const status = window.AifixWorkOrderStatus?.normalize(
      firstText(payload.status, form.elements.status.value), acceptedAt
    ) || firstText(payload.status, form.elements.status.value);
    const priority = firstText(payload.priority, form.elements.priority.value);
    const team = firstText(payload.contact, payload.team, form.elements.contact.value);
    const progress = progressByStatus(status, acceptedAt);
    const setText = function(id, value) {
      const node = document.getElementById(id);
      if (node) node.textContent = value || '-';
    };
    const chip = document.getElementById('orderDetailStatusChip');
    if (chip) {
      chip.className = 'chip ' + statusChipClass(status);
      chip.textContent = status;
    }
    setText('orderDetailTitle', firstText(payload.title, form.elements.title.value));
    setText('orderDetailSubtitle', firstText(payload.deviceName, form.elements.deviceName.value) + ' · ' + priority + '优先级 · ' + team);
    setText('orderDetailProblem', firstText(payload.problemDesc, form.elements.problemDesc.value));
    setText('orderDetailRecord', firstText(payload.record, form.elements.record.value, '暂无处理补充说明'));
    setText('orderDetailDevice', firstText(payload.deviceName, form.elements.deviceName.value));
    setText('orderDetailPriority', priority);
    setText('orderDetailTeam', team);
    setText('orderDetailContact', team);
    setText('orderDetailPhone', firstText(payload.contactPhone, form.elements.contactPhone.value));
    setText('orderDetailSource', firstText(payload.source, form.elements.source.value));
    setText('orderDetailDiagnosisSource', firstText(payload.diagnosisSource, form.elements.diagnosisSource.value));
    setText('orderDetailAiCause', firstText(payload.aiFaultCause, form.elements.aiFaultCause.value, '暂无 智能判断'));
    setText('orderDetailManualCause', firstText(payload.manualFaultCause, form.elements.manualFaultCause.value, '暂无人工复核'));
    setText('orderDetailMaterials', firstText(payload.replaceMaterials, form.elements.replaceMaterials.value, '暂无更换材料'));
    setText('orderDetailProgressText', progress + '%');
    const bar = document.getElementById('orderDetailProgressBar');
    if (bar) bar.style.width = progress + '%';
    const assignTeam = document.getElementById('orderAssignTeam');
    const assignStatus = document.getElementById('orderAssignStatus');
    const assignRecord = document.getElementById('orderAssignRecord');
    if (assignTeam) setSelectValue(assignTeam, team);
    if (assignStatus) setSelectValue(assignStatus, status);
    if (assignRecord) assignRecord.value = firstText(payload.record, form.elements.record.value);
  }

  document.addEventListener('click', function(event) {
    const detailButton = event.target.closest('[data-order-detail]');
    if (detailButton) {
      lastDetailKey = detailButton.dataset.orderDetail || '';
    }

    const createButton = event.target.closest('[data-create-type="order"]');
    if (createButton) {
      event.preventDefault();
      event.stopPropagation();
      event.stopImmediatePropagation();
      openCreate();
      return;
    }

    const editButton = event.target.closest('[data-order-edit]');
    if (editButton) {
      event.preventDefault();
      event.stopPropagation();
      event.stopImmediatePropagation();
      const row = editButton.closest('tr');
      openEdit(editButton.dataset.orderEdit || '', row ? extractRowSummary(row) : {});
      return;
    }

    const detailEditButton = event.target.closest('[data-order-detail-edit]');
    if (detailEditButton) {
      event.preventDefault();
      event.stopPropagation();
      event.stopImmediatePropagation();
      const id = lastDetailKey || document.getElementById('orderDetailCode')?.textContent?.trim() || '';
      openEdit(id, {
        id,
        code: document.getElementById('orderDetailCode')?.textContent?.trim() || id,
        title: document.getElementById('orderDetailTitle')?.textContent?.trim() || '',
        deviceName: document.getElementById('orderDetailDevice')?.textContent?.trim() || '',
        priority: document.getElementById('orderDetailPriority')?.textContent?.trim() || '',
        status: document.getElementById('orderDetailStatusChip')?.textContent?.trim() || '',
        contact: document.getElementById('orderDetailTeam')?.textContent?.trim() || '',
        problemDesc: document.getElementById('orderDetailProblem')?.textContent?.trim() || '',
        record: document.getElementById('orderDetailRecord')?.textContent?.trim() || ''
      });
    }
  }, true);

  modal.addEventListener('click', function(event) {
    if (event.target === modal || event.target.closest('[data-admin-order-edit-close]')) {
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
    const payload = Object.fromEntries(new FormData(form).entries());
    submit.disabled = true;
    try {
      const response = mode === 'create'
        ? await window.MaintenanceApi.createWorkOrder(payload)
        : await window.MaintenanceApi.updateWorkOrder(activeId, payload);
      const saved = unwrap(response) || payload;
      syncVisibleDetail(Object.assign({}, payload, saved));
      window.dispatchEvent(new CustomEvent('aifix:work-order-updated', { detail: { id: activeId } }));
      showMessage(mode === 'create' ? '工单已新增，正在刷新列表。' : '工单已保存，正在刷新列表。', 'success');
      showPageFeedback(mode === 'create' ? '工单已新增' : '工单已更新', 'success');
      refreshLists();
      window.setTimeout(closeModal, 450);
    } catch (error) {
      showMessage(error && error.message ? error.message : '保存工单失败。', 'error');
      showPageFeedback('工单保存失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      submit.disabled = false;
    }
  });

  ensureOrderEditButtons();
  ensureDetailEditButton();
  if (tableBody) {
    new MutationObserver(ensureOrderEditButtons).observe(tableBody, { childList: true, subtree: true });
  }
});
`;

const adminOrderDetailSyncScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;
  let currentDetailId = '';
  let loading = false;

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char];
    });
  }

  function parseJson(value, fallback) {
    if (value == null || value === '') return fallback;
    if (typeof value === 'object') return value;
    try { return JSON.parse(value); } catch (_) { return fallback; }
  }

  function firstText() {
    for (let index = 0; index < arguments.length; index += 1) {
      const value = arguments[index];
      if (value !== undefined && value !== null && String(value).trim()) return String(value).trim();
    }
    return '';
  }

  function setText(id, value, fallback) {
    const node = document.getElementById(id);
    if (node) node.textContent = firstText(value, fallback, '-');
  }

  function progressOf(detail) {
    const normalized = window.AifixWorkOrderStatus?.normalize(detail.status, detail.acceptedAt) || detail.status;
    return window.AifixWorkOrderStatus?.progress(normalized, detail.progress, detail.acceptedAt) ?? Number(detail.progress || 0);
  }

  function renderSop(detail) {
    const root = document.getElementById('orderDetailSop');
    if (!root) return;
    const steps = Array.isArray(detail.aiSteps) ? detail.aiSteps : [];
    const completed = steps.filter(function(step) { return step && typeof step === 'object' ? Boolean(step.completed || step.checked || step.done) : false; }).length;
    setText('orderDetailSopSummary', steps.length ? completed + ' / ' + steps.length + ' 已完成' : '暂无步骤');
    if (!steps.length) {
      root.innerHTML = '<p class="rounded-lg border border-dashed border-gray-200 px-4 py-5 text-center text-xs text-slate-400">员工端尚未保存 SOP 作业步骤</p>';
      return;
    }
    root.innerHTML = steps.map(function(raw, index) {
      const step = raw && typeof raw === 'object' ? raw : { title: String(raw || '') };
      const done = Boolean(step.completed || step.checked || step.done);
      const title = firstText(step.title, step.name, step.content, '步骤 ' + (index + 1));
      const content = firstText(step.content, step.description);
      const measurement = firstText(step.measurement, step.measurementValue, step.result, step.value);
      const risk = firstText(step.risk, step.riskLevel);
      return '<div class="flex gap-3 rounded-lg border border-gray-100 bg-slate-50/70 p-3">' +
        '<span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full ' + (done ? 'bg-green-100 text-green-700' : 'bg-white text-slate-500') + ' text-xs font-black">' + (done ? '<i class="fa-solid fa-check"></i>' : (index + 1)) + '</span>' +
        '<div class="min-w-0 flex-1"><div class="flex flex-wrap items-center gap-2"><b class="text-sm text-slate-800">' + escapeHtml(title) + '</b>' +
        (step.required ? '<span class="chip chip-orange">必做</span>' : '') + (risk ? '<span class="chip chip-gray">风险 ' + escapeHtml(risk) + '</span>' : '') + '</div>' +
        (content && content !== title ? '<p class="mt-1 text-xs leading-5 text-slate-500">' + escapeHtml(content) + '</p>' : '') +
        (measurement ? '<p class="mt-1 text-xs font-semibold text-blue-700">实测：' + escapeHtml(measurement) + '</p>' : '') + '</div></div>';
    }).join('');
  }

  function renderEvidence(detail) {
    setText('orderDetailFaultPhenomenon', firstText(detail.faultPhenomenon, detail.problemDesc), '员工端尚未补充故障现象');
    const root = document.getElementById('orderDetailEvidence');
    if (!root) return;
    const images = Array.isArray(detail.resultImages) ? detail.resultImages : [];
    if (!images.length) {
      root.innerHTML = '<p class="col-span-full rounded-lg border border-dashed border-gray-200 px-4 py-5 text-center text-xs text-slate-400">暂无现场影像凭证</p>';
      return;
    }
    root.innerHTML = images.map(function(item, index) {
      const url = typeof item === 'string' ? item : firstText(item.url, item.fileUrl, item.src);
      const note = typeof item === 'object' ? firstText(item.note, item.description, item.name) : '';
      if (!url) return '';
      return '<a href="' + escapeHtml(url) + '" target="_blank" rel="noopener" class="group overflow-hidden rounded-lg border border-gray-100 bg-slate-50">' +
        '<img src="' + escapeHtml(url) + '" alt="现场凭证 ' + (index + 1) + '" class="h-28 w-full object-cover transition-transform duration-200 group-hover:scale-[1.02]" />' +
        '<span class="block truncate px-2 py-2 text-[11px] text-slate-500">' + escapeHtml(note || ('现场凭证 ' + (index + 1))) + '</span></a>';
    }).join('');
  }

  function renderDisposal(detail) {
    const root = document.getElementById('orderDetailDisposal');
    if (!root) return;
    const event = detail.maintenanceEvent || {};
    const rows = [
      ['根因说明', firstText(detail.rootCauseNarrative, detail.manualFaultCause, event.rootCause)],
      ['实际处置', firstText(detail.repairActionNarrative, event.repairAction, detail.record)],
      ['维修结果', firstText(detail.repairResult, detail.finalResult)],
      ['验证结果', firstText(detail.verificationResult)],
      ['标准分类', [firstText(detail.rootCauseCode, event.rootCauseCode), firstText(detail.repairActionCode, event.repairActionCode)].filter(Boolean).join(' / ')],
      ['人工确认', [firstText(detail.confirmedBy), firstText(event.updatedAt, event.createdAt)].filter(Boolean).join(' · ')]
    ];
    root.innerHTML = rows.map(function(row, index) {
      return '<div class="' + (index < 4 ? 'sm:col-span-2 ' : '') + 'rounded-lg border border-gray-100 bg-slate-50 p-3">' +
        '<span class="text-[11px] font-bold text-slate-500">' + escapeHtml(row[0]) + '</span>' +
        '<p class="mt-1 whitespace-pre-wrap text-sm leading-6 text-slate-700">' + escapeHtml(row[1] || '尚未填写') + '</p></div>';
    }).join('');
  }

  function renderParts(detail) {
    const root = document.getElementById('orderDetailParts');
    if (!root) return;
    const rows = Array.isArray(detail.sparePartTransactions) ? detail.sparePartTransactions : [];
    setText('orderDetailPartsSummary', rows.length ? rows.length + ' 条流水' : '暂无流水');
    if (!rows.length) {
      const fallback = firstText(detail.maintenanceEvent && detail.maintenanceEvent.spareParts, detail.replaceMaterials);
      root.innerHTML = '<p class="px-4 py-5 text-center text-xs text-slate-400">' + escapeHtml(fallback ? '处置记录：' + fallback : '员工端尚未登记备件领退流水') + '</p>';
      return;
    }
    const typeLabels = { OUT: '领用', RETURN: '退库', IN: '入库', ADJUST: '盘点调整' };
    root.innerHTML = '<div class="overflow-x-auto"><table class="w-full text-left text-xs"><thead class="bg-slate-50 text-slate-500"><tr><th class="px-3 py-2">备件</th><th class="px-3 py-2">动作</th><th class="px-3 py-2">数量</th><th class="px-3 py-2">操作人</th><th class="px-3 py-2">时间</th></tr></thead><tbody>' +
      rows.map(function(row) { return '<tr class="border-t border-gray-100"><td class="px-3 py-2"><b class="text-slate-800">' + escapeHtml(firstText(row.partName, row.partCode)) + '</b><div class="text-[10px] text-slate-400">' + escapeHtml(firstText(row.partCode, row.specification)) + '</div></td><td class="px-3 py-2">' + escapeHtml(typeLabels[row.transactionType] || row.transactionType) + '</td><td class="px-3 py-2 font-bold">' + escapeHtml(row.quantity) + ' ' + escapeHtml(row.unit || '') + '</td><td class="px-3 py-2">' + escapeHtml(firstText(row.operatorName, '-')) + '</td><td class="px-3 py-2 text-slate-500">' + escapeHtml(firstText(row.createdAt, '-')) + '</td></tr>'; }).join('') +
      '</tbody></table></div>';
  }

  function renderRevisions(detail) {
    const root = document.getElementById('orderDetailRevisions');
    if (!root) return;
    const rows = Array.isArray(detail.revisions) ? detail.revisions : [];
    if (!rows.length) {
      root.innerHTML = '<p class="rounded-lg border border-dashed border-gray-200 px-4 py-5 text-center text-xs text-slate-400">暂无修订记录，后续 AI 生成与人工修正会在此留痕</p>';
      return;
    }
    const actionLabels = { AI_GENERATED: 'AI 生成', MANUAL_CORRECTION: '人工修正', CONFIRM: '人工复检', REOPEN: '重新待复检', UPDATE: '工单更新' };
    const fieldLabels = { status: '状态', faultPhenomenon: '故障现象', aiFaultCause: 'AI 判断', manualFaultCause: '人工判断', rootCauseNarrative: '根因说明', repairActionNarrative: '实际处置', repairResult: '维修结果', verificationResult: '验证结果', replaceMaterials: '更换材料', record: '补充说明', resultImages: '影像凭证', aiSteps: 'SOP 步骤' };
    root.innerHTML = rows.map(function(row) {
      const changed = parseJson(row.changedFields, {});
      const fields = Object.keys(changed || {});
      const action = firstText(actionLabels[row.action], row.action, '工单更新');
      const diff = fields.length ? fields.map(function(key) {
        const item = changed[key] || {};
        const before = typeof item.before === 'object' ? JSON.stringify(item.before) : firstText(item.before, '空');
        const after = typeof item.after === 'object' ? JSON.stringify(item.after) : firstText(item.after, '空');
        return '<div class="grid gap-1 border-t border-gray-100 py-2 sm:grid-cols-[90px_1fr] sm:gap-3"><b class="text-slate-600">' + escapeHtml(fieldLabels[key] || key) + '</b><div><p class="line-clamp-2 text-slate-400">修改前：' + escapeHtml(before) + '</p><p class="line-clamp-2 text-slate-700">修改后：' + escapeHtml(after) + '</p></div></div>';
      }).join('') : '<p class="py-2 text-slate-500">复检状态已更新</p>';
      return '<details class="rounded-lg border border-gray-100 bg-slate-50/70 px-3 py-2"><summary class="cursor-pointer list-none"><div class="flex flex-wrap items-center justify-between gap-2"><div><span class="chip ' + (row.action === 'AI_GENERATED' ? 'chip-blue' : row.action === 'CONFIRM' ? 'chip-green' : 'chip-orange') + '">' + escapeHtml(action) + '</span><b class="ml-2 text-xs text-slate-700">' + escapeHtml(firstText(row.actorName, '系统')) + '</b></div><time class="text-[11px] text-slate-400">' + escapeHtml(firstText(row.createdAt, '-')) + '</time></div>' + (row.comment ? '<p class="mt-2 text-xs text-slate-500">' + escapeHtml(row.comment) + '</p>' : '') + '</summary><div class="mt-2 text-xs">' + diff + '</div></details>';
    }).join('');
  }

  function renderCore(detail) {
    const status = window.AifixWorkOrderStatus?.normalize(detail.status, detail.acceptedAt) || firstText(detail.status, '待处理');
    const progress = progressOf(detail);
    setText('orderDetailCode', firstText(detail.code, detail.id));
    setText('orderDetailTitle', detail.title, '工单详情');
    setText('orderDetailSubtitle', [firstText(detail.deviceName), firstText(detail.priority, '中') + '优先级', firstText(detail.assignedTeam, detail.contact, '未分配')].filter(Boolean).join(' · '));
    setText('orderDetailDevice', detail.deviceName);
    setText('orderDetailPriority', detail.priority);
    setText('orderDetailTeam', firstText(detail.assignedTeam, detail.contact));
    setText('orderDetailSubmitTime', detail.submitTime);
    setText('orderDetailContact', detail.contact);
    setText('orderDetailPhone', detail.contactPhone);
    setText('orderDetailSource', detail.source);
    setText('orderDetailDiagnosisSource', detail.diagnosisSource);
    setText('orderDetailProblem', firstText(detail.problemDesc, detail.faultPhenomenon));
    setText('orderDetailAiCause', detail.aiFaultCause, '暂无智能判断');
    setText('orderDetailManualCause', detail.manualFaultCause, '暂无人工复核');
    setText('orderDetailMaterials', firstText(detail.replaceMaterials, detail.maintenanceEvent && detail.maintenanceEvent.spareParts), '暂无更换材料');
    setText('orderDetailRecord', detail.record, '暂无处理补充说明');
    setText('orderDetailProgressText', progress + '%');
    const bar = document.getElementById('orderDetailProgressBar');
    if (bar) bar.style.width = progress + '%';
    const chip = document.getElementById('orderDetailStatusChip');
    if (chip) { chip.textContent = status; chip.className = 'chip ' + (['已完成', '已关闭'].includes(status) ? 'chip-green' : ['处理中', '待确认'].includes(status) ? 'chip-blue' : 'chip-orange'); }
    const reviewStatus = firstText(detail.reviewStatus, '待复检');
    ['orderDetailReviewChip', 'orderReviewStatusText'].forEach(function(id) {
      const node = document.getElementById(id);
      if (node) { node.textContent = reviewStatus; node.className = 'chip ' + (reviewStatus === '已复检' ? 'chip-green' : 'chip-orange'); }
    });
    const comment = document.getElementById('orderReviewComment');
    if (comment && document.activeElement !== comment) comment.value = firstText(detail.reviewComment);
    setText('orderDetailSyncedAt', new Date().toLocaleString('zh-CN', { hour12: false }));
    const assignStatus = document.getElementById('orderAssignStatus');
    if (assignStatus) {
      if (!Array.from(assignStatus.options).some(function(option) { return option.value === status; })) assignStatus.add(new Option(status, status));
      assignStatus.value = status;
    }
  }

  function renderDetail(detail) {
    renderCore(detail);
    renderSop(detail);
    renderEvidence(detail);
    renderDisposal(detail);
    renderParts(detail);
    renderRevisions(detail);
  }

  async function syncDetail(force) {
    const modal = document.getElementById('orderDetailModal');
    if (!currentDetailId || !modal || modal.classList.contains('hidden') || (loading && !force)) return;
    loading = true;
    try {
      const detail = unwrap(await window.MaintenanceApi.getWorkOrderDetail(currentDetailId));
      if (detail && typeof detail === 'object') renderDetail(detail);
    } catch (error) {
      setText('orderDetailSyncedAt', '同步失败');
      console.warn('[admin-order-detail] 同步失败:', error);
    } finally {
      loading = false;
    }
  }

  async function saveReview(action) {
    if (!currentDetailId) return;
    const comment = document.getElementById('orderReviewComment');
    const confirm = document.getElementById('orderReviewConfirm');
    const reopen = document.getElementById('orderReviewReopen');
    if (confirm) confirm.disabled = true;
    if (reopen) reopen.disabled = true;
    try {
      await window.MaintenanceApi.updateWorkOrder(currentDetailId, {
        reviewAction: action,
        reviewStatus: action === 'CONFIRM' ? '已复检' : '待复检',
        reviewComment: comment ? comment.value.trim() : ''
      });
      await syncDetail(true);
      const feedback = document.getElementById('feedback');
      if (feedback) { feedback.className = 'rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm font-semibold text-green-700'; feedback.textContent = action === 'CONFIRM' ? '人工复检已确认，并已写入修订留痕。' : '工单已重新标记为待复检。'; feedback.classList.remove('hidden'); }
    } catch (error) {
      window.alert(error && error.message ? error.message : '人工复检保存失败');
    } finally {
      if (confirm) confirm.disabled = false;
      if (reopen) reopen.disabled = false;
    }
  }

  document.addEventListener('click', function(event) {
    const trigger = event.target.closest('[data-order-detail]');
    if (trigger) {
      currentDetailId = trigger.dataset.orderDetail || '';
      window.setTimeout(function() { syncDetail(true); }, 50);
    }
  }, true);

  const reviewForm = document.getElementById('orderReviewForm');
  if (reviewForm) reviewForm.addEventListener('submit', function(event) { event.preventDefault(); saveReview('CONFIRM'); });
  const reopen = document.getElementById('orderReviewReopen');
  if (reopen) reopen.addEventListener('click', function() { saveReview('REOPEN'); });
  window.addEventListener('aifix:work-order-updated', function(event) {
    const id = event && event.detail ? String(event.detail.id || '') : '';
    if (!id || !currentDetailId || id === String(currentDetailId) || !document.getElementById('orderDetailModal')?.classList.contains('hidden')) syncDetail(true);
  });

  window.setInterval(function() { syncDetail(false); }, 8000);
});
`;

const adminAuditActionsScript = `
(function() {
  let pendingDeleteResolve = null;
  let deleteConfirmPreviousFocus = null;
  let deleteConfirmCloseTimer = 0;
  let auditBusy = false;

  function byId(id) {
    return document.getElementById(id);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2800);
  }

  async function adminRequest(method, path, data) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, data: data || {}, strict: true }
    );
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function refreshAdminData() {
    const refreshBtn = byId('refreshBtn');
    if (refreshBtn) refreshBtn.click();
  }

  function selectedAuditIds() {
    return Array.from(document.querySelectorAll('#auditTableBody [data-audit-select]:checked'))
      .map(function(node) { return node.dataset.auditSelect; })
      .filter(Boolean);
  }

  function polishAuditButtons() {
    document.querySelectorAll('[data-audit-action="approve"]').forEach(function(button) {
      if (button.dataset.adminAuditPolished === 'approve') return;
      button.dataset.adminAuditPolished = 'approve';
      button.innerHTML = '<i class="fa-solid fa-check mr-1"></i>通过';
      button.classList.add('text-green-700');
    });
    document.querySelectorAll('[data-audit-action="reject"]').forEach(function(button) {
      if (button.dataset.adminAuditPolished === 'reject') return;
      button.dataset.adminAuditPolished = 'reject';
      button.innerHTML = '<i class="fa-solid fa-ban mr-1"></i>驳回';
      button.classList.add('text-orange-700');
    });
    document.querySelectorAll('[data-audit-delete]').forEach(function(button) {
      if (button.dataset.adminAuditPolished === 'delete') return;
      button.dataset.adminAuditPolished = 'delete';
      button.innerHTML = '<i class="fa-solid fa-trash mr-1"></i>删除';
    });
  }

  window.updateAuditSelectionState = function() {
    const boxes = Array.from(document.querySelectorAll('#auditTableBody [data-audit-select]'));
    const checked = boxes.filter(function(box) { return box.checked; });
    const count = byId('auditSelectionCount');
    const selectAll = byId('auditSelectAll');
    if (count) count.textContent = '已选择 ' + checked.length + ' 项';
    if (selectAll) {
      selectAll.checked = boxes.length > 0 && checked.length === boxes.length;
      selectAll.indeterminate = checked.length > 0 && checked.length < boxes.length;
    }
    document.querySelectorAll('[data-audit-batch-action]').forEach(function(button) {
      button.disabled = checked.length === 0;
      button.classList.toggle('opacity-50', checked.length === 0);
      button.classList.toggle('cursor-not-allowed', checked.length === 0);
    });
    polishAuditButtons();
  };

  function actionFromStatus(status) {
    const text = String(status || '').toLowerCase();
    return text.includes('驳') || text.includes('reject') || text.includes('┏') ? 'reject' : 'approve';
  }

  async function reviewAudit(id, action) {
    if (!id) throw new Error('缺少审核记录 ID');
    if (action === 'reject') {
      return adminRequest('POST', '/experiences/' + encodeURIComponent(id) + '/reject', {
        reason: '管理员驳回',
        remark: '管理员端审核驳回'
      });
    }
    return adminRequest('POST', '/experiences/' + encodeURIComponent(id) + '/approve', {});
  }

  window.handleAudit = async function(id, status) {
    const action = actionFromStatus(status);
    try {
      await reviewAudit(id, action);
      showFeedback(action === 'approve' ? '审核已通过，员工端与知识库将同步更新。' : '审核已驳回，员工端状态将同步更新。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('审核操作失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  };

  function openDeleteConfirm(message, options) {
    const settings = options || {};
    const modal = byId('deleteConfirmModal');
    const panel = byId('deleteConfirmPanel');
    const title = byId('deleteConfirmTitle');
    const text = byId('deleteConfirmMessage');
    const hint = byId('deleteConfirmHint');
    const submitLabel = byId('deleteConfirmSubmitLabel');
    const submit = byId('deleteConfirmSubmit');
    if (!modal) return Promise.resolve(false);
    window.clearTimeout(deleteConfirmCloseTimer);
    if (pendingDeleteResolve) pendingDeleteResolve(false);
    deleteConfirmPreviousFocus = document.activeElement;
    if (title) title.textContent = settings.title || '确认删除所选数据';
    if (text) text.textContent = message;
    if (hint) hint.textContent = settings.hint || '删除后数据将从当前管理列表移除，请确认不再需要保留。';
    if (submitLabel) submitLabel.textContent = settings.confirmLabel || '确认删除';
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
    window.requestAnimationFrame(function() {
      if (panel) {
        panel.classList.remove('scale-[0.97]', 'opacity-0');
        panel.classList.add('scale-100', 'opacity-100');
      }
      if (submit) submit.focus();
    });
    return new Promise(function(resolve) {
      pendingDeleteResolve = resolve;
    });
  }

  window.openAdminConfirm = openDeleteConfirm;

  window.closeDeleteConfirm = function(confirmed) {
    const modal = byId('deleteConfirmModal');
    const panel = byId('deleteConfirmPanel');
    if (modal) {
      if (panel) {
        panel.classList.remove('scale-100', 'opacity-100');
        panel.classList.add('scale-[0.97]', 'opacity-0');
      }
      deleteConfirmCloseTimer = window.setTimeout(function() {
        modal.classList.add('hidden');
        modal.classList.remove('flex');
      }, 160);
    }
    document.body.style.overflow = '';
    if (deleteConfirmPreviousFocus && typeof deleteConfirmPreviousFocus.focus === 'function') {
      deleteConfirmPreviousFocus.focus();
    }
    deleteConfirmPreviousFocus = null;
    if (pendingDeleteResolve) {
      const resolve = pendingDeleteResolve;
      pendingDeleteResolve = null;
      resolve(Boolean(confirmed));
    }
  };

  window.deleteAudit = async function(id) {
    if (!id) return;
    const confirmed = await openDeleteConfirm('此操作会删除当前审核记录，并同步从员工端审核列表中移除。', {
      title: '确认删除审核记录',
      hint: '删除后无法在审核列表中继续处理该记录，请确认它已不再需要保留。'
    });
    if (!confirmed) return;
    try {
      await adminRequest('DELETE', '/experiences/' + encodeURIComponent(id), {});
      showFeedback('审核记录已删除。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('删除审核记录失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  };

  window.handleBatchAudit = async function(action) {
    if (auditBusy) return;
    const ids = selectedAuditIds();
    if (!ids.length) {
      showFeedback('请先选择要处理的审核记录。', 'warn');
      return;
    }
    const normalized = action === 'reject' ? 'reject' : (action === 'delete' ? 'delete' : 'approve');
    if (normalized === 'delete') {
      const confirmed = await openDeleteConfirm('即将删除选中的 ' + ids.length + ' 条审核记录。', {
        title: '确认批量删除审核记录',
        hint: '批量删除会同步影响员工端审核列表，建议先核对选择范围。',
        confirmLabel: '删除 ' + ids.length + ' 条'
      });
      if (!confirmed) return;
    }
    auditBusy = true;
    try {
      for (const id of ids) {
        if (normalized === 'delete') await adminRequest('DELETE', '/experiences/' + encodeURIComponent(id), {});
        else await reviewAudit(id, normalized);
      }
      showFeedback('批量操作完成，共处理 ' + ids.length + ' 条。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('批量操作失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      auditBusy = false;
    }
  };

  document.addEventListener('DOMContentLoaded', function() {
    const body = byId('auditTableBody');
    if (body) {
      let selectionFrame = 0;
      new MutationObserver(function() {
        if (selectionFrame) return;
        selectionFrame = window.requestAnimationFrame(function() {
          selectionFrame = 0;
          window.updateAuditSelectionState();
        });
      }).observe(body, { childList: true });
    }
    window.updateAuditSelectionState();
  });
})();
`;

const adminKnowledgeManageScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  const typeOptions = ['文本', '案例', '规程', '问答', '故障', '设备', '安全', '文档'];
  const riskOptions = [
    { value: '', label: '未标注' },
    { value: 'low', label: '低' },
    { value: 'medium', label: '中' },
    { value: 'high', label: '高' }
  ];
  let librariesCache = [];
  let activeKnowledgeId = '';
  let activeLibraryId = '';

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function parseMetadata(value) {
    if (!value) return {};
    if (typeof value === 'object') return value;
    try {
      return JSON.parse(value);
    } catch {
      return {};
    }
  }

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  async function adminRequest(method, path, data) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, data: data || {}, strict: true }
    );
    return unwrap(response);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2800);
  }

  function refreshAdminData() {
    const refreshBtn = byId('refreshBtn');
    if (refreshBtn) refreshBtn.click();
  }

  async function loadLibraries() {
    const rows = await adminRequest('GET', '/knowledge/libraries');
    librariesCache = Array.isArray(rows) ? rows : [];
    return librariesCache;
  }

  function libraryIdFromSource(sourceType) {
    const match = /^LIBRARY:(.+)$/.exec(String(sourceType || ''));
    return match ? match[1] : '';
  }

  function libraryOptionsHtml(selected) {
    const selectedText = String(selected || '');
    return '<option value="">不归入具体知识库</option>' + librariesCache.map(function(item) {
      const value = String(item.id || '');
      const label = (item.name || '未命名知识库') + ' / ' + (item.knowledgeType || item.category || '未分类');
      return '<option value="' + escapeHtml(value) + '"' + (value === selectedText ? ' selected' : '') + '>' + escapeHtml(label) + '</option>';
    }).join('');
  }

  function optionHtml(options, selected) {
    const selectedText = String(selected || '');
    return options.map(function(option) {
      const value = typeof option === 'object' ? option.value : option;
      const label = typeof option === 'object' ? option.label : option;
      return '<option value="' + escapeHtml(value) + '"' + (String(value) === selectedText ? ' selected' : '') + '>' + escapeHtml(label) + '</option>';
    }).join('');
  }

  function ensureKnowledgeModal() {
    let modal = byId('adminKnowledgeEditModal');
    if (modal) return modal;
    modal = document.createElement('div');
    modal.id = 'adminKnowledgeEditModal';
    modal.className = 'fixed inset-0 z-[72] hidden items-center justify-center bg-slate-900/40 px-4';
    modal.innerHTML = [
      '<div class="max-h-[90vh] w-full max-w-4xl overflow-y-auto rounded-xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4">',
      '    <div>',
      '      <h3 class="text-base font-black text-slate-900">编辑知识条目</h3>',
      '      <p class="mt-1 text-xs text-slate-500">保存后写入知识库，员工端检索与详情同步使用。</p>',
      '    </div>',
      '    <button type="button" data-admin-knowledge-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700"><i class="fa-solid fa-xmark"></i></button>',
      '  </div>',
      '  <form id="adminKnowledgeEditForm" class="grid gap-3 px-5 py-4 sm:grid-cols-2">',
      '    <label class="text-xs font-bold text-blue-700">知识标题<input name="title" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required></label>',
      '    <label class="text-xs font-bold text-blue-700">知识类型<select name="knowledgeType" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="text-xs font-bold text-blue-700">所属知识库<select name="libraryId" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="text-xs font-bold text-blue-700">关联设备 ID<input name="deviceId" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></label>',
      '    <label class="text-xs font-bold text-blue-700">关键词<input name="keywords" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="多个关键词用逗号分隔"></label>',
      '    <label class="text-xs font-bold text-blue-700">风险等级<select name="riskLevel" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">摘要<textarea name="summary" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea></label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">正文内容<textarea name="content" rows="8" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none" placeholder="上传型文档可只维护标题、分类、关键词和摘要。"></textarea></label>',
      '    <div class="sm:col-span-2 flex items-center justify-between gap-3 border-t border-gray-100 pt-4">',
      '      <span id="adminKnowledgeEditStatus" class="text-xs font-bold text-slate-500"></span>',
      '      <div class="flex gap-2">',
      '        <button type="button" data-admin-knowledge-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button>',
      '        <button id="adminKnowledgeEditSubmit" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-floppy-disk mr-1.5"></i>保存</button>',
      '      </div>',
      '    </div>',
      '  </form>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
    modal.addEventListener('click', function(event) {
      if (event.target === modal || event.target.closest('[data-admin-knowledge-close]')) closeKnowledgeModal();
    });
    modal.querySelector('form').addEventListener('submit', submitKnowledgeEdit);
    return modal;
  }

  function openModal(modal) {
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
  }

  function closeKnowledgeModal() {
    const modal = byId('adminKnowledgeEditModal');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    activeKnowledgeId = '';
  }

  async function openKnowledgeEdit(id, title) {
    activeKnowledgeId = id;
    const modal = ensureKnowledgeModal();
    const form = byId('adminKnowledgeEditForm');
    const status = byId('adminKnowledgeEditStatus');
    form.reset();
    if (status) status.textContent = '正在加载知识详情...';
    openModal(modal);
    try {
      await loadLibraries();
      const detail = await adminRequest('GET', '/knowledge/' + encodeURIComponent(id));
      const metadata = parseMetadata(detail.metadata || detail.metadataJson);
      const libraryId = String(detail.libraryId || metadata.libraryId || libraryIdFromSource(detail.sourceType));
      form.elements.title.value = detail.title || title || '';
      form.elements.knowledgeType.innerHTML = optionHtml(typeOptions, detail.knowledgeType || metadata.knowledgeType || '文本');
      form.elements.libraryId.innerHTML = libraryOptionsHtml(libraryId);
      form.elements.deviceId.value = detail.deviceId || metadata.deviceId || '';
      form.elements.keywords.value = Array.isArray(detail.keywords || metadata.keywords) ? (detail.keywords || metadata.keywords).join(', ') : '';
      form.elements.riskLevel.innerHTML = optionHtml(riskOptions, detail.riskLevel || metadata.riskLevel || metadata.risk || '');
      form.elements.summary.value = detail.summary || metadata.summary || '';
      form.elements.content.value = detail.content || metadata.content || '';
      if (status) status.textContent = '知识 ID：' + id + ' / 状态：' + (detail.status || detail.reviewStatus || '未标注');
    } catch (error) {
      if (status) status.textContent = '详情加载失败，可先维护标题和分类。';
      form.elements.title.value = title || '';
      form.elements.knowledgeType.innerHTML = optionHtml(typeOptions, '文本');
      form.elements.libraryId.innerHTML = libraryOptionsHtml('');
      form.elements.riskLevel.innerHTML = optionHtml(riskOptions, '');
      showFeedback('知识详情加载失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  function splitKeywords(value) {
    return String(value || '')
      .split(/[,，;；\\n]+/)
      .map(function(item) { return item.trim(); })
      .filter(Boolean);
  }

  async function submitKnowledgeEdit(event) {
    event.preventDefault();
    if (!activeKnowledgeId) return;
    const form = event.currentTarget;
    const submit = byId('adminKnowledgeEditSubmit');
    const payload = {
      title: form.elements.title.value.trim(),
      knowledgeType: form.elements.knowledgeType.value,
      libraryId: form.elements.libraryId.value,
      deviceId: form.elements.deviceId.value,
      keywords: splitKeywords(form.elements.keywords.value),
      riskLevel: form.elements.riskLevel.value,
      summary: form.elements.summary.value.trim()
    };
    const content = form.elements.content.value.trim();
    if (content) payload.content = content;
    submit.disabled = true;
    try {
      await adminRequest('PUT', '/knowledge/items/' + encodeURIComponent(activeKnowledgeId), payload);
      showFeedback('知识条目已保存，员工端知识库会同步更新。', 'success');
      closeKnowledgeModal();
      refreshAdminData();
    } catch (error) {
      showFeedback('保存知识条目失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      submit.disabled = false;
    }
  }

  async function reviewKnowledge(id, action) {
    try {
      if (action === 'reject') {
        await adminRequest('POST', '/knowledge/documents/' + encodeURIComponent(id) + '/reject', {
          reason: '管理员驳回',
          remark: '知识库管理驳回'
        });
      } else {
        await adminRequest('POST', '/knowledge/documents/' + encodeURIComponent(id) + '/approve?remark=' + encodeURIComponent('知识库管理通过'), {});
      }
      showFeedback(action === 'reject' ? '知识已驳回。' : '知识已通过审核并进入可检索流程。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('知识审核失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  async function deleteKnowledge(id) {
    const confirmed = await window.openAdminConfirm('此操作会删除当前知识条目，并同步从员工端知识库中移除。', {
      title: '确认删除知识条目',
      hint: '删除后该知识将无法继续被检索或引用，请确认内容已废弃。'
    });
    if (!confirmed) return;
    try {
      await adminRequest('DELETE', '/knowledge/items/' + encodeURIComponent(id), {});
      showFeedback('知识条目已删除。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('删除知识失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  function enhanceKnowledgeRows() {
    document.querySelectorAll('#knowledgeTableBody [data-knowledge-detail]').forEach(function(detailButton) {
      const cell = detailButton.closest('td');
      if (!cell || cell.dataset.adminKnowledgeEnhanced === 'true') return;
      const id = detailButton.dataset.knowledgeDetail;
      const title = detailButton.dataset.knowledgeTitle || '';
      cell.dataset.adminKnowledgeEnhanced = 'true';
      detailButton.textContent = '查看';
      cell.insertAdjacentHTML('beforeend',
        '<button type="button" data-admin-knowledge-edit="' + escapeHtml(id) + '" data-admin-knowledge-title="' + escapeHtml(title) + '" class="focus-ring btn-quiet ml-1 rounded-lg px-3 py-1.5 text-xs font-bold text-blue-700">编辑</button>' +
        '<button type="button" data-admin-knowledge-review="approve" data-admin-knowledge-id="' + escapeHtml(id) + '" class="focus-ring btn-quiet ml-1 rounded-lg px-3 py-1.5 text-xs font-bold text-green-700">通过</button>' +
        '<button type="button" data-admin-knowledge-review="reject" data-admin-knowledge-id="' + escapeHtml(id) + '" class="focus-ring btn-quiet ml-1 rounded-lg px-3 py-1.5 text-xs font-bold text-orange-700">驳回</button>' +
        '<button type="button" data-admin-knowledge-delete="' + escapeHtml(id) + '" class="focus-ring btn-danger ml-1 rounded-lg px-3 py-1.5 text-xs font-bold">删除</button>'
      );
    });
  }

  function ensureLibraryToolbar() {
    const list = byId('libraryList');
    if (!list || byId('adminLibraryToolbar')) return;
    const toolbar = document.createElement('div');
    toolbar.id = 'adminLibraryToolbar';
    toolbar.className = 'mb-3 flex items-center justify-between gap-2 rounded-lg border border-blue-100 bg-blue-50/60 px-3 py-2';
    toolbar.innerHTML = '<span class="text-xs font-bold text-blue-700">知识库目录与条目共用后台数据</span><div class="flex items-center gap-2"><button type="button" data-admin-library-edit-current class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold"><i class="fa-solid fa-pen mr-1"></i>编辑选中知识库</button><button type="button" data-admin-library-delete-current class="focus-ring btn-danger rounded-lg px-3 py-1.5 text-xs font-bold"><i class="fa-solid fa-trash mr-1"></i>删除选中</button></div>';
    list.parentElement.insertBefore(toolbar, list);
  }

  function ensureLibraryModal() {
    let modal = byId('adminLibraryEditModal');
    if (modal) return modal;
    modal = document.createElement('div');
    modal.id = 'adminLibraryEditModal';
    modal.className = 'fixed inset-0 z-[73] hidden items-center justify-center bg-slate-900/40 px-4';
    modal.innerHTML = [
      '<div class="w-full max-w-xl rounded-xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4">',
      '    <div><h3 class="text-base font-black text-slate-900">编辑知识库</h3><p class="mt-1 text-xs text-slate-500">知识库名称和分类会影响管理员端归档入口。</p></div>',
      '    <button type="button" data-admin-library-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700"><i class="fa-solid fa-xmark"></i></button>',
      '  </div>',
      '  <form id="adminLibraryEditForm" class="space-y-3 px-5 py-4">',
      '    <label class="block text-xs font-bold text-blue-700">知识库名称<input name="name" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required></label>',
      '    <label class="block text-xs font-bold text-blue-700">知识类型<select name="category" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="block text-xs font-bold text-blue-700">描述<textarea name="description" rows="4" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none"></textarea></label>',
      '    <div class="flex justify-end gap-2 border-t border-gray-100 pt-4"><button type="button" data-admin-library-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button><button id="adminLibraryEditSubmit" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold">保存</button></div>',
      '  </form>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
    modal.addEventListener('click', function(event) {
      if (event.target === modal || event.target.closest('[data-admin-library-close]')) closeLibraryModal();
    });
    modal.querySelector('form').addEventListener('submit', submitLibraryEdit);
    return modal;
  }

  function closeLibraryModal() {
    const modal = byId('adminLibraryEditModal');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    activeLibraryId = '';
  }

  async function openLibraryEdit(id) {
    if (!id) {
      showFeedback('请先在知识库筛选中选择一个知识库。', 'warn');
      return;
    }
    activeLibraryId = id;
    const modal = ensureLibraryModal();
    const form = byId('adminLibraryEditForm');
    form.reset();
    openModal(modal);
    try {
      await loadLibraries();
      const library = librariesCache.find(function(item) { return String(item.id) === String(id); });
      if (!library) throw new Error('知识库不存在');
      form.elements.name.value = library.name || '';
      form.elements.category.innerHTML = optionHtml(typeOptions, library.knowledgeType || library.category || '文本');
      form.elements.description.value = library.description || library.desc || '';
    } catch (error) {
      showFeedback('知识库详情加载失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  async function submitLibraryEdit(event) {
    event.preventDefault();
    if (!activeLibraryId) return;
    const form = event.currentTarget;
    const submit = byId('adminLibraryEditSubmit');
    submit.disabled = true;
    try {
      await adminRequest('PUT', '/knowledge/libraries/' + encodeURIComponent(activeLibraryId), {
        name: form.elements.name.value.trim(),
        category: form.elements.category.value,
        description: form.elements.description.value.trim()
      });
      showFeedback('知识库已保存。', 'success');
      closeLibraryModal();
      refreshAdminData();
    } catch (error) {
      showFeedback('保存知识库失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      submit.disabled = false;
    }
  }

  async function deleteCurrentLibrary(id) {
    if (!id) {
      showFeedback('请先在知识库筛选中选择一个知识库。', 'warn');
      return;
    }
    const library = librariesCache.find(function(item) { return String(item.id) === String(id); });
    const name = library && library.name ? library.name : '当前知识库';
    const confirmed = await window.openAdminConfirm('即将删除“' + name + '”。仅空知识库可以删除。', {
      title: '确认删除知识库',
      hint: '若知识库仍包含有效知识条目，系统会拒绝删除；请先迁移或删除其中条目。',
      confirmLabel: '确认删除'
    });
    if (!confirmed) return;
    try {
      await adminRequest('DELETE', '/knowledge/libraries/' + encodeURIComponent(id), {});
      if (byId('knowledgeLibraryFilter')) byId('knowledgeLibraryFilter').value = '';
      showFeedback('知识库已删除。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback('删除知识库失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  async function enhanceCreateKnowledgeModal() {
    const input = document.querySelector('#createFields input[name="libraryId"]');
    if (!input || input.dataset.librarySelectReady === 'true') return;
    await loadLibraries();
    const select = document.createElement('select');
    select.name = 'libraryId';
    select.className = input.className;
    select.dataset.librarySelectReady = 'true';
    select.innerHTML = libraryOptionsHtml(input.value);
    input.replaceWith(select);
  }

  document.body.addEventListener('click', function(event) {
    const edit = event.target.closest('[data-admin-knowledge-edit]');
    if (edit) {
      event.preventDefault();
      event.stopPropagation();
      openKnowledgeEdit(edit.dataset.adminKnowledgeEdit, edit.dataset.adminKnowledgeTitle);
      return;
    }
    const review = event.target.closest('[data-admin-knowledge-review]');
    if (review) {
      event.preventDefault();
      event.stopPropagation();
      reviewKnowledge(review.dataset.adminKnowledgeId, review.dataset.adminKnowledgeReview);
      return;
    }
    const del = event.target.closest('[data-admin-knowledge-delete]');
    if (del) {
      event.preventDefault();
      event.stopPropagation();
      deleteKnowledge(del.dataset.adminKnowledgeDelete);
      return;
    }
    const libraryEdit = event.target.closest('[data-admin-library-edit-current]');
    if (libraryEdit) {
      event.preventDefault();
      openLibraryEdit(byId('knowledgeLibraryFilter') ? byId('knowledgeLibraryFilter').value : '');
      return;
    }
    const libraryDelete = event.target.closest('[data-admin-library-delete-current]');
    if (libraryDelete) {
      event.preventDefault();
      deleteCurrentLibrary(byId('knowledgeLibraryFilter') ? byId('knowledgeLibraryFilter').value : '');
    }
  }, true);

  const knowledgeBody = byId('knowledgeTableBody');
  if (knowledgeBody) {
    new MutationObserver(enhanceKnowledgeRows).observe(knowledgeBody, { childList: true, subtree: true });
  }
  const libraryList = byId('libraryList');
  if (libraryList) {
    new MutationObserver(ensureLibraryToolbar).observe(libraryList, { childList: true, subtree: true });
  }
  const createFields = byId('createFields');
  if (createFields) {
    new MutationObserver(enhanceCreateKnowledgeModal).observe(createFields, { childList: true, subtree: true });
  }
  ensureLibraryToolbar();
  enhanceKnowledgeRows();
});
`;

const adminLogsEnhanceScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  async function adminRequest(method, path, data) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, data: data || {}, strict: true }
    );
    return unwrap(response);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2600);
  }

  function ensureLogToolbar() {
    const logs = byId('logs');
    const list = byId('logList');
    if (!logs || !list || byId('adminLogToolbar')) return;
    const toolbar = document.createElement('div');
    toolbar.id = 'adminLogToolbar';
    toolbar.className = 'rounded-xl border border-gray-100 bg-white p-4 shadow-sm';
    toolbar.innerHTML = [
      '<div class="flex flex-col gap-3 lg:flex-row lg:items-end lg:justify-between">',
      '  <label class="text-xs font-bold text-blue-700 lg:w-96">日志搜索',
      '    <input id="adminLogKeyword" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="操作、详情、时间">',
      '  </label>',
      '  <div class="flex gap-2">',
      '    <button id="adminLogSearchBtn" type="button" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-magnifying-glass mr-1.5"></i>查询日志</button>',
      '    <button id="adminLogClearBtn" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">清空</button>',
      '  </div>',
      '</div>'
    ].join('');
    logs.insertBefore(toolbar, list);
    byId('adminLogSearchBtn').addEventListener('click', loadFilteredLogs);
    byId('adminLogKeyword').addEventListener('keydown', function(event) {
      if (event.key === 'Enter') loadFilteredLogs();
    });
    byId('adminLogClearBtn').addEventListener('click', function() {
      byId('adminLogKeyword').value = '';
      const refreshBtn = byId('refreshBtn');
      if (refreshBtn) refreshBtn.click();
    });
  }

  function renderLogs(rows) {
    const list = byId('logList');
    if (!list) return;
    list.innerHTML = rows.length ? rows.map(function(item) {
      return '<div class="bg-white border border-gray-100 rounded-xl shadow-sm p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">' +
        '<div><div class="font-bold text-slate-900">' + escapeHtml(item.action || '系统操作') + '</div>' +
        '<div class="mt-1 text-sm text-slate-500">' + escapeHtml(item.detail || '') + '</div></div>' +
        '<div class="text-xs font-bold text-slate-400">' + escapeHtml(item.time || item.createdAt || '') + '</div>' +
      '</div>';
    }).join('') : '<div class="bg-white border border-gray-100 rounded-xl shadow-sm p-8 text-center text-slate-500">没有匹配的系统日志。</div>';
    const count = byId('countLogs');
    if (count) count.textContent = rows.length;
  }

  async function loadFilteredLogs() {
    const keyword = byId('adminLogKeyword') ? byId('adminLogKeyword').value.trim() : '';
    try {
      const path = keyword ? '/admin/logs?keyword=' + encodeURIComponent(keyword) : '/admin/logs';
      const rows = await adminRequest('GET', path);
      renderLogs(Array.isArray(rows) ? rows : []);
      showFeedback('日志查询完成。', 'success');
    } catch (error) {
      showFeedback('日志查询失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  function syncVisibleSubtitle() {
    const titleTarget = byId('viewTitleText');
    const titleSource = byId('viewTitle');
    const target = byId('viewSubtitleText');
    const source = byId('viewSubtitle');
    if (titleTarget && titleSource && titleSource.textContent) titleTarget.textContent = titleSource.textContent;
    if (target && source && source.textContent) target.textContent = source.textContent;
  }

  ensureLogToolbar();
  syncVisibleSubtitle();
  const subtitle = byId('viewSubtitle');
  if (subtitle) {
    new MutationObserver(syncVisibleSubtitle).observe(subtitle, { childList: true, characterData: true, subtree: true });
  }
  const title = byId('viewTitle');
  if (title) {
    new MutationObserver(syncVisibleSubtitle).observe(title, { childList: true, characterData: true, subtree: true });
  }
});
`;

const adminBatchActionsScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  const selections = {
    orders: new Set(),
    knowledge: new Set(),
    devices: new Set()
  };
  const busy = {
    orders: false,
    knowledge: false,
    devices: false
  };
  const configs = {
    orders: {
      sectionId: 'orders',
      bodyId: 'ordersTableBody',
      toolbarId: 'adminOrdersBatchToolbar',
      selectAllId: 'adminOrdersSelectAll',
      countId: 'adminOrdersSelectionCount',
      endpoint: '/work-orders/batch',
      rowId: function(row) {
        const detail = row.querySelector('[data-order-detail]');
        return detail ? detail.dataset.orderDetail : '';
      },
      toolbar: function() {
        return [
          '<div class="flex flex-wrap items-center gap-2 text-sm">',
          '  <label class="inline-flex items-center gap-2 font-bold text-blue-800"><input id="adminOrdersSelectAll" data-admin-batch-select-all="orders" type="checkbox" class="h-4 w-4 rounded border-blue-300 text-blue-600">全选当前结果</label>',
          '  <span id="adminOrdersSelectionCount" class="text-xs font-bold text-blue-600">已选择 0 项</span>',
          '  <button type="button" data-admin-batch-clear="orders" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold">清空选择</button>',
          '</div>',
          '<div class="flex flex-wrap items-center gap-2">',
          '  <select id="adminBatchOrderStatus" class="rounded-lg border border-blue-200 bg-white px-3 py-2 text-xs font-bold text-slate-700 focus:border-blue-500 focus:outline-none"><option value="待处理">待处理</option><option value="处理中">处理中</option><option value="待确认">待确认</option><option value="已关闭">已关闭</option></select>',
          '  <button type="button" data-admin-batch-action="orders:status" class="focus-ring btn-primary rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-rotate mr-1.5"></i>批量改状态</button>',
          '  <button type="button" data-admin-batch-action="orders:close" class="focus-ring btn-quiet rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-circle-check mr-1.5"></i>批量关闭</button>',
          '  <button type="button" data-admin-batch-action="orders:delete" class="focus-ring btn-danger rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-trash mr-1.5"></i>批量删除</button>',
          '</div>'
        ].join('');
      }
    },
    knowledge: {
      sectionId: 'knowledge',
      bodyId: 'knowledgeTableBody',
      toolbarId: 'adminKnowledgeBatchToolbar',
      selectAllId: 'adminKnowledgeSelectAll',
      countId: 'adminKnowledgeSelectionCount',
      endpoint: '/knowledge/documents/batch',
      rowId: function(row) {
        const detail = row.querySelector('[data-knowledge-detail]');
        return detail ? detail.dataset.knowledgeDetail : '';
      },
      toolbar: function() {
        return [
          '<div class="flex flex-wrap items-center gap-2 text-sm">',
          '  <label class="inline-flex items-center gap-2 font-bold text-blue-800"><input id="adminKnowledgeSelectAll" data-admin-batch-select-all="knowledge" type="checkbox" class="h-4 w-4 rounded border-blue-300 text-blue-600">全选当前结果</label>',
          '  <span id="adminKnowledgeSelectionCount" class="text-xs font-bold text-blue-600">已选择 0 项</span>',
          '  <button type="button" data-admin-batch-clear="knowledge" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold">清空选择</button>',
          '</div>',
          '<div class="flex flex-wrap gap-2">',
          '  <button type="button" data-admin-batch-action="knowledge:approve" class="focus-ring btn-primary rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-check mr-1.5"></i>批量通过</button>',
          '  <button type="button" data-admin-batch-action="knowledge:reject" class="focus-ring btn-quiet rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-ban mr-1.5"></i>批量驳回</button>',
          '  <button type="button" data-admin-batch-action="knowledge:delete" class="focus-ring btn-danger rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-trash mr-1.5"></i>批量删除</button>',
          '</div>'
        ].join('');
      }
    },
    devices: {
      sectionId: 'devices',
      bodyId: 'devicesTableBody',
      toolbarId: 'adminDevicesBatchToolbar',
      selectAllId: 'adminDevicesSelectAll',
      countId: 'adminDevicesSelectionCount',
      endpoint: '/devices/batch',
      rowId: function(row) {
        const firstCell = row.children && row.children[0];
        const meta = firstCell && firstCell.querySelector('.mt-1') ? firstCell.querySelector('.mt-1').textContent : '';
        return normalizeText(meta).replace(/[·/|]/g, '路').split('路')[0].trim();
      },
      toolbar: function() {
        return [
          '<div class="flex flex-wrap items-center gap-2 text-sm">',
          '  <label class="inline-flex items-center gap-2 font-bold text-blue-800"><input id="adminDevicesSelectAll" data-admin-batch-select-all="devices" type="checkbox" class="h-4 w-4 rounded border-blue-300 text-blue-600">全选当前结果</label>',
          '  <span id="adminDevicesSelectionCount" class="text-xs font-bold text-blue-600">已选择 0 项</span>',
          '  <button type="button" data-admin-batch-clear="devices" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold">清空选择</button>',
          '</div>',
          '<div class="flex flex-wrap items-center gap-2">',
          '  <select id="adminBatchDeviceStatus" class="rounded-lg border border-blue-200 bg-white px-3 py-2 text-xs font-bold text-slate-700 focus:border-blue-500 focus:outline-none"><option value="运行中">运行中</option><option value="检修中">检修中</option><option value="异常">异常</option><option value="停用">停用</option></select>',
          '  <button type="button" data-admin-batch-action="devices:status" class="focus-ring btn-primary rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-rotate mr-1.5"></i>批量改状态</button>',
          '  <button type="button" data-admin-batch-action="devices:delete" class="focus-ring btn-danger rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-solid fa-trash mr-1.5"></i>批量删除</button>',
          '</div>'
        ].join('');
      }
    }
  };

  function byId(id) {
    return document.getElementById(id);
  }

  function normalizeText(value) {
    return String(value == null ? '' : value).replace(/\\s+/g, ' ').trim();
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  async function adminRequest(method, path, data) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, data: data || {}, strict: true }
    );
    return unwrap(response);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2800);
  }

  function refreshAdminData() {
    const refreshBtn = byId('refreshBtn');
    if (refreshBtn) refreshBtn.click();
  }

  function insertToolbar(type) {
    const config = configs[type];
    const body = byId(config.bodyId);
    if (!body || byId(config.toolbarId)) return;
    const toolbar = document.createElement('div');
    toolbar.id = config.toolbarId;
    toolbar.className = 'flex flex-col gap-3 rounded-xl border border-blue-100 bg-blue-50/60 p-3 sm:flex-row sm:items-center sm:justify-between';
    toolbar.innerHTML = config.toolbar();
    const tableCard = body.closest('.bg-white');
    const section = byId(config.sectionId);
    if (tableCard && tableCard.parentElement) {
      tableCard.parentElement.insertBefore(toolbar, tableCard);
    } else if (section) {
      section.appendChild(toolbar);
    }
  }

  function ensureRowCheckbox(type, row, id) {
    const firstCell = row.children && row.children[0];
    if (!firstCell || firstCell.colSpan > 1) return;
    const existing = firstCell.querySelector('[data-admin-batch-select]');
    if (existing) {
      existing.dataset.adminBatchSelect = type;
      existing.dataset.batchId = id;
      existing.checked = selections[type].has(id);
      return;
    }
    const label = document.createElement('label');
    label.className = 'mr-2 inline-flex align-middle';
    label.innerHTML = '<input type="checkbox" data-admin-batch-select="' + escapeHtml(type) + '" data-batch-id="' + escapeHtml(id) + '" class="h-4 w-4 rounded border-blue-300 text-blue-600" aria-label="选择">';
    firstCell.insertBefore(label, firstCell.firstChild);
  }

  function visibleIds(type) {
    const config = configs[type];
    const body = byId(config.bodyId);
    if (!body) return [];
    return Array.from(body.querySelectorAll('tr')).map(function(row) {
      return config.rowId(row);
    }).filter(Boolean);
  }

  function enhanceRows(type) {
    const config = configs[type];
    const body = byId(config.bodyId);
    if (!body) return;
    const ids = [];
    Array.from(body.querySelectorAll('tr')).forEach(function(row) {
      const id = config.rowId(row);
      if (!id) return;
      ids.push(id);
      ensureRowCheckbox(type, row, id);
    });
    Array.from(selections[type]).forEach(function(id) {
      if (!ids.includes(id)) selections[type].delete(id);
    });
    syncSelectionState(type);
  }

  function syncSelectionState(type) {
    const config = configs[type];
    const ids = visibleIds(type);
    const selectedVisible = ids.filter(function(id) { return selections[type].has(id); });
    const selectAll = byId(config.selectAllId);
    const count = byId(config.countId);
    const body = byId(config.bodyId);
    if (body) {
      body.querySelectorAll('[data-admin-batch-select="' + type + '"]').forEach(function(box) {
        box.checked = selections[type].has(box.dataset.batchId);
      });
    }
    if (count) count.textContent = '已选择 ' + selectedVisible.length + ' 项';
    if (selectAll) {
      selectAll.checked = ids.length > 0 && selectedVisible.length === ids.length;
      selectAll.indeterminate = selectedVisible.length > 0 && selectedVisible.length < ids.length;
    }
    document.querySelectorAll('[data-admin-batch-action^="' + type + ':"]').forEach(function(button) {
      const disabled = selectedVisible.length === 0 || busy[type];
      button.disabled = disabled;
      button.classList.toggle('opacity-50', disabled);
      button.classList.toggle('cursor-not-allowed', disabled);
    });
  }

  function selectedVisibleIds(type) {
    return visibleIds(type).filter(function(id) {
      return selections[type].has(id);
    });
  }

  function batchPayload(type, action, ids) {
    if (type === 'orders') {
      if (action === 'status') {
        return {
          action: 'status',
          ids: ids,
          payload: { status: byId('adminBatchOrderStatus') ? byId('adminBatchOrderStatus').value : '处理中' }
        };
      }
      if (action === 'close') {
        return { action: 'close', ids: ids, payload: { record: '管理员批量关闭工单' } };
      }
      return { action: 'delete', ids: ids, payload: {} };
    }
    if (type === 'knowledge') {
      if (action === 'approve') {
        return { action: 'approve', ids: ids, payload: { remark: '知识库管理批量通过' } };
      }
      if (action === 'reject') {
        return { action: 'reject', ids: ids, payload: { reason: '管理员批量驳回', remark: '知识库管理批量驳回' } };
      }
      return { action: 'delete', ids: ids, payload: {} };
    }
    const numericIds = ids.map(function(id) { return Number(id); }).filter(function(id) { return Number.isFinite(id) && id > 0; });
    if (action === 'status') {
      return {
        action: 'status',
        ids: numericIds,
        payload: { runningStatus: byId('adminBatchDeviceStatus') ? byId('adminBatchDeviceStatus').value : '运行中' }
      };
    }
    return { action: 'delete', ids: numericIds, payload: {} };
  }

  function actionLabel(type, action) {
    const labels = {
      orders: { status: '修改工单状态', close: '关闭工单', delete: '删除工单' },
      knowledge: { approve: '通过知识', reject: '驳回知识', delete: '删除知识' },
      devices: { status: '修改设备状态', delete: '删除设备' }
    };
    return labels[type] && labels[type][action] ? labels[type][action] : '批量操作';
  }

  async function handleBatch(type, action) {
    if (!configs[type] || busy[type]) return;
    const ids = selectedVisibleIds(type);
    if (!ids.length) {
      showFeedback('请先选择要处理的数据。', 'warn');
      return;
    }
    const payload = batchPayload(type, action, ids);
    if (!payload.ids.length) {
      showFeedback('选中的数据缺少可用 ID，请刷新后再试。', 'warn');
      return;
    }
    if (action === 'delete') {
      const confirmed = await window.openAdminConfirm('即将删除选中的 ' + ids.length + ' 条数据。', {
        title: '确认批量删除',
        hint: '请核对当前筛选条件和选择范围。删除后相关数据将从管理列表中移除。',
        confirmLabel: '删除 ' + ids.length + ' 条'
      });
      if (!confirmed) return;
    }
    busy[type] = true;
    syncSelectionState(type);
    try {
      await adminRequest('POST', configs[type].endpoint, payload);
      selections[type].clear();
      showFeedback(actionLabel(type, action) + '完成，共处理 ' + payload.ids.length + ' 条。', 'success');
      refreshAdminData();
    } catch (error) {
      showFeedback(actionLabel(type, action) + '失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      busy[type] = false;
      syncSelectionState(type);
    }
  }

  function initialize() {
    Object.keys(configs).forEach(function(type) {
      insertToolbar(type);
      enhanceRows(type);
      const body = byId(configs[type].bodyId);
      if (body && !body.dataset.adminBatchObserver) {
        body.dataset.adminBatchObserver = 'true';
        new MutationObserver(function() {
          window.requestAnimationFrame(function() {
            enhanceRows(type);
          });
        }).observe(body, { childList: true, subtree: true });
      }
    });
  }

  document.addEventListener('change', function(event) {
    const selectAll = event.target.closest('[data-admin-batch-select-all]');
    if (selectAll) {
      const type = selectAll.dataset.adminBatchSelectAll;
      visibleIds(type).forEach(function(id) {
        if (selectAll.checked) selections[type].add(id);
        else selections[type].delete(id);
      });
      syncSelectionState(type);
      return;
    }
    const checkbox = event.target.closest('[data-admin-batch-select]');
    if (checkbox) {
      const type = checkbox.dataset.adminBatchSelect;
      const id = checkbox.dataset.batchId;
      if (checkbox.checked) selections[type].add(id);
      else selections[type].delete(id);
      syncSelectionState(type);
    }
  });

  document.addEventListener('click', function(event) {
    const clear = event.target.closest('[data-admin-batch-clear]');
    if (clear) {
      const type = clear.dataset.adminBatchClear;
      selections[type].clear();
      syncSelectionState(type);
      return;
    }
    const actionButton = event.target.closest('[data-admin-batch-action]');
    if (!actionButton) return;
    event.preventDefault();
    event.stopPropagation();
    const parts = String(actionButton.dataset.adminBatchAction || '').split(':');
    handleBatch(parts[0], parts[1]);
  }, true);

  initialize();
  window.setTimeout(initialize, 300);
});
`;

const adminKnowledgeUiScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  let documents = [];
  let libraries = [];
  let hasSnapshot = false;
  let initialQueryApplied = false;
  let renderTimer = 0;

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function unwrap(response) {
    let current = response;
    for (let index = 0; index < 3; index += 1) {
      if (!current || typeof current !== 'object' || !Object.prototype.hasOwnProperty.call(current, 'data')) break;
      current = current.data;
    }
    return current;
  }

  function rowsFrom(value) {
    const unwrapped = unwrap(value);
    if (Array.isArray(unwrapped)) return unwrapped;
    if (!unwrapped || typeof unwrapped !== 'object') return [];
    const keys = ['records', 'list', 'rows', 'content', 'items'];
    for (let index = 0; index < keys.length; index += 1) {
      if (Array.isArray(unwrapped[keys[index]])) return unwrapped[keys[index]];
    }
    return [];
  }

  async function adminRequest(method, path) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, strict: true }
    );
    return unwrap(response);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2600);
  }

  function parseMetadata(value) {
    if (!value) return {};
    if (typeof value === 'object') return value;
    try {
      return JSON.parse(value);
    } catch {
      return {};
    }
  }

  function typeLabel(value) {
    const normalized = String(value || '').trim().toUpperCase();
    const map = {
      TEXT: '文本',
      CASE: '案例',
      SOP: '规程',
      FAQ: '问答',
      FAULT: '故障',
      DEVICE: '设备',
      SAFETY: '安全',
      DOCUMENT: '文档',
      UPLOAD: '文档'
    };
    return map[normalized] || String(value || '文本');
  }

  function libraryIdFromSource(sourceType) {
    const match = /^LIBRARY:(.+)$/.exec(String(sourceType || ''));
    return match ? match[1] : '';
  }

  function splitKeywords(value) {
    if (Array.isArray(value)) return value.map(function(item) { return String(item || '').trim(); }).filter(Boolean);
    return String(value || '')
      .split(/[,，;；\\n]+/)
      .map(function(item) { return item.trim(); })
      .filter(Boolean);
  }

  function statusLabel(value) {
    const text = String(value || '').trim();
    const upper = text.toUpperCase();
    if (!text) return '未标注';
    if (upper.indexOf('PENDING') >= 0 || upper.indexOf('WAIT') >= 0 || upper === 'UNDER_REVIEW' || /待|审核中|待处理/.test(text)) return '待审核';
    if (upper.indexOf('APPROV') >= 0 || upper.indexOf('PASS') >= 0 || upper.indexOf('PUBLISH') >= 0 || /通过|已发布|启用/.test(text)) return '已通过';
    if (upper.indexOf('REJECT') >= 0 || upper.indexOf('DENY') >= 0 || upper.indexOf('FAIL') >= 0 || /驳回|拒绝|失败/.test(text)) return '已驳回';
    return text;
  }

  function statusKey(value) {
    const label = statusLabel(value);
    if (label === '待审核') return 'pending';
    if (label === '已通过') return 'approved';
    if (label === '已驳回') return 'rejected';
    return 'unknown';
  }

  function statusChipClass(value) {
    const key = statusKey(value);
    if (key === 'pending') return 'chip-orange';
    if (key === 'approved') return 'chip-green';
    if (key === 'rejected') return 'chip-red';
    return 'chip-gray';
  }

  function normalizeDocument(item) {
    const metadata = parseMetadata(item.metadata || item.metadataJson);
    const sourceType = item.sourceType || item.source || item.type || 'TEXT';
    const libraryId = String(item.libraryId || item.knowledgeBaseId || metadata.libraryId || libraryIdFromSource(sourceType) || '');
    const keywords = splitKeywords(item.keywords || metadata.keywords);
    return {
      id: String(item.id || item.documentId || item.knowledgeId || ''),
      businessId: item.knowledgeCode || item.businessId || metadata.knowledgeCode || '',
      title: item.title || item.name || '未命名知识',
      category: typeLabel(metadata.knowledgeType || item.knowledgeType || item.category || item.fileType || sourceType),
      type: item.fileType || item.type || sourceType,
      source: sourceType,
      status: item.reviewStatus || item.status || metadata.reviewStatus || '',
      keywords: keywords,
      libraryId: libraryId,
      libraryName: item.knowledgeBaseName || item.libraryName || metadata.libraryName || '',
      summary: item.summary || metadata.summary || ''
    };
  }

  function normalizeLibrary(item) {
    return {
      id: String(item.id || ''),
      name: item.name || item.libraryName || '未命名知识库',
      description: item.description || item.desc || '',
      category: typeLabel(item.knowledgeType || item.category || item.type),
      codePrefix: item.codePrefix || '',
      count: Number(item.itemCount == null ? (item.count == null ? 0 : item.count) : item.itemCount)
    };
  }

  function documentCountByLibrary() {
    return documents.reduce(function(map, item) {
      if (!item.libraryId) return map;
      map[item.libraryId] = (map[item.libraryId] || 0) + 1;
      return map;
    }, {});
  }

  function currentFilterValues() {
    return {
      libraryId: byId('knowledgeLibraryFilter') ? byId('knowledgeLibraryFilter').value : '',
      status: byId('knowledgeRiskFilter') ? byId('knowledgeRiskFilter').value : '',
      keyword: byId('knowledgeKeyword') ? byId('knowledgeKeyword').value.trim().toLowerCase() : ''
    };
  }

  function matchesDocument(item, filters, options) {
    const ignoreStatus = options && options.ignoreStatus;
    const text = [
      item.title,
      item.category,
      item.type,
      item.source,
      item.businessId,
      item.libraryName,
      item.summary,
      statusLabel(item.status),
      item.keywords.join(' ')
    ].join(' ').toLowerCase();
    return (!filters.libraryId || item.libraryId === filters.libraryId)
      && (ignoreStatus || !filters.status || statusKey(item.status) === filters.status)
      && (!filters.keyword || text.indexOf(filters.keyword) >= 0);
  }

  function filteredDocuments(options) {
    const filters = currentFilterValues();
    return documents.filter(function(item) {
      return matchesDocument(item, filters, options);
    });
  }

  function setText(id, value) {
    const el = byId(id);
    if (el) el.textContent = String(value);
  }

  function applyInitialQuery() {
    if (initialQueryApplied) return;
    initialQueryApplied = true;
    const params = new URLSearchParams(window.location.search);
    const libraryFilter = byId('knowledgeLibraryFilter');
    const keyword = byId('knowledgeKeyword');
    if (libraryFilter && params.get('libraryId')) libraryFilter.value = params.get('libraryId') || '';
    if (keyword && !keyword.value && params.get('title')) keyword.value = params.get('title') || '';
  }

  function renderFilters() {
    const select = byId('knowledgeLibraryFilter');
    if (!select) return;
    const current = select.value;
    const counts = documentCountByLibrary();
    select.innerHTML = '<option value="">全部知识库</option>' + libraries.map(function(item) {
      const count = counts[item.id] == null ? item.count : counts[item.id];
      return '<option value="' + escapeHtml(item.id) + '">' + escapeHtml(item.name) + ' (' + escapeHtml(count) + ')</option>';
    }).join('');
    select.value = libraries.some(function(item) { return item.id === current; }) ? current : '';
    applyInitialQuery();
  }

  function renderLibraries() {
    const list = byId('libraryList');
    if (!list) return;
    const activeId = byId('knowledgeLibraryFilter') ? byId('knowledgeLibraryFilter').value : '';
    const counts = documentCountByLibrary();
    const allButton = [
      '<button type="button" data-library-filter="" class="block w-full rounded-lg border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50 ' + (!activeId ? 'border-blue-300 bg-blue-50 ring-2 ring-blue-100' : 'border-gray-100 bg-slate-50') + '">',
      '  <div class="flex items-center justify-between gap-3">',
      '    <div class="font-bold text-slate-900"><i class="fa-solid fa-folder-open text-blue-500 mr-2"></i>全部知识库</div>',
      '    <span class="text-xs font-bold text-blue-600">' + escapeHtml(documents.length) + '</span>',
      '  </div>',
      '  <div class="mt-1 text-xs text-slate-500">查看全部审核状态和知识条目</div>',
      '</button>'
    ].join('');
    const libraryButtons = libraries.map(function(item) {
      const active = item.id === activeId;
      const count = counts[item.id] == null ? item.count : counts[item.id];
      return [
        '<button type="button" data-library-filter="' + escapeHtml(item.id) + '" aria-pressed="' + (active ? 'true' : 'false') + '" class="block w-full rounded-lg border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50 ' + (active ? 'border-blue-300 bg-blue-50 ring-2 ring-blue-100' : 'border-gray-100 bg-slate-50') + '">',
        '  <div class="flex items-center justify-between gap-3">',
        '    <div class="font-bold text-slate-900"><i class="fa-solid fa-folder text-blue-500 mr-2"></i>' + escapeHtml(item.name) + '</div>',
        '    <span class="text-xs font-bold text-blue-600">' + escapeHtml(count) + '</span>',
        '  </div>',
        '  <div class="mt-1 text-xs text-slate-500">' + escapeHtml(item.description || ((item.category || '通用') + '知识库编号 ' + (item.codePrefix || '-'))) + '</div>',
        '</button>'
      ].join('');
    }).join('');
    list.innerHTML = allButton + (libraries.length ? libraryButtons : '<div class="mt-2 rounded-lg bg-slate-50 p-4 text-sm text-slate-500">暂无知识库目录</div>');
  }

  function renderTable() {
    const body = byId('knowledgeTableBody');
    if (!body || !hasSnapshot) return;
    const rows = filteredDocuments();
    body.innerHTML = rows.length ? rows.slice(0, 120).map(function(item) {
      const keywords = item.keywords.slice(0, 4);
      const label = statusLabel(item.status);
      return [
        '<tr>',
        '  <td>',
        '    <div class="font-bold text-slate-900">' + escapeHtml(item.title) + '</div>',
        '    <div class="mt-1 text-xs text-slate-500">' + escapeHtml(item.businessId || item.libraryName || item.source || '智能知识') + '</div>',
        '  </td>',
        '  <td>' + escapeHtml(item.category || item.type || '-') + '</td>',
        '  <td><span class="chip ' + statusChipClass(item.status) + '">' + escapeHtml(label) + '</span></td>',
        '  <td>' + (keywords.length ? keywords.map(function(word) { return '<span class="chip chip-gray mr-1 mb-1">' + escapeHtml(word) + '</span>'; }).join('') : '<span class="text-slate-400">-</span>') + '</td>',
        '  <td class="text-right"><button type="button" data-knowledge-detail="' + escapeHtml(item.id) + '" data-knowledge-title="' + escapeHtml(item.title) + '" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex">查看</button></td>',
        '</tr>'
      ].join('');
    }).join('') : '<tr><td colspan="5" class="py-8 text-center text-slate-400">暂无知识条目</td></tr>';
  }

  function syncMetrics() {
    const filters = currentFilterValues();
    const scoped = filteredDocuments({ ignoreStatus: true });
    const currentRows = filteredDocuments();
    const pending = documents.filter(function(item) { return statusKey(item.status) === 'pending'; }).length;
    const approved = documents.filter(function(item) { return statusKey(item.status) === 'approved'; }).length;
    const scopedPending = scoped.filter(function(item) { return statusKey(item.status) === 'pending'; }).length;
    const scopedApproved = scoped.filter(function(item) { return statusKey(item.status) === 'approved'; }).length;
    const scopedRejected = scoped.filter(function(item) { return statusKey(item.status) === 'rejected'; }).length;
    setText('knowledgeMetricTotal', documents.length);
    setText('knowledgeMetricPending', pending);
    setText('knowledgeMetricApproved', approved);
    setText('knowledgeMetricLibraries', libraries.length);
    setText('knowledgeStatusPending', scopedPending);
    setText('knowledgeStatusApproved', scopedApproved);
    setText('knowledgeStatusRejected', scopedRejected);
    setText('knowledgeFilteredCount', currentRows.length);
    setText('knowledgeLibraryTotalChip', libraries.length + ' 个');
    const select = byId('knowledgeLibraryFilter');
    const selectedOption = select && select.selectedOptions && select.selectedOptions[0] ? select.selectedOptions[0].textContent || '' : '';
    const currentName = filters.libraryId ? selectedOption.replace(/\\s*\\([^)]*\\)\\s*$/, '') : '全部知识库';
    setText('knowledgeCurrentLibraryName', currentName || '全部知识库');
  }

  function renderWorkbench() {
    if (!hasSnapshot) return;
    window.clearTimeout(renderTimer);
    renderFilters();
    renderLibraries();
    renderTable();
    syncMetrics();
  }

  function scheduleRender() {
    window.clearTimeout(renderTimer);
    renderTimer = window.setTimeout(renderWorkbench, 0);
  }

  async function loadSnapshot() {
    const results = await Promise.allSettled([
      adminRequest('GET', '/knowledge/documents'),
      adminRequest('GET', '/knowledge/libraries')
    ]);
    if (results[0].status === 'fulfilled') {
      documents = rowsFrom(results[0].value).map(normalizeDocument).filter(function(item) { return item.id; });
      hasSnapshot = true;
    }
    if (results[1].status === 'fulfilled') {
      libraries = rowsFrom(results[1].value).map(normalizeLibrary).filter(function(item) { return item.id; });
    }
    if (hasSnapshot) renderWorkbench();
  }

  function clearFilters() {
    ['knowledgeLibraryFilter', 'knowledgeRiskFilter', 'knowledgeKeyword'].forEach(function(id) {
      const node = byId(id);
      if (!node) return;
      node.value = '';
      node.dispatchEvent(new Event('input', { bubbles: true }));
    });
    scheduleRender();
  }

  function isKnowledgeActive() {
    const section = byId('knowledge');
    return !!(section && section.classList.contains('active'));
  }

  function exportKnowledge(event) {
    if (!isKnowledgeActive() || !hasSnapshot) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    const rows = filteredDocuments();
    if (!rows.length) {
      showFeedback('当前知识库没有可导出的数据', 'warn');
      return;
    }
    const csvRows = rows.map(function(item) {
      return {
        标题: item.title,
        分类: item.category || item.type,
        状态: statusLabel(item.status),
        知识库: item.libraryName || item.libraryId || '未归档',
        关键词: item.keywords.join('|')
      };
    });
    const headers = Object.keys(csvRows[0]);
    const newline = String.fromCharCode(10);
    const csv = String.fromCharCode(0xfeff) + [
      headers.join(','),
      csvRows.map(function(row) {
        return headers.map(function(header) {
          return '"' + String(row[header] == null ? '' : row[header]).replace(/"/g, '""') + '"';
        }).join(',');
      }).join(newline)
    ].join(newline);
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = '管理员端-knowledge-' + Date.now() + '.csv';
    link.click();
    URL.revokeObjectURL(url);
    showFeedback('已导出知识库当前结果，共 ' + rows.length + ' 条', 'success');
  }

  document.addEventListener('input', function(event) {
    const target = event.target;
    if (!target || !['knowledgeLibraryFilter', 'knowledgeRiskFilter', 'knowledgeKeyword'].includes(target.id)) return;
    scheduleRender();
  });

  document.body.addEventListener('click', function(event) {
    const clear = event.target.closest('#knowledgeClearFilters');
    if (clear) {
      event.preventDefault();
      clearFilters();
      return;
    }
    const libraryButton = event.target.closest('[data-library-filter]');
    if (libraryButton) {
      window.setTimeout(scheduleRender, 0);
    }
  });

  const exportBtn = byId('exportBtn');
  if (exportBtn) exportBtn.addEventListener('click', exportKnowledge, true);
  const refreshBtn = byId('refreshBtn');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', function() {
      window.setTimeout(loadSnapshot, 400);
    });
  }

  loadSnapshot();
  window.setInterval(function() {
    if (!document.hidden) loadSnapshot();
  }, 10000);
});
`;

const adminUserPermissionsScript = `
document.addEventListener('DOMContentLoaded', function() {
  if (!window.MaintenanceApi) return;

  const roleOptions = [
    { value: 'ADMINISTRATOR', label: '管理员' },
    { value: 'USER', label: '维修人员' }
  ];
  const systemGroupOptions = ['平台管理组', '外协人员', '未分组'];
  let groupOptions = systemGroupOptions.slice();
  let maintenanceTeams = [];
  let users = [];
  let renderTimer = 0;
  let activeUserId = '';
  let activeResetUserId = '';
  let createUserBusy = false;

  function byId(id) {
    return document.getElementById(id);
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  function unwrap(response) {
    let current = response;
    for (let index = 0; index < 3; index += 1) {
      if (!current || typeof current !== 'object' || !Object.prototype.hasOwnProperty.call(current, 'data')) break;
      current = current.data;
    }
    return current;
  }

  function rowsFrom(value) {
    const unwrapped = unwrap(value);
    if (Array.isArray(unwrapped)) return unwrapped;
    if (!unwrapped || typeof unwrapped !== 'object') return [];
    const keys = ['records', 'list', 'rows', 'content', 'items'];
    for (let index = 0; index < keys.length; index += 1) {
      if (Array.isArray(unwrapped[keys[index]])) return unwrapped[keys[index]];
    }
    return [];
  }

  async function adminRequest(method, path, data) {
    const response = await window.MaintenanceApi.requestEndpoint(
      { method: method, path: '/api' + path },
      { method: method, data: data || {}, strict: true }
    );
    return unwrap(response);
  }

  function showFeedback(message, type) {
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(showFeedback.timer);
    showFeedback.timer = window.setTimeout(function() {
      el.classList.add('hidden');
    }, 2600);
  }

  function normalizeRoleCode(value) {
    const text = String(value || '').trim();
    const upper = text.toUpperCase();
    if (upper.indexOf('ADMIN') >= 0 || text.indexOf('管理员') >= 0) return 'ADMINISTRATOR';
    return 'USER';
  }

  function roleLabel(value) {
    const code = normalizeRoleCode(value);
    if (code === 'ADMINISTRATOR') return '管理员';
    return '维修人员';
  }

  function roleChip(value) {
    const code = normalizeRoleCode(value);
    if (code === 'ADMINISTRATOR') return 'chip-blue';
    return 'chip-gray';
  }

  function defaultGroup(roleCode) {
    const code = normalizeRoleCode(roleCode);
    if (code === 'ADMINISTRATOR') return '平台管理组';
    return '维修班组';
  }

  function scopeFor(roleCode, fallback) {
    if (fallback) return fallback;
    const code = normalizeRoleCode(roleCode);
    if (code === 'ADMINISTRATOR') return '管理总览、审核中心、工单监管、知识库、设备、用户权限、系统日志';
    return '员工端工作台、工单处理、知识检索、设备查看';
  }

  function statusChip(status) {
    return status === '启用' ? 'chip-green' : 'chip-red';
  }

  function isCurrentUser(item) {
    const current = String(localStorage.getItem('username') || '').trim().toLowerCase();
    return !!current && String(item && item.username || '').trim().toLowerCase() === current;
  }

  function normalizeUser(item) {
    const roleCodes = Array.isArray(item.roleCodes) ? item.roleCodes : [];
    const roleCode = item.roleCode || roleCodes[0] || item.role || item.roleName || 'USER';
    const label = item.role && !String(item.role).includes('Maintenance') ? String(item.role) : roleLabel(roleCode);
    const group = item.groupName || item.group || item.department || defaultGroup(roleCode);
    const name = item.name || item.realName || item.username || '未命名用户';
    return {
      id: String(item.id || ''),
      username: String(item.username || item.account || item.id || ''),
      name: String(name),
      realName: String(item.realName || (item.username && item.name !== item.username ? item.name : '') || ''),
      groupName: String(group || '未分组'),
      role: label,
      roleCode: normalizeRoleCode(roleCode),
      scope: String(item.scope || scopeFor(roleCode, '')),
      phone: String(item.phone || ''),
      email: String(item.email || ''),
      status: String(item.status || '').includes('停') || item.status === 0 ? '停用' : '启用',
      lastLoginAt: String(item.lastLoginAt || '')
    };
  }

  function currentFilters() {
    return {
      group: byId('userGroupFilter') ? byId('userGroupFilter').value : '',
      role: byId('userRoleFilter') ? byId('userRoleFilter').value : '',
      status: byId('userStatusFilter') ? byId('userStatusFilter').value : '',
      keyword: byId('userKeyword') ? byId('userKeyword').value.trim().toLowerCase() : ''
    };
  }

  function filteredUsers() {
    const filters = currentFilters();
    return users.filter(function(item) {
      const text = [item.name, item.username, item.groupName, item.role, item.scope, item.phone, item.email, item.status].join(' ').toLowerCase();
      return (!filters.group || item.groupName === filters.group)
        && (!filters.role || item.roleCode === filters.role)
        && (!filters.status || item.status === filters.status)
        && (!filters.keyword || text.indexOf(filters.keyword) >= 0);
    });
  }

  function setText(id, value) {
    const el = byId(id);
    if (el) el.textContent = String(value);
  }

  function uniqueValues(rows, getter) {
    return Array.from(new Set(rows.map(getter).filter(Boolean)));
  }

  function renderSelectOptions(id, values, firstLabel, current) {
    const select = byId(id);
    if (!select) return;
    select.innerHTML = '<option value="">' + escapeHtml(firstLabel) + '</option>' + values.map(function(item) {
      const value = typeof item === 'object' ? item.value : item;
      const label = typeof item === 'object' ? item.label : item;
      return '<option value="' + escapeHtml(value) + '">' + escapeHtml(label) + '</option>';
    }).join('');
    select.value = values.some(function(item) {
      return String(typeof item === 'object' ? item.value : item) === String(current || '');
    }) ? current : '';
  }

  function renderFilters() {
    const filters = currentFilters();
    renderSelectOptions('userGroupFilter', uniqueValues(users, function(item) { return item.groupName; }), '全部分组', filters.group);
    renderSelectOptions('userRoleFilter', roleOptions, '全部角色', filters.role);
    const status = byId('userStatusFilter');
    if (status) status.value = filters.status;
  }

  function renderMetrics(rows) {
    const groups = uniqueValues(users, function(item) { return item.groupName; });
    setText('userMetricTotal', users.length);
    setText('userMetricEnabled', users.filter(function(item) { return item.status === '启用'; }).length);
    setText('userMetricAdmins', users.filter(function(item) { return item.roleCode === 'ADMINISTRATOR'; }).length);
    setText('userMetricGroups', groups.length);
    setText('userFilteredCount', rows.length);
  }

  function renderTable() {
    const body = byId('usersTableBody');
    if (!body) return;
    const rows = filteredUsers();
    body.innerHTML = rows.length ? rows.map(function(item) {
      const contact = [item.phone, item.email].filter(Boolean);
      return [
        '<tr>',
        '  <td>',
        '    <div class="font-bold text-slate-900">' + escapeHtml(item.name) + '</div>',
        '    <div class="mt-1 text-xs text-slate-500">' + escapeHtml(item.username || item.id) + '</div>',
        '  </td>',
        '  <td><span class="chip chip-gray">' + escapeHtml(item.groupName) + '</span></td>',
        '  <td><span class="chip ' + roleChip(item.roleCode) + '">' + escapeHtml(roleLabel(item.roleCode)) + '</span></td>',
        '  <td class="max-w-xl text-slate-600">' + escapeHtml(item.scope) + '</td>',
        '  <td>' + (contact.length ? contact.map(function(value) { return '<div class="text-xs text-slate-500">' + escapeHtml(value) + '</div>'; }).join('') : '<span class="text-slate-400">-</span>') + '</td>',
        '  <td><span class="chip ' + statusChip(item.status) + '">' + escapeHtml(item.status) + '</span></td>',
        '  <td class="text-right whitespace-nowrap">',
        '    <button type="button" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold" data-admin-user-edit="' + escapeHtml(item.id) + '">编辑</button>',
        '    <button type="button" class="focus-ring btn-quiet ml-1 rounded-lg px-3 py-1.5 text-xs font-bold" data-admin-user-reset="' + escapeHtml(item.id) + '">重置密码</button>',
        isCurrentUser(item)
          ? '    <button type="button" class="focus-ring btn-quiet ml-1 cursor-not-allowed rounded-lg px-3 py-1.5 text-xs font-bold opacity-50" disabled title="当前登录账号不能停用">当前账号</button>'
          : '    <button type="button" class="focus-ring btn-quiet ml-1 rounded-lg px-3 py-1.5 text-xs font-bold" data-user-toggle="' + escapeHtml(item.id) + '">' + (item.status === '启用' ? '停用' : '启用') + '</button>',
        '  </td>',
        '</tr>'
      ].join('');
    }).join('') : '<tr><td colspan="7" class="py-8 text-center text-slate-400">没有符合条件的用户</td></tr>';
    renderMetrics(rows);
  }

  function renderAll() {
    renderFilters();
    renderTable();
  }

  function scheduleRender() {
    window.clearTimeout(renderTimer);
    renderTimer = window.setTimeout(renderAll, 0);
  }

  async function loadUsers() {
    try {
      const responses = await Promise.all([
        adminRequest('GET', '/users'),
        adminRequest('GET', '/maintenance-teams?includeDisabled=true').catch(function() { return []; })
      ]);
      const rows = rowsFrom(responses[0]);
      const teams = rowsFrom(responses[1]);
      maintenanceTeams = teams;
      const maintenanceGroups = teams.filter(function(team) {
        return String(team.status || team.team_status || 'ACTIVE') === 'ACTIVE';
      }).map(function(team) {
        return String(team.teamName || team.team_name || '').trim();
      }).filter(Boolean);
      groupOptions = Array.from(new Set(systemGroupOptions.concat(maintenanceGroups)));
      users = rows.map(normalizeUser).filter(function(item) { return item.id; });
      renderAll();
    } catch (error) {
      showFeedback('用户权限数据加载失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    }
  }

  function optionHtml(options, selected) {
    return options.map(function(option) {
      const value = typeof option === 'object' ? option.value : option;
      const label = typeof option === 'object' ? option.label : option;
      return '<option value="' + escapeHtml(value) + '"' + (String(value) === String(selected || '') ? ' selected' : '') + '>' + escapeHtml(label) + '</option>';
    }).join('');
  }

  function enhanceCreateUserForm() {
    const fields = byId('createFields');
    if (!fields || !fields.querySelector('input[name="username"]') || fields.querySelector('[name="roleCode"]')) return;
    fields.insertAdjacentHTML('beforeend', [
      '<label class="text-xs font-bold text-blue-700">用户分组<select name="groupName" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">' + optionHtml(groupOptions, groupOptions.indexOf('综合检修班组') >= 0 ? '综合检修班组' : '未分组') + '</select></label>',
      '<label class="text-xs font-bold text-blue-700">用户角色<select name="roleCode" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">' + optionHtml(roleOptions, 'USER') + '</select></label>'
    ].join(''));
  }

  function resolveTeamId(groupName) {
    const name = String(groupName || '').trim();
    if (!name || systemGroupOptions.includes(name)) return null;
    const team = maintenanceTeams.find(function(item) {
      const status = String(item.status || item.team_status || 'ACTIVE').toUpperCase();
      const teamName = String(item.teamName || item.team_name || '').trim();
      return status === 'ACTIVE' && teamName === name;
    });
    return team && team.id != null ? Number(team.id) : null;
  }

  async function handleCreateUserSubmit(event) {
    const form = event.target;
    const modal = byId('createModal');
    if (!form || form.id !== 'createForm' || !modal || modal.classList.contains('hidden')
      || !form.querySelector('input[name="username"]')) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    if (createUserBusy) return;

    const payload = Object.fromEntries(new FormData(form).entries());
    payload.username = String(payload.username || '').trim();
    payload.password = String(payload.password || '');
    payload.realName = String(payload.realName || '').trim();
    payload.phone = String(payload.phone || '').trim();
    payload.email = String(payload.email || '').trim();
    payload.roleCode = normalizeRoleCode(payload.roleCode || 'USER');
    payload.groupName = String(payload.groupName || (payload.roleCode === 'ADMINISTRATOR' ? '平台管理组' : '未分组')).trim();
    const teamId = payload.roleCode === 'USER' ? resolveTeamId(payload.groupName) : null;
    if (teamId) payload.teamId = teamId;
    else delete payload.teamId;
    if (payload.roleCode === 'USER' && !systemGroupOptions.includes(payload.groupName) && !teamId) {
      payload.groupName = '未分组';
    }
    if (payload.roleCode === 'ADMINISTRATOR') payload.groupName = '平台管理组';

    const submit = byId('createSubmitBtn');
    createUserBusy = true;
    if (submit) submit.disabled = true;
    try {
      await adminRequest('POST', '/admin/users', payload);
      modal.classList.add('hidden');
      modal.classList.remove('flex');
      form.reset();
      await loadUsers();
      showFeedback('用户已创建，用户权限清单已同步刷新。', 'success');
    } catch (error) {
      showFeedback('新增用户失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      createUserBusy = false;
      if (submit) submit.disabled = false;
    }
  }

  function ensureEditModal() {
    let modal = byId('adminUserEditModal');
    if (modal) return modal;
    modal = document.createElement('div');
    modal.id = 'adminUserEditModal';
    modal.className = 'fixed inset-0 z-[74] hidden items-center justify-center bg-slate-900/40 px-4';
    modal.innerHTML = [
      '<div class="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="flex items-center justify-between border-b border-gray-100 px-5 py-4">',
      '    <div><h3 class="text-base font-black text-slate-900">编辑用户权限</h3><p class="mt-1 text-xs text-slate-500">保存后管理员端用户清单会同步刷新。</p></div>',
      '    <button type="button" data-admin-user-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700"><i class="fa-solid fa-xmark"></i></button>',
      '  </div>',
      '  <form id="adminUserEditForm" class="grid gap-3 px-5 py-4 sm:grid-cols-2">',
      '    <label class="text-xs font-bold text-blue-700">登录账号<input name="username" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required></label>',
      '    <label class="text-xs font-bold text-blue-700">用户名称<input name="realName" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" required></label>',
      '    <label class="text-xs font-bold text-blue-700">用户分组<select name="groupName" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="text-xs font-bold text-blue-700">角色<select name="roleCode" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></select></label>',
      '    <label class="text-xs font-bold text-blue-700">手机号<input name="phone" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></label>',
      '    <label class="text-xs font-bold text-blue-700">邮箱<input name="email" type="email" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"></label>',
      '    <label class="text-xs font-bold text-blue-700">状态<select name="status" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none"><option value="启用">启用</option><option value="停用">停用</option></select></label>',
      '    <label class="text-xs font-bold text-blue-700 sm:col-span-2">权限范围<textarea name="scope" rows="3" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm leading-6 focus:border-blue-500 focus:outline-none" disabled></textarea></label>',
      '    <div class="sm:col-span-2 flex items-center justify-between gap-3 border-t border-gray-100 pt-4">',
      '      <span id="adminUserEditHint" class="text-xs font-bold text-slate-500"></span>',
      '      <div class="flex gap-2"><button type="button" data-admin-user-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button><button id="adminUserEditSubmit" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold">保存</button></div>',
      '    </div>',
      '  </form>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
    modal.addEventListener('click', function(event) {
      if (event.target === modal || event.target.closest('[data-admin-user-close]')) closeEditModal();
    });
    modal.querySelector('form').addEventListener('submit', submitEdit);
    modal.querySelector('[name="roleCode"]').addEventListener('change', function(event) {
      modal.querySelector('[name="scope"]').value = scopeFor(event.target.value, '');
    });
    return modal;
  }

  function openEditModal(id) {
    const user = users.find(function(item) { return item.id === String(id); });
    if (!user) {
      showFeedback('用户不存在，请刷新后再试。', 'warn');
      return;
    }
    activeUserId = user.id;
    const modal = ensureEditModal();
    const form = byId('adminUserEditForm');
    form.reset();
    form.elements.username.value = user.username || user.id;
    form.elements.realName.value = user.realName || user.name;
    form.elements.groupName.innerHTML = optionHtml(groupOptions.includes(user.groupName) ? groupOptions : [user.groupName].concat(groupOptions), user.groupName);
    form.elements.roleCode.innerHTML = optionHtml(roleOptions, user.roleCode);
    form.elements.phone.value = user.phone;
    form.elements.email.value = user.email;
    form.elements.status.value = user.status;
    form.elements.status.disabled = isCurrentUser(user);
    form.elements.status.title = isCurrentUser(user) ? '当前登录账号不能停用' : '';
    form.elements.scope.value = scopeFor(user.roleCode, user.scope);
    const hint = byId('adminUserEditHint');
    if (hint) hint.textContent = isCurrentUser(user) ? '当前登录账号不可停用' : '用户 ID：' + user.id;
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
  }

  function closeEditModal() {
    const modal = byId('adminUserEditModal');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    activeUserId = '';
  }

  async function submitEdit(event) {
    event.preventDefault();
    if (!activeUserId) return;
    const form = event.currentTarget;
    const submit = byId('adminUserEditSubmit');
    const payload = {
      username: form.elements.username.value.trim(),
      realName: form.elements.realName.value.trim(),
      groupName: form.elements.groupName.value,
      roleCode: form.elements.roleCode.value,
      phone: form.elements.phone.value.trim(),
      email: form.elements.email.value.trim(),
      status: form.elements.status.disabled ? '启用' : form.elements.status.value
    };
    submit.disabled = true;
    try {
      await adminRequest('PATCH', '/admin/users/' + encodeURIComponent(activeUserId), payload);
      closeEditModal();
      await loadUsers();
      showFeedback('用户权限已保存。', 'success');
    } catch (error) {
      showFeedback('保存用户权限失败：' + (error && error.message ? error.message : '请稍后重试'), 'error');
    } finally {
      submit.disabled = false;
    }
  }

  function ensureResetPasswordModal() {
    let modal = byId('adminUserResetPasswordModal');
    if (modal) return modal;
    modal = document.createElement('div');
    modal.id = 'adminUserResetPasswordModal';
    modal.className = 'fixed inset-0 z-[76] hidden items-center justify-center bg-slate-950/45 px-4';
    modal.innerHTML = [
      '<div class="w-full max-w-lg overflow-hidden rounded-2xl bg-white shadow-2xl ring-1 ring-black/5">',
      '  <div class="flex items-start gap-4 border-b border-gray-100 px-6 py-5">',
      '    <span class="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-700"><i class="fa-solid fa-key"></i></span>',
      '    <div class="min-w-0 flex-1"><h3 class="text-base font-black text-slate-950">重置员工登录密码</h3><p id="adminUserResetPasswordSubtitle" class="mt-1 text-sm leading-5 text-slate-500"></p></div>',
      '    <button type="button" data-admin-user-reset-close class="focus-ring rounded-lg p-2 text-slate-400 hover:bg-slate-50 hover:text-slate-700" aria-label="关闭"><i class="fa-solid fa-xmark"></i></button>',
      '  </div>',
      '  <form id="adminUserResetPasswordForm" class="px-6 py-5">',
      '    <div class="rounded-xl border border-orange-100 bg-orange-50 px-4 py-3 text-xs leading-5 text-orange-800"><i class="fa-solid fa-shield-halved mr-1.5"></i>新密码仅用于本次重置，请通过安全方式告知员工，并提醒员工登录后及时修改。</div>',
      '    <div class="mt-4 grid gap-3">',
      '      <label class="text-xs font-bold text-blue-700">新密码<input name="newPassword" type="text" minlength="6" maxlength="72" autocomplete="off" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2.5 text-sm font-semibold tracking-wide outline-none focus:border-blue-500" required></label>',
      '      <label class="text-xs font-bold text-blue-700">确认新密码<input name="confirmPassword" type="password" minlength="6" maxlength="72" autocomplete="new-password" class="mt-1 w-full rounded-lg border border-gray-200 px-3 py-2.5 text-sm outline-none focus:border-blue-500" required></label>',
      '    </div>',
      '    <div id="adminUserResetPasswordError" class="mt-3 hidden rounded-lg border border-red-100 bg-red-50 px-3 py-2 text-sm font-bold text-red-700"></div>',
      '    <div class="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-gray-100 pt-4">',
      '      <button id="adminUserGeneratePassword" type="button" class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold"><i class="fa-solid fa-wand-magic-sparkles mr-1.5"></i>生成临时密码</button>',
      '      <div class="flex gap-2"><button type="button" data-admin-user-reset-close class="focus-ring btn-quiet rounded-lg px-4 py-2 text-sm font-bold">取消</button><button id="adminUserResetPasswordSubmit" type="submit" class="focus-ring btn-primary rounded-lg px-4 py-2 text-sm font-bold">确认重置</button></div>',
      '    </div>',
      '  </form>',
      '</div>'
    ].join('');
    document.body.appendChild(modal);
    modal.addEventListener('click', function(event) {
      if (event.target === modal || event.target.closest('[data-admin-user-reset-close]')) closeResetPasswordModal();
    });
    modal.querySelector('form').addEventListener('submit', submitResetPassword);
    byId('adminUserGeneratePassword').addEventListener('click', function() {
      const password = generateTemporaryPassword();
      const form = byId('adminUserResetPasswordForm');
      form.elements.newPassword.value = password;
      form.elements.confirmPassword.value = password;
      form.elements.newPassword.focus();
      form.elements.newPassword.select();
    });
    return modal;
  }

  function generateTemporaryPassword() {
    const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#';
    const values = new Uint32Array(12);
    crypto.getRandomValues(values);
    return Array.from(values, function(value) { return alphabet[value % alphabet.length]; }).join('');
  }

  function openResetPasswordModal(id) {
    const user = users.find(function(item) { return item.id === String(id); });
    if (!user) {
      showFeedback('用户不存在，请刷新后再试。', 'warn');
      return;
    }
    activeResetUserId = user.id;
    const modal = ensureResetPasswordModal();
    const form = byId('adminUserResetPasswordForm');
    form.reset();
    byId('adminUserResetPasswordSubtitle').textContent = '正在为“' + user.name + '”（' + user.username + '）设置新的登录密码。';
    byId('adminUserResetPasswordError').classList.add('hidden');
    modal.classList.remove('hidden');
    modal.classList.add('flex');
    document.body.style.overflow = 'hidden';
    form.elements.newPassword.focus();
  }

  function closeResetPasswordModal() {
    const modal = byId('adminUserResetPasswordModal');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.classList.remove('flex');
    document.body.style.overflow = '';
    activeResetUserId = '';
  }

  async function submitResetPassword(event) {
    event.preventDefault();
    if (!activeResetUserId) return;
    const form = event.currentTarget;
    const newPassword = form.elements.newPassword.value;
    const confirmPassword = form.elements.confirmPassword.value;
    const error = byId('adminUserResetPasswordError');
    if (newPassword.length < 6 || newPassword.length > 72) {
      error.textContent = '新密码长度需为 6 到 72 位。';
      error.classList.remove('hidden');
      return;
    }
    if (newPassword !== confirmPassword) {
      error.textContent = '两次输入的新密码不一致。';
      error.classList.remove('hidden');
      return;
    }
    const submit = byId('adminUserResetPasswordSubmit');
    submit.disabled = true;
    try {
      await adminRequest('POST', '/admin/users/' + encodeURIComponent(activeResetUserId) + '/reset-password', { newPassword: newPassword });
      closeResetPasswordModal();
      showFeedback('员工密码已重置，请通过安全方式通知本人。', 'success');
    } catch (requestError) {
      error.textContent = requestError && requestError.message ? requestError.message : '密码重置失败，请稍后重试。';
      error.classList.remove('hidden');
    } finally {
      submit.disabled = false;
    }
  }

  function clearFilters() {
    ['userGroupFilter', 'userRoleFilter', 'userStatusFilter', 'userKeyword'].forEach(function(id) {
      const node = byId(id);
      if (!node) return;
      node.value = '';
      node.dispatchEvent(new Event('input', { bubbles: true }));
    });
    scheduleRender();
  }

  function isUsersActive() {
    const section = byId('users');
    return !!(section && section.classList.contains('active'));
  }

  function exportUsers(event) {
    if (!isUsersActive()) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    const rows = filteredUsers();
    if (!rows.length) {
      showFeedback('当前用户页没有可导出的数据', 'warn');
      return;
    }
    const csvRows = rows.map(function(item) {
      return {
        用户名称: item.name,
        登录账号: item.username,
        分组: item.groupName,
        角色: roleLabel(item.roleCode),
        权限范围: item.scope,
        手机号: item.phone,
        邮箱: item.email,
        状态: item.status
      };
    });
    const headers = Object.keys(csvRows[0]);
    const newline = String.fromCharCode(10);
    const csv = String.fromCharCode(0xfeff) + [
      headers.join(','),
      csvRows.map(function(row) {
        return headers.map(function(header) {
          return '"' + String(row[header] == null ? '' : row[header]).replace(/"/g, '""') + '"';
        }).join(',');
      }).join(newline)
    ].join(newline);
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = '管理员端-users-' + Date.now() + '.csv';
    link.click();
    URL.revokeObjectURL(url);
    showFeedback('已导出用户权限当前结果，共 ' + rows.length + ' 条', 'success');
  }

  document.addEventListener('input', function(event) {
    const target = event.target;
    if (!target || !['userGroupFilter', 'userRoleFilter', 'userStatusFilter', 'userKeyword'].includes(target.id)) return;
    scheduleRender();
  });

  document.addEventListener('keydown', function(event) {
    if (event.key === 'Escape' && byId('adminUserEditModal') && !byId('adminUserEditModal').classList.contains('hidden')) {
      closeEditModal();
    }
    if (event.key === 'Escape' && byId('adminUserResetPasswordModal') && !byId('adminUserResetPasswordModal').classList.contains('hidden')) {
      closeResetPasswordModal();
    }
  });

  document.body.addEventListener('click', function(event) {
    const clear = event.target.closest('#userClearFilters');
    if (clear) {
      event.preventDefault();
      clearFilters();
      return;
    }
    const edit = event.target.closest('[data-admin-user-edit]');
    if (edit) {
      event.preventDefault();
      event.stopPropagation();
      openEditModal(edit.dataset.adminUserEdit);
      return;
    }
    const resetPassword = event.target.closest('[data-admin-user-reset]');
    if (resetPassword) {
      event.preventDefault();
      event.stopPropagation();
      openResetPasswordModal(resetPassword.dataset.adminUserReset);
      return;
    }
    if (event.target.closest('[data-user-toggle]')) {
      window.setTimeout(loadUsers, 700);
    }
  }, true);

  const createFields = byId('createFields');
  if (createFields) {
    new MutationObserver(enhanceCreateUserForm).observe(createFields, { childList: true, subtree: true });
  }
  document.addEventListener('submit', handleCreateUserSubmit, true);
  const exportBtn = byId('exportBtn');
  if (exportBtn) exportBtn.addEventListener('click', exportUsers, true);
  const refreshBtn = byId('refreshBtn');
  if (refreshBtn) refreshBtn.addEventListener('click', function() { window.setTimeout(loadUsers, 400); });

  loadUsers();
  window.setInterval(function() {
    if (!document.hidden) loadUsers();
  }, 10000);
});
`;

const adminSharedHelpersScript = `
(function() {
  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function(char) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[char];
    });
  }

  window.uniqueOptions = window.uniqueOptions || function(items, key) {
    const seen = new Set();
    return (Array.isArray(items) ? items : []).reduce(function(result, item) {
      const value = item && item[key] != null ? String(item[key]).trim() : '';
      if (!value || seen.has(value)) return result;
      seen.add(value);
      result.push(value);
      return result;
    }, []);
  };

  window.setOptions = window.setOptions || function(selectId, options) {
    const select = document.getElementById(selectId);
    if (!select) return;
    const current = select.value;
    const placeholderOption = select.querySelector('option[value=""]');
    const placeholder = placeholderOption ? placeholderOption.textContent : '全部';
    const normalized = window.uniqueOptions((options || []).map(function(value) {
      return { value: value };
    }), 'value');
    select.innerHTML = '<option value="">' + escapeHtml(placeholder || '全部') + '</option>' +
      normalized.map(function(value) {
        return '<option value="' + escapeHtml(value) + '">' + escapeHtml(value) + '</option>';
      }).join('');
    if (current && normalized.includes(current)) select.value = current;
  };
})();
`;

const adminProfileSettingsScript = `
document.addEventListener('DOMContentLoaded', function() {
  const PROFILE_KEY = 'aifix:admin:profile';
  const SETTINGS_KEY = 'aifix:admin:settings';
  let avatarObjectUrl = '';

  function byId(id) {
    return document.getElementById(id);
  }

  function feedback(message, type) {
    if (typeof window.showFeedback === 'function') {
      window.showFeedback(message, type || 'info');
      return;
    }
    const el = byId('feedback');
    if (!el) return;
    const styles = {
      info: 'border-blue-200 bg-blue-50 text-blue-700',
      success: 'border-green-200 bg-green-50 text-green-700',
      warn: 'border-orange-200 bg-orange-50 text-orange-700',
      error: 'border-red-200 bg-red-50 text-red-700'
    };
    el.className = 'rounded-lg border px-4 py-3 text-sm font-semibold ' + (styles[type] || styles.info);
    el.textContent = message;
    el.classList.remove('hidden');
    window.clearTimeout(feedback.timer);
    feedback.timer = window.setTimeout(function() { el.classList.add('hidden'); }, 2600);
  }

  function readJson(key, fallback) {
    try {
      const value = JSON.parse(localStorage.getItem(key) || 'null');
      return value && typeof value === 'object' ? value : fallback;
    } catch {
      return fallback;
    }
  }

  function unwrap(response) {
    let current = response;
    for (let index = 0; index < 3; index += 1) {
      if (!current || typeof current !== 'object' || !Object.prototype.hasOwnProperty.call(current, 'data')) break;
      current = current.data;
    }
    return current;
  }

  function currentUsername() {
    return localStorage.getItem('username') || 'admin';
  }

  function defaultProfile() {
    return {
      username: currentUsername(),
      name: localStorage.getItem('admin_name') || '系统管理员',
      phone: localStorage.getItem('admin_phone') || '',
      email: localStorage.getItem('admin_email') || '',
      groupName: localStorage.getItem('admin_group_name') || '平台管理组',
      avatarUrl: '',
      department: localStorage.getItem('admin_department') || '信息技术部',
      roleTitle: localStorage.getItem('admin_role_title') || '平台管理员',
      savedAt: localStorage.getItem('admin_profile_saved_at') || ''
    };
  }

  function setValue(id, value) {
    const node = byId(id);
    if (node) node.value = value || '';
  }

  function getValue(id) {
    const node = byId(id);
    return node ? String(node.value || '').trim() : '';
  }

  function initials(name) {
    return String(name || '管').trim().slice(0, 1) || '管';
  }

  function updateProfileSummary(profile) {
    const displayName = byId('adminProfileDisplayName');
    const displayMeta = byId('adminProfileDisplayMeta');
    const savedAt = byId('adminProfileSavedAt');
    const avatar = byId('adminProfileAvatar');
    if (displayName) displayName.textContent = profile.name || '系统管理员';
    if (displayMeta) displayMeta.textContent = (profile.roleTitle || '平台管理员') + ' / ' + (profile.department || profile.groupName || '未填写部门');
    if (savedAt) savedAt.textContent = profile.savedAt || '尚未保存';
    const avatarNodes = [avatar].concat(Array.from(document.querySelectorAll('.app-avatar'))).filter(Boolean);
    avatarNodes.forEach(function(node) {
      node.replaceChildren();
      if (avatarObjectUrl) {
        const image = document.createElement('img');
        image.src = avatarObjectUrl;
        image.alt = '';
        image.className = 'h-full w-full rounded-[inherit] object-cover';
        node.appendChild(image);
      } else {
        node.textContent = initials(profile.name);
      }
    });
    document.querySelectorAll('[data-current-admin-name]').forEach(function(node) {
      node.textContent = profile.name || '系统管理员';
    });
  }

  async function loadProfile() {
    let profile = Object.assign(defaultProfile(), readJson(PROFILE_KEY, {}));
    try {
      if (window.MaintenanceApi && typeof window.MaintenanceApi.getCurrentProfile === 'function') {
        const remote = unwrap(await window.MaintenanceApi.getCurrentProfile());
        if (remote && typeof remote === 'object') {
          profile = Object.assign(profile, remote, {
            name: remote.name || remote.realName || profile.name,
            savedAt: profile.savedAt
          });
        }
      }
    } catch (error) {
      console.warn('[profile] load from server failed, using local cache:', error);
    }
    profile.username = profile.username || currentUsername();
    setValue('adminProfileUsername', profile.username);
    setValue('adminProfileName', profile.name);
    setValue('adminProfilePhone', profile.phone);
    setValue('adminProfileEmail', profile.email);
    setValue('adminProfileDepartment', profile.department);
    setValue('adminProfileRoleTitle', profile.roleTitle);
    updateProfileSummary(profile);
    if (profile.avatarUrl && window.MaintenanceApi && typeof window.MaintenanceApi.getCurrentAvatarBlob === 'function') {
      try {
        const blob = await window.MaintenanceApi.getCurrentAvatarBlob();
        if (avatarObjectUrl) URL.revokeObjectURL(avatarObjectUrl);
        avatarObjectUrl = URL.createObjectURL(blob);
        updateProfileSummary(profile);
      } catch (error) {
        console.warn('[profile] avatar load failed:', error);
      }
    }
    localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
    const error = byId('adminProfileError');
    if (error) error.classList.add('hidden');
  }

  function validateProfile(profile) {
    if (!profile.name) return '请填写姓名';
    if (profile.phone && !/^1[3-9]\\d{9}$/.test(profile.phone)) return '手机号格式不正确';
    if (profile.email && !/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$/.test(profile.email)) return '邮箱格式不正确';
    if (!profile.department) return '请填写部门';
    return '';
  }

  async function saveProfile(event) {
    event.preventDefault();
    const profile = {
      username: currentUsername(),
      name: getValue('adminProfileName'),
      phone: getValue('adminProfilePhone'),
      email: getValue('adminProfileEmail'),
      groupName: readJson(PROFILE_KEY, {}).groupName || '平台管理组',
      department: getValue('adminProfileDepartment'),
      roleTitle: getValue('adminProfileRoleTitle') || '平台管理员',
      savedAt: new Date().toLocaleString('zh-CN', { hour12: false })
    };
    const message = validateProfile(profile);
    const error = byId('adminProfileError');
    if (message) {
      if (error) {
        error.textContent = message;
        error.classList.remove('hidden');
      }
      feedback(message, 'warn');
      return;
    }
    const saveButton = byId('adminProfileSaveBtn');
    if (saveButton) saveButton.disabled = true;
    try {
      if (window.MaintenanceApi && typeof window.MaintenanceApi.updateCurrentProfile === 'function') {
        const remote = unwrap(await window.MaintenanceApi.updateCurrentProfile({ realName: profile.name, phone: profile.phone, email: profile.email }));
        if (remote && typeof remote === 'object') Object.assign(profile, remote, { name: remote.name || remote.realName || profile.name, savedAt: profile.savedAt });
      }
    } catch (requestError) {
      if (error) {
        error.textContent = requestError && requestError.message ? requestError.message : '个人信息保存失败';
        error.classList.remove('hidden');
      }
      feedback(requestError && requestError.message ? requestError.message : '个人信息保存失败', 'error');
      if (saveButton) saveButton.disabled = false;
      return;
    }
    localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
    localStorage.setItem('admin_name', profile.name);
    localStorage.setItem('admin_phone', profile.phone);
    localStorage.setItem('admin_email', profile.email);
    localStorage.setItem('admin_group_name', profile.groupName || '平台管理组');
    localStorage.setItem('admin_department', profile.department);
    localStorage.setItem('admin_role_title', profile.roleTitle);
    localStorage.setItem('admin_profile_saved_at', profile.savedAt);
    updateProfileSummary(profile);
    if (error) error.classList.add('hidden');
    feedback('个人信息已保存。', 'success');
    if (saveButton) saveButton.disabled = false;
  }

  async function uploadProfileAvatar(event) {
    const input = event.target;
    const file = input && input.files ? input.files[0] : null;
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) {
      feedback('头像图片不能超过 2 MB。', 'warn');
      input.value = '';
      return;
    }
    if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) {
      feedback('请选择 JPG、PNG、WebP 或 GIF 图片。', 'warn');
      input.value = '';
      return;
    }
    const button = byId('adminProfileAvatarButton');
    if (button) {
      button.disabled = true;
      button.innerHTML = '<i class="fa-solid fa-circle-notch fa-spin mr-1.5"></i>正在上传';
    }
    try {
      const saved = unwrap(await window.MaintenanceApi.uploadCurrentAvatar(file));
      const profile = Object.assign(defaultProfile(), readJson(PROFILE_KEY, {}), saved || {});
      localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
      const blob = await window.MaintenanceApi.getCurrentAvatarBlob();
      if (avatarObjectUrl) URL.revokeObjectURL(avatarObjectUrl);
      avatarObjectUrl = URL.createObjectURL(blob);
      updateProfileSummary(profile);
      feedback('管理员头像已更新。', 'success');
    } catch (error) {
      feedback(error && error.message ? error.message : '头像上传失败，请稍后重试。', 'error');
    } finally {
      input.value = '';
      if (button) {
        button.disabled = false;
        button.innerHTML = '<i class="fa-solid fa-camera mr-1.5"></i>更换管理员头像';
      }
    }
  }

  function defaultSettings() {
    return {
      systemName: '智能设备检修系统',
      supportContact: '',
      allowRegistration: true,
      maintenanceMode: false,
      notifyWorkOrder: true,
      notifyExperience: true,
      notifySystemError: true,
      sessionTimeout: 60,
      pageSize: 20,
      enableAIDiagnosis: true,
      logRetentionDays: 30,
      backupSchedule: 'daily',
      savedAt: ''
    };
  }

  function setChecked(id, checked) {
    const node = byId(id);
    if (node) node.checked = !!checked;
  }

  function getChecked(id) {
    const node = byId(id);
    return !!(node && node.checked);
  }

  function updateSettingsSummary(settings) {
    const summary = byId('adminSettingsSummary');
    if (!summary) return;
    const notices = [
      settings.notifyWorkOrder ? '工单提醒' : '',
      settings.notifyExperience ? '经验提醒' : '',
      settings.notifySystemError ? '异常提醒' : ''
    ].filter(Boolean).join('、') || '未启用提醒';
    const schedule = settings.backupSchedule === 'weekly' ? '每周备份' : settings.backupSchedule === 'manual' ? '手动备份' : '每日备份';
    const access = settings.maintenanceMode ? '维护模式已开启' : (settings.allowRegistration ? '开放注册' : '关闭注册');
    summary.textContent = (settings.systemName || '智能设备检修系统') + '；' + access + '；' + notices + '；会话 ' + settings.sessionTimeout + ' 分钟；每页 ' + settings.pageSize + ' 条；日志保留 ' + settings.logRetentionDays + ' 天；' + schedule + (settings.savedAt ? '；最近保存 ' + settings.savedAt : '。');
  }

  function applySettings(settings) {
    setValue('settingSystemName', settings.systemName);
    setValue('settingSupportContact', settings.supportContact);
    setChecked('settingAllowRegistration', settings.allowRegistration);
    setChecked('settingMaintenanceMode', settings.maintenanceMode);
    setChecked('settingNotifyWorkOrder', settings.notifyWorkOrder);
    setChecked('settingNotifyExperience', settings.notifyExperience);
    setChecked('settingNotifySystemError', settings.notifySystemError);
    setValue('settingSessionTimeout', String(settings.sessionTimeout));
    setValue('settingPageSize', String(settings.pageSize));
    setChecked('settingEnableAIDiagnosis', settings.enableAIDiagnosis);
    setValue('settingLogRetentionDays', String(settings.logRetentionDays));
    setValue('settingBackupSchedule', settings.backupSchedule);
    updateSettingsSummary(settings);
  }

  function loadSettings() {
    const settings = Object.assign(defaultSettings(), readJson(SETTINGS_KEY, {}), readJson('admin_settings', {}));
    applySettings(settings);
    if (window.MaintenanceApi && typeof window.MaintenanceApi.getSystemSettings === 'function') {
      window.MaintenanceApi.getSystemSettings().then(function(remote) {
        const payload = remote && remote.data !== undefined ? remote.data : remote;
        if (!payload || Array.isArray(payload) || typeof payload !== 'object') return;
        const merged = Object.assign(defaultSettings(), settings, payload);
        localStorage.setItem(SETTINGS_KEY, JSON.stringify(merged));
        localStorage.setItem('admin_settings', JSON.stringify(merged));
        applySettings(merged);
      }).catch(function(error) {
        console.warn('[settings] load from server failed, using local cache:', error);
      });
    }
  }

  function collectSettings() {
    return {
      systemName: getValue('settingSystemName') || '智能设备检修系统',
      supportContact: getValue('settingSupportContact'),
      allowRegistration: getChecked('settingAllowRegistration'),
      maintenanceMode: getChecked('settingMaintenanceMode'),
      notifyWorkOrder: getChecked('settingNotifyWorkOrder'),
      notifyExperience: getChecked('settingNotifyExperience'),
      notifySystemError: getChecked('settingNotifySystemError'),
      sessionTimeout: Number(getValue('settingSessionTimeout') || 60),
      pageSize: Number(getValue('settingPageSize') || 20),
      enableAIDiagnosis: getChecked('settingEnableAIDiagnosis'),
      logRetentionDays: Number(getValue('settingLogRetentionDays') || 30),
      backupSchedule: getValue('settingBackupSchedule') || 'daily',
      savedAt: new Date().toLocaleString('zh-CN', { hour12: false })
    };
  }

  function validateSettings(settings) {
    if (!settings.systemName || settings.systemName.length > 40) return '系统名称需为 1 到 40 个字符';
    if (![30, 60, 120, 240].includes(settings.sessionTimeout)) return '请选择有效的会话超时时间';
    if (settings.pageSize < 10 || settings.pageSize > 100) return '列表每页条数需在 10 到 100 之间';
    if (settings.logRetentionDays < 7 || settings.logRetentionDays > 365) return '日志保留天数需在 7 到 365 之间';
    return '';
  }

  async function saveSettings(event) {
    event.preventDefault();
    const settings = collectSettings();
    const message = validateSettings(settings);
    if (message) {
      feedback(message, 'warn');
      return;
    }
    try {
      let saved = settings;
      if (window.MaintenanceApi && typeof window.MaintenanceApi.updateSystemSettings === 'function') {
        const response = await window.MaintenanceApi.updateSystemSettings(settings);
        const payload = response && response.data !== undefined ? response.data : response;
        if (payload && !Array.isArray(payload) && typeof payload === 'object') saved = Object.assign({}, settings, payload);
      }
      saved.savedAt = settings.savedAt;
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(saved));
      localStorage.setItem('admin_settings', JSON.stringify(saved));
      updateSettingsSummary(saved);
      feedback('系统设置已保存并同步到服务端。', 'success');
    } catch (error) {
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
      localStorage.setItem('admin_settings', JSON.stringify(settings));
      updateSettingsSummary(settings);
      feedback('服务端暂不可用，设置已保存到本机缓存。', 'warn');
    }
  }

  function resetSettings() {
    localStorage.removeItem(SETTINGS_KEY);
    localStorage.removeItem('admin_settings');
    loadSettings();
    feedback('设置已恢复默认。', 'success');
  }

  async function savePassword(event) {
    event.preventDefault();
    const oldPassword = getValue('adminOldPassword');
    const newPassword = getValue('adminNewPassword');
    const confirmPassword = getValue('adminConfirmPassword');
    if (!oldPassword || !newPassword || !confirmPassword) {
      feedback('请填写完整密码信息。', 'warn');
      return;
    }
    if (newPassword.length < 6) {
      feedback('新密码不能少于 6 位。', 'warn');
      return;
    }
    if (newPassword !== confirmPassword) {
      feedback('两次输入的新密码不一致。', 'warn');
      return;
    }
    const button = byId('adminPasswordSaveBtn');
    if (button) button.disabled = true;
    try {
      await window.MaintenanceApi.changeCurrentPassword({ currentPassword: oldPassword, newPassword: newPassword });
      ['adminOldPassword', 'adminNewPassword', 'adminConfirmPassword'].forEach(function(id) { setValue(id, ''); });
      feedback('密码已更新，正在返回登录页。', 'success');
      window.setTimeout(function() {
        ['token', 'username', 'role'].forEach(function(key) { localStorage.removeItem(key); });
        window.location.href = '/admin/login';
      }, 700);
    } catch (error) {
      feedback(error && error.message ? error.message : '密码修改失败，请稍后重试。', 'error');
      if (button) button.disabled = false;
    }
  }

  const profileForm = byId('adminProfileForm');
  if (profileForm) profileForm.addEventListener('submit', saveProfile);
  const profileReset = byId('adminProfileResetBtn');
  if (profileReset) profileReset.addEventListener('click', loadProfile);
  const avatarButton = byId('adminProfileAvatarButton');
  const avatarInput = byId('adminProfileAvatarInput');
  if (avatarButton && avatarInput) avatarButton.addEventListener('click', function() { avatarInput.click(); });
  if (avatarInput) avatarInput.addEventListener('change', uploadProfileAvatar);
  const settingsForm = byId('adminSettingsForm');
  if (settingsForm) settingsForm.addEventListener('submit', saveSettings);
  const settingsReset = byId('adminSettingsResetBtn');
  if (settingsReset) settingsReset.addEventListener('click', resetSettings);
  const passwordForm = byId('adminPasswordForm');
  if (passwordForm) passwordForm.addEventListener('submit', savePassword);
  const backupNow = byId('settingBackupNowBtn');
  if (backupNow) backupNow.addEventListener('click', function() {
    localStorage.setItem('admin_last_backup_at', new Date().toLocaleString('zh-CN', { hour12: false }));
    feedback('数据备份任务已记录。', 'success');
  });
  const cleanLogs = byId('settingCleanLogsBtn');
  if (cleanLogs) cleanLogs.addEventListener('click', function() {
    localStorage.setItem('admin_last_log_clean_at', new Date().toLocaleString('zh-CN', { hour12: false }));
    feedback('日志清理任务已记录。', 'success');
  });
  ['settingSystemName', 'settingSupportContact', 'settingAllowRegistration', 'settingMaintenanceMode', 'settingNotifyWorkOrder', 'settingNotifyExperience', 'settingNotifySystemError', 'settingSessionTimeout', 'settingPageSize', 'settingEnableAIDiagnosis', 'settingLogRetentionDays', 'settingBackupSchedule'].forEach(function(id) {
    const node = byId(id);
    if (node) node.addEventListener('change', function() {
      updateSettingsSummary(Object.assign(defaultSettings(), collectSettings()));
    });
  });

  loadProfile();
  loadSettings();
});
`;

const adminAnnouncementCenterScript = `
document.addEventListener('DOMContentLoaded', function() {
  const accountTrigger = document.getElementById('adminAccountMenuTrigger');
  const accountMenu = document.getElementById('adminAccountMenu');
  const accountChevron = document.getElementById('adminAccountChevron');

  function setAccountMenu(open) {
    if (!accountMenu || !accountTrigger) return;
    accountMenu.classList.toggle('hidden', !open);
    accountTrigger.setAttribute('aria-expanded', open ? 'true' : 'false');
    if (accountChevron) accountChevron.classList.toggle('rotate-180', open);
  }

  if (accountTrigger && accountMenu) {
    accountTrigger.addEventListener('click', function(event) {
      event.stopPropagation();
      setAccountMenu(accountMenu.classList.contains('hidden'));
    });
    accountMenu.addEventListener('click', function(event) {
      const logout = event.target.closest('[data-account-command="logout"]');
      if (logout) {
        localStorage.removeItem('token');
        localStorage.removeItem('username');
        localStorage.removeItem('role');
        window.location.href = '/admin/login';
        return;
      }
      if (event.target.closest('[data-admin-view]')) setAccountMenu(false);
    });
    document.addEventListener('click', function(event) {
      if (!accountMenu.classList.contains('hidden') && !event.target.closest('.admin-account-wrap')) setAccountMenu(false);
    });
    document.addEventListener('keydown', function(event) {
      if (event.key === 'Escape' && !accountMenu.classList.contains('hidden')) {
        setAccountMenu(false);
        accountTrigger.focus();
      }
    });
  }

  const form = document.getElementById('announcementForm');
  const list = document.getElementById('announcementList');
  if (!form || !list) return;

  let announcements = [];

  function byId(id) { return document.getElementById(id); }
  function value(id) { const node = byId(id); return node ? String(node.value || '').trim() : ''; }
  function setValue(id, next) { const node = byId(id); if (node) node.value = next == null ? '' : String(next); }
  function escapeHtml(input) {
    return String(input == null ? '' : input).replace(/[&<>"']/g, function(char) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char];
    });
  }
  function rows(response) {
    const data = response && response.data !== undefined ? response.data : response;
    if (Array.isArray(data)) return data;
    if (data && Array.isArray(data.records)) return data.records;
    return [];
  }
  function feedback(message, type) {
    if (typeof window.showFeedback === 'function') window.showFeedback(message, type || 'info');
  }
  function statusLabel(status) {
    return status === 'PUBLISHED' ? '已发布' : status === 'WITHDRAWN' ? '已撤回' : '草稿';
  }
  function categoryLabel(category) {
    return { NOTICE: '一般通知', MAINTENANCE: '维护安排', POLICY: '制度政策', SECURITY: '安全提醒' }[category] || '一般通知';
  }
  function audienceLabel(audience) {
    return { ALL: '全部用户', USER: '普通用户', ADMIN: '管理员' }[audience] || '全部用户';
  }
  function priorityLabel(priority) {
    return { LOW: '低', MEDIUM: '普通', HIGH: '重要', URGENT: '紧急' }[priority] || '普通';
  }
  function timeText(input) {
    if (!input) return '尚未发布';
    return String(input).replace('T', ' ').slice(0, 16);
  }
  function statusClass(status) {
    return status === 'PUBLISHED' ? 'chip-green' : status === 'WITHDRAWN' ? 'chip-gray' : 'chip-orange';
  }
  function priorityClass(priority) {
    return priority === 'URGENT' ? 'chip-red' : priority === 'HIGH' ? 'chip-orange' : 'chip-blue';
  }

  function updateCounts() {
    const published = announcements.filter(function(item) { return item.status === 'PUBLISHED'; }).length;
    const drafts = announcements.filter(function(item) { return item.status === 'DRAFT'; }).length;
    if (byId('announcementPublishedCount')) byId('announcementPublishedCount').textContent = String(published);
    if (byId('announcementDraftCount')) byId('announcementDraftCount').textContent = String(drafts);
    if (byId('announcementTotalCount')) byId('announcementTotalCount').textContent = String(announcements.length);
  }

  function renderList() {
    const filter = value('announcementStatusFilter') || 'ALL';
    const visible = announcements.filter(function(item) { return filter === 'ALL' || item.status === filter; });
    updateCounts();
    if (!visible.length) {
      list.innerHTML = '<div class="py-16 text-center"><span class="mx-auto flex h-11 w-11 items-center justify-center rounded-xl bg-slate-50 text-slate-400"><i class="fa-regular fa-bell-slash"></i></span><p class="mt-3 text-sm font-bold text-slate-600">当前没有公告记录</p><p class="mt-1 text-xs text-slate-400">可在左侧创建第一条公告</p></div>';
      return;
    }
    list.innerHTML = visible.map(function(item) {
      const canPublish = item.status !== 'PUBLISHED';
      const canWithdraw = item.status === 'PUBLISHED';
      return '<article class="announcement-row rounded-lg border border-gray-100 p-4 transition hover:border-blue-100 hover:bg-blue-50/30" data-announcement-id="' + escapeHtml(item.id) + '">' +
        '<div class="flex items-start justify-between gap-3"><div class="min-w-0 flex-1"><div class="flex flex-wrap items-center gap-2"><span class="chip ' + statusClass(item.status) + '">' + statusLabel(item.status) + '</span><span class="chip ' + priorityClass(item.priority) + '">' + priorityLabel(item.priority) + '</span><span class="text-xs font-bold text-slate-400">' + categoryLabel(item.category) + '</span></div>' +
        '<h4 class="mt-2.5 text-sm font-black text-slate-900">' + escapeHtml(item.title) + '</h4><p class="mt-1 line-clamp-2 text-xs leading-5 text-slate-500">' + escapeHtml(item.content) + '</p></div>' +
        '<button type="button" data-announcement-edit="' + escapeHtml(item.id) + '" class="focus-ring btn-quiet shrink-0 rounded-lg px-3 py-2 text-xs font-bold"><i class="fa-regular fa-pen-to-square mr-1"></i>编辑</button></div>' +
        '<div class="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-gray-100 pt-3"><div class="text-[11px] text-slate-400"><span>' + audienceLabel(item.audience) + '</span><span class="mx-2">·</span><span>' + timeText(item.publishedAt || item.updatedAt) + '</span><span class="mx-2">·</span><span>' + escapeHtml(item.publisherName || '系统管理员') + '</span></div>' +
        '<div class="flex gap-1.5">' +
        (canPublish ? '<button type="button" data-announcement-action="publish" data-id="' + escapeHtml(item.id) + '" class="focus-ring btn-primary rounded-lg px-3 py-1.5 text-xs font-bold">发布</button>' : '') +
        (canWithdraw ? '<button type="button" data-announcement-action="withdraw" data-id="' + escapeHtml(item.id) + '" class="focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold">撤回</button>' : '') +
        '<button type="button" data-announcement-action="delete" data-id="' + escapeHtml(item.id) + '" class="focus-ring rounded-lg px-3 py-1.5 text-xs font-bold text-red-600 hover:bg-red-50">删除</button></div></div></article>';
    }).join('');
  }

  async function loadAnnouncements() {
    list.innerHTML = '<div class="py-16 text-center text-sm text-slate-400"><i class="fa-solid fa-circle-notch fa-spin mr-2"></i>正在加载公告...</div>';
    try {
      announcements = rows(await window.MaintenanceApi.listAnnouncements());
      renderList();
    } catch (error) {
      list.innerHTML = '<div class="py-16 text-center text-sm text-red-500">公告加载失败：' + escapeHtml(error.message || '请稍后重试') + '</div>';
    }
  }

  function resetForm() {
    form.reset();
    setValue('announcementId', '');
    setValue('announcementPriority', 'MEDIUM');
    setValue('announcementAudience', 'ALL');
    if (byId('announcementFormTitle')) byId('announcementFormTitle').textContent = '新建公告';
    if (byId('announcementEditBadge')) byId('announcementEditBadge').classList.add('hidden');
    if (byId('announcementFormError')) byId('announcementFormError').classList.add('hidden');
    if (byId('announcementContentCount')) byId('announcementContentCount').textContent = '0 / 4000';
  }

  function editAnnouncement(id) {
    const item = announcements.find(function(row) { return String(row.id) === String(id); });
    if (!item) return;
    setValue('announcementId', item.id);
    setValue('announcementTitle', item.title);
    setValue('announcementContent', item.content);
    setValue('announcementCategory', item.category || 'NOTICE');
    setValue('announcementPriority', item.priority || 'MEDIUM');
    setValue('announcementAudience', item.audience || 'ALL');
    setValue('announcementExpiresAt', item.expiresAt ? String(item.expiresAt).slice(0, 16) : '');
    if (byId('announcementFormTitle')) byId('announcementFormTitle').textContent = '编辑公告';
    if (byId('announcementEditBadge')) byId('announcementEditBadge').classList.remove('hidden');
    if (byId('announcementContentCount')) byId('announcementContentCount').textContent = String((item.content || '').length) + ' / 4000';
    form.scrollIntoView({ behavior: 'smooth', block: 'start' });
    byId('announcementTitle').focus();
  }

  function payload(publishNow) {
    return {
      title: value('announcementTitle'),
      content: value('announcementContent'),
      category: value('announcementCategory') || 'NOTICE',
      priority: value('announcementPriority') || 'MEDIUM',
      audience: value('announcementAudience') || 'ALL',
      expiresAt: value('announcementExpiresAt') || null,
      publishNow: !!publishNow
    };
  }

  form.addEventListener('submit', async function(event) {
    event.preventDefault();
    const mode = event.submitter && event.submitter.dataset.announcementSubmit || 'draft';
    const id = value('announcementId');
    const data = payload(!id && mode === 'publish');
    const errorNode = byId('announcementFormError');
    if (!data.title || !data.content) {
      if (errorNode) { errorNode.textContent = '请填写公告标题和内容。'; errorNode.classList.remove('hidden'); }
      return;
    }
    if (data.expiresAt && new Date(data.expiresAt).getTime() <= Date.now()) {
      if (errorNode) { errorNode.textContent = '公告有效期必须晚于当前时间。'; errorNode.classList.remove('hidden'); }
      return;
    }
    form.querySelectorAll('button').forEach(function(button) { button.disabled = true; });
    try {
      let saved;
      if (id) {
        saved = await window.MaintenanceApi.updateAnnouncement(id, data);
        if (mode === 'publish' && saved.status !== 'PUBLISHED') await window.MaintenanceApi.publishAnnouncement(id);
      } else {
        saved = await window.MaintenanceApi.createAnnouncement(data);
      }
      feedback(mode === 'publish' ? '公告已发布，全系统通知中心将同步展示。' : '公告草稿已保存。', 'success');
      resetForm();
      await loadAnnouncements();
      if (window.AifixNotificationCenter) window.AifixNotificationCenter.refresh();
    } catch (error) {
      if (errorNode) { errorNode.textContent = error.message || '公告保存失败，请稍后重试。'; errorNode.classList.remove('hidden'); }
      feedback(error.message || '公告保存失败。', 'error');
    } finally {
      form.querySelectorAll('button').forEach(function(button) { button.disabled = false; });
    }
  });

  list.addEventListener('click', async function(event) {
    const edit = event.target.closest('[data-announcement-edit]');
    if (edit) { editAnnouncement(edit.dataset.announcementEdit); return; }
    const button = event.target.closest('[data-announcement-action]');
    if (!button) return;
    const id = button.dataset.id;
    const action = button.dataset.announcementAction;
    if (action === 'delete') {
      const confirmDelete = window.openAdminConfirm
        ? window.openAdminConfirm('此操作会从公告管理列表中删除该记录。', { title: '确认删除公告', hint: '已发布公告建议先撤回再删除，删除后不可恢复。' })
        : window.AifixConfirm?.open
          ? window.AifixConfirm.open('确认删除这条公告？', { title: '确认删除公告', hint: '删除后不可恢复，请确认当前公告已不再需要。', confirmLabel: '删除公告' })
          : Promise.resolve(false);
      if (!await confirmDelete) return;
    }
    button.disabled = true;
    try {
      if (action === 'publish') await window.MaintenanceApi.publishAnnouncement(id);
      if (action === 'withdraw') await window.MaintenanceApi.withdrawAnnouncement(id);
      if (action === 'delete') await window.MaintenanceApi.deleteAnnouncement(id);
      feedback(action === 'publish' ? '公告已发布。' : action === 'withdraw' ? '公告已撤回。' : '公告已删除。', 'success');
      await loadAnnouncements();
      if (window.AifixNotificationCenter) window.AifixNotificationCenter.refresh();
    } catch (error) {
      feedback(error.message || '公告操作失败。', 'error');
    } finally {
      button.disabled = false;
    }
  });

  byId('announcementResetBtn').addEventListener('click', resetForm);
  byId('announcementRefreshBtn').addEventListener('click', loadAnnouncements);
  byId('announcementStatusFilter').addEventListener('change', renderList);
  byId('announcementContent').addEventListener('input', function() {
    byId('announcementContentCount').textContent = String(this.value.length) + ' / 4000';
  });
  loadAnnouncements();
});
`;

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "notification-center.js", source: legacy_notification_center_js },
  { name: "admin-shared-helpers.js", source: adminSharedHelpersScript },
  { name: "admin-profile-settings.js", source: adminProfileSettingsScript },
  { name: "admin-announcement-center.js", source: adminAnnouncementCenterScript },
  { name: "admin-audit-actions.js", source: adminAuditActionsScript },
  { name: "admin-knowledge-manage.js", source: adminKnowledgeManageScript },
  { name: "admin-logs-enhance.js", source: adminLogsEnhanceScript },
  { name: "admin-batch-actions.js", source: adminBatchActionsScript },
  { name: "admin-knowledge-ui.js", source: adminKnowledgeUiScript },
  { name: "admin-user-permissions.js", source: adminUserPermissionsScript },
  { name: "admin-device-edit.js", source: adminDeviceEditScript },
  { name: "AdminCompleteView-inline-3.js", source: "function resolveAdminUserName() {\n      const raw = localStorage.getItem('username') || '';\n      if (!raw || raw === 'admin') return '系统管理员';\n      return raw;\n    }\n    document.addEventListener('DOMContentLoaded', function() {\n      document.querySelectorAll('[data-current-admin-name]').forEach(function(node) {\n        node.textContent = resolveAdminUserName();\n      });\n    });\n    tailwind.config = {\n      theme: {\r\n        extend: {\r\n          colors: {\r\n            primary: '#16428c',\r\n            adminBlue: '#5b8cff',\r\n            bgGray: '#f0f2f5'\r\n          }\r\n        }\r\n      }\r\n    };" },
  { name: "AdminCompleteView-inline-4.js", source: "const state = {\n      activeView: 'overview',\n      audits: [],\n      workOrders: [],\n      devices: [],\n      knowledgeItems: [],\n      libraries: [],\n      users: [],\n      logs: []\n    };\n    const selectedAuditIds = new Set();\n    let auditBatchBusy = false;\n    let deleteConfirmResolve = null;\n    let activeOrderDetail = null;\n    let activeAuditDetail = null;\n\n    const SLA_HOURS = { '紧急': 4, '高': 12, '中': 36, '低': 72 };\n\n    function byId(id) {\n      return document.getElementById(id);\n    }\n\n    function escapeHtml(value) {\n      return String(value ?? '').replace(/[&<>\"']/g, char => ({\n        '&': '&amp;',\n        '<': '&lt;',\n        '>': '&gt;',\n        '\"': '&quot;',\n        \"'\": '&#39;'\n      }[char]));\n    }\n\n    function nowText() {\n      return new Date().toLocaleString('zh-CN', { hour12: false });\n    }\n\n    function parseDateTime(value) {\n      if (!value) return null;\n      const normalized = String(value).trim().replace(' ', 'T');\n      const withSeconds = normalized.length === 16 ? `${normalized}:00` : normalized;\n      return new Date(`${withSeconds}+08:00`);\n    }\n\n    function hoursBetween(start, end) {\n      const startDate = parseDateTime(start);\n      const endDate = end ? parseDateTime(end) : new Date();\n      if (!startDate || Number.isNaN(startDate.getTime()) || Number.isNaN(endDate.getTime())) return 0;\n      return Math.max(0, (endDate.getTime() - startDate.getTime()) / 36e5);\n    }\n\n    function formatHours(hours) {\n      if (hours >= 24) return `${(hours / 24).toFixed(1)} 天`;\n      return `${hours.toFixed(1)} 小时`;\n    }\n\n    function orderSlaInfo(order) {\n      const limit = SLA_HOURS[order.priority] || 48;\n      const elapsed = order.closedAt ? Number(order.hours || hoursBetween(order.submittedAt, order.closedAt)) : hoursBetween(order.submittedAt);\n      if (order.status === '已关闭') {\n        return {\n          label: elapsed > limit ? '超时闭环' : '按时闭环',\n          chip: elapsed > limit ? 'chip-orange' : 'chip-green',\n          detail: `${formatHours(elapsed)} / ${limit} 小时`,\n          overdue: false,\n          risk: false,\n          elapsed,\n          limit\n        };\n      }\n      const remaining = limit - elapsed;\n      if (remaining < 0) {\n        return {\n          label: '已超时',\n          chip: 'chip-red',\n          detail: `超出 ${formatHours(Math.abs(remaining))}`,\n          overdue: true,\n          risk: true,\n          elapsed,\n          limit\n        };\n      }\n      if (remaining <= Math.max(2, limit * 0.2)) {\n        return {\n          label: '临近超时',\n          chip: 'chip-orange',\n          detail: `剩余 ${formatHours(remaining)}`,\n          overdue: false,\n          risk: true,\n          elapsed,\n          limit\n        };\n      }\n      return {\n        label: '响应正常',\n        chip: 'chip-blue',\n        detail: `剩余 ${formatHours(remaining)}`,\n        overdue: false,\n        risk: false,\n        elapsed,\n        limit\n      };\n    }\n\n    function priorityRank(value) {\n      return { '紧急': 4, '高': 3, '中': 2, '低': 1 }[value] || 0;\n    }\n\n    function normalizeRisk(value) {\n      const map = { high: '高', medium: '中', low: '低', 高: '高', 中: '中', 低: '低' };\n      return map[value] || value || '中';\n    }\n\n    function statusChip(status) {\n      if (['待审核', '待处理', '紧急', '异常'].includes(status)) return 'chip-orange';\n      if (['已通过', '已关闭', '运行中', '启用'].includes(status)) return 'chip-green';\n      if (['已驳回', '停用'].includes(status)) return 'chip-red';\n      if (['处理中', '检修中', '管理员'].includes(status)) return 'chip-blue';\n      return 'chip-gray';\n    }\n\n    function matchesSlaFilter(filter, sla) {\n      if (!filter) return true;\n      if (filter === 'risk') return sla.risk;\n      if (filter === 'overdue') return sla.overdue;\n      if (filter === 'near') return sla.risk && !sla.overdue;\n      if (filter === 'normal') return !sla.risk && sla.label !== '按时闭环' && sla.label !== '超时闭环';\n      return true;\n    }\n\n    function deviceForOrder(order) {\n      const orderName = String(order.device || '');\n      return state.devices.find(device => {\n        const deviceName = String(device.name || '');\n        const deviceId = String(device.id || '');\n        return (deviceId && orderName.includes(deviceId))\n          || (deviceName && orderName.includes(deviceName))\n          || (deviceName && deviceName.includes(orderName));\n      });\n    }\n\n    function orderArea(order) {\n      const device = deviceForOrder(order);\n      return device && device.area ? device.area : '未登记区域';\n    }\n\n    function showFeedback(message, type = 'info') {\n      const el = byId('feedback');\n      const styles = {\n        info: 'border-blue-200 bg-blue-50 text-blue-700',\n        success: 'border-green-200 bg-green-50 text-green-700',\n        warn: 'border-orange-200 bg-orange-50 text-orange-700',\n        error: 'border-red-200 bg-red-50 text-red-700'\n      };\n      el.className = `rounded-lg border px-4 py-3 text-sm font-semibold ${styles[type] || styles.info}`;\n      el.textContent = message;\n      el.classList.remove('hidden');\n      clearTimeout(showFeedback.timer);\n      showFeedback.timer = setTimeout(() => el.classList.add('hidden'), 2600);\n    }\n\n    async function adminRequest(method, path, data) {\n      const response = await window.MaintenanceApi.requestEndpoint(\n        { method, path: `/api${path}` },\n        { method, data, strict: true }\n      );\n      return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;\n    }\n\n    async function addLog(action, detail) {\n      try {\n        const row = await adminRequest('POST', '/admin/logs', { action, detail });\n        state.logs.unshift(normalizeLog(row));\n        state.logs = state.logs.slice(0, 100);\n        renderLogs();\n      } catch (error) {\n        console.warn('[admin] 日志写入失败:', error);\n      }\n    }\n\n    function normalizeDevice(item) {\n      return {\n        id: String(item.id || item.deviceCode || ''),\n        code: item.deviceCode || item.code || '',\n        name: item.name || item.deviceName || item.id || '未命名设备',\n        type: item.type || item.category || '未分类设备',\n        status: Number(item.status) === 0 ? '停用' : (item.deviceStatus || item.statusText || '运行中'),\n        area: item.area || item.region || item.manufacturer || '未登记区域',\n        health: item.health == null || item.health === '' ? null : Number(item.health),\n        nextMaintenanceDays: item.nextMaintenanceDays == null ? null : Number(item.nextMaintenanceDays),\n        source: '设备台账'\n      };\n    }\n\n    function finiteHealth(item) {\n      const value = Number(item && item.health);\n      return Number.isFinite(value) ? value : null;\n    }\n\n    function isAbnormalDevice(item) {\n      const health = finiteHealth(item);\n      return item && (item.status === '异常' || (health !== null && health < 70));\n    }\n\n    function averageDeviceHealth(items) {\n      const values = items.map(finiteHealth).filter(value => value !== null);\n      if (!values.length) return '--';\n      return Math.round(values.reduce((sum, value) => sum + value, 0) / values.length);\n    }\n\n    function normalizeRole(value) {\n      const text = Array.isArray(value) ? value.join(',') : String(value || '').trim();\n      const upper = text.toUpperCase();\n      if (!text) return '普通用户';\n      if (/REVIEWER|AUDITOR|审核|瀹℃牳/.test(upper) || /审核|瀹℃牳/.test(text)) return '';\n      if (/ADMIN|ADMINISTRATOR|ROOT|管理员|绠＄悊/.test(upper) || /管理员|绠＄悊/.test(text)) return '管理员';\n      if (/MAINTAIN|REPAIR|WORKER|ENGINEER|维修|检修|缁翠慨|妫€淇/.test(upper) || /维修|检修|缁翠慨|妫€淇/.test(text)) return '维修人员';\n      return '普通用户';\n    }\n\n    function normalizeAudit(item) {\n      return {\n        id: String(item.id || ''),\n        title: item.title || '待审核知识',\n        device: item.device || item.relatedDevice || '未关联设备',\n        aiOriginal: '',\n        process: item.process || '',\n        manualCorrection: item.manualCorrection || item.summary || '',\n        submitter: item.submitter || '现场人员',\n        submitTime: item.submitTime || item.time || item.createdAt || '',\n        status: item.status || '待审核',\n        relatedOrder: item.relatedOrder || item.orderId || '',\n        source: item.source || '知识'\n      };\n    }\n\n    function normalizeOrder(item) {\n      const progressByStatus = { '待处理': 20, '处理中': 55, '待确认': 85, '已关闭': 100 };\n      return {\n        id: String(item.code || item.id || ''),\n        databaseId: item.id,\n        title: item.title || '未命名工单',\n        device: item.deviceName || item.device || '未关联设备',\n        fault: item.problemDesc || item.faultPhenomenon || item.title || '未填写故障描述',\n        record: item.record || '',\n        priority: item.priority || '中',\n        status: item.status || '待处理',\n        team: item.assignedTeam || item.team || item.contact || '未分配',\n        progress: item.progress == null ? (progressByStatus[item.status] || 0) : Number(item.progress),\n        submittedAt: item.submitTime || item.submittedAt || item.createdAt || '',\n        closedAt: item.finishTime || item.closedAt || ''\n      };\n    }\n\n    function parseMetadata(value) {\n      if (!value) return {};\n      if (typeof value === 'object') return value;\n      try {\n        return JSON.parse(value);\n      } catch {\n        return {};\n      }\n    }\n\n    function knowledgeTypeLabel(value) {\n      const normalized = String(value || '').trim().toUpperCase();\n      const map = {\n        TEXT: '文本',\n        CASE: '案例',\n        SOP: '规程',\n        FAQ: '问答',\n        FAULT: '故障',\n        DEVICE: '设备',\n        SAFETY: '安全',\n        DOCUMENT: '文档',\n        UPLOAD: '文档'\n      };\n      return map[normalized] || String(value || '文本');\n    }\n\n    function normalizeKnowledge(item) {\n      const sourceType = item.sourceType || item.type || 'TEXT';\n      const libraryMatch = /^LIBRARY:(.+)$/.exec(sourceType);\n      const metadata = parseMetadata(item.metadata || item.metadataJson);\n      return {\n        id: String(item.id || ''),\n        businessId: item.knowledgeCode || item.businessId || metadata.knowledgeCode || '',\n        title: item.title || '未命名知识',\n        category: knowledgeTypeLabel(metadata.knowledgeType || item.knowledgeType || sourceType),\n        type: item.fileType || item.type || sourceType,\n        source: sourceType,\n        status: item.reviewStatus || item.status || '',\n        risk: '',\n        keywords: Array.isArray(metadata.keywords) ? metadata.keywords : [],\n        libraryId: libraryMatch ? libraryMatch[1] : ''\n      };\n    }\n\n    function normalizeLibrary(item) {\n      return {\n        id: String(item.id || ''),\n        name: item.name || '未命名知识库',\n        description: item.description || item.desc || '',\n        category: knowledgeTypeLabel(item.knowledgeType || item.category),\n        codePrefix: item.codePrefix || '',\n        count: Number(item.itemCount || item.count || 0)\n      };\n    }\n\n    function normalizeUser(item) {\n      return {\n        id: String(item.id || ''),\n        name: item.name || item.username || '未命名用户',\n        department: item.department || '-',\n        role: normalizeRole(item.role || item.roleName || item.roles || item.authorities || item.permission || '普通用户'),\n        scope: item.scope || '-',\n        status: item.status || '停用'\n      };\n    }\n\n    function normalizeLog(item) {\n      return {\n        id: String(item.id || ''),\n        action: item.action || '系统操作',\n        detail: item.detail || '',\n        time: item.time || item.createdAt || ''\n      };\n    }\n\n    async function loadData() {\n      const [audits, workOrders, devices, knowledgeItems, libraries, users, logs] = await Promise.all([\n        adminRequest('GET', '/experiences'),\n        adminRequest('GET', '/work-orders'),\n        adminRequest('GET', '/devices'),\n        adminRequest('GET', '/knowledge/documents'),\n        adminRequest('GET', '/knowledge/libraries'),\n        adminRequest('GET', '/users'),\n        adminRequest('GET', '/admin/logs')\n      ]);\n      state.audits = (Array.isArray(audits) ? audits : []).map(normalizeAudit);\n      const availableAuditIds = new Set(state.audits.map(item => String(item.id)));\n      Array.from(selectedAuditIds).forEach(id => {\n        if (!availableAuditIds.has(id)) selectedAuditIds.delete(id);\n      });\n      state.workOrders = (Array.isArray(workOrders) ? workOrders : []).map(normalizeOrder);\n      state.devices = (Array.isArray(devices) ? devices : []).map(normalizeDevice);\n      state.knowledgeItems = (Array.isArray(knowledgeItems) ? knowledgeItems : []).map(normalizeKnowledge);\n      state.libraries = (Array.isArray(libraries) ? libraries : []).map(normalizeLibrary);\n      state.users = (Array.isArray(users) ? users : []).map(normalizeUser).filter(item => item.role);\n      state.logs = (Array.isArray(logs) ? logs : []).map(normalizeLog);\n      updateCounters();\n    }\n\n    function updateCounters() {\n      const pending = state.audits.filter(item => item.status === '待审核').length;\n      const openOrders = state.workOrders.filter(item => item.status !== '已关闭').length;\n      const closedOrders = state.workOrders.filter(item => item.status === '已关闭' || item.closedAt).length;\n      const closureRate = state.workOrders.length ? Math.round((closedOrders / state.workOrders.length) * 100) : 0;\n      const slaRiskOrders = state.workOrders.filter(item => item.status !== '已关闭' && orderSlaInfo(item).risk).length;\n      const abnormal = state.devices.filter(isAbnormalDevice).length;\n      byId('navAuditBadge').textContent = pending;\n      byId('countAudit').textContent = pending;\n      byId('countOrders').textContent = state.workOrders.length;\n      byId('countKnowledge').textContent = state.knowledgeItems.length;\n      byId('countDevices').textContent = state.devices.length;\n      byId('countUsers').textContent = state.users.length;\n      byId('countLogs').textContent = state.logs.length;\n      byId('countOverview').textContent = `${pending + openOrders} 项`;\n      byId('quickPending').textContent = pending;\n      byId('quickOpenOrders').textContent = openOrders;\n      byId('quickOverdue').textContent = slaRiskOrders;\n      byId('quickAbnormal').textContent = abnormal;\n      byId('metricPending').textContent = pending;\n      byId('metricOpenOrders').textContent = openOrders;\n      byId('metricOverdueOrders').textContent = slaRiskOrders;\n      byId('metricKnowledge').textContent = state.knowledgeItems.length;\n      byId('metricAbnormal').textContent = abnormal;\n      byId('metricClosureRate').textContent = closureRate;\n    }\n\n    function emptyRow(colspan, text) {\n      return `<tr><td colspan=\"${colspan}\" class=\"text-center text-slate-400 py-8\">${escapeHtml(text)}</td></tr>`;\n    }\n\n    function renderOverview() {\n      const pendingAudits = state.audits.filter(item => item.status === '待审核').slice(0, 4);\n      const openOrders = state.workOrders.filter(item => item.status !== '已关闭').slice(0, 4);\n      const pendingCount = state.audits.filter(item => item.status === '待审核').length;\n      const openOrderCount = state.workOrders.filter(item => item.status !== '已关闭').length;\n      const abnormalCount = state.devices.filter(isAbnormalDevice).length;\n      const openSlaRows = state.workOrders\n        .filter(item => item.status !== '已关闭')\n        .map(item => ({ ...item, sla: orderSlaInfo(item) }));\n      const overdueOrders = openSlaRows.filter(item => item.sla.overdue);\n      const slaRiskOrders = openSlaRows.filter(item => item.sla.risk);\n      const nearSlaOrders = slaRiskOrders.filter(item => !item.sla.overdue);\n      const closedOrders = state.workOrders.filter(item => item.status === '已关闭');\n      const closureRate = state.workOrders.length ? Math.round((closedOrders.length / state.workOrders.length) * 100) : 0;\n      const avgClosedHours = closedOrders.length ? (closedOrders.reduce((sum, item) => sum + Number(item.hours || 0), 0) / closedOrders.length).toFixed(1) : '0.0';\n      const avgHealth = averageDeviceHealth(state.devices);\n      const pulse = [\n        {\n          label: '经验审核节奏',\n          status: pendingCount ? `${pendingCount} 条待处理` : '已清空',\n          desc: pendingCount ? '优先审核可复用的现场经验，减少知识沉淀延迟。' : '当前没有待审核经验，可以关注知识分类质量。',\n          chip: pendingCount ? 'chip-orange' : 'chip-green',\n          icon: 'fa-clipboard-check',\n          view: 'audit'\n        },\n        {\n          label: '工单闭环压力',\n          status: overdueOrders.length ? `${overdueOrders.length} 单超时` : (slaRiskOrders.length ? `${slaRiskOrders.length} 单时限风险` : `${openOrderCount} 单打开`),\n          desc: overdueOrders.length ? '先处理已超出服务时限的高优先级工单，再看待确认项。' : (slaRiskOrders.length ? '优先处理临近服务时限的紧急和高优先级工单。' : '跟踪处理中与待确认工单，避免现场处理停滞。'),\n          chip: overdueOrders.length ? 'chip-red' : (slaRiskOrders.length ? 'chip-orange' : (openOrderCount ? 'chip-blue' : 'chip-green')),\n          icon: 'fa-list-check',\n          view: 'orders'\n        },\n        {\n          label: '设备健康风险',\n          status: abnormalCount ? `${abnormalCount} 台异常` : '状态稳定',\n          desc: abnormalCount ? '建议先看健康分低于 70 的设备和异常区域。' : '设备健康状态正常，按计划巡检即可。',\n          chip: abnormalCount ? 'chip-red' : 'chip-green',\n          icon: 'fa-heart-pulse',\n          view: 'devices'\n        }\n      ];\n      byId('overviewPulse').innerHTML = pulse.map(item => `\n        <button type=\"button\" class=\"rounded-xl border border-gray-100 bg-white p-4 text-left shadow-sm hover:border-blue-200 hover:bg-blue-50/40 transition\" data-jump=\"${item.view}\">\n          <div class=\"flex items-center justify-between gap-3\">\n            <span class=\"chip ${item.chip}\">${escapeHtml(item.status)}</span>\n            <i class=\"fa-solid ${item.icon} text-blue-500\"></i>\n          </div>\n          <div class=\"mt-3 font-black text-slate-900\">${escapeHtml(item.label)}</div>\n          <p class=\"mt-1 text-sm leading-6 text-slate-500\">${escapeHtml(item.desc)}</p>\n        </button>\n      `).join('');\n\n      const priorityRows = openSlaRows\n        .sort((a, b) => Number(b.sla.overdue) - Number(a.sla.overdue)\n          || Number(b.sla.risk) - Number(a.sla.risk)\n          || priorityRank(b.priority) - priorityRank(a.priority)\n          || Number(a.progress || 0) - Number(b.progress || 0))\n        .slice(0, 4);\n      byId('priorityQueueBasis').textContent = `${slaRiskOrders.length} 单风险 / ${openOrderCount} 打开`;\n      byId('priorityQueueList').innerHTML = priorityRows.length ? priorityRows.map(item => `\n            <button type=\"button\" data-order-detail=\"${escapeHtml(item.databaseId || item.id)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\n          <div class=\"flex items-center justify-between gap-3\">\n            <span class=\"chip ${statusChip(item.priority)}\">${escapeHtml(item.priority)}</span>\n            <span class=\"chip ${item.sla.chip}\">${escapeHtml(item.sla.label)}</span>\n          </div>\n          <div class=\"mt-2 font-black text-slate-900\">${escapeHtml(item.device)}</div>\n          <p class=\"mt-1 line-clamp-2 text-xs leading-5 text-slate-500\">${escapeHtml(item.fault)}</p>\n          <div class=\"mt-3 flex items-center justify-between text-xs text-slate-500\">\n            <span>${escapeHtml(item.team)}</span>\n            <span>${escapeHtml(item.sla.detail)}</span>\n          </div>\n        </button>\n      `).join('') : '<div class=\"rounded-lg border border-gray-100 bg-slate-50 p-5 text-sm text-slate-500\">当前没有未关闭工单。</div>';\n\n      const dataQuality = [\n        { label: '统计时间', value: nowText(), note: '数据库实时加载口径' },\n        { label: '时限风险', value: `${slaRiskOrders.length} 单`, note: `超时 ${overdueOrders.length} 单，临近 ${nearSlaOrders.length} 单` },\n        { label: '闭环质量', value: `${closureRate}%`, note: `${closedOrders.length}/${state.workOrders.length} 单已关闭，均值 ${avgClosedHours} 小时` },\n        { label: '设备健康', value: `${avgHealth} 分`, note: `${abnormalCount} 台异常或健康分低于 70` },\n        { label: '知识覆盖', value: `${state.knowledgeItems.length} 条`, note: `${state.libraries.length} 个知识库目录` }\n      ];\n      byId('dataQualityPanel').innerHTML = dataQuality.map(item => `\n        <div class=\"rounded-lg border border-gray-100 bg-slate-50 p-3\">\n          <div class=\"flex items-center justify-between gap-3\">\n            <span class=\"text-xs font-bold text-slate-500\">${escapeHtml(item.label)}</span>\n            <strong class=\"text-sm text-slate-900\">${escapeHtml(item.value)}</strong>\n          </div>\n          <p class=\"mt-1 text-xs leading-5 text-slate-500\">${escapeHtml(item.note)}</p>\n        </div>\n      `).join('');\n\n      const teamRows = Array.from(openSlaRows.reduce((map, item) => {\n        const row = map.get(item.team) || { name: item.team, open: 0, risk: 0, overdue: 0, progress: 0 };\n        row.open += 1;\n        row.risk += item.sla.risk ? 1 : 0;\n        row.overdue += item.sla.overdue ? 1 : 0;\n        row.progress += Number(item.progress || 0);\n        map.set(item.team, row);\n        return map;\n      }, new Map()).values())\n        .map(item => ({\n          ...item,\n          avgProgress: item.open ? Math.round(item.progress / item.open) : 0\n        }))\n        .sort((a, b) => b.overdue - a.overdue || b.risk - a.risk || b.open - a.open || a.avgProgress - b.avgProgress);\n      byId('teamLoadBasis').textContent = teamRows.length ? `${teamRows.length} 个班组` : '暂无负载';\n      byId('teamLoadPanel').innerHTML = teamRows.length ? teamRows.map(item => {\n        const loadWidth = Math.max(6, Math.min(100, item.avgProgress));\n        const chip = item.overdue ? 'chip-red' : (item.risk ? 'chip-orange' : 'chip-blue');\n        const label = item.overdue ? `${item.overdue} 单超时` : (item.risk ? `${item.risk} 单风险` : `${item.open} 单打开`);\n        return `\n          <button type=\"button\" data-jump=\"orders\" data-order-clear-filter=\"true\" data-order-team-filter=\"${escapeHtml(item.name)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\n            <div class=\"flex items-center justify-between gap-3\">\n              <div class=\"font-black text-slate-900\">${escapeHtml(item.name)}</div>\n              <span class=\"chip ${chip}\">${escapeHtml(label)}</span>\n            </div>\n            <div class=\"mt-3 flex items-center gap-3\">\n              <div class=\"h-2 flex-1 overflow-hidden rounded-full bg-white border border-gray-100\">\n                <div class=\"h-full rounded-full bg-blue-600\" style=\"width:${loadWidth}%\"></div>\n              </div>\n              <span class=\"text-xs font-bold text-slate-500\">${escapeHtml(item.avgProgress)}%</span>\n            </div>\n            <p class=\"mt-2 text-xs text-slate-500\">${escapeHtml(item.open)} 单未闭环，平均进度 ${escapeHtml(item.avgProgress)}%</p>\n          </button>\n        `;\n      }).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">当前没有未闭环工单。</div>';\n\n      const hotspotMap = new Map();\n      const ensureHotspot = area => {\n        const key = area || '未登记区域';\n        if (!hotspotMap.has(key)) hotspotMap.set(key, { area: key, devices: 0, open: 0, risk: 0, overdue: 0, healthSum: 0, healthCount: 0 });\n        return hotspotMap.get(key);\n      };\n      state.devices.forEach(device => {\n        const row = ensureHotspot(device.area || '未登记区域');\n        const health = finiteHealth(device);\n        if (health !== null) {\n          row.healthSum += health;\n          row.healthCount += 1;\n        }\n        if (isAbnormalDevice(device)) row.devices += 1;\n      });\n      openSlaRows.forEach(order => {\n        const row = ensureHotspot(orderArea(order));\n        row.open += 1;\n        row.risk += order.sla.risk ? 1 : 0;\n        row.overdue += order.sla.overdue ? 1 : 0;\n      });\n      const hotspotRows = Array.from(hotspotMap.values())\n        .map(item => ({\n          ...item,\n          avgHealth: item.healthCount ? Math.round(item.healthSum / item.healthCount) : 0,\n          score: item.overdue * 4 + item.risk * 3 + item.devices * 2 + item.open\n        }))\n        .filter(item => item.score > 0)\n        .sort((a, b) => b.score - a.score || a.avgHealth - b.avgHealth)\n        .slice(0, 5);\n      byId('riskHotspotBasis').textContent = hotspotRows.length ? `${hotspotRows.length} 个区域` : '暂无风险';\n      byId('riskHotspotPanel').innerHTML = hotspotRows.length ? hotspotRows.map(item => {\n        const chip = item.overdue ? 'chip-red' : (item.risk || item.devices ? 'chip-orange' : 'chip-blue');\n        const label = item.overdue ? `${item.overdue} 单超时` : (item.risk ? `${item.risk} 单时限风险` : `${item.devices} 台异常`);\n        const healthWidth = Math.max(6, Math.min(100, item.avgHealth || 0));\n        return `\n          <button type=\"button\" data-jump=\"devices\" data-device-keyword=\"${escapeHtml(item.area)}\" class=\"w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left hover:border-blue-200 hover:bg-blue-50 transition\">\n            <div class=\"flex items-center justify-between gap-3\">\n              <div class=\"font-black text-slate-900\">${escapeHtml(item.area)}</div>\n              <span class=\"chip ${chip}\">${escapeHtml(label)}</span>\n            </div>\n            <div class=\"mt-2 grid grid-cols-3 gap-2 text-xs text-slate-500\">\n              <span>打开 ${escapeHtml(item.open)} 单</span>\n              <span>异常 ${escapeHtml(item.devices)} 台</span>\n              <span>健康 ${escapeHtml(item.avgHealth || '-')} 分</span>\n            </div>\n            <div class=\"mt-3 h-2 overflow-hidden rounded-full bg-white border border-gray-100\">\n              <div class=\"h-full rounded-full ${item.avgHealth < 70 ? 'bg-red-500' : 'bg-blue-600'}\" style=\"width:${healthWidth}%\"></div>\n            </div>\n          </button>\n        `;\n      }).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">当前没有区域级风险。</div>';\n\n      const items = pendingAudits.map(item => ({\n        type: '经验审核',\n        chip: 'chip-orange',\n        action: '立即审核',\n        title: item.title,\n        desc: `${item.submitter} 提交，关联 ${item.relatedOrder || '知识库'}`,\n        view: 'audit'\n      })).concat(openOrders.map(item => ({\n        type: '工单监管',\n        chip: 'chip-blue',\n        action: '查看工单',\n        title: `${item.device}：${item.fault}`,\n        desc: `${item.team}，进度 ${item.progress || 0}%`,\n        view: 'orders'\n      })));\n      byId('overviewTodoList').innerHTML = items.length ? items.map(item => `\n        <button class=\"w-full text-left rounded-lg border border-gray-100 bg-slate-50 hover:bg-blue-50 hover:border-blue-200 p-3 transition\" data-jump=\"${item.view}\">\n          <div class=\"flex items-center justify-between gap-3\">\n            <span class=\"chip ${item.chip}\">${escapeHtml(item.type)}</span>\n            <span class=\"text-xs font-bold text-blue-600\">${escapeHtml(item.action)} <i class=\"fa-solid fa-angle-right ml-1\"></i></span>\n          </div>\n          <div class=\"mt-2 font-bold text-slate-900\">${escapeHtml(item.title)}</div>\n          <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.desc)}</div>\n        </button>\n      `).join('') : '<div class=\"rounded-lg border border-gray-100 bg-slate-50 p-5 text-sm text-slate-500\">暂无待处理事项，当前治理状态稳定。</div>';\n\n      const pendingKnowledgeCount = state.knowledgeItems.filter(item => ['PENDING', '待审核'].includes(item.status)).length;\n      const advice = [\n        abnormalCount ? `有 ${abnormalCount} 台设备处于异常或低健康分，建议优先复核设备台账。` : '设备健康状态正常，保持周期保养节奏。',\n        pendingKnowledgeCount ? `有 ${pendingKnowledgeCount} 条知识等待审核，建议检查分类与内容质量。` : '暂无待审核知识条目，可继续沉淀现场经验。',\n        state.audits.some(item => item.status === '待审核') ? '存在待审核经验，审核通过后可进入 智能知识库复用。' : '经验审核已清空，可以关注工单闭环质量。'\n      ];\n      byId('overviewAdvice').innerHTML = advice.map((text, index) => `\n        <div class=\"flex gap-3 rounded-lg bg-slate-50 border border-gray-100 p-3\">\n          <span class=\"w-6 h-6 rounded-full bg-blue-100 text-blue-600 flex items-center justify-center text-xs font-black shrink-0\">${index + 1}</span>\n          <p class=\"text-sm text-slate-600 leading-6\">${escapeHtml(text)}</p>\n        </div>\n      `).join('');\n    }\n\n    function filteredAudits() {\n      const status = byId('auditStatusFilter').value;\n      const source = byId('auditSourceFilter').value;\n      const keyword = byId('auditKeyword').value.trim().toLowerCase();\n      return state.audits.filter(item => {\n        const text = `${item.title} ${item.device} ${item.submitter} ${item.relatedOrder} ${item.process} ${item.manualCorrection}`.toLowerCase();\n        return (!status || item.status === status)\n          && (!source || item.source === source)\n          && (!keyword || text.includes(keyword));\n      });\n    }\n\n            function renderAudits() {\n      const rows = filteredAudits();\n      byId('auditTableBody').innerHTML = rows.length ? rows.map(item => `\n        <tr>\n          <td><input type=\"checkbox\" data-audit-select=\"${escapeHtml(item.id)}\" class=\"h-4 w-4 rounded border-blue-300 text-blue-600\" ${selectedAuditIds.has(String(item.id)) ? 'checked' : ''}></td>\n          <td>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.title)}</div>\n            <div class=\"mt-1 text-xs text-slate-500 max-w-xl leading-5\">${escapeHtml(item.process || item.manualCorrection || item.aiOriginal || '暂无摘要')}</div>\n          </td>\n          <td>\n            <div class=\"font-bold text-blue-600\">${escapeHtml(item.relatedOrder || '-')}</div>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.device)}</div>\n          </td>\n          <td>${escapeHtml(item.submitter)}</td>\n          <td>${escapeHtml(item.submitTime)}</td>\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\n          <td class=\"text-right whitespace-nowrap\">\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-detail=\"${escapeHtml(item.id)}\">查看</button>\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-action=\"approve\" data-id=\"${escapeHtml(item.id)}\">查看</button>\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold mr-1\" data-audit-action=\"reject\" data-id=\"${escapeHtml(item.id)}\">查看</button>\n            <button class=\"focus-ring btn-danger rounded-lg px-3 py-1.5 text-xs font-bold\" data-audit-delete=\"${escapeHtml(item.id)}\">查看</button>\n          </td>\n        </tr>\n      `).join('') : emptyRow(7, '暂无待审核记录');\n      updateAuditSelectionState(rows);\n    }\n\n    function closeAuditDetail() {\n      byId('auditDetailModal').classList.add('hidden');\n      byId('auditDetailModal').classList.remove('flex');\n      activeAuditDetail = null;\n    }\n\n    function openAuditDetail(id) {\n      const audit = state.audits.find(item => String(item.id) === String(id));\n      if (!audit) {\n        showFeedback('未找到审核记录，请刷新后重试。', 'warn');\n        return;\n      }\n      activeAuditDetail = audit;\n      byId('auditDetailCode').textContent = audit.relatedOrder || audit.id;\n      byId('auditDetailTitle').textContent = audit.title || '审核详情';\n      byId('auditDetailSubtitle').textContent = audit.submitTime || audit.source || '暂无提交时间';\n      byId('auditDetailStatusChip').textContent = audit.status || '待审核';\n      byId('auditDetailStatusChip').className = `chip ${statusChip(audit.status)}`;\n      byId('auditDetailDevice').textContent = audit.device || '未关联设备';\n      byId('auditDetailOrder').textContent = audit.relatedOrder || '-';\n      byId('auditDetailSubmitter').textContent = audit.submitter || '-';\n      byId('auditDetailSubmitTime').textContent = audit.submitTime || '-';\n      byId('auditDetailAiCause').textContent = audit.aiOriginal || audit.process || '暂无 智能判断';\n      byId('auditDetailManualCause').textContent = audit.manualCorrection || audit.summary || '暂无人工修正';\n      byId('auditDetailRecord').textContent = audit.record || audit.process || audit.manualCorrection || '暂无审核记录';\n      byId('auditDetailModal').classList.remove('hidden');\n      byId('auditDetailModal').classList.add('flex');\n    }\n\n    function renderOrderFilters() {\n      setOptions('orderStatusFilter', uniqueOptions(state.workOrders, 'status'));\n      setOptions('orderTeamFilter', uniqueOptions(state.workOrders, 'team'));\n      setOptions('orderPriorityFilter', uniqueOptions(state.workOrders, 'priority'));\n    }\n\n    function filteredOrders() {\n      const status = byId('orderStatusFilter').value;\n      const team = byId('orderTeamFilter').value;\n      const priority = byId('orderPriorityFilter').value;\n      const slaFilter = byId('orderSlaFilter').value;\n      const keyword = byId('orderKeyword').value.trim().toLowerCase();\n      return state.workOrders.filter(item => {\n        const sla = orderSlaInfo(item);\n        const text = `${item.id} ${item.device} ${item.fault} ${item.team} ${item.priority}`.toLowerCase();\n        return (!status || item.status === status)\n          && (!team || item.team === team)\n          && (!priority || item.priority === priority)\n          && matchesSlaFilter(slaFilter, sla)\n          && (!keyword || text.includes(keyword));\n      });\n    }\n\n    function renderOrders() {\n      const rows = filteredOrders();\n      byId('ordersTableBody').innerHTML = rows.length ? rows.map(item => {\n        const sla = orderSlaInfo(item);\n        return `\n        <tr>\n          <td class=\"font-bold text-blue-600\">${escapeHtml(item.id)}</td>\n          <td>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.device)}</div>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.fault)}</div>\n            <div class=\"mt-1 text-xs leading-5 text-indigo-600\">${escapeHtml(item.record || '暂无处理补充说明')}</div>\n          </td>\n          <td><span class=\"chip ${statusChip(item.priority)}\">${escapeHtml(item.priority)}</span></td>\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\n          <td>${escapeHtml(item.team)}</td>\n          <td>\n            <span class=\"chip ${sla.chip}\">${escapeHtml(sla.label)}</span>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(sla.detail)}</div>\n          </td>\n          <td>\n            <div class=\"w-28 h-2 bg-gray-100 rounded-full overflow-hidden\"><div class=\"h-full bg-blue-600 rounded-full\" style=\"width:${Number(item.progress) || 0}%\"></div></div>\n            <div class=\"mt-1 text-xs text-slate-500\">${Number(item.progress) || 0}%</div>\n          </td>\n          <td class=\"text-right\"><button type=\"button\" data-order-detail=\"${escapeHtml(item.databaseId || item.id)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">查看</button></td>\n        </tr>\n      `;\n      }).join('') : emptyRow(8, '没有符合条件的工单');\n    }\n\n    function findOrderByKey(key) {\n      return state.workOrders.find(item => String(item.databaseId || item.id) === String(key) || String(item.id) === String(key));\n    }\n\n    function orderDetailValue(order, raw, keys, fallback = '-') {\n      for (const key of keys) {\n        const value = raw && raw[key] !== undefined && raw[key] !== null && raw[key] !== '' ? raw[key] : order && order[key];\n        if (value !== undefined && value !== null && value !== '') return value;\n      }\n      return fallback;\n    }\n\n    function buildOrderTimeline(order, raw) {\n      if (Array.isArray(raw?.timeline) && raw.timeline.length) return raw.timeline;\n      const steps = [\n        { title: '创建工单', desc: orderDetailValue(order, raw, ['submittedAt', 'submitTime', 'createdAt'], '已提交') },\n        { title: '责任分配', desc: orderDetailValue(order, raw, ['team', 'contact'], '未分配') },\n        { title: '现场处理', desc: orderDetailValue(order, raw, ['record'], '等待补充处理记录') },\n        { title: order?.status === '已关闭' ? '闭环完成' : '继续跟进', desc: orderDetailValue(order, raw, ['closedAt', 'finishTime'], order?.status || '待处理') }\n      ];\n      return steps.map((item, index) => ({ time: index === 0 ? order?.submittedAt : '', title: item.title, desc: item.desc }));\n    }\n\n    function renderOrderDetail(order, raw = {}) {\n      if (!order) return;\n      activeOrderDetail = { order, raw };\n      const status = orderDetailValue(order, raw, ['status'], '待处理');\n      const priority = orderDetailValue(order, raw, ['priority'], '中');\n      const team = orderDetailValue(order, raw, ['team', 'contact'], '未分配');\n      const progress = Number(orderDetailValue(order, raw, ['progress'], order.progress || 0)) || 0;\n      const title = orderDetailValue(order, raw, ['title'], `${order.device} 工单`);\n      const device = orderDetailValue(order, raw, ['deviceName', 'device'], order.device);\n      const fault = orderDetailValue(order, raw, ['problemDesc', 'faultPhenomenon', 'fault'], order.fault);\n      const contact = orderDetailValue(order, raw, ['contact'], team);\n      const phone = orderDetailValue(order, raw, ['contactPhone'], '');\n      const submittedAt = orderDetailValue(order, raw, ['submittedAt', 'submitTime', 'createdAt'], order.submittedAt || '-');\n      const source = orderDetailValue(order, raw, ['source'], '人工创建');\n      const diagnosisSource = orderDetailValue(order, raw, ['diagnosisSource'], '-');\n      const aiCause = orderDetailValue(order, raw, ['aiFaultCause', 'aiJudgement'], '');\n      const manualCause = orderDetailValue(order, raw, ['manualFaultCause'], '');\n      const materials = orderDetailValue(order, raw, ['replaceMaterials'], '');\n      const record = [\n        orderDetailValue(order, raw, ['record'], '暂无处理补充说明'),\n      ].filter(Boolean).join('\\n');\n\n      byId('orderDetailCode').textContent = order.id;\n      byId('orderDetailStatusChip').className = `chip ${statusChip(status)}`;\n      byId('orderDetailStatusChip').textContent = status;\n      byId('orderDetailTitle').textContent = title;\n      byId('orderDetailSubtitle').textContent = `${device} · ${priority}优先级 · ${contact}`;\n      byId('orderDetailProblem').textContent = fault;\n      byId('orderDetailRecord').textContent = record;\n      byId('orderDetailDevice').textContent = device;\n      byId('orderDetailPriority').textContent = priority;\n      byId('orderDetailTeam').textContent = team;\n      byId('orderDetailSubmitTime').textContent = submittedAt;\n      byId('orderDetailContact').textContent = contact || '-';\n      byId('orderDetailPhone').textContent = phone || '-';\n      byId('orderDetailSource').textContent = source;\n      byId('orderDetailDiagnosisSource').textContent = diagnosisSource;\n      byId('orderDetailAiCause').textContent = aiCause || '暂无 智能判断';\n      byId('orderDetailManualCause').textContent = manualCause || '暂无人工复核';\n      byId('orderDetailMaterials').textContent = materials || '暂无更换材料';\n      byId('orderDetailProgressText').textContent = `${progress}%`;\n      byId('orderDetailProgressBar').style.width = `${Math.min(100, Math.max(0, progress))}%`;\n      byId('orderAssignTeam').value = team;\n      byId('orderAssignStatus').value = status;\n      byId('orderAssignRecord').value = orderDetailValue(order, raw, ['record'], '');\n      byId('orderDetailTimeline').innerHTML = buildOrderTimeline(order, raw).map(item => `\n        <div class=\"rounded-lg border border-gray-100 bg-slate-50 p-2\">\n          <div class=\"font-black text-slate-900\">${escapeHtml(item.title)}</div>\n          <div class=\"mt-1 text-slate-500\">${escapeHtml(item.time || item.desc || '-')}</div>\n          ${item.time && item.desc ? `<div class=\"mt-1 text-slate-400\">${escapeHtml(item.desc)}</div>` : ''}\n        </div>\n      `).join('');\n    }\n\n    async function openOrderDetail(key) {\n      const order = findOrderByKey(key);\n      if (!order) {\n        showFeedback('未找到这条工单，请刷新后重试。', 'warn');\n        return;\n      }\n      byId('orderDetailModal').classList.remove('hidden');\n      byId('orderDetailModal').classList.add('flex');\n      renderOrderDetail(order);\n      const detailId = order.databaseId || order.id;\n      try {\n        const detail = await adminRequest('GET', `/work-orders/${encodeURIComponent(detailId)}`);\n        renderOrderDetail({ ...order, ...normalizeOrder(detail) }, detail);\n      } catch (error) {\n        showFeedback(`已显示列表详情，完整详情加载失败：${error.message}`, 'warn');\n      }\n    }\n\n    function closeOrderDetail() {\n      byId('orderDetailModal').classList.add('hidden');\n      byId('orderDetailModal').classList.remove('flex');\n      activeOrderDetail = null;\n    }\n\n    async function saveOrderAssignment(event) {\n      event.preventDefault();\n      if (!activeOrderDetail?.order) return;\n      const order = activeOrderDetail.order;\n      const detailId = order.databaseId || order.id;\n      const submit = byId('orderAssignmentSubmit');\n      const payload = {\n        status: byId('orderAssignStatus').value,\n        record: byId('orderAssignRecord').value.trim()\n      };\n      submit.disabled = true;\n      try {\n        const updated = await adminRequest('PUT', `/work-orders/${encodeURIComponent(detailId)}`, payload);\n        await addLog('工单分配', `${order.id}：${payload.status}`);\n        await loadData();\n        renderAll();\n        const freshOrder = findOrderByKey(detailId) || { ...order, ...payload };\n        renderOrderDetail({ ...freshOrder, ...normalizeOrder(updated) }, updated);\n        showFeedback(`已保存工单 ${order.id} 的任务安排`, 'success');\n      } catch (error) {\n        showFeedback(`保存任务安排失败：${error.message}`, 'error');\n      } finally {\n        submit.disabled = false;\n      }\n    }\n\n    function renderKnowledgeFilters() {\n      const select = byId('knowledgeLibraryFilter');\n      const current = select.value;\n      select.innerHTML = '<option value=\"\">全部知识库</option>' + state.libraries.map(item => `<option value=\"${escapeHtml(item.id)}\">${escapeHtml(item.name)} (${escapeHtml(item.count || 0)})</option>`).join('');\n      select.value = state.libraries.some(item => item.id === current) ? current : '';\n    }\n\n    function filteredKnowledge() {\n      const libraryId = byId('knowledgeLibraryFilter').value;\n      const risk = byId('knowledgeRiskFilter').value;\n      const keyword = byId('knowledgeKeyword').value.trim().toLowerCase();\n      return state.knowledgeItems.filter(item => {\n        const riskValue = item.riskLevel || item.risk || '';\n        const text = `${item.title} ${item.category} ${item.faultType} ${(item.keywords || []).join(' ')} ${item.type || ''}`.toLowerCase();\n        return (!libraryId || item.knowledgeBaseId === libraryId || item.libraryId === libraryId)\n          && (!risk || riskValue === risk)\n          && (!keyword || text.includes(keyword));\n      });\n    }\n\n            function renderKnowledge() {\n      const rows = filteredKnowledge();\n      byId('libraryList').innerHTML = state.libraries.length ? state.libraries.map(item => `\n        <button type=\"button\" data-library-filter=\"${escapeHtml(item.id)}\" class=\"block w-full rounded-lg border border-gray-100 bg-slate-50 p-3 text-left transition hover:border-blue-200 hover:bg-blue-50\">\n          <div class=\"flex items-center justify-between gap-3\">\n            <div class=\"font-bold text-slate-900\"><i class=\"fa-solid fa-folder text-blue-500 mr-2\"></i>${escapeHtml(item.name)}</div>\n            <span class=\"text-xs font-bold text-blue-600\">${escapeHtml(item.count || 0)}</span>\n          </div>\n          <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.description || `${item.category || '通用'}知识库编号 ${item.codePrefix || '-'}`)}</div>\n        </button>\n      `).join('') : '<div class=\"rounded-lg bg-slate-50 p-4 text-sm text-slate-500\">暂无知识库</div>';\n      byId('knowledgeTableBody').innerHTML = rows.length ? rows.slice(0, 80).map(item => {\n        const keywords = Array.isArray(item.keywords) ? item.keywords.slice(0, 4) : [];\n        return `\n          <tr>\n            <td>\n              <div class=\"font-bold text-slate-900\">${escapeHtml(item.title)}</div>\n              <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.businessId || item.knowledgeBaseName || item.source || '智能知识')}</div>\n            </td>\n            <td>${escapeHtml(item.category || item.type || '-')}</td>\n            <td><span class=\"chip ${statusChip(normalizeRisk(item.riskLevel || item.risk))}\">${escapeHtml(normalizeRisk(item.riskLevel || item.risk))}</span></td>\n            <td>${keywords.map(word => `<span class=\"chip chip-gray mr-1 mb-1\">${escapeHtml(word)}</span>`).join('') || '<span class=\"text-slate-400\">-</span>'}</td>\n            <td class=\"text-right\"><button type=\"button\" data-knowledge-detail=\"${escapeHtml(item.id)}\" data-knowledge-title=\"${escapeHtml(item.title)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">查看</button></td>\n          </tr>\n        `;\n      }).join('') : emptyRow(5, '暂无知识条目');\n    }\n\n    function closeKnowledgeDetail() {\n      byId('knowledgeDetailModal').classList.add('hidden');\n      byId('knowledgeDetailModal').classList.remove('flex');\n    }\n\n    async function openKnowledgeDetail(id, title) {\n      if (!id) {\n        showFeedback('缺少知识 ID，请刷新后重试。', 'warn');\n        return;\n      }\n      const localItem = state.knowledgeItems.find(item => String(item.id) === String(id)) || {};\n      const previewEl = byId('knowledgeDetailPreview');\n      const viewerButton = byId('knowledgeDetailOpenViewer');\n      const fileLink = byId('knowledgeDetailFileLink');\n      byId('knowledgeDetailCode').textContent = localItem.businessId || id;\n      byId('knowledgeDetailTitle').textContent = title || localItem.title || '知识详情';\n      byId('knowledgeDetailSubtitle').textContent = '正在加载知识详情...';\n      byId('knowledgeDetailType').textContent = localItem.category || knowledgeTypeLabel(localItem.type);\n      byId('knowledgeDetailCategory').textContent = localItem.category || knowledgeTypeLabel(localItem.type);\n      byId('knowledgeDetailBusinessId').textContent = localItem.businessId || id;\n      byId('knowledgeDetailLibrary').textContent = localItem.libraryId ? `知识库 ${localItem.libraryId}` : '暂无摘要';\n      byId('knowledgeDetailSource').textContent = localItem.source || localItem.type || '未知来源';\n      byId('knowledgeDetailRisk').textContent = normalizeRisk(localItem.riskLevel || localItem.risk);\n      byId('knowledgeDetailKeywords').innerHTML = (localItem.keywords || []).map(word => `<span class=\"chip chip-gray\">${escapeHtml(word)}</span>`).join('') || '<span class=\"text-slate-400\">暂无关键词</span>';\n      previewEl.textContent = '加载中...';\n      fileLink.classList.add('hidden');\n      viewerButton.onclick = () => {\n        previewEl.scrollIntoView({ behavior: 'smooth', block: 'start' });\n        showFeedback('已定位到预览内容。', 'info');\n      };\n      byId('knowledgeDetailModal').classList.remove('hidden');\n      byId('knowledgeDetailModal').classList.add('flex');\n      try {\n        const detail = await adminRequest('GET', `/knowledge/documents/${encodeURIComponent(id)}`);\n        const viewer = await window.MaintenanceApi.getKnowledgeDocumentViewer(id).catch(() => null);\n        const metadata = parseMetadata(detail?.metadata || detail?.metadataJson);\n        const libraryMatch = /^LIBRARY:(.+)$/.exec(detail?.sourceType || localItem.source || '');\n        const library = state.libraries.find(item => String(item.id) === String(libraryMatch?.[1] || localItem.libraryId));\n        const keywords = Array.isArray(metadata.keywords) ? metadata.keywords : (localItem.keywords || []);\n        byId('knowledgeDetailCode').textContent = detail?.knowledgeCode || localItem.businessId || id;\n        byId('knowledgeDetailTitle').textContent = detail?.title || title || localItem.title || '知识详情';\n        byId('knowledgeDetailSubtitle').textContent = detail?.createdAt || detail?.updatedAt || '暂无更新时间';\n        byId('knowledgeDetailType').textContent = knowledgeTypeLabel(metadata.knowledgeType || detail?.knowledgeType || detail?.sourceType || localItem.type);\n        byId('knowledgeDetailCategory').textContent = knowledgeTypeLabel(metadata.knowledgeType || detail?.knowledgeType || detail?.sourceType || localItem.type);\n        byId('knowledgeDetailBusinessId').textContent = detail?.knowledgeCode || localItem.businessId || id;\n        byId('knowledgeDetailLibrary').textContent = library ? library.name : (libraryMatch?.[1] ? `知识库 ${libraryMatch[1]}` : '暂无摘要');\n        byId('knowledgeDetailSource').textContent = detail?.sourceType || localItem.source || localItem.type || '未知来源';\n        byId('knowledgeDetailRisk').textContent = normalizeRisk(detail?.riskLevel || detail?.risk || localItem.risk);\n        byId('knowledgeDetailKeywords').innerHTML = keywords.length ? keywords.map(word => `<span class=\"chip chip-gray\">${escapeHtml(word)}</span>`).join('') : '<span class=\"text-slate-400\">暂无关键词</span>';\n        previewEl.textContent = viewer?.text || viewer?.content || detail?.content || detail?.summary || detail?.description || '该知识暂无可预览正文。';\n        fileLink.href = window.MaintenanceApi.getKnowledgeDocumentFileUrl(id);\n        fileLink.classList.remove('hidden');\n        showFeedback('知识详情已加载', 'success');\n      } catch (error) {\n        byId('knowledgeDetailSubtitle').textContent = '暂无摘要';\n        previewEl.textContent = error.message || '暂无摘要';\n        showFeedback(`知识详情加载失败：${error.message}`, 'error');\n      }\n    }\n\n    function renderDeviceFilters() {\n      setOptions('deviceTypeFilter', uniqueOptions(state.devices, 'type'));\n      setOptions('deviceStatusFilter', uniqueOptions(state.devices, 'status'));\n    }\n\n    function filteredDevices() {\n      const type = byId('deviceTypeFilter').value;\n      const status = byId('deviceStatusFilter').value;\n      const keyword = byId('deviceKeyword').value.trim().toLowerCase();\n      return state.devices.filter(item => {\n        const text = `${item.id} ${item.name} ${item.type} ${item.area} ${item.status}`.toLowerCase();\n        return (!type || item.type === type)\n          && (!status || item.status === status)\n          && (!keyword || text.includes(keyword));\n      });\n    }\n\n    function renderDevices() {\n      const rows = filteredDevices();\n      byId('devicesTableBody').innerHTML = rows.length ? rows.map(item => `\n        <tr>\n          <td>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.id)} · ${escapeHtml(item.source || '设备台账')}</div>\n          </td>\n          <td>${escapeHtml(item.type)}</td>\n          <td>${escapeHtml(item.area || '-')}</td>\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\n          <td>\n            <div class=\"font-bold ${isAbnormalDevice(item) ? 'text-red-600' : (finiteHealth(item) === null ? 'text-slate-500' : 'text-green-600')}\">${escapeHtml(finiteHealth(item) === null ? '未登记' : finiteHealth(item))}</div>\n          </td>\n          <td>${escapeHtml(item.nextMaintenanceDays ?? '-')} 天</td>\n          <td class=\"text-right\"><button type=\"button\" data-inspect-label=\"设备 ${escapeHtml(item.name)}\" class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold inline-flex\">查看</button></td>\n        </tr>\n      `).join('') : emptyRow(7, '没有符合条件的设备');\n    }\n\n    function filteredUsers() {\n      const keyword = byId('userKeyword').value.trim().toLowerCase();\n      return state.users.filter(item => {\n        const text = `${item.name} ${item.department} ${item.role} ${item.scope} ${item.status}`.toLowerCase();\n        return !keyword || text.includes(keyword);\n      });\n    }\n\n    function renderUsers() {\n      const rows = filteredUsers();\n      byId('usersTableBody').innerHTML = rows.length ? rows.map(item => `\n        <tr>\n          <td>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.id)}</div>\n          </td>\n          <td>${escapeHtml(item.department)}</td>\n          <td><span class=\"chip ${item.role === '管理员' ? 'chip-blue' : 'chip-gray'}\">${escapeHtml(item.role)}</span></td>\n          <td class=\"max-w-lg text-slate-600\">${escapeHtml(item.scope)}</td>\n          <td><span class=\"chip ${statusChip(item.status)}\">${escapeHtml(item.status)}</span></td>\n          <td class=\"text-right\">\n            <button class=\"focus-ring btn-quiet rounded-lg px-3 py-1.5 text-xs font-bold\" data-user-toggle=\"${escapeHtml(item.id)}\">${item.status === '启用' ? '停用' : '启用'}</button>\n          </td>\n        </tr>\n      `).join('') : emptyRow(6, '没有符合条件的用户');\n    }\n\n    function renderLogs() {\n      byId('logList').innerHTML = state.logs.length ? state.logs.map(item => `\n        <div class=\"bg-white border border-gray-100 rounded-xl shadow-sm p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2\">\n          <div>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.action)}</div>\n            <div class=\"mt-1 text-sm text-slate-500\">${escapeHtml(item.detail)}</div>\n          </div>\n          <div class=\"text-xs font-bold text-slate-400\">${escapeHtml(item.time)}</div>\n        </div>\n      `).join('') : '<div class=\"bg-white border border-gray-100 rounded-xl shadow-sm p-8 text-center text-slate-500\">暂无系统日志。</div>';\n      byId('countLogs').textContent = state.logs.length;\n    }\n\n    function renderAll() {\n      renderOverview();\n      renderAudits();\n      renderOrderFilters();\n      renderOrders();\n      renderKnowledgeFilters();\n      renderKnowledge();\n      renderDeviceFilters();\n      renderDevices();\n      renderUsers();\n      renderLogs();\n    }\n\n    function setActiveView(view) {\n      state.activeView = view;\n      document.querySelectorAll('.admin-tab').forEach(tab => tab.classList.toggle('active', tab.dataset.view === view));\n      document.querySelectorAll('.section-view').forEach(panel => panel.classList.toggle('active', panel.id === view));\n      const titles = {\n        overview: ['管理总览', '根据后台实时数据汇总审核、工单、知识库和设备状态。'],\n        audit: ['审核中心', '审核员工提交的处理经验，通过后可沉淀为知识案例。'],\n        orders: ['工单监管', '查看当前工单状态、责任班组和处理进度。'],\n        knowledge: ['知识库管理', '管理知识库目录、知识原文与新增知识入口。'],\n        devices: ['设备管理', '监管设备台账、异常状态与保养风险。'],\n        users: ['用户权限', '维护管理员、班组负责人和普通用户的前端权限状态。'],\n        logs: ['系统日志', '查看管理员在当前浏览器中的操作记录。']\n      };\n      byId('viewTitle').textContent = titles[view][0];\n      byId('viewSubtitle').textContent = titles[view][1];\n      history.replaceState(null, '', `#${view}`);\n    }\n\n    function currentRowsForExport() {\n      if (state.activeView === 'audit') return filteredAudits().map(item => ({\n        标题: item.title, 设备: item.device, 关联工单: item.relatedOrder, 提交人: item.submitter, 状态: item.status, 时间: item.submitTime\n      }));\n      if (state.activeView === 'orders') return filteredOrders().map(item => {\n        const sla = orderSlaInfo(item);\n        return {\n          工单编号: item.id,\n          设备: item.device,\n          故障: item.fault,\n          优先级: item.priority,\n          状态: item.status,\n          班组: item.team,\n          响应状态: sla.label,\n          服务时限口径: sla.detail,\n          进度: item.progress\n        };\n      });\n      if (state.activeView === 'knowledge') return filteredKnowledge().map(item => ({\n        标题: item.title, 分类: item.category || item.type, 风险: normalizeRisk(item.riskLevel || item.risk), 关键词: (item.keywords || []).join('|')\n      }));\n      if (state.activeView === 'devices') return filteredDevices().map(item => ({\n        编号: item.id, 名称: item.name, 类型: item.type, 区域: item.area, 状态: item.status, 健康分: item.health, 下次保养天数: item.nextMaintenanceDays\n      }));\n      if (state.activeView === 'users') return filteredUsers().map(item => ({\n        编号: item.id, 姓名: item.name, 部门: item.department, 角色: item.role, 权限: item.scope, 状态: item.status\n      }));\n      return [{\n        待审核经验: byId('metricPending').textContent,\n        打开工单: byId('metricOpenOrders').textContent,\n        时限风险: byId('metricOverdueOrders').textContent,\n        知识条目: byId('metricKnowledge').textContent,\n        异常设备: byId('metricAbnormal').textContent,\n        工单闭环率: `${byId('metricClosureRate').textContent}%`\n      }];\n    }\n\n    function exportCurrentView() {\n      const rows = currentRowsForExport();\n      if (!rows.length) {\n        showFeedback('当前页没有可导出的数据', 'warn');\n        return;\n      }\n      const headers = Object.keys(rows[0]);\n      const csv = '\\ufeff' + [\n        headers.join(','),\n        ...rows.map(row => headers.map(header => `\"${String(row[header] ?? '').replace(/\"/g, '\"\"')}\"`).join(','))\n      ].join('\\n');\n      const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });\n      const url = URL.createObjectURL(blob);\n      const link = document.createElement('a');\n      link.href = url;\n      link.download = `管理员端-${state.activeView}-${Date.now()}.csv`;\n      link.click();\n      URL.revokeObjectURL(url);\n      showFeedback('已导出当前页面数据', 'success');\n      addLog('导出数据', `${byId('viewTitle').textContent}，${rows.length} 条`);\n    }\n\n    function applyShortcutFilters(source) {\n      let orderChanged = false;\n      if (source.dataset.orderClearFilter === 'true') {\n        ['orderStatusFilter', 'orderTeamFilter', 'orderPriorityFilter', 'orderSlaFilter', 'orderKeyword'].forEach(id => {\n          if (byId(id)) byId(id).value = '';\n        });\n        orderChanged = true;\n      }\n      const orderFilterMap = {\n        orderStatusFilter: 'orderStatusFilter',\n        orderTeamFilter: 'orderTeamFilter',\n        orderPriorityFilter: 'orderPriorityFilter',\n        orderSlaFilter: 'orderSlaFilter',\n        orderKeyword: 'orderKeyword'\n      };\n      Object.entries(orderFilterMap).forEach(([dataKey, inputId]) => {\n        if (source.dataset[dataKey] !== undefined && byId(inputId)) {\n          byId(inputId).value = source.dataset[dataKey];\n          orderChanged = true;\n        }\n      });\n      if (orderChanged) renderOrders();\n\n      if (source.dataset.deviceKeyword !== undefined && byId('deviceKeyword')) {\n        byId('deviceKeyword').value = source.dataset.deviceKeyword;\n        renderDevices();\n      }\n    }\n\n            const createConfigs = {\n      order: {\n        title: '新增工单',\n        subtitle: '为现场设备创建一条可跟踪的维修工单。',\n        path: '/work-orders',\n        fields: [\n          { name: 'deviceName', label: '设备名称', required: true },\n          { name: 'title', label: '工单标题', required: true },\n          { name: 'problemDesc', label: '故障描述', type: 'textarea', required: true, full: true },\n          { name: 'priority', label: '优先级', type: 'select', options: ['紧急', '高', '中', '低'] },\n          { name: 'contact', label: '责任班组' }\n        ]\n      },\n      device: {\n        title: '新增设备',\n        subtitle: '新增设备会写入设备台账，更新时间自动使用系统时间。',\n        path: '/devices',\n        fields: [\n          { name: 'deviceCode', label: '设备编号', required: true },\n          { name: 'deviceName', label: '设备名称', required: true },\n          { name: 'deviceModel', label: '规格型号', required: true },\n          { name: 'category', label: '设备类型' },\n          { name: 'manufacturer', label: '所属区域' },\n          { name: 'description', label: '备注', type: 'textarea', full: true }\n        ]\n      },\n      library: {\n        title: '新增知识库',\n        subtitle: '创建用于归档审核知识和文档的分类空间。',\n        path: '/knowledge/libraries',\n        fields: [\n          { name: 'name', label: '知识库名称', required: true },\n          { name: 'category', label: '知识类型', type: 'select', options: ['文本', '案例', '规程', '问答', '故障', '设备', '安全', '文档'] },\n          { name: 'description', label: '描述', type: 'textarea', full: true }\n        ]\n      },\n      knowledge: {\n        title: '新增知识',\n        subtitle: '管理员录入的知识会进入审核后的知识治理流程。',\n        path: '/knowledge/items',\n        fields: [\n          { name: 'title', label: '知识标题', required: true },\n          { name: 'knowledgeType', label: '知识类型', type: 'select', options: ['文本', '案例', '规程', '问答', '故障', '设备', '安全', '文档'] },\n          { name: 'libraryId', label: '知识库 ID' },\n          { name: 'deviceId', label: '关联设备', type: 'select', options: [] },\n          { name: 'content', label: '知识内容', type: 'textarea', required: true, full: true }\n        ]\n      },\n      document: {\n        title: '上传文档',\n        subtitle: '上传后由管理员端统一审核，并完成解析向量化后供员工端检索。',\n        path: '/knowledge/documents',\n        fields: [\n          { name: 'title', label: '文档标题', required: true },\n          { name: 'libraryId', label: '所属知识库', type: 'select', options: [] },\n          { name: 'deviceId', label: '关联设备', type: 'select', options: [] },\n          { name: 'sourceType', label: '来源类型', type: 'select', options: ['上传文档', '文本', '案例', '规程', '问答', '故障', '设备', '安全'] },\n          { name: 'file', label: '选择文件', type: 'file', required: true, full: true, accept: '.pdf,.doc,.docx,.txt,.png,.jpg,.jpeg,.bmp,.webp' }\n        ]\n      },\n      user: {\n        title: '新增用户',\n        subtitle: '创建后可在用户管理中启用、停用和维护基础信息。',\n        path: '/admin/users',\n        fields: [\n          { name: 'username', label: '登录账号', required: true },\n          { name: 'password', label: '初始密码', type: 'password', required: true },\n          { name: 'realName', label: '姓名' },\n          { name: 'phone', label: '手机号' },\n          { name: 'email', label: '邮箱', type: 'email', full: true }\n        ]\n      }\n    };\n\n    let activeCreateType = '';\n\n    function createOptionMarkup(option) {\n      const value = typeof option === 'object' ? option.value : option;\n      const label = typeof option === 'object' ? option.label : option;\n      return `<option value=\"${escapeHtml(value)}\">${escapeHtml(label)}</option>`;\n    }\n\n    function renderCreateField(field) {\n      const classes = 'mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none';\n      const required = field.required ? ' required' : '';\n      const accept = field.accept ? ` accept=\"${escapeHtml(field.accept)}\"` : '';\n      let control = `<input name=\"${field.name}\" type=\"${field.type || 'text'}\" class=\"${classes}\"${required}${accept}>`;\n      if (field.type === 'textarea') control = `<textarea name=\"${field.name}\" rows=\"4\" class=\"${classes}\"${required}></textarea>`;\n      if (field.type === 'select') {\n        control = `<select name=\"${field.name}\" class=\"${classes}\">${(field.options || []).map(createOptionMarkup).join('')}</select>`;\n      }\n      return `<label class=\"text-xs font-bold text-blue-700 ${field.full ? 'sm:col-span-2' : ''}\">${escapeHtml(field.label)}${control}</label>`;\n    }\n\n    function openCreateModal(type) {\n      const config = createConfigs[type];\n      if (!config) return;\n      activeCreateType = type;\n      const fields = config.fields.map(field => {\n        if (type === 'document' && field.name === 'libraryId') {\n          return {\n            ...field,\n            options: [\n              { value: '', label: '暂无摘要' },\n              ...state.libraries.map(library => ({\n                value: String(library.id),\n                label: `${library.name} / ${library.category || '未分类'}`\n              }))\n            ]\n          };\n        }\n        if ((type === 'knowledge' || type === 'document') && field.name === 'deviceId') {\n          return {\n            ...field,\n            options: [\n              { value: '', label: '不关联设备' },\n              ...state.devices.map(device => ({\n                value: String(device.id),\n                label: `${device.name} / ${device.code || device.id}`\n              }))\n            ]\n          };\n        }\n        return field;\n      });\n      byId('createModalTitle').textContent = config.title;\n      byId('createModalSubtitle').textContent = config.subtitle;\n      byId('createFields').innerHTML = fields.map(renderCreateField).join('');\n      byId('createModal').classList.remove('hidden');\n      byId('createModal').classList.add('flex');\n      byId('createFields').querySelector('input, textarea, select')?.focus();\n    }\n\n    function closeCreateModal() {\n      byId('createModal').classList.add('hidden');\n      byId('createModal').classList.remove('flex');\n      byId('createForm').reset();\n      activeCreateType = '';\n    }\n\n    async function submitCreateForm(event) {\n      event.preventDefault();\n      const config = createConfigs[activeCreateType];\n      if (!config) return;\n      const form = event.currentTarget;\n      const submit = byId('createSubmitBtn');\n      const formData = new FormData(form);\n      const payload = Object.fromEntries(formData.entries());\n      if (activeCreateType === 'device') {\n        const systemTime = new Date().toISOString();\n        payload.updatedAt = systemTime;\n        payload.updateTime = systemTime;\n        payload.modifiedAt = systemTime;\n      }\n      submit.disabled = true;\n      try {\n        if (activeCreateType === 'document') {\n          const file = form.querySelector('input[type=\"file\"]')?.files?.[0];\n          if (!file) {\n            showFeedback('请选择要上传的文件', 'warn');\n            return;\n          }\n          const libraryId = String(payload.libraryId || '').trim();\n          const sourceMap = { '上传文档': 'UPLOAD', '文本': 'TEXT', '案例': 'CASE', '规程': 'SOP', '问答': 'FAQ', '故障': 'FAULT', '设备': 'DEVICE', '安全': 'SAFETY' };\n          const sourceType = libraryId ? `LIBRARY:${libraryId}` : (sourceMap[payload.sourceType] || String(payload.sourceType || 'UPLOAD').trim() || 'UPLOAD');\n          await window.MaintenanceApi.uploadKnowledgeDocument({\n            title: payload.title,\n            sourceType,\n            deviceId: payload.deviceId ? Number(payload.deviceId) : undefined,\n            file\n          });\n        } else {\n          await adminRequest('POST', config.path, payload);\n        }\n        await addLog(config.title, payload.title || payload.name || payload.deviceName || payload.username || '');\n        closeCreateModal();\n        await loadData();\n        renderAll();\n        showFeedback(`${config.title}已提交，列表已刷新`, 'success');\n      } catch (error) {\n        showFeedback(`${config.title}失败：${error.message}`, 'error');\n      } finally {\n        submit.disabled = false;\n      }\n    }\n\n    async function toggleUser(user) {\n      const nextStatus = user.status === '启用' ? '停用' : '启用';\n      try {\n        await adminRequest('PATCH', `/users/${encodeURIComponent(user.id)}/status`, { status: nextStatus });\n        await loadData();\n        renderAll();\n        showFeedback(`${user.name} 已${nextStatus}`, 'success');\n      } catch (error) {\n        showFeedback(`调整用户状态失败：${error.message}`, 'error');\n      }\n    }\n\n            function bindEvents() {\n      document.querySelectorAll('.admin-tab').forEach(tab => {\n        tab.addEventListener('click', () => setActiveView(tab.dataset.view));\n      });\n      document.body.addEventListener('click', event => {\n        const jump = event.target.closest('[data-jump]');\n        if (jump) {\n          setActiveView(jump.dataset.jump);\n          applyShortcutFilters(jump);\n        }\n        const auditAction = event.target.closest('[data-audit-action]');\n        if (auditAction) {\n          handleAudit(auditAction.dataset.id, auditAction.dataset.auditAction === 'approve' ? '已通过' : '已驳回');\n        }\n        const auditDetail = event.target.closest('[data-audit-detail]');\n        if (auditDetail) {\n          openAuditDetail(auditDetail.dataset.auditDetail);\n        }\n        const auditBatchAction = event.target.closest('[data-audit-batch-action]');\n        if (auditBatchAction) handleBatchAudit(auditBatchAction.dataset.auditBatchAction);\n        const auditDelete = event.target.closest('[data-audit-delete]');\n        if (auditDelete) deleteAudit(auditDelete.dataset.auditDelete);\n        if (event.target.closest('[data-delete-confirm-close]')) closeDeleteConfirm(false);\n        const userToggle = event.target.closest('[data-user-toggle]');\n        if (userToggle) {\n          const user = state.users.find(item => item.id === userToggle.dataset.userToggle);\n          if (user) toggleUser(user);\n        }\n        const createButton = event.target.closest('[data-create-type]');\n        if (createButton) openCreateModal(createButton.dataset.createType);\n        if (event.target.closest('[data-modal-close]')) closeCreateModal();\n        const libraryFilter = event.target.closest('[data-library-filter]');\n        if (libraryFilter) {\n          byId('knowledgeLibraryFilter').value = libraryFilter.dataset.libraryFilter;\n          renderKnowledge();\n        }\n        const knowledgeDetail = event.target.closest('[data-knowledge-detail]');\n        if (knowledgeDetail) {\n          openKnowledgeDetail(knowledgeDetail.dataset.knowledgeDetail, knowledgeDetail.dataset.knowledgeTitle);\n        }\n        if (event.target.closest('[data-knowledge-detail-close]')) closeKnowledgeDetail();\n        if (event.target.closest('[data-audit-detail-close]')) closeAuditDetail();\n        const auditDetailAction = event.target.closest('[data-audit-detail-action]');\n        if (auditDetailAction && activeAuditDetail) {\n          if (auditDetailAction.dataset.auditDetailAction === 'approve') handleAudit(activeAuditDetail.id, '已通过');\n          if (auditDetailAction.dataset.auditDetailAction === 'reject') handleAudit(activeAuditDetail.id, '已驳回');\n        }\n        const auditDetailDelete = event.target.closest('[data-audit-detail-delete]');\n        if (auditDetailDelete && activeAuditDetail) deleteAudit(activeAuditDetail.id);\n        const inspect = event.target.closest('[data-inspect-label]');\n        if (inspect) {\n          showFeedback(`${inspect.dataset.inspectLabel}：已打开详情或执行当前操作`, 'info');\n        }\n        const orderDetail = event.target.closest('[data-order-detail]');\n        if (orderDetail) {\n          openOrderDetail(orderDetail.dataset.orderDetail);\n        }\n        if (event.target.closest('[data-order-detail-close]')) closeOrderDetail();\n      });\n      byId('orderDetailModal').addEventListener('click', event => {\n        if (event.target === byId('orderDetailModal')) closeOrderDetail();\n      });\n      byId('auditDetailModal').addEventListener('click', event => {\n        if (event.target === byId('auditDetailModal')) closeAuditDetail();\n      });\n      byId('knowledgeDetailModal').addEventListener('click', event => {\n        if (event.target === byId('knowledgeDetailModal')) closeKnowledgeDetail();\n      });\n      byId('orderAssignmentForm').addEventListener('submit', saveOrderAssignment);\n      ['auditStatusFilter', 'auditSourceFilter', 'auditKeyword'].forEach(id => byId(id).addEventListener('input', renderAudits));\n      byId('auditTableBody').addEventListener('change', event => {\n        const checkbox = event.target.closest('[data-audit-select]');\n        if (!checkbox) return;\n        if (checkbox.checked) selectedAuditIds.add(checkbox.dataset.auditSelect);\n        else selectedAuditIds.delete(checkbox.dataset.auditSelect);\n        updateAuditSelectionState();\n      });\n      byId('auditSelectAll').addEventListener('change', event => {\n        filteredAudits().forEach(item => {\n          if (event.target.checked) selectedAuditIds.add(String(item.id));\n          else selectedAuditIds.delete(String(item.id));\n        });\n        renderAudits();\n      });\n      byId('auditClearSelectionBtn').addEventListener('click', () => {\n        selectedAuditIds.clear();\n        renderAudits();\n      });\n      byId('deleteConfirmSubmit').addEventListener('click', () => closeDeleteConfirm(true));\n      byId('deleteConfirmModal').addEventListener('click', event => {\n        if (event.target === byId('deleteConfirmModal')) closeDeleteConfirm(false);\n      });\n      document.addEventListener('keydown', event => {\n        if (event.key === 'Escape' && !byId('deleteConfirmModal').classList.contains('hidden')) closeDeleteConfirm(false);\n        if (event.key === 'Escape' && !byId('orderDetailModal').classList.contains('hidden')) closeOrderDetail();\n        if (event.key === 'Escape' && !byId('auditDetailModal').classList.contains('hidden')) closeAuditDetail();\n        if (event.key === 'Escape' && !byId('knowledgeDetailModal').classList.contains('hidden')) closeKnowledgeDetail();\n      });\n      byId('auditClearBtn').addEventListener('click', () => {\n        byId('auditStatusFilter').value = '';\n        byId('auditSourceFilter').value = '';\n        byId('auditKeyword').value = '';\n        renderAudits();\n      });\n      ['orderStatusFilter', 'orderTeamFilter', 'orderPriorityFilter', 'orderSlaFilter', 'orderKeyword'].forEach(id => byId(id).addEventListener('input', renderOrders));\n      ['knowledgeLibraryFilter', 'knowledgeRiskFilter', 'knowledgeKeyword'].forEach(id => byId(id).addEventListener('input', renderKnowledge));\n      ['deviceTypeFilter', 'deviceStatusFilter', 'deviceKeyword'].forEach(id => byId(id).addEventListener('input', renderDevices));\n      byId('userKeyword').addEventListener('input', renderUsers);\n      byId('refreshBtn').addEventListener('click', async () => {\n        try {\n          await loadData();\n          renderAll();\n          showFeedback('数据已刷新', 'success');\n          addLog('刷新数据', '管理员刷新了当前数据');\n        } catch (error) {\n          showFeedback(`刷新失败：${error.message}`, 'error');\n        }\n      });\n      byId('exportBtn').addEventListener('click', exportCurrentView);\n      byId('createForm').addEventListener('submit', submitCreateForm);\n    }\n\n    async function bootstrap() {\n      bindEvents();\n      const hashView = location.hash.replace('#', '');\n      if (hashView && byId(hashView)) setActiveView(hashView);\n      try {\n        await loadData();\n        renderAll();\n        setInterval(async () => {\n          if (document.hidden) return;\n          try {\n            await loadData();\n            renderAll();\n          } catch (error) {\n            console.warn('[admin] auto refresh failed:', error);\n          }\n        }, 10000);\n      } catch (error) {\n        showFeedback(`管理员端数据加载失败：${error.message}`, 'error');\n      }\n    }\n\n    bootstrap();" },
  { name: "admin-knowledge-file-actions.js", source: legacy_admin_knowledge_file_actions_js },
  { name: "admin-knowledge-local-upload.js", source: legacy_admin_knowledge_local_upload_js },
  { name: "admin-order-edit.js", source: adminOrderEditScript },
  { name: "admin-order-detail-sync.js", source: adminOrderDetailSyncScript },
  { name: "admin-device-detail.js", source: adminDeviceDetailScript }
]

function prepareLegacyScripts() {
  return legacyScripts.map((script) => {
    if (script.name !== 'AdminCompleteView-inline-4.js') return script

    // The enhanced user-permissions module is the single renderer for the
    // users table. The older all-in-one admin script still owns status
    // changes and shared data, but must not race to replace the enhanced
    // seven-column table with its legacy six-column version.
    const source = script.source
      .replace("      renderUsers();\n      renderLogs();", "      renderLogs();")
      .replace("      byId('userKeyword').addEventListener('input', renderUsers);\n", '')
      .replace(
        "    function renderKnowledgeFilters() {\n",
        "    function renderKnowledgeFilters() {\n      return;\n"
      )
      .replace(
        "            function renderKnowledge() {\n",
        "            function renderKnowledge() {\n      return;\n"
      )
      .replace(
        "          { name: 'manufacturer', label: '所属区域' },\n          { name: 'description', label: '备注', type: 'textarea', full: true }",
        "          { name: 'manufacturer', label: '所属区域' },\n          { name: 'runningStatus', label: '运行状态', type: 'select', options: ['运行中', '检修中', '异常', '停用'] },\n          { name: 'description', label: '备注', type: 'textarea', full: true }"
      )
      .replace(
        "      if (activeCreateType === 'device') {\n        const systemTime = new Date().toISOString();",
        "      if (activeCreateType === 'device') {\n        payload.runningStatus = String(payload.runningStatus || '运行中').trim() || '运行中';\n        const systemTime = new Date().toISOString();"
      )
      .replace(
        "    function normalizeDevice(item) {\n      return {\n        id: String(item.id || item.deviceCode || ''),\n        code: item.deviceCode || item.code || '',\n        name: item.name || item.deviceName || item.id || '未命名设备',\n        type: item.type || item.category || '未分类设备',\n        status: Number(item.status) === 0 ? '停用' : (item.deviceStatus || item.statusText || '运行中'),\n        area: item.area || item.region || item.manufacturer || '未登记区域',\n        health: item.health == null || item.health === '' ? null : Number(item.health),\n        nextMaintenanceDays: item.nextMaintenanceDays == null ? null : Number(item.nextMaintenanceDays),\n        source: '设备台账'\n      };\n    }",
        "    function normalizeDevice(item) {\n      const health = item.health == null || item.health === '' ? null : Number(item.health);\n      return {\n        id: String(item.id ?? ''),\n        code: item.deviceCode || item.code || '',\n        name: item.deviceName || item.name || item.id || '未命名设备',\n        type: item.type || item.category || '未分类设备',\n        status: item.runningStatus || item.deviceStatus || item.statusText || (Number(item.status) === 0 ? '停用' : '未知'),\n        area: item.area || item.region || item.manufacturer || '未登记区域',\n        health: health !== null && Number.isFinite(health) ? health : null,\n        risk: item.riskLevel || item.risk || null,\n        nextMaintenanceDays: item.nextMaintenanceDays == null ? null : Number(item.nextMaintenanceDays),\n        source: '设备台账'\n      };\n    }"
      )
      .replace(
        "      const [audits, workOrders, devices, knowledgeItems, libraries, users, logs] = await Promise.all([",
        "      const [audits, workOrders, devices, knowledgeItems, libraries, users, logs, healthOverview] = await Promise.all(["
      )
      .replace(
        "        adminRequest('GET', '/admin/logs')\n      ]);",
        "        adminRequest('GET', '/admin/logs'),\n        adminRequest('GET', '/devices/health/overview').catch(() => null)\n      ]);"
      )
      .replace(
        "      state.devices = (Array.isArray(devices) ? devices : []).map(normalizeDevice);",
        "      const normalizedDevices = (Array.isArray(devices) ? devices : []).map(normalizeDevice);\n      const healthRows = Array.isArray(healthOverview?.devices) ? healthOverview.devices : [];\n      const healthById = new Map(healthRows.map(item => [String(item.deviceId ?? item.id ?? ''), item]));\n      const healthByCode = new Map(healthRows.filter(item => item.deviceCode).map(item => [String(item.deviceCode).toUpperCase(), item]));\n      state.devices = normalizedDevices.map(device => {\n        const health = healthById.get(String(device.id)) || healthByCode.get(String(device.code || '').toUpperCase());\n        if (!health) return device;\n        const score = health.score == null ? null : Number(health.score);\n        return { ...device, health: score !== null && Number.isFinite(score) ? score : null, risk: health.riskLevel || null, healthStatus: health.status || null, healthDataMode: health.dataMode || null };\n      });"
      )
      .replace(
        "        <tr>\n          <td>\n            <div class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\n            <div class=\"mt-1 text-xs text-slate-500\">${escapeHtml(item.id)} · ${escapeHtml(item.source || '设备台账')}</div>",
        "        <tr data-device-id=\"${escapeHtml(item.id)}\">\n          <td>\n            <div data-device-name class=\"font-bold text-slate-900\">${escapeHtml(item.name)}</div>\n            <div class=\"mt-1 text-xs text-slate-500\"><span data-device-code>${escapeHtml(item.code || '')}</span>${item.code ? ' · ' : ''}${escapeHtml(item.id)} · ${escapeHtml(item.source || '设备台账')}</div>"
      )
      .replace(
        "${escapeHtml(finiteHealth(item) === null ? '未登记' : finiteHealth(item))}",
        "${escapeHtml(finiteHealth(item) === null ? '待补充测量' : finiteHealth(item))}"
      )
      .replace(
        /        fileLink\.href = window\.MaintenanceApi\.getKnowledgeDocumentFileUrl\(id\);\n        fileLink\.classList\.remove\('hidden'\);/,
        "        fileLink.dataset.documentId = String(id);\n        fileLink.href = '#';\n        fileLink.classList.remove('hidden');"
      )
      .replace(
        /        nextMaintenanceDays: item\.nextMaintenanceDays == null ? null : Number\(item\.nextMaintenanceDays\),/,
        "        lastRepair: item.lastInspectionAt || item.lastRepair || '',\n        nextMaintenance: item.nextMaintenanceAt || item.nextMaintenance || '',\n        description: item.description || item.deviceDesc || item.remark || '',\n        updatedAt: item.updatedAt || item.updateTime || item.modifiedAt || '',\n        nextMaintenanceDays: item.nextMaintenanceDays == null ? null : Number(item.nextMaintenanceDays),"
      )
      .replace(
        /\$\{escapeHtml\(item\.nextMaintenanceDays \?\? '-'\)\} [^<]*<\/td>/,
        "\${escapeHtml(item.nextMaintenance || (item.nextMaintenanceDays == null ? '--' : String(item.nextMaintenanceDays) + ' ' + String.fromCharCode(22825)))}</td>"
      )
      .replace(
        "          showFeedback('数据已刷新', 'success');\n",
        ''
      )
      .replace(
        "          addLog('刷新数据', '管理员刷新了当前数据');\n",
        ''
      )
      .replace(
        "    return { '待处理': 20, '处理中': 55, '待确认': 85, '已关闭': 100 }[status] || 0;\n",
        "    return window.AifixWorkOrderStatus?.progress(status) ?? ({ '待分派': 5, '待接单': 10, '待处理': 20, '处理中': 55, '已暂停': 55, '等待备件': 55, '待确认': 90, '已完成': 100, '已关闭': 100 }[status] || 0);\n"
      )
      .replace(
        "        status: item.status || '待处理',\n        team:",
        "        status: window.AifixWorkOrderStatus?.normalize(item.status, item.acceptedAt || item.accepted_at) || item.status || '待处理',\n        acceptedAt: item.acceptedAt || item.accepted_at || '',\n        team:"
      )
      .replace(
        "      state.workOrders = (Array.isArray(workOrders) ? workOrders : []).map(normalizeOrder);",
        "      state.workOrders = (Array.isArray(workOrders) ? workOrders : []).map(normalizeOrder).map(item => {\n        const acceptedAt = item.acceptedAt || item.accepted_at || '';\n        const status = window.AifixWorkOrderStatus?.normalize(item.status, acceptedAt) || item.status || '待处理';\n        return { ...item, status, acceptedAt, progress: window.AifixWorkOrderStatus?.progress(status, item.progress, acceptedAt) ?? item.progress };\n      });"
      )

    return { ...script, source }
  })
}

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  const adminViews = new Set(['overview', 'audit', 'orders', 'knowledge', 'devices', 'users', 'announcements', 'profile', 'settings', 'logs'])
  const auxAdminViews = new Set(['announcements', 'profile', 'settings'])
  const auxTitles: Record<string, [string, string]> = {
    announcements: ['通知公告', '发布和管理面向全系统、普通用户或管理员的公告。'],
    profile: ['个人中心', '维护管理员资料、演示账号与本地安全信息。'],
    settings: ['设置中心', '调整提醒、分页、日志保留和备份策略。']
  }
  const activateAuxView = (view: string) => {
    document.querySelectorAll<HTMLElement>('.admin-tab').forEach((tab) => {
      tab.classList.toggle('active', tab.dataset.view === view)
    })
    document.querySelectorAll<HTMLElement>('.section-view').forEach((panel) => {
      panel.classList.toggle('active', panel.id === view)
    })
    document.querySelectorAll<HTMLElement>('[data-admin-sidebar-view]').forEach((link) => {
      link.classList.toggle('active', link.dataset.adminSidebarView === view)
    })
    document.querySelector<HTMLElement>('.admin-content')?.scrollTo({ top: 0, behavior: 'auto' })
    const title = auxTitles[view]
    if (title) {
      const titleNode = document.getElementById('viewTitle')
      const subtitleNode = document.getElementById('viewSubtitle')
      if (titleNode) titleNode.textContent = title[0]
      if (subtitleNode) subtitleNode.textContent = title[1]
    }
  }
  const syncRouteForView = (view: string) => {
    const path = adminRoutePaths[view]
    if (!path) return
    const hash = `#${view}`
    if (window.location.pathname === path && window.location.hash === hash) return
    void router.replace({ path, hash }).catch(() => undefined)
  }
  const handleAuxAdminTab = (event: MouseEvent) => {
    const tab = (event.target as Element | null)?.closest?.('.admin-tab[data-view], [data-admin-view], [data-admin-sidebar-view]') as HTMLElement | null
    const view = tab?.dataset.view || tab?.dataset.adminView || tab?.dataset.adminSidebarView || ''
    if (!auxAdminViews.has(view)) return
    event.preventDefault()
    event.stopPropagation()
    const accountMenu = document.getElementById('adminAccountMenu')
    const accountTrigger = document.getElementById('adminAccountMenuTrigger')
    const accountChevron = document.getElementById('adminAccountChevron')
    accountMenu?.classList.add('hidden')
    accountTrigger?.setAttribute('aria-expanded', 'false')
    accountChevron?.classList.remove('rotate-180')
    activateAuxView(view)
    syncRouteForView(view)
  }
  document.addEventListener('click', handleAuxAdminTab, true)

  const requestedHash = window.location.hash.replace('#', '')
  const initialView = adminViews.has(requestedHash) ? requestedHash : adminView
  const legacyInitialView = auxAdminViews.has(initialView) ? 'overview' : initialView
  const nextHash = `#${legacyInitialView}`
  if (window.location.hash !== nextHash) {
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${nextHash}`)
  }

  const handleOrderPageRouting = (event: MouseEvent) => {
    const target = event.target as Element | null
    const detail = target?.closest?.('[data-order-detail]') as HTMLElement | null
    const edit = target?.closest?.('[data-order-edit]') as HTMLElement | null
    const trigger = edit || detail
    if (!trigger) return
    const id = edit?.dataset.orderEdit || detail?.dataset.orderDetail || ''
    if (!id) return
    event.preventDefault()
    event.stopImmediatePropagation()
    void router.push({
      name: edit ? 'AdminWorkOrderEdit' : 'AdminWorkOrderDetail',
      params: { id }
    })
  }
  document.addEventListener('click', handleOrderPageRouting, true)

  runLegacyScripts(prepareLegacyScripts())

  const handleAdminTabRouting = (event: MouseEvent) => {
    const tab = (event.target as Element | null)?.closest?.('.admin-tab[data-view]') as HTMLElement | null
    const view = tab?.dataset.view || ''
    if (!adminViews.has(view)) return
    window.setTimeout(() => syncRouteForView(view), 0)
  }
  document.addEventListener('click', handleAdminTabRouting)
  cleanupAdminTabRouting = () => {
    document.removeEventListener('click', handleAuxAdminTab, true)
    document.removeEventListener('click', handleOrderPageRouting, true)
    document.removeEventListener('click', handleAdminTabRouting)
  }
  window.setTimeout(() => {
    if (auxAdminViews.has(initialView)) activateAuxView(initialView)
    syncRouteForView(initialView)
  }, 0)
})

onBeforeUnmount(() => {
  cleanupAdminTabRouting?.()
  cleanupLegacyNavigation?.()
})

useAutoRefresh(() => {
  const refreshButton = document.getElementById('refreshBtn') as HTMLButtonElement | null
  if (refreshButton && !refreshButton.disabled) refreshButton.click()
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
    .app-avatar-dark { background: #eaf1ff; color: #16428c; border-color: #cbdcff; }
    .admin-account-trigger:focus-visible { outline: 2px solid rgba(255,255,255,.82); outline-offset: 2px; }
    .admin-account-menu {
      position: absolute;
      top: calc(100% + 10px);
      right: 0;
      z-index: 100;
      width: 292px;
      overflow: hidden;
      border: 1px solid #dbe3ef;
      border-radius: 14px;
      background: #fbfdff;
      color: #0f172a;
      box-shadow: 0 24px 60px rgba(15, 23, 42, .22);
      transform-origin: top right;
      animation: admin-menu-in 160ms cubic-bezier(.16,1,.3,1);
    }
    .admin-account-menu-head { display: flex; align-items: center; gap: 10px; padding: 14px; border-bottom: 1px solid #e8edf5; background: #f5f8fd; }
    .admin-account-menu-head strong { display: block; color: #0f172a; font-size: 13px; font-weight: 900; }
    .admin-account-menu-head small { display: block; margin-top: 2px; color: #64748b; font-size: 11px; }
    .admin-account-menu > button { width: 100%; display: grid; grid-template-columns: 34px 1fr; align-items: center; gap: 10px; padding: 10px 14px; color: #334155; text-align: left; transition: background 150ms ease-out, color 150ms ease-out; }
    .admin-account-menu > button:hover { background: #eff6ff; color: #16428c; }
    .admin-account-menu > button:focus-visible { outline: 2px solid #2563eb; outline-offset: -2px; }
    .admin-account-menu > button > i { display: flex; width: 30px; height: 30px; align-items: center; justify-content: center; border-radius: 8px; background: #f1f5f9; color: #47617f; }
    .admin-account-menu > button b { display: block; color: inherit; font-size: 13px; font-weight: 900; }
    .admin-account-menu > button small { display: block; margin-top: 2px; color: #94a3b8; font-size: 11px; }
    .admin-account-menu > button.is-danger { color: #c2413a; }
    .admin-account-menu > button.is-danger:hover { background: #fef2f2; }
    .admin-account-menu-divider { height: 1px; margin: 4px 0; background: #e8edf5; }
    .admin-account-center-layout { display: grid; grid-template-columns: 238px minmax(0, 1fr); gap: 16px; align-items: start; }
    .admin-account-center-content { min-width: 0; display: flex; flex-direction: column; gap: 16px; }
    .admin-account-sidebar { position: sticky; top: 0; display: flex; flex-direction: column; gap: 4px; padding: 16px; border: 1px solid #dbe3ef; border-radius: 16px; background: #fbfdff; box-shadow: 0 8px 18px rgba(15,23,42,.06); }
    .admin-account-sidebar-intro { padding: 12px 12px 14px; }
    .admin-account-sidebar-kicker { color: #2563eb; font-size: 16px; font-weight: 900; letter-spacing: .02em; }
    .admin-account-sidebar-intro p { margin-top: 8px; color: #64748b; font-size: 13px; line-height: 1.55; }
    .admin-account-sidebar-link { display: grid; grid-template-columns: 38px minmax(0,1fr); align-items: center; gap: 12px; width: 100%; border-radius: 12px; padding: 11px 10px; color: #475569; text-align: left; transition: background 150ms ease-out, color 150ms ease-out; }
    .admin-account-sidebar-link:hover { background: #f1f5f9; color: #16428c; }
    .admin-account-sidebar-link.active { background: #eff6ff; color: #16428c; }
    .admin-account-sidebar-link > i { display: flex; width: 34px; height: 34px; align-items: center; justify-content: center; border-radius: 10px; background: #f1f5f9; color: #47617f; font-size: 15px; }
    .admin-account-sidebar-link.active > i { background: #dbeafe; color: #2563eb; }
    .admin-account-sidebar-link b, .admin-account-sidebar-link small { display: block; }
    .admin-account-sidebar-link b { color: inherit; font-size: 14px; font-weight: 900; }
    .admin-account-sidebar-link small { margin-top: 3px; color: #94a3b8; font-size: 11px; line-height: 1.35; }
    .announcement-row + .announcement-row { margin-top: 8px; }
    @keyframes admin-menu-in { from { opacity: 0; transform: translateY(-5px) scale(.98); } to { opacity: 1; transform: translateY(0) scale(1); } }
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
    @keyframes fadeIn { from { opacity: 0; transform: translateY(3px); } to { opacity: 1; transform: translateY(0); } }
    .admin-shell,
    .admin-content,
    .device-management-card,
    .device-management-table-panel,
    .device-management-table-wrap,
    .admin-device-edit-panel,
    .admin-device-edit-body,
    .admin-device-edit-form { min-width: 0; }
    .admin-device-edit-panel { max-height: calc(100dvh - 32px); }
    .admin-device-edit-body { overscroll-behavior: contain; }
    .admin-device-edit-form > label { min-width: 0; }
    .admin-device-edit-form :where(input, select, textarea) { min-width: 0; max-width: 100%; }
    #orderDetailModal > div,
    #auditDetailModal > div,
    #knowledgeDetailModal > div,
    #deviceDetailModal > div,
    #deleteConfirmPanel,
    #createModal > div { min-width: 0; max-height: calc(100dvh - 32px); }
    #deleteConfirmPanel,
    #createModal > div { overflow-y: auto; }
    #orderDetailModal > div,
    #auditDetailModal > div,
    #knowledgeDetailModal > div,
    #deviceDetailModal > div,
    #deleteConfirmPanel,
    #createModal > div { overscroll-behavior: contain; }
    @media (max-width: 980px) {
      .legacy-static-page { height: auto; min-height: 100dvh; overflow: auto; }
      .admin-shell { flex: 0 0 auto; flex-direction: column; overflow: visible; }
      .admin-content { overflow: visible; }
      .admin-account-center-layout { grid-template-columns: 1fr; }
      .admin-account-sidebar { position: static; }
      .device-management-toolbar > div:first-child { min-width: 0; }
      .device-management-table-wrap { overflow-x: auto; }
    }
    @media (max-width: 760px) {
      .admin-shell { padding: 12px; }
      .device-management-toolbar { align-items: stretch; }
      .device-management-actions { width: 100%; }
      .device-management-actions > * {
        display: inline-flex;
        flex: 1 1 calc(50% - 8px);
        min-width: 0;
        align-items: center;
        justify-content: center;
        text-align: center;
      }
      .device-management-filters { grid-template-columns: repeat(2, minmax(0, 1fr)); }
      .device-management-table { min-width: 760px; }
      .admin-device-edit-modal { align-items: stretch; padding: 8px; }
      .admin-device-edit-panel { height: calc(100dvh - 16px); max-height: calc(100dvh - 16px); }
      .admin-device-edit-header { padding: 14px 16px; }
      .admin-device-edit-header > div:first-child { min-width: 0; }
      .admin-device-health-summary { margin: 12px 16px 0; }
      .admin-device-health-summary > div:first-child { align-items: flex-start; flex-direction: column; }
      .admin-device-edit-form { grid-template-columns: minmax(0, 1fr); padding: 16px; }
      .admin-device-edit-form > label { grid-column: auto; }
      .admin-device-edit-message { padding: 12px 16px; }
      .admin-device-edit-footer { align-items: stretch; flex-direction: column-reverse; padding: 12px 16px; }
      .admin-device-edit-footer > button { width: 100%; justify-content: center; }
      #deleteConfirmPanel,
      #createModal > div { overflow-y: auto; }
    }
    @media (max-width: 520px) {
      .device-management-filters { grid-template-columns: 1fr; }
      .device-management-actions > * { flex-basis: 100%; }
    }
</style>
