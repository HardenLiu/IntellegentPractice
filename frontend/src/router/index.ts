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
      { path: 'labs/linux', name: 'lab-linux', component: () => import('@/views/ComingSoonView.vue'), meta: { title: 'Linux 实验室', phase: 'Phase 2' } },
      { path: 'labs/network', name: 'lab-network', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '网络实验室', phase: 'Phase 3' } },
      { path: 'labs/database', name: 'lab-database', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '数据库实验室', phase: 'Phase 3' } },
      { path: 'labs/java', name: 'lab-java', component: () => import('@/views/ComingSoonView.vue'), meta: { title: 'Java 应用运维', phase: 'Phase 3' } },
      { path: 'labs/docker', name: 'lab-docker', component: () => import('@/views/ComingSoonView.vue'), meta: { title: 'Docker 实验室', phase: 'Phase 3' } },
      { path: 'medical', name: 'medical', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '智慧医疗知识中心', phase: 'Phase 4' } },
      { path: 'fault-sim', name: 'fault-sim', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '故障模拟中心', phase: 'Phase 5' } },
      { path: 'monitoring', name: 'monitoring', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '监控中心', phase: 'Phase 6' } },
      { path: 'interview', name: 'interview', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '面试题库', phase: 'Phase 6' } },
      { path: 'assessment', name: 'assessment', component: () => import('@/views/ComingSoonView.vue'), meta: { title: '学习评估', phase: 'Phase 6' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const userStore = useUserStore()
  document.title = `${to.meta.title ?? 'MedOps Lab'} · MedOps Lab`
  if (to.meta.public) {
    return true
  }
  if (!userStore.isLoggedIn()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
