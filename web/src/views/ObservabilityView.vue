<!--
  可观测性页面（Governance / Observability）
  用途：展示服务拓扑（节点 + 调用边 + 流动动画）、实时吞吐 / 首 Token / 错误率指标、SLO 与错误预算、告警中心、链路追踪瀑布与事件总线。
  数据来源：observabilityApi.topology() 拓扑，observabilityApi.metrics(points) 时序指标，observabilityApi.alerts() 告警，observabilityApi.traces(24) 链路列表，observabilityApi.traceDetail(traceId) Span 明细，observabilityApi.events(12) 事件。
  主要交互：切换指标时间窗、拓扑节点选中 / 取消选中、拓扑全屏、链路行点击打开逐 Span 详情抽屉。
-->
<template>
  <div class="page">
    <!-- 页面头部：指标时间窗选择与刷新 -->
    <PageHeader
      eyebrow="Governance / Observability"
      title="可观测性"
      subtitle="服务拓扑、实时指标、链路追踪与告警联动，SLO 与错误预算驱动稳定性治理。"
    >
      <template #actions>
        <el-select v-model="points" style="width: 130px" @change="loadMetrics">
          <el-option label="近 2 小时" :value="24" />
          <el-option label="近 3 小时" :value="36" />
          <el-option label="近 4 小时" :value="48" />
        </el-select>
        <el-button plain @click="refresh"><el-icon><Refresh /></el-icon> 刷新</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：服务节点、健康节点、集群 QPS、接口 P95、降级数与追踪覆盖率 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Coordinate /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ topo.summary?.services ?? 0 }}</div><div class="ms-label">服务节点</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">{{ topo.summary?.healthy ?? 0 }}<small>/ {{ topo.summary?.services ?? 0 }}</small></div>
          <div class="ms-label">健康节点</div>
        </div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Odometer /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ topo.summary?.qps ?? 0 }}<small>QPS</small></div><div class="ms-label">集群吞吐</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><Timer /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ topo.summary?.p95 ?? 0 }}<small>ms</small></div><div class="ms-label">接口 P95</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Warning /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">{{ (topo.summary?.degraded ?? 0) }}<small>个降级</small></div>
          <div class="ms-label">追踪覆盖 {{ topo.summary?.traceCoverage ?? 99.7 }}%</div>
        </div>
      </div>
    </div>

    <!-- 服务拓扑卡片：进入全屏时整卡切换为固定定位覆盖层，并按视口等比缩放画布 -->
    <div
      class="card topo-card section"
      :class="{ 'is-faux-fullscreen': fauxFullscreen }"
    >
      <div class="card-head">
        <div>
          <div class="card-title">服务拓扑</div>
          <div class="card-sub">链路自入口到存储，节点状态与吞吐实时联动 · 点击节点高亮全部关联节点，再次点击取消选中，画布较宽时可左右滑动</div>
        </div>
        <div class="topo-head-right">
          <!-- 图例：健康 / 降级 / 调用链 -->
          <div class="topo-legend">
            <span><i class="lg ok" /> 健康</span>
            <span><i class="lg warn" /> 降级</span>
            <span><i class="lg edge" /> 调用链</span>
          </div>
          <!-- 横向滑动按钮：画布宽度大于容器时，按固定步长平滑滚动，便于发现右侧节点 -->
          <div class="topo-scroll-tools">
            <button class="topo-tool icon-only" title="向左滑动" @click="scrollTopo(-1)">
              <el-icon><ArrowLeftBold /></el-icon>
            </button>
            <button class="topo-tool icon-only" title="向右滑动" @click="scrollTopo(1)">
              <el-icon><ArrowRightBold /></el-icon>
            </button>
          </div>
          <!-- 全屏按钮：按 isTopoFullscreen 切换文案，切换应用内固定定位全屏 -->
          <button class="topo-tool" @click="toggleTopoFullscreen">
            <el-icon><FullScreen /></el-icon>
            <span>{{ isTopoFullscreen ? '退出全屏' : '全屏查看' }}</span>
          </button>
          <!-- SkyWalking 风格视图：深色全屏拓扑，数据与上方卡片完全一致 -->
          <button class="topo-tool sw-trigger" @click="openDarkTopo">
            <el-icon><Connection /></el-icon>
            <span>SkyWalking 视图</span>
          </button>
        </div>
      </div>
      <div ref="topoWrap" class="topo-wrap">
        <!-- 画布：点击空白处不再取消选中，取消只由「再次点击同一节点」触发。
             高度按同列最大节点数动态计算；全屏时按视口等比铺满，行列间距不低于 72px 基准 -->
        <div class="topo-canvas" :style="canvasStyle">
          <!-- 边线图层：viewBox 宽度固定 1000、高度随布局动态变化，节点使用百分比/像素定位，二者共用同一坐标系 -->
          <svg class="topo-edges" :viewBox="`0 0 1000 ${topoLayout.height}`" preserveAspectRatio="none">
            <!-- 箭头标记定义：供边线 marker-end 引用，形成方向指示 -->
            <defs>
              <marker id="arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse">
                <path d="M 0 0 L 10 5 L 0 10 z" fill="rgba(100,116,139,0.5)" />
              </marker>
            </defs>
            <!-- 静态边线：d 由 edgePaths 计算的贝塞尔路径；错误率高时变红并虚线；
                 dimmed 变淡、active 高亮为紫色（均为选中节点时的高亮逻辑） -->
            <path
              v-for="e in edgePaths"
              :key="`${e.source}-${e.target}`"
              :d="e.d"
              fill="none"
              :stroke="e.tone"
              :stroke-width="e.bad ? 2 : 1.4"
              :stroke-dasharray="e.bad ? '5 4' : 0"
              marker-end="url(#arrow)"
              vector-effect="non-scaling-stroke"
              class="topo-edge"
              :class="{ dimmed: focusNode && !edgeActive(e), active: edgeActive(e) }"
            >
              <title>{{ e.source }} → {{ e.target }} · {{ e.calls }} 调用 · {{ e.latency }}ms · 错误率 {{ (e.errorRate * 100).toFixed(1) }}%</title>
            </path>
            <!-- 流动层：与静态边线同路径叠加，通过 stroke-dasharray + CSS 动画
                 形成「数据流动」效果；正常为绿色、异常边为红色 -->
            <path
              v-for="e in edgePaths"
              :key="`flow-${e.source}-${e.target}`"
              :d="e.d"
              fill="none"
              :stroke="e.bad ? 'rgba(244,63,94,0.9)' : 'rgba(18,160,133,0.85)'"
              stroke-width="2.2"
              stroke-linecap="round"
              stroke-dasharray="4 14"
              vector-effect="non-scaling-stroke"
              class="topo-flow"
              :class="{ dimmed: focusNode && !edgeActive(e), active: edgeActive(e) }"
            />
          </svg>
          <!--
            节点层：每个节点是一个绝对定位的卡片
            1) 坐标映射：由 topoLayout 按「展示层分列 + 列内固定行距」计算，
               x 为百分比、y 为画布像素，写入 left / top；节点自身用 translate(-50%,-50%) 以中心对齐
            2) 状态类：degraded 表示降级（琥珀描边）、selected 表示当前选中（紫色光晕）、
               related 表示与选中节点直接关联（浅紫高亮）、dimmed 表示与选中节点无关（变淡）
            3) 点击 .stop：阻止冒泡到画布；选中/取消只由节点自身点击切换
          -->
          <div
            v-for="n in topo.nodes || []"
            :key="n.id"
            class="topo-node"
            :class="[
              nodeTone(n.type),
              {
                degraded: n.status === '降级',
                selected: focusNode?.id === n.id,
                related: !!focusNode && relatedIds.has(n.id) && focusNode.id !== n.id,
                dimmed: !!focusNode && !relatedIds.has(n.id)
              }
            ]"
            :style="{
              left: `${topoLayout.byId.get(n.id)?.xPct ?? 50}%`,
              top: `${(topoLayout.byId.get(n.id)?.yPx ?? 0)}px`
            }"
            :title="`${n.name} · QPS ${n.qps} · P95 ${n.p95}ms · ${n.status}`"
            @click.stop="selectNode(n)"
          >
            <div class="tn-head">
              <span class="tn-icon"><el-icon><component :is="nodeIcon(n.type)" /></el-icon></span>
              <div class="tn-title">
                <span class="tn-name" :title="n.name">{{ n.name }}</span>
                <span class="tn-type">{{ n.type }}</span>
              </div>
            </div>
            <div class="tn-meta">
              <span class="tn-kv"><b>{{ n.qps }}</b><small>QPS</small></span>
              <span class="tn-kv"><b>{{ n.p95 }}</b><small>P95 ms</small></span>
            </div>
            <div class="tn-foot">
              <i class="dot" :class="n.status === '降级' ? 'warn pulse' : ''" />
              <span>{{ n.status }}</span>
              <span class="tn-sep">·</span>
              <span>{{ n.instances }} 实例</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 节点详情条：仅在选中节点时出现，展示指标、上下游依赖边与取消聚焦按钮 -->
      <div v-if="focusNode" class="node-inspector">
        <span class="ni-icon" :class="nodeTone(focusNode.type)">
          <el-icon><component :is="nodeIcon(focusNode.type)" /></el-icon>
        </span>
        <div class="ni-id">
          <div class="flex-center gap-8">
            <b>{{ focusNode.name }}</b>
            <StatusTag :status="focusNode.status" />
            <span class="pill">{{ focusNode.type }}</span>
          </div>
          <div class="tiny dim mono">{{ focusNode.id }} · {{ focusNode.instances }} 实例</div>
        </div>
        <div class="ni-metrics">
          <div><b>{{ focusNode.qps }}</b><span>QPS</span></div>
          <div><b>{{ focusNode.p95 }}<small>ms</small></b><span>P95</span></div>
          <div><b>{{ nodeLinks.up.length + nodeLinks.down.length }}</b><span>依赖边</span></div>
        </div>
        <!-- 上游 / 下游依赖：由 nodeLinks 根据 edges 反查节点名称 -->
        <div class="ni-links">
          <div class="ni-link-row">
            <span class="ni-link-label">上游</span>
            <span v-for="name in nodeLinks.up" :key="`up-${name}`" class="pill brand">{{ name }}</span>
            <span v-if="!nodeLinks.up.length" class="tiny dim">入口节点</span>
          </div>
          <div class="ni-link-row">
            <span class="ni-link-label">下游</span>
            <span v-for="name in nodeLinks.down" :key="`down-${name}`" class="pill cyan">{{ name }}</span>
            <span v-if="!nodeLinks.down.length" class="tiny dim">终端节点</span>
          </div>
        </div>
        <el-button text size="small" @click="focusNode = null">取消聚焦</el-button>
      </div>
    </div>

    <!-- SkyWalking 风格深色拓扑：独立覆盖层，复用上方卡片的真实 OAP 拓扑数据，
         以六边形节点、流动调用线与调用量占比还原 SkyWalking 的经典观感 -->
    <div v-if="swOpen" class="sw-topo">
      <div class="sw-head">
        <div class="sw-title">
          <span class="sw-mark"><el-icon><Connection /></el-icon></span>
          <div>
            <b>SkyWalking 服务拓扑</b>
            <small>真实 OAP 数据 · 最近 5 分钟 · {{ (topo.nodes || []).length }} 个节点 / {{ (topo.edges || []).length }} 条调用链</small>
          </div>
        </div>
        <div class="sw-head-right">
          <div class="sw-legend">
            <span><i class="sw-dot" /> 健康</span>
            <span><i class="sw-dot warn" /> 降级</span>
            <span><i class="sw-edge-lg" /> 调用量占比</span>
          </div>
          <button class="sw-close" @click="closeDarkTopo">
            <el-icon><Close /></el-icon>
            <span>关闭</span>
          </button>
        </div>
      </div>
      <div ref="swBody" class="sw-body">
        <div
          class="sw-canvas"
          :style="{
            width: `${swLayout.width}px`,
            height: `${swLayout.height}px`,
            transform: `translate(-50%, -50%) scale(${swLayout.scale})`
          }"
        >
          <!-- 调用线图层：viewBox 与画布像素 1:1，保证标签位置与节点严格对齐 -->
          <svg class="sw-edges" :viewBox="`0 0 ${swLayout.width} ${swLayout.height}`">
            <defs>
              <marker id="sw-arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse">
                <path d="M 0 0 L 10 5 L 0 10 z" fill="rgba(251,191,36,0.55)" />
              </marker>
            </defs>
            <!-- 静态调用线：异常链路标红，选中节点关联链路高亮 -->
            <path
              v-for="e in swEdges"
              :key="`sw-e-${e.source}-${e.target}`"
              :d="e.d"
              fill="none"
              :stroke="e.bad ? 'rgba(248,113,113,0.5)' : 'rgba(251,191,36,0.3)'"
              :stroke-width="e.bad ? 1.8 : 1.2"
              marker-end="url(#sw-arrow)"
              vector-effect="non-scaling-stroke"
              class="sw-edge"
              :class="{ active: edgeActive(e), dimmed: focusNode && !edgeActive(e) }"
            >
              <title>{{ e.source }} → {{ e.target }} · {{ e.calls }} 次调用 · {{ e.latency }}ms · 错误率 {{ (e.errorRate * 100).toFixed(1) }}%</title>
            </path>
            <!-- 流动层：虚线沿路径移动，模拟调用流量方向 -->
            <path
              v-for="e in swEdges"
              :key="`sw-f-${e.source}-${e.target}`"
              :d="e.d"
              fill="none"
              :stroke="e.bad ? 'rgba(248,113,113,0.9)' : 'rgba(253,224,71,0.8)'"
              stroke-width="2"
              stroke-linecap="round"
              stroke-dasharray="5 16"
              vector-effect="non-scaling-stroke"
              class="sw-flow"
              :class="{ active: edgeActive(e), dimmed: focusNode && !edgeActive(e) }"
            />
          </svg>
          <!-- 调用量标签：有调用量时展示次数与占比，空闲时展示该链路耗时 -->
          <span
            v-for="e in swEdges.filter((x) => x.label)"
            :key="`sw-lbl-${e.source}-${e.target}`"
            class="sw-edge-label"
            :class="{ active: edgeActive(e), dimmed: focusNode && !edgeActive(e) }"
            :style="{ left: `${(e.lx / swLayout.width) * 100}%`, top: `${e.ly}px` }"
          >
            {{ e.label }}
          </span>
          <!-- 节点：六边形图标 + 完整服务名 + 实时指标，按展示层着色 -->
          <div
            v-for="n in topo.nodes || []"
            :key="`sw-n-${n.id}`"
            class="sw-node"
            :class="[
              nodeTone(n.type),
              {
                'is-focus': focusNode?.id === n.id,
                'is-related': !!focusNode && relatedIds.has(n.id) && focusNode.id !== n.id,
                'is-dim': !!focusNode && !relatedIds.has(n.id)
              }
            ]"
            :style="{ left: `${swLayout.byId.get(n.id)?.xPct ?? 50}%`, top: `${swLayout.byId.get(n.id)?.yPx ?? 0}px` }"
            @click.stop="selectSwNode(n)"
          >
            <span class="sw-hex"><i class="sw-hex-inner"><el-icon><component :is="nodeIcon(n.type)" /></el-icon></i></span>
            <span class="sw-name" :title="n.name">{{ n.name }}</span>
            <span class="sw-meta"><b>{{ n.qps }}</b> QPS · <b>{{ n.p95 }}</b> ms</span>
          </div>
        </div>
      </div>
      <!-- 右侧节点详情面板：真实 OAP 指标 + 上下游依赖 + 服务详情 / API 拓扑入口 -->
      <aside v-if="swDetail" class="sw-detail">
        <div class="sw-detail-head">
          <div>
            <div class="sw-detail-eyebrow">
              {{ swDetail.type }} ·
              {{ swDetail.kind === 'service' ? '服务' : swDetail.kind === 'oap' ? '可观测' : '基础设施' }}
            </div>
            <div class="sw-detail-title" :title="swDetail.name">{{ swDetail.name }}</div>
          </div>
          <button class="sw-detail-close" title="关闭" @click="closeSwDetail">
            <el-icon><Close /></el-icon>
          </button>
        </div>
        <div class="sw-detail-metrics">
          <div class="sw-metric">
            <span>RPM</span>
            <b>{{ fmt(swDetail.rpm, 1) }}</b>
          </div>
          <div class="sw-metric">
            <span>SLA</span>
            <b>{{ fmt(swDetail.sla, 2) }}<small>%</small></b>
          </div>
          <div class="sw-metric">
            <span>延迟</span>
            <b>{{ fmt(swDetail.latency, 0) }}<small>ms</small></b>
          </div>
          <div class="sw-metric">
            <span>P95</span>
            <b>{{ fmt(swDetail.p95, 0) }}<small>ms</small></b>
          </div>
        </div>
        <div v-if="!swDetail.hasMetric" class="sw-detail-nodata">OAP 未采集该节点的业务指标</div>
        <div class="sw-detail-block">
          <div class="sw-detail-block-title">上游 <b>{{ swDetail.upstreamCount || 0 }}</b></div>
          <div v-for="u in swDetail.upstream" :key="`u-${u.id}`" class="sw-dep-row">
            <span class="sw-dep-dot" />
            <span class="sw-dep-name" :title="u.name">{{ u.name }}</span>
            <span class="sw-dep-meta">{{ u.calls || 0 }} 次 · {{ u.latency || 0 }}ms</span>
          </div>
          <div v-if="!swDetail.upstream?.length" class="sw-detail-nodata">无上游</div>
        </div>
        <div class="sw-detail-block">
          <div class="sw-detail-block-title">下游 <b>{{ swDetail.downstreamCount || 0 }}</b></div>
          <div v-for="d in swDetail.downstream" :key="`d-${d.id}`" class="sw-dep-row">
            <span class="sw-dep-dot cyan" />
            <span class="sw-dep-name" :title="d.name">{{ d.name }}</span>
            <span class="sw-dep-meta">{{ d.calls || 0 }} 次 · {{ d.latency || 0 }}ms</span>
          </div>
          <div v-if="!swDetail.downstream?.length" class="sw-detail-nodata">无下游</div>
        </div>
        <div class="sw-detail-actions">
          <button class="sw-act primary" :disabled="!swDetail.serviceName" @click="openServiceDetail">打开服务</button>
          <button class="sw-act" :disabled="!swDetail.serviceName" @click="openApiTopology">API 拓扑</button>
        </div>
        <div class="sw-detail-foot">数据来源 SkyWalking OAP · {{ swDetail.updatedAt }}</div>
      </aside>
      <!-- 底部状态条：未选中时提示交互，选中时展示该节点指标与关联数量 -->
      <div class="sw-foot">
        <template v-if="focusNode">
          <b>{{ focusNode.name }}</b>
          <span class="sw-foot-type">{{ focusNode.type }}</span>
          <span class="sw-foot-sep" />
          <span>QPS <b>{{ focusNode.qps }}</b></span>
          <span>P95 <b>{{ focusNode.p95 }}ms</b></span>
          <span>关联节点 <b>{{ relatedIds.size - 1 }}</b></span>
          <button class="sw-foot-clear" @click="focusNode = null">取消选中</button>
        </template>
        <span v-else>点击节点高亮其全部关联节点与调用链，再次点击同一节点取消选中</span>
      </div>
    </div>

    <div class="metrics-grid section">
      <!-- 吞吐与延迟：QPS（左轴，带面积）与 P95（右轴）双折线 -->
      <div class="card chart-card">
        <div class="card-head">
          <div>
            <div class="card-title">吞吐与延迟</div>
            <div class="card-sub">QPS 与 P95 响应时间</div>
          </div>
          <span class="pill brand">{{ metrics.window || '5m' }} 窗口</span>
        </div>
        <ChartBox :option="qpsOption" :height="260" />
      </div>

      <!-- 首 Token 与错误率：TTFT 折线（左轴）+ 错误率柱状（右轴，百分比刻度） -->
      <div class="card chart-card">
        <div class="card-head">
          <div>
            <div class="card-title">首 Token 与错误率</div>
            <div class="card-sub">TTFT 直接影响对话体感</div>
          </div>
          <span class="pill cyan">流式</span>
        </div>
        <ChartBox :option="ttftOption" :height="260" />
      </div>

      <!-- SLO 与错误预算：可用性、TTFT P95、错误预算剩余与燃烧速率 -->
      <div class="card slo-card">
        <div class="card-head">
          <div>
            <div class="card-title">SLO 与错误预算</div>
            <div class="card-sub">可用性目标 {{ metrics.slo?.target ?? 99.95 }}%</div>
          </div>
          <span class="pill" :class="burnTone">{{ burnLabel }}</span>
        </div>
        <div class="slo-list">
          <div class="slo-item">
            <div class="flex-between"><span class="tiny dim">当前可用性</span><b class="slo-big">{{ metrics.slo?.availability ?? '-' }}<small>%</small></b></div>
            <div class="metric-bar"><span :style="{ width: `${Math.min(100, metrics.slo?.availability || 0)}%` }" /></div>
          </div>
          <div class="slo-item">
            <div class="flex-between"><span class="tiny dim">TTFT P95</span><b>{{ metrics.slo?.ttftP95 ?? '-' }}<small>ms</small></b></div>
            <div class="metric-bar cyan">
              <span :style="{ width: `${Math.min(100, ((metrics.slo?.ttftP95 || 0) / (metrics.slo?.ttftTarget || 1)) * 100)}%` }" />
            </div>
            <div class="tiny dim">目标 ≤ {{ metrics.slo?.ttftTarget ?? '-' }}ms</div>
          </div>
          <div class="slo-item">
            <div class="flex-between"><span class="tiny dim">错误预算剩余</span><b>{{ metrics.slo?.errorBudget ?? '-' }}<small>%</small></b></div>
            <div class="metric-bar amber"><span :style="{ width: `${Math.min(100, metrics.slo?.errorBudget || 0)}%` }" /></div>
          </div>
          <!-- 燃烧速率：≥2x 触发容量与降级预案提示 -->
          <div class="slo-item">
            <div class="flex-between"><span class="tiny dim">燃烧速率</span><b>{{ metrics.slo?.burnRate ?? '-' }}x</b></div>
            <div class="tiny dim">持续高于 2x 将触发容量与降级预案</div>
          </div>
        </div>
      </div>
    </div>

    <div class="ops-grid section">
      <!-- 左：告警中心，行级别决定图标配色，附带 Runbook 链接 -->
      <div class="card alert-card">
        <div class="card-head">
          <div>
            <div class="card-title">告警中心</div>
            <div class="card-sub">按级别排序，均附带 Runbook</div>
          </div>
          <span class="pill amber">{{ alerts.length }} 条</span>
        </div>
        <div class="alert-list">
          <div v-for="a in alerts" :key="a.id" class="alert-row" :class="`lv-${a.level}`">
            <span class="alert-icon"><el-icon><component :is="alertIcon(a.level)" /></el-icon></span>
            <div class="grow">
              <div class="flex-between gap-8">
                <b>{{ a.title }}</b>
                <span class="tiny dim nowrap">{{ a.time }}</span>
              </div>
              <p class="line-clamp-2">{{ a.detail }}</p>
              <div class="alert-foot">
                <span class="pill">{{ a.component }}</span>
                <span class="tiny dim mono">{{ a.runbook }}</span>
                <span class="grow" />
                <span class="pill" :class="alertStatusTone(a.status)">{{ a.status }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 右：最近链路表，支持 Trace / 会话搜索，行点击打开 Span 详情 -->
      <div class="card table-card trace-card">
        <div class="table-toolbar">
          <div>
            <div class="card-title">最近链路</div>
            <div class="card-sub">点击查看逐 Span 耗时分解</div>
          </div>
          <el-input v-model="traceKeyword" placeholder="搜索 Trace 或会话" clearable style="width: 200px">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
        <el-table :data="filteredTraces" row-key="traceId" @row-click="openTrace">
          <el-table-column label="Trace" min-width="160">
            <template #default="{ row }">
              <div class="mono">{{ row.traceId }}</div>
              <div class="tiny dim">{{ row.conversationId }}</div>
            </template>
          </el-table-column>
          <el-table-column label="入口" min-width="150">
            <template #default="{ row }">
              <div>{{ row.entry }}</div>
              <div class="chip-list mt-4">
                <span v-for="t in row.types" :key="t" class="pill">{{ t }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="steps" label="Span" width="70" align="right" />
          <el-table-column label="耗时" width="90" align="right">
            <template #default="{ row }">{{ row.durationMs }}ms</template>
          </el-table-column>
          <el-table-column label="状态" width="86">
            <template #default="{ row }"><StatusTag :status="row.status" /></template>
          </el-table-column>
          <el-table-column prop="startedAt" label="开始时间" width="152" />
        </el-table>
      </div>
    </div>

    <!-- 事件总线：域事件（模型切换 / 索引重建 / 配额预警等）实时推送列表 -->
    <div class="card event-card section">
      <div class="card-head">
        <div>
          <div class="card-title">事件总线</div>
          <div class="card-sub">模型切换、索引重建、配额预警等域事件实时推送</div>
        </div>
        <span class="pill brand"><i class="dot pulse" /> 订阅中</span>
      </div>
      <div class="event-list">
        <div v-for="ev in events" :key="ev.id" class="event-row">
          <div class="ev-side">
            <span class="ev-type" :class="eventTone(ev.type)">{{ ev.type }}</span>
            <span class="tiny dim">{{ ev.publishedAt }}</span>
          </div>
          <div class="ev-body">
            <b class="mono">{{ ev.topic }}</b>
            <p class="line-clamp-2">{{ payloadText(ev.payload) }}</p>
          </div>
          <span class="mono dim ev-id">{{ ev.id }}</span>
        </div>
        <div v-if="!events.length" class="empty">暂无事件</div>
      </div>
    </div>

    <!-- 链路详情抽屉：概览头部 + 耗时瀑布 + 调用链时间线 -->
    <el-drawer v-model="drawer" :with-header="false" size="min(640px, 96vw)">
      <div v-if="activeTrace" class="trace-detail">
        <div class="trace-hero">
          <div class="flex-between">
            <div class="mono trace-id">{{ activeTrace.traceId }}</div>
            <StatusTag :status="activeTrace.status" />
          </div>
          <h2>{{ activeTrace.entry }}</h2>
          <div class="trace-meta">
            <span><el-icon><ChatDotRound /></el-icon> {{ activeTrace.conversationId }}</span>
            <span><el-icon><Timer /></el-icon> {{ activeTrace.durationMs }}ms</span>
            <span><el-icon><Share /></el-icon> {{ traceSteps.length }} Spans</span>
            <span><el-icon><Clock /></el-icon> {{ activeTrace.startedAt }}</span>
          </div>
        </div>

        <div class="detail-section">
          <div class="detail-title">
            <el-icon><Histogram /></el-icon> 耗时瀑布
            <span v-if="slowestStep" class="pill rose">关键路径 {{ slowestStep.name }} · {{ slowestStep.durationMs }}ms</span>
          </div>
          <!-- 耗时瀑布：每行一个 Span，left / width 为相对总耗时的百分比，critical 为最慢 Span -->
          <div class="waterfall">
            <div v-for="w in waterfall" :key="`wf-${w.id}`" class="wf-row">
              <div class="wf-name">
                <span class="pill" :class="spanTone(w.type)">{{ w.type }}</span>
                <span class="ellipsis">{{ w.name }}</span>
              </div>
              <div class="wf-track">
                <span
                  class="wf-bar"
                  :class="[spanTone(w.type), { critical: w.critical }]"
                  :style="{ left: `${w.left}%`, width: `${w.width}%` }"
                />
                <span class="wf-ms" :style="{ left: `${Math.min(90, w.left + w.width)}%` }">{{ w.durationMs }}ms</span>
              </div>
            </div>
          </div>
          <div class="wf-axis"><span>0ms</span><span>{{ traceTotal }}ms</span></div>
          <!-- 类型聚合占比：按 Span 类型汇总耗时百分比 -->
          <div class="wf-share">
            <span v-for="s in typeShares" :key="`share-${s.type}`" class="pill" :class="spanTone(s.type)">
              {{ s.type }} {{ s.percent }}%
            </span>
            <span class="tiny dim">按类型聚合耗时占比</span>
          </div>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><Guide /></el-icon> 调用链时间线</div>
          <!-- 调用链时间线：按 stepNo 顺序展示每个 Span 的状态、耗时与入参/出参 -->
          <div class="timeline">
            <div v-for="(s, i) in traceSteps" :key="s.id" class="tl-item">
              <div class="tl-rail">
                <span class="tl-no">{{ i + 1 }}</span>
                <span v-if="i < traceSteps.length - 1" class="tl-line" />
              </div>
              <div class="tl-card">
                <div class="flex-between">
                  <div class="flex-center gap-8">
                    <span class="pill" :class="spanTone(s.type)">{{ s.type }}</span>
                    <b>{{ s.name }}</b>
                    <span v-if="slowestStep?.id === s.id" class="pill violet">关键路径</span>
                  </div>
                  <span class="tiny" :class="s.status === 'success' || s.status === 'OK' ? 'ok' : 'bad'">
                    {{ s.status }}
                  </span>
                </div>
                <div class="tl-meta">
                  <span>{{ s.durationMs }}ms</span>
                  <span>step {{ s.stepNo }}</span>
                  <span>{{ s.createdAt }}</span>
                </div>
                <div v-if="s.input" class="tl-io">
                  <span class="tiny dim">入参</span>
                  <pre class="code-block">{{ s.input }}</pre>
                </div>
                <div v-if="s.output" class="tl-io">
                  <span class="tiny dim">出参</span>
                  <pre class="code-block">{{ s.output }}</pre>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import ChartBox from '@/components/ChartBox.vue'
import { observabilityApi } from '@/api'

// 指标时间窗点数（24 = 近 2 小时，按 5 分钟一个点推算）
const points = ref(24)
// 拓扑数据：nodes 节点、edges 调用边、summary 概览
const topo = ref<any>({ nodes: [], edges: [], summary: {} })
// 时序指标：series 时间序列 + slo 目标信息
const metrics = ref<any>({ series: [], slo: {} })
// 最近链路列表
const traces = ref<any[]>([])
// 告警列表
const alerts = ref<any[]>([])
// 事件总线事件列表
const events = ref<any[]>([])
// 链路搜索关键词
const traceKeyword = ref('')
// 链路详情抽屉开关
const drawer = ref(false)
// 当前打开的链路概要
const activeTrace = ref<any>(null)
// 当前链路的 Span 列表
const traceSteps = ref<any[]>([])
// 拓扑中当前选中的节点；为 null 表示未选中（所有节点与边均为常态）
const focusNode = ref<any>(null)
// 拓扑卡片 DOM 引用：用于全屏 API 与全屏状态判断
// 拓扑画布滚动容器引用：用于左右滑动按钮控制横向滚动位置
const topoWrap = ref<HTMLElement>()
// 拓扑是否处于全屏，驱动按钮文案
const isTopoFullscreen = ref(false)
// 是否走「固定定位」降级全屏（浏览器不支持或拒绝原生 Fullscreen API 时使用）
const fauxFullscreen = ref(false)
// 全屏可用视口尺寸（扣除容器内边距），驱动全屏布局按视口等比铺满
const fsViewport = ref({ w: 1280, h: 720 })
// SkyWalking 风格深色拓扑覆盖层开关
const swOpen = ref(false)
// 深色拓扑画布容器与实测尺寸（像素），用于计算行列间距与画布大小
const swBody = ref<HTMLElement>()
const swSize = ref({ w: 1440, h: 760 })
// 深色拓扑节点详情面板数据（点击节点后从后端拉取真实 OAP 指标）
const swDetail = ref<any>(null)
// 路由：用于从节点面板进入服务详情 / API 列表
const router = useRouter()

// 测量全屏可用视口：扣除容器内边距，驱动全屏布局按视口铺满
function measureFs() {
  if (!isTopoFullscreen.value) return
  const wrap = topoWrap.value
  if (!wrap) return
  fsViewport.value = {
    w: Math.max(480, wrap.clientWidth - 24),
    h: Math.max(320, wrap.clientHeight - 16)
  }
}

// 测量深色拓扑容器：行列间距按实测宽高计算，窗口尺寸变化时同步刷新
function measureSw() {
  const el = swBody.value
  if (!el) return
  swSize.value = {
    w: Math.max(760, el.clientWidth - 2),
    h: Math.max(520, el.clientHeight - 2)
  }
}

// 窗口尺寸变化：全屏与深色拓扑各自重新测量
function onResize() {
  measureFs()
  measureSw()
}

// 横向滑动拓扑画布：step 为 -1 向左、1 向右，每次平滑滚动约一屏宽的 40%
function scrollTopo(step: number) {
  topoWrap.value?.scrollBy({ left: step * 420, behavior: 'smooth' })
}

// 画布左右留白（viewBox 横坐标 1000）：需保证最左/最右节点卡片（宽 184px）完整可见，
// 因此留白按「半个卡片宽 + 安全边距」换算，避免边缘节点被画布裁切
const TOPO_PAD_LEFT = 90
const TOPO_PAD_RIGHT = 90
// 节点卡片高度与行间距（画布像素）：行间距 = 卡片高度 + 24px 空隙，保证任何缩放下同一列都不重叠
const TOPO_NODE_HEIGHT = 96
const TOPO_ROW_GAP = 120
// 全屏基准间距：卡片 184px、列/行空隙均 72px，再按视口等比铺满，避免为塞进一屏而过度压缩
const FS_COL_GAP = 72
const FS_ROW_GAP = 72
// 上下留白（画布像素）
const TOPO_PAD_TOP = 48
const TOPO_PAD_BOTTOM = 48
// 展示层固定顺序：入口 → 接入 → 编排 → 能力 → 存储 → 消息 → 可观测
// 同时兼容后端返回的「可观测层」与「可观测」两种写法，避免可观测节点被并入能力层导致该列过高
const TOPO_COL_ORDER = ['入口', '接入层', '编排层', '能力层', '存储层', '消息层', '可观测层', '可观测']
// X 坐标映射：入参 x 为 0~100 相对坐标，先在 1000 宽坐标系内叠加左右留白，再换算为百分比。
// 左右留白不对称，保证整体左移的同时右侧不被裁切；普通与全屏共用同一映射。
const posX = (x: number) =>
  ((TOPO_PAD_LEFT + (x / 100) * (1000 - TOPO_PAD_LEFT - TOPO_PAD_RIGHT)) / 1000) * 100

// 拓扑布局：按展示层分列、列内等距排行。
// 普通态：行距固定 120px，画布高度随同列最大节点数增长；
// 全屏态：以「184px 卡片 + 72px 空隙」为基准等比铺满视口，宽高同时用满，既不拥挤也不重叠。
const topoLayout = computed(() => {
  const nodes = (topo.value.nodes || []) as any[]
  // 按展示层分组；未知类型归入能力层，避免节点丢失
  const groups = new Map<string, any[]>()
  nodes.forEach((n) => {
    const key = TOPO_COL_ORDER.includes(n.type) ? n.type : '能力层'
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key)!.push(n)
  })
  // 按固定顺序排列非空列
  const cols = [...groups.keys()].sort((a, b) => TOPO_COL_ORDER.indexOf(a) - TOPO_COL_ORDER.indexOf(b))
  const maxRows = Math.max(1, ...cols.map((c) => groups.get(c)!.length))

  // 全屏：按视口等比铺满。基准宽高由「卡片 + 72px 间距」推导，缩放后间距仍按同一比例放大
  if (isTopoFullscreen.value) {
    const padX = 92
    const padY = 48
    const baseW = padX * 2 + Math.max(1, cols.length - 1) * (184 + FS_COL_GAP)
    const baseH = padY * 2 + Math.max(0, maxRows - 1) * (TOPO_NODE_HEIGHT + FS_ROW_GAP) + TOPO_NODE_HEIGHT
    const scale = Math.min(fsViewport.value.w / baseW, fsViewport.value.h / baseH, 1.2)
    const width = fsViewport.value.w / scale
    const height = fsViewport.value.h / scale
    const byId = new Map<string, { xPct: number; yPx: number }>()
    const colPitch = cols.length > 1 ? (width - padX * 2) / (cols.length - 1) : 0
    cols.forEach((col, ci) => {
      const arr = groups.get(col)!
      const cx = cols.length <= 1 ? width / 2 : padX + ci * colPitch
      // 每列按自身高度垂直居中，避免短列挤在顶部
      const blockH = arr.length * TOPO_NODE_HEIGHT + Math.max(0, arr.length - 1) * FS_ROW_GAP
      const startY = (height - blockH) / 2 + TOPO_NODE_HEIGHT / 2
      arr.forEach((n, ri) => {
        byId.set(n.id, {
          xPct: (cx / width) * 100,
          yPx: arr.length === 1 ? height / 2 : startY + ri * (TOPO_NODE_HEIGHT + FS_ROW_GAP)
        })
      })
    })
    return { byId, height, width, scale }
  }

  // 普通态：画布高度 = 上下留白 + 行间距 + 一行卡片高度
  const height = Math.max(
    480,
    TOPO_PAD_TOP + TOPO_PAD_BOTTOM + (maxRows - 1) * TOPO_ROW_GAP + TOPO_NODE_HEIGHT
  )
  const byId = new Map<string, { xPct: number; yPx: number }>()
  cols.forEach((col, ci) => {
    const arr = groups.get(col)!
    // 列等距：第一列贴左留白，最后一列贴右留白
    const xPct = cols.length <= 1 ? 50 : posX((ci / (cols.length - 1)) * 100)
    arr.forEach((n, ri) => {
      // 单节点垂直居中；多节点从顶部留白开始按固定行距排列（y 为节点中心）
      const yPx = arr.length === 1
        ? height / 2
        : TOPO_PAD_TOP + TOPO_NODE_HEIGHT / 2 + ri * TOPO_ROW_GAP
      byId.set(n.id, { xPct, yPx })
    })
  })
  return { byId, height }
})

// 画布内联样式：普通态高度跟随动态布局；全屏态先按设计尺寸铺满，再等比缩放到视口
const canvasStyle = computed(() => {
  const l: any = topoLayout.value
  if (!isTopoFullscreen.value) return { height: `${l.height}px` }
  return {
    width: `${l.width}px`,
    height: `${l.height}px`,
    transform: `scale(${l.scale})`,
    transformOrigin: 'top left'
  }
})

// 切换拓扑全屏：统一使用「固定定位 + 等比铺满」的应用内全屏，
// 不依赖浏览器原生 Fullscreen API（在 iframe / 无用户手势 / 无头环境下会被拒绝），
// 保证任何环境都能把整张拓扑按视口铺满，且行列间距随视口放大
function toggleTopoFullscreen() {
  fauxFullscreen.value = !fauxFullscreen.value
  isTopoFullscreen.value = fauxFullscreen.value
  // 退出时若浏览器仍处于原生全屏，一并退出
  if (!fauxFullscreen.value && document.fullscreenElement) {
    document.exitFullscreen()
  }
  // 画布重排后将滚动位置归零：全屏不再继承普通视图滑到最右侧的偏移，
  // 始终从默认位置（靠左）开始展示，避免出现「停最右且无法左滑」的问题
  resetTopoScroll()
  // 布局切换后按真实视口重新测量
  nextTick(() => {
    resetTopoScroll()
    setTimeout(measureFs, 60)
  })
}

// 重置拓扑滚动位置：同时清零横向与纵向偏移，使普通视图与全屏视图都从默认位置开始
function resetTopoScroll() {
  const wrap = topoWrap.value
  if (!wrap) return
  wrap.scrollLeft = 0
  wrap.scrollTop = 0
}

// ESC 关闭深色拓扑 / 退出降级全屏（原生全屏由浏览器自行处理 ESC）
function onKeydown(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  if (swOpen.value) {
    swOpen.value = false
    return
  }
  if (fauxFullscreen.value) {
    fauxFullscreen.value = false
    isTopoFullscreen.value = false
  }
}

// 选中节点的上下游依赖：以 id 为基准，
// 上游 = 所有 target 指向该节点的边的 source 名称；下游 = 所有 source 从该节点出发的边的 target 名称
const nodeLinks = computed(() => {
  const id = focusNode.value?.id
  if (!id) return { up: [] as string[], down: [] as string[] }
  // 先建 id → 节点 的映射，便于把边端点还原为可读名称
  const map = new Map<string, any>()
  ;(topo.value.nodes || []).forEach((n: any) => map.set(n.id, n))
  return {
    up: (topo.value.edges || [])
      .filter((e: any) => e.target === id)
      .map((e: any) => map.get(e.source)?.name)
      .filter(Boolean),
    down: (topo.value.edges || [])
      .filter((e: any) => e.source === id)
      .map((e: any) => map.get(e.target)?.name)
      .filter(Boolean)
  }
})

// 选中节点及其一跳关联节点集合：节点自身 + 全部上下游节点。
// 点击节点后整条关联子图一起高亮；取消只由「再次点击同一节点」触发。
const relatedIds = computed(() => {
  const id = focusNode.value?.id
  const set = new Set<string>()
  if (!id) return set
  set.add(id)
  ;(topo.value.edges || []).forEach((e: any) => {
    if (e.source === id) set.add(e.target)
    else if (e.target === id) set.add(e.source)
  })
  return set
})

// 边是否属于当前高亮子图：两端节点都在关联集合内
function edgeActive(e: any) {
  return !!focusNode.value && relatedIds.value.has(e.source) && relatedIds.value.has(e.target)
}

// 节点点击选择：再次点击同一节点即取消选中（toggle），否则切换到新节点
function selectNode(n: any) {
  focusNode.value = focusNode.value?.id === n.id ? null : n
}

// 深色拓扑节点点击：选中并拉取真实详情；再次点击同一节点取消选中并关闭面板
function selectSwNode(n: any) {
  if (focusNode.value?.id === n.id) {
    focusNode.value = null
    swDetail.value = null
    return
  }
  focusNode.value = n
  loadSwDetail(n)
}

// 拉取节点详情：先展示拓扑已有指标，再以 OAP 真实结果覆盖
async function loadSwDetail(node: any) {
  swDetail.value = {
    ...node,
    kind: 'service',
    serviceName: node.name,
    upstream: [],
    downstream: [],
    hasMetric: false
  }
  try {
    const data: any = await observabilityApi.nodeDetail(node.id)
    // 用户可能已切换到其他节点，丢弃过期响应
    if (focusNode.value?.id === node.id && data) {
      swDetail.value = data
    }
  } catch {
    // 接口异常时保留拓扑已有信息，不伪造指标
  }
}

// 关闭右侧详情面板并取消选中
function closeSwDetail() {
  swDetail.value = null
  focusNode.value = null
}

// 打开服务详情页
function openServiceDetail() {
  const name = swDetail.value?.serviceName
  if (!name) return
  closeDarkTopo()
  closeSwDetail()
  router.push(`/observability/services/${encodeURIComponent(name)}`)
}

// 打开 API 列表（API 拓扑入口）
function openApiTopology() {
  const name = swDetail.value?.serviceName
  if (!name) return
  closeDarkTopo()
  closeSwDetail()
  router.push(`/observability/services/${encodeURIComponent(name)}/apis`)
}

// 指标格式化：空值统一显示为 —
function fmt(value: any, digits: number) {
  if (value === null || value === undefined || value === '' || Number.isNaN(Number(value))) return '—'
  return Number(value).toFixed(digits)
}

// 链路总耗时：取「链路整体耗时」与「各 Span 耗时之和」的较大值，作为瀑布图百分比分母
const traceTotal = computed(() => {
  const sum = traceSteps.value.reduce((n, s) => n + Number(s.durationMs || 0), 0)
  return Math.max(Number(activeTrace.value?.durationMs || 0), sum)
})
// 最慢 Span（关键路径）：按耗时倒序取第一个，无 Span 时为 null
const slowestStep = computed(() =>
  traceSteps.value.length
    ? [...traceSteps.value].sort((a, b) => Number(b.durationMs || 0) - Number(a.durationMs || 0))[0]
    : null
)
// 瀑布图数据：按顺序累加 offset，把每个 Span 换算成 left（起始位置百分比）与 width（时长百分比）；
// width 设 1.2% 下限保证极短 Span 仍可见，critical 标记最慢 Span 以便高亮
const waterfall = computed(() => {
  const total = traceTotal.value || 1
  let offset = 0
  const slowestId = slowestStep.value?.id
  return traceSteps.value.map((s: any) => {
    const d = Number(s.durationMs || 0)
    const item = {
      ...s,
      left: Math.min(99, (offset / total) * 100),
      width: Math.max(1.2, (d / total) * 100),
      critical: s.id === slowestId
    }
    offset += d
    return item
  })
})
// 按 Span 类型聚合耗时占比：先分组累加，再换算百分比并按占比倒序
const typeShares = computed(() => {
  const total = traceTotal.value || 1
  const map: Record<string, number> = {}
  traceSteps.value.forEach((s: any) => {
    const key = s.type || 'OTHER'
    map[key] = (map[key] || 0) + Number(s.durationMs || 0)
  })
  return Object.entries(map)
    .map(([type, ms]) => ({ type, percent: Math.round((ms / total) * 100) }))
    .sort((a, b) => b.percent - a.percent)
})

// 链路搜索：关键词命中 traceId、会话 ID 或入口名称
const filteredTraces = computed(() =>
  traces.value.filter((t) => {
    const kw = traceKeyword.value.trim().toLowerCase()
    return !kw || `${t.traceId} ${t.conversationId} ${t.entry}`.toLowerCase().includes(kw)
  })
)

// 燃烧速率文案：≥2x 燃烧偏快、≥1x 轻度燃烧、否则平稳
const burnLabel = computed(() => {
  const burn = Number(metrics.value.slo?.burnRate || 0)
  if (burn >= 2) return '燃烧偏快'
  if (burn >= 1) return '轻度燃烧'
  return '平稳'
})
// 燃烧速率标签色：≥2x 红、≥1x 琥珀、其余品牌绿
const burnTone = computed(() => {
  const burn = Number(metrics.value.slo?.burnRate || 0)
  return burn >= 2 ? 'rose' : burn >= 1 ? 'amber' : 'brand'
})

// 拓扑边线路径：把节点相对坐标换算到 viewBox(1000x480)，
// 用三次贝塞尔（控制点取两端中点、水平出入）连成平滑曲线；错误率 >10% 记为异常，改用红色描边
const edgePaths = computed(() => {
  const map = new Map<string, any>()
  ;(topo.value.nodes || []).forEach((n: any) => map.set(n.id, n))
  return (topo.value.edges || [])
    .map((e: any) => {
      const s = map.get(e.source)
      const t = map.get(e.target)
      // 任一端节点不存在则跳过该边，避免画出错误连线
      if (!s || !t) return null
      // 布局坐标 → viewBox 坐标：x 为百分比换算，y 直接使用像素（viewBox 高度与画布高度一致）
      const sPos = topoLayout.value.byId.get(s.id)
      const tPos = topoLayout.value.byId.get(t.id)
      const x1 = ((sPos?.xPct ?? 50) / 100) * 1000
      const y1 = sPos?.yPx ?? 0
      const x2 = ((tPos?.xPct ?? 50) / 100) * 1000
      const y2 = tPos?.yPx ?? 0
      // 水平中点作为贝塞尔控制点，使连线呈「S 形」进入目标节点
      const mx = (x1 + x2) / 2
      const bad = Number(e.errorRate || 0) > 0.1
      return {
        ...e,
        d: `M ${x1} ${y1} C ${mx} ${y1}, ${mx} ${y2}, ${x2} ${y2}`,
        bad,
        tone: bad ? 'rgba(244,63,94,0.65)' : 'rgba(100,116,139,0.34)'
      }
    })
    .filter(Boolean)
})

// ===== SkyWalking 风格深色拓扑 =====
// 节点占位尺寸与最小间距（像素）：先按间距充足的设计尺寸布局，再整体等比缩放到容器，
// 既保证一屏展示完整，又不会为了塞进一屏而压缩节点间距
const SW_NODE_W = 150
const SW_NODE_H = 108
const SW_COL_GAP = 56
const SW_ROW_GAP = 64
const SW_PAD = 52
// 单列最多堆叠行数：超过后在同一展示层内拆成多列，控制整体高度，避免纵向过长出现上下滚动
const SW_MAX_ROWS = 3

// 打开深色拓扑：重置选中并测量容器；拓扑数据为空时补拉一次
function openDarkTopo() {
  swOpen.value = true
  focusNode.value = null
  swDetail.value = null
  nextTick(() => {
    measureSw()
    if (!(topo.value.nodes || []).length) refresh()
  })
}

// 关闭深色拓扑
function closeDarkTopo() {
  swOpen.value = false
}

// 深色拓扑布局：按展示层分列，单列超过 SW_MAX_ROWS 个节点时在同一层内拆成多列，
// 先把行列间距按设计尺寸铺开，再整体等比缩放适配容器，保证一屏完整展示且不出现节点拥挤
const swLayout = computed(() => {
  const nodes = (topo.value.nodes || []) as any[]
  const groups = new Map<string, any[]>()
  nodes.forEach((n) => {
    const key = TOPO_COL_ORDER.includes(n.type) ? n.type : '能力层'
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key)!.push(n)
  })
  const cols = [...groups.keys()].sort((a, b) => TOPO_COL_ORDER.indexOf(a) - TOPO_COL_ORDER.indexOf(b))
  // 展开为实际排布列：同一展示层按 SW_MAX_ROWS 行拆分为若干子列
  const slots: any[][] = []
  cols.forEach((col) => {
    const arr = groups.get(col)!
    for (let i = 0; i < arr.length; i += SW_MAX_ROWS) {
      slots.push(arr.slice(i, i + SW_MAX_ROWS))
    }
  })
  const maxRows = Math.max(1, ...slots.map((s) => s.length))
  // 设计画布尺寸：左右留白 + 每列节点占位 + 列间距；上下留白 + 行占位 + 行间距
  const width = SW_PAD * 2 + slots.length * SW_NODE_W + Math.max(0, slots.length - 1) * SW_COL_GAP
  const height = SW_PAD * 2 + maxRows * SW_NODE_H + Math.max(0, maxRows - 1) * SW_ROW_GAP
  const colPitch = slots.length > 1 ? (width - SW_PAD * 2 - SW_NODE_W) / (slots.length - 1) : 0
  const byId = new Map<string, { xPct: number; yPx: number }>()
  slots.forEach((arr, ci) => {
    const cx = slots.length <= 1 ? width / 2 : SW_PAD + SW_NODE_W / 2 + ci * colPitch
    // 每列按自身高度垂直居中，避免短列挤在顶部
    const blockH = arr.length * SW_NODE_H + Math.max(0, arr.length - 1) * SW_ROW_GAP
    const startY = (height - blockH) / 2 + SW_NODE_H / 2
    arr.forEach((n, ri) => {
      byId.set(n.id, {
        xPct: (cx / width) * 100,
        yPx: arr.length === 1 ? height / 2 : startY + ri * (SW_NODE_H + SW_ROW_GAP)
      })
    })
  })
  // 缩放比：设计画布等比缩放到容器实测可用区域；上限 1.5 避免大屏下节点被放大过度
  const scale = Math.min(swSize.value.w / width, swSize.value.h / height, 1.5)
  return { byId, width, height, scale }
})

// 深色拓扑边：贝塞尔路径 + 中点标签（调用次数占全部调用量的百分比）
const swEdges = computed(() => {
  const W = swLayout.value.width
  const edges = (topo.value.edges || []) as any[]
  const totalCalls = edges.reduce((sum, e) => sum + Number(e.calls || 0), 0) || 1
  const result: any[] = []
  edges.forEach((e) => {
    const s = swLayout.value.byId.get(e.source)
    const t = swLayout.value.byId.get(e.target)
    if (!s || !t) return
    const x1 = (s.xPct / 100) * W
    const y1 = s.yPx
    const x2 = (t.xPct / 100) * W
    const y2 = t.yPx
    const mx = (x1 + x2) / 2
    const calls = Number(e.calls || 0)
    const latency = Number(e.latency || 0)
    const pct = (calls / totalCalls) * 100
    result.push({
      ...e,
      d: `M ${x1} ${y1} C ${mx} ${y1}, ${mx} ${y2}, ${x2} ${y2}`,
      lx: (x1 + x2) / 2,
      ly: (y1 + y2) / 2,
      calls,
      bad: Number(e.errorRate || 0) > 0.1,
      // 有调用量时展示「次数 · 占比」，空闲无调用量时退化为耗时，避免整屏标签空白
      label: calls > 0 ? `${calls} · ${pct.toFixed(pct < 1 ? 2 : 1)}%` : latency > 0 ? `${latency} ms` : ''
    })
  })
  return result
})

// 吞吐与延迟图：QPS（左轴，带渐变面积）与 P95（右轴）双折线
const qpsOption = computed(() => {
  const series = metrics.value.series || []
  return {
    grid: { left: 46, right: 52, top: 22, bottom: 34 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: series.map((s: any) => s.time),
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.25)' } },
      axisLabel: { color: '#8492a6', fontSize: 10, interval: Math.max(0, Math.floor(series.length / 6) - 1) },
      axisTick: { show: false }
    },
    yAxis: [
      {
        type: 'value',
        axisLabel: { color: '#8492a6', fontSize: 10 },
        splitLine: { lineStyle: { color: 'rgba(100,116,139,0.12)' } }
      },
      {
        type: 'value',
        axisLabel: { color: '#8492a6', fontSize: 10 },
        splitLine: { show: false }
      }
    ],
    // 两条序列：QPS 与 P95，分别绑定左右两个 Y 轴
    series: [
      {
        name: 'QPS',
        type: 'line',
        smooth: true,
        symbol: 'none',
        data: series.map((s: any) => s.qps),
        lineStyle: { width: 2.2, color: '#12a085' },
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
        name: 'P95(ms)',
        type: 'line',
        smooth: true,
        symbol: 'none',
        yAxisIndex: 1,
        data: series.map((s: any) => s.p95),
        lineStyle: { width: 1.8, color: '#6d5ef8' }
      }
    ]
  }
})

// 首 Token 与错误率图：TTFT 折线（左轴）+ 错误率柱状（右轴，0~1 映射为百分比刻度）
const ttftOption = computed(() => {
  const series = metrics.value.series || []
  return {
    grid: { left: 46, right: 52, top: 22, bottom: 34 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: series.map((s: any) => s.time),
      axisLine: { lineStyle: { color: 'rgba(100,116,139,0.25)' } },
      axisLabel: { color: '#8492a6', fontSize: 10, interval: Math.max(0, Math.floor(series.length / 6) - 1) },
      axisTick: { show: false }
    },
    yAxis: [
      {
        type: 'value',
        axisLabel: { color: '#8492a6', fontSize: 10 },
        splitLine: { lineStyle: { color: 'rgba(100,116,139,0.12)' } }
      },
      {
        type: 'value',
        max: 1,
        axisLabel: { color: '#8492a6', fontSize: 10, formatter: (v: number) => `${(v * 100).toFixed(0)}%` },
        splitLine: { show: false }
      }
    ],
    // 折线 + 柱状混合序列：TTFT 走左轴，错误率走右轴
    series: [
      {
        name: 'TTFT(ms)',
        type: 'line',
        smooth: true,
        symbol: 'none',
        data: series.map((s: any) => s.ttft),
        lineStyle: { width: 2.2, color: '#0891b2' },
        itemStyle: { color: '#0891b2' },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(8,145,178,0.2)' },
              { offset: 1, color: 'rgba(8,145,178,0)' }
            ]
          }
        }
      },
      {
        name: '错误率',
        type: 'bar',
        yAxisIndex: 1,
        barWidth: 5,
        data: series.map((s: any) => s.errorRate),
        itemStyle: { color: 'rgba(244,63,94,0.45)', borderRadius: [3, 3, 0, 0] }
      }
    ]
  }
})

// 节点类型 → 主题类名（决定图标底色），未匹配时返回空串
function nodeTone(type: string) {
  return { 入口: 'entry', 接入层: 'access', 编排层: 'orchestrate', 能力层: 'capability', 存储层: 'storage', 消息层: 'message', 可观测层: 'observe', 可观测: 'observe' }[type] || ''
}
// 节点类型 → 图标组件名，未匹配时回退 Box
function nodeIcon(type: string) {
  return { 入口: 'Monitor', 接入层: 'Switch', 编排层: 'Share', 能力层: 'Cpu', 存储层: 'Coin', 消息层: 'Message', 可观测层: 'View', 可观测: 'View' }[type] || 'Box'
}
// 告警级别 → 图标组件名（critical 用闭合红圈，warning 用警示三角）
function alertIcon(level: string) {
  return { warning: 'WarningFilled', info: 'InfoFilled', success: 'CircleCheckFilled', critical: 'CircleCloseFilled' }[level] || 'Bell'
}
// 告警状态 → 标签色：处理中琥珀、已完成/已恢复绿、其余红
function alertStatusTone(status: string) {
  if (/(处理中|进行中)/.test(status)) return 'amber'
  if (/(已完成|已恢复)/.test(status)) return 'brand'
  return 'rose'
}
// 事件类型 → 标签色：警告琥珀、错误红、索引/检索青，其余紫
function eventTone(type: string) {
  if (/WARN|ALERT/i.test(type)) return 'amber'
  if (/ERROR|FAIL/i.test(type)) return 'rose'
  if (/INDEX|RAG/i.test(type)) return 'cyan'
  return 'violet'
}
// Span 类型 → 主题色（LLM 紫、检索青、工具琥珀、护栏红、记忆绿、路由中性）
function spanTone(type: string) {
  return { LLM: 'violet', RETRIEVAL: 'cyan', TOOL: 'amber', GUARDRAIL: 'rose', MEMORY: 'brand', ROUTER: '' }[type] || ''
}
// 事件 payload 文本化：空值返回 '-'，字符串原样返回，对象序列化为 JSON
function payloadText(payload: any) {
  if (payload === null || payload === undefined) return '-'
  if (typeof payload === 'string') return payload
  return JSON.stringify(payload)
}

// 按时间窗加载时序指标
async function loadMetrics() {
  metrics.value = await observabilityApi.metrics(points.value)
}

// 刷新页面全部数据：并发拉取拓扑、告警、事件、链路，并复用 loadMetrics
async function refresh() {
  const [t, a, ev, tr] = await Promise.all([
    observabilityApi.topology(),
    observabilityApi.alerts(),
    observabilityApi.events(12),
    observabilityApi.traces(24),
    loadMetrics()
  ])
  topo.value = t
  alerts.value = a
  events.value = ev
  traces.value = tr
}

// 打开链路详情：先记录概要，再按 traceId 拉取 Span 列表，最后打开抽屉
async function openTrace(row: any) {
  activeTrace.value = row
  traceSteps.value = await observabilityApi.traceDetail(row.traceId)
  drawer.value = true
}

// 挂载：拉取数据，并注册窗口尺寸与 ESC 监听（全屏/深色拓扑按视口重新测量）
onMounted(() => {
  refresh()
  window.addEventListener('resize', onResize)
  window.addEventListener('keydown', onKeydown)
})
// 卸载：移除监听，避免内存泄漏
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  window.removeEventListener('keydown', onKeydown)
})
</script>

<style scoped>
.grow {
  flex: 1;
}
.nowrap {
  white-space: nowrap;
}
/* ===== 服务拓扑区块 ===== */
/* 拓扑卡片：裁切溢出，保证画布滚动/全屏时不外溢 */
.topo-card {
  overflow: hidden;
}
.topo-head-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex: none;
  flex-wrap: nowrap;
  white-space: nowrap;
}
/* 全屏已按视口铺满，不再需要横向滑动按钮，隐藏后给图例与操作按钮留出空间 */
.topo-card.is-faux-fullscreen .topo-scroll-tools {
  display: none;
}
.topo-legend span,
.topo-tool {
  white-space: nowrap;
}
/* 横向滑动按钮组：与图例、全屏按钮同排 */
.topo-scroll-tools {
  display: inline-flex;
  gap: 6px;
}
/* 图标型工具按钮：仅展示箭头，压缩横向占位 */
.topo-tool.icon-only {
  padding: 0 8px;
}
/* 全屏按钮：与图例同排，悬停切换品牌色 */
.topo-tool {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 11px;
  border-radius: 8px;
  border: 1px solid var(--border-strong);
  background: var(--bg-card);
  color: var(--text-2);
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease, background 0.2s ease;
}
.topo-tool:hover {
  border-color: var(--brand-500);
  color: var(--brand-700);
  background: var(--brand-50);
}
/* 全屏态：原生 :fullscreen 与降级 .is-faux-fullscreen 共用同一套规则 */
.topo-card:fullscreen,
.topo-card.is-faux-fullscreen {
  display: flex;
  flex-direction: column;
  padding: 18px 22px 10px;
  background: var(--bg-body);
  border-radius: 0;
}
/* 降级全屏：固定铺满视口并提升层级，模拟原生全屏 */
.topo-card.is-faux-fullscreen {
  position: fixed;
  inset: 0;
  margin: 0;
  z-index: 2000;
  overflow: hidden;
}
.topo-card:fullscreen .topo-wrap,
.topo-card.is-faux-fullscreen .topo-wrap {
  flex: 1;
  min-height: 0;
  /* 全屏禁用横向滚动：整张拓扑通过等比缩放完整装入一屏 */
  overflow: hidden;
  padding: 8px 12px;
  display: flex;
  align-items: flex-start;
}
.topo-card:fullscreen .topo-canvas,
.topo-card.is-faux-fullscreen .topo-canvas {
  /* 全屏固定为设计尺寸 1200x480，宽高与 transform 由内联样式按视口计算 */
  flex: none;
  min-width: 0;
  height: 480px;
}
.topo-card:fullscreen .topo-node,
.topo-card.is-faux-fullscreen .topo-node {
  width: 184px;
}
/* 全屏下画布经过整体缩放，节点文字偏小：悬浮时放大到 1.5 倍并置顶，便于阅读文字与指标 */
.topo-card:fullscreen .topo-node:hover,
.topo-card.is-faux-fullscreen .topo-node:hover {
  transform: translate(-50%, -50%) scale(1.5);
  z-index: 60;
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.22);
}
/* 全屏：长服务名换行显示，优先保证名称完整而不是省略号 */
.topo-card.is-faux-fullscreen .tn-name {
  white-space: normal;
  overflow: visible;
  text-overflow: clip;
  line-height: 1.15;
  word-break: break-word;
}
/* 图例：健康 / 降级圆点与调用链短线 */
.topo-legend {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 11.5px;
  color: var(--text-2);
}
.topo-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.lg {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
  background: #12a085;
}
.lg.warn {
  background: #f59e0b;
}
.lg.edge {
  width: 14px;
  height: 2px;
  border-radius: 2px;
  background: rgba(100, 116, 139, 0.4);
}
/* 拓扑滚动容器：画布最小宽度 1260px，窄屏可横向滚动，并定制细滚动条 */
.topo-wrap {
  overflow-x: auto;
  padding: 8px 10px 12px;
  scrollbar-width: thin;
  scrollbar-color: var(--border-strong) transparent;
}
/* 横向滚动条：画布较宽时提示可左右滑动查看完整链路 */
.topo-wrap::-webkit-scrollbar {
  height: 10px;
}
.topo-wrap::-webkit-scrollbar-thumb {
  border-radius: 8px;
  background: var(--border-strong);
}
.topo-wrap::-webkit-scrollbar-track {
  background: transparent;
}
/* 画布：相对定位作为节点定位参照，点阵背景增强「画布」质感。
   保底宽度 1600px，保证各列节点之间留有充足间距；容器不足时由 .topo-wrap 横向滚动查看，不压缩间距 */
.topo-canvas {
  position: relative;
  min-width: 1600px;
  height: 480px;
  border-radius: 16px;
  background-image: radial-gradient(rgba(100, 116, 139, 0.16) 1px, transparent 1px);
  background-size: 22px 22px;
}
/* SVG 边线层：绝对铺满画布，viewBox 与节点百分比坐标共用同一比例 */
.topo-edges {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
/* 静态边线：透明度过渡，配合 selected/dimmed 做聚焦高亮 */
.topo-edge {
  transition: opacity 0.2s ease;
}
/* 流动线：虚线 + 动画位移模拟数据流；pointer-events: none 避免遮挡节点点击 */
.topo-flow {
  animation: topo-dash-flow 1.6s linear infinite;
  pointer-events: none;
  opacity: 0.85;
  transition: opacity 0.2s ease;
}
.topo-flow.dimmed {
  opacity: 0.08;
}
.topo-flow.active {
  opacity: 1;
}
/* 流动动画：通过负向 dashoffset 让虚线沿路径持续前进 */
@keyframes topo-dash-flow {
  to {
    stroke-dashoffset: -36;
  }
}
.topo-node .tn-foot .dot {
  animation: node-breathe 2.6s ease-in-out infinite;
}
/* 节点状态点呼吸动画：外扩阴影由深到透明，表现「活跃」状态 */
@keyframes node-breathe {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(18, 160, 133, 0.45);
  }
  50% {
    box-shadow: 0 0 0 5px rgba(18, 160, 133, 0);
  }
}
/* 节点卡片：绝对定位 + translate 居中到坐标点，z-index 置于边线之上。
   宽度 184px 保证服务名完整显示；顶部彩色强调条 + 浅渐变底提升层次感与信息密度 */
.topo-node {
  position: absolute;
  transform: translate(-50%, -50%);
  width: 184px;
  padding: 11px 12px 10px;
  border-radius: 14px;
  background: linear-gradient(165deg, var(--bg-card), rgba(100, 116, 139, 0.045));
  border: 1px solid var(--border-strong);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.05);
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease, opacity 0.2s ease;
  z-index: 2;
  cursor: pointer;
  --node-accent: #94a3b8;
}
/* 顶部强调条：颜色由各展示层 tone 决定，形成统一的层次标识 */
.topo-node::before {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  top: 0;
  height: 3px;
  border-radius: 0 0 4px 4px;
  background: var(--node-accent);
  opacity: 0.9;
}
/* 悬浮：整体轻微放大 + 加深阴影并置顶，文字与指标随之变大，移开后自动恢复 */
.topo-node:hover {
  transform: translate(-50%, -50%) translateY(-2px) scale(1.14);
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.16);
  z-index: 30;
}
/* 各展示层强调色：入口紫、接入青、编排蓝、能力琥珀、存储绿、消息红、可观测灰 */
.topo-node.entry { --node-accent: #6d5ef8; }
.topo-node.access { --node-accent: #0891b2; }
.topo-node.orchestrate { --node-accent: #3b82f6; }
.topo-node.capability { --node-accent: #f59e0b; }
.topo-node.storage { --node-accent: #10b981; }
.topo-node.message { --node-accent: #f43f5e; }
.topo-node.observe { --node-accent: #64748b; }
/* 降级节点：琥珀描边，与健康状态形成对比 */
.topo-node.degraded {
  border-color: rgba(245, 158, 11, 0.6);
}
/* 未选中节点：降低透明度与饱和度，突出选中链路 */
.topo-node.dimmed {
  opacity: 0.28;
  filter: saturate(0.4);
}
/* 选中节点：紫色描边 + 外发光，并提升层级到最上层 */
.topo-node.selected {
  border-color: rgba(109, 94, 248, 0.65);
  box-shadow: 0 0 0 4px rgba(109, 94, 248, 0.14), var(--shadow-md);
  z-index: 6;
}
/* 选中节点的关联节点：浅紫描边 + 轻微光晕，与选中节点形成主次层次 */
.topo-node.related {
  border-color: rgba(109, 94, 248, 0.42);
  box-shadow: 0 0 0 3px rgba(109, 94, 248, 0.1);
  z-index: 4;
}
/* 边线弱化 / 高亮：与节点选中逻辑联动 */
.topo-edge.dimmed {
  opacity: 0.1;
}
/* 选中节点关联的边：强制高亮为紫色（覆盖默认描边色） */
.topo-edge.active {
  stroke: #6d5ef8 !important;
}
/* 节点详情条：紫色描边 + 渐变底色，横向排布图标、指标与上下游 */
.node-inspector {
  display: flex;
  align-items: center;
  gap: 16px;
  margin: 0 18px 16px;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1px solid rgba(109, 94, 248, 0.24);
  background: linear-gradient(120deg, rgba(109, 94, 248, 0.07), rgba(18, 160, 133, 0.05));
  flex-wrap: wrap;
}
.ni-icon {
  width: 38px;
  height: 38px;
  flex: none;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  background: var(--brand-50);
  color: var(--brand-700);
}
.ni-id {
  min-width: 190px;
}
.ni-id b {
  font-size: 13.5px;
}
.ni-metrics {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 0 18px;
  border-left: 1px dashed var(--border-strong);
  border-right: 1px dashed var(--border-strong);
}
.ni-metrics div {
  text-align: center;
  line-height: 1.15;
}
.ni-metrics b {
  display: block;
  font-size: 16px;
  letter-spacing: -0.02em;
}
.ni-metrics b small {
  font-size: 9.5px;
  color: var(--text-3);
  margin-left: 1px;
}
.ni-metrics span {
  font-size: 10px;
  color: var(--text-3);
}
.ni-links {
  flex: 1;
  min-width: 220px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.ni-link-row {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.ni-link-label {
  width: 32px;
  flex: none;
  font-size: 10.5px;
  color: var(--text-3);
}
.ni-link-row .pill {
  height: 20px;
  font-size: 10px;
  padding: 0 7px;
}
/* 耗时瀑布：每行左侧名称、右侧相对定位的轨道 */
.waterfall {
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.wf-row {
  display: grid;
  grid-template-columns: 168px minmax(0, 1fr);
  gap: 10px;
  align-items: center;
}
.wf-name {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  font-size: 11px;
}
.wf-name .pill {
  height: 19px;
  font-size: 9.5px;
  padding: 0 6px;
  flex: none;
}
.wf-name span:last-child {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-2);
}
/* 瀑布轨道：网格刻度背景，供 Span 条与耗时标签绝对定位 */
.wf-track {
  position: relative;
  height: 22px;
  border-radius: 6px;
  background: repeating-linear-gradient(
    90deg,
    rgba(100, 116, 139, 0.07) 0,
    rgba(100, 116, 139, 0.07) 1px,
    transparent 1px,
    transparent 10%
  );
}
/* Span 条：由 left / width 百分比定位；.critical 表示最慢 Span，改为红色高亮 */
.wf-bar {
  position: absolute;
  top: 4px;
  height: 14px;
  border-radius: 5px;
  background: linear-gradient(90deg, #6d5ef8, #a78bfa);
  opacity: 0.86;
  min-width: 3px;
}
.wf-bar.critical {
  background: linear-gradient(90deg, #f43f5e, #fb7185);
  opacity: 1;
  box-shadow: 0 0 0 2px rgba(244, 63, 94, 0.16);
}
.wf-bar.brand {
  background: linear-gradient(90deg, #0e7c66, #34d3a3);
}
.wf-bar.cyan {
  background: linear-gradient(90deg, #0891b2, #67e8f9);
}
.wf-bar.amber {
  background: linear-gradient(90deg, #b45309, #fbbf24);
}
.wf-bar.rose {
  background: linear-gradient(90deg, #f43f5e, #fb7185);
}
.wf-ms {
  position: absolute;
  top: 2px;
  transform: translateX(4px);
  font-size: 9.5px;
  color: var(--text-3);
  font-family: var(--font-mono);
  white-space: nowrap;
}
.wf-axis {
  display: flex;
  justify-content: space-between;
  margin: 6px 0 0 178px;
  font-size: 10px;
  color: var(--text-3);
  font-family: var(--font-mono);
}
.wf-share {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
  margin-top: 10px;
}
.wf-share .pill {
  height: 21px;
  font-size: 10px;
}
.topo-node:hover {
  transform: translate(-50%, -50%) translateY(-3px) scale(1.14);
  box-shadow: var(--shadow-md);
  z-index: 30;
}
.topo-node.degraded {
  border-color: rgba(245, 158, 11, 0.6);
  box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.12), var(--shadow-sm);
}
.tn-head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.tn-icon {
  width: 24px;
  height: 24px;
  flex: none;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  background: var(--brand-50);
  color: var(--brand-700);
}
.tn-title {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: 2px;
}
.entry .tn-icon {
  background: rgba(109, 94, 248, 0.12);
  color: #5b4be0;
}
.access .tn-icon {
  background: rgba(8, 145, 178, 0.12);
  color: #0e7490;
}
.orchestrate .tn-icon {
  background: rgba(59, 130, 246, 0.12);
  color: #2563eb;
}
.capability .tn-icon {
  background: rgba(245, 158, 11, 0.13);
  color: #b45309;
}
.storage .tn-icon {
  background: rgba(16, 185, 129, 0.12);
  color: #047857;
}
.message .tn-icon {
  background: rgba(244, 63, 94, 0.11);
  color: #be123c;
}
.observe .tn-icon {
  background: rgba(100, 116, 139, 0.13);
  color: #475569;
}
.tn-name {
  font-size: 12px;
  font-weight: 700;
  line-height: 1.15;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
/* 展示层标签：置于服务名下方，提高信息密度并保持统一风格 */
.tn-type {
  font-size: 9px;
  line-height: 1;
  color: var(--text-3);
  letter-spacing: 0.06em;
}
/* 指标区：QPS 与 P95 以小块底色承载，层次更清晰 */
.tn-meta {
  display: flex;
  gap: 6px;
  margin-top: 9px;
}
.tn-kv {
  flex: 1;
  display: flex;
  align-items: baseline;
  gap: 3px;
  padding: 4px 6px;
  border-radius: 8px;
  background: rgba(100, 116, 139, 0.07);
  font-variant-numeric: tabular-nums;
}
.tn-kv b {
  font-size: 12.5px;
  font-weight: 700;
  letter-spacing: -0.01em;
}
.tn-kv small {
  font-size: 8.5px;
  color: var(--text-3);
}
.tn-foot {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 7px;
  padding-top: 6px;
  border-top: 1px dashed var(--border);
  font-size: 9.5px;
  color: var(--text-2);
}
.tn-sep {
  color: var(--text-3);
}
.tn-foot .dot {
  width: 5px;
  height: 5px;
  box-shadow: none;
}
.metrics-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1.15fr) minmax(0, 0.85fr);
  gap: 18px;
  align-items: stretch;
}
.chart-card {
  padding-bottom: 4px;
}
.slo-card {
  padding-bottom: 12px;
}
.slo-list {
  display: flex;
  flex-direction: column;
  gap: 13px;
  padding: 16px 20px 8px;
}
.slo-item .metric-bar {
  margin: 7px 0 4px;
}
.slo-item b {
  font-size: 13.5px;
  font-variant-numeric: tabular-nums;
}
.slo-big {
  font-size: 19px !important;
  letter-spacing: -0.02em;
}
.slo-item b small {
  font-size: 10px;
  font-weight: 500;
  color: var(--text-3);
  margin-left: 2px;
}
.ops-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.55fr);
  gap: 18px;
  align-items: start;
}
.alert-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 18px 18px;
}
.alert-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  transition: border-color 0.2s ease;
}
.alert-row:hover {
  border-color: var(--border-strong);
}
.alert-icon {
  width: 26px;
  height: 26px;
  flex: none;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #a16207;
  background: rgba(245, 158, 11, 0.12);
}
.lv-info .alert-icon {
  color: #0e7490;
  background: rgba(8, 145, 178, 0.12);
}
.lv-success .alert-icon {
  color: #0f766e;
  background: rgba(18, 160, 133, 0.12);
}
.lv-critical .alert-icon {
  color: #be123c;
  background: rgba(244, 63, 94, 0.12);
}
.alert-row b {
  font-size: 12px;
}
.alert-row p {
  margin: 5px 0 7px;
  font-size: 11px;
  line-height: 1.6;
  color: var(--text-2);
}
.alert-foot {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.alert-foot .pill {
  height: 20px;
  font-size: 10px;
  padding: 0 7px;
}
.trace-card .el-table {
  font-size: 12px;
}
.mt-4 {
  margin-top: 4px;
}
.event-card {
  padding-bottom: 10px;
}
/* 事件网格：双列排布，窄屏改为单列（见底部媒体查询） */
.event-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  padding: 14px 20px 12px;
}
.event-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-card);
  transition: border-color 0.2s ease;
}
.event-row:hover {
  border-color: var(--border-strong);
}
.ev-side {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 5px;
  flex: none;
  width: 92px;
}
.ev-type {
  display: inline-flex;
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 9.5px;
  font-weight: 650;
  background: rgba(109, 94, 248, 0.1);
  color: #5b4be0;
}
.ev-type.amber {
  background: rgba(245, 158, 11, 0.13);
  color: #a16207;
}
.ev-type.rose {
  background: rgba(244, 63, 94, 0.11);
  color: #be123c;
}
.ev-type.cyan {
  background: rgba(8, 145, 178, 0.12);
  color: #0e7490;
}
.ev-body {
  flex: 1;
  min-width: 0;
}
.ev-body b {
  font-size: 11.5px;
}
.ev-body p {
  margin: 4px 0 0;
  font-size: 10.5px;
  line-height: 1.55;
  color: var(--text-3);
  word-break: break-all;
}
.ev-id {
  font-size: 9.5px;
  flex: none;
}
/* 链路详情头部：紫绿渐变底，展示 traceId、入口与关键元信息 */
.trace-hero {
  border-radius: 16px;
  padding: 18px 20px;
  border: 1px solid var(--border);
  background: linear-gradient(135deg, rgba(109, 94, 248, 0.1), rgba(18, 160, 133, 0.05));
  margin-bottom: 20px;
}
.trace-id {
  color: var(--text-3);
}
.trace-hero h2 {
  margin: 8px 0 0;
  font-size: 17px;
  letter-spacing: -0.02em;
}
.trace-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 11px;
  font-size: 11.5px;
  color: var(--text-2);
}
.trace-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.detail-section {
  margin-bottom: 18px;
}
.detail-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 650;
  margin-bottom: 12px;
}
/* 调用链时间线：左侧序号轨道 + 连接竖线，右侧 Span 卡片 */
.timeline {
  display: flex;
  flex-direction: column;
}
.tl-item {
  display: flex;
  gap: 12px;
}
.tl-rail {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex: none;
  width: 24px;
}
.tl-no {
  width: 22px;
  height: 22px;
  border-radius: 7px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 10.5px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
  flex: none;
}
.tl-line {
  flex: 1;
  width: 2px;
  background: var(--border);
  margin: 4px 0;
  min-height: 14px;
}
.tl-card {
  flex: 1;
  padding: 11px 13px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-card);
  margin-bottom: 10px;
}
.tl-card b {
  font-size: 12px;
}
.tl-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 5px;
  font-size: 10.5px;
  color: var(--text-3);
}
.tl-meta span:first-child {
  color: var(--brand-700);
  font-weight: 650;
}
.ok {
  color: #0f766e;
  font-weight: 650;
}
.bad {
  color: #be123c;
  font-weight: 650;
}
.tl-io {
  margin-top: 8px;
}
.code-block {
  margin: 4px 0 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  font-family: var(--font-mono);
  font-size: 10.5px;
  line-height: 1.6;
  color: var(--text-2);
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 130px;
  overflow: auto;
}
/* 响应式：1440px 以下指标卡改两列（SLO 跨两列并横排）；1200px 以下运维区与事件改单列；900px 以下指标单列 */
@media (max-width: 1440px) {
  .metrics-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .slo-card {
    grid-column: span 2;
  }
  .slo-list {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 16px;
  }
}
@media (max-width: 1200px) {
  .ops-grid {
    grid-template-columns: 1fr;
  }
  .event-list {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 900px) {
  .metrics-grid {
    grid-template-columns: 1fr;
  }
  .slo-card {
    grid-column: auto;
  }
  .slo-list {
    grid-template-columns: 1fr;
  }
}

/* ===== SkyWalking 风格深色拓扑 ===== */
/* 触发按钮：与全屏按钮同排，弱化描边以区分主次操作 */
.topo-tool.sw-trigger {
  border-color: rgba(251, 191, 36, 0.45);
  color: #b45309;
  background: rgba(251, 191, 36, 0.08);
}
.topo-tool.sw-trigger:hover {
  border-color: #f59e0b;
  color: #92400e;
  background: rgba(251, 191, 36, 0.16);
}
/* 覆盖层：深色底 + 双色径向光晕，铺满视口 */
.sw-topo {
  position: fixed;
  inset: 0;
  z-index: 2200;
  display: flex;
  flex-direction: column;
  padding: 16px 20px 10px;
  color: #e2e8f0;
  background:
    radial-gradient(1200px 620px at 50% -12%, rgba(56, 189, 248, 0.13), transparent 62%),
    radial-gradient(900px 520px at 88% 112%, rgba(251, 191, 36, 0.09), transparent 62%),
    #070d15;
}
.sw-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 2px 4px 12px;
}
.sw-title {
  display: flex;
  align-items: center;
  gap: 12px;
}
.sw-mark {
  width: 38px;
  height: 38px;
  flex: none;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.1);
  border: 1px solid rgba(251, 191, 36, 0.28);
}
.sw-title b {
  display: block;
  font-size: 15px;
  color: #f1f5f9;
  letter-spacing: 0.01em;
}
.sw-title small {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: #7d8ea6;
}
.sw-head-right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.sw-legend {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 11.5px;
  color: #94a3b8;
}
.sw-legend span {
  display: inline-flex;
  align-items: center;
}
.sw-dot {
  width: 8px;
  height: 8px;
  margin-right: 5px;
  border-radius: 50%;
  display: inline-block;
  background: #34d399;
}
.sw-dot.warn {
  background: #fbbf24;
}
.sw-edge-lg {
  width: 16px;
  height: 2px;
  margin-right: 5px;
  border-radius: 2px;
  display: inline-block;
  background: rgba(251, 191, 36, 0.6);
}
.sw-close {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border-radius: 9px;
  border: 1px solid rgba(148, 163, 184, 0.28);
  background: rgba(15, 23, 42, 0.6);
  color: #cbd5e1;
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease;
}
.sw-close:hover {
  border-color: #fbbf24;
  color: #fde68a;
}
/* 画布容器：深色网格底；禁用滚动，设计画布整体等比缩放居中，确保内容一屏展示完整 */
.sw-body {
  position: relative;
  flex: 1;
  min-height: 0;
  overflow: hidden;
  border-radius: 16px;
  border: 1px solid rgba(56, 189, 248, 0.14);
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.045) 1px, transparent 1px);
  background-size: 34px 34px;
}
/* 画布：以容器中心为锚点，通过 translate(-50%,-50%) + scale 完成整体等比适配 */
.sw-canvas {
  position: absolute;
  left: 50%;
  top: 50%;
  transform-origin: center center;
}
.sw-edges {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  overflow: visible;
}
/* 调用线：静态层做透明度过渡，流动层用虚线位移表现流量方向 */
.sw-edge {
  transition: opacity 0.2s ease, stroke 0.2s ease;
}
.sw-edge.dimmed,
.sw-flow.dimmed {
  opacity: 0.1;
}
.sw-edge.active {
  stroke: #fbbf24;
  stroke-width: 2.2;
}
.sw-flow {
  animation: sw-dash 1.5s linear infinite;
  pointer-events: none;
  opacity: 0.85;
  transition: opacity 0.2s ease;
}
.sw-flow.active {
  opacity: 1;
}
@keyframes sw-dash {
  to {
    stroke-dashoffset: -42;
  }
}
/* 调用量标签：深色胶囊贴在边线中点，显示占全部调用量的百分比 */
.sw-edge-label {
  position: absolute;
  transform: translate(-50%, -50%);
  padding: 1px 6px;
  border-radius: 999px;
  font-size: 9.5px;
  font-family: var(--font-mono);
  color: #fcd34d;
  background: rgba(7, 13, 21, 0.84);
  border: 1px solid rgba(251, 191, 36, 0.22);
  white-space: nowrap;
  pointer-events: none;
  transition: opacity 0.2s ease, color 0.2s ease, border-color 0.2s ease;
}
.sw-edge-label.dimmed {
  opacity: 0.1;
}
.sw-edge-label.active {
  color: #fde68a;
  border-color: rgba(253, 230, 138, 0.7);
  background: rgba(69, 45, 7, 0.9);
}
/* 节点：六边形描边图标 + 名称 + 指标，居中对齐到布局坐标 */
.sw-node {
  position: absolute;
  transform: translate(-50%, -50%);
  width: 150px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  transition: opacity 0.2s ease, transform 0.18s ease;
  --sw-accent: #7dd3fc;
}
.sw-hex {
  width: 56px;
  height: 56px;
  padding: 1.5px;
  background: var(--sw-accent);
  clip-path: polygon(25% 3%, 75% 3%, 100% 50%, 75% 97%, 25% 97%, 0 50%);
  filter: drop-shadow(0 0 10px rgba(125, 211, 252, 0.35));
  transition: filter 0.2s ease, transform 0.18s ease;
}
.sw-hex-inner {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #0b1420;
  color: var(--sw-accent);
  font-size: 21px;
  clip-path: polygon(25% 3%, 75% 3%, 100% 50%, 75% 97%, 25% 97%, 0 50%);
}
.sw-name {
  max-width: 150px;
  font-size: 11.5px;
  font-weight: 700;
  color: #e6edf7;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-shadow: 0 1px 4px rgba(0, 0, 0, 0.8);
}
.sw-meta {
  font-size: 9.5px;
  color: #7d8ea6;
  font-variant-numeric: tabular-nums;
}
.sw-meta b {
  color: #b9c8da;
  font-weight: 600;
}
/* 展示层配色：六边形描边与图标随层级变化 */
.sw-node.entry { --sw-accent: #8b9dff; }
.sw-node.access { --sw-accent: #22d3ee; }
.sw-node.orchestrate { --sw-accent: #a78bfa; }
.sw-node.capability { --sw-accent: #fbbf24; }
.sw-node.storage { --sw-accent: #34d399; }
.sw-node.message { --sw-accent: #fb7185; }
.sw-node.observe { --sw-accent: #94a3b8; }
/* 关联节点：加强光晕；选中节点：放大 + 双层高亮；无关节点：整体变淡 */
.sw-node.is-related .sw-hex {
  filter: drop-shadow(0 0 14px var(--sw-accent));
}
.sw-node.is-focus {
  z-index: 6;
  transform: translate(-50%, -50%) scale(1.06);
}
.sw-node.is-focus .sw-hex {
  filter: drop-shadow(0 0 18px #fde68a) drop-shadow(0 0 5px #fbbf24);
}
.sw-node.is-focus .sw-name {
  color: #ffffff;
}
.sw-node.is-dim {
  opacity: 0.26;
}
/* 悬浮放大：深色拓扑节点悬浮时整体放大并置顶，文字与指标随卡片一起变大，移开自动恢复 */
.sw-node:hover {
  transform: translate(-50%, -50%) scale(1.3);
  z-index: 7;
}
.sw-node:hover .sw-name {
  color: #ffffff;
}
/* 底部状态条：未选中给交互提示，选中展示指标与关联数量 */
.sw-foot {
  display: flex;
  align-items: center;
  gap: 16px;
  min-height: 26px;
  padding: 9px 4px 0;
  font-size: 11.5px;
  color: #7d8ea6;
}
.sw-foot b {
  color: #e2e8f0;
}
.sw-foot-type {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 10px;
  color: #94a3b8;
  background: rgba(148, 163, 184, 0.12);
}
.sw-foot-sep {
  width: 1px;
  height: 14px;
  background: rgba(148, 163, 184, 0.22);
}
.sw-foot-clear {
  margin-left: auto;
  height: 26px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid rgba(148, 163, 184, 0.25);
  background: transparent;
  color: #cbd5e1;
  font-size: 11.5px;
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease;
}
.sw-foot-clear:hover {
  border-color: #fbbf24;
  color: #fde68a;
}

/* ===== 深色拓扑右侧节点详情面板 ===== */
.sw-detail {
  position: fixed;
  top: 78px;
  right: 20px;
  bottom: 52px;
  z-index: 2300;
  width: 336px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px 16px 14px;
  overflow-y: auto;
  border-radius: 14px;
  border: 1px solid rgba(56, 189, 248, 0.2);
  background: linear-gradient(180deg, rgba(17, 27, 41, 0.99), rgba(8, 14, 23, 0.99));
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.62);
  animation: swDetailIn 0.22s ease;
}
.sw-detail::-webkit-scrollbar {
  width: 4px;
}
.sw-detail::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.28);
  border-radius: 4px;
}
@keyframes swDetailIn {
  from { transform: translateX(18px); opacity: 0; }
  to { transform: none; opacity: 1; }
}
.sw-detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}
.sw-detail-eyebrow {
  font-size: 11px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #64748b;
}
.sw-detail-title {
  margin-top: 3px;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.3;
  color: #f1f5f9;
  word-break: break-all;
}
.sw-detail-close {
  flex: 0 0 auto;
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  border: 1px solid rgba(148, 163, 184, 0.24);
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  transition: color 0.2s ease, border-color 0.2s ease;
}
.sw-detail-close:hover {
  color: #f8fafc;
  border-color: rgba(56, 189, 248, 0.5);
}
.sw-detail-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}
.sw-metric {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid rgba(148, 163, 184, 0.14);
  background: rgba(30, 41, 59, 0.42);
}
.sw-metric span {
  display: block;
  font-size: 10.5px;
  color: #64748b;
  letter-spacing: 0.04em;
}
.sw-metric b {
  display: block;
  margin-top: 3px;
  font-size: 20px;
  font-weight: 700;
  color: #f8fafc;
  font-variant-numeric: tabular-nums;
}
.sw-metric small {
  margin-left: 2px;
  font-size: 11px;
  font-weight: 500;
  color: #7d8ea6;
}
.sw-detail-block {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding-top: 2px;
}
.sw-detail-block-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #94a3b8;
  letter-spacing: 0.03em;
}
.sw-detail-block-title b {
  padding: 0 6px;
  border-radius: 999px;
  font-size: 10.5px;
  color: #7dd3fc;
  background: rgba(56, 189, 248, 0.12);
}
.sw-dep-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 6px 9px;
  border-radius: 8px;
  background: rgba(30, 41, 59, 0.3);
  border: 1px solid rgba(148, 163, 184, 0.1);
}
.sw-dep-dot {
  flex: 0 0 auto;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #fbbf24;
  box-shadow: 0 0 6px rgba(251, 191, 36, 0.5);
}
.sw-dep-dot.cyan {
  background: #22d3ee;
  box-shadow: 0 0 6px rgba(34, 211, 238, 0.5);
}
.sw-dep-name {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #dbe4f0;
}
.sw-dep-meta {
  flex: 0 0 auto;
  font-size: 10.5px;
  color: #64748b;
  font-variant-numeric: tabular-nums;
}
.sw-detail-nodata {
  padding: 6px 9px;
  font-size: 11.5px;
  color: #64748b;
  border-radius: 8px;
  border: 1px dashed rgba(148, 163, 184, 0.18);
}
.sw-detail-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-top: auto;
  padding-top: 6px;
}
.sw-act {
  height: 34px;
  border-radius: 9px;
  border: 1px solid rgba(56, 189, 248, 0.28);
  background: rgba(56, 189, 248, 0.08);
  color: #bae6fd;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s ease, border-color 0.2s ease, color 0.2s ease;
}
.sw-act:hover:not(:disabled) {
  background: rgba(56, 189, 248, 0.18);
  border-color: rgba(56, 189, 248, 0.55);
  color: #e0f2fe;
}
.sw-act.primary {
  border-color: rgba(251, 191, 36, 0.4);
  background: rgba(251, 191, 36, 0.12);
  color: #fde68a;
}
.sw-act.primary:hover:not(:disabled) {
  background: rgba(251, 191, 36, 0.2);
  border-color: rgba(251, 191, 36, 0.7);
}
.sw-act:disabled {
  opacity: 0.42;
  cursor: not-allowed;
}
.sw-detail-foot {
  font-size: 10.5px;
  color: #526179;
  text-align: right;
}
</style>
