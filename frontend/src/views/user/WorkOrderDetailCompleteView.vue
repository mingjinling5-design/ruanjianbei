<template>
  <div class="wo-detail-page min-h-screen bg-[#f1f4f9] text-gray-800">
    <UserTopbar :embedded="isEmbedded" hide-nav :actions="false">
      <template #actions>
        <button class="rounded-lg bg-white/10 px-4 py-2 text-sm hover:bg-white/20" @click="goToTaskCenter">
          <i class="fa-solid fa-layer-group mr-2"></i>任务中心
        </button>
      </template>
    </UserTopbar>

    <main class="mx-auto w-full max-w-7xl space-y-4 p-4 sm:p-6">
      <!-- 加载失败 -->
      <div v-if="loadError" class="rounded-xl border border-red-200 bg-red-50 p-6 text-center text-sm text-red-600">
        <p class="font-bold">{{ loadError }}</p>
        <p class="mt-1 text-xs text-red-500">请返回任务中心重新选择工单，或确认工单 ID 是否正确。</p>
        <div class="mt-3 flex items-center justify-center gap-3">
          <button
            v-if="orderId"
            type="button"
            class="flex items-center gap-1.5 rounded-lg bg-red-600 px-4 py-2 font-bold text-white transition-colors hover:bg-red-700"
            @click="loadAll"
          >
            <i class="fa-solid fa-arrows-rotate"></i>重试
          </button>
          <button
            type="button"
            class="flex items-center gap-1.5 rounded-lg border border-red-300 bg-white px-4 py-2 font-bold text-red-700 transition-colors hover:bg-red-100"
            @click="goToTaskCenter"
          >
            <i class="fa-solid fa-layer-group"></i>返回任务中心
          </button>
        </div>
      </div>

      <template v-else-if="order.id">
        <!-- 操作反馈横幅：接单 / 挂起 / 语音识别等实时反馈 -->
        <div
          v-if="assignmentHint"
          class="flex items-center gap-2 rounded-xl border px-4 py-2.5 text-xs"
          :class="assignmentHintTone"
        >
          <i class="fa-solid fa-circle-info"></i>
          <span class="flex-1">{{ assignmentHint }}</span>
          <button type="button" class="shrink-0 font-bold underline" @click="assignmentHint = ''">关闭</button>
        </div>

        <!-- 工单头卡：概览/全局动作中枢 -->
        <section class="rounded-xl border border-slate-200/90 bg-white p-5 shadow-xs">
          <div class="flex flex-col gap-4 border-b border-slate-100 pb-4 lg:flex-row lg:items-center lg:justify-between">
            <div class="space-y-1.5">
              <div class="flex flex-wrap items-center gap-2">
                <span class="rounded bg-blue-600 px-2 py-0.5 text-xs font-bold tracking-wide text-white">工单详情</span>
                <span class="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs font-bold text-slate-600">{{ order.id }}</span>
                <span class="flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2.5 py-0.5 text-xs font-bold text-amber-600">
                  <span class="h-1.5 w-1.5 animate-pulse rounded-full bg-amber-500"></span>
                  {{ order.priority }}优先级
                </span>
                <span class="rounded-full border px-3 py-0.5 text-xs font-bold" :class="statusClass(order.status)">{{ order.status }}</span>
              </div>
              <h1 class="text-lg font-black leading-tight text-slate-900 sm:text-xl">{{ order.device }}：{{ order.fault }}</h1>
            </div>

            <!-- 聚合动作栏（状态驱动） -->
            <div class="flex flex-wrap items-center gap-2.5 rounded-xl border border-slate-200/80 bg-slate-50 p-2">
              <button
                type="button"
                class="flex items-center gap-1.5 rounded-lg border px-3.5 py-2.5 text-xs font-bold shadow-2xs transition-colors"
                :class="pauseButtonClass"
                :disabled="!pauseEnabled || actionBusy"
                @click="togglePauseResume"
              >
                <i :class="pauseButtonIcon"></i>
                <span>{{ pauseButtonLabel }}</span>
              </button>
              <button
                type="button"
                class="flex items-center gap-1.5 rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-2.5 text-xs font-bold text-blue-700 shadow-2xs transition-colors hover:bg-blue-100"
                :disabled="formLocked || actionBusy"
                @click="voiceInput"
              >
                <i class="fa-solid fa-microphone text-blue-600"></i>
                <span>语音填报</span>
              </button>
              <button
                type="button"
                class="flex items-center gap-2 rounded-lg px-5 py-2.5 text-xs font-bold shadow-xs transition-all"
                :class="primaryButtonClass"
                :disabled="!primaryEnabled || actionBusy"
                @click="primaryAction"
              >
                <i :class="primaryButtonIcon"></i>
                <span>{{ primaryButtonLabel }}</span>
              </button>
              <button
                v-if="order.status === '待确认'"
                type="button"
                class="flex items-center gap-1.5 rounded-lg border border-orange-300 bg-orange-50 px-3.5 py-2 text-xs font-bold text-orange-700 transition-colors hover:bg-orange-100"
                :disabled="actionBusy"
                @click="withdrawToProcessing"
              >
                <i class="fa-solid fa-rotate-left"></i>
                <span>撤回修改</span>
              </button>
              <button
                type="button"
                class="flex items-center gap-1.5 rounded-lg bg-white px-3 py-2 text-xs font-semibold text-slate-600 shadow-2xs transition-colors hover:bg-slate-100"
                :disabled="loading"
                @click="refreshNow"
              >
                <i class="fa-solid fa-arrows-rotate text-slate-500" :class="{ 'fa-spin': loading }"></i>
                <span>刷新</span>
              </button>
            </div>
          </div>

          <!-- 状态提示 Banner -->
          <div
            v-if="statusBanner.show"
            class="mt-3 flex items-center justify-between rounded-lg border p-3 text-xs"
            :class="statusBanner.className"
          >
            <div class="flex items-center gap-2">
              <i :class="statusBanner.icon"></i>
              <span v-html="statusBanner.text"></span>
            </div>
            <span class="font-mono text-[11px] text-slate-400">{{ statusBanner.hint }}</span>
          </div>

          <!-- 关键指标卡 -->
          <div class="grid grid-cols-2 gap-3 pt-4 text-xs sm:grid-cols-4">
            <div class="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
              <span class="mb-1 block font-medium text-slate-400">主修责任班组</span>
              <div class="flex items-center gap-2">
                <i class="fa-solid fa-users text-blue-600"></i>
                <b class="text-sm text-slate-800">{{ order.team }}</b>
              </div>
            </div>
            <div class="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
              <span class="mb-1 block font-medium text-slate-400">派工 / 接单时间</span>
              <div class="flex items-center gap-2">
                <i class="fa-regular fa-clock text-blue-600"></i>
                <b class="text-xs text-slate-800">{{ order.submittedAt || '--' }}<template v-if="order.acceptedAt"> / {{ order.acceptedAt }}</template></b>
              </div>
            </div>
            <div class="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
              <span class="mb-1 block font-medium text-slate-400">累计维修工时</span>
              <div class="flex items-center gap-2">
                <i class="fa-solid fa-stopwatch text-amber-500"></i>
                <b class="text-sm font-black text-amber-600">{{ order.hours == null ? '--' : `${order.hours} 小时` }}</b>
              </div>
            </div>
            <div class="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
              <div class="mb-1 flex items-center justify-between">
                <span class="font-medium text-slate-400">处置进度</span>
                <b class="text-xs text-blue-600">{{ order.progress }}%</b>
              </div>
              <div class="h-2 w-full overflow-hidden rounded-full bg-slate-200">
                <div class="h-full rounded-full bg-blue-600 transition-all duration-500" :style="{ width: `${order.progress}%` }"></div>
              </div>
            </div>
          </div>
          <!-- 顶部摘要条：工单全局状态 / 安全门禁 / 关联知识 / Agent 草案（抽屉入口，≤2 次点击） -->
          <div class="mt-3 grid grid-cols-2 gap-2 border-t border-slate-100 pt-3 text-xs sm:grid-cols-4">
            <button
              type="button"
              class="flex flex-col items-start gap-1 rounded-lg border border-slate-200 bg-white p-2.5 text-left transition-colors hover:border-blue-300 hover:bg-blue-50/40"
              title="查看工单处置全景流水"
              @click="timelineDrawerOpen = true"
            >
              <span class="text-[10px] font-medium text-slate-400"><i class="fa-solid fa-timeline mr-1 text-blue-500"></i>工单生命周期</span>
              <b class="text-slate-800">{{ lifecycleSummary }}</b>
            </button>
            <button
              type="button"
              class="flex flex-col items-start gap-1 rounded-lg border p-2.5 text-left transition-colors"
              :class="lotoCompactClass"
              title="查看安全作业许可 (LOTO)"
              @click="openLotoDrawer"
            >
              <span class="text-[10px] font-medium opacity-80"><i class="fa-solid fa-shield-halved mr-1"></i>LOTO 安全门禁</span>
              <b>{{ lotoCompactStatus }}</b>
            </button>
            <button
              type="button"
              class="flex flex-col items-start gap-1 rounded-lg border border-slate-200 bg-white p-2.5 text-left transition-colors hover:border-blue-300 hover:bg-blue-50/40"
              title="查看关联知识、图纸与历史案例"
              @click="knowledgeDrawerOpen = true"
            >
              <span class="text-[10px] font-medium text-slate-400"><i class="fa-solid fa-book-bookmark mr-1 text-blue-500"></i>关联知识</span>
              <b class="text-slate-800">{{ knowledgeSummaryText }}</b>
            </button>
            <button
              type="button"
              class="flex flex-col items-start gap-1 rounded-lg border border-slate-200 bg-white p-2.5 text-left transition-colors hover:border-indigo-300 hover:bg-indigo-50/40"
              title="查看 SOP 草案状态"
              @click="openSopTab"
            >
              <span class="text-[10px] font-medium text-slate-400"><i class="fa-solid fa-robot mr-1 text-indigo-500"></i>Agent 草案</span>
              <b class="text-slate-800">{{ agentDraftStatusText }}</b>
            </button>
          </div>
        </section>

        <!-- 主区域：当前页签内容（全宽，嵌入模式下不与右侧 Chat 争夺空间） -->
        <div class="space-y-4">
          <div class="space-y-4">
            <!-- Tab 导航条（可吸附 + 横向渐隐提示） -->
            <div class="wo-tabs-bar sticky top-0 z-20 flex items-center overflow-x-auto rounded-t-xl border-b border-slate-200 bg-white px-4 pt-2 shadow-2xs" role="tablist" aria-label="工单业务页签">
              <button
                v-for="tab in tabs"
                :key="tab.key"
                type="button"
                role="tab"
                :id="`wo-tab-${tab.key}`"
                :aria-selected="activeTab === tab.key"
                :aria-controls="`wo-tabpanel-${tab.key}`"
                :tabindex="activeTab === tab.key ? 0 : -1"
                class="flex shrink-0 items-center gap-2 border-b-2 px-4 py-3 text-xs font-bold transition-all"
                :class="activeTab === tab.key ? 'border-blue-600 bg-blue-50 text-blue-600' : 'border-transparent font-medium text-slate-600 hover:text-blue-600'"
                @click="selectTab(tab.key)"
                @keydown="handleTabKeydown($event, tab.key)"
              >
                <i :class="tab.icon"></i>
                <span>{{ tab.label }}</span>
              </button>
            </div>

            <!-- Tab: SOP 作业规程 -->
            <section id="wo-tabpanel-sop" role="tabpanel" aria-labelledby="wo-tab-sop" v-show="activeTab === 'sop'" class="space-y-4 rounded-b-xl border border-t-0 border-slate-200 bg-white p-5 shadow-xs">
              <div class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-blue-100 bg-blue-50/60 p-3">
                <div class="flex items-center gap-2">
                  <span class="flex h-7 w-7 items-center justify-center rounded bg-blue-600 text-xs font-bold text-white">SOP</span>
                  <div>
                    <div class="flex flex-wrap items-center gap-2">
                      <h3 class="text-xs font-bold text-slate-800">{{ sopTemplate ? (sopTemplateMissing ? `已启用：《${sopTemplateTitle}》` : `已载入规程：《${sopTemplateTitle}》`) : 'SOP 标准作业指导规程' }}</h3>
                      <span
                        v-if="sopTemplateSourceLabel"
                        class="rounded-full border px-2 py-0.5 text-[10px] font-bold"
                        :class="sopTemplateSourceClass"
                        :title="sopTemplateSourceHint"
                      >
                        {{ sopTemplateSourceLabel }}
                      </span>
                      <span v-if="sopTemplateMissing" class="rounded-full border border-amber-300 bg-amber-50 px-2 py-0.5 text-[10px] font-bold text-amber-700">模板缺失</span>
                      <span class="rounded-full border border-blue-200 bg-white px-2 py-0.5 text-[10px] font-bold text-blue-700">
                        必填 {{ sopRequiredCompleted }}/{{ sopRequiredTotal }}
                      </span>
                    </div>
                    <p class="text-[11px] text-slate-500">{{ sopTemplateMissing ? '未找到正式模板，已自动启用通用安全基线；AI 生成的建议草案必须人工确认且不会发布为模板。' : '先执行并记录现场步骤；全部必填项、安全确认和实测参数完成后，才能提交完成记录。' }}</p>
                  </div>
                </div>
                <div class="flex items-center gap-2">
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg bg-gradient-to-r from-indigo-600 to-blue-600 px-3.5 py-1.5 text-xs font-bold text-white shadow-2xs transition-all hover:from-indigo-700 hover:to-blue-700"
                    :disabled="formLocked"
                    @click="requestSopAgent"
                  >
                    <i class="fa-solid fa-wand-magic-sparkles text-amber-300"></i>
                    <span>{{ agentRunning ? 'AI 规划中…' : 'AI 生成/更新 SOP' }}</span>
                  </button>
                  <button
                    type="button"
                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-bold text-slate-700 shadow-2xs transition-colors hover:bg-slate-50"
                    :disabled="formLocked"
                    @click="addSopStep"
                  >
                    <i class="fa-solid fa-plus mr-1 text-slate-400"></i>加一步
                  </button>
                  <button
                    v-if="sopUndoStack.length"
                    type="button"
                    class="rounded-lg border border-amber-200 bg-white px-3 py-1.5 text-xs font-bold text-amber-700 shadow-2xs transition-colors hover:bg-amber-50"
                    :disabled="formLocked"
                    @click="undoSopApply"
                  >
                    <i class="fa-solid fa-rotate-left mr-1"></i>撤销上次应用
                  </button>
                  <button
                    type="button"
                    class="rounded-lg bg-blue-600 px-3.5 py-1.5 text-xs font-bold text-white shadow-2xs transition-colors hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-slate-300"
                    :disabled="formLocked || !sopSteps.length || sopSaving"
                    :title="sopLotoBlocked ? '本工单含高风险步骤，须先完成 LOTO 许可复核并关闭后才能提交 SOP 完成记录' : '提交 SOP 执行记录'"
                    @click="submitSopRecord"
                  >
                    <i class="fa-solid fa-file-circle-check mr-1"></i>{{ sopSaving ? '提交中…' : '提交 SOP 完成记录' }}
                  </button>
                </div>
              </div>

              <template v-if="sopPhase === 'empty'">
              <div class="space-y-3 rounded-xl border border-dashed border-slate-200 bg-slate-50/80 px-4 py-8 text-center">
                <div class="mx-auto flex h-12 w-12 items-center justify-center rounded-full border border-blue-100 bg-blue-50 text-lg text-blue-600">
                  <i class="fa-solid fa-clipboard-question"></i>
                </div>
                <div class="space-y-1">
                  <h3 class="text-xs font-bold text-slate-800">当前工单尚未生成标准排查 SOP 规程</h3>
                  <p class="mx-auto max-w-md text-[11px] leading-relaxed text-slate-500">
                    {{ sopHint }}<template v-if="!sopHint.includes('未关闭') && !sopHint.includes('管理员尚未')"> 系统可根据当前工单的故障描述，自动检索维修知识库匹配针对性的排查步骤与安全公差。</template>
                  </p>
                </div>
                <div class="flex items-center justify-center gap-3 pt-2">
                  <button
                    type="button"
                    class="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-slate-50"
                    :disabled="formLocked"
                    @click="addSopStep"
                  >
                    手动加一步
                  </button>
                </div>
              </div>
              </template>

              <!-- 状态B：AI 多模态检索生成中的骨架动画 -->
              <template v-else-if="sopPhase === 'loading'">
              <div class="space-y-4 rounded-xl border border-blue-200 bg-blue-50/40 px-4 py-8 text-center">
                <div class="flex items-center justify-center gap-3 text-sm font-bold text-blue-600">
                  <i class="fa-solid fa-circle-notch fa-spin text-lg"></i>
                  <span>检修 Copilot 正在检索知识库并生成 SOP 规程...</span>
                </div>
                <div class="mx-auto max-w-md space-y-2.5 opacity-60">
                  <div class="h-3.5 w-full animate-pulse rounded-full bg-blue-200/60"></div>
                  <div class="mx-auto h-3.5 w-4/5 animate-pulse rounded-full bg-blue-200/60"></div>
                  <div class="mx-auto h-3.5 w-3/5 animate-pulse rounded-full bg-blue-200/60"></div>
                </div>
                <p v-if="agentMessage" class="text-[10px] text-slate-400">{{ agentMessage }}<template v-if="agentElapsedSeconds"> · {{ agentElapsedText }}</template></p>
                <div class="flex items-center justify-center gap-2">
                  <button
                    type="button"
                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-[11px] font-bold text-slate-600 transition-colors hover:bg-slate-100"
                    @click="cancelAgentRun"
                  >
                    <i class="fa-solid fa-stop mr-1"></i>取消
                  </button>
                  <button
                    v-if="agentFailed"
                    type="button"
                    class="rounded-lg bg-blue-600 px-3 py-1.5 text-[11px] font-bold text-white transition-colors hover:bg-blue-700"
                    @click="runAgent"
                  >
                    <i class="fa-solid fa-rotate-right mr-1"></i>重试
                  </button>
                </div>
                <p v-if="agentError" class="text-[10px] text-red-500">{{ agentError }}</p>
              </div>
              </template>

              <!-- 状态C：规程已回填就绪 -->
              <template v-else>
              <div class="space-y-4" :class="{ 'highlight-glow border-blue-500': justGenerated }">
                <!-- 风险未知：不能默认判定为无需 LOTO -->
                <div v-if="riskUnknown" class="flex items-start gap-2.5 rounded-lg border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
                  <i class="fa-solid fa-triangle-exclamation mt-0.5 text-sm text-amber-600"></i>
                  <div>
                    <b>风险状态未知：</b>当前 SOP 尚未建立或步骤缺少风险等级，系统不会默认判定为无需 LOTO。
                    请使用「AI 生成/更新 SOP」建立含风险判断的步骤，或
                    <button type="button" class="font-bold text-amber-700 underline hover:text-amber-900" @click="openLotoDrawer">打开安全许可查看 LOTO 要求</button>。
                  </div>
                </div>
                <!-- LOTO 未闭环：禁止提交 SOP 完成记录 -->
                <div v-if="sopLotoBlocked" class="flex items-start gap-2.5 rounded-lg border border-rose-300 bg-rose-50 p-3 text-xs text-rose-800">
                  <i class="fa-solid fa-shield-halved mt-0.5 text-rose-600"></i>
                  <div>
                    <b>安全作业许可未闭环：</b>本工单有标记为高风险的步骤，需要先完成安全作业许可（LOTO）的复核、现场作业并关闭，才能提交 SOP 完成记录。
                    <button type="button" class="ml-1 font-bold text-rose-700 underline hover:text-rose-900" @click="openLotoDrawer">打开安全许可</button>
                  </div>
                </div>
                <!-- 合规安全提醒 -->
                <div v-if="sopComplianceTip" class="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50/80 p-3 text-xs text-amber-900">
                  <i class="fa-solid fa-triangle-exclamation mt-0.5 text-sm text-amber-600"></i>
                  <div><strong>安全前置规程</strong> {{ sopComplianceTip }}</div>
                </div>

                <!-- Agent 内联实时进度 -->
                <div v-if="agentRunning || agentSteps.length" class="space-y-1.5 rounded-lg border border-indigo-100 bg-indigo-50/40 p-3 text-xs">
                  <div class="flex flex-wrap items-center justify-between gap-2">
                    <p v-if="agentMessage" class="text-indigo-700">{{ agentMessage }}<template v-if="agentRunning && agentElapsedSeconds"> · {{ agentElapsedText }}</template></p>
                    <div class="flex items-center gap-2">
                      <button
                        v-if="agentRunning"
                        type="button"
                        class="rounded border border-indigo-300 bg-white px-2 py-1 text-[10px] font-bold text-indigo-700 transition-colors hover:bg-indigo-50"
                        @click="cancelAgentRun"
                      >
                        <i class="fa-solid fa-stop mr-1"></i>取消
                      </button>
                      <button
                        v-if="agentFailed"
                        type="button"
                        class="rounded bg-indigo-600 px-2 py-1 text-[10px] font-bold text-white transition-colors hover:bg-indigo-700"
                        @click="runAgent"
                      >
                        <i class="fa-solid fa-rotate-right mr-1"></i>重试
                      </button>
                    </div>
                  </div>
                  <p v-for="(step, index) in agentSteps" :key="index" class="flex items-center gap-2 text-indigo-700">
                    <i v-if="step.status === 'running'" class="fa-solid fa-spinner fa-spin"></i>
                    <i v-else-if="step.status === 'done'" class="fa-solid fa-check text-emerald-600"></i>
                    <i v-else class="fa-solid fa-circle text-[6px] text-indigo-300"></i>
                    <span>{{ stepLabel(step.toolName) }}</span>
                    <span v-if="step.error" class="text-red-500">{{ step.error }}</span>
                  </p>
                  <p v-if="agentError" class="text-red-600">{{ agentError }}</p>
                </div>

                <!-- SOP 步骤列表 -->
                <div class="space-y-3">
                  <div
                    v-for="(step, index) in sopSteps"
                    :key="step.id || index"
                    class="space-y-3 rounded-xl border p-4 transition-all"
                    :class="step.completed ? 'border-slate-200 bg-slate-50/40' : 'border-slate-200 bg-white hover:border-blue-200'"
                  >
                    <div class="flex items-center justify-between">
                      <label class="flex cursor-pointer items-center gap-2.5">
                        <input v-model="step.completed" type="checkbox" class="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500" :disabled="formLocked" />
                        <input
                          v-model="step.title"
                          type="text"
                          class="w-64 border-b border-dashed border-slate-300 bg-transparent text-xs font-bold text-slate-800 outline-none focus:border-blue-500 sm:w-96"
                          :disabled="formLocked"
                          :placeholder="`步骤 ${index + 1}`"
                        />
                      </label>
                      <span class="flex items-center gap-1.5">
                        <span
                          v-if="step.originBadge"
                          class="rounded px-2 py-0.5 text-[10px] font-bold"
                          :class="stepOriginClass(step.originBadge)"
                        >
                          {{ step.originBadge }}
                        </span>
                        <button
                          v-if="isHighRiskSopStep(step)"
                          type="button"
                          class="flex items-center gap-1 rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-700 transition-colors hover:bg-rose-200"
                          title="该步骤需要 LOTO：点击打开安全作业许可"
                          @click="openLotoDrawer"
                        >
                          <i class="fa-solid fa-shield-halved"></i>需要 LOTO
                        </button>
                        <span
                          v-else
                          class="rounded px-2 py-0.5 text-[10px] font-bold"
                          :class="step.risk === '高' ? 'bg-rose-100 text-rose-700' : step.required ? 'bg-blue-100 text-blue-700' : 'bg-slate-100 text-slate-600'"
                        >
                          {{ step.risk === '高' ? '强制前置' : step.required ? '必填步骤' : '人工补充' }}
                        </span>
                        <select
                          v-model="step.risk"
                          class="rounded border border-slate-200 bg-white px-1.5 py-0.5 text-[10px] font-bold text-slate-600 outline-none focus:border-blue-500"
                          :disabled="formLocked"
                          title="标记步骤风险：高风险需完成 LOTO 许可后才能提交"
                        >
                          <option value="">常规步骤</option>
                          <option value="高">高风险（需 LOTO）</option>
                        </select>
                      </span>
                    </div>
                    <p class="pl-6 text-xs text-slate-600">{{ step.content || '（无说明）' }}</p>

                    <!-- 实测参数 -->
                    <div v-if="step.measurementFields?.length" class="ml-6 grid grid-cols-1 gap-3 rounded-lg border border-blue-100 bg-white p-3 sm:grid-cols-2">
                      <div v-for="field in step.measurementFields" :key="field.name">
                        <label class="mb-1 block text-[11px] font-bold text-slate-600">{{ field.name }}<template v-if="field.unit"> ({{ field.unit }})</template></label>
                        <input
                          v-model="step.measurements[field.name]"
                          type="number"
                          step="any"
                          class="w-full rounded-md border border-slate-300 px-3 py-2 font-mono text-xs font-bold text-slate-800 outline-none focus:border-blue-500 focus:ring-1 focus:ring-blue-500"
                          :disabled="formLocked"
                          :placeholder="field.unit ? `单位 ${field.unit}` : '现场实测值'"
                        />
                      </div>
                    </div>

                    <!-- 安全确认 -->
                    <div v-if="step.safetyChecks?.length" class="ml-6 space-y-1 rounded-lg border border-amber-200 bg-amber-50/60 p-2">
                      <p class="text-[11px] font-bold text-amber-800"><i class="fa-solid fa-shield-halved mr-1"></i>安全确认</p>
                      <label v-for="check in step.safetyChecks" :key="check" class="flex items-center gap-2 text-[11px] text-amber-900">
                        <input v-model="step.safetyChecksDone[check]" type="checkbox" class="h-3.5 w-3.5 rounded text-amber-600" :disabled="formLocked" />
                        <span>{{ check }}</span>
                      </label>
                    </div>

                    <!-- 验收标准 -->
                    <div v-if="step.acceptanceCriteria?.length" class="ml-6 space-y-1 rounded-lg border border-emerald-200 bg-emerald-50/60 p-2">
                      <p class="text-[11px] font-bold text-emerald-800"><i class="fa-solid fa-clipboard-check mr-1"></i>验收标准</p>
                      <p v-for="(criterion, criterionIndex) in step.acceptanceCriteria" :key="criterionIndex" class="flex items-center gap-2 text-[11px] text-emerald-900">
                        <i class="fa-solid fa-check text-emerald-500"></i>{{ criterion }}
                      </p>
                    </div>

                    <input
                      v-model="step.note"
                      type="text"
                      placeholder="补充现场步骤执行备注（如：发现异常情况）"
                      class="ml-6 w-full rounded border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none focus:border-blue-400"
                      :disabled="formLocked"
                    />
                    <div class="flex justify-end">
                      <button
                        type="button"
                        class="rounded p-1 text-xs text-slate-400 transition-colors hover:text-red-500"
                        title="删除该步骤"
                        :aria-label="`删除步骤：${step.title || index + 1}`"
                        :disabled="formLocked"
                        @click="removeSopStep(index)"
                      >
                        <i class="fa-regular fa-trash-can"></i>
                      </button>
                    </div>
                  </div>
                </div>
                <p class="text-xs text-gray-500">{{ sopHint }}</p>
              </div>
              </template>

              <!-- Agent SOP 草案：预览差异 → 人工应用（应用前不写入工单） -->
              <div v-if="sopDraft" class="space-y-3 rounded-lg border border-indigo-200 bg-indigo-50/60 p-3 text-xs">
                <div class="flex items-center gap-2 font-bold text-indigo-800">
                  <i class="fa-solid fa-file-circle-check text-indigo-600"></i>
                  Agent 已生成 SOP 草案（{{ sopDraftSource }}）
                </div>
                <p class="text-indigo-700">共 {{ sopDraft.length }} 步：新增 {{ sopDraftDiff.added }} 步、更新 {{ sopDraftDiff.replaced }} 步、移除 {{ sopDraftDiff.removed }} 步。应用前不会写入工单，可对比差异后决定。</p>
                <p v-if="sopDraftDiff.removed" class="rounded border border-red-200 bg-red-50 px-2 py-1.5 text-red-700">
                  <i class="fa-solid fa-triangle-exclamation mr-1"></i>应用草案会移除当前规程中 {{ sopDraftDiff.removed }} 个未被草案保留的步骤，请先核对。
                </p>
                <div class="max-h-48 space-y-1 overflow-y-auto rounded border border-indigo-100 bg-white p-2">
                  <p v-for="(step, index) in sopDraft" :key="index" class="flex items-start gap-2 text-[11px] leading-4 text-slate-600">
                    <span class="mt-px shrink-0 rounded bg-indigo-100 px-1.5 font-mono text-indigo-600">{{ index + 1 }}</span>
                    <span><b class="text-slate-700">{{ step.title }}</b><template v-if="step.content">：{{ step.content }}</template></span>
                  </p>
                </div>
                <div class="flex flex-wrap gap-2">
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 font-bold text-white shadow-2xs transition-colors hover:bg-indigo-700"
                    :disabled="formLocked"
                    @click="applySopDraft"
                  >
                    <i class="fa-solid fa-check"></i>应用草案
                  </button>
                  <button
                    type="button"
                    class="rounded-lg border border-slate-300 bg-white px-4 py-2 font-bold text-slate-600 transition-colors hover:bg-slate-100"
                    :disabled="formLocked"
                    @click="abandonSopDraft"
                  >
                    放弃草案
                  </button>
                </div>
              </div>
            </section>

            <!-- Tab: 故障现象与影像凭证 -->
            <section id="wo-tabpanel-evidence" role="tabpanel" aria-labelledby="wo-tab-evidence" v-show="activeTab === 'evidence'" class="space-y-4 rounded-b-xl border border-t-0 border-slate-200 bg-white p-5 shadow-xs">
              <div class="rounded-lg border border-slate-100 bg-slate-50 p-3.5 text-xs text-slate-700">
                <b class="block text-slate-900">故障初始报修描述</b>
                <p class="mt-1 leading-relaxed">{{ order.fault }}</p>
                <div v-if="faultTags.length" class="mt-2 flex flex-wrap gap-2">
                  <span v-for="(tag, index) in faultTags" :key="index" class="rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-xs text-blue-600">{{ tag }}</span>
                </div>
              </div>

              <div class="rounded-lg border border-slate-100 bg-white p-3.5">
                <div class="flex items-center justify-between">
                  <b class="block text-slate-900">现场补充说明</b>
                  <span v-if="onsiteNoteSaved" class="text-[10px] font-bold text-emerald-600">已保存</span>
                </div>
                <textarea
                  v-model="onsiteNote"
                  rows="3"
                  class="mt-1.5 w-full rounded-lg border border-slate-200 px-3 py-2 text-xs leading-relaxed text-slate-700 outline-none focus:border-blue-500"
                  :disabled="formLocked"
                  placeholder="补充现场观察、实测数据或故障现象说明…"
                ></textarea>
                <p class="mt-1 text-[10px] text-slate-400">原始报修描述保持不变，这里补充现场情况。</p>
              </div>

              <div class="space-y-2">
                <div class="flex items-center justify-between">
                  <span class="text-xs font-bold text-slate-800">现场照片与红外测温凭证墙（已存证 {{ photoWall.length }} 张）</span>
                  <span class="text-[11px] text-slate-400">支持点击放大预览，删除后同步工单</span>
                </div>
                <div class="grid grid-cols-2 gap-3 sm:grid-cols-4">
                  <div
                    v-for="photo in photoWall"
                    :key="photo.url"
                    class="group relative aspect-square overflow-hidden rounded-lg border border-slate-200 bg-slate-100 shadow-2xs"
                  >
                    <img
                      :src="photo.url"
                      class="h-full w-full cursor-pointer object-cover transition-transform duration-300 hover:scale-105"
                      alt="现场证据"
                      @click="previewPhoto(photo.url)"
                    />
                    <div class="absolute inset-x-0 bottom-0 truncate bg-slate-950/75 px-2 py-1 text-center text-[10px] text-white">{{ photo.label }}</div>
                    <button
                      type="button"
                      class="absolute right-1.5 top-1.5 flex h-6 w-6 items-center justify-center rounded-full bg-rose-600/90 text-xs text-white shadow transition-colors hover:bg-rose-700"
                      :disabled="formLocked || uploading"
                      @click="removePhoto(photo)"
                    >
                      <i class="fa-solid fa-trash-can"></i>
                    </button>
                  </div>
                  <label
                    class="flex aspect-square cursor-pointer flex-col items-center justify-center gap-1 rounded-lg border-2 border-dashed border-slate-300 bg-slate-50/50 text-slate-500 transition-all hover:border-blue-400 hover:bg-blue-50/50 hover:text-blue-600"
                  >
                    <i class="fa-solid fa-cloud-arrow-up text-xl"></i>
                    <span class="text-xs font-bold">{{ uploading ? '上传中...' : '拍照 / 上传凭证' }}</span>
                    <span class="text-[10px] text-slate-400">支持批量选择</span>
                    <input type="file" multiple accept="image/*" class="hidden" :disabled="formLocked || uploading" @change="selectPhotos" />
                  </label>
                </div>
                <p v-if="photoError" class="text-xs text-red-500">{{ photoError }}</p>
              </div>
            </section>

            <!-- Tab: 实际处置与归档 -->
            <section id="wo-tabpanel-report" role="tabpanel" aria-labelledby="wo-tab-report" v-show="activeTab === 'report'" class="space-y-4 rounded-b-xl border border-t-0 border-slate-200 bg-white p-5 shadow-xs">
              <div class="flex items-center justify-between border-b border-slate-100 pb-3">
                <div>
                  <h3 class="text-xs font-bold text-slate-900">本次工单处置与根因归档</h3>
                  <p class="text-[11px] text-slate-400">AI 只生成草案；确认后应用到处置记录，再由你保存或提交工单</p>
                </div>
                <div class="flex items-center gap-2">
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-bold text-indigo-700 transition-all hover:bg-indigo-100"
                    :disabled="formLocked"
                    @click="adoptGenerating ? cancelAgentRun() : runDisposalDraftAgent()"
                  >
                    <i :class="adoptGenerating ? 'fa-solid fa-stop text-indigo-600' : 'fa-solid fa-wand-magic-sparkles text-indigo-600'"></i>
                    <span>{{ adoptGenerating ? '取消生成' : 'AI 生成处置草案' }}</span>
                  </button>
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg bg-blue-600 px-3.5 py-1.5 text-xs font-bold text-white shadow-2xs transition-colors hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-slate-300"
                    :disabled="formLocked || disposalSaving"
                    @click="saveDisposalRecord"
                  >
                    <i class="fa-solid fa-floppy-disk mr-0.5"></i>{{ disposalSaving ? '保存中...' : '保存处置记录' }}
                  </button>
                </div>
              </div>

              <!-- Agent 运行阶段面板（处置草案 / 维修历史提炼共用，与 SOP 生成同款动画） -->
              <div v-if="adoptGenerating || maintenanceDrafting" class="space-y-3 rounded-xl border border-indigo-200 bg-indigo-50/50 px-4 py-5">
                <div class="flex flex-wrap items-center justify-between gap-2">
                  <p class="flex items-center gap-2 text-xs font-bold text-indigo-700">
                    <i class="fa-solid fa-circle-notch fa-spin text-indigo-500"></i>
                    {{ adoptGenerating ? 'Agent 正在生成处置草案' : 'Agent 正在提炼维修历史' }}
                    <template v-if="agentElapsedSeconds"> · {{ agentElapsedText }}</template>
                  </p>
                  <button
                    type="button"
                    class="rounded-lg border border-indigo-300 bg-white px-2.5 py-1 text-[10px] font-bold text-indigo-700 transition-colors hover:bg-indigo-50"
                    @click="cancelAgentRun"
                  >
                    <i class="fa-solid fa-stop mr-1"></i>取消
                  </button>
                </div>
                <div class="flex items-center gap-1.5" aria-label="Agent 阶段进度">
                  <span
                    v-for="(phase, index) in AGENT_PHASES"
                    :key="phase"
                    class="flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-bold"
                    :class="agentPhaseIndex >= index ? 'bg-indigo-600 text-white' : 'bg-white text-slate-400'"
                  >
                    <i v-if="agentPhaseIndex === index" class="fa-solid fa-spinner fa-spin"></i>
                    <i v-else-if="agentPhaseIndex > index" class="fa-solid fa-check"></i>
                    {{ phase }}
                  </span>
                </div>
                <div class="space-y-1">
                  <p v-for="(step, index) in agentSteps" :key="index" class="flex items-center gap-2 text-[11px] text-indigo-700">
                    <i v-if="step.status === 'running'" class="fa-solid fa-spinner fa-spin"></i>
                    <i v-else-if="step.status === 'done'" class="fa-solid fa-check text-emerald-600"></i>
                    <i v-else class="fa-solid fa-circle text-[6px] text-indigo-300"></i>
                    <span>{{ stepLabel(step.toolName) }}</span>
                    <span v-if="step.error" class="text-red-500">{{ step.error }}</span>
                  </p>
                </div>
                <p v-if="agentMessage" class="text-[11px] text-indigo-600">{{ agentMessage }}</p>
              </div>

              <!-- Agent 处置草案：预览差异 → 人工应用（应用只回填表单，不写工单） -->
              <div v-if="disposalDraft" class="space-y-3 rounded-lg border border-indigo-200 bg-indigo-50/60 p-3 text-xs">
                <div class="flex items-center gap-2 font-bold text-indigo-800">
                  <i class="fa-solid fa-file-circle-check text-indigo-600"></i>
                  Agent 已生成处置草案（{{ disposalDraftSource }}）
                  <span v-if="disposalDraftId" class="rounded bg-indigo-100 px-1.5 py-0.5 font-mono text-[10px] text-indigo-500">{{ disposalDraftId }}</span>
                </div>
                <p v-if="disposalDraft.cause" class="text-indigo-700"><b>故障原因：</b>{{ disposalDraft.cause }}</p>
                <div v-if="Array.isArray(disposalDraft.steps) && disposalDraft.steps.length" class="max-h-48 space-y-1 overflow-y-auto rounded border border-indigo-100 bg-white p-2">
                  <p v-for="(step, index) in disposalDraft.steps" :key="step.id || index" class="flex items-start gap-2 text-[11px] leading-4 text-slate-600">
                    <span class="mt-px shrink-0 rounded bg-indigo-100 px-1.5 font-mono text-indigo-600">{{ index + 1 }}</span>
                    <span><b class="text-slate-700">{{ step.title }}</b><template v-if="step.content">：{{ step.content }}</template></span>
                  </p>
                </div>
                <p v-if="disposalDraft.materials" class="text-indigo-700"><b>备件/材料：</b>{{ disposalDraft.materials }}</p>
                <p v-if="disposalDraft.riskReminder" class="rounded border border-amber-200 bg-amber-50 px-2 py-1.5 text-amber-800">
                  <i class="fa-solid fa-triangle-exclamation mr-1"></i><b>风险提醒：</b>{{ disposalDraft.riskReminder }}
                </p>
                <div class="flex flex-wrap gap-2">
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 font-bold text-white shadow-2xs transition-colors hover:bg-indigo-700"
                    :disabled="formLocked"
                    @click="applyDisposalDraft"
                  >
                    <i class="fa-solid fa-check"></i>应用到处置记录
                  </button>
                  <button
                    type="button"
                    class="rounded-lg border border-slate-300 bg-white px-4 py-2 font-bold text-slate-600 transition-colors hover:bg-slate-100"
                    :disabled="formLocked"
                    @click="abandonDisposalDraft"
                  >
                    放弃草案
                  </button>
                </div>
                <p class="text-[10px] text-indigo-500"><i class="fa-solid fa-circle-info mr-1"></i>应用仅回填下方处置表单，不直接写入工单；请核对后点击「保存处置记录」。</p>
              </div>

              <div class="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-white p-4 text-xs sm:grid-cols-2">
                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">故障现象（只读）</label>
                  <p class="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 leading-relaxed text-slate-700">{{ order.fault }}</p>
                </div>
                <div>
                  <label class="mb-1 block font-bold text-slate-700">故障归属关键部件</label>
                  <input
                    v-model="disposal.failurePart"
                    type="text"
                    class="w-full rounded-lg border border-slate-300 px-3 py-2 text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="例如：水泵总成、节温器"
                    :disabled="formLocked"
                  />
                </div>
                <div>
                  <label class="mb-1 block font-bold text-slate-700">失效模式分类 (FMEA)</label>
                  <select
                    v-model="disposal.failureMode"
                    class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    :disabled="formLocked"
                  >
                    <option>机械磨损 / 密封垫圈老化失效</option>
                    <option>装配松动 / 力矩衰减</option>
                    <option>电气短路 / 传感器漂移</option>
                    <option>管路疲劳开裂</option>
                    <option>其他 / 人工填写</option>
                  </select>
                </div>

                <div class="sm:col-span-2">
                  <div class="mb-1 flex items-center justify-between">
                    <label class="block font-bold text-slate-700">
                      根因说明（rootCauseNarrative）
                      <span v-if="aiFilled" class="ml-1 rounded border border-indigo-200 bg-indigo-50 px-1.5 py-0.5 text-[10px] font-normal text-indigo-600">AI 草案已填入</span>
                    </label>
                    <button
                      type="button"
                      class="flex items-center gap-1 text-xs font-bold text-blue-600 hover:text-blue-700"
                      :disabled="formLocked"
                      @click="voiceInput"
                    >
                      <i class="fa-solid fa-microphone"></i> 语音追加描述
                    </button>
                  </div>
                  <textarea
                    v-model="disposal.rootCause"
                    rows="2"
                    class="w-full rounded-lg border border-slate-300 p-3 text-xs leading-relaxed text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="当前工单的根本原因自然语言说明（可 AI 生成后人工确认）"
                    :disabled="formLocked"
                  ></textarea>
                </div>

                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">处置过程（repairActionNarrative）</label>
                  <textarea
                    v-model="disposal.report"
                    rows="4"
                    class="w-full rounded-lg border border-slate-300 p-3 text-xs leading-relaxed text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="输入具体的检修处置措施、更换备件规格批号、复测数据等，或点击右上角 AI 生成草案"
                    :disabled="formLocked"
                  ></textarea>
                </div>

                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">维修结果（repairResult）</label>
                  <textarea
                    v-model="disposal.repairResult"
                    rows="2"
                    class="w-full rounded-lg border border-slate-300 p-3 text-xs leading-relaxed text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="维修完成后的结果，如：温升恢复正常、振动值回落至 2.1 mm/s"
                    :disabled="formLocked"
                  ></textarea>
                </div>

                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">验证结果（verificationResult）</label>
                  <textarea
                    v-model="disposal.verificationResult"
                    rows="2"
                    class="w-full rounded-lg border border-slate-300 p-3 text-xs leading-relaxed text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="复测/试运行验证情况，如：空载运行 30 分钟无异常"
                    :disabled="formLocked"
                  ></textarea>
                </div>

                <div>
                  <label class="mb-1 block font-bold text-slate-700">人工确认人（confirmedBy）</label>
                  <input
                    v-model="disposal.confirmedBy"
                    type="text"
                    class="w-full rounded-lg border border-slate-300 px-3 py-2 text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="本次处置的人工确认人"
                    :disabled="formLocked"
                  />
                </div>

                <div class="flex items-end justify-between gap-3">
                  <p class="text-[11px] leading-5 text-slate-500">
                    <i class="fa-solid fa-circle-info mr-1 text-blue-500"></i>
                    工单验收与知识沉淀相互独立；需要沉淀经验时，请使用下方「提交知识经验审核」。
                  </p>
                  <button type="button" class="text-xs text-slate-400 hover:text-slate-600" :disabled="formLocked" @click="resetDisposalForm">清空重写</button>
                </div>
              </div>

              <!-- 知识经验独立提交（不改变工单状态） -->
              <div class="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-indigo-100 bg-indigo-50/50 p-4">
                <div class="flex items-center gap-2">
                  <i class="fa-solid fa-book-medical text-indigo-600"></i>
                  <span class="text-xs font-bold text-indigo-900">知识经验独立提交</span>
                  <span class="rounded-full border border-gray-200 bg-white px-2.5 py-0.5 text-[11px] font-bold" :class="auditStatusClass">{{ auditStatus }}</span>
                </div>
                <div class="flex flex-col items-end gap-1.5">
                  <p class="text-[11px] text-gray-500">{{ auditHint }}</p>
                  <p class="text-[11px] text-indigo-600">仅提交知识经验审核，不会改变工单状态；工单完工验收请使用顶部「提交现场处置并申请验收」。</p>
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2.5 text-xs font-bold text-white transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:bg-slate-400"
                    :disabled="!canSubmitAudit || auditSubmitting"
                    @click="submitAudit"
                  >
                    <i class="fa-solid fa-paper-plane"></i>
                    <span>{{ auditSubmitting ? '提交中...' : '提交知识经验审核' }}</span>
                  </button>
                </div>
              </div>

              <!-- 维修历史归档（结构化资产事件，从本次处置带入，不重复填写） -->
              <div class="rounded-lg border border-blue-100 bg-blue-50/30 p-4">
                <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h4 class="flex items-center gap-2 text-xs font-bold text-slate-900">
                      <i class="fa-solid fa-clock-rotate-left text-blue-600"></i>
                      <span>维修历史归档（结构化资产事件）</span>
                    </h4>
                    <p class="mt-0.5 text-[10px] text-slate-500">从本次处置带入故障部件/模式/根因/维修动作，只补充时间、备件、成本与效果</p>
                  </div>
                  <div class="flex items-center gap-2">
                    <button
                      type="button"
                      class="rounded-lg border border-blue-200 bg-white px-3 py-2 text-xs font-bold text-blue-700 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400"
                      :disabled="!maintenanceEditable || actionBusy"
                      @click="prefillMaintenanceFromDisposal"
                    >
                      <i class="fa-solid fa-arrow-right-arrow-left mr-1"></i>从本次处置带入维修历史
                    </button>
                    <button
                      type="button"
                      class="rounded-lg border border-indigo-200 bg-white px-3 py-2 text-xs font-bold text-indigo-700 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400"
                      :disabled="!maintenanceEditable || actionBusy"
                      @click="maintenanceDrafting ? cancelAgentRun() : runMaintenanceEventDraftAgent()"
                    >
                      <i :class="maintenanceDrafting ? 'fa-solid fa-stop mr-1' : 'fa-solid fa-wand-magic-sparkles mr-1'"></i>{{ maintenanceDrafting ? '取消提炼' : 'AI 提炼维修历史' }}
                    </button>
                  </div>
                </div>

                <!-- 已归档事件的来源信息与原始处置记录 -->
                <div v-if="maintenanceEventRow" class="mb-3 space-y-1.5 rounded-lg border border-blue-200 bg-white/80 p-3 text-[11px] text-slate-600">
                  <p class="flex flex-wrap items-center gap-x-3 font-bold text-slate-700">
                    <span><i class="fa-solid fa-file-invoice mr-1 text-blue-500"></i>来源工单：{{ maintenanceEventRow.sourceWorkOrderNo || '--' }}</span>
                    <span><i class="fa-solid fa-microchip mr-1 text-blue-500"></i>设备：{{ maintenanceEventRow.sourceDeviceName || order.device || '--' }}</span>
                    <span class="text-slate-400">归档时间：{{ maintenanceEventRow.createdAt || '--' }}</span>
                  </p>
                  <p v-if="maintenanceEventRow.sourceRecord || maintenanceEventRow.sourceFinalResult" class="leading-5 text-slate-500">
                    <b>原始处置记录：</b>{{ maintenanceEventRow.sourceFinalResult || maintenanceEventRow.sourceRecord }}
                  </p>
                </div>

                <div class="grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
                  <div class="rounded-lg border border-blue-100 bg-white/70 p-2 text-[11px] text-slate-600">
                    <b class="text-slate-700">故障部件：</b>{{ maintenance.failureComponent || '--' }}
                    <span class="mx-2 text-slate-300">|</span>
                    <b class="text-slate-700">故障模式：</b>{{ maintenance.failureMode || '--' }}
                    <span class="mx-2 text-slate-300">|</span>
                    <b class="text-slate-700">工单号：</b>{{ order.id }}
                  </div>
                  <div class="rounded-lg border border-blue-100 bg-white/70 p-2 text-[11px] text-slate-600">
                    <b class="text-slate-700">设备编号：</b>{{ order.deviceId || '--' }}
                    <span class="mx-2 text-slate-300">|</span>
                    <b class="text-slate-700">设备：</b>{{ order.device || '--' }}
                  </div>
                  <textarea
                    v-model="maintenance.rootCause"
                    class="h-14 rounded-lg border border-blue-100 bg-white p-3 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="根本原因（从处置带入，可修改）"
                    :disabled="!maintenanceEditable"
                  />
                  <textarea
                    v-model="maintenance.repairAction"
                    class="h-14 rounded-lg border border-blue-100 bg-white p-3 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="维修动作（从处置带入，可修改）"
                    :disabled="!maintenanceEditable"
                  />
                  <select
                    v-model="maintenance.rootCauseCode"
                    class="rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    :disabled="!maintenanceEditable"
                  >
                    <option value="">标准根因分类（选填）</option>
                    <option v-for="item in ROOT_CAUSE_CODES" :key="item.value" :value="item.value">{{ item.label }}</option>
                  </select>
                  <select
                    v-model="maintenance.repairActionCode"
                    class="rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    :disabled="!maintenanceEditable"
                  >
                    <option value="">标准维修动作分类（选填）</option>
                    <option v-for="item in REPAIR_ACTION_CODES" :key="item.value" :value="item.value">{{ item.label }}</option>
                  </select>
                  <label class="text-xs text-gray-500">
                    停机开始
                    <input v-model="maintenance.downtimeStartedAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" :disabled="!maintenanceEditable" />
                  </label>
                  <label class="text-xs text-gray-500">
                    设备恢复
                    <input v-model="maintenance.restoredAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" :disabled="!maintenanceEditable" />
                  </label>
                  <label class="text-xs text-gray-500">
                    维修开始
                    <input v-model="maintenance.repairStartedAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" :disabled="!maintenanceEditable" />
                  </label>
                  <label class="text-xs text-gray-500">
                    维修完成
                    <input v-model="maintenance.repairCompletedAt" type="datetime-local" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" :disabled="!maintenanceEditable" />
                  </label>
                  <label class="text-xs text-gray-500">
                    备件与耗材
                    <input v-model="maintenance.spareParts" type="text" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" placeholder="如：深沟球轴承 6205 ×1（可从处置草案带入）" :disabled="!maintenanceEditable" />
                  </label>
                  <label class="text-xs text-gray-500">
                    维修成本（元）
                    <input v-model.number="maintenance.cost" type="number" min="0" step="0.01" class="mt-1 w-full rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400" :disabled="!maintenanceEditable" />
                  </label>
                  <select
                    v-model="maintenance.effectiveness"
                    class="rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    :disabled="!maintenanceEditable"
                  >
                    <option value="RESOLVED">已解决</option>
                    <option value="PARTIAL">部分解决</option>
                    <option value="MONITORING">持续观察</option>
                    <option value="FAILED">未解决</option>
                  </select>
                  <div class="flex flex-wrap items-center gap-4 text-xs text-gray-600">
                    <label class="flex items-center gap-2">
                      <input v-model="maintenance.repeatFailure" type="checkbox" class="disabled:cursor-not-allowed" :disabled="!maintenanceEditable" />
                      属于重复故障
                    </label>
                    <label class="flex items-center gap-2">
                      <input v-model="maintenance.requiresFollowup" type="checkbox" class="disabled:cursor-not-allowed" :disabled="!maintenanceEditable" />
                      需要后续观察
                    </label>
                  </div>
                </div>

                <!-- 系统计算指标（不依赖 AI 文本） -->
                <div v-if="maintenanceMetrics" class="mt-3 grid grid-cols-2 gap-2 rounded-lg border border-slate-200 bg-white/80 p-3 text-xs sm:grid-cols-4">
                  <div>
                    <span class="flex items-center gap-1 text-[10px] font-bold text-slate-400">
                      <i class="fa-solid fa-gear text-slate-300"></i>系统计算 · MTTR
                    </span>
                    <b class="text-slate-800">{{ maintenanceMetrics.mttrMinutes != null ? `${maintenanceMetrics.mttrMinutes} 分钟` : '--' }}</b>
                  </div>
                  <div>
                    <span class="flex items-center gap-1 text-[10px] font-bold text-slate-400">
                      <i class="fa-solid fa-gear text-slate-300"></i>系统计算 · MTBF
                    </span>
                    <b class="text-slate-800">{{ maintenanceMetrics.mtbfHours != null ? `${maintenanceMetrics.mtbfHours} 小时` : '--' }}</b>
                  </div>
                  <div>
                    <span class="flex items-center gap-1 text-[10px] font-bold text-slate-400">
                      <i class="fa-solid fa-gear text-slate-300"></i>系统计算 · 停机时长
                    </span>
                    <b class="text-slate-800">{{ maintenanceMetrics.downtimeMinutes != null ? `${maintenanceMetrics.downtimeMinutes} 分钟` : '--' }}</b>
                  </div>
                  <div>
                    <span class="flex items-center gap-1 text-[10px] font-bold text-slate-400">
                      <i class="fa-solid fa-gear text-slate-300"></i>系统计算 · 重复故障率
                    </span>
                    <b class="text-slate-800">{{ maintenanceMetrics.repeatFailureRate != null ? `${maintenanceMetrics.repeatFailureRate}%` : '--' }}</b>
                  </div>
                </div>

                <div class="mt-3 flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    class="rounded-lg bg-blue-600 px-4 py-2 text-xs font-bold text-white disabled:cursor-not-allowed disabled:bg-slate-400"
                    :disabled="!maintenanceEditable || actionBusy || maintenanceSaving"
                    @click="saveMaintenanceEvent(false)"
                  >
                    <i class="fa-solid fa-box-archive mr-1.5"></i>{{ maintenanceSaving ? '保存中...' : '保存维修历史' }}
                  </button>
                  <button
                    type="button"
                    class="rounded-lg border border-blue-300 bg-white px-4 py-2 text-xs font-bold text-blue-700 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400"
                    :disabled="!maintenanceEditable || actionBusy || maintenanceSaving"
                    @click="confirmAndSubmitMaintenance"
                  >
                    <i class="fa-solid fa-paper-plane mr-1.5"></i>确认归档并提交验收
                  </button>
                  <span class="text-[10px] text-slate-400">保存维修历史不会自动提交工单；「确认归档并提交验收」才流转到待确认。</span>
                </div>
                <p class="mt-2 text-xs" :class="maintenanceEditable ? 'text-gray-500' : 'text-red-500'">{{ maintenanceHint }}</p>
              </div>
            </section>

            <!-- Tab: 备件领退 -->
            <section id="wo-tabpanel-parts" role="tabpanel" aria-labelledby="wo-tab-parts" v-show="activeTab === 'parts'" class="space-y-4 rounded-b-xl border border-t-0 border-slate-200 bg-white p-5 shadow-xs">
              <div class="flex items-center justify-between border-b border-slate-100 pb-3">
                <div>
                  <h3 class="text-xs font-bold text-slate-900">备件耗材关联与领退流水</h3>
                  <p class="text-[11px] text-slate-400">自动关联设备 BOM 清单，库存流水同步本工单</p>
                </div>
                <span class="rounded border border-teal-200 bg-teal-50 px-2.5 py-0.5 text-xs font-bold text-teal-700">
                  <i class="fa-solid fa-link mr-1 text-teal-600"></i>已绑定设备 BOM 清单
                </span>
              </div>

              <div class="grid grid-cols-1 gap-2 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs sm:grid-cols-12">
                <div class="sm:col-span-6">
                  <label class="mb-1 block font-bold text-slate-700">选择 BOM 物料</label>
                  <select v-model="inventory.partId" class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-700 outline-none" @change="loadInventoryHistory">
                    <option value="">{{ bomHint }}</option>
                    <option v-for="part in bomParts" :key="part.sparePartId" :value="part.sparePartId">
                      {{ part.partCode }} · {{ part.partName }}（现存 {{ part.stockQuantity }}）
                    </option>
                  </select>
                </div>
                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">操作类型</label>
                  <select v-model="inventory.type" class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-700 outline-none">
                    <option value="OUT">领用出库</option>
                    <option value="RETURN">退库归还</option>
                  </select>
                </div>
                <div class="sm:col-span-2">
                  <label class="mb-1 block font-bold text-slate-700">数量</label>
                  <input v-model.number="inventory.quantity" type="number" min="0.001" step="0.001" class="w-full rounded-lg border border-slate-300 px-3 py-2 text-center text-slate-700 outline-none" />
                </div>
                <div class="flex items-end sm:col-span-2">
                  <button
                    type="button"
                    class="w-full rounded-lg bg-teal-600 py-2 text-xs font-bold text-white shadow-2xs transition-colors hover:bg-teal-700 disabled:cursor-not-allowed disabled:bg-slate-400"
                    :disabled="!bomParts.length || actionBusy || formLocked"
                    @click="saveInventoryTransaction"
                  >
                    登记流水
                  </button>
                </div>
              </div>
              <p class="text-xs text-gray-500">{{ inventoryHint }}</p>

              <div class="overflow-hidden rounded-lg border border-slate-200">
                <table class="w-full text-left text-xs">
                  <thead class="border-b border-slate-200 bg-slate-50 font-bold text-slate-600">
                    <tr>
                      <th class="px-3 py-2.5">流水时间</th>
                      <th class="px-3 py-2.5">动作</th>
                      <th class="px-3 py-2.5">变动量</th>
                      <th class="px-3 py-2.5">库存变动</th>
                      <th class="px-3 py-2.5">备注</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100 text-slate-700">
                    <tr v-for="(row, index) in inventoryHistory" :key="index">
                      <td class="px-3 py-2.5 font-mono text-slate-400">{{ row.createdAt || '--' }}</td>
                      <td class="px-3 py-2.5">
                        <span class="rounded px-1.5 py-0.5 font-bold" :class="row.transactionType === 'RETURN' ? 'border border-teal-200 bg-teal-50 text-teal-700' : 'border border-rose-200 bg-rose-50 text-rose-700'">
                          {{ row.transactionType === 'RETURN' ? '退库归还' : row.transactionType === 'OUT' ? '领用出库' : row.transactionType }}
                        </span>
                      </td>
                      <td class="px-3 py-2.5 font-mono font-bold text-slate-900">{{ row.quantity }}</td>
                      <td class="px-3 py-2.5 font-mono text-slate-500">{{ row.beforeQuantity }} → {{ row.afterQuantity }}</td>
                      <td class="px-3 py-2.5 text-slate-500">{{ row.note || '--' }}</td>
                    </tr>
                    <tr v-if="!inventoryHistory.length">
                      <td colspan="5" class="px-3 py-6 text-center text-slate-400">选择 BOM 物料后可查看该备件的领退流水</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          </div>

          <!-- ===== 抽屉区：安全与许可 / 关联知识 / 工单流水（按需展开，不再常驻右侧） ===== -->

          <!-- 抽屉：LOTO 安全作业许可（完整表单） -->
          <div v-if="lotoDrawerOpen" class="wo-drawer-backdrop" @click.self="closeLotoDrawer">
            <aside class="wo-drawer-panel" role="dialog" aria-label="安全作业许可 (LOTO)">
              <header class="wo-drawer-header">
                <div class="flex items-center gap-2">
                  <i class="fa-solid fa-shield-halved text-amber-600"></i>
                  <div>
                    <h3 class="text-xs font-bold uppercase tracking-wide text-slate-900">安全作业许可 (LOTO)</h3>
                    <p class="text-[10px] text-slate-400">{{ lotoCompactStatus }} · 许可状态：{{ permitStatus }}</p>
                  </div>
                </div>
                <button type="button" class="wo-drawer-close" aria-label="关闭安全许可面板" @click="closeLotoDrawer">
                  <i class="fa-solid fa-xmark"></i>
                </button>
              </header>

              <div class="wo-drawer-body space-y-4 p-4">
                <!-- 风险未知横幅 -->
                <div v-if="riskUnknown" class="flex items-start gap-2 rounded-lg border border-amber-300 bg-amber-50 p-3 text-[11px] leading-5 text-amber-900">
                  <i class="fa-solid fa-triangle-exclamation mt-0.5 text-amber-600"></i>
                  <div>
                    <b>风险状态未知：</b>当前 SOP 尚未建立或步骤缺少风险等级，不能默认判定为无需 LOTO。
                    请先生成/建立 SOP（AI 生成的步骤含风险判断），或由管理员人工确认风险等级。
                  </div>
                </div>
                <!-- 低风险说明 -->
                <div v-else-if="!hasHighRiskSteps" class="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-[11px] font-bold text-emerald-800">
                  <i class="fa-solid fa-circle-check text-emerald-600"></i>
                  无需 LOTO，已完成风险确认
                </div>

                <div class="grid grid-cols-4 gap-1" aria-label="LOTO 许可进度">
                  <div v-for="stage in permitStages" :key="stage.label" class="space-y-1 text-center">
                    <div class="mx-auto h-1.5 w-full rounded-full" :class="stage.done ? 'bg-emerald-500' : stage.current ? 'bg-amber-500' : 'bg-slate-200'"></div>
                    <span class="block text-[9px] font-bold" :class="stage.done ? 'text-emerald-700' : stage.current ? 'text-amber-800' : 'text-slate-400'">{{ stage.label }}</span>
                  </div>
                </div>

                <div class="flex items-start gap-2 rounded-lg border bg-white/70 p-2.5 text-[11px] leading-5" :class="permitGuidanceClass">
                  <i :class="permitGuidanceIcon" class="mt-1"></i>
                  <div>
                    <b class="block">{{ permitGuidanceTitle }}</b>
                    <span>{{ permitGuidanceText }}</span>
                  </div>
                </div>

                <!-- 已提交或已生效：只读展示 -->
                <template v-if="permit && !permitEditable">
                  <div class="space-y-2 text-xs font-medium text-amber-950">
                    <div class="flex items-center justify-between">
                      <span>许可证编号：</span>
                      <b class="font-mono text-slate-800">{{ permit.permit_no || permit.permitNo || '--' }}</b>
                    </div>
                    <div class="flex items-center justify-between">
                      <span>隔离点 / 开关编号：</span>
                      <b class="font-mono text-slate-800">{{ permitForm.isolationPoint || '--' }}</b>
                    </div>
                    <div class="flex items-center justify-between">
                      <span>挂牌锁具号：</span>
                      <b class="font-mono text-slate-800">{{ permitForm.lockTagNo || '--' }}</b>
                    </div>
                    <div class="flex items-center justify-between">
                      <span>现场操作人：</span>
                      <span class="text-slate-800">{{ permitForm.operatorSignature || '--' }}</span>
                    </div>
                    <div v-if="permit.reviewerName || permit.reviewer_signature" class="flex items-center justify-between">
                      <span>许可复核人：</span>
                      <span class="text-slate-800">{{ permit.reviewerName || permit.reviewer_signature }}</span>
                    </div>
                    <div class="space-y-1 pt-1 text-[11px] text-amber-900">
                      <label class="flex items-center gap-2"><input type="checkbox" class="h-3.5 w-3.5 rounded text-amber-600" :checked="permitForm.energyIsolated" disabled />设备已停机断电并实施能量隔离</label>
                      <label class="flex items-center gap-2"><input type="checkbox" class="h-3.5 w-3.5 rounded text-amber-600" :checked="permitForm.lockoutTagout" disabled />挂牌上锁 (LOTO) 经现场确认</label>
                      <label class="flex items-center gap-2"><input type="checkbox" class="h-3.5 w-3.5 rounded text-amber-600" :checked="permitForm.zeroEnergyVerified" disabled />已验电、泄压并验证零能量</label>
                      <label class="flex items-center gap-2"><input type="checkbox" class="h-3.5 w-3.5 rounded text-amber-600" :checked="permitForm.ppeConfirmed" disabled />PPE 与现场防护符合要求</label>
                    </div>
                  </div>
                  <template v-if="permitStatusRaw === 'APPROVED'">
                  </template>
                </template>

                <!-- 未创建、草稿或被驳回：可编辑并重新提交 -->
                <template v-else>
                  <p v-if="permitStatusRaw === 'REJECTED'" class="rounded-lg border border-red-200 bg-red-50 p-2.5 text-[11px] leading-5 text-red-700">
                    <b>驳回原因：</b>{{ permitRejectReason }}。请完成整改后重新提交复核。
                  </p>
                  <div class="space-y-2 text-xs">
                    <label class="flex items-center gap-2 p-1 hover:bg-amber-100/50">
                      <input v-model="permitForm.energyIsolated" type="checkbox" class="h-4 w-4 rounded text-amber-600" />
                      <span>设备已停机断电并实施能量隔离</span>
                    </label>
                    <label class="flex items-center gap-2 p-1 hover:bg-amber-100/50">
                      <input v-model="permitForm.lockoutTagout" type="checkbox" class="h-4 w-4 rounded text-amber-600" />
                      <span>挂牌上锁 (LOTO) 经现场确认</span>
                    </label>
                    <label class="flex items-center gap-2 p-1 hover:bg-amber-100/50">
                      <input v-model="permitForm.zeroEnergyVerified" type="checkbox" class="h-4 w-4 rounded text-amber-600" />
                      <span>已验电、泄压并验证零能量</span>
                    </label>
                    <label class="flex items-center gap-2 p-1 hover:bg-amber-100/50">
                      <input v-model="permitForm.ppeConfirmed" type="checkbox" class="h-4 w-4 rounded text-amber-600" />
                      <span>PPE 与现场防护符合要求</span>
                    </label>
                  </div>
                  <input v-model="permitForm.isolationPoint" type="text" placeholder="能源隔离点/开关编号" class="w-full rounded border border-amber-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none" />
                  <input v-model="permitForm.lockTagNo" type="text" placeholder="挂牌或锁具编号" class="w-full rounded border border-amber-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none" />
                  <input v-model="permitForm.operatorSignature" type="text" placeholder="操作人签名" class="w-full rounded border border-amber-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none" />
                  <input v-model="permitForm.evidence" type="text" placeholder="现场照片 URL 或证据说明（可来自影像凭证页签上传）" class="w-full rounded border border-amber-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none" />
                </template>
              </div>
              <footer v-if="permit && !permitEditable && permitStatusRaw === 'APPROVED'" class="wo-loto-footer">
                <label class="flex cursor-pointer items-start gap-2 rounded-lg border border-amber-200 bg-amber-50/70 p-2.5 text-[11px] leading-5 text-amber-950">
                  <input v-model="permitCloseConfirmed" type="checkbox" class="mt-0.5 h-4 w-4 rounded text-amber-600" />
                  <span>我已确认高风险作业结束、工具和人员已撤离、设备恢复至可交付的安全状态。</span>
                </label>
                <button
                  type="button"
                  class="w-full rounded-lg border border-amber-300 bg-white py-2.5 text-xs font-bold text-amber-800 shadow-2xs transition-colors hover:bg-amber-100 disabled:cursor-not-allowed disabled:opacity-50"
                  :disabled="actionBusy || !permitCloseConfirmed"
                  @click="closePermit"
                >
                  <i class="fa-solid fa-lock-open mr-1"></i>确认现场完工并关闭许可
                </button>
                <p class="wo-loto-footer-hint">{{ permitHint }}</p>
              </footer>
              <footer v-else-if="!permit || permitEditable" class="wo-loto-footer">
                <button
                  type="button"
                  class="w-full rounded bg-amber-600 py-2.5 text-xs font-bold text-white transition-colors hover:bg-amber-700 disabled:cursor-not-allowed disabled:bg-slate-300"
                  :disabled="actionBusy"
                  @click="submitPermit"
                >
                  {{ permitSubmitLabel }}
                </button>
                <p class="wo-loto-footer-hint">{{ permitHint }}</p>
              </footer>
              <p v-else class="wo-loto-footer-hint px-4 pb-3">{{ permitHint }}</p>
            </aside>
          </div>

          <!-- 抽屉：关联知识 / 图纸 / 历史案例 -->
          <div v-if="knowledgeDrawerOpen" class="wo-drawer-backdrop" @click.self="knowledgeDrawerOpen = false">
            <aside class="wo-drawer-panel" role="dialog" aria-label="关联知识、图纸与历史案例">
              <header class="wo-drawer-header">
                <div class="flex items-center gap-2">
                  <i class="fa-solid fa-book-bookmark text-blue-600"></i>
                  <div>
                    <h3 class="text-xs font-bold text-slate-900">关联知识、图纸与历史案例</h3>
                    <p class="text-[10px] text-slate-400">{{ knowledgeSummaryText }}</p>
                  </div>
                </div>
                <button type="button" class="wo-drawer-close" aria-label="关闭知识面板" @click="knowledgeDrawerOpen = false">
                  <i class="fa-solid fa-xmark"></i>
                </button>
              </header>

              <div class="wo-drawer-body space-y-3 p-4">
                <!-- 类型统计 -->
                <div class="flex flex-wrap gap-2 text-[10px] font-bold">
                  <span v-for="type in KNOWLEDGE_SOURCE_TYPES" :key="type" class="rounded-full border px-2 py-0.5" :class="knowledgeTypeClass(type)">
                    {{ type }} {{ knowledgeTypeCount(type) }}
                  </span>
                </div>

                <div class="space-y-2 text-xs">
                  <a
                    v-for="item in (knowledgeShowAll ? knowledgeLinks : knowledgeLinks.slice(0, 3))"
                    :key="item.id"
                    class="group flex cursor-pointer items-start gap-2.5 rounded-lg border border-slate-200 bg-slate-50/70 p-2.5 transition-all hover:border-blue-300 hover:bg-blue-50/40"
                    @click="router.push(`/user/knowledge-detail?id=${encodeURIComponent(item.id)}`)"
                  >
                    <div class="flex h-7 w-7 shrink-0 items-center justify-center rounded bg-red-100 text-xs font-bold text-red-600">
                      <i class="fa-solid fa-file-pdf"></i>
                    </div>
                    <div class="min-w-0 flex-1">
                      <div class="flex items-center gap-1.5">
                        <span class="truncate font-bold text-slate-800 group-hover:text-blue-600">{{ item.title }}</span>
                        <span class="shrink-0 rounded px-1.5 py-0.5 text-[10px] font-bold" :class="knowledgeTypeClass(knowledgeSourceType(item))">{{ knowledgeSourceType(item) }}</span>
                        <span v-if="item.score" class="shrink-0 rounded bg-emerald-100 px-1.5 py-0.5 text-[10px] font-bold text-emerald-700">相关度 {{ Math.round(item.score * 100) }}%</span>
                      </div>
                      <div class="mt-0.5 text-[10px] text-slate-400">
                        {{ item.device || item.type || '知识文档' }}<template v-if="item.pageNo"> · 第 {{ item.pageNo }} 页</template>
                      </div>
                      <p v-if="item.desc" class="wo-line-clamp mt-1 text-[11px] leading-4 text-slate-500">{{ item.desc }}</p>
                      <div v-if="item.matched?.length" class="mt-1 flex flex-wrap gap-1">
                        <span v-for="keyword in item.matched" :key="keyword" class="rounded bg-blue-50 px-1.5 py-0.5 text-[10px] text-blue-600">命中「{{ keyword }}」</span>
                      </div>
                    </div>
                  </a>
                  <p v-if="!knowledgeLinks.length" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-gray-400">未检索到与本工单故障描述相关的已审核知识</p>
                  <button
                    v-else-if="!knowledgeShowAll && knowledgeLinks.length > 3"
                    type="button"
                    class="w-full rounded-lg border border-blue-200 bg-blue-50 py-2 text-xs font-bold text-blue-700 transition-colors hover:bg-blue-100"
                    @click="knowledgeShowAll = true"
                  >
                    <i class="fa-solid fa-angles-down mr-1"></i>查看全部 {{ knowledgeLinks.length }} 条来源
                  </button>
                </div>
              </div>
            </aside>
          </div>

          <!-- 抽屉：工单处置全景流水 -->
          <div v-if="timelineDrawerOpen" class="wo-drawer-backdrop" @click.self="timelineDrawerOpen = false">
            <aside class="wo-drawer-panel" role="dialog" aria-label="工单处置全景流水">
              <header class="wo-drawer-header">
                <div class="flex items-center gap-2">
                  <i class="fa-solid fa-timeline text-blue-600"></i>
                  <div>
                    <h3 class="text-xs font-bold text-slate-900">工单处置全景流水</h3>
                    <p class="text-[10px] text-slate-400">{{ lifecycleSummary }} · 工单 / LOTO / SOP 三线分明</p>
                  </div>
                </div>
                <button type="button" class="wo-drawer-close" aria-label="关闭流水面板" @click="timelineDrawerOpen = false">
                  <i class="fa-solid fa-xmark"></i>
                </button>
              </header>

              <div class="wo-drawer-body space-y-5 p-4">
                <!-- 工单生命周期 -->
                <section>
                  <h4 class="mb-2 flex items-center gap-1.5 text-xs font-bold text-slate-800">
                    <i class="fa-solid fa-clipboard-list text-blue-600"></i>工单生命周期
                  </h4>
                  <div class="relative space-y-4 pl-3 text-xs before:absolute before:bottom-3 before:left-4 before:top-2 before:w-0.5 before:bg-slate-200">
                    <div v-for="(node, index) in flowNodes" :key="index" class="relative flex items-start gap-3">
                      <span class="mt-0.5 h-3 w-3 shrink-0 rounded-full ring-4" :class="node.dotClass"></span>
                      <div>
                        <b class="block" :class="node.titleClass">{{ node.title }}</b>
                        <span class="text-[10px]" :class="node.subClass">{{ node.sub }}</span>
                      </div>
                    </div>
                  </div>
                </section>

                <!-- 派工 / 接单记录 -->
                <section v-if="assignmentHistory.length">
                  <h4 class="mb-2 flex items-center gap-1.5 text-xs font-bold text-slate-800">
                    <i class="fa-solid fa-user-check text-blue-500"></i>派工 / 接单记录
                  </h4>
                  <div class="space-y-1.5">
                    <p v-for="(row, index) in assignmentHistory" :key="index" class="flex flex-wrap items-center gap-x-2 text-[11px] text-slate-500">
                      <span class="font-mono text-slate-400">{{ row.createdAt || row.time || '--' }}</span>
                      <b class="text-slate-600">{{ row.operatorName || row.operator || row.assignee || '系统' }}</b>
                      <span>{{ row.action || row.operation || '派工' }}</span>
                      <template v-if="row.detail || row.comment"><span class="truncate text-slate-400">（{{ row.detail || row.comment }}）</span></template>
                    </p>
                  </div>
                </section>

                <!-- LOTO 许可阶段 -->
                <section>
                  <h4 class="mb-2 flex items-center gap-1.5 text-xs font-bold text-slate-800">
                    <i class="fa-solid fa-shield-halved text-amber-600"></i>LOTO 安全许可阶段
                    <span class="rounded-full px-2 py-0.5 text-[10px]" :class="permitStatusClass">{{ permitStatus }}</span>
                  </h4>
                  <div class="grid grid-cols-4 gap-1" aria-label="LOTO 许可进度">
                    <div v-for="stage in permitStages" :key="stage.label" class="space-y-1 text-center">
                      <div class="mx-auto h-1.5 w-full rounded-full" :class="stage.done ? 'bg-emerald-500' : stage.current ? 'bg-amber-500' : 'bg-slate-200'"></div>
                      <span class="block text-[9px] font-bold" :class="stage.done ? 'text-emerald-700' : stage.current ? 'text-amber-800' : 'text-slate-400'">{{ stage.label }}</span>
                    </div>
                  </div>
                </section>

                <!-- SOP 执行进度 -->
                <section>
                  <h4 class="mb-2 flex items-center gap-1.5 text-xs font-bold text-slate-800">
                    <i class="fa-solid fa-list-check text-blue-600"></i>SOP 作业执行进度
                    <span class="rounded-full border border-blue-200 bg-blue-50 px-2 py-0.5 text-[10px] font-bold text-blue-700">必填 {{ sopRequiredCompleted }}/{{ sopRequiredTotal }}</span>
                  </h4>
                  <div v-if="sopSteps.length" class="space-y-1.5">
                    <div v-for="(step, index) in sopSteps" :key="step.id || index" class="flex items-center gap-2 text-[11px] text-slate-600">
                      <i :class="step.completed ? 'fa-solid fa-circle-check text-emerald-500' : 'fa-regular fa-circle text-slate-300'"></i>
                      <span class="truncate">{{ step.title || `步骤 ${index + 1}` }}</span>
                      <span v-if="isHighRiskSopStep(step)" class="ml-auto shrink-0 rounded bg-rose-100 px-1.5 py-0.5 text-[9px] font-bold text-rose-700">需要 LOTO</span>
                      <span v-else-if="step.required" class="ml-auto shrink-0 rounded bg-blue-50 px-1.5 py-0.5 text-[9px] font-bold text-blue-600">必填</span>
                    </div>
                  </div>
                  <p v-else class="text-[11px] text-slate-400">尚未建立 SOP 步骤。</p>
                </section>
              </div>
            </aside>
          </div>
        </div>
      </template>

      <!-- 加载中 -->
      <div v-else class="flex flex-col items-center justify-center p-20 text-sm text-gray-400">
        <i class="fa-solid fa-circle-notch mb-3 fa-spin text-2xl text-blue-500"></i>
        <p>正在加载工单...</p>
      </div>
    </main>

    <!-- 照片预览灯箱 -->
    <Teleport to="body">
      <div v-if="previewUrl" class="fixed inset-0 z-[60] flex items-center justify-center bg-slate-950/85 p-4" @click.self="previewUrl = ''">
        <div class="relative flex max-h-[90vh] max-w-4xl flex-col items-center">
          <img :src="previewUrl" class="max-h-[75vh] w-auto rounded-lg border border-white/20 object-contain shadow-2xl" alt="现场证据预览" :style="{ transform: `rotate(${previewRotate}deg)` }" />
          <div class="mt-3 flex w-full items-center justify-between px-2 text-xs text-white">
            <span class="font-bold">现场证据预览</span>
            <div class="flex items-center gap-3">
              <button type="button" class="hover:text-blue-300" @click="previewRotate = (previewRotate + 90) % 360"><i class="fa-solid fa-rotate-right mr-1"></i>旋转</button>
              <button type="button" class="rounded-full bg-white/20 px-3 py-1 hover:bg-white/30" @click="previewUrl = ''"><i class="fa-solid fa-xmark mr-1"></i>关闭 (ESC)</button>
            </div>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import UserTopbar from '@/components/user/UserTopbar.vue'
import { api } from '@/api/modules'
import { normalizeWorkOrderDisplayRow, type WorkOrderDisplayRow, isHighRiskSopStep, sopStepRiskHint } from '@/services/workOrderStatus'
import {
  AGENT_EVENT_APPLIED,
  AGENT_EVENT_DRAFT_READY,
  AGENT_EVENT_FAILED,
  AGENT_EVENT_PROGRESS,
  AGENT_EVENT_STARTED,
  agentPendingDraftKey,
  dispatchAgentEvent,
  isTrustedAgentMessage,
  parseAgentEventData,
  postAgentEventToParent
} from '@/services/agentEvents'
import { requestConfirm, requestPrompt } from '@/services/confirmDialog'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

type OrderRow = WorkOrderDisplayRow
type DataRow = Record<string, any>

function normalizeOrder(row: DataRow): OrderRow {
  return normalizeWorkOrderDisplayRow(row)
}

const route = useRoute()
const router = useRouter()
const isEmbedded = window.self !== window.top
const orderId = computed(() => String(route.query.id || ''))
/** 工作台 Chat 会话透传：详情页 Agent 与 Chat 共用同一 conversationId，形成统一审计链路。 */
const embedConversationId = computed(() => String(route.query.conversationId || ''))

const loading = ref(false)
const loadError = ref('')
const order = ref<OrderRow>({} as OrderRow)
const actionBusy = ref(false)
const assignmentHint = ref('')
const assignmentHistory = ref<DataRow[]>([])

const assignmentHintTone = computed(() => {
  const hint = assignmentHint.value
  if (/失败|错误|不支持|识别失败/.test(hint)) return 'border-red-200 bg-red-50 text-red-700'
  if (/成功|已接单|已暂停|已恢复|已写入/.test(hint)) return 'border-emerald-200 bg-emerald-50 text-emerald-700'
  return 'border-blue-200 bg-blue-50 text-blue-700'
})

function unwrap(value: unknown): unknown {
  return value && typeof value === 'object' && 'data' in (value as object) ? (value as { data: unknown }).data : value
}

function rowsOf(value: unknown): DataRow[] {
  const data = unwrap(value)
  return Array.isArray(data) ? (data as DataRow[]) : []
}

function text(value: unknown, fallback = '') {
  return value === undefined || value === null || String(value).trim() === '' ? fallback : String(value)
}

const statusClassMap: Record<string, string> = {
  待分派: 'border-gray-200 bg-gray-50 text-gray-600',
  待接单: 'border-cyan-200 bg-cyan-50 text-cyan-700',
  待处理: 'border-orange-200 bg-orange-50 text-orange-600',
  处理中: 'border-blue-200 bg-blue-50 text-blue-600',
  已暂停: 'border-orange-200 bg-orange-50 text-orange-700',
  等待备件: 'border-orange-200 bg-orange-50 text-orange-700',
  待确认: 'border-purple-200 bg-purple-50 text-purple-600',
  已完成: 'border-green-200 bg-green-50 text-green-600',
  已关闭: 'border-green-200 bg-green-50 text-green-600'
}

function statusClass(status: string) {
  return statusClassMap[status] || 'border-gray-200 bg-gray-50 text-gray-600'
}

const faultTags = computed(() =>
  text(order.value?.fault, '')
    .split(/[，。、；;]/)
    .map((item) => item.trim())
    .filter(Boolean)
    .slice(0, 6)
)

// ---------- 加载数据 ----------
async function loadDetail() {
  try {
    const data = unwrap(await api.getWorkOrderDetail(orderId.value))
    order.value = normalizeOrder((data as DataRow) || {})
  } catch (error) {
    loadError.value = (error as Error)?.message || '工单加载失败，请稍后重试。'
  }
}

async function loadAssignmentHistory() {
  try {
    assignmentHistory.value = rowsOf(await api.getAssignmentHistory(orderId.value))
  } catch {
    assignmentHistory.value = []
  }
}

async function loadKnowledgeLinks() {
  const current = order.value
  const faultText = [current?.fault, current?.device, current?.type].filter(Boolean).join(' ')
  knowledgeLinks.value = []
  if (!faultText.trim()) return
  const keywords = faultText
    .split(/[，。、；;,\s]+/)
    .map((keyword) => keyword.trim())
    .filter((keyword) => keyword.length > 1)
    .slice(0, 6)
  const pool: DataRow[] = []
  const seen = new Set<string>()
  const collect = (rows: DataRow[]) => {
    for (const row of rows) {
      const id = String(row.id ?? row.documentId ?? row.title)
      if (!seen.has(id)) {
        seen.add(id)
        pool.push(row)
      }
    }
  }
  try {
    collect(rowsOf(await api.listKnowledge({ reviewStatus: 'APPROVED', keyword: keywords[0] || '' })))
    if (pool.length < 3 && keywords[1]) {
      collect(rowsOf(await api.listKnowledge({ reviewStatus: 'APPROVED', keyword: keywords[1] })))
    }
  } catch {
    // 关键词检索失败时降级为全量匹配
  }
  if (!pool.length) {
    try {
      collect(rowsOf(await api.listKnowledge({ reviewStatus: 'APPROVED' })))
    } catch {
      // 知识服务不可用时不阻塞主流程
    }
  }
  const scored = pool
    .map((item) => {
      const haystack = `${item.title || ''}${item.device || ''}${item.type || ''}${item.summary || item.desc || item.content || ''}`
      const matched = keywords.filter((keyword) => haystack.includes(keyword))
      const score = keywords.length ? matched.length / keywords.length : 0
      return {
        id: String(item.id ?? item.documentId ?? item.title),
        title: text(item.title, '未命名知识条目'),
        device: text(item.device ?? item.deviceModel ?? item.source, ''),
        type: text(item.type ?? item.category ?? '知识文档'),
        pageNo: item.pageNo ?? item.pageNumber,
        score,
        desc: text(item.summary ?? item.desc ?? item.snippet ?? '', ''),
        matched
      }
    })
    .filter((item) => item.score > 0)
    .sort((a, b) => b.score - a.score)
  knowledgeLinks.value = scored.slice(0, 5)
}

async function loadAll() {
  if (!orderId.value) {
    loadError.value = '缺少工单 ID，请从任务中心进入工单详情。'
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    await loadDetail()
    if (!order.value.id) {
      loadError.value = '工单不存在或已被删除，请返回任务中心重新选择工单。'
      return
    }
    const results = await Promise.allSettled([
      loadAudit(),
      loadPermit(),
      loadAssignmentHistory(),
      loadKnowledgeLinks(),
      loadSopTemplate(),
      loadWorkOrderSpareParts(),
      loadReliabilityMetrics()
    ])
    const failed = results.filter((result) => result.status === 'rejected')
    if (failed.length) {
      console.warn('工单详情部分辅助数据加载失败：', failed.map((result) => (result.reason as Error)?.message))
    }
    updateMaintenanceForm()
    updateDisposalForm()
    syncPhotoWall()
    maybeAutoOpenLoto()
  } catch (error) {
    order.value = {} as OrderRow
    loadError.value = (error as Error)?.message || '工单详情加载失败，请检查网络后重试。'
  } finally {
    loading.value = false
  }
}

/**
 * LOTO 面板自动展开条件（非强制场景优化）：
 * - 仅 SOP 存在"显式标记高风险"步骤时才自动展开；
 * - 风险未知（步骤缺 risk 字段）只显示 SOP 页签内横幅，不再弹抽屉；
 * - 用户手动关闭过（lotoUserDismissed 持久化到 localStorage）则本次及后续进入不再自动弹。
 */
function maybeAutoOpenLoto() {
  const orderKey = orderId.value
  lotoUserDismissed.value = orderKey ? localStorage.getItem(`aifix.wo-loto-dismissed.${orderKey}`) === '1' : false
  if (lotoUserDismissed.value) return
  if (sopSteps.value.some((step) => isHighRiskSopStep(step))) {
    lotoDrawerOpen.value = true
  }
}

const lotoUserDismissed = ref(false)

const { refreshNow } = useAutoRefresh(loadAll)

function goToTaskCenter() {
  if (parent && parent !== window) {
    parent.postMessage({ type: 'aifix:open-workbench-route', route: '任务中心.html#orders' }, '*')
    return
  }
  router.push('/user/tasks')
}

// ---------- 状态驱劀UI ----------
const formLocked = computed(() => ['待确认', '已关闭', '已完成'].includes(order.value?.status || ''))

const statusBanner = computed(() => {
  const status = order.value?.status
  if (status === '已暂停' || status === '等待备件') {
    return {
      show: true,
      className: 'border-amber-200 bg-amber-50 text-amber-900',
      icon: 'fa-solid fa-circle-pause text-amber-600',
      text: '<strong>当前工单已挂起：</strong> 处于等待备件或停机窗口状态，如需继续作业请点击「恢复工单处理」。',
      hint: '操作已锁定',
    }
  }
  if (status === '待确认') {
    return {
      show: true,
      className: 'border-purple-200 bg-purple-50 text-purple-900',
      icon: 'fa-solid fa-lock text-purple-600',
      text: '<strong>现场处置结果已提交：</strong> 表单与数据已归档锁定，管理员可在工单监管端复核通过并闭环。如需补充可点击「撤回修改」。',
      hint: '表单已锁定',
    }
  }
  return { show: false, className: '', icon: '', text: '', hint: '' }
})

const pauseEnabled = computed(() => ['处理中', '已暂停'].includes(order.value?.status || ''))

const pauseButtonClass = computed(() => {
  const status = order.value?.status
  if (status === '已暂停') return 'border-emerald-300 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
  if (status === '处理中') return 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
  return 'cursor-not-allowed border-slate-200 bg-slate-100 text-slate-400'
})

const pauseButtonIcon = computed(() => {
  if (order.value?.status === '已暂停') return 'fa-solid fa-play text-emerald-600'
  if (order.value?.status === '处理中') return 'fa-solid fa-pause text-amber-500'
  return 'fa-solid fa-ban text-slate-400'
})

const pauseButtonLabel = computed(() => {
  const status = order.value?.status
  if (status === '已暂停') return '恢复工单处理'
  if (status === '处理中') return '挂起 / 待料'
  if (status === '待确认') return '不可挂起'
  return '挂起 / 待料'
})

const primaryEnabled = computed(() => {
  const status = order.value?.status
  return ['待接单', '待处理', '处理中'].includes(status || '')
})

const primaryButtonClass = computed(() => {
  const status = order.value?.status
  if (status === '待接单' || status === '待处理') return 'bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white'
  if (status === '处理中') return 'bg-emerald-600 hover:bg-emerald-700 active:bg-emerald-800 text-white'
  if (status === '待确认') return 'cursor-not-allowed border border-purple-200 bg-purple-100 text-purple-700'
  return 'cursor-not-allowed bg-slate-200 text-slate-400'
})

const primaryButtonIcon = computed(() => {
  const status = order.value?.status
  if (status === '待接单') return 'fa-solid fa-hand-pointer'
  if (status === '待处理') return 'fa-solid fa-play'
  if (status === '待确认') return 'fa-solid fa-user-shield text-purple-600'
  return 'fa-solid fa-circle-check'
})

const primaryButtonLabel = computed(() => {
  const status = order.value?.status
  if (status === '待接单') return '接单'
  if (status === '待处理') return '开始现场处理'
  if (status === '处理中') return '提交现场处置并申请验收'
  if (status === '待确认') return '等待设备管理员闭环验收'
  if (status === '已暂停' || status === '等待备件') return '工单挂起中（不可提交）'
  return '工单已闭环归档'
})

async function primaryAction() {
  const status = order.value?.status
  if (status === '待接单') await acceptOrder()
  else if (status === '待处理') await updateStatus('处理中')
  else if (status === '处理中') await submitProcessingResult()
}

async function togglePauseResume() {
  const status = order.value?.status
  if (status === '已暂停') await resumeOrder()
  else if (status === '处理中') await pauseOrder()
  else ElMessage.warning('当前状态已锁定，无法执行挂起操作！')
}

async function withdrawToProcessing() {
  if (order.value?.status !== '待确认') return
  if (actionBusy.value) return
  actionBusy.value = true
  try {
    // 撤回必须走通用更新接口（状态：待确认→处理中）；不能复用 acceptWorkOrder，
    // 它按"接单"语义执行：工单已接单时只会 repairAcceptedOrderState 而不改状态。
    await api.updateWorkOrder(orderId.value, { status: '处理中' } as never)
    await loadAll()
    notifyWorkOrderUpdated()
    ElMessage.success('已撤回至处理中状态，可继续补充实测数据与照片。')
  } catch (error) {
    ElMessage.error((error as Error)?.message || '撤回失败')
  } finally {
    actionBusy.value = false
  }
}

// ---------- 状态流轀----------
async function updateStatus(nextStatus: string, extraPayload: DataRow = {}) {
  const targetId = orderId.value
  try {
    const response = nextStatus === '已关闭'
      ? await api.closeWorkOrder(targetId, extraPayload)
      : nextStatus === '处理中'
        ? await api.acceptWorkOrder(targetId)
        : await api.updateWorkOrder(targetId, { status: nextStatus, ...extraPayload } as never)
    const serverOrder = normalizeOrder(((unwrap(response) as DataRow) || {}) as DataRow)
    if (order.value) {
      order.value = { ...order.value, ...serverOrder }
    }
    notifyWorkOrderUpdated()
    return true
  } catch (error) {
    ElMessage.error((error as Error)?.message || '状态更新失败')
    return false
  }
}

/** 工单已更新：嵌入态通知父窗口（工作台摘要/详情标签页刷新），顶层窗口走 CustomEvent。 */
function notifyWorkOrderUpdated() {
  const payload = {
    type: 'aifix:work-order-updated',
    workOrderId: orderId.value,
    workOrderNo: String(order.value?.code || orderId.value || ''),
    updatedAt: Date.now()
  }
  if (isEmbedded) {
    parent?.postMessage?.(payload, '*')
  } else {
    window.dispatchEvent(new CustomEvent('aifix:work-order-updated', { detail: payload }))
  }
}

async function acceptOrder() {
  if (actionBusy.value) return
  actionBusy.value = true
  assignmentHint.value = '正在接单并同步工单状态...'
  try {
    await api.acceptWorkOrder(orderId.value)
    assignmentHint.value = '接单成功，工单已进入处理中。'
    await loadAll()
  } catch (error) {
    assignmentHint.value = (error as Error)?.message || '接单失败'
  } finally {
    actionBusy.value = false
  }
}

async function pauseOrder() {
  const reason = await requestPrompt('请输入暂停原因，例如等待备件、等待停机窗口：', '', {
    title: '暂停工单',
    inputLabel: '暂停原因',
    placeholder: '例如：等待备件、等待停机窗口',
    hint: '暂停原因会写入工单流转记录，恢复处理时仍可继续使用当前工单。',
  })
  if (!reason) return
  if (actionBusy.value) return
  actionBusy.value = true
  assignmentHint.value = '正在保存暂停状态...'
  try {
    await api.pauseWorkOrder(orderId.value, reason)
    await loadAll()
    assignmentHint.value = '工单已暂停。'
  } catch (error) {
    assignmentHint.value = (error as Error)?.message || '暂停失败'
  } finally {
    actionBusy.value = false
  }
}

async function resumeOrder() {
  if (actionBusy.value) return
  actionBusy.value = true
  assignmentHint.value = '正在恢复工单状态...'
  try {
    await api.resumeWorkOrder(orderId.value)
    await loadAll()
    assignmentHint.value = '工单已恢复处理。'
  } catch (error) {
    assignmentHint.value = (error as Error)?.message || '恢复失败'
  } finally {
    actionBusy.value = false
  }
}

// ---------- 完工检查清单（提交验收前门禁） ----------
function completionChecklist() {
  const blocking: string[] = []
  const warnings: string[] = []
  if (!disposal.report.trim()) blocking.push('尚未填写「实际处置与复测结果」')
  if (!sopSteps.value.length) blocking.push('尚未建立 SOP 作业步骤')
  blocking.push(...sopCompletionIssues())
  if (sopSteps.value.some((step) => isHighRiskSopStep(step)) && permitStatusRaw.value !== 'CLOSED') {
    blocking.push(`本工单含高风险步骤，LOTO 必须完成复核、现场作业并关闭许可后才能提交（当前：${permitStatus.value}）`)
  }
  if (!photoWall.value.length) warnings.push('尚未上传现场凭证照片（建议补充）')
  if (bomParts.value.length && !inventoryHistory.value.length) warnings.push('设备已配置物料清单，但本工单尚未登记备件领退流水')
  return { blocking, warnings }
}

async function submitProcessingResult() {
  if (actionBusy.value) return
  const { blocking, warnings } = completionChecklist()
  if (blocking.length) {
    await requestConfirm('工单存在以下未完成项，暂不能提交验收：', {
      title: '完工检查未通过',
      hint: blocking.join('；'),
      confirmLabel: '我知道了',
      cancelLabel: '返回修改',
      tone: 'warning'
    })
    return
  }
  if (warnings.length) {
    const proceed = await requestConfirm('以下项目尚未完善，确定仍要提交验收吗？', {
      title: '完工检查提醒',
      hint: warnings.join('；'),
      confirmLabel: '仍要提交',
      cancelLabel: '返回补充',
      tone: 'primary'
    })
    if (!proceed) return
  }
  actionBusy.value = true
  try {
    const process = disposal.report.trim()
    const updated = await updateStatus('待确认', { record: process, finalResult: process })
    if (updated) {
      auditHint.value = '处理结果已提交，管理员端工单监管将同步显示为待确认。'
      ElMessage.success('已提交现场处置结果并申请验收。')
    }
  } finally {
    actionBusy.value = false
  }
}

// ---------- 处置全景流水 ----------
const flowNodes = computed(() => {
  const current = order.value
  if (!current) return []
  const status = current.status
  const step = status === '待分派' || status === '待接单' ? 1 : status === '待处理' ? 2 : status === '待确认' ? 4 : status === '已关闭' ? 5 : 3
  const isDone = (threshold: number) => step > threshold || (step === threshold && status !== '待确认' && status !== '已暂停' && status !== '等待备件' && status !== '处理中')
  const currentDoing = step === 3 || status === '待确认'
  return [
    {
      title: '工单创建与智能派单',
      sub: `${current.submittedAt || '--'} · 系统自动派发`,
      dotClass: 'bg-blue-600 ring-blue-100',
      titleClass: 'text-slate-800',
      subClass: 'text-slate-400'
    },
    {
      title: '现场接单与安全许可确认',
      sub: current.acceptedAt ? `${current.acceptedAt} · 现场人员已接单` : '等待接单',
      dotClass: current.acceptedAt || isDone(2) ? 'bg-blue-600 ring-blue-100' : 'bg-slate-300 ring-slate-100',
      titleClass: current.acceptedAt || isDone(2) ? 'text-slate-800' : 'text-slate-400',
      subClass: 'text-slate-400'
    },
    {
      title: currentDoing ? '现场作业处置与复测(当前)' : '现场作业处置与复测',
      sub: currentDoing ? `执行中 · 耗时 ${current.hours == null ? '--' : `${current.hours}h`}` : current.acceptedAt ? '已完成并提交' : '待开始',
      dotClass: currentDoing ? 'bg-amber-500 ring-amber-100 animate-pulse' : status === '待确认' || status === '已关闭' ? 'bg-emerald-600 ring-emerald-100' : 'bg-slate-300 ring-slate-100',
      titleClass: currentDoing ? 'text-blue-700 font-bold' : status === '待确认' || status === '已关闭' ? 'text-slate-800' : 'text-slate-400',
      subClass: currentDoing ? 'text-amber-600 font-medium' : 'text-slate-400'
    },
    {
      title: status === '已关闭' ? '管理员确认与闭环归档' : '管理员确认与闭环归档',
      sub: status === '待确认' ? '等待管理员核验' : status === '已关闭' ? `${current.submittedAt} · 已归档` : '待提交现场处置结果',
      dotClass: status === '待确认' ? 'bg-purple-600 ring-purple-100 animate-pulse' : status === '已关闭' ? 'bg-emerald-600 ring-emerald-100' : 'bg-slate-300 ring-slate-100',
      titleClass: status === '待确认' ? 'text-purple-700 font-bold' : status === '已关闭' ? 'text-slate-800' : 'text-slate-400',
      subClass: status === '待确认' ? 'text-purple-600 font-medium' : 'text-slate-400'
    }
  ]
})

const flowStepIndicator = computed(() => {
  const status = order.value?.status || ''
  const map: Record<string, string> = {
    待分派: 'STEP 1/4',
    待接单: 'STEP 1/4',
    待处理: 'STEP 2/4',
    处理中: 'STEP 3/4',
    已暂停: 'STEP 3/4',
    等待备件: 'STEP 3/4',
    待确认: 'STEP 4/4',
    已完成: 'STEP 4/4',
    已关闭: 'DONE'
  }
  return map[status] || 'STEP 3/4'
})

// ---------- Tabs ----------
const activeTab = ref('sop')
const tabs = [
  { key: 'sop', label: 'SOP 作业规程', icon: 'fa-solid fa-list-check text-sm' },
  { key: 'evidence', label: '故障现象与影像凭证', icon: 'fa-solid fa-camera-retro text-sm' },
  { key: 'report', label: '实际处置与根因归档', icon: 'fa-solid fa-pen-to-square text-sm' },
  { key: 'parts', label: '备件领退登记', icon: 'fa-solid fa-boxes-stacked text-sm' }
]

function focusActiveTab(key: string) {
  void nextTick(() => {
    document.getElementById(`wo-tab-${key}`)?.scrollIntoView({ behavior: 'smooth', block: 'nearest', inline: 'center' })
    document.getElementById(`wo-tab-${key}`)?.focus({ preventScroll: true })
  })
}

function selectTab(key: string) {
  activeTab.value = key
  focusActiveTab(key)
}

function handleTabKeydown(event: KeyboardEvent, key: string) {
  const currentIndex = tabs.findIndex((tab) => tab.key === key)
  if (currentIndex < 0) return
  let nextIndex = currentIndex
  if (event.key === 'ArrowRight') nextIndex = (currentIndex + 1) % tabs.length
  else if (event.key === 'ArrowLeft') nextIndex = (currentIndex - 1 + tabs.length) % tabs.length
  else if (event.key === 'Home') nextIndex = 0
  else if (event.key === 'End') nextIndex = tabs.length - 1
  else return
  event.preventDefault()
  selectTab(tabs[nextIndex].key)
}

// ---------- 经验审核 ----------
const auditStatus = ref('未提交')
const auditHint = ref('')
const auditSubmitting = ref(false)
let auditRow: DataRow | null = null

const auditStatusClass = computed(() => ({
  待审核: 'border-orange-200 bg-orange-50 text-orange-600',
  已通过: 'border-green-200 bg-green-50 text-green-600',
  已驳回: 'border-red-200 bg-red-50 text-red-600'
}[auditStatus.value] || 'border-gray-200 bg-white text-gray-500'))

const canSubmitAudit = computed(() => {
  const current = order.value
  return Boolean(current?.acceptedAt) && ['处理中', '待确认', '已暂停', '已完成', '已关闭'].includes(current?.status || '')
})

async function loadAudit() {
  try {
    const rows = rowsOf(await api.listExperienceSubmissions({ keyword: orderId.value }))
    auditRow = rows.find((item) => String(item.relatedOrder) === String(orderId.value)) || null
    auditStatus.value = auditRow?.status || '未提交'
    if (auditRow) auditHint.value = `最近提交：${auditRow.submitTime || '--'}，管理员审核状态：${auditStatus.value}`
    else auditHint.value = '提交后，管理员可在经验审核中查看、通过或驳回。'
  } catch (error) {
    auditHint.value = (error as Error)?.message || '审核状态加载失败'
  }
}

async function submitAudit() {
  if (!canSubmitAudit.value) {
    auditHint.value = '请先接单并完成现场处理，再提交知识经验审核。'
    return
  }
  if (auditSubmitting.value) return
  const confirmed = await requestConfirm('确认将该工单的处置过程提交为知识经验，进入管理员审核吗？', {
    title: '提交知识经验审核',
    hint: '此操作仅提交知识经验，不会改变工单状态；工单完工验收请使用顶部「提交现场处置并申请验收」。',
    confirmLabel: '提交经验',
    tone: 'primary'
  })
  if (!confirmed) return
  auditSubmitting.value = true
  try {
    const current = order.value
    if (!current) return
    const process = disposal.report.trim() || `当前工单状态：${current.status}，处理进度：${current.progress}%。`
    const response = await api.submitExperience({
      title: `${current.device} ${current.fault}处理复盘`,
      deviceName: current.device,
      deviceModel: current.type,
      faultPhenomenon: current.fault,
      process,
      summary: '现场人员已完成处理记录提交，等待管理员审核。',
      relatedOrder: orderId.value,
      source: '工单'
    } as never)
    auditRow = (unwrap(response) as DataRow) || null
    auditStatus.value = auditRow?.status || '待审核'
    auditHint.value = '已提交到管理员端经验审核（工单状态未改变）。'
    ElMessage.success('知识经验已提交审核。')
  } catch (error) {
    auditHint.value = (error as Error)?.message || '提交审核失败'
  } finally {
    auditSubmitting.value = false
  }
}

// ---------- 处置说明—AI 草案（真实 AgentRun，DRAFT_DISPOSAL 模式，只生成草案不落库） ----------
const disposal = reactive({
  failurePart: '',
  failureMode: '机械磨损 / 密封垫圈老化失效',
  rootCause: '',
  report: '',
  repairResult: '',
  verificationResult: '',
  confirmedBy: ''
})
const aiFilled = ref(false)
const adoptGenerating = ref(false)
const disposalSaving = ref(false)
const disposalDraft = ref<{ cause: string; steps: unknown; materials: string; riskReminder: string } | null>(null)
const disposalDraftSource = ref('AI 草案')
const disposalDraftRunId = ref('')
const disposalDraftId = ref('')

/** 从工单详情回填处置表单（空值回退旧字段，旧数据正常展示）。 */
function updateDisposalForm() {
  const current = order.value
  if (!current) return
  disposal.rootCause = text(current.rootCauseNarrative, '')
  disposal.report = text(current.repairActionNarrative, '')
  disposal.repairResult = text(current.repairResult, '')
  disposal.verificationResult = text(current.verificationResult, '')
  disposal.confirmedBy = text(current.confirmedBy, '')
  // 现场补充说明（manualFaultCause）：恢复时跳过自动保存，避免无效写回。
  const savedOnsite = text(current.manualFaultCause, '')
  if (onsiteNote.value !== savedOnsite) {
    onsiteNote.value = savedOnsite
  }
  onsiteNoteSaved.value = true
  const event = (current.maintenanceEvent as DataRow) || (current.maintenance_event as DataRow)
  if (event) {
    if (!disposal.failurePart) disposal.failurePart = text(event.failureComponent || event.failure_component, '')
    if (!disposal.failureMode || disposal.failureMode === '机械磨损 / 密封垫圈老化失效') {
      disposal.failureMode = text(event.failureMode || event.failure_mode, disposal.failureMode)
    }
  }
}

/** 报告页签「AI 生成处置草案」：真实 AgentRun（DRAFT_DISPOSAL），只生成草案，应用只回填表单。 */
async function runDisposalDraftAgent() {
  const current = order.value
  if (!current) return
  if (anyAgentRunning.value) {
    if (!adoptGenerating.value) warnAgentBusy()
    return
  }
  adoptGenerating.value = true
  agentStepsKind.value = 'disposal'
  aiFilled.value = false
  disposalDraft.value = null
  disposalDraftId.value = ''
  agentFailed.value = false
  agentCanceled.value = false
  currentRunId = ''
  const signal = createAgentAbortSignal()
  startAgentTimer()
  armAgentTimeout()
  try {
    const stepsText = sopSteps.value
      .map((step, index) => `${index + 1}. ${step.title}${step.note ? `（备注：${step.note}）` : ''}${step.measurements && Object.keys(step.measurements).length ? `（实测：${Object.entries(step.measurements).map(([name, value]) => value ? `${name}=${value}` : '').filter(Boolean).join('；')}）` : ''}`)
      .filter(Boolean)
      .join('\n')
    const content = [
      `工单：${current.id}，设备：${current.device}（${current.type}），优先级：${current.priority}，状态：${current.status}`,
      `故障现象：${current.fault}`,
      stepsText ? `SOP 检修步骤（含现场实测）：\n${stepsText}` : '',
      disposal.report.trim() ? `现场已记录的处置内容：\n${disposal.report.trim()}` : '',
      disposal.failurePart ? `已填故障部件：${disposal.failurePart}` : ''
    ]
      .filter(Boolean)
      .join('\n\n')
    const sources = knowledgeLinks.value.map((item) => ({
      title: item.title,
      page: item.pageNo != null ? String(item.pageNo) : '',
      sectionTitle: item.type || ''
    }))
    agentMessage.value = '正在生成处置草案...'
    agentSteps.value = []
    await api.startAgentRun(
      {
        query: content,
        deviceId: current.deviceId ? Number(current.deviceId) : undefined,
        deviceModel: current.type || undefined,
        inspectionLevel: 'A',
        conversationId: embedConversationId.value || undefined,
        workOrderId: orderId.value,
        metadata: {
          workOrderId: orderId.value,
          source: 'work-order-detail',
          mode: 'DRAFT_DISPOSAL',
          constraintQuery: current.fault,
          conversationId: embedConversationId.value || '',
          sources
        }
      },
      {
        signal,
        onRun: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          const payload = agentEventPayload(event)
          payload.message = '准备上下文'
          emitAgentEvent(AGENT_EVENT_STARTED, payload)
        },
        onStepStarted: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          agentMessage.value = agentPhaseTextForTool(String(event.toolName || ''), '生成处置草案')
          agentSteps.value = agentStepFromEvent(agentSteps.value, event)
          emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, agentMessage.value))
        },
        onStepFinished: (event) => {
          currentRunId = text(event.runId, currentRunId)
          agentSteps.value = agentStepFromEvent(agentSteps.value, event, true)
        },
        onDone: (event) => {
          currentRunId = text(event.runId, currentRunId)
          handleDisposalRunDone(event)
          clearActiveRun()
        },
        onError: (error) => {
          if ((error as Error)?.name !== 'AbortError') {
            agentMessage.value = error.message || 'Agent 执行失败'
            emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, agentMessage.value))
            ElMessage.error(agentMessage.value)
          }
          clearActiveRun()
        }
      }
    )
  } catch (error) {
    if ((error as Error)?.name !== 'AbortError') {
      agentError.value = (error as Error)?.message || 'Agent 启动失败'
      emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, agentError.value))
      ElMessage.error(agentError.value)
    }
    clearActiveRun()
  } finally {
    adoptGenerating.value = false
    stopAgentTimer()
    agentAbortController = null
  }
}

/** 处置草案完成处理（runDisposalDraftAgent 与恢复订阅共用）。 */
function handleDisposalRunDone(event: DataRow) {
  const output = (event.output as DataRow) || {}
  const draft = output.draft as { cause?: string; steps?: unknown; materials?: string; riskReminder?: string } | undefined
  if (draft && (draft.cause || draft.steps || draft.materials || draft.riskReminder)) {
    disposalDraft.value = {
      cause: text(draft.cause, ''),
      steps: draft.steps ?? '',
      materials: text(draft.materials, ''),
      riskReminder: text(draft.riskReminder, '')
    }
    // runId 必须取本次 DRAFT_DISPOSAL 运行（应用事件才能匹配 Chat 状态卡）
    const runId = text(event.runId, currentRunId)
    disposalDraftRunId.value = runId
    disposalDraftId.value = text(output.draftId, `draft-${runId}`)
    disposalDraftSource.value = 'AI 草案'
    agentMessage.value = '处置草案已生成，请预览差异后人工应用。'
    emitAgentEvent(AGENT_EVENT_DRAFT_READY, agentEventPayload(event, agentMessage.value))
  } else {
    agentMessage.value = 'AI 未生成有效处置草案，请手动填写。'
    ElMessage.info('AI 未生成有效处置草案，请手动填写。')
  }
}

/** 人工应用处置草案：只回填下方处置表单（不直接写入工单），并预填维修历史，由用户保存/提交。 */
function applyDisposalDraft() {
  if (!disposalDraft.value) return
  const draft = disposalDraft.value
  const appliedRunId = disposalDraftRunId.value
  const stepsText = Array.isArray(draft.steps)
    ? (draft.steps as Array<{ title?: string }>).map((step) => step.title || '').filter(Boolean).join('\n')
    : String(draft.steps || '')
  // 处置表单回填（narrative 区分：根因 / 处置过程 / 维修结果）
  if (draft.cause.trim()) disposal.rootCause = draft.cause.trim()
  if (stepsText.trim()) disposal.report = stepsText.trim()
  if (draft.materials.trim()) {
    if (!disposal.report.includes(draft.materials.trim())) {
      disposal.report = [disposal.report.trim(), `更换耗材：${draft.materials.trim()}`].filter(Boolean).join('\n')
    }
  }
  if (draft.riskReminder.trim()) {
    disposal.verificationResult = disposal.verificationResult.trim() || `风险提醒：${draft.riskReminder.trim()}`
  }
  // 维修历史预填（仍可修改，用户补充时间/备件/成本后归档）
  maintenance.failureComponent = maintenance.failureComponent.trim() || disposal.failurePart.trim()
  maintenance.failureMode = maintenance.failureMode.trim() || disposal.failureMode.trim()
  maintenance.rootCause = maintenance.rootCause.trim() || draft.cause.trim()
  maintenance.repairAction = maintenance.repairAction.trim() || stepsText.trim() || disposal.report.trim()
  if (draft.materials.trim() && !maintenance.spareParts.trim()) maintenance.spareParts = draft.materials.trim()
  disposalDraft.value = null
  aiFilled.value = true
  clearPendingDraft()
  emitAgentEvent(AGENT_EVENT_APPLIED, agentEventPayload({ runId: appliedRunId }, '处置草案已应用到处置记录，等待保存'))
  ElMessage.success('处置草案已应用到处置记录，请核对后点击「保存处置记录」。')
}

/** 保存处置记录：写入工单处置与根因归档字段（不改变工单状态）。 */
async function saveDisposalRecord() {
  if (disposalSaving.value) return
  disposalSaving.value = true
  try {
    const payload: DataRow = {
      rootCauseNarrative: disposal.rootCause.trim() || undefined,
      repairActionNarrative: disposal.report.trim() || undefined,
      repairResult: disposal.repairResult.trim() || undefined,
      verificationResult: disposal.verificationResult.trim() || undefined,
      confirmedBy: disposal.confirmedBy.trim() || undefined
    }
    await api.updateWorkOrder(orderId.value, payload as never)
    notifyWorkOrderUpdated()
    ElMessage.success('处置记录已保存。')
  } catch (error) {
    ElMessage.error((error as Error)?.message || '处置记录保存失败')
  } finally {
    disposalSaving.value = false
  }
}

function abandonDisposalDraft() {
  disposalDraft.value = null
  disposalDraftId.value = ''
  clearPendingDraft()
  agentMessage.value = '已放弃处置草案，当前内容保持不变。'
}

function resetDisposalForm() {
  disposal.rootCause = ''
  disposal.report = ''
  disposal.repairResult = ''
  disposal.verificationResult = ''
  disposal.confirmedBy = ''
}

function clearPendingDraft() {
  try {
    localStorage.removeItem(agentPendingDraftKey(orderId.value))
  } catch {
    /* 忽略存储清理失败 */
  }
}

// ---------- 语音输入 ----------
interface SpeechRecognitionLike {
  lang: string
  interimResults: boolean
  maxAlternatives: number
  start(): void
  onresult: ((event: { results: Array<Array<{ transcript: string }>> }) => void) | null
  onerror: ((event: { error: string }) => void) | null
}

function voiceInput() {
  const w = window as unknown as {
    SpeechRecognition?: new () => SpeechRecognitionLike
    webkitSpeechRecognition?: new () => SpeechRecognitionLike
  }
  const Recognition = w.SpeechRecognition || w.webkitSpeechRecognition
  if (!Recognition) {
    assignmentHint.value = '当前浏览器不支持语音识别，可继续使用键盘填写。'
    return
  }
  const recognition = new Recognition()
  recognition.lang = 'zh-CN'
  recognition.interimResults = false
  recognition.maxAlternatives = 1
  assignmentHint.value = '正在听取语音，请描述现场处理过程...'
  recognition.onresult = (event) => {
    const transcript = event.results[0][0].transcript
    disposal.report = `${disposal.report ? disposal.report + '\n' : ''}${transcript}`
    assignmentHint.value = '语音内容已写入处理补充说明。'
  }
  recognition.onerror = (event) => {
    assignmentHint.value = `语音识别失败：${event.error}`
  }
  recognition.start()
}

// ---------- 照片证据墀----------
const photoWall = ref<Array<{ url: string; label: string }>>([])
const uploading = ref(false)
const photoError = ref('')
const previewUrl = ref('')
const previewRotate = ref(0)

// ---------- 现场补充说明（保存到 manualFaultCause，原始报修描述不变） ----------
const onsiteNote = ref('')
const onsiteNoteSaved = ref(false)
let onsiteNoteTimer: number | undefined
watch(onsiteNote, (value) => {
  if (!orderId.value || formLocked.value) return
  onsiteNoteSaved.value = false
  if (onsiteNoteTimer) window.clearTimeout(onsiteNoteTimer)
  onsiteNoteTimer = window.setTimeout(async () => {
    onsiteNoteTimer = undefined
    try {
      await api.updateWorkOrder(orderId.value, { manualFaultCause: value } as never)
      onsiteNoteSaved.value = true
    } catch {
      // 保存失败静默：下次输入或提交时再保存，不打断用户。
    }
  }, 800)
})

function normalizeImageUrl(url: string) {
  if (/^(https?:|data:)/i.test(url)) return url
  try {
    return new URL(url, window.location.origin).href
  } catch {
    return url
  }
}

function syncPhotoWall() {
  const images = Array.isArray(order.value?.resultImages) ? (order.value?.resultImages as string[]) : []
  photoWall.value = images.map((url, index) => ({ url: normalizeImageUrl(url), label: `现场证据${index + 1}` }))
}

function previewPhoto(url: string) {
  previewUrl.value = url
  previewRotate.value = 0
}

async function persistPhotos() {
  if (!order.value) return
  const urls = photoWall.value.map((photo) => photo.url)
  await api.updateWorkOrder(orderId.value, { resultImages: urls })
}

async function selectPhotos(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || [])
  input.value = ''
  if (!files.length) return
  uploading.value = true
  photoError.value = ''
  try {
    for (const file of files) {
      const form = new FormData()
      form.append('file', file)
      const record = (unwrap(await api.uploadAttachment(form)) as DataRow) || {}
      const url = text(record.url || record.fileUrl || record.path, '')
      if (url) {
        photoWall.value.push({ url: normalizeImageUrl(url), label: `现场证据${photoWall.value.length + 1}` })
      }
    }
    await persistPhotos()
    ElMessage.success('照片已上传并保存到工单。')
  } catch (error) {
    photoError.value = (error as Error)?.message || '照片上传失败'
  } finally {
    uploading.value = false
  }
}

async function removePhoto(photo: { url: string }) {
  photoWall.value = photoWall.value.filter((item) => item.url !== photo.url)
  try {
    await persistPhotos()
    ElMessage.success('照片已移除。')
  } catch (error) {
    ElMessage.error((error as Error)?.message || '照片移除失败')
  }
}

// ---------- SOP ----------
interface SopStep {
  id: string
  title: string
  content: string
  risk?: string
  required?: boolean
  safetyChecks?: string[]
  measurementFields?: Array<{ name: string; unit: string; required?: boolean }>
  acceptanceCriteria?: string[]
  /** 来源徽标：模板 / AI 草案 / Chat 采纳 / 人工 / 已保存 */
  originBadge?: string
  completed: boolean
  safetyConfirmed: boolean
  safetyChecksDone: Record<string, boolean>
  note: string
  measurements: Record<string, string>
}

const sopSteps = ref<SopStep[]>([])
const sopTemplate = ref<DataRow | null>(null)
const sopTemplateId = computed(() => {
  const rawId = sopTemplate.value?.templateId ?? sopTemplate.value?.id
  const id = Number(rawId)
  return Number.isInteger(id) && id > 0 ? id : null
})
const sopTemplateSourceLabel = ref('')
const sopTemplateMissing = ref(false)
const sopSaving = ref(false)
const sopHint = ref('正在加载设备 SOP 模板...')
const sopComplianceTip = ref('')
const justGenerated = ref(false)
const sopDraft = ref<SopStep[] | null>(null)
const sopDraftSource = ref('模板')
const sopDraftRunId = ref('')
const sopUndoStack = ref<SopStep[][]>([])

const sopTemplateTitle = computed(() => sopTemplateMissing.value
  ? '通用安全基线'
  : text(sopTemplate.value?.title, 'SOP 标准作业指导书'))
const sopTemplateSourceClass = computed(() => {
  const label = sopTemplateSourceLabel.value
  if (sopTemplateMissing.value || label === '通用安全兜底') return 'border-amber-300 bg-amber-50 text-amber-700'
  if (label.includes('设备族') || label.includes('任务类型')) return 'border-teal-200 bg-teal-50 text-teal-700'
  return 'border-blue-200 bg-blue-50 text-blue-700'
})
const sopTemplateSourceHint = computed(() => {
  const label = sopTemplateSourceLabel.value
  if (sopTemplateMissing.value) return '未找到正式模板，已自动启用通用安全基线（不会发布为模板）'
  if (label.includes('设备族')) return '未找到设备型号级模板，回退为设备族通用模板'
  if (label.includes('任务类型')) return '未找到设备型号/设备族模板，回退为任务类型模板'
  return `正式模板 ${label}（已发布）`
})
const sopRequiredSteps = computed(() => sopSteps.value.filter((step) => step.required))
const sopRequiredTotal = computed(() => sopRequiredSteps.value.length)
const sopRequiredCompleted = computed(() => sopRequiredSteps.value.filter((step) => step.completed).length)

function requiredMeasurementFields(step: SopStep) {
  return (step.measurementFields || []).filter((field) => field.required !== false)
}

function missingRequiredMeasurements(step: SopStep) {
  return requiredMeasurementFields(step).filter((field) => !String(step.measurements[field.name] || '').trim())
}

function sopCompletionIssues() {
  const issues: string[] = []
  const incomplete = sopRequiredSteps.value.filter((step) => !step.completed)
  if (incomplete.length) issues.push(`${incomplete.length} 个必填步骤尚未完成`)
  const unsafe = sopRequiredSteps.value.filter((step) => step.completed && !stepSafetyConfirmed(step))
  if (unsafe.length) issues.push(`${unsafe.length} 个步骤的安全确认尚未完成`)
  const missingMeasurements = sopRequiredSteps.value.filter((step) => step.completed && missingRequiredMeasurements(step).length)
  if (missingMeasurements.length) {
    const fields = missingMeasurements
      .flatMap((step) => missingRequiredMeasurements(step).map((field) => `${step.title}·${field.name}`))
      .slice(0, 4)
    issues.push(`必填实测参数未填写：${fields.join('、')}${fields.length >= 4 ? '…' : ''}`)
  }
  return issues
}

const sopDraftDiff = computed(() => {
  if (!sopDraft.value) return { added: 0, replaced: 0, removed: 0 }
  const currentIds = new Set(sopSteps.value.map((step) => step.id))
  const draftIds = new Set(sopDraft.value.map((step) => step.id))
  let added = 0
  let replaced = 0
  for (const step of sopDraft.value) {
    if (currentIds.has(step.id)) replaced += 1
    else added += 1
  }
  const removed = sopSteps.value.filter((step) => !draftIds.has(step.id)).length
  return { added, replaced, removed }
})

function cloneSopSteps(steps: SopStep[]) {
  return steps.map((step) => ({
    ...step,
    safetyChecks: [...(step.safetyChecks || [])],
    measurementFields: (step.measurementFields || []).map((field) => ({ ...field })),
    safetyChecksDone: { ...step.safetyChecksDone },
    measurements: { ...step.measurements }
  }))
}

/** SOP 卡片三态：空态引导 / AI 生成中骨架动画 / 规程就绪 */
const sopPhase = computed(() => {
  if (agentRunning.value) return 'loading'
  if (sopSteps.value.length) return 'ready'
  return 'empty'
})

/** 后端工单字段 / Agent 输出 → 前端步骤模型（兼容旧版字符串步骤：Chat 采纳早期写入的编号文本行） */
function toSopStep(step: DataRow | string, originBadge?: string): SopStep {
  if (typeof step === 'string') {
    return {
      id: `step-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      title: step.trim() || '未命名步骤',
      content: '',
      risk: '',
      required: false,
      safetyChecks: [],
      measurementFields: [],
      acceptanceCriteria: [],
      originBadge,
      completed: false,
      safetyConfirmed: false,
      safetyChecksDone: {},
      note: '',
      measurements: {}
    }
  }
  return {
    id: text(step.id, `step-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`),
    title: text(step.title, '未命名步骤'),
    content: text(step.content, ''),
    risk: text(step.risk),
    required: step.required !== false,
    safetyChecks: Array.isArray(step.safetyChecks) ? (step.safetyChecks as string[]) : [],
    measurementFields: Array.isArray(step.measurementFields) ? (step.measurementFields as Array<{ name: string; unit: string; required?: boolean }>) : [],
    acceptanceCriteria: Array.isArray(step.acceptanceCriteria) ? (step.acceptanceCriteria as string[]) : [],
    originBadge: originBadge || (typeof step.originBadge === 'string' && step.originBadge ? step.originBadge : undefined),
    completed: Boolean(step.completed),
    safetyConfirmed: Boolean(step.safetyConfirmed),
    safetyChecksDone: (step.safetyChecksDone as Record<string, boolean>) || {},
    note: text(step.note),
    measurements: (step.measurements as Record<string, string>) || {}
  }
}

/** 将当前 SOP 步骤持久化到工单 aiSteps 字段（刷新后可恢复），失败时明确提示 */
async function persistSopSteps() {
  if (!order.value?.id || !orderId.value) return false
  try {
    await api.updateWorkOrder(orderId.value, { aiSteps: sopSteps.value } as never)
    return true
  } catch (error) {
    const message = (error as Error)?.message || '未知错误'
    sopHint.value = `SOP 自动保存失败：${message}（可点击「提交 SOP 完成记录」重试）`
    ElMessage.error(`SOP 自动保存失败：${message}`)
    return false
  }
}

/** 刷新/重进页面时，优先恢复工单上已保存的 SOP 步骤 */
function restoreSopFromWorkOrder() {
  const aiSteps = order.value?.aiSteps
  if (Array.isArray(aiSteps) && aiSteps.length) {
    sopPersistSkipping = true
    sopSteps.value = aiSteps.map((step) => toSopStep(step as DataRow, '已保存'))
    sopPersistSkipping = false
    sopHint.value = '已恢复本工单保存的 SOP 检修步骤。'
    const highRisk = sopSteps.value.find((step) => isHighRiskSopStep(step))
    sopComplianceTip.value = highRisk
      ? `本流程含高风险步骤《${highRisk.title}》：操作前必须完成停机、断电与挂牌上锁，严禁带压带温拆装。`
      : '操作前请确认设备状态与现场风险，必要时先停机、断电并挂牌隔离。'
    return true
  }
  return false
}

async function loadSopTemplate() {
  const current = order.value
  if (!current) return
  const restored = restoreSopFromWorkOrder()
  // 没有关联型号时仍请求通用基线，避免后续提交拿不到可持久化的模板 ID。
  const deviceModel = text(current.type, '通用设备')
  // 设备族：优先取工单元数据中的设备快照（category），缺省空（后端自动跳过设备族级）。
  const snapshot = (order.value?.metadata as DataRow | undefined)?.deviceSnapshot as DataRow | undefined
  const deviceFamily = text(snapshot?.category ?? '', '')
  const taskType = text(current.source ?? '', '')
  let template: DataRow | null = null
  for (const level of ['A', 'B']) {
    try {
      const data = unwrap(await api.getSopTemplate({ deviceModel, inspectionLevel: level, deviceFamily, taskType }))
      template = (data as DataRow) || null
      if (template && !template.missing) break
    } catch {
      // 该级别查询失败，尝试下一级别
    }
  }
  if (!template) {
    // 后端始终返回兜底（missing=true），此处仅防御性处理
    if (!restored) sopHint.value = '未找到正式模板，已启用通用安全基线；可点击「AI 生成/更新 SOP」由 Agent 在基线之上生成建议草案。'
    return
  }
  sopTemplate.value = template
  sopTemplateMissing.value = Boolean(template.missing)
  sopTemplateSourceLabel.value = text(template.sourceLabel, '模板')
  // 工单 aiSteps 已经保存时只恢复执行状态，不用模板初始步骤覆盖用户现场记录；
  // 但必须继续加载模板元数据，否则提交时 templateId 会丢失。
  if (restored) {
    sopHint.value = sopTemplateMissing.value
      ? '已恢复本工单保存的 SOP 步骤，并关联通用安全基线模板。'
      : `已恢复本工单保存的 SOP 步骤，并关联${sopTemplateSourceLabel.value}。`
    return
  }
  const stepsValue = template.steps
  let steps: DataRow[] = Array.isArray(stepsValue) ? (stepsValue as DataRow[]) : []
  if (!steps.length && text(template.contentJson, '')) {
    try {
      const parsed = JSON.parse(String(template.contentJson))
      steps = Array.isArray(parsed) ? parsed : Array.isArray(parsed?.steps) ? parsed.steps : []
    } catch {
      steps = []
    }
  }
  const originBadge = sopTemplateMissing.value ? '通用安全兜底' : text(template.version, '') ? '模板' : '模板'
  sopSteps.value = steps.map((step: DataRow) => ({
    ...toSopStep(step as DataRow, originBadge),
    completed: false,
    safetyConfirmed: false,
    safetyChecksDone: {},
    note: '',
    measurements: {}
  }))
  const highRisk = sopSteps.value.find((step) => isHighRiskSopStep(step))
  sopComplianceTip.value = highRisk
    ? `本流程含高风险步骤《${highRisk.title}》：操作前必须完成停机、断电与挂牌上锁，严禁带压带温拆装。`
    : '操作前请确认设备状态与现场风险，必要时先停机、断电并挂牌隔离。'
  sopHint.value = sopTemplateMissing.value
    ? `模板缺失：已自动启用通用安全基线（${sopTemplateSourceLabel.value}），AI 生成的建议草案不会发布为模板。`
    : `已加载${sopTemplateSourceLabel.value}《${sopTemplateTitle.value}》，完成必填步骤后提交执行记录。`}

function addSopStep() {
  sopSteps.value.push({
    id: `manual-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    title: `新增步骤：现场自定义排查步骤${sopSteps.value.length + 1}`,
    content: '',
    required: false,
    safetyChecks: [],
    measurementFields: [],
    acceptanceCriteria: [],
    originBadge: '人工',
    completed: false,
    safetyConfirmed: false,
    safetyChecksDone: {},
    note: '',
    measurements: {}
  })
  void persistSopSteps()
}

async function removeSopStep(index: number) {
  const step = sopSteps.value[index]
  if (!step) return
  const confirmed = await requestConfirm(`确认删除 SOP 步骤「${step.title}」吗？`, {
    title: '删除 SOP 步骤',
    hint: '删除后会立即同步到工单；如该步骤来自标准模板，建议优先保留并填写不适用原因。',
    confirmLabel: '删除步骤',
    cancelLabel: '取消',
    tone: 'warning'
  })
  if (!confirmed) return
  const [removed] = sopSteps.value.splice(index, 1)
  const persisted = await persistSopSteps()
  if (!persisted) {
    sopSteps.value.splice(index, 0, removed)
    sopHint.value = '步骤删除同步失败，已恢复该步骤，请稍后重试。'
  }
}

/** 应用 Agent 草案：应用前保留当前步骤用于撤销；应用后立即同步工作台预览与 Chat 状态。 */
function applySopDraft() {
  if (!sopDraft.value) return
  const appliedRunId = sopDraftRunId.value
  if (sopSteps.value.length) sopUndoStack.value.push(cloneSopSteps(sopSteps.value))
  sopSteps.value = cloneSopSteps(sopDraft.value)
  const count = sopSteps.value.length
  sopDraft.value = null
  sopHint.value = `已应用 Agent 生成的 ${count} 步 SOP 草案，可继续人工调整后提交执行记录。`
  justGenerated.value = true
  window.setTimeout(() => {
    justGenerated.value = false
  }, 2200)
  clearPendingDraft()
  void persistSopSteps().then(() => {
    notifyWorkOrderUpdated()
    emitAgentEvent(AGENT_EVENT_APPLIED, agentEventPayload({ runId: appliedRunId }, 'SOP 草案已应用'))
  })
}

function abandonSopDraft() {
  sopDraft.value = null
  clearPendingDraft()
  sopHint.value = '已放弃 Agent 生成的 SOP 草案，当前步骤保持不变。'
}

function undoSopApply() {
  const last = sopUndoStack.value.pop()
  if (!last) return
  sopSteps.value = last
  void persistSopSteps()
  sopHint.value = '已撤销上次 SOP 应用，恢复为之前的步骤。'
}

function stepSafetyConfirmed(step: SopStep) {
  if (!step.safetyChecks?.length) return true
  return step.safetyChecks.every((check) => step.safetyChecksDone[check])
}

function localDateTimeNow() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

async function submitSopRecord() {
  const current = order.value
  if (!current || sopSaving.value || !sopSteps.value.length) return
  if (sopLotoBlocked.value) {
    sopHint.value = '本工单存在标记为高风险的步骤，需要先完成安全作业许可（LOTO）的复核并关闭，才能提交 SOP 完成记录。'
    ElMessage.warning('安全作业许可（LOTO）尚未闭环，暂不能提交 SOP 完成记录。')
    return
  }
  const issues = sopCompletionIssues()
  if (issues.length) {
    sopHint.value = `暂不能提交 SOP 完成记录：${issues.join('；')}。`
    ElMessage.warning('请先完成全部必填 SOP 项。')
    return
  }
  const templateId = sopTemplateId.value
  if (!templateId) {
    sopHint.value = '当前 SOP 模板尚未持久化，请刷新工单详情后重试。'
    ElMessage.error('当前 SOP 模板未关联有效模板 ID，暂不能提交。')
    return
  }
  sopSaving.value = true
  try {
    const steps = sopSteps.value.map((step) => ({
      id: step.id,
      title: step.title,
      completed: step.completed,
      safetyConfirmed: step.safetyConfirmed || stepSafetyConfirmed(step),
      note: step.note || undefined,
      measurements: Object.keys(step.measurements).length ? step.measurements : undefined
    }))
    const payload: DataRow = {
      templateId,
      deviceId: current.deviceId ? Number(current.deviceId) : undefined,
      workOrderNo: orderId.value,
      startedAt: current.acceptedAt || undefined,
      completedAt: localDateTimeNow(),
      recordStatus: 1,
      result: { steps }
    }
    await api.submitSopRecord(payload)
    const persisted = await persistSopSteps()
    sopHint.value = persisted
      ? 'SOP 执行记录已持久化保存，管理员端可见。'
      : 'SOP 执行记录已提交，但工单内自动保存失败，请稍后重试。'
    ElMessage.success('SOP 执行记录已提交保存。')
  } catch (error) {
    sopHint.value = (error as Error)?.message || 'SOP 执行记录提交失败'
    ElMessage.error((error as Error)?.message || 'SOP 执行记录提交失败')
  } finally {
    sopSaving.value = false
  }
}

// ---------- 维修历史归档（结构化资产事件，从本次处置带入，不重复填写） ----------
const maintenance = reactive({
  failureMode: '',
  failureComponent: '',
  rootCause: '',
  repairAction: '',
  rootCauseCode: '',
  repairActionCode: '',
  spareParts: '',
  cost: 0,
  downtimeStartedAt: '',
  restoredAt: '',
  repairStartedAt: '',
  repairCompletedAt: '',
  effectiveness: 'RESOLVED',
  repeatFailure: false,
  requiresFollowup: false
})
const maintenanceHint = ref('请先接单，使工单进入"处理中"状态，再填写并归档维修历史。')
const maintenanceEditable = computed(() => order.value?.status === '处理中' && Boolean(order.value?.acceptedAt))
const maintenanceSaving = ref(false)
const maintenanceMetrics = ref<DataRow | null>(null)
const maintenanceEventRow = ref<DataRow | null>(null)

/** 设备级可靠性指标（系统计算：MTTR/MTBF/停机/重复故障率，来自结构化维修事件，不被 AI 文本覆盖）。 */
async function loadReliabilityMetrics() {
  const deviceId = order.value?.deviceId
  if (!deviceId) {
    maintenanceMetrics.value = null
    return
  }
  try {
    const data = (unwrap(await api.getDeviceReliability(deviceId)) as DataRow) || {}
    maintenanceMetrics.value = {
      mttrMinutes: data.mttrMinutes,
      mtbfHours: data.mtbfHours,
      downtimeMinutes: data.downtimeMinutes,
      repeatFailureRate: data.repeatFailureRate
    }
  } catch {
    maintenanceMetrics.value = null
  }
}

/** 标准根因分类（与维修历史结构化统计共用）。 */
const ROOT_CAUSE_CODES: Array<{ value: string; label: string }> = [
  { value: 'WEAR', label: '磨损老化' },
  { value: 'LUBRICATION', label: '润滑不足' },
  { value: 'OVERHEAT', label: '过热' },
  { value: 'ELECTRICAL', label: '电气故障' },
  { value: 'LOOSENING', label: '松动' },
  { value: 'CORROSION', label: '腐蚀' },
  { value: 'FOREIGN_OBJECT', label: '异物侵入' },
  { value: 'UNKNOWN', label: '其他/未分类' }
]

/** 标准维修动作分类（历史统计用）。 */
const REPAIR_ACTION_CODES: Array<{ value: string; label: string }> = [
  { value: 'REPLACE', label: '更换' },
  { value: 'REPAIR', label: '修复' },
  { value: 'ADJUST', label: '调整' },
  { value: 'CLEAN', label: '清洁' },
  { value: 'LUBRICATE', label: '润滑' },
  { value: 'CALIBRATE', label: '校准' },
  { value: 'REINSTALL', label: '重新安装' },
  { value: 'OTHER', label: '其他' }
]

/** 从本次处置带入维修历史：自动预填故障部件/模式/根因/维修动作/备件。 */
function prefillMaintenanceFromDisposal() {
  if (!maintenanceEditable.value) {
    maintenanceHint.value = '请先接单，使工单进入"处理中"状态，再带入维修历史。'
    return
  }
  if (disposal.failurePart.trim()) maintenance.failureComponent = disposal.failurePart.trim()
  if (disposal.failureMode.trim()) maintenance.failureMode = disposal.failureMode.trim()
  if (disposal.rootCause.trim()) maintenance.rootCause = disposal.rootCause.trim()
  if (disposal.report.trim()) maintenance.repairAction = disposal.report.trim()
  maintenance.spareParts = maintenance.spareParts.trim() || ''
  if (disposal.confirmedBy.trim()) {
    maintenanceHint.value = `已从本次处置带入维修历史（故障部件/模式/根因/维修动作），请补充时间、备件、成本与效果后保存。确认人：${disposal.confirmedBy.trim()}`
  } else {
    maintenanceHint.value = '已从本次处置带入维修历史（故障部件/模式/根因/维修动作），请补充时间、备件、成本与效果后保存。'
  }
  ElMessage.success('已带入本次处置内容，请补充时间/备件/成本后保存。')
}

function toDateTimeLocal(value: unknown) {
  const raw = String(value ?? '').trim().replace(' ', 'T')
  if (!raw || /^000[0-1]-/.test(raw)) return ''
  const match = raw.match(/^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2})/)
  return match ? match[1] : ''
}

function updateMaintenanceForm() {
  const event = (order.value?.maintenanceEvent as DataRow) || (order.value?.maintenance_event as DataRow)
  maintenanceEventRow.value = (event as DataRow) || null
  if (!event) {
    maintenanceHint.value = maintenanceEditable.value
      ? '工单已接单并进入处理中，可点击「从本次处置带入维修历史」后归档。'
      : '请先接单，使工单进入"处理中"状态，再填写并归档维修历史。'
    return
  }
  maintenance.failureMode = text(event.failureMode || event.failure_mode)
  maintenance.failureComponent = text(event.failureComponent || event.failure_component)
  maintenance.rootCause = text(event.rootCause || event.root_cause)
  maintenance.repairAction = text(event.repairAction || event.repair_action)
  maintenance.rootCauseCode = text(event.rootCauseCode || event.root_cause_code)
  maintenance.repairActionCode = text(event.repairActionCode || event.repair_action_code)
  maintenance.spareParts = text(event.spareParts || event.spare_parts)
  maintenance.cost = Number(event.cost || event.cost || 0)
  maintenance.downtimeStartedAt = toDateTimeLocal(event.downtimeStartedAt || event.downtime_started_at)
  maintenance.restoredAt = toDateTimeLocal(event.restoredAt || event.restored_at)
  maintenance.repairStartedAt = toDateTimeLocal(event.repairStartedAt || event.repair_started_at)
  maintenance.repairCompletedAt = toDateTimeLocal(event.repairCompletedAt || event.repair_completed_at)
  maintenance.effectiveness = text(event.effectiveness, 'RESOLVED')
  maintenance.repeatFailure = Boolean(event.repeatFailure || event.repeat_failure) || Number(event.repeat_failure) === 1
  maintenance.requiresFollowup = Boolean(event.requiresFollowup || event.requires_followup) || Number(event.requires_followup) === 1
  maintenanceHint.value = order.value?.status === '待确认'
    ? '维修结果已提交，历史记录已归档，等待管理员确认。'
    : maintenanceEditable.value
      ? '已加载历史归档记录，可修改后保存（不会自动提交工单）。'
      : '维修历史已归档，当前状态不可编辑。'
}

/** 保存维修历史：默认不自动提交工单；submitForConfirmation=true 时才流转到待确认。 */
async function saveMaintenanceEvent(submitForConfirmation = false) {
  if (!maintenanceEditable.value) {
    maintenanceHint.value = '请先接单，使工单进入"处理中"状态，再归档维修历史。'
    return
  }
  if (actionBusy.value || maintenanceSaving.value) return
  if (!maintenance.failureMode.trim() || !maintenance.repairAction.trim()) {
    maintenanceHint.value = '请先「从本次处置带入维修历史」或填写故障模式和维修动作。'
    return
  }
  actionBusy.value = true
  maintenanceSaving.value = true
  try {
    const record = disposal.report.trim() || maintenance.repairAction.trim()
    const result = (unwrap(await api.saveMaintenanceEvent(orderId.value, {
      failureMode: maintenance.failureMode.trim(),
      failureComponent: maintenance.failureComponent.trim(),
      rootCause: maintenance.rootCause.trim(),
      rootCauseCode: maintenance.rootCauseCode || undefined,
      repairAction: maintenance.repairAction.trim(),
      repairActionCode: maintenance.repairActionCode || undefined,
      spareParts: maintenance.spareParts.trim() || undefined,
      cost: Number(maintenance.cost) > 0 ? maintenance.cost : undefined,
      requiresFollowup: maintenance.requiresFollowup,
      repeatFailure: maintenance.repeatFailure,
      effectiveness: maintenance.effectiveness,
      downtimeStartedAt: maintenance.downtimeStartedAt || undefined,
      restoredAt: maintenance.restoredAt || undefined,
      repairStartedAt: maintenance.repairStartedAt || undefined,
      repairCompletedAt: maintenance.repairCompletedAt || undefined,
      record,
      finalResult: record,
      submitForConfirmation
    })) as DataRow) || {}
    maintenanceMetrics.value = {
      mttrMinutes: result.mttrMinutes,
      mtbfHours: result.mtbfHours,
      downtimeMinutes: result.downtimeMinutes,
      repeatFailureRate: result.repeatFailureRate
    }
    maintenanceHint.value = submitForConfirmation
      ? `已归档并提交管理员确认：MTTR ${result.mttrMinutes || 0} 分钟，MTBF ${result.mtbfHours || 0} 小时（系统计算）。`
      : `维修历史已保存（未提交工单）：MTTR ${result.mttrMinutes || 0} 分钟，MTBF ${result.mtbfHours || 0} 小时（系统计算）。`
    ElMessage.success(submitForConfirmation ? '维修历史已归档并提交验收。' : '维修历史已保存，工单状态未改变。')
    await loadDetail()
  } catch (error) {
    maintenanceHint.value = (error as Error)?.message || '维修历史归档失败'
  } finally {
    actionBusy.value = false
    maintenanceSaving.value = false
  }
}

/** 显式「确认归档并提交验收」：用户明确确认后才流转到待确认。 */
async function confirmAndSubmitMaintenance() {
  const confirmed = await requestConfirm('确认归档维修历史并提交工单验收吗？', {
    title: '确认归档并提交验收',
    hint: '提交后工单进入"待确认"，由管理员复核闭环；此操作需要现场证据与 LOTO 许可满足门禁。',
    confirmLabel: '确认提交',
    tone: 'warning'
  })
  if (!confirmed) return
  await saveMaintenanceEvent(true)
}

// ---------- 备件领退 ----------
const bomParts = ref<DataRow[]>([])
const inventory = reactive({ partId: '', type: 'OUT', quantity: 1, note: '' })
const inventoryHint = ref('')
const inventoryHistory = ref<DataRow[]>([])
const bomHint = ref('正在加载设备物料清单...')

async function loadWorkOrderSpareParts() {
  const current = order.value
  const partId = inventory.partId
  if (!current?.deviceId) {
    bomParts.value = []
    bomHint.value = '工单未关联设备'
    return
  }
  try {
    bomParts.value = rowsOf(await api.getDeviceBom(current.deviceId))
    bomHint.value = bomParts.value.length ? '选择设备物料清单中的备件' : '管理员尚未为该设备配置物料清单'
    if (partId && bomParts.value.some((part) => String(part.sparePartId) === String(partId))) inventory.partId = partId
    if (bomParts.value.length) inventoryHint.value = '请选择备件并登记实际领用或退库数量。'
    else inventoryHint.value = '请联系管理员先在"备件与设备物料清单"中配置适配备件。'
  } catch (error) {
    bomParts.value = []
    bomHint.value = '设备物料清单加载失败'
    inventoryHint.value = (error as Error)?.message || '设备物料清单加载失败'
  }
}

async function loadInventoryHistory() {
  const partId = inventory.partId
  if (!partId) {
    inventoryHistory.value = []
    return
  }
  try {
    inventoryHistory.value = rowsOf(await api.inventoryTransactions(partId, { limit: 50 }))
  } catch {
    inventoryHistory.value = []
  }
}

async function saveInventoryTransaction() {
  const partId = inventory.partId
  const quantity = Number(inventory.quantity || 0)
  if (!partId) {
    inventoryHint.value = '请选择管理员已配置的设备物料清单中的备件。'
    return
  }
  if (!(quantity > 0)) {
    inventoryHint.value = '领用或退库数量必须大于 0。'
    return
  }
  if (actionBusy.value) return
  actionBusy.value = true
  try {
    await api.inventoryTransaction(partId, {
      transactionType: inventory.type,
      quantity,
      workOrderId: orderId.value,
      note: inventory.note.trim()
    })
    inventory.note = ''
    inventoryHint.value = inventory.type === 'RETURN' ? '退库已登记，管理员库存已同步。' : '领用已登记，管理员库存已同步。'
    await loadWorkOrderSpareParts()
    await loadInventoryHistory()
    ElMessage.success('备件流水已登记。')
  } catch (error) {
    inventoryHint.value = (error as Error)?.message || '备件流水登记失败'
  } finally {
    actionBusy.value = false
  }
}

// ---------- 安全作业许可 ----------
const permit = ref<DataRow | null>(null)
const permitForm = reactive({
  energyIsolated: false,
  lockoutTagout: false,
  zeroEnergyVerified: false,
  ppeConfirmed: false,
  isolationPoint: '',
  lockTagNo: '',
  operatorSignature: '',
  evidence: ''
})
const permitHint = ref('')
const permitStatusRaw = ref('')
const permitCloseConfirmed = ref(false)

// ---------- 抽屉状态（安全与许可 / 关联知识 / 工单流水，按需展开） ----------
const lotoDrawerOpen = ref(false)
const knowledgeDrawerOpen = ref(false)
const timelineDrawerOpen = ref(false)
const knowledgeShowAll = ref(false)

watch(knowledgeDrawerOpen, (open) => {
  if (open) knowledgeShowAll.value = false
})

// ---------- SOP 状态自动持久化 ----------
// 勾选/填空/备注等现场执行状态纯内存修改不会自动落库；每 30 秒自动刷新 loadAll 会用服务端旧 aiSteps
// 整体覆盖本地状态，导致"打钩/填空一会就消失"。这里对 sopSteps 深度防抖保存（600ms），
// 恢复/模板加载等程序化赋值通过 sopPersistSkipping 跳过，避免循环写回。
let sopPersistTimer: number | undefined
let sopPersistSkipping = false
watch(sopSteps, () => {
  if (sopPersistSkipping || formLocked.value || !orderId.value) return
  if (sopPersistTimer) window.clearTimeout(sopPersistTimer)
  sopPersistTimer = window.setTimeout(() => {
    sopPersistTimer = undefined
    void persistSopSteps()
  }, 600)
}, { deep: true })

/** 打开 LOTO 抽屉：用户主动点击 或 显式高风险步骤标记。主动打开视为已了解，清除持久化关闭标记。 */
function openLotoDrawer() {
  lotoUserDismissed.value = false
  if (orderId.value) localStorage.removeItem(`aifix.wo-loto-dismissed.${orderId.value}`)
  lotoDrawerOpen.value = true
}

/** 关闭 LOTO 抽屉：持久化"用户已关闭"标记（按工单），刷新/重进页面不再自动弹出。 */
function closeLotoDrawer() {
  lotoUserDismissed.value = true
  if (orderId.value) localStorage.setItem(`aifix.wo-loto-dismissed.${orderId.value}`, '1')
  lotoDrawerOpen.value = false
}

function openSopTab() {
  selectTab('sop')
}

/** 生命周期摘要：如 "第 3/4 步 · 现场处理中"。 */
const lifecycleSummary = computed(() => {
  const current = order.value
  if (!current) return '待处理'
  const status = current.status
  const step = status === '待分派' || status === '待接单' ? 1 : status === '待处理' ? 2 : status === '待确认' ? 4 : status === '已关闭' ? 5 : 3
  const label = status || '待处理'
  return `第 ${Math.min(step, 4)}/4 步 · ${label}`
})

/** SOP 是否存在高风险步骤（与后端 containsHighRiskStep 同一套风险判断）。 */
const hasHighRiskSteps = computed(() => sopSteps.value.some((step) => isHighRiskSopStep(step)))

/** 高风险且 LOTO 未关闭：禁用「提交 SOP 完成记录」（与后端验收门禁一致）。 */
const sopLotoBlocked = computed(() => hasHighRiskSteps.value && permitStatusRaw.value !== 'CLOSED')

/** 风险未知：未建立 SOP，或步骤均缺少风险字段（不能默认判定为无需 LOTO）。 */
const riskUnknown = computed(() => {
  if (!sopSteps.value.length) return true
  return sopSteps.value.every((step) => !String(step.risk || '').trim())
})

/** LOTO 紧凑状态（顶部摘要条）：无需 LOTO / 待风险确认 / 待审批 / 已许可 / 作业中 / 已关闭。 */
const lotoCompactStatus = computed(() => {
  const raw = permitStatusRaw.value
  if (raw === 'CLOSED') return '已关闭'
  if (raw === 'APPROVED') {
    return ['处理中', '已暂停', '等待备件'].includes(order.value?.status || '') ? '作业中' : '已许可'
  }
  if (raw === 'PENDING_REVIEW') return '待审批'
  if (raw === 'DRAFT' || raw === 'REJECTED') return '待风险确认'
  if (hasHighRiskSteps.value || riskUnknown.value) return '待风险确认'
  return '无需 LOTO'
})

const lotoCompactClass = computed(() => {
  const status = lotoCompactStatus.value
  if (status === '已关闭' || status === '无需 LOTO') return 'border-emerald-200 bg-emerald-50 text-emerald-800'
  if (status === '已许可' || status === '作业中') return 'border-blue-200 bg-blue-50 text-blue-800'
  if (status === '待审批') return 'border-orange-200 bg-orange-50 text-orange-800'
  return 'border-rose-200 bg-rose-50 text-rose-800'
})

const permitEditable = computed(() => !permit.value || ['', 'DRAFT', 'REJECTED'].includes(permitStatusRaw.value))
const permitRejectReason = computed(() => text(permit.value?.reject_reason || permit.value?.rejectReason, '请按复核意见整改'))

const permitStageIndex = computed(() => ({
  '': 0,
  DRAFT: 0,
  REJECTED: 0,
  PENDING_REVIEW: 1,
  APPROVED: 2,
  CLOSED: 3
}[permitStatusRaw.value] ?? 0))

const permitStages = computed(() => ['现场隔离', '复核审批', '许可作业', '完工关闭'].map((label, index) => ({
  label,
  done: permitStatusRaw.value === 'CLOSED' ? true : index < permitStageIndex.value,
  current: permitStatusRaw.value !== 'CLOSED' && index === permitStageIndex.value
})))

const permitPanelClass = computed(() => {
  if (permitStatusRaw.value === 'REJECTED') return 'border-red-200 bg-red-50/70'
  if (permitStatusRaw.value === 'CLOSED') return 'border-emerald-200 bg-emerald-50/60'
  if (permitStatusRaw.value === 'APPROVED') return 'border-amber-300 bg-amber-50'
  return 'border-amber-200 bg-amber-50/70'
})

const permitGuidance = computed(() => {
  const map: Record<string, { title: string; text: string; icon: string; className: string }> = {
    DRAFT: { title: '完成隔离后提交复核', text: '逐项确认隔离、挂牌、零能量与 PPE；许可核准前不得开展高风险作业。', icon: 'fa-solid fa-triangle-exclamation', className: 'border-amber-200 text-amber-900' },
    REJECTED: { title: '许可已驳回，请整改', text: `${permitRejectReason.value}。修改现场记录与证据后可重新提交复核。`, icon: 'fa-solid fa-circle-xmark', className: 'border-red-200 text-red-700' },
    PENDING_REVIEW: { title: '等待许可复核', text: '当前只完成了作业申请，管理员核准前不得开展高风险作业。', icon: 'fa-solid fa-hourglass-half', className: 'border-orange-200 text-orange-800' },
    APPROVED: { title: '许可已生效，可以按 SOP 作业', text: '保持隔离与挂牌有效；现场完工、人员工具撤离并恢复安全状态后，再关闭许可。', icon: 'fa-solid fa-shield-circle-check', className: 'border-emerald-200 text-emerald-800' },
    CLOSED: { title: '许可闭环已完成', text: '高风险作业已结束且许可证已关闭，可以继续提交维修结果与验收。', icon: 'fa-solid fa-circle-check', className: 'border-emerald-200 text-emerald-800' }
  }
  return map[permitStatusRaw.value] || { title: '先完成 LOTO 再开始高风险作业', text: '建立许可，记录隔离点、锁具编号、操作人和现场证据，并提交管理员复核。', icon: 'fa-solid fa-shield-halved', className: 'border-amber-200 text-amber-900' }
})
const permitGuidanceTitle = computed(() => permitGuidance.value.title)
const permitGuidanceText = computed(() => permitGuidance.value.text)
const permitGuidanceIcon = computed(() => permitGuidance.value.icon)
const permitGuidanceClass = computed(() => permitGuidance.value.className)

const permitStatus = computed(() => {
  const labels: Record<string, string> = { DRAFT: '草稿', PENDING_REVIEW: '待复核', APPROVED: '已核准生效', REJECTED: '已驳回', CLOSED: '已关闭' }
  return permit.value ? labels[permitStatusRaw.value] || permitStatusRaw.value : '未创建'
})

const permitStatusClass = computed(() => {
  const classes: Record<string, string> = {
    草稿: 'bg-gray-100 text-gray-600 border border-gray-200',
    待复核: 'bg-orange-50 text-orange-600 border border-orange-200',
    已核准生效: 'bg-emerald-100 text-emerald-800 border border-emerald-300',
    已驳回: 'bg-red-50 text-red-600 border border-red-200',
    已关闭: 'bg-gray-100 text-gray-600 border border-gray-200'
  }
  return classes[permitStatus.value] || 'bg-gray-100 text-gray-500 border border-gray-200'
})

const permitSubmitLabel = computed(() => {
  const raw = permitStatusRaw.value
  if (raw === 'REJECTED') return '整改后重新提交许可证'
  if (raw === 'DRAFT') return '提交许可证复核'
  return '创建并提交许可证'
})

function currentName() {
  return localStorage.getItem('user_display_name') || localStorage.getItem('username') || ''
}

function resetPermitForm() {
  permitForm.energyIsolated = false
  permitForm.lockoutTagout = false
  permitForm.zeroEnergyVerified = false
  permitForm.ppeConfirmed = false
  permitForm.isolationPoint = ''
  permitForm.lockTagNo = ''
  permitForm.operatorSignature = currentName()
  permitForm.evidence = ''
  permitCloseConfirmed.value = false
}

async function loadPermit() {
  try {
    const rows = rowsOf(await api.listSafetyPermits({ workOrderId: orderId.value }))
    permit.value = rows.length ? rows[0] : null
    if (!permit.value) {
      resetPermitForm()
      permitStatusRaw.value = ''
      permitHint.value = '高风险作业开始前，必须完成隔离、挂牌、零能量验证并提交现场证据。'
      return
    }
    permitCloseConfirmed.value = false
    permitStatusRaw.value = String(permit.value.permit_status || permit.value.permitStatus || '')
    permitForm.energyIsolated = Number(permit.value.energy_isolated) === 1
    permitForm.lockoutTagout = Number(permit.value.lockout_tagout) === 1
    permitForm.zeroEnergyVerified = Number(permit.value.zero_energy_verified) === 1
    permitForm.ppeConfirmed = Number(permit.value.ppe_confirmed) === 1
    permitForm.isolationPoint = text(permit.value.isolation_point)
    permitForm.lockTagNo = text(permit.value.lock_tag_no)
    permitForm.operatorSignature = text(permit.value.operator_signature, currentName())
    let evidences: DataRow[] = []
    try {
      const raw = typeof permit.value.evidence_json === 'string' ? JSON.parse(permit.value.evidence_json) : permit.value.evidence_json
      if (Array.isArray(raw)) evidences = raw
    } catch {
      evidences = []
    }
    permitForm.evidence = evidences[0]?.value || ''
    const permitNo = text(permit.value.permit_no || permit.value.permitNo, '--')
    const hints: Record<string, string> = {
      DRAFT: '草稿尚未生效，请完成现场确认后提交复核。',
      PENDING_REVIEW: '已提交复核，核准前不得开展高风险作业。',
      APPROVED: '许可已生效；现场完工并恢复安全状态后，请关闭许可证。',
      REJECTED: `已驳回：${permitRejectReason.value}。`,
      CLOSED: '许可已关闭，高风险作业闭环完成。'
    }
    permitHint.value = `许可证 ${permitNo}：${hints[permitStatusRaw.value] || '状态已更新。'}`
  } catch (error) {
    permitHint.value = (error as Error)?.message || '安全许可证加载失败'
  }
}

async function submitPermit() {
  if (actionBusy.value) return
  const safetyChecks: Array<[boolean, string]> = [
    [permitForm.energyIsolated, '设备已停机断电并实施能量隔离'],
    [permitForm.lockoutTagout, '挂牌上锁 (LOTO) 经现场确认'],
    [permitForm.zeroEnergyVerified, '已验电、泄压并验证零能量'],
    [permitForm.ppeConfirmed, 'PPE 与现场防护符合要求']
  ]
  const missingChecks = safetyChecks.filter(([done]) => !done).map(([, label]) => label)
  if (missingChecks.length) {
    permitHint.value = `以下安全确认项未勾选：${missingChecks.join('、')}。`
    return
  }
  if (!permitForm.isolationPoint.trim()) {
    permitHint.value = '请填写能源隔离点 / 开关编号。'
    return
  }
  if (!permitForm.lockTagNo.trim()) {
    permitHint.value = '请填写挂牌或锁具编号。'
    return
  }
  if (!permitForm.operatorSignature.trim()) {
    permitHint.value = '请填写操作人签名。'
    return
  }
  if (!permitForm.evidence.trim()) {
    permitHint.value = '请填写现场照片 URL 或证据说明。'
    return
  }
  const payload: DataRow = {
    workOrderId: orderId.value,
    riskLevel: 'HIGH',
    energyIsolated: permitForm.energyIsolated,
    lockoutTagout: permitForm.lockoutTagout,
    zeroEnergyVerified: permitForm.zeroEnergyVerified,
    ppeConfirmed: permitForm.ppeConfirmed,
    isolationPoint: permitForm.isolationPoint.trim(),
    lockTagNo: permitForm.lockTagNo.trim(),
    operatorSignature: permitForm.operatorSignature.trim() || currentName(),
    evidences: [{ type: 'FIELD_EVIDENCE', value: permitForm.evidence.trim() }]
  }
  actionBusy.value = true
  permitHint.value = '正在创建安全许可证...'
  try {
    if (!permit.value) {
      permit.value = (unwrap(await api.createSafetyPermit(payload)) as DataRow) || null
    } else if (['DRAFT', 'REJECTED'].includes(permitStatusRaw.value)) {
      permit.value = (unwrap(await api.updateSafetyPermit(permit.value.id, payload)) as DataRow) || permit.value
    }
    if (permit.value) {
      permit.value = (unwrap(await api.submitSafetyPermit(permit.value.id, payload)) as DataRow) || permit.value
    }
    await loadPermit()
    ElMessage.success('安全许可证已提交复核。')
  } catch (error) {
    permitHint.value = (error as Error)?.message || '安全许可证提交失败'
  } finally {
    actionBusy.value = false
  }
}

async function closePermit() {
  if (!permit.value) return
  if (!permitCloseConfirmed.value) {
    permitHint.value = '请先确认人员工具撤离、设备恢复安全状态，再关闭许可证。'
    return
  }
  const confirmed = await requestConfirm('确认现场作业结束并关闭该安全许可证吗？', {
    title: '关闭安全作业许可证',
    hint: '关闭后才能提交维修结果并完成工单闭环，当前许可证将结束现场作业状态。',
    confirmLabel: '确认关闭许可证',
    tone: 'warning'
  })
  if (!confirmed) return
  actionBusy.value = true
  try {
    permit.value = (unwrap(await api.closeSafetyPermit(permit.value.id, { notes: '现场作业结束，许可证关闭' })) as DataRow) || permit.value
    await loadPermit()
    ElMessage.success('安全许可证已关闭。')
  } catch (error) {
    permitHint.value = (error as Error)?.message || '许可证关闭失败'
  } finally {
    actionBusy.value = false
  }
}

// ---------- 关联知识 ----------
const knowledgeLinks = ref<DataRow[]>([])

/** 来源类型分类（设备手册 / 企业SOP / 图纸 / 历史工单 / 维修记录）。 */
const KNOWLEDGE_SOURCE_TYPES = ['设备手册', '企业SOP', '图纸', '历史工单', '维修记录'] as const

function knowledgeSourceType(item: DataRow): string {
  const hay = `${item.title || ''} ${item.device || ''} ${item.type || ''} ${item.desc || ''} ${item.summary || ''}`.toLowerCase()
  if (/(图纸|drawing|dwg|diagram|总装图|装配图)/.test(hay)) return '图纸'
  if (/(sop|规程|作业指导|标准作业|工艺卡)/.test(hay)) return '企业SOP'
  if (/(工单|案例|case|history|经验)/.test(hay)) return '历史工单'
  if (/(维修|保养|记录|维护|点检)/.test(hay)) return '维修记录'
  return '设备手册'
}

function knowledgeTypeCount(type: string) {
  return knowledgeLinks.value.filter((item) => knowledgeSourceType(item) === type).length
}

function knowledgeTypeClass(type: string) {
  const classes: Record<string, string> = {
    设备手册: 'border-blue-200 bg-blue-50 text-blue-700',
    企业SOP: 'border-teal-200 bg-teal-50 text-teal-700',
    图纸: 'border-violet-200 bg-violet-50 text-violet-700',
    历史工单: 'border-amber-200 bg-amber-50 text-amber-700',
    维修记录: 'border-emerald-200 bg-emerald-50 text-emerald-700'
  }
  return classes[type] || 'border-slate-200 bg-slate-50 text-slate-600'
}

/** 顶部摘要条：关联知识 N · 图纸 N · 历史案例 N。 */
const knowledgeSummaryText = computed(() => {
  const total = knowledgeLinks.value.length
  if (!total) return '暂无关联知识'
  const drawings = knowledgeTypeCount('图纸')
  const cases = knowledgeTypeCount('历史工单') + knowledgeTypeCount('维修记录')
  return `关联知识 ${total} · 图纸 ${drawings} · 历史案例 ${cases}`
})

/** Agent 草案状态（顶部摘要条）。 */
const agentDraftStatusText = computed(() => {
  if (agentRunning.value) return 'AI 生成中…'
  if (sopDraft.value || disposalDraft.value) return '草案待应用'
  if (sopDraftRunId.value || disposalDraftRunId.value) return '草案已应用'
  return '无待应用草案'
})

/** SOP 步骤来源徽标样式。 */
function stepOriginClass(origin: string) {
  if (origin === 'AI 草案') return 'bg-indigo-100 text-indigo-700'
  if (origin === 'Chat 采纳') return 'bg-fuchsia-100 text-fuchsia-700'
  if (origin === '人工') return 'bg-slate-100 text-slate-600'
  if (origin === '通用安全兜底') return 'bg-amber-100 text-amber-700'
  return 'bg-blue-100 text-blue-700'
}

// ---------- 智能开工 Agent（统一入口，真实 AgentRun，DRAFT_SOP 模式） ----------
const agentRunning = ref(false)
const agentError = ref('')
const agentMessage = ref('')
const agentSteps = ref<Array<{ toolName: string; status: string; error: string; kind?: string }>>([])
/** 当前 Agent 步骤归属（sop/disposal/maintenance）：进度显示按类型隔离，避免处置运行误显 SOP 进度。 */
const agentStepsKind = ref('')
const agentFailed = ref(false)
const agentElapsedSeconds = ref(0)
const agentCanceled = ref(false)
const agentResuming = ref(false)
let currentRunId = ''
let pendingToolConfirmations: DataRow[] = []
let agentAbortController: AbortController | null = null
let agentTimer: number | null = null
/** Agent 运行超时（毫秒）：运行约 35-45s，2 分钟未完成视为超时并停止。 */
const AGENT_RUN_TIMEOUT_MS = 120000

/** 任一 Agent（SOP / 处置草案 / 维修历史）运行中：三个入口互斥，不静默并发。 */
const anyAgentRunning = computed(() => agentRunning.value || adoptGenerating.value || maintenanceDrafting.value || agentResuming.value)

/** 互斥提示：另一个 Agent 运行时点击入口给出明确反馈。 */
function warnAgentBusy() {
  ElMessage.warning('另一个 Agent 正在运行（SOP / 处置草案 / 维修历史），请等待完成或先取消。')
}

/** 进行中 run 的本地持久化：离开页面后重进可恢复订阅（仅存元信息，状态以服务端为准）。 */
function activeRunStorageKey() {
  return `aifix.active-run.${orderId.value}`
}

function persistActiveRun(runId: string) {
  try {
    localStorage.setItem(activeRunStorageKey(), JSON.stringify({ runId, updatedAt: Date.now() }))
  } catch {
    /* 忽略存储失败 */
  }
}

function clearActiveRun() {
  try {
    localStorage.removeItem(activeRunStorageKey())
  } catch {
    /* 忽略存储失败 */
  }
}

const agentElapsedText = computed(() => {
  const seconds = agentElapsedSeconds.value
  if (seconds < 60) return `已运行 ${seconds} 秒`
  return `已运行 ${Math.floor(seconds / 60)} 分 ${seconds % 60} 秒`
})

/** 当前 Agent 阶段索引（准备上下文→检索知识→生成草案→风险检查→等待人工确认），用于阶段点指示。 */
const agentPhaseIndex = computed(() => {
  const message = agentMessage.value
  const phaseKeys: Array<[string, number]> = [
    ['准备上下文', 0],
    ['检索知识', 1],
    ['生成草案', 2],
    ['风险检查', 3],
    ['等待人工确认', 4]
  ]
  for (const [key, index] of phaseKeys) {
    if (message.includes(key)) return index
  }
  return agentRunning.value || adoptGenerating.value || maintenanceDrafting.value ? 0 : -1
})

function startAgentTimer() {
  stopAgentTimer()
  agentElapsedSeconds.value = 0
  agentTimer = window.setInterval(() => {
    agentElapsedSeconds.value += 1
  }, 1000)
}

function stopAgentTimer() {
  if (agentTimer !== null) {
    window.clearInterval(agentTimer)
    agentTimer = null
  }
}

/** 取消当前 Agent 运行：调后端取消端点 + 断流 + 清理本地持久化。 */
async function cancelAgentRun() {
  if (!agentRunning.value && !adoptGenerating.value && !maintenanceDrafting.value) return
  agentCanceled.value = true
  const runId = currentRunId
  if (runId) {
    try {
      await api.cancelAgentRun(runId)
    } catch {
      /* 取消失败不阻断前端断流 */
    }
  }
  agentAbortController?.abort()
  clearActiveRun()
}

/** 运行超时反馈：停止当前运行并提示可重试。 */
function armAgentTimeout() {
  window.setTimeout(() => {
    if (agentRunning.value || adoptGenerating.value || maintenanceDrafting.value) {
      agentAbortController?.abort()
      agentError.value = `Agent 运行超时（超过 ${Math.round(AGENT_RUN_TIMEOUT_MS / 1000)} 秒）已停止，可点击重试。`
      agentFailed.value = true
      emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, agentError.value))
    }
  }, AGENT_RUN_TIMEOUT_MS)
}

/** 新建 AbortController 并返回 signal（所有 Agent 流程共用，取消/超时统一生效）。 */
function createAgentAbortSignal() {
  agentAbortController = new AbortController()
  return agentAbortController.signal
}

/** Agent 统一阶段文案：准备上下文 → 检索知识 → 生成草案 → 风险检查 → 等待人工确认 */
const AGENT_PHASES = ['准备上下文', '检索知识', '生成草案', '风险检查', '等待人工确认'] as const

function stepLabel(toolName: string) {
  const labels: Record<string, string> = {
    knowledge_search: '检索维修知识库',
    device_lookup: '查询设备台账',
    sop_lookup: '查询 SOP 标准作业规程',
    work_order_submit: '提交工单（需人工确认）'
  }
  return labels[toolName] || toolName || 'Agent 执行中'
}

function agentPhaseTextForTool(toolName: string, fallback = '生成草案') {
  if (toolName === 'knowledge_search' || toolName === 'device_lookup') return '检索知识'
  if (toolName === 'sop_lookup') return '生成草案'
  return fallback
}

/** 由 SSE 事件构造统一事件载荷（runId/workOrderId/conversationId/status/message/outputSummary）。 */
function agentEventPayload(event: DataRow, message = agentMessage.value): Record<string, unknown> {
  const output = (event.output as DataRow) || {}
  return {
    runId: text(event.runId, currentRunId),
    workOrderId: orderId.value,
    conversationId: text(event.conversationId, embedConversationId.value),
    status: text(event.status, agentRunning.value ? 'RUNNING' : ''),
    message,
    outputSummary: text(event.outputSummary ?? output.outputSummary ?? output.summary, '')
  }
}

/** 派发统一 Agent 事件：同窗口 CustomEvent + 父窗口 postMessage（来源校验由接收方负责）。 */
function emitAgentEvent(type: string, payload: Record<string, unknown>) {
  dispatchAgentEvent(type, payload)
  if (isEmbedded) postAgentEventToParent(type, payload)
}

function agentStepFromEvent(steps: Array<{ toolName: string; status: string; error: string; kind?: string }>, event: DataRow, finished = false) {
  const toolName = text(event.toolName, '')
  const next = steps.filter((step) => step.toolName !== toolName || step.kind !== agentStepsKind.value)
  next.push({
    toolName,
    status: finished && text(event.errorMessage) ? 'error' : finished ? 'done' : 'running',
    error: text(event.errorMessage, ''),
    kind: agentStepsKind.value
  })
  return next
}

/** 将待确认工具操作格式化为可读信息：工具名、操作、参数与状态变更 */
function describeConfirmation(conf: DataRow) {
  const lines: string[] = []
  const toolName = text(conf.toolName, '')
  lines.push(`工具：${toolName ? stepLabel(toolName) : '未知工具'}${toolName ? `（${toolName}）` : ''}`)
  if (text(conf.action)) lines.push(`操作：${conf.action}`)
  if (text(conf.description)) lines.push(`说明：${conf.description}`)
  const args = conf.args
  if (typeof args === 'string' && args.trim()) lines.push(`参数：${args.trim()}`)
  else if (args && typeof args === 'object' && Object.keys(args as object).length) {
    lines.push(
      `参数：${Object.entries(args as Record<string, unknown>)
        .map(([key, value]) => `${key}=${JSON.stringify(value)}`)
        .join('，')}`
    )
  }
  const changes = conf.changes
  if (typeof changes === 'string' && changes.trim()) lines.push(`状态变更：${changes.trim()}`)
  else if (changes && typeof changes === 'object' && Object.keys(changes as object).length) {
    lines.push(
      `状态变更：${Object.entries(changes as Record<string, unknown>)
        .map(([key, value]) => `${key} → ${JSON.stringify(value)}`)
        .join('，')}`
    )
  }
  return lines.join('\n')
}

function fillSopFromAgent(toolResult: DataRow) {
  // toolResults 结构：{toolName, success, data}；data 为工具输出（模板: {content: [...]} / LLM 生成: {content: [...]}）；
  let payload: unknown = toolResult.data ?? toolResult.content ?? toolResult.result
  if (payload && typeof payload === 'object' && 'content' in (payload as object)) {
    payload = (payload as DataRow).content
  }
  if (typeof payload === 'string') {
    try {
      const parsed = JSON.parse(payload)
      if (Array.isArray(parsed)) return parsed
    } catch {
      return []
    }
    return []
  }
  return Array.isArray(payload) ? (payload as DataRow[]) : []
}

/** 统一入口：嵌入详情页与独立详情页共用；从其他页签点击时自动切换到 SOP 页签。 */
function requestSopAgent() {
  if (activeTab.value !== 'sop') selectTab('sop')
  void runAgent()
}

async function runAgent() {
  const current = order.value
  if (!current) return
  if (anyAgentRunning.value) {
    if (!agentRunning.value) warnAgentBusy()
    return
  }
  agentRunning.value = true
  agentStepsKind.value = 'sop'
  agentFailed.value = false
  agentCanceled.value = false
  agentError.value = ''
  agentMessage.value = '准备上下文'
  agentSteps.value = []
  pendingToolConfirmations = []
  const signal = createAgentAbortSignal()
  startAgentTimer()
  armAgentTimeout()
  emitAgentEvent(AGENT_EVENT_STARTED, agentEventPayload({}, '准备上下文'))
  try {
    await api.startAgentRun(
      {
        query: `工单 ${current.id}，${current.device}，${current.type}，${current.fault}。请生成该工单的 SOP 检修步骤与处置建议。`,
        deviceId: current.deviceId ? Number(current.deviceId) : undefined,
        deviceModel: current.type || undefined,
        inspectionLevel: 'A',
        conversationId: embedConversationId.value || undefined,
        workOrderId: orderId.value,
        metadata: {
          workOrderId: orderId.value,
          source: 'work-order-detail',
          mode: 'DRAFT_SOP',
          constraintQuery: current.fault,
          conversationId: embedConversationId.value || ''
        }
      },
      {
        signal,
        onRun: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          agentMessage.value = '准备上下文'
          emitAgentEvent(AGENT_EVENT_STARTED, agentEventPayload(event, '准备上下文'))
        },
        onStepStarted: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          agentMessage.value = agentPhaseTextForTool(text(event.toolName, ''))
          agentSteps.value = agentStepFromEvent(agentSteps.value, event)
          emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event))
        },
        onStepFinished: (event) => {
          currentRunId = text(event.runId, currentRunId)
          agentSteps.value = agentStepFromEvent(agentSteps.value, event, true)
          agentMessage.value = '风险检查'
          emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '风险检查'))
        },
        onConfirmationRequired: (event) => {
          const confirmation = (event.confirmation as DataRow) || {}
          const confirmationId = text(confirmation.confirmationId || event.confirmationId, '')
          if (!confirmationId) return
          pendingToolConfirmations.push({
            id: confirmationId,
            toolName: text(confirmation.toolName || event.toolName, ''),
            action: text(confirmation.action || confirmation.operation || '', ''),
            description: text(confirmation.description || confirmation.message || confirmation.summary || '', ''),
            args: confirmation.args || confirmation.parameters || confirmation.input || '',
            changes: confirmation.changes || confirmation.impact || ''
          })
          agentMessage.value = '等待人工确认'
          emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '等待人工确认'))
        },
        onDone: async (event) => {
          await handleSopRunDone(event)
          clearActiveRun()
        },
        onError: (error) => {
          if ((error as Error)?.name === 'AbortError') {
            agentError.value = agentCanceled.value ? 'Agent 运行已取消。' : 'Agent 运行被中断，可点击重试。'
            agentFailed.value = true
          } else {
            agentError.value = error.message || 'Agent 执行失败'
            agentFailed.value = true
          }
          clearActiveRun()
          emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, agentError.value))
        }
      }
    )
  } catch (error) {
    if ((error as Error)?.name === 'AbortError') {
      agentError.value = agentCanceled.value ? 'Agent 运行已取消。' : 'Agent 运行被中断，可点击重试。'
    } else {
      agentError.value = (error as Error)?.message || 'Agent 启动失败'
    }
    agentFailed.value = true
    clearActiveRun()
    emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, agentError.value))
  } finally {
    agentRunning.value = false
    stopAgentTimer()
    agentAbortController = null
  }
}

/** SOP 草案完成处理（runAgent 与恢复订阅共用）。 */
async function handleSopRunDone(event: DataRow) {
  const output = (event.output as DataRow) || {}
  const toolResults: DataRow[] = Array.isArray(output.toolResults) ? output.toolResults : []
  const sopResult = toolResults.find((item) => String(item.toolName) === 'sop_lookup')
  if (sopResult) {
    const steps = fillSopFromAgent(sopResult)
    const data = (sopResult.data as DataRow) || {}
    const isAiDraft = text(data.source, '') === 'llm_generated'
    if (steps.length && isAiDraft) {
      // AI 在基线之上生成的建议草案 / 基于正式模板生成的复核草案：均展示为「AI 草案」
      const existingCount = sopSteps.value.length
      sopDraftSource.value = 'AI 草案'
      sopDraft.value = steps.map((step) => toSopStep(step as DataRow, 'AI 草案'))
      agentMessage.value = data.baselineMissing
        ? `已生成 ${steps.length} 步 AI 建议草案（当前工单已有 ${existingCount} 步），请预览差异后人工应用。`
        : `已基于正式模板生成 ${steps.length} 步 AI 复核草案（当前工单已有 ${existingCount} 步），请预览差异后人工应用。`
    } else if (data.baselineMissing) {
      agentMessage.value = '未找到正式模板，AI 生成建议草案失败，当前使用通用安全基线；可手动补充步骤或重试。'
    } else if (steps.length) {
      agentMessage.value = `已载入 SOP 模板（${steps.length} 步），可直接执行；如需 AI 复核更新可再次生成。`
    } else {
      agentMessage.value = `未生成 SOP 步骤：${text(sopResult.error, '该设备暂无 SOP 模板，AI 生成失败')}。可先「手动加一步」或到管理员端配置模板。`
    }
  } else {
    agentMessage.value = 'Agent 执行完成，但未返回 SOP 结果，可先「手动加一步」。'
  }
  const pending: string[] = pendingToolConfirmations.length
    ? pendingToolConfirmations.map((item) => String(item.id))
    : (output.pendingConfirmations as string[]) || []
  if (pending.length) {
    agentMessage.value = `${pending.length} 个工具操作等待人工确认...`
    for (const confirmationId of pending) {
      const confirmation = pendingToolConfirmations.find((item) => item.id === confirmationId) || { id: confirmationId }
      const confirmed = await requestConfirm(describeConfirmation(confirmation), {
        title: 'Agent 工具执行确认',
        hint: '确认后才执行真实写操作（如更新工单状态或写入库存），并记录确认人与确认时间；拒绝则跳过该操作。',
        confirmLabel: '确认执行',
        cancelLabel: '拒绝',
        tone: 'primary'
      })
      if (confirmed) await api.confirmTool(confirmationId)
      else await api.rejectTool(confirmationId, '现场人员未确认')
    }
  }
  agentMessage.value = output.degraded && !sopSteps.value.length && !sopDraft.value
    ? 'Agent 完成但部分工具降级，未能生成 SOP 步骤。'
    : output.degraded
      ? 'Agent 完成（部分工具降级），SOP 草案已生成，可预览后应用。'
      : sopDraft.value
        ? 'Agent 已完成，SOP 草案已生成，请预览差异后应用。'
        : 'Agent 已完成，请人工补充 SOP 步骤。'
  if (sopDraft.value) {
    sopDraftRunId.value = currentRunId
    agentMessage.value = '等待人工确认'
    emitAgentEvent(AGENT_EVENT_DRAFT_READY, agentEventPayload(event, '等待人工确认'))
  } else {
    emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '风险检查'))
  }
  await loadAll()
}

/** 维修历史 AI 提炼：真实 AgentRun（DRAFT_MAINTENANCE_EVENT），草案回填表单由人工核对后归档。 */
const maintenanceDrafting = ref(false)
async function runMaintenanceEventDraftAgent() {
  const current = order.value
  if (!current) return
  if (anyAgentRunning.value) {
    if (!maintenanceDrafting.value) warnAgentBusy()
    return
  }
  if (!maintenanceEditable.value) {
    maintenanceHint.value = '请先接单，使工单进入"处理中"状态，再提炼维修历史。'
    return
  }
  maintenanceDrafting.value = true
  agentStepsKind.value = 'maintenance'
  agentCanceled.value = false
  const signal = createAgentAbortSignal()
  startAgentTimer()
  armAgentTimeout()
  try {
    const content = [
      `工单：${current.id}，设备：${current.device}（${current.type}）`,
      `故障现象：${current.fault}`,
      disposal.report.trim() ? `处置内容：${disposal.report.trim()}` : ''
    ].filter(Boolean).join('\n')
    await api.startAgentRun(
      {
        query: content,
        deviceId: current.deviceId ? Number(current.deviceId) : undefined,
        deviceModel: current.type || undefined,
        inspectionLevel: 'A',
        conversationId: embedConversationId.value || undefined,
        workOrderId: orderId.value,
        metadata: {
          workOrderId: orderId.value,
          source: 'work-order-detail',
          mode: 'DRAFT_MAINTENANCE_EVENT',
          constraintQuery: current.fault,
          conversationId: embedConversationId.value || ''
        }
      },
      {
        signal,
        onRun: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          agentMessage.value = '准备上下文'
          emitAgentEvent(AGENT_EVENT_STARTED, agentEventPayload(event, '准备上下文'))
        },
        onStepStarted: (event) => {
          currentRunId = text(event.runId, currentRunId)
          persistActiveRun(currentRunId)
          agentSteps.value = agentStepFromEvent(agentSteps.value, event)
          agentMessage.value = '生成草案'
          emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '生成草案'))
        },
        onStepFinished: (event) => {
          currentRunId = text(event.runId, currentRunId)
          agentSteps.value = agentStepFromEvent(agentSteps.value, event, true)
        },
        onDone: (event) => {
          handleMaintenanceRunDone(event)
          clearActiveRun()
        },
        onError: (error) => {
          if ((error as Error)?.name !== 'AbortError') {
            maintenanceHint.value = error.message || '维修历史提炼失败'
            emitAgentEvent(AGENT_EVENT_FAILED, agentEventPayload({}, maintenanceHint.value))
          }
          clearActiveRun()
        }
      }
    )
  } catch (error) {
    if ((error as Error)?.name !== 'AbortError') {
      maintenanceHint.value = (error as Error)?.message || '维修历史提炼失败'
    }
    clearActiveRun()
  } finally {
    maintenanceDrafting.value = false
    stopAgentTimer()
    agentAbortController = null
  }
}

/** 维修历史草案完成处理（runMaintenanceEventDraftAgent 与恢复订阅共用）。 */
function handleMaintenanceRunDone(event: DataRow) {
  const output = (event.output as DataRow) || {}
  const draft = output.draft as DataRow | undefined
  if (draft && text(draft.failureMode, '') && text(draft.repairAction, '')) {
    maintenance.failureMode = text(draft.failureMode, maintenance.failureMode)
    maintenance.failureComponent = text(draft.failureComponent, maintenance.failureComponent)
    maintenance.rootCause = text(draft.rootCause, maintenance.rootCause)
    maintenance.repairAction = text(draft.repairAction, maintenance.repairAction)
    maintenance.effectiveness = text(draft.effectiveness, 'RESOLVED')
    maintenance.repeatFailure = Boolean(draft.repeatFailure)
    maintenanceHint.value = 'AI 已提炼维修历史草案，请人工核对后点击「保存维修历史」。'
    ElMessage.success('AI 已提炼维修历史草案，请核对后保存。')
  } else {
    maintenanceHint.value = 'AI 未能提炼有效维修历史草案，请手动填写。'
  }
  emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '等待人工确认'))
}

/** 恢复进行中的 Agent run（离开页面后重进）：按 run 的 mode 复用对应完成处理。 */
async function resumeAgentRun(runId: string) {
  if (!runId || agentRunning.value || adoptGenerating.value || maintenanceDrafting.value || agentResuming.value) return
  agentResuming.value = true
  agentRunning.value = true
  agentFailed.value = false
  agentCanceled.value = false
  agentMessage.value = '恢复 Agent 运行...'
  agentSteps.value = []
  const signal = createAgentAbortSignal()
  startAgentTimer()
  try {
    await api.streamAgentRunById(runId, {
      signal,
      onRun: (event) => {
        currentRunId = text(event.runId, runId)
        persistActiveRun(currentRunId)
        agentMessage.value = '准备上下文'
        emitAgentEvent(AGENT_EVENT_STARTED, agentEventPayload(event, '准备上下文'))
      },
      onStepStarted: (event) => {
        currentRunId = text(event.runId, runId)
        agentMessage.value = agentPhaseTextForTool(text(event.toolName, ''), agentMessage.value)
        agentSteps.value = agentStepFromEvent(agentSteps.value, event)
        emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event))
      },
      onStepFinished: (event) => {
        currentRunId = text(event.runId, runId)
        agentSteps.value = agentStepFromEvent(agentSteps.value, event, true)
      },
      onConfirmationRequired: (event) => {
        const confirmation = (event.confirmation as DataRow) || {}
        const confirmationId = text(confirmation.confirmationId || event.confirmationId, '')
        if (!confirmationId) return
        pendingToolConfirmations.push({
          id: confirmationId,
          toolName: text(confirmation.toolName || event.toolName, ''),
          action: text(confirmation.action || confirmation.operation || '', ''),
          description: text(confirmation.description || confirmation.message || confirmation.summary || '', ''),
          args: confirmation.args || confirmation.parameters || confirmation.input || '',
          changes: confirmation.changes || confirmation.impact || ''
        })
        agentMessage.value = '等待人工确认'
        emitAgentEvent(AGENT_EVENT_PROGRESS, agentEventPayload(event, '等待人工确认'))
      },
      onDone: async (event) => {
        const mode = text((event.output as DataRow)?.draftMode, '')
        if (mode === 'DRAFT_DISPOSAL') handleDisposalRunDone(event)
        else if (mode === 'DRAFT_MAINTENANCE_EVENT') handleMaintenanceRunDone(event)
        else await handleSopRunDone(event)
        clearActiveRun()
      },
      onError: (error) => {
        if ((error as Error)?.name !== 'AbortError') {
          agentError.value = `恢复 Agent 运行失败：${error.message || '未知错误'}`
          agentFailed.value = true
        }
        clearActiveRun()
      }
    })
  } catch (error) {
    if ((error as Error)?.name !== 'AbortError') {
      agentError.value = (error as Error)?.message || '恢复 Agent 运行失败'
      agentFailed.value = true
    }
    clearActiveRun()
  } finally {
    agentResuming.value = false
    agentRunning.value = false
    stopAgentTimer()
    agentAbortController = null
  }
}

/** 页面加载完成后检查进行中的 run（本地持久化优先，其次服务端查询）。 */
async function restoreActiveRun() {
  try {
    const raw = localStorage.getItem(activeRunStorageKey())
    if (raw) {
      const payload = JSON.parse(raw) as { runId?: string }
      if (payload.runId) {
        void resumeAgentRun(payload.runId)
        return
      }
    }
  } catch {
    /* 忽略解析失败 */
  }
  try {
    const rows = rowsOf(await api.listActiveAgentRuns(orderId.value))
    if (rows.length) {
      const runId = text(rows[0].runId, '')
      if (runId) void resumeAgentRun(runId)
    }
  } catch {
    /* 查询失败不阻断页面 */
  }
}

/** 接收 Agent 草案事件（Chat 采纳 / 详情页自身生成的 draft-ready 广播）：
 *  按 run 的 draftMode 分流——处置草案（DRAFT_DISPOSAL）只进入处置表单，绝不写入 sopDraft，
 *  避免"处置 agent 完成后 SOP 草案被覆盖"的误更新。 */
async function handleAgentDraftReady(payload: { runId?: string; workOrderId?: string }) {
  const targetId = String(payload.workOrderId ?? '')
  if (!targetId || targetId !== orderId.value) return
  const runId = String(payload.runId ?? '')
  if (!runId) return
  try {
    const detail = (unwrap(await api.getAgentRun(runId)) as DataRow) || {}
    const output = (detail.outputJson ? JSON.parse(String(detail.outputJson)) : {}) as DataRow
    const draft = output.draft as DataRow | undefined
    if (!draft || typeof draft !== 'object') return
    const mode = text(output.draftMode, '')
    const steps = Array.isArray(draft.steps) ? draft.steps : []
    const isDisposal = mode === 'DRAFT_DISPOSAL'
      || Boolean(text(draft.cause, '') || text(draft.materials, '') || text(draft.riskReminder, ''))
    if (isDisposal) {
      // 处置草案：只设置处置表单预览，不触碰 SOP
      disposalDraft.value = {
        cause: text(draft.cause, ''),
        steps: draft.steps ?? '',
        materials: text(draft.materials, ''),
        riskReminder: text(draft.riskReminder, '')
      }
      disposalDraftRunId.value = runId
      disposalDraftId.value = text(output.draftId, `draft-${runId}`)
      disposalDraftSource.value = 'Chat 采纳'
      agentMessage.value = '收到处置草案，请在「处置与归档」页签预览后应用到处置记录。'
      selectTab('report')
    } else if (steps.length) {
      // SOP 草案（DRAFT_SOP 产物）
      sopDraftSource.value = 'Chat 采纳'
      sopDraftRunId.value = runId
      sopDraft.value = (steps as DataRow[]).map((step) => toSopStep(step as DataRow, 'Chat 采纳'))
      agentMessage.value = `收到 Chat 采纳草案（${steps.length} 步），请预览差异后人工应用。`
      selectTab('sop')
    }
    ElMessage.info('收到新的 Agent 草案，请在详情页预览差异后应用。')
  } catch {
    ElMessage.warning('草案读取失败，可稍后重试。')
  }
}

/** 打开页面时检查本地待应用草案引用（Chat 跨窗口兜底通道）。 */
function checkPendingDraftOnLoad() {
  try {
    const raw = localStorage.getItem(agentPendingDraftKey(orderId.value))
    if (!raw) return
    const payload = JSON.parse(raw) as { runId?: string; workOrderId?: string }
    if (payload.runId) void handleAgentDraftReady(payload)
  } catch {
    /* 忽略解析失败 */
  }
}

// ---------- 生命周期 ----------
watch(() => route.fullPath, () => {
  activeTab.value = 'sop'
  void loadAll()
})

/** 外部工单更新事件（工作台 Chat 采纳 / 其他窗口更新）：命中当前工单时防抖刷新，消除短时数据不一致。 */
function handleExternalWorkOrderUpdated(workOrderId?: string) {
  if (!workOrderId || !orderId.value) return
  if (String(workOrderId) !== orderId.value) return
  if (workOrderReloadTimer) {
    window.clearTimeout(workOrderReloadTimer)
  }
  workOrderReloadTimer = window.setTimeout(() => {
    workOrderReloadTimer = null
    void loadAll()
  }, 400)
}

let workOrderReloadTimer: number | null = null

function handleWorkOrderUpdateMessage(event: MessageEvent) {
  if (!isTrustedAgentMessage(event)) return
  const parsed = parseAgentEventData(event.data)
  if (!parsed) return
  if (parsed.type === 'aifix:work-order-updated') {
    handleExternalWorkOrderUpdated(parsed.payload.workOrderId)
    return
  }
  if (parsed.type === AGENT_EVENT_DRAFT_READY) {
    void handleAgentDraftReady(parsed.payload)
  }
}

function handleWorkOrderUpdateStorage(event: StorageEvent) {
  if (event.key === 'aifix.work-order-updated' && event.newValue) {
    try {
      const payload = JSON.parse(event.newValue) as { workOrderId?: string }
      handleExternalWorkOrderUpdated(payload.workOrderId)
    } catch {
      /* 忽略解析失败 */
    }
    return
  }
  if (event.key === agentPendingDraftKey(orderId.value) && event.newValue) {
    try {
      const payload = JSON.parse(event.newValue) as { runId?: string; workOrderId?: string }
      if (payload.runId) void handleAgentDraftReady(payload)
    } catch {
      /* 忽略解析失败 */
    }
  }
}

function handleAgentEventCustom(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const detail = event.detail
  const parsed = parseAgentEventData(detail)
  if (!parsed) return
  if (parsed.type === AGENT_EVENT_DRAFT_READY) {
    void handleAgentDraftReady(parsed.payload)
  }
}

onMounted(() => {
  void loadAll()
  window.addEventListener('message', handleWorkOrderUpdateMessage)
  window.addEventListener('storage', handleWorkOrderUpdateStorage)
  window.addEventListener(AGENT_EVENT_DRAFT_READY, handleAgentEventCustom)
  checkPendingDraftOnLoad()
  void restoreActiveRun()
})

onBeforeUnmount(() => {
  // 离开页面：只断订阅与计时，不取消后端 run（可重进恢复）；记录 runId 供恢复。
  if (currentRunId && (agentRunning.value || adoptGenerating.value || maintenanceDrafting.value)) {
    persistActiveRun(currentRunId)
  }
  stopAgentTimer()
  agentAbortController?.abort()
  if (workOrderReloadTimer) {
    window.clearTimeout(workOrderReloadTimer)
  }
  window.removeEventListener('message', handleWorkOrderUpdateMessage)
  window.removeEventListener('storage', handleWorkOrderUpdateStorage)
  window.removeEventListener(AGENT_EVENT_DRAFT_READY, handleAgentEventCustom)
  if (isEmbedded) parent?.postMessage?.({ type: 'aifix:workorder-detail-closed' }, '*')
})
</script>

<style scoped>
/* 本页为浅色界面，强制表单控件按浅色渲染，避免全局 color-scheme: dark 导致输入框黑底 */
.wo-detail-page {
  color-scheme: light;
}

/* Tab 横向溢出提示：移动端右侧渐隐，隐藏滚动条 */
.wo-tabs-bar {
  scrollbar-width: none;
}
.wo-tabs-bar::-webkit-scrollbar {
  display: none;
}
@media (max-width: 640px) {
  .wo-tabs-bar {
    mask-image: linear-gradient(90deg, #000 12px, #000 calc(100% - 28px), transparent);
  }
}

.wo-line-clamp {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

@keyframes pulseGlow {
  0%, 100% { box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.35); }
  50% { box-shadow: 0 0 0 8px rgba(37, 99, 235, 0); }
}
.highlight-glow {
  animation: pulseGlow 1.2s ease-in-out 2;
}

/* ===== 悬浮卡片：安全与许可 / 关联知识 / 工单流水（居中浮层，不挤压 iframe 内容） ===== */
.wo-drawer-backdrop {
  position: fixed;
  inset: 0;
  z-index: 50;
  background: rgba(15, 23, 42, 0.4);
  animation: woDrawerFadeIn 0.18s ease-out;
}
@keyframes woDrawerFadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}
.wo-drawer-panel {
  position: absolute;
  top: 50%;
  left: 50%;
  display: flex;
  width: min(620px, 92vw);
  max-height: min(86vh, 860px);
  flex-direction: column;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 24px 64px rgba(15, 23, 42, 0.28);
  animation: woDrawerPopIn 0.22s ease-out;
  transform: translate(-50%, -50%);
}
@keyframes woDrawerPopIn {
  from { transform: translate(-50%, -45%); opacity: 0.4; }
  to { transform: translate(-50%, -50%); opacity: 1; }
}
.wo-drawer-header {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid oklch(0.92 0.01 250);
  border-radius: 14px 14px 0 0;
  padding: 14px 16px;
  background: oklch(0.985 0.004 250);
}
.wo-drawer-close {
  display: inline-flex;
  width: 30px;
  height: 30px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: oklch(0.5 0.02 250);
  cursor: pointer;
}
.wo-drawer-close:hover {
  background: oklch(0.93 0.012 250);
  color: oklch(0.4 0.1 260);
}
.wo-drawer-body {
  flex: 1 1 auto;
  overflow-y: auto;
  border-radius: 0 0 14px 14px;
}
.wo-loto-footer {
  display: grid;
  flex: 0 0 auto;
  gap: 8px;
  border-top: 1px solid oklch(0.9 0.04 80);
  background: #fffaf0;
  padding: 10px 16px 12px;
  box-shadow: 0 -8px 18px rgba(120, 78, 12, 0.08);
}
.wo-loto-footer-hint {
  margin: 0;
  color: #6b7280;
  font-size: 11px;
  line-height: 1.45;
}
</style>
