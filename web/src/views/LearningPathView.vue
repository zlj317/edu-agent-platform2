<!--
  LearningPathView.vue — 个性化学习路径页
  页面用途：基于岗位目标与能力画像，为学员规划分阶段学习路径（阶段、检查点、资源、进度），
           并展示风险项与 Agent 路径说明。
  数据来源：GET pathApi.overview()（KPI、学员、岗位方向与目标岗位）；POST pathApi.plan()（生成路径）。
  主要交互：切换岗位方向、选择学员、填写学员/岗位/周期后生成路径、刷新数据。
-->
<template>
  <!-- 页面根容器：学习路径工作台 -->
  <div class="page page-wide path-page">
    <!-- 页面头部：在学路径/阶段达标率指标与刷新、生成路径操作 -->
    <PageHeader
      eyebrow="PERSONALIZED PATH"
      title="学习路径"
      subtitle="基于岗位目标与能力画像，为每位学员规划分阶段学习路径，并持续跟踪达成情况。"
    >
      <template #actions>
        <span class="stat-chip"><b>{{ ws.kpis?.[0]?.value || '-' }}</b> 在学路径</span>
        <span class="stat-chip"><b>{{ ws.kpis?.[2]?.value || '-' }}%</b> 阶段达标率</span>
        <el-button plain :loading="loading" @click="load">
          <el-icon><Refresh /></el-icon> 刷新
        </el-button>
        <el-button type="primary" :loading="generating" @click="generate">
          <el-icon><MagicStick /></el-icon> 生成个性化路径
        </el-button>
      </template>
    </PageHeader>

    <!-- KPI 行：按索引错峰入场 -->
    <div class="kpi-row">
      <div v-for="(k, i) in ws.kpis" :key="k.label" class="kpi-card card" :class="`tone-${k.tone}`" :style="{ animationDelay: `${i * 60}ms` }">
        <div class="kpi-top">
          <span class="kpi-icon"><el-icon><component :is="kpiIcon(k.label)" /></el-icon></span>
          <span class="kpi-delta" :class="k.tone">{{ k.delta }}</span>
        </div>
        <div class="kpi-value">{{ k.value }}<small>{{ k.unit }}</small></div>
        <div class="kpi-label">{{ k.label }}</div>
      </div>
    </div>

    <!-- 岗位方向卡：active 类表示当前目标岗位，点击切换并重新生成路径 -->
    <div class="track-strip">
      <button
        v-for="(t, i) in ws.tracks"
        :key="t.name"
        class="track-card"
        :class="{ active: form.target === t.name }"
        :style="{ animationDelay: `${i * 60}ms` }"
        @click="pickTarget(t.name)"
      >
        <div class="track-top">
          <span class="track-role">岗位方向</span>
          <span class="pill">{{ t.weeks }} 周</span>
        </div>
        <b>{{ t.name }}</b>
        <p>{{ t.core }}</p>
        <div class="track-foot">
          <div class="track-bar"><i :style="{ width: `${t.progress}%` }" /></div>
          <span>{{ t.learners }} 人 · {{ t.progress }}%</span>
        </div>
      </button>
    </div>

    <!-- 左右分栏：左侧在学学员列表，右侧路径配置与生成结果 -->
    <div class="path-grid">
      <!-- 在学学员卡：高/中风险用不同头像与标签配色，选中行高亮 -->
      <div class="card learners-card">
        <div class="card-head">
          <div>
            <div class="card-title">在学学员</div>
            <div class="card-sub">按风险优先，点击生成路径</div>
          </div>
          <span class="pill amber">{{ ws.learners?.length || 0 }} 人</span>
        </div>
        <div class="learner-list">
          <button
            v-for="l in ws.learners"
            :key="l.name"
            class="learner-row"
            :class="{ active: form.learner === l.name }"
            @click="pickLearner(l)"
          >
            <span class="avatar" :class="l.risk === '高' ? 'high' : l.risk === '中' ? 'mid' : ''">{{ l.name.slice(0, 1) }}</span>
            <div class="learner-main">
              <div class="learner-line">
                <b>{{ l.name }}</b>
                <span class="risk-tag" :class="l.risk === '高' ? 'high' : 'mid'">{{ l.risk }}风险</span>
              </div>
              <span class="learner-sub">{{ l.class }} · {{ l.target }}</span>
              <div class="learner-bar"><i :style="{ width: `${l.progress}%` }" /></div>
            </div>
            <span class="learner-progress">{{ l.progress }}%</span>
          </button>
        </div>
      </div>

      <!-- 右栏：路径参数卡 + 路径结果卡 -->
      <div class="right-col">
        <!-- 目标配置卡：学员、目标岗位、周期三个字段 + 生成按钮 -->
        <div class="card target-card">
          <div class="target-form">
            <div class="tf-item">
              <label>学员</label>
              <el-input v-model="form.learner" />
            </div>
            <div class="tf-item">
              <label>目标岗位</label>
              <el-select v-model="form.target">
                <el-option v-for="t in ws.targets" :key="t" :label="t" :value="t" />
              </el-select>
            </div>
            <div class="tf-item">
              <label>周期 <b class="range-val">{{ form.weeks }} 周</b></label>
              <el-slider v-model="form.weeks" :min="4" :max="16" :step="1" :show-tooltip="false" />
            </div>
            <el-button type="primary" class="tf-btn" :loading="generating" @click="generate">
              <el-icon><MagicStick /></el-icon> 生成
            </el-button>
          </div>
        </div>

        <!-- 路径结果卡：生成中显示遮罩；plan 为空时显示空态引导 -->
        <div v-loading="generating" element-loading-text="Agent 正在规划路径…" class="card plan-card">
          <template v-if="plan">
            <!-- 路径头部：学员/周期/进度信息 + 能力画像雷达图 -->
            <div class="plan-head">
              <div>
                <div class="plan-eyebrow"><span class="dot pulse" /> 个性化学习路径 · {{ plan.target }}</div>
                <h2>{{ plan.learner }} · {{ plan.className }}</h2>
                <div class="plan-meta">
                  <span>周期 {{ plan.weeks }} 周</span>
                  <span>当前进度 {{ plan.progress }}%</span>
                  <span>{{ plan.stages?.length }} 个阶段</span>
                  <span class="mono dim">{{ plan.generatedAt }}</span>
                </div>
              </div>
              <div class="plan-side">
                <ChartBox :option="radarOption" :height="176" />
              </div>
            </div>

            <!-- 阶段时间线：done/current 类区分完成与进行中状态，连接线仅在非末节点绘制 -->
            <div class="stage-line">
              <div
                v-for="(s, i) in plan.stages"
                :key="s.index"
                class="stage-item"
                :class="{ done: s.progress >= 100, current: s.progress > 0 && s.progress < 100 }"
                :style="{ animationDelay: `${i * 70}ms` }"
              >
                <div class="stage-rail">
                  <span class="stage-node">{{ s.index }}</span>
                  <i v-if="i < plan.stages.length - 1" class="stage-connector" />
                </div>
                <div class="stage-body">
                  <div class="stage-top">
                    <b>{{ s.name }}</b>
                    <span class="pill">第 {{ s.startWeek }} 周起 · {{ s.weeks }} 周</span>
                    <span class="stage-state" :class="s.progress >= 100 ? 'done' : s.progress > 0 ? 'current' : ''">
                      {{ s.progress >= 100 ? '已完成' : s.progress > 0 ? '进行中' : '待开始' }}
                    </span>
                  </div>
                  <p class="stage-goal">{{ s.goal }}</p>
                  <div class="stage-res">
                    <span v-for="r in s.resources" :key="r">{{ r }}</span>
                  </div>
                  <div class="stage-foot">
                    <span class="checkpoint"><el-icon><Flag /></el-icon>{{ s.checkpoint }}</span>
                    <div class="stage-bar"><i :style="{ width: `${s.progress}%` }" /></div>
                    <span class="stage-pct">{{ s.progress }}%</span>
                  </div>
                </div>
              </div>
            </div>

            <!-- 风险提示：高风险红色、中风险橙色 -->
            <div class="risk-grid">
              <div v-for="r in plan.risks" :key="r.title" class="risk-box" :class="r.level === '高' ? 'high' : 'mid'">
                <div class="risk-title">
                  <el-icon><WarningFilled /></el-icon>
                  <b>{{ r.title }}</b>
                  <span class="pill">{{ r.level }}</span>
                </div>
                <p>{{ r.detail }}</p>
              </div>
            </div>

            <!-- Agent 路径说明 -->
            <div class="ai-box">
              <div class="ai-head"><el-icon><MagicStick /></el-icon> Agent 路径说明</div>
              <ul><li v-for="n in plan.aiNotes" :key="n">{{ n }}</li></ul>
            </div>
          </template>
          <!-- 空态：未生成路径时的引导 -->
          <div v-else class="plan-empty">
            <el-icon><Guide /></el-icon>
            <h3>选择学员与目标岗位</h3>
            <p>Agent 将依据能力画像生成分阶段学习路径与检查点。</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import ChartBox from '@/components/ChartBox.vue'
import { pathApi } from '@/api'

// 工作区数据：kpis/learners/tracks/targets，初始给空结构
const ws = ref<any>({ kpis: [], learners: [], tracks: [], targets: [] })
// 当前生成的路径方案（null 时展示空态）
const plan = ref<any>(null)
// 工作区加载中标记（刷新按钮）
const loading = ref(false)
// 路径生成中标记（按钮 loading 与结果卡遮罩）
const generating = ref(false)

// 路径参数：learner/className 为学员信息，target 为目标岗位，weeks 为周期
const form = reactive({
  learner: '王雨辰',
  className: '数控 2302',
  target: '数控工艺员',
  weeks: 8
})

/** 能力画像雷达图配置：指标来自 plan.radar，无数据时用空指标兜底 */
const radarOption = computed(() => {
  const r = plan.value?.radar || { indicators: [], values: [] }
  return {
    radar: {
      indicator: (r.indicators || []).map((name: string) => ({ name, max: 100 })),
      radius: '62%',
      center: ['50%', '54%'],
      axisName: { color: '#64748b', fontSize: 10 },
      splitLine: { lineStyle: { color: 'rgba(100,116,139,0.16)' } },
      splitArea: { areaStyle: { color: ['rgba(18,160,133,0.03)', 'rgba(109,94,248,0.04)'] } },
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.2)' } }
    },
    series: [
      {
        type: 'radar',
        symbolSize: 4,
        data: [
          {
            value: r.values,
            name: '能力画像',
            areaStyle: { color: 'rgba(18,160,133,0.18)' },
            lineStyle: { color: '#12a085', width: 2 },
            itemStyle: { color: '#12a085' }
          }
        ]
      }
    ]
  }
})

/**
 * KPI 图标映射
 * 入参：label —— KPI 文案
 * 返回：Element Plus 图标名，按关键词匹配，未命中回退 Warning
 */
function kpiIcon(label: string) {
  if (label.includes('路径')) return 'Guide'
  if (label.includes('完成度')) return 'TrendCharts'
  if (label.includes('达标')) return 'Flag'
  return 'Warning'
}

/**
 * 加载路径工作区
 * 返回：Promise<void>
 * 状态变化：loading 控制刷新按钮；成功后写入 ws，若尚未选择目标岗位则回填第一个可选项
 */
async function load() {
  loading.value = true
  try {
    ws.value = await pathApi.overview()
    if (!form.target && ws.value.targets?.length) form.target = ws.value.targets[0]
  } catch (e: any) {
    ElMessage.error(e?.message || '路径数据加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 生成个性化学习路径
 * 入参：无（取 form 参数提交）
 * 返回：Promise<void>
 * 状态变化：generating 控制按钮与遮罩；成功后写入 plan 并提示，失败弹出错误
 */
async function generate() {
  generating.value = true
  try {
    plan.value = await pathApi.plan({ ...form })
    ElMessage.success('学习路径已生成')
  } catch (e: any) {
    ElMessage.error(e?.message || '路径生成失败')
  } finally {
    generating.value = false
  }
}

/**
 * 选择学员
 * 入参：l —— 学员记录（name/class/target/progress 等）
 * 逻辑：回填学员姓名、班级与目标岗位后立即生成路径
 */
function pickLearner(l: any) {
  form.learner = l.name
  form.className = l.class
  form.target = l.target
  generate()
}

/**
 * 选择岗位方向
 * 入参：name —— 岗位名称
 * 逻辑：更新目标岗位并立即重新生成路径
 */
function pickTarget(name: string) {
  form.target = name
  generate()
}

// 挂载：加载工作区数据后，按默认参数自动生成一条路径
onMounted(async () => {
  await load()
  await generate()
})
</script>

<style scoped>
/* 学习路径页样式：KPI + 岗位方向 + 学员/路径分栏 */
/* 页面整体入场：淡入并轻微上移 */
.path-page {
  animation: page-in 0.45s ease both;
}
/* 页面入场关键帧 */
@keyframes page-in {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: none; }
}
.stat-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 30px;
  padding: 0 12px;
  border-radius: 9px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  font-size: 11.5px;
  color: var(--text-3);
}
.stat-chip b { color: var(--text-1); font-size: 13px; }
/* KPI 行：四列等宽栅格 */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}
/* KPI 卡入场动画与右下角柔光装饰 */
.kpi-card {
  position: relative;
  padding: 14px 16px 12px;
  overflow: hidden;
  animation: kpi-in 0.45s ease both;
}
/* KPI 卡入场关键帧：自下而上淡入 */
@keyframes kpi-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
.kpi-card::after {
  content: '';
  position: absolute;
  inset: auto -30px -40px auto;
  width: 110px;
  height: 110px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.12), transparent 70%);
}
.kpi-card.tone-warn::after {
  background: radial-gradient(circle, rgba(245, 158, 11, 0.14), transparent 70%);
}
.kpi-top { display: flex; align-items: center; justify-content: space-between; }
.kpi-icon {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 14px;
}
.kpi-delta { font-size: 10.5px; color: #0f766e; }
.kpi-delta.warn { color: #b45309; }
.kpi-value {
  margin-top: 10px;
  font-size: 24px;
  font-weight: 720;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.kpi-value small { margin-left: 3px; font-size: 11px; font-weight: 500; color: var(--text-3); }
.kpi-label { margin-top: 2px; font-size: 11.5px; color: var(--text-3); }
/* 岗位方向横排：四列等宽 */
.track-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
/* 岗位卡：错峰入场，悬停上浮；active 为当前目标岗位 */
.track-card {
  text-align: left;
  padding: 13px 14px 12px;
  border-radius: 14px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  cursor: pointer;
  transition: border-color 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
  animation: card-in 0.45s ease both;
}
/* 岗位卡入场关键帧 */
@keyframes card-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
.track-card:hover {
  transform: translateY(-2px);
  border-color: var(--brand-300);
  box-shadow: var(--shadow-md);
}
/* 岗位卡选中态：品牌描边 + 浅绿渐变底 */
.track-card.active {
  border-color: var(--brand-500);
  background: linear-gradient(160deg, var(--brand-50), var(--bg-card) 62%);
}
.track-top { display: flex; align-items: center; justify-content: space-between; }
.track-role { font-size: 10px; letter-spacing: 0.08em; color: var(--text-3); }
.track-card > b { display: block; margin-top: 5px; font-size: 14px; }
.track-card > p { margin: 3px 0 9px; font-size: 11px; color: var(--text-3); }
.track-foot { display: flex; align-items: center; gap: 8px; }
.track-bar {
  flex: 1;
  height: 5px;
  border-radius: 4px;
  background: var(--bg-soft);
  overflow: hidden;
}
.track-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #12a085, #38bdf8);
}
.track-foot span { font-size: 10px; color: var(--text-3); white-space: nowrap; }
/* 路径区栅格：左栏固定 330px 学员列表，右栏自适应 */
.path-grid {
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
/* 学员卡：吸附顶部，右栏长内容滚动时保持可见 */
.learners-card { padding: 16px 14px 12px; position: sticky; top: 12px; }
.learner-list { display: grid; gap: 5px; margin-top: 4px; }
.learner-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 9px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease;
}
.learner-row:hover { background: var(--bg-soft); }
.learner-row.active {
  background: var(--brand-50);
  border-color: var(--brand-300);
}
.avatar {
  width: 32px;
  height: 32px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 12px;
  font-weight: 650;
}
.avatar.high { background: rgba(244, 63, 94, 0.1); color: #be123c; }
.avatar.mid { background: rgba(245, 158, 11, 0.12); color: #b45309; }
.learner-main { flex: 1; min-width: 0; }
.learner-line { display: flex; align-items: center; gap: 6px; }
.learner-line b { font-size: 12px; }
.risk-tag {
  font-size: 9.5px;
  padding: 1px 5px;
  border-radius: 4px;
  background: rgba(245, 158, 11, 0.12);
  color: #b45309;
}
.risk-tag.high { background: rgba(244, 63, 94, 0.1); color: #be123c; }
.learner-sub { display: block; margin: 2px 0 4px; font-size: 10px; color: var(--text-3); }
.learner-bar {
  height: 4px;
  border-radius: 4px;
  background: var(--bg-soft);
  overflow: hidden;
}
.learner-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #12a085, #38bdf8);
}
.learner-progress { font-size: 10.5px; color: var(--text-2); font-variant-numeric: tabular-nums; }
.right-col { display: grid; gap: 14px; }
.target-card { padding: 12px 16px; }
.target-form {
  display: grid;
  grid-template-columns: 1fr 1fr 1.2fr auto;
  gap: 12px;
  align-items: end;
}
.tf-item label {
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 5px;
}
.range-val { color: var(--brand-700); }
.tf-btn { height: 32px; }
/* 路径结果卡：最小高度保证遮罩与空态不塌陷 */
.plan-card { padding: 18px 20px 16px; min-height: 560px; }
.plan-head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--border);
}
.plan-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 10.5px;
  letter-spacing: 0.07em;
  color: var(--brand-700);
  font-weight: 600;
}
.plan-head h2 { margin: 5px 0 6px; font-size: 19px; }
.plan-meta { display: flex; flex-wrap: wrap; gap: 6px 12px; font-size: 11.5px; color: var(--text-3); }
.plan-side { width: 240px; flex: none; }
.stage-line { display: grid; gap: 2px; margin-top: 14px; }
/* 阶段条目：按行内 animationDelay 错峰自左滑入 */
.stage-item {
  display: flex;
  gap: 12px;
  animation: stage-in 0.4s ease both;
}
/* 阶段入场关键帧：X 轴 -6px → 0 */
@keyframes stage-in {
  from { opacity: 0; transform: translateX(-6px); }
  to { opacity: 1; transform: none; }
}
.stage-rail {
  width: 24px;
  flex: none;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.stage-node {
  width: 24px;
  height: 24px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  border: 1px dashed var(--border-strong);
  background: var(--bg-card);
  font-size: 11px;
  font-weight: 700;
  color: var(--text-3);
}
/* 阶段节点状态：done 实心绿、current 浅绿底 + 外发光，connector 用重复渐变画虚线 */
.stage-item.done .stage-node {
  border: 1px solid #12a085;
  background: #12a085;
  color: #fff;
}
.stage-item.current .stage-node {
  border: 1px solid var(--brand-500);
  background: var(--brand-50);
  color: var(--brand-700);
  box-shadow: 0 0 0 4px rgba(18, 160, 133, 0.12);
}
.stage-connector {
  flex: 1;
  width: 1px;
  min-height: 18px;
  background: repeating-linear-gradient(to bottom, var(--border-strong) 0 4px, transparent 4px 8px);
  margin: 4px 0;
}
.stage-body {
  flex: 1;
  min-width: 0;
  padding: 0 0 14px;
}
.stage-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.stage-top b { font-size: 13.5px; }
.stage-state {
  font-size: 10px;
  padding: 1.5px 6px;
  border-radius: 5px;
  background: var(--bg-soft);
  color: var(--text-3);
}
.stage-state.done { background: rgba(18, 160, 133, 0.1); color: #0f766e; }
.stage-state.current { background: rgba(109, 94, 248, 0.1); color: #5b4dd6; }
.stage-goal { margin: 5px 0 7px; font-size: 12px; color: var(--text-2); line-height: 1.55; }
.stage-res { display: flex; flex-wrap: wrap; gap: 5px; }
.stage-res span {
  font-size: 10px;
  padding: 2px 7px;
  border-radius: 5px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  color: var(--text-3);
}
.stage-foot { display: flex; align-items: center; gap: 10px; margin-top: 8px; }
.checkpoint {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 10.5px;
  color: var(--text-2);
}
.checkpoint .el-icon { color: var(--brand-600); }
.stage-bar {
  flex: 1;
  max-width: 160px;
  height: 4px;
  border-radius: 4px;
  background: var(--bg-soft);
  overflow: hidden;
}
.stage-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #12a085, #38bdf8);
}
.stage-pct { font-size: 10px; color: var(--text-3); width: 28px; text-align: right; }
.risk-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 4px; }
/* 风险提示框：默认橙色，high 类转为红色 */
.risk-box {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid rgba(245, 158, 11, 0.26);
  background: rgba(245, 158, 11, 0.05);
}
.risk-box.high {
  border-color: rgba(244, 63, 94, 0.26);
  background: rgba(244, 63, 94, 0.05);
}
.risk-title { display: flex; align-items: center; gap: 6px; }
.risk-title .el-icon { color: #d97706; font-size: 13px; }
.risk-box.high .risk-title .el-icon { color: #e11d48; }
.risk-title b { font-size: 11.5px; }
.risk-title .pill { margin-left: auto; }
.risk-box p { margin: 5px 0 0; font-size: 11px; line-height: 1.6; color: var(--text-2); }
.ai-box {
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(109, 94, 248, 0.08), rgba(18, 160, 133, 0.06));
  border: 1px dashed rgba(109, 94, 248, 0.28);
}
.ai-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 650;
  color: var(--violet-700, #5b4dd6);
  margin-bottom: 6px;
}
.ai-box ul { margin: 0; padding-left: 16px; }
.ai-box li { font-size: 12px; line-height: 1.7; color: var(--text-2); }
.plan-empty {
  min-height: 440px;
  display: grid;
  place-content: center;
  text-align: center;
  color: var(--text-3);
}
.plan-empty .el-icon { font-size: 42px; color: var(--brand-400); }
.plan-empty h3 { margin: 12px 0 6px; color: var(--text-1); }
.plan-empty p { margin: 0; font-size: 12.5px; }
/* 响应式：1280px 以下单栏、取消吸附、参数两列；720px 以下 KPI/岗位两列、其余单列 */
@media (max-width: 1280px) {
  .path-grid { grid-template-columns: 1fr; }
  .learners-card { position: static; }
  .target-form { grid-template-columns: 1fr 1fr; }
}
@media (max-width: 720px) {
  .kpi-row,
  .track-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .risk-grid,
  .target-form { grid-template-columns: 1fr; }
  .plan-head { flex-direction: column; }
  .plan-side { width: 100%; }
}
/* 无障碍：减少动效偏好下关闭页面、KPI、岗位卡与阶段入场动画 */
@media (prefers-reduced-motion: reduce) {
  .path-page,
  .kpi-card,
  .track-card,
  .stage-item { animation: none; }
}
</style>
