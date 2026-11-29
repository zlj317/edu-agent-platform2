<!--
  API 依赖拓扑页（可观测性下钻）
  用途：以端点为中心展示真实调用关系（用户 → 网关端点 → 下游服务端点），
       节点展示 RPM / SLA / 延迟，连线展示调用量与耗时。
  数据来源：observabilityApi.endpointDependencies(endpointId)，全部来自 SkyWalking OAP。
  入口：API 列表 / 服务详情 API 排行的「API 依赖」。
-->
<template>
  <div class="page">
    <PageHeader
      eyebrow="Observability / API Dependency"
      :title="`${serviceName || 'API'} · 依赖拓扑`"
      :subtitle="`SkyWalking OAP 端点依赖 · ${data.nodes?.length || 0} 个节点 / ${data.edges?.length || 0} 条调用${data.updatedAt ? ' · 更新于 ' + data.updatedAt : ''}`"
    >
      <template #actions>
        <el-button plain @click="goBack"><el-icon><ArrowLeft /></el-icon> 返回 API 列表</el-button>
        <el-button type="primary" plain @click="load"><el-icon><Refresh /></el-icon> 刷新</el-button>
      </template>
    </PageHeader>

    <div v-if="!endpointId" class="card card-pad empty-block">
      <el-icon class="empty-icon"><Connection /></el-icon>
      <b>请选择 API</b>
      <p>从 API 列表或服务详情排行中点击「API 依赖」进入。</p>
      <el-button v-if="serviceName" type="primary" plain @click="goBack">查看 API 列表</el-button>
    </div>
    <div v-else-if="loading" class="card card-pad empty">正在查询 SkyWalking OAP…</div>
    <div v-else-if="!data.found" class="card card-pad empty-block">
      <el-icon class="empty-icon"><Warning /></el-icon>
      <b>暂无数据</b>
      <p>{{ data.noDataReason || 'OAP 未返回该端点的依赖拓扑' }}</p>
    </div>
    <template v-else>
      <!-- 深色依赖画布 -->
      <div class="dep-canvas-wrap card section">
        <div class="dep-toolbar">
          <div class="dep-legend">
            <span><i class="lg ok" /> 正常 &lt; 200ms</span>
            <span><i class="lg warn" /> 慢 200-1000ms</span>
            <span><i class="lg bad" /> 异常 &gt; 1000ms</span>
          </div>
          <span class="pill dark">SLR 依赖等级</span>
        </div>
        <div class="dep-scroll">
          <div class="dep-canvas" :style="{ width: `${layout.width}px`, height: `${layout.height}px` }">
            <svg class="dep-edges" :viewBox="`0 0 ${layout.width} ${layout.height}`">
              <defs>
                <marker id="dep-arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse">
                  <path d="M 0 0 L 10 5 L 0 10 z" fill="rgba(251,191,36,0.65)" />
                </marker>
              </defs>
              <path
                v-for="e in edgePaths"
                :key="`${e.source}-${e.target}`"
                :d="e.d"
                fill="none"
                :stroke="e.tone"
                :stroke-width="e.bad ? 2 : 1.4"
                marker-end="url(#dep-arrow)"
                vector-effect="non-scaling-stroke"
              >
                <title>{{ e.sourceName }} → {{ e.targetName }} · {{ e.calls }} 次 · {{ e.latency }}ms</title>
              </path>
              <path
                v-for="e in edgePaths"
                :key="`flow-${e.source}-${e.target}`"
                :d="e.d"
                fill="none"
                :stroke="e.bad ? 'rgba(248,113,113,0.9)' : 'rgba(253,224,71,0.8)'"
                stroke-width="2"
                stroke-linecap="round"
                stroke-dasharray="5 16"
                vector-effect="non-scaling-stroke"
                class="dep-flow"
              />
            </svg>
            <span
              v-for="e in edgePaths"
              :key="`lbl-${e.source}-${e.target}`"
              class="dep-edge-label"
              :class="{ bad: e.bad }"
              :style="{ left: `${e.lx}px`, top: `${e.ly}px` }"
            >
              {{ e.label }}
            </span>
            <div
              v-for="n in layout.nodes"
              :key="n.id"
              class="dep-node"
              :class="{ user: n.type === '入口', warn: Number(n.respTime) >= 200, bad: Number(n.respTime) >= 1000 }"
              :style="{ left: `${n.x}px`, top: `${n.y}px` }"
              :title="`${n.serviceName || ''} ${n.name}`"
            >
              <span class="dep-hex"><i><el-icon><component :is="n.type === '入口' ? 'User' : 'Monitor'" /></el-icon></i></span>
              <span class="dep-name">{{ n.name }}</span>
              <span class="dep-svc">{{ n.serviceName || 'USER' }}</span>
              <span class="dep-meta">
                <b>{{ fmt(n.rpm, 1) }}</b> RPM
                <em>·</em>
                <b>{{ fmt(n.respTime, 0) }}</b> ms
                <em>·</em>
                <b>{{ fmt(n.sla, 1) }}</b>%
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- 依赖明细表 -->
      <div class="card section">
        <div class="card-head">
          <div><div class="card-title">调用明细</div><div class="card-sub">按上游 → 下游展示端点级真实调用</div></div>
          <span class="pill">{{ data.edges?.length || 0 }} 条</span>
        </div>
        <el-table :data="edgeRows" row-key="key">
          <el-table-column label="上游服务" min-width="180">
            <template #default="{ row }">{{ row.sourceName }}</template>
          </el-table-column>
          <el-table-column label="上游端点" min-width="240">
            <template #default="{ row }"><span class="mono">{{ row.source }}</span></template>
          </el-table-column>
          <el-table-column label="下游服务" min-width="180">
            <template #default="{ row }">{{ row.targetName }}</template>
          </el-table-column>
          <el-table-column label="下游端点" min-width="240">
            <template #default="{ row }"><span class="mono">{{ row.target }}</span></template>
          </el-table-column>
          <el-table-column label="延迟" width="110" align="right">
            <template #default="{ row }">{{ fmt(row.latency, 0) }} ms</template>
          </el-table-column>
        </el-table>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { observabilityApi } from '@/api'

const route = useRoute()
const router = useRouter()
// 端点 ID 与来源服务（查询参数，避免 Base64 中的 / 破坏路由）
const endpointId = computed(() => String(route.query.endpointId || ''))
const serviceName = computed(() => String(route.query.service || ''))
const data = ref<any>({ found: false, nodes: [], edges: [] })
const loading = ref(false)

// 节点尺寸与间距
const NODE_W = 186
const NODE_H = 84
const PAD = 56
const COL_GAP = 130
const ROW_GAP = 36

// 布局：按「入口 → 各服务」分列，列内垂直居中
const layout = computed(() => {
  const nodes = data.value.nodes || []
  const groups = new Map<string, any[]>()
  for (const node of nodes) {
    const key = node.type === '入口' ? '① 用户' : (node.serviceName || '未知服务')
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key)!.push(node)
  }
  const cols = [...groups.entries()].sort((a, b) => {
    if (a[0].startsWith('①')) return -1
    if (b[0].startsWith('①')) return 1
    return a[0].localeCompare(b[0])
  })
  const maxRows = Math.max(1, ...cols.map(([, arr]) => arr.length))
  const width = Math.max(900, PAD * 2 + cols.length * NODE_W + Math.max(0, cols.length - 1) * COL_GAP)
  const height = Math.max(420, PAD * 2 + maxRows * NODE_H + Math.max(0, maxRows - 1) * ROW_GAP)
  const placed: any[] = []
  cols.forEach(([, arr], ci) => {
    const x = PAD + ci * (NODE_W + COL_GAP)
    const blockH = arr.length * NODE_H + Math.max(0, arr.length - 1) * ROW_GAP
    const startY = (height - blockH) / 2
    arr.forEach((node, ri) => {
      placed.push({ ...node, x, y: startY + ri * (NODE_H + ROW_GAP) })
    })
  })
  return { nodes: placed, width, height, cols: cols.length, maxRows }
})

// 边路径与标签
const edgePaths = computed(() => {
  const index = new Map<string, any>()
  layout.value.nodes.forEach((n: any) => index.set(n.id, n))
  return (data.value.edges || []).map((e: any) => {
    const s = index.get(e.source)
    const t = index.get(e.target)
    if (!s || !t) return null
    const x1 = s.x + NODE_W
    const y1 = s.y + NODE_H / 2
    const x2 = t.x
    const y2 = t.y + NODE_H / 2
    const mx = (x1 + x2) / 2
    const latency = Number(e.latency) || 0
    return {
      ...e,
      sourceName: s.serviceName || s.name,
      targetName: t.serviceName || t.name,
      d: `M ${x1} ${y1} C ${mx} ${y1}, ${mx} ${y2}, ${x2} ${y2}`,
      lx: mx,
      ly: (y1 + y2) / 2,
      bad: latency >= 1000,
      tone: latency >= 1000 ? 'rgba(248,113,113,0.6)' : latency >= 200 ? 'rgba(251,191,36,0.5)' : 'rgba(45,212,191,0.45)',
      label: latency > 0 ? `${latency}ms` : `${e.calls || 0} 次`
    }
  }).filter(Boolean)
})

// 调用明细行
const edgeRows = computed(() => {
  const index = new Map<string, any>()
  layout.value.nodes.forEach((n: any) => index.set(n.id, n))
  return (data.value.edges || []).map((e: any, i: number) => {
    const s = index.get(e.source)
    const t = index.get(e.target)
    return {
      key: `${e.source}-${e.target}-${i}`,
      source: s?.name || e.source,
      target: t?.name || e.target,
      sourceName: s?.serviceName || '—',
      targetName: t?.serviceName || '—',
      latency: e.latency
    }
  })
})

// 加载依赖拓扑
async function load() {
  if (!endpointId.value) return
  loading.value = true
  try {
    data.value = (await observabilityApi.endpointDependencies(endpointId.value)) || { found: false, nodes: [], edges: [] }
  } catch {
    data.value = { found: false, nodes: [], edges: [], noDataReason: '依赖拓扑查询失败，请确认 SkyWalking OAP 可用' }
  } finally {
    loading.value = false
  }
}

// 返回 API 列表
function goBack() {
  if (serviceName.value) {
    router.push(`/observability/services/${encodeURIComponent(serviceName.value)}/apis`)
  } else {
    router.push('/observability')
  }
}

// 数字格式化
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
  gap: 10px;
  padding: 56px 20px;
  text-align: center;
  color: var(--text-3);
}
.empty-icon { font-size: 34px; color: var(--amber-500, #d97706); }
.dep-canvas-wrap {
  padding: 14px 18px 18px;
  background:
    radial-gradient(900px 420px at 50% -20%, rgba(56, 189, 248, 0.12), transparent 65%),
    #0a111b;
  border-color: rgba(56, 189, 248, 0.16);
}
.dep-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 10px;
}
.dep-legend {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 11.5px;
  color: #8b9bb4;
}
.dep-legend .lg {
  display: inline-block;
  width: 22px;
  height: 3px;
  margin-right: 6px;
  border-radius: 2px;
  vertical-align: middle;
}
.dep-legend .lg.ok { background: #2dd4bf; }
.dep-legend .lg.warn { background: #fbbf24; }
.dep-legend .lg.bad { background: #f87171; }
.pill.dark {
  background: rgba(56, 189, 248, 0.1);
  border-color: rgba(56, 189, 248, 0.25);
  color: #7dd3fc;
}
.dep-scroll {
  overflow: auto;
  max-height: 640px;
  border-radius: 10px;
}
.dep-canvas {
  position: relative;
  margin: 0 auto;
}
.dep-edges {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
.dep-flow {
  animation: depDash 1.2s linear infinite;
}
@keyframes depDash {
  to { stroke-dashoffset: -42; }
}
.dep-edge-label {
  position: absolute;
  transform: translate(-50%, -50%);
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 10.5px;
  color: #fde68a;
  background: rgba(15, 23, 42, 0.86);
  border: 1px solid rgba(251, 191, 36, 0.28);
  white-space: nowrap;
}
.dep-edge-label.bad { color: #fecdd3; border-color: rgba(248, 113, 113, 0.4); }
.dep-node {
  position: absolute;
  width: 186px;
  min-height: 84px;
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 12px 9px 46px;
  border-radius: 11px;
  border: 1px solid rgba(45, 212, 191, 0.3);
  background: linear-gradient(180deg, rgba(20, 32, 48, 0.96), rgba(12, 20, 32, 0.96));
  box-shadow: 0 10px 26px rgba(0, 0, 0, 0.45);
}
.dep-node.user { border-color: rgba(56, 189, 248, 0.4); }
.dep-node.warn { border-color: rgba(251, 191, 36, 0.45); }
.dep-node.bad { border-color: rgba(248, 113, 113, 0.5); }
.dep-hex {
  position: absolute;
  left: 12px;
  top: 16px;
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  color: #5eead4;
}
.dep-hex i {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  border: 1px solid rgba(94, 234, 212, 0.35);
  background: rgba(45, 212, 191, 0.1);
  font-style: normal;
  font-size: 13px;
}
.dep-name {
  font-size: 12px;
  font-weight: 600;
  color: #e2e8f0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dep-svc {
  font-size: 10.5px;
  color: #64748b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dep-meta {
  margin-top: 2px;
  font-size: 10.5px;
  color: #8492a6;
  white-space: nowrap;
}
.dep-meta b { color: #cbd5e1; font-weight: 600; }
.dep-meta em { margin: 0 3px; font-style: normal; color: #475569; }
</style>
