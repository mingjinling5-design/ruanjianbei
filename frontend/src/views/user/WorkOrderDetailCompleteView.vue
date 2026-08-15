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
                v-if="isEmbedded"
                type="button"
                class="flex items-center gap-1.5 rounded-lg bg-gradient-to-r from-indigo-600 to-blue-600 px-4 py-2.5 text-xs font-bold text-white shadow-xs transition-all hover:from-indigo-700 hover:to-blue-700"
                :disabled="formLocked || agentRunning"
                @click="runAgent"
              >
                <i class="fa-solid fa-wand-magic-sparkles text-amber-300"></i>
                <span>{{ agentRunning ? 'AI 规划中…' : 'AI 开工规划' }}</span>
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
        </section>

        <!-- 双栏工作区 -->
        <div class="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <!-- 左侧：Tab 业务工作区 -->
          <div class="space-y-4 lg:col-span-2">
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
                      <h3 class="text-xs font-bold text-slate-800">{{ sopTemplate ? `已载入规程：《${sopTemplateTitle}》` : 'SOP 标准作业指导规程' }}</h3>
                      <span class="rounded-full border border-blue-200 bg-white px-2 py-0.5 text-[10px] font-bold text-blue-700">
                        必填 {{ sopRequiredCompleted }}/{{ sopRequiredTotal }}
                      </span>
                    </div>
                    <p class="text-[11px] text-slate-500">先执行并记录现场步骤；全部必填项、安全确认和实测参数完成后，才能提交完成记录。</p>
                  </div>
                </div>
                <div class="flex items-center gap-2">
                  <button
                    type="button"
                    class="flex items-center gap-1.5 rounded-lg border border-blue-200 bg-blue-50 px-3 py-1.5 text-xs font-bold text-blue-700 transition-colors hover:bg-blue-100"
                    :disabled="formLocked || agentRunning"
                    @click="runAgent"
                  >
                    <i class="fa-solid fa-sparkles text-blue-600"></i>
                    <span>{{ agentRunning ? '生成中…' : '生成排查 SOP' }}</span>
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
                <p v-if="agentMessage" class="text-[10px] text-slate-400">{{ agentMessage }}</p>
                <p v-if="agentError" class="text-[10px] text-red-500">{{ agentError }}</p>
              </div>
              </template>

              <!-- 状态C：规程已回填就绪 -->
              <template v-else>
              <div class="space-y-4" :class="{ 'highlight-glow border-blue-500': justGenerated }">
                <!-- 合规安全提醒 -->
                <div v-if="sopComplianceTip" class="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50/80 p-3 text-xs text-amber-900">
                  <i class="fa-solid fa-triangle-exclamation mt-0.5 text-sm text-amber-600"></i>
                  <div><strong>安全前置规程</strong> {{ sopComplianceTip }}</div>
                </div>

                <!-- Agent 内联实时进度 -->
                <div v-if="agentRunning || agentSteps.length" class="space-y-1.5 rounded-lg border border-indigo-100 bg-indigo-50/40 p-3 text-xs">
                  <p v-for="(step, index) in agentSteps" :key="index" class="flex items-center gap-2 text-indigo-700">
                    <i v-if="step.status === 'running'" class="fa-solid fa-spinner fa-spin"></i>
                    <i v-else-if="step.status === 'done'" class="fa-solid fa-check text-emerald-600"></i>
                    <i v-else class="fa-solid fa-circle text-[6px] text-indigo-300"></i>
                    <span>{{ stepLabel(step.toolName) }}</span>
                    <span v-if="step.error" class="text-red-500">{{ step.error }}</span>
                  </p>
                  <p v-if="agentMessage" class="text-indigo-700">{{ agentMessage }}</p>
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
                      <span
                        class="rounded px-2 py-0.5 text-[10px] font-bold"
                        :class="step.risk === '高' ? 'bg-rose-100 text-rose-700' : step.required ? 'bg-blue-100 text-blue-700' : 'bg-slate-100 text-slate-600'"
                      >
                        {{ step.risk === '高' ? '强制前置' : step.required ? '必填步骤' : '人工补充' }}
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
                  <h3 class="text-xs font-bold text-slate-900">检修处置说明与根本原因归档</h3>
                  <p class="text-[11px] text-slate-400">完整记录将沉淀入设备健康台账与专家知识图谱</p>
                </div>
                <button
                  type="button"
                  class="flex items-center gap-1.5 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-bold text-indigo-700 transition-all hover:bg-indigo-100"
                  :disabled="formLocked || adoptGenerating"
                  @click="generateAdoptDraft"
                >
                  <i class="fa-solid fa-wand-magic-sparkles text-indigo-600"></i>
                  <span>{{ adoptGenerating ? 'AI 生成中...' : 'AI 自动提炼处置草案' }}</span>
                </button>
              </div>

              <div class="grid grid-cols-1 gap-3 text-xs sm:grid-cols-2">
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
                      实际维修过程与复测结果描述
                      <span v-if="aiFilled" class="ml-1 rounded border border-indigo-200 bg-indigo-50 px-1.5 py-0.5 text-[10px] font-normal text-indigo-600">AI 大模型已自动填报</span>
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
                    v-model="disposal.report"
                    rows="4"
                    class="w-full rounded-lg border border-slate-300 p-3 text-xs leading-relaxed text-slate-800 outline-none focus:border-blue-500 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="输入具体的检修处置措施、更换备件规格批号、复测数据等，或点击右上角 AI 生成草案"
                    :disabled="formLocked"
                  ></textarea>
                </div>

                <div class="sm:col-span-2 flex items-center justify-between gap-3 border-t border-slate-100 pt-2">
                  <p class="text-[11px] leading-5 text-slate-500">
                    <i class="fa-solid fa-circle-info mr-1 text-blue-500"></i>
                    工单验收与知识沉淀相互独立；需要沉淀经验时，请使用下方「提交知识经验审核」。
                  </p>
                  <button type="button" class="text-xs text-slate-400 hover:text-slate-600" :disabled="formLocked" @click="disposal.report = ''">清空重写</button>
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

              <!-- 故障与维修历史归档 -->
              <div class="rounded-lg border border-blue-100 bg-blue-50/30 p-4">
                <div class="mb-3 flex items-center justify-between">
                  <h4 class="flex items-center gap-2 text-xs font-bold text-slate-900">
                    <i class="fa-solid fa-clock-rotate-left text-blue-600"></i>
                    <span>故障与维修历史归档（MTBF / MTTR / 停机 / 重复故障率）</span>
                  </h4>
                  <button
                    type="button"
                    class="rounded-lg bg-blue-600 px-4 py-2 text-xs font-bold text-white disabled:cursor-not-allowed disabled:bg-slate-400"
                    :disabled="!maintenanceEditable || actionBusy"
                    @click="saveMaintenanceEvent"
                  >
                    <i class="fa-solid fa-box-archive mr-1.5"></i>归档维修历史
                  </button>
                </div>
                <div class="grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
                  <input
                    v-model="maintenance.failureMode"
                    class="rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="故障模式，如轴承振动"
                    :disabled="!maintenanceEditable"
                  />
                  <input
                    v-model="maintenance.failureComponent"
                    class="rounded-lg border border-blue-100 bg-white px-3 py-2 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
                    placeholder="故障部件"
                    :disabled="!maintenanceEditable"
                  />
                  <textarea
                    v-model="maintenance.rootCause"
                    class="h-16 rounded-lg border border-blue-100 bg-white p-3 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400 sm:col-span-2"
                    placeholder="根本原因"
                    :disabled="!maintenanceEditable"
                  ></textarea>
                  <textarea
                    v-model="maintenance.repairAction"
                    class="h-16 rounded-lg border border-blue-100 bg-white p-3 text-xs disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400 sm:col-span-2"
                    placeholder="维修动作与复测结果"
                    :disabled="!maintenanceEditable"
                  ></textarea>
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
                  <label class="flex items-center gap-2 text-xs text-gray-600">
                    <input v-model="maintenance.repeatFailure" type="checkbox" class="disabled:cursor-not-allowed" :disabled="!maintenanceEditable" />
                    属于重复故障
                  </label>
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

          <!-- 右侧：辅助上下文与智能支撑 -->
          <div class="space-y-4">
            <!-- LOTO 安全作业许可 -->
            <section class="space-y-3 rounded-xl border p-4 shadow-xs" :class="permitPanelClass">
              <div class="flex items-center justify-between border-b border-amber-200/60 pb-2.5">
                <div class="flex items-center gap-2">
                  <i class="fa-solid fa-shield-halved text-amber-600"></i>
                  <h3 class="text-xs font-bold uppercase tracking-wide text-amber-950">安全作业许可 (LOTO)</h3>
                </div>
                <span class="rounded border px-2 py-0.5 text-[10px] font-bold" :class="permitStatusClass">{{ permitStatus }}</span>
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
                  <label class="flex cursor-pointer items-start gap-2 rounded-lg border border-amber-200 bg-white/80 p-2.5 text-[11px] leading-5 text-amber-950">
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
                <input v-model="permitForm.evidence" type="text" placeholder="现场照片URL或证据说明" class="w-full rounded border border-amber-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 outline-none" />
                <button
                  type="button"
                  class="w-full rounded bg-amber-600 py-2.5 text-xs font-bold text-white transition-colors hover:bg-amber-700 disabled:cursor-not-allowed disabled:bg-slate-300"
                  :disabled="actionBusy"
                  @click="submitPermit"
                >
                  {{ permitSubmitLabel }}
                </button>
              </template>
              <p class="text-[11px] leading-5 text-gray-500">{{ permitHint }}</p>
            </section>

            <!-- RAG 知识图谱与图纸推送 -->
            <section class="space-y-3 rounded-xl border border-slate-200/90 bg-white p-4 shadow-xs">
              <div class="flex items-center justify-between border-b border-slate-100 pb-2">
                <h3 class="flex items-center gap-2 text-xs font-bold text-slate-900">
                  <i class="fa-solid fa-book-bookmark text-blue-600"></i>
                  <span>RAG 知识图谱与图纸推送</span>
                </h3>
                <span class="rounded bg-blue-50 px-1.5 py-0.5 text-[10px] font-bold text-blue-700">命中 {{ knowledgeLinks.length }} 条</span>
              </div>
              <div class="space-y-2 text-xs">
                <a
                  v-for="item in knowledgeLinks"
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
              </div>
            </section>

            <!-- 工单处置全景流水 -->
            <section class="space-y-3 rounded-xl border border-slate-200/90 bg-white p-4 shadow-xs">
              <div class="flex items-center justify-between border-b border-slate-100 pb-2">
                <h3 class="flex items-center gap-2 text-xs font-bold text-slate-900">
                  <i class="fa-solid fa-timeline text-blue-600"></i>
                  <span>工单处置全景流水</span>
                </h3>
                <span class="font-mono text-[10px] text-slate-400">{{ flowStepIndicator }}</span>
              </div>
              <div class="relative space-y-4 pl-3 text-xs before:absolute before:bottom-3 before:left-4 before:top-2 before:w-0.5 before:bg-slate-200">
                <div v-for="(node, index) in flowNodes" :key="index" class="relative flex items-start gap-3">
                  <span class="mt-0.5 h-3 w-3 shrink-0 rounded-full ring-4" :class="node.dotClass"></span>
                  <div>
                    <b class="block" :class="node.titleClass">{{ node.title }}</b>
                    <span class="text-[10px]" :class="node.subClass">{{ node.sub }}</span>
                  </div>
                </div>
              </div>

              <!-- 派工 / 接单记录 -->
              <div v-if="assignmentHistory.length" class="border-t border-slate-100 pt-3">
                <p class="mb-2 text-[11px] font-bold text-slate-500"><i class="fa-solid fa-user-check mr-1 text-blue-500"></i>派工 / 接单记录</p>
                <div class="space-y-1.5">
                  <p v-for="(row, index) in assignmentHistory" :key="index" class="flex flex-wrap items-center gap-x-2 text-[11px] text-slate-500">
                    <span class="font-mono text-slate-400">{{ row.createdAt || row.time || '--' }}</span>
                    <b class="text-slate-600">{{ row.operatorName || row.operator || row.assignee || '系统' }}</b>
                    <span>{{ row.action || row.operation || '派工' }}</span>
                    <template v-if="row.detail || row.comment"><span class="truncate text-slate-400">（{{ row.detail || row.comment }}）</span></template>
                  </p>
                </div>
              </div>
            </section>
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
import { normalizeWorkOrderDisplayRow, type WorkOrderDisplayRow } from '@/services/workOrderStatus'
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
/** 工作台 Chat 会话透传：详情页 AI 开工规划与 Chat 共用同一 conversationId，形成统一审计链路。 */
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
      loadWorkOrderSpareParts()
    ])
    const failed = results.filter((result) => result.status === 'rejected')
    if (failed.length) {
      console.warn('工单详情部分辅助数据加载失败：', failed.map((result) => (result.reason as Error)?.message))
    }
    updateMaintenanceForm()
    syncPhotoWall()
  } catch (error) {
    order.value = {} as OrderRow
    loadError.value = (error as Error)?.message || '工单详情加载失败，请检查网络后重试。'
  } finally {
    loading.value = false
  }
}

const { refreshNow } = useAutoRefresh(loadAll)

function goToTaskCenter() {
  if (parent && parent !== window) {
    parent.postMessage({ type: 'aifix:open-workbench-route', route: '任务中心.html#orders' }, '*')
    return
  }
  router.push('/user/tasks')
}

// ---------- 状态驱劀UI ----------
const formLocked = computed(() => ['待确认', '已关闭'].includes(order.value?.status || ''))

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
  await updateStatus('处理中')
  ElMessage.success('已撤回至处理中状态，可继续补充实测数据与照片。')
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
  if (sopSteps.value.some((step) => step.risk === '高') && permitStatusRaw.value !== 'CLOSED') {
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

// ---------- 处置说明一AI 草案 ----------
const disposal = reactive({
  failurePart: '',
  failureMode: '机械磨损 / 密封垫圈老化失效',
  report: ''
})
const aiFilled = ref(false)
const adoptGenerating = ref(false)

async function generateAdoptDraft() {
  const current = order.value
  if (!current || adoptGenerating.value) return
  adoptGenerating.value = true
  aiFilled.value = false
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
    const response = await api.generateWorkOrderAdoptDraft(orderId.value, { content, sources })
    const draft = (response as unknown as { draft?: { cause: string; steps: string; materials: string; riskReminder: string } })?.draft
    if (draft) {
      const parts: string[] = []
      if (draft.cause) parts.push(`【故障原因】${draft.cause.trim()}`)
      if (draft.steps) parts.push(`【处置措施】${draft.steps.trim()}`)
      if (draft.materials) parts.push(`【更换耗材】${draft.materials.trim()}`)
      if (draft.riskReminder) parts.push(`【风险提醒】${draft.riskReminder.trim()}`)
      if (parts.length) {
        disposal.report = parts.join('\n')
        if (draft.cause && !disposal.failurePart) disposal.failurePart = draft.cause.trim()
        aiFilled.value = true
        ElMessage.success('AI 已生成处置草案并回填，可人工修改。')
      } else {
        ElMessage.info('AI 未生成有效草案，请手动填写。')
      }
    } else {
      ElMessage.info('AI 未生成有效草案，请手动填写。')
    }
  } catch (error) {
    ElMessage.error((error as Error)?.message || '草稿生成失败，请稍后重试')
  } finally {
    adoptGenerating.value = false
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
  completed: boolean
  safetyConfirmed: boolean
  safetyChecksDone: Record<string, boolean>
  note: string
  measurements: Record<string, string>
}

const sopSteps = ref<SopStep[]>([])
const sopTemplate = ref<DataRow | null>(null)
const sopSaving = ref(false)
const sopHint = ref('正在加载设备 SOP 模板...')
const sopComplianceTip = ref('')
const justGenerated = ref(false)
const sopDraft = ref<SopStep[] | null>(null)
const sopDraftSource = ref('模板')
const sopUndoStack = ref<SopStep[][]>([])

const sopTemplateTitle = computed(() => text(sopTemplate.value?.title, 'SOP 标准作业指导书'))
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
function toSopStep(step: DataRow | string): SopStep {
  if (typeof step === 'string') {
    return {
      id: `step-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      title: step.trim() || '未命名步骤',
      content: '',
      risk: '',
      required: false,
      safetyChecks: [],
      measurementFields: [],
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
    completed: Boolean(step.completed),
    safetyConfirmed: Boolean(step.safetyConfirmed),
    safetyChecksDone: (step.safetyChecksDone as Record<string, boolean>) || {},
    note: text(step.note),
    measurements: (step.measurements as Record<string, string>) || {}
  }
}

/** 将当前 SOP 步骤持久化到工单 aiSteps 字段（刷新后可恢复），失败时明确提示 */
async function persistSopSteps() {
  if (!order.value) return false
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
    sopSteps.value = aiSteps.map((step) => toSopStep(step as DataRow))
    sopHint.value = '已恢复本工单保存的 SOP 检修步骤。'
    const highRisk = sopSteps.value.find((step) => step.risk === '高')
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
  if (restoreSopFromWorkOrder()) return
  const deviceModel = text(current.type, '')
  if (!deviceModel) {
    sopHint.value = '工单未关联设备型号，无法加载 SOP 模板，可手动添加步骤。'
    return
  }
  let template: DataRow | null = null
  for (const level of ['A', 'B']) {
    try {
      const data = unwrap(await api.getSopTemplate({ deviceModel, inspectionLevel: level }))
      template = (data as DataRow) || null
      if (template) break
    } catch {
      // 该级别无模板，尝试下一级别
    }
  }
  sopTemplate.value = template
  if (!template) {
    sopHint.value = '管理员尚未为该设备配置 SOP 模板，可手动添加步骤或使用 AI 开工规划。'
    return
  }
  let steps: DataRow[] = []
  try {
    steps = JSON.parse(text(template.contentJson, '[]'))
  } catch {
    steps = []
  }
  sopSteps.value = steps.map((step: DataRow) => ({
    id: text(step.id, `step-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`),
    title: text(step.title, '未命名步骤'),
    content: text(step.content, ''),
    risk: text(step.risk),
    required: step.required !== false,
    safetyChecks: Array.isArray(step.safetyChecks) ? (step.safetyChecks as string[]) : [],
    measurementFields: Array.isArray(step.measurementFields) ? (step.measurementFields as Array<{ name: string; unit: string; required?: boolean }>) : [],
    completed: false,
    safetyConfirmed: false,
    safetyChecksDone: {},
    note: '',
    measurements: {}
  }))
  const highRisk = sopSteps.value.find((step) => step.risk === '高')
  sopComplianceTip.value = highRisk
    ? `本流程含高风险步骤《${highRisk.title}》：操作前必须完成停机、断电与挂牌上锁，严禁带压带温拆装。`
    : '操作前请确认设备状态与现场风险，必要时先停机、断电并挂牌隔离。'
  sopHint.value = `已加载模板《${sopTemplateTitle.value}》，完成必填步骤后提交执行记录。`
}

function addSopStep() {
  sopSteps.value.push({
    id: `manual-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    title: `新增步骤：现场自定义排查步骤${sopSteps.value.length + 1}`,
    content: '',
    required: false,
    safetyChecks: [],
    measurementFields: [],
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

/** 应用 Agent 草案：应用前保留当前步骤用于撤销 */
function applySopDraft() {
  if (!sopDraft.value) return
  if (sopSteps.value.length) sopUndoStack.value.push(cloneSopSteps(sopSteps.value))
  sopSteps.value = cloneSopSteps(sopDraft.value)
  const count = sopSteps.value.length
  sopDraft.value = null
  sopHint.value = `已应用 Agent 生成的 ${count} 步 SOP 草案，可继续人工调整后提交执行记录。`
  justGenerated.value = true
  window.setTimeout(() => {
    justGenerated.value = false
  }, 2200)
  void persistSopSteps()
}

function abandonSopDraft() {
  sopDraft.value = null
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
  const template = sopTemplate.value
  if (!current || sopSaving.value || !sopSteps.value.length) return
  const issues = sopCompletionIssues()
  if (issues.length) {
    sopHint.value = `暂不能提交 SOP 完成记录：${issues.join('；')}。`
    ElMessage.warning('请先完成全部必填 SOP 项。')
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
      templateId: template ? Number(template.id) : undefined,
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

// ---------- 维修历史归档 ----------
const maintenance = reactive({
  failureMode: '',
  failureComponent: '',
  rootCause: '',
  repairAction: '',
  downtimeStartedAt: '',
  restoredAt: '',
  repairStartedAt: '',
  repairCompletedAt: '',
  effectiveness: 'RESOLVED',
  repeatFailure: false
})
const maintenanceHint = ref('请先接单，使工单进入"处理中"状态，再填写并归档维修历史。')
const maintenanceEditable = computed(() => order.value?.status === '处理中' && Boolean(order.value?.acceptedAt))

function toDateTimeLocal(value: unknown) {
  const raw = String(value ?? '').trim().replace(' ', 'T')
  if (!raw || /^000[0-1]-/.test(raw)) return ''
  const match = raw.match(/^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2})/)
  return match ? match[1] : ''
}

function updateMaintenanceForm() {
  const event = (order.value?.maintenanceEvent as DataRow) || (order.value?.maintenance_event as DataRow)
  if (!event) {
    maintenanceHint.value = maintenanceEditable.value
      ? '工单已接单并进入处理中，请填写维修结果后归档维修历史。'
      : '请先接单，使工单进入"处理中"状态，再填写并归档维修历史。'
    return
  }
  maintenance.failureMode = text(event.failureMode || event.failure_mode)
  maintenance.failureComponent = text(event.failureComponent || event.failure_component)
  maintenance.rootCause = text(event.rootCause || event.root_cause)
  maintenance.repairAction = text(event.repairAction || event.repair_action)
  maintenance.downtimeStartedAt = toDateTimeLocal(event.downtimeStartedAt || event.downtime_started_at)
  maintenance.restoredAt = toDateTimeLocal(event.restoredAt || event.restored_at)
  maintenance.repairStartedAt = toDateTimeLocal(event.repairStartedAt || event.repair_started_at)
  maintenance.repairCompletedAt = toDateTimeLocal(event.repairCompletedAt || event.repair_completed_at)
  maintenance.effectiveness = text(event.effectiveness, 'RESOLVED')
  maintenance.repeatFailure = Boolean(event.repeatFailure || event.repeat_failure) || Number(event.repeat_failure) === 1
  maintenanceHint.value = order.value?.status === '待确认'
    ? '维修结果已提交，历史记录已归档，等待管理员确认。'
    : maintenanceEditable.value
      ? '已加载历史归档记录，可修改后重新提交。'
      : '维修历史已归档，当前状态不可编辑。'
}

async function saveMaintenanceEvent() {
  if (!maintenanceEditable.value) {
    maintenanceHint.value = '请先接单，使工单进入"处理中"状态，再归档维修历史。'
    return
  }
  if (actionBusy.value) return
  if (!maintenance.failureMode.trim() || !maintenance.repairAction.trim()) {
    maintenanceHint.value = '请填写故障模式和维修动作。'
    return
  }
  actionBusy.value = true
  try {
    const record = disposal.report.trim() || maintenance.repairAction.trim()
    const result = (unwrap(await api.saveMaintenanceEvent(orderId.value, {
      failureMode: maintenance.failureMode.trim(),
      failureComponent: maintenance.failureComponent.trim(),
      rootCause: maintenance.rootCause.trim(),
      repairAction: maintenance.repairAction.trim(),
      repeatFailure: maintenance.repeatFailure,
      effectiveness: maintenance.effectiveness,
      downtimeStartedAt: maintenance.downtimeStartedAt || undefined,
      restoredAt: maintenance.restoredAt || undefined,
      repairStartedAt: maintenance.repairStartedAt || undefined,
      repairCompletedAt: maintenance.repairCompletedAt || undefined,
      record,
      finalResult: record,
      submitForConfirmation: true
    })) as DataRow) || {}
    maintenanceHint.value = `已归档并提交管理员确认：平均修复时间 ${result.mttrMinutes || 0} 分钟，平均故障间隔 ${result.mtbfHours || 0} 小时。`
    ElMessage.success('维修历史已归档并提交管理员确认。')
    await loadDetail()
  } catch (error) {
    maintenanceHint.value = (error as Error)?.message || '维修历史归档失败'
  } finally {
    actionBusy.value = false
  }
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

// ---------- 智能开工 Agent（内联实时进度） ----------
const agentRunning = ref(false)
const agentError = ref('')
const agentMessage = ref('')
const agentSteps = ref<Array<{ toolName: string; status: string; error: string }>>([])

function stepLabel(toolName: string) {
  const labels: Record<string, string> = {
    knowledge_search: '检索维修知识库',
    device_lookup: '查询设备台账',
    sop_lookup: '查询 SOP 标准作业规程',
    work_order_submit: '提交工单（需人工确认）'
  }
  return labels[toolName] || toolName || 'Agent 执行中'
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

async function runAgent() {
  const current = order.value
  if (!current || agentRunning.value) return
  agentRunning.value = true
  agentError.value = ''
  agentMessage.value = '正在启动智能开工 Agent...'
  agentSteps.value = []
  const confirmations: DataRow[] = []
  try {
    await api.startAgentRun(
      {
        query: `工单 ${current.id}，${current.device}，${current.type}，${current.fault}。请生成该工单的 SOP 检修步骤与处置建议。`,
        deviceId: current.deviceId ? Number(current.deviceId) : undefined,
        deviceModel: current.type || undefined,
        inspectionLevel: 'A',
        conversationId: embedConversationId.value || undefined,
        metadata: {
          workOrderId: current.id,
          source: 'work-order-detail',
          mode: 'draft',
          constraintQuery: current.fault,
          conversationId: embedConversationId.value || ''
        }
      },
      {
        onStepStarted: (event) => {
          const toolName = text(event.toolName, '')
          const existing = agentSteps.value.find((step) => step.toolName === toolName)
          if (existing) existing.status = 'running'
          else agentSteps.value.push({ toolName, status: 'running', error: '' })
        },
        onStepFinished: (event) => {
          const toolName = text(event.toolName, '')
          const existing = agentSteps.value.find((step) => step.toolName === toolName)
          if (existing) existing.status = 'done'
          if (text(event.errorMessage)) {
            agentSteps.value.push({ toolName, status: 'error', error: String(event.errorMessage) })
          }
        },
        onConfirmationRequired: (event) => {
          const confirmation = (event.confirmation as DataRow) || {}
          const confirmationId = text(confirmation.confirmationId || event.confirmationId, '')
          if (!confirmationId) return
          confirmations.push({
            id: confirmationId,
            toolName: text(confirmation.toolName || event.toolName, ''),
            action: text(confirmation.action || confirmation.operation || '', ''),
            description: text(confirmation.description || confirmation.message || confirmation.summary || '', ''),
            args: confirmation.args || confirmation.parameters || confirmation.input || '',
            changes: confirmation.changes || confirmation.impact || ''
          })
        },
        onDone: async (event) => {
          const output = (event.output as DataRow) || {}
          agentMessage.value = 'Agent 执行完成，正在整理结果...'
          const toolResults: DataRow[] = Array.isArray(output.toolResults) ? output.toolResults : []
          const sopResult = toolResults.find((item) => String(item.toolName) === 'sop_lookup')
          if (sopResult) {
            const steps = fillSopFromAgent(sopResult)
            if (steps.length) {
              const existingCount = sopSteps.value.length
              sopDraftSource.value = text(sopResult.data?.source, '') === 'llm_generated' ? 'AI 生成' : '模板'
              sopDraft.value = steps.map((step) => toSopStep(step as DataRow))
              agentMessage.value = `已生成 ${steps.length} 步 SOP 草案（当前工单已有 ${existingCount} 步），请预览差异后人工应用。`
            } else {
              agentMessage.value = `未生成 SOP 步骤：${text(sopResult.error, '该设备暂无 SOP 模板，AI 生成失败')}。可先「手动加一步」或到管理员端配置模板。`
            }
          } else {
            agentMessage.value = 'Agent 执行完成，但未返回 SOP 结果，可先「手动加一步」。'
          }
          const pending: string[] = confirmations.length
            ? confirmations.map((item) => String(item.id))
            : (output.pendingConfirmations as string[]) || []
          if (pending.length) {
            agentMessage.value = `${pending.length} 个工具操作等待人工确认...`
            for (const confirmationId of pending) {
              const confirmation = confirmations.find((item) => item.id === confirmationId) || { id: confirmationId }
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
          await loadAll()
        },
        onError: (error) => {
          agentError.value = error.message || 'Agent 执行失败'
        }
      }
    )
  } catch (error) {
    agentError.value = (error as Error)?.message || 'Agent 启动失败'
  } finally {
    agentRunning.value = false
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
  const payload = event.data
  if (!payload || typeof payload !== 'object' || (payload as { type?: string }).type !== 'aifix:work-order-updated') return
  handleExternalWorkOrderUpdated((payload as { workOrderId?: string }).workOrderId)
}

function handleWorkOrderUpdateStorage(event: StorageEvent) {
  if (event.key !== 'aifix.work-order-updated' || !event.newValue) return
  try {
    const payload = JSON.parse(event.newValue) as { workOrderId?: string }
    handleExternalWorkOrderUpdated(payload.workOrderId)
  } catch {
    /* 忽略解析失败 */
  }
}

onMounted(() => {
  void loadAll()
  window.addEventListener('message', handleWorkOrderUpdateMessage)
  window.addEventListener('storage', handleWorkOrderUpdateStorage)
})

onBeforeUnmount(() => {
  if (workOrderReloadTimer) {
    window.clearTimeout(workOrderReloadTimer)
  }
  window.removeEventListener('message', handleWorkOrderUpdateMessage)
  window.removeEventListener('storage', handleWorkOrderUpdateStorage)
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
</style>
