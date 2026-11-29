<!--
  MCP 工具生态页面（Platform / MCP）
  用途：注册发现 MCP Server 与工具，按角色过滤可见范围，写操作走人工确认（HITL），并提供工具调试台、调用记录与权限矩阵。
  数据来源：toolApi.servers / list / stats / invocations / approvals / permissions 聚合加载；toolApi.toggle 启停工具、toolApi.invoke 调试调用、toolApi.approve 审批、toolApi.setPermission 修改权限。
  主要交互：四类页签切换、工具启停开关、调试弹窗执行调用、写操作审批、权限矩阵按角色开关授权。
-->
<template>
  <div class="page page-wide">
    <!-- 页面头部：刷新与调试入口 -->
    <PageHeader
      eyebrow="Platform / MCP"
      title="MCP 工具生态"
      subtitle="MCP Server 注册发现、工具权限前置过滤、写操作人工确认（HITL）与调用审计。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="openInvoke(null)"><el-icon><VideoPlay /></el-icon> 调试工具</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：Server 数、工具总数、24h 调用、成功率与写操作工具数 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Connection /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.servers ?? servers.length }}</div><div class="ms-label">MCP Server</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><SetUp /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.tools ?? tools.length }}</div><div class="ms-label">工具总数</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Odometer /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ formatNum(stats.invocations24h) }}</div><div class="ms-label">24h 调用</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.successRate ?? '-' }}<small>%</small></div><div class="ms-label">调用成功率</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Lock /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.writeTools ?? 0 }}</div><div class="ms-label">写操作工具</div></div>
      </div>
    </div>

    <!-- 待审批横幅：存在写操作待确认时置顶提醒，点击跳转到调用记录页签 -->
    <div v-if="approvals.length" class="approval-banner section">
      <el-icon><Bell /></el-icon>
      <div class="grow">
        <b>{{ approvals.length }} 个写操作等待人工确认</b>
        <div class="tiny">HITL 机制已生效，确认前不会对业务系统产生副作用。</div>
      </div>
      <el-button size="small" type="warning" @click="tab = 'invocations'">查看审批</el-button>
    </div>

    <div class="card tools-main section">
      <el-tabs v-model="tab">
        <!-- 页签一：工具列表，支持关键词 / 类别 / 所属服务三重过滤 -->
        <el-tab-pane label="工具列表" name="tools">
          <div class="table-toolbar">
            <div class="toolbar">
              <el-input v-model="keyword" placeholder="搜索工具名称或描述" clearable style="width: 250px">
                <template #prefix><el-icon><Search /></el-icon></template>
              </el-input>
              <el-select v-model="category" style="width: 160px" placeholder="全部类别" clearable>
                <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
              </el-select>
              <el-select v-model="serverFilter" style="width: 200px" placeholder="全部服务" clearable>
                <el-option v-for="s in servers" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </div>
            <span class="tiny dim">{{ filteredTools.length }} 个工具 · 当前角色可见范围已过滤</span>
          </div>
          <!-- 工具表格：只读/写操作以图标与标签区分，HITL 标记表示需人工确认 -->
          <el-table :data="filteredTools" row-key="id">
            <el-table-column label="工具" min-width="260">
              <template #default="{ row }">
                <div class="flex-center gap-10">
                  <span class="tool-icon" :class="row.readOnly ? 'read' : 'write'">
                    <el-icon><component :is="row.readOnly ? 'View' : 'EditPen'" /></el-icon>
                  </span>
                  <div class="min0">
                    <div class="strong">{{ row.displayName }}</div>
                    <div class="mono dim ellipsis">{{ row.name }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="category" label="类别" width="100">
              <template #default="{ row }"><span class="pill">{{ row.category }}</span></template>
            </el-table-column>
            <el-table-column prop="serverName" label="所属服务" width="150" />
            <el-table-column label="属性" width="120">
              <template #default="{ row }">
                <span class="pill" :class="row.readOnly ? 'brand' : 'amber'">{{ row.readOnly ? '只读' : '写操作' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="HITL" width="80">
              <template #default="{ row }">
                <el-icon v-if="row.requiresApproval" class="hitl-on"><CircleCheck /></el-icon>
                <span v-else class="dim tiny">—</span>
              </template>
            </el-table-column>
            <el-table-column label="24h 调用" width="110" align="right">
              <template #default="{ row }">{{ formatNum(row.invocations24h) }}</template>
            </el-table-column>
            <el-table-column label="成功率" width="100" align="right">
              <template #default="{ row }">{{ row.successRate }}%</template>
            </el-table-column>
            <el-table-column label="平均时延" width="100" align="right">
              <template #default="{ row }">{{ row.avgLatencyMs }}ms</template>
            </el-table-column>
            <!-- 启停开关：变更后调用 toggleTool，失败会回滚开关状态 -->
            <el-table-column label="启用" width="80" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.enabled" size="small" @change="toggleTool(row)" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="right">
              <template #default="{ row }">
                <el-button text size="small" @click="openInvoke(row)">调试</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 页签二：MCP 服务，卡片形式展示 transport、版本、吞吐与 P95 -->
        <el-tab-pane label="MCP 服务" name="servers">
          <div class="server-grid">
            <div v-for="s in servers" :key="s.id" class="server-card">
              <div class="server-top">
                <span class="server-icon"><el-icon><Connection /></el-icon></span>
                <div class="grow">
                  <b>{{ s.name }}</b>
                  <div class="mono dim">{{ s.id }}</div>
                </div>
                <StatusTag :status="s.status" />
              </div>
              <p class="line-clamp-2">{{ s.description }}</p>
              <div class="server-meta">
                <span class="pill violet">{{ s.transport }}</span>
                <span class="pill">{{ s.version }}</span>
                <span class="pill cyan">{{ s.toolCount }} 工具</span>
              </div>
              <div class="server-nums">
                <div><b>{{ formatNum(s.invocations24h) }}</b><span>24h 调用</span></div>
                <div><b>{{ s.successRate }}%</b><span>成功率</span></div>
                <div><b>{{ s.latencyP95 }}ms</b><span>P95</span></div>
              </div>
              <div class="server-foot">
                <span class="mono tiny ellipsis">{{ s.url }}</span>
                <span class="tiny dim">{{ s.owner }} · {{ s.updatedAt }}</span>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 页签三：调用记录，顶部为待确认审批列表，下方为历史调用明细 -->
        <el-tab-pane label="调用记录" name="invocations">
          <div v-if="approvals.length" class="approval-list">
            <div v-for="a in approvals" :key="a.id" class="approval-row">
              <span class="pill amber">待确认</span>
              <div class="grow">
                <b class="mono">{{ a.toolName }}</b>
                <div class="tiny dim">{{ a.actor }} · {{ a.createdAt }} · 审批号 {{ a.id }}</div>
              </div>
              <el-button size="small" @click="decide(a, false)">驳回</el-button>
              <el-button size="small" type="primary" @click="decide(a, true)">批准执行</el-button>
            </div>
          </div>
          <div class="table-toolbar">
            <span class="strong">最近调用</span>
            <span class="tiny dim">共 {{ invocations.length }} 条</span>
          </div>
          <el-table :data="invocations" row-key="id">
            <el-table-column prop="toolName" label="工具" min-width="220">
              <template #default="{ row }"><span class="mono">{{ row.toolName }}</span></template>
            </el-table-column>
            <el-table-column prop="actor" label="调用者" width="100" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }"><StatusTag :status="row.status" /></template>
            </el-table-column>
            <el-table-column prop="durationMs" label="耗时" width="90" align="right">
              <template #default="{ row }">{{ row.durationMs }}ms</template>
            </el-table-column>
            <el-table-column prop="summary" label="结果摘要" min-width="280" show-overflow-tooltip />
            <el-table-column prop="source" label="来源" width="120" />
            <el-table-column prop="createdAt" label="时间" width="170" />
          </el-table>
        </el-tab-pane>

        <!-- 页签四：权限矩阵，行=工具、列=角色，开关即时提交并写审计 -->
        <el-tab-pane label="权限矩阵" name="permissions">
          <div class="table-toolbar">
            <div>
              <span class="strong">工具权限矩阵</span>
              <div class="tiny dim mt-8">读写分离：只读工具可自动执行；写/删除工具需显式授权与人工确认。</div>
            </div>
            <el-button plain size="small" @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
          </div>
          <el-table :data="permissionRows" row-key="name" max-height="560">
            <el-table-column label="工具" min-width="240" fixed>
              <template #default="{ row }">
                <div class="strong">{{ row.displayName }}</div>
                <div class="mono dim">{{ row.name }}</div>
              </template>
            </el-table-column>
            <el-table-column v-for="role in permissionRoles" :key="role.role" :label="role.roleName" align="center" width="140">
              <template #default="{ row }">
                <el-switch
                  :model-value="row.allowed[role.role]"
                  size="small"
                  @change="(val: boolean) => changePermission(role.role, row, val)"
                />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 工具调试台弹窗：按工具的 inputSchema 生成默认参数，执行后展示成功/失败或待审批结果 -->
    <el-dialog v-model="invokeVisible" title="工具调试台" width="min(640px, 96vw)">
      <div v-if="activeTool" class="invoke-head">
        <div>
          <b>{{ activeTool.displayName }}</b>
          <div class="mono dim">{{ activeTool.name }}</div>
        </div>
        <div class="chip-list">
          <span class="pill" :class="activeTool.readOnly ? 'brand' : 'amber'">{{ activeTool.readOnly ? '只读' : '写操作' }}</span>
          <span v-if="activeTool.requiresApproval" class="pill rose">需人工确认</span>
        </div>
      </div>
      <p class="tiny dim invoke-desc">{{ activeTool?.description }}</p>
      <div class="tiny dim mb-12">参数（JSON）</div>
      <el-input v-model="argsText" type="textarea" :rows="7" class="mono-input" />
      <div v-if="invokeResult" class="invoke-result" :class="invokeResult.success ? 'ok' : 'fail'">
        <div class="flex-between">
          <b>{{ invokeResult.pendingApproval ? '已提交人工确认' : invokeResult.success ? '调用成功' : '调用失败' }}</b>
          <span class="tiny dim">{{ invokeResult.durationMs }}ms</span>
        </div>
        <p>{{ invokeResult.summary }}</p>
        <pre v-if="invokeResult.data" class="code-block">{{ pretty(invokeResult.data) }}</pre>
      </div>
      <template #footer>
        <el-button @click="invokeVisible = false">关闭</el-button>
        <el-button type="primary" :loading="invoking" @click="doInvoke"><el-icon><VideoPlay /></el-icon> 执行调用</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { toolApi } from '@/api'

// 聚合加载标记（一次并发拉取多份数据）
const loading = ref(true)
// MCP Server 列表
const servers = ref<any[]>([])
// 工具列表（表格与筛选的数据源）
const tools = ref<any[]>([])
// 顶部 KPI 统计（Server / 工具数 / 调用量 / 成功率 / 写操作数）
const stats = ref<any>({})
// 历史调用记录
const invocations = ref<any[]>([])
// 待人工确认的写操作审批列表
const approvals = ref<any[]>([])
// 权限矩阵原始数据：roles 为角色及其工具授权，tools 为工具清单
const permissions = ref<any>({ roles: [], tools: [] })
// 当前页签：tools / servers / invocations / permissions
const tab = ref('tools')
// 工具搜索关键词
const keyword = ref('')
// 类别筛选
const category = ref('')
// 所属服务筛选（按 serverId）
const serverFilter = ref('')
// 调试弹窗开关
const invokeVisible = ref(false)
// 调用执行中标记
const invoking = ref(false)
// 当前调试的工具对象
const activeTool = ref<any>(null)
// 调试参数 JSON 文本（可编辑）
const argsText = ref('{}')
// 调用结果（success / pendingApproval / summary / data / durationMs）
const invokeResult = ref<any>(null)

// 类别选项：从工具列表去重得出
const categories = computed(() => [...new Set(tools.value.map((t) => t.category))])
// 工具筛选：关键词命中名称或描述 + 类别 + 所属服务
const filteredTools = computed(() =>
  tools.value.filter((t) => {
    const kw = keyword.value.trim().toLowerCase()
    const hitKw = !kw || `${t.displayName} ${t.name} ${t.description}`.toLowerCase().includes(kw)
    return hitKw && (!category.value || t.category === category.value) && (!serverFilter.value || t.serverId === serverFilter.value)
  })
)
// 权限矩阵的角色列定义
const permissionRoles = computed(() => permissions.value.roles || [])
// 权限矩阵行数据：把「按角色组织的授权」转置为「按工具组织的 allowed 映射」，便于表格逐列渲染
const permissionRows = computed(() => {
  const roles = permissions.value.roles || []
  return (permissions.value.tools || []).map((t: any) => {
    const allowed: Record<string, boolean> = {}
    roles.forEach((r: any) => {
      allowed[r.role] = Boolean(r.tools.find((x: any) => x.name === t.name)?.allowed)
    })
    return { ...t, allowed }
  })
})

// 数字格式化：超过 1 万折算「x.xw」
function formatNum(n: number | undefined) {
  if (!n) return '0'
  return n >= 10000 ? `${(n / 10000).toFixed(1)}w` : n.toLocaleString('zh-CN')
}

// 将任意数据格式化为带缩进的 JSON 字符串，序列化失败时退化为 String()
function pretty(data: any) {
  try {
    return JSON.stringify(data, null, 2)
  } catch {
    return String(data)
  }
}

// 并发加载工具页全部数据：Server、工具、统计、调用记录、审批与权限矩阵
async function loadAll() {
  loading.value = true
  try {
    const [s, t, st, inv, ap, perm] = await Promise.all([
      toolApi.servers(),
      toolApi.list(),
      toolApi.stats(),
      toolApi.invocations(),
      toolApi.approvals(),
      toolApi.permissions()
    ])
    servers.value = s
    tools.value = t
    stats.value = st
    invocations.value = inv
    approvals.value = ap
    permissions.value = perm
  } finally {
    loading.value = false
  }
}

// 启停工具：先提交再提示；失败时把开关状态回滚到原值，避免 UI 与后端不一致
async function toggleTool(row: any) {
  try {
    await toolApi.toggle(row.id, row.enabled)
    ElMessage.success(`${row.displayName} 已${row.enabled ? '启用' : '停用'}`)
  } catch {
    row.enabled = !row.enabled
  }
}

// 依据工具的 inputSchema 生成默认调试参数：integer→5、array→['KB-01']、boolean→true，其余给示例字符串
function defaultArgs(tool: any) {
  if (!tool?.inputSchema) return '{}'
  try {
    const schema = JSON.parse(tool.inputSchema)
    const args: Record<string, any> = {}
    Object.entries(schema.properties || {}).forEach(([key, val]: any) => {
      args[key] = val.type === 'integer' ? 5 : val.type === 'array' ? ['KB-01'] : val.type === 'boolean' ? true : 'DCS-301'
    })
    return JSON.stringify(args, null, 2)
  } catch {
    return '{}'
  }
}

// 打开调试弹窗：未指定工具则取列表第一个；无可用工具时提示并中止
function openInvoke(row: any) {
  activeTool.value = row || tools.value[0] || null
  if (!activeTool.value) {
    ElMessage.warning('暂无可调试工具')
    return
  }
  argsText.value = defaultArgs(activeTool.value)
  invokeResult.value = null
  invokeVisible.value = true
}

// 执行调用：先校验参数 JSON 合法性 → 调用接口 → 按「待审批 / 成功 / 失败」三种结果分别提示
async function doInvoke() {
  let args: any
  try {
    args = JSON.parse(argsText.value || '{}')
  } catch {
    ElMessage.error('参数不是合法的 JSON')
    return
  }
  invoking.value = true
  try {
    invokeResult.value = await toolApi.invoke(activeTool.value.name, args)
    if (invokeResult.value.pendingApproval) {
      ElMessage.warning('写操作已提交人工确认')
      await loadAll()
    } else if (invokeResult.value.success) {
      ElMessage.success('调用成功')
    } else {
      ElMessage.error(invokeResult.value.summary || '调用失败')
    }
  } finally {
    invoking.value = false
  }
}

// 审批写操作：二次确认后提交批准/驳回，成功即刷新全部数据
async function decide(row: any, approved: boolean) {
  await ElMessageBox.confirm(`确认${approved ? '批准执行' : '驳回'} ${row.toolName}？`, '审批确认', {
    confirmButtonText: approved ? '批准执行' : '确认驳回',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await toolApi.approve(row.id, approved)
  ElMessage.success(approved ? '已批准并执行' : '已驳回')
  await loadAll()
}

// 修改角色对某工具的权限：成功后本地同步 allowed，失败保持原值（不额外提示）
async function changePermission(role: string, row: any, allowed: boolean) {
  try {
    await toolApi.setPermission({ role, toolName: row.name, allowed })
    row.allowed[role] = allowed
    ElMessage.success('权限已更新并记录审计')
  } catch {
    // 失败保持原值
  }
}

// 挂载时聚合加载数据
onMounted(loadAll)
</script>

<style scoped>
/* 待审批横幅：琥珀色提示条，深色模式单独适配 */
.approval-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--amber-100);
  border: 1px solid #fde68a;
  color: #92400e;
}
html.dark .approval-banner {
  background: rgba(245, 158, 11, 0.1);
  border-color: rgba(245, 158, 11, 0.28);
  color: #fcd34d;
}
.approval-banner .el-icon {
  font-size: 20px;
}
.grow {
  flex: 1;
}
.min0 {
  min-width: 0;
}
/* 主卡片：为页签内容留出内边距 */
.tools-main {
  padding: 8px 20px 18px;
}
/* 工具图标：只读用品牌色底，写操作用琥珀色底 */
.tool-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  font-size: 16px;
}
.tool-icon.read {
  background: var(--brand-50);
  color: var(--brand-600);
}
.tool-icon.write {
  background: var(--amber-100);
  color: #b45309;
}
.hitl-on {
  color: var(--amber-500);
}
/* MCP 服务卡片网格：自适应列数，最小列宽 330px */
.server-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
  gap: 16px;
  padding-top: 6px;
}
/* 服务卡片：悬停上浮 2px 并增强阴影（含 transform 过渡） */
.server-card {
  padding: 18px;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: var(--bg-card);
  transition: box-shadow 0.22s ease, transform 0.22s ease;
}
.server-card:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}
.server-top {
  display: flex;
  align-items: center;
  gap: 11px;
}
.server-icon {
  width: 40px;
  height: 40px;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  color: #fff;
  background: linear-gradient(135deg, #3b2fa8, #6d5ef8);
  box-shadow: 0 8px 18px rgba(109, 94, 248, 0.24);
}
.server-top b {
  font-size: 14px;
}
.server-top .mono {
  font-size: 11px;
}
.server-card p {
  margin: 12px 0;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--text-2);
  min-height: 42px;
}
.server-meta {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.server-nums {
  display: flex;
  gap: 18px;
  margin: 14px 0 10px;
  padding: 10px 0;
  border-top: 1px dashed var(--border);
  border-bottom: 1px dashed var(--border);
}
.server-nums div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.server-nums b {
  font-size: 14px;
}
.server-nums span {
  font-size: 11px;
  color: var(--text-3);
}
.server-foot {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.server-foot .mono {
  font-size: 11px;
}
/* 审批列表：待确认行纵向堆叠 */
.approval-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 18px;
}
.approval-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--amber-100);
  border: 1px solid #fde68a;
}
/* 调试头部：工具信息与属性标签左右分布 */
.invoke-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  border-radius: 12px;
}
.invoke-desc {
  margin: 10px 0 14px;
  line-height: 1.65;
}
.mono-input :deep(textarea) {
  font-family: var(--font-mono);
  font-size: 12.5px;
}
/* 调用结果区：默认中性色，.ok / .fail 分别覆盖绿、红边框与底色 */
.invoke-result {
  margin-top: 14px;
  padding: 14px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.invoke-result.ok {
  border-color: rgba(18, 160, 133, 0.3);
  background: rgba(18, 160, 133, 0.05);
}
.invoke-result.fail {
  border-color: rgba(244, 63, 94, 0.3);
  background: rgba(244, 63, 94, 0.05);
}
.invoke-result p {
  margin: 8px 0;
  font-size: 12.5px;
  color: var(--text-2);
}
</style>
