<!--
  AssessmentView.vue — 智能组卷与模拟批改页
  页面用途：按知识点与难度梯度自动组卷，展示试卷蓝图与题目；支持一键模拟批改，
           输出得分环、错因分布、知识点正确率、逐题批改与讲评建议。
  数据来源：GET assessmentApi.workspace()（KPI、知识点掌握度、最近试卷）；
           POST assessmentApi.paper()（生成试卷）；POST assessmentApi.grade()（模拟批改）。
  主要交互：多选知识点、难度/时长/题量配置、生成试卷、展开/收起题目、模拟批改、刷新。
-->
<template>
  <!-- 页面根容器：智能组卷工作台 -->
  <div class="page page-wide assessment">
    <!-- 页面头部：本月组卷/批改准确率指标与刷新、智能组卷操作 -->
    <PageHeader
      eyebrow="SMART ASSESSMENT"
      title="智能组卷"
      subtitle="按知识点与难度梯度自动组卷，支持一键模拟批改、错因归因与讲评建议生成。"
    >
      <template #actions>
        <span class="stat-chip"><b>{{ ws.stats?.papers || '-' }}</b> 本月组卷</span>
        <span class="stat-chip"><b>{{ ws.stats?.accuracy || '-' }}%</b> 批改准确率</span>
        <el-button plain :loading="loading" @click="load">
          <el-icon><Refresh /></el-icon> 刷新
        </el-button>
        <el-button type="primary" :loading="generating" @click="buildPaper">
          <el-icon><Tickets /></el-icon> 智能组卷
        </el-button>
      </template>
    </PageHeader>

    <!-- KPI 行：按索引错峰入场，图标由 kpiIcon 按文案动态映射 -->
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

    <!-- 左右分栏：左侧组卷参数与统计，右侧试卷预览与批改结果 -->
    <div class="assess-grid">
      <!-- 组卷参数卡：知识点多选、难度/时长/题量、掌握度与最近试卷 -->
      <div class="card config-card">
        <div class="card-head">
          <div>
            <div class="card-title">组卷参数</div>
            <div class="card-sub">知识点覆盖优先，难度梯度递进</div>
          </div>
          <span class="pill brand"><i class="dot pulse" /> 题库在线</span>
        </div>

        <!-- 知识点多选：active 类表示已选，点击在 form.knowledge 中增删 -->
        <div class="field">
          <label>知识点（可多选）</label>
          <div class="kp-chips">
            <button
              v-for="k in ws.knowledgePoints"
              :key="k.name"
              class="kp-chip"
              :class="{ active: form.knowledge.includes(k.name) }"
              @click="toggleKnowledge(k.name)"
            >
              {{ k.name }}
              <span>{{ k.mastery }}</span>
            </button>
          </div>
          <div class="tiny dim mt-6">不选则为综合组卷，覆盖全部知识点</div>
        </div>

        <div class="field-row">
          <div class="field">
            <label>难度倾向</label>
            <el-select v-model="form.difficulty">
              <el-option label="均衡" value="均衡" />
              <el-option label="基础为主" value="基础为主" />
              <el-option label="挑战为主" value="挑战为主" />
            </el-select>
          </div>
          <div class="field">
            <label>考试时长</label>
            <el-select v-model="form.duration">
              <el-option :value="30" label="30 分钟" />
              <el-option :value="45" label="45 分钟" />
              <el-option :value="60" label="60 分钟" />
              <el-option :value="90" label="90 分钟" />
            </el-select>
          </div>
        </div>

        <div class="field">
          <label>题量 <b class="range-val">{{ form.count }} 题</b></label>
          <el-slider v-model="form.count" :min="5" :max="20" :step="1" :show-tooltip="false" />
        </div>

        <el-button class="gen-btn" type="primary" :loading="generating" @click="buildPaper">
          <el-icon><MagicStick /></el-icon> 生成试卷
        </el-button>

        <!-- 知识点掌握度：进度条宽度按 mastery 设置，低于 75 使用 weak 警示色 -->
        <div class="kp-stats">
          <div class="kp-stats-title">知识点掌握度</div>
          <div v-for="k in ws.knowledgePoints" :key="`s-${k.name}`" class="kp-stat-row">
            <span>{{ k.name }}</span>
            <div class="kp-stat-bar"><i :style="{ width: `${k.mastery}%` }" :class="{ weak: k.mastery < 75 }" /></div>
            <b>{{ k.mastery }}</b>
          </div>
        </div>

        <!-- 最近试卷：按状态（已批改/未批改）切换徽标配色 -->
        <div class="recent">
          <div class="recent-title">最近试卷</div>
          <div v-for="r in ws.recent" :key="r.name" class="recent-row">
            <div>
              <b>{{ r.name }}</b>
              <span>{{ r.count }} 题 · 均分 {{ r.avg }} · {{ r.time }}</span>
            </div>
            <span class="pill" :class="r.status === '已批改' ? 'brand' : 'amber'">{{ r.status }}</span>
          </div>
        </div>
      </div>

      <!-- 右栏：试卷卡（组卷中显示遮罩）+ 批改结果卡 -->
      <div class="right-col">
        <div v-loading="generating" element-loading-text="Agent 正在组卷…" class="card paper-card">
          <template v-if="paper">
            <!-- 试卷头部：标题、题量/总分/时长/难度元信息与展开、批改操作 -->
          <div class="paper-head">
              <div>
                <div class="paper-eyebrow"><span class="dot pulse" /> AI 组卷 · {{ paper.paperId }}</div>
                <h2>{{ paper.title }}</h2>
                <div class="paper-meta">
                  <span>{{ paper.count }} 题</span>
                  <span>总分 {{ paper.totalScore }}</span>
                  <span>{{ paper.duration }} 分钟</span>
                  <span>{{ paper.difficulty }}</span>
                  <span class="mono dim">{{ paper.generatedAt }}</span>
                </div>
              </div>
              <div class="paper-actions">
                <el-button size="small" plain @click="showAll = !showAll">
                  {{ showAll ? '收起题目' : '展开全部' }}
                </el-button>
                <el-button size="small" type="primary" :loading="grading" @click="grade">
                  <el-icon><Finished /></el-icon> 模拟批改
                </el-button>
              </div>
            </div>

            <!-- 试卷蓝图：各题型题量/分值 + 覆盖知识点 -->
            <div class="blueprint">
              <div v-for="b in paper.blueprint" :key="b.type" class="bp-item">
                <span class="bp-type">{{ b.type }}</span>
                <b>{{ b.count }} 题</b>
                <span class="dim">{{ b.score }} 分</span>
              </div>
              <div class="bp-cover">
                覆盖 <b>{{ paper.coveredKnowledge?.length }}</b> 个知识点：
                <span v-for="k in paper.coveredKnowledge" :key="k" class="pill">{{ k }}</span>
              </div>
            </div>

            <!-- 题目列表：visibleQuestions 控制展开/收起，题目按索引错峰入场 -->
            <div class="q-list">
              <div v-for="(q, i) in visibleQuestions" :key="q.no" class="q-item" :style="{ animationDelay: `${i * 30}ms` }">
                <div class="q-no">{{ q.no }}</div>
                <div class="q-body">
                  <div class="q-tags">
                    <span class="pill brand">{{ q.type }}</span>
                    <span class="pill" :class="q.difficulty === '基础' ? 'cyan' : q.difficulty === '进阶' ? 'violet' : 'amber'">{{ q.difficulty }}</span>
                    <span class="tiny dim">{{ q.knowledge }} · {{ q.score }} 分</span>
                  </div>
                  <p class="q-stem">{{ q.stem }}</p>
                  <div v-if="q.options?.length" class="q-options">
                    <span v-for="o in q.options" :key="o">{{ o }}</span>
                  </div>
                  <div v-else class="q-options short"><span>主观题 · 由 AI 依据评分要点批改</span></div>
                </div>
              </div>
            </div>
            <div v-if="!showAll && paper.questions.length > 6" class="q-more">
              <el-button text type="primary" @click="showAll = true">展开其余 {{ paper.questions.length - 6 }} 道题</el-button>
            </div>
            <div class="paper-tips">
              <el-icon><InfoFilled /></el-icon>
              <span>{{ paper.tips?.[0] }}</span>
            </div>
          </template>
          <!-- 空态：尚未生成试卷时的引导 -->
          <div v-else class="paper-empty">
            <el-icon><Tickets /></el-icon>
            <h3>配置参数后生成试卷</h3>
            <p>Agent 将按知识点覆盖与难度梯度自动选题。</p>
          </div>
        </div>

        <!-- 批改结果卡：result 存在时以滑入过渡展示 -->
        <transition name="result-slide">
          <div v-if="result" class="card result-card">
            <!-- 得分区：SVG 环形进度条按 score/100 计算 dasharray，颜色由 scoreColor 分级 -->
            <div class="result-head">
              <div class="score-block">
                <svg viewBox="0 0 120 120" class="score-ring">
                  <circle cx="60" cy="60" r="50" class="ring-bg" />
                  <circle
                    cx="60"
                    cy="60"
                    r="50"
                    class="ring-fg"
                    :stroke="scoreColor"
                    :stroke-dasharray="`${(result.score / 100) * 314} 314`"
                  />
                </svg>
                <div class="score-inner">
                  <b>{{ result.score }}</b>
                  <span>{{ result.level }}</span>
                </div>
              </div>
              <div class="result-meta">
                <div class="result-eyebrow"><span class="dot pulse" /> AI 批改完成 · {{ result.gradedAt }}</div>
                <h3>本次得分 {{ result.earned }} / {{ result.total }} 分</h3>
                <p>
                  正确率 <b>{{ result.accuracy }}%</b> · 答对 <b>{{ result.correctCount }}</b> 题 · 用时 {{ result.timeSpent }} ·
                  超过班级 <b>{{ result.beatRate }}%</b> 的同学
                </p>
                <div class="result-pills">
                  <span class="pill brand">班级均分 {{ result.classAvg }}</span>
                  <span class="pill violet">错因 {{ result.errorTypes?.length }} 类</span>
                  <span class="pill amber">待讲评 {{ wrongCount }} 题</span>
                </div>
              </div>
            </div>

            <!-- 双栏统计：错因分布（错误率放大 2.2 倍便于对比）+ 知识点正确率 -->
            <div class="result-grid">
              <div class="result-block">
                <div class="result-title">错因分布</div>
                <div v-for="e in result.errorTypes" :key="e.name" class="err-row">
                  <span class="err-name">{{ e.name }}</span>
                  <div class="err-bar"><i :style="{ width: `${Math.min(100, e.ratio * 2.2)}%` }" /></div>
                  <b>{{ e.count }} 题</b>
                </div>
                <div v-if="!result.errorTypes?.length" class="tiny dim">本次全部答对，无需归因。</div>
              </div>
              <div class="result-block">
                <div class="result-title">知识点正确率</div>
                <div v-for="k in result.knowledge" :key="k.name" class="kp-rate-row">
                  <span>{{ k.name }}</span>
                  <div class="kp-rate-bar">
                    <i :style="{ width: `${k.rate}%` }" :class="{ weak: k.rate < 70 }" />
                  </div>
                  <b>{{ k.rate }}%</b>
                </div>
              </div>
            </div>

            <!-- 逐题批改：可滚动列表，错题加 wrong 类高亮并展示解析 -->
            <div class="wrong-list">
              <div class="result-title">逐题批改</div>
              <div class="wrong-scroll">
                <div v-for="it in result.items" :key="it.no" class="wrong-row" :class="{ wrong: !it.correct }">
                  <span class="w-no">{{ it.no }}</span>
                  <span class="w-icon"><el-icon><component :is="it.correct ? 'CircleCheck' : 'CircleClose'" /></el-icon></span>
                  <div class="w-main">
                    <b>{{ it.stem }}</b>
                    <span>
                      你的答案：{{ it.studentAnswer }}
                      <template v-if="!it.correct"> · 正确答案：{{ it.answer }}</template>
                    </span>
                    <p v-if="!it.correct">{{ it.analysis }}</p>
                  </div>
                  <span class="w-score">+{{ it.earned }}</span>
                </div>
              </div>
            </div>

            <!-- AI 讲评建议 -->
            <div class="ai-box">
              <div class="ai-head"><el-icon><MagicStick /></el-icon> 讲评建议</div>
              <ul><li v-for="s in result.suggestions" :key="s">{{ s }}</li></ul>
            </div>
          </div>
        </transition>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { assessmentApi } from '@/api'

// 工作区数据：kpis/knowledgePoints/recent/stats，初始给空结构
const ws = ref<any>({ kpis: [], knowledgePoints: [], recent: [], stats: {} })
// 当前试卷（null 时展示空态）
const paper = ref<any>(null)
// 批改结果（null 时结果卡隐藏）
const result = ref<any>(null)
// 工作区加载中标记（刷新按钮）
const loading = ref(false)
// 组卷中标记（按钮 loading 与试卷卡遮罩）
const generating = ref(false)
// 批改中标记（模拟批改按钮 loading）
const grading = ref(false)
// 是否展开全部题目；false 时只显示前 6 题
const showAll = ref(false)

// 组卷参数：knowledge 为已选知识点数组，其余为难度/题量/时长
const form = reactive({
  knowledge: [] as string[],
  difficulty: '均衡',
  count: 12,
  duration: 45
})

/** 当前可见题目：showAll 为 true 返回全部，否则截取前 6 题 */
const visibleQuestions = computed(() => {
  const list = paper.value?.questions || []
  return showAll.value ? list : list.slice(0, 6)
})

/** 待讲评题数：统计批改结果中未答对的题目数量 */
const wrongCount = computed(() => (result.value?.items || []).filter((i: any) => !i.correct).length)

/** 得分环颜色：按分数区间返回绿/紫/橙/红四档主题色 */
const scoreColor = computed(() => {
  const s = result.value?.score ?? 0
  if (s >= 90) return '#12a085'
  if (s >= 80) return '#6d5ef8'
  if (s >= 60) return '#f59e0b'
  return '#f43f5e'
})

/**
 * KPI 图标映射
 * 入参：label —— KPI 文案
 * 返回：Element Plus 图标名，按关键词匹配，未命中回退 Bell
 */
function kpiIcon(label: string) {
  if (label.includes('题库')) return 'Collection'
  if (label.includes('组卷')) return 'Tickets'
  if (label.includes('批改')) return 'Finished'
  return 'Bell'
}

/**
 * 切换知识点选中状态
 * 入参：name —— 知识点名称
 * 逻辑：已选中则从 form.knowledge 移除，否则加入（就地修改响应式数组）
 */
function toggleKnowledge(name: string) {
  const idx = form.knowledge.indexOf(name)
  if (idx >= 0) form.knowledge.splice(idx, 1)
  else form.knowledge.push(name)
}

/**
 * 加载组卷工作区
 * 返回：Promise<void>
 * 状态变化：loading 控制刷新按钮；失败弹出错误，finally 复位
 */
async function load() {
  loading.value = true
  try {
    ws.value = await assessmentApi.workspace()
  } catch (e: any) {
    ElMessage.error(e?.message || '组卷数据加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 智能组卷
 * 入参：无（使用 form 参数与后端组卷）
 * 返回：Promise<void>
 * 状态变化：generating 控制按钮与遮罩；成功后写入 paper，并清空旧批改结果、收起题目列表
 */
async function buildPaper() {
  generating.value = true
  try {
    paper.value = await assessmentApi.paper({ ...form })
    result.value = null
    showAll.value = false
    ElMessage.success('试卷已生成')
  } catch (e: any) {
    ElMessage.error(e?.message || '组卷失败')
  } finally {
    generating.value = false
  }
}

/**
 * 模拟批改
 * 前置条件：必须先有试卷
 * 返回：Promise<void>
 * 状态变化：grading 控制按钮；成功后写入 result 触发结果卡滑入，失败提示错误
 */
async function grade() {
  if (!paper.value) return
  grading.value = true
  try {
    result.value = await assessmentApi.grade({ paperId: paper.value.paperId })
    ElMessage.success('AI 批改完成')
  } catch (e: any) {
    ElMessage.error(e?.message || '批改失败')
  } finally {
    grading.value = false
  }
}

// 挂载：先加载工作区，再按默认参数自动生成一份试卷
onMounted(async () => {
  await load()
  await buildPaper()
})
</script>

<style scoped>
/* 组卷页样式：左参数栏 + 右试卷/批改结果 */
/* 页面整体入场：淡入并轻微上移 */
.assessment {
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
.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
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
.kpi-value small {
  margin-left: 3px;
  font-size: 11px;
  font-weight: 500;
  color: var(--text-3);
}
.kpi-label { margin-top: 2px; font-size: 11.5px; color: var(--text-3); }
/* 组卷区栅格：左栏固定 330px，右栏自适应 */
.assess-grid {
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
/* 参数卡：吸附顶部，右侧长内容滚动时保持可见 */
.config-card {
  padding: 16px;
  position: sticky;
  top: 12px;
}
.field { margin-bottom: 12px; }
.field > label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 6px;
}
.range-val { color: var(--brand-700); font-size: 12px; }
.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.kp-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.kp-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 9px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
  font-size: 11.5px;
  color: var(--text-2);
  cursor: pointer;
  transition: all 0.18s ease;
}
.kp-chip span {
  font-size: 10px;
  color: var(--text-3);
}
.kp-chip:hover { border-color: var(--brand-300); }
/* 知识点标签选中态 */
.kp-chip.active {
  background: var(--brand-50);
  border-color: var(--brand-500);
  color: var(--brand-700);
  font-weight: 600;
}
.gen-btn { width: 100%; margin-top: 2px; }
.kp-stats {
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px dashed var(--border);
}
.kp-stats-title,
.recent-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 8px;
}
.kp-stat-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 11px;
  color: var(--text-3);
}
.kp-stat-row > span { width: 56px; flex: none; }
.kp-stat-bar {
  flex: 1;
  height: 5px;
  border-radius: 4px;
  background: var(--bg-soft);
  overflow: hidden;
}
.kp-stat-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #12a085, #38bdf8);
}
.kp-stat-bar i.weak { background: linear-gradient(90deg, #f59e0b, #f43f5e); }
.kp-stat-row b { width: 24px; text-align: right; color: var(--text-2); font-size: 11px; }
.recent {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--border);
}
.recent-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 7px 0;
}
.recent-row b { display: block; font-size: 11.5px; color: var(--text-1); font-weight: 600; }
.recent-row span { display: block; margin-top: 2px; font-size: 10.5px; color: var(--text-3); }
.right-col {
  display: grid;
  gap: 16px;
}
.paper-card { padding: 18px 20px 14px; }
.paper-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--border);
}
.paper-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 11px;
  letter-spacing: 0.07em;
  color: var(--brand-700);
  font-weight: 600;
}
.paper-head h2 {
  margin: 5px 0 6px;
  font-size: 18px;
  letter-spacing: -0.02em;
}
.paper-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  font-size: 11.5px;
  color: var(--text-3);
}
.paper-actions { display: flex; gap: 6px; flex: none; }
.blueprint {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 0;
  border-bottom: 1px dashed var(--border);
}
.bp-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 8px;
  border-radius: 7px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  font-size: 10.5px;
  color: var(--text-2);
}
.bp-type { font-weight: 600; color: var(--brand-700); }
.bp-cover {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--text-3);
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.q-list { display: grid; gap: 8px; margin-top: 12px; }
/* 题目卡：按行内 animationDelay 错峰出现 */
.q-item {
  display: flex;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 11px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  animation: q-in 0.35s ease both;
}
/* 题目入场关键帧 */
@keyframes q-in {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: none; }
}
.q-no {
  width: 22px;
  height: 22px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 11px;
  font-weight: 700;
}
.q-body { flex: 1; min-width: 0; }
.q-tags { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.q-stem {
  margin: 5px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-1);
}
.q-options {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 12px;
  margin-top: 6px;
}
.q-options span { font-size: 11.5px; color: var(--text-2); }
.q-options.short { grid-template-columns: 1fr; color: var(--text-3); }
.q-more { text-align: center; padding-top: 6px; }
.paper-tips {
  display: flex;
  gap: 6px;
  margin-top: 12px;
  padding: 9px 11px;
  border-radius: 9px;
  background: var(--bg-soft);
  font-size: 11px;
  color: var(--text-3);
}
.paper-tips .el-icon { color: var(--brand-600); flex: none; margin-top: 1px; }
.paper-empty {
  min-height: 360px;
  display: grid;
  place-content: center;
  text-align: center;
  color: var(--text-3);
}
.paper-empty .el-icon { font-size: 40px; color: var(--brand-400); }
.paper-empty h3 { margin: 12px 0 6px; color: var(--text-1); }
.paper-empty p { margin: 0; font-size: 12.5px; }
.result-card { padding: 18px 20px 16px; }
.result-head {
  display: flex;
  align-items: center;
  gap: 20px;
  padding-bottom: 14px;
  border-bottom: 1px dashed var(--border);
}
.score-block { position: relative; width: 108px; height: 108px; flex: none; }
/* 得分环：整体旋转 -90° 使进度从 12 点方向开始，dasharray 变化带 0.8s 过渡 */
.score-ring { width: 108px; height: 108px; transform: rotate(-90deg); }
.ring-bg { fill: none; stroke: var(--bg-soft); stroke-width: 8; }
.ring-fg {
  fill: none;
  stroke-width: 8;
  stroke-linecap: round;
  transition: stroke-dasharray 0.8s ease;
}
.score-inner {
  position: absolute;
  inset: 0;
  display: grid;
  place-content: center;
  text-align: center;
}
.score-inner b { font-size: 26px; font-weight: 750; letter-spacing: -0.03em; line-height: 1; }
.score-inner span { font-size: 11px; color: var(--text-3); margin-top: 3px; }
.result-meta { flex: 1; min-width: 0; }
.result-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 10.5px;
  color: var(--brand-700);
  font-weight: 600;
  letter-spacing: 0.06em;
}
.result-meta h3 { margin: 5px 0 4px; font-size: 17px; }
.result-meta p { margin: 0; font-size: 12px; color: var(--text-3); }
.result-meta p b { color: var(--text-1); }
.result-pills { display: flex; gap: 6px; flex-wrap: wrap; margin-top: 8px; }
.result-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 14px;
}
.result-title {
  font-size: 12.5px;
  font-weight: 650;
  margin-bottom: 8px;
}
.err-row,
.kp-rate-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 7px;
  font-size: 11.5px;
  color: var(--text-2);
}
.err-name { width: 76px; flex: none; }
.err-bar,
.kp-rate-bar {
  flex: 1;
  height: 6px;
  border-radius: 4px;
  background: var(--bg-soft);
  overflow: hidden;
}
.err-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #f59e0b, #f43f5e);
}
.kp-rate-row > span { width: 62px; flex: none; }
.kp-rate-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #12a085, #38bdf8);
}
.kp-rate-bar i.weak { background: linear-gradient(90deg, #f59e0b, #f43f5e); }
.err-row b,
.kp-rate-row b { width: 34px; text-align: right; font-size: 11px; color: var(--text-2); }
.wrong-list { margin-top: 16px; }
.wrong-scroll { max-height: 300px; overflow-y: auto; padding-right: 4px; }
.wrong-row {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid var(--border);
  margin-bottom: 6px;
  background: var(--bg-card);
}
.wrong-row.wrong {
  border-color: rgba(244, 63, 94, 0.28);
  background: rgba(244, 63, 94, 0.04);
}
.w-no {
  width: 18px;
  flex: none;
  font-size: 11px;
  font-weight: 700;
  color: var(--text-3);
  text-align: center;
}
.w-icon { flex: none; color: #12a085; font-size: 14px; }
.wrong-row.wrong .w-icon { color: #f43f5e; }
.w-main { flex: 1; min-width: 0; }
.w-main b { display: block; font-size: 11.5px; color: var(--text-1); font-weight: 600; }
.w-main span { display: block; margin-top: 2px; font-size: 10.5px; color: var(--text-3); }
.w-main p { margin: 3px 0 0; font-size: 10.5px; line-height: 1.55; color: var(--text-2); }
.w-score { font-size: 11px; color: var(--text-3); font-variant-numeric: tabular-nums; }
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
/* 结果卡进出场过渡：淡入淡出 + 上移 10px */
.result-slide-enter-active,
.result-slide-leave-active { transition: opacity 0.3s ease, transform 0.3s ease; }
.result-slide-enter-from,
.result-slide-leave-to { opacity: 0; transform: translateY(10px); }
/* 响应式：1280px 以下单栏并取消吸附；720px 以下 KPI 两列、各区块单列 */
@media (max-width: 1280px) {
  .assess-grid { grid-template-columns: 1fr; }
  .config-card { position: static; }
}
@media (max-width: 720px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .result-grid,
  .q-options,
  .field-row { grid-template-columns: 1fr; }
  .result-head { flex-direction: column; align-items: flex-start; }
}
/* 无障碍：减少动效偏好下关闭页面、KPI 与题目入场动画 */
@media (prefers-reduced-motion: reduce) {
  .assessment,
  .kpi-card,
  .q-item { animation: none; }
}
</style>
