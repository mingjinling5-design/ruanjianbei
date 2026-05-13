import { createRouter, createWebHashHistory } from 'vue-router'
import AppLayout from '@/layouts/AppLayout.vue'
import LoginView from '@/views/LoginView.vue'
import DashboardView from '@/views/DashboardView.vue'
import ChatView from '@/views/ChatView.vue'
import MultimodalSearchView from '@/views/MultimodalSearchView.vue'
import WorkflowView from '@/views/WorkflowView.vue'
import KnowledgeView from '@/views/KnowledgeView.vue'
import CaseUploadView from '@/views/CaseUploadView.vue'
import AuditView from '@/views/AuditView.vue'
import FeedbackView from '@/views/FeedbackView.vue'
import ManagementView from '@/views/ManagementView.vue'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'Login', component: LoginView },
    {
      path: '/app',
      component: AppLayout,
      children: [
        { path: '', redirect: '/app/dashboard' },
        { path: 'dashboard', name: 'Dashboard', component: DashboardView, meta: { title: '运行总览', kicker: 'Operations' } },
        { path: 'chat', name: 'Chat', component: ChatView, meta: { title: '智能检修助手', kicker: 'AI Assistant' } },
        { path: 'multimodal', name: 'Multimodal', component: MultimodalSearchView, meta: { title: '多模态检索', kicker: 'Search' } },
        { path: 'workflow', name: 'Workflow', component: WorkflowView, meta: { title: '标准化作业指引', kicker: 'Workflow' } },
        { path: 'knowledge', name: 'Knowledge', component: KnowledgeView, meta: { title: '知识库管理', kicker: 'Knowledge' } },
        { path: 'case-upload', name: 'CaseUpload', component: CaseUploadView, meta: { title: '检修案例上传', kicker: 'Case Upload' } },
        { path: 'audit', name: 'Audit', component: AuditView, meta: { title: '审核管理', kicker: 'Audit' } },
        { path: 'feedback', name: 'Feedback', component: FeedbackView, meta: { title: '模型反馈修正', kicker: 'Feedback' } },
        { path: 'management', name: 'Management', component: ManagementView, meta: { title: '用户与设备管理', kicker: 'Management' } }
      ]
    }
  ]
})

export default router
