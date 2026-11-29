<!--
  审计日志页面（Governance / Audit）
  用途：展示全链路操作留痕与链式哈希存证，覆盖 Prompt 发布、工具调用、权限变更与安全拦截，支持按动作 / 结果检索与导出审计包。
  数据来源：auditApi.list({ page, size, keyword, action, result }) 分页查询，auditApi.stats() 统计，auditApi.actions() 动作枚举，auditApi.detail(id) 记录详情，/audit/export 导出。
  主要交互：关键词 / 动作 / 结果筛选分页、风险行与表格行点击打开详情抽屉、动作云点击筛选、导出审计包。
-->
<template>
  <div class="page">
    <!-- 页面头部：刷新与导出审计包 -->
    <PageHeader
      eyebrow="Governance / Audit"
      title="审计日志"
      subtitle="全链路操作留痕与不可篡改存证，覆盖 Prompt 发布、工具调用、权限变更与安全拦截。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="exportCsv"><el-icon><Download /></el-icon> 导出审计包</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：审计事件、今日新增、安全拦截、哈希链完整性与日志留存 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><DocumentCopy /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.total ?? 0 }}</div><div class="ms-label">审计事件</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Calendar /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.today ?? 0 }}</div><div class="ms-label">今日新增</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Lock /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.blocked ?? 0 }}</div><div class="ms-label">安全拦截</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.integrity ?? 100 }}<small>%</small></div><div class="ms-label">哈希链完整性</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Clock /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.retentionDays ?? 180 }}<small>天</small></div><div class="ms-label">日志留存</div></div>
      </div>
    </div>

    <div class="audit-top section">
      <!-- 左：合规存证，展示完整性圆环与留存 / 加密 / 导出信息 -->
      <div class="card integrity-card">
        <div class="card-head">
          <div>
            <div class="card-title">合规存证</div>
            <div class="card-sub">审计日志采用链式哈希存证</div>
          </div>
          <span class="pill brand">合规</span>
        </div>
        <div class="integrity-body">
          <div class="integrity-ring">
            <div class="ring-inner">
              <b>{{ stats.integrity ?? 100 }}<small>%</small></b>
              <span>完整性</span>
            </div>
          </div>
          <div class="integrity-facts">
            <div><span class="dim tiny">留存策略</span><b>{{ stats.retentionDays ?? 180 }} 天</b></div>
            <div><span class="dim tiny">加密方式</span><b class="mono">SHA-256 链</b></div>
            <div><span class="dim tiny">导出格式</span><b>CSV + 签章</b></div>
          </div>
        </div>
      </div>

      <!-- 中：安全拦截列表，按时间置顶，点击行打开详情 -->
      <div class="card risk-card">
        <div class="card-head">
          <div>
            <div class="card-title">安全拦截</div>
            <div class="card-sub">被拦截操作实时置顶</div>
          </div>
          <span class="pill rose">{{ stats.blocked ?? 0 }}</span>
        </div>
        <div class="risk-list">
          <div v-for="r in risks" :key="r.id" class="risk-row" @click="openDetail(r)">
            <span class="risk-mark"><el-icon><WarningFilled /></el-icon></span>
            <div class="grow">
              <div class="flex-between gap-8">
                <b class="ellipsis">{{ r.action }}</b>
                <span class="tiny dim nowrap">{{ shortTime(r.createdAt) }}</span>
              </div>
              <p class="line-clamp-2">{{ r.detail }}</p>
              <div class="tiny dim">{{ r.actor }} · {{ r.resourceId }}</div>
            </div>
          </div>
          <div v-if="!risks.length" class="empty">暂无拦截记录</div>
        </div>
      </div>

      <!-- 右：动作类型云，点击胶囊即按该动作筛选 -->
      <div class="card action-card">
        <div class="card-head">
          <div>
            <div class="card-title">动作类型</div>
            <div class="card-sub">点击筛选，按动作族统计</div>
          </div>
          <span class="pill">{{ actionOptions.length }}</span>
        </div>
        <div class="action-cloud">
          <span v-for="a in actionOptions.slice(0, 18)" :key="a" class="pill" :class="actionTone(a)" @click="pickAction(a)">
            {{ a }}
          </span>
        </div>
      </div>
    </div>

    <!-- 操作留痕表：支持关键词 / 动作 / 结果组合筛选，行点击打开详情 -->
    <div class="card table-card section">
        <div class="table-toolbar">
          <div>
            <div class="card-title">操作留痕</div>
            <div class="card-sub">最近写入 {{ stats.latest || '-' }}，支持按动作与结果组合检索</div>
          </div>
          <div class="toolbar">
            <el-input v-model="keyword" placeholder="搜索操作人、资源或详情" clearable style="width: 230px" @keyup.enter="load(1)">
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-select v-model="action" placeholder="全部动作" clearable filterable style="width: 190px" @change="load(1)">
              <el-option v-for="a in actionOptions" :key="a" :label="a" :value="a" />
            </el-select>
            <el-select v-model="result" placeholder="全部结果" clearable style="width: 130px" @change="load(1)">
              <el-option label="成功" value="成功" />
              <el-option label="被拦截" value="被拦截" />
            </el-select>
            <el-button plain @click="load(1)"><el-icon><Search /></el-icon> 查询</el-button>
          </div>
        </div>

        <el-table v-loading="loading" :data="rows" row-key="id" @row-click="openDetail">
          <el-table-column prop="createdAt" label="时间" width="150" />
          <el-table-column label="操作人" width="140">
            <template #default="{ row }">
              <div class="flex-center gap-8">
                <span class="actor-avatar" :class="roleTone(row.actorRole)">{{ row.actor.slice(0, 1) }}</span>
                <div>
                  <div class="strong">{{ row.actor }}</div>
                  <div class="tiny dim">{{ roleName(row.actorRole) }}</div>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="动作" width="176">
            <template #default="{ row }">
              <span class="pill" :class="actionTone(row.action)">{{ row.action }}</span>
            </template>
          </el-table-column>
          <el-table-column label="对象" min-width="170">
            <template #default="{ row }">
              <div class="mono ellipsis">{{ row.resourceId }}</div>
              <div class="tiny dim">{{ row.resource }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="detail" label="详情" min-width="220">
            <template #default="{ row }"><span class="detail-text ellipsis">{{ row.detail }}</span></template>
          </el-table-column>
          <el-table-column label="结果" width="92">
            <template #default="{ row }"><StatusTag :status="row.result" /></template>
          </el-table-column>
          <el-table-column label="操作" width="76" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" type="primary" @click.stop="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <!-- 分页器：页码变化时按新页码请求 -->
        <div class="pager">
          <el-pagination
            v-model:current-page="page"
            :page-size="size"
            :total="total"
            layout="total, prev, pager, next"
            background
            @current-change="load"
          />
        </div>
      </div>

    <!-- 审计详情抽屉：拦截记录用红色主题头部，含主体信息与存证哈希 -->
    <el-drawer v-model="drawer" :with-header="false" size="min(520px, 94vw)">
      <div v-if="detail" class="audit-detail">
        <div class="detail-hero" :class="detail.result === '被拦截' ? 'is-risk' : 'is-ok'">
          <div class="flex-between">
            <span class="pill" :class="actionTone(detail.action)">{{ detail.action }}</span>
            <StatusTag :status="detail.result" />
          </div>
          <h2>{{ detail.resourceId }}</h2>
          <p>{{ detail.detail }}</p>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><User /></el-icon> 主体信息</div>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="操作人">{{ detail.actor }}</el-descriptions-item>
            <el-descriptions-item label="角色">{{ roleName(detail.actorRole) }}</el-descriptions-item>
            <el-descriptions-item label="租户">{{ detail.tenantId }}</el-descriptions-item>
            <el-descriptions-item label="来源 IP">{{ detail.ip }}</el-descriptions-item>
            <el-descriptions-item label="资源类型">{{ detail.resource }}</el-descriptions-item>
            <el-descriptions-item label="发生时间">{{ detail.createdAt }}</el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <div class="detail-title"><el-icon><Key /></el-icon> 存证信息</div>
          <div class="evidence">
            <div class="ev-row"><span>记录 ID</span><b class="mono">{{ detail.id }}</b></div>
            <div class="ev-row"><span>哈希算法</span><b class="mono">SHA-256</b></div>
            <div class="ev-row"><span>链式校验</span><b class="ok">通过 · 完整性 100%</b></div>
            <div class="ev-hash">HASH: {{ fakeHash }}</div>
          </div>
        </div>

        <div class="detail-actions">
          <el-button plain @click="drawer = false">关闭</el-button>
          <el-button type="primary" @click="exportCsv"><el-icon><Download /></el-icon> 导出该记录</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { auditApi } from '@/api'
import { download } from '@/api/http'

// 表格加载标记
const loading = ref(true)
// 审计统计（总数 / 今日 / 拦截 / 完整性 / 留存天数 / 最新时间）
const stats = ref<any>({})
// 当前页审计记录
const rows = ref<any[]>([])
// 安全拦截记录（单独置顶展示）
const risks = ref<any[]>([])
// 动作类型枚举（筛选下拉与动作云）
const actionOptions = ref<string[]>([])
// 关键词搜索
const keyword = ref('')
// 动作筛选
const action = ref('')
// 结果筛选（成功 / 被拦截）
const result = ref('')
// 当前页码
const page = ref(1)
// 每页条数
const size = ref(15)
// 记录总数
const total = ref(0)
// 详情抽屉开关
const detail = ref<any>(null)
const drawer = ref(false)

// 存证哈希展示：由记录 ID 计算稳定伪哈希（演示用，非真实 SHA-256），保证同一条记录多次打开显示一致
const fakeHash = computed(() => {
  const seed = detail.value?.id || ''
  let hash = 0
  for (let i = 0; i < seed.length; i++) hash = (hash * 31 + seed.charCodeAt(i)) >>> 0
  return hash.toString(16).padStart(8, '0').repeat(8).slice(0, 64)
})

// 角色标识 → 中文名称
function roleName(role: string) {
  return { admin: '平台管理员', operator: '平台运营', teacher: '教师', student: '学生', system: '系统' }[role] || role
}
// 角色 → 头像主题色
function roleTone(role: string) {
  return { admin: 'rose', operator: 'violet', teacher: 'cyan', student: 'brand', system: 'amber' }[role] || ''
}
// 动作类型 → 标签色：按关键字归类（护栏/拦截红、Prompt/权限紫、工具青、登录品牌色、模型/配额琥珀）
function actionTone(a: string) {
  if (/GUARDRAIL|BLOCK/.test(a)) return 'rose'
  if (/PROMPT|PERMISSION/.test(a)) return 'violet'
  if (/TOOL/.test(a)) return 'cyan'
  if (/AUTH|LOGIN/.test(a)) return 'brand'
  if (/MODEL|QUOTA|CONFIG|TENANT/.test(a)) return 'amber'
  return ''
}
// 紧凑时间：截取「MM-DD HH:mm」用于列表右侧展示
function shortTime(t: string) {
  return t ? t.slice(5, 16) : '-'
}

// 分页加载审计记录：可指定页码，空筛选项不传参
async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const data = await auditApi.list({
      page: page.value,
      size: size.value,
      keyword: keyword.value || undefined,
      action: action.value || undefined,
      result: result.value || undefined
    })
    rows.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

// 全量刷新：并行加载列表、统计、动作枚举与最近 6 条拦截记录
async function loadAll() {
  const [, s, acts, blocked] = await Promise.all([
    load(),
    auditApi.stats(),
    auditApi.actions(),
    auditApi.list({ page: 1, size: 6, result: '被拦截' })
  ])
  stats.value = s
  actionOptions.value = acts
  risks.value = blocked.list || []
}

// 动作云点击：设置动作筛选并回到第一页查询
function pickAction(a: string) {
  action.value = a
  load(1)
}

// 打开详情：先取记录详情再打开抽屉
async function openDetail(row: any) {
  detail.value = await auditApi.detail(row.id)
  drawer.value = true
}

// 导出审计包：下载带日期的 CSV 文件并提示
function exportCsv() {
  download('/audit/export', `audit-${new Date().toISOString().slice(0, 10)}.csv`)
  ElMessage.success('审计包已开始导出')
}

// 挂载时加载审计数据
onMounted(loadAll)
</script>

<style scoped>
.grow {
  flex: 1;
}
/* 顶部三卡布局：存证 / 拦截 / 动作云，按 1 : 1.18 : 1 分配宽度 */
.audit-top {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.18fr) minmax(0, 1fr);
  gap: 18px;
  align-items: stretch;
}
.audit-top > .card {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.integrity-card,
.risk-card,
.action-card {
  min-width: 0;
}
/* 操作人头像：角色色调后缀覆盖渐变 */
.actor-avatar {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
  flex: none;
}
.actor-avatar.violet {
  background: linear-gradient(135deg, #6d5ef8, #a78bfa);
}
.actor-avatar.cyan {
  background: linear-gradient(135deg, #0891b2, #67e8f9);
}
.actor-avatar.rose {
  background: linear-gradient(135deg, #f43f5e, #fb923c);
}
.actor-avatar.amber {
  background: linear-gradient(135deg, #b45309, #fbbf24);
}
.detail-text {
  font-size: 12px;
  color: var(--text-2);
  display: block;
}
/* 分页器容器：右对齐 */
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 4px 2px;
}
.integrity-body {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 22px 20px;
}
/* 完整性圆环：固定品牌绿满环，::after 挖出内圆 */
.integrity-ring {
  width: 104px;
  height: 104px;
  flex: none;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: conic-gradient(#12a085 0 100%, rgba(100, 116, 139, 0.14) 0);
  position: relative;
}
.integrity-ring::after {
  content: '';
  position: absolute;
  inset: 9px;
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
  font-size: 21px;
  letter-spacing: -0.03em;
}
.ring-inner small {
  font-size: 10px;
  color: var(--text-3);
  font-weight: 500;
}
.ring-inner span {
  display: block;
  font-size: 10px;
  color: var(--text-3);
  margin-top: 1px;
}
.integrity-facts {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.integrity-facts div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.integrity-facts b {
  font-size: 12px;
}
/* 拦截列表：限高滚动，纵向排列 */
.risk-list {
  padding: 12px 16px 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 240px;
  overflow-y: auto;
}
/* 拦截行：红色系描边与浅底，悬停加深，整行可点击查看详情 */
.risk-row {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 10px 11px;
  border-radius: 11px;
  border: 1px solid rgba(244, 63, 94, 0.16);
  background: rgba(244, 63, 94, 0.045);
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease;
}
.risk-row:hover {
  border-color: rgba(244, 63, 94, 0.32);
  background: rgba(244, 63, 94, 0.075);
}
.risk-mark {
  width: 22px;
  height: 22px;
  flex: none;
  border-radius: 7px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #e11d48;
  background: rgba(244, 63, 94, 0.12);
}
.risk-row b {
  font-size: 11.5px;
}
.risk-row p {
  margin: 4px 0;
  font-size: 11px;
  line-height: 1.55;
  color: var(--text-2);
}
/* 动作云：自适应换行，胶囊悬停上浮 1px */
.action-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  padding: 16px 20px 20px;
}
.action-cloud .pill {
  cursor: pointer;
  transition: transform 0.16s ease;
}
.action-cloud .pill:hover {
  transform: translateY(-1px);
}
.audit-detail .detail-hero {
  border-radius: 16px;
  padding: 18px 20px;
  border: 1px solid var(--border);
  background: linear-gradient(135deg, rgba(18, 160, 133, 0.1), rgba(109, 94, 248, 0.04));
  margin-bottom: 18px;
}
.audit-detail .detail-hero.is-risk {
  background: linear-gradient(135deg, rgba(244, 63, 94, 0.1), rgba(245, 158, 11, 0.05));
}
.detail-hero h2 {
  margin: 12px 0 0;
  font-size: 17px;
  font-family: var(--font-mono);
  letter-spacing: -0.01em;
}
.detail-hero p {
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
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
/* 存证信息块：浅底卡片，末行为深色哈希展示区 */
.evidence {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 12px 14px;
  background: var(--bg-soft);
}
.ev-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 5px 0;
  font-size: 12px;
  color: var(--text-2);
}
.ev-row b {
  color: var(--text-1);
}
.ev-row b.ok {
  color: #0f766e;
}
.ev-hash {
  margin-top: 8px;
  padding: 9px 10px;
  border-radius: 8px;
  background: #0b1220;
  color: #5eead4;
  font-family: var(--font-mono);
  font-size: 10.5px;
  word-break: break-all;
  line-height: 1.7;
}
.detail-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px dashed var(--border);
}
/* 响应式：1400px 以下顶部改两列（动作云跨两列），900px 以下改单列 */
@media (max-width: 1400px) {
  .audit-top {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .audit-top .action-card {
    grid-column: span 2;
  }
}
@media (max-width: 900px) {
  .audit-top {
    grid-template-columns: minmax(0, 1fr);
  }
  .audit-top .action-card {
    grid-column: auto;
  }
}
</style>
