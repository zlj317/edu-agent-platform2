<!--
  Agent 管理页面（Platform / Agents）
  用途：统一展示并编排平台内的 Agent Profile，支持卡片 / 表格双视图、按场景与状态筛选、抽屉查看运行配置，以及新建 / 编辑 / 发布版本。
  数据来源：agentApi.list()、agentApi.stats() 获取列表与统计；agentApi.detail(id) 获取抽屉详情；agentApi.create / update / publish 提交变更；promptApi.options() 与 systemApi.models() 为表单提供下拉选项。
  主要交互：顶部刷新与新建、关键词 / 场景 / 状态筛选、视图切换、点击卡片或表格行打开详情抽屉、抽屉内修改配置与发布。
-->
<template>
  <div class="page">
    <!-- 页面头部：标题说明 + 刷新 / 新建 Agent 操作 -->
    <PageHeader
      eyebrow="Platform / Agents"
      title="Agent 管理"
      subtitle="统一编排模型、Prompt、知识库与 MCP 工具，按场景配置可发布的 Agent Profile。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="openCreate"><el-icon><Plus /></el-icon> 新建 Agent</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：Agent 总数、已发布、灰度中、今日会话与平均满意度 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><MagicStick /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.total ?? agents.length }}</div><div class="ms-label">Agent 总数</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.published ?? 0 }}</div><div class="ms-label">已发布</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><Opportunity /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.gray ?? 0 }}</div><div class="ms-label">灰度中</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><ChatDotRound /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ formatNum(stats.sessionsToday) }}<small>次</small></div><div class="ms-label">今日会话</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Star /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ stats.satisfaction ?? '-' }}<small>%</small></div><div class="ms-label">平均满意度</div></div>
      </div>
    </div>

    <!-- 筛选工具条：关键词 / 场景 / 状态过滤，并在右侧切换卡片或表格视图 -->
    <div class="card toolbar-card section">
      <div class="toolbar">
        <!-- 关键词模糊匹配名称、编码与负责人（逻辑见 filtered 计算属性） -->
        <el-input v-model="keyword" placeholder="搜索名称、编码或负责人" clearable style="width: 260px">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="scene" placeholder="全部场景" clearable style="width: 150px">
          <el-option v-for="s in scenes" :key="s" :label="s" :value="s" />
        </el-select>
        <el-select v-model="status" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="已发布" value="已发布" />
          <el-option label="灰度中" value="灰度中" />
          <el-option label="草稿" value="草稿" />
        </el-select>
        <span class="dim tiny">共 {{ filtered.length }} 个 Agent</span>
      </div>
      <!-- 视图模式切换：card 卡片视图 / table 表格视图 -->
      <el-radio-group v-model="viewMode" size="small">
        <el-radio-button value="card"><el-icon><Grid /></el-icon></el-radio-button>
        <el-radio-button value="table"><el-icon><List /></el-icon></el-radio-button>
      </el-radio-group>
    </div>

    <!-- 加载态：渲染 6 个骨架屏占位卡片，保持网格高度稳定避免抖动 -->
    <div v-if="loading" class="agent-grid section">
      <div v-for="i in 6" :key="i" class="card skeleton" style="height: 258px" />
    </div>

    <!-- 卡片视图：遍历 filtered，点击整张卡片打开详情抽屉 -->
    <div v-else-if="viewMode === 'card'" class="agent-grid section">
      <div v-for="a in filtered" :key="a.id" class="card agent-card" @click="openDetail(a)">
        <div class="agent-top">
          <div class="agent-avatar" :class="tone(a.scene)">
            <el-icon><component :is="sceneIcon(a.scene)" /></el-icon>
          </div>
          <div class="agent-title">
            <b>{{ a.name }}</b>
            <span class="mono dim">{{ a.code }}</span>
          </div>
          <StatusTag :status="a.status" />
        </div>
        <p class="agent-desc line-clamp-2">{{ a.description }}</p>
        <!-- 标签列表与核心运行指标：今日会话 / 满意度 / 引用覆盖 / 平均时延 -->
        <div class="chip-list">
          <span v-for="t in a.tags" :key="t" class="pill">{{ t }}</span>
        </div>
        <div class="agent-metrics">
          <div><b>{{ formatNum(a.todaySessions) }}</b><span>今日会话</span></div>
          <div><b>{{ a.satisfaction }}%</b><span>满意度</span></div>
          <div><b>{{ a.citationCoverage }}%</b><span>引用覆盖</span></div>
          <div><b>{{ a.avgLatencyMs }}ms</b><span>平均时延</span></div>
        </div>
        <div class="agent-foot">
          <span class="mono ellipsis">{{ a.modelName }}</span>
          <span class="dim">·</span>
          <span class="dim tiny">{{ a.toolCount }} 工具 / {{ a.kbIds?.length || 0 }} 知识库</span>
          <span class="grow" />
          <span class="tiny dim">{{ a.version }}</span>
        </div>
      </div>
    </div>

    <!-- 表格视图：行数据同样来自 filtered，点击整行打开详情抽屉 -->
    <div v-else class="card table-card section">
      <el-table :data="filtered" row-key="id" @row-click="openDetail">
        <el-table-column label="Agent" min-width="210">
          <template #default="{ row }">
            <div class="flex-center gap-10">
              <span class="agent-avatar small" :class="tone(row.scene)">
                <el-icon><component :is="sceneIcon(row.scene)" /></el-icon>
              </span>
              <div>
                <div class="strong">{{ row.name }}</div>
                <div class="mono dim">{{ row.code }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="scene" label="场景" width="110" />
        <el-table-column label="模型" min-width="170">
          <template #default="{ row }"><span class="mono tiny">{{ row.modelId }}</span></template>
        </el-table-column>
        <el-table-column label="Prompt" width="100">
          <template #default="{ row }"><span class="pill">{{ row.promptId }}</span></template>
        </el-table-column>
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column label="今日会话" width="110" align="right">
          <template #default="{ row }">{{ formatNum(row.todaySessions) }}</template>
        </el-table-column>
        <el-table-column label="满意度" width="100" align="right">
          <template #default="{ row }">{{ row.satisfaction }}%</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="owner" label="负责人" width="90" />
      </el-table>
    </div>

    <!-- 详情抽屉：先置空 detail 并打开抽屉，再异步拉取详情，加载完成前内容区为空 -->
    <el-drawer v-model="drawer" :with-header="false" size="min(620px, 96vw)">
      <div v-if="detail" class="detail">
        <!-- 头部横幅：按场景取色调，展示名称、编码、版本、负责人与标签 -->
        <div class="detail-hero" :class="tone(detail.scene)">
          <div class="flex-between">
            <div class="detail-avatar"><el-icon><component :is="sceneIcon(detail.scene)" /></el-icon></div>
            <StatusTag :status="detail.status" />
          </div>
          <h2>{{ detail.name }}</h2>
          <div class="mono detail-code">{{ detail.code }} · {{ detail.version }} · {{ detail.owner }}</div>
          <p>{{ detail.description }}</p>
          <div class="chip-list mt-12">
            <span v-for="t in detail.tags" :key="t" class="pill hero-pill">{{ t }}</span>
          </div>
        </div>

        <!-- 详情 KPI 四宫格：与列表卡片指标保持一致，便于横向对比 -->
        <div class="detail-metrics">
          <div><b>{{ formatNum(detail.todaySessions) }}</b><span>今日会话</span></div>
          <div><b>{{ detail.satisfaction }}%</b><span>满意度</span></div>
          <div><b>{{ detail.citationCoverage }}%</b><span>引用覆盖</span></div>
          <div><b>{{ detail.avgLatencyMs }}ms</b><span>平均时延</span></div>
        </div>

        <div class="detail-section">
          <!-- 运行配置：模型供应商、Prompt、温度与最大步数等推理参数 -->
          <div class="detail-title"><el-icon><Setting /></el-icon> 运行配置</div>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="主模型">{{ detail.modelName }}</el-descriptions-item>
            <el-descriptions-item label="供应商">{{ detail.vendor }} · {{ detail.deployment }}</el-descriptions-item>
            <el-descriptions-item label="Prompt">{{ detail.promptName }}</el-descriptions-item>
            <el-descriptions-item label="温度">{{ detail.temperature }}</el-descriptions-item>
            <el-descriptions-item label="最大步数">{{ detail.maxSteps }} 步</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ detail.updatedAt }}</el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <!-- 已绑定知识库：无绑定时展示「未绑定知识库」占位提示 -->
          <div class="detail-title"><el-icon><Collection /></el-icon> 知识库</div>
          <div class="chip-list">
            <span v-for="name in detail.kbNames" :key="name" class="pill brand">{{ name }}</span>
            <span v-if="!detail.kbNames?.length" class="dim tiny">未绑定知识库</span>
          </div>
        </div>

        <div class="detail-section">
          <!-- 已授权工具：圆点颜色区分只读（brand）与写操作（amber），右侧展示平均时延 -->
          <div class="detail-title"><el-icon><Connection /></el-icon> 已授权工具</div>
          <div class="tool-list">
            <div v-for="t in detail.tools" :key="t.id" class="tool-row">
              <span class="tool-dot" :class="t.readOnly ? 'read' : 'write'" />
              <div class="grow">
                <b>{{ t.displayName }}</b>
                <div class="mono dim">{{ t.name }}</div>
              </div>
              <span class="pill" :class="t.readOnly ? 'brand' : 'amber'">{{ t.readOnly ? '只读' : '写操作' }}</span>
              <span class="tiny dim">{{ t.avgLatencyMs }}ms</span>
            </div>
          </div>
        </div>

        <div class="detail-section">
          <!-- 护栏策略：安全合规相关的运行时约束标签 -->
          <div class="detail-title"><el-icon><Lock /></el-icon> 护栏策略</div>
          <div class="chip-list">
            <span v-for="g in detail.guardrails || []" :key="g" class="pill violet">{{ g }}</span>
          </div>
        </div>

        <!-- 底部操作：修改配置打开表单弹窗；发布新版本会先弹出二次确认 -->
        <div class="detail-actions">
          <el-button plain @click="openEdit(detail)"><el-icon><Edit /></el-icon> 修改配置</el-button>
          <el-button type="primary" @click="publish(detail)"><el-icon><Promotion /></el-icon> 发布新版本</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 新建 / 编辑弹窗：form.id 为空表示新建，否则为修改已有 Agent -->
    <el-dialog v-model="editVisible" :title="form.id ? '修改 Agent 配置' : '新建 Agent'" width="min(560px, 94vw)">
      <el-form label-width="92px" label-position="right">
        <el-form-item label="名称"><el-input v-model="form.name" placeholder="例如：实验报告审阅官" /></el-form-item>
        <el-form-item label="场景">
          <el-select v-model="form.scene" style="width: 100%">
            <el-option v-for="s in sceneOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="主模型">
          <el-select v-model="form.modelId" style="width: 100%">
            <el-option v-for="m in models" :key="m.id" :label="m.name" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="Prompt">
          <el-select v-model="form.promptId" style="width: 100%">
            <el-option v-for="p in promptOptions" :key="p.id" :label="`${p.name} · ${p.currentVersion}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="温度">
          <el-slider v-model="form.temperature" :min="0" :max="1" :step="0.1" show-input />
        </el-form-item>
        <el-form-item label="最大步数">
          <el-input-number v-model="form.maxSteps" :min="2" :max="16" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { agentApi, promptApi, systemApi } from '@/api'

// 列表加载中标记：控制骨架屏展示
const loading = ref(true)
// 表单保存中标记：控制弹窗保存按钮 loading，避免重复提交
const saving = ref(false)
// Agent 列表原始数据（接口返回），由 filtered 做前端筛选
const agents = ref<any[]>([])
// 顶部 KPI 统计数据（总数 / 已发布 / 灰度 / 今日会话 / 满意度）
const stats = ref<any>({})
// 搜索关键词，匹配名称、编码与负责人
const keyword = ref('')
// 场景筛选值，空字符串表示全部场景
const scene = ref('')
// 状态筛选值（已发布 / 灰度中 / 草稿），空字符串表示全部状态
const status = ref('')
// 视图模式：card 卡片视图 / table 表格视图，默认卡片
const viewMode = ref<'card' | 'table'>('card')
// 详情抽屉开关，配合 detail 使用
const drawer = ref(false)
// 当前抽屉中的 Agent 详情对象，打开时先置空再异步赋值
const detail = ref<any>(null)
// 新建 / 编辑弹窗开关
const editVisible = ref(false)
// 可选模型列表，供表单「主模型」下拉使用
const models = ref<any[]>([])
// 可选 Prompt 列表，供表单「Prompt」下拉使用
const promptOptions = ref<any[]>([])

// 新建 / 编辑表单模型：id 为空表示新建；其余字段为 Agent 可编辑配置
const form = reactive<any>({
  id: '',
  name: '',
  scene: '教学答疑',
  description: '',
  modelId: 'qwen2.5-72b-instruct',
  promptId: 'P-01',
  temperature: 0.3,
  maxSteps: 6
})

// 场景下拉选项：从已加载的 Agent 列表中动态去重得出
const scenes = computed(() => [...new Set(agents.value.map((a) => a.scene))])
// 场景枚举：用于新建表单的可选值（不依赖现有数据）
const sceneOptions = ['教学答疑', '仿真实训', '出题评分', '教务管理', '安全合规', '护理实训']
// 筛选结果：关键词命中（名称/编码/负责人）+ 场景 + 状态三重条件同时满足
const filtered = computed(() =>
  agents.value.filter((a) => {
    const kw = keyword.value.trim().toLowerCase()
    const hitKw = !kw || [a.name, a.code, a.owner].join(' ').toLowerCase().includes(kw)
    return hitKw && (!scene.value || a.scene === scene.value) && (!status.value || a.status === status.value)
  })
)

// 数字格式化：空值返回 '0'，超过 1 万折算为「x.xw」，否则按中文千分位显示
function formatNum(n: number | undefined) {
  if (!n) return '0'
  return n >= 10000 ? `${(n / 10000).toFixed(1)}w` : n.toLocaleString('zh-CN')
}

// 场景 → 主题色映射，供头像、详情横幅等按场景着色
function tone(s: string) {
  const map: Record<string, string> = {
    教学答疑: 'brand',
    仿真实训: 'violet',
    出题评分: 'amber',
    教务管理: 'cyan',
    安全合规: 'rose',
    护理实训: 'rose'
  }
  return map[s] || 'brand'
}

// 场景 → 图标组件名映射，<component :is> 动态渲染
function sceneIcon(s: string) {
  const map: Record<string, string> = {
    教学答疑: 'ChatDotRound',
    仿真实训: 'Cpu',
    出题评分: 'EditPen',
    教务管理: 'DataAnalysis',
    安全合规: 'Lock',
    护理实训: 'FirstAidKit'
  }
  return map[s] || 'MagicStick'
}

// 加载列表与统计数据：并发请求，finally 统一结束 loading
async function loadAll() {
  loading.value = true
  try {
    const [list, s] = await Promise.all([agentApi.list(), agentApi.stats()])
    agents.value = list
    stats.value = s
  } finally {
    loading.value = false
  }
}

// 打开详情抽屉：先清空旧详情避免闪烁，再按 row.id 拉取完整详情
async function openDetail(row: any) {
  drawer.value = true
  detail.value = null
  detail.value = await agentApi.detail(row.id)
}

// 打开新建弹窗：把表单重置为默认值并清空 id（id 为空即新建）
function openCreate() {
  Object.assign(form, {
    id: '',
    name: '',
    scene: '教学答疑',
    description: '',
    modelId: 'qwen2.5-72b-instruct',
    promptId: 'P-01',
    temperature: 0.3,
    maxSteps: 6
  })
  editVisible.value = true
}

// 打开编辑弹窗：将当前行数据回填到表单（含 id，保存时走更新分支）
function openEdit(row: any) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    scene: row.scene,
    description: row.description,
    modelId: row.modelId,
    promptId: row.promptId,
    temperature: row.temperature,
    maxSteps: row.maxSteps
  })
  editVisible.value = true
}

// 保存表单：名称必填校验 → 有 id 走更新、无 id 走创建 → 刷新列表；
// 若抽屉正打开且编辑的是同一 Agent，则同步刷新抽屉详情
async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写 Agent 名称')
    return
  }
  saving.value = true
  try {
    const body = { ...form }
    if (form.id) await agentApi.update(form.id, body)
    else await agentApi.create(body)
    ElMessage.success(form.id ? '配置已更新' : 'Agent 已创建（草稿）')
    editVisible.value = false
    await loadAll()
    if (drawer.value && form.id) detail.value = await agentApi.detail(form.id)
  } finally {
    saving.value = false
  }
}

// 发布新版本：二次确认后调用发布接口，刷新列表与抽屉详情
async function publish(row: any) {
  await ElMessageBox.confirm(`确认发布 ${row.name} ${row.version}？发布后立即对目标租户生效。`, '发布确认', {
    confirmButtonText: '确认发布',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await agentApi.publish(row.id)
  ElMessage.success('已发布，变更已写入审计日志')
  await loadAll()
  if (detail.value?.id === row.id) detail.value = await agentApi.detail(row.id)
}

// 挂载：先加载列表与统计，再并发拉取模型与 Prompt 选项供弹窗使用
onMounted(async () => {
  await loadAll()
  const [m, p] = await Promise.all([systemApi.models(), promptApi.options()])
  models.value = m
  promptOptions.value = p
})
</script>

<style scoped>
/* 筛选工具条：两端对齐、可换行，窄屏时自动堆叠 */
.toolbar-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 18px;
  flex-wrap: wrap;
}
/* Agent 卡片网格：自适应列数，最小列宽 345px */
.agent-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(345px, 1fr));
  gap: 18px;
}
/* Agent 卡片：整卡可点击，顶部用渐变高亮条区分层级 */
.agent-card {
  padding: 20px 20px 16px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
}
/* 顶部 3px 渐变装饰条，悬停态下作为视觉锚点 */
.agent-card::before {
  content: '';
  position: absolute;
  inset: 0 0 auto;
  height: 3px;
  background: linear-gradient(90deg, var(--brand-400), var(--brand-600), transparent);
  opacity: 0.85;
}
.agent-top {
  display: flex;
  align-items: center;
  gap: 12px;
}
/* 场景头像：默认 brand 渐变，后缀 .violet / .amber / .cyan / .rose 覆盖配色 */
.agent-avatar {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex: none;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
  box-shadow: 0 8px 18px rgba(14, 124, 102, 0.26);
}
.agent-avatar.violet {
  background: linear-gradient(135deg, #5b4be0, #9b8cff);
  box-shadow: 0 8px 18px rgba(109, 94, 248, 0.26);
}
.agent-avatar.amber {
  background: linear-gradient(135deg, #b45309, #fbbf24);
  box-shadow: 0 8px 18px rgba(245, 158, 11, 0.26);
}
.agent-avatar.cyan {
  background: linear-gradient(135deg, #0e7490, #22d3ee);
  box-shadow: 0 8px 18px rgba(8, 145, 178, 0.26);
}
.agent-avatar.rose {
  background: linear-gradient(135deg, #be123c, #fb7185);
  box-shadow: 0 8px 18px rgba(244, 63, 94, 0.26);
}
.agent-avatar.small {
  width: 34px;
  height: 34px;
  font-size: 16px;
  border-radius: 10px;
}
.agent-title {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}
.agent-title b {
  font-size: 15px;
  letter-spacing: -0.01em;
}
.agent-title .mono {
  font-size: 11px;
}
.agent-desc {
  margin: 14px 0 12px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
  min-height: 42px;
}
/* 卡片核心指标区：四列等宽，上下虚线分隔 */
.agent-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  margin-top: 14px;
  padding: 12px 0;
  border-top: 1px dashed var(--border);
  border-bottom: 1px dashed var(--border);
}
.agent-metrics div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.agent-metrics b {
  font-size: 15px;
  letter-spacing: -0.01em;
}
.agent-metrics span {
  font-size: 11px;
  color: var(--text-3);
}
.agent-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  font-size: 12px;
}
.grow {
  flex: 1;
}
/* 详情横幅：场景主题渐变背景，文字统一为浅色 */
.detail-hero {
  border-radius: 18px;
  padding: 22px;
  color: #f8fafc;
  background: linear-gradient(135deg, #0b6152, #12a085 60%, #34d3a3);
  box-shadow: 0 18px 40px rgba(14, 124, 102, 0.24);
}
.detail-hero.violet {
  background: linear-gradient(135deg, #3b2fa8, #6d5ef8 60%, #a99cff);
  box-shadow: 0 18px 40px rgba(109, 94, 248, 0.25);
}
.detail-hero.amber {
  background: linear-gradient(135deg, #92400e, #d97706 60%, #fbbf24);
  box-shadow: 0 18px 40px rgba(245, 158, 11, 0.24);
}
.detail-hero.cyan {
  background: linear-gradient(135deg, #155e75, #0891b2 60%, #22d3ee);
  box-shadow: 0 18px 40px rgba(8, 145, 178, 0.24);
}
.detail-hero.rose {
  background: linear-gradient(135deg, #881337, #e11d48 60%, #fb7185);
  box-shadow: 0 18px 40px rgba(244, 63, 94, 0.24);
}
.detail-avatar {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  background: rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(6px);
}
.detail-hero h2 {
  margin: 14px 0 4px;
  font-size: 22px;
  letter-spacing: -0.02em;
}
.detail-code {
  font-size: 11px;
  opacity: 0.78;
}
.detail-hero p {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  opacity: 0.92;
}
.hero-pill {
  background: rgba(255, 255, 255, 0.16);
  border-color: rgba(255, 255, 255, 0.22);
  color: #fff;
}
/* 详情 KPI 四宫格：柔和底色小卡片 */
.detail-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin: 16px 0;
}
.detail-metrics div {
  padding: 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.detail-metrics b {
  font-size: 17px;
}
.detail-metrics span {
  font-size: 11.5px;
  color: var(--text-3);
}
.detail-section {
  margin-top: 20px;
}
.detail-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 650;
  margin-bottom: 10px;
  color: var(--text-1);
}
/* 已授权工具列表：纵向排列的行式卡片 */
.tool-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.tool-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-soft);
}
.tool-row b {
  font-size: 13px;
}
.tool-row .mono {
  font-size: 11px;
}
.tool-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: none;
}
.tool-dot.read {
  background: var(--brand-400);
}
.tool-dot.write {
  background: var(--amber-500);
}
/* 抽屉底部操作区：两按钮等分宽度 */
.detail-actions {
  display: flex;
  gap: 10px;
  margin-top: 26px;
  padding-top: 18px;
  border-top: 1px solid var(--border);
}
.detail-actions .el-button {
  flex: 1;
}
</style>
