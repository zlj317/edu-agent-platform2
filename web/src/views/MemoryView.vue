<!--
  记忆中心页面（Platform / Memory）
  用途：按用户查看长期记忆、情景记忆与工作记忆三层记忆，处理记忆冲突、查看写入策略，并支持手动写入与删除记忆。
  数据来源：memoryApi.list({ userId }) 拉取用户记忆与写入策略，memoryApi.conflicts() 拉取冲突队列，memoryApi.add / remove / resolve 执行写操作；systemApi.users() 提供用户下拉。
  主要交互：切换用户、关键词 / 类型筛选、冲突卡片上「保留新记录 / 确认采用」、三列记忆泳道内删除、写入记忆弹窗。
-->
<template>
  <div class="page">
    <!-- 页面头部：刷新与写入记忆入口 -->
    <PageHeader
      eyebrow="Platform / Memory"
      title="记忆中心"
      subtitle="短期工作记忆、情景记忆与长期画像三层协同，内置置信度门槛、语义去重与冲突消解。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="openAdd"><el-icon><Plus /></el-icon> 写入记忆</el-button>
      </template>
    </PageHeader>

    <!-- 用户选择条：切换查看用户后重新加载其记忆，右侧为关键词 / 类型筛选 -->
    <div class="card user-bar">
      <div class="user-pick">
        <span class="tiny dim">查看用户</span>
        <el-select v-model="userId" style="width: 220px" @change="loadMemory">
          <el-option v-for="u in users" :key="u.id" :label="`${u.name} · ${u.org}`" :value="u.id" />
        </el-select>
        <div class="user-profile" v-if="currentUser">
          <span class="avatar">{{ currentUser.avatar }}</span>
          <div>
            <b>{{ currentUser.name }}</b>
            <div class="tiny dim">{{ currentUser.roleName }} · {{ currentUser.tenantName }}</div>
          </div>
        </div>
      </div>
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索记忆键或内容" clearable style="width: 220px">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="type" style="width: 140px" clearable placeholder="全部类型">
          <el-option label="长期记忆" value="长期记忆" />
          <el-option label="情景记忆" value="情景记忆" />
          <el-option label="工作记忆" value="工作记忆" />
        </el-select>
      </div>
    </div>

    <!-- KPI 概览：记忆条目、长期画像、情景记忆、待消解冲突与去重相似度阈值 -->
    <div class="mini-stats section">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Notebook /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ data.total ?? 0 }}</div><div class="ms-label">记忆条目</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Star /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ data.longTerm ?? 0 }}</div><div class="ms-label">长期画像</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Clock /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ data.episode ?? 0 }}</div><div class="ms-label">情景记忆</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><Warning /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ data.conflicts ?? conflicts.length }}</div><div class="ms-label">待消解冲突</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Odometer /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ data.writePolicy?.dedupeSimilarity ?? 0.92 }}</div><div class="ms-label">去重相似度阈值</div></div>
      </div>
    </div>

    <!-- 冲突队列：列出待消解的记忆冲突，提供「保留新记录」与「确认采用」两种处理 -->
    <div v-if="conflicts.length" class="conflict-card section">
      <div class="conflict-head">
        <el-icon><Warning /></el-icon>
        <b>记忆冲突待确认</b>
        <span class="pill amber">{{ conflicts.length }} 条</span>
      </div>
      <div v-for="c in conflicts" :key="c.id" class="conflict-row">
        <div class="grow">
          <div class="flex-center gap-8">
            <span class="pill">{{ c.key }}</span>
            <span class="tiny dim">{{ c.createdAt }}</span>
            <span class="tiny dim">置信度 {{ c.confidence }}</span>
          </div>
          <p>{{ c.content }}</p>
        </div>
        <el-button size="small" @click="resolve(c, 'archive')">保留新记录</el-button>
        <el-button size="small" type="primary" @click="resolve(c, 'keep')">确认采用</el-button>
      </div>
    </div>

    <!-- 三列记忆泳道：长期记忆 / 情景记忆 / 工作记忆，数据由 lanes 计算属性按类型分组 -->
    <div class="memory-grid section">
      <div v-for="lane in lanes" :key="lane.type" class="card lane">
        <div class="lane-head">
          <div class="flex-center gap-8">
            <span class="lane-dot" :class="lane.tone" />
            <b>{{ lane.type }}</b>
            <span class="pill">{{ lane.items.length }}</span>
          </div>
          <span class="tiny dim">{{ lane.hint }}</span>
        </div>
        <div class="lane-body">
          <div v-for="m in lane.items" :key="m.id" class="mem-card">
            <div class="flex-between">
              <span class="pill" :class="lane.pill">{{ m.key }}</span>
              <StatusTag :status="statusText(m.status)" />
            </div>
            <p>{{ m.content }}</p>
            <!-- 置信度进度条：宽度按 m.confidence 比例渲染，颜色随泳道 tone -->
            <div class="mem-conf">
              <div class="metric-bar" :class="lane.tone"><span :style="{ width: `${m.confidence * 100}%` }" /></div>
              <b>{{ m.confidence }}</b>
            </div>
            <div class="mem-foot">
              <span>{{ m.createdAt }}</span>
              <span>有效期至 {{ m.expiresAt }}</span>
              <span>引用 {{ m.useCount }} 次</span>
              <el-button text size="small" type="danger" @click="remove(m)">删除</el-button>
            </div>
          </div>
          <div v-if="!lane.items.length" class="lane-empty">暂无{{ lane.type }}</div>
        </div>
      </div>
    </div>

    <!-- 写入策略卡片：置信度门槛、去重相似度、默认 TTL 与冲突队列开关（均带默认值兜底） -->
    <div class="card policy-card section">
      <div class="card-head">
        <div>
          <div class="card-title">写入策略</div>
          <div class="card-sub">记忆写入经过置信度过滤、语义去重与冲突队列</div>
        </div>
        <span class="pill brand">自动治理</span>
      </div>
      <div class="policy-body">
        <div><span class="dim tiny">置信度门槛</span><b>≥ {{ data.writePolicy?.confidenceThreshold ?? 0.6 }}</b></div>
        <div><span class="dim tiny">去重相似度</span><b>≥ {{ data.writePolicy?.dedupeSimilarity ?? 0.92 }}</b></div>
        <div><span class="dim tiny">默认 TTL</span><b>{{ data.writePolicy?.ttlDays ?? 180 }} 天</b></div>
        <div><span class="dim tiny">冲突队列</span><b>{{ data.writePolicy?.conflictQueue ? '已开启' : '关闭' }}</b></div>
      </div>
    </div>

    <!-- 写入记忆弹窗：选择用户 / 类型 / 记忆键 / 内容与置信度，低置信度会被后端自动忽略 -->
    <el-dialog v-model="addVisible" title="写入记忆" width="min(520px, 94vw)">
      <el-form label-width="80px">
        <el-form-item label="用户">
          <el-select v-model="addForm.userId" style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.name" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="记忆类型">
          <el-select v-model="addForm.type" style="width: 100%">
            <el-option label="长期记忆" value="长期记忆" />
            <el-option label="情景记忆" value="情景记忆" />
            <el-option label="工作记忆" value="工作记忆" />
          </el-select>
        </el-form-item>
        <el-form-item label="记忆键"><el-input v-model="addForm.key" placeholder="例如：学习偏好、薄弱知识点" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="addForm.content" type="textarea" :rows="4" /></el-form-item>
        <el-form-item label="置信度">
          <el-slider v-model="addForm.confidence" :min="0" :max="1" :step="0.01" show-input />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="add">写入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { memoryApi, systemApi } from '@/api'

// 记忆数据加载标记
const loading = ref(true)
// 写入提交标记，驱动弹窗「写入」按钮 loading
const saving = ref(false)
// 用户列表（用户切换下拉数据源）
const users = ref<any[]>([])
// 当前查看的用户 ID，默认 U-1001，挂载时若不存在会回退到列表首项
const userId = ref('U-1001')
// 当前用户的记忆数据（items 列表 + writePolicy 写入策略 + 各类计数）
const data = ref<any>({ items: [], writePolicy: {} })
// 待消解的记忆冲突列表
const conflicts = ref<any[]>([])
// 记忆搜索关键词
const keyword = ref('')
// 记忆类型筛选（长期记忆 / 情景记忆 / 工作记忆）
const type = ref('')
// 写入记忆弹窗开关
const addVisible = ref(false)
// 写入表单：用户、类型、记忆键、内容与置信度
const addForm = reactive({ userId: 'U-1001', type: '长期记忆', key: '', content: '', confidence: 0.85 })

// 当前查看用户对象（用于展示头像、角色与租户）
const currentUser = computed(() => users.value.find((u) => u.id === userId.value))
// 记忆条目筛选：关键词命中 key 或 content + 类型筛选
const filteredItems = computed(() =>
  (data.value.items || []).filter((m: any) => {
    const kw = keyword.value.trim().toLowerCase()
    const hitKw = !kw || `${m.key} ${m.content}`.toLowerCase().includes(kw)
    return hitKw && (!type.value || m.type === type.value)
  })
)

// 泳道静态配置：三种记忆类型对应的色调与提示文案
const laneConfig = [
  { type: '长期记忆', tone: 'violet', pill: 'violet', hint: '稳定画像 · 偏好与目标' },
  { type: '情景记忆', tone: 'cyan', pill: 'cyan', hint: '任务轨迹 · 近期经历' },
  { type: '工作记忆', tone: 'amber', pill: 'amber', hint: '当前会话 · 短期上下文' }
]
// 三列泳道数据：把筛选后的记忆按类型分组挂到对应配置下
const lanes = computed(() =>
  laneConfig.map((cfg) => ({ ...cfg, items: filteredItems.value.filter((m: any) => m.type === cfg.type) }))
)

// 记忆状态码 → 中文文案：ACTIVE 生效中 / CONFLICTED 待确认 / ARCHIVED 已归档
function statusText(status: string) {
  return { ACTIVE: '生效中', CONFLICTED: '待确认', ARCHIVED: '已归档' }[status] || status
}

// 按用户加载记忆数据：包裹 loading，finally 统一收尾
async function loadMemory() {
  loading.value = true
  try {
    data.value = await memoryApi.list({ userId: userId.value })
  } finally {
    loading.value = false
  }
}

// 全量刷新：并行加载记忆与冲突队列，冲突结果单独赋值
async function loadAll() {
  const [, c] = await Promise.all([loadMemory(), memoryApi.conflicts()])
  conflicts.value = c
}

// 打开写入弹窗：默认带入当前用户并重置其余字段
function openAdd() {
  Object.assign(addForm, { userId: userId.value, type: '长期记忆', key: '', content: '', confidence: 0.85 })
  addVisible.value = true
}

// 写入记忆：记忆键与内容必填 → 提交 → 切换到目标用户并全量刷新
async function add() {
  if (!addForm.key.trim() || !addForm.content.trim()) {
    ElMessage.warning('请填写记忆键与内容')
    return
  }
  saving.value = true
  try {
    await memoryApi.add({ ...addForm })
    ElMessage.success('记忆已写入（低置信度将自动忽略）')
    addVisible.value = false
    userId.value = addForm.userId
    await loadAll()
  } finally {
    saving.value = false
  }
}

// 删除记忆：二次确认后调用删除接口并全量刷新
async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除记忆「${row.key}」？`, '删除确认', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await memoryApi.remove(row.id)
  ElMessage.success('已删除')
  await loadAll()
}

// 消解冲突：action 为 keep（确认采用）或 archive（归档旧记录），完成后全量刷新
async function resolve(row: any, action: string) {
  await memoryApi.resolve(row.id, action)
  ElMessage.success(action === 'keep' ? '已确认采用该记忆' : '已归档旧记录')
  await loadAll()
}

// 挂载：先取用户列表，若默认用户不存在则回退到首个用户，再加载记忆数据
onMounted(async () => {
  const list = await systemApi.users()
  users.value = list
  if (!users.value.find((u: any) => u.id === userId.value) && users.value.length) {
    userId.value = users.value[0].id
  }
  await loadAll()
})
</script>

<style scoped>
/* 用户选择条：左右分布，窄屏自动换行 */
.user-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 14px 18px;
}
.user-pick {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.user-profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-left: 14px;
  border-left: 1px solid var(--border);
}
.user-profile .avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
}
.user-profile b {
  font-size: 13px;
}
/* 冲突卡片：琥珀色警示边框与渐变底色，深色模式单独覆盖 */
.conflict-card {
  border-radius: 16px;
  border: 1px solid #fde68a;
  background: linear-gradient(120deg, rgba(245, 158, 11, 0.09), var(--bg-card));
  padding: 16px 18px;
}
html.dark .conflict-card {
  border-color: rgba(245, 158, 11, 0.3);
}
.conflict-head {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #92400e;
  margin-bottom: 10px;
}
html.dark .conflict-head {
  color: #fcd34d;
}
.conflict-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px dashed var(--border);
}
.conflict-row p {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: var(--text-2);
  line-height: 1.6;
}
.grow {
  flex: 1;
}
/* 三列泳道网格：等宽三列，列内独立滚动 */
.memory-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
  align-items: start;
}
.lane {
  padding: 0;
  overflow: hidden;
}
/* 泳道头部：浅底分隔，左侧彩点标识记忆类型 */
.lane-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 15px 18px;
  border-bottom: 1px solid var(--border);
  background: var(--bg-soft);
}
.lane-head b {
  font-size: 13.5px;
}
.lane-head .tiny {
  font-size: 11px;
}
.lane-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--violet-500);
  box-shadow: 0 0 0 3px rgba(109, 94, 248, 0.16);
}
.lane-dot.cyan {
  background: var(--cyan-500);
  box-shadow: 0 0 0 3px rgba(8, 145, 178, 0.16);
}
.lane-dot.amber {
  background: var(--amber-500);
  box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.16);
}
.lane-body {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 160px;
  max-height: 640px;
  overflow-y: auto;
}
/* 记忆卡片：悬停时描边加深并加阴影，提示可交互 */
.mem-card {
  padding: 13px 14px;
  border-radius: 13px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.mem-card:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
}
.mem-card p {
  margin: 9px 0 10px;
  font-size: 12.5px;
  line-height: 1.68;
  color: var(--text-2);
}
.mem-conf {
  display: flex;
  align-items: center;
  gap: 8px;
}
.mem-conf .metric-bar {
  flex: 1;
}
.mem-conf b {
  font-size: 12px;
  color: var(--text-2);
}
.mem-foot {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 9px;
  font-size: 10.5px;
  color: var(--text-3);
}
.mem-foot .el-button {
  margin-left: auto;
  height: auto;
  padding: 0;
  font-size: 10.5px;
}
.lane-empty {
  padding: 28px 10px;
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
}
/* 写入策略卡片：底部留白，内部为自适应列数的事实卡 */
.policy-card {
  padding: 0 0 16px;
}
.policy-body {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
  padding: 14px 22px 0;
}
.policy-body div {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.policy-body b {
  font-size: 15px;
}
/* 响应式：窄屏下三列泳道改为单列堆叠 */
@media (max-width: 1100px) {
  .memory-grid {
    grid-template-columns: 1fr;
  }
}
</style>
