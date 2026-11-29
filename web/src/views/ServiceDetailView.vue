<!--
  服务详情页（可观测性下钻）
  用途：展示单个服务在 SkyWalking OAP 中的真实指标：RPM / APDEX / 错误率 / 平均响应 / P95 / P99、
       流量与错误率曲线、APDEX 曲线、响应时间分位热力、API 调用排行、实例排行与慢数据库语句。
  数据来源：observabilityApi.serviceOverview(name)，所有指标均来自 OAP，缺失时明确展示「无数据」。
  入口：深色拓扑节点右侧面板的「打开服务」按钮。
-->
<template>
  <div class="page">
    <PageHeader
      eyebrow="Observability / Service"
      :title="serviceName || '服务详情'"
      :subtitle="`SkyWalking OAP 真实指标 · 窗口 ${data.window || '60m'}${data.updatedAt ? ' · 更新于 ' + data.updatedAt : ''}`"
    >
      <template #actions>
        <el-button plain @click="goBack"><el-icon><ArrowLeft /></el-icon> 返回拓扑</el-button>
        <el-button plain @click="goApis"><el-icon><Connection /></el-icon> API 列表</el-button>
        <el-button type="primary" plain @click="load"><el-icon><Refresh /></el-icon> 刷新</el-button>
      </template>
    </PageHeader>

    <div v-if="loading" class="card card-pad empty">正在查询 SkyWalking OAP…</div>
    <template v-else-if="!data.found">
      <div class="card card-pad empty-block">
        <el-icon class="empty-icon"><Warning /></el-icon>
        <b>暂无数据</b>
        <p>{{ data.noDataReason || 'SkyWalking OAP 未返回该服务指标' }}</p>
      </div>
    </template>
    <template v-else>
      <!-- 概览 KPI：RPM / SLA / APDEX / 平均响应 / P95 / P99 -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <span class="kpi-label">RPM</span>
          <b class="kpi-value">{{ fmt(data.metrics?.rpm, 1) }}</b>
          <span class="kpi-sub">每分钟请求数</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">SLA</span>
          <b class="kpi-value ok">{{ fmt(data.metrics?.sla, 2) }}<small>%</small></b>
          <span class="kpi-sub">成功率</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">APDEX</span>
          <b class="kpi-value violet">{{ fmt(data.metrics?.apdex, 2) }}</b>
          <span class="kpi-sub">应用性能指数</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">平均响应</span>
          <b class="kpi-value">{{ fmt(data.metrics?.avgRespTime, 0) }}<small>ms</small></b>
          <span class="kpi-sub">窗口平均</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">P95</span>
          <b class="kpi-value amber">{{ fmt(data.metrics?.p95, 0) }}<small>ms</small></b>
          <span class="kpi-sub">链路采样 {{ data.metrics?.sample || 0 }} 条</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">P99</span>
          <b class="kpi-value rose">{{ fmt(data.metrics?.p99, 0) }}<small>ms</small></b>
          <span class="kpi-sub">链路采样 {{ data.metrics?.sample || 0 }} 条</span>
        </div>
      </div>

      <!-- 曲线：流量 / 错误率 / APDEX / 平均响应时间 -->
      <div class="chart-grid section">
        <div class="card chart-card">
          <div class="card-head">
            <div><div class="card-title">流量曲线</div><div class="card-sub">service_cpm · RPM</div></div>
          </div>
          <ChartBox :option="lineOption('traffic', '#12a085', 'RPM')" :height="220" />
        </div>
        <div class="card chart-card">
          <div class="card-head">
            <div><div class="card-title">错误率曲线</div><div class="card-sub">100 - service_sla</div></div>
          </div>
          <ChartBox :option="lineOption('error', '#e11d48', '%')" :height="220" />
        </div>
        <div class="card chart-card">
          <div class="card-head">
            <div><div class="card-title">APDEX 曲线</div><div class="card-sub">service_apdex</div></div>
          </div>
          <ChartBox :option="lineOption('apdex', '#7c5cff', '')" :height="220" />
        </div>
        <div class="card chart-card">
          <div class="card-head">
            <div><div class="card-title">平均响应时间</div><div class="card-sub">service_resp_time · ms</div></div>
          </div>
          <ChartBox :option="lineOption('respTime', '#d97706', 'ms')" :height="220" />
        </div>
      </div>

      <!-- API 调用排行 -->
      <div class="card section">
        <div class="card-head">
          <div>
            <div class="card-title">API 调用排行</div>
            <div class="card-sub">按平均耗时排序，指标来自 OAP 端点 TopN</div>
          </div>
          <el-button text type="primary" @click="goApis">查看全部 API <el-icon><ArrowRight /></el-icon></el-button>
        </div>
        <el-table v-if="data.apis?.length" :data="data.apis.slice(0, 10)" row-key="id" @row-click="goDependency">
          <el-table-column label="API" min-width="280">
            <template #default="{ row }">
              <span class="method-pill">{{ row.method || methodOf(row.name) }}</span>
              <span class="api-name" :title="row.name">{{ row.name }}</span>
            </template>
          </el-table-column>
          <el-table-column label="RPM" width="110" align="right">
            <template #default="{ row }">{{ fmt(row.rpm, 1) }}</template>
          </el-table-column>
          <el-table-column label="慢请求" width="120" align="right">
            <template #default="{ row }">{{ fmt(row.respTime, 0) }} ms</template>
          </el-table-column>
          <el-table-column label="成功率" width="110" align="right">
            <template #default="{ row }">{{ fmt(row.sla, 2) }}%</template>
          </el-table-column>
          <el-table-column label="错误率" width="110" align="right">
            <template #default="{ row }">
              <span :class="Number(row.errorRate) > 0 ? 'bad' : ''">{{ fmt(row.errorRate, 2) }}%</span>
            </template>
          </el-table-column>
          <el-table-column label="" width="100" align="right">
            <template #default="{ row }">
              <el-button text type="primary" size="small" @click.stop="goDependency(row)">依赖拓扑</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-else class="empty">OAP 未返回端点指标，暂无 API 排行数据</div>
      </div>

      <!-- 响应时间分位热力 + 分位值 -->
      <div class="card section">
        <div class="card-head">
          <div>
            <div class="card-title">响应时间分位热力</div>
            <div class="card-sub">{{ data.heatmapSource }} · 采样 {{ data.heatmap?.sample ?? '-' }}</div>
          </div>
          <div class="percent-chips">
            <span v-for="p in percentileChips" :key="p.key" class="pill">
              {{ p.key.toUpperCase() }} <b>{{ fmt(p.value, 0) }}ms</b>
            </span>
          </div>
        </div>
        <div v-if="heatColumns.length" class="heatmap">
          <div class="hm-axis-y">
            <span v-for="b in data.heatmap.buckets" :key="`b-${b}`">{{ b }}</span>
          </div>
          <div class="hm-main">
            <div class="hm-cells">
              <div v-for="(col, ci) in data.heatmap.columns" :key="`c-${ci}`" class="hm-col">
                <span
                  v-for="(count, bi) in col.counts"
                  :key="`cell-${ci}-${bi}`"
                  class="hm-cell"
                  :title="`${col.time} · ${data.heatmap.buckets[bi]} · ${count} 条`"
                  :style="{ background: heatColor(count) }"
                />
              </div>
            </div>
            <div class="hm-axis-x">
              <span v-for="(col, ci) in data.heatmap.columns" :key="`x-${ci}`">{{ col.time }}</span>
            </div>
          </div>
        </div>
        <div v-else class="empty">暂无响应时间分布数据</div>
      </div>

      <!-- MQ 消费速率与延迟 -->
      <div class="mq-grid section">
        <div class="card card-pad mq-card">
          <div class="card-title">MQ 消费速率</div>
          <b class="kpi-value">{{ fmt(data.mq?.consumed, 1) }}<small> cpm</small></b>
          <span class="kpi-sub">service_mq_consumed_cpm</span>
        </div>
        <div class="card card-pad mq-card">
          <div class="card-title">MQ 消费延迟</div>
          <b class="kpi-value">{{ fmt(data.mq?.latency, 0) }}<small> ms</small></b>
          <span class="kpi-sub">service_mq_latency</span>
        </div>
      </div>

      <!-- 实例排行：负载 / 耗时 / 成功率 -->
      <div class="rank-grid section">
        <div class="card rank-card">
          <div class="card-head"><div><div class="card-title">按负载排名实例</div><div class="card-sub">service_instance_cpm</div></div><span class="pill">{{ data.instanceTotal || 0 }} 实例</span></div>
          <div class="rank-list">
            <div v-for="(item, i) in data.instances?.load || []" :key="`load-${item.id}`" class="rank-row">
              <span class="rank-no">{{ i + 1 }}</span>
              <span class="rank-name" :title="item.name">{{ shortInstance(item.name) }}</span>
              <span class="rank-bar"><i :style="{ width: barWidth(item.value, data.instances?.load) }" /></span>
              <span class="rank-val">{{ fmt(item.value, 1) }}</span>
            </div>
            <div v-if="!data.instances?.load?.length" class="empty">无数据</div>
          </div>
        </div>
        <div class="card rank-card">
          <div class="card-head"><div><div class="card-title">按耗时排名实例</div><div class="card-sub">service_instance_resp_time</div></div><span class="pill">{{ data.instanceTotal || 0 }} 实例</span></div>
          <div class="rank-list">
            <div v-for="(item, i) in data.instances?.latency || []" :key="`lat-${item.id}`" class="rank-row">
              <span class="rank-no">{{ i + 1 }}</span>
              <span class="rank-name" :title="item.name">{{ shortInstance(item.name) }}</span>
              <span class="rank-bar amber"><i :style="{ width: barWidth(item.value, data.instances?.latency) }" /></span>
              <span class="rank-val">{{ fmt(item.value, 0) }}ms</span>
            </div>
            <div v-if="!data.instances?.latency?.length" class="empty">无数据</div>
          </div>
        </div>
        <div class="card rank-card">
          <div class="card-head"><div><div class="card-title">按成功率排名实例</div><div class="card-sub">service_instance_sla</div></div><span class="pill">{{ data.instanceTotal || 0 }} 实例</span></div>
          <div class="rank-list">
            <div v-for="(item, i) in data.instances?.success || []" :key="`sla-${item.id}`" class="rank-row">
              <span class="rank-no">{{ i + 1 }}</span>
              <span class="rank-name" :title="item.name">{{ shortInstance(item.name) }}</span>
              <span class="rank-bar brand"><i :style="{ width: `${Math.min(100, Number(item.value) || 0)}%` }" /></span>
              <span class="rank-val">{{ fmt(item.value, 2) }}%</span>
            </div>
            <div v-if="!data.instances?.success?.length" class="empty">无数据</div>
          </div>
        </div>
      </div>

      <!-- 慢数据库语句 -->
      <div class="card section">
        <div class="card-head">
          <div>
            <div class="card-title">慢数据库语句</div>
            <div class="card-sub">SkyWalking OAP top_n_database_statement 采样</div>
          </div>
          <span class="pill" :class="data.slowQueries?.length ? 'amber' : ''">{{ data.slowQueries?.length || 0 }} 条</span>
        </div>
        <el-table v-if="data.slowQueries?.length" :data="data.slowQueries" row-key="traceId">
          <el-table-column label="慢语句" min-width="420">
            <template #default="{ row }"><span class="mono sql">{{ row.statement }}</span></template>
          </el-table-column>
          <el-table-column label="耗时" width="120" align="right">
            <template #default="{ row }">{{ fmt(row.latency, 0) }} ms</template>
          </el-table-column>
          <el-table-column label="Trace" width="200">
            <template #default="{ row }"><span class="mono">{{ row.traceId || '—' }}</span></template>
          </el-table-column>
        </el-table>
        <div v-else class="empty">OAP 未开启慢语句采样或窗口内无慢语句</div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import ChartBox from '@/components/ChartBox.vue'
import { observabilityApi } from '@/api'

const route = useRoute()
const router = useRouter()
// 服务名来自路由参数
const serviceName = computed(() => String(route.params.name || ''))
// 服务详情数据
const data = ref<any>({ found: false, metrics: {}, series: {}, apdex: {}, instances: {}, mq: {}, heatmap: {} })
const loading = ref(false)

// 分位标签：把后端分位对象转成可迭代数组
const percentileChips = computed(() => {
  const p = data.value.percentiles || {}
  return ['p50', 'p75', 'p90', 'p95', 'p99'].map((key) => ({ key, value: p[key] }))
})

// 热力图列：只有存在列数据时才渲染
const heatColumns = computed(() => data.value.heatmap?.columns || [])

// 加载服务详情
async function load() {
  if (!serviceName.value) return
  loading.value = true
  try {
    data.value = (await observabilityApi.serviceOverview(serviceName.value)) || { found: false }
  } catch {
    data.value = { found: false, noDataReason: '服务详情查询失败，请确认 SkyWalking OAP 可用' }
  } finally {
    loading.value = false
  }
}

// 折线图配置：series 名称与单位
function lineOption(key: string, color: string, unit: string) {
  const series = data.value.series?.[key] || []
  return {
    grid: { left: 48, right: 18, top: 24, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: series.map((s: any) => s.time),
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.25)' } },
      axisLabel: { color: '#8492a6', fontSize: 10, interval: Math.max(0, Math.floor(series.length / 6) - 1) },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: '#8492a6', fontSize: 10, formatter: `{value}${unit}` },
      splitLine: { lineStyle: { color: 'rgba(100,116,139,0.12)' } }
    },
    series: [{
      type: 'line',
      smooth: true,
      showSymbol: false,
      data: series.map((s: any) => s.value),
      lineStyle: { width: 2, color },
      areaStyle: { opacity: 0.12, color },
      itemStyle: { color }
    }]
  }
}

// 热力颜色：按单元格计数相对最大值映射透明度
function heatColor(count: number) {
  const max = Math.max(1, ...(data.value.heatmap?.columns || [])
    .flatMap((c: any) => (c.counts || []).map((n: any) => Number(n) || 0)))
  const alpha = Math.min(0.92, 0.08 + (Number(count) || 0) / max * 0.84)
  return `rgba(18, 160, 133, ${alpha})`
}

// 排行榜条宽度：按最大值归一化
function barWidth(value: any, list: any[]) {
  const max = Math.max(1, ...(list || []).map((item: any) => Number(item.value) || 0))
  return `${Math.max(4, (Number(value) || 0) / max * 100)}%`
}

// 实例名过长时只展示主机与短 ID
function shortInstance(name: string) {
  if (!name) return '—'
  const at = name.indexOf('@')
  return at > 0 ? `${name.slice(0, 8)}…${name.slice(at)}` : name
}

// 端点方法
function methodOf(name: string) {
  const index = (name || '').indexOf(':')
  return index > 0 ? name.slice(0, index) : 'OTHER'
}

// 跳转 API 依赖拓扑
function goDependency(row: any) {
  if (!row?.id) return
  router.push({ path: '/observability/api-dependency', query: { endpointId: row.id, service: serviceName.value } })
}

// 跳转 API 列表
function goApis() {
  router.push(`/observability/services/${encodeURIComponent(serviceName.value)}/apis`)
}

// 返回拓扑页
function goBack() {
  router.push('/observability')
}

// 数字格式化：空值显示 —
function fmt(value: any, digits: number) {
  if (value === null || value === undefined || value === '' || Number.isNaN(Number(value))) return '—'
  return Number(value).toFixed(digits)
}

onMounted(load)
</script>

<style scoped>
.empty-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 56px 20px;
  text-align: center;
  color: var(--text-3);
}
.empty-icon {
  font-size: 34px;
  color: var(--amber-500, #d97706);
}
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
}
.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px 18px;
  border-radius: var(--radius-lg);
  border: 1px solid var(--border);
  background: var(--bg-card);
  box-shadow: var(--shadow-sm);
  min-width: 0;
}
.kpi-label {
  font-size: 11.5px;
  letter-spacing: 0.05em;
  color: var(--text-3);
  text-transform: uppercase;
}
.kpi-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}
.kpi-value small {
  font-size: 12px;
  font-weight: 500;
  color: var(--text-3);
}
.kpi-value.ok { color: #0f9e80; }
.kpi-value.violet { color: #6d4aff; }
.kpi-value.amber { color: #d97706; }
.kpi-value.rose { color: #e11d48; }
.kpi-sub {
  font-size: 11.5px;
  color: var(--text-3);
}
.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.chart-card { padding-bottom: 10px; }
.method-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  margin-right: 8px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 650;
  color: #0e7490;
  background: var(--cyan-100, #cffafe);
}
.api-name {
  font-family: var(--font-mono);
  font-size: 12px;
}
.percent-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.percent-chips b { margin-left: 4px; }
.heatmap {
  display: flex;
  gap: 10px;
  padding: 14px 22px 20px;
}
.hm-axis-y {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 2px 0;
  font-size: 10.5px;
  color: var(--text-3);
  white-space: nowrap;
}
.hm-main { flex: 1 1 auto; min-width: 0; }
.hm-cells {
  display: flex;
  gap: 4px;
  height: 190px;
}
.hm-col {
  flex: 1 1 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.hm-cell {
  flex: 1 1 0;
  border-radius: 3px;
  background: rgba(100, 116, 139, 0.08);
  transition: transform 0.15s ease;
}
.hm-cell:hover { transform: scale(1.08); }
.hm-axis-x {
  display: flex;
  gap: 4px;
  margin-top: 6px;
  font-size: 10px;
  color: var(--text-3);
}
.hm-axis-x span { flex: 1 1 0; text-align: center; overflow: hidden; white-space: nowrap; }
.mq-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.mq-card { display: flex; flex-direction: column; gap: 6px; }
.rank-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}
.rank-card { padding-bottom: 14px; }
.rank-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 22px 0;
}
.rank-row {
  display: grid;
  grid-template-columns: 22px minmax(0, 1fr) 90px 64px;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}
.rank-no {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border-radius: 6px;
  font-size: 10.5px;
  color: var(--text-3);
  background: var(--bg-soft);
}
.rank-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rank-bar {
  height: 6px;
  border-radius: 999px;
  background: var(--bg-soft);
  overflow: hidden;
}
.rank-bar i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: #12a085;
}
.rank-bar.amber i { background: #d97706; }
.rank-bar.brand i { background: #7c5cff; }
.rank-val { text-align: right; font-variant-numeric: tabular-nums; color: var(--text-2); }
.sql { word-break: break-all; }
.bad { color: #e11d48; }
@media (max-width: 1280px) {
  .kpi-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .rank-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 900px) {
  .chart-grid, .mq-grid, .rank-grid { grid-template-columns: 1fr; }
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
