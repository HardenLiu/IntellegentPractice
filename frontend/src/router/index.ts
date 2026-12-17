import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册', public: true }
  },
  {
    path: '/',
    component: () => import('@/layout/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '学习首页' } },
      { path: 'learning-paths', name: 'learning-paths', component: () => import('@/views/LearningPathsView.vue'), meta: { title: '学习路线' } },
      { path: 'learning-paths/:id', name: 'learning-path-detail', component: () => import('@/views/LearningPathDetailView.vue'), meta: { title: '路线详情' } },
      { path: 'knowledge', name: 'knowledge', component: () => import('@/views/KnowledgeView.vue'), meta: { title: '知识库' } },
      { path: 'knowledge/:id', name: 'knowledge-detail', component: () => import('@/views/KnowledgeDetailView.vue'), meta: { title: '知识点' } },
      { path: 'labs/:envCode', name: 'lab', component: () => import('@/views/LinuxLabView.vue'), meta: { title: '运维实验室' } },
      { path: 'medical', name: 'medical', component: () => import('@/views/MedicalView.vue'), meta: { title: '智慧医疗知识中心' } },
      { path: 'fault-sim', name: 'fault-sim', component: () => import('@/views/FaultSimView.vue'), meta: { title: '故障模拟中心' } },
      { path: 'monitoring', name: 'monitoring', component: () => import('@/views/MonitoringView.vue'), meta: { title: '监控中心' } },
      { path: 'interview', name: 'interview', component: () => import('@/views/InterviewView.vue'), meta: { title: '面试题库' } },
      { path: 'assessment', name: 'assessment', component: () => import('@/views/AssessmentView.vue'), meta: { title: '学习评估' } },
      { path: 'tickets', name: 'tickets', component: () => import('@/views/TicketView.vue'), meta: { title: '运维工单' } },
      { path: 'logs', name: 'logs', component: () => import('@/views/LogView.vue'), meta: { title: '日志中心' } },
      { path: 'admin', name: 'admin', component: () => import('@/views/AdminView.vue'), meta: { title: '后台管理', adminOnly: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()
  document.title = `${to.meta.title ?? 'MedOps Lab'} · MedOps Lab`
  if (to.meta.public) {
    return true
  }
  if (!userStore.isLoggedIn()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.adminOnly) {
    if (!userStore.user) {
      try {
        await userStore.fetchMe()
      } catch {
        /* 忽略，交由后端鉴权 */
      }
    }
    if (userStore.user?.role !== 'ADMIN') {
      return { name: 'dashboard' }
    }
  }
  return true
})

export default router
