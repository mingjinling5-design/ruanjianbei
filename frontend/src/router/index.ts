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
import WorkOrdersView from '@/views/WorkOrdersView.vue'
import type { Role } from '@/types'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'Login', component: LoginView },
    { path: '/app', redirect: '/user/dashboard' },
    {
      path: '/user',
      component: AppLayout,
      meta: { portal: 'user' },
      children: [
        { path: '', redirect: '/user/dashboard' },
        { path: 'dashboard', name: 'UserDashboard', component: DashboardView, meta: { title: '维修工作台', kicker: 'Field Console', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'orders', name: 'UserOrders', component: WorkOrdersView, meta: { title: '我的工单', kicker: 'Work Orders', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'orders/:id', name: 'UserOrderDetail', component: WorkOrdersView, meta: { title: '查看工单', kicker: 'Order Detail', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'chat', name: 'UserChat', component: ChatView, meta: { title: '维修对话', kicker: 'Consultation', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'multimodal', name: 'UserMultimodal', component: MultimodalSearchView, meta: { title: '资料检索', kicker: 'Search', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'workflow', name: 'UserWorkflow', component: WorkflowView, meta: { title: '标准化作业指引', kicker: 'Workflow', roles: ['worker', 'auditor'], portal: 'user' } },
        { path: 'case-upload', name: 'UserCaseUpload', component: CaseUploadView, meta: { title: '检修案例上传', kicker: 'Case Upload', roles: ['worker'], portal: 'user' } },
        { path: 'feedback', name: 'UserFeedback', component: FeedbackView, meta: { title: '回答修正', kicker: 'Feedback', roles: ['worker', 'auditor'], portal: 'user' } }
      ]
    },
    {
      path: '/admin',
      component: AppLayout,
      meta: { portal: 'admin' },
      children: [
        { path: '', redirect: '/admin/dashboard' },
        { path: 'dashboard', name: 'AdminDashboard', component: DashboardView, meta: { title: '管理驾驶舱', kicker: 'Admin Console', roles: ['admin'], portal: 'admin' } },
        { path: 'orders', name: 'AdminOrders', component: WorkOrdersView, meta: { title: '工单监管', kicker: 'Work Orders', roles: ['admin'], portal: 'admin' } },
        { path: 'orders/:id', name: 'AdminOrderDetail', component: WorkOrdersView, meta: { title: '工单详情', kicker: 'Order Detail', roles: ['admin'], portal: 'admin' } },
        { path: 'knowledge', name: 'AdminKnowledge', component: KnowledgeView, meta: { title: '知识库管理', kicker: 'Knowledge', roles: ['admin'], portal: 'admin' } },
        { path: 'audit', name: 'AdminAudit', component: AuditView, meta: { title: '审核中心', kicker: 'Audit', roles: ['admin'], portal: 'admin' } },
        { path: 'management', name: 'AdminManagement', component: ManagementView, meta: { title: '用户与设备管理', kicker: 'Management', roles: ['admin'], portal: 'admin' } },
        { path: 'multimodal', name: 'AdminMultimodal', component: MultimodalSearchView, meta: { title: '资料检索', kicker: 'Search', roles: ['admin'], portal: 'admin' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.path.startsWith('/user') || to.path.startsWith('/admin')) {
    const role = (localStorage.getItem('role') as Role) || 'admin'
    const roles = to.meta.roles as Role[] | undefined
    if (roles && !roles.includes(role)) {
      return role === 'admin' ? '/admin/dashboard' : '/user/dashboard'
    }
  }
})

export default router
