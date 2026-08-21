<template>
  <aside id="chat-assistant" class="copilot-shell" aria-label="检修 Copilot">
    <header class="copilot-header">
      <div class="copilot-brand">
        <span class="copilot-brand-icon"><i class="fa-solid fa-sparkles" aria-hidden="true"></i></span>
        <div>
          <h2>检修 Copilot</h2>
          <p><span class="copilot-online-dot" aria-hidden="true"></span>{{ serviceStatus }}</p>
        </div>
      </div>
      <div class="copilot-header-actions">
        <button class="copilot-icon-button" type="button" title="新对话" aria-label="新对话" :disabled="creatingConversation" @click="startNewConversation">
          <i class="fa-solid fa-plus" aria-hidden="true"></i>
        </button>
        <button class="copilot-icon-button" type="button" title="历史对话记录" aria-label="打开历史对话记录" @click="openHistory">
          <i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i>
        </button>
      </div>
    </header>

    <div class="copilot-context-wrap">
      <div class="copilot-context-pill">
        <span class="copilot-context-label">上下文：</span>
        <i class="fa-solid fa-microchip" aria-hidden="true"></i>
        <span class="copilot-context-device" :title="deviceDisplayText">{{ deviceDisplayText }}</span>
        <span class="copilot-context-divider" aria-hidden="true"></span>
        <button v-if="!referencedOrder" class="copilot-order-ref" type="button" title="从任务中心选择工单引用到当前对话" @click="openOrderHistory">
          <i class="fa-solid fa-file-invoice" aria-hidden="true"></i>引用工单
        </button>
        <button v-else class="copilot-order-chip" type="button" :title="orderCode(referencedOrder)" aria-label="打开引用工单" @click="openWorkOrder(referencedOrder)">
          <i class="fa-solid fa-file-invoice" aria-hidden="true"></i>工单：{{ shortOrderCode(referencedOrder) }}
          <span class="copilot-order-chip-remove" title="取消引用工单" aria-label="取消引用工单" @click.stop="referencedOrder = null"><i class="fa-solid fa-xmark" aria-hidden="true"></i></span>
        </button>
      </div>
    </div>

    <div ref="chatScroller" class="copilot-chat-stream" aria-live="polite">
      <section v-if="!messages.length" class="copilot-welcome" aria-label="欢迎">
        <div class="copilot-welcome-icon"><i class="fa-solid fa-wrench" aria-hidden="true"></i></div>
        <h3>{{ greeting }}，我是检修 Copilot</h3>
        <p v-if="!devices.length">暂无可用设备，请先在设备台账中登记设备。</p>
        <p v-else-if="!selectedDeviceId">请先选择设备，再开始对话：</p>
        <p v-else>已就绪，可结合{{ deviceModel }}的知识库与现场工单给出检修建议。</p>

        <div v-if="devices.length" class="copilot-welcome-device">
          <label for="copilot-welcome-device">当前设备</label>
          <div class="copilot-welcome-device-select">
            <select id="copilot-welcome-device" v-model="selectedDeviceId" aria-label="选择当前设备" @change="handleDeviceChange">
              <option v-for="(device, index) in devices" :key="`${deviceKey(device)}-${index}`" :value="deviceKey(device)">
                {{ deviceDisplayName(device) }}
              </option>
            </select>
            <i class="fa-solid fa-chevron-down" aria-hidden="true"></i>
          </div>
        </div>
      </section>

      <template v-for="message in messages" :key="message.id">
        <div v-if="message.role === 'system'" class="copilot-system-message">
          <i class="fa-solid fa-circle-info" aria-hidden="true"></i>{{ message.content }}
        </div>
        <section v-else-if="message.role === 'user'" class="copilot-user-turn">
          <span>我</span>
          <div class="copilot-user-bubble">
            <div v-if="message.imageUrls?.length" class="copilot-user-images">
              <el-image
                v-for="(url, index) in message.imageUrls"
                :key="url"
                :src="url"
                fit="cover"
                :preview-src-list="message.imageUrls"
                :initial-index="index"
                preview-teleported
              />
            </div>
            <div>{{ message.content }}</div>
          </div>
        </section>
        <section v-else class="copilot-assistant-turn">
          <div class="copilot-turn-label">
            <span><i class="fa-solid fa-sparkles" aria-hidden="true"></i></span>
            <strong>{{ message.loading ? (message.content ? '正在生成回答' : currentStageText) : '检修建议' }}</strong>
          </div>
          <div class="copilot-bubble copilot-assistant-bubble">
            <div v-if="message.references?.length" class="copilot-source-strip" :class="{ 'is-single': message.references.length === 1 }" aria-label="回答引用资料" @scroll.passive="updateStripScroll" @wheel="handleStripWheel">
              <button v-for="(reference, index) in message.references" :key="reference.id" type="button" @click="openReference(reference)">
                <span class="copilot-ref-index">{{ index + 1 }}</span>
                <i :class="reference.icon" aria-hidden="true"></i>
                <span><strong>{{ reference.title }}</strong><small>{{ reference.subtitle }}</small></span>
                <span v-if="reference.page != null" class="copilot-ref-page-badge">第{{ reference.page }} 页</span>
              </button>
            </div>
            <div v-if="message.loading && !message.content" class="copilot-thinking" aria-label="正在生成回答">
              <span></span><span></span><span></span>
            </div>
            <div v-else class="copilot-answer" v-html="renderMarkdownWithCitations(message.content, message.references)" @click="handleAnswerClick($event, message)"></div>
            <div v-if="!message.loading && message.content" class="copilot-answer-actions">
              <button type="button" @click="copyAnswer(message.content)"><i class="fa-regular fa-copy" aria-hidden="true"></i>复制</button>
<button v-if="message.canAdopt && !message.adopted && !message.draftSent && !message.smartOrderCreated && referencedOrder" class="copilot-adopt-button" type="button" :disabled="message.adoptRunning" :title="message.adoptRunning ? '处置草案正在生成' : message.adoptReady ? '查看并发送处置草案' : '将回答内容生成为当前引用工单的处置草案'" @click="openAdoptDialog(message)">
                <i :class="message.adoptRunning ? 'fa-solid fa-spinner fa-spin' : message.adoptReady ? 'fa-solid fa-file-circle-check' : 'fa-solid fa-file-import'" aria-hidden="true"></i>{{ message.adoptRunning ? '处置草案生成中…' : message.adoptReady ? '查看处置草案' : '采纳到工单' }}
              </button>
              <button v-if="message.canAdopt && !message.adopted && !message.draftSent && !message.smartOrderCreated && !referencedOrder" class="copilot-adopt-button copilot-create-order-button" type="button" :disabled="message.smartCreating" :title="message.smartCreating ? '工单正在整理，请稍候' : '根据当前设备、问题和检修建议智能新建工单'" @click="openSmartCreateOrder(message)">
                <i :class="message.smartCreating ? 'fa-solid fa-spinner fa-spin' : 'fa-solid fa-file-circle-plus'" aria-hidden="true"></i>{{ message.smartCreating ? '工单整理中…' : '智能新建工单' }}
              </button>
              <button v-if="message.smartOrderCreated" class="copilot-adopt-button is-adopted" type="button" title="打开已创建的工单" @click="openCreatedOrder(message)">
                <i class="fa-solid fa-circle-check" aria-hidden="true"></i>工单已创建
              </button>
              <button v-if="message.draftSent && !message.adopted" class="copilot-adopt-button is-adopted" type="button" disabled title="草案已发送到工单详情页，应用后自动确认">
                <i class="fa-solid fa-clock" aria-hidden="true"></i>草案已发送，等待详情页应用
              </button>
              <button v-if="message.adopted" class="copilot-adopt-button is-adopted" type="button" disabled title="该回答已回填至工单">
                <i class="fa-solid fa-circle-check" aria-hidden="true"></i>已回填工单
              </button>
              <button v-if="message.question && message.question === lastFailedQuestion" type="button" title="使用同一问题重新生成回答" @click="void sendMessage(message.question)">
                <i class="fa-solid fa-rotate-right" aria-hidden="true"></i>重新生成
              </button>
              <button type="button" :disabled="Boolean(message.feedback)" :class="{ 'is-submitted': message.feedback === 'like' }" @click="submitLike(message)">
                <i class="fa-regular fa-thumbs-up" aria-hidden="true"></i>{{ message.feedback === 'like' ? '已反馈' : '有帮助' }}
              </button>
              <button type="button" :disabled="Boolean(message.feedback)" :class="{ 'is-submitted': message.feedback === 'dislike' }" @click="openDislikeDialog(message)">
                <i class="fa-regular fa-thumbs-down" aria-hidden="true"></i>{{ message.feedback === 'dislike' ? '已反馈' : '需改进' }}
              </button>
              <button v-if="referencedOrder" type="button" @click="openWorkOrder(referencedOrder)"><i class="fa-regular fa-file-lines" aria-hidden="true"></i>查看工单</button>
            </div>
          </div>
        </section>
      </template>

      <p v-if="chatError" class="copilot-error" role="alert"><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i>{{ chatError }}</p>
    </div>

    <div v-if="agentMirror" class="copilot-agent-mirror" :class="{ 'is-running': agentMirrorIsRunning, 'is-error': agentMirrorIsError, 'is-done': agentMirrorIsDone }" role="status">
      <span class="copilot-agent-mirror-dot" :class="{ 'is-pulse': agentMirrorIsRunning }">
        <i v-if="agentMirrorIsDone" class="fa-solid fa-check"></i>
        <i v-else-if="agentMirrorIsError" class="fa-solid fa-triangle-exclamation"></i>
      </span>
      <span class="copilot-agent-mirror-copy">
        <b>{{ agentMirrorLabel }}</b>
        <em>{{ agentMirror.message }}</em>
      </span>
      <div v-if="agentMirrorIsRunning" class="copilot-agent-mirror-stages" aria-label="Agent 阶段">
        <span
          v-for="(phase, index) in ADOPT_AGENT_PHASES"
          :key="phase"
          class="copilot-agent-mirror-stage"
          :class="{ 'is-done': agentMirrorPhaseIndex > index, 'is-current': agentMirrorPhaseIndex === index }"
          :title="phase"
        ></span>
      </div>
      <button
        v-if="agentMirror.workOrderId"
        class="copilot-agent-mirror-open"
        type="button"
        title="打开当前工单详情查看草案"
        @click="openMirroredWorkOrder"
      >
        <i class="fa-solid fa-file-lines" aria-hidden="true"></i>查看工单详情
      </button>
      <button type="button" title="关闭 Agent 状态提示" aria-label="关闭 Agent 状态提示" @click="agentMirror = null">
        <i class="fa-solid fa-xmark" aria-hidden="true"></i>
      </button>
    </div>

    <footer class="copilot-composer">
      <div class="copilot-quick-actions" @wheel="handleStripWheel">
        <button type="button" @click="openManual"><i class="fa-solid fa-book" aria-hidden="true"></i>调用手册</button>
        <button type="button" @click="openOrderHistory"><i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i>查历史工单</button>
      </div>

      <div v-if="attachments.length" class="copilot-attachments">
        <div v-for="attachment in attachments" :key="attachment.localId" class="copilot-attachment-chip">
          <button type="button" :disabled="!attachment.backendId" @click="openAttachment(attachment)">
            <i :class="attachment.status === 'uploading' ? 'fa-solid fa-spinner fa-spin' : attachment.status === 'error' ? 'fa-solid fa-circle-exclamation' : attachment.status === 'unsupported' ? 'fa-solid fa-file-circle-xmark' : 'fa-solid fa-paperclip'" aria-hidden="true"></i>
            <span>{{ attachment.name }}</span>
            <small>{{ attachment.status === 'uploading' ? '上传中' : attachment.status === 'error' ? '上传失败' : attachment.status === 'unsupported' ? '不支持' : '已上传' }}</small>
          </button>
          <button class="copilot-attachment-remove" type="button" title="移除附件" aria-label="移除附件" @click="removeAttachment(attachment.localId)">
            <i class="fa-solid fa-xmark" aria-hidden="true"></i>
          </button>
        </div>
      </div>

      <p v-if="attachmentNotice" class="copilot-attachment-notice" role="note">
        <i class="fa-solid fa-circle-info" aria-hidden="true"></i>{{ attachmentNotice }}
      </p>

      <div class="copilot-input-shell" :class="{ 'has-error': Boolean(chatError) }">
        <textarea
          ref="chatInput"
          v-model="draft"
          rows="3"
          :disabled="streaming || creatingConversation"
          placeholder="点击上方按钮反馈结果，或直接输入设备问题…"
          @keydown="handleKeydown"
          @paste="handlePaste"
        ></textarea>
        <div class="copilot-input-actions">
          <div>
            <input ref="fileInput" class="copilot-file-input" type="file" multiple accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.csv" @change="selectFiles">
            <input ref="cameraInput" class="copilot-file-input" type="file" accept="image/*" capture="environment" @change="selectFiles">
            <button class="copilot-attach-button" type="button" title="添加附件" aria-label="添加附件" :disabled="streaming" @click="fileInput?.click()">
              <i class="fa-solid fa-paperclip" aria-hidden="true"></i>
            </button>
            <button class="copilot-camera-button" type="button" title="拍照上传" aria-label="拍照上传" :disabled="streaming" @click="cameraInput?.click()">
              <i class="fa-solid fa-camera" aria-hidden="true"></i>
            </button>
          </div>
          <button class="copilot-send-button" type="button" :disabled="!canSend" :title="streaming ? '停止生成' : '发送'" aria-label="发送消息" @click="() => sendMessage()">
            <i :class="streaming ? 'fa-solid fa-square' : 'fa-solid fa-arrow-up'" aria-hidden="true"></i>
          </button>
        </div>
      </div>
    </footer>

    <Transition name="copilot-drawer">
      <section v-if="historyOpen" class="copilot-history" aria-label="历史对话">
        <header>
          <div><h3>会话历史记录</h3><p>优先从账号会话恢复，本地缓存用于离线兜底</p></div>
          <button type="button" aria-label="关闭历史对话" @click="historyOpen = false"><i class="fa-solid fa-xmark" aria-hidden="true"></i></button>
        </header>
        <div class="copilot-history-list">
          <button class="copilot-new-chat" type="button" :disabled="creatingConversation" @click="startNewConversation"><i class="fa-solid fa-plus" aria-hidden="true"></i>新建对话</button>
          <p v-if="!historyRecords.length" class="copilot-history-empty">发送消息后，会话会自动保存在这里。</p>
          <div v-for="record in historyRecords" :key="record.id" class="copilot-history-row">
            <button type="button" class="copilot-history-open" @click="restoreConversation(record)">
              <strong>{{ record.title }}</strong><small>{{ formatHistoryTime(record.savedAt) }}</small>
            </button>
            <div class="copilot-history-actions">
              <button type="button" title="重命名" aria-label="重命名会话" @click="renameConversation(record)"><i class="fa-solid fa-pen" aria-hidden="true"></i></button>
              <button type="button" title="删除" aria-label="删除会话" @click="deleteConversation(record)"><i class="fa-solid fa-trash" aria-hidden="true"></i></button>
            </div>
          </div>
        </div>
      </section>
    </Transition>

    <el-dialog v-model="dislikeOpen" title="反馈改进意见" width="420px" append-to-body>
      <div class="copilot-feedback-body">
        <p class="copilot-feedback-tip">该回答需要改进的地方（单选）：</p>
        <el-radio-group v-model="dislikeType" class="copilot-feedback-types">
          <el-radio v-for="option in FEEDBACK_CATEGORIES" :key="option.value" :value="option.value">{{ option.label }}</el-radio>
        </el-radio-group>
        <el-input
          v-model="dislikeCorrected"
          type="textarea"
          :rows="4"
          maxlength="2000"
          show-word-limit
          placeholder="可选：补充你认为正确的答案或说明"
        />
      </div>
      <template #footer>
        <el-button @click="dislikeOpen = false">取消</el-button>
        <el-button type="primary" :loading="dislikeSubmitting" @click="submitDislike">提交反馈</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="adoptOpen" title="采纳到工单" width="600px" append-to-body>
      <div class="copilot-adopt-body">
        <!-- Chat 内 Agent 运行阶段（DRAFT_DISPOSAL，流式） -->
        <div v-if="adoptGenerating" class="copilot-adopt-agent">
          <div class="copilot-adopt-agent-head">
            <span class="copilot-adopt-agent-spinner"></span>
            <b>Agent 正在生成处置草案</b>
            <em>{{ adoptPhase }}</em>
            <button type="button" title="取消生成" aria-label="取消生成" @click="cancelAdoptGeneration"><i class="fa-solid fa-stop"></i></button>
          </div>
          <div class="copilot-adopt-agent-stages">
            <span
              v-for="(phase, index) in ADOPT_AGENT_PHASES"
              :key="phase"
              class="copilot-adopt-agent-stage"
              :class="{ 'is-done': adoptPhaseIndex > index, 'is-current': adoptPhaseIndex === index }"
            >
              <i :class="adoptPhaseIndex > index ? 'fa-solid fa-check' : adoptPhaseIndex === index ? 'fa-solid fa-spinner fa-spin' : 'fa-regular fa-circle'"></i>
              {{ phase }}
            </span>
          </div>
        </div>

        <div class="copilot-adopt-order-pick">
          <label>目标工单</label>
          <span class="copilot-adopt-order-chip"><i class="fa-solid fa-file-invoice" aria-hidden="true"></i>{{ orderCode(referencedOrder) }}</span>
        </div>

        <div class="copilot-adopt-section">
          <div class="copilot-adopt-head"><span>故障原因分析</span></div>
          <el-input v-model="adoptDraft.cause" type="textarea" :rows="2" readonly placeholder="生成中…" />
        </div>
        <div class="copilot-adopt-section">
          <div class="copilot-adopt-head"><span>排查与处置措施</span></div>
          <div v-if="Array.isArray(adoptDraft.steps) && adoptDraft.steps.length" class="copilot-adopt-steps">
            <div v-for="(step, index) in adoptDraft.steps" :key="step.id || index" class="copilot-adopt-step">
              <span class="copilot-adopt-step-index">{{ index + 1 }}</span>
              <div class="copilot-adopt-step-main">
                <div class="copilot-adopt-step-title">
                  <span>{{ step.title }}</span>
                  <em v-if="step.risk" :class="`is-${String(step.risk)}`">{{ step.risk }}</em>
                  <i v-if="step.required" class="fa-solid fa-circle-check" aria-label="必填"></i>
                </div>
                <p v-if="step.content">{{ step.content }}</p>
                <ul v-if="step.safetyChecks?.length" class="copilot-adopt-step-checks">
                  <li v-for="check in step.safetyChecks" :key="check">{{ check }}</li>
                </ul>
              </div>
            </div>
            <p class="copilot-adopt-steps-tip"><i class="fa-solid fa-circle-info" aria-hidden="true"></i>草案由真实 AgentRun 生成（DRAFT_DISPOSAL），应用需在工单详情页预览差异后点击「应用草案」。</p>
          </div>
          <el-input v-else v-model="adoptStepsText" type="textarea" :rows="6" readonly placeholder="生成中…" />
        </div>
        <div class="copilot-adopt-section">
          <div class="copilot-adopt-head"><span>更换配件与耗材</span></div>
          <el-input v-model="adoptDraft.materials" type="textarea" :rows="2" readonly placeholder="生成中…" />
        </div>
        <div class="copilot-adopt-section">
          <div class="copilot-adopt-head"><span>安全风险提醒</span></div>
          <el-input v-model="adoptDraft.riskReminder" type="textarea" :rows="2" readonly placeholder="生成中…" />
        </div>

        <el-checkbox v-model="adoptIncludeSources">附带本次引用的手册来源（便于工单质量审计与定责）</el-checkbox>
        <p v-if="adoptRunId" class="copilot-adopt-run-tip"><i class="fa-solid fa-circle-check" aria-hidden="true"></i>Agent 运行：{{ adoptRunId }}<template v-if="adoptDraftId"> · 草案 {{ adoptDraftId }}</template><template v-if="adoptRunStatus"> · {{ adoptRunStatus }}</template></p>
        <p v-if="adoptRaw" class="copilot-adopt-raw-tip"><i class="fa-solid fa-circle-info" aria-hidden="true"></i>草稿生成受限，已直接带入回答原文，请人工核对。</p>
      </div>
      <template #footer>
        <el-button :loading="adoptGenerating" :disabled="!adoptTargetOrder" @click="loadAdoptDraft">重新生成</el-button>
        <el-button @click="adoptOpen = false">取消</el-button>
        <el-button type="primary" :loading="adoptSubmitting" :disabled="!adoptTargetOrder || adoptGenerating || !adoptRunId" @click="submitAdopt">发送草案到详情页待应用</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="smartCreateOpen" title="智能新建工单" width="560px" append-to-body :close-on-click-modal="false" @close="handleSmartCreateDialogClose">
      <div class="copilot-smart-create-body">
        <div v-if="smartCreateGenerating" class="copilot-adopt-agent">
          <div class="copilot-adopt-agent-head">
            <span class="copilot-adopt-agent-spinner"></span>
            <b>Agent 正在整理新工单</b>
            <em>{{ smartCreatePhase }}</em>
            <button type="button" title="停止整理" aria-label="停止整理" @click="cancelSmartCreateGeneration"><i class="fa-solid fa-stop"></i></button>
          </div>
          <div class="copilot-adopt-agent-stages">
            <span
              v-for="(phase, index) in SMART_CREATE_AGENT_PHASES"
              :key="phase"
              class="copilot-adopt-agent-stage"
              :class="{ 'is-done': smartCreatePhaseIndex > index, 'is-current': smartCreatePhaseIndex === index }"
            >
              <i :class="smartCreatePhaseIndex > index ? 'fa-solid fa-check' : smartCreatePhaseIndex === index ? 'fa-solid fa-spinner fa-spin' : 'fa-regular fa-circle'"></i>
              {{ phase }}
            </span>
          </div>
        </div>

        <div v-if="smartCreateMessage" class="copilot-smart-create-summary">
          <div><span>设备</span><strong>{{ deviceName }}</strong></div>
          <div><span>工单标题</span><strong>{{ smartCreateTitle }}</strong></div>
          <div><span>故障描述</span><p>{{ smartCreateIssue }}</p></div>
        </div>

        <div v-if="smartCreateConfirmationId && !smartCreateOrder" class="copilot-smart-create-confirm">
          <div class="copilot-smart-create-confirm-icon"><i class="fa-solid fa-file-circle-check" aria-hidden="true"></i></div>
          <div>
            <strong>工单草案已整理完成</strong>
            <p>确认后才会创建正式工单，当前不会写入任何工单数据。</p>
          </div>
        </div>

        <div v-if="smartCreateOrder" class="copilot-smart-create-success">
          <i class="fa-solid fa-circle-check" aria-hidden="true"></i>
          <div>
            <strong>工单已创建</strong>
            <p>{{ orderCode(smartCreateOrder) }} · 状态：{{ rowText(smartCreateOrder, ['status'], '待确认') }}</p>
          </div>
        </div>

        <p v-if="smartCreateError" class="copilot-smart-create-error" role="alert"><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i>{{ smartCreateError }}</p>
        <p v-if="smartCreateRunId" class="copilot-adopt-run-tip"><i class="fa-solid fa-route" aria-hidden="true"></i>Agent 运行：{{ smartCreateRunId }}</p>
      </div>
      <template #footer>
        <el-button v-if="smartCreateConfirmationId && !smartCreateOrder" :loading="smartCreateConfirming" @click="cancelSmartCreate">取消创建</el-button>
        <el-button v-else @click="closeSmartCreateDialog">关闭</el-button>
        <el-button v-if="smartCreateConfirmationId && !smartCreateOrder" type="primary" :loading="smartCreateConfirming" :disabled="smartCreateGenerating" @click="confirmSmartCreate">确认创建工单</el-button>
        <el-button v-if="smartCreateOrder" type="primary" @click="openCreatedOrderFromDialog">打开工单</el-button>
      </template>
    </el-dialog>
  </aside>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/modules'
import { renderMarkdownWithCitations } from '@/utils/markdown'
import type { AiFeedbackCategory, AiFeedbackSubmitRequest, ChatReferenceEvidence, WorkOrderAdoptDraft } from '@/types'
import {
  AGENT_EVENT_APPLIED,
  AGENT_EVENT_BIND_WORK_ORDER,
  AGENT_EVENT_DRAFT_READY,
  AGENT_EVENT_FAILED,
  AGENT_EVENT_PROGRESS,
  AGENT_EVENT_STARTED,
  dispatchAgentEvent,
  normalizeAgentPayload,
  type AgentEventPayload
} from '@/services/agentEvents'

type DataRow = Record<string, unknown>
type MessageRole = 'user' | 'assistant' | 'system'

type CopilotReference = {
  id: string
  title: string
  subtitle: string
  route: string
  icon: string
  page?: number | string
}

type CopilotMessage = {
  id: string
  role: MessageRole
  content: string
  loading?: boolean
  references?: CopilotReference[]
  imageUrls?: string[]
  canAdopt?: boolean
  adopted?: boolean
  /** 采纳草案已发送到详情页（AgentRun），等待用户应用 */
  draftSent?: boolean
  /** 采纳草案对应的 AgentRun id */
  draftRunId?: string
  /** 处置草案后台生成中（消息内联状态，不阻塞页面） */
  adoptRunning?: boolean
  /** 处置草案已生成，可查看/发送 */
  adoptReady?: boolean
  /** 无引用工单时，智能新建工单 Agent 已完成创建 */
  smartOrderCreated?: boolean
  smartOrderId?: string
  /** 智能新建工单后台整理中 */
  smartCreating?: boolean
  question?: string
  backendMessageId?: string
  feedback?: 'like' | 'dislike'
}

type HistoryRecord = {
  id: string
  title: string
  deviceId: string
  savedAt: number
  messages: CopilotMessage[]
  /** 会话各自的工单引用：恢复会话时还原，取消引用只影响当前会话，互不污染。 */
  workOrder?: DataRow | null
}

type UploadedAttachment = {
  localId: string
  name: string
  status: 'uploading' | 'ready' | 'error' | 'unsupported'
  kind: 'image' | 'file'
  backendId?: string
  imageUrl?: string
}

const HISTORY_STORAGE_KEY = 'aifix:workbench-copilot:history'
const CONVERSATION_STORAGE_KEY = 'aifix-chat-conversation-id'

const FEEDBACK_CATEGORIES: Array<{ value: AiFeedbackCategory; label: string }> = [
  { value: 'FACT_ERROR', label: '事实错误' },
  { value: 'SOURCE_ERROR', label: '来源错误' },
  { value: 'STEP_MISSING', label: '步骤缺失' },
  { value: 'SAFETY_RISK', label: '安全风险' },
  { value: 'FORMAT_ISSUE', label: '格式问题' },
  { value: 'RETRIEVAL_MISS', label: '检索遗漏' },
  { value: 'OTHER', label: '其他' }
]

/** 阶段机：文案由真实链路信号驱动（检索→分析→流式），不循环；超时给出静态"仍在处理"提示。*/
type StagePhase = 'retrieving' | 'analyzing' | 'streaming' | 'idle'
const STAGE_TIMEOUT_MS = 20000
const stagePhase = ref<StagePhase>('idle')
const stageIntent = ref('DEVICE')
const stageStalled = ref(false)
const activeQuestion = ref('')
let stageStallTimer: number | null = null

/** 开单/报修倾向关键词：仅用于阶段文案选择，不影响任何业务逻辑。*/
const TICKET_INTENT_PATTERN = /(开单|报修|创建工单|提交工单|提报|派单|生成工单)/

function guessStageIntent(question: string) {
  return /(设备|故障|异常|报警|维修|检修|保养|步骤|怎么|如何|检查|排查|手册|SOP|参数|扭矩)/i.test(question) ? 'DEVICE' : 'OTHER'
}

const currentStageText = computed(() => {
  if (stageStalled.value) return '仍在处理，请稍候…'
  if (stagePhase.value === 'analyzing') {
    if (stageIntent.value === 'GREETING' || stageIntent.value === 'IRRELEVANT') return '正在生成回复…'
    return TICKET_INTENT_PATTERN.test(activeQuestion.value) ? '正在分析故障原因…' : '正在生成检修步骤…'
  }
  if (stagePhase.value === 'retrieving') {
    if (stageIntent.value === 'GREETING' || stageIntent.value === 'IRRELEVANT') return '正在生成回复…'
    return '正在检索知识库…'
  }
  return '正在处理…'
})

function startLoadingStages(question: string, intent?: string) {
  stopLoadingStages()
  activeQuestion.value = question
  stageIntent.value = intent || guessStageIntent(question)
  stagePhase.value = 'retrieving'
  stageStalled.value = false
  stageStallTimer = window.setTimeout(() => {
    stageStalled.value = true
  }, STAGE_TIMEOUT_MS)
}

/** 后端 session 事件到达：检索已完成，进入模型分析阶段。*/
function advanceLoadingStage(phase: StagePhase) {
  if (phase === 'streaming' || stagePhase.value === 'idle') return
  stagePhase.value = phase
  stageStalled.value = false
  if (stageStallTimer !== null) {
    window.clearTimeout(stageStallTimer)
    stageStallTimer = null
  }
  stageStallTimer = window.setTimeout(() => {
    stageStalled.value = true
  }, STAGE_TIMEOUT_MS)
}

function stopLoadingStages() {
  stagePhase.value = 'idle'
  stageStalled.value = false
  if (stageStallTimer !== null) {
    window.clearTimeout(stageStallTimer)
    stageStallTimer = null
  }
}

const devices = ref<DataRow[]>([])
const knowledgeDocuments = ref<DataRow[]>([])
// 开局设备为空：每次打开工作台都从欢迎页开始，不恢复上次设备/会话，
// 设备由用户显式选择，或引用工单时自动带出。
const selectedDeviceId = ref('')
const messages = ref<CopilotMessage[]>([])
const historyRecords = ref<HistoryRecord[]>(readStoredHistory())
const conversationId = ref('')
const draft = ref('')
const attachments = ref<UploadedAttachment[]>([])
const attachmentNotice = ref('')
const loadingContext = ref(false)
const contextError = ref('')
const chatError = ref('')
const streaming = ref(false)
const creatingConversation = ref(false)
const historyOpen = ref(false)
const referencedOrder = ref<DataRow | null>(null)
const chatScroller = ref<HTMLElement | null>(null)
const chatInput = ref<HTMLTextAreaElement | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const cameraInput = ref<HTMLInputElement | null>(null)
const dislikeOpen = ref(false)
const dislikeTarget = ref<CopilotMessage | null>(null)
const dislikeType = ref<AiFeedbackCategory>('OTHER')
const dislikeCorrected = ref('')
const dislikeSubmitting = ref(false)

// 采纳到工单：目标工单 + 结构化草稿
// 预览编辑 + 确认回填
const adoptOpen = ref(false)
const adoptMessage = ref<CopilotMessage | null>(null)
const adoptTargetOrder = ref<DataRow | null>(null)
const adoptDraft = ref<WorkOrderAdoptDraft>({ cause: '', steps: '', materials: '', riskReminder: '' })
/** 步骤文本编辑视图：结构化步骤序列化为标题文本，便于人工整理。 */
const adoptStepsText = computed({
  get: () => (Array.isArray(adoptDraft.value.steps)
    ? adoptDraft.value.steps.map((step) => String(step.title || '')).filter(Boolean).join('\n')
    : adoptDraft.value.steps),
  set: (value: string) => {
    adoptDraft.value.steps = value
  }
})
const adoptGenerating = ref(false)
const adoptRaw = ref(false)
const adoptSubmitting = ref(false)
const adoptRunId = ref('')
const adoptDraftId = ref('')
const adoptRunStatus = ref('')
const adoptPhase = ref('')
let adoptAbortController: AbortController | null = null

const ADOPT_AGENT_PHASES = ['准备上下文', '检索知识', '生成草案', '风险检查', '等待人工确认'] as const
const adoptPhaseIndex = computed(() => {
  const index = ADOPT_AGENT_PHASES.findIndex((phase) => adoptPhase.value.includes(phase))
  return index
})

function cancelAdoptGeneration() {
  adoptAbortController?.abort()
  adoptGenerating.value = false
  adoptPhase.value = ''
  if (adoptMessage.value) {
    setMessage(adoptMessage.value.id, { adoptRunning: false })
  }
}
const adoptIncludeSources = ref(true)

// 无引用工单时：复用 work_order_submit Agent，先生成待确认操作，确认后才创建正式工单。
const smartCreateOpen = ref(false)
const smartCreateMessage = ref<CopilotMessage | null>(null)
const smartCreateGenerating = ref(false)
const smartCreateConfirming = ref(false)
const smartCreatePhase = ref('准备上下文')
const smartCreateRunId = ref('')
const smartCreateConfirmationId = ref('')
const smartCreateConfirmation = ref<DataRow | null>(null)
const smartCreateOrder = ref<DataRow | null>(null)
const smartCreateError = ref('')
let smartCreateAbortController: AbortController | null = null

const SMART_CREATE_AGENT_PHASES = ['准备上下文', '检索知识', '整理工单', '等待确认'] as const
const smartCreatePhaseIndex = computed(() => {
  const index = SMART_CREATE_AGENT_PHASES.findIndex((phase) => smartCreatePhase.value.includes(phase))
  return index < 0 ? 0 : index
})
const smartCreateRequest = computed(() => parseObject(smartCreateConfirmation.value?.requestJson))
const smartCreateTitle = computed(() => rowText(
  smartCreateRequest.value,
  ['title', 'workOrderTitle'],
  `${deviceName.value} 智能检修工单`
))
const smartCreateIssue = computed(() => rowText(
  smartCreateRequest.value,
  ['faultPhenomenon', 'problemDesc'],
  smartCreateMessage.value?.question || smartCreateMessage.value?.content || '当前对话中的设备问题'
))

function cancelSmartCreateGeneration() {
  if (smartCreateConfirmationId.value) {
    void cancelSmartCreate()
    return
  }
  const runId = smartCreateRunId.value
  smartCreateAbortController?.abort()
  if (runId) void api.cancelAgentRun(runId).catch(() => undefined)
  smartCreateGenerating.value = false
  smartCreatePhase.value = '已停止'
}

/** 当前工单 Agent 运行状态镜像（详情页/工作台派发，Chat 只展示不重复启动）。 */
const agentMirror = ref<AgentEventPayload | null>(null)
const agentMirrorLabel = computed(() => {
  const mirror = agentMirror.value
  if (!mirror) return ''
  if (mirror.workOrderId) return `工单 ${shortOrderCode({ id: mirror.workOrderId, workOrderId: mirror.workOrderId } as DataRow)} Agent`
  return 'Agent'
})
let abortController: AbortController | null = null
let conversationEpoch = 0
let historyRequestEpoch = 0

const currentDevice = computed(() => devices.value.find((device) => deviceKey(device) === selectedDeviceId.value) || devices.value[0] || null)
const deviceModel = computed(() => rowText(currentDevice.value, ['deviceModel', 'model', 'deviceCode', 'code'], '当前设备'))
const deviceName = computed(() => rowText(currentDevice.value, ['deviceName', 'name', 'deviceCode', 'code'], deviceModel.value))
const deviceDisplayText = computed(() => {
  const selected = devices.value.find((device) => deviceKey(device) === selectedDeviceId.value)
  return selected ? deviceDisplayName(selected) : '未选择设备'
})
const serviceStatus = computed(() => contextError.value
  ? '业务数据连接异常'
  : creatingConversation.value
    ? '正在创建新会话'
    : loadingContext.value
      ? '正在连接业务数据'
      : '模型服务在线')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 11) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 19) return '下午好'
  return '晚上好'
})
const relatedKnowledge = computed(() => {
  const keywords = [deviceModel.value, deviceName.value].filter((value) => value && value !== '当前设备')
  const matches = knowledgeDocuments.value.filter((document) => {
    const text = `${rowText(document, ['title', 'fileName'], '')} ${rowText(document, ['deviceModel', 'deviceType'], '')}`.toLowerCase()
    return keywords.some((keyword) => text.includes(keyword.toLowerCase()))
  })
  return (matches.length ? matches : knowledgeDocuments.value).slice(0, 2)
})
// 有附件时必须全部上传完成（且成功）才能发送，避免携带半成品附件或与 uploading 竞态。
// 流式进行中始终可点：按钮切换为"停止生成"，用于中断 Abort 当前请求。
const canSend = computed(() => {
  if (streaming.value) return true
  return !creatingConversation.value && Boolean(selectedDeviceId.value)
    && (Boolean(draft.value.trim()) || (attachments.value.length > 0 && attachments.value.every((attachment) => attachment.status === 'ready' || attachment.status === 'unsupported')))
})

function unwrap(value: unknown): unknown {
  if (value && typeof value === 'object' && 'data' in value) return (value as { data?: unknown }).data
  return value
}

function rows(value: unknown): DataRow[] {
  const unwrapped = unwrap(value)
  return Array.isArray(unwrapped) ? unwrapped.filter((item): item is DataRow => Boolean(item) && typeof item === 'object') : []
}

function asRow(value: unknown): DataRow | null {
  const unwrapped = unwrap(value)
  return unwrapped && typeof unwrapped === 'object' && !Array.isArray(unwrapped) ? unwrapped as DataRow : null
}

function parseObject(value: unknown): DataRow | null {
  if (value && typeof value === 'object' && !Array.isArray(value)) return value as DataRow
  if (typeof value !== 'string' || !value.trim()) return null
  try {
    const parsed = JSON.parse(value)
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed as DataRow : null
  } catch {
    return null
  }
}

function rowText(row: DataRow | null | undefined, keys: string[], fallback = ''): string {
  if (!row) return fallback
  for (const key of keys) {
    const value = row[key]
    if (value !== undefined && value !== null && String(value).trim()) return String(value)
  }
  return fallback
}

function deviceKey(device: DataRow) {
  return rowText(device, ['id', 'deviceId', 'deviceCode', 'code'], deviceDisplayName(device))
}

function deviceDisplayName(device: DataRow) {
  const model = rowText(device, ['deviceModel', 'model', 'deviceCode', 'code'], '')
  const name = rowText(device, ['deviceName', 'name'], model || '未命名设备')
  return model && !name.includes(model) ? `${model} ${name}` : name
}

function orderCode(order: DataRow | null | undefined) {
  return rowText(order, ['code', 'workOrderNo', 'id'], '当前工单')
}

function orderReference(order: DataRow | null | undefined) {
  return rowText(order, ['backendId', 'id', 'workOrderId', 'workOrderNo', 'code'], '')
}

/** 工单号过长时省略显示，例如 WO20260808225215A737DA4B -> WO2026…A737DA4B。 */
function shortOrderCode(order: DataRow | null | undefined) {
  const code = orderCode(order)
  if (code.length <= 12) return code
  return `${code.slice(0, 6)}…${code.slice(-6)}`
}

function documentReference(document: DataRow): CopilotReference {
  const id = rowText(document, ['id', 'documentId'], '')
  const title = rowText(document, ['title', 'fileName'], '知识资料')
  const type = rowText(document, ['fileType', 'sourceType'], '知识文档')
  const pageText = rowText(document, ['pageNo', 'pageNumber'], '')
  return {
    id: `document:${id || title}`,
    title,
    subtitle: rowText(document, ['sectionTitle', 'fileName'], type),
    page: pageText ? Number(pageText) || pageText : undefined,
    route: id ? `/knowledge/viewer?documentId=${encodeURIComponent(id)}${pageText ? `&page=${encodeURIComponent(pageText)}` : ''}` : 'knowledge',
    icon: type.toUpperCase().includes('PDF') ? 'fa-solid fa-file-pdf' : 'fa-solid fa-file-lines'
  }
}

function mapChatReference(reference: string | ChatReferenceEvidence, index: number): CopilotReference {
  if (typeof reference === 'string') {
    const matched = knowledgeDocuments.value.find((document) => rowText(document, ['title', 'fileName', 'id'], '') === reference)
    return matched ? documentReference(matched) : {
      id: `reference:${index}:${reference}`,
      title: reference,
      subtitle: '知识库引用',
      route: 'knowledge',
      icon: 'fa-solid fa-file-lines'
    }
  }
  const location = reference.sourceLocation
  const documentId = String(reference.documentId ?? location?.documentId ?? '')
  const page = reference.pageNo ?? location?.pageNumber
  const viewerUrl = location?.viewerUrl
  const route = viewerUrl || (documentId ? `/knowledge/viewer?documentId=${encodeURIComponent(documentId)}${page ? `&page=${page}` : ''}` : 'knowledge')
  const title = reference.title || location?.fileName || `知识资料 ${index + 1}`
  const subtitle = location?.sectionTitle || '知识库引用'
  const looksTabular = /(表格|对照表|参数表|图|图表|tab)/i.test(`${subtitle}${title}`)
  return {
    id: `reference:${reference.chunkId ?? reference.imageId ?? documentId ?? index}`,
    title,
    subtitle,
    page: page ?? undefined,
    route,
    icon: reference.evidenceType === 'IMAGE' ? 'fa-solid fa-image' : looksTabular ? 'fa-solid fa-table' : 'fa-solid fa-file-lines'
  }
}

function dispatchWorkspaceRoute(route: string) {
  window.dispatchEvent(new CustomEvent('aifix:open-workbench-tab', {
    detail: { route },
    bubbles: true,
    cancelable: true
  }))
}

function openReference(reference: CopilotReference) {
  dispatchWorkspaceRoute(reference.route)
}

function openWorkOrder(order: DataRow) {
  const reference = orderReference(order) || orderCode(order)
  dispatchWorkspaceRoute(`workorders/${encodeURIComponent(reference)}`)
}

function openManual() {
  const document = relatedKnowledge.value[0] || knowledgeDocuments.value[0]
  if (document) {
    openReference(documentReference(document))
    return
  }
  dispatchWorkspaceRoute('knowledge')
}

function openOrderHistory() {
  dispatchWorkspaceRoute('tasks')
}

function openAttachment(attachment: UploadedAttachment) {
  if (attachment.backendId) dispatchWorkspaceRoute(`attachments/${encodeURIComponent(attachment.backendId)}`)
}

function handleDeviceChange() {
  // 切换设备 = 开始新对话：归档当前会话并清空上下文，避免 A 设备的问题带到 B 设备的检索。
  invalidateConversationWork()
  historyRequestEpoch += 1
  try {
    archiveCurrentConversation()
  } catch {
    // 归档失败不得阻断设备切换。
  }
  messages.value = []
  conversationId.value = ''
  chatError.value = ''
  referencedOrder.value = null
  attachments.value = []
  attachmentNotice.value = ''
  localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  void nextTick(() => chatInput.value?.focus())
}

/** 点击内联引用锚点：data-cites 编号按 1 基索引映射到 message.references 后跳转 PDF 页码。*/
/** 点击代码块复制按钮：复制 pre 内代码文本。 */
function handleAnswerClick(event: MouseEvent, message: CopilotMessage) {
  const target = event.target as HTMLElement | null
  const copyButton = target?.closest?.('button.copilot-code-copy') as HTMLElement | null
  if (copyButton) {
    const pre = copyButton.closest('pre')
    const code = pre?.querySelector('code')?.textContent || pre?.textContent || ''
    if (code.trim()) {
      void navigator.clipboard.writeText(code).then(() => {
        ElMessage.success('代码已复制')
      }).catch(() => {
        chatError.value = '浏览器未允许复制，请手动选择文本。'
      })
    }
    return
  }
  const citation = target?.closest?.('sup.copilot-citation') as HTMLElement | null
  if (!citation) return
  const indices = String(citation.dataset.cites || '')
    .split(',')
    .map(Number)
    .filter(Number.isFinite)
  const reference = message.references?.find((item, index) => indices.includes(index + 1))
  if (reference) openReference(reference)
}

/** 引用条横向滚动状态：驱动左右渐隐遮罩显隐。*/
function updateStripScroll(event: Event) {
  const element = event.currentTarget as HTMLElement
  if (!element) return
  element.classList.toggle('can-scroll-left', element.scrollLeft > 4)
  element.classList.toggle('can-scroll-right', element.scrollLeft + element.clientWidth < element.scrollWidth - 4)
}

/** 鼠标滚轮横向滚动：可横向滚动时将垂直滚轮增量转为 scrollLeft（Windows 滚轮默认不横滚）。*/
function handleStripWheel(event: WheelEvent) {
  const element = event.currentTarget as HTMLElement
  if (!element || element.scrollWidth <= element.clientWidth) return
  const delta = Math.abs(event.deltaY) > Math.abs(event.deltaX) ? event.deltaY : event.deltaX
  if (!delta) return
  element.scrollLeft += delta
  event.preventDefault()
}

function refreshStripMasks() {
  document.querySelectorAll<HTMLElement>('#chat-assistant .copilot-source-strip').forEach((element) => {
    element.classList.toggle('can-scroll-left', element.scrollLeft > 4)
    element.classList.toggle('can-scroll-right', element.scrollLeft + element.clientWidth < element.scrollWidth - 4)
  })
}

/** 引用工单时切换到工单所属设备并开启新对话（归档当前对话）。 */
function switchToOrderDevice(order: DataRow) {
  invalidateConversationWork()
  historyRequestEpoch += 1
  try {
    archiveCurrentConversation()
  } catch {
    // 归档失败不得阻断引用流程。
  }
  messages.value = []
  conversationId.value = ''
  chatError.value = ''
  localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  attachments.value = []
  attachmentNotice.value = ''
  const deviceId = rowText(order, ['deviceId'], '')
  if (deviceId) selectedDeviceId.value = deviceId
  referencedOrder.value = order
  historyOpen.value = false
}

/** 任务中心工单列表“引用”按钮：把工单引用到当前对话。 */
async function onReferenceWorkOrder(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const detail = event.detail
  const order = detail && typeof detail === 'object' && !Array.isArray(detail) ? (detail as { order?: DataRow }).order : undefined
  if (!order) return
  if (referencedOrder.value) {
    messages.value.push({
      id: createId('system'),
      role: 'system',
      content: `当前对话已引用工单 ${orderCode(referencedOrder.value)}，请先取消当前引用后再引用新工单。`
    })
    void scrollToBottom()
    return
  }
  const orderDeviceId = rowText(order, ['deviceId'], '')
  const conversationActive = messages.value.length > 0 || Boolean(conversationId.value)
  const deviceMismatch = Boolean(orderDeviceId) && orderDeviceId !== selectedDeviceId.value
  if (conversationActive && deviceMismatch) {
    // 对话进行中引用其他设备的工单：弹窗确认后再归档当前对话并切换设备。
    try {
      await ElMessageBox.confirm(
        `引用工单 ${orderCode(order)} 将切换到该工单所属设备并开启新对话，当前对话会被归档。是否继续？`,
        '切换到工单设备',
        { type: 'warning', confirmButtonText: '继续并切换', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
    switchToOrderDevice(order)
    return
  }
  // 开局（无进行中的对话）引用工单：直接自动带出设备并引用，不弹窗。
  if (deviceMismatch) selectedDeviceId.value = orderDeviceId
  referencedOrder.value = order
}

function setMessage(id: string, patch: Partial<CopilotMessage>) {
  const index = messages.value.findIndex((message) => message.id === id)
  if (index >= 0) messages.value[index] = { ...messages.value[index], ...patch }
}

/** 工作台打开工单详情后自动绑定当前工单：已绑定其他工单或对话进行中时弹窗确认，绝不静默切换。 */
function onBindWorkOrder(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const detail = event.detail
  const order = detail && typeof detail === 'object' && !Array.isArray(detail) ? (detail as { order?: DataRow }).order : undefined
  if (!order) return
  const targetKey = adoptOrderKey(order) || rowText(order, ['id', 'workOrderId', 'code'], '')
  if (!targetKey) return
  const currentKey = referencedOrder.value ? adoptOrderKey(referencedOrder.value) : ''
  if (currentKey && currentKey === targetKey) return
  const conversationActive = messages.value.length > 0 || Boolean(conversationId.value)
  if (conversationActive) {
    const hint = currentKey
      ? `当前对话已绑定工单 ${orderCode(referencedOrder.value)}，切换为 ${orderCode(order)} 将开启新对话并归档当前对话。`
      : `绑定工单 ${orderCode(order)} 将开启新对话并归档当前对话。`
    void ElMessageBox.confirm(hint, '切换工单上下文', {
      type: 'warning',
      confirmButtonText: '切换并绑定',
      cancelButtonText: '取消'
    }).then(() => {
      switchToOrderDevice(order)
    }).catch(() => undefined)
    return
  }
  switchToOrderDevice(order)
}

/** Chat 镜像工作台/详情页的 Agent 状态：只展示，不启动第二个 Agent。
 *  注意：Agent 运行不一定属于当前对话上下文（设备/工单），因此不按当前绑定工单过滤，
 *  卡面通过 workOrderId 明确标注归属工单，避免静默丢失其他工单的运行状态。 */
function handleAgentMirrorEvent(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const parsed = normalizeAgentPayload(event.detail)
  if (!parsed.runId && !parsed.workOrderId) return
  agentMirror.value = parsed
}

const agentMirrorIsRunning = computed(() => {
  const mirror = agentMirror.value
  if (!mirror) return false
  const status = String(mirror.status || '').toUpperCase()
  if (status === 'RUNNING' || status === 'CREATED' || status === 'WAITING_CONFIRMATION') return true
  return ADOPT_AGENT_PHASES.some((phase) => mirror.message.includes(phase))
})
const agentMirrorIsError = computed(() => String(agentMirror.value?.status || '').toUpperCase() === 'FAILED')
const agentMirrorIsDone = computed(() => {
  const status = String(agentMirror.value?.status || '').toUpperCase()
  return ['SUCCEEDED', 'SUCCESS', 'PARTIAL_SUCCESS', 'CANCELLED'].includes(status)
})
const agentMirrorPhaseIndex = computed(() => {
  const message = agentMirror.value?.message || ''
  const index = ADOPT_AGENT_PHASES.findIndex((phase) => message.includes(phase))
  return index
})

/** 从镜像状态卡跳转当前工单详情（工作台标签页打开，详情页/草案均在详情页查看）。 */
function openMirroredWorkOrder() {
  const workOrderId = agentMirror.value?.workOrderId
  if (workOrderId) {
    dispatchWorkspaceRoute(`workorders/${encodeURIComponent(workOrderId)}`)
    return
  }
  if (referencedOrder.value) openWorkOrder(referencedOrder.value)
}

/** 详情页应用草案后：把对应 Chat 消息标记为已回填。 */
function handleAgentApplied(event: Event) {
  if (!(event instanceof CustomEvent)) return
  const parsed = normalizeAgentPayload(event.detail)
  const runId = parsed.runId
  if (!runId) return
  const matched = messages.value.find((message) => message.draftRunId === runId || message.draftSent)
  if (matched) {
    setMessage(matched.id, { adopted: true, draftSent: false, draftRunId: undefined })
    ElMessage.success(`草案已应用至工单 ${parsed.workOrderId ? shortOrderCode({ id: parsed.workOrderId, workOrderId: parsed.workOrderId } as DataRow) : ''}`)
  }
  if (agentMirror.value && (!agentMirror.value.workOrderId || agentMirror.value.workOrderId === parsed.workOrderId)) {
    agentMirror.value = null
  }
}

function setMessageReferences(id: string, references: Array<string | ChatReferenceEvidence> | undefined) {
  // 空数组同样生效：done 无引用时必须清除旧引用（如 session 或历史会话残留）。
  if (!references?.length) {
    setMessage(id, { references: [] })
    return
  }
  setMessage(id, { references: references.map(mapChatReference) })
}

function invalidateConversationWork() {
  conversationEpoch += 1
  abortController?.abort()
  abortController = null
  streaming.value = false
  stopLoadingStages()
  cancelPendingDelta()
  return conversationEpoch
}

function upsertHistoryRecord(record: HistoryRecord) {
  const existingIndex = historyRecords.value.findIndex((item) => item.id === record.id)
  if (existingIndex >= 0) historyRecords.value.splice(existingIndex, 1)
  historyRecords.value.unshift(record)
  historyRecords.value = historyRecords.value.slice(0, 12)
}

/** 流式渲染节流：delta 先累积，rAF 每帧合并一次 setMessage + 滚动，避免低配设备逐字重排抖动。*/
let deltaBuffer = ''
let deltaFrame: number | null = null
const lastFailedQuestion = ref('')

function cancelPendingDelta() {
  deltaBuffer = ''
  if (deltaFrame !== null) {
    window.cancelAnimationFrame(deltaFrame)
    deltaFrame = null
  }
}

/** 用户手动上翻查看证据时（距底超过阈值）不强制拉回底部。*/
function scrollIfNearBottom() {
  const scroller = chatScroller.value
  if (!scroller) return
  if (scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 80) void scrollToBottom()
}

function queueAssistantDelta(messageId: string, chunk: string) {
  deltaBuffer += chunk
  if (deltaFrame !== null) return
  deltaFrame = requestAnimationFrame(() => {
    deltaFrame = null
    const buffered = deltaBuffer
    deltaBuffer = ''
    const current = messages.value.find((message) => message.id === messageId)
    setMessage(messageId, { content: `${current?.content || ''}${buffered}`, loading: true })
    scrollIfNearBottom()
  })
}

/** 中文输入法组合态回车不发送（拼音候选词确认阶段 Enter 不触发 sendMessage）。*/
function handleKeydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey) return
  if (event.isComposing || Boolean(((event.target as HTMLTextAreaElement | null) as { isComposing?: boolean } | null)?.isComposing)) return
  event.preventDefault()
  void sendMessage()
}

async function sendMessage(overrideText?: string) {
  if (streaming.value) {
    abortController?.abort()
    return
  }
  if (attachments.value.length && !attachments.value.every((attachment) => attachment.status === 'ready' || attachment.status === 'unsupported')) {
    chatError.value = attachments.value.some((attachment) => attachment.status === 'uploading')
      ? '附件仍在上传中，请等待上传完成后再发送。'
      : '部分附件上传失败，请重新添加后再发送。'
    return
  }
  if (!canSend.value) return
  const readyAttachments = attachments.value.filter((attachment) => attachment.status === 'ready')
  const question = (overrideText ?? draft.value).trim() || `请结合附件${readyAttachments.map((attachment) => attachment.name).join('、')} 分析当前设备问题。`
  if (!question) return

  const requestEpoch = conversationEpoch

  chatError.value = ''
  attachmentNotice.value = ''
  lastFailedQuestion.value = ''
  const readyImages = readyAttachments
    .filter((attachment) => attachment.kind === 'image')
    .map((attachment) => attachment.imageUrl)
    .filter((url): url is string => Boolean(url))
  messages.value.push({ id: createId('user'), role: 'user', content: question, imageUrls: readyImages })
  // 图片 URL 已随用户消息保留在气泡中，附件列表本轮即清空，避免后续文本追问重复携带旧图（幽灵传参）。
  attachments.value = []
  attachmentNotice.value = ''
  const assistantId = createId('assistant')
  messages.value.push({ id: assistantId, role: 'assistant', content: '', loading: true, question })
  draft.value = ''
  streaming.value = true
  startLoadingStages(question)
  abortController = new AbortController()
  await scrollToBottom()

  try {
    const result = await api.streamChat({
      message: question,
      conversationId: conversationId.value || undefined,
      deviceId: rowText(currentDevice.value, ['id', 'deviceId'], '') || undefined,
      deviceName: deviceName.value,
      deviceModel: deviceModel.value,
      workOrderId: referencedOrder.value ? rowText(referencedOrder.value, ['id', 'workOrderId'], '') || undefined : undefined,
      imageUrls: readyImages
    }, {
      signal: abortController.signal,
      onSession(session) {
        if (requestEpoch !== conversationEpoch) return
        if (session.conversationId) {
          conversationId.value = session.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, session.conversationId)
        }
        if (session.messageId) setMessage(assistantId, { backendMessageId: session.messageId })
        setMessageReferences(assistantId, session.references)
        // 检索阶段结束：按后端意图分类结果切换分析文案。
        if (session.intent) stageIntent.value = session.intent
        advanceLoadingStage('analyzing')
      },
      onDelta(content) {
        if (requestEpoch !== conversationEpoch) return
        // 首个内容到达后停止阶段文案，进入回答展示。
        stopLoadingStages()
        queueAssistantDelta(assistantId, content)
        void scrollToBottom()
      },
      onDone(event) {
        if (requestEpoch !== conversationEpoch) return
        if (event.conversationId) {
          conversationId.value = event.conversationId
          localStorage.setItem(CONVERSATION_STORAGE_KEY, event.conversationId)
        }
        if (event.messageId) setMessage(assistantId, { backendMessageId: event.messageId })
        if (event.answer) setMessage(assistantId, { content: event.answer })
        setMessageReferences(assistantId, event.references)
        // 后端启发式判定：回答有可沉淀内容（检修步骤/参数/证据）时展示"采纳到工单"入口。
        setMessage(assistantId, { canAdopt: Boolean(event.canAdopt) })
      }
    })
    if (requestEpoch !== conversationEpoch) return
    const current = messages.value.find((message) => message.id === assistantId)
    // 请求完成时以最终返回的引用为准（modules.ts 中 done 已覆盖 session 引用），
    // 不得再次优先恢复旧引用；引用数量随实际使用证据变化。
    const finalReferences = result.references?.length
      ? result.references.map(mapChatReference)
      : current?.references?.length
        ? current.references
        : []
    setMessage(assistantId, {
      content: current?.content || result.reply || '已完成检索，但本轮未返回可展示的文本结果。',
      loading: false,
      references: finalReferences
    })
    if (result.conversationId) {
      conversationId.value = result.conversationId
      localStorage.setItem(CONVERSATION_STORAGE_KEY, result.conversationId)
    }
    if (result.messageId) setMessage(assistantId, { backendMessageId: result.messageId })
  } catch (error) {
    if (requestEpoch !== conversationEpoch) return
    if ((error as Error)?.name === 'AbortError') {
      setMessage(assistantId, { content: '已停止生成。', loading: false })
    } else {
      const message = error instanceof Error ? error.message : '对话请求失败，请稍后重试。'
      chatError.value = message
      lastFailedQuestion.value = question
      setMessage(assistantId, { content: `暂时无法完成分析：${message}`, loading: false })
    }
  } finally {
    if (requestEpoch !== conversationEpoch) return
    streaming.value = false
    stopLoadingStages()
    cancelPendingDelta()
    abortController = null
    archiveCurrentConversation()
    void loadServerHistory()
    await scrollToBottom()
  }
}

/** 旧会话（部署前持久化）消息没有 question 字段，回退到对话中最近的用户提问。 */
function latestQuestionBefore(message: CopilotMessage): string {
  const index = messages.value.findIndex((item) => item.id === message.id)
  for (let cursor = index - 1; cursor >= 0; cursor -= 1) {
    const candidate = messages.value[cursor]
    if (candidate.role === 'user') return candidate.content
    if (candidate.question) return candidate.question
  }
  return ''
}

function feedbackPayload(message: CopilotMessage, correctedAnswer: string, feedbackType: AiFeedbackCategory): AiFeedbackSubmitRequest {
  const rawDeviceId = rowText(currentDevice.value, ['id', 'deviceId'], '')
  return {
    conversationId: conversationId.value || undefined,
    messageId: message.backendMessageId || undefined,
    deviceId: /^\d+$/.test(rawDeviceId) ? Number(rawDeviceId) : undefined,
    questionText: (message.question || latestQuestionBefore(message) || '用户通过工作台提交的AI反馈').slice(0, 1000),
    originalAnswer: message.content.slice(0, 5000),
    correctedAnswer: (correctedAnswer.trim() || message.content).slice(0, 5000),
    feedbackType,
    severity: 'MEDIUM',
    tags: [],
    expectedSources: []
  }
}

/** 点赞：直接提交，分类 OTHER、严重度 MEDIUM，修正答案兜底为原始回答。 */
async function submitLike(message: CopilotMessage) {
  if (message.feedback) return
  try {
    await api.submitAiFeedback(feedbackPayload(message, message.content, 'OTHER'))
    message.feedback = 'like'
    ElMessage.success('感谢反馈，已记录')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '反馈提交失败，请稍后重试')
  }
}

function openDislikeDialog(message: CopilotMessage) {
  dislikeTarget.value = message
  dislikeType.value = 'OTHER'
  dislikeCorrected.value = ''
  dislikeOpen.value = true
}

/** 点踩：弹窗收集分类与可选修正文本，修正答案为空时兜底为原始回答。 */
async function submitDislike() {
  const message = dislikeTarget.value
  if (!message || dislikeSubmitting.value) return
  dislikeSubmitting.value = true
  try {
    await api.submitAiFeedback(feedbackPayload(message, dislikeCorrected.value, dislikeType.value))
    message.feedback = 'dislike'
    dislikeOpen.value = false
    ElMessage.success('感谢反馈，已记录')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '反馈提交失败，请稍后重试')
  } finally {
    dislikeSubmitting.value = false
  }
}

function isImageFile(file: File) {
  return /^image\//i.test(file.type) || /\.(png|jpe?g|gif|webp|bmp|svg|heic|avif|tiff?)$/i.test(file.name)
}

function attachmentImageUrl(record: DataRow | null): string | undefined {
  const url = rowText(record, ['url', 'fileUrl'], '')
  if (!url || !/^(https?:|data:)/i.test(url)) {
    try {
      return url ? new URL(url, window.location.origin).href : undefined
    } catch {
      return undefined
    }
  }
  return url
}

async function selectFiles(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = Array.from(input.files || [])
  input.value = ''
  attachmentNotice.value = ''
  for (const file of selected) {
    // 非图片附件上传前拦截：不占用后端存储，仅给出提示并允许移除。
    if (!isImageFile(file)) {
      attachmentNotice.value = '文档附件暂不支持对话分析，已拦截未上传；仅图片附件会随消息发送，可点击右上角移除。'
      attachments.value.push({ localId: createId('attachment'), name: file.name, status: 'unsupported', kind: 'file' })
      continue
    }
    await uploadImageFile(file)
  }
}

/** 单个图片附件上传：文件选择、剪贴板粘贴、拍照三入口共用。*/
async function uploadImageFile(file: File) {
  const attachment: UploadedAttachment = { localId: createId('attachment'), name: file.name, status: 'uploading', kind: 'image' }
  attachments.value.push(attachment)
  try {
    const form = new FormData()
    form.append('file', file)
    const record = asRow(await (api.uploadAttachment(form) as Promise<unknown>))
    const backendId = rowText(record, ['id', 'attachmentId', 'fileId'], '')
    const index = attachments.value.findIndex((item) => item.localId === attachment.localId)
    if (index >= 0) attachments.value[index] = { ...attachments.value[index], backendId, imageUrl: attachmentImageUrl(record), status: backendId ? 'ready' : 'error' }
  } catch {
    const index = attachments.value.findIndex((item) => item.localId === attachment.localId)
    if (index >= 0) attachments.value[index] = { ...attachments.value[index], status: 'error' }
  }
}

/** 剪贴板粘贴图片（截图工具 Ctrl+V 直接上传），仅拦截图片，文本粘贴不受影响。*/
function handlePaste(event: ClipboardEvent) {
  if (streaming.value) return
  const files = Array.from(event.clipboardData?.items || [])
    .filter((item) => item.kind === 'file' && item.type.startsWith('image/'))
    .map((item) => item.getAsFile())
    .filter((file): file is File => Boolean(file))
  if (!files.length) return
  event.preventDefault()
  for (const file of files) void uploadImageFile(file)
}

function removeAttachment(localId: string) {
  attachments.value = attachments.value.filter((item) => item.localId !== localId)
  if (!attachments.value.length) attachmentNotice.value = ''
}

/** 统一以服务端数字 id 作为工单标识（与工作台 dispatchBindWorkOrder 归一化口径一致），
 * 避免引用行里 code/workOrderNo 导致草案事件在转发/iframe 校验时静默丢弃。 */
function normalizeWorkOrderId(order: DataRow): string {
  const backendId = rowText(order, ['backendId'], '')
  if (/^\d+$/.test(backendId)) return backendId
  const id = rowText(order, ['id', 'workOrderId'], '')
  if (/^\d+$/.test(id)) return id
  return rowText(order, ['code', 'workOrderNo'], '')
}

/** 当前设备未结工单（采纳目标候选）。*/
function adoptOrderKey(order: DataRow) {
  return normalizeWorkOrderId(order)
}

/** 打开"采纳到工单"：后台启动处置草案 Agent（不弹模态、无常驻卡，消息内联状态）。
 * 生成中按钮显示进度；生成完成后按钮变"查看处置草案"，点开对话框查看/发送。 */
function openAdoptDialog(message: CopilotMessage) {
  if (!referencedOrder.value) {
    openSmartCreateOrder(message)
    return
  }
  if (message.adoptRunning) {
    ElMessage.info('处置草案正在生成中。')
    return
  }
  adoptMessage.value = message
  adoptTargetOrder.value = referencedOrder.value
  if (message.adoptReady && adoptRunId.value) {
    // 已生成：直接打开查看/发送对话框，不重复启动。
    adoptOpen.value = true
    return
  }
  adoptRaw.value = false
  adoptIncludeSources.value = true
  adoptDraft.value = { cause: '', steps: '', materials: '', riskReminder: '' }
  setMessage(message.id, { adoptRunning: true, adoptReady: false })
  void loadAdoptDraft()
}

/** 从 Agent 状态卡或消息按钮打开草案查看/发送对话框（仅查看，不重新启动 Agent）。 */
function openAdoptResultDialog() {
  if (!adoptMessage.value || !adoptTargetOrder.value) return
  adoptOpen.value = true
}

/** 关闭 Agent 状态卡：仅隐藏镜像提示（采纳/新建工单已改消息内联，不依赖此卡）。 */
function closeAgentMirror() {
  agentMirror.value = null
}

function smartCreateQuery(message: CopilotMessage) {
  const question = (message.question || '').trim() || '请分析当前设备问题'
  const answer = message.content.trim()
  const boundedAnswer = answer.length > 6000 ? `${answer.slice(0, 6000)}\n（回答内容已截断）` : answer
  return `请根据当前设备问题智能新建一张维修工单。\n用户问题：${question}\n检修建议：${boundedAnswer}`
}

function smartCreateSourcePayload(message: CopilotMessage) {
  return message.references?.map((reference) => ({
    title: reference.title,
    page: reference.page,
    sectionTitle: reference.subtitle
  })) || []
}

function openSmartCreateOrder(message: CopilotMessage) {
if (!currentDevice.value) {
    ElMessage.warning('请先选择设备，再智能新建工单。')
    return
  }
  if (message.smartCreating) {
    ElMessage.info('工单正在整理中，请稍候。')
    return
  }
  smartCreateMessage.value = message
  smartCreateGenerating.value = false
  smartCreateConfirming.value = false
  smartCreatePhase.value = '准备上下文'
  smartCreateRunId.value = ''
  smartCreateConfirmationId.value = ''
  smartCreateConfirmation.value = null
  smartCreateOrder.value = null
  smartCreateError.value = ''
  // 后台运行：不弹模态，消息按钮显示"工单整理中…"，需要人工确认时才弹确认框。
  smartCreateOpen.value = false
  setMessage(message.id, { smartCreating: true })
  void runSmartCreateOrderAgent(message)
}

async function loadSmartCreateConfirmation(runId: string, confirmationId: string) {
  try {
    const pending = rows(await api.listPendingConfirmations(runId))
    const matched = pending.find((item) => rowText(item, ['confirmationId', 'id'], '') === confirmationId)
    if (matched && smartCreateRunId.value === runId && smartCreateConfirmationId.value === confirmationId) {
      smartCreateConfirmation.value = matched
    }
  } catch {
    // SSE 已经带回确认 ID，详情读取失败时仍可继续确认；页面使用当前对话内容作预览。
  }
}

function captureSmartCreateConfirmation(event: DataRow) {
  const confirmation = asRow(event.confirmation) || {}
  const confirmationId = rowText(confirmation, ['confirmationId', 'id'], rowText(event, ['confirmationId', 'id'], ''))
  if (!confirmationId) return
  smartCreateConfirmationId.value = confirmationId
  smartCreateConfirmation.value = { ...confirmation, confirmationId }
  smartCreatePhase.value = '等待确认'
  const runId = rowText(event, ['runId'], smartCreateRunId.value)
  if (runId) void loadSmartCreateConfirmation(runId, confirmationId)
  // 后台整理完成后需要人工确认：弹确认框（仅确认阶段，不阻塞其他页面操作）。
  if (smartCreateMessage.value) {
    setMessage(smartCreateMessage.value.id, { smartCreating: false })
  }
  smartCreateOpen.value = true
  ElMessage.info('工单已整理好，请确认创建。')
}

async function runSmartCreateOrderAgent(message: CopilotMessage) {
  smartCreateGenerating.value = true
  smartCreatePhase.value = '准备上下文'
  smartCreateAbortController = new AbortController()
  try {
    await api.startAgentRun(
      {
        query: smartCreateQuery(message),
        deviceId: Number(rowText(currentDevice.value, ['id', 'deviceId'], '')) || undefined,
        deviceModel: deviceModel.value || undefined,
        conversationId: conversationId.value || undefined,
        metadata: {
          mode: 'SMART_CREATE_WORK_ORDER',
          source: 'chat-smart-create-work-order',
          deviceName: deviceName.value,
          userQuestion: (message.question || latestQuestionBefore(message) || '请分析当前设备问题').trim(),
          assistantAnswer: message.content.trim(),
          constraintQuery: (message.question || latestQuestionBefore(message) || message.content).trim(),
          sources: smartCreateSourcePayload(message)
        }
      },
      {
        signal: smartCreateAbortController.signal,
        onRun: (event) => {
          smartCreateRunId.value = rowText(event, ['runId'], smartCreateRunId.value)
          smartCreatePhase.value = '准备上下文'
        },
        onStepStarted: (event) => {
          const toolName = rowText(event, ['toolName'], '')
          smartCreatePhase.value = toolName === 'knowledge_search'
            ? '检索知识'
            : toolName === 'work_order_submit'
              ? '等待确认'
              : '整理工单'
        },
        onStepFinished: (event) => {
          smartCreateRunId.value = rowText(event, ['runId'], smartCreateRunId.value)
          if (rowText(event, ['toolName'], '') === 'work_order_submit') smartCreatePhase.value = '等待确认'
          else smartCreatePhase.value = '整理工单'
        },
        onConfirmationRequired: (event) => {
          smartCreateRunId.value = rowText(event, ['runId'], smartCreateRunId.value)
          captureSmartCreateConfirmation(event)
        },
        onDone: (event) => {
          smartCreateRunId.value = rowText(event, ['runId'], smartCreateRunId.value)
          const output = asRow(event.output)
          if (!smartCreateConfirmationId.value && Array.isArray(output?.pendingConfirmations)) {
            const pending = output.pendingConfirmations.find((item): item is DataRow => Boolean(item) && typeof item === 'object')
            if (pending) captureSmartCreateConfirmation({ ...pending, runId: smartCreateRunId.value })
          }
          const status = rowText(event, ['status'], '')
          if (status === 'WAITING_CONFIRMATION' || smartCreateConfirmationId.value) {
            smartCreatePhase.value = '等待确认'
          } else if (status === 'SUCCEEDED') {
            smartCreatePhase.value = '已完成'
          } else if (status) {
            smartCreatePhase.value = '处理失败'
          }
          const errorMessage = rowText(event, ['errorMessage', 'error'], '')
          if (errorMessage && !smartCreateConfirmationId.value) smartCreateError.value = errorMessage
        },
onError: (error) => {
          if ((error as Error)?.name !== 'AbortError') {
            setMessage(message.id, { smartCreating: false })
            smartCreateError.value = error instanceof Error ? error.message : '智能新建工单失败，请稍后重试。'
          }
        }
      }
    )
  } catch (error) {
    if ((error as Error)?.name !== 'AbortError') {
      setMessage(message.id, { smartCreating: false })
      smartCreateError.value = error instanceof Error ? error.message : '智能新建工单失败，请稍后重试。'
    }
  } finally {
    smartCreateGenerating.value = false
    smartCreateAbortController = null
  }
}

async function confirmSmartCreate() {
  const confirmationId = smartCreateConfirmationId.value
  const message = smartCreateMessage.value
  if (!confirmationId || !message || smartCreateConfirming.value) return
  smartCreateConfirming.value = true
  smartCreateError.value = ''
  try {
    const response = asRow(await api.confirmTool(confirmationId)) || {}
    const status = rowText(response, ['status'], '')
    const result = parseObject(response.responseJson)
    if (status !== 'CONFIRMED' || result?.success === false) {
      throw new Error(rowText(response, ['errorMessage'], '工单创建未完成，请稍后重试。'))
    }
    const order = asRow(result?.data)
    if (!order) throw new Error('工单创建成功，但未返回工单详情。')
    smartCreateOrder.value = order
    smartCreateConfirmationId.value = ''
    smartCreateConfirmation.value = response
    smartCreatePhase.value = '已完成'
    message.smartOrderCreated = true
    message.smartOrderId = orderReference(order)
    ElMessage.success(`已创建工单 ${orderCode(order)}`)
  } catch (error) {
    smartCreateError.value = error instanceof Error ? error.message : '工单创建失败，请稍后重试。'
  } finally {
    smartCreateConfirming.value = false
  }
}

async function cancelSmartCreate() {
  const confirmationId = smartCreateConfirmationId.value
  if (!confirmationId || smartCreateConfirming.value) return
  smartCreateConfirming.value = true
  try {
    await api.rejectTool(confirmationId, '用户取消智能新建工单')
    smartCreateConfirmationId.value = ''
    smartCreatePhase.value = '已取消'
    smartCreateOpen.value = false
    ElMessage.info('已取消智能新建工单')
  } catch (error) {
    smartCreateError.value = error instanceof Error ? error.message : '取消创建失败，请稍后重试。'
  } finally {
    smartCreateConfirming.value = false
  }
}

function closeSmartCreateDialog() {
  if (smartCreateGenerating.value) cancelSmartCreateGeneration()
  smartCreateOpen.value = false
}

function handleSmartCreateDialogClose() {
  if (smartCreateGenerating.value) cancelSmartCreateGeneration()
}

function openCreatedOrder(message: CopilotMessage) {
  const orderId = message.smartOrderId
  if (orderId) openWorkOrder({ id: orderId })
}

function openCreatedOrderFromDialog() {
  if (smartCreateOrder.value) openWorkOrder(smartCreateOrder.value)
  smartCreateOpen.value = false
}

watch(adoptTargetOrder, (order, previous) => {
  if (order && previous !== order && adoptOpen.value && !adoptGenerating.value) void loadAdoptDraft()
})

/** 调后端生成结构化回填草稿（真实 AgentRun，DRAFT_DISPOSAL 模式，SSE 流式展示阶段）。 */
async function loadAdoptDraft() {
  const target = adoptTargetOrder.value
  const message = adoptMessage.value
  if (!target || !message) return
  adoptGenerating.value = true
  adoptRaw.value = false
  adoptRunId.value = ''
  adoptDraftId.value = ''
  adoptRunStatus.value = ''
  adoptPhase.value = '准备上下文'
  adoptAbortController = new AbortController()
  try {
    await api.startAgentRun(
      {
        query: message.content,
        workOrderId: adoptOrderKey(target),
        conversationId: conversationId.value || undefined,
        metadata: {
          mode: 'DRAFT_DISPOSAL',
          workOrderId: adoptOrderKey(target),
          source: 'work-order-adopt',
          constraintQuery: message.content,
          sources: message.references?.map((reference) => ({
            title: reference.title,
            page: reference.page,
            sectionTitle: reference.subtitle
          })) || []
        }
      },
      {
        signal: adoptAbortController.signal,
        onRun: (event) => {
          adoptRunId.value = String(event.runId || '')
          adoptPhase.value = '准备上下文'
        },
        onStepStarted: (event) => {
          const toolName = String(event.toolName || '')
          adoptPhase.value = toolName === 'knowledge_search' || toolName === 'device_lookup'
            ? '检索知识'
            : toolName === 'sop_lookup'
              ? '生成草案'
              : '生成草案'
        },
        onStepFinished: () => {
          adoptPhase.value = '风险检查'
        },
        onDone: (event) => {
          const output = (event.output as Record<string, unknown>) || {}
          const draft = output.draft as WorkOrderAdoptDraft | undefined
          if (draft) {
            adoptDraft.value = draft
          } else {
            adoptDraft.value = { cause: '', steps: '', materials: '', riskReminder: '' }
            adoptRaw.value = true
          }
          adoptRunId.value = String(event.runId || adoptRunId.value)
          adoptDraftId.value = String(output.draftId || `draft-${adoptRunId.value}`)
          adoptRunStatus.value = String(event.status || '')
          adoptPhase.value = '等待人工确认'
          // 消息内联状态：生成完成，按钮变"查看处置草案"。
          setMessage(message.id, {
            adoptRunning: false,
            adoptReady: true,
            draftRunId: adoptRunId.value
          })
          ElMessage.success(adoptRaw.value
            ? '处置草案已生成（内容受限），请点击「查看处置草案」人工核对。'
            : '处置草案已生成，点击「查看处置草案」查看并发送。')
        },
        onError: (error) => {
          if ((error as Error)?.name !== 'AbortError') {
            setMessage(message.id, { adoptRunning: false })
            ElMessage.error(error instanceof Error ? error.message : '草稿生成失败，请稍后重试')
          }
        }
      }
    )
  } catch (error) {
    if ((error as Error)?.name !== 'AbortError') {
      setMessage(message.id, { adoptRunning: false })
      ElMessage.error(error instanceof Error ? error.message : '草稿生成失败，请稍后重试')
    }
  } finally {
    adoptGenerating.value = false
    adoptAbortController = null
  }
}

/** 采纳草案发送到工单详情页应用：Chat 不直接写工单，由用户在详情页预览差异后点击「应用草案」。 */
async function submitAdopt() {
  const target = adoptTargetOrder.value
  const message = adoptMessage.value
  if (!target || !message || adoptSubmitting.value) return
  if (!adoptRunId.value) {
    ElMessage.warning('请先生成草案，再发送到详情页应用。')
    return
  }
  adoptSubmitting.value = true
  try {
    const targetId = adoptOrderKey(target)
    dispatchAgentEvent(AGENT_EVENT_DRAFT_READY, {
      runId: adoptRunId.value,
      draftId: adoptDraftId.value,
      workOrderId: targetId,
      conversationId: conversationId.value || '',
      status: 'WAITING_CONFIRMATION',
      message: 'Chat 采纳草案已生成，请在工单详情页预览差异后应用到处置记录。',
      outputSummary: '',
      source: 'chat-adopt'
    })
    message.draftSent = true
    message.draftRunId = adoptRunId.value
    adoptOpen.value = false
    ElMessage.success('草案已发送到工单详情页，请应用到处置记录后保存。')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发送失败，请稍后重试')
  } finally {
    adoptSubmitting.value = false
  }
}

async function copyAnswer(content: string) {
  try {
    await navigator.clipboard.writeText(content)
  } catch {
    chatError.value = '浏览器未允许复制，请手动选择文本。'
  }
}

async function loadContext() {
  loadingContext.value = true
  contextError.value = ''
  const results = await Promise.allSettled([
    api.listDevices() as Promise<unknown>,
    api.listKnowledge({ reviewStatus: 'APPROVED' }) as Promise<unknown>
  ])
  const [deviceResult, knowledgeResult] = results
  if (deviceResult.status === 'fulfilled') devices.value = rows(deviceResult.value)
  if (knowledgeResult.status === 'fulfilled') knowledgeDocuments.value = rows(knowledgeResult.value)
  // 开局设备为空：不自动代选设备，由用户在欢迎页选择或引用工单时带出。
  if (results.some((result) => result.status === 'rejected')) contextError.value = '部分业务数据暂时不可用，可刷新页面重试。'
  loadingContext.value = false
}

function createId(prefix: string) {
  return `${prefix}:${Date.now()}:${Math.random().toString(36).slice(2, 8)}`
}

function readStoredHistory(): HistoryRecord[] {
  try {
    const parsed = JSON.parse(localStorage.getItem(HISTORY_STORAGE_KEY) || '[]')
    return Array.isArray(parsed) ? parsed.filter((record) => record && Array.isArray(record.messages)).slice(0, 12) : []
  } catch {
    return []
  }
}

function historyRecordFromServer(value: DataRow): HistoryRecord | null {
  const id = rowText(value, ['conversationId', 'id'], '')
  if (!id) return null
  const updatedAt = rowText(value, ['updatedAt', 'createdAt'], '')
  const parsedTime = updatedAt ? Date.parse(updatedAt) : Date.now()
  return {
    id,
    title: rowText(value, ['title'], '新建对话'),
    deviceId: '',
    savedAt: Number.isFinite(parsedTime) ? parsedTime : Date.now(),
    messages: []
  }
}

async function loadServerHistory() {
  const requestEpoch = ++historyRequestEpoch
  try {
    const serverRows = rows(await api.listChatSessions() as unknown)
    if (requestEpoch !== historyRequestEpoch) return
    const localRecords = historyRecords.value
    // 服务端会话详情不含消息正文：本地已有同 ID 快照时保留其消息，避免离线缓存被空消息覆盖；
    // 仅存在于本地（离线归档）的会话继续保留，作为离线兜底。
    const merged = serverRows
      .map(historyRecordFromServer)
      .filter((record): record is HistoryRecord => Boolean(record))
      .map((record) => {
        const local = localRecords.find((item) => item.id === record.id)
        if (local && local.messages.length && !record.messages.length) {
          return { ...record, messages: local.messages }
        }
        // 服务端会话不存工单绑定，本地快照的工单引用优先保留，避免刷新后丢失。
        if (local && local.workOrder) {
          return { ...record, workOrder: local.workOrder }
        }
        return record
      })
    const localOnly = localRecords.filter((item) => !merged.some((record) => record.id === item.id))
    historyRecords.value = [...merged, ...localOnly].slice(0, 12)
  } catch {
    // API unavailable: keep the localStorage history as an offline fallback.
  }
}

function archiveCurrentConversation() {
  const firstUser = messages.value.find((message) => message.role === 'user')
  // 旧版本地缓存的消息可能缺 content（或非字符串），归档失败不应阻断新建对话。
  if (!firstUser || typeof firstUser.content !== 'string' || !firstUser.content.trim()) return
  const id = conversationId.value || `local:${selectedDeviceId.value || 'device'}`
  const record: HistoryRecord = {
    id,
    title: firstUser.content.slice(0, 26) || `${deviceModel.value} 检修对话`,
    deviceId: selectedDeviceId.value,
    savedAt: Date.now(),
    messages: messages.value.map((message) => ({ ...message, loading: false })),
    // 深拷贝快照当前工单引用：切换会话后各会话恢复各自的工单，取消引用不影响其他会话。
    workOrder: referencedOrder.value ? JSON.parse(JSON.stringify(referencedOrder.value)) : null
  }
  const existingIndex = historyRecords.value.findIndex((item) => item.id === id)
  if (existingIndex >= 0) historyRecords.value.splice(existingIndex, 1)
  historyRecords.value.unshift(record)
  historyRecords.value = historyRecords.value.slice(0, 12)
}

async function startNewConversation() {
  const switchEpoch = invalidateConversationWork()
  historyRequestEpoch += 1
  try {
    archiveCurrentConversation()
  } catch {
    // 历史归档失败不得阻断新建对话。
  }
  messages.value = []
  conversationId.value = ''
  chatError.value = ''
  referencedOrder.value = null
  localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  historyOpen.value = false
  creatingConversation.value = true

  try {
    const created = asRow(await api.createChatSession({ title: '新建对话' }) as unknown)
    if (switchEpoch !== conversationEpoch) return
    const createdId = rowText(created, ['conversationId', 'id'], '')
    if (createdId) {
      conversationId.value = createdId
      localStorage.setItem(CONVERSATION_STORAGE_KEY, createdId)
      const record = created ? historyRecordFromServer(created) : null
      if (record) {
        record.deviceId = selectedDeviceId.value
        upsertHistoryRecord(record)
      }
      void loadServerHistory()
    }
  } catch {
    // 会话创建失败时保留空 conversationId，首条消息仍可由聊天接口兜底创建。
    if (switchEpoch === conversationEpoch) localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  } finally {
    if (switchEpoch === conversationEpoch) {
      creatingConversation.value = false
      void nextTick(() => chatInput.value?.focus())
    }
  }
}

async function restoreConversation(record: HistoryRecord) {
  const switchEpoch = invalidateConversationWork()
  historyRequestEpoch += 1
  creatingConversation.value = false
  let restoredMessages = record.messages
  if (!record.id.startsWith('local:')) {
    try {
      const detail = asRow(await api.getChatSession(record.id) as unknown)
      const remoteMessages = detail && Array.isArray(detail.messages) ? detail.messages : []
      // 服务端消息不含引用/图片/反馈元数据（chat_message 未持久化）；
      // 本地归档快照是完整副本，按 messageId 匹配后合并，避免恢复后引用条与图片丢失。
      const localMessages = record.messages
      restoredMessages = remoteMessages.map((message) => {
        const row = message as DataRow
        const role = rowText(row, ['role'], 'assistant') as MessageRole
        const id = rowText(row, ['messageId', 'id'], '')
        const base = {
          id: id || createId(role),
          role: role === 'user' || role === 'system' ? role : 'assistant',
          content: rowText(row, ['content'], ''),
          time: rowText(row, ['createdAt'], '')
        } as CopilotMessage
        if (!id) return base
        const local = localMessages.find((item) => item.backendMessageId === id || item.id === id)
        if (local && (local.references?.length || local.imageUrls?.length || local.question || local.feedback)) {
          return {
            ...base,
            references: local.references,
            imageUrls: local.imageUrls,
            question: local.question,
            feedback: local.feedback
          }
        }
        return base
      }).filter((message) => message.content)
    } catch {
      // Keep the local snapshot when a server session cannot be read.
    }
  }
  if (switchEpoch !== conversationEpoch) return
  messages.value = restoredMessages.map((message) => ({ ...message, loading: false }))
  selectedDeviceId.value = record.deviceId || selectedDeviceId.value
  // 恢复该会话自己的工单引用（快照中的深拷贝），与设备/消息一样按会话隔离。
  referencedOrder.value = record.workOrder || null
  conversationId.value = record.id.startsWith('local:') ? '' : record.id
  if (conversationId.value) localStorage.setItem(CONVERSATION_STORAGE_KEY, conversationId.value)
  else localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  historyOpen.value = false
  void scrollToBottom()
}

async function openHistory() {
  historyOpen.value = true
  await loadServerHistory()
}

async function renameConversation(record: HistoryRecord) {
  const title = window.prompt('请输入新的会话名称', record.title)?.trim()
  if (!title || title === record.title) return
  if (!record.id.startsWith('local:')) {
    try {
      await api.renameChatSession(record.id, { title })
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '会话重命名失败')
      return
    }
  }
  record.title = title.slice(0, 100)
  historyRecords.value = [...historyRecords.value]
}

async function deleteConversation(record: HistoryRecord) {
  try {
    await ElMessageBox.confirm('删除后将无法从账号恢复该会话，确定继续吗？', '删除会话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  if (!record.id.startsWith('local:')) {
    try {
      await api.deleteChatSession(record.id)
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '会话删除失败')
      return
    }
  }
  historyRecords.value = historyRecords.value.filter((item) => item.id !== record.id)
  if (conversationId.value === record.id) {
    messages.value = []
    conversationId.value = ''
    localStorage.removeItem(CONVERSATION_STORAGE_KEY)
  }
}

function formatHistoryTime(timestamp: number) {
  const date = new Date(timestamp)
  const today = new Date()
  if (date.toDateString() === today.toDateString()) return `今天 ${date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })}`
  return date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })
}

async function scrollToBottom() {
  await nextTick()
  if (chatScroller.value) chatScroller.value.scrollTop = chatScroller.value.scrollHeight
}

function focusInput() {
  chatInput.value?.focus()
}

/** 跨标签页同步：仅同步历史列表（消息/设备/会话不再跨标签恢复，保持开局为空）。 */
function syncFromStorage() {
  historyRecords.value = readStoredHistory()
}

function onStorageChange(event: StorageEvent) {
  if (event.key === null || event.key === HISTORY_STORAGE_KEY) {
    syncFromStorage()
  }
}

watch(historyRecords, (value) => {
  const snapshot = value.slice(0, 12)
  try {
    localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(snapshot))
  } catch {
    // 5MB 限额（长消息/base64 预览图可能撑爆）：降级只保留会话元信息，避免 QuotaExceededError 中断应用。
    try {
      localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(
        snapshot.map((record) => ({ ...record, messages: [] }))
      ))
    } catch {
      // 完全超限时放弃本地缓存（离线兜底不可用，不阻断主流程）。
    }
  }
}, { deep: true })

// 消息变化后刷新引用条左右渐隐遮罩的初始状态（滚动事件之外的首帧状态）。
watch(messages, () => {
  void nextTick(refreshStripMasks)
}, { deep: true })

onMounted(() => {
  window.addEventListener('aifix:focus-copilot-input', focusInput)
  window.addEventListener('aifix:reference-work-order', onReferenceWorkOrder)
  window.addEventListener(AGENT_EVENT_BIND_WORK_ORDER, onBindWorkOrder)
  window.addEventListener(AGENT_EVENT_STARTED, handleAgentMirrorEvent)
  window.addEventListener(AGENT_EVENT_PROGRESS, handleAgentMirrorEvent)
  window.addEventListener(AGENT_EVENT_DRAFT_READY, handleAgentMirrorEvent)
  window.addEventListener(AGENT_EVENT_FAILED, handleAgentMirrorEvent)
  window.addEventListener(AGENT_EVENT_APPLIED, handleAgentApplied)
  window.addEventListener('storage', onStorageChange)
  void loadContext()
  void loadServerHistory()
})

onBeforeUnmount(() => {
  abortController?.abort()
  stopLoadingStages()
  cancelPendingDelta()
  window.removeEventListener('aifix:focus-copilot-input', focusInput)
  window.removeEventListener('aifix:reference-work-order', onReferenceWorkOrder)
  window.removeEventListener(AGENT_EVENT_BIND_WORK_ORDER, onBindWorkOrder)
  window.removeEventListener(AGENT_EVENT_STARTED, handleAgentMirrorEvent)
  window.removeEventListener(AGENT_EVENT_PROGRESS, handleAgentMirrorEvent)
  window.removeEventListener(AGENT_EVENT_DRAFT_READY, handleAgentMirrorEvent)
  window.removeEventListener(AGENT_EVENT_FAILED, handleAgentMirrorEvent)
  window.removeEventListener(AGENT_EVENT_APPLIED, handleAgentApplied)
  window.removeEventListener('storage', onStorageChange)
})
</script>

<style scoped>
.copilot-shell {
  position: relative;
  display: flex;
  width: clamp(420px, 36vw, 560px);
  min-width: 0;
  flex: 0 0 auto;
  flex-direction: column;
  overflow: hidden;
  border-left: 1px solid oklch(0.9 0.012 250);
  background: oklch(0.985 0.006 250);
  box-shadow: -5px 0 18px oklch(0.34 0.04 250 / 0.06);
}
.copilot-header {
  z-index: 4;
  display: flex;
  min-height: 74px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid oklch(0.91 0.01 250);
  background: oklch(0.995 0.004 250);
  padding: 13px 22px;
}
.copilot-brand { display: flex; align-items: center; gap: 13px; }
.copilot-brand-icon { display: inline-flex; width: 42px; height: 42px; align-items: center; justify-content: center; border-radius: 12px; background: oklch(0.58 0.21 265); color: oklch(0.98 0.01 260); box-shadow: 0 6px 12px oklch(0.49 0.18 265 / 0.18); }
.copilot-brand h2 { margin: 0; color: oklch(0.27 0.035 255); font-size: 17px; font-weight: 800; letter-spacing: .01em; }
.copilot-brand p { display: flex; align-items: center; gap: 6px; margin: 4px 0 0; color: oklch(0.53 0.025 250); font-size: 11px; font-weight: 650; }
.copilot-online-dot { width: 7px; height: 7px; border-radius: 50%; background: oklch(0.68 0.17 155); }
.copilot-icon-button { display: inline-flex; width: 36px; height: 36px; align-items: center; justify-content: center; border: 0; border-radius: 9px; background: transparent; color: oklch(0.51 0.025 250); font-size: 17px; cursor: pointer; }
.copilot-icon-button:hover, .copilot-icon-button:focus-visible { background: oklch(0.94 0.012 250); color: oklch(0.45 0.12 260); outline: none; }
.copilot-header-actions { display: flex; align-items: center; gap: 6px; }
.copilot-context-wrap { z-index: 3; display: flex; min-height: 66px; flex: 0 0 auto; align-items: center; justify-content: center; padding: 10px 18px; }
.copilot-context-pill { display: flex; max-width: 100%; align-items: center; gap: 8px; border: 1px solid oklch(0.88 0.035 255); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 8px 14px; box-shadow: 0 3px 8px oklch(0.42 0.04 255 / 0.08); color: oklch(0.42 0.03 255); font-size: 12px; }
.copilot-context-pill > i { color: oklch(0.56 0.2 262); }
.copilot-context-divider { width: 1px; height: 15px; background: oklch(0.84 0.015 250); }
.copilot-order-ref { display: inline-flex; align-items: center; gap: 5px; border: 1px solid oklch(0.82 0.04 260); border-radius: 999px; background: oklch(0.955 0.02 260); padding: 4px 10px; color: oklch(0.46 0.15 262); font: inherit; font-size: 11px; font-weight: 800; white-space: nowrap; cursor: pointer; }
.copilot-order-ref:hover, .copilot-order-ref:focus-visible { border-color: oklch(0.66 0.14 263); color: oklch(0.42 0.17 263); outline: none; }
.copilot-order-ref i { font-size: 10px; }
.copilot-order-chip { display: inline-flex; align-items: center; gap: 5px; border: 1px solid oklch(0.86 0.02 250); border-radius: 999px; background: oklch(0.965 0.008 250); padding: 4px 8px; color: oklch(0.42 0.03 255); font: inherit; font-size: 11px; font-weight: 800; white-space: nowrap; cursor: pointer; }
.copilot-order-chip:hover, .copilot-order-chip:focus-visible { border-color: oklch(0.72 0.08 260); color: oklch(0.48 0.17 263); outline: none; }
.copilot-order-chip > i { font-size: 10px; color: oklch(0.56 0.2 262); }
.copilot-order-chip-remove { display: inline-flex; width: 15px; height: 15px; align-items: center; justify-content: center; border-radius: 50%; color: oklch(0.6 0.03 250); font-size: 9px; }
.copilot-order-chip-remove:hover { background: oklch(0.9 0.03 250); color: oklch(0.5 0.16 25); }
.copilot-context-label { color: oklch(0.55 0.025 250); }
.copilot-context-device { max-width: 190px; overflow: hidden; color: oklch(0.32 0.035 255); font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
.copilot-chat-stream { flex: 1 1 auto; overflow-y: auto; padding: 10px 22px 26px; scroll-behavior: smooth; }
.copilot-assistant-turn { margin-bottom: 24px; }
.copilot-turn-label { display: flex; align-items: center; gap: 9px; margin: 0 0 9px 4px; color: oklch(0.44 0.025 250); font-size: 12px; }
.copilot-turn-label > span { display: inline-flex; width: 24px; height: 24px; align-items: center; justify-content: center; border-radius: 8px; background: oklch(0.92 0.04 255); color: oklch(0.55 0.19 263); font-size: 10px; }
.copilot-bubble { border: 1px solid oklch(0.89 0.012 250); border-radius: 18px; background: oklch(0.995 0.004 250); padding: 18px; box-shadow: 0 4px 12px oklch(0.35 0.03 250 / 0.06); }
.copilot-assistant-bubble h3 { margin: 0 0 7px; color: oklch(0.3 0.035 255); font-size: 15px; line-height: 1.5; }
.copilot-assistant-bubble > p { margin: 0; color: oklch(0.53 0.025 250); font-size: 13px; line-height: 1.65; }
.copilot-welcome { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 44vh; padding: 26px 18px 40px; text-align: center; }
.copilot-welcome-icon { display: inline-flex; width: 58px; height: 58px; align-items: center; justify-content: center; margin-bottom: 16px; border-radius: 18px; background: oklch(0.58 0.21 265); color: oklch(0.98 0.01 260); font-size: 24px; box-shadow: 0 8px 18px oklch(0.49 0.18 265 / 0.22); }
.copilot-welcome h3 { margin: 0 0 10px; color: oklch(0.3 0.035 255); font-size: 17px; font-weight: 800; }
.copilot-welcome > p { max-width: 300px; margin: 0 auto 16px; color: oklch(0.53 0.025 250); font-size: 12.5px; line-height: 1.7; }
.copilot-welcome-device { display: flex; align-items: center; gap: 10px; margin-bottom: 18px; border: 1px solid oklch(0.88 0.035 255); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 6px 8px 6px 16px; box-shadow: 0 3px 8px oklch(0.42 0.04 255 / 0.08); }
.copilot-welcome-device label { color: oklch(0.55 0.025 250); font-size: 12px; font-weight: 700; white-space: nowrap; }
.copilot-welcome-device-select { position: relative; display: inline-flex; align-items: center; }
.copilot-welcome-device-select select {
  appearance: none;
  -webkit-appearance: none;
  min-width: 170px;
  max-width: 230px;
  border: 1px solid oklch(0.86 0.03 255);
  border-radius: 999px;
  background: oklch(0.975 0.008 255);
  padding: 8px 32px 8px 14px;
  color: oklch(0.32 0.035 255);
  font: inherit;
  font-size: 12.5px;
  font-weight: 800;
  outline: none;
  cursor: pointer;
  transition: border-color .18s ease, box-shadow .18s ease, background .18s ease;
}
.copilot-welcome-device-select select:hover { border-color: oklch(0.76 0.06 262); background: oklch(0.99 0.006 255); }
.copilot-welcome-device-select select:focus-visible { border-color: oklch(0.66 0.14 262); box-shadow: 0 0 0 3px oklch(0.62 0.17 262 / 0.16); }
.copilot-welcome-device-select > i { position: absolute; right: 12px; color: oklch(0.58 0.02 250); font-size: 10px; pointer-events: none; }
.copilot-user-turn { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; margin: 0 0 24px; }
.copilot-user-turn > span { margin-right: 4px; color: oklch(0.59 0.02 250); font-size: 11px; font-weight: 700; }
.copilot-user-bubble { max-width: 88%; border-radius: 18px 5px 18px 18px; background: oklch(0.57 0.21 263); padding: 12px 16px; color: oklch(0.98 0.01 260); font-size: 13px; line-height: 1.65; box-shadow: 0 4px 10px oklch(0.5 0.17 263 / 0.16); }
.copilot-user-bubble > div:last-child { margin: 0; }
.copilot-user-images { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 8px; }
.copilot-user-images :deep(.el-image) { width: 76px; height: 76px; border-radius: 8px; overflow: hidden; cursor: zoom-in; box-shadow: 0 2px 6px oklch(0 0 0 / .2); }
.copilot-user-images :deep(.el-image__inner) { object-fit: cover; }
.copilot-source-strip {
  position: relative;
  display: flex;
  gap: 8px;
  overflow-x: auto;
  margin: 0 0 12px;
  padding: 4px 2px 10px;
  border-bottom: 1px dashed oklch(0.92 0.01 250);
  scrollbar-width: none;
}
.copilot-source-strip::-webkit-scrollbar { display: none; }
.copilot-source-strip::before, .copilot-source-strip::after {
  content: '';
  position: absolute;
  top: 0;
  bottom: 10px;
  z-index: 1;
  width: 22px;
  opacity: 0;
  pointer-events: none;
  transition: opacity .18s ease;
}
.copilot-source-strip::before { left: 0; background: linear-gradient(to right, oklch(0.995 0.004 250 / .94), transparent); }
.copilot-source-strip::after { right: 0; background: linear-gradient(to left, oklch(0.995 0.004 250 / .94), transparent); }
.copilot-source-strip.can-scroll-left::before { opacity: 1; }
.copilot-source-strip.can-scroll-right::after { opacity: 1; }
.copilot-source-strip.is-single > button { min-width: 0; max-width: none; flex: 1; }
.copilot-source-strip button {
  display: flex;
  min-width: 150px;
  max-width: 200px;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
  border: 1px solid oklch(0.9 0.015 250);
  border-radius: 8px;
  background: oklch(0.99 0.005 250);
  padding: 6px 10px;
  text-align: left;
  cursor: pointer;
  transition: transform .2s cubic-bezier(.16, 1, .3, 1), border-color .2s ease, box-shadow .2s ease, background .2s ease;
  box-shadow: 0 1px 3px oklch(0 0 0 / .03);
}
.copilot-source-strip button:hover, .copilot-source-strip button:focus-visible {
  border-color: oklch(0.72 0.1 260);
  background: #fff;
  transform: translateY(-1px);
  box-shadow: 0 4px 10px oklch(0.5 0.15 260 / .08);
  outline: none;
}
.copilot-source-strip button > i {
  display: inline-flex;
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  background: oklch(0.94 0.03 260);
  color: oklch(0.52 0.18 265);
  font-size: 12px;
}
.copilot-source-strip button > i.fa-file-pdf { background: oklch(0.95 0.04 25); color: oklch(0.58 0.19 28); }
.copilot-source-strip button > i.fa-table { background: oklch(0.94 0.05 100); color: oklch(0.52 0.15 105); }
.copilot-source-strip button > span { min-width: 0; }
.copilot-source-strip .copilot-ref-index {
  display: inline-flex;
  width: 17px;
  height: 17px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  border-radius: 5px;
  background: oklch(0.57 0.21 263);
  color: oklch(0.98 0.01 260);
  font-size: 10px;
  font-weight: 800;
  line-height: 1;
}
.copilot-source-strip strong, .copilot-source-strip small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.copilot-source-strip strong { color: oklch(0.32 0.03 255); font-size: 12px; }
.copilot-source-strip small { margin-top: 4px; color: oklch(0.58 0.02 250); font-size: 10px; }
.copilot-source-strip .copilot-ref-page-badge {
  flex: 0 0 auto;
  margin-left: auto;
  border-radius: 999px;
  background: oklch(0.945 0.014 250);
  padding: 2px 7px;
  color: oklch(0.5 0.03 255);
  font-size: 9px;
  font-weight: 700;
  white-space: nowrap;
}
.copilot-answer { color: oklch(0.35 0.03 255) !important; font-size: 13px !important; line-height: 1.8 !important; word-break: break-word; }
.copilot-answer :deep(p) { margin: 0 0 10px; }
.copilot-answer :deep(p:last-child) { margin-bottom: 0; }
.copilot-answer :deep(pre) { overflow-x: auto; margin: 10px 0; border-radius: 8px; background: oklch(0.16 0.02 250); padding: 12px; color: oklch(0.92 0.01 250); font-size: 12px; line-height: 1.6; white-space: pre; }
.copilot-answer :deep(pre.copilot-pre) { position: relative; }
.copilot-answer :deep(pre.copilot-pre > .copilot-code-copy) {
  position: absolute;
  top: 7px;
  right: 7px;
  display: inline-flex;
  width: 26px;
  height: 26px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 6px;
  background: oklch(0.28 0.03 250 / .9);
  color: oklch(0.85 0.02 250);
  font-size: 12px;
  cursor: pointer;
  transition: background .15s ease, color .15s ease;
}
.copilot-answer :deep(pre.copilot-pre > .copilot-code-copy:hover) { background: oklch(0.57 0.21 263); color: #fff; }
.copilot-answer :deep(code) { border-radius: 4px; background: oklch(0.93 0.012 250); padding: 1.5px 5px; font-family: ui-monospace, SFMono-Regular, Consolas, 'Courier New', monospace; font-size: 0.92em; }
.copilot-answer :deep(pre code) { background: transparent; padding: 0; color: inherit; font-size: 12px; }
.copilot-answer :deep(ul), .copilot-answer :deep(ol) { margin: 8px 0 10px; padding-left: 22px; }
.copilot-answer :deep(li) { margin: 3px 0; }
.copilot-answer :deep(strong) { color: oklch(0.27 0.035 255); font-weight: 800; }
.copilot-answer :deep(blockquote) { margin: 10px 0; border-left: 3px solid oklch(0.66 0.13 262); background: oklch(0.955 0.02 260); border-radius: 0 8px 8px 0; padding: 8px 12px; color: oklch(0.45 0.04 255); }
.copilot-answer :deep(blockquote p:last-child) { margin-bottom: 0; }
.copilot-answer :deep(h1), .copilot-answer :deep(h2), .copilot-answer :deep(h3), .copilot-answer :deep(h4) { margin: 12px 0 8px; color: oklch(0.3 0.035 255); line-height: 1.45; }
.copilot-answer :deep(h1) { font-size: 15px; }.copilot-answer :deep(h2) { font-size: 14.5px; }.copilot-answer :deep(h3) { font-size: 14px; }.copilot-answer :deep(h4) { font-size: 13.5px; }
.copilot-answer :deep(a) { color: oklch(0.5 0.16 262); text-decoration: underline; }
.copilot-answer :deep(sup.copilot-citation) {
  display: inline-flex;
  position: relative;
  top: -4px;
  min-width: 15px;
  height: 15px;
  align-items: center;
  justify-content: center;
  margin: 0 1px;
  border-radius: 4px;
  background: oklch(0.93 0.04 260);
  padding: 0 3px;
  color: oklch(0.5 0.17 262);
  font-size: 10px;
  font-weight: 800;
  line-height: 1;
  vertical-align: baseline;
  cursor: pointer;
  transition: background .15s ease, color .15s ease, transform .15s ease;
}
.copilot-answer :deep(sup.copilot-citation:hover), .copilot-answer :deep(sup.copilot-citation:focus-visible) {
  background: oklch(0.57 0.21 263);
  color: oklch(0.98 0.01 260);
  transform: translateY(-1px);
}
.copilot-answer :deep(table) { margin: 10px 0; border-collapse: collapse; font-size: 12px; }
.copilot-answer :deep(th), .copilot-answer :deep(td) { border: 1px solid oklch(0.88 0.015 250); padding: 6px 10px; text-align: left; }
.copilot-answer :deep(th) { background: oklch(0.955 0.015 250); }
.copilot-system-message { display: flex; align-items: center; gap: 7px; margin: 14px auto 20px; color: oklch(0.57 0.025 250); font-size: 11px; text-align: center; }
.copilot-thinking { display: flex; flex-direction: column; gap: 8px; padding: 4px 0; }
.copilot-thinking span { height: 10px; border-radius: 5px; background: oklch(0.92 0.022 255); animation: copilotPulse 1.2s ease-in-out infinite; }
.copilot-thinking span:nth-child(1) { width: 82%; }.copilot-thinking span:nth-child(2) { width: 64%; animation-delay: .1s; }.copilot-thinking span:nth-child(3) { width: 46%; animation-delay: .2s; }
.copilot-answer-actions { display: flex; gap: 12px; margin-top: 13px; border-top: 1px solid oklch(0.93 0.009 250); padding-top: 10px; }
.copilot-answer-actions button { border: 0; background: transparent; color: oklch(0.54 0.04 255); font-size: 11px; cursor: pointer; }
.copilot-answer-actions button:hover { color: oklch(0.49 0.17 263); }
.copilot-answer-actions button:disabled { cursor: not-allowed; opacity: .45; }
.copilot-answer-actions button:disabled:hover { color: oklch(0.54 0.04 255); }
.copilot-answer-actions button.is-submitted { color: oklch(0.55 0.15 262); }
.copilot-answer-actions .copilot-adopt-button { color: oklch(0.5 0.16 262); font-weight: 700; }
.copilot-answer-actions .copilot-adopt-button:hover { color: oklch(0.4 0.17 263); }
.copilot-answer-actions .copilot-adopt-button.is-adopted { color: oklch(0.52 0.15 155); }
.copilot-answer-actions .copilot-create-order-button { color: oklch(0.52 0.14 190); }
.copilot-answer-actions .copilot-create-order-button:hover { color: oklch(0.43 0.16 190); }
.copilot-adopt-body :global(.copilot-adopt-order-pick) { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
.copilot-adopt-body :global(.copilot-adopt-order-pick > label) { flex: 0 0 auto; color: oklch(0.45 0.03 255); font-size: 12px; font-weight: 700; }
.copilot-adopt-order-chip { display: inline-flex; align-items: center; gap: 6px; border: 1px solid oklch(0.82 0.04 260); border-radius: 999px; background: oklch(0.955 0.02 260); padding: 5px 12px; color: oklch(0.46 0.15 262); font-size: 12px; font-weight: 800; }
.copilot-adopt-body :global(.copilot-adopt-section) { margin-bottom: 12px; }
.copilot-adopt-body :global(.copilot-adopt-head) { margin-bottom: 6px; color: oklch(0.4 0.035 255); font-size: 12px; font-weight: 800; }
.copilot-smart-create-body { color: oklch(0.35 0.03 255); }
.copilot-smart-create-summary { display: grid; gap: 10px; margin-bottom: 16px; border: 1px solid oklch(0.89 0.025 255); border-radius: 12px; background: oklch(0.985 0.008 255); padding: 14px 16px; }
.copilot-smart-create-summary > div { display: grid; grid-template-columns: 70px minmax(0, 1fr); gap: 12px; align-items: start; font-size: 12px; line-height: 1.6; }
.copilot-smart-create-summary span { color: oklch(0.58 0.025 250); }
.copilot-smart-create-summary strong { color: oklch(0.32 0.035 255); font-weight: 800; }
.copilot-smart-create-summary p { min-width: 0; max-height: 86px; overflow: auto; margin: 0; color: oklch(0.42 0.03 255); white-space: pre-wrap; }
.copilot-smart-create-confirm, .copilot-smart-create-success { display: flex; align-items: flex-start; gap: 12px; margin: 12px 0; border-radius: 12px; padding: 13px 14px; }
.copilot-smart-create-confirm { border: 1px solid oklch(0.84 0.08 205); background: oklch(0.96 0.035 205); color: oklch(0.4 0.1 210); }
.copilot-smart-create-success { border: 1px solid oklch(0.82 0.1 155); background: oklch(0.96 0.035 155); color: oklch(0.38 0.1 155); }
.copilot-smart-create-confirm-icon { display: inline-flex; width: 30px; height: 30px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 9px; background: oklch(0.88 0.08 205); color: oklch(0.48 0.16 210); }
.copilot-smart-create-confirm strong, .copilot-smart-create-success strong { display: block; font-size: 13px; font-weight: 800; }
.copilot-smart-create-confirm p, .copilot-smart-create-success p { margin: 4px 0 0; color: oklch(0.5 0.04 255); font-size: 11px; line-height: 1.6; }
.copilot-smart-create-success > i { margin-top: 2px; color: oklch(0.5 0.16 155); font-size: 21px; }
.copilot-smart-create-error { display: flex; align-items: flex-start; gap: 7px; margin: 12px 0 0; color: oklch(0.52 0.17 25); font-size: 12px; line-height: 1.6; }
.copilot-adopt-raw-tip { display: flex; align-items: center; gap: 6px; margin: 10px 0 0; color: oklch(0.55 0.1 60); font-size: 11px; }
.copilot-adopt-raw-tip i { color: oklch(0.58 0.14 70); }
.copilot-adopt-run-tip { display: flex; align-items: center; gap: 6px; margin: 8px 0 0; color: oklch(0.48 0.11 260); font-family: ui-monospace, monospace; font-size: 10px; }
.copilot-agent-mirror { display: flex; flex: 0 0 auto; align-items: center; gap: 9px; border-top: 1px solid oklch(0.9 0.02 260); background: oklch(0.955 0.025 262); padding: 9px 18px; color: oklch(0.42 0.12 262); font-size: 11px; transition: background 0.25s ease; }
.copilot-agent-mirror.is-running { background: oklch(0.95 0.03 262); }
.copilot-agent-mirror.is-error { background: oklch(0.96 0.03 20); }
.copilot-agent-mirror.is-done { background: oklch(0.96 0.03 155); }
.copilot-agent-mirror-dot { display: inline-flex; width: 18px; height: 18px; flex: 0 0 auto; align-items: center; justify-content: center; border-radius: 50%; background: oklch(0.62 0.18 262); color: #fff; font-size: 10px; }
.copilot-agent-mirror-dot.is-pulse { animation: copilotMirrorPulse 1.4s ease-in-out infinite; }
@keyframes copilotMirrorPulse {
  0%, 100% { box-shadow: 0 0 0 0 oklch(0.62 0.18 262 / 0.45); transform: scale(1); }
  50% { box-shadow: 0 0 0 6px oklch(0.62 0.18 262 / 0); transform: scale(1.08); }
}
.copilot-agent-mirror-stages { display: flex; flex: 0 0 auto; align-items: center; gap: 3px; }
.copilot-agent-mirror-stage { width: 14px; height: 4px; border-radius: 2px; background: oklch(0.88 0.02 262); transition: background 0.3s ease, width 0.3s ease; }
.copilot-agent-mirror-stage.is-done { background: oklch(0.62 0.18 262); }
.copilot-agent-mirror-stage.is-current { width: 22px; background: oklch(0.52 0.2 262); animation: copilotStageShimmer 1.2s ease-in-out infinite; }
@keyframes copilotStageShimmer {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.45; }
}
.copilot-agent-mirror-copy { display: flex; min-width: 0; flex: 1 1 auto; flex-direction: column; gap: 1px; }
.copilot-agent-mirror-copy b { color: oklch(0.4 0.12 262); font-size: 11px; }
.copilot-agent-mirror-copy em { overflow: hidden; color: oklch(0.52 0.08 262); font-style: normal; text-overflow: ellipsis; white-space: nowrap; }
.copilot-agent-mirror button { display: inline-flex; width: 22px; height: 22px; flex: 0 0 auto; align-items: center; justify-content: center; border: 0; border-radius: 6px; background: transparent; color: oklch(0.55 0.05 262); cursor: pointer; }
.copilot-agent-mirror button:hover { background: oklch(0.9 0.03 262); }
.copilot-agent-mirror-open { width: auto !important; gap: 4px; border: 1px solid oklch(0.82 0.04 262) !important; background: oklch(0.955 0.02 262) !important; padding: 0 8px !important; color: oklch(0.46 0.15 262) !important; font-size: 10px !important; font-weight: 700; white-space: nowrap; }
.copilot-agent-mirror-open:hover { background: oklch(0.93 0.03 262) !important; }
.copilot-adopt-agent { margin-bottom: 12px; border: 1px solid oklch(0.88 0.035 262); border-radius: 10px; background: oklch(0.96 0.02 262); padding: 10px 12px; }
.copilot-adopt-agent-head { display: flex; align-items: center; gap: 8px; font-size: 11px; color: oklch(0.42 0.12 262); }
.copilot-adopt-agent-head b { flex: 0 0 auto; }
.copilot-adopt-agent-head em { flex: 1 1 auto; color: oklch(0.55 0.08 262); font-style: normal; }
.copilot-adopt-agent-spinner { width: 12px; height: 12px; border: 2px solid oklch(0.8 0.05 262); border-top-color: oklch(0.56 0.2 262); border-radius: 50%; animation: copilotSpin 0.8s linear infinite; }
@keyframes copilotSpin { to { transform: rotate(360deg); } }
.copilot-adopt-agent-head button { display: inline-flex; width: 20px; height: 20px; align-items: center; justify-content: center; border: 0; border-radius: 5px; background: transparent; color: oklch(0.55 0.08 262); cursor: pointer; }
.copilot-adopt-agent-head button:hover { background: oklch(0.9 0.03 262); }
.copilot-adopt-agent-stages { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 8px; }
.copilot-adopt-agent-stage { display: inline-flex; align-items: center; gap: 4px; border-radius: 999px; background: #fff; padding: 2px 8px; color: oklch(0.6 0.02 262); font-size: 10px; font-weight: 700; }
.copilot-adopt-agent-stage.is-done { background: oklch(0.93 0.05 262); color: oklch(0.5 0.18 262); }
.copilot-adopt-agent-stage.is-current { background: oklch(0.6 0.2 262); color: #fff; }
.copilot-adopt-steps { display: flex; max-height: 220px; flex-direction: column; gap: 6px; overflow-y: auto; border: 1px solid oklch(0.87 0.03 260); border-radius: 10px; background: oklch(0.975 0.01 260); padding: 8px; }
.copilot-adopt-step { display: flex; gap: 8px; border: 1px solid oklch(0.9 0.025 260); border-radius: 8px; background: #fff; padding: 8px 10px; }
.copilot-adopt-step-index { flex: 0 0 auto; display: inline-flex; align-items: center; justify-content: center; width: 20px; height: 20px; border-radius: 50%; background: oklch(0.92 0.05 260); color: oklch(0.42 0.14 262); font-size: 11px; font-weight: 800; }
.copilot-adopt-step-main { min-width: 0; flex: 1 1 auto; }
.copilot-adopt-step-title { display: flex; align-items: center; gap: 6px; color: oklch(0.3 0.03 260); font-size: 12.5px; font-weight: 700; }
.copilot-adopt-step-title em { flex: 0 0 auto; border-radius: 4px; padding: 1px 6px; font-size: 10px; font-style: normal; font-weight: 800; }
.copilot-adopt-step-title em.is-高, .copilot-adopt-step-title em.is-HIGH { background: oklch(0.94 0.08 25); color: oklch(0.5 0.2 25); }
.copilot-adopt-step-title em.is-中, .copilot-adopt-step-title em.is-MEDIUM { background: oklch(0.94 0.06 85); color: oklch(0.55 0.14 80); }
.copilot-adopt-step-title em.is-低, .copilot-adopt-step-title em.is-LOW { background: oklch(0.94 0.05 160); color: oklch(0.5 0.12 160); }
.copilot-adopt-step-title i { color: oklch(0.55 0.14 262); font-size: 11px; }
.copilot-adopt-step-main p { margin: 3px 0 0; color: oklch(0.45 0.03 255); font-size: 12px; line-height: 1.55; white-space: pre-wrap; }
.copilot-adopt-step-checks { display: flex; flex-wrap: wrap; gap: 4px; margin: 5px 0 0; padding: 0; list-style: none; }
.copilot-adopt-step-checks li { border-radius: 999px; background: oklch(0.95 0.04 30); padding: 1px 8px; color: oklch(0.55 0.12 30); font-size: 10.5px; }
.copilot-adopt-steps-tip { display: flex; align-items: center; gap: 5px; margin: 4px 2px 0; color: oklch(0.5 0.04 255); font-size: 11px; }
.copilot-adopt-steps-tip i { color: oklch(0.55 0.14 262); }
.copilot-feedback-body { padding: 2px 0; }
.copilot-feedback-body :global(.copilot-feedback-tip) { margin: 0 0 10px; color: oklch(0.45 0.03 255); font-size: 12.5px; line-height: 1.6; }
.copilot-feedback-body :global(.copilot-feedback-types) { display: flex; flex-direction: column; align-items: flex-start; gap: 6px; margin-bottom: 14px; }
.copilot-error { display: flex; align-items: flex-start; gap: 7px; margin: -8px 0 18px; border-radius: 9px; background: oklch(0.96 0.025 25); padding: 10px; color: oklch(0.5 0.17 25); font-size: 11px; }
.copilot-composer { flex: 0 0 auto; border-top: 1px solid oklch(0.9 0.012 250); background: oklch(0.995 0.004 250); padding: 14px 18px 18px; }
.copilot-quick-actions { display: flex; gap: 8px; margin-bottom: 11px; overflow-x: auto; }
.copilot-quick-actions button { flex: 0 0 auto; border: 1px solid oklch(0.87 0.018 250); border-radius: 999px; background: oklch(0.995 0.004 250); padding: 7px 12px; color: oklch(0.4 0.035 255); font-size: 11px; font-weight: 700; cursor: pointer; }
.copilot-quick-actions button:hover, .copilot-quick-actions button:focus-visible { border-color: oklch(0.72 0.08 260); color: oklch(0.48 0.17 263); outline: none; }
.copilot-attachments { display: flex; align-items: flex-start; gap: 7px; overflow-x: auto; margin-bottom: 9px; }
.copilot-attachment-chip { position: relative; display: inline-flex; flex: 0 0 auto; }
.copilot-attachment-chip > button { display: grid; grid-template-columns: auto minmax(0, 1fr); column-gap: 6px; min-width: 150px; border: 1px solid oklch(0.88 0.02 250); border-radius: 8px; background: oklch(0.975 0.009 250); padding: 7px 24px 7px 9px; text-align: left; }
.copilot-attachment-chip > button:disabled { cursor: default; }
.copilot-attachment-chip > button i { grid-row: span 2; align-self: center; color: oklch(0.56 0.17 263); }
.copilot-attachment-chip > button i.fa-file-circle-xmark { color: oklch(0.6 0.06 60); }
.copilot-attachment-chip > button span, .copilot-attachment-chip > button small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.copilot-attachment-chip > button span { color: oklch(0.38 0.03 255); font-size: 10px; }
.copilot-attachment-chip > button small { color: oklch(0.62 0.02 250); font-size: 9px; }
.copilot-attachment-remove {
  position: absolute;
  top: 4px;
  right: 4px;
  display: inline-flex;
  width: 17px;
  height: 17px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 50%;
  background: oklch(0.91 0.02 250);
  color: oklch(0.55 0.03 255);
  font-size: 9px;
  cursor: pointer;
}
.copilot-attachment-remove:hover { background: oklch(0.87 0.04 25); color: oklch(0.5 0.18 25); }
.copilot-attachment-notice { display: flex; align-items: flex-start; gap: 6px; margin: 0 0 9px; color: oklch(0.5 0.05 60); font-size: 10.5px; line-height: 1.5; }
.copilot-attachment-notice i { margin-top: 1px; color: oklch(0.58 0.14 70); font-size: 11px; }
.copilot-input-shell { border: 1px solid oklch(0.84 0.02 250); border-radius: 14px; background: oklch(0.98 0.006 250); transition: border-color .18s ease, box-shadow .18s ease, background .18s ease; }
.copilot-input-shell:focus-within { border-color: oklch(0.65 0.14 263); background: oklch(0.995 0.004 250); box-shadow: 0 0 0 3px oklch(0.91 0.045 260); }
.copilot-input-shell.has-error { border-color: oklch(0.73 0.13 25); }
.copilot-input-shell textarea { display: block; width: 100%; min-height: 76px; resize: none; border: 0; background: transparent; padding: 13px 14px 6px; color: oklch(0.34 0.03 255); font: inherit; font-size: 13px; line-height: 1.55; outline: none; }
.copilot-input-shell textarea::placeholder { color: oklch(0.67 0.02 250); }
.copilot-input-actions { display: flex; align-items: center; justify-content: space-between; padding: 5px 9px 9px; }
.copilot-file-input { display: none; }
.copilot-attach-button, .copilot-send-button, .copilot-camera-button { display: inline-flex; width: 36px; height: 36px; align-items: center; justify-content: center; border: 0; border-radius: 9px; cursor: pointer; }
.copilot-attach-button, .copilot-camera-button { background: transparent; color: oklch(0.62 0.025 250); font-size: 17px; }
.copilot-attach-button:hover:not(:disabled), .copilot-camera-button:hover:not(:disabled) { background: oklch(0.94 0.02 255); color: oklch(0.52 0.17 263); }
.copilot-camera-button { font-size: 15px; }
.copilot-send-button { background: oklch(0.57 0.21 263); color: oklch(0.98 0.01 260); font-size: 15px; box-shadow: 0 4px 9px oklch(0.5 0.17 263 / 0.17); }.copilot-send-button:hover:not(:disabled) { background: oklch(0.51 0.21 263); }.copilot-send-button:disabled { cursor: not-allowed; opacity: .42; box-shadow: none; }
.copilot-history { position: absolute; inset: 0; z-index: 30; display: flex; flex-direction: column; background: oklch(0.995 0.004 250); box-shadow: -7px 0 20px oklch(0.35 0.03 250 / 0.1); }
.copilot-history > header { display: flex; min-height: 72px; align-items: center; justify-content: space-between; border-bottom: 1px solid oklch(0.91 0.01 250); padding: 13px 18px; }
.copilot-history h3, .copilot-history p { margin: 0; }.copilot-history h3 { color: oklch(0.3 0.03 255); font-size: 15px; }.copilot-history header p { margin-top: 3px; color: oklch(0.62 0.02 250); font-size: 10px; }.copilot-history header button { display: inline-flex; width: 32px; height: 32px; align-items: center; justify-content: center; border: 0; border-radius: 8px; background: transparent; color: oklch(0.55 0.025 250); cursor: pointer; }.copilot-history header button:hover { background: oklch(0.95 0.015 25); color: oklch(0.55 0.18 25); }
.copilot-history-list { flex: 1; overflow-y: auto; padding: 12px; }.copilot-history-list > button { display: flex; width: 100%; align-items: center; justify-content: space-between; gap: 12px; border: 0; border-radius: 9px; background: transparent; padding: 11px 12px; color: oklch(0.38 0.03 255); text-align: left; cursor: pointer; }.copilot-history-list > button:hover { background: oklch(0.95 0.018 255); }.copilot-history-list strong { overflow: hidden; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }.copilot-history-list small { color: oklch(0.64 0.02 250); font-size: 10px; white-space: nowrap; }.copilot-history-list .copilot-new-chat { justify-content: center; margin-bottom: 10px; border: 1px solid oklch(0.82 0.04 260); color: oklch(0.48 0.16 263); font-weight: 800; }.copilot-history-empty { margin: 30px 16px; color: oklch(0.64 0.02 250); font-size: 12px; text-align: center; }
.copilot-history-row { display: flex; align-items: stretch; gap: 4px; margin-bottom: 3px; border-radius: 9px; }.copilot-history-row:hover { background: oklch(0.95 0.018 255); }.copilot-history-open { display: flex; min-width: 0; flex: 1; flex-direction: column; gap: 4px; border: 0; background: transparent; padding: 11px 12px; color: oklch(0.38 0.03 255); text-align: left; cursor: pointer; }.copilot-history-open small { color: oklch(0.64 0.02 250); font-size: 10px; }.copilot-history-actions { display: flex; align-items: center; gap: 2px; padding-right: 6px; }.copilot-history-actions button { width: 28px; height: 28px; border: 0; border-radius: 6px; background: transparent; color: oklch(0.6 0.02 250); cursor: pointer; }.copilot-history-actions button:hover { background: oklch(0.9 0.03 255); color: oklch(0.48 0.16 263); }.copilot-history-actions button:last-child:hover { color: oklch(0.55 0.18 25); }
.copilot-drawer-enter-active, .copilot-drawer-leave-active { transition: transform .22s cubic-bezier(.16, 1, .3, 1), opacity .18s ease; }.copilot-drawer-enter-from, .copilot-drawer-leave-to { opacity: 0; transform: translateX(100%); }
@keyframes copilotPulse { 0%, 100% { opacity: .45; } 50% { opacity: 1; } }
@media (prefers-reduced-motion: reduce) { .copilot-thinking span, .copilot-drawer-enter-active, .copilot-drawer-leave-active { animation: none; transition: none; }.copilot-chat-stream { scroll-behavior: auto; } }
@media (max-width: 1180px) { .copilot-shell { width: 420px; }.copilot-welcome-device-select select { max-width: 150px; } }
</style>
