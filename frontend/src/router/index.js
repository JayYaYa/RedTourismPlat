import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/userStore'
import { getAccessToken } from '@/api/request'

const routes = [
  {
    path: '/',
    component: () => import('@/layouts/H5Layout.vue'),
    children: [
      { path: '', redirect: '/sandbox' },
      { path: 'sandbox', name: 'Sandbox', component: () => import('@/views/h5/SandboxView.vue'), meta: { title: '时空沙盘' } },
      { path: 'relics', name: 'Relics', component: () => import('@/views/h5/RelicsView.vue'), meta: { title: '历史信物馆' } },
      { path: 'wrong-book', name: 'WrongBook', component: () => import('@/views/h5/WrongBookView.vue'), meta: { title: '推演复盘本', requiresAuth: true } },
      { path: 'leaderboard', name: 'Leaderboard', component: () => import('@/views/h5/LeaderboardView.vue'), meta: { title: '星火排行榜', requiresAuth: true } },
      { path: 'profile', name: 'Profile', component: () => import('@/views/h5/ProfileView.vue'), meta: { title: '个人档案' } },
      { path: 'login', name: 'Login', component: () => import('@/views/h5/LoginView.vue'), meta: { title: '身份认证', hideNav: true } }
    ]
  },
  {
    path: '/play/:scriptId',
    name: 'PlayStage',
    component: () => import('@/views/h5/PlayStageView.vue'),
    meta: { title: '沉浸推演' }
  },
  {
    path: '/admin/login',
    name: 'AdminLogin',
    component: () => import('@/views/admin/AdminLoginView.vue'),
    meta: { title: '后台登录' }
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAdmin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', name: 'AdminDashboard', component: () => import('@/views/admin/DashboardView.vue'), meta: { title: '运营看板' } },
      { path: 'chapters', name: 'AdminChapters', component: () => import('@/views/admin/ChaptersView.vue'), meta: { title: '历史时期' } },
      { path: 'scripts', name: 'AdminScripts', component: () => import('@/views/admin/ScriptsView.vue'), meta: { title: '剧本管理' } },
      { path: 'scripts/:scriptId/editor', name: 'AdminScriptEditor', component: () => import('@/views/admin/ScriptEditorView.vue'), meta: { title: '剧本编排' } },
      { path: 'relics', name: 'AdminRelics', component: () => import('@/views/admin/AdminRelicsView.vue'), meta: { title: '信物库' } },
      { path: 'media', name: 'AdminMedia', component: () => import('@/views/admin/AdminMediaView.vue'), meta: { title: '素材库' } },
      { path: 'audit-logs', name: 'AdminAuditLogs', component: () => import('@/views/admin/AuditLogsView.vue'), meta: { title: '审计日志' } }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/sandbox'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()
  document.title = to.meta?.title ? `${to.meta.title} · 星火沙盘` : '星火沙盘 · 时空推演'

  const isAdminRoute = to.path === '/admin/login' || to.matched.some((r) => r.meta?.requiresAdmin)
  if (isAdminRoute && !getAccessToken()) {
    if (to.path === '/admin/login') return true
    return { path: '/admin/login', query: { redirect: to.fullPath } }
  }

  if (!userStore.initialized) {
    await userStore.initIdentity()
  }

  if (to.matched.some((r) => r.meta?.requiresAdmin)) {
    if (!userStore.isAuthenticated || !userStore.isAdmin) {
      return { path: '/admin/login', query: { redirect: to.fullPath } }
    }
  }

  if (to.meta?.requiresAuth && !userStore.isAuthenticated) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  return true
})

export default router
