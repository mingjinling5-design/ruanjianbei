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
import type { Role } from '@/types'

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
        { path: 'dashboard', name: 'Dashboard', component: DashboardView, meta: { title: '工作台', kicker: 'Operations', roles: ['worker', 'auditor', 'admin'] } },
        { path: 'chat', name: 'Chat', component: ChatView, meta: { title: '检修咨询', kicker: 'Consultation', roles: ['worker', 'auditor'] } },
        { path: 'multimodal', name: 'Multimodal', component: MultimodalSearchView, meta: { title: '资料检索', kicker: 'Search', roles: ['worker', 'auditor', 'admin'] } },
        { path: 'workflow', name: 'Workflow', component: WorkflowView, meta: { title: '标准化作业指引', kicker: 'Workflow', roles: ['worker', 'auditor', 'admin'] } },
        { path: 'knowledge', name: 'Knowledge', component: KnowledgeView, meta: { title: '知识库管理', kicker: 'Knowledge', roles: ['auditor', 'admin'] } },
        { path: 'case-upload', name: 'CaseUpload', component: CaseUploadView, meta: { title: '检修案例上传', kicker: 'Case Upload', roles: ['worker', 'admin'] } },
        { path: 'audit', name: 'Audit', component: AuditView, meta: { title: '审核管理', kicker: 'Audit', roles: ['auditor', 'admin'] } },
        { path: 'feedback', name: 'Feedback', component: FeedbackView, meta: { title: '回答修正', kicker: 'Feedback', roles: ['worker', 'auditor'] } },
        { path: 'management', name: 'Management', component: ManagementView, meta: { title: '用户与设备管理', kicker: 'Management', roles: ['admin'] } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.path.startsWith('/app')) {
    const role = (localStorage.getItem('role') as Role) || 'admin'
    const roles = to.meta.roles as Role[] | undefined
    if (roles && !roles.includes(role)) {
      return '/app/dashboard'
    }
  }
})

export default router
