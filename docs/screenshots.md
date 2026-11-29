# 系统功能截图总览

> 返回 [README](../README.md)

截图采集说明：

- 采集时间：2026-11-28
- 运行环境：单体版 `127.0.0.1:8088`（前端 5175）、微服务版网关 `127.0.0.1:9080`（前端 5176）
- 浏览器视口：1600 × 1000，整页截图
- 登录账号：`admin / 123456`

## 一、登录

![登录](images/screenshots/login.jpg)

## 二、运营总览与对话工作台

### 运营总览

KPI、趋势、模型分布、租户排行、告警、实时审计动态与健康度。

![运营总览](images/screenshots/dashboard.jpg)

### 对话工作台

SSE 流式回答、引用溯源、运行轨迹、工具痕迹与反馈。

![对话工作台](images/screenshots/chat.jpg)

## 三、平台域

### Agent 管理

![Agent 管理](images/screenshots/agents.jpg)

### Prompt 中心

![Prompt 中心](images/screenshots/prompts.jpg)

### 知识库

![知识库](images/screenshots/knowledge.jpg)

### MCP 工具

![MCP 工具](images/screenshots/tools.jpg)

### 记忆中心

![记忆中心](images/screenshots/memory.jpg)

## 四、治理域

### 评测中心

![评测中心](images/screenshots/eval.jpg)

### 亮点：发布门禁模拟器

拖动指标阈值，实时判定各版本是否满足发布条件。

![发布门禁模拟器](images/screenshots/eval-simulator.jpg)

### 成本与用量

预算预测、模型替换节省模拟、租户配额与用量明细。

![成本与用量](images/screenshots/cost.jpg)

### 审计日志

操作留痕、安全拦截、哈希链完整性与导出。

![审计日志](images/screenshots/audit.jpg)

### 可观测性

服务拓扑、吞吐 / 延迟 / 首 Token 时延、SLO、链路瀑布与事件总线。

![可观测性](images/screenshots/observability.jpg)

### 系统设置

租户、成员、模型与路由、配置中心、开放密钥。

![系统设置](images/screenshots/settings.jpg)

## 五、微服务版（经网关 9080）

以下页面通过 `npm run dev:micro`（前端 5176）访问，所有请求经网关 `9080` 按域转发到 `9081-9085`，页面与单体版完全一致。

### 双形态运行验证

实时请求单体版与微服务版健康检查、网关路由表生成。

![双形态运行验证](images/screenshots/dual-version-verify.jpg)

### 微服务版登录

![微服务版登录](images/screenshots/micro-login.jpg)

### 微服务版运营总览

![微服务版运营总览](images/screenshots/micro-dashboard.jpg)

### 微服务版对话工作台

![微服务版对话工作台](images/screenshots/micro-chat.jpg)

### 微服务版评测中心

![微服务版评测中心](images/screenshots/micro-eval.jpg)

### 微服务版发布门禁模拟器

![微服务版发布门禁模拟器](images/screenshots/micro-eval-simulator.jpg)

### 微服务版成本与用量

![微服务版成本与用量](images/screenshots/micro-cost.jpg)

### 微服务版可观测性

![微服务版可观测性](images/screenshots/micro-observability.jpg)
