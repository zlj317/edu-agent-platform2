<!--
  控制台布局外壳：
  提供左侧可折叠导航（按菜单分组渲染、支持移动端抽屉）、顶部工具栏（面包屑、全局搜索、
  租户切换、文档中心、通知、主题切换、用户菜单），以及页面内容区。
  另外包含两个全局浮层：⌘K 全局搜索面板与设计说明书抽屉。
-->
<template>
  <div class="console" :class="{ 'is-collapsed': collapsed, 'is-mobile-open': mobileOpen }">
    <!-- 左侧导航栏：品牌、环境标识、菜单分组、配额概览与折叠按钮 -->
    <aside class="sidebar">
      <!-- 品牌区：点击返回运营总览 -->
      <div class="brand" @click="router.push('/dashboard')">
        <div class="brand-mark">
          <span>EA</span>
          <i />
        </div>
        <div v-show="!collapsed" class="brand-text">
          <b>EduAgent</b>
          <small>Enterprise AI Platform</small>
        </div>
      </div>

      <!-- 环境标识：展示当前部署环境与版本号 -->
      <div v-show="!collapsed" class="env-chip">
        <span class="dot pulse" />
        <span>生产环境</span>
        <span class="env-ver">v1.0.0</span>
      </div>

      <!-- 菜单区：按 group 分组渲染，折叠时用 tooltip 显示标题 -->
      <nav class="nav">
        <template v-for="group in groupedMenus" :key="group.name">
          <div v-show="!collapsed" class="nav-group">{{ group.name }}</div>
          <el-tooltip
            v-for="item in group.items"
            :key="item.name"
            :content="item.title"
            placement="right"
            :disabled="!collapsed"
          >
            <router-link :to="item.path" class="nav-item" :class="{ active: route.path.startsWith(item.path) }">
              <el-icon class="nav-icon"><component :is="iconOf(item.icon)" /></el-icon>
              <span v-show="!collapsed" class="nav-label">{{ item.title }}</span>
              <span v-if="item.name === 'chat' && !collapsed" class="nav-badge">AI</span>
            </router-link>
          </el-tooltip>
        </template>
      </nav>

      <!-- 侧栏底部：Token 配额进度（示例数据）与折叠开关 -->
      <div class="sidebar-foot">
        <div v-show="!collapsed" class="quota-card">
          <div class="flex-between tiny">
            <span class="dim">本月 Token 配额</span>
            <span class="strong">62.8%</span>
          </div>
          <div class="quota-bar"><span /></div>
          <div class="tiny dim mt-8">31.4M / 50M · 预算剩余 ¥41,360</div>
        </div>
        <button class="collapse-btn" @click="toggleCollapse">
          <el-icon><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          <span v-show="!collapsed">收起导航</span>
        </button>
      </div>
    </aside>

    <!-- 移动端遮罩：点击关闭侧栏抽屉 -->
    <div class="sidebar-mask" @click="mobileOpen = false" />

    <!-- 右侧主区域：顶部工具栏 + 路由内容 -->
    <section class="main">
      <header class="topbar">
        <!-- 工具栏左侧：移动端菜单按钮、面包屑、全局搜索入口 -->
        <div class="topbar-left">
          <button class="icon-btn mobile-only" @click="mobileOpen = !mobileOpen">
            <el-icon><Menu /></el-icon>
          </button>
          <div class="crumb">
            <span class="dim">EduAgent</span>
            <span class="crumb-sep">/</span>
            <span class="strong">{{ route.meta.title || '控制台' }}</span>
          </div>
          <div class="top-search" @click="paletteOpen = true">
            <el-icon><Search /></el-icon>
            <span>搜索页面、Agent、工具…</span>
            <kbd>⌘ K</kbd>
          </div>
        </div>

        <!-- 工具栏右侧：租户切换、文档中心、通知、主题切换、用户菜单 -->
        <div class="topbar-right">
          <!-- 租户切换下拉（演示环境仅提示，不切换真实数据） -->
          <el-dropdown trigger="click" @command="switchTenant">
            <button class="tenant-btn">
              <span class="tenant-logo">{{ (session.user?.tenantShortName || '华').slice(0, 1) }}</span>
              <span class="tenant-name">{{ session.user?.tenantName || '华东师范大学' }}</span>
              <el-icon class="dim"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-for="t in tenants" :key="t" :command="t">{{ t }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <!-- 文档中心：打开设计说明书抽屉（⌘/Ctrl + 点击可在新窗口打开） -->
          <el-tooltip content="文档中心" placement="bottom">
            <button class="icon-btn" @click="openDocs">
              <el-icon><Reading /></el-icon>
            </button>
          </el-tooltip>

          <!-- 通知气泡：展示待处理告警，底部可跳转可观测性页面 -->
          <el-popover placement="bottom-end" :width="340" trigger="click">
            <template #reference>
              <button class="icon-btn has-dot">
                <el-icon><Bell /></el-icon>
              </button>
            </template>
            <div class="notify-head">
              <b>通知</b>
              <span class="pill amber">3 条待处理</span>
            </div>
            <div class="notify-list">
              <div v-for="n in notices" :key="n.title" class="notify-item">
                <span class="dot" :class="n.tone" />
                <div>
                  <div class="notify-title">{{ n.title }}</div>
                  <div class="notify-detail">{{ n.detail }}</div>
                  <div class="notify-time">{{ n.time }}</div>
                </div>
              </div>
            </div>
            <div class="notify-foot" @click="router.push('/observability')">查看全部告警 →</div>
          </el-popover>

          <!-- 深色 / 浅色主题切换 -->
          <el-tooltip :content="session.theme === 'dark' ? '切换浅色' : '切换深色'" placement="bottom">
            <button class="icon-btn" @click="session.toggleTheme">
              <el-icon><component :is="session.theme === 'dark' ? 'Sunny' : 'Moon'" /></el-icon>
            </button>
          </el-tooltip>

          <!-- 用户菜单：个人信息、系统设置、退出登录 -->
          <el-dropdown trigger="click" @command="onUserCommand">
            <div class="user-chip">
              <span class="avatar">{{ session.user?.avatar || 'U' }}</span>
              <div class="user-meta">
                <b>{{ session.user?.name || '用户' }}</b>
                <small>{{ session.user?.roleName }} · {{ session.user?.org?.split(' · ')[0] }}</small>
              </div>
              <el-icon class="dim"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon> 个人信息
                </el-dropdown-item>
                <el-dropdown-item command="settings">
                  <el-icon><Setting /></el-icon> 系统设置
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon> 退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <!-- 路由内容区：带淡入淡出切换动画 -->
      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </section>

    <!-- 全局搜索面板（⌘K / Ctrl+K 唤起）：按标题与描述过滤菜单 -->
    <el-dialog v-model="paletteOpen" width="620px" :show-close="false" class="palette-dialog" align-center>
      <div class="palette-input">
        <el-icon><Search /></el-icon>
        <input ref="paletteInput" v-model="paletteQuery" placeholder="搜索页面 / Agent / 工具 / 知识库…" @keyup.enter="gotoFirst" />
        <kbd>ESC</kbd>
      </div>
      <div class="palette-list">
        <div v-for="item in paletteResults" :key="item.path" class="palette-item" @click="goto(item.path)">
          <span class="icon-tile"><el-icon><component :is="iconOf(item.icon)" /></el-icon></span>
          <div>
            <div class="strong">{{ item.title }}</div>
            <div class="tiny dim">{{ item.desc }}</div>
          </div>
          <span class="palette-group">{{ item.group }}</span>
        </div>
        <div v-if="!paletteResults.length" class="empty">没有匹配的结果</div>
      </div>
    </el-dialog>

    <!-- 设计说明书抽屉：从 /docs/design-spec.md 拉取 Markdown 后渲染 -->
    <el-drawer v-model="docsOpen" :with-header="false" size="min(1120px, 95vw)" class="doc-drawer" destroy-on-close>
      <!-- 抽屉工具栏：标题、文件提示与操作按钮 -->
      <div class="doc-toolbar">
        <div class="doc-title">
          <span class="doc-badge"><el-icon><Reading /></el-icon></span>
          <div>
            <b>企业级 AI Agent 平台项目设计说明书</b>
            <small>docs/企业级AI-Agent平台项目设计说明书.md</small>
          </div>
        </div>
        <div class="doc-actions">
          <el-button size="small" plain @click="openDocsFile">新窗口打开</el-button>
          <el-button size="small" type="primary" plain @click="docsOpen = false">关闭</el-button>
        </div>
      </div>
      <!-- 文档元信息：章节数、字数、加载耗时与数据来源 -->
      <div class="doc-meta">
        <span v-if="docsContent">共 {{ docsStats.chapters }} 章 · 约 {{ docsStats.chars }} 字符</span>
        <span v-else-if="docsLoading">正在加载…</span>
        <span v-if="docsLoadedAt">加载于 {{ docsLoadedAt }}</span>
        <span class="doc-source">内容来自仓库 docs 目录，与项目文档保持同步</span>
      </div>
      <!-- 加载中骨架屏 -->
      <div v-if="docsLoading" class="doc-loading">
        <el-skeleton :rows="10" animated />
      </div>
      <!-- 加载失败：展示错误信息并提供重试 -->
      <div v-else-if="docsError" class="doc-error">
        <p>{{ docsError }}</p>
        <el-button size="small" @click="loadDocs">重新加载</el-button>
      </div>
      <!-- 加载成功：渲染 Markdown 正文 -->
      <div v-else class="doc-content">
        <MarkdownView :content="docsContent" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import MarkdownView from '@/components/MarkdownView.vue'

// 路由实例与当前路由：用于面包屑标题、菜单高亮与跳转
const route = useRoute()
const router = useRouter()
// 全局会话状态：用户信息、菜单、主题与登录态
const session = useSessionStore()

// 侧栏折叠状态，初始值取本地持久化（'1' 表示已折叠）
const collapsed = ref(localStorage.getItem('eduagent-collapsed') === '1')
// 移动端侧栏抽屉是否展开
const mobileOpen = ref(false)
// 全局搜索面板是否打开
const paletteOpen = ref(false)
// 搜索关键词（实时过滤菜单）
const paletteQuery = ref('')
// 搜索输入框引用，用于打开面板后自动聚焦
const paletteInput = ref<HTMLInputElement>()

// 租户下拉示例数据（演示环境）
const tenants = ['华东师范大学', '浙江机电职业技术学院', '星火教育集团', '苏州卫生职业技术学院']
// 通知气泡示例数据：title 标题、detail 描述、time 时间、tone 状态色
const notices = [
  { title: 'Azure OpenAI 供应商错误率升高', detail: '已熔断并切换至 Qwen2.5-72B，影响 36 次会话。', time: '12 分钟前', tone: 'warn' },
  { title: '星火教育租户配额接近上限', detail: '已使用 82.2% 日配额，建议提前扩容。', time: '46 分钟前', tone: 'warn' },
  { title: 'Prompt v13 灰度指标优于基线', detail: '引用覆盖率 +1.2pp，已满足全量发布门禁。', time: '2 小时前', tone: 'info' }
]

// 菜单图标映射：菜单 icon 键 -> Element Plus 图标组件名
const iconMap: Record<string, string> = {
  dashboard: 'DataBoard',
  chat: 'ChatDotRound',
  learning: 'DataAnalysis',
  training: 'VideoPlay',
  lesson: 'Memo',
  assessment: 'Tickets',
  path: 'Guide',
  agent: 'Cpu',
  prompt: 'EditPen',
  knowledge: 'Collection',
  tool: 'Connection',
  memory: 'Notebook',
  eval: 'TrendCharts',
  cost: 'Coin',
  audit: 'DocumentChecked',
  observability: 'Monitor',
  settings: 'Setting'
}
// 根据菜单 icon 键取图标组件名，未配置时回退为通用 Grid 图标
const iconOf = (key: string) => iconMap[key] || 'Grid'

// 按 group 字段把 session.menus 聚合为分组菜单；无菜单数据时回退到默认两项
const groupedMenus = computed(() => {
  const groups: Record<string, any[]> = {}
  session.menus.forEach((m: any) => {
    if (!groups[m.group]) groups[m.group] = []
    groups[m.group].push(m)
  })
  if (!Object.keys(groups).length) {
    return [
      {
        name: '工作台',
        items: [
          { name: 'dashboard', path: '/dashboard', title: '运营总览', icon: 'dashboard', group: '概览' },
          { name: 'chat', path: '/chat', title: '对话工作台', icon: 'chat', group: '工作台' }
        ]
      }
    ]
  }
  return Object.entries(groups).map(([name, items]) => ({ name, items }))
})

// 路由变化时自动收起移动端侧栏，避免跳转后遮挡内容
watch(
  () => route.path,
  () => {
    mobileOpen.value = false
  }
)

// 搜索候选池：在菜单项基础上补充各模块的功能描述，用于关键词匹配
const palettePool = computed(() =>
  session.menus.map((m: any) => ({
    ...m,
    desc: {
      dashboard: 'KPI、趋势、健康状态与实时告警',
      chat: '多轮对话、引用溯源、工具调用与轨迹回放',
      agents: 'Agent Profile、模型与知识配置、发布管理',
      prompts: '模板版本、灰度发布、Diff 与回滚',
      knowledge: '文档入库、混合检索、引用预览',
      tools: 'MCP Server、工具权限与 HITL 审批',
      memory: '三层记忆、冲突消解与隐私管理',
      eval: '数据集、离线评测、指标对比与门禁',
      cost: '四维用量归因、配额与出账',
      audit: '关键操作留痕与合规导出',
      observability: '服务拓扑、轨迹、SLO 与告警',
      settings: '租户、模型、配置与 API Key'
    }[m.name as string] || ''
  }))
)

// 搜索结果：按标题 / 描述做不区分大小写模糊匹配，最多展示 8 条
const paletteResults = computed(() => {
  const q = paletteQuery.value.trim().toLowerCase()
  return palettePool.value
    .filter((m: any) => !q || m.title.toLowerCase().includes(q) || m.desc.toLowerCase().includes(q))
    .slice(0, 8)
})

/** 关闭搜索面板并跳转到目标页面 */
function goto(path: string) {
  paletteOpen.value = false
  router.push(path)
}
/** 回车时跳转到搜索结果第一条 */
function gotoFirst() {
  if (paletteResults.value.length) goto(paletteResults.value[0].path)
}
/** 切换侧栏折叠状态并持久化到本地 */
function toggleCollapse() {
  collapsed.value = !collapsed.value
  localStorage.setItem('eduagent-collapsed', collapsed.value ? '1' : '0')
}
// 设计说明书抽屉状态与内容
const docsOpen = ref(false)
const docsLoading = ref(false)
const docsError = ref('')
const docsContent = ref('')
// 最近一次加载完成的时间与耗时描述
const docsLoadedAt = ref('')

// 文档统计：一级标题数（章节数）与千字为单位的总字数
const docsStats = computed(() => ({
  chapters: (docsContent.value.match(/^#\s/gm) || []).length,
  chars: Math.round(docsContent.value.length / 1000) + 'k'
}))

/**
 * 打开文档抽屉；按住 ⌘/Ctrl 点击则改为新窗口打开原文件。
 * 首次打开且无缓存内容时才发起请求。
 */
async function openDocs(event?: MouseEvent) {
  if (event?.metaKey || event?.ctrlKey) {
    openDocsFile()
    return
  }
  docsOpen.value = true
  if (!docsContent.value && !docsLoading.value) await loadDocs()
}

/** 拉取设计说明书 Markdown，记录耗时并处理空内容 / HTTP 错误 */
async function loadDocs() {
  docsLoading.value = true
  docsError.value = ''
  const started = performance.now()
  try {
    const response = await fetch('/docs/design-spec.md', { cache: 'no-cache' })
    if (!response.ok) throw new Error(`HTTP ${response.status}`)
    const text = await response.text()
    if (!text.trim()) throw new Error('文档内容为空')
    docsContent.value = text
    docsLoadedAt.value = `${new Date().toLocaleString('zh-CN', { hour12: false })} · ${Math.round(performance.now() - started)}ms`
  } catch (error: any) {
    docsError.value = `设计说明书加载失败：${error?.message || error}`
  } finally {
    docsLoading.value = false
  }
}

/** 在新标签页打开原始 Markdown 文件 */
function openDocsFile() {
  window.open('/docs/design-spec.md', '_blank', 'noopener')
}

/** 租户切换（演示环境仅给出提示） */
function switchTenant(name: string) {
  ElMessage.success(`已切换至 ${name}（演示环境数据隔离）`)
}
/** 用户菜单命令分发：退出登录 / 跳转设置 / 展示个人信息 */
async function onUserCommand(command: string) {
  if (command === 'logout') {
    await session.logout()
    router.push('/login')
  } else if (command === 'settings') {
    router.push('/settings')
  } else {
    ElMessage.info(`${session.user?.name} · ${session.user?.roleName} · ${session.user?.org}`)
  }
}

/** 全局快捷键：⌘/Ctrl + K 打开搜索面板（并聚焦输入框），ESC 关闭面板 */
function onKeydown(event: KeyboardEvent) {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    paletteOpen.value = true
    nextTick(() => paletteInput.value?.focus())
  }
  if (event.key === 'Escape') paletteOpen.value = false
}

// 挂载：应用主题、注册快捷键监听；每次都从后端刷新用户与菜单，
// 避免 localStorage 中的旧菜单缓存导致新增模块（如教学 5 个页面）在侧边栏不可见
onMounted(() => {
  session.applyTheme()
  window.addEventListener('keydown', onKeydown)
  session.refresh().catch(() => {})
})
// 卸载：移除快捷键监听，避免内存泄漏
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<style scoped>
/* 整体骨架：左侧固定侧栏 + 右侧自适应主区域 */
.console {
  display: flex;
  min-height: 100vh;
}
/* 侧栏：固定定位，宽度随折叠状态过渡 */
.sidebar {
  width: var(--sidebar-width);
  flex: none;
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 40;
  display: flex;
  flex-direction: column;
  padding: 20px 14px 16px;
  background: linear-gradient(180deg, #0c1424 0%, #0a111e 55%, #0b1523 100%);
  border-right: 1px solid rgba(148, 163, 184, 0.08);
  transition: width 0.25s cubic-bezier(0.22, 1, 0.36, 1), transform 0.25s ease;
  overflow: hidden;
}
/* 侧栏右上角品牌色光晕装饰（不响应鼠标事件） */
.sidebar::before {
  content: '';
  position: absolute;
  top: -80px;
  right: -60px;
  width: 220px;
  height: 220px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.22), transparent 65%);
  pointer-events: none;
}
/* 品牌区：图标方块 + 名称副标题，整块可点击返回首页 */
.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 2px 8px 18px;
  cursor: pointer;
}
/* 品牌图标：渐变底色 + 内描边形成立体感 */
.brand-mark {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #12a085, #0b6152 60%, #6d5ef8);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 14px;
  color: #fff;
  letter-spacing: -0.04em;
  position: relative;
  flex: none;
  box-shadow: 0 8px 22px rgba(18, 160, 133, 0.34);
}
.brand-mark i {
  position: absolute;
  inset: 2px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 9px;
}
.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}
.brand-text b {
  color: #f8fafc;
  font-size: 16px;
  letter-spacing: -0.02em;
}
.brand-text small {
  color: #64748b;
  font-size: 9.5px;
  letter-spacing: 0.07em;
  margin-top: 3px;
  text-transform: uppercase;
}
/* 环境标识胶囊：脉冲小圆点 + 版本号 */
.env-chip {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 8px 16px;
  padding: 7px 10px;
  border-radius: 9px;
  background: rgba(148, 163, 184, 0.07);
  border: 1px solid rgba(148, 163, 184, 0.1);
  color: #cbd5e1;
  font-size: 11.5px;
}
.env-ver {
  margin-left: auto;
  color: #64748b;
  font-family: var(--font-mono);
  font-size: 10px;
}
/* 菜单容器：占满剩余高度并独立滚动 */
.nav {
  flex: 1;
  overflow-y: auto;
  padding-right: 2px;
}
.nav::-webkit-scrollbar {
  width: 4px;
}
/* 菜单分组标题（小号大写字母，弱化视觉层级） */
.nav-group {
  padding: 14px 12px 7px;
  font-size: 10.5px;
  font-weight: 650;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: #4b5c72;
}
/* 菜单项：图标 + 文本，hover 与 active 两种状态 */
.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  height: 41px;
  padding: 0 12px;
  margin: 2px 0;
  border-radius: 10px;
  color: #94a3b8;
  font-size: 13px;
  font-weight: 500;
  transition: background 0.18s ease, color 0.18s ease;
}
.nav-item:hover {
  background: rgba(148, 163, 184, 0.08);
  color: #e2e8f0;
}
/* 选中态：品牌色渐变背景 + 左侧竖条标记 */
.nav-item.active {
  background: linear-gradient(90deg, rgba(18, 160, 133, 0.2), rgba(18, 160, 133, 0.06));
  color: #5eead4;
  box-shadow: inset 0 0 0 1px rgba(18, 160, 133, 0.18);
}
.nav-item.active::before {
  content: '';
  position: absolute;
  left: -14px;
  top: 10px;
  bottom: 10px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #2dd4bf;
}
.nav-icon {
  font-size: 16px;
  flex: none;
}
.nav-label {
  flex: 1;
  white-space: nowrap;
}
.nav-badge {
  font-size: 9px;
  font-weight: 700;
  padding: 1px 5px;
  border-radius: 5px;
  background: linear-gradient(135deg, #6d5ef8, #8b7cff);
  color: #fff;
  letter-spacing: 0.04em;
}
/* 侧栏底部区：配额卡片 + 折叠按钮 */
.sidebar-foot {
  padding: 12px 4px 0;
  border-top: 1px solid rgba(148, 163, 184, 0.09);
}
/* 配额卡片（示例数据，进度条宽度固定为 62.8%） */
.quota-card {
  padding: 11px 12px;
  border-radius: 11px;
  background: rgba(148, 163, 184, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.09);
  margin-bottom: 8px;
}
.quota-card .dim {
  color: #8194ab;
}
.quota-card .strong {
  color: #e2e8f0;
}
.quota-bar {
  height: 5px;
  background: rgba(148, 163, 184, 0.14);
  border-radius: 999px;
  margin-top: 8px;
  overflow: hidden;
}
.quota-bar span {
  display: block;
  height: 100%;
  width: 62.8%;
  border-radius: inherit;
  background: linear-gradient(90deg, #12a085, #2dd4bf);
}
/* 折叠按钮：整行可点，hover 提亮 */
.collapse-btn {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 36px;
  padding: 0 12px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #64748b;
  font-size: 12px;
  cursor: pointer;
}
.collapse-btn:hover {
  background: rgba(148, 163, 184, 0.08);
  color: #cbd5e1;
}
/* 主区域：左侧留出侧栏宽度，并随折叠平滑过渡 */
.main {
  flex: 1;
  min-width: 0;
  margin-left: var(--sidebar-width);
  transition: margin-left 0.25s cubic-bezier(0.22, 1, 0.36, 1);
  display: flex;
  flex-direction: column;
}
/* 顶栏：吸顶 + 半透明模糊背景 */
.topbar {
  height: var(--topbar-height);
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 26px;
  background: color-mix(in srgb, var(--bg-body) 82%, transparent);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--border);
}
.topbar-left,
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}
.crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  white-space: nowrap;
}
.crumb-sep {
  color: var(--text-3);
}
/* 顶栏搜索入口：外观为输入框，点击后打开 ⌘K 搜索面板 */
.top-search {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: 14px;
  width: 250px;
  height: 36px;
  padding: 0 10px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-3);
  font-size: 12.5px;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.top-search:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
}
.top-search kbd {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 10px;
  padding: 2px 5px;
  border-radius: 5px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
  color: var(--text-3);
}
/* 租户切换按钮：机构缩写徽标 + 名称 */
.tenant-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 10px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  cursor: pointer;
  color: var(--text-1);
  font-size: 12.5px;
}
.tenant-logo {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: linear-gradient(135deg, #6d5ef8, #12a085);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  font-weight: 700;
}
/* 顶栏图标按钮（文档、通知、主题等） */
.icon-btn {
  position: relative;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease;
}
.icon-btn:hover {
  background: var(--bg-card);
  border-color: var(--border);
  color: var(--text-1);
}
/* 未读红点：按钮右上角小圆点 */
.has-dot::after {
  content: '';
  position: absolute;
  top: 8px;
  right: 8px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f43f5e;
  border: 1.5px solid var(--bg-body);
}
/* 用户信息胶囊：头像 + 姓名 / 角色 */
.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-left: 4px;
  padding: 4px 8px 4px 4px;
  border-radius: 11px;
  cursor: pointer;
  transition: background 0.18s ease;
}
.user-chip:hover {
  background: var(--bg-card);
}
.avatar {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(135deg, #0e7c66, #12a085);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.02em;
}
.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}
.user-meta b {
  font-size: 12.5px;
  font-weight: 600;
}
.user-meta small {
  font-size: 10.5px;
  color: var(--text-3);
}
/* 路由内容容器 */
.content {
  flex: 1;
  min-width: 0;
}
/* 折叠态：侧栏收窄为纯图标，主区域同步左移 */
.console.is-collapsed .sidebar {
  width: 76px;
}
.console.is-collapsed .main {
  margin-left: 76px;
}
.console.is-collapsed .brand {
  justify-content: center;
  padding-left: 0;
  padding-right: 0;
}
.console.is-collapsed .nav-item {
  justify-content: center;
  padding: 0;
}
.console.is-collapsed .nav-item.active::before {
  left: -12px;
}
/* 通知弹层：头部、列表项与底部入口 */
.notify-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--border);
}
.notify-list {
  display: flex;
  flex-direction: column;
}
.notify-item {
  display: flex;
  gap: 10px;
  padding: 12px 2px;
  border-bottom: 1px dashed var(--border);
}
.notify-item:last-child {
  border-bottom: none;
}
.notify-item .dot {
  margin-top: 6px;
  flex: none;
}
.notify-title {
  font-size: 12.5px;
  font-weight: 600;
}
.notify-detail {
  font-size: 11.5px;
  color: var(--text-2);
  margin-top: 3px;
  line-height: 1.5;
}
.notify-time {
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 4px;
}
.notify-foot {
  border-top: 1px solid var(--border);
  padding-top: 10px;
  text-align: center;
  font-size: 12px;
  color: var(--brand-600);
  cursor: pointer;
  font-weight: 550;
}
/* 移动端专属按钮与遮罩：桌面端默认隐藏，由媒体查询开启 */
.mobile-only {
  display: none;
}
.sidebar-mask {
  display: none;
}
/* 全局搜索面板：输入行、结果列表与分组标签 */
.palette-input {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 50px;
  padding: 0 16px;
  border-bottom: 1px solid var(--border);
  color: var(--text-3);
}
.palette-input input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 15px;
  color: var(--text-1);
  font-family: var(--font-sans);
}
.palette-input kbd {
  font-family: var(--font-mono);
  font-size: 10px;
  padding: 2px 6px;
  border: 1px solid var(--border);
  border-radius: 5px;
  background: var(--bg-soft);
}
.palette-list {
  max-height: 420px;
  overflow-y: auto;
  padding: 8px;
}
.palette-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  cursor: pointer;
}
.palette-item:hover {
  background: var(--bg-soft);
}
.palette-item .icon-tile {
  width: 34px;
  height: 34px;
  font-size: 15px;
}
.palette-group {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-3);
}
/* 消除 Element Plus 对话框默认内边距，让搜索面板内容贴边 */
:deep(.palette-dialog .el-dialog__body) {
  padding: 0;
}
:deep(.palette-dialog .el-dialog__header) {
  display: none;
}

/* 中等宽度：压缩搜索框、隐藏用户文字信息 */
@media (max-width: 1200px) {
  .top-search {
    width: 190px;
  }
  .user-meta {
    display: none;
  }
}
/* 窄屏：侧栏改为抽屉式（默认移出屏幕，展开时滑入并显示遮罩） */
@media (max-width: 960px) {
  .mobile-only {
    display: flex;
  }
  .sidebar {
    transform: translateX(-100%);
  }
  .console.is-mobile-open .sidebar {
    transform: translateX(0);
  }
  .console.is-mobile-open .sidebar-mask {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 35;
    background: rgba(8, 14, 24, 0.55);
    backdrop-filter: blur(2px);
  }
  .main,
  .console.is-collapsed .main {
    margin-left: 0;
  }
  .console.is-collapsed .sidebar {
    width: var(--sidebar-width);
  }
  .console.is-collapsed .brand-text,
  .console.is-collapsed .nav-label,
  .console.is-collapsed .env-chip,
  .console.is-collapsed .quota-card,
  .console.is-collapsed .nav-group {
    display: flex !important;
  }
  .top-search,
  .tenant-btn .tenant-name,
  .tenant-name {
    display: none;
  }
  .topbar {
    padding: 0 14px;
  }
}
</style>
