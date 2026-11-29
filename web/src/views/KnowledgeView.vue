<!--
  知识库页面（Platform / Knowledge）
  用途：管理知识库与文档，支持文档检索 / 重建索引 / 删除、浏览器内受控预览，以及向量 + BM25 混合召回检索测试。
  数据来源：knowledgeApi.bases() 知识库列表、knowledgeApi.documents(params) 文档列表、knowledgeApi.document(id) 文档详情与访问策略、knowledgeApi.search(...) 检索、upload / reindex / remove 执行写操作。
  主要交互：点击知识库卡片筛选文档、文档表格行点击预览、检索页签输入问题跑召回链路、上传弹窗提交文档。
-->
<template>
  <div class="page page-wide">
    <!-- 页面头部：刷新与上传文档入口 -->
    <PageHeader
      eyebrow="Platform / Knowledge"
      title="知识库"
      subtitle="向量 + BM25 混合召回、RRF 融合与重排，引用可追溯到文档页码，支持浏览器内受控预览。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
        <el-button type="primary" @click="openUpload"><el-icon><Upload /></el-icon> 上传文档</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：知识库数、文档总数、知识分块、平均解析覆盖与增量索引时效 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><Collection /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ bases.length }}</div><div class="ms-label">知识库</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><Files /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ allDocs.length }}</div><div class="ms-label">文档总数</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Coin /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ formatNum(totalChunks) }}</div><div class="ms-label">知识分块</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><Odometer /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ avgCoverage }}<small>%</small></div><div class="ms-label">平均解析覆盖</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><Refresh /></el-icon></span>
        <div class="ms-body"><div class="ms-value">10<small>s</small></div><div class="ms-label">增量索引生效</div></div>
      </div>
    </div>

    <!-- 知识库卡片网格：active 表示当前筛选的知识库，点击切换或取消筛选 -->
    <div class="base-grid section">
      <div
        v-for="b in bases"
        :key="b.id"
        class="card base-card"
        :class="{ active: selectedKb === b.id }"
        @click="selectBase(b.id)"
      >
        <div class="base-top">
          <span class="icon-tile" :class="baseTone(b.id)"><el-icon><FolderOpened /></el-icon></span>
          <div class="grow">
            <b>{{ b.name }}</b>
            <div class="tiny dim">{{ b.scene }}</div>
          </div>
          <StatusTag :status="b.status" />
        </div>
        <p class="base-desc line-clamp-2">{{ b.description }}</p>
        <div class="base-nums">
          <div><b>{{ b.docCount }}</b><span>文档</span></div>
          <div><b>{{ formatNum(b.chunkCount) }}</b><span>分块</span></div>
          <div><b>{{ b.size }}</b><span>存储</span></div>
        </div>
        <!-- 解析覆盖率进度条：宽度按 b.coverage 百分比渲染 -->
        <div class="base-foot">
          <div class="metric-bar"><span :style="{ width: `${b.coverage}%` }" /></div>
          <span class="tiny dim">覆盖 {{ b.coverage }}%</span>
        </div>
      </div>
    </div>

    <div class="card knowledge-main section">
      <el-tabs v-model="tab">
        <!-- 页签一：文档管理，含筛选工具条、文档表格与行内操作 -->
        <el-tab-pane label="文档管理" name="docs">
          <div class="table-toolbar">
            <div class="toolbar">
              <el-input v-model="keyword" placeholder="搜索文档名称 / 标签" clearable style="width: 260px" @keyup.enter="loadDocs">
                <template #prefix><el-icon><Search /></el-icon></template>
              </el-input>
              <el-select v-model="selectedKb" style="width: 190px" @change="loadDocs">
                <el-option label="全部知识库" value="ALL" />
                <el-option v-for="b in bases" :key="b.id" :label="b.name" :value="b.id" />
              </el-select>
              <el-button @click="loadDocs"><el-icon><Search /></el-icon> 查询</el-button>
            </div>
            <div class="tiny dim">共 {{ docs.length }} 篇 · 解析引擎 PyMuPDF + 版面还原</div>
          </div>
          <!-- 文档表格：行点击打开预览；操作列按钮使用 stop 阻止冒泡以免同时触发预览 -->
          <el-table :data="docs" row-key="id" v-loading="loadingDocs" @row-click="openPreview">
            <el-table-column label="文档" min-width="260">
              <template #default="{ row }">
                <div class="flex-center gap-10">
                  <span class="file-badge" :class="row.type.toLowerCase()">{{ row.type }}</span>
                  <div class="min0">
                    <div class="strong ellipsis">{{ row.name }}</div>
                    <div class="tiny dim">{{ row.kbName }} · {{ row.version }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="size" label="大小" width="90" />
            <el-table-column prop="pages" label="页数" width="80" align="right" />
            <el-table-column prop="chunkCount" label="分块" width="80" align="right" />
            <el-table-column label="解析覆盖" width="130">
              <template #default="{ row }">
                <div class="flex-center gap-8">
                  <div class="metric-bar grow"><span :style="{ width: `${row.coverage}%` }" /></div>
                  <span class="tiny">{{ row.coverage }}%</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="owner" label="维护人" width="90" />
            <el-table-column prop="updatedAt" label="更新时间" width="150" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }"><StatusTag :status="row.status" /></template>
            </el-table-column>
            <el-table-column label="操作" width="160" align="right">
              <template #default="{ row }">
                <el-button text size="small" @click.stop="openPreview(row)">预览</el-button>
                <el-button text size="small" @click.stop="reindex(row)">重建</el-button>
                <el-button text size="small" type="danger" @click.stop="removeDoc(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 页签二：检索测试，输入问题体验混合召回链路 -->
        <el-tab-pane label="检索测试" name="search">
          <div class="search-panel">
            <div class="search-input-row">
              <el-input v-model="query" size="large" placeholder="输入问题，例如：伺服电机复位失败 AL.32 怎么排查？" @keyup.enter="runSearch">
                <template #prefix><el-icon><Search /></el-icon></template>
              </el-input>
              <el-button type="primary" size="large" :loading="searching" @click="runSearch">检索</el-button>
            </div>
            <!-- 检索控制项：知识库范围、Top-K、向量+BM25 与 Rerank 开关，右侧实时显示融合策略 -->
            <div class="search-controls">
              <el-select v-model="searchKb" style="width: 190px">
                <el-option label="全部知识库" value="ALL" />
                <el-option v-for="b in bases" :key="b.id" :label="b.name" :value="b.id" />
              </el-select>
              <span class="tiny dim">Top-K</span>
              <el-slider v-model="topK" :min="1" :max="10" style="width: 140px" />
              <span class="pill">{{ topK }}</span>
              <el-checkbox v-model="hybrid">向量 + BM25</el-checkbox>
              <el-checkbox v-model="rerank">Rerank 重排</el-checkbox>
              <span class="pill brand">{{ rerank ? 'RRF(k=60) → Rerank' : 'RRF(k=60)' }}</span>
            </div>
          </div>

          <!-- 检索前空态：展示示例问题，点击示例直接填入并执行检索 -->
          <div v-if="!searchResult" class="search-empty">
            <el-icon><Search /></el-icon>
            <p>输入问题测试检索链路，结果将展示页码、分数与引用片段</p>
            <div class="chip-list" style="justify-content: center">
              <span v-for="q in samples" :key="q" class="pill" @click="query = q; runSearch()">{{ q }}</span>
            </div>
          </div>

          <template v-else>
            <!-- 检索摘要：重写查询、向量/BM25 召回量、返回条数与耗时 -->
            <div class="search-summary">
              <div><span class="dim tiny">重写查询</span><b>{{ searchResult.rewritten }}</b></div>
              <div><span class="dim tiny">召回</span><b>{{ searchResult.vectorCandidates }} + {{ searchResult.bm25Candidates }}</b></div>
              <div><span class="dim tiny">返回</span><b>{{ searchResult.returned }} 条</b></div>
              <div><span class="dim tiny">耗时</span><b>{{ searchResult.latencyMs }} ms</b></div>
              <span class="pill violet">{{ searchResult.strategy }}</span>
            </div>
            <!-- 命中分块列表：按排名展示文档名、页码、融合分与向量/BM25 分项得分 -->
            <div class="chunk-list">
              <div v-for="(c, i) in searchResult.chunks" :key="c.chunkId" class="chunk-card">
                <div class="chunk-rank">{{ i + 1 }}</div>
                <div class="grow min0">
                  <div class="flex-between gap-10">
                    <div class="flex-center gap-8 min0">
                      <b class="ellipsis">{{ c.docName }}</b>
                      <span class="pill">第 {{ c.page }} 页</span>
                      <span class="pill brand">{{ c.kbName }}</span>
                    </div>
                    <div class="chunk-score">
                      <b>{{ c.score }}</b>
                      <span class="tiny dim">融合分</span>
                    </div>
                  </div>
                  <div class="chunk-title">{{ c.title }}</div>
                  <p>{{ c.content }}</p>
                  <div class="chunk-foot">
                    <div class="score-line"><span class="tiny dim">向量</span><div class="metric-bar"><span :style="{ width: `${c.vectorScore * 100}%` }" /></div><span class="tiny">{{ c.vectorScore }}</span></div>
                    <div class="score-line"><span class="tiny dim">BM25</span><div class="metric-bar violet"><span :style="{ width: `${c.bm25Score * 100}%` }" /></div><span class="tiny">{{ c.bm25Score }}</span></div>
                  </div>
                </div>
              </div>
            </div>
          </template>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 文档预览抽屉：展示水印信息、访问策略与命中分块内容 -->
    <el-drawer v-model="previewVisible" :with-header="false" size="min(640px, 96vw)">
      <div v-if="preview" class="preview">
        <div class="preview-head">
          <span class="file-badge lg" :class="preview.type?.toLowerCase()">{{ preview.type }}</span>
          <div class="grow">
            <h2>{{ preview.name }}</h2>
            <div class="tiny dim">{{ preview.size }} · {{ preview.pages }} 页 · {{ preview.chunkCount }} 分块 · {{ preview.version }}</div>
          </div>
          <StatusTag :status="preview.status" />
        </div>
        <div class="watermark-note">
          <el-icon><Lock /></el-icon>
          <span>{{ access?.watermark || '华东师范大学 · 内部资料' }}</span>
          <span class="pill">{{ access?.downloadAllowed ? '允许下载' : '禁止下载' }}</span>
          <span class="pill">预览链接 {{ access?.expireAt }}</span>
        </div>
        <div class="chip-list mt-12">
          <span v-for="t in preview.tags" :key="t" class="pill">{{ t }}</span>
          <span class="pill violet">{{ preview.parseEngine }}</span>
        </div>
        <div class="preview-section-title">命中分块预览</div>
        <div class="preview-chunks">
          <div v-for="c in preview.chunkDetails || preview.chunks || []" :key="c.id" class="preview-chunk">
            <div class="flex-between">
              <b>第 {{ c.page }} 页 · {{ c.title }}</b>
              <span class="tiny dim">{{ c.tokens }} tokens</span>
            </div>
            <p>{{ c.content }}</p>
          </div>
        </div>
      </div>
    </el-drawer>

    <!-- 上传弹窗：选择目标知识库、文件类型并粘贴正文，提交后进入解析与索引队列 -->
    <el-dialog v-model="uploadVisible" title="上传知识文档" width="min(560px, 94vw)">
      <el-form label-width="90px">
        <el-form-item label="目标知识库">
          <el-select v-model="uploadForm.kbId" style="width: 100%">
            <el-option v-for="b in bases" :key="b.id" :label="b.name" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档名称"><el-input v-model="uploadForm.name" placeholder="例如：实训室设备保养手册" /></el-form-item>
        <el-form-item label="文件类型">
          <el-select v-model="uploadForm.type" style="width: 100%">
            <el-option v-for="t in ['PDF', 'DOCX', 'PPTX', 'MD', 'XLSX', 'DWG']" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档内容">
          <el-input v-model="uploadForm.content" type="textarea" :rows="6" placeholder="演示环境可直接粘贴正文，系统将自动分块并建立索引" />
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon title="上传后进入解析队列，增量索引通常在 10 秒内生效。" />
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="upload">上传并索引</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { knowledgeApi } from '@/api'

// 页面级加载标记
const loading = ref(true)
// 文档表格加载标记，驱动表格 loading 遮罩
const loadingDocs = ref(false)
// 上传提交标记，驱动上传按钮 loading
const uploading = ref(false)
// 检索请求标记，驱动检索按钮 loading
const searching = ref(false)
// 知识库列表（卡片网格数据源）
const bases = ref<any[]>([])
// 当前筛选条件下的文档列表（表格数据源）
const docs = ref<any[]>([])
// 全量文档列表，用于顶部 KPI 统计
const allDocs = ref<any[]>([])
// 当前选中的知识库 ID，'ALL' 表示全部
const selectedKb = ref('ALL')
// 文档搜索关键词
const keyword = ref('')
// 主区域页签：docs 文档管理 / search 检索测试
const tab = ref('docs')
// 预览抽屉开关
const previewVisible = ref(false)
// 当前预览的文档详情
const preview = ref<any>(null)
// 文档访问策略（水印、是否允许下载、链接有效期）
const access = ref<any>(null)
// 上传弹窗开关
const uploadVisible = ref(false)
// 上传表单：目标知识库、名称、类型与正文
const uploadForm = reactive({ kbId: 'KB-01', name: '', type: 'PDF', content: '' })

// 检索问题输入
const query = ref('')
// 检索范围（知识库），'ALL' 表示全部
const searchKb = ref('ALL')
// 返回条数 Top-K
const topK = ref(5)
// 是否启用向量 + BM25 混合召回
const hybrid = ref(true)
// 是否启用 Rerank 重排
const rerank = ref(true)
// 检索结果（含 rewritten、召回量、耗时、策略与 chunks 列表）
const searchResult = ref<any>(null)
// 空态示例问题，点击可直接发起检索
const samples = ['伺服电机复位失败 AL.32 怎么排查？', '实训课缺勤多少学时不能参加考核？', '护理无菌操作的关键步骤']

// 当前文档列表的分块总数（顶部 KPI）
const totalChunks = computed(() => docs.value.reduce((sum, d) => sum + (d.chunkCount || 0), 0))
// 当前文档列表的平均解析覆盖率，保留一位小数
const avgCoverage = computed(() => {
  if (!docs.value.length) return 0
  return (docs.value.reduce((s, d) => s + (d.coverage || 0), 0) / docs.value.length).toFixed(1)
})

// 数字格式化：超过 1 万折算「x.xw」，否则中文千分位
function formatNum(n: number | undefined) {
  if (!n) return '0'
  return n >= 10000 ? `${(n / 10000).toFixed(1)}w` : n.toLocaleString('zh-CN')
}

// 知识库 ID → 图标主题色映射，未知 ID 返回空串（默认色）
function baseTone(id: string) {
  const map: Record<string, string> = { 'KB-01': '', 'KB-02': 'violet', 'KB-03': 'rose', 'KB-04': 'cyan', 'KB-05': 'amber' }
  return map[id] ?? ''
}

// 初次加载：并发获取知识库与全量文档，再按当前筛选条件加载文档表格
async function loadAll() {
  loading.value = true
  try {
    const [b, d] = await Promise.all([knowledgeApi.bases(), knowledgeApi.documents()])
    bases.value = b
    allDocs.value = d
    await loadDocs()
  } finally {
    loading.value = false
  }
}

// 按知识库与关键词加载文档：仅在非 ALL / 非空时携带对应参数
async function loadDocs() {
  loadingDocs.value = true
  try {
    const params: any = {}
    if (selectedKb.value !== 'ALL') params.kbId = selectedKb.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    docs.value = await knowledgeApi.documents(params)
  } finally {
    loadingDocs.value = false
  }
}

// 点击知识库卡片：再次点击同一个则取消筛选（回到 ALL），随后重新加载文档
function selectBase(id: string) {
  selectedKb.value = selectedKb.value === id ? 'ALL' : id
  loadDocs()
}

// 打开文档预览：先清空旧数据，再按 id 拉取详情并同步访问策略
async function openPreview(row: any) {
  previewVisible.value = true
  preview.value = null
  const detail = await knowledgeApi.document(row.id)
  preview.value = detail
  access.value = detail.access
}

// 重建向量索引：提示进行中 → 请求重建 → 成功后刷新当前文档列表
async function reindex(row: any) {
  ElMessage.info(`正在重建 ${row.name} 的向量索引…`)
  await knowledgeApi.reindex(row.id)
  ElMessage.success('索引重建完成')
  await loadDocs()
}

// 删除文档：二次确认后调用删除接口，并全量刷新（统计与列表都需要更新）
async function removeDoc(row: any) {
  await ElMessageBox.confirm(`确认删除《${row.name}》？删除后引用将失效。`, '删除确认', {
    confirmButtonText: '确认删除',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await knowledgeApi.remove(row.id)
  ElMessage.success('已删除')
  await loadAll()
}

// 打开上传弹窗：默认带入当前筛选的知识库（ALL 时回退到 KB-01）
function openUpload() {
  Object.assign(uploadForm, { kbId: selectedKb.value === 'ALL' ? 'KB-01' : selectedKb.value, name: '', type: 'PDF', content: '' })
  uploadVisible.value = true
}

// 提交上传：名称必填校验 → 调用上传接口 → 关闭弹窗并全量刷新
async function upload() {
  if (!uploadForm.name.trim()) {
    ElMessage.warning('请填写文档名称')
    return
  }
  uploading.value = true
  try {
    await knowledgeApi.upload({ ...uploadForm })
    ElMessage.success('上传成功，已进入索引队列')
    uploadVisible.value = false
    await loadAll()
  } finally {
    uploading.value = false
  }
}

// 执行检索：问题非空校验 → 组装检索参数（空 kbId 表示全部知识库）→ 写入 searchResult
async function runSearch() {
  if (!query.value.trim()) {
    ElMessage.warning('请输入检索问题')
    return
  }
  searching.value = true
  try {
    searchResult.value = await knowledgeApi.search({
      q: query.value.trim(),
      kbId: searchKb.value === 'ALL' ? '' : searchKb.value,
      topK: topK.value,
      hybrid: hybrid.value,
      rerank: rerank.value
    })
  } finally {
    searching.value = false
  }
}

// 挂载时加载知识库与文档
onMounted(loadAll)
</script>

<style scoped>
/* 知识库卡片网格：自适应列数，最小列宽 230px */
.base-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(230px, 1fr));
  gap: 14px;
}
/* 知识库卡片：可点击，选中态加品牌色描边与渐变底色 */
.base-card {
  padding: 16px;
  cursor: pointer;
  border: 1px solid var(--border);
}
.base-card.active {
  border-color: rgba(18, 160, 133, 0.45);
  box-shadow: 0 10px 26px rgba(18, 160, 133, 0.14);
  background: linear-gradient(150deg, rgba(18, 160, 133, 0.06), var(--bg-card) 55%);
}
.base-top {
  display: flex;
  align-items: center;
  gap: 10px;
}
.base-top .icon-tile {
  width: 34px;
  height: 34px;
  font-size: 16px;
  border-radius: 10px;
}
.base-top b {
  font-size: 13.5px;
}
.grow {
  flex: 1;
}
.base-desc {
  margin: 11px 0;
  font-size: 12px;
  line-height: 1.65;
  color: var(--text-2);
  min-height: 40px;
}
.base-nums {
  display: flex;
  gap: 16px;
  padding: 10px 0;
  border-top: 1px dashed var(--border);
}
.base-nums div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.base-nums b {
  font-size: 14px;
}
.base-nums span {
  font-size: 11px;
  color: var(--text-3);
}
.base-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
}
.base-foot .metric-bar {
  flex: 1;
}
.knowledge-main {
  padding: 8px 20px 18px;
}
/* 文件类型徽标：默认灰底，按 .pdf / .docx / .pptx 等后缀覆盖配色 */
.file-badge {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.02em;
  flex: none;
  background: var(--bg-soft);
  color: var(--text-2);
  border: 1px solid var(--border);
}
.file-badge.pdf {
  background: rgba(244, 63, 94, 0.09);
  color: #be123c;
  border-color: rgba(244, 63, 94, 0.16);
}
.file-badge.docx,
.file-badge.md {
  background: rgba(8, 145, 178, 0.1);
  color: #0e7490;
  border-color: rgba(8, 145, 178, 0.18);
}
.file-badge.pptx {
  background: rgba(245, 158, 11, 0.12);
  color: #b45309;
  border-color: rgba(245, 158, 11, 0.2);
}
.file-badge.xlsx {
  background: rgba(18, 160, 133, 0.1);
  color: var(--brand-700);
  border-color: rgba(18, 160, 133, 0.18);
}
.file-badge.dwg {
  background: rgba(109, 94, 248, 0.1);
  color: #5b4be0;
  border-color: rgba(109, 94, 248, 0.18);
}
.file-badge.lg {
  width: 52px;
  height: 52px;
  font-size: 11.5px;
  border-radius: 13px;
}
.min0 {
  min-width: 0;
}
/* 检索测试面板：输入行与参数控制区 */
.search-panel {
  padding: 8px 0 4px;
}
.search-input-row {
  display: flex;
  gap: 10px;
}
.search-controls {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 14px;
}
.search-empty {
  padding: 60px 20px;
  text-align: center;
  color: var(--text-3);
}
.search-empty .el-icon {
  font-size: 42px;
  opacity: 0.4;
}
.search-empty p {
  margin: 12px 0 18px;
  font-size: 13px;
}
.search-empty .pill {
  cursor: pointer;
}
/* 检索摘要条：横向排列关键召回指标 */
.search-summary {
  display: flex;
  align-items: center;
  gap: 26px;
  flex-wrap: wrap;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  margin: 18px 0;
}
.search-summary > div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.search-summary b {
  font-size: 14px;
}
.chunk-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
/* 命中分块卡片：横向排布排名、正文与得分，悬停提升阴影 */
.chunk-card {
  display: flex;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--bg-card);
  transition: box-shadow 0.2s ease;
}
.chunk-card:hover {
  box-shadow: var(--shadow-md);
}
.chunk-rank {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  background: var(--brand-50);
  color: var(--brand-700);
}
.chunk-score {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  flex: none;
}
.chunk-score b {
  font-size: 16px;
  color: var(--brand-600);
}
.chunk-title {
  font-size: 12.5px;
  color: var(--text-2);
  font-weight: 550;
  margin: 7px 0 5px;
}
.chunk-card p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.72;
  color: var(--text-2);
}
.chunk-foot {
  display: flex;
  gap: 22px;
  margin-top: 12px;
}
.score-line {
  display: flex;
  align-items: center;
  gap: 7px;
  width: 220px;
}
.score-line .metric-bar {
  flex: 1;
}
.preview-head {
  display: flex;
  align-items: center;
  gap: 14px;
}
.preview-head h2 {
  margin: 0 0 4px;
  font-size: 19px;
  letter-spacing: -0.02em;
}
/* 预览水印提示条：琥珀底色强调内部资料约束，深色模式单独覆盖 */
.watermark-note {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 16px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--amber-100);
  color: #92400e;
  font-size: 12px;
  border: 1px solid #fde68a;
}
html.dark .watermark-note {
  background: rgba(245, 158, 11, 0.12);
  color: #fcd34d;
  border-color: rgba(245, 158, 11, 0.3);
}
.preview-section-title {
  margin: 22px 0 10px;
  font-size: 13px;
  font-weight: 650;
}
/* 预览分块列表：纵向堆叠的浅底卡片 */
.preview-chunks {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.preview-chunk {
  padding: 14px 16px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--bg-soft);
}
.preview-chunk b {
  font-size: 12.5px;
}
.preview-chunk p {
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.72;
  color: var(--text-2);
}
</style>
