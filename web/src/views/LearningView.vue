<!--
  LearningView.vue — 学情诊断页
  页面用途：聚合练习、实训与问答数据，展示 KPI、班级×知识点掌握度热力表、课程知识图谱、
           掌握度趋势、AI 教学洞察与预警学员，并支持生成/下发分层干预方案。
  数据来源：GET learningApi.overview()（学情总览）；POST learningApi.intervention()（AI 干预方案）。
  主要交互：刷新数据、点击班级生成专项方案、AI 生成干预方案、知识图谱全屏切换、方案下发。
-->
<template>
  <!-- 页面根容器：学情诊断整体布局 -->
  <div class="page page-wide learning">
    <!-- 页面头部：标题与刷新/AI 生成方案操作 -->
    <PageHeader
      eyebrow="TEACHING INTELLIGENCE"
      title="学情诊断"
      subtitle="汇聚练习、实训与问答数据，定位薄弱知识点与预警学员，由 Agent 生成分层干预方案。"
    >
      <template #actions>
        <el-button plain :loading="loading" @click="load">
          <el-icon><Refresh /></el-icon> 刷新数据
        </el-button>
        <el-button type="primary" :loading="planLoading" @click="generatePlan()">
          <el-icon><MagicStick /></el-icon> AI 生成干预方案
        </el-button>
      </template>
    </PageHeader>

    <!-- KPI 卡片行：按索引错峰设置 animationDelay，形成依次入场动画 -->
    <div class="kpi-row">
      <div v-for="(k, i) in data.kpis" :key="k.label" class="kpi-card card" :class="`tone-${k.tone}`" :style="{ animationDelay: `${i * 60}ms` }">
        <div class="kpi-top">
          <span class="kpi-icon"><el-icon><component :is="kpiIcon(k.label)" /></el-icon></span>
          <span class="kpi-delta" :class="k.tone">{{ k.delta }}</span>
        </div>
        <div class="kpi-value">{{ k.value }}<small>{{ k.unit }}</small></div>
        <div class="kpi-label">{{ k.label }}</div>
        <div class="kpi-spark"><span v-for="n in 12" :key="n" :style="{ height: sparkHeight(i, n) + '%' }" /></div>
      </div>
    </div>

    <!-- 12 栅格主体：热力表、知识图谱、趋势、洞察、预警学员 -->
    <div class="learn-grid">
      <!-- 班级 × 知识点掌握度热力表 -->
      <div class="card heat-card">
        <div class="card-head">
          <div>
            <div class="card-title">班级 × 知识点掌握度</div>
            <div class="card-sub">颜色越深掌握度越高，点击班级可生成专项干预方案</div>
          </div>
          <span class="pill brand">6 个知识点</span>
        </div>
        <!-- 热力表：单元格背景与文字色由 heatStyle(v) 按分值 60~100 映射深浅 -->
        <div class="heat-wrap">
          <table class="heat-table">
            <thead>
              <tr>
                <th class="row-head">班级</th>
                <th v-for="c in data.heatmap?.cols || []" :key="c">{{ c }}</th>
                <th>均分</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in data.heatmap?.rows || []" :key="row.class">
                <td class="row-head">
                  <button @click="generatePlan(row.class)">{{ row.class }}</button>
                </td>
                <td v-for="(v, idx) in row.values" :key="idx">
                  <span class="heat-cell" :style="heatStyle(v)" :title="`${row.class} · ${data.heatmap.cols[idx]} · ${v}`">{{ v }}</span>
                </td>
                <td class="avg">{{ Math.round(row.values.reduce((a: number, b: number) => a + b, 0) / row.values.length) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <!-- 图例：5 段色阶示意 60 → 100 -->
        <div class="heat-foot">
          <span class="heat-scale"><i v-for="n in 5" :key="n" :style="heatStyle(60 + n * 8)" /> 60 → 100</span>
          <span class="tiny dim">低于 70 的知识点已进入 AI 干预队列</span>
        </div>
      </div>

      <!-- 课程知识图谱：SVG 手绘节点与连线，支持全屏查看（ref 用于全屏 API） -->
      <div ref="graphCard" class="card graph-card">
        <div class="card-head">
          <div>
            <div class="card-title">课程知识图谱</div>
            <div class="card-sub">前置依赖与关联关系，连线展示知识流动</div>
          </div>
          <div class="graph-tools">
            <span class="pill violet">12 节点 · 14 关系</span>
            <button class="mini-tool" @click="toggleGraphFullscreen">
              <el-icon><FullScreen /></el-icon>
            </button>
          </div>
        </div>
        <!-- 图谱画布：底层静态连线 + 上层流动虚线 + 节点圆 -->
        <div class="kg-wrap">
          <svg class="kg-svg" viewBox="0 0 1000 560" preserveAspectRatio="xMidYMid meet">
            <defs>
              <linearGradient id="kg-flow" x1="0" y1="0" x2="1" y2="0">
                <stop offset="0%" stop-color="rgba(109,94,248,0.15)" />
                <stop offset="50%" stop-color="rgba(18,160,133,0.95)" />
                <stop offset="100%" stop-color="rgba(109,94,248,0.15)" />
              </linearGradient>
            </defs>
            <path
              v-for="(e, i) in graphEdges"
              :key="`ge-${i}`"
              :d="e.d"
              class="kg-edge"
              fill="none"
              stroke="rgba(100,116,139,0.28)"
              stroke-width="1.4"
            />
            <path
              v-for="(e, i) in graphEdges"
              :key="`gf-${i}`"
              :d="e.d"
              class="kg-flow"
              fill="none"
              stroke="url(#kg-flow)"
              stroke-width="2.4"
              stroke-linecap="round"
              stroke-dasharray="5 12"
              :style="{ animationDelay: `${(i % 6) * 0.22}s` }"
            />
            <g v-for="n in graphNodes" :key="n.id" class="kg-node" :class="`type-${n.type}`" :transform="`translate(${n.px}, ${n.py})`">
              <circle :r="n.r" class="kg-halo" />
              <circle :r="n.r" class="kg-core" />
              <text y="3" text-anchor="middle" class="kg-icon">{{ n.short }}</text>
              <text :y="n.r + 18" text-anchor="middle" class="kg-label">{{ n.name }}</text>
            </g>
          </svg>
        </div>
      </div>

      <!-- 掌握度趋势折线图：平均掌握度 + 目标虚线 -->
      <div class="card trend-card">
        <div class="card-head">
          <div>
            <div class="card-title">掌握度趋势</div>
            <div class="card-sub">近 8 周整体掌握度与目标线</div>
          </div>
          <span class="pill brand"><i class="dot pulse" /> 实时同步</span>
        </div>
        <ChartBox :option="trendOption" :height="248" />
      </div>

      <!-- AI 教学洞察：按索引错峰入场，点击建议直接生成干预方案 -->
      <div class="card insight-card">
        <div class="card-head">
          <div>
            <div class="card-title">AI 教学洞察</div>
            <div class="card-sub">基于错题、实训与提问行为自动生成</div>
          </div>
          <span class="pill violet">3 条建议</span>
        </div>
        <div class="insight-list">
          <div v-for="(ins, i) in data.insights" :key="i" class="insight-item" :style="{ animationDelay: `${i * 90}ms` }">
            <span class="insight-idx">{{ i + 1 }}</span>
            <div>
              <b>{{ ins.title }}</b>
              <p>{{ ins.detail }}</p>
              <button class="insight-action" @click="generatePlan()">{{ ins.action }} →</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 预警学员：展示风险等级、原因与掌握度进度条 -->
      <div class="card risk-card">
        <div class="card-head">
          <div>
            <div class="card-title">预警学员</div>
            <div class="card-sub">按风险等级与掌握度排序</div>
          </div>
          <span class="pill amber">{{ data.atRisk?.length || 0 }} 人</span>
        </div>
        <div class="risk-list">
          <div v-for="s in data.atRisk" :key="s.name" class="risk-row">
            <div class="avatar">{{ s.name.slice(0, 1) }}</div>
            <div class="risk-main">
              <div class="risk-line">
                <b>{{ s.name }}</b>
                <span class="risk-tag" :class="s.risk === '高' ? 'high' : 'mid'">{{ s.risk }}风险</span>
                <span class="tiny dim">{{ s.class }}</span>
              </div>
              <p>{{ s.reason }}</p>
              <div class="risk-bar"><span :style="{ width: `${s.mastery}%` }" /></div>
            </div>
            <div class="risk-score">{{ s.mastery }}<small>分</small></div>
          </div>
        </div>
      </div>
    </div>

    <!-- 干预方案结果卡：plan 非空时以过渡动画展开，ref 用于生成后滚动定位 -->
    <transition name="plan-slide">
      <div v-if="plan" class="card plan-card" ref="planCard">
        <div class="plan-head">
          <div>
            <div class="plan-eyebrow"><span class="dot pulse" /> AI 已生成干预方案</div>
            <h3>{{ plan.title }}</h3>
            <p>{{ plan.summary }}</p>
          </div>
          <div class="plan-expected">
            <div><b>{{ plan.expected?.mastery }}</b><span>预计掌握度</span></div>
            <div><b>{{ plan.expected?.risk }}</b><span>预计预警</span></div>
            <div><b>{{ plan.expected?.hours }}</b><span>投入课时</span></div>
          </div>
        </div>
        <!-- 方案步骤：四列分步计划 -->
        <div class="plan-steps">
          <div v-for="s in plan.steps" :key="s.step" class="plan-step">
            <span class="step-no">{{ s.step }}</span>
            <div>
              <b>{{ s.title }}</b>
              <p>{{ s.detail }}</p>
              <div class="step-meta"><span>{{ s.owner }}</span><span>{{ s.eta }}</span></div>
            </div>
          </div>
        </div>
        <div class="plan-foot">
          <span class="tiny dim">生成于 {{ plan.generatedAt?.replace('T', ' ').slice(0, 19) }} · 可一键下发至任课教师</span>
          <div>
            <el-button size="small" plain @click="plan = null">收起</el-button>
            <el-button size="small" type="primary" @click="pushPlan">下发执行</el-button>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import ChartBox from '@/components/ChartBox.vue'
import { learningApi } from '@/api'

// 页面数据加载中标记（刷新按钮 loading 状态）
const loading = ref(false)
// 干预方案生成请求中标记（AI 生成按钮 loading 状态）
const planLoading = ref(false)
// 学情总览数据：kpis/classes/heatmap/knowledge/trend/atRisk/insights/graph，初始给空结构
const data = ref<any>({ kpis: [], classes: [], heatmap: { cols: [], rows: [] }, knowledge: [], trend: {}, atRisk: [], insights: [], graph: { nodes: [], edges: [] } })
// 当前生成的干预方案（null 表示未生成，卡片隐藏）
const plan = ref<any>(null)
// 知识图谱卡片 DOM 引用，用于全屏 API
const graphCard = ref<HTMLElement>()
// 干预方案卡片 DOM 引用，用于生成后滚动定位
const planCard = ref<HTMLElement>()
// 图谱是否处于全屏（由 fullscreenchange 事件同步）
const isGraphFullscreen = ref(false)

/**
 * KPI 图标映射
 * 入参：label —— KPI 文案（如"班级数"）
 * 返回：Element Plus 图标名，按关键词匹配，其余回退 Bell
 */
const kpiIcon = (label: string) => {
  if (label.includes('班级')) return 'School'
  if (label.includes('掌握度')) return 'TrendCharts'
  if (label.includes('薄弱')) return 'Warning'
  return 'Bell'
}

/**
 * 迷你柱状图高度计算（伪随机）
 * 入参：i —— KPI 卡片索引；n —— 柱序号 1~12
 * 返回：28%~88% 的高度百分比，仅用于视觉呈现、不代表真实数据
 */
const sparkHeight = (i: number, n: number) => 28 + ((i * 7 + n * 13) % 60)

/**
 * 热力单元格样式
 * 入参：v —— 掌握度分值（60~100）
 * 返回：{ background, color } —— 分值越高背景越深，深色底自动切换白色文字
 */
const heatStyle = (v: number) => {
  const ratio = Math.max(0, Math.min(1, (v - 60) / 40))
  return {
    background: `rgba(18, 160, 133, ${0.08 + ratio * 0.72})`,
    color: ratio > 0.55 ? '#fff' : 'var(--text-1)'
  }
}

// 知识图谱内边距：给节点半径与标签留出空间
const KG_PAD_X = 78
const KG_PAD_Y = 62
/**
 * 图谱节点坐标换算
 * 依赖：data.graph.nodes（后端返回 0~100 的相对坐标）
 * 返回：带 px/py 绝对像素坐标、r 半径与 short 单字标识的节点数组
 */
const graphNodes = computed(() =>
  (data.value.graph?.nodes || []).map((n: any) => ({
    ...n,
    px: KG_PAD_X + (n.x / 100) * (1000 - KG_PAD_X * 2),
    py: KG_PAD_Y + (n.y / 100) * (560 - KG_PAD_Y * 2),
    r: n.type === 'course' ? 36 : n.type === 'unit' ? 27 : 21,
    short: n.type === 'course' ? '课' : n.type === 'unit' ? '章' : '技'
  }))
)

/**
 * 图谱连线路径计算
 * 逻辑：先建立 id→节点 映射，对每条边取起止点，生成二次贝塞尔曲线 d 属性；
 *       端点缺失的边会被过滤，避免绘制出错。
 * 返回：{ ...edge, d } 列表
 */
const graphEdges = computed(() => {
  const map = new Map<string, any>()
  graphNodes.value.forEach((n: any) => map.set(n.id, n))
  return (data.value.graph?.edges || [])
    .map((e: any) => {
      const s = map.get(e.source)
      const t = map.get(e.target)
      if (!s || !t) return null
      const mx = (s.px + t.px) / 2
      const my = (s.py + t.py) / 2
      return { ...e, d: `M ${s.px} ${s.py} Q ${mx} ${my - 26}, ${t.px} ${t.py}` }
    })
    .filter(Boolean)
})

/** 掌握度趋势图配置：平均掌握度折线 + 目标线（虚线），y 轴固定 60~100% */
const trendOption = computed(() => {
  const t = data.value.trend || {}
  return {
    grid: { left: 42, right: 24, top: 26, bottom: 28 },
    tooltip: { trigger: 'axis' },
    legend: { right: 8, top: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: '#8492a6', fontSize: 11 } },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: t.dates || [],
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.25)' } },
      axisLabel: { color: '#8492a6', fontSize: 10 },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      min: 60,
      max: 100,
      axisLabel: { color: '#8492a6', fontSize: 10, formatter: '{value}%' },
      splitLine: { lineStyle: { color: 'rgba(100,116,139,0.12)' } }
    },
    series: [
      {
        name: '平均掌握度',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: t.mastery || [],
        lineStyle: { width: 2.6, color: '#12a085' },
        itemStyle: { color: '#12a085' },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(18,160,133,0.28)' },
              { offset: 1, color: 'rgba(18,160,133,0)' }
            ]
          }
        }
      },
      {
        name: '目标线',
        type: 'line',
        symbol: 'none',
        data: t.target || [],
        lineStyle: { width: 1.6, type: 'dashed', color: '#6d5ef8' }
      }
    ]
  }
})

/**
 * 加载学情总览
 * 入参：无
 * 返回：Promise<void>
 * 状态变化：loading 控制刷新按钮；成功写入 data，失败弹出错误提示，finally 复位 loading
 */
async function load() {
  loading.value = true
  try {
    data.value = await learningApi.overview()
  } catch (e: any) {
    ElMessage.error(e?.message || '学情数据加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 生成 AI 干预方案
 * 入参：target —— 目标班级（可选，默认"数控 2302"）
 * 返回：Promise<void>
 * 状态变化：planLoading 控制按钮；成功后写入 plan，并用 setTimeout 延迟滚动到方案卡
 *          （等过渡动画渲染完成），失败提示错误。
 */
async function generatePlan(target?: string) {
  planLoading.value = true
  try {
    plan.value = await learningApi.intervention({
      target: target || '数控 2302',
      focus: '数控编程'
    })
    setTimeout(() => planCard.value?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 60)
  } catch (e: any) {
    ElMessage.error(e?.message || '方案生成失败')
  } finally {
    planLoading.value = false
  }
}

/** 下发干预方案：演示环境仅提示成功，不调用后端 */
function pushPlan() {
  ElMessage.success('干预方案已下发至任课教师与教研组')
}

/**
 * 切换知识图谱全屏
 * 逻辑：若当前已全屏则退出；否则对 graphCard 调用 requestFullscreen。
 * 真实全屏状态通过 fullscreenchange 事件在 onFullscreenChange 中同步。
 */
function toggleGraphFullscreen() {
  if (!graphCard.value) return
  if (document.fullscreenElement === graphCard.value) {
    document.exitFullscreen()
  } else {
    graphCard.value.requestFullscreen?.()
  }
}

/** 全屏状态变更回调：判断当前全屏元素是否为图谱卡，同步 isGraphFullscreen */
function onFullscreenChange() {
  isGraphFullscreen.value = !!graphCard.value && document.fullscreenElement === graphCard.value
}

// 挂载：拉取学情数据并监听全屏变化；卸载时移除监听避免内存泄漏
onMounted(() => {
  load()
  document.addEventListener('fullscreenchange', onFullscreenChange)
})
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', onFullscreenChange))
</script>

<style scoped>
/* 页面整体：入场时淡入并轻微上移 */
.learning {
  animation: page-in 0.5s ease both;
}
/* 页面入场关键帧：透明度 0→1，Y 轴 8px→0 */
@keyframes page-in {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: none; }
}
/* KPI 行：四列等宽栅格 */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}
/* KPI 卡入场动画与右上角柔光装饰 */
.kpi-card {
  position: relative;
  padding: 16px 18px 14px;
  overflow: hidden;
  animation: kpi-in 0.5s ease both;
}
.kpi-card::after {
  content: '';
  position: absolute;
  inset: auto -30px -40px auto;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.14), transparent 70%);
}
.kpi-card.tone-warn::after {
  background: radial-gradient(circle, rgba(245, 158, 11, 0.16), transparent 70%);
}
/* KPI 卡入场关键帧：自下而上淡入 */
@keyframes kpi-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
/* 无障碍：用户偏好减少动效时关闭入场动画与图谱流动/呼吸动画 */
@media (prefers-reduced-motion: reduce) {
  .learning,
  .kpi-card,
  .insight-item {
    animation: none;
  }
  .kg-flow {
    animation: none;
    opacity: 0.45;
  }
}
.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.kpi-icon {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 17px;
}
.tone-warn .kpi-icon {
  background: rgba(245, 158, 11, 0.12);
  color: #b45309;
}
.kpi-delta {
  font-size: 11.5px;
  color: #12a085;
  font-weight: 600;
}
.kpi-delta.warn { color: #b45309; }
.kpi-value {
  margin-top: 10px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -0.5px;
}
.kpi-value small {
  margin-left: 2px;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-3);
}
.kpi-label {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-2);
}
/* KPI 卡右下角迷你柱状图：绝对定位、底部对齐、半透明 */
.kpi-spark {
  position: absolute;
  right: 14px;
  bottom: 14px;
  display: flex;
  align-items: flex-end;
  gap: 2px;
  height: 30px;
  opacity: 0.5;
}
.kpi-spark span {
  width: 3px;
  border-radius: 2px;
  background: var(--brand-500);
}
/* 主体栅格：12 列栅格，各卡片通过 grid-column: span 分配宽度 */
.learn-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 16px;
}
.heat-card { grid-column: span 8; min-width: 0; }
.graph-card { grid-column: span 4; min-width: 0; overflow: hidden; }
.trend-card { grid-column: span 7; min-width: 0; }
.insight-card { grid-column: span 5; min-width: 0; }
.risk-card { grid-column: span 12; min-width: 0; }
.heat-wrap { overflow-x: auto; padding: 4px 2px 2px; }
/* 热力表：独立边框 + 5px 间距形成色块矩阵，窄屏横向滚动 */
.heat-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 5px;
  font-size: 12px;
}
.heat-table th {
  padding: 4px 6px;
  color: var(--text-3);
  font-weight: 600;
  font-size: 11.5px;
  text-align: center;
  white-space: nowrap;
}
.heat-table .row-head {
  text-align: left;
  color: var(--text-2);
  white-space: nowrap;
}
.heat-table td {
  text-align: center;
}
.heat-table td.row-head button {
  border: 0;
  background: transparent;
  color: var(--text-1);
  font-weight: 600;
  font-size: 12px;
  padding: 6px 2px;
  cursor: pointer;
  border-radius: 6px;
}
.heat-table td.row-head button:hover {
  color: var(--brand-700);
  background: var(--brand-50);
}
.heat-cell {
  display: grid;
  place-items: center;
  height: 34px;
  border-radius: 8px;
  font-weight: 600;
  font-size: 12.5px;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.heat-cell:hover {
  transform: translateY(-2px) scale(1.04);
  box-shadow: var(--shadow-md);
}
.heat-table .avg {
  color: var(--text-3);
  font-weight: 600;
}
.heat-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 10px;
  flex-wrap: wrap;
}
.heat-scale {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: var(--text-3);
}
.heat-scale i {
  width: 22px;
  height: 10px;
  border-radius: 3px;
  display: inline-block;
}
.graph-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}
.mini-tool {
  width: 27px;
  height: 27px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  border: 1px solid var(--border-strong);
  background: var(--bg-card);
  color: var(--text-2);
  cursor: pointer;
}
.mini-tool:hover {
  color: var(--brand-700);
  border-color: var(--brand-500);
}
/* 图谱画布：点阵背景；全屏时高度自适应撑满 */
.kg-wrap {
  height: 372px;
  border-radius: 14px;
  background-image: radial-gradient(rgba(100, 116, 139, 0.14) 1px, transparent 1px);
  background-size: 20px 20px;
}
.kg-svg {
  width: 100%;
  height: 100%;
}
.kg-edge {
  transition: stroke 0.2s ease;
}
/* 图谱流动虚线：dashoffset 持续位移产生能量流动效果，各边通过行内 animationDelay 错峰 */
.kg-flow {
  animation: kg-flow 2.2s linear infinite;
}
/* 连线流动关键帧：虚线偏移量循环滚动 */
@keyframes kg-flow {
  to { stroke-dashoffset: -34; }
}
.kg-node .kg-core {
  fill: var(--bg-card);
  stroke: #12a085;
  stroke-width: 2;
  transition: transform 0.2s ease;
}
.kg-node.type-course .kg-core {
  fill: rgba(109, 94, 248, 0.12);
  stroke: #6d5ef8;
  stroke-width: 2.4;
}
.kg-node.type-skill .kg-core {
  fill: rgba(14, 165, 233, 0.1);
  stroke: #0ea5e9;
  stroke-width: 1.6;
}
.kg-node .kg-halo {
  fill: rgba(18, 160, 133, 0.08);
  animation: kg-halo 3s ease-in-out infinite;
}
.kg-node.type-course .kg-halo { fill: rgba(109, 94, 248, 0.1); }
.kg-node.type-skill .kg-halo { fill: rgba(14, 165, 233, 0.08); }
/* 节点外圈光环呼吸动画 */
@keyframes kg-halo {
  0%, 100% { opacity: 0.8; }
  50% { opacity: 0.3; }
}
.kg-node .kg-icon {
  font-size: 12px;
  fill: #0f766e;
  font-weight: 700;
  pointer-events: none;
}
.kg-node.type-course .kg-icon { fill: #5b4dea; }
.kg-node.type-skill .kg-icon { fill: #0284c7; font-size: 10px; }
.kg-label {
  font-size: 12px;
  fill: var(--text-1);
  font-weight: 600;
  pointer-events: none;
}
.kg-node {
  cursor: default;
}
.kg-node:hover .kg-core {
  filter: drop-shadow(0 4px 10px rgba(18, 160, 133, 0.35));
}
.insight-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.insight-item {
  display: flex;
  gap: 12px;
  padding: 11px 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid transparent;
  animation: kpi-in 0.5s ease both;
  transition: border-color 0.2s ease, transform 0.2s ease;
}
.insight-item:hover {
  border-color: var(--brand-200);
  transform: translateX(2px);
}
.insight-idx {
  width: 22px;
  height: 22px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: var(--brand-500);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
.insight-item b {
  font-size: 12.5px;
}
.insight-item p {
  margin: 4px 0 6px;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-2);
}
.insight-action {
  border: 0;
  background: transparent;
  color: var(--brand-700);
  font-size: 11.5px;
  font-weight: 600;
  padding: 0;
  cursor: pointer;
}
.risk-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 18px;
}
.risk-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid transparent;
  transition: border-color 0.2s ease;
}
.risk-row:hover { border-color: var(--border-strong); }
.avatar {
  width: 34px;
  height: 34px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(109, 94, 248, 0.16), rgba(18, 160, 133, 0.16));
  color: var(--text-1);
  font-weight: 700;
  font-size: 13px;
}
.risk-main {
  flex: 1;
  min-width: 0;
}
.risk-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.risk-line b { font-size: 12.5px; }
.risk-tag {
  font-size: 10.5px;
  padding: 1px 6px;
  border-radius: 999px;
}
.risk-tag.high { background: rgba(244, 63, 94, 0.12); color: #be123c; }
.risk-tag.mid { background: rgba(245, 158, 11, 0.14); color: #b45309; }
.risk-main p {
  margin: 3px 0 5px;
  font-size: 11.5px;
  color: var(--text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.risk-bar {
  height: 4px;
  border-radius: 2px;
  background: var(--border);
  overflow: hidden;
}
.risk-bar span {
  display: block;
  height: 100%;
  border-radius: 2px;
  background: linear-gradient(90deg, #f59e0b, #12a085);
}
.risk-score {
  font-size: 17px;
  font-weight: 700;
  color: var(--text-1);
}
.risk-score small {
  font-size: 10px;
  color: var(--text-3);
  margin-left: 1px;
  font-weight: 500;
}
/* 干预方案卡：紫色柔光背景，与普通卡片区分 */
.plan-card {
  margin-top: 16px;
  padding: 20px 22px;
  background:
    radial-gradient(circle at 92% 0%, rgba(109, 94, 248, 0.12), transparent 45%),
    var(--bg-card);
  border-color: rgba(109, 94, 248, 0.3);
}
.plan-head {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}
.plan-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--brand-700);
  font-weight: 700;
  letter-spacing: 0.08em;
}
.plan-head h3 {
  margin: 8px 0 6px;
  font-size: 18px;
}
.plan-head p {
  margin: 0;
  max-width: 720px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
}
.plan-expected {
  display: flex;
  gap: 22px;
  align-items: center;
}
.plan-expected b {
  display: block;
  font-size: 20px;
  color: var(--brand-700);
}
.plan-expected span {
  font-size: 11px;
  color: var(--text-3);
}
.plan-steps {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin: 18px 0 14px;
}
.plan-step {
  display: flex;
  gap: 10px;
  padding: 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.step-no {
  width: 22px;
  height: 22px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-500);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
.plan-step b { font-size: 12.5px; }
.plan-step p {
  margin: 4px 0 6px;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-2);
}
.step-meta {
  display: flex;
  gap: 10px;
  font-size: 10.5px;
  color: var(--text-3);
}
.plan-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--border);
  flex-wrap: wrap;
}
/* 方案卡进出场过渡：淡入淡出 + 轻微上移 */
.plan-slide-enter-active,
.plan-slide-leave-active {
  transition: opacity 0.28s ease, transform 0.28s ease;
}
.plan-slide-enter-from,
.plan-slide-leave-to {
  opacity: 0;
  transform: translateY(12px);
}
/* 图谱卡全屏态：占满屏幕、取消圆角，画布高度自适应 */
.graph-card:fullscreen {
  display: flex;
  flex-direction: column;
  padding: 18px 22px;
  background: var(--bg-body);
  border-radius: 0;
}
.graph-card:fullscreen .kg-wrap {
  flex: 1;
  height: auto;
}
/* 响应式：1280px 以下 KPI 两列、各卡整行、方案步骤两列；720px 以下全部单列 */
@media (max-width: 1280px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .heat-card, .graph-card, .trend-card, .insight-card { grid-column: span 12; }
  .risk-list { grid-template-columns: 1fr; }
  .plan-steps { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 720px) {
  .kpi-row { grid-template-columns: 1fr; }
  .plan-steps { grid-template-columns: 1fr; }
  .kg-wrap { height: 300px; }
}
</style>
