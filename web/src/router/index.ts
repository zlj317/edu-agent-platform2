/**
 * 路由表与全局守卫：
 * - 登录页为公开路由，其余页面统一嵌套在 ConsoleLayout 下（控制台外壳 + 侧边导航）；
 * - 所有仪表盘子页面按需懒加载；
 * - 守卫负责未登录跳转、已登录访问登录页重定向、动态设置页面标题。
 */
import { createRouter, createWebHistory } from 'vue-router'
import { useSessionStore } from '@/stores/session'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      // meta.public 标记无需登录即可访问
      meta: { public: true, title: '登录' }
    },
    {
      path: '/',
      component: () => import('@/layouts/ConsoleLayout.vue'),
      redirect: '/dashboard',
      // 控制台子页面：meta.title 同时用于面包屑与浏览器标题
      children: [
        { path: 'dashboard', name: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '运营总览' } },
        { path: 'chat', name: 'chat', component: () => import('@/views/ChatView.vue'), meta: { title: '对话工作台' } },
        { path: 'learning', name: 'learning', component: () => import('@/views/LearningView.vue'), meta: { title: '学情诊断' } },
        { path: 'training', name: 'training', component: () => import('@/views/TrainingView.vue'), meta: { title: 'AI 实训陪练' } },
        { path: 'lesson', name: 'lesson', component: () => import('@/views/LessonView.vue'), meta: { title: '智能备课' } },
        { path: 'assessment', name: 'assessment', component: () => import('@/views/AssessmentView.vue'), meta: { title: '智能组卷' } },
        { path: 'path', name: 'path', component: () => import('@/views/LearningPathView.vue'), meta: { title: '学习路径' } },
        { path: 'agents', name: 'agents', component: () => import('@/views/AgentsView.vue'), meta: { title: 'Agent 管理' } },
        { path: 'prompts', name: 'prompts', component: () => import('@/views/PromptsView.vue'), meta: { title: 'Prompt 中心' } },
        { path: 'knowledge', name: 'knowledge', component: () => import('@/views/KnowledgeView.vue'), meta: { title: '知识库' } },
        { path: 'tools', name: 'tools', component: () => import('@/views/ToolsView.vue'), meta: { title: 'MCP 工具' } },
        { path: 'memory', name: 'memory', component: () => import('@/views/MemoryView.vue'), meta: { title: '记忆中心' } },
        { path: 'eval', name: 'eval', component: () => import('@/views/EvalView.vue'), meta: { title: '评测中心' } },
        { path: 'cost', name: 'cost', component: () => import('@/views/CostView.vue'), meta: { title: '成本与用量' } },
        { path: 'audit', name: 'audit', component: () => import('@/views/AuditView.vue'), meta: { title: '审计日志' } },
        { path: 'observability', name: 'observability', component: () => import('@/views/ObservabilityView.vue'), meta: { title: '可观测性' } },
        // 服务详情下钻：从深色拓扑节点面板或 API 列表进入
        { path: 'observability/services/:name', name: 'service-detail', component: () => import('@/views/ServiceDetailView.vue'), meta: { title: '服务详情' } },
        // API 列表：服务下的端点目录、指标排序与依赖入口
        { path: 'observability/services/:name/apis', name: 'service-apis', component: () => import('@/views/ApiListView.vue'), meta: { title: 'API 列表' } },
        // API 依赖拓扑：端点级调用关系（endpointId 走查询参数，避免 Base64 中的 / 破坏路由）
        { path: 'observability/api-dependency', name: 'api-dependency', component: () => import('@/views/ApiDependencyView.vue'), meta: { title: 'API 依赖拓扑' } },
        { path: 'settings', name: 'settings', component: () => import('@/views/SettingsView.vue'), meta: { title: '系统设置' } }
      ]
    },
    // 未匹配路径统一回落到总览页
    { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
  ]
})

// 全局前置守卫：登录态校验 + 登录页反向拦截 + 标题设置
router.beforeEach((to) => {
  const session = useSessionStore()
  // 访问非公开页面且未登录：跳登录页并记录原始地址，登录后可回跳
  if (!to.meta.public && !session.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 已登录仍访问登录页：直接重定向到总览
  if (to.name === 'login' && session.isLoggedIn) {
    return { name: 'dashboard' }
  }
  // 根据当前路由 meta.title 更新浏览器标签标题
  document.title = `${to.meta.title || '控制台'} · EduAgent`
  return true
})

export default router
