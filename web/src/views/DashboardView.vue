<!--
  DashboardView.vue — 平台总览仪表盘
  页面用途：汇总展示平台运行态：欢迎语、实时 QPS、KPI 卡片、问答趋势、模型调用分布、
           租户排行、告警事件、服务健康、活跃 Agent、审计时间线与缓存/MCP 工具情况。
  数据来源：GET dashboardApi.overview(days)（近 14 天趋势与当日汇总，一次性拉取）。
  主要交互：趋势指标切换（问答量/首字时延/成本）、卡片跳转到对话/可观测/成本/Agent 等页面。
-->
<template>
  <!-- 页面根容器：宽屏仪表盘布局 -->
  <div class="page page-wide dashboard">
    <!-- 欢迎区：问候语、今日概览与快捷入口 -->
    <div class="welcome">
      <div class="welcome-main">
        <div class="welcome-chip"><span class="dot pulse" /> 平台运行正常 · 全部 SLO 达标</div>
        <h1>{{ greeting }}，{{ session.user?.name }}<span class="wave">👋</span></h1>
        <p>
          今天是 {{ today }}，平台已处理 <b>{{ (data?.kpis?.[0]?.value || 0).toLocaleString('zh-CN') }}</b> 次问答。
          有 <b>3</b> 条告警待处理，Prompt v13 灰度指标优于基线。
        </p>
        <div class="welcome-actions">
          <el-button type="primary" @click="router.push('/chat')">
            <el-icon><ChatDotRound /></el-icon> 进入对话工作台
          </el-button>
          <el-button plain @click="router.push('/observability')">
            <el-icon><Monitor /></el-icon> 查看可观测性
          </el-button>
          <span class="update-time">数据更新于 {{ updatedAt }}</span>
        </div>
      </div>
      <!-- 欢迎区右侧：实时 QPS 与最近 16 个采样点的柱状条 -->
      <div class="welcome-side">
        <div class="live-card">
          <div class="live-top">
            <span class="pill brand"><span class="dot pulse" /> 实时</span>
            <span class="tiny dim mono">prod · shanghai</span>
          </div>
          <div class="live-value">{{ liveQps }}<small>QPS</small></div>
          <div class="live-meta">
            <span><i class="dot" /> 成功率 99.97%</span>
            <span>P95 42ms</span>
          </div>
          <div class="bars">
            <span v-for="(b, i) in liveBars" :key="i" :style="{ height: b + '%' }" />
          </div>
        </div>
      </div>
    </div>

    <!-- KPI 区：加载中显示 6 个骨架屏占位，加载完成后渲染 StatCard -->
    <div v-if="loading" class="kpi-grid">
      <div v-for="i in 6" :key="i" class="card skeleton" style="height: 132px" />
    </div>
    <!-- 加载完成后的 KPI 卡片列表：icon 由 kpiIcon(key) 动态映射图标名 -->
    <div v-else class="kpi-grid">
      <StatCard
        v-for="kpi in data.kpis"
        :key="kpi.key"
        :label="kpi.label"
        :value="kpi.value"
        :unit="kpi.unit"
        :delta="kpi.delta"
        :trend="kpi.trend"
        :tone="kpi.tone"
        :hint="kpi.hint"
        :spark="kpi.spark"
        :icon="kpiIcon(kpi.key)"
      />
    </div>

    <!-- 主图表区：左侧趋势折线图，右侧模型调用分布环形图 -->
    <div class="grid main-grid">
      <!-- 平台运行趋势卡：指标切换 + 折线图 + 底部四项汇总 -->
      <div class="card trend-card">
        <div class="card-head">
          <div>
            <div class="card-title">平台运行趋势</div>
            <div class="card-sub">近 {{ days }} 天问答量、首字时延与成本变化</div>
          </div>
          <!-- 指标分段控件：active 类由 trendMode 决定，点击切换折线序列 -->
          <div class="seg">
            <button v-for="m in trendModes" :key="m.key" :class="{ active: trendMode === m.key }" @click="trendMode = m.key">
              {{ m.label }}
            </button>
          </div>
        </div>
        <!-- 折线图容器：交由 ChartBox 按 trendOption 渲染 ECharts -->
        <div class="trend-body">
          <ChartBox :option="trendOption" :height="296" />
        </div>
        <!-- 趋势底部汇总：今日问答/平均首字/成本/缓存命中及环比 -->
        <div class="trend-foot">
          <div v-for="s in trendSummary" :key="s.label" class="tf-item">
            <span class="dim tiny">{{ s.label }}</span>
            <b>{{ s.value }}</b>
            <span class="tiny" :class="s.delta >= 0 ? 'up' : 'down'">
              {{ s.delta >= 0 ? '+' : '' }}{{ s.delta }}{{ s.unit }}
            </span>
          </div>
        </div>
      </div>

      <!-- 模型调用分布卡：环形图 + 中心调用总量 + 各模型明细 -->
      <div class="card model-card">
        <div class="card-head">
          <div>
            <div class="card-title">模型调用分布</div>
            <div class="card-sub">今日 Token 消耗与路由权重</div>
          </div>
          <span class="pill violet">4 个模型</span>
        </div>
        <!-- 环形图：中间叠放今日调用总量的绝对定位文本 -->
        <div class="donut-wrap">
          <ChartBox :option="modelOption" :height="190" />
          <div class="donut-center">
            <b>{{ totalCalls }}</b>
            <span>今日调用</span>
          </div>
        </div>
        <!-- 模型明细列表：色块颜色由 modelColor(m.model) 动态取色，与环形图保持一致 -->
        <div class="model-list">
          <div v-for="m in data.models" :key="m.model" class="model-row">
            <span class="model-dot" :style="{ background: modelColor(m.model) }" />
            <div class="model-name">
              <b>{{ m.name }}</b>
              <small>{{ m.vendor }} · {{ m.latencyP95 }}ms</small>
            </div>
            <div class="model-share">
              <b>{{ m.share }}%</b>
              <small class="dim">{{ formatTokens(m.tokens) }}</small>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 第二行：租户用量排行 / 告警与事件 / 服务健康 -->
    <div class="grid second-grid">
      <!-- 租户用量排行：按今日问答量排序，进度条宽度由 tenantWidth 归一化计算 -->
      <div class="card tenant-card">
        <div class="card-head">
          <div>
            <div class="card-title">租户用量排行</div>
            <div class="card-sub">按今日问答量与配额使用情况</div>
          </div>
          <el-button text size="small" @click="router.push('/cost')">成本明细 →</el-button>
        </div>
        <!-- 租户列表：前三名序号高亮，条状图前三位分别使用 brand/violet/cyan 配色 -->
        <div class="tenant-list">
          <div v-for="(t, i) in data.tenants" :key="t.tenantId" class="tenant-row">
            <span class="rank" :class="{ top: i < 3 }">{{ String(i + 1).padStart(2, '0') }}</span>
            <div class="tenant-info">
              <div class="flex-between">
                <b>{{ t.tenant }}</b>
                <span class="tiny dim">{{ t.plan }}</span>
              </div>
              <div class="bar-line">
                <span :style="{ width: tenantWidth(t) }" :class="i === 0 ? 'brand' : i === 1 ? 'violet' : 'cyan'" />
              </div>
            </div>
            <div class="tenant-num">
              <b>{{ t.questions.toLocaleString('zh-CN') }}</b>
              <small class="dim">{{ t.delta >= 0 ? '+' : '' }}{{ t.delta }}%</small>
            </div>
          </div>
        </div>
      </div>

      <!-- 告警与事件：整行可点击，跳转可观测性页面查看详情 -->
      <div class="card alert-card">
        <div class="card-head">
          <div>
            <div class="card-title">告警与事件</div>
            <div class="card-sub">近 24 小时平台动态</div>
          </div>
          <span class="pill amber">3 待处理</span>
        </div>
        <!-- 告警列表：图标与配色按 level（warning/success/info）动态切换 -->
        <div class="alert-list">
          <div v-for="a in data.alerts" :key="a.id" class="alert-row" @click="router.push('/observability')">
            <span class="alert-icon" :class="a.level">
              <el-icon><component :is="a.level === 'warning' ? 'Warning' : a.level === 'success' ? 'CircleCheck' : 'InfoFilled'" /></el-icon>
            </span>
            <div class="alert-body">
              <div class="alert-title">{{ a.title }}</div>
              <div class="alert-detail">{{ a.detail }}</div>
              <div class="alert-meta"><span>{{ a.service }}</span><span>{{ a.time }}</span><span>{{ a.status }}</span></div>
            </div>
            <el-icon class="dim"><ArrowRight /></el-icon>
          </div>
        </div>
      </div>

      <!-- 服务健康：8 个核心服务的实例数、P95 与错误率 -->
      <div class="card health-card">
        <div class="card-head">
          <div>
            <div class="card-title">服务健康</div>
            <div class="card-sub">8 个核心服务 · 2 个集群</div>
          </div>
          <span class="pill brand">99.97%</span>
        </div>
        <!-- 健康状态网格：状态点非"健康"时追加 warn 类，错误率 >1% 显示为下降色 -->
        <div class="health-grid">
          <div v-for="h in data.health" :key="h.name" class="health-item">
            <span class="dot" :class="h.status === '健康' ? '' : 'warn'" />
            <div class="health-main">
              <b>{{ h.name }}</b>
              <small class="dim">{{ h.type }} · {{ h.instances }} 实例</small>
            </div>
            <div class="health-stat">
              <span>{{ h.p95 }}ms</span>
              <small :class="h.errorRate > 1 ? 'down' : 'up'">{{ h.errorRate }}%</small>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 第三行：活跃 Agent / 实时审计时间线 / 缓存与 MCP 工具 -->
    <div class="grid third-grid">
      <!-- 活跃 Agent 卡：会话量与满意度，点击进入 Agent 管理 -->
      <div class="card agents-card">
        <div class="card-head">
          <div>
            <div class="card-title">活跃 Agent</div>
            <div class="card-sub">今日会话量与满意度</div>
          </div>
          <el-button text size="small" @click="router.push('/agents')">管理 →</el-button>
        </div>
        <div class="agent-list">
          <div v-for="a in data.topAgents" :key="a.id" class="agent-row" @click="router.push('/agents')">
            <div class="agent-avatar">{{ a.name.slice(0, 1) }}</div>
            <div class="agent-info">
              <div class="flex-between">
                <b>{{ a.name }}</b>
                <StatusTag :status="a.status" />
              </div>
              <div class="tiny dim">{{ a.scene }} · 满意度 {{ a.satisfaction }}% · {{ a.latency }}ms</div>
            </div>
            <div class="agent-sessions">
              <b>{{ a.sessions.toLocaleString('zh-CN') }}</b>
              <small class="dim">今日会话</small>
            </div>
          </div>
        </div>
      </div>

      <!-- 实时审计动态：一条条垂直时间线，拦截类操作红点标记 -->
      <div class="card activity-card">
        <div class="card-head">
          <div>
            <div class="card-title">实时审计动态</div>
            <div class="card-sub">关键操作全量留痕</div>
          </div>
          <span class="pill"><span class="dot" /> 实时</span>
        </div>
        <!-- 审计时间线：action 经 actionText 转成中文描述，result 为"被拦截"时圆点变红 -->
        <div class="timeline">
          <div v-for="a in data.activity" :key="a.id" class="tl-item">
            <span class="tl-dot" :class="{ warn: a.result === '被拦截' }" />
            <div class="tl-body">
              <div class="tl-title"><b>{{ a.actor }}</b> {{ actionText(a.action) }}</div>
              <div class="tl-detail">{{ a.detail }}</div>
              <div class="tl-time">{{ a.time }}</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 缓存与工具卡：语义缓存命中率环图 + 热门 MCP 工具调用 -->
      <div class="card misc-card">
        <div class="card-head">
          <div>
            <div class="card-title">缓存与工具</div>
            <div class="card-sub">语义缓存命中与热门 MCP 工具</div>
          </div>
          <span class="pill cyan">Redis 8.6</span>
        </div>
        <!-- 缓存命中环：SVG 圆环用 stroke-dasharray 按 cacheHit 百分比绘制弧长 -->
        <div class="cache-row">
          <div class="cache-ring">
            <svg viewBox="0 0 80 80">
              <circle cx="40" cy="40" r="32" fill="none" stroke="var(--border)" stroke-width="8" />
              <circle
                cx="40"
                cy="40"
                r="32"
                fill="none"
                stroke="#12a085"
                stroke-width="8"
                stroke-linecap="round"
                :stroke-dasharray="`${cacheHit * 2.01} 201`"
                transform="rotate(-90 40 40)"
              />
            </svg>
            <div class="cache-center"><b>{{ cacheHit }}%</b><small>命中率</small></div>
          </div>
          <div class="cache-meta">
            <div><span class="dim">命中</span><b>{{ data.cache.hits }}</b></div>
            <div><span class="dim">未命中</span><b>{{ data.cache.misses }}</b></div>
            <div><span class="dim">缓存条目</span><b>{{ data.cache.entries }}</b></div>
          </div>
        </div>
        <!-- 热门 MCP 工具列表：调用次数与成功率（>98% 显示为上升色） -->
        <div class="tool-list">
          <div v-for="t in data.topTools" :key="t.tool" class="tool-row">
            <div class="tool-info">
              <b>{{ t.name }}</b>
              <small class="dim mono">{{ t.tool }}</small>
            </div>
            <div class="tool-stat">
              <span>{{ t.invocations.toLocaleString('zh-CN') }}</span>
              <small :class="t.successRate > 98 ? 'up' : 'down'">{{ t.successRate }}%</small>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { dashboardApi } from '@/api'
import { useSessionStore } from '@/stores/session'
import StatCard from '@/components/StatCard.vue'
import ChartBox from '@/components/ChartBox.vue'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const session = useSessionStore()
// 仪表盘数据源：初始给空结构，避免模板在接口返回前访问 undefined
const data = ref<any>({
  kpis: [],
  trend: [],
  models: [],
  tenants: [],
  alerts: [],
  health: [],
  activity: [],
  topAgents: [],
  topTools: [],
  cache: {}
})
// 首屏加载中标记：为 true 时 KPI 区渲染骨架屏
const loading = ref(true)
// 趋势查询窗口：固定近 14 天
const days = 14
// 趋势图当前指标：questions | ttft | cost，切换后 trendOption 重新计算
const trendMode = ref('questions')
// 数据更新时间（时:分），接口返回后写入
const updatedAt = ref('')

// 趋势指标分段控件配置
const trendModes = [
  { key: 'questions', label: '问答量' },
  { key: 'ttft', label: '首字时延' },
  { key: 'cost', label: '成本' }
]

/**
 * KPI 图标映射
 * 入参：key —— KPI 唯一标识（questions/ttft/citation/cost/success/agents）
 * 返回：Element Plus 图标组件名，未命中时回退 DataLine
 */
const kpiIcon = (key: string) =>
  ({ questions: 'ChatLineRound', ttft: 'Timer', citation: 'Link', cost: 'Coin', success: 'CircleCheck', agents: 'Cpu' })[key] || 'DataLine'

/** 问候语：按当前小时数返回夜深了/早上好/中午好/下午好/晚上好 */
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

/** 今日日期文案：年/月/日 + 星期，用于欢迎区展示 */
const today = computed(() => {
  const now = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 · 星期${week}`
})

// 实时 QPS 展示值（静态模拟数据，未轮询）
const liveQps = ref(268)
// 实时迷你柱状图高度百分比数组：仅用于视觉展示
const liveBars = ref<number[]>([38, 52, 44, 66, 58, 74, 62, 82, 70, 88, 76, 92, 68, 84, 72, 90])

// 模型 ID → 主题色映射，保证环形图与列表色块一致
const modelColors: Record<string, string> = {
  'qwen2.5-72b-instruct': '#12a085',
  'deepseek-v3': '#6d5ef8',
  'gpt-4.1-mini': '#f59e0b',
  'qwen2.5-32b-instruct': '#0891b2'
}
/** 取模型颜色：入参模型 ID，未登记的颜色回退灰色 */
const modelColor = (id: string) => modelColors[id] || '#94a3b8'

/** 今日调用总量（千次单位）：将各模型 calls 求和后换算为 k */
const totalCalls = computed(() => {
  if (!data.value) return '0'
  const total = data.value.models.reduce((sum: number, m: any) => sum + m.calls, 0)
  return (total / 1000).toFixed(1) + 'k'
})

/** 语义缓存命中率（%），供环图与文案展示 */
const cacheHit = computed(() => data.value?.cache?.hitRate || 0)

/**
 * 趋势折线图配置（ECharts option）
 * 依赖：data.trend（日期序列）+ trendMode
 * 逻辑：按当前指标选取 seriesKey 与主题色，动态生成 tooltip 单位与 y 轴格式化，
 *       面积渐变使用主题色 + 透明度后缀实现。
 */
const trendOption = computed(() => {
  if (!data.value) return {}
  const trend = data.value.trend
  const isQuestions = trendMode.value === 'questions'
  const isCost = trendMode.value === 'cost'
  const seriesKey = isQuestions ? 'questions' : isCost ? 'cost' : 'ttft'
  const color = isQuestions ? '#12a085' : isCost ? '#f59e0b' : '#6d5ef8'
  const values = trend.map((t: any) => t[seriesKey])
  return {
    grid: { left: 8, right: 12, top: 26, bottom: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(15,23,42,.92)',
      borderWidth: 0,
      textStyle: { color: '#e2e8f0', fontSize: 12 },
      axisPointer: { type: 'line', lineStyle: { color: 'rgba(148,163,184,.35)' } },
      formatter: (params: any) => {
        const p = params[0]
        const unit = isQuestions ? '次' : isCost ? '元' : 'ms'
        return `${p.axisValue}<br/><b style="color:#5eead4">${p.value.toLocaleString('zh-CN')} ${unit}</b>`
      }
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.map((t: any) => t.date),
      axisLine: { lineStyle: { color: 'rgba(148,163,184,.2)' } },
      axisTick: { show: false },
      axisLabel: { color: '#8492a6', fontSize: 11, interval: 1 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: 'rgba(148,163,184,.12)' } },
      axisLabel: {
        color: '#8492a6',
        fontSize: 11,
        formatter: (v: number) => (isCost ? `¥${v}` : v >= 10000 ? `${(v / 10000).toFixed(1)}w` : v)
      }
    },
    series: [
      {
        type: 'line',
        smooth: 0.35,
        symbol: 'circle',
        symbolSize: 5,
        showSymbol: false,
        data: values,
        lineStyle: { width: 2.4, color },
        itemStyle: { color, borderColor: '#fff', borderWidth: 2 },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: color + '38' },
              { offset: 1, color: color + '02' }
            ]
          }
        }
      }
    ]
  }
})

/** 趋势底部四项汇总：取趋势序列末项生成今日数据，delta 为演示用环比值 */
const trendSummary = computed(() => {
  if (!data.value?.trend?.length) return []
  const t = data.value.trend
  const last = t[t.length - 1]
  return [
    { label: '今日问答', value: last.questions.toLocaleString('zh-CN'), delta: 12.4, unit: '%' },
    { label: '平均首字', value: last.ttft + 'ms', delta: -8.2, unit: '%' },
    { label: '今日成本', value: '¥' + last.cost.toLocaleString('zh-CN'), delta: 6.8, unit: '%' },
    { label: '缓存命中', value: last.cacheHit + '%', delta: 3.1, unit: 'pp' }
  ]
})

/** 模型调用分布环形图配置：数据来自 data.models，颜色统一走 modelColor */
const modelOption = computed(() => {
  if (!data.value) return {}
  return {
    tooltip: { trigger: 'item', backgroundColor: 'rgba(15,23,42,.92)', borderWidth: 0, textStyle: { color: '#e2e8f0' } },
    series: [
      {
        type: 'pie',
        radius: ['62%', '84%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: false,
        itemStyle: { borderColor: 'transparent', borderWidth: 4, borderRadius: 6 },
        label: { show: false },
        data: data.value.models.map((m: any) => ({
          value: m.calls,
          name: m.name,
          itemStyle: { color: modelColor(m.model) }
        }))
      }
    ]
  }
})

/**
 * 计算租户用量条宽度
 * 入参：t —— 单个租户记录（含 questions）
 * 返回：百分比字符串，以最高提问量为基准归一化，最小保留 8% 以免不可见
 */
function tenantWidth(t: any) {
  const max = Math.max(...data.value.tenants.map((x: any) => x.questions))
  return `${Math.max(8, (t.questions / max) * 100)}%`
}

/**
 * Token 数格式化
 * 入参：v —— 原始 token 数
 * 返回：≥1 亿显示"亿"，≥1 万显示"w"，否则原样字符串
 */
function formatTokens(v: number) {
  if (v >= 1e8) return (v / 1e8).toFixed(1) + '亿'
  if (v >= 1e4) return (v / 1e4).toFixed(1) + 'w'
  return String(v)
}

/**
 * 审计动作码转中文描述
 * 入参：action —— 后端审计动作枚举（如 PROMPT_PUBLISH）
 * 返回：中文短语，未登记的枚举原样返回
 */
function actionText(action: string) {
  const map: Record<string, string> = {
    PROMPT_PUBLISH: '发布了 Prompt 版本',
    PROMPT_SAVE: '保存了 Prompt 草稿',
    GRAY_RELEASE: '配置了灰度发布',
    TOOL_INVOKE: '调用了 MCP 工具',
    TOOL_APPROVE: '确认了写操作',
    AGENT_CHAT: '发起了 Agent 对话',
    MESSAGE_FEEDBACK: '提交了回答反馈',
    MODEL_SWITCH: '调整了模型路由',
    QUOTA_UPDATE: '更新了租户配额',
    KB_IMPORT: '上传了知识文档',
    KB_REINDEX: '重建了知识索引',
    GUARDRAIL_BLOCK: '触发了安全护栏',
    PERMISSION_CHANGE: '变更了工具权限',
    AUDIT_EXPORT: '导出了审计日志',
    KB_RETRIEVE: '执行了知识检索',
    AUTH_LOGIN: '登录了平台',
    EVAL_RUN: '发起了评测任务',
    CONFIG_UPDATE: '更新了平台配置',
    MEMORY_DELETE: '删除了记忆条目',
    AGENT_UPDATE: '更新了 Agent 配置'
  }
  return map[action] || action
}

// 首次挂载拉取仪表盘数据；无论成功失败都会在 finally 关闭骨架屏
onMounted(async () => {
  try {
    data.value = await dashboardApi.overview(days)
    updatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
/* 仪表盘整体样式：欢迎区 + 多行栅格卡片布局 */
/* 欢迎区：卡片式横幅，右侧带径向柔光装饰 */
.welcome {
  display: flex;
  align-items: stretch;
  gap: 20px;
  margin-bottom: 20px;
  padding: 24px 26px;
  border-radius: 22px;
  border: 1px solid var(--border);
  background: linear-gradient(120deg, var(--bg-card) 0%, var(--bg-card) 58%, rgba(18, 160, 133, 0.05) 100%);
  box-shadow: var(--shadow-sm);
  position: relative;
  overflow: hidden;
}
.welcome::after {
  content: '';
  position: absolute;
  right: -80px;
  top: -110px;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.1), transparent 68%);
  pointer-events: none;
}
.welcome-main {
  flex: 1;
  min-width: 0;
}
.welcome-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 10px;
  border-radius: 999px;
  background: var(--brand-50);
  border: 1px solid var(--brand-100);
  color: var(--brand-700);
  font-size: 11px;
  font-weight: 550;
}
html.dark .welcome-chip {
  background: rgba(18, 160, 133, 0.12);
  border-color: rgba(18, 160, 133, 0.3);
  color: #5eead4;
}
.welcome h1 {
  margin: 12px 0 6px;
  font-size: 25px;
  font-weight: 720;
  letter-spacing: -0.03em;
}
.wave {
  font-size: 20px;
  margin-left: 6px;
}
.welcome p {
  margin: 0;
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.7;
}
.welcome p b {
  color: var(--text-1);
}
.welcome-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
  flex-wrap: wrap;
}
.update-time {
  font-size: 11px;
  color: var(--text-3);
}
.welcome-side {
  width: 240px;
  flex: none;
}
/* 实时 QPS 卡：深色渐变背景，右上角柔光；底部为迷你柱状图 */
.live-card {
  height: 100%;
  padding: 16px 18px;
  border-radius: 16px;
  background: linear-gradient(150deg, #0c1a2b, #0b1421);
  color: #e2e8f0;
  border: 1px solid rgba(94, 234, 212, 0.16);
  position: relative;
  overflow: hidden;
}
.live-card::before {
  content: '';
  position: absolute;
  top: -40px;
  right: -30px;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(45, 212, 191, 0.25), transparent 65%);
}
.live-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}
.live-value {
  font-size: 32px;
  font-weight: 750;
  letter-spacing: -0.03em;
  color: #f8fafc;
}
.live-value small {
  font-size: 11px;
  color: #64748b;
  margin-left: 5px;
  font-weight: 500;
}
.live-meta {
  display: flex;
  gap: 14px;
  margin-top: 4px;
  font-size: 10.5px;
  color: #8296ad;
}
.live-meta span {
  display: flex;
  align-items: center;
  gap: 5px;
}
.live-meta .dot {
  width: 5px;
  height: 5px;
}
/* 迷你柱状图：flex 底部对齐，高度由行内 style 的百分比控制 */
.bars {
  display: flex;
  align-items: flex-end;
  gap: 4px;
  height: 32px;
  margin-top: 12px;
}
.bars span {
  flex: 1;
  border-radius: 3px 3px 0 0;
  background: linear-gradient(180deg, rgba(45, 212, 191, 0.8), rgba(18, 160, 133, 0.12));
}
/* KPI 网格：大屏 6 列等宽排列 */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 15px;
  margin-bottom: 18px;
}
/* 主图区栅格：趋势图占大块，模型分布占右侧窄列 */
.main-grid {
  grid-template-columns: minmax(0, 1.72fr) minmax(310px, 0.9fr);
  margin-bottom: 18px;
}
.trend-card {
  overflow: hidden;
}
.trend-body {
  padding: 14px 12px 0;
}
.seg {
  display: flex;
  gap: 2px;
  padding: 3px;
  border-radius: 9px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.seg button {
  height: 26px;
  padding: 0 10px;
  border: none;
  border-radius: 7px;
  background: transparent;
  font-size: 11.5px;
  color: var(--text-2);
  cursor: pointer;
  font-family: var(--font-sans);
  transition: all 0.2s ease;
}
.seg button.active {
  background: var(--bg-card);
  color: var(--text-1);
  box-shadow: var(--shadow-sm);
  font-weight: 600;
}
.trend-foot {
  display: flex;
  gap: 26px;
  padding: 14px 22px 16px;
  border-top: 1px solid var(--border);
  margin-top: 4px;
}
.tf-item {
  display: flex;
  align-items: baseline;
  gap: 6px;
}
.tf-item b {
  font-size: 13px;
}
.up {
  color: #0f766e;
}
.down {
  color: #b45309;
}
html.dark .up {
  color: #5eead4;
}
html.dark .down {
  color: #fcd34d;
}
.donut-wrap {
  position: relative;
  padding: 6px 16px 0;
}
/* 环形图中心文字：绝对定位覆盖在图表上，不拦截鼠标事件以保留 tooltip 交互 */
.donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
  padding-top: 8px;
}
.donut-center b {
  font-size: 22px;
  letter-spacing: -0.03em;
}
.donut-center span {
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 2px;
}
.model-list {
  padding: 4px 20px 16px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.model-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 7px 0;
}
.model-dot {
  width: 8px;
  height: 8px;
  border-radius: 3px;
  flex: none;
}
.model-name {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.model-name b {
  font-size: 12px;
  font-weight: 600;
}
.model-name small {
  font-size: 10px;
  color: var(--text-3);
  margin-top: 1px;
}
.model-share {
  text-align: right;
  display: flex;
  flex-direction: column;
}
.model-share b {
  font-size: 12px;
}
.model-share small {
  font-size: 10px;
}
/* 第二行栅格：租户排行 / 告警 / 健康 三列比例 1 : 1.1 : 0.92 */
.second-grid {
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.1fr) minmax(0, 0.92fr);
  margin-bottom: 18px;
}
.tenant-list,
.alert-list,
.agent-list,
.timeline,
.tool-list {
  padding: 10px 18px 18px;
  display: flex;
  flex-direction: column;
}
.tenant-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px dashed var(--border);
}
.tenant-row:last-child {
  border-bottom: none;
}
.rank {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  width: 20px;
}
.rank.top {
  color: var(--brand-600);
  font-weight: 700;
}
.tenant-info {
  flex: 1;
  min-width: 0;
}
.tenant-info b {
  font-size: 12.5px;
}
.bar-line {
  height: 5px;
  border-radius: 999px;
  background: var(--bg-soft);
  margin-top: 7px;
  overflow: hidden;
}
.bar-line span {
  display: block;
  height: 100%;
  border-radius: inherit;
}
.bar-line .brand {
  background: linear-gradient(90deg, #12a085, #2dd4bf);
}
.bar-line .violet {
  background: linear-gradient(90deg, #6d5ef8, #a78bfa);
}
.bar-line .cyan {
  background: linear-gradient(90deg, #0891b2, #67e8f9);
}
.tenant-num {
  text-align: right;
  min-width: 70px;
  display: flex;
  flex-direction: column;
}
.tenant-num b {
  font-size: 12.5px;
}
.tenant-num small {
  font-size: 10px;
  margin-top: 2px;
}
.alert-row {
  display: flex;
  gap: 11px;
  padding: 11px 0;
  border-bottom: 1px dashed var(--border);
  cursor: pointer;
  align-items: flex-start;
}
.alert-row:last-child {
  border-bottom: none;
}
.alert-icon {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  background: var(--bg-soft);
  color: var(--text-2);
  font-size: 14px;
}
.alert-icon.warning {
  background: rgba(245, 158, 11, 0.12);
  color: #b45309;
}
.alert-icon.success {
  background: rgba(18, 160, 133, 0.1);
  color: #0f766e;
}
.alert-icon.info {
  background: rgba(109, 94, 248, 0.1);
  color: #5b4be0;
}
.alert-body {
  flex: 1;
  min-width: 0;
}
.alert-title {
  font-size: 12.5px;
  font-weight: 600;
}
.alert-detail {
  font-size: 11px;
  color: var(--text-2);
  line-height: 1.55;
  margin-top: 3px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.alert-meta {
  display: flex;
  gap: 10px;
  font-size: 10px;
  color: var(--text-3);
  margin-top: 5px;
}
.health-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px 12px;
  padding: 6px 16px 16px;
}
.health-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 9px;
  transition: background 0.2s ease;
}
.health-item:hover {
  background: var(--bg-soft);
}
.health-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.health-main b {
  font-size: 11.5px;
  font-family: var(--font-mono);
  font-weight: 600;
}
.health-main small {
  font-size: 9.5px;
}
.health-stat {
  text-align: right;
  display: flex;
  flex-direction: column;
  font-size: 10px;
}
.health-stat span {
  color: var(--text-2);
}
.health-stat small {
  font-size: 9.5px;
}
/* 第三行栅格：Agent 列表 / 审计时间线 / 缓存工具 三列 */
.third-grid {
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr) minmax(0, 0.9fr);
}
.agent-row {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 0;
  border-bottom: 1px dashed var(--border);
  cursor: pointer;
}
.agent-row:last-child {
  border-bottom: none;
}
.agent-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(18, 160, 133, 0.16), rgba(109, 94, 248, 0.14));
  color: var(--brand-600);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 13px;
  flex: none;
}
.agent-info {
  flex: 1;
  min-width: 0;
}
.agent-info b {
  font-size: 12.5px;
}
.agent-info .tiny {
  margin-top: 3px;
}
.agent-sessions {
  text-align: right;
  display: flex;
  flex-direction: column;
}
.agent-sessions b {
  font-size: 12.5px;
}
.agent-sessions small {
  font-size: 9.5px;
}
/* 审计时间线：纵向 flex，每个节点除最后一项外用伪元素绘制连接竖线 */
.timeline {
  gap: 0;
}
.tl-item {
  display: flex;
  gap: 11px;
  padding: 8px 0;
  position: relative;
}
.tl-item:not(:last-child)::before {
  content: '';
  position: absolute;
  left: 3.5px;
  top: 20px;
  bottom: -4px;
  width: 1px;
  background: var(--border);
}
.tl-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--brand-400);
  margin-top: 5px;
  flex: none;
  box-shadow: 0 0 0 3px rgba(18, 160, 133, 0.1);
}
.tl-dot.warn {
  background: #f43f5e;
  box-shadow: 0 0 0 3px rgba(244, 63, 94, 0.1);
}
.tl-body {
  min-width: 0;
}
.tl-title {
  font-size: 11.8px;
  color: var(--text-2);
}
.tl-title b {
  color: var(--text-1);
  font-weight: 600;
}
.tl-detail {
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tl-time {
  font-size: 9.5px;
  color: var(--text-3);
  margin-top: 2px;
  font-family: var(--font-mono);
}
.cache-row {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 4px 20px 10px;
}
/* 缓存环：固定尺寸容器，内部 SVG 与中心文字叠加 */
.cache-ring {
  width: 84px;
  height: 84px;
  position: relative;
  flex: none;
}
.cache-ring svg {
  width: 84px;
  height: 84px;
}
.cache-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.cache-center b {
  font-size: 16px;
  letter-spacing: -0.02em;
}
.cache-center small {
  font-size: 9px;
  color: var(--text-3);
}
.cache-meta {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.cache-meta div {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
}
.cache-meta b {
  font-size: 12px;
}
.tool-list {
  padding-top: 0;
}
.tool-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 0;
  border-bottom: 1px dashed var(--border);
}
.tool-row:last-child {
  border-bottom: none;
}
.tool-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.tool-info b {
  font-size: 11.5px;
}
.tool-info small {
  font-size: 9.5px;
  color: var(--text-3);
  margin-top: 1px;
}
.tool-stat {
  display: flex;
  flex-direction: column;
  text-align: right;
  font-size: 11px;
}
.tool-stat small {
  font-size: 9.5px;
}

/* 响应式：1500px 以下 KPI 三列、第二/三行两列且健康卡跨两列；1180px 隐藏实时卡；860px 全部单列 */
@media (max-width: 1500px) {
  .kpi-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .second-grid,
  .third-grid {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  }
  .health-card {
    grid-column: span 2;
  }
}
@media (max-width: 1180px) {
  .welcome-side {
    display: none;
  }
  .main-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 860px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .second-grid,
  .third-grid {
    grid-template-columns: 1fr;
  }
  .health-card {
    grid-column: auto;
  }
  .trend-foot {
    flex-wrap: wrap;
    gap: 12px;
  }
}
</style>
