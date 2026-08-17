import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import type { Role } from '@/types'

const AuthSiteView = () => import('@/views/AuthSiteView.vue')
const AdminCompleteView = () => import('@/views/admin/AdminCompleteView.vue')
const AdminOperationsView = () => import('@/views/admin/AdminOperationsView.vue')
const AdminWorkDispatchView = () => import('@/views/admin/AdminWorkDispatchView.vue')
const AdminWorkOrderDetailView = () => import('@/views/admin/AdminWorkOrderDetailView.vue')
const AdminTeamsView = () => import('@/views/admin/AdminTeamsView.vue')
const AdminSafetyPermitsView = () => import('@/views/admin/AdminSafetyPermitsView.vue')
const AdminSparePartsView = () => import('@/views/admin/AdminSparePartsView.vue')
const AdminMaintenancePlansView = () => import('@/views/admin/AdminMaintenancePlansView.vue')
const UserHomeCompleteView = () => import('@/views/user/UserHomeCompleteView.vue')
const UserWorkbenchCompleteView = () => import('@/views/user/UserWorkbenchCompleteView.vue')
const UserTasksCompleteView = () => import('@/views/user/UserTasksCompleteView.vue')
const UserKnowledgeCompleteView = () => import('@/views/user/UserKnowledgeCompleteView.vue')
const UserKnowledgeOverviewView = () => import('@/views/knowledge-new/KnowledgeOverviewView.vue')
const KnowledgeSearchResultView = () => import('@/views/knowledge-new/KnowledgeSearchResultView.vue')
const UserDevicesCompleteView = () => import('@/views/user/UserDevicesCompleteView.vue')
const WorkOrderDetailCompleteView = () => import('@/views/user/WorkOrderDetailCompleteView.vue')
const DeviceDetailCompleteView = () => import('@/views/user/DeviceDetailCompleteView.vue')
const KnowledgeDetailCompleteView = () => import('@/views/user/KnowledgeDetailCompleteView.vue')
const KnowledgeCategoryCompleteView = () => import('@/views/user/KnowledgeCategoryCompleteView.vue')
const KnowledgeItemCreateCompleteView = () => import('@/views/user/KnowledgeItemCreateCompleteView.vue')
const KnowledgeLibraryCreateCompleteView = () => import('@/views/user/KnowledgeLibraryCreateCompleteView.vue')
const AttachmentDetailCompleteView = () => import('@/views/user/AttachmentDetailCompleteView.vue')
const UserAccountCenterView = () => import('@/views/user/UserAccountCenterView.vue')

const useMockAuth = import.meta.env.VITE_USE_MOCK === 'true'

const NotFoundView = {
  name: 'NotFoundView',
  render: () => h('section', { class: 'route-not-found' }, [
    h('h1', '404'),
    h('p', '入口不存在，请从 Vue 路由入口访问。')
  ])
}

function clearAuthSession() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
}

function isJwtExpired(token: string) {
  const parts = token.split('.')
  if (parts.length !== 3) return !useMockAuth
  try {
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/'))) as { exp?: number }
    return !payload.exp || Math.floor(Date.now() / 1000) >= Number(payload.exp) - 30
  } catch {
    return true
  }
}

function getAuthSession() {
  const token = localStorage.getItem('token')
  const role = localStorage.getItem('role') as Role | null
  if (!token || (role !== 'user' && role !== 'admin') || isJwtExpired(token)) {
    clearAuthSession()
    return null
  }
  return { token, role }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/user/login' },
    { path: '/user/login', name: 'UserLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'user' } },
    { path: '/user/register', name: 'UserRegister', component: AuthSiteView, meta: { mode: 'register', public: true, portal: 'user' } },
    { path: '/user/forgot', name: 'UserForgot', component: AuthSiteView, meta: { mode: 'forgot', public: true, portal: 'user' } },
    { path: '/user', redirect: '/user/home' },
    { path: '/user/home', name: 'UserHome', component: UserHomeCompleteView, meta: { role: 'user' } },
    { path: '/user/dashboard', redirect: '/user/home' },
    { path: '/user/workbench', name: 'UserWorkbench', component: UserWorkbenchCompleteView, meta: { role: 'user' } },
    { path: '/user/tasks', name: 'UserTasks', component: UserTasksCompleteView, meta: { role: 'user' } },
    { path: '/user/knowledge', name: 'UserKnowledge', component: UserKnowledgeOverviewView, meta: { role: 'user' } },
    { path: '/user/knowledge-search', name: 'KnowledgeSearchResult', component: KnowledgeSearchResultView, meta: { role: 'user' } },
    { path: '/user/devices', name: 'UserDevices', component: UserDevicesCompleteView, meta: { role: 'user' } },
    { path: '/user/workorder-detail', name: 'WorkOrderDetail', component: WorkOrderDetailCompleteView, meta: { role: 'user' } },
    { path: '/user/device-detail', name: 'DeviceDetail', component: DeviceDetailCompleteView, meta: { role: 'user' } },
    { path: '/user/knowledge-detail', name: 'KnowledgeDetail', component: KnowledgeDetailCompleteView, meta: { role: 'user' } },
    { path: '/user/knowledge-category', name: 'KnowledgeCategory', component: KnowledgeCategoryCompleteView, meta: { role: 'user' } },
    { path: '/user/knowledge-item-create', name: 'KnowledgeItemCreate', component: KnowledgeItemCreateCompleteView, meta: { role: 'user' } },
    { path: '/user/knowledge-library-create', name: 'KnowledgeLibraryCreate', component: KnowledgeLibraryCreateCompleteView, meta: { role: 'user' } },
    { path: '/user/attachment-detail', name: 'AttachmentDetail', component: AttachmentDetailCompleteView, meta: { role: 'user' } },
    { path: '/user/announcements', name: 'UserAnnouncements', component: UserAccountCenterView, meta: { role: 'user', userAccountView: 'announcements' } },
    { path: '/user/profile', name: 'UserProfile', component: UserAccountCenterView, meta: { role: 'user', userAccountView: 'profile' } },
    { path: '/user/settings', name: 'UserSettings', component: UserAccountCenterView, meta: { role: 'user', userAccountView: 'settings' } },
    { path: '/admin/login', name: 'AdminLogin', component: AuthSiteView, meta: { mode: 'login', public: true, portal: 'admin' } },
    { path: '/admin', redirect: '/admin/overview' },
    { path: '/admin/overview', name: 'AdminOverview', component: AdminCompleteView, meta: { role: 'admin', adminView: 'overview' } },
    { path: '/admin/audit', name: 'AdminAudit', component: AdminCompleteView, meta: { role: 'admin', adminView: 'audit' } },
    { path: '/admin/orders', name: 'AdminOrders', component: AdminCompleteView, meta: { role: 'admin', adminView: 'orders' } },
    { path: '/admin/knowledge', name: 'AdminKnowledge', component: AdminCompleteView, meta: { role: 'admin', adminView: 'knowledge' } },
    { path: '/admin/devices', name: 'AdminDevices', component: AdminCompleteView, meta: { role: 'admin', adminView: 'devices' } },
    { path: '/admin/users', name: 'AdminUsers', component: AdminCompleteView, meta: { role: 'admin', adminView: 'users' } },
    { path: '/admin/announcements', name: 'AdminAnnouncements', component: AdminCompleteView, meta: { role: 'admin', adminView: 'announcements' } },
    { path: '/admin/profile', name: 'AdminProfile', component: AdminCompleteView, meta: { role: 'admin', adminView: 'profile' } },
    { path: '/admin/settings', name: 'AdminSettings', component: AdminCompleteView, meta: { role: 'admin', adminView: 'settings' } },
    { path: '/admin/logs', name: 'AdminLogs', component: AdminCompleteView, meta: { role: 'admin', adminView: 'logs' } },
    { path: '/admin/operations', name: 'AdminOperations', component: AdminOperationsView, meta: { role: 'admin' } },
    { path: '/admin/orders/dispatch', name: 'AdminWorkDispatch', component: AdminWorkDispatchView, meta: { role: 'admin', adminView: 'orders', adminSubpage: '工单分派' } },
    { path: '/admin/orders/detail/:id', name: 'AdminWorkOrderDetail', component: AdminWorkOrderDetailView, meta: { role: 'admin', adminView: 'orders', adminSubpage: '查看工单' } },
    { path: '/admin/orders/edit/:id', name: 'AdminWorkOrderEdit', component: AdminWorkOrderDetailView, meta: { role: 'admin', adminView: 'orders', adminSubpage: '编辑工单' } },
    {
      path: '/admin/orders/:id',
      name: 'AdminWorkOrderLegacyDetail',
      redirect: to => ({
        name: String(to.query.mode || '') === 'edit' ? 'AdminWorkOrderEdit' : 'AdminWorkOrderDetail',
        params: { id: to.params.id },
        query: {}
      })
    },
    { path: '/admin/users/teams', name: 'AdminTeams', component: AdminTeamsView, meta: { role: 'admin' } },
    { path: '/admin/audit/permits', name: 'AdminSafetyPermits', component: AdminSafetyPermitsView, meta: { role: 'admin' } },
    { path: '/admin/spare-parts', name: 'AdminSpareParts', component: AdminSparePartsView, meta: { role: 'admin' } },
    { path: '/admin/devices/maintenance', name: 'AdminMaintenancePlans', component: AdminMaintenancePlansView, meta: { role: 'admin' } },
    { path: '/admin/index.html', redirect: '/admin/overview' },
    { path: '/not-found', name: 'NotFound', component: NotFoundView, meta: { public: true } },
    { path: '/:pathMatch(.*)*', redirect: '/not-found' }
  ]
})

router.beforeEach((to) => {
  const knowledgeId = Array.isArray(to.query.id) ? to.query.id[0] : to.query.id
  if (to.path === '/user/knowledge-detail' && /^KB-/i.test(String(knowledgeId || ''))) {
    return { path: '/user/knowledge', replace: true }
  }
  if (to.meta.public) return true
  const requiredRole = to.meta.role as Role | undefined
  const session = getAuthSession()
  if (!session) return requiredRole === 'admin' ? '/admin/login' : '/user/login'
  const isEmbeddedUserWorkOrder = to.path === '/user/workorder-detail'
    && String(to.query.embedded || '') === '1'
    && window.self !== window.top
    && (() => {
      try {
        return window.parent.location.pathname.startsWith('/user/')
      } catch {
        return false
      }
    })()
  // 工作台中的详情页是同一用户门户的嵌入页面。管理员权限本身也具备
  // 工单详情的后端访问权，不能因为 iframe 重新启动路由守卫而跳回管理总览。
  if (requiredRole && session.role !== requiredRole && !isEmbeddedUserWorkOrder) return session.role === 'admin' ? '/admin/overview' : '/user/home'
  return true
})

export default router
