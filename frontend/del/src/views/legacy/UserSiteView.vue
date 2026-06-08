<!--
  Deprecated: this is the early dark "USER PORTAL" draft.
  It must not be used by official competition routes; /user now renders UserWorkbenchView.vue.
-->
<template>
  <section class="site-shell user-site">
    <aside class="site-sidebar" :class="{ open: mobileMenuOpen }">
      <div class="site-brand">
        <span>维</span>
        <div>
          <strong>普通用户网页</strong>
          <small>维修人员工作站</small>
        </div>
      </div>

      <nav class="side-nav">
        <GooeyNav :items="topPrimaryNavItems" :active-id="primaryActiveId" @select="handlePrimaryNavSelect" />
        <div v-if="knowledgeOpen" class="sub-nav">
          <button :class="{ active: active === 'knowledgeOverview' }" @click="setActive('knowledgeOverview')">知识库总览</button>
          <button :class="{ active: active === 'knowledgeSearch' }" @click="setActive('knowledgeSearch')">多模态检索</button>
        </div>
        <GooeyNav :items="bottomPrimaryNavItems" :active-id="primaryActiveId" @select="handlePrimaryNavSelect" />
      </nav>
    </aside>

    <main class="site-main">
      <header class="site-topbar">
        <button class="mobile-menu" @click="mobileMenuOpen = !mobileMenuOpen">
          <el-icon><Menu /></el-icon>
        </button>
        <div>
          <div class="section-label">USER PORTAL</div>
          <h1>{{ pageTitle }}</h1>
        </div>
        <div class="top-actions">
          <ThemeSwitch />
          <el-button :icon="ChatDotRound" @click="setActive('chat')">智能处理</el-button>
          <el-button :icon="Plus" type="primary" @click="setActive('create')">手动开单</el-button>
          <el-button @click="logout">退出</el-button>
        </div>
      </header>

      <section v-if="active === 'create'" class="page-grid single">
        <div class="panel">
          <div class="panel-head">
            <div>
              <div class="section-label">MANUAL ORDER</div>
              <h2>新建工单</h2>
            </div>
            <el-button plain type="primary" @click="setActive('chat')">需要 AI 帮忙？去智能对话</el-button>
          </div>
          <div class="newbie-steps">
            <article><strong>1. 写设备</strong><span>不知道完整名称也可以先写型号</span></article>
            <article><strong>2. 写问题</strong><span>看到什么、听到什么、报警什么</span></article>
            <article><strong>3. 点提交</strong><span>提交后去“我的工单”查看</span></article>
          </div>
          <div class="form-grid">
            <label>设备名称<input v-model="manualOrder.deviceName" /></label>
            <label>设备型号<input v-model="manualOrder.deviceModel" /></label>
            <label>优先级
              <select v-model="manualOrder.priority">
                <option value="高">高</option>
                <option value="中">中</option>
                <option value="低">低</option>
              </select>
            </label>
            <label>联系人<input v-model="manualOrder.contact" /></label>
            <label>联系电话<input v-model="manualOrder.contactPhone" /></label>
            <label class="span-2">问题描述<textarea v-model="manualOrder.problemDesc" rows="5" /></label>
          </div>
          <div class="form-actions">
            <el-button type="primary" :loading="creating" @click="createManualOrder">提交工单</el-button>
          </div>
        </div>
      </section>

      <section v-if="active === 'chat'" class="chat-workbench">
        <section class="workbench-context">
          <div class="panel context-card">
            <div class="panel-head">
              <div>
                <div class="section-label">CURRENT ORDER</div>
                <h2>当前工单</h2>
              </div>
              <el-tag type="danger" effect="plain">{{ currentWorkOrder.level }}</el-tag>
            </div>
            <div class="order-summary">
              <strong>{{ currentWorkOrder.title }}</strong>
              <span>{{ currentWorkOrder.id }}</span>
              <p>{{ currentWorkOrder.description }}</p>
              <div class="tag-list danger">
                <el-tag v-for="item in currentWorkOrder.symptoms" :key="item" type="warning" effect="plain">{{ item }}</el-tag>
              </div>
            </div>
          </div>

          <div class="panel context-card">
            <div class="panel-head">
              <div>
                <div class="section-label">BUSINESS STATUS</div>
                <h2>现场状态</h2>
              </div>
            </div>
            <div class="metric-grid compact">
              <article v-for="item in stats" :key="item.label">
                <span>{{ item.label }}</span>
                <strong>{{ item.value }}</strong>
              </article>
            </div>
            <div class="context-list">
              <article v-for="item in orders.slice(0, 3)" :key="item.id" @click="selectOrder(item)">
                <strong>{{ item.title }}</strong>
                <span>{{ item.deviceName }} / {{ item.status }} / {{ item.submitTime }}</span>
              </article>
            </div>
          </div>

          <div class="panel context-card">
            <div class="panel-head">
              <div>
                <div class="section-label">DEVICE SNAPSHOT</div>
                <h2>设备快照</h2>
              </div>
            </div>
            <div class="info-grid">
              <div><span>当前设备</span><strong>{{ selectedDevice?.name || '未选择' }}</strong></div>
              <div><span>设备型号</span><strong>{{ selectedDevice?.model || faultInfo.deviceModel || '待选择' }}</strong></div>
              <div><span>所属区域</span><strong>{{ selectedDevice?.area || '待选择' }}</strong></div>
              <div><span>运行状态</span><strong>{{ selectedDevice?.status || '待确认' }}</strong></div>
            </div>
          </div>
        </section>

        <section class="panel chat-panel">
          <div class="panel-head">
            <div>
              <div class="section-label">AI ASSISTANT</div>
              <h2>智能对话助手</h2>
              <p>基于设备台账、知识库与工单信息进行辅助检修</p>
            </div>
            <div class="chat-head-actions">
              <el-tag type="warning" effect="plain">检修建议需人工确认</el-tag>
              <el-button size="small" plain @click="clearChat">清空对话</el-button>
            </div>
          </div>

          <div class="device-context-bar">
            <el-select v-model="faultInfo.deviceName" clearable placeholder="选择设备" @change="handleDeviceNameChange">
              <el-option v-for="item in deviceOptions" :key="item.id" :label="item.name" :value="item.name" />
            </el-select>
            <div class="device-meta">
              <span>型号：{{ selectedDevice?.model || faultInfo.deviceModel || '待选择' }}</span>
              <span>状态：{{ selectedDevice?.status || '待确认' }}</span>
              <span>区域：{{ selectedDevice?.area || '待选择' }}</span>
            </div>
          </div>

          <div class="chat-list">
            <div v-for="msg in chatMessages" :key="msg.id" class="chat-bubble" :class="msg.role">
              <template v-if="msg.role === 'assistant'">
                <div class="assistant-title">
                  <strong>AI 检修助手</strong>
                  <el-tag :type="assistantValue(msg.content, '风险等级') === '高' ? 'danger' : 'warning'" effect="plain">
                    风险 {{ assistantValue(msg.content, '风险等级') || '待确认' }}
                  </el-tag>
                </div>
                <p>{{ assistantMain(msg.content) }}</p>
                <div class="assistant-fields">
                  <div v-for="row in assistantRows(msg.content)" :key="row.label">
                    <span>{{ row.label }}</span>
                    <strong>{{ row.value }}</strong>
                  </div>
                </div>
                <div v-if="msg.streaming" class="typing-state">正在思考中<span class="typing-cursor">|</span></div>
                <div v-if="!msg.streaming" class="knowledge-reference-box">
                  <button type="button" @click="toggleReferences(msg)">
                    <span>引用知识库</span>
                    <em>{{ msg.referencesOpen ? '收起' : '展开' }}</em>
                  </button>
                  <div v-if="msg.referencesOpen" class="reference-list">
                    <article v-for="item in displayReferences(msg)" :key="`${item.title}-${item.section}-${item.imageUrl || ''}`" class="reference-card">
                      <img v-if="item.imageUrl" :src="resolveReferenceImageUrl(item.imageUrl)" :alt="item.title" />
                      <div class="reference-card-body">
                        <div class="reference-meta">
                          <b :class="item.kind === 'image' ? 'image' : 'text'">{{ item.kind === 'image' ? '图片' : '文本' }}</b>
                          <span v-if="item.section">{{ item.section }}</span>
                        </div>
                        <strong>{{ item.title }}</strong>
                        <em>{{ item.source }}</em>
                        <p>{{ item.summary }}</p>
                        <button v-if="item.viewerUrl" type="button" class="reference-open" @click="openReference(item.viewerUrl)">查看原文</button>
                      </div>
                    </article>
                    <div v-if="!displayReferences(msg).length" class="reference-empty">本轮未返回可展示的知识库引用。</div>
                  </div>
                </div>
                <div v-if="!msg.streaming" class="ai-feedback-actions">
                  <el-tooltip content="复制" placement="top">
                    <el-button size="small" circle :icon="CopyDocument" @click="copyAiReply(msg)" />
                  </el-tooltip>
                  <el-tooltip content="重新生成" placement="top">
                    <el-button size="small" circle :icon="RefreshRight" :loading="regeneratingId === msg.id" @click="regenerateAiReply(msg)" />
                  </el-tooltip>
                  <el-tooltip content="有帮助" placement="top">
                    <el-button size="small" circle :icon="CircleCheck" :class="{ selected: feedbackFor(msg.id)?.type === 'helpful' }" @click="markHelpful(msg)" />
                  </el-tooltip>
                  <el-tooltip content="不点赞" placement="top">
                    <el-button size="small" circle :icon="Warning" :class="{ selected: feedbackFor(msg.id)?.type === 'not_helpful' }" @click="openNegativeFeedback(msg)" />
                  </el-tooltip>
                </div>
              </template>
              <template v-else>
                <strong>{{ roleText[msg.role] }}</strong>
                <p>{{ msg.content }}</p>
              </template>
              <span>{{ msg.time }}</span>
            </div>
          </div>
          <div class="chat-composer">
            <div v-if="chatFiles.length" class="chat-file-list">
              <span v-for="(file, index) in chatFiles" :key="`${file.name}-${index}`" class="chat-file-chip">
                <el-icon><Upload /></el-icon>
                <em>{{ file.name }}</em>
                <button type="button" @click="removeChatFile(index)">×</button>
              </span>
            </div>
            <el-input
              v-model="chatInput"
              class="main-chat-input"
              type="textarea"
              :rows="5"
              placeholder="请输入故障现象，例如：运行后温升异常，面板报警 E03，风扇有异响。"
            />
            <div class="composer-actions">
              <div>
                <input ref="chatFileInput" class="hidden-file-input" type="file" multiple accept="image/*,.pdf,.doc,.docx,.xls,.xlsx,.txt,.csv" @change="handleChatFileChange" />
                <el-button plain :icon="Upload" @click="chatFileInput?.click()">附件</el-button>
                <el-button plain :icon="Files" @click="quoteCurrentOrder">引用当前工单</el-button>
              </div>
              <div>
                <el-button v-if="chatting || regeneratingId" type="danger" plain :icon="CircleClose" @click="stopChat">停止</el-button>
                <el-button v-else type="primary" :icon="ChatDotRound" @click="sendChat">发送</el-button>
              </div>
            </div>
          </div>
        </section>
      </section>

      <section v-if="active === 'knowledgeOverview'" class="page-grid single">
        <div class="panel">
          <div class="panel-head">
            <div>
              <div class="section-label">KNOWLEDGE OVERVIEW</div>
              <h2>AI 知识库 / 知识库总览</h2>
            </div>
            <el-button type="primary" @click="setActive('knowledgeSearch')">进入多模态检索</el-button>
          </div>
          <div class="metric-grid">
            <article><span>知识文档数量</span><strong>{{ knowledge.length }}</strong></article>
            <article><span>已审核入库</span><strong>{{ approvedKnowledgeCount }}</strong></article>
            <article><span>待审核资料</span><strong>{{ pendingKnowledgeCount }}</strong></article>
            <article><span>经验沉淀数量</span><strong>{{ knowledge.length }}</strong></article>
          </div>
          <div class="overview-grid">
            <section>
              <h3>最近入库资料</h3>
              <div class="knowledge-list">
                <article v-for="item in knowledge" :key="item.id">
                  <strong>{{ item.title }}</strong>
                  <span>{{ item.device }} / {{ item.type }} / {{ item.status }}</span>
                </article>
              </div>
            </section>
            <section>
              <h3>常见设备类型</h3>
              <div class="tag-list">
                <el-tag v-for="item in deviceTypes" :key="item" effect="plain">{{ item }}</el-tag>
              </div>
              <h3>高风险故障类型</h3>
              <div class="tag-list danger">
                <el-tag type="danger" effect="plain">温升异常</el-tag>
                <el-tag type="danger" effect="plain">高压渗漏</el-tag>
                <el-tag type="danger" effect="plain">异常振动</el-tag>
              </div>
            </section>
          </div>
        </div>
      </section>

      <section v-if="active === 'knowledgeSearch'" class="page-grid single">
        <div class="panel">
          <div class="panel-head">
            <div>
              <div class="section-label">AI KNOWLEDGE / MULTIMODAL SEARCH</div>
              <h2>AI 知识库 / 多模态检索</h2>
            </div>
            <el-button type="primary" :loading="searchLoading" @click="runKnowledgeSearch">开始检索</el-button>
          </div>
          <p class="intro">输入设备型号、故障描述，或上传故障图片，系统将从检修手册、历史案例和标准流程中匹配相关资料，并可生成智能作业指引。</p>
          <div class="form-grid">
            <label>设备型号<input v-model="searchForm.model" placeholder="例如 DX-2025" /></label>
            <label class="span-2">故障描述<textarea v-model="searchForm.text" rows="4" placeholder="例如：报警 E03、温度升高、风扇异响" /></label>
            <label>故障图片<input type="file" accept="image/*" @change="handleSearchImage" /></label>
          </div>
          <div class="result-groups">
            <section v-for="category in searchCategories" :key="category">
              <h3>{{ category }}</h3>
              <article v-for="item in resultsByCategory(category)" :key="item.title" class="search-result">
                <div>
                  <strong>{{ item.title }}</strong>
                  <span>{{ item.source }} · 匹配度 {{ Math.round((item.score || 0) * 100) }}%</span>
                </div>
                <p>{{ item.desc }}</p>
                <em>{{ item.tags.join(' / ') }}</em>
                <div class="result-actions">
                  <el-button size="small" @click="viewSearchDetail(item)">查看详情</el-button>
                  <el-button size="small" type="primary" plain @click="citeResultToChat(item)">引用到智能对话</el-button>
                  <el-button size="small" type="primary" @click="generateGuideFromResult(item)">生成作业指引</el-button>
                  <el-button size="small" @click="linkResultToOrder(item)">关联到工单</el-button>
                </div>
              </article>
            </section>
          </div>
        </div>
      </section>

      <section v-if="active === 'orders'" class="orders-grid">
        <div class="panel orders-table">
          <div class="panel-head">
            <div>
              <div class="section-label">MY ORDERS</div>
              <h2>我的工单</h2>
            </div>
            <div class="filters">
              <el-segmented v-model="status" :options="statusOptions" @change="loadOrders" />
              <el-input v-model="keyword" placeholder="日期 / 问题描述" clearable @change="loadOrders" />
            </div>
          </div>
          <el-table :data="orders" stripe @row-click="selectOrder">
            <el-table-column prop="code" label="工单编号" min-width="160" />
            <el-table-column prop="problemDesc" label="问题描述" min-width="240" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope"><el-tag :type="statusType(scope.row.status)">{{ scope.row.status }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="scope">
                <el-button link type="primary" @click.stop="selectOrder(scope.row)">详情</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <aside v-if="detail" class="panel order-detail">
          <div class="panel-head">
            <div>
              <div class="section-label">ORDER DETAIL</div>
              <h2>{{ detail.title }}</h2>
            </div>
            <el-tag :type="statusType(detail.status)">{{ detail.status }}</el-tag>
          </div>
          <div class="info-grid">
            <div><span>设备名称</span><strong>{{ detail.deviceName }}</strong></div>
            <div><span>提交时间</span><strong>{{ detail.submitTime }}</strong></div>
            <div><span>联系电话</span><strong>{{ detail.contactPhone }}</strong></div>
            <div><span>诊断来源</span><strong>{{ detail.diagnosisSource }}</strong></div>
          </div>
          <div class="detail-section">
            <h3>故障与处理</h3>
            <p>{{ detail.problemDesc }}</p>
            <p>AI 判断：{{ detail.aiFaultCause }}</p>
            <p>处理记录：{{ detail.record }}</p>
            <p>后续建议：{{ detail.replaceMaterials }}</p>
          </div>
        </aside>
      </section>

      <section v-if="active === 'experience'" class="page-grid single">
        <div class="panel">
          <div class="panel-head">
            <div>
              <div class="section-label">EXPERIENCE SUBMIT</div>
              <h2>提交个人经验</h2>
            </div>
            <el-button type="primary" :loading="experienceSubmitting" @click="submitExperience">提交</el-button>
          </div>
          <p class="intro">把你的现场处理经验留下来，管理员审核通过后会进入 AI 知识库。</p>
          <div class="form-grid">
            <label>经验标题<input v-model="experienceForm.title" /></label>
            <label>设备名称<input v-model="experienceForm.deviceName" /></label>
            <label>设备型号<input v-model="experienceForm.deviceModel" /></label>
            <label class="span-2">故障现象<textarea v-model="experienceForm.faultPhenomenon" rows="3" /></label>
            <label class="span-2">处理过程<textarea v-model="experienceForm.process" rows="4" /></label>
            <label class="span-2">经验总结<textarea v-model="experienceForm.summary" rows="3" /></label>
            <label class="span-2">AI 辅助判断<textarea v-model="experienceForm.aiOriginal" rows="3" /></label>
            <label class="span-2">人工修正内容<textarea v-model="experienceForm.manualCorrection" rows="3" /></label>
            <label>相关工单<input v-model="experienceForm.relatedOrder" placeholder="可选，填写工单编号" /></label>
          </div>
        </div>
      </section>
    </main>

    <el-dialog v-model="feedbackDialogOpen" title="这条回复哪里出了问题？" width="520px">
      <el-checkbox-group v-model="negativeReasons" class="feedback-options">
        <el-checkbox v-for="item in negativeReasonOptions" :key="item" :label="item">{{ item }}</el-checkbox>
      </el-checkbox-group>
      <el-input
        v-if="negativeReasons.includes('其他问题')"
        v-model="negativeOtherReason"
        type="textarea"
        :rows="3"
        placeholder="请补充具体问题，便于后续优化回答。"
      />
      <template #footer>
        <el-button @click="feedbackDialogOpen = false">取消</el-button>
        <el-button type="primary" @click="submitNegativeFeedback">提交反馈</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="summaryDialogOpen" title="智能提交工单预览" width="720px">
      <div v-if="summaryPreview" class="summary-preview">
        <label>设备名称<input v-model="summaryPreview.deviceName" /></label>
        <label>设备型号<input v-model="summaryPreview.deviceModel" /></label>
        <label>故障现象<textarea v-model="summaryPreview.faultPhenomenon" rows="3" /></label>
        <label>AI 初步判断<textarea v-model="summaryPreview.aiJudgement" rows="3" /></label>
        <label>最终处理结果<textarea v-model="summaryPreview.finalResult" rows="3" /></label>
        <label>建议后续维护措施<textarea v-model="summaryPreview.maintenanceAdvice" rows="3" /></label>
        <label>处理人<input v-model="summaryPreview.handler" /></label>
        <label>联系电话<input v-model="summaryPreview.contactPhone" /></label>
      </div>
      <template #footer>
        <el-button @click="summaryDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="submittingSmartOrder" @click="submitSmartOrder">确认提交</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatDotRound, CircleCheck, CircleClose, CopyDocument, EditPen, Files, Menu, Plus, RefreshRight, Tickets, Upload, Warning } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import GooeyNav, { type GooeyNavItem } from '@/components/ui/GooeyNav.vue'
import ThemeSwitch from '@/components/ui/ThemeSwitch.vue'
import { useAuthStore } from '@/stores/auth'
import type {
  AiMessageFeedback,
  ChatImageEvidence,
  ChatMessage,
  ChatReferenceEvidence,
  CreateWorkOrderRequest,
  DashboardStat,
  DeviceOption,
  GuideStep,
  KnowledgeRow,
  ChatResult,
  SearchResult,
  SmartWorkOrderRequest,
  SubmitExperienceRequest,
  WorkOrderDetail,
  WorkOrderPriority,
  WorkOrderRow,
  WorkOrderStatus,
  WorkOrderSummary
} from '@/types'

type UserPage = 'create' | 'chat' | 'knowledgeOverview' | 'knowledgeSearch' | 'orders' | 'experience'
type KnowledgeReference = { id?: string; title: string; source: string; section: string; summary: string; kind?: 'text' | 'image'; imageUrl?: string; viewerUrl?: string }
type WorkbenchDeviceOption = DeviceOption & {
  model: string
  status: string
  area: string
  risk: '高' | '中' | '低'
}
type ChatUiMessage = ChatMessage & {
  streaming?: boolean
  referencesOpen?: boolean
  references?: KnowledgeReference[]
  imageEvidences?: ChatImageEvidence[]
}

const router = useRouter()
const auth = useAuthStore()
const userPageStorageKey = 'aifix:user:active-page'
const chatMessagesStorageKey = 'aifix:user:chat-messages'
const chatConversationStorageKey = 'aifix-chat-conversation-id'
const userPages: UserPage[] = ['create', 'chat', 'knowledgeOverview', 'knowledgeSearch', 'orders', 'experience']
const readSavedUserPage = (): UserPage => {
  const saved = localStorage.getItem(userPageStorageKey)
  return userPages.includes(saved as UserPage) ? saved as UserPage : 'chat'
}
const active = ref<UserPage>(readSavedUserPage())
const mobileMenuOpen = ref(false)
const knowledgeOpen = ref(true)
const creating = ref(false)
const chatting = ref(false)
const searchLoading = ref(false)
const experienceSubmitting = ref(false)
const submittingSmartOrder = ref(false)
const summaryDialogOpen = ref(false)
const status = ref('全部')
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const keyword = ref('')
const orders = ref<WorkOrderRow[]>([])
const detail = ref<WorkOrderDetail>()
const stats = ref<DashboardStat[]>([])
const knowledge = ref<KnowledgeRow[]>([])
const searchResults = ref<SearchResult[]>([])
const guideSteps = ref<GuideStep[]>([])
const summaryPreview = ref<WorkOrderSummary>()
const chatFileInput = ref<HTMLInputElement>()
const chatFiles = ref<File[]>([])
let messageId = 1
let streamTimer: number | undefined
let chatAbortController: AbortController | undefined
let activeAssistantMessage: ChatUiMessage | undefined
const chatConversationId = ref<string | undefined>(localStorage.getItem(chatConversationStorageKey) || undefined)

const roleText = { worker: '工作人员', assistant: 'AI 助手', system: '系统记录' }
const topPrimaryNavItems: GooeyNavItem[] = [
  { id: 'create', label: '新建工单', icon: Plus },
  { id: 'chat', label: '智能对话', icon: ChatDotRound },
  { id: 'knowledge', label: 'AI 知识库', icon: Files }
]
const bottomPrimaryNavItems: GooeyNavItem[] = [
  { id: 'orders', label: '我的工单', icon: Tickets },
  { id: 'experience', label: '提交个人经验', icon: EditPen }
]
const deviceOptions = ref<WorkbenchDeviceOption[]>([])
const negativeReasonOptions = ['答非所问', '步骤不清晰', '引用资料不准确', '缺少安全提醒']
const currentWorkOrder = computed(() => ({
  id: detail.value?.code || '暂无工单',
  title: detail.value?.title || '请选择或新建工单',
  deviceName: detail.value?.deviceName || '',
  level: detail.value?.priority || '待确认',
  description: detail.value?.problemDesc || '当前没有可引用的工单内容。',
  symptoms: detail.value?.problemDesc ? [detail.value.problemDesc] : [],
  requirement: detail.value?.record || ''
}))
const knowledgeReferences: KnowledgeReference[] = []
const pageTitle = computed(() => ({
  create: '新建工单',
  chat: '智能对话',
  knowledgeOverview: 'AI 知识库',
  knowledgeSearch: 'AI 知识库 / 多模态检索',
  orders: '我的工单',
  experience: '提交个人经验'
}[active.value]))
const guideComplete = computed(() => guideSteps.value.length > 0 && guideSteps.value.every((step) => step.status === 'done'))
const primaryActiveId = computed(() => (active.value.startsWith('knowledge') ? 'knowledge' : active.value))
const deviceTypes = computed(() => Array.from(new Set(knowledge.value.map((item) => item.device))))
const approvedKnowledgeCount = computed(() => knowledge.value.filter((item) => /APPROVED|已入库/.test(item.status)).length)
const pendingKnowledgeCount = computed(() => knowledge.value.filter((item) => /PENDING|待审核/.test(item.status)).length)
const searchCategories: Array<NonNullable<SearchResult['category']>> = ['精准语义匹配', '跨模态相似案例', '推荐作业流程']

const manualOrder = reactive({
  deviceName: '',
  deviceModel: '',
  problemDesc: '',
  priority: '中' as WorkOrderPriority,
  contact: '',
  contactPhone: ''
})

const faultInfo = reactive({
  deviceName: '',
  deviceModel: '',
  faultPhenomenon: ''
})
const selectedDevice = computed(() => deviceOptions.value.find((item) => item.name === faultInfo.deviceName))
const currentDeviceModels = computed(() => selectedDevice.value?.models || [])

const searchForm = reactive({ model: '', text: '', imageName: '' })
const chatInput = ref('')
const chatMessages = ref<ChatUiMessage[]>([
  makeMessage('system', '选择设备或引用当前工单后，可直接描述现场问题。AI 会结合设备台账、知识库和工单信息给出检修对话建议。')
])
const feedbackDialogOpen = ref(false)
const feedbackTarget = ref<ChatUiMessage>()
const negativeReasons = ref<string[]>([])
const negativeOtherReason = ref('')
const regeneratingId = ref('')
const lastUserQuestion = ref('')
const aiFeedbackRecords = ref<AiMessageFeedback[]>(loadAiFeedbackRecords())
const experienceForm = reactive<SubmitExperienceRequest>({
  title: '',
  deviceName: '',
  deviceModel: '',
  faultPhenomenon: '',
  process: '',
  summary: '',
  aiOriginal: '',
  manualCorrection: '',
  relatedOrder: ''
})

function makeMessage(role: ChatMessage['role'], content: string): ChatUiMessage {
  return { id: `msg-${messageId++}`, role, content, time: new Date().toLocaleTimeString('zh-CN', { hour12: false }) }
}

function loadAiFeedbackRecords(): AiMessageFeedback[] {
  if (typeof window === 'undefined') return []
  try {
    return JSON.parse(window.localStorage.getItem('soe-ai-message-feedback') || '[]') as AiMessageFeedback[]
  } catch {
    return []
  }
}

function persistAiFeedbackRecords() {
  window.localStorage.setItem('soe-ai-message-feedback', JSON.stringify(aiFeedbackRecords.value))
}

function handleDeviceNameChange(value: string) {
  const device = deviceOptions.value.find((item) => item.name === value)
  faultInfo.deviceModel = device?.model || device?.models[0] || ''
  if (device) {
    chatMessages.value.push(makeMessage('system', `已切换当前设备：${device.name}，型号 ${device.model}，区域 ${device.area}，状态 ${device.status}。`))
  }
}

function assistantValue(content: string, label: string) {
  return cleanAssistantContent(content).split('\n').find((line) => line.startsWith(`${label}：`))?.replace(`${label}：`, '').trim() || ''
}

function assistantMain(content: string) {
  const cleanContent = cleanAssistantContent(content)
  return assistantValue(cleanContent, '回复正文') || cleanContent.split('\n')[0] || '已生成检修建议。'
}

function assistantRows(content: string) {
  return ['检修处理步骤', '补充工单记录']
    .map((label) => ({ label, value: assistantValue(content, label) }))
    .filter((item) => item.value)
}

function cleanAssistantContent(content: string) {
  const cleaned = String(content || '')
    .replace(/\r/g, '')
    .replace(/\{\{\s*IMG\s*:\s*[^}]+\s*\}\}/g, '')
    .replace(/\[TXT-[^\]]+\]/g, '')
    .replace(/\n?七、依据[\s\S]*?(?=\n八、参考图片|\n[一二三四五六七八九十]、|$)/g, '')
    .replace(/\n?八、参考图片[\s\S]*$/g, '')
    .replace(/\n?(依据|参考图片|引用知识来源)：[^\n]*/g, '')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  return compactLegacyDiagnostic(cleaned)
    .replace(/^(回复正文|初步判断|可能原因|风险等级|建议检查项|是否需要生成作业指引|下一步建议)：/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

function compactLegacyDiagnostic(content: string) {
  if (!(/[一二三四五六七八九十]+、(初步判断|可能原因|风险等级|建议检查项|下一步建议)/.test(content) || /回复正文：[\s\S]*初步判断：/.test(content))) return content
  const section = (title: string) => {
    const pattern = new RegExp(`(?:^|\\n)[一二三四五六七八九十]+、${title}\\n?([\\s\\S]*?)(?=\\n[一二三四五六七八九十]+、|$)`)
    const match = content.match(pattern)
    return match ? match[1].replace(/\n+/g, ' ').replace(/\s+/g, ' ').trim() : ''
  }
  const truncate = (value: string, limit: number) => value.length > limit ? `${value.slice(0, limit)}...` : value
  const cleanLine = (value: string) => String(value || '')
    .replace(/风险等级：\S+/g, '')
    .replace(/预期结果：.*$/g, '')
    .replace(/检查方法：/g, '')
    .replace(/\s+/g, ' ')
    .trim()
  const firstUseful = content
    .split(/\n+/)
    .map((line) => line.trim())
    .find((line) => line && !/^[一二三四五六七八九十]+、/.test(line) && !/^（/.test(line)) || ''
  const initial = section('初步判断')
  const checks = section('建议检查项')
  const next = section('下一步建议')
  const methods: string[] = []
  const methodPattern = /检查内容：([^。]*?)\s*检查方法：([\s\S]*?)(?=预期结果：|风险等级：|检查内容：|$)/g
  let match: RegExpExecArray | null
  while ((match = methodPattern.exec(checks))) {
    const title = cleanLine(match[1])
    const method = cleanLine(match[2])
    if (method && !/安全停机|冷却|停机与冷却/.test(title + method)) methods.push(method)
  }
  const safety = /运行中|高温|带电|停机|冷却/.test(content)
    ? '先停机、断电或熄火并等待冷却，确认无法误启动后再操作。'
    : truncate(firstUseful || initial, 120)
  if (methods.length) {
    return [
      safety,
      ...methods.slice(0, 6).map((item, index) => `${index + 1}. ${truncate(item, 120)}`),
      next ? `工单记录：${truncate(next, 120)}` : ''
    ].filter(Boolean).join('\n')
  }
  return [safety, truncate(initial || firstUseful, 220)].filter(Boolean).join('\n')
}

function sourceViewerParams(source?: ChatReferenceEvidence['sourceLocation']) {
  const viewerUrl = source?.viewerUrl || ''
  if (!viewerUrl) return {} as Record<string, string>
  try {
    const parsed = new URL(viewerUrl, window.location.origin)
    return {
      documentId: parsed.searchParams.get('documentId') || parsed.searchParams.get('id') || '',
      page: parsed.searchParams.get('page') || '',
      chunkId: parsed.searchParams.get('chunkId') || '',
      imageId: parsed.searchParams.get('imageId') || ''
    }
  } catch {
    return {} as Record<string, string>
  }
}

function buildReferenceViewerUrl(reference: ChatReferenceEvidence | ChatImageEvidence) {
  const source = reference.sourceLocation
  const paramsFromUrl = sourceViewerParams(source)
  const documentId = ('documentId' in reference ? reference.documentId : undefined) || source?.documentId || paramsFromUrl.documentId
  const chunkId = ('chunkId' in reference ? reference.chunkId : undefined) || source?.chunkId || paramsFromUrl.chunkId
  const imageId = ('imageId' in reference ? reference.imageId : undefined) || source?.imageId || paramsFromUrl.imageId
  const page = reference.pageNo || source?.pageNumber || paramsFromUrl.page
  if (!documentId) return ''
  const params = new URLSearchParams({ id: String(documentId) })
  if (page) params.set('page', String(page))
  if (chunkId) params.set('chunkId', String(chunkId))
  if (imageId) params.set('imageId', String(imageId))
  return `knowledge-detail.html?${params.toString()}`
}

function toKnowledgeReferences(references?: Array<string | ChatReferenceEvidence>, images?: ChatImageEvidence[]): KnowledgeReference[] {
  const textRefs = (references || []).map((reference, index) => {
    if (typeof reference === 'string') {
      return {
        title: reference,
        section: `来源 ${index + 1}`,
        source: '知识库',
        summary: reference,
        kind: 'text' as const
      }
    }
    return {
      id: reference.chunkId ? `TXT-${reference.chunkId}` : `TXT-${index + 1}`,
      title: reference.title || `知识片段 ${reference.chunkId || index + 1}`,
      section: reference.pageNo ? `第 ${reference.pageNo} 页` : (reference.chunkId ? `片段 ${reference.chunkId}` : `来源 ${index + 1}`),
      source: reference.pageNo ? `知识库文档第 ${reference.pageNo} 页` : '知识库文本',
      summary: cleanReferenceSummary(reference.content, '已命中相关文本依据，可在知识库中查看原文。'),
      viewerUrl: buildReferenceViewerUrl(reference),
      kind: 'text' as const
    }
  })
  const imageRefs = (images || []).map((image, index) => ({
    id: image.imageId ? `IMG-${image.imageId}` : `IMG-${index + 1}`,
    title: image.title || `图片 ${image.imageId || index + 1}`,
    section: image.pageNo ? `第 ${image.pageNo} 页` : `图片 ${image.imageId || index + 1}`,
    source: image.pageNo ? `知识库图片，第 ${image.pageNo} 页` : '知识库图片',
    summary: cleanReferenceSummary(image.content || image.sourceLocation?.sectionTitle, '知识库图片原文，点击查看所在文档页面。'),
    kind: 'image' as const,
    imageUrl: image.imageUrl,
    viewerUrl: buildReferenceViewerUrl(image)
  }))
  return [...textRefs, ...imageRefs]
}

function displayReferences(msg: ChatUiMessage) {
  return msg.references || []
}

function resolveReferenceImageUrl(url: string) {
  const value = String(url || '').trim()
  if (!value || /^\{/.test(value)) return ''
  if (/\/api\/knowledge\/images\/\d+$/i.test(value)) return ''
  if (/^(https?:|data:|blob:)/i.test(value) || value.startsWith('/')) return value
  return `/${value.replace(/^\/+/, '')}`
}

function cleanReferenceSummary(value: string | undefined, fallback: string) {
  let text = String(value || '').trim()
  const descriptionMatch = text.match(/(?:^|\n)\s*description\s*[:：]\s*([\s\S]*)$/i)
  if (descriptionMatch) text = descriptionMatch[1].trim()
  text = text
    .replace(/(?:^|\n)\s*(imageType|pageNo|imageIndex|imageUrl|score|vectorId|metadata)\s*[:：].*/gi, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  if (!text || /^\s*[\{\[]/.test(text) || /\b(sourceLocation|metadataJson|bboxJson|relatedChunkIdsJson)\b/i.test(text)) {
    return fallback
  }
  return text.length > 180 ? `${text.slice(0, 180)}...` : text
}

function buildAssistantReply(result: ChatResult) {
  const hasStructuredFields = Boolean(
    result.judgement ||
    result.possibleCauses?.length ||
    result.riskLevel ||
    result.checkItems?.length ||
    result.nextAction ||
    result.references?.length
  )
  if (!hasStructuredFields) {
    return result.reply || '已生成检修建议。'
  }
  const references = (result.references || []).length
    ? result.references.map((reference) => typeof reference === 'string' ? reference : (reference.title || reference.content || '知识库依据')).join('、')
    : '未匹配到明确知识来源'
  return [
    '先确认现场已停机、断电并防误启动。',
    result.judgement || '该设备需结合现场手册复核。',
    result.possibleCauses?.length ? `优先排查：${result.possibleCauses.join('、')}` : '',
    result.checkItems?.length ? result.checkItems.map((item, index) => `${index + 1}. ${item}`).join('\n') : '',
    result.nextAction ? `下一步：${result.nextAction}` : '',
    references === '未匹配到明确知识来源' ? '' : '引用已放在下方“引用知识库”。'
  ].join('\n')
}

function openReference(url: string) {
  window.location.href = url
}

function feedbackFor(messageIdValue: string) {
  return aiFeedbackRecords.value.find((item) => item.messageId === messageIdValue)
}

function saveAiFeedback(record: AiMessageFeedback) {
  aiFeedbackRecords.value = aiFeedbackRecords.value.filter((item) => item.messageId !== record.messageId)
  aiFeedbackRecords.value.push(record)
  persistAiFeedbackRecords()
}

async function copyAiReply(msg: ChatUiMessage) {
  await navigator.clipboard.writeText(msg.content)
  ElMessage.success('已复制到剪贴板')
}

async function regenerateAiReply(msg: ChatUiMessage) {
  const question = lastUserQuestion.value || chatInput.value || faultInfo.faultPhenomenon || '请根据当前设备生成检修建议'
  regeneratingId.value = msg.id
  try {
    msg.content = ''
    msg.streaming = true
    msg.referencesOpen = false
    await streamAssistantReply(msg, buildMockAssistantReply(question), question)
    if (!msg.content.includes('[已停止生成]')) {
      ElMessage.success('已重新生成回复')
    }
  } finally {
    regeneratingId.value = ''
  }
}

function markHelpful(msg: ChatUiMessage) {
  saveAiFeedback({
    messageId: msg.id,
    type: 'helpful',
    createdAt: new Date().toISOString()
  })
  ElMessage.success('感谢反馈，已记录')
}

function openNegativeFeedback(msg: ChatUiMessage) {
  feedbackTarget.value = msg
  negativeReasons.value = feedbackFor(msg.id)?.reasons || []
  negativeOtherReason.value = feedbackFor(msg.id)?.otherReason || ''
  feedbackDialogOpen.value = true
}

function submitNegativeFeedback() {
  if (!feedbackTarget.value) return
  if (!negativeReasons.value.length) {
    ElMessage.warning('请至少选择一个问题原因')
    return
  }
  saveAiFeedback({
    messageId: feedbackTarget.value.id,
    type: 'not_helpful',
    reasons: [...negativeReasons.value],
    otherReason: negativeOtherReason.value,
    createdAt: new Date().toISOString()
  })
  feedbackDialogOpen.value = false
  ElMessage.success('反馈已提交，将用于优化后续回答')
}

function buildChatContext(question: string) {
  const context = [
    faultInfo.deviceName ? `设备名称：${faultInfo.deviceName}` : '',
    faultInfo.deviceModel ? `设备型号：${faultInfo.deviceModel}` : '',
    selectedDevice.value ? `设备状态：${selectedDevice.value.status}，所属区域：${selectedDevice.value.area}` : '',
    chatFiles.value.length ? `附件：${chatFiles.value.map((file) => file.name).join('、')}` : '',
    question ? `故障问题：${question}` : ''
  ].filter(Boolean).join('；')
  return context || question
}

function toggleReferences(msg: ChatUiMessage) {
  msg.referencesOpen = !msg.referencesOpen
}

function clearChat() {
  stopChat(false)
  chatConversationId.value = undefined
  localStorage.removeItem(chatConversationStorageKey)
  localStorage.removeItem(chatMessagesStorageKey)
  chatting.value = false
  chatMessages.value = [
    makeMessage('system', '对话已清空。请选择设备或引用当前工单后继续提问。')
  ]
}

function quoteCurrentOrder() {
  const order = currentWorkOrder.value
  const device = deviceOptions.value.find((item) => item.name === order.deviceName)
  if (device) {
    faultInfo.deviceName = device.name
    faultInfo.deviceModel = device.model
  }
  faultInfo.faultPhenomenon = order.description
  chatInput.value = `请根据当前工单：${order.deviceName || '当前设备'}运行时出现${order.symptoms.join('、') || order.description}，帮我分析可能原因并给出检修处理步骤。`
  ElMessage.success('已引用当前工单，可直接发送')
}

function buildMockAssistantReply(question: string) {
  const device = selectedDevice.value
  const deviceName = device?.name || faultInfo.deviceName || currentWorkOrder.value.deviceName || '当前设备'
  const model = device?.model || faultInfo.deviceModel || '未选择型号'
  const risk = device?.risk || (question.includes('温度') || question.includes('异常') ? '高' : '中')
  return [
    `先停机、断电、挂牌并确认压力释放；${risk === '高' ? '温升或异响明显时不要继续带负荷运行。' : '确认无法误启动后再检查。'}`,
    `1. 复核现象：记录${deviceName}振动值、温度、噪声位置和报警时间。`,
    `2. 检查机械固定：确认地脚螺栓、联轴器对中和轴承间隙。`,
    '3. 检查润滑：看油位、油质、油路和过滤器，发现变质或堵塞先处理。',
    '4. 检查冷却：清理冷却器、风道和滤网，确认风扇运行。',
    '5. 处理后低负载试运行，复测温度、振动和报警状态。',
    `工单记录：设备型号 ${model}、检测值、处理动作、替换材料、照片和复测结果。`
  ].join('\n')
}

async function streamAssistantReply(msg: ChatUiMessage, fullText: string, prompt = fullText) {
  if (streamTimer) window.clearInterval(streamTimer)
  streamTimer = undefined
  chatAbortController?.abort()
  const controller = new AbortController()
  chatAbortController = controller
  activeAssistantMessage = msg
  msg.content = ''
  msg.streaming = true
  msg.references = []
  msg.imageEvidences = []
  msg.referencesOpen = false
  try {
    const result = await api.streamChat(
      {
        message: prompt,
        conversationId: chatConversationId.value
      },
      {
        signal: controller.signal,
        onSession: (session) => {
          chatConversationId.value = session.conversationId
          localStorage.setItem(chatConversationStorageKey, session.conversationId)
          msg.references = toKnowledgeReferences(session.references, session.images)
          msg.imageEvidences = session.images || []
        },
        onDelta: (content) => {
          msg.content += content
        },
        onDone: (event) => {
          chatConversationId.value = event.conversationId || chatConversationId.value
          if (chatConversationId.value) localStorage.setItem(chatConversationStorageKey, chatConversationId.value)
          msg.references = toKnowledgeReferences(event.references, event.images)
          msg.imageEvidences = event.images || []
          if (!msg.content && event.answer) {
            msg.content = event.answer
          }
        }
      }
    )
    chatConversationId.value = result.conversationId || chatConversationId.value
    if (chatConversationId.value) localStorage.setItem(chatConversationStorageKey, chatConversationId.value)
    msg.references = toKnowledgeReferences(result.references, result.images)
    msg.imageEvidences = result.images || []
    if (!msg.content) {
      msg.content = buildAssistantReply(result)
    }
  } catch (error) {
    if (isAbortError(error)) {
      markAssistantStopped(msg)
      return
    }
    msg.content = error instanceof Error ? error.message : 'Chat stream failed'
    throw error
  } finally {
    msg.streaming = false
    if (activeAssistantMessage?.id === msg.id) activeAssistantMessage = undefined
    if (chatAbortController === controller) chatAbortController = undefined
  }
}

function handleChatFileChange(event: Event) {
  const files = Array.from((event.target as HTMLInputElement).files || [])
  chatFiles.value = [...chatFiles.value, ...files]
}

function removeChatFile(index: number) {
  chatFiles.value = chatFiles.value.filter((_, fileIndex) => fileIndex !== index)
  if (chatFileInput.value) chatFileInput.value.value = ''
}

function setActive(page: UserPage) {
  active.value = page
  mobileMenuOpen.value = false
  if (page.startsWith('knowledge')) knowledgeOpen.value = true
}

function stopChat(showMessage = true) {
  if (!chatting.value && !chatAbortController && !activeAssistantMessage?.streaming) return
  if (streamTimer) window.clearInterval(streamTimer)
  streamTimer = undefined
  chatAbortController?.abort()
  chatAbortController = undefined
  if (activeAssistantMessage?.streaming) {
    activeAssistantMessage.streaming = false
    markAssistantStopped(activeAssistantMessage)
  }
  activeAssistantMessage = undefined
  chatting.value = false
  if (showMessage) ElMessage.info('已停止生成')
}

function isAbortError(error: unknown) {
  return error instanceof DOMException && error.name === 'AbortError'
}

function markAssistantStopped(msg: ChatUiMessage) {
  const content = msg.content.trim()
  if (content === '已停止生成。' || content.endsWith('[已停止生成]')) return
  msg.content = content ? `${content}\n\n[已停止生成]` : '已停止生成。'
}

function handlePrimaryNavSelect(item: GooeyNavItem) {
  if (item.id === 'knowledge') {
    knowledgeOpen.value = true
    if (!active.value.startsWith('knowledge')) setActive('knowledgeOverview')
    return
  }
  setActive(item.id as UserPage)
}

function statusType(value: WorkOrderStatus) {
  return value === '已关闭' ? 'success' : value === '待确认' ? 'warning' : 'primary'
}

function riskType(value: GuideStep['risk']) {
  return value === '高' ? 'danger' : value === '中' ? 'warning' : 'success'
}

function resultsByCategory(category: NonNullable<SearchResult['category']>) {
  return searchResults.value.filter((item) => item.category === category)
}

async function createManualOrder() {
  creating.value = true
  try {
    const data: CreateWorkOrderRequest = {
      deviceName: manualOrder.deviceName,
      problemDesc: `${manualOrder.deviceModel}：${manualOrder.problemDesc}`,
      contact: manualOrder.contact,
      contactPhone: manualOrder.contactPhone,
      priority: manualOrder.priority,
      source: '人工创建'
    }
    const created = await api.createWorkOrder(data)
    ElMessage.success('工单已提交，可在我的工单中查看。')
    await loadOrders()
    detail.value = created
    setActive('orders')
  } finally {
    creating.value = false
  }
}

async function sendChat() {
  if (chatting.value) return
  if (!chatInput.value.trim() && !chatFiles.value.length) {
    ElMessage.warning('请输入问题或先选择附件')
    return
  }
  const question = chatInput.value.trim()
  const fileText = chatFiles.value.length ? `已上传附件：${chatFiles.value.map((file) => file.name).join('、')}` : ''
  faultInfo.faultPhenomenon = question || fileText
  lastUserQuestion.value = question || fileText
  const message = buildChatContext(question || fileText)
  chatMessages.value.push(makeMessage('worker', message))
  chatInput.value = ''
  chatting.value = true
  try {
    const assistantMessage = makeMessage('assistant', '')
    assistantMessage.streaming = true
    assistantMessage.references = []
    assistantMessage.referencesOpen = false
    chatMessages.value.push(assistantMessage)
    await streamAssistantReply(assistantMessage, buildMockAssistantReply(message), message)
  } catch (error) {
    if (isAbortError(error)) return
    ElMessage.error(error instanceof Error ? error.message : 'AI 对话请求失败')
  } finally {
    chatting.value = false
  }
}

async function generateGuide(source: 'chat' | 'manual' | 'search') {
  const basis = source === 'search'
    ? searchForm.text
    : [
      faultInfo.faultPhenomenon || chatInput.value,
      chatFiles.value.length ? `附件：${chatFiles.value.map((file) => file.name).join('、')}` : ''
    ].filter(Boolean).join('；') || [faultInfo.deviceName, faultInfo.deviceModel].filter(Boolean).join(' ')
  guideSteps.value = await api.generateGuideFromSearch({
    basis,
    deviceName: faultInfo.deviceName,
    deviceModel: faultInfo.deviceModel
  })
  chatMessages.value.push(makeMessage('system', '已生成步骤化作业指引。请从步骤 1 开始，完成当前步骤后才能继续下一步。'))
}

function confirmGuideStep(index: number) {
  const step = guideSteps.value[index]
  if (!step || step.status !== 'current') return
  step.status = 'done'
  const next = guideSteps.value[index + 1]
  if (next) {
    next.status = 'current'
    chatMessages.value.push(makeMessage('system', `已记录：步骤 ${step.index} ${step.title}已完成。请继续执行步骤 ${next.index}：${next.title}。`))
  } else {
    chatMessages.value.push(makeMessage('system', '本次故障处理流程已完成，可以生成处理总结并智能提交工单。'))
  }
}

async function generateSummary() {
  const payload: SmartWorkOrderRequest = {
    deviceName: faultInfo.deviceName || '未选择设备',
    deviceModel: faultInfo.deviceModel || '未选择型号',
    faultPhenomenon: faultInfo.faultPhenomenon || chatInput.value || '现场故障描述待补充',
    aiJudgement: '疑似散热异常叠加风扇或轴承问题，需结合现场复核确认。',
    knowledgeSources: ['DX-2025 控制柜维护手册 4.2', 'E03 报警处理经验汇总', '标准作业流程：二级检修'],
    completedSteps: guideSteps.value,
    finalResult: '已按步骤完成排查，建议等待现场复核确认后关闭。',
    riskReminder: '高温和带电环境存在风险，必须确认停机断电和挂牌上锁。',
    maintenanceAdvice: '后续巡检重点关注散热风扇、滤网、轴承润滑与温度传感器。',
    handler: auth.username || '当前用户',
    contactPhone: '待补充'
  }
  summaryPreview.value = await api.generateWorkOrderSummary(payload)
  summaryDialogOpen.value = true
}

async function submitSmartOrder() {
  if (!summaryPreview.value) return
  submittingSmartOrder.value = true
  try {
    const created = await api.submitSmartWorkOrder(summaryPreview.value)
    ElMessage.success('工单已提交，可在我的工单中查看。')
    summaryDialogOpen.value = false
    await loadOrders()
    detail.value = created
    setActive('orders')
  } finally {
    submittingSmartOrder.value = false
  }
}

function saveChatAsExperience() {
  experienceForm.title = `${faultInfo.deviceModel || faultInfo.deviceName || '现场设备'} 故障处理经验`
  experienceForm.deviceName = faultInfo.deviceName || '未选择设备'
  experienceForm.deviceModel = faultInfo.deviceModel || ''
  experienceForm.faultPhenomenon = faultInfo.faultPhenomenon || chatInput.value
  experienceForm.process = guideSteps.value.filter((step) => step.status === 'done').map((step) => `${step.index}. ${step.title}：${step.content}`).join('\n')
  experienceForm.summary = summaryPreview.value?.finalResult || '已按作业指引完成处理，建议纳入知识库供后续参考。'
  experienceForm.aiOriginal = chatMessages.value.filter((msg) => msg.role === 'assistant').map((msg) => msg.content).join('\n\n')
  experienceForm.manualCorrection = '现场人员确认后补充实际原因和处理结论。'
  setActive('experience')
}

async function runKnowledgeSearch() {
  searchLoading.value = true
  try {
    searchResults.value = await api.searchKnowledge({ ...searchForm })
  } finally {
    searchLoading.value = false
  }
}

function handleSearchImage(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  searchForm.imageName = file?.name || ''
}

function viewSearchDetail(item: SearchResult) {
  ElMessageBox.alert(`${item.desc}\n\n来源：${item.source}\n匹配度：${Math.round((item.score || 0) * 100)}%`, item.title)
}

async function citeResultToChat(item: SearchResult) {
  setActive('chat')
  chatMessages.value.push(makeMessage('system', `已引用检索结果：${item.title}。来源：${item.source}。`))
  chatMessages.value.push(makeMessage('assistant', [
    `已引用“${item.title}”。`,
    item.desc,
    '1. 先核对设备型号、故障现象和现场照片。',
    '2. 再打开下方引用资料查看原文。',
    '3. 需要作业步骤时，点击生成作业指引后按步骤确认。'
  ].join('\n')))
  faultInfo.faultPhenomenon = searchForm.text || item.desc
  await generateGuide('search')
}

async function generateGuideFromResult(item: SearchResult) {
  setActive('chat')
  faultInfo.faultPhenomenon = searchForm.text || item.desc
  faultInfo.deviceModel = searchForm.model || faultInfo.deviceModel
  guideSteps.value = await api.generateGuideFromSearch({ basis: item.title, deviceName: faultInfo.deviceName, deviceModel: faultInfo.deviceModel })
  chatMessages.value.push(makeMessage('system', `已根据检索结果“${item.title}”生成作业指引。请从步骤 1 开始确认。`))
}

function linkResultToOrder(item: SearchResult) {
  manualOrder.deviceModel = searchForm.model || faultInfo.deviceModel
  manualOrder.deviceName = searchForm.model ? `${searchForm.model} 设备` : faultInfo.deviceName
  manualOrder.problemDesc = `${searchForm.text || item.desc}\n关联检索结果：${item.title}（${item.source}）`
  setActive('create')
}

async function loadOrders() {
  orders.value = await api.listMyWorkOrders({ status: status.value, keyword: keyword.value })
  if (!detail.value && orders.value[0]) detail.value = await api.getWorkOrderDetail(orders.value[0].id)
}

async function selectOrder(row: WorkOrderRow) {
  detail.value = await api.getWorkOrderDetail(row.id)
}

async function loadKnowledge() {
  knowledge.value = await api.getKnowledgeList()
}

async function loadDevices() {
  const rows = await api.getDevices()
  deviceOptions.value = rows.map((item) => ({
    id: item.id,
    name: item.name || item.code || item.model,
    model: item.model,
    status: item.status || '待确认',
    area: item.area || '未分配',
    risk: item.level === 'A' ? '中' : '低',
    models: [item.model].filter(Boolean)
  }))
}

async function submitExperience() {
  if (!experienceForm.title.trim() || !experienceForm.summary.trim()) {
    ElMessage.warning('请至少填写经验标题和经验总结')
    return
  }
  experienceSubmitting.value = true
  try {
    await api.submitExperience({ ...experienceForm })
    ElMessage.success('已提交管理员审核，审核通过后将进入 AI 知识库。')
  } finally {
    experienceSubmitting.value = false
  }
}

function logout() {
  localStorage.removeItem(userPageStorageKey)
  auth.logout()
  router.push('/user/login')
}

watch(active, (page) => {
  localStorage.setItem(userPageStorageKey, page)
})

watch(chatMessages, (rows) => {
  const persistable = rows
    .filter((item) => !item.streaming)
    .slice(-30)
    .map((item) => ({ ...item, referencesOpen: false }))
  localStorage.setItem(chatMessagesStorageKey, JSON.stringify(persistable))
}, { deep: true })

function restoreChatMessages() {
  try {
    const rows = JSON.parse(localStorage.getItem(chatMessagesStorageKey) || '[]') as ChatUiMessage[]
    if (Array.isArray(rows) && rows.length) {
      chatMessages.value = rows.map((item) => ({ ...item, streaming: false, referencesOpen: false }))
      messageId = Math.max(...chatMessages.value.map((item) => Number(String(item.id).replace(/\D/g, '')) || 0), 0) + 1
    }
  } catch {
    localStorage.removeItem(chatMessagesStorageKey)
  }
}

onBeforeUnmount(() => {
  stopChat(false)
})

onMounted(async () => {
  restoreChatMessages()
  try {
    const dashboard = await api.getDashboard()
    stats.value = dashboard.stats
  } catch (error) {
    ElMessage.warning('首页概览加载失败，已进入系统，可继续使用其他功能')
  }
  await Promise.allSettled([loadOrders(), loadKnowledge(), loadDevices()])
})
</script>

<style scoped>
.site-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 260px 1fr;
  background: var(--soe-canvas);
  color: var(--soe-ink);
}

.site-sidebar {
  padding: 18px;
  border-right: 1px solid var(--soe-line);
  background: var(--soe-sidebar);
}

.site-brand {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 24px;
}

.site-brand span {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--soe-accent);
  color: var(--soe-accent-text);
  font-weight: 900;
}

.site-brand small {
  display: block;
  margin-top: 4px;
  color: var(--soe-ink-muted);
}

.side-nav {
  display: grid;
  gap: 8px;
}

.sub-nav button {
  min-height: 42px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: transparent;
  color: var(--soe-ink-muted);
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 12px;
}

.sub-nav button.active,
.sub-nav button:hover {
  color: var(--soe-ink);
  background: rgba(69, 220, 180, 0.1);
  border-color: rgba(69, 220, 180, 0.4);
}

.sub-nav {
  display: grid;
  gap: 6px;
  padding: 6px 0 6px 18px;
}

.sub-nav button {
  min-height: 36px;
  font-size: 13px;
}

.site-main {
  min-width: 0;
}

.site-topbar {
  min-height: 76px;
  padding: 16px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--soe-line);
  background: var(--soe-topbar);
  backdrop-filter: blur(14px);
  position: sticky;
  top: 0;
  z-index: 5;
}

.site-topbar h1 {
  margin: 4px 0 0;
  font-size: 24px;
}

.mobile-menu {
  display: none;
  width: 40px;
  height: 40px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-muted-fill);
  color: var(--soe-ink);
}

.top-actions,
.composer-actions,
.composer-actions > div,
.filters,
.panel-head,
.form-actions,
.result-actions,
.step-actions,
.completion-box div {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.page-grid,
.chat-workbench,
.orders-grid {
  padding: 22px;
}

.single {
  display: grid;
  grid-template-columns: 1fr;
}

.chat-workbench {
  display: grid;
  grid-template-columns: minmax(340px, 0.82fr) minmax(560px, 1.18fr);
  gap: 16px;
  align-items: stretch;
}

.orders-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(360px, 0.8fr);
  gap: 14px;
}

.panel {
  padding: 16px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-panel);
  box-shadow: var(--soe-ring);
}

.panel-head {
  justify-content: space-between;
  margin-bottom: 14px;
}

.panel-head p {
  margin: 6px 0 0;
  color: var(--soe-ink-muted);
  line-height: 1.5;
}

.panel h2,
.panel h3 {
  margin: 4px 0 0;
}

.workbench-context {
  min-height: calc(100vh - 120px);
  display: grid;
  align-content: start;
  gap: 14px;
}

.context-card {
  overflow: hidden;
}

.chat-panel {
  min-height: calc(100vh - 120px);
  display: flex;
  flex-direction: column;
}

.chat-head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.intro {
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.form-grid,
.summary-preview {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.form-stack {
  display: grid;
  gap: 10px;
}

label {
  display: grid;
  gap: 6px;
  color: var(--soe-ink-muted);
  font-weight: 800;
}

input,
textarea,
select {
  width: 100%;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-field);
  color: var(--soe-ink);
  padding: 10px;
}

.span-2 {
  grid-column: 1 / -1;
}

.newbie-steps,
.metric-grid,
.overview-grid,
.info-grid {
  display: grid;
  gap: 10px;
}

.newbie-steps,
.metric-grid {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-bottom: 14px;
}

.metric-grid {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.metric-grid.compact {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin-bottom: 12px;
}

.metric-grid.compact article {
  min-height: 92px;
}

.metric-grid.compact strong {
  font-size: 22px;
}

.overview-grid,
.info-grid {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.newbie-steps article,
.metric-grid article,
.knowledge-list article,
.search-result,
.guide-step,
.info-grid div,
.completion-box {
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-muted-fill);
}

.newbie-steps span,
.metric-grid span,
.knowledge-list span,
.info-grid span,
.search-result span,
.search-result em,
.guide-step em,
.detail-section p {
  color: var(--soe-ink-muted);
  line-height: 1.7;
  font-style: normal;
}

.metric-grid strong {
  display: block;
  margin-top: 8px;
  font-size: 28px;
}

.order-summary,
.context-list {
  display: grid;
  gap: 10px;
}

.order-summary > span {
  color: var(--soe-ink-soft);
  font-size: 12px;
  font-weight: 800;
}

.order-summary p {
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.context-list article {
  padding: 10px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-muted-fill);
  cursor: pointer;
  transition: border-color 0.16s ease, background 0.16s ease;
}

.context-list article:hover {
  border-color: rgba(69, 220, 180, 0.48);
  background: rgba(69, 220, 180, 0.08);
}

.context-list span {
  display: block;
  margin-top: 6px;
  color: var(--soe-ink-muted);
  font-size: 12px;
}

.device-context-bar {
  display: grid;
  grid-template-columns: minmax(220px, 280px) 1fr;
  align-items: center;
  gap: 12px;
  padding: 10px;
  margin-bottom: 12px;
  border: 1px solid rgba(69, 220, 180, 0.24);
  border-radius: 8px;
  background: var(--soe-muted-fill);
}

.device-context-bar :deep(.el-select__wrapper) {
  min-height: 38px;
  background: var(--soe-field);
  box-shadow: 0 0 0 1px rgba(148, 163, 184, 0.2);
}

.device-meta {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.device-meta span {
  min-height: 30px;
  display: inline-flex;
  align-items: center;
  padding: 0 10px;
  border: 1px solid var(--soe-line);
  border-radius: 999px;
  background: var(--soe-panel);
  color: var(--soe-ink-muted);
  font-size: 12px;
  font-weight: 800;
}

.chat-list {
  flex: 1;
  min-height: 380px;
  max-height: none;
  padding: 8px 4px 18px;
  overflow-y: auto;
  display: grid;
  align-content: start;
  gap: 12px;
}

.chat-bubble {
  max-width: 86%;
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: var(--soe-muted-fill);
}

.chat-bubble.worker {
  justify-self: end;
  background: rgba(69, 220, 180, 0.08);
}

.chat-bubble.assistant {
  justify-self: start;
  border-color: rgba(69, 220, 180, 0.28);
}

.chat-bubble.system {
  justify-self: center;
  max-width: 96%;
  background: rgba(91, 140, 255, 0.08);
}

.chat-bubble p {
  white-space: pre-line;
  color: var(--soe-ink-muted);
  line-height: 1.7;
  margin: 10px 0;
}

.chat-bubble span {
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.assistant-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.assistant-fields {
  display: grid;
  gap: 8px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--soe-line);
}

.assistant-fields div {
  display: grid;
  grid-template-columns: 92px minmax(0, 1fr);
  gap: 10px;
}

.assistant-fields span {
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.assistant-fields strong {
  color: var(--soe-ink-muted);
  font-weight: 700;
  line-height: 1.6;
  white-space: pre-line;
}

.typing-state {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  color: var(--soe-accent);
  font-size: 12px;
  font-weight: 900;
}

.typing-cursor {
  animation: cursorBlink 0.8s steps(2, start) infinite;
}

@keyframes cursorBlink {
  50% {
    opacity: 0;
  }
}

.knowledge-reference-box {
  margin-top: 12px;
  border-top: 1px solid var(--soe-line);
  padding-top: 10px;
}

.knowledge-reference-box > button {
  width: 100%;
  min-height: 34px;
  border: 1px solid rgba(69, 220, 180, 0.24);
  border-radius: 8px;
  background: rgba(69, 220, 180, 0.08);
  color: var(--soe-ink);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 10px;
  font-weight: 900;
}

.knowledge-reference-box em {
  color: var(--soe-accent);
  font-style: normal;
  font-size: 12px;
}

.reference-list {
  display: grid;
  gap: 8px;
  margin-top: 10px;
  max-height: 320px;
  overflow-y: auto;
  padding-right: 4px;
}

.reference-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px;
  border: 1px solid rgba(191, 219, 254, 0.7);
  border-radius: 8px;
  background: var(--soe-panel);
  box-shadow: 0 8px 18px rgba(15, 23, 42, 0.04);
}

.reference-card > img {
  width: 80px;
  height: 64px;
  flex-shrink: 0;
  border: 1px solid var(--soe-line);
  border-radius: 6px;
  object-fit: contain;
  background: #fff;
}

.reference-card-body {
  min-width: 0;
  flex: 1;
}

.reference-card strong {
  display: block;
  overflow: hidden;
  color: var(--soe-ink);
  font-size: 13px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reference-card em {
  display: block;
  margin-top: 2px;
  color: var(--soe-ink-soft);
  font-size: 12px;
  font-style: normal;
}

.reference-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 5px;
  flex-wrap: wrap;
}

.reference-meta b,
.reference-meta span {
  min-height: 18px;
  padding: 1px 7px;
  border-radius: 999px;
  background: rgba(148, 163, 184, 0.08);
  color: var(--soe-ink-muted);
  font-size: 10px;
}

.reference-meta b.text {
  border: 1px solid rgba(59, 130, 246, 0.18);
  background: rgba(59, 130, 246, 0.08);
  color: #1d4ed8;
}

.reference-meta b.image {
  border: 1px solid rgba(245, 158, 11, 0.2);
  background: rgba(245, 158, 11, 0.1);
  color: #b45309;
}

.reference-list p {
  display: -webkit-box;
  margin: 6px 0 0;
  overflow: hidden;
  color: var(--soe-ink-muted);
  font-size: 12px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.reference-open {
  margin-top: 8px;
  min-height: 26px;
  padding: 3px 8px;
  border: 1px solid rgba(59, 130, 246, 0.18);
  border-radius: 6px;
  background: rgba(59, 130, 246, 0.08);
  color: #1d4ed8;
  cursor: pointer;
  font-size: 11px;
  font-weight: 800;
}

.reference-empty {
  padding: 10px;
  border: 1px dashed var(--soe-line);
  border-radius: 8px;
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.ai-feedback-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
}

.ai-feedback-actions :deep(.el-button) {
  border-color: rgba(148, 163, 184, 0.26);
  background: var(--soe-muted-fill);
  color: var(--soe-ink-muted);
}

.ai-feedback-actions :deep(.el-button:hover),
.ai-feedback-actions :deep(.el-button.selected) {
  border-color: rgba(69, 220, 180, 0.54);
  color: var(--soe-accent);
  background: rgba(69, 220, 180, 0.1);
}

.chat-composer {
  position: sticky;
  bottom: 0;
  width: min(900px, 100%);
  margin: auto auto 0;
  padding: 12px;
  border: 1px solid rgba(69, 220, 180, 0.26);
  border-radius: 14px;
  background: var(--soe-panel);
  box-shadow: var(--soe-shadow), inset 0 0 0 1px rgba(69, 220, 180, 0.04);
  z-index: 2;
}

.device-selector-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.device-selector-row :deep(.el-input__wrapper),
.device-selector-row :deep(.el-select__wrapper) {
  min-height: 34px;
  border-radius: 999px;
  background: var(--soe-field);
  box-shadow: 0 0 0 1px rgba(148, 163, 184, 0.2);
}

.device-selector-row :deep(.el-select__wrapper.is-focused),
.device-selector-row :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px rgba(69, 220, 180, 0.68);
}

.device-selector-row :deep(.el-select) {
  max-width: 250px;
  flex: 0 1 250px;
}

.chat-file-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.chat-file-chip {
  min-height: 30px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  max-width: 260px;
  padding: 0 8px 0 10px;
  border: 1px solid var(--soe-line);
  border-radius: 999px;
  background: var(--soe-muted-fill);
  color: var(--soe-ink-muted);
  font-size: 12px;
  font-weight: 800;
}

.chat-file-chip em {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-style: normal;
}

.chat-file-chip button {
  width: 20px;
  height: 20px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--soe-ink-soft);
  cursor: pointer;
  font-size: 16px;
  line-height: 1;
}

.chat-file-chip button:hover {
  color: var(--soe-danger);
  background: var(--soe-hover-fill);
}

.main-chat-input :deep(.el-textarea__inner) {
  min-height: 118px !important;
  border-color: rgba(148, 163, 184, 0.2);
  border-radius: 12px;
  background: var(--soe-field-strong);
  color: var(--soe-ink);
  font-size: 15px;
  line-height: 1.7;
  box-shadow: none;
}

.main-chat-input :deep(.el-textarea__inner:focus) {
  border-color: rgba(69, 220, 180, 0.72);
  box-shadow: 0 0 0 2px rgba(69, 220, 180, 0.12);
}

.composer-actions {
  justify-content: space-between;
  margin-top: 10px;
}

.hidden-file-input {
  display: none;
}

.composer-actions :deep(.el-button) {
  border-radius: 999px;
}

.composer-actions :deep(.el-button--primary) {
  background: var(--soe-accent);
  border-color: var(--soe-accent);
  color: var(--soe-accent-text);
  font-weight: 900;
}

.feedback-options {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 10px;
  margin-bottom: 14px;
}

.guide-list {
  display: grid;
  gap: 10px;
}

.guide-step {
  display: grid;
  grid-template-columns: 34px 1fr;
  gap: 12px;
  transition: opacity 0.16s ease, border-color 0.16s ease;
}

.guide-step.locked {
  opacity: 0.42;
}

.guide-step.current {
  border-color: rgba(69, 220, 180, 0.56);
  background: rgba(69, 220, 180, 0.08);
}

.guide-step.done {
  border-color: rgba(80, 211, 138, 0.38);
}

.step-index {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  background: var(--soe-accent);
  color: var(--soe-accent-text);
  font-weight: 900;
}

.step-title,
.search-result > div {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.completion-box {
  margin-top: 12px;
  display: grid;
  gap: 12px;
  border-color: rgba(69, 220, 180, 0.42);
}

.result-groups {
  margin-top: 16px;
  display: grid;
  gap: 16px;
}

.search-result {
  margin-top: 8px;
}

.search-result p {
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.tag-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin: 8px 0 18px;
}

.detail-section {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--soe-line);
}

@media (max-width: 1180px) {
  .site-shell,
  .chat-workbench,
  .orders-grid {
    grid-template-columns: 1fr;
  }

  .site-sidebar {
    display: none;
  }

  .site-sidebar.open {
    display: block;
  }

  .mobile-menu {
    display: grid;
    place-items: center;
  }
}

@media (max-width: 760px) {
  .site-topbar {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .top-actions {
    width: 100%;
  }

  .form-grid,
  .summary-preview,
  .newbie-steps,
  .metric-grid,
  .overview-grid,
  .info-grid,
  .feedback-options {
    grid-template-columns: 1fr;
  }

  .device-selector-row,
  .device-context-bar,
  .composer-actions,
  .composer-actions > div {
    align-items: stretch;
    flex-direction: column;
    grid-template-columns: 1fr;
  }

  .device-selector-row :deep(.el-select) {
    max-width: none;
  }

  .chat-bubble {
    max-width: 100%;
  }
}
</style>
