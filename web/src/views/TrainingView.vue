<!--
  TrainingView.vue — AI 实训陪练页
  页面用途：以岗位场景驱动的对话式实训；AI 扮演设备/客户/班组长进行多轮对话，
           结束后由评测 Agent 按评分量表从多维度打分并给出改进建议。
  数据来源：GET trainingApi.scenarios()（场景、历史与统计）；POST trainingApi.evaluate()（结束并评分）。
  主要交互：选择场景、参考应答快捷填入、发送消息（Enter 发送 / Shift+Enter 换行）、
           计时器展示、结束评分弹窗、重新开始与再练一次。
-->
<template>
  <!-- 页面根容器：实训陪练整体布局 -->
  <div class="page page-wide training">
    <!-- 页面头部：通过率/平均分指标与"重新开始"操作 -->
    <PageHeader
      eyebrow="AI ROLE-PLAY TRAINING"
      title="AI 实训陪练"
      subtitle="以真实岗位场景驱动对话式实训，AI 扮演设备、客户或班组长，按评分量表实时反馈。"
    >
      <template #actions>
        <span class="stat-chip"><b>{{ data.stats?.passRate || '-' }}</b> 通过率</span>
        <span class="stat-chip"><b>{{ data.stats?.avgScore || '-' }}</b> 平均分</span>
        <el-button plain :disabled="!active" @click="resetSession">
          <el-icon><RefreshLeft /></el-icon> 重新开始
        </el-button>
      </template>
    </PageHeader>

    <!-- 场景横排：遍历 data.scenarios，按索引错峰入场；active 类标记当前进行中的场景 -->
    <div class="scene-strip">
      <button
        v-for="(s, i) in data.scenarios"
        :key="s.id"
        class="scene-card"
        :class="{ active: active?.id === s.id }"
        :style="{ animationDelay: `${i * 60}ms` }"
        @click="selectScenario(s)"
      >
        <div class="scene-top">
          <span class="scene-role">{{ s.role }}</span>
          <span class="scene-level" :class="s.difficulty === '入门' ? 'easy' : 'hard'">{{ s.difficulty }}</span>
        </div>
        <b>{{ s.title }}</b>
        <p>{{ s.scene }} · {{ s.minutes }} 分钟</p>
        <div class="scene-skills">
          <span v-for="sk in s.skills" :key="sk">{{ sk }}</span>
        </div>
        <i v-if="active?.id === s.id" class="scene-live"><span class="dot pulse" /> 进行中</i>
      </button>
    </div>

    <!-- 未选场景时的空状态：脉冲光圈 + 使用说明 -->
    <div v-if="!active" class="card empty-card">
      <div class="empty-illus">
        <span class="ring r1" /><span class="ring r2" /><span class="ring r3" />
        <el-icon><VideoPlay /></el-icon>
      </div>
      <h3>选择一个实训场景开始陪练</h3>
      <p>AI 将扮演现场角色与你多轮对话，结束后从安全规范、步骤完整性、诊断准确性、沟通表达四个维度评分。</p>
    </div>

    <!-- 实训主区：左侧对话卡 + 右侧评分维度与历史成绩 -->
    <div v-else class="train-grid">
      <!-- 对话卡：顶部场景信息/计时/轮次，中部消息流，底部参考应答与输入框 -->
      <div class="card chat-card">
        <div class="chat-head">
          <div class="chat-scene">
            <span class="chat-avatar"><el-icon><Headset /></el-icon></span>
            <div>
              <b>{{ active.title }}</b>
              <small>{{ active.role }} · {{ active.scene }}</small>
            </div>
          </div>
          <div class="chat-meta">
            <span class="timer"><el-icon><Timer /></el-icon> {{ elapsed }}</span>
            <span class="round">第 {{ Math.min(rounds.length + 1, active.steps.length) }} / {{ active.steps.length }} 轮</span>
            <el-button size="small" type="primary" :loading="evaluating" @click="finish">
              结束并评分
            </el-button>
          </div>
        </div>

        <!-- 消息区：ref 用于发送后自动滚动到底部；thinking 时显示打字气泡 -->
        <div class="chat-body" ref="chatBody">
          <div class="scene-brief">
            <span class="brief-tag">场景背景</span>
            <p>{{ active.background }}</p>
          </div>
          <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
            <div class="msg-avatar">{{ m.role === 'ai' ? 'AI' : '我' }}</div>
            <div class="bubble">{{ m.text }}</div>
          </div>
          <div v-if="thinking" class="msg ai">
            <div class="msg-avatar">AI</div>
            <div class="bubble typing"><i /><i /><i /></div>
          </div>
        </div>

        <!-- 参考应答：仅当当前步骤存在示例时显示，点击直接作为用户消息发送 -->
        <div class="quick-row" v-if="currentStep">
          <span class="tiny dim">参考应答</span>
          <button v-for="(q, i) in currentSamples" :key="i" @click="send(q)">{{ q }}</button>
        </div>

        <!-- 输入区：Enter 发送、Shift+Enter 换行；空内容或 AI 思考中禁用发送 -->
        <div class="composer">
          <el-input
            v-model="draft"
            type="textarea"
            :rows="2"
            resize="none"
            placeholder="输入你的处置步骤或沟通话术，Enter 发送，Shift + Enter 换行"
            @keydown.enter.exact.prevent="send()"
          />
          <el-button type="primary" :disabled="!draft.trim() || thinking" @click="send()">
            <el-icon><Promotion /></el-icon> 发送
          </el-button>
        </div>
      </div>

      <!-- 右侧栏：评分维度权重 + 最近成绩 -->
      <div class="side-col">
        <!-- 评分维度卡：展示 rubric 各维度权重条与训练目标技能 -->
        <div class="card rubric-card">
          <div class="card-head">
            <div>
              <div class="card-title">评分维度</div>
              <div class="card-sub">结束后由评测 Agent 逐项打分</div>
            </div>
          </div>
          <div class="rubric-list">
            <div v-for="(r, i) in active.rubric?.dimensions || []" :key="r.label" class="rubric-row">
              <span class="rubric-idx">{{ i + 1 }}</span>
              <div class="rubric-main">
                <b>{{ r.label }}</b>
                <span class="tiny dim">权重 {{ r.weight }}%</span>
              </div>
              <span class="rubric-weight"><i :style="{ width: r.weight + '%' }" /></span>
            </div>
          </div>
          <div class="target-skill">
            <span class="tiny dim">训练目标</span>
            <div class="skill-chips">
              <span v-for="sk in active.skills" :key="sk">{{ sk }}</span>
            </div>
          </div>
        </div>

        <!-- 最近成绩卡：分数条宽度按 score 百分比设置，未通过时 fail 类转为橙色 -->
        <div class="card history-card">
          <div class="card-head">
            <div>
              <div class="card-title">最近成绩</div>
              <div class="card-sub">累计 {{ data.stats?.total || 0 }} 次陪练</div>
            </div>
          </div>
          <div class="history-list">
            <div v-for="h in data.history" :key="h.date + h.scenario" class="history-row">
              <span class="h-date">{{ h.date }}</span>
              <div class="h-main">
                <b>{{ h.scenario }}</b>
                <span class="h-bar"><i :style="{ width: h.score + '%' }" :class="{ fail: !h.pass }" /></span>
              </div>
              <span class="h-score" :class="{ fail: !h.pass }">{{ h.score }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 评分结果弹窗：destroy-on-close 关闭后销毁内容，避免图表实例残留 -->
    <el-dialog v-model="resultOpen" :width="'min(940px, 94vw)'" class="result-dialog" destroy-on-close>
      <div v-if="result" class="result">
        <!-- 左侧：综合得分环形进度（--p 为分数，驱动 conic-gradient）+ 操作按钮 -->
        <div class="result-left">
          <div class="score-ring" :style="{ '--p': result.score }">
            <div class="score-inner">
              <b>{{ result.score }}</b>
              <span>{{ result.level }}</span>
            </div>
          </div>
          <div class="result-sub">综合得分 · {{ active?.title }}</div>
          <div class="result-actions">
            <el-button size="small" plain @click="resultOpen = false">返回</el-button>
            <el-button size="small" type="primary" @click="restart">再练一次</el-button>
          </div>
        </div>
        <!-- 右侧：五维雷达图 + 优点/待提升双栏反馈 + AI 改进建议 -->
        <div class="result-right">
          <ChartBox :option="radarOption" :height="230" />
          <div class="feedback-grid">
            <div class="fb-card good">
              <b>做得好的</b>
              <p v-for="(s, i) in result.strengths" :key="i">· {{ s }}</p>
            </div>
            <div class="fb-card improve">
              <b>可提升的</b>
              <p v-for="(s, i) in result.improvements" :key="i">· {{ s }}</p>
            </div>
          </div>
          <div class="suggestion">
            <span class="sg-icon"><el-icon><MagicStick /></el-icon></span>
            <p>{{ result.suggestion }}</p>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import ChartBox from '@/components/ChartBox.vue'
import { trainingApi } from '@/api'

// 场景/历史/统计等页面数据，初始给空结构
const data = ref<any>({ scenarios: [], history: [], stats: {} })
// 当前选中的实训场景（null 表示未开始，显示空状态）
const active = ref<any>(null)
// 对话消息列表：role 为 'ai' | 'user'
const messages = ref<{ role: string; text: string }[]>([])
// 当前步骤索引，用于取 expected 回复并推进轮次
const stepIndex = ref(0)
// 已提交的作答记录：{ step, answer }，提交评分时上报
const rounds = ref<{ step: string; answer: string }[]>([])
// 输入框草稿
const draft = ref('')
// AI 思考中标记：显示打字气泡并禁用发送
const thinking = ref(false)
// 评分请求中标记：控制"结束并评分"按钮 loading
const evaluating = ref(false)
// 本次实训开始时间戳（毫秒）
const startedAt = ref(0)
// 当前时间戳，由定时器每秒刷新，驱动 elapsed 计算
const now = ref(Date.now())
// 对话滚动容器 DOM 引用
const chatBody = ref<HTMLElement>()
// 评分结果弹窗显隐
const resultOpen = ref(false)
// 评分结果数据（score/level/radar/strengths/improvements/suggestion）
const result = ref<any>(null)
// 秒级计时器句柄，组件卸载时清除
let timer: ReturnType<typeof setInterval> | null = null

// 本地参考应答库：按场景 ID 与步骤索引提供示范话术（演示数据，非后端返回）
const SAMPLES: Record<string, string[]> = {
  'SC-01': [
    '先按下急停并断电挂牌，确认主轴完全停止、防护门打开后再接近设备。',
    '读取 AL.32 报警与伺服负载，手动盘车检查 X 轴是否卡滞，排查机械与编码器。',
    '清理卡滞异物后复位，空运行 5 分钟观察负载，确认工件与刀具状态再复产。'
  ],
  'SC-02': [
    '先确认工具坐标系与基坐标系，使用三点法校验 TCP。',
    '示教抓取、抬升、放置关键点，用中间过渡点避开围栏并低速验证。',
    '合并直线段、提高过渡速度，并把等待点前置，把节拍压到 28 秒以内。'
  ],
  'SC-03': [
    '总电源已断开并挂牌，先验电确认无电压，再开始拆检。',
    '测量控制变压器 24V 输出与接触器线圈回路，逐段排查端子与热继电器。',
    '重新压接松动端子，送电空载测试，观察接触器吸合与 PLC 输入稳定。'
  ],
  'SC-04': [
    '先安抚家长情绪，表达理解与歉意，说明园所会立即了解情况。',
    '客观陈述时间、地点与经过，不评价幼儿对错，说明已做的安全处理。',
    '与家长共建方案：加强区域巡视、开展情绪课程，并约定一周后回访。'
  ]
}

// 当前步骤定义（含 title/reply），步骤走完时为 undefined
const currentStep = computed(() => active.value?.steps?.[stepIndex.value])
// 当前步骤的参考应答：无匹配时返回空数组，模板据此决定是否显示
const currentSamples = computed(() => {
  const list = SAMPLES[active.value?.id] || []
  const s = list[stepIndex.value]
  return s ? [s] : []
})
/** 已用时长：由 now 与 startedAt 差值换算为 mm:ss，未选场景时返回 00:00 */
const elapsed = computed(() => {
  if (!active.value) return '00:00'
  const sec = Math.max(0, Math.floor((now.value - startedAt.value) / 1000))
  return `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`
})

/** 评分雷达图配置：以 result.radar 的指标与数值生成单系列雷达图，无结果时返回空对象 */
const radarOption = computed(() => {
  const radar = result.value?.radar
  if (!radar) return {}
  return {
    radar: {
      indicator: radar.indicators.map((name: string) => ({ name, max: 100 })),
      radius: '62%',
      splitNumber: 4,
      axisName: { color: '#8492a6', fontSize: 11 },
      splitLine: { lineStyle: { color: 'rgba(100,116,139,0.18)' } },
      splitArea: { areaStyle: { color: ['rgba(18,160,133,0.03)', 'rgba(109,94,248,0.04)'] } },
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.18)' } }
    },
    series: [
      {
        type: 'radar',
        data: [
          {
            value: radar.values,
            name: '本次得分',
            areaStyle: { color: 'rgba(18,160,133,0.22)' },
            lineStyle: { color: '#12a085', width: 2 },
            itemStyle: { color: '#12a085' }
          }
        ]
      }
    ]
  }
})

/**
 * 选择实训场景
 * 入参：s —— 场景对象
 * 逻辑：点击已选中的场景直接返回，避免重复重置；否则重置会话状态（消息/步骤/轮次/草稿/结果/计时）
 *       并在 DOM 更新后滚动到底部。
 */
function selectScenario(s: any) {
  if (active.value?.id === s.id) return
  active.value = s
  messages.value = [{ role: 'ai', text: s.opening }]
  stepIndex.value = 0
  rounds.value = []
  draft.value = ''
  result.value = null
  resultOpen.value = false
  startedAt.value = Date.now()
  nextTick(scrollBottom)
}

/** 重置当前会话：保留场景，清空消息与作答，重新计时 */
function resetSession() {
  if (!active.value) return
  messages.value = [{ role: 'ai', text: active.value.opening }]
  stepIndex.value = 0
  rounds.value = []
  draft.value = ''
  result.value = null
  resultOpen.value = false
  startedAt.value = Date.now()
  nextTick(scrollBottom)
}

/** 再练一次：关闭结果弹窗并重置会话 */
function restart() {
  resultOpen.value = false
  resetSession()
}

/** 滚动对话区到底部：在 nextTick 后调用，确保新消息已渲染 */
function scrollBottom() {
  if (chatBody.value) chatBody.value.scrollTop = chatBody.value.scrollHeight
}

/**
 * 发送一条用户消息
 * 入参：text —— 可选，快捷应答传入；缺省取 draft
 * 逻辑：非空且非思考中才继续；先入列用户消息并记录本轮作答，然后进入 thinking，
 *       520ms 后追加 AI 回复并推进步骤（走完时追加结束提示），最后关闭 thinking 并滚动到底部。
 * 状态变化：messages / stepIndex / rounds / draft / thinking
 */
function send(text?: string) {
  const content = (text ?? draft.value).trim()
  if (!content || thinking.value || !active.value) return
  const expected = currentStep.value
  messages.value.push({ role: 'user', text: content })
  draft.value = ''
  rounds.value.push({ step: expected?.title || '补充说明', answer: content })
  nextTick(scrollBottom)
  thinking.value = true
  setTimeout(() => {
    if (expected) {
      messages.value.push({ role: 'ai', text: expected.reply })
      stepIndex.value += 1
      if (stepIndex.value >= active.value.steps.length) {
        messages.value.push({ role: 'ai', text: '现场处置已完成。请点击「结束并评分」，AI 教练将给出本次实训的维度得分与改进建议。' })
      }
    } else {
      messages.value.push({ role: 'ai', text: '已记录你的补充说明，可点击「结束并评分」查看结果。' })
    }
    thinking.value = false
    nextTick(scrollBottom)
  }, 520)
}

/**
 * 结束并提交评分
 * 前置校验：至少完成一轮作答，否则提示不发起请求
 * 返回值：Promise<void>
 * 状态变化：evaluating 控制按钮；成功后写入 result 并打开结果弹窗，失败提示错误，finally 复位
 */
async function finish() {
  if (!active.value) return
  if (!rounds.value.length) {
    ElMessage.warning('至少完成一轮处置后再提交评分')
    return
  }
  evaluating.value = true
  try {
    result.value = await trainingApi.evaluate({ scenarioId: active.value.id, rounds: rounds.value })
    resultOpen.value = true
  } catch (e: any) {
    ElMessage.error(e?.message || '评分失败')
  } finally {
    evaluating.value = false
  }
}

/** 加载实训场景与历史成绩，失败时弹出错误提示 */
async function load() {
  try {
    data.value = await trainingApi.scenarios()
  } catch (e: any) {
    ElMessage.error(e?.message || '实训场景加载失败')
  }
}

// 挂载：拉取场景数据，并启动每秒刷新 now 的计时器
onMounted(() => {
  load()
  timer = setInterval(() => { now.value = Date.now() }, 1000)
})
// 卸载：清除计时器，防止定时任务泄漏
onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
/* 实训页样式：场景选择 + 对话实训 + 评分结果弹窗 */
/* 页面整体入场：淡入并轻微上移 */
.training { animation: page-in 0.45s ease both; }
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
.scene-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
/* 场景卡：可点击卡片，悬停上浮；顶部渐变细线仅在激活时显示 */
.scene-card {
  position: relative;
  text-align: left;
  padding: 14px 15px 12px;
  border-radius: 14px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  cursor: pointer;
  overflow: hidden;
  animation: card-in 0.45s ease both;
  transition: border-color 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}
/* 场景卡入场关键帧：错峰（行内 animationDelay）自下而上淡入 */
@keyframes card-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
/* 无障碍：减少动效偏好下关闭入场、气泡与打字等动画 */
@media (prefers-reduced-motion: reduce) {
  .training,
  .scene-card,
  .msg,
  .typing i,
  .empty-illus .r1,
  .empty-illus .r2,
  .empty-illus .r3 {
    animation: none;
  }
}
.scene-card::before {
  content: '';
  position: absolute;
  inset: 0 0 auto 0;
  height: 2px;
  background: linear-gradient(90deg, #12a085, #6d5ef8);
  opacity: 0;
  transition: opacity 0.2s ease;
}
.scene-card:hover {
  transform: translateY(-2px);
  border-color: var(--brand-200);
  box-shadow: var(--shadow-md);
}
.scene-card.active {
  border-color: rgba(109, 94, 248, 0.55);
  box-shadow: 0 0 0 3px rgba(109, 94, 248, 0.1), var(--shadow-md);
}
.scene-card.active::before { opacity: 1; }
.scene-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 7px;
}
.scene-role {
  font-size: 11px;
  color: var(--brand-700);
  font-weight: 650;
}
.scene-level {
  font-size: 10.5px;
  padding: 1px 7px;
  border-radius: 999px;
  background: rgba(18, 160, 133, 0.12);
  color: #0f766e;
}
.scene-level.hard {
  background: rgba(245, 158, 11, 0.14);
  color: #b45309;
}
.scene-card b {
  display: block;
  font-size: 13px;
  line-height: 1.4;
  min-height: 36px;
}
.scene-card p {
  margin: 4px 0 8px;
  font-size: 11px;
  color: var(--text-3);
}
.scene-skills {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.scene-skills span {
  font-size: 10px;
  padding: 1px 6px;
  border-radius: 5px;
  background: var(--bg-soft);
  color: var(--text-2);
}
.scene-live {
  position: absolute;
  right: 12px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 10px;
  font-style: normal;
  color: var(--brand-700);
}
.empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 54px 24px;
  text-align: center;
}
.empty-illus {
  position: relative;
  width: 92px;
  height: 92px;
  display: grid;
  place-items: center;
  color: var(--brand-600);
  font-size: 30px;
  margin-bottom: 14px;
}
/* 空状态光圈：三层圆环依次延迟扩散 */
.empty-illus .ring {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  border: 1px solid rgba(18, 160, 133, 0.35);
  animation: ring-pulse 2.8s ease-out infinite;
}
.empty-illus .r2 { animation-delay: 0.9s; }
.empty-illus .r3 { animation-delay: 1.8s; }
/* 光圈扩散关键帧：由小放大并淡出 */
@keyframes ring-pulse {
  0% { transform: scale(0.72); opacity: 0.8; }
  100% { transform: scale(1.25); opacity: 0; }
}
.empty-card h3 { margin: 0 0 8px; font-size: 16px; }
.empty-card p { margin: 0; max-width: 520px; font-size: 12.5px; line-height: 1.7; color: var(--text-3); }
.train-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(300px, 0.9fr);
  gap: 16px;
  align-items: start;
}
.chat-card {
  display: flex;
  flex-direction: column;
  min-height: 560px;
  overflow: hidden;
}
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 16px;
  border-bottom: 1px solid var(--border);
  background: linear-gradient(120deg, rgba(18, 160, 133, 0.05), rgba(109, 94, 248, 0.05));
}
.chat-scene { display: flex; align-items: center; gap: 10px; min-width: 0; }
.chat-avatar {
  width: 36px;
  height: 36px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 18px;
}
.chat-scene b { display: block; font-size: 13px; }
.chat-scene small { display: block; margin-top: 2px; font-size: 11px; color: var(--text-3); }
.chat-meta { display: flex; align-items: center; gap: 10px; flex: none; }
.timer, .round {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: var(--text-3);
  font-family: var(--font-mono);
}
/* 对话滚动区：固定最大高度、内部滚动，新消息到来后由脚本滚动到底部 */
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 460px;
  background: var(--bg-body);
}
.scene-brief {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px dashed var(--border-strong);
  background: var(--bg-card);
  font-size: 11.5px;
  color: var(--text-2);
}
.brief-tag {
  display: inline-block;
  margin-bottom: 4px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--brand-700);
}
.scene-brief p { margin: 0; line-height: 1.65; }
.msg { display: flex; gap: 9px; align-items: flex-start; }
.msg.user { flex-direction: row-reverse; }
.msg-avatar {
  width: 28px;
  height: 28px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 9px;
  font-size: 10.5px;
  font-weight: 700;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-2);
}
.msg.ai .msg-avatar { background: var(--brand-50); color: var(--brand-700); border-color: var(--brand-200); }
/* 消息气泡：默认浅色（AI），user 侧改为品牌绿渐变 + 右对齐 */
.bubble {
  max-width: 78%;
  padding: 9px 12px;
  border-radius: 12px;
  font-size: 12.5px;
  line-height: 1.7;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-1);
  animation: bubble-in 0.24s ease both;
}
/* 气泡出现动画 */
@keyframes bubble-in {
  from { opacity: 0; transform: translateY(4px); }
  to { opacity: 1; transform: none; }
}
.msg.user .bubble {
  background: linear-gradient(135deg, #12a085, #0f8f77);
  border-color: transparent;
  color: #fff;
}
/* AI 打字气泡：三个圆点依次上下跳动 */
.typing { display: flex; gap: 4px; align-items: center; height: 34px; }
.typing i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--text-3);
  animation: typing 1.1s ease-in-out infinite;
}
.typing i:nth-child(2) { animation-delay: 0.18s; }
.typing i:nth-child(3) { animation-delay: 0.36s; }
/* 打字点跳动关键帧：每点通过 nth-child 延迟错峰 */
@keyframes typing {
  0%, 60%, 100% { transform: translateY(0); opacity: 0.45; }
  30% { transform: translateY(-4px); opacity: 1; }
}
.quick-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px 0;
  flex-wrap: wrap;
}
.quick-row button {
  text-align: left;
  border: 1px dashed var(--border-strong);
  background: var(--bg-soft);
  color: var(--text-2);
  font-size: 11px;
  padding: 5px 9px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.18s ease;
}
.quick-row button:hover {
  border-color: var(--brand-500);
  color: var(--brand-700);
  background: var(--brand-50);
}
.composer {
  display: flex;
  gap: 10px;
  padding: 12px 16px 14px;
  align-items: flex-end;
}
.composer :deep(.el-textarea__inner) {
  border-radius: 10px;
  font-size: 12.5px;
}
.side-col { display: flex; flex-direction: column; gap: 14px; }
.rubric-list { display: flex; flex-direction: column; gap: 9px; }
.rubric-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 10px;
  background: var(--bg-soft);
}
.rubric-idx {
  width: 20px;
  height: 20px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  font-size: 10.5px;
  color: var(--text-3);
}
.rubric-main { flex: 1; min-width: 0; }
.rubric-main b { display: block; font-size: 12px; }
.rubric-main span { font-size: 10px; }
.rubric-weight {
  width: 54px;
  height: 4px;
  border-radius: 2px;
  background: var(--border);
  overflow: hidden;
  flex: none;
}
.rubric-weight i { display: block; height: 100%; background: linear-gradient(90deg, #12a085, #6d5ef8); }
.target-skill { margin-top: 12px; padding-top: 10px; border-top: 1px dashed var(--border); }
.skill-chips { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 6px; }
.skill-chips span {
  font-size: 10.5px;
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--brand-50);
  color: var(--brand-700);
}
.history-list { display: flex; flex-direction: column; gap: 9px; }
.history-row { display: flex; align-items: center; gap: 10px; }
.h-date { font-size: 10.5px; color: var(--text-3); font-family: var(--font-mono); flex: none; }
.h-main { flex: 1; min-width: 0; }
.h-main b {
  display: block;
  font-size: 11.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.h-bar {
  display: block;
  height: 4px;
  margin-top: 4px;
  border-radius: 2px;
  background: var(--border);
  overflow: hidden;
}
.h-bar i { display: block; height: 100%; background: #12a085; border-radius: 2px; }
.h-bar i.fail { background: #f59e0b; }
.h-score { font-size: 13px; font-weight: 700; color: #0f766e; }
.h-score.fail { color: #b45309; }
.result { display: flex; gap: 22px; flex-wrap: wrap; }
.result-left { width: 210px; flex: none; display: flex; flex-direction: column; align-items: center; }
/* 评分环：conic-gradient 按 --p（0~100）绘制进度弧，外圈入场缩放 */
.score-ring {
  width: 132px;
  height: 132px;
  border-radius: 50%;
  background: conic-gradient(#12a085 calc(var(--p) * 1%), rgba(100, 116, 139, 0.14) 0);
  display: grid;
  place-items: center;
  animation: ring-in 0.7s ease both;
}
/* 评分环入场关键帧：小幅放大回弹 */
@keyframes ring-in {
  from { transform: scale(0.86); opacity: 0.4; }
  to { transform: scale(1); opacity: 1; }
}
.score-inner {
  width: 108px;
  height: 108px;
  border-radius: 50%;
  background: var(--bg-card);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.score-inner b { font-size: 34px; line-height: 1; color: #0f766e; }
.score-inner span { margin-top: 5px; font-size: 11.5px; color: var(--text-3); }
.result-sub { margin-top: 10px; font-size: 11.5px; color: var(--text-3); text-align: center; }
.result-actions { display: flex; gap: 8px; margin-top: 14px; }
.result-right { flex: 1; min-width: 300px; }
.feedback-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 4px; }
.fb-card {
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 11.5px;
}
.fb-card b { display: block; margin-bottom: 5px; font-size: 12px; }
.fb-card p { margin: 0 0 4px; line-height: 1.6; color: var(--text-2); }
.fb-card.good { background: rgba(18, 160, 133, 0.08); }
.fb-card.improve { background: rgba(245, 158, 11, 0.1); }
.suggestion {
  display: flex;
  gap: 9px;
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  align-items: flex-start;
}
.sg-icon { color: var(--brand-600); font-size: 15px; margin-top: 1px; }
.suggestion p { margin: 0; font-size: 11.5px; line-height: 1.65; color: var(--text-2); }
/* 响应式：1280px 以下场景两列、主区单列、侧栏横向排列；720px 以下全部单列并精简对话头 */
@media (max-width: 1280px) {
  .scene-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .train-grid { grid-template-columns: 1fr; }
  .side-col { flex-direction: row; }
  .side-col > .card { flex: 1; }
}
@media (max-width: 720px) {
  .scene-strip { grid-template-columns: 1fr; }
  .side-col { flex-direction: column; }
  .chat-meta .round { display: none; }
  .result-left { width: 100%; }
  .feedback-grid { grid-template-columns: 1fr; }
}
</style>
