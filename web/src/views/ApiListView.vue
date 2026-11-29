<!--
  API 列表页（可观测性下钻）
  用途：展示服务下的真实端点目录与指标（RPM / 慢请求 / 成功率 / 错误率），支持搜索、排序与 Top N。
  数据来源：observabilityApi.serviceApis(name, params)，端点目录与指标均来自 SkyWalking OAP。
  入口：服务详情的「API 列表」、深色拓扑节点面板的「API 拓扑」。
-->
<template>
  <div class="page">
    <PageHeader
      eyebrow="Observability / API"
      :title="`${serviceName || '服务'} · API 列表`"
      :subtitle="`SkyWalking OAP 端点目录 · 共 ${data.total || 0} 个端点${data.updatedAt ? ' · 更新于 ' + data.updatedAt : ''}`"
    >
      <template #actions>
        <el-button plain @click="goService"><el-icon><ArrowLeft /></el-icon> 服务详情</el-button>
        <el-button type="primary" plain @click="load"><el-icon><Refresh /></el-icon> 刷新</el-button>
      </template>
    </PageHeader>

    <!-- 工具栏：搜索 / 排序 / 方向 / Top N -->
    <div class="card filter-bar section">
      <el-input v-model="keyword" placeholder="搜索 API 名称，如 /api/v1/auth/me" clearable style="width: 320px" @keyup.enter="load">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-select v-model="sortBy" style="width: 150px" @change="load">
        <el-option label="按平均耗时" value="respTime" />
        <el-option label="按 RPM" value="rpm" />
        <el-option label="按成功率" value="sla" />
      </el-select>
      <el-select v-model="order" style="width: 120px" @change="load">
        <el-option label="倒序" value="DES" />
        <el-option label="正序" value="ASC" />
      </el-select>
      <el-select v-model="topN" style="width: 120px" @change="load">
        <el-option label="Top 20" :value="20" />
        <el-option label="Top 50" :value="50" />
        <el-option label="Top 100" :value="100" />
        <el-option label="Top 200" :value="200" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <span class="grow" />
      <span class="pill">指标缺失的端点排在最后</span>
    </div>

    <div v-if="loading" class="card card-pad empty">正在查询 SkyWalking OAP…</div>
    <div v-else-if="!data.found" class="card card-pad empty-block">
      <el-icon class="empty-icon"><Warning /></el-icon>
      <b>暂无数据</b>
      <p>{{ data.noDataReason || 'SkyWalking OAP 未返回该服务的端点' }}</p>
    </div>
    <div v-else class="card">
      <el-table :data="data.rows || []" row-key="id" @row-click="openDependency">
        <el-table-column label="方法" width="92">
          <template #default="{ row }"><span class="method-pill" :class="row.method?.toLowerCase()">{{ row.method }}</span></template>
        </el-table-column>
        <el-table-column label="API" min-width="360">
          <template #default="{ row }"><span class="mono api-name" :title="row.name">{{ row.name }}</span></template>
        </el-table-column>
        <el-table-column label="RPM" width="120" align="right">
          <template #default="{ row }">{{ fmt(row.rpm, 1) }}</template>
        </el-table-column>
        <el-table-column label="平均耗时" width="130" align="right">
          <template #default="{ row }">{{ fmt(row.respTime, 0) }} ms</template>
        </el-table-column>
        <el-table-column label="成功率" width="120" align="right">
          <template #default="{ row }">
            <span :class="Number(row.sla) < 99 ? 'warn-text' : ''">{{ fmt(row.sla, 2) }}%</span>
          </template>
        </el-table-column>
        <el-table-column label="错误率" width="120" align="right">
          <template #default="{ row }">
            <span :class="Number(row.errorRate) > 0 ? 'bad-text' : ''">{{ fmt(row.errorRate, 2) }}%</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click.stop="openDependency(row)">API 依赖</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!(data.rows || []).length" class="empty">窗口内暂无端点数据</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { observabilityApi } from '@/api'

const route = useRoute()
const router = useRouter()
const serviceName = computed(() => String(route.params.name || ''))
const data = ref<any>({ found: false, rows: [], total: 0 })
const loading = ref(false)
const keyword = ref('')
const sortBy = ref('respTime')
const order = ref('DES')
const topN = ref(20)

// 查询 API 列表
async function load() {
  if (!serviceName.value) return
  loading.value = true
  try {
    data.value = (await observabilityApi.serviceApis(serviceName.value, {
      keyword: keyword.value,
      sortBy: sortBy.value,
      order: order.value,
      topN: topN.value
    })) || { found: false, rows: [], total: 0 }
  } catch {
    data.value = { found: false, rows: [], total: 0, noDataReason: 'API 列表查询失败，请确认 SkyWalking OAP 可用' }
  } finally {
    loading.value = false
  }
}

// 打开 API 依赖拓扑
function openDependency(row: any) {
  if (!row?.id) return
  router.push({ path: '/observability/api-dependency', query: { endpointId: row.id, service: serviceName.value } })
}

// 返回服务详情
function goService() {
  router.push(`/observability/services/${encodeURIComponent(serviceName.value)}`)
}

// 数字格式化
function fmt(value: any, digits: number) {
  if (value === null || value === undefined || value === '' || Number.isNaN(Number(value))) return '—'
  return Number(value).toFixed(digits)
}

onMounted(load)
</script>

<style scoped>
.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 14px 18px;
}
.grow { flex: 1 1 auto; }
.empty-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 56px 20px;
  text-align: center;
  color: var(--text-3);
}
.empty-icon { font-size: 34px; color: var(--amber-500, #d97706); }
.method-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 6px;
  font-size: 10.5px;
  font-weight: 650;
  color: var(--text-2);
  background: var(--bg-soft);
}
.method-pill.get { color: #0e7490; background: var(--cyan-100, #cffafe); }
.method-pill.post { color: #15803d; background: #dcfce7; }
.method-pill.put { color: #a16207; background: #fef3c7; }
.method-pill.delete { color: #be123c; background: #ffe4e6; }
.api-name { word-break: break-all; }
.bad-text { color: #e11d48; }
.warn-text { color: #d97706; }
</style>
