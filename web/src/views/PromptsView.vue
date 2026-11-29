<!--
  Prompt 中心页面（Platform / Prompts）
  用途：对提示词做版本化托管，支持灰度发布、版本回滚、版本内容查看与双版本 Diff 对比。
  数据来源：promptApi.list() 拉取列表，promptApi.detail(id) 拉取某 Prompt 的详情与版本集合，promptApi.diff(id, from, to) 获取差异，promptApi.saveVersion / publish / rollback 提交变更。
  主要交互：左侧列表选择 Prompt → 右侧详情；顶部新建版本；版本表格点击行查看内容；Diff 页签切换基准/目标版本；灰度弹窗配置比例与分流策略。
-->
<template>
  <div class="page page-wide">
    <!-- 页面头部：新建版本按钮在未选中 Prompt 时禁用 -->
    <PageHeader
      eyebrow="Platform / Prompts"
      title="Prompt 中心"
      subtitle="提示词版本化托管、灰度发布与自动回滚，业务调整无需发版，10 秒内热生效。"
    >
      <template #actions>
        <el-button plain @click="loadList"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" :disabled="!detail" @click="openSave"><el-icon><Plus /></el-icon> 新建版本</el-button>
      </template>
    </PageHeader>

    <div class="prompt-layout">
      <!-- 左侧 Prompt 列表：吸顶固定，内部滚动，支持搜索过滤 -->
      <div class="card prompt-list">
        <div class="list-head">
          <!-- 关键词输入：实时过滤名称、场景与 ID -->
          <el-input v-model="keyword" placeholder="搜索 Prompt" clearable>
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <div class="tiny dim mt-8">共 {{ filteredPrompts.length }} 个提示词 · Nacos 托管</div>
        </div>
        <div class="list-body scroll-y">
          <!-- 单个 Prompt 条目：active 类表示当前选中项，点击触发 selectPrompt -->
          <div
            v-for="p in filteredPrompts"
            :key="p.id"
            class="prompt-item"
            :class="{ active: detail?.id === p.id }"
            @click="selectPrompt(p)"
          >
            <div class="pi-top">
              <span class="pi-id mono">{{ p.id }}</span>
              <StatusTag :status="p.status" />
            </div>
            <b>{{ p.name }}</b>
            <div class="pi-meta">
              <span class="pill">{{ p.scene }}</span>
              <span class="tiny dim">{{ p.currentVersion }}</span>
            </div>
            <!-- 评测分进度条：宽度按 evalScore（0~1）比例渲染 -->
            <div class="pi-score">
              <span class="tiny dim">评测分</span>
              <div class="metric-bar"><span :style="{ width: `${p.evalScore * 100}%` }" /></div>
              <b>{{ p.evalScore }}</b>
            </div>
          </div>
        </div>
      </div>

      <!-- 未选中态占位；选中后渲染右侧详情卡片 -->
      <div v-if="!detail" class="card empty">选择一个 Prompt 查看详情</div>
      <div v-else class="card prompt-detail">
        <!-- 详情头部：名称、状态、当前版本与场景/Agent/Nacos 元信息 -->
        <div class="pd-head">
          <div>
            <div class="flex-center gap-8">
              <h2>{{ detail.name }}</h2>
              <StatusTag :status="detail.status" />
              <span class="pill violet">{{ detail.currentVersion }}</span>
            </div>
            <p class="muted">{{ detail.description }}</p>
            <div class="chip-list mt-8">
              <span class="pill">{{ detail.scene }}</span>
              <span class="pill">{{ detail.agentName }}</span>
              <span class="pill mono">{{ detail.nacosKey }}</span>
              <span class="pill cyan">热更新 {{ detail.hotReloadSeconds }}s</span>
            </div>
          </div>
          <div class="pd-actions">
            <el-button plain @click="openPublish"><el-icon><Promotion /></el-icon> 发布 / 灰度</el-button>
          </div>
        </div>

        <!-- 详情指标条：30 天调用、引用覆盖、点踩率、平均 Token 与综合评测分 -->
        <div class="pd-metrics">
          <div><b>{{ detail.usage30d.toLocaleString('zh-CN') }}</b><span>30 天调用</span></div>
          <div><b>{{ detail.citationCoverage }}%</b><span>引用覆盖率</span></div>
          <div><b>{{ detail.dislikeRate }}%</b><span>点踩率</span></div>
          <div><b>{{ detail.avgTokens }}</b><span>平均 Token</span></div>
          <div><b>{{ detail.evalScore }}</b><span>综合评测分</span></div>
        </div>

        <!-- 灰度横幅：展示灰度版本、流量占比、分流策略与评测分优劣对比；
             底部进度条宽度绑定 grayPercent -->
        <div class="gray-banner">
          <div class="gb-main">
            <div class="flex-center gap-8">
              <span class="dot info" />
              <b>灰度发布中：{{ detail.gray.grayVersion }}</b>
              <span class="pill amber">{{ detail.gray.grayPercent }}% 流量</span>
            </div>
            <div class="tiny dim mt-8">
              分流策略：{{ detail.gray.target }} · 当前线上主版本 {{ detail.gray.winner }} · 自动回滚已开启
            </div>
          </div>
          <div class="gb-score">
            <span class="tiny dim">灰度评测分</span>
            <b>{{ detail.gray.evalScore }}</b>
            <span class="tiny" :class="detail.gray.evalScore >= detail.evalScore ? 'up' : 'down'">
              {{ detail.gray.evalScore >= detail.evalScore ? '优于主版本' : '低于主版本' }}
            </span>
          </div>
          <div class="gb-bar"><span :style="{ width: `${detail.gray.grayPercent}%` }" /></div>
        </div>

        <el-tabs v-model="tab" class="pd-tabs">
          <!-- 页签一：版本记录，列表倒序展示，当前版本高亮，行点击查看内容 -->
          <el-tab-pane label="版本记录" name="versions">
            <el-table :data="reversedVersions" row-key="version" @row-click="pickVersion">
              <el-table-column label="版本" width="90">
                <template #default="{ row }">
                  <span class="mono strong" :class="{ 'is-current': row.version === detail.currentVersion }">{{ row.version }}</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="110">
                <template #default="{ row }"><StatusTag :status="versionStatus(row.status)" /></template>
              </el-table-column>
              <el-table-column prop="author" label="作者" width="90" />
              <el-table-column prop="note" label="变更说明" min-width="200" show-overflow-tooltip />
              <el-table-column label="评测分" width="110" align="right">
                <template #default="{ row }"><b>{{ row.evalScore }}</b></template>
              </el-table-column>
              <el-table-column prop="tokens" label="Tokens" width="90" align="right" />
              <el-table-column prop="createdAt" label="创建时间" width="150" />
              <el-table-column label="操作" width="180" align="right">
                <template #default="{ row }">
                  <el-button text size="small" @click.stop="viewVersion(row)">查看</el-button>
                  <el-button text size="small" @click.stop="rollback(row)" :disabled="row.version === detail.currentVersion">回滚</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 页签二：提示内容，展示 selected 版本的元信息与正文，支持一键复制 -->
          <el-tab-pane label="提示内容" name="content">
            <div class="version-meta">
              <div>
                <b>{{ selected?.version }}</b>
                <span class="pill" :class="selected?.version === detail.currentVersion ? 'brand' : ''">{{ versionStatus(selected?.status || '') }}</span>
                <span class="tiny dim">· {{ selected?.author }} · {{ selected?.createdAt }}</span>
              </div>
              <div class="flex-center gap-8">
                <span class="tiny dim">{{ selected?.tokens }} tokens</span>
                <el-button text size="small" @click="copyContent"><el-icon><CopyDocument /></el-icon> 复制</el-button>
              </div>
            </div>
            <pre class="code-block prompt-content">{{ selected?.content }}</pre>
          </el-tab-pane>

          <!-- 页签三：版本对比，选择基准/目标版本后由 runDiff 计算差异；
               统计徽标展示新增、删除行数与评测分变化 -->
          <el-tab-pane label="版本对比" name="diff">
            <div class="diff-toolbar">
              <span class="tiny dim">基准版本</span>
              <el-select v-model="diffFrom" size="small" style="width: 120px" @change="runDiff">
                <el-option v-for="v in detail.versions" :key="v.version" :label="v.version" :value="v.version" />
              </el-select>
              <el-icon><Right /></el-icon>
              <span class="tiny dim">目标版本</span>
              <el-select v-model="diffTo" size="small" style="width: 120px" @change="runDiff">
                <el-option v-for="v in detail.versions" :key="v.version" :label="v.version" :value="v.version" />
              </el-select>
              <span v-if="diff" class="chip-list">
                <span class="pill brand">+{{ diff.summary.added }}</span>
                <span class="pill rose">-{{ diff.summary.removed }}</span>
                <span class="pill violet">评测分 {{ diff.summary.evalDelta >= 0 ? '+' : '' }}{{ diff.summary.evalDelta }}</span>
              </span>
            </div>
            <!-- Diff 正文：每行渲染左右行号、增删标记与文本，行类型决定底色 -->
            <div class="diff-box">
              <div v-for="(line, i) in diff?.lines || []" :key="i" class="diff-line" :class="line.type">
                <span class="ln">{{ line.leftNo ?? '' }}</span>
                <span class="ln">{{ line.rightNo ?? '' }}</span>
                <span class="sign">{{ line.type === 'add' ? '+' : line.type === 'del' ? '-' : '' }}</span>
                <span class="text">{{ line.text || ' ' }}</span>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <!-- 新建版本弹窗：以当前版本正文为初始内容，保存为草稿 -->
    <el-dialog v-model="saveVisible" title="新建 Prompt 版本" width="min(680px, 96vw)">
      <div class="tiny dim mb-12">基于 {{ detail?.currentVersion }} 创建草稿，保存后可在版本记录中发布或对比。</div>
      <el-input v-model="versionForm.content" type="textarea" :rows="16" class="mono-input" />
      <el-input v-model="versionForm.note" placeholder="变更说明，例如：补充安全操作引用约束" class="mt-12" />
      <template #footer>
        <el-button @click="saveVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveVersion">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 发布 / 灰度弹窗：选择目标版本、灰度比例与分流策略，发布后热更新并支持自动回滚 -->
    <el-dialog v-model="publishVisible" title="发布与灰度" width="min(520px, 94vw)">
      <el-form label-width="92px">
        <el-form-item label="目标版本">
          <el-select v-model="publishForm.version" style="width: 100%">
            <el-option v-for="v in detail?.versions || []" :key="v.version" :label="`${v.version} · ${versionStatus(v.status)}`" :value="v.version" />
          </el-select>
        </el-form-item>
        <el-form-item label="灰度比例">
          <el-slider v-model="publishForm.grayPercent" :min="1" :max="100" show-input />
        </el-form-item>
        <el-form-item label="分流策略">
          <el-select v-model="publishForm.target" style="width: 100%">
            <el-option label="按租户 + 用户哈希分流" value="按租户 + 用户哈希分流" />
            <el-option label="按租户白名单" value="按租户白名单" />
            <el-option label="按用户 ID 尾号" value="按用户 ID 尾号" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon title="发布后 10 秒内热生效；若评测指标低于基线，将按策略自动回滚。" />
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="publish">确认发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { promptApi } from '@/api'

// 列表加载标记（当前页面主要依赖 detail 渲染，保留以便扩展骨架屏）
const loading = ref(true)
// 保存 / 发布 / 回滚等提交中的公共 loading，驱动弹窗按钮
const saving = ref(false)
// Prompt 列表（左侧栏数据源）
const prompts = ref<any[]>([])
// 当前选中的 Prompt 详情（含 versions 版本数组与 gray 灰度信息）
const detail = ref<any>(null)
// 左侧搜索关键词
const keyword = ref('')
// 详情页签：versions / content / diff
const tab = ref('versions')
// 当前正在查看内容的版本对象（来自版本表格或初始化时的当前版本）
const selected = ref<any>(null)
// Diff 结果（含 summary 与 lines 行数组）
const diff = ref<any>(null)
// Diff 基准版本号
const diffFrom = ref('')
// Diff 目标版本号
const diffTo = ref('')
// 新建版本弹窗开关
const saveVisible = ref(false)
// 发布灰度弹窗开关
const publishVisible = ref(false)
// 新建版本表单：正文与变更说明
const versionForm = reactive({ content: '', note: '' })
// 发布表单：目标版本、灰度百分比与分流策略
const publishForm = reactive({ version: '', grayPercent: 20, target: '按租户 + 用户哈希分流' })

// 左侧列表过滤：关键词命中名称、场景或 ID；无关键词时原样返回
const filteredPrompts = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return prompts.value
  return prompts.value.filter((p) => `${p.name} ${p.scene} ${p.id}`.toLowerCase().includes(kw))
})
// 版本记录倒序：最新的版本排在最前（不修改原数组）
const reversedVersions = computed(() => [...(detail.value?.versions || [])].reverse())

// 版本状态码 → 中文文案：active 已发布 / gray 灰度中 / archived 已归档
function versionStatus(s: string) {
  return { active: '已发布', gray: '灰度中', archived: '已归档' }[s] || s
}

// 加载列表：首次进入自动选中第一个 Prompt；已选中则按 id 重新拉取详情保持同步
async function loadList() {
  loading.value = true
  try {
    prompts.value = await promptApi.list()
    if (!detail.value && prompts.value.length) await selectPrompt(prompts.value[0])
    else if (detail.value) await selectPrompt({ id: detail.value.id })
  } finally {
    loading.value = false
  }
}

// 选中 Prompt：拉取详情 → 默认查看当前线上版本 → 初始化 Diff 的基准/目标版本（倒数第二版 vs 最新版）并执行对比
async function selectPrompt(p: any) {
  detail.value = await promptApi.detail(p.id)
  selected.value = detail.value.versions.find((v: any) => v.version === detail.value.currentVersion)
  const versions = detail.value.versions
  diffFrom.value = versions[Math.max(0, versions.length - 2)]?.version || versions[0]?.version
  diffTo.value = versions[versions.length - 1]?.version
  await runDiff()
}

// 点击版本表格行：把该行设为当前查看版本并切到「提示内容」页签
function pickVersion(row: any) {
  selected.value = row
  tab.value = 'content'
}

// 点击「查看」按钮：与 pickVersion 行为一致（按钮已 stop 冒泡，避免与整行点击重复触发）
function viewVersion(row: any) {
  selected.value = row
  tab.value = 'content'
}

// 执行版本 Diff：基准或目标版本为空时直接返回，否则请求差异数据
async function runDiff() {
  if (!detail.value || !diffFrom.value || !diffTo.value) return
  diff.value = await promptApi.diff(detail.value.id, diffFrom.value, diffTo.value)
}

// 打开新建版本弹窗：以上一版（当前线上版本）正文作为草稿起点，清空变更说明
function openSave() {
  const current = detail.value.versions.find((v: any) => v.version === detail.value.currentVersion)
  versionForm.content = current?.content || ''
  versionForm.note = ''
  saveVisible.value = true
}

// 保存草稿版本：正文非空校验 → 提交 → 重新加载列表并回到该 Prompt 的版本记录页签
async function saveVersion() {
  if (!versionForm.content.trim()) {
    ElMessage.warning('提示内容不能为空')
    return
  }
  saving.value = true
  try {
    await promptApi.saveVersion(detail.value.id, { ...versionForm })
    ElMessage.success('草稿版本已保存')
    saveVisible.value = false
    const id = detail.value.id
    await loadList()
    await selectPrompt({ id })
    tab.value = 'versions'
  } finally {
    saving.value = false
  }
}

// 打开发布弹窗：用现有灰度配置回填表单，无灰度时取当前版本与默认 20% 流量
function openPublish() {
  publishForm.version = detail.value.gray?.grayVersion || detail.value.currentVersion
  publishForm.grayPercent = detail.value.gray?.grayPercent || 20
  publishForm.target = detail.value.gray?.target || '按租户 + 用户哈希分流'
  publishVisible.value = true
}

// 确认发布：提交灰度配置 → 关闭弹窗 → 重新加载并刷新该 Prompt 详情
async function publish() {
  saving.value = true
  try {
    await promptApi.publish(detail.value.id, { ...publishForm })
    ElMessage.success('发布成功，配置已热更新')
    publishVisible.value = false
    const id = detail.value.id
    await loadList()
    await selectPrompt({ id })
  } finally {
    saving.value = false
  }
}

// 回滚到指定版本：二次确认后调用回滚接口，再刷新列表与详情
async function rollback(row: any) {
  await ElMessageBox.confirm(`确认回滚到 ${row.version}？线上流量将立即切换。`, '回滚确认', {
    confirmButtonText: '确认回滚',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await promptApi.rollback(detail.value.id, row.version)
  ElMessage.success(`已回滚到 ${row.version}`)
  const id = detail.value.id
  await loadList()
  await selectPrompt({ id })
}

// 复制提示正文到剪贴板：浏览器不支持 Clipboard API 时给出降级提示
async function copyContent() {
  try {
    await navigator.clipboard.writeText(selected.value?.content || '')
    ElMessage.success('已复制到剪贴板')
  } catch {
    ElMessage.warning('当前浏览器不支持剪贴板')
  }
}

// 挂载时加载 Prompt 列表
onMounted(loadList)
</script>

<style scoped>
/* 双栏布局：左侧固定 316px 列表，右侧自适应详情 */
.prompt-layout {
  display: grid;
  grid-template-columns: 316px minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}
/* 左侧列表容器：吸顶并裁切内部滚动区域 */
.prompt-list {
  overflow: hidden;
  position: sticky;
  top: 0;
}
.list-head {
  padding: 16px 16px 12px;
  border-bottom: 1px solid var(--border);
}
/* 列表滚动区：高度随视口计算，保证详情区不被撑高 */
.list-body {
  max-height: calc(100vh - 260px);
  padding: 10px;
}
/* Prompt 条目：悬停浅底色，选中态叠加品牌/紫罗兰渐变与描边 */
.prompt-item {
  padding: 13px 14px;
  border-radius: 13px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: background 0.2s ease, border-color 0.2s ease;
  margin-bottom: 6px;
}
.prompt-item:hover {
  background: var(--bg-soft);
}
.prompt-item.active {
  background: linear-gradient(135deg, rgba(18, 160, 133, 0.1), rgba(109, 94, 248, 0.06));
  border-color: rgba(18, 160, 133, 0.25);
}
.pi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 5px;
}
.pi-id {
  font-size: 10.5px;
  color: var(--text-3);
}
.prompt-item b {
  font-size: 13.5px;
  letter-spacing: -0.01em;
}
.pi-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}
.pi-score {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
}
.pi-score .metric-bar {
  flex: 1;
}
.pi-score b {
  font-size: 12px;
  color: var(--brand-600);
}
/* 右侧详情卡片：最小高度兜底，避免内容少时布局塌陷 */
.prompt-detail {
  padding: 22px 24px 18px;
  min-height: 560px;
  min-width: 0;
  overflow: hidden;
}
.pd-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}
.pd-head h2 {
  margin: 0;
  font-size: 20px;
  letter-spacing: -0.02em;
}
.pd-head p {
  margin: 9px 0 0;
  font-size: 13px;
  line-height: 1.7;
}
/* 详情五列指标：虚线上下分隔，除首列外左侧带竖线 */
.pd-metrics {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 10px;
  margin: 18px 0;
  padding: 14px 0;
  border-top: 1px dashed var(--border);
  border-bottom: 1px dashed var(--border);
}
.pd-metrics div {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding-left: 12px;
  border-left: 2px solid var(--border);
}
.pd-metrics div:first-child {
  border-left: none;
  padding-left: 0;
}
.pd-metrics b {
  font-size: 18px;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.pd-metrics span {
  font-size: 11.5px;
  color: var(--text-3);
}
/* 灰度横幅：渐变底色 + 相对定位，供底部流量条绝对定位 */
.gray-banner {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 14px 18px;
  border-radius: 14px;
  background: linear-gradient(120deg, rgba(109, 94, 248, 0.08), rgba(18, 160, 133, 0.06));
  border: 1px solid rgba(109, 94, 248, 0.18);
  position: relative;
  overflow: hidden;
}
.gb-main {
  flex: 1;
  min-width: 0;
}
.gb-score {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}
.gb-score b {
  font-size: 20px;
}
.gb-score .up {
  color: var(--brand-600);
}
.gb-score .down {
  color: var(--amber-500);
}
/* 灰度流量进度条底槽：绝对定位贴底，内部 span 按 grayPercent 拉伸 */
.gb-bar {
  position: absolute;
  left: 0;
  bottom: 0;
  height: 3px;
  width: 100%;
  background: rgba(109, 94, 248, 0.1);
}
.gb-bar span {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, var(--violet-500), var(--brand-400));
}
.pd-tabs {
  margin-top: 18px;
}
.is-current {
  color: var(--brand-600);
}
.version-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border: 1px solid var(--border);
  border-bottom: none;
  border-radius: 12px 12px 0 0;
  background: var(--bg-soft);
}
.version-meta > div {
  display: flex;
  align-items: center;
  gap: 8px;
}
/* 提示正文代码块：等宽字体，限高后内部滚动 */
.prompt-content {
  max-height: 460px;
  overflow-y: auto;
  border-radius: 0 0 12px 12px;
}
.diff-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 14px;
  border: 1px solid var(--border);
  border-bottom: none;
  border-radius: 12px 12px 0 0;
  background: var(--bg-soft);
}
.diff-box {
  border: 1px solid var(--border);
  border-radius: 0 0 12px 12px;
  overflow: auto;
  max-height: 440px;
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.75;
}
.diff-line {
  display: flex;
  align-items: flex-start;
  padding: 1px 0;
  white-space: pre-wrap;
  word-break: break-word;
}
.diff-line .ln {
  width: 38px;
  flex: none;
  text-align: right;
  padding-right: 8px;
  color: var(--text-3);
  user-select: none;
}
.diff-line .sign {
  width: 18px;
  flex: none;
  text-align: center;
  font-weight: 700;
}
.diff-line .text {
  flex: 1;
  padding-right: 12px;
}
/* Diff 行配色：新增绿底、删除红底；深色模式下提高文字对比度 */
.diff-line.add {
  background: rgba(18, 160, 133, 0.1);
  color: #0f766e;
}
.diff-line.del {
  background: rgba(244, 63, 94, 0.09);
  color: #be123c;
}
html.dark .diff-line.add {
  color: #5eead4;
}
html.dark .diff-line.del {
  color: #fda4af;
}
.mono-input :deep(textarea) {
  font-family: var(--font-mono);
  font-size: 12.5px;
  line-height: 1.7;
}
/* 响应式：窄屏下改为单栏，列表取消吸顶并限制高度 */
@media (max-width: 1100px) {
  .prompt-layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .prompt-list {
    position: static;
  }
  .list-body {
    max-height: 300px;
  }
  .pd-metrics {
    grid-template-columns: repeat(3, 1fr);
    row-gap: 14px;
  }
}
</style>
