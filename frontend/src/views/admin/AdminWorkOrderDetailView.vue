<template>
  <div class="min-h-screen bg-slate-100 text-slate-800">
    <AdminOperationsNav />

    <main class="mx-auto max-w-[1480px] px-4 py-6 sm:px-6 lg:px-8">
      <div v-if="loading && !order" class="flex min-h-[420px] items-center justify-center">
        <div class="text-center text-sm text-slate-500">
          <i class="fa-solid fa-circle-notch mb-3 text-2xl text-blue-600 motion-safe:animate-spin"></i>
          <p>正在同步工单详情</p>
        </div>
      </div>

      <section v-else-if="loadError && !order" class="mx-auto mt-12 max-w-xl rounded-xl border border-red-200 bg-red-50 p-6 text-center">
        <i class="fa-solid fa-triangle-exclamation text-2xl text-red-500"></i>
        <h1 class="mt-3 text-lg font-black text-slate-900">工单详情加载失败</h1>
        <p class="mt-2 text-sm leading-6 text-red-700">{{ loadError }}</p>
        <div class="mt-5 flex justify-center gap-3">
          <router-link to="/admin/orders" class="rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-bold text-slate-600">返回列表</router-link>
          <button type="button" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white" @click="loadOrder()">重新加载</button>
        </div>
      </section>

      <template v-else-if="order">
        <header class="flex flex-col gap-5 border-b border-slate-200 pb-6 xl:flex-row xl:items-end xl:justify-between">
          <div class="min-w-0">
            <div class="flex flex-wrap items-center gap-2">
              <span class="font-mono text-xs font-black tracking-wide text-blue-700">{{ orderCode }}</span>
              <span :class="['rounded-full px-2.5 py-1 text-[11px] font-black', statusClass]">{{ normalizedStatus }}</span>
              <span :class="['rounded-full px-2.5 py-1 text-[11px] font-black', reviewStatus === '已复检' ? 'bg-green-100 text-green-700' : 'bg-amber-100 text-amber-700']">
                {{ reviewStatus }}
              </span>
            </div>
            <h1 class="mt-3 truncate text-2xl font-black tracking-tight text-slate-950">{{ order.title || '未命名工单' }}</h1>
            <p class="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-sm text-slate-500">
              <span><i class="fa-solid fa-microchip mr-1.5 text-slate-400"></i>{{ order.deviceName || '未关联设备' }}</span>
              <span><i class="fa-solid fa-user-gear mr-1.5 text-slate-400"></i>{{ assigneeLabel }}</span>
              <span><i class="fa-regular fa-clock mr-1.5 text-slate-400"></i>{{ order.submitTime || '--' }}</span>
            </p>
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <span class="mr-1 text-xs text-slate-400">最后同步 {{ syncedAt }}</span>
            <button type="button" class="rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-bold text-slate-600 hover:bg-slate-50 disabled:opacity-50" :disabled="loading" @click="loadOrder(true)">
              <i :class="['fa-solid fa-rotate mr-1.5', { 'motion-safe:animate-spin': loading }]"></i>刷新
            </button>
            <router-link :to="{ path: '/admin/orders/dispatch', query: { orderId } }" class="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-2 text-sm font-bold text-blue-700 hover:bg-blue-100">
              <i class="fa-solid fa-user-clock mr-1.5"></i>分派
            </router-link>
            <button v-if="!editMode" type="button" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white hover:bg-blue-700" @click="startEdit">
              <i class="fa-solid fa-pen-to-square mr-1.5"></i>编辑工单
            </button>
          </div>
        </header>

        <section class="mt-5 border-b border-slate-200 pb-5">
          <div class="flex items-center justify-between gap-4">
            <div>
              <p class="text-xs font-bold text-slate-500">员工端处理进度</p>
              <p class="mt-1 text-sm font-black text-slate-900">{{ progressLabel }}</p>
            </div>
            <b class="text-lg font-black text-blue-700">{{ progress }}%</b>
          </div>
          <div class="mt-3 h-2 overflow-hidden rounded-full bg-slate-200">
            <div class="h-full rounded-full bg-blue-600 transition-[width] duration-300 ease-out" :style="{ width: `${progress}%` }"></div>
          </div>
          <div class="mt-3 grid grid-cols-4 gap-2 text-[11px] font-bold sm:grid-cols-8">
            <span v-for="stage in progressStages" :key="stage.label" :class="stage.done ? 'text-blue-700' : 'text-slate-400'">
              <i :class="['fa-solid mr-1', stage.done ? 'fa-circle-check' : 'fa-circle']"></i>{{ stage.label }}
            </span>
          </div>
        </section>

        <div v-if="saveMessage" :class="['mt-5 rounded-lg border px-4 py-3 text-sm font-semibold', saveError ? 'border-red-200 bg-red-50 text-red-700' : 'border-green-200 bg-green-50 text-green-700']">
          {{ saveMessage }}
        </div>

        <form v-if="editMode" class="mt-6" @submit.prevent="saveOrder">
          <div class="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
            <div>
              <h2 class="text-lg font-black text-slate-950">编辑工单</h2>
              <p class="mt-1 text-sm text-slate-500">人工修正会保留修改前后版本，并自动重新标记为待复检。</p>
            </div>
            <div class="flex gap-2">
              <button type="button" class="rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-bold text-slate-600" @click="cancelEdit">取消</button>
              <button type="submit" class="rounded-lg bg-blue-600 px-4 py-2 text-sm font-bold text-white disabled:bg-blue-300" :disabled="saving">
                <i :class="['fa-solid mr-1.5', saving ? 'fa-circle-notch motion-safe:animate-spin' : 'fa-floppy-disk']"></i>{{ saving ? '保存中' : '保存修改' }}
              </button>
            </div>
          </div>

          <div class="mt-5 grid gap-x-6 gap-y-5 lg:grid-cols-2">
            <label class="text-xs font-black text-slate-600">工单标题
              <input v-model.trim="editForm.title" required class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>
            <div class="grid grid-cols-2 gap-3">
              <label class="text-xs font-black text-slate-600">任务状态
                <select v-model="editForm.status" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500">
                  <option v-for="status in statuses" :key="status" :value="status">{{ status }}</option>
                </select>
              </label>
              <label class="text-xs font-black text-slate-600">优先级
                <select v-model="editForm.priority" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500">
                  <option v-for="priority in priorities" :key="priority" :value="priority">{{ priority }}</option>
                </select>
              </label>
            </div>
            <label class="text-xs font-black text-slate-600 lg:col-span-2">报修描述
              <textarea v-model.trim="editForm.problemDesc" rows="3" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600 lg:col-span-2">故障现象
              <textarea v-model.trim="editForm.faultPhenomenon" rows="3" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600">来源
              <select v-model="editForm.source" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500">
                <option v-for="source in sources" :key="source" :value="source">{{ source }}</option>
              </select>
            </label>
            <label class="text-xs font-black text-slate-600">联系电话
              <input v-model.trim="editForm.contactPhone" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>
            <label class="text-xs font-black text-slate-600">联系邮箱
              <input v-model.trim="editForm.contactEmail" type="email" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>
            <label class="text-xs font-black text-slate-600">诊断来源
              <input v-model.trim="editForm.diagnosisSource" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>

            <section class="lg:col-span-2">
              <div class="mb-3 flex items-center gap-2 border-b border-slate-200 pb-2">
                <span class="flex h-7 w-7 items-center justify-center rounded-lg bg-blue-100 text-blue-700"><i class="fa-solid fa-wand-magic-sparkles"></i></span>
                <div><h3 class="text-sm font-black text-slate-900">AI 判断与人工校正</h3><p class="text-[11px] text-slate-500">AI 原始输出保留，人工判断单独记录。</p></div>
              </div>
              <div class="grid gap-4 lg:grid-cols-2">
                <label class="text-xs font-black text-slate-600">AI 原始判断
                  <textarea v-model.trim="editForm.aiFaultCause" rows="5" class="mt-2 w-full rounded-lg border border-blue-100 bg-blue-50/60 p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
                </label>
                <label class="text-xs font-black text-slate-600">人工复核判断 / 现场补充说明
                  <textarea v-model.trim="editForm.manualFaultCause" rows="5" class="mt-2 w-full rounded-lg border border-amber-200 bg-amber-50/50 p-3 text-sm leading-6 outline-none focus:border-amber-500" placeholder="维修人员补充的现场说明与人工复核结论"></textarea>
                </label>
              </div>
            </section>

            <label class="text-xs font-black text-slate-600">根因说明
              <textarea v-model.trim="editForm.rootCauseNarrative" rows="5" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600">实际处置过程
              <textarea v-model.trim="editForm.repairActionNarrative" rows="5" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600">维修结果
              <textarea v-model.trim="editForm.repairResult" rows="3" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600">验证结果
              <textarea v-model.trim="editForm.verificationResult" rows="3" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
            <label class="text-xs font-black text-slate-600">更换材料
              <input v-model.trim="editForm.replaceMaterials" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>
            <label class="text-xs font-black text-slate-600">人工确认人
              <input v-model.trim="editForm.confirmedBy" class="mt-2 w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-blue-500" />
            </label>
            <label class="text-xs font-black text-slate-600 lg:col-span-2">处理补充说明
              <textarea v-model.trim="editForm.record" rows="4" class="mt-2 w-full rounded-lg border border-slate-200 bg-white p-3 text-sm leading-6 outline-none focus:border-blue-500"></textarea>
            </label>
          </div>
        </form>

        <div v-else class="mt-6 grid gap-6 xl:grid-cols-[minmax(0,1fr)_340px]">
          <div class="min-w-0">
            <nav class="flex gap-1 overflow-x-auto border-b border-slate-200" aria-label="工单详情分区">
              <button
                v-for="tab in tabs"
                :key="tab.key"
                type="button"
                :class="['shrink-0 border-b-2 px-3 py-3 text-xs font-black transition-colors', activeTab === tab.key ? 'border-blue-600 text-blue-700' : 'border-transparent text-slate-500 hover:text-slate-800']"
                @click="activeTab = tab.key"
              >
                <i :class="[tab.icon, 'mr-1.5']"></i>{{ tab.label }}<span v-if="tab.count !== undefined" class="ml-1 text-[10px] text-slate-400">{{ tab.count }}</span>
              </button>
            </nav>

            <section v-if="activeTab === 'overview'" class="py-5">
              <div class="grid gap-x-8 gap-y-5 sm:grid-cols-2 lg:grid-cols-3">
                <InfoField label="设备名称" :value="order.deviceName" />
                <InfoField label="设备型号" :value="order.deviceModel" />
                <InfoField label="优先级" :value="order.priority" />
                <InfoField label="责任班组" :value="order.assignedTeam || order.contact" />
                <InfoField label="联系电话" :value="order.contactPhone" />
                <InfoField label="诊断来源" :value="order.diagnosisSource" />
              </div>
              <div class="mt-6 border-t border-slate-200 pt-5">
                <h2 class="text-xs font-black text-slate-500">报修内容</h2>
                <p class="mt-2 max-w-[75ch] whitespace-pre-wrap text-sm leading-7 text-slate-700">{{ order.problemDesc || '尚未填写报修描述' }}</p>
              </div>
              <div class="mt-6 grid gap-5 border-t border-slate-200 pt-5 lg:grid-cols-2">
                <div><h2 class="text-xs font-black text-blue-700">AI 原始判断</h2><p class="mt-2 whitespace-pre-wrap text-sm leading-7 text-slate-700">{{ order.aiFaultCause || '暂无 AI 判断' }}</p></div>
                <div><h2 class="text-xs font-black text-amber-700">人工判断 / 现场补充说明</h2><p class="mt-2 whitespace-pre-wrap text-sm leading-7 text-slate-700">{{ order.manualFaultCause || '尚未人工复核' }}</p></div>
              </div>
              <div class="mt-6 border-t border-slate-200 pt-5">
                <h2 class="text-xs font-black text-slate-500">处理补充说明</h2>
                <p class="mt-2 max-w-[75ch] whitespace-pre-wrap text-sm leading-7 text-slate-700">{{ order.record || '尚未填写' }}</p>
              </div>
            </section>

            <section v-else-if="activeTab === 'sop'" class="py-5">
              <div class="mb-4 flex items-center justify-between gap-3"><div><h2 class="text-sm font-black text-slate-900">SOP 作业规程</h2><p class="mt-1 text-xs text-slate-500">实时展示员工端保存的步骤、完成状态和实测结果。</p></div><b class="text-xs text-blue-700">{{ completedSopCount }} / {{ sopSteps.length }} 已完成</b></div>
              <div v-if="sopSteps.length" class="divide-y divide-slate-200 border-y border-slate-200">
                <article v-for="(step, index) in sopSteps" :key="step.id || index" class="flex gap-4 py-4">
                  <span :class="['flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-black', sopDone(step) ? 'bg-green-100 text-green-700' : 'bg-slate-200 text-slate-500']">
                    <i v-if="sopDone(step)" class="fa-solid fa-check"></i><template v-else>{{ index + 1 }}</template>
                  </span>
                  <div class="min-w-0 flex-1">
                    <div class="flex flex-wrap items-center gap-2"><h3 class="text-sm font-black text-slate-900">{{ step.title || step.name || step.content || `步骤 ${index + 1}` }}</h3><span v-if="step.required" class="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-black text-amber-700">必做</span><span v-if="step.risk || step.riskLevel" class="rounded-full bg-slate-200 px-2 py-0.5 text-[10px] font-black text-slate-600">风险 {{ step.risk || step.riskLevel }}</span></div>
                    <p v-if="step.content && step.content !== step.title" class="mt-1 text-xs leading-6 text-slate-500">{{ step.content }}</p>
                    <p v-if="sopMeasurement(step)" class="mt-2 text-xs font-bold text-blue-700">实测：{{ sopMeasurement(step) }}</p>
                  </div>
                </article>
              </div>
              <EmptyState v-else icon="fa-list-check" text="员工端尚未保存 SOP 作业步骤" />
            </section>

            <section v-else-if="activeTab === 'evidence'" class="py-5">
              <h2 class="text-sm font-black text-slate-900">故障现象</h2>
              <p class="mt-2 max-w-[75ch] whitespace-pre-wrap text-sm leading-7 text-slate-700">{{ order.faultPhenomenon || order.problemDesc || '员工端尚未补充故障现象' }}</p>
              <div class="mt-6 border-t border-slate-200 pt-5"><h2 class="text-sm font-black text-slate-900">影像凭证</h2>
                <div v-if="resultImages.length" class="mt-4 grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-4">
                  <a v-for="(image, index) in resultImages" :key="`${image.url}-${index}`" :href="image.url" target="_blank" rel="noopener" class="group overflow-hidden rounded-lg border border-slate-200 bg-white">
                    <img :src="image.url" :alt="image.note || `现场凭证 ${index + 1}`" class="h-36 w-full object-cover transition-transform duration-200 ease-out group-hover:scale-[1.02]" />
                    <span class="block truncate px-3 py-2 text-[11px] text-slate-500">{{ image.note || `现场凭证 ${index + 1}` }}</span>
                  </a>
                </div>
                <EmptyState v-else icon="fa-camera-retro" text="暂无现场影像凭证" />
              </div>
            </section>

            <section v-else-if="activeTab === 'disposal'" class="py-5">
              <div class="divide-y divide-slate-200 border-y border-slate-200">
                <LongField label="根因说明" :value="order.rootCauseNarrative || order.manualFaultCause || maintenanceEvent.rootCause" />
                <LongField label="实际处置" :value="order.repairActionNarrative || maintenanceEvent.repairAction || order.record" />
                <LongField label="维修结果" :value="order.repairResult || order.finalResult" />
                <LongField label="验证结果" :value="order.verificationResult" />
              </div>
              <div class="mt-5 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
                <InfoField label="根因分类" :value="order.rootCauseCode || maintenanceEvent.rootCauseCode" />
                <InfoField label="维修动作分类" :value="order.repairActionCode || maintenanceEvent.repairActionCode" />
                <InfoField label="人工确认人" :value="order.confirmedBy" />
                <InfoField label="归档备件" :value="maintenanceEvent.spareParts || order.replaceMaterials" />
                <InfoField label="维修成本" :value="maintenanceEvent.cost == null ? '' : `${maintenanceEvent.cost} 元`" />
                <InfoField label="归档时间" :value="maintenanceEvent.updatedAt || maintenanceEvent.createdAt" />
              </div>
            </section>

            <section v-else-if="activeTab === 'parts'" class="py-5">
              <div class="mb-4"><h2 class="text-sm font-black text-slate-900">备件领退登记</h2><p class="mt-1 text-xs text-slate-500">与员工端实际库存流水同步，包含领用、退库、数量和操作人。</p></div>
              <div v-if="partTransactions.length" class="overflow-x-auto border-y border-slate-200">
                <table class="w-full min-w-[720px] text-left text-xs">
                  <thead class="bg-slate-50 text-slate-500"><tr><th class="px-3 py-3">备件</th><th class="px-3 py-3">动作</th><th class="px-3 py-3">数量</th><th class="px-3 py-3">库存变化</th><th class="px-3 py-3">操作人</th><th class="px-3 py-3">时间</th></tr></thead>
                  <tbody><tr v-for="row in partTransactions" :key="row.id" class="border-t border-slate-200"><td class="px-3 py-3"><b class="text-slate-900">{{ row.partName || row.partCode }}</b><p class="mt-1 text-[10px] text-slate-400">{{ row.partCode }} {{ row.specification }}</p></td><td class="px-3 py-3 font-bold">{{ transactionLabel(row.transactionType) }}</td><td class="px-3 py-3 font-black text-blue-700">{{ row.quantity }} {{ row.unit }}</td><td class="px-3 py-3 text-slate-500">{{ row.beforeQuantity }} → {{ row.afterQuantity }}</td><td class="px-3 py-3">{{ row.operatorName || '--' }}</td><td class="px-3 py-3 text-slate-500">{{ row.createdAt || '--' }}</td></tr></tbody>
                </table>
              </div>
              <EmptyState v-else icon="fa-boxes-stacked" :text="maintenanceEvent.spareParts || order.replaceMaterials ? `处置记录：${maintenanceEvent.spareParts || order.replaceMaterials}` : '员工端尚未登记备件领退流水'" />
            </section>

            <section v-else class="py-5">
              <div class="mb-4"><h2 class="text-sm font-black text-slate-900">AI 与人工修订留痕</h2><p class="mt-1 text-xs text-slate-500">每次 AI 生成、员工修正和管理员复检都保留操作人、时间与字段差异。</p></div>
              <div v-if="revisions.length" class="space-y-3">
                <details v-for="revision in revisions" :key="revision.id" class="rounded-lg border border-slate-200 bg-white px-4 py-3">
                  <summary class="cursor-pointer list-none">
                    <div class="flex flex-wrap items-center justify-between gap-3"><div><span :class="['rounded-full px-2 py-1 text-[10px] font-black', revisionClass(revision.action)]">{{ revisionLabel(revision.action) }}</span><b class="ml-2 text-xs text-slate-700">{{ revision.actorName || '系统' }}</b></div><time class="text-[11px] text-slate-400">{{ revision.createdAt || '--' }}</time></div>
                    <p v-if="revision.comment" class="mt-2 text-xs leading-5 text-slate-500">{{ revision.comment }}</p>
                  </summary>
                  <div class="mt-3 border-t border-slate-200 pt-2 text-xs">
                    <div v-for="(change, key) in revision.changes" :key="key" class="grid gap-1 border-b border-slate-100 py-2 last:border-0 sm:grid-cols-[110px_1fr] sm:gap-4">
                      <b class="text-slate-600">{{ fieldLabel(String(key)) }}</b>
                      <div><p class="line-clamp-2 text-slate-400">修改前：{{ printable(change.before) }}</p><p class="line-clamp-2 text-slate-700">修改后：{{ printable(change.after) }}</p></div>
                    </div>
                    <p v-if="!Object.keys(revision.changes).length" class="py-2 text-slate-500">复检状态已更新</p>
                  </div>
                </details>
              </div>
              <EmptyState v-else icon="fa-clock-rotate-left" text="暂无修订记录，后续修改会在这里自动留痕" />
            </section>
          </div>

          <aside class="space-y-5 xl:sticky xl:top-5 xl:self-start">
            <form class="rounded-xl border border-amber-200 bg-amber-50 p-4" @submit.prevent="saveReview('CONFIRM')">
              <div class="flex items-center justify-between gap-3"><h2 class="text-sm font-black text-slate-950">人工复检</h2><span :class="['rounded-full px-2 py-1 text-[10px] font-black', reviewStatus === '已复检' ? 'bg-green-100 text-green-700' : 'bg-amber-200 text-amber-800']">{{ reviewStatus }}</span></div>
              <p class="mt-2 text-xs leading-5 text-slate-600">核对员工处置结果、影像、SOP 与备件流水。人工修正会自动留痕。</p>
              <label class="mt-4 block text-xs font-black text-amber-900">复检意见
                <textarea v-model.trim="reviewComment" rows="5" class="mt-2 w-full rounded-lg border border-amber-200 bg-white p-3 text-sm leading-6 outline-none focus:border-amber-500" placeholder="填写核对依据、修正说明或退回原因"></textarea>
              </label>
              <div class="mt-3 grid grid-cols-2 gap-2"><button type="button" class="rounded-lg border border-amber-200 bg-white px-3 py-2 text-xs font-black text-amber-800 disabled:opacity-50" :disabled="reviewSaving" @click="saveReview('REOPEN')">标记待复检</button><button type="submit" class="rounded-lg bg-amber-600 px-3 py-2 text-xs font-black text-white disabled:bg-amber-300" :disabled="reviewSaving"><i class="fa-solid fa-check mr-1"></i>确认复检</button></div>
              <p v-if="order.reviewedBy || order.reviewedAt" class="mt-3 text-[11px] leading-5 text-slate-500">最近复检：{{ order.reviewedBy || '--' }} · {{ order.reviewedAt || '--' }}</p>
            </form>

            <section class="rounded-xl border border-slate-200 bg-white p-4">
              <h2 class="text-sm font-black text-slate-900">监管操作</h2>
              <div class="mt-3 grid gap-2">
                <button v-if="normalizedStatus === '待确认'" type="button" class="rounded-lg bg-green-600 px-3 py-2.5 text-sm font-black text-white disabled:bg-green-300" :disabled="closing" @click="confirmClose"><i class="fa-solid fa-circle-check mr-1.5"></i>{{ closing ? '闭环中' : '确认闭环' }}</button>
                <router-link :to="{ path: '/admin/orders/dispatch', query: { orderId } }" class="rounded-lg border border-slate-200 px-3 py-2.5 text-center text-sm font-black text-slate-700 hover:bg-slate-50">调整分派与时限</router-link>
                <router-link to="/admin/orders" class="rounded-lg border border-slate-200 px-3 py-2.5 text-center text-sm font-black text-slate-500 hover:bg-slate-50">返回工单列表</router-link>
              </div>
            </section>
          </aside>
        </div>
      </template>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, defineComponent, h, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'
import AdminOperationsNav from '@/components/admin/AdminOperationsNav.vue'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { requestConfirm } from '@/services/confirmDialog'
import { normalizeWorkOrderStatus, workOrderProgress, WORK_ORDER_STATUSES } from '@/services/workOrderStatus'

type DataRow = Record<string, any>
type RevisionRow = DataRow & { changes: Record<string, { before?: unknown; after?: unknown }> }

const route = useRoute()
const router = useRouter()
const order = ref<DataRow | null>(null)
const loading = ref(false)
const saving = ref(false)
const reviewSaving = ref(false)
const closing = ref(false)
const loadError = ref('')
const saveMessage = ref('')
const saveError = ref(false)
const syncedAt = ref('--')
const activeTab = ref('overview')
const editMode = ref(route.name === 'AdminWorkOrderEdit' || String(route.query.mode || '') === 'edit')
const reviewComment = ref('')

const editForm = reactive({
  title: '', status: '待处理', priority: '中', problemDesc: '', faultPhenomenon: '',
  aiFaultCause: '', manualFaultCause: '', rootCauseNarrative: '', repairActionNarrative: '',
  repairResult: '', verificationResult: '', replaceMaterials: '', confirmedBy: '', record: '',
  source: '人工创建', contactPhone: '', contactEmail: '', diagnosisSource: ''
})

const statuses = [...WORK_ORDER_STATUSES]
const priorities = ['紧急', '高', '中', '低']
const sources = ['人工创建', 'AI 生成']
const orderId = computed(() => String(route.params.id || ''))
const orderCode = computed(() => String(order.value?.code || order.value?.workOrderNo || order.value?.id || orderId.value))
const normalizedStatus = computed(() => normalizeWorkOrderStatus(order.value?.status, order.value?.acceptedAt))
const progress = computed(() => workOrderProgress(normalizedStatus.value, order.value?.progress, order.value?.acceptedAt))
const progressLabel = computed(() => `${normalizedStatus.value}，${progress.value < 100 ? '现场处理数据持续同步中' : '处理流程已完成'}`)
const reviewStatus = computed(() => String(order.value?.reviewStatus || '待复检'))
const assigneeLabel = computed(() => String(order.value?.assigneeName || order.value?.assignedTeam || order.value?.contact || '未分派'))
const statusClass = computed(() => {
  if (['已完成', '已关闭'].includes(normalizedStatus.value)) return 'bg-green-100 text-green-700'
  if (['处理中', '待确认'].includes(normalizedStatus.value)) return 'bg-blue-100 text-blue-700'
  return 'bg-amber-100 text-amber-700'
})

const sopSteps = computed<DataRow[]>(() => Array.isArray(order.value?.aiSteps) ? order.value!.aiSteps : [])
const completedSopCount = computed(() => sopSteps.value.filter(sopDone).length)
const resultImages = computed(() => {
  const rows = Array.isArray(order.value?.resultImages) ? order.value!.resultImages : []
  return rows.map((item: unknown) => typeof item === 'string'
    ? { url: item, note: '' }
    : { url: String((item as DataRow)?.url || (item as DataRow)?.fileUrl || (item as DataRow)?.src || ''), note: String((item as DataRow)?.note || (item as DataRow)?.description || (item as DataRow)?.name || '') })
    .filter((item: { url: string }) => item.url)
})
const maintenanceEvent = computed<DataRow>(() => order.value?.maintenanceEvent || {})
const partTransactions = computed<DataRow[]>(() => Array.isArray(order.value?.sparePartTransactions) ? order.value!.sparePartTransactions : [])
const revisions = computed<RevisionRow[]>(() => {
  const rows = Array.isArray(order.value?.revisions) ? order.value!.revisions : []
  return rows.map((row: DataRow) => ({ ...row, changes: parseJson(row.changedFields, {}) }))
})
const tabs = computed(() => [
  { key: 'overview', label: '工单概况', icon: 'fa-solid fa-file-lines' },
  { key: 'sop', label: 'SOP 作业规程', icon: 'fa-solid fa-list-check', count: sopSteps.value.length },
  { key: 'evidence', label: '故障与凭证', icon: 'fa-solid fa-camera-retro', count: resultImages.value.length },
  { key: 'disposal', label: '处置与根因', icon: 'fa-solid fa-screwdriver-wrench' },
  { key: 'parts', label: '备件领退', icon: 'fa-solid fa-boxes-stacked', count: partTransactions.value.length },
  { key: 'revisions', label: '修订留痕', icon: 'fa-solid fa-clock-rotate-left', count: revisions.value.length }
])

const stageOrder = ['待分派', '待接单', '待处理', '处理中', '已暂停', '等待备件', '待确认', '已关闭']
const progressStages = computed(() => {
  const statusIndex = stageOrder.indexOf(normalizedStatus.value === '已完成' ? '已关闭' : normalizedStatus.value)
  return stageOrder.map((label, index) => ({ label, done: index <= statusIndex }))
})

function unwrap<T>(value: T | { data?: T }): T {
  return ((value as { data?: T })?.data ?? value) as T
}

function fillEditForm(current: DataRow) {
  editForm.title = String(current.title || '')
  editForm.status = normalizeWorkOrderStatus(current.status, current.acceptedAt)
  editForm.priority = String(current.priority || '中')
  editForm.problemDesc = String(current.problemDesc || '')
  editForm.faultPhenomenon = String(current.faultPhenomenon || current.problemDesc || '')
  editForm.aiFaultCause = String(current.aiFaultCause || '')
  editForm.manualFaultCause = String(current.manualFaultCause || '')
  editForm.rootCauseNarrative = String(current.rootCauseNarrative || '')
  editForm.repairActionNarrative = String(current.repairActionNarrative || '')
  editForm.repairResult = String(current.repairResult || current.finalResult || '')
  editForm.verificationResult = String(current.verificationResult || '')
  editForm.replaceMaterials = String(current.replaceMaterials || '')
  editForm.confirmedBy = String(current.confirmedBy || '')
  editForm.record = String(current.record || '')
  editForm.source = String(current.source || '人工创建')
  editForm.contactPhone = String(current.contactPhone || '')
  editForm.contactEmail = String(current.contactEmail || '')
  editForm.diagnosisSource = String(current.diagnosisSource || '')
}

async function loadOrder(silent = false) {
  if (!orderId.value || loading.value) return
  loading.value = true
  if (!silent) loadError.value = ''
  try {
    const shouldFillEditForm = !editMode.value || !order.value
    const current = unwrap(await api.getWorkOrderDetail(orderId.value)) as DataRow
    order.value = current
    reviewComment.value = String(current.reviewComment || '')
    if (shouldFillEditForm) fillEditForm(current)
    syncedAt.value = new Date().toLocaleString('zh-CN', { hour12: false })
    loadError.value = ''
  } catch (error) {
    loadError.value = (error as Error)?.message || '请检查后端服务和工单编号。'
    if (silent) ElMessage.error(`工单同步失败：${loadError.value}`)
  } finally {
    loading.value = false
  }
}

function startEdit() {
  if (order.value) fillEditForm(order.value)
  editMode.value = true
  void router.push({ name: 'AdminWorkOrderEdit', params: { id: orderId.value } })
}

function cancelEdit() {
  if (order.value) fillEditForm(order.value)
  editMode.value = false
  if (route.name === 'AdminWorkOrderEdit' || String(route.query.mode || '') === 'edit') {
    void router.replace({ name: 'AdminWorkOrderDetail', params: { id: orderId.value } })
  } else {
    const query = { ...route.query }
    delete query.mode
    void router.replace({ query })
  }
}

async function saveOrder() {
  saving.value = true
  saveMessage.value = ''
  try {
    await api.updateWorkOrder(orderId.value, { ...editForm } as never)
    editMode.value = false
    await router.replace({ name: 'AdminWorkOrderDetail', params: { id: orderId.value } })
    await loadOrder()
    saveError.value = false
    saveMessage.value = '工单已保存，人工修正已写入修订留痕。'
    ElMessage.success('工单修改已保存')
  } catch (error) {
    saveError.value = true
    saveMessage.value = (error as Error)?.message || '工单保存失败'
  } finally {
    saving.value = false
  }
}

async function saveReview(action: 'CONFIRM' | 'REOPEN') {
  reviewSaving.value = true
  try {
    await api.updateWorkOrder(orderId.value, {
      reviewAction: action,
      reviewStatus: action === 'CONFIRM' ? '已复检' : '待复检',
      reviewComment: reviewComment.value
    } as never)
    await loadOrder()
    ElMessage.success(action === 'CONFIRM' ? '人工复检已确认' : '已重新标记为待复检')
  } catch (error) {
    ElMessage.error((error as Error)?.message || '复检状态保存失败')
  } finally {
    reviewSaving.value = false
  }
}

async function confirmClose() {
  const confirmed = await requestConfirm('确认该工单已经完成复检并闭环吗？', {
    title: '确认工单闭环',
    confirmLabel: '确认闭环',
    tone: 'warning'
  })
  if (!confirmed) return
  closing.value = true
  try {
    await api.closeWorkOrder(orderId.value, { finalResult: order.value?.repairResult || order.value?.finalResult || order.value?.record })
    await loadOrder()
    ElMessage.success('工单已闭环')
  } catch (error) {
    ElMessage.error((error as Error)?.message || '工单闭环失败')
  } finally {
    closing.value = false
  }
}

function sopDone(step: DataRow) { return Boolean(step.completed || step.checked || step.done) }
function sopMeasurement(step: DataRow) { return String(step.measurement || step.measurementValue || step.result || step.value || '') }
function transactionLabel(value: unknown) { return ({ OUT: '领用', RETURN: '退库', IN: '入库', ADJUST: '盘点调整' } as Record<string, string>)[String(value || '')] || String(value || '--') }
function parseJson<T>(value: unknown, fallback: T): T { if (value && typeof value === 'object') return value as T; try { return JSON.parse(String(value || '')) as T } catch { return fallback } }
function printable(value: unknown) { if (value === undefined || value === null || value === '') return '空'; return typeof value === 'object' ? JSON.stringify(value) : String(value) }
function revisionLabel(action: unknown) { return ({ AI_GENERATED: 'AI 生成', MANUAL_CORRECTION: '人工修正', CONFIRM: '人工复检', REOPEN: '重新待复检', UPDATE: '工单更新' } as Record<string, string>)[String(action || '')] || String(action || '工单更新') }
function revisionClass(action: unknown) { if (action === 'AI_GENERATED') return 'bg-blue-100 text-blue-700'; if (action === 'CONFIRM') return 'bg-green-100 text-green-700'; return 'bg-amber-100 text-amber-700' }
function fieldLabel(key: string) { return ({ status: '状态', faultPhenomenon: '故障现象', aiFaultCause: 'AI 判断', manualFaultCause: '人工判断', rootCauseNarrative: '根因说明', repairActionNarrative: '实际处置', repairResult: '维修结果', verificationResult: '验证结果', replaceMaterials: '更换材料', record: '补充说明', resultImages: '影像凭证', aiSteps: 'SOP 步骤' } as Record<string, string>)[key] || key }

const InfoField = defineComponent({
  props: { label: { type: String, required: true }, value: { type: [String, Number], default: '' } },
  setup: props => () => h('div', [h('span', { class: 'text-[11px] font-bold text-slate-400' }, props.label), h('p', { class: 'mt-1 break-words text-sm font-bold text-slate-800' }, String(props.value || '--'))])
})
const LongField = defineComponent({
  props: { label: { type: String, required: true }, value: { type: [String, Number], default: '' } },
  setup: props => () => h('div', { class: 'grid gap-2 py-4 md:grid-cols-[140px_1fr] md:gap-5' }, [h('h3', { class: 'text-xs font-black text-slate-500' }, props.label), h('p', { class: 'max-w-[75ch] whitespace-pre-wrap text-sm leading-7 text-slate-700' }, String(props.value || '尚未填写'))])
})
const EmptyState = defineComponent({
  props: { icon: { type: String, required: true }, text: { type: String, required: true } },
  setup: props => () => h('div', { class: 'mt-4 rounded-lg border border-dashed border-slate-300 px-4 py-10 text-center text-xs text-slate-400' }, [h('i', { class: `fa-solid ${props.icon} mb-2 block text-xl` }), h('p', props.text)])
})

watch(() => route.params.id, () => { order.value = null; void loadOrder() })
watch(() => [route.name, route.query.mode], ([name, mode]) => {
  editMode.value = name === 'AdminWorkOrderEdit' || String(mode || '') === 'edit'
  if (editMode.value && order.value) fillEditForm(order.value)
})
onMounted(() => { void loadOrder() })
useAutoRefresh(() => editMode.value ? undefined : loadOrder(true), { intervalMs: 15_000 })
</script>
