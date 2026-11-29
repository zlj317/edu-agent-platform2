<!--
  成本与用量页面（Governance / Cost）
  用途：按模型、能力与租户维度拆解 Token 与费用，展示预算执行、预算预测、模型替换节省模拟与租户配额管理。
  数据来源：costApi.summary({ days }) 获取汇总（byModel / byTool / trend / quota 等），costApi.records({ page, size, tenantId, model }) 分页获取明细，costApi.quota(...) 调整配额，/cost/export 导出 CSV。
  主要交互：切换统计周期、图表联动、租户/模型筛选分页、调整配额弹窗、导出明细。
-->
<template>
  <div class="page">
    <!-- 页面头部：统计周期选择、刷新与导出明细 -->
    <PageHeader
      eyebrow="Governance / Cost"
      title="成本与用量"
      subtitle="按模型、租户、能力三维拆分 Token 与费用，预算阈值、租户配额与用量明细全链路可追溯。"
    >
      <template #actions>
        <el-select v-model="days" style="width: 120px" @change="loadSummary">
          <el-option label="近 7 天" :value="7" />
          <el-option label="近 14 天" :value="14" />
          <el-option label="近 30 天" :value="30" />
        </el-select>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="exportCsv"><el-icon><Download /></el-icon> 导出明细</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：周期总成本、本月累计、Token 消耗、模型调用与平均单次成本 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Wallet /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">¥{{ money(summary.totalCost) }}<small>元</small></div>
          <div class="ms-label">周期总成本</div>
        </div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Calendar /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">¥{{ money(summary.monthCost) }}<small>元</small></div>
          <div class="ms-label">本月累计</div>
        </div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Coin /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">{{ compact(summary.totalTokens) }}<small>tokens</small></div>
          <div class="ms-label">Token 消耗</div>
        </div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><Connection /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">{{ compact(summary.totalCalls) }}<small>次</small></div>
          <div class="ms-label">模型调用</div>
        </div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Odometer /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">¥{{ avgCallCost }}<small>/次</small></div>
          <div class="ms-label">平均单次成本</div>
        </div>
      </div>
    </div>

    <div class="cost-grid section">
      <!-- 左：成本与 Token 双轴趋势折线图 -->
      <div class="card chart-card">
        <div class="card-head">
          <div>
            <div class="card-title">成本与 Token 趋势</div>
            <div class="card-sub">按日聚合费用（元）与 Token 消耗，双轴对照</div>
          </div>
          <div class="chip-list">
            <span class="pill brand"><i class="legend-dot" /> 费用</span>
            <span class="pill violet"><i class="legend-dot violet" /> Token</span>
          </div>
        </div>
        <ChartBox :option="trendOption" :height="308" />
      </div>

      <!-- 右：月度预算执行，圆环由 --pct（占用百分比）与 --ring（预警变色）驱动 -->
      <div class="card budget-card">
        <div class="card-head">
          <div>
            <div class="card-title">月度预算执行</div>
            <div class="card-sub">超出 85% 触发预警，超出 100% 自动限流</div>
          </div>
          <StatusTag :status="budgetStatus" />
        </div>
        <!-- 预算圆环：占用超过 85% 时 --ring 切换为琥珀色 -->
        <div class="budget-ring-row">
          <div
            class="budget-ring"
            :style="{ '--pct': `${Math.min(100, summary.budgetUsedPercent || 0)}%`, '--ring': budgetColor }"
          >
            <div class="ring-inner">
              <b>{{ summary.budgetUsedPercent ?? 0 }}<small>%</small></b>
              <span>预算占用</span>
            </div>
          </div>
          <div class="budget-facts">
            <div><span class="dim tiny">月度预算</span><b>¥{{ money(summary.budget) }}</b></div>
            <div><span class="dim tiny">已消耗</span><b>¥{{ money(summary.monthCost) }}</b></div>
            <div><span class="dim tiny">剩余额度</span><b>¥{{ money(budgetLeft) }}</b></div>
          </div>
        </div>
        <div class="budget-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>预算使用率按自然月统计，租户级配额可在下方分别调整。</span>
        </div>
      </div>
    </div>

    <div class="finops-grid section">
      <!-- 左：预算预测，按日均消耗外推月末支出并标注超支风险 -->
      <div class="card forecast-card">
        <div class="card-head">
          <div>
            <div class="card-title">预算预测</div>
            <div class="card-sub">按本月日均消耗外推月末支出</div>
          </div>
          <span class="pill" :class="forecast.risk ? 'rose' : 'brand'">{{ forecast.risk ? '存在超支风险' : '预算健康' }}</span>
        </div>
        <div class="forecast-body">
          <div class="forecast-main">
            <div>
              <span class="dim tiny">月末预测支出</span>
              <b>¥{{ money(forecast.projected) }}</b>
            </div>
            <span class="tiny" :class="forecast.risk ? 'bad-text' : 'ok-text'">
              较预算{{ forecast.risk ? '超出' : '结余' }}
              ¥{{ money(Math.abs(forecast.projected - Number(summary.budget || 0))) }}
            </span>
          </div>
          <!-- 预测条：已用进度 + 预测位置竖线 + 预算上限竖线（右端） -->
          <div class="forecast-bar">
            <span class="fb-used" :style="{ width: `${usedPct}%` }" />
            <span class="fb-forecast" :style="{ left: `${Math.min(100, forecastPct)}%` }" />
            <span class="fb-budget" />
          </div>
          <div class="forecast-legend">
            <span><i class="lg used" /> 已用 {{ usedPct }}%</span>
            <span><i class="lg fc" /> 预测 {{ Math.round(forecastPct) }}%</span>
            <span><i class="lg budget" /> 预算 100%</span>
          </div>
          <div class="forecast-facts">
            <div><span class="dim tiny">日均消耗</span><b>¥{{ money(forecast.dailyAvg) }}</b></div>
            <div><span class="dim tiny">本月剩余</span><b>{{ forecast.daysLeft }} 天</b></div>
            <div><span class="dim tiny">预计触顶</span><b :class="forecast.risk ? 'bad-text' : ''">{{ forecast.exhaustDate }}</b></div>
          </div>
        </div>
      </div>

      <!-- 右：模型替换节省模拟，选择迁移前后模型与迁移比例，实时估算节省金额 -->
      <div class="card saving-card">
        <div class="card-head">
          <div>
            <div class="card-title">模型替换节省模拟</div>
            <div class="card-sub">把部分流量从高成本模型迁移到私有化模型</div>
          </div>
          <span class="pill violet">FinOps</span>
        </div>
        <div class="saving-body">
          <div class="saving-selects">
            <el-select v-model="saving.from" size="small" style="width: 44%">
              <el-option v-for="m in summary.byModel || []" :key="m.model" :label="m.name" :value="m.model" />
            </el-select>
            <el-icon class="dim"><Right /></el-icon>
            <el-select v-model="saving.to" size="small" style="width: 44%">
              <el-option v-for="m in summary.byModel || []" :key="m.model" :label="m.name" :value="m.model" />
            </el-select>
          </div>
          <div class="saving-shift">
            <span class="tiny dim">迁移比例</span>
            <el-slider v-model="saving.shift" :min="10" :max="80" :step="5" size="small" />
            <b>{{ saving.shift }}%</b>
          </div>
          <div class="saving-result">
            <div><span class="dim tiny">月度节省</span><b class="ok-text">¥{{ money(savingResult.saving) }}</b></div>
            <div><span class="dim tiny">预测月成本</span><b>¥{{ money(savingResult.cost) }}</b></div>
            <div><span class="dim tiny">单位成本降幅</span><b>{{ savingResult.drop }}%</b></div>
          </div>
          <p class="saving-note">{{ savingResult.note }}</p>
        </div>
      </div>
    </div>

    <div class="split-grid section">
      <!-- 左：模型成本占比，环形图 + 右侧明细（颜色与图例通过 palette 下标对应） -->
      <div class="card">
        <div class="card-head">
          <div>
            <div class="card-title">模型成本占比</div>
            <div class="card-sub">按费用倒序，展示厂商与调用量</div>
          </div>
        </div>
        <div class="model-split">
          <ChartBox :option="modelPieOption" :height="248" />
          <div class="model-rows">
            <div v-for="(m, i) in summary.byModel || []" :key="m.model" class="model-row">
              <span class="model-dot" :style="{ background: palette[i % palette.length] }" />
              <div class="grow">
                <div class="flex-between">
                  <b class="ellipsis">{{ m.name }}</b>
                  <b class="tiny">¥{{ money(micro(m.costMicros)) }}</b>
                </div>
                <div class="flex-between model-meta">
                  <span>{{ m.vendor }} · {{ compact(m.tokens) }} tokens · {{ compact(m.calls) }} 次</span>
                  <span>{{ m.share }}%</span>
                </div>
                <div class="metric-bar violet" :style="{ '--c': palette[i % palette.length] }">
                  <span :style="{ width: `${m.share}%` }" />
                </div>
              </div>
            </div>
            <div v-if="!summary.byModel?.length" class="empty">暂无用量数据</div>
          </div>
        </div>
      </div>

      <!-- 右：能力维度成本排行（模型推理 / 知识检索 / 仿真与教务工具） -->
      <div class="card">
        <div class="card-head">
          <div>
            <div class="card-title">能力维度成本</div>
            <div class="card-sub">模型推理、知识检索、仿真与教务工具</div>
          </div>
          <span class="pill">Top {{ (summary.byTool || []).length }}</span>
        </div>
        <div class="tool-cost-list">
          <div v-for="(t, i) in summary.byTool || []" :key="t.tool" class="tool-cost-row">
            <span class="tool-rank">{{ i + 1 }}</span>
            <div class="grow">
              <div class="flex-between">
                <b>{{ t.tool }}</b>
                <b class="tiny">¥{{ money(micro(t.costMicros)) }}</b>
              </div>
              <div class="flex-between tiny dim">
                <span>{{ t.category }} · {{ compact(t.calls) }} 次调用</span>
                <span>{{ toolShare(t.costMicros) }}%</span>
              </div>
              <div class="metric-bar cyan">
                <span :style="{ width: `${Math.min(100, Number(toolShare(t.costMicros)))}%` }" />
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 租户配额表：日 Token 配额使用率按阈值变色，行内可调整配额 -->
    <div class="card table-card section">
      <div class="table-toolbar">
        <div>
          <div class="card-title">租户配额</div>
          <div class="card-sub">配额按日 Token 上限控制，调整后即时生效</div>
        </div>
        <span class="pill brand">{{ (summary.quota || []).length }} 个租户</span>
      </div>
      <el-table :data="summary.quota || []" row-key="tenantId">
        <el-table-column label="租户" min-width="170">
          <template #default="{ row }">
            <b>{{ row.tenant }}</b>
            <div class="mono dim">{{ row.tenantId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="日 Token 配额" width="150" align="right">
          <template #default="{ row }">{{ compact(row.dailyLimit) }}</template>
        </el-table-column>
        <el-table-column label="已使用" width="150" align="right">
          <template #default="{ row }">{{ compact(row.used) }}</template>
        </el-table-column>
        <el-table-column label="使用率" min-width="220">
          <template #default="{ row }">
            <div class="quota-bar">
              <div class="metric-bar" :class="quotaTone(row.percent)"><span :style="{ width: `${Math.min(100, row.percent)}%` }" /></div>
              <b :class="quotaTone(row.percent)">{{ row.percent }}%</b>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="月度预算" width="130" align="right">
          <template #default="{ row }">¥{{ money(row.monthlyBudget) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" type="primary" @click="openQuota(row)">调整配额</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 用量明细表：按租户 / 模型筛选，服务端分页 -->
    <div class="card table-card section">
      <div class="table-toolbar">
        <div>
          <div class="card-title">用量明细</div>
          <div class="card-sub">逐次模型调用的 Token 与费用记录</div>
        </div>
        <div class="toolbar">
          <el-select v-model="recordTenant" placeholder="全部租户" clearable style="width: 160px" @change="loadRecords(1)">
            <el-option v-for="q in summary.quota || []" :key="q.tenantId" :label="q.tenant" :value="q.tenantId" />
          </el-select>
          <el-select v-model="recordModel" placeholder="全部模型" clearable style="width: 190px" @change="loadRecords(1)">
            <el-option v-for="m in summary.byModel || []" :key="m.model" :label="m.name" :value="m.model" />
          </el-select>
        </div>
      </div>
      <el-table v-loading="recordLoading" :data="records.list || []" row-key="id">
        <el-table-column prop="id" label="记录 ID" width="140">
          <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
        </el-table-column>
        <el-table-column label="租户" width="130">
          <template #default="{ row }">{{ row.tenant }}</template>
        </el-table-column>
        <el-table-column label="应用" width="130">
          <template #default="{ row }"><span class="tiny">{{ row.appId }}</span></template>
        </el-table-column>
        <el-table-column label="模型" min-width="180">
          <template #default="{ row }">
            <div>{{ row.modelName }}</div>
            <div class="mono dim">{{ row.model }}</div>
          </template>
        </el-table-column>
        <el-table-column label="提示词" width="100" align="right">
          <template #default="{ row }">{{ compact(row.promptTokens) }}</template>
        </el-table-column>
        <el-table-column label="补全" width="100" align="right">
          <template #default="{ row }">{{ compact(row.completionTokens) }}</template>
        </el-table-column>
        <el-table-column label="总 Token" width="108" align="right">
          <template #default="{ row }"><b>{{ compact(row.tokens) }}</b></template>
        </el-table-column>
        <el-table-column label="成本" width="100" align="right">
          <template #default="{ row }"><span class="cost-amount">¥{{ row.cost }}</span></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" width="160" />
      </el-table>
      <!-- 分页器：页码变化时以新页码重新拉取明细 -->
      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="records.total || 0"
          layout="total, prev, pager, next"
          background
          @current-change="loadRecords"
        />
      </div>
    </div>

    <!-- 调整配额弹窗：展示租户与当前配额，仅可修改新日配额 -->
    <el-dialog v-model="quotaVisible" title="调整租户 Token 配额" width="min(440px, 94vw)">
      <el-form label-width="98px">
        <el-form-item label="租户">
          <el-input :model-value="quotaForm.tenant" disabled />
        </el-form-item>
        <el-form-item label="当前配额">
          <el-input :model-value="compact(quotaForm.current)" disabled />
        </el-form-item>
        <el-form-item label="新日配额">
          <el-input-number v-model="quotaForm.dailyLimit" :min="10000" :step="1000000" style="width: 100%" />
        </el-form-item>
      </el-form>
      <div class="quota-hint">
        <el-icon><InfoFilled /></el-icon>
        <span>建议按租户规模设置，调低配额后超额请求将被网关直接拦截。</span>
      </div>
      <template #footer>
        <el-button @click="quotaVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingQuota" @click="saveQuota">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import ChartBox from '@/components/ChartBox.vue'
import { costApi } from '@/api'
import { download } from '@/api/http'

// 图表与图例配色板：模型占比环形图按下标循环取色，与右侧明细色点保持一致
const palette = ['#12a085', '#6d5ef8', '#0891b2', '#f59e0b', '#f43f5e', '#3b82f6', '#10b981']

// 统计周期（天数），默认近 14 天，变化时重新拉取汇总
const days = ref(14)
// 汇总数据：按模型 / 租户 / 趋势 / 能力 / 配额等维度
const summary = ref<any>({ byModel: [], byTenant: [], trend: [], byTool: [], quota: [] })
// 用量明细分页数据：list + total
const records = ref<any>({ list: [], total: 0 })
// 明细加载标记
const recordLoading = ref(false)
// 明细当前页码
const page = ref(1)
// 明细每页条数
const size = ref(10)
// 明细租户筛选
const recordTenant = ref('')
// 明细模型筛选
const recordModel = ref('')
// 调整配额弹窗开关
const quotaVisible = ref(false)
// 配额保存中标记
const savingQuota = ref(false)
// 配额表单：租户标识、名称、当前配额与新日配额
const quotaForm = reactive({ tenantId: '', tenant: '', current: 0, dailyLimit: 0 })

// 平均单次调用成本：总成本 / 总调用数，无调用时返回 '0.00'
const avgCallCost = computed(() => {
  const calls = Number(summary.value.totalCalls || 0)
  if (!calls) return '0.00'
  return (Number(summary.value.totalCost || 0) / calls).toFixed(3)
})
// 预算剩余额度：预算减本月成本，下限为 0
const budgetLeft = computed(() => Math.max(0, Number(summary.value.budget || 0) - Number(summary.value.monthCost || 0)))
// 预算状态：≥100% 已超额、≥85% 预警中，否则正常
const budgetStatus = computed(() => {
  const p = Number(summary.value.budgetUsedPercent || 0)
  if (p >= 100) return '已超额'
  if (p >= 85) return '预警中'
  return '正常'
})
// 预算圆环颜色：使用率 ≥85% 切换为琥珀色警示，否则品牌绿
const budgetColor = computed(() => (Number(summary.value.budgetUsedPercent || 0) >= 85 ? '#f59e0b' : '#12a085'))

// 模型替换模拟参数：迁移前模型、迁移后模型与迁移比例（%）
const saving = reactive({ from: '', to: '', shift: 30 })
// 已用预算百分比：向上取整并封顶 100
const usedPct = computed(() => Math.min(100, Math.round(Number(summary.value.budgetUsedPercent || 0))))

// 预算预测：按本月已过天数求日均消耗，外推整月支出并判断是否超支、预计触顶日期
const forecast = computed(() => {
  const now = new Date()
  // 已过天数（至少 1，避免除零）与当月总天数
  const day = Math.max(1, now.getDate())
  const daysInMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate()
  const monthCost = Number(summary.value.monthCost || 0)
  const budget = Number(summary.value.budget || 0)
  // 日均消耗与月末预测支出
  const dailyAvg = monthCost / day
  const projected = dailyAvg * daysInMonth
  // 预测支出超过预算即为超支风险
  const risk = budget > 0 && projected > budget
  // 按剩余额度 / 日均消耗估算还能支撑的天数
  const leftDays = dailyAvg > 0 ? Math.max(0, Math.ceil((budget - monthCost) / dailyAvg)) : 0
  let exhaustDate = '预算内'
  if (risk) {
    // 预计触顶日期 = 今天 + 可支撑天数，格式化为 月/日
    const d = new Date(now.getTime() + leftDays * 86400000)
    exhaustDate = `${d.getMonth() + 1}/${d.getDate()}`
  }
  return { projected, dailyAvg, risk, daysLeft: daysInMonth - day, exhaustDate }
})
// 预测支出占预算的百分比，用于预测条上竖线的定位
const forecastPct = computed(() =>
  Number(summary.value.budget) ? (forecast.value.projected / Number(summary.value.budget)) * 100 : 0
)

// 监听模型成本列表：默认迁移前取第一个模型，迁移后取单位 Token 成本最低的模型；
// immediate 保证首次加载数据后也能自动填充
watch(
  () => summary.value.byModel,
  (list: any[]) => {
    if (!list?.length) return
    if (!saving.from) saving.from = list[0].model
    if (!saving.to) {
      const cheapest = [...list].sort(
        (a, b) => Number(a.costMicros) / Math.max(1, Number(a.tokens)) - Number(b.costMicros) / Math.max(1, Number(b.tokens))
      )[0]
      saving.to = cheapest.model
    }
  },
  { immediate: true }
)

// 替换模型节省模拟结果：比较两模型单位 Token 成本，按迁移比例估算月度节省与单位成本降幅
const savingResult = computed(() => {
  const list = summary.value.byModel || []
  const from = list.find((m: any) => m.model === saving.from) || list[0]
  const to = list.find((m: any) => m.model === saving.to) || list[1]
  const monthCost = Number(summary.value.monthCost || 0)
  // 未选到两个不同模型时给出提示，不参与计算
  if (!from || !to || from.model === to.model) {
    return { saving: 0, cost: monthCost, drop: 0, note: '请选择两个不同的模型进行模拟' }
  }
  // 单位 Token 成本比：to/from，用于计算可节省比例
  const fromUnit = Number(from.costMicros) / Math.max(1, Number(from.tokens))
  const toUnit = Number(to.costMicros) / Math.max(1, Number(to.tokens))
  const rate = fromUnit > 0 ? toUnit / fromUnit : 1
  const fromMonthly = micro(from.costMicros)
  // 节省额 = 原模型月成本 × 迁移比例 × (1 - 成本比)
  const saved = fromMonthly * (saving.shift / 100) * Math.max(0, 1 - rate)
  return {
    saving: saved,
    cost: Math.max(0, monthCost - saved),
    drop: Math.round(Math.max(0, 1 - rate) * 100),
    note: `${from.name} 单位 Token 成本约为 ${to.name} 的 ${rate.toFixed(2)} 倍；按当前月度用量迁移 ${saving.shift}% 流量，预计每月可节省 ¥${saved.toFixed(2)}。`
  }
})

// 成本与 Token 趋势图（双 Y 轴折线）：费用用面积折线、Token 用紫色虚线，共用类目轴
const trendOption = computed(() => {
  const trend = summary.value.trend || []
  return {
    // 绘图区边距：左右预留双轴刻度空间
    grid: { left: 54, right: 58, top: 24, bottom: 46 },
    tooltip: { trigger: 'axis', axisPointer: { type: 'cross', label: { backgroundColor: '#0f172a' } } },
    // 类目轴：按日期展示，隐藏刻度线
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.map((t: any) => t.date),
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.25)' } },
      axisLabel: { color: '#8492a6', fontSize: 10.5 },
      axisTick: { show: false }
    },
    // 双数值轴：左轴为费用（元），右轴为 Token 量（千位折算为 k）
    yAxis: [
      {
        type: 'value',
        name: '费用(元)',
        nameTextStyle: { color: '#8492a6', fontSize: 10.5 },
        axisLabel: { color: '#8492a6', fontSize: 10.5 },
        splitLine: { lineStyle: { color: 'rgba(100,116,139,0.12)' } }
      },
      {
        type: 'value',
        name: 'Token',
        nameTextStyle: { color: '#8492a6', fontSize: 10.5 },
        axisLabel: { color: '#8492a6', fontSize: 10.5, formatter: (v: number) => (v >= 1000 ? `${v / 1000}k` : v) },
        splitLine: { show: false }
      }
    ],
    // 两条序列：费用（带渐变面积）与 Token（右轴虚线）
    series: [
      {
        name: '费用',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: trend.map((t: any) => t.cost),
        lineStyle: { width: 2.4, color: '#12a085' },
        itemStyle: { color: '#12a085' },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(18,160,133,0.24)' },
              { offset: 1, color: 'rgba(18,160,133,0)' }
            ]
          }
        }
      },
      {
        name: 'Token',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        symbol: 'none',
        data: trend.map((t: any) => t.tokens),
        lineStyle: { width: 1.8, color: '#6d5ef8', type: 'dashed' },
        itemStyle: { color: '#6d5ef8' }
      }
    ]
  }
})

// 模型成本占比环形图：data 按 palette 循环取色，隐藏标签由右侧图例行替代
const modelPieOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}<br/>¥{c}（{d}%）' },
  series: [
    {
      type: 'pie',
      radius: ['58%', '82%'],
      center: ['50%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 4 },
      label: { show: false },
      data: (summary.value.byModel || []).map((m: any, i: number) => ({
        value: micro(m.costMicros),
        name: m.name,
        itemStyle: { color: palette[i % palette.length] }
      }))
    }
  ]
}))

// 微单位金额转元：接口以 1/10000 元为单位存储，四舍五入到分
function micro(v: any) {
  return Math.round(Number(v || 0) / 10000) / 100
}
// 金额展示：超过 1 万折算「x.xw」，否则保留两位小数
function money(v: any) {
  const n = Number(v || 0)
  if (n >= 10000) return (n / 10000).toFixed(1) + 'w'
  return n.toFixed(2)
}
// 大数字压缩：百万级用 M、千级用 k，便于表格与 KPI 展示
function compact(v: any) {
  const n = Number(v || 0)
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(2) + 'M'
  if (n >= 1000) return (n / 1000).toFixed(1) + 'k'
  return String(n)
}
// 单个工具成本占全部能力成本的百分比（保留一位小数），用于进度条与占比文案
function toolShare(cost: any) {
  const total = (summary.value.byTool || []).reduce((sum: number, t: any) => sum + Number(t.costMicros || 0), 0)
  return total ? ((Number(cost || 0) / total) * 100).toFixed(1) : '0.0'
}
// 配额使用率 → 颜色档位：≥90% 红、≥70% 琥珀、其余紫
function quotaTone(percent: number) {
  if (percent >= 90) return 'rose'
  if (percent >= 70) return 'amber'
  return 'violet'
}

// 按当前周期加载汇总数据
async function loadSummary() {
  summary.value = await costApi.summary({ days: days.value })
}

// 加载用量明细：可传入指定页码（筛选项变化时传 1），并透传租户 / 模型过滤条件
async function loadRecords(p = page.value) {
  page.value = p
  recordLoading.value = true
  try {
    records.value = await costApi.records({
      page: page.value,
      size: size.value,
      tenantId: recordTenant.value || undefined,
      model: recordModel.value || undefined
    })
  } finally {
    recordLoading.value = false
  }
}

// 同时加载汇总与明细（刷新按钮 / 首次进入）
async function loadAll() {
  await Promise.all([loadSummary(), loadRecords()])
}

// 导出用量明细：调用下载接口生成带日期的 CSV，并提示已开始导出
function exportCsv() {
  download('/cost/export', `usage-${new Date().toISOString().slice(0, 10)}.csv`, {
    tenantId: recordTenant.value || undefined
  })
  ElMessage.success('已开始导出用量明细')
}

// 打开配额弹窗：把行数据回填到表单，当前配额与新配额初始一致
function openQuota(row: any) {
  Object.assign(quotaForm, {
    tenantId: row.tenantId,
    tenant: row.tenant,
    current: row.dailyLimit,
    dailyLimit: Number(row.dailyLimit || 1_000_000)
  })
  quotaVisible.value = true
}

// 保存配额：提交后关闭弹窗并只刷新汇总（配额表来自 summary）
async function saveQuota() {
  savingQuota.value = true
  try {
    await costApi.quota({ tenantId: quotaForm.tenantId, dailyLimit: quotaForm.dailyLimit })
    ElMessage.success('配额已更新')
    quotaVisible.value = false
    await loadSummary()
  } finally {
    savingQuota.value = false
  }
}

// 挂载时加载汇总与明细
onMounted(loadAll)
</script>

<style scoped>
.grow {
  flex: 1;
}
/* 成本趋势 + 预算执行双栏：趋势图占 1.75 份，预算卡占 1 份 */
.cost-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.75fr) minmax(0, 1fr);
  gap: 18px;
  align-items: stretch;
}
.chart-card {
  padding-bottom: 6px;
}
/* 图例色点：与图表主色一致 */
.legend-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #12a085;
  display: inline-block;
}
.legend-dot.violet {
  background: #6d5ef8;
}
.budget-card {
  padding-bottom: 16px;
  display: flex;
  flex-direction: column;
}
.budget-ring-row {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 22px 10px;
}
/* 预算圆环：conic-gradient 由 --pct 与 --ring 变量驱动，::after 挖出内圆 */
.budget-ring {
  width: 128px;
  height: 128px;
  flex: none;
  border-radius: 50%;
  display: grid;
  place-items: center;
  position: relative;
  background: conic-gradient(var(--ring) calc(var(--pct) * 1%), rgba(100, 116, 139, 0.14) 0);
}
.budget-ring::after {
  content: '';
  position: absolute;
  inset: 11px;
  border-radius: 50%;
  background: var(--bg-card);
}
.ring-inner {
  position: relative;
  z-index: 1;
  text-align: center;
  line-height: 1.16;
}
.ring-inner b {
  font-size: 25px;
  letter-spacing: -0.03em;
}
.ring-inner small {
  font-size: 11px;
  color: var(--text-3);
  font-weight: 500;
}
.ring-inner span {
  display: block;
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 2px;
}
.budget-facts {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 11px;
}
.budget-facts div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.budget-facts b {
  font-size: 13.5px;
}
.budget-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin: auto 22px 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px dashed var(--border-strong);
  font-size: 11px;
  color: var(--text-2);
  line-height: 1.6;
}
.split-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}
/* 模型占比区：左侧环形图 230px + 右侧明细列表 */
.model-split {
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr);
  gap: 4px;
  padding: 8px 22px 18px;
  align-items: center;
}
.model-rows {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.model-row {
  display: flex;
  align-items: flex-start;
  gap: 9px;
}
.model-dot {
  width: 8px;
  height: 8px;
  border-radius: 3px;
  margin-top: 5px;
  flex: none;
}
.model-row b {
  font-size: 12px;
}
.model-meta {
  font-size: 10.5px;
  color: var(--text-3);
  margin: 2px 0 5px;
}
.model-row .metric-bar {
  height: 5px;
}
/* 模型明细行进度条：颜色由 --c 变量覆盖为对应模型色 */
.model-row .metric-bar > span {
  background: var(--c, #12a085);
}
/* 能力成本列表：纵向排布，含排名徽标 */
.tool-cost-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px 22px 20px;
}
.tool-cost-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.tool-rank {
  width: 20px;
  height: 20px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 700;
  color: var(--brand-700);
  background: var(--brand-50);
}
html.dark .tool-rank {
  background: rgba(18, 160, 133, 0.15);
  color: #5eead4;
}
.tool-cost-row b {
  font-size: 12px;
}
.tool-cost-row .metric-bar {
  height: 5px;
  margin-top: 5px;
}
/* 配额使用率：进度条 + 右侧百分比，颜色随 quotaTone 变化 */
.quota-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}
.quota-bar .metric-bar {
  flex: 1;
}
.quota-bar b {
  font-size: 11.5px;
  width: 42px;
  text-align: right;
}
.quota-bar b.amber {
  color: #a16207;
}
.quota-bar b.rose {
  color: #be123c;
}
/* 分页器容器：右对齐 */
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 4px 2px;
}
.cost-amount {
  font-weight: 650;
  color: var(--brand-700);
  font-variant-numeric: tabular-nums;
}
html.dark .cost-amount {
  color: #5eead4;
}
.quota-hint {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px dashed var(--border-strong);
  font-size: 11.5px;
  color: var(--text-2);
  line-height: 1.6;
}
/* 预测 + 节省模拟双栏：等宽两列 */
.finops-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  align-items: stretch;
}
.forecast-body,
.saving-body {
  padding: 16px 22px 18px;
}
.forecast-main {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}
.forecast-main b {
  display: block;
  font-size: 26px;
  letter-spacing: -0.03em;
  margin-top: 3px;
}
/* 预测进度条底槽：相对定位，供已用条、预测竖线与预算竖线叠加 */
.forecast-bar {
  position: relative;
  height: 10px;
  border-radius: 999px;
  background: rgba(100, 116, 139, 0.12);
  margin: 18px 0 9px;
}
.fb-used {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: inherit;
  background: linear-gradient(90deg, #0e7c66, #34d3a3);
}
.fb-forecast {
  position: absolute;
  top: -5px;
  width: 2px;
  height: 20px;
  border-radius: 2px;
  background: #6d5ef8;
}
.fb-budget {
  position: absolute;
  right: 0;
  top: -5px;
  width: 2px;
  height: 20px;
  border-radius: 2px;
  background: #f43f5e;
}
.forecast-legend {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 10.5px;
  color: var(--text-3);
}
.lg {
  width: 8px;
  height: 8px;
  border-radius: 3px;
  display: inline-block;
  background: #34d3a3;
  margin-right: 4px;
}
.lg.fc {
  background: #6d5ef8;
}
.lg.budget {
  background: #f43f5e;
}
.forecast-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px dashed var(--border);
}
.forecast-facts div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.forecast-facts b {
  font-size: 14px;
  letter-spacing: -0.02em;
}
.ok-text {
  color: #0f766e;
}
.bad-text {
  color: #be123c;
}
.saving-selects {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.saving-shift {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) 40px;
  align-items: center;
  gap: 10px;
  margin: 14px 0 10px;
}
.saving-shift b {
  text-align: right;
  font-size: 12px;
}
.saving-result {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  padding: 10px 0 12px;
  border-top: 1px dashed var(--border);
  border-bottom: 1px dashed var(--border);
}
.saving-result div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.saving-result b {
  font-size: 16px;
  letter-spacing: -0.02em;
}
.saving-note {
  margin: 10px 0 0;
  font-size: 11px;
  line-height: 1.65;
  color: var(--text-2);
}
/* 响应式：1280px 以下四组双栏全部改单栏；900px 以下模型占比区改单列 */
@media (max-width: 1280px) {
  .cost-grid,
  .split-grid,
  .finops-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 900px) {
  .model-split {
    grid-template-columns: 1fr;
  }
}
</style>
