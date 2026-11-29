/**
 * 后端业务接口集合：
 * 按领域对 REST 接口做分组封装（鉴权、总览、Agent、Prompt、知识库、工具、记忆、评测、成本、审计、
 * 可观测性、对话、系统设置、学情、实训、备课、组卷、学习路径）。
 * 各方法均复用 http.ts 的请求语法糖，返回后端 result.data。
 */
import { get, post, put, del } from './http'

/** 鉴权相关接口：登录、当前用户、登出、公开摘要 */
export const authApi = {
  /** 账号密码登录，返回 token / user / menus */
  login: (username: string, password: string) => post('/auth/login', { username, password }),
  /** 获取当前登录用户信息与菜单 */
  me: () => get('/auth/me'),
  /** 退出登录 */
  logout: () => post('/auth/logout'),
  /** 登录页展示的平台公开摘要 */
  summary: () => get('/auth/public-summary')
}

/** 运营总览接口 */
export const dashboardApi = {
  /** 获取近 days 天的总览指标（KPI、趋势、告警等） */
  overview: (days = 14) => get('/dashboard/overview', { days })
}

/** Agent 管理接口 */
export const agentApi = {
  /** Agent 列表（支持分页 / 关键字等查询参数） */
  list: (params?: any) => get('/agents', params),
  /** Agent 统计信息 */
  stats: () => get('/agents/stats'),
  /** Agent 详情 */
  detail: (id: string) => get(`/agents/${id}`),
  /** Agent 关联的工具列表 */
  tools: (id: string) => get(`/agents/${id}/tools`),
  /** 新建 Agent */
  create: (body: any) => post('/agents', body),
  /** 更新 Agent 配置 */
  update: (id: string, body: any) => put(`/agents/${id}`, body),
  /** 发布 Agent */
  publish: (id: string) => post(`/agents/${id}/publish`)
}

/** Prompt 中心接口：模板、版本、灰度发布与回滚 */
export const promptApi = {
  /** Prompt 模板列表 */
  list: () => get('/prompts'),
  /** Prompt 下拉选项（供其他页面复用） */
  options: () => get('/prompts/options'),
  /** Prompt 详情 */
  detail: (id: string) => get(`/prompts/${id}`),
  /** 保存新版本 */
  saveVersion: (id: string, body: any) => post(`/prompts/${id}/versions`, body),
  /** 发布指定版本（可用于灰度） */
  publish: (id: string, body: any) => post(`/prompts/${id}/publish`, body),
  /** 回滚到指定版本 */
  rollback: (id: string, version: string) => post(`/prompts/${id}/rollback`, { version }),
  /** 对比两个版本的差异 */
  diff: (id: string, from: string, to: string) => get(`/prompts/${id}/diff`, { from, to })
}

/** 知识库接口：文档入库、检索与预览 */
export const knowledgeApi = {
  /** 知识库列表 */
  bases: () => get('/knowledge/bases'),
  /** 文档列表（支持筛选参数） */
  documents: (params?: any) => get('/knowledge/documents', params),
  /** 文档详情 */
  document: (id: string) => get(`/knowledge/documents/${id}`),
  /** 文档下拉选项 */
  docOptions: () => get('/knowledge/doc-options'),
  /** 上传 / 创建文档 */
  upload: (body: any) => post('/knowledge/documents', body),
  /** 重新索引指定文档 */
  reindex: (id: string) => post(`/knowledge/documents/${id}/reindex`),
  /** 删除文档 */
  remove: (id: string) => del(`/knowledge/documents/${id}`),
  /** 混合检索（query 等参数） */
  search: (params: any) => get('/knowledge/search', params),
  /** 文档片段预览 */
  preview: (docId: string) => get(`/knowledge/preview/${docId}`)
}

/** MCP 工具接口：服务列表、调用记录、审批与权限 */
export const toolApi = {
  /** MCP Server 列表 */
  servers: () => get('/tools/servers'),
  /** 工具列表 */
  list: (params?: any) => get('/tools', params),
  /** 工具统计 */
  stats: () => get('/tools/stats'),
  /** 工具调用记录 */
  invocations: () => get('/tools/invocations'),
  /** 待人工审批（HITL）列表 */
  approvals: () => get('/tools/approvals'),
  /** 审批通过 / 驳回 */
  approve: (id: string, approved: boolean) => post(`/tools/approvals/${id}/approve`, { approved }),
  /** 启用 / 停用工具 */
  toggle: (id: string, enabled: boolean) => put(`/tools/${id}/toggle`, { enabled }),
  /** 调试调用工具 */
  invoke: (id: string, args: any) => post(`/tools/${id}/invoke`, { args }),
  /** 工具权限矩阵 */
  permissions: () => get('/tools/permissions'),
  /** 更新工具权限配置 */
  setPermission: (body: any) => put('/tools/permissions', body)
}

/** 记忆中心接口 */
export const memoryApi = {
  /** 记忆条目列表 */
  list: (params?: any) => get('/memory', params),
  /** 新增记忆 */
  add: (body: any) => post('/memory', body),
  /** 删除记忆 */
  remove: (id: string) => del(`/memory/${id}`),
  /** 记忆冲突列表 */
  conflicts: () => get('/memory/conflicts'),
  /** 冲突消解（action 为处置动作） */
  resolve: (id: string, action: string) => post(`/memory/${id}/resolve`, { action })
}

/** 评测中心接口 */
export const evalApi = {
  /** 评测数据集 */
  datasets: () => get('/eval/datasets'),
  /** 评测任务列表 */
  runs: () => get('/eval/runs'),
  /** 评测任务详情 */
  runDetail: (id: string) => get(`/eval/runs/${id}`),
  /** 发起评测 */
  createRun: (body: any) => post('/eval/runs', body),
  /** 评测排行榜 */
  leaderboard: () => get('/eval/leaderboard'),
  /** 评测选项（数据集 / 模型等） */
  options: () => get('/eval/options')
}

/** 成本与用量接口 */
export const costApi = {
  /** 成本汇总（支持时间范围等参数） */
  summary: (params?: any) => get('/cost/summary', params),
  /** 用量明细记录 */
  records: (params?: any) => get('/cost/records', params),
  /** 更新配额设置 */
  quota: (body: any) => put('/cost/quota', body)
}

/** 审计日志接口 */
export const auditApi = {
  /** 审计日志列表 */
  list: (params?: any) => get('/audit', params),
  /** 可选操作类型 */
  actions: () => get('/audit/actions'),
  /** 审计统计 */
  stats: () => get('/audit/stats'),
  /** 日志详情 */
  detail: (id: string) => get(`/audit/${id}`)
}

/** 可观测性接口：拓扑、链路、告警与指标 */
export const observabilityApi = {
  /** 服务拓扑 */
  topology: () => get('/observability/topology'),
  /** 最近的链路列表（条数上限） */
  traces: (limit = 20) => get('/observability/traces', { limit }),
  /** 单条链路详情 */
  traceDetail: (traceId: string) => get(`/observability/traces/${traceId}`),
  /** 告警列表 */
  alerts: () => get('/observability/alerts'),
  /** 指标时序点（点数） */
  metrics: (points = 24) => get('/observability/metrics', { points }),
  /** 最近事件流 */
  events: (limit = 20) => get('/observability/events', { limit }),
  /** 拓扑节点详情（深色拓扑右侧面板） */
  nodeDetail: (id: string) => get(`/observability/nodes/${encodeURIComponent(id)}/detail`),
  /** 服务详情（真实 OAP 指标、曲线、分位热力、API/实例排行与慢查询） */
  serviceOverview: (name: string) => get(`/observability/services/${encodeURIComponent(name)}/overview`),
  /** 服务 API 列表（搜索 / 排序 / Top N） */
  serviceApis: (name: string, params?: any) =>
    get(`/observability/services/${encodeURIComponent(name)}/apis`, params),
  /** API 依赖拓扑（端点 ID 通过查询参数传递） */
  endpointDependencies: (endpointId: string) => get('/observability/endpoint-dependencies', { endpointId })
}

/** 对话工作台接口 */
export const chatApi = {
  /** 会话列表 */
  conversations: () => get('/conversations'),
  /** 新建会话 */
  create: (body: any) => post('/conversations', body),
  /** 会话详情（含消息） */
  detail: (id: string) => get(`/conversations/${id}`),
  /** 删除会话 */
  remove: (id: string) => del(`/conversations/${id}`),
  /** 对某条消息点赞 / 点踩 */
  feedback: (id: string, feedback: string) => post(`/messages/${id}/feedback`, { feedback })
}

/** 系统设置接口：租户、用户、模型、供应商、配置与 API Key */
export const systemApi = {
  /** 系统总览 */
  overview: () => get('/system/overview'),
  /** 租户列表 */
  tenants: () => get('/system/tenants'),
  /** 用户列表 */
  users: () => get('/system/users'),
  /** 模型列表 */
  models: () => get('/system/models'),
  /** 更新模型配置 */
  updateModel: (id: string, body: any) => put(`/system/models/${id}`, body),
  /** 模型供应商列表 */
  providers: () => get('/system/providers'),
  /** 模型路由策略 */
  routing: () => get('/system/routing'),
  /** 系统参数配置 */
  configs: () => get('/system/configs'),
  /** 更新单个配置项（key 需 URL 编码） */
  updateConfig: (key: string, value: string) => put(`/system/configs/${encodeURIComponent(key)}`, { value }),
  /** API Key 列表 */
  apiKeys: () => get('/system/apikeys'),
  /** 创建 API Key */
  createApiKey: (body: any) => post('/system/apikeys', body)
}

/** 学情诊断接口 */
export const learningApi = {
  /** 学情总览 */
  overview: () => get('/learning/overview'),
  /** 发起教学干预建议 */
  intervention: (body: any) => post('/learning/intervention', body)
}

/** AI 实训陪练接口 */
export const trainingApi = {
  /** 实训场景列表 */
  scenarios: () => get('/training/scenarios'),
  /** 提交实训表现评估 */
  evaluate: (body: any) => post('/training/evaluate', body)
}

/** 智能备课接口 */
export const lessonApi = {
  /** 备课工作台数据 */
  workspace: () => get('/lesson/workspace'),
  /** 生成教案 */
  generate: (body: any) => post('/lesson/generate', body)
}

/** 智能组卷接口 */
export const assessmentApi = {
  /** 组卷工作台数据 */
  workspace: () => get('/assessment/workspace'),
  /** 生成试卷 */
  paper: (body: any) => post('/assessment/paper', body),
  /** 批量批阅 */
  grade: (body: any) => post('/assessment/grade', body)
}

/** 学习路径接口 */
export const pathApi = {
  /** 路径总览 */
  overview: () => get('/path/overview'),
  /** 生成个性化学习路径 */
  plan: (body: any) => post('/path/plan', body)
}
