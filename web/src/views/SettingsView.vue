<!--
  系统设置页面（Platform / Settings）
  用途：集中治理平台运行参数，包含平台概览、模型与路由、成员与角色、配置中心与开放密钥五个页签。
  数据来源：systemApi.overview / tenants / users / models / providers / routing / configs / apiKeys 并发加载；systemApi.updateModel 更新模型权重与启停、updateConfig 修改配置、createApiKey 创建密钥。
  主要交互：页签切换、模型权重滑块与启用开关、成员搜索、配置项按前缀分组与修改弹窗、API Key 创建弹窗。
-->
<template>
  <div class="page">
    <!-- 页面头部：刷新按钮 -->
    <PageHeader
      eyebrow="Platform / Settings"
      title="系统设置"
      subtitle="租户、成员、模型路由、配置中心与开放密钥，平台运行参数集中治理。"
    >
      <template #actions>
        <el-button plain @click="loadAll"><el-icon><Refresh /></el-icon> 刷新</el-button>
      </template>
    </PageHeader>

    <!-- KPI 概览：租户、平台成员、接入模型、MCP 工具与环境套数 / 版本 -->
    <div class="mini-stats">
      <div class="mini-stat">
        <span class="ms-icon"><el-icon><OfficeBuilding /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ overview.tenants ?? tenants.length }}</div><div class="ms-label">租户</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon violet"><el-icon><UserFilled /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ compact(overview.users ?? users.length) }}</div><div class="ms-label">平台成员</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon cyan"><el-icon><Cpu /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ overview.models ?? models.length }}</div><div class="ms-label">接入模型</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon amber"><el-icon><SetUp /></el-icon></span>
        <div class="ms-body"><div class="ms-value">{{ overview.tools ?? 0 }}</div><div class="ms-label">MCP 工具</div></div>
      </div>
      <div class="mini-stat">
        <span class="ms-icon rose"><el-icon><CircleCheck /></el-icon></span>
        <div class="ms-body">
          <div class="ms-value">{{ overview.envs?.length ?? 0 }}<small>套环境</small></div>
          <div class="ms-label">版本 v{{ overview.envs?.[0]?.version || '1.0.0' }}</div>
        </div>
      </div>
    </div>

    <div class="card settings-shell section">
      <el-tabs v-model="tab" class="settings-tabs">
        <!-- 页签一：平台概览，环境状态 / 双库适配 / 安全合规 / 授权许可 + 租户卡片 -->
        <el-tab-pane name="overview">
          <template #label><span class="tab-label"><el-icon><DataBoard /></el-icon> 平台概览</span></template>
          <div class="tab-body">
            <div class="overview-grid">
              <div class="card inner-card env-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">环境状态</div>
                    <div class="card-sub">dev / test / pre / prod 四套环境</div>
                  </div>
                  <span class="pill brand">运行中</span>
                </div>
                <div class="env-list">
                  <div v-for="e in overview.envs || []" :key="e.env" class="env-row">
                    <span class="env-name">{{ e.env }}</span>
                    <StatusTag :status="e.status" />
                    <span class="grow" />
                    <span class="tiny dim">{{ e.instances }} 实例</span>
                    <span class="pill">v{{ e.version }}</span>
                  </div>
                </div>
              </div>

              <div class="card inner-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">数据库双库并行</div>
                    <div class="card-sub">MySQL 与达梦 DM8 方言适配</div>
                  </div>
                  <span class="pill cyan">100%</span>
                </div>
                <div class="dialect-list">
                  <div v-for="d in overview.dialects || []" :key="d.name" class="dialect-row">
                    <span class="dialect-icon"><el-icon><Coin /></el-icon></span>
                    <div class="grow">
                      <b>{{ d.name }}</b>
                      <div class="tiny dim">{{ d.status }} · 语法兼容 {{ d.compatibility }}</div>
                    </div>
                    <span class="pill brand">已适配</span>
                  </div>
                </div>
              </div>

              <div class="card inner-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">安全与合规</div>
                    <div class="card-sub">{{ overview.security?.level || '等保三级' }}</div>
                  </div>
                  <span class="pill violet"><el-icon><Lock /></el-icon> 已加固</span>
                </div>
                <div class="secure-list">
                  <div><span class="dim tiny">审计留存</span><b>{{ overview.security?.auditRetentionDays ?? 180 }} 天</b></div>
                  <div><span class="dim tiny">PII 脱敏</span><b>{{ overview.security?.piiMasking ? '开启' : '关闭' }}</b></div>
                  <div><span class="dim tiny">密钥托管</span><b>{{ overview.security?.keyVault || 'Vault' }}</b></div>
                  <div><span class="dim tiny">密钥轮换</span><b>{{ overview.security?.rotationDays ?? 30 }} 天</b></div>
                </div>
              </div>

              <div class="card inner-card license-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">授权许可</div>
                    <div class="card-sub">有效期至 {{ overview.license?.expireAt || '-' }}</div>
                  </div>
                  <span class="pill amber">{{ overview.license?.plan || '企业版' }}</span>
                </div>
                <div class="license-facts">
                  <div><b>{{ overview.license?.maxTenants ?? '-' }}</b><span>租户上限</span></div>
                  <div><b>{{ compact(overview.license?.maxUsers ?? 0) }}</b><span>用户上限</span></div>
                  <div><b>{{ compact(overview.users ?? 0) }}</b><span>已用成员</span></div>
                </div>
              </div>
            </div>

            <div class="tenant-card-grid">
              <!-- 租户卡片：规模指标 + Token 配额使用率进度条 + 组织与状态 -->
              <div v-for="t in tenants" :key="t.id" class="card tenant-card">
                <div class="flex-between">
                  <div class="flex-center gap-10">
                    <span class="tenant-avatar">{{ t.shortName?.slice(0, 1) }}</span>
                    <div>
                      <b>{{ t.name }}</b>
                      <div class="mono dim">{{ t.id }}</div>
                    </div>
                  </div>
                  <span class="pill" :class="planTone(t.plan)">{{ t.plan }}</span>
                </div>
                <div class="tenant-metrics">
                  <div><b>{{ compact(t.students) }}</b><span>学生</span></div>
                  <div><b>{{ compact(t.teachers) }}</b><span>教师</span></div>
                  <div><b>{{ t.userCount }}</b><span>账号</span></div>
                  <div><b>{{ t.agentCount }}</b><span>Agent</span></div>
                </div>
                <!-- 配额进度条：宽度取 min(100, usedPercent)，颜色随 quotaTone 档位变化 -->
                <div class="tenant-quota">
                  <div class="flex-between tiny dim">
                    <span>Token 配额使用率</span>
                    <span>{{ t.usedPercent }}%</span>
                  </div>
                  <div class="metric-bar" :class="quotaTone(t.usedPercent)">
                    <span :style="{ width: `${Math.min(100, t.usedPercent)}%` }" />
                  </div>
                </div>
                <div class="tenant-foot">
                  <span class="mono">{{ t.orgs?.join(' / ') }}</span>
                  <span class="grow" />
                  <StatusTag :status="t.status" />
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 页签二：模型与路由，模型表格 + 供应商健康度 + 路由故障转移 -->
        <el-tab-pane name="models">
          <template #label><span class="tab-label"><el-icon><Cpu /></el-icon> 模型与路由</span></template>
          <div class="tab-body">
            <div class="card inner-card">
              <div class="card-head">
                <div>
                  <div class="card-title">模型接入</div>
                  <div class="card-sub">私有化部署与公有云模型统一托管，权重决定流量分配</div>
                </div>
                <span class="pill brand">{{ models.filter((m: any) => m.enabled).length }} / {{ models.length }} 启用</span>
              </div>
              <el-table :data="models" row-key="id">
                <el-table-column label="模型" min-width="230">
                  <template #default="{ row }">
                    <div class="flex-center gap-10">
                      <span class="model-avatar" :class="row.vendor === '阿里云' ? 'amber' : row.vendor === 'OpenAI' ? 'violet' : 'cyan'">
                        {{ row.vendor?.slice(0, 1) }}
                      </span>
                      <div>
                        <b>{{ row.name }}</b>
                        <div class="mono dim">{{ row.id }}</div>
                      </div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="vendor" label="供应商" width="100" />
                <el-table-column label="部署" width="120">
                  <template #default="{ row }"><span class="pill">{{ row.deployment }}</span></template>
                </el-table-column>
                <el-table-column label="上下文" width="100" align="right">
                  <template #default="{ row }">{{ compact(row.contextWindow) }}</template>
                </el-table-column>
                <el-table-column label="价格（入/出）" width="140" align="right">
                  <template #default="{ row }"><span class="tiny">{{ row.inputPrice }} / {{ row.outputPrice }}</span></template>
                </el-table-column>
                <el-table-column label="P95 / 错误率" width="140">
                  <template #default="{ row }">
                    <div class="tiny">{{ row.latencyP95 }}ms</div>
                    <div class="tiny" :class="row.errorRate > 0.02 ? 'bad' : 'dim'">{{ (row.errorRate * 100).toFixed(1) }}%</div>
                  </template>
                </el-table-column>
                <el-table-column label="今日调用" width="108" align="right">
                  <template #default="{ row }">{{ compact(row.todayCalls) }}</template>
                </el-table-column>
                <!-- 权重滑块：拖动结束（change）时提交，作为流量分配比例 -->
                <el-table-column label="权重" width="150">
                  <template #default="{ row }">
                    <el-slider
                      v-model="row.weight"
                      :min="0"
                      :max="100"
                      size="small"
                      :show-tooltip="false"
                      @change="(v: number) => saveModel(row, { weight: v })"
                    />
                  </template>
                </el-table-column>
                <!-- 启用开关：切换即提交 enabled，失败由 saveModel 统一提示并重载 -->
                <el-table-column label="启用" width="80">
                  <template #default="{ row }">
                    <el-switch v-model="row.enabled" @change="saveModel(row, { enabled: row.enabled })" />
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="96">
                  <template #default="{ row }"><StatusTag :status="row.status" /></template>
                </el-table-column>
              </el-table>
            </div>

            <div class="split-grid">
              <div class="card inner-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">供应商</div>
                    <div class="card-sub">区域、端点与健康度</div>
                  </div>
                </div>
                <div class="provider-list">
                  <div v-for="p in providers" :key="p.id" class="provider-row">
                    <span class="provider-icon"><el-icon><Cloudy /></el-icon></span>
                    <div class="grow">
                      <div class="flex-between">
                        <b>{{ p.name }}</b>
                        <StatusTag :status="p.status" />
                      </div>
                      <div class="mono tiny dim">{{ p.endpoint }}</div>
                      <div class="provider-meta">
                        <span>{{ p.type }} · {{ p.region }}</span>
                        <span class="grow" />
                        <span>{{ p.latencyP95 }}ms</span>
                        <span :class="p.errorRate > 0.02 ? 'bad' : ''">错误率 {{ (p.errorRate * 100).toFixed(1) }}%</span>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <div class="card inner-card">
                <div class="card-head">
                  <div>
                    <div class="card-title">路由与故障转移</div>
                    <div class="card-sub">权重轮询 + 错误率熔断</div>
                  </div>
                  <span class="pill brand">自动降级</span>
                </div>
                <div class="routing-list">
                  <div v-for="(r, i) in routing" :key="r.model" class="routing-row">
                    <span class="route-rank" :class="{ top: i === 0 }">{{ i + 1 }}</span>
                    <div class="grow">
                      <div class="flex-between">
                        <b>{{ r.name }}</b>
                        <span class="pill" :class="r.enabled ? 'brand' : 'rose'">{{ r.enabled ? '参与路由' : '已熔断' }}</span>
                      </div>
                      <div class="route-meta">
                        <span>权重 {{ r.weight }}%</span>
                        <span>{{ r.latencyP95 }}ms</span>
                        <span :class="r.errorRate > 0.02 ? 'bad' : ''">错误率 {{ (r.errorRate * 100).toFixed(1) }}%</span>
                        <span class="grow" />
                        <span class="tiny dim">{{ r.failover ? '故障转移：是' : '故障转移：否' }}</span>
                      </div>
                      <div class="metric-bar" :class="r.enabled ? 'violet' : 'rose'">
                        <span :style="{ width: `${r.weight}%` }" />
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 页签三：成员与角色，支持姓名 / 账号 / 组织搜索 -->
        <el-tab-pane name="users">
          <template #label><span class="tab-label"><el-icon><UserFilled /></el-icon> 成员与角色</span></template>
          <div class="tab-body">
            <div class="card inner-card">
              <div class="table-toolbar">
                <div>
                  <div class="card-title">平台成员</div>
                  <div class="card-sub">RBAC 角色：平台管理员 / 运营 / 教师 / 学生</div>
                </div>
                <el-input v-model="userKeyword" placeholder="搜索姓名、账号或组织" clearable style="width: 240px">
                  <template #prefix><el-icon><Search /></el-icon></template>
                </el-input>
              </div>
              <el-table :data="filteredUsers" row-key="id">
                <el-table-column label="成员" min-width="200">
                  <template #default="{ row }">
                    <div class="flex-center gap-10">
                      <span class="user-avatar" :class="roleTone(row.role)">{{ row.avatar }}</span>
                      <div>
                        <b>{{ row.name }}</b>
                        <div class="mono dim">{{ row.username }}</div>
                      </div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="角色" width="116">
                  <template #default="{ row }"><span class="pill" :class="rolePill(row.role)">{{ row.roleName }}</span></template>
                </el-table-column>
                <el-table-column prop="tenantName" label="租户" min-width="150" />
                <el-table-column prop="org" label="组织" min-width="170" />
                <el-table-column label="联系方式" min-width="200">
                  <template #default="{ row }">
                    <div class="tiny">{{ row.email }}</div>
                    <div class="tiny dim mono">{{ row.phone }}</div>
                  </template>
                </el-table-column>
                <el-table-column label="30 日登录" width="100" align="right">
                  <template #default="{ row }">{{ row.loginCount30d }} 次</template>
                </el-table-column>
                <el-table-column prop="lastLoginAt" label="最近登录" width="150" />
                <el-table-column label="状态" width="96">
                  <template #default="{ row }"><StatusTag :status="row.status" /></template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-tab-pane>

        <!-- 页签四：配置中心，配置项按 key 前缀分组，支持搜索与逐项修改 -->
        <el-tab-pane name="configs">
          <template #label><span class="tab-label"><el-icon><Setting /></el-icon> 配置中心</span></template>
          <div class="tab-body">
            <div class="card inner-card">
              <div class="table-toolbar">
                <div>
                  <div class="card-title">运行参数</div>
                  <div class="card-sub">修改后即时生效，操作全部写入审计日志</div>
                </div>
                <el-input v-model="configKeyword" placeholder="搜索配置项" clearable style="width: 240px">
                  <template #prefix><el-icon><Search /></el-icon></template>
                </el-input>
              </div>
              <!-- 配置分组：每组一个可折叠视觉区块（当前为常显），仅渲染搜索结果命中的项 -->
              <div class="config-groups">
                <div v-for="group in configGroups" :key="group.name" class="config-group">
                  <div class="config-group-head">
                    <span class="config-dot" />
                    <b>{{ group.name }}</b>
                    <span class="pill">{{ group.items.length }}</span>
                  </div>
                  <div class="config-list">
                    <div v-for="c in group.items" :key="c.key" class="config-row">
                      <div class="config-main">
                        <div class="mono config-key">{{ c.key }}</div>
                        <div class="tiny dim">{{ c.description }}</div>
                      </div>
                      <span class="pill">{{ c.env }}</span>
                      <span class="pill violet">{{ c.type }}</span>
                      <span class="config-value mono">{{ c.value }}</span>
                      <span class="tiny dim config-time">{{ c.updatedAt }}</span>
                      <el-button text size="small" type="primary" @click="openConfig(c)">修改</el-button>
                    </div>
                  </div>
                </div>
                <div v-if="!configGroups.length" class="empty">未找到匹配的配置项</div>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 页签五：开放密钥，供外部应用按 scope 最小授权调用 -->
        <el-tab-pane name="apikeys">
          <template #label><span class="tab-label"><el-icon><Key /></el-icon> 开放密钥</span></template>
          <div class="tab-body">
            <div class="card inner-card">
              <div class="table-toolbar">
                <div>
                  <div class="card-title">API Key</div>
                  <div class="card-sub">供教务系统、仿真平台等外部应用调用，按 scope 最小授权</div>
                </div>
                <el-button type="primary" @click="openKey"><el-icon><Plus /></el-icon> 创建密钥</el-button>
              </div>
              <div class="key-list">
                <div v-for="k in apiKeys" :key="k.id" class="key-card">
                  <div class="flex-between">
                    <div class="flex-center gap-10">
                      <span class="key-icon"><el-icon><Key /></el-icon></span>
                      <div>
                        <b>{{ k.name }}</b>
                        <div class="mono dim">{{ k.id }} · {{ k.prefix }}••••••••</div>
                      </div>
                    </div>
                    <StatusTag :status="k.status" />
                  </div>
                  <div class="chip-list mt-12">
                    <span v-for="s in k.scopes" :key="s" class="pill violet">{{ s }}</span>
                  </div>
                  <div class="key-metrics">
                    <div><span class="dim tiny">30 日调用</span><b>{{ compact(k.calls30d) }}</b></div>
                    <div><span class="dim tiny">最近使用</span><b class="tiny">{{ k.lastUsedAt }}</b></div>
                    <div><span class="dim tiny">创建时间</span><b class="tiny">{{ k.createdAt }}</b></div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 修改配置弹窗：布尔型用开关、db.dialect 用下拉、其余用输入框 -->
    <el-dialog v-model="configVisible" title="修改配置" width="min(480px, 94vw)">
      <el-form label-width="90px">
        <el-form-item label="配置项"><el-input :model-value="configForm.key" disabled /></el-form-item>
        <el-form-item label="说明"><el-input :model-value="configForm.description" disabled /></el-form-item>
        <el-form-item label="配置值">
          <el-switch v-if="configForm.type === 'boolean'" v-model="configForm.boolValue" />
          <el-select v-else-if="configForm.key === 'db.dialect'" v-model="configForm.value" style="width: 100%">
            <el-option label="MySQL" value="mysql" />
            <el-option label="达梦 DM8" value="dm" />
          </el-select>
          <el-input v-else v-model="configForm.value" />
        </el-form-item>
      </el-form>
      <div class="config-note">
        <el-icon><InfoFilled /></el-icon>
        <span>配置变更立即生效并记录审计；涉及限流与模型路由的参数建议在低峰期调整。</span>
      </div>
      <template #footer>
        <el-button @click="configVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>

    <!-- 创建 API Key 弹窗：填写应用名并多选授权范围，密钥仅创建时展示一次 -->
    <el-dialog v-model="keyVisible" title="创建 API Key" width="min(480px, 94vw)">
      <el-form label-width="86px">
        <el-form-item label="应用名称"><el-input v-model="keyForm.name" placeholder="例如：教务系统集成" /></el-form-item>
        <el-form-item label="授权范围">
          <el-select v-model="keyForm.scopes" multiple style="width: 100%" placeholder="选择 scope">
            <el-option v-for="s in scopeOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
      </el-form>
      <div class="config-note">
        <el-icon><Warning /></el-icon>
        <span>密钥仅在创建时展示一次，请妥善保存到调用方的密钥管理系统中。</span>
      </div>
      <template #footer>
        <el-button @click="keyVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createKey">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { systemApi } from '@/api'

// 当前页签：overview / models / users / configs / apikeys
const tab = ref('overview')
// 保存中标记（配置与密钥弹窗共用）
const saving = ref(false)
// 平台概览：环境、方言、安全策略与授权许可
const overview = ref<any>({ envs: [], dialects: [], security: {}, license: {} })
// 租户列表
const tenants = ref<any[]>([])
// 平台成员列表
const users = ref<any[]>([])
// 接入模型列表
const models = ref<any[]>([])
// 模型供应商列表
const providers = ref<any[]>([])
// 路由与故障转移配置
const routing = ref<any[]>([])
// 运行配置项列表
const configs = ref<any[]>([])
// 开放 API Key 列表
const apiKeys = ref<any[]>([])
// 成员搜索关键词
const userKeyword = ref('')
// 配置项搜索关键词
const configKeyword = ref('')
// 修改配置弹窗开关
const configVisible = ref(false)
// 创建密钥弹窗开关
const keyVisible = ref(false)
// 配置表单：键、说明、类型、字符串值、布尔值
const configForm = reactive({ key: '', description: '', type: 'string', value: '', boolValue: false })
// 密钥表单：应用名称与授权范围
const keyForm = reactive({ name: '', scopes: [] as string[] })
// 可授权的 scope 枚举
const scopeOptions = ['chat:write', 'kb:read', 'kb:write', 'tools:invoke', 'eval:read']

// 配置 key 前缀 → 中文分组名，用于配置中心分组展示
const groupNames: Record<string, string> = {
  ratelimit: '限流与容量',
  runtime: 'Agent 运行时',
  rag: '检索增强',
  guardrail: '安全护栏',
  cache: '缓存策略',
  db: '数据库',
  model: '模型路由'
}

// 成员筛选：关键词命中姓名、账号、组织或租户名
const filteredUsers = computed(() =>
  users.value.filter((u) => {
    const kw = userKeyword.value.trim().toLowerCase()
    return !kw || `${u.name} ${u.username} ${u.org} ${u.tenantName}`.toLowerCase().includes(kw)
  })
)

// 配置分组：先按关键词过滤，再以 key 的第一段（如 ratelimit）归类，最后转成数组便于 v-for
const configGroups = computed(() => {
  const kw = configKeyword.value.trim().toLowerCase()
  const map = new Map<string, any[]>()
  configs.value
    .filter((c) => !kw || `${c.key} ${c.description}`.toLowerCase().includes(kw))
    .forEach((c) => {
      const prefix = String(c.key).split('.')[0]
      const name = groupNames[prefix] || '其他参数'
      if (!map.has(name)) map.set(name, [])
      map.get(name)!.push(c)
    })
  return Array.from(map.entries()).map(([name, items]) => ({ name, items }))
})

// 大数字压缩：百万级 M、千级 k，便于 KPI 与表格展示
function compact(v: any) {
  const n = Number(v || 0)
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(2) + 'M'
  if (n >= 1000) return (n / 1000).toFixed(1) + 'k'
  return String(n)
}
// 租户套餐 → 标签色
function planTone(plan: string) {
  return { 企业版: 'violet', 旗舰版: 'amber', 标准版: 'cyan', 试用版: '' }[plan] || ''
}
// 配额使用率 → 颜色档位：≥90% 红、≥70% 琥珀、其余紫
function quotaTone(p: number) {
  if (p >= 90) return 'rose'
  if (p >= 70) return 'amber'
  return 'violet'
}
// 成员角色 → 头像主题色
function roleTone(role: string) {
  return { admin: 'rose', operator: 'violet', teacher: 'cyan', student: '' }[role] || ''
}
// 成员角色 → 标签色
function rolePill(role: string) {
  return { admin: 'rose', operator: 'violet', teacher: 'cyan', student: 'brand' }[role] || ''
}

// 并发加载设置页全部数据（概览 / 租户 / 成员 / 模型 / 供应商 / 路由 / 配置 / 密钥）
async function loadAll() {
  const [ov, ts, us, ms, ps, rs, cs, ks] = await Promise.all([
    systemApi.overview(),
    systemApi.tenants(),
    systemApi.users(),
    systemApi.models(),
    systemApi.providers(),
    systemApi.routing(),
    systemApi.configs(),
    systemApi.apiKeys()
  ])
  overview.value = ov
  tenants.value = ts
  users.value = us
  models.value = ms
  providers.value = ps
  routing.value = rs
  configs.value = cs
  apiKeys.value = ks
}

// 保存模型改动（权重或启用状态）：成功后按 patch 内容给出对应提示；失败提示并重载数据回滚 UI
async function saveModel(row: any, patch: any) {
  try {
    await systemApi.updateModel(row.id, patch)
    ElMessage.success(`已更新 ${row.name} 的${patch.enabled !== undefined ? '启用状态' : '流量权重'}`)
  } catch (e) {
    ElMessage.error('更新失败')
    await loadAll()
  }
}

// 打开配置修改弹窗：回填配置项，并把字符串 'true' 转为布尔供开关使用
function openConfig(c: any) {
  Object.assign(configForm, {
    key: c.key,
    description: c.description,
    type: c.type,
    value: c.value,
    boolValue: String(c.value) === 'true'
  })
  configVisible.value = true
}

// 保存配置：布尔型先转回字符串；提交成功后关闭弹窗并只刷新配置列表
async function saveConfig() {
  saving.value = true
  try {
    const value = configForm.type === 'boolean' ? String(configForm.boolValue) : configForm.value
    await systemApi.updateConfig(configForm.key, value)
    ElMessage.success('配置已更新并生效')
    configVisible.value = false
    configs.value = await systemApi.configs()
  } finally {
    saving.value = false
  }
}

// 打开创建密钥弹窗：重置表单
function openKey() {
  Object.assign(keyForm, { name: '', scopes: [] })
  keyVisible.value = true
}

// 创建密钥：应用名与授权范围双重校验 → 提交 → 提示仅展示一次的前缀 → 刷新密钥列表
async function createKey() {
  if (!keyForm.name.trim()) {
    ElMessage.warning('请填写应用名称')
    return
  }
  if (!keyForm.scopes.length) {
    ElMessage.warning('请至少选择一个授权范围')
    return
  }
  saving.value = true
  try {
    const created = await systemApi.createApiKey({ ...keyForm })
    ElMessage.success(`密钥已创建：${created.prefix}••••••••（仅展示一次）`)
    keyVisible.value = false
    apiKeys.value = await systemApi.apiKeys()
  } finally {
    saving.value = false
  }
}

// 挂载时加载设置页数据
onMounted(loadAll)
</script>

<style scoped>
.grow {
  flex: 1;
}
/* 设置外壳：统一内边距并裁切溢出，内部由页签承载各分区 */
.settings-shell {
  padding: 6px 22px 24px;
  overflow: hidden;
}
/* 页签头部：加高便于放置图标 + 文案 */
.settings-tabs :deep(.el-tabs__header) {
  margin-bottom: 18px;
}
.settings-tabs :deep(.el-tabs__nav-wrap::after) {
  height: 1px;
  background: var(--border);
}
.settings-tabs :deep(.el-tabs__item) {
  height: 52px;
  font-size: 13px;
  font-weight: 550;
  color: var(--text-2);
}
.settings-tabs :deep(.el-tabs__item.is-active) {
  color: var(--brand-600);
}
/* 页签标签：图标与文字横向居中对齐 */
.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.tab-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
/* 概览四宫格：两列布局 */
.overview-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
/* 内嵌卡片：去掉外层阴影，避免与 settings-shell 卡片叠加 */
.inner-card {
  box-shadow: none;
  background: var(--bg-card);
}
.inner-card:hover {
  box-shadow: none;
}
/* 环境 / 方言列表：浅底行卡片纵向排列 */
.env-list,
.dialect-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 20px 18px;
}
.env-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.env-name {
  width: 52px;
  font-family: var(--font-mono);
  font-size: 11.5px;
  font-weight: 700;
  text-transform: uppercase;
  color: var(--brand-700);
}
.dialect-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.dialect-icon {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--cyan-100);
  color: #0e7490;
  font-size: 14px;
}
.dialect-row b {
  font-size: 12px;
}
/* 安全合规事实项：两列小卡片 */
.secure-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  padding: 14px 20px 18px;
}
.secure-list div {
  padding: 11px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.secure-list b {
  font-size: 13px;
}
/* 授权许可三项：琥珀渐变底强调额度信息 */
.license-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  padding: 16px 20px 20px;
}
.license-facts div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px;
  border-radius: 11px;
  background: linear-gradient(160deg, rgba(245, 158, 11, 0.08), var(--bg-soft));
  border: 1px solid var(--border);
}
.license-facts b {
  font-size: 18px;
  letter-spacing: -0.02em;
}
.license-facts span {
  font-size: 10.5px;
  color: var(--text-3);
}
/* 租户卡片网格：两列，卡片悬停加浅阴影 */
.tenant-card-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.tenant-card {
  padding: 16px 18px;
  box-shadow: none;
}
.tenant-card:hover {
  box-shadow: var(--shadow-sm);
}
.tenant-avatar {
  width: 38px;
  height: 38px;
  flex: none;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
}
.tenant-card b {
  font-size: 13px;
}
/* 租户规模指标：四列居中，上下虚线分隔 */
.tenant-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  margin: 12px 0;
  padding: 10px 0;
  border-top: 1px dashed var(--border);
  border-bottom: 1px dashed var(--border);
}
.tenant-metrics div {
  text-align: center;
}
.tenant-metrics b {
  display: block;
  font-size: 15px;
  letter-spacing: -0.02em;
}
.tenant-metrics span {
  font-size: 10px;
  color: var(--text-3);
}
/* 租户配额进度条：与上方文案留出间距 */
.tenant-quota .metric-bar {
  margin-top: 6px;
}
.tenant-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  font-size: 10.5px;
  color: var(--text-3);
}
.tenant-foot .mono {
  font-size: 10.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 60%;
}
/* 模型头像：默认青色，amber / violet 覆盖供应商配色 */
.model-avatar {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0891b2, #67e8f9);
}
.model-avatar.amber {
  background: linear-gradient(135deg, #b45309, #fbbf24);
}
.model-avatar.violet {
  background: linear-gradient(135deg, #6d5ef8, #a78bfa);
}
/* 供应商 + 路由双栏：等宽两列 */
.split-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-items: start;
}
.provider-list,
.routing-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 20px 18px;
}
.provider-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 11px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.provider-icon {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--violet-100);
  color: #5b4be0;
  font-size: 14px;
}
.provider-row b {
  font-size: 12px;
}
.provider-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
  font-size: 10.5px;
  color: var(--text-3);
}
.routing-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 11px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.route-rank {
  width: 22px;
  height: 22px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 7px;
  font-size: 11px;
  font-weight: 700;
  color: var(--text-3);
  background: var(--bg-card);
  border: 1px solid var(--border);
}
.route-rank.top {
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
  border-color: transparent;
}
.routing-row b {
  font-size: 12px;
}
.route-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 4px 0 7px;
  font-size: 10.5px;
  color: var(--text-3);
}
.routing-row .metric-bar {
  height: 5px;
}
.user-avatar {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #0e7c66, #34d3a3);
}
.user-avatar.violet {
  background: linear-gradient(135deg, #6d5ef8, #a78bfa);
}
.user-avatar.cyan {
  background: linear-gradient(135deg, #0891b2, #67e8f9);
}
.user-avatar.rose {
  background: linear-gradient(135deg, #f43f5e, #fb923c);
}
.bad {
  color: #be123c;
}
/* 配置分组容器：纵向堆叠，每组为独立圆角区块 */
.config-groups {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.config-group {
  border: 1px solid var(--border);
  border-radius: 14px;
  overflow: hidden;
}
.config-group-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 11px 16px;
  background: var(--bg-soft);
  border-bottom: 1px solid var(--border);
  font-size: 12.5px;
}
.config-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--brand-500);
  box-shadow: 0 0 0 3px rgba(18, 160, 133, 0.14);
}
.config-list {
  display: flex;
  flex-direction: column;
}
/* 单条配置行：横向排布键值、类型、环境与修改按钮 */
.config-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 16px;
  border-bottom: 1px dashed var(--border);
}
.config-row:last-child {
  border-bottom: none;
}
.config-main {
  flex: 1;
  min-width: 0;
}
.config-key {
  font-size: 11.5px;
  font-weight: 650;
  color: var(--text-1);
  margin-bottom: 2px;
}
.config-value {
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  color: var(--brand-700);
}
.config-time {
  width: 118px;
  text-align: right;
  flex: none;
}
/* API Key 卡片网格：两列 */
.key-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  padding-top: 4px;
}
.key-card {
  border: 1px solid var(--border);
  border-radius: 14px;
  padding: 15px 16px;
  background: var(--bg-card);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.key-card:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
}
.key-icon {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--violet-100);
  color: #5b4be0;
  font-size: 15px;
}
.key-card b {
  font-size: 12.5px;
}
.key-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-top: 12px;
  padding-top: 11px;
  border-top: 1px dashed var(--border);
}
.key-metrics div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.key-metrics b {
  font-size: 13px;
}
/* 弹窗内提示条：虚线边框 + 浅底 */
.config-note {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px dashed var(--border-strong);
  font-size: 11.5px;
  color: var(--text-2);
  line-height: 1.6;
}
/* 响应式：1200px 以下概览 / 双栏 / 租户 / 密钥网格统一改为单列 */
@media (max-width: 1200px) {
  .overview-grid,
  .split-grid,
  .tenant-card-grid,
  .key-list {
    grid-template-columns: 1fr;
  }
}
</style>
