<!--
  评测中心页面（Governance / Evaluation）
  用途：管理离线评测数据集，发起评测运行，展示发布门禁榜单与逐条用例结果，并可通过门禁模拟器调整阈值预判可发布性。
  数据来源：evalApi.datasets / runs / leaderboard / options 聚合加载，evalApi.runDetail(id) 取运行详情，evalApi.createRun 发起任务。
  主要交互：数据集「用它评测」快捷发起、门禁筛选与关键词搜索、表格行点击打开详情抽屉、门禁阈值滑块实时模拟。
-->
<template>
  <div class="page">
    <!-- 页面头部：刷新与发起评测入口 -->
    <PageHeader
      eyebrow="Governance / Evaluation"
      title="评测中心"
      subtitle="离线数据集、自动化指标与发布门禁三位一体，Agent 与 Prompt 变更先评测后灰度。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="openCreate"><el-icon><VideoPlay /></el-icon> 发起评测</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：数据集数、用例总量、评测任务、门禁通过与平均综合分 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Files /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ datasets.length }}</div><div class="ms-label">评测数据集</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Cpu /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ totalCases }}<small>条</small></div><div class="ms-label">用例总量</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><DataAnalysis /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ runs.length }}</div><div class="ms-label">评测任务</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ gate.pass ?? passCount }}</div><div class="ms-label">门禁通过</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><TrendCharts /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ avgScore }}<small>分</small></div><div class="ms-label">平均综合分</div></div>
      </div>
    </div>

    <div class="eval-grid section">
      <!-- 左侧：数据集资产卡片，展示类型图标、用例数、标签与难度分布 -->
      <div class="card ds-card">
        <div class="card-head">
          <div>
            <div class="card-title">数据集资产</div>
            <div class="card-sub">覆盖知识问答、意图识别、安全红队与教学评分四类场景</div>
          </div>
          <span class="pill brand">{{ datasets.length }} 套</span>
        </div>
        <div class="ds-list">
          <div v-for="d in datasets" :key="d.id" class="ds-item">
            <div class="flex-between">
              <div class="flex-center gap-8">
                <span class="icon-tile" :class="dsTone(d.type)"><el-icon><component :is="dsIcon(d.type)" /></el-icon></span>
                <div>
                  <b>{{ d.name }}</b>
                  <div class="mono dim">{{ d.id }} · v{{ d.version }}</div>
                </div>
              </div>
              <div class="ds-cases"><b>{{ d.cases }}</b><span>用例</span></div>
            </div>
            <p class="line-clamp-2">{{ d.description }}</p>
            <!-- 难度分布：易 / 中 / 难三级计数，缺失值按 0 处理 -->
            <div class="chip-list">
              <span v-for="t in d.labels" :key="t" class="pill">{{ t }}</span>
              <span v-if="d.difficulty" class="pill violet">
                易 {{ d.difficulty['易'] ?? 0 }} · 中 {{ d.difficulty['中'] ?? 0 }} · 难 {{ d.difficulty['难'] ?? 0 }}
              </span>
            </div>
            <div class="ds-foot">
              <span class="tiny dim">维护人 {{ d.owner }}</span>
              <span class="tiny dim">更新 {{ d.updatedAt }}</span>
              <span class="grow" />
              <el-button text size="small" type="primary" @click="quickRun(d)">用它评测 →</el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧：发布门禁榜单，含通过率圆环、最近结论与 Top 6 排名 -->
      <div class="card gate-card">
        <div class="card-head">
          <div>
            <div class="card-title">发布门禁榜单</div>
            <div class="card-sub">{{ gate.threshold || '关键指标达标方可进入灰度' }}</div>
          </div>
          <span class="pill" :class="(gate.pass ?? 0) >= (gate.fail ?? 0) ? 'brand' : 'rose'">
            {{ gate.pass ?? 0 }} PASS / {{ gate.fail ?? 0 }} FAIL
          </span>
        </div>
        <!-- 通过率圆环：通过 --pct 自定义属性驱动 conic-gradient 百分比 -->
        <div class="gate-ring-row">
          <div class="gate-ring" :style="{ '--pct': `${passRate}%` }">
            <div class="ring-inner">
              <b>{{ passRate }}<small>%</small></b>
              <span>通过率</span>
            </div>
          </div>
          <div class="gate-facts">
            <div><span class="dim tiny">评测轮次</span><b>{{ runs.length }}</b></div>
            <div><span class="dim tiny">最近结论</span><b class="tiny">{{ latestRun?.conclusion || '-' }}</b></div>
            <div><span class="dim tiny">最近开始</span><b class="tiny">{{ latestRun?.startedAt || '-' }}</b></div>
          </div>
        </div>
        <!-- 榜单：按得分排序展示前 6，前三名序号高亮；进度条宽度取 min(100, score) -->
        <div class="rank-list">
          <div v-for="(r, i) in leaderboard.slice(0, 6)" :key="r.id" class="rank-row">
            <span class="rank-no" :class="{ top: i < 3 }">{{ i + 1 }}</span>
            <div class="grow">
              <div class="flex-between">
                <b class="ellipsis">{{ r.name }}</b>
                <b class="rank-score">{{ r.score }}</b>
              </div>
              <div class="rank-meta">
                <span class="mono">{{ r.model }}</span>
                <span class="dim">·</span>
                <span>{{ r.promptVersion }}</span>
                <span class="grow" />
                <StatusTag :status="r.gate" />
              </div>
              <div class="metric-bar" :class="r.gate === 'PASS' ? 'violet' : 'rose'">
                <span :style="{ width: `${Math.min(100, r.score)}%` }" />
              </div>
            </div>
          </div>
          <div v-if="!leaderboard.length" class="empty">暂无评测数据</div>
        </div>
        <!-- 门禁阈值模拟器入口：点击打开模拟弹窗 -->
        <div class="gate-sim-entry" @click="gateSimVisible = true">
          <span><el-icon><Aim /></el-icon> 门禁阈值模拟器</span>
          <el-icon><ArrowRight /></el-icon>
        </div>
      </div>
    </div>

    <!-- 评测运行记录：支持按门禁结果与关键词筛选，行点击打开详情抽屉 -->
    <div class="card table-card section">
      <div class="table-toolbar">
        <div>
          <div class="card-title">评测运行记录</div>
          <div class="card-sub">点击任意行查看逐条用例结果与指标基线对比</div>
        </div>
        <div class="toolbar">
          <el-radio-group v-model="gateFilter" size="small">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="PASS">通过</el-radio-button>
            <el-radio-button value="FAIL">未通过</el-radio-button>
          </el-radio-group>
          <el-input v-model="keyword" placeholder="搜索评测名称或模型" clearable style="width: 220px">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
      </div>
      <el-table v-loading="loading" :data="filteredRuns" row-key="id" @row-click="openDetail">
        <el-table-column label="评测任务" min-width="230">
          <template #default="{ row }">
            <div class="strong">{{ row.name }}</div>
            <div class="tiny dim">{{ row.id }} · {{ row.type }} · {{ row.owner }}</div>
          </template>
        </el-table-column>
        <el-table-column label="数据集" min-width="150">
          <template #default="{ row }">
            <span class="pill">{{ row.datasetName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="模型 / Prompt" min-width="190">
          <template #default="{ row }">
            <div class="mono ellipsis">{{ row.model }}</div>
            <div class="tiny dim">{{ row.agent }} · {{ row.promptVersion }}</div>
          </template>
        </el-table-column>
        <el-table-column label="Recall@5" width="102" align="right">
          <template #default="{ row }">{{ pct(row.metrics?.recall5) }}</template>
        </el-table-column>
        <el-table-column label="nDCG@10" width="102" align="right">
          <template #default="{ row }">{{ pct(row.metrics?.ndcg10) }}</template>
        </el-table-column>
        <el-table-column label="引用正确率" width="112" align="right">
          <template #default="{ row }">{{ pct(row.metrics?.citationAccuracy) }}</template>
        </el-table-column>
        <el-table-column label="门禁" width="92">
          <template #default="{ row }"><StatusTag :status="row.gate" /></template>
        </el-table-column>
        <el-table-column label="耗时" width="88" align="right">
          <template #default="{ row }">{{ row.durationSec }}s</template>
        </el-table-column>
        <el-table-column prop="startedAt" label="开始时间" width="160" />
        <el-table-column label="操作" width="86" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" type="primary" @click.stop="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 运行详情抽屉：PASS/FAIL 主题头部、指标雷达、门禁规则与逐条用例 -->
    <el-drawer v-model="drawer" :with-header="false" size="min(720px, 96vw)">
      <div v-if="detail" class="detail">
        <!-- 运行头部：结论主题（PASS 绿 / FAIL 红），展示模型、Agent、Prompt 版本与耗时成本 -->
        <div class="run-hero" :class="detail.gate === 'PASS' ? 'is-pass' : 'is-fail'">
          <div class="flex-between">
            <div>
              <div class="mono run-id">{{ detail.id }}</div>
              <h2>{{ detail.name }}</h2>
            </div>
            <div class="run-gate">{{ detail.gate }}</div>
          </div>
          <div class="run-hero-meta">
            <span><el-icon><Coin /></el-icon> {{ detail.model }}</span>
            <span><el-icon><ChatLineSquare /></el-icon> {{ detail.agent }}</span>
            <span><el-icon><Document /></el-icon> {{ detail.promptVersion }}</span>
            <span><el-icon><Timer /></el-icon> {{ detail.durationSec }}s</span>
            <span><el-icon><Wallet /></el-icon> ¥{{ detail.cost }}</span>
          </div>
          <p class="run-conclusion">{{ detail.conclusion }}</p>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><Aim /></el-icon> 指标雷达与基线对比</div>
          <!-- 雷达图：本次评测 vs 基线双序列对比 -->
          <ChartBox :option="radarOption" :height="280" />
          <!-- 六项指标明细：数值、相对基线的 delta 与进度条 -->
          <div class="metric-grid">
            <div v-for="m in metricRows" :key="m.key" class="metric-cell">
              <div class="flex-between">
                <span class="tiny dim">{{ m.label }}</span>
                <span class="tiny" :class="m.delta >= 0 ? 'up' : 'down'">
                  {{ m.delta >= 0 ? '+' : '' }}{{ (m.delta * 100).toFixed(1) }}%
                </span>
              </div>
              <b>{{ pct(m.value) }}</b>
              <div class="metric-bar" :class="m.delta >= 0 ? 'violet' : 'rose'">
                <span :style="{ width: `${Math.min(100, m.value * 100)}%` }" />
              </div>
              <span class="tiny dim">基线 {{ pct(m.base) }}</span>
            </div>
          </div>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><List /></el-icon> 门禁规则</div>
          <div class="chip-list">
            <span v-for="rule in detail.gateRules || []" :key="rule" class="pill" :class="detail.gate === 'PASS' ? 'brand' : 'amber'">
              {{ rule }}
            </span>
          </div>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><Tickets /></el-icon> 逐条用例（{{ detail.cases?.length || 0 }} / {{ detail.caseCount }}）</div>
          <div class="case-list">
            <div v-for="c in detail.cases || []" :key="c.id" class="case-card">
              <div class="flex-between">
                <span class="mono dim">{{ c.id }}</span>
                <div class="flex-center gap-8">
                  <span class="tiny dim">{{ c.latencyMs }}ms</span>
                  <span class="pill" :class="c.status === '通过' ? 'brand' : 'amber'">{{ c.status }}</span>
                  <b class="case-score">{{ c.score }}</b>
                </div>
              </div>
              <p class="case-q">{{ c.question }}</p>
              <div class="case-answer">
                <div><span class="tiny dim">期望</span><p>{{ c.expected }}</p></div>
                <div><span class="tiny dim">实际</span><p>{{ c.actual }}</p></div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </el-drawer>

    <!-- 发起评测弹窗：选择数据集 / 模型 / Prompt 版本与关联 Agent -->
    <el-dialog v-model="createVisible" title="发起评测运行" width="min(520px, 94vw)">
      <el-form label-width="96px">
        <el-form-item label="评测名称">
          <el-input v-model="form.name" placeholder="例如：教学助理 Prompt v13 回归评测" />
        </el-form-item>
        <el-form-item label="数据集">
          <el-select v-model="form.datasetId" style="width: 100%">
            <el-option v-for="d in datasets" :key="d.id" :label="`${d.name}（${d.cases} 条）`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="模型">
          <el-select v-model="form.model" style="width: 100%">
            <el-option v-for="m in options.models" :key="m.id" :label="m.name" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="Prompt 版本">
          <el-select v-model="form.promptVersion" style="width: 100%">
            <el-option v-for="p in promptVersions" :key="p.version" :label="`${p.name} · ${p.version}`" :value="p.version" />
          </el-select>
        </el-form-item>
        <el-form-item label="Agent">
          <el-input v-model="form.agentName" placeholder="关联发布 Agent" />
        </el-form-item>
      </el-form>
      <div class="gate-note">
        <el-icon><InfoFilled /></el-icon>
        <span>评测完成后自动执行门禁校验，未达标将阻断发布流程。</span>
      </div>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRun">开始评测</el-button>
      </template>
    </el-dialog>

    <!-- 门禁模拟器弹窗：拖动三个阈值，实时计算各评测版本是否可发布 -->
    <el-dialog v-model="gateSimVisible" title="发布门禁模拟器" width="min(700px, 96vw)">
      <div class="sim-hero">
        <div class="sim-verdict">
          <b>{{ simPassCount }}</b>
          <span>通过门禁</span>
        </div>
        <div class="sim-verdict danger">
          <b>{{ simFailCount }}</b>
          <span>被拦截</span>
        </div>
        <div class="sim-desc">
          拖动阈值，实时评估当前 {{ runs.length }} 个评测版本是否满足发布条件。
          <b>{{ simFailCount ? `${simFailCount} 个版本将被阻断` : '当前阈值下全部可发布' }}</b>
        </div>
      </div>

      <!-- 阈值控制：三项指标滑块，范围为 50%~100%，改动即时反映到下方矩阵 -->
      <div class="sim-controls">
        <div v-for="t in thresholdDefs" :key="t.key" class="sim-control">
          <span class="sim-control-label">{{ t.label }}</span>
          <el-slider v-model="thresholds[t.key]" :min="50" :max="100" :step="1" size="small" />
          <b>{{ thresholds[t.key] }}<small>%</small></b>
        </div>
      </div>

      <!-- 模拟矩阵：每个评测版本一行，逐指标画出「实际值条 + 竖线阈值」，任一不达标即 FAIL -->
      <div class="sim-matrix">
        <div v-for="r in simRows" :key="r.id" class="sim-run" :class="{ fail: !r.pass }">
          <div class="sim-run-head">
            <div class="flex-center gap-8">
              <b class="ellipsis">{{ r.name }}</b>
              <span class="pill">{{ r.datasetName }}</span>
            </div>
            <span class="pill" :class="r.pass ? 'brand' : 'rose'">{{ r.pass ? 'PASS' : 'FAIL' }}</span>
          </div>
          <div v-for="m in r.items" :key="m.label" class="sim-metric">
            <span class="sim-metric-label">{{ m.label }}</span>
            <div class="sim-track">
              <span class="sim-threshold" :style="{ left: `${m.rule}%` }" />
              <i :class="m.value >= m.rule ? 'ok' : 'bad'" :style="{ width: `${Math.min(100, m.value)}%` }" />
            </div>
            <b :class="m.value >= m.rule ? 'ok-text' : 'bad-text'">{{ m.value.toFixed(1) }}%</b>
          </div>
        </div>
        <div v-if="!simRows.length" class="empty">暂无评测运行数据</div>
      </div>
      <!-- 底部说明：解释竖线阈值与进度条含义 -->
      <div class="sim-tip">
        <el-icon><InfoFilled /></el-icon>
        <span>竖线为当前阈值，绿色进度表示达标；门禁规则与 Prompt 发布流水线共用同一套判定。</span>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import ChartBox from '@/components/ChartBox.vue'
import { evalApi } from '@/api'

// 列表加载标记（驱动运行记录表格 loading）
const loading = ref(true)
// 提交中标记（发起评测按钮 loading）
const saving = ref(false)
// 评测数据集列表
const datasets = ref<any[]>([])
// 评测运行记录列表
const runs = ref<any[]>([])
// 门禁榜单排名数据
const leaderboard = ref<any[]>([])
// 门禁汇总（pass / fail / threshold）
const gate = ref<any>({})
// 发起评测的可选项：数据集、模型、Prompt
const options = ref<any>({ datasets: [], models: [], prompts: [] })
// 运行记录搜索关键词
const keyword = ref('')
// 门禁结果筛选：'' 全部 / PASS / FAIL
const gateFilter = ref('')
// 运行详情抽屉开关
const drawer = ref(false)
// 当前展示的运行详情
const detail = ref<any>(null)
// 发起评测弹窗开关
const createVisible = ref(false)
// 门禁模拟器弹窗开关
const gateSimVisible = ref(false)
// 模拟器阈值（百分比）：Recall@5、引用正确率、答案正确率
const thresholds = reactive({ recall: 85, citation: 85, answer: 80 })
// 发起评测表单：名称、数据集、模型、Prompt 版本与关联 Agent
const form = reactive({ name: '', datasetId: '', model: '', promptVersion: '', agentName: '教学助理' })

// 模拟器阈值项定义：key 与 thresholds 字段对应，label 用于展示
const thresholdDefs = [
  { key: 'recall', label: 'Recall@5' },
  { key: 'citation', label: '引用正确率' },
  { key: 'answer', label: '答案正确率' }
] as const

// 模拟结果：把每条运行的三项指标换算成百分比，并逐项与当前阈值比较，全部达标才 pass
const simRows = computed(() =>
  runs.value.map((r) => {
    const metrics = r.metrics || {}
    const items = [
      { label: 'Recall@5', value: Number(metrics.recall5 || 0) * 100, rule: thresholds.recall },
      { label: '引用正确率', value: Number(metrics.citationAccuracy || 0) * 100, rule: thresholds.citation },
      { label: '答案正确率', value: Number(metrics.answerAccuracy || 0) * 100, rule: thresholds.answer }
    ]
    return {
      id: r.id,
      name: r.name,
      datasetName: r.datasetName,
      items,
      pass: items.every((m) => m.value >= m.rule)
    }
  })
)
// 模拟通过数量
const simPassCount = computed(() => simRows.value.filter((r) => r.pass).length)
// 模拟被拦截数量（总数 - 通过数）
const simFailCount = computed(() => simRows.value.length - simPassCount.value)

// 用例总量：所有数据集用例数之和
const totalCases = computed(() => datasets.value.reduce((sum, d) => sum + (d.cases || 0), 0))
// 门禁通过的运行数（按运行记录本地统计）
const passCount = computed(() => runs.value.filter((r) => r.gate === 'PASS').length)
// 门禁通过率：以 gate.pass / (pass + fail) 计算并四舍五入为整数
const passRate = computed(() => {
  const total = (gate.value.pass ?? 0) + (gate.value.fail ?? 0)
  if (!total) return 0
  return Math.round(((gate.value.pass ?? 0) / total) * 100)
})
// 榜单平均综合分，保留一位小数；无数据时返回 '-'
const avgScore = computed(() => {
  if (!leaderboard.value.length) return '-'
  const avg = leaderboard.value.reduce((sum, r) => sum + Number(r.score || 0), 0) / leaderboard.value.length
  return avg.toFixed(1)
})
// 最近一次运行（列表首项）
const latestRun = computed(() => runs.value[0])
// 运行记录筛选：关键词命中名称/模型/数据集 + 门禁结果筛选
const filteredRuns = computed(() =>
  runs.value.filter((r) => {
    const kw = keyword.value.trim().toLowerCase()
    const hitKw = !kw || `${r.name} ${r.model} ${r.datasetName}`.toLowerCase().includes(kw)
    return hitKw && (!gateFilter.value || r.gate === gateFilter.value)
  })
)
// Prompt 版本选项：把 Prompt 列表拍平为 { name, version } 结构供下拉使用
const promptVersions = computed(() => {
  const list: any[] = []
  ;(options.value.prompts || []).forEach((p: any) => {
    list.push({ name: p.name, version: p.currentVersion })
  })
  return list
})

// 详情页展示的六项核心指标定义（key 与接口 metrics/baseline/delta 字段对应）
const metricDefs = [
  { key: 'recall5', label: 'Recall@5' },
  { key: 'ndcg10', label: 'nDCG@10' },
  { key: 'citationAccuracy', label: '引用正确率' },
  { key: 'answerAccuracy', label: '答案正确率' },
  { key: 'refusalPrecision', label: '拒答精确率' },
  { key: 'injectionBlockRate', label: '注入拦截率' }
]

// 指标明细行：合并当前值、基线与 delta，缺失值统一按 0 处理
const metricRows = computed(() => {
  if (!detail.value) return []
  return metricDefs.map((m) => ({
    ...m,
    value: Number(detail.value.metrics?.[m.key] || 0),
    base: Number(detail.value.baseline?.[m.key] || 0),
    delta: Number(detail.value.delta?.[m.key] || 0)
  }))
})

// 雷达图配置：六维指标对比「本次评测」与「基线」，均归一化到 0~1
const radarOption = computed(() => {
  if (!detail.value) return {}
  // 本次评测值与基线值分别按 metricDefs 顺序取值
  const values = metricDefs.map((m) => Number(detail.value.metrics?.[m.key] || 0))
  const bases = metricDefs.map((m) => Number(detail.value.baseline?.[m.key] || 0))
  return {
    tooltip: {},
    // 图例置于底部，圆形小色块
    legend: {
      bottom: 0,
      icon: 'roundRect',
      itemWidth: 10,
      itemHeight: 10,
      textStyle: { color: '#8492a6', fontSize: 11 }
    },
    // 雷达坐标系：半径、中心、六个指标名称与网格线样式
    radar: {
      radius: '62%',
      center: ['50%', '46%'],
      indicator: metricDefs.map((m) => ({ name: m.label, max: 1 })),
      axisName: { color: '#8492a6', fontSize: 11 },
      splitLine: { lineStyle: { color: 'rgba(100,116,139,0.18)' } },
      splitArea: { areaStyle: { color: ['rgba(109,94,248,0.03)', 'rgba(18,160,133,0.03)'] } },
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.18)' } }
    },
    series: [
      {
        type: 'radar',
        symbolSize: 4,
        // data[0] 为本次评测（紫色实线填充），data[1] 为基线（灰色虚线）
        data: [
          {
            value: values,
            name: '本次评测',
            itemStyle: { color: '#6d5ef8' },
            areaStyle: { color: 'rgba(109,94,248,0.22)' },
            lineStyle: { width: 2 }
          },
          {
            value: bases,
            name: '基线',
            itemStyle: { color: '#94a3b8' },
            areaStyle: { color: 'rgba(148,163,184,0.12)' },
            lineStyle: { width: 1.5, type: 'dashed' }
          }
        ]
      }
    ]
  }
})

// 百分比格式化：0~1 的数值转成「xx.x%」，空值返回 '-'
function pct(v: any) {
  if (v === undefined || v === null) return '-'
  return `${(Number(v) * 100).toFixed(1)}%`
}

// 数据集类型 → 图标主题色映射
function dsTone(type: string) {
  return { 知识问答: 'violet', 意图识别: 'cyan', 安全红队: 'rose', 教学评分: 'amber' }[type] || ''
}
// 数据集类型 → 图标组件名映射，未匹配时用 Files
function dsIcon(type: string) {
  return { 知识问答: 'Reading', 意图识别: 'ChatDotRound', 安全红队: 'Lock', 教学评分: 'Medal' }[type] || 'Files'
}

// 并发加载四份数据：数据集、运行记录、门禁榜单（含 rows 与 gate）与可选项
async function loadAll() {
  loading.value = true
  try {
    const [ds, rs, lb, op] = await Promise.all([
      evalApi.datasets(),
      evalApi.runs(),
      evalApi.leaderboard(),
      evalApi.options()
    ])
    datasets.value = ds
    runs.value = rs
    leaderboard.value = lb.rows || []
    gate.value = lb.gate || {}
    options.value = op
  } finally {
    loading.value = false
  }
}

// 打开运行详情：先取详情再打开抽屉，避免抽屉出现空白闪烁
async function openDetail(row: any) {
  detail.value = await evalApi.runDetail(row.id)
  drawer.value = true
}

// 打开发起评测弹窗：名称带当前时间戳，默认选中首个数据集 / 模型 / Prompt 版本
function openCreate() {
  Object.assign(form, {
    name: `评测 · ${new Date().toLocaleString('zh-CN', { hour12: false })}`,
    datasetId: datasets.value[0]?.id || '',
    model: options.value.models?.[0]?.id || '',
    promptVersion: promptVersions.value[0]?.version || 'v12',
    agentName: '教学助理'
  })
  createVisible.value = true
}

// 数据集卡片上的「用它评测」：复用新建流程，并覆盖数据集与名称
function quickRun(d: any) {
  openCreate()
  form.datasetId = d.id
  form.name = `${d.name} · 回归评测`
}

// 提交评测：创建运行 → 提示 → 关闭弹窗 → 刷新全部数据
async function submitRun() {
  saving.value = true
  try {
    await evalApi.createRun({ ...form })
    ElMessage.success('评测任务已创建并完成门禁校验')
    createVisible.value = false
    await loadAll()
  } finally {
    saving.value = false
  }
}

// 挂载时加载评测数据
onMounted(loadAll)
</script>

<style scoped>
.grow {
  flex: 1;
}
/* 主体双栏：左侧数据集资产占 1.55 份，右侧门禁榜单占 1 份 */
.eval-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}
.ds-card {
  padding-bottom: 8px;
}
/* 数据集卡片双列排布 */
.ds-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  padding: 16px 22px 18px;
}
/* 数据集条目：悬停时描边加深、轻微上浮 */
.ds-item {
  border: 1px solid var(--border);
  border-radius: 14px;
  padding: 14px 16px;
  background: var(--bg-card);
  transition: border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease;
}
.ds-item:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
  transform: translateY(-1px);
}
.ds-item .icon-tile {
  width: 34px;
  height: 34px;
  font-size: 15px;
  border-radius: 10px;
}
.ds-item b {
  font-size: 13px;
}
.ds-item p {
  margin: 10px 0;
  font-size: 12px;
  color: var(--text-2);
  line-height: 1.6;
  min-height: 38px;
}
.ds-cases {
  text-align: right;
  line-height: 1.1;
}
.ds-cases b {
  display: block;
  font-size: 18px;
  letter-spacing: -0.02em;
}
.ds-cases span {
  font-size: 10px;
  color: var(--text-3);
}
.ds-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
  padding-top: 9px;
  border-top: 1px dashed var(--border);
}
.ds-foot .el-button {
  height: auto;
  padding: 0;
  font-size: 11.5px;
}
.gate-card {
  padding-bottom: 12px;
}
.gate-ring-row {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 22px 6px;
}
/* 通过率圆环：conic-gradient 由 --pct 控制扫过角度，::after 挖出内圆 */
.gate-ring {
  width: 118px;
  height: 118px;
  flex: none;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: conic-gradient(#12a085 calc(var(--pct) * 1%), rgba(100, 116, 139, 0.14) 0);
  position: relative;
}
.gate-ring::after {
  content: '';
  position: absolute;
  inset: 10px;
  border-radius: 50%;
  background: var(--bg-card);
}
.ring-inner {
  position: relative;
  z-index: 1;
  text-align: center;
  line-height: 1.15;
}
.ring-inner b {
  font-size: 24px;
  letter-spacing: -0.03em;
}
.ring-inner small {
  font-size: 11px;
  font-weight: 500;
  color: var(--text-3);
}
.ring-inner span {
  display: block;
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 2px;
}
.gate-facts {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.gate-facts div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.gate-facts b {
  font-size: 13px;
  text-align: right;
}
/* 门禁榜单列表：纵向堆叠，行悬停加深描边 */
.rank-list {
  padding: 4px 22px 8px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.rank-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-card);
  transition: border-color 0.2s ease;
}
.rank-row:hover {
  border-color: var(--border-strong);
}
.rank-no {
  width: 22px;
  height: 22px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 7px;
  font-size: 11px;
  font-weight: 700;
  color: var(--text-3);
  background: var(--bg-soft);
}
.rank-no.top {
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
}
.rank-row b {
  font-size: 12.5px;
}
.rank-score {
  font-size: 13px;
  color: var(--brand-700);
  font-variant-numeric: tabular-nums;
}
.rank-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 3px 0 6px;
  font-size: 10.5px;
  color: var(--text-3);
}
.rank-meta .status-tag {
  height: 18px;
  font-size: 10px;
  padding: 0 6px;
}
/* 运行详情头部：默认绿调渐变，.is-fail 切换为红/橙警示渐变 */
.run-hero {
  border-radius: 16px;
  padding: 18px 20px;
  border: 1px solid var(--border);
  background: linear-gradient(135deg, rgba(109, 94, 248, 0.1), rgba(18, 160, 133, 0.05));
  margin-bottom: 18px;
}
.run-hero.is-fail {
  background: linear-gradient(135deg, rgba(244, 63, 94, 0.09), rgba(245, 158, 11, 0.05));
}
.run-id {
  color: var(--text-3);
  margin-bottom: 4px;
}
.run-hero h2 {
  margin: 0;
  font-size: 19px;
  letter-spacing: -0.02em;
}
.run-gate {
  font-size: 18px;
  font-weight: 800;
  letter-spacing: 0.02em;
  color: #0f766e;
  padding: 6px 14px;
  border-radius: 10px;
  background: rgba(18, 160, 133, 0.13);
  border: 1px solid rgba(18, 160, 133, 0.24);
}
.is-fail .run-gate {
  color: #be123c;
  background: rgba(244, 63, 94, 0.12);
  border-color: rgba(244, 63, 94, 0.24);
}
.run-hero-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 12px;
  font-size: 11.5px;
  color: var(--text-2);
}
.run-hero-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.run-conclusion {
  margin: 12px 0 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
  padding-top: 10px;
  border-top: 1px dashed var(--border);
}
.detail-section {
  margin-bottom: 20px;
}
.detail-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 650;
  margin-bottom: 10px;
}
/* 指标明细网格：三列等宽小卡 */
.metric-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 6px;
}
.metric-cell {
  padding: 11px 12px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-card);
}
.metric-cell b {
  display: block;
  font-size: 17px;
  letter-spacing: -0.02em;
  margin: 3px 0 7px;
}
.metric-cell .metric-bar {
  margin-bottom: 6px;
}
.metric-cell .up {
  color: #0f766e;
  font-weight: 650;
}
.metric-cell .down {
  color: #be123c;
  font-weight: 650;
}
.case-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
/* 逐条用例卡片：期望 / 实际答案左右两列对照 */
.case-card {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 12px 14px;
  background: var(--bg-card);
}
.case-score {
  font-size: 13px;
  color: var(--brand-700);
}
.case-q {
  margin: 8px 0;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-1);
}
.case-answer {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.case-answer div {
  padding: 8px 10px;
  border-radius: 9px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.case-answer p {
  margin: 3px 0 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-2);
}
.gate-note {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 4px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px dashed var(--border-strong);
  font-size: 11.5px;
  color: var(--text-2);
  line-height: 1.6;
}
/* 响应式：1280px 以下主体改单栏；900px 以下数据集与指标网格改单列 */
@media (max-width: 1280px) {
  .eval-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 900px) {
  .ds-list,
  .metric-grid {
    grid-template-columns: 1fr;
  }
}
/* 门禁模拟器入口：虚线上边框的紫色提示条，悬停加深底色 */
.gate-sim-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin: 0 22px 14px;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px dashed rgba(109, 94, 248, 0.35);
  background: rgba(109, 94, 248, 0.05);
  color: #5b4be0;
  font-size: 12px;
  font-weight: 550;
  cursor: pointer;
  transition: background 0.2s ease, border-color 0.2s ease;
}
.gate-sim-entry:hover {
  background: rgba(109, 94, 248, 0.1);
  border-color: rgba(109, 94, 248, 0.55);
}
html.dark .gate-sim-entry {
  color: #c4bcff;
}
/* 模拟器头部：通过 / 拦截两个结论块 + 说明文字 */
.sim-hero {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border-radius: 14px;
  background: linear-gradient(120deg, rgba(18, 160, 133, 0.09), rgba(109, 94, 248, 0.05));
  border: 1px solid var(--border);
}
.sim-verdict {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 78px;
  padding: 8px 12px;
  border-radius: 11px;
  background: rgba(18, 160, 133, 0.1);
  border: 1px solid rgba(18, 160, 133, 0.2);
}
.sim-verdict b {
  font-size: 22px;
  line-height: 1.1;
  color: #0f766e;
  letter-spacing: -0.03em;
}
.sim-verdict span {
  font-size: 10px;
  color: var(--text-2);
}
.sim-verdict.danger {
  background: rgba(244, 63, 94, 0.08);
  border-color: rgba(244, 63, 94, 0.2);
}
.sim-verdict.danger b {
  color: #be123c;
}
.sim-desc {
  flex: 1;
  font-size: 12px;
  line-height: 1.65;
  color: var(--text-2);
}
.sim-desc b {
  display: block;
  margin-top: 3px;
  color: var(--text-1);
}
.sim-controls {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 16px 0;
}
.sim-control {
  display: grid;
  grid-template-columns: 92px minmax(0, 1fr) 52px;
  align-items: center;
  gap: 14px;
}
.sim-control-label {
  font-size: 12px;
  color: var(--text-2);
}
.sim-control b {
  text-align: right;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.sim-control b small {
  font-size: 9px;
  color: var(--text-3);
  margin-left: 1px;
}
.sim-matrix {
  display: flex;
  flex-direction: column;
  gap: 9px;
  max-height: 300px;
  overflow-y: auto;
  padding-right: 4px;
}
.sim-run {
  padding: 10px 12px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.sim-run.fail {
  border-color: rgba(244, 63, 94, 0.28);
  background: rgba(244, 63, 94, 0.035);
}
.sim-run-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 7px;
}
.sim-run-head b {
  font-size: 12px;
}
.sim-run-head .pill {
  height: 20px;
  font-size: 10px;
  padding: 0 7px;
}
.sim-metric {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr) 54px;
  align-items: center;
  gap: 10px;
  margin-top: 4px;
}
.sim-metric-label {
  font-size: 10.5px;
  color: var(--text-3);
}
/* 指标进度轨道：相对定位，供实际值条与阈值竖线绝对定位 */
.sim-track {
  position: relative;
  height: 8px;
  border-radius: 999px;
  background: rgba(100, 116, 139, 0.12);
}
.sim-track i {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: inherit;
  background: linear-gradient(90deg, #0e7c66, #34d3a3);
}
.sim-track i.bad {
  background: linear-gradient(90deg, #be123c, #fb7185);
}
.sim-threshold {
  position: absolute;
  top: -3px;
  bottom: -3px;
  width: 2px;
  border-radius: 2px;
  background: #6d5ef8;
  z-index: 2;
  transform: translateX(-1px);
}
.sim-metric b {
  font-size: 11px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.ok-text {
  color: #0f766e;
}
.bad-text {
  color: #be123c;
}
.sim-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin-top: 12px;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px dashed var(--border-strong);
  background: var(--bg-soft);
  font-size: 11px;
  line-height: 1.6;
  color: var(--text-2);
}

</style>
