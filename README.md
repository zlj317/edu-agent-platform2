# EduAgent · 企业级 AI Agent 平台

面向职业教育场景的企业级 AI Agent 平台，覆盖「Agent 编排 → 对话交互 → 知识检索 → MCP 工具调用 → 评测发布 → 成本 / 审计 / 可观测」的完整闭环。设计依据见 [企业级 AI-Agent 平台项目设计说明书](docs/企业级AI-Agent平台项目设计说明书.md)。

平台同时提供**单体版**与**微服务版**两套运行形态，由**同一个 Maven 工程统一构建**，两种入口可独立启动、独立部署，可分别运行、互不依赖。

**快速导航**：[架构总览](#架构总览) · [功能全貌](#功能全貌) · [功能截图](#功能截图) · [项目文档](#项目文档) · [本地启动](#本地启动) · [容器化部署](#容器化部署)

## 架构总览

<img src="docs/uml/architecture.svg" alt="总体架构" width="100%" />

- **单体版**：`edu-agent-boot` 单进程（:8088），按芋道规范分层 `common → framework → module-xxx → boot`，业务模块内部为 `controller/service/manager/dal` 五层。
- **微服务版**：`edu-agent-gateway`（:9080）统一入口，按领域拆分为 `system / agent / chat / knowledge / govern / teaching` 六个 `-api` + `-server` 服务（端口 9081-9086），通过 Nacos 注册发现、OpenFeign 跨服务调用。
- **同一套前端与接口契约**：切换后端只需调整 `/api` 代理目标，页面代码零改动。

详见 [系统架构说明](docs/01-系统架构.md)，部署拓扑见 [部署图](docs/uml/deployment.svg)。

## 功能全貌

<img src="docs/uml/feature-map.svg" alt="功能全貌" width="100%" />

| 领域 | 页面 | 核心能力 |
| --- | --- | --- |
| 运营总览 | `/dashboard` | KPI、趋势、模型分布、租户排行、告警、审计动态、健康度 |
| 对话工作台 | `/chat` | SSE 流式回答、引用溯源、工具轨迹、记忆、反馈 |
| 学情诊断 | `/learning` | KPI、班级 × 知识点热力图、知识图谱、掌握度趋势、AI 干预方案 |
| AI 实训陪练 | `/training` | 场景化对话陪练、评分量表、分数环、雷达图与改进建议 |
| 智能备课 | `/lesson` | 教案生成、教学目标、分层任务、资源推荐、板书与作业 |
| 智能组卷 | `/assessment` | 知识点组卷、难度梯度、模拟批改、错因归因与讲评建议 |
| 学习路径 | `/path` | 岗位目标、分阶段路径、检查点、能力雷达与风险提示 |
| Agent 管理 | `/agents` | 卡片 / 表格、配置抽屉、工具与知识库绑定、发布 |
| Prompt 中心 | `/prompts` | 版本、Diff、灰度发布、回滚 |
| 知识库 | `/knowledge` | 多知识库、索引状态、混合检索预览、引用片段 |
| MCP 工具 | `/tools` | 工具目录、调用记录、写操作审批、权限矩阵 |
| 记忆中心 | `/memory` | 长期 / 情景 / 工作记忆、冲突消解、写入策略 |
| 评测中心 | `/eval` | 数据集、评测运行、指标雷达、门禁榜单、门禁模拟器 |
| 成本与用量 | `/cost` | 成本趋势、预算预测、模型替换模拟、租户配额、导出 |
| 审计日志 | `/audit` | 操作留痕、安全拦截、哈希链存证、CSV 导出 |
| 可观测性 | `/observability` | 服务拓扑、吞吐 / 延迟 / TTFT、SLO、链路瀑布、事件总线 |
| 系统设置 | `/settings` | 租户、成员、模型与路由、配置中心、开放密钥 |

完整功能说明见 [功能说明文档](docs/02-功能说明.md)。

## 功能截图

以下截图基于当前实际运行的系统采集，覆盖单体版与微服务版。

| 运营总览 | 对话工作台 | 发布门禁模拟器 |
| :---: | :---: | :---: |
| <img src="docs/images/screenshots/dashboard.jpg" width="280" /> | <img src="docs/images/screenshots/chat.jpg" width="280" /> | <img src="docs/images/screenshots/eval-simulator.jpg" width="280" /> |
| **可观测性** | **成本与用量** | **知识库** |
| <img src="docs/images/screenshots/observability.jpg" width="280" /> | <img src="docs/images/screenshots/cost.jpg" width="280" /> | <img src="docs/images/screenshots/knowledge.jpg" width="280" /> |

> 👉 **[点击查看更多截图：全部 22 张页面截图（含微服务版、双形态运行验证）](docs/screenshots.md)**

## 项目文档

| 文档 | 内容 |
| --- | --- |
| [01-系统架构](docs/01-系统架构.md) | 双形态架构、模块命名、请求链路、网关与关键机制 |
| [02-功能说明](docs/02-功能说明.md) | 17 个页面功能、角色权限、亮点功能 |
| [03-接口文档](docs/03-接口文档.md) | 统一响应、认证、全部接口、SSE 事件契约 |
| [04-部署运维](docs/04-部署运维.md) | 本地启动、Docker Compose、端口、环境变量、排障 |
| [05-数据库设计](docs/05-数据库设计.md) | H2 运行时表、MySQL / 达梦 27 张表、切换方式 |
| [06-UML 设计](docs/06-UML设计.md) | 架构图、用例图、类图、时序图、部署图、ER 图、状态机 |
| [截图总览](docs/screenshots.md) | 全系统功能页面截图（单体版 + 微服务版） |
| [设计说明书](docs/企业级AI-Agent平台项目设计说明书.md) | 原始需求与设计依据 |

## 技术栈

| 层次 | 选型 |
| --- | --- |
| 后端 | Java 21、Spring Boot 4.2.0、Spring Cloud 2026.0.0、Maven 多模块、MyBatis-Plus 3.5.18 |
| 数据 | MySQL 5.7+（默认 `eduagent` 库）/ 达梦 DM8（方言适配）、Redis 7（会话与缓存） |
| 服务治理 | Nacos 2.5（注册与配置）、OpenFeign（跨服务调用）、自研网关反向代理 |
| 可观测 | SkyWalking 11（OAP 12800 GraphQL + Agent 9.8 上报）、Spring Boot Actuator |
| 前端 | Vue 3、TypeScript、Vite 8、Element Plus、Pinia、Vue Router、ECharts |
| 通信 | REST `/api/v1/**`、SSE 流式对话 `/api/v1/chat/stream` |
| 运行时 | ReAct 编排、混合检索（向量 + 关键词 + RRF）、语义缓存、护栏与工具审批 |
| 部署 | 本地脚本 / Docker Compose / Nginx 静态托管 + API 反向代理 |

## 双形态与命名规范

所有后端模块统一采用 `XXXX-XXXX-XXXX` 三段式命名（kebab-case），两套形态风格一致：

| 层 | 模块 | 职责 |
| --- | --- | --- |
| 公共 | `edu-agent-common` | 统一响应、分页、ID、Map 工具 |
| 框架 | `edu-agent-framework` | 安全会话、Web 配置、MyBatis-Plus、Redis、运行时指标、Nacos、SkyWalking 客户端 |
| 业务 | `module/edu-agent-module-system/{api,server}` | 租户、角色、菜单、用户、登录鉴权（server :9081） |
| 业务 | `module/edu-agent-module-agent/{api,server}` | Agent、Prompt、工具、记忆、模型与系统配置（server :9082） |
| 业务 | `module/edu-agent-module-knowledge/{api,server}` | 知识库、切片、检索日志（server :9084） |
| 业务 | `module/edu-agent-module-chat/{api,server}` | 会话、消息、引用、轨迹、用量（server :9083） |
| 业务 | `module/edu-agent-module-govern/{api,server}` | 总览、评测、成本、审计、事件、可观测（server :9085） |
| 业务 | `module/edu-agent-module-teaching/{api,server}` | 学情诊断、实训陪练、智能备课、智能组卷、学习路径（server :9086） |
| 入口 | `edu-agent-boot` | 单体版启动入口（:8088），装配全部 server 实现 |
| 入口 | `edu-agent-gateway` | 微服务版网关（:9080，Nacos 路由 + Apache HttpClient 5 反代 + SSE 透传） |

> 六个业务模块为单体与微服务**共用**：`-api` 只放 Feign 接口、DTO 与枚举（无实现），`-server` 既是独立 Spring Boot 服务、也可被 `edu-agent-boot` 直接装配；内部按 `controller/admin(+vo) → service(+impl) → manager → dal.mapper(+dataobject) → DB` 五层组织，配套 `enums / convert / config`。

## 工程结构

整个仓库是**一个 Maven 多模块工程**（根 `pom.xml` 统一管理版本与构建），业务模块按芋道规范收拢为「业务模块总目录 + api/server 子模块」，单体与微服务共用同一份 `api`、`framework` 与领域实现。

```
edu-agent-platform2
├── pom.xml                      唯一根工程：common / framework / module/* / boot / gateway
├── edu-agent-common             公共返回、分页、ID、工具
├── edu-agent-framework          安全会话、Web、MyBatis-Plus、Redis、Nacos、SkyWalking 客户端
├── module                       业务模块总目录（每个模块均为聚合 pom）
│   ├── edu-agent-module-system
│   │   ├── edu-agent-module-system-api       Feign 接口 / DTO / 枚举（单体与微服务共用）
│   │   └── edu-agent-module-system-server    controller(admin/app)+vo / service+impl / manager / dal + xml
│   ├── edu-agent-module-agent
│   ├── edu-agent-module-knowledge
│   ├── edu-agent-module-chat
│   ├── edu-agent-module-govern
│   └── edu-agent-module-teaching
├── edu-agent-boot               单体版启动入口（:8088），装配全部 server 模块
├── edu-agent-gateway            微服务版网关（:9080），路由至 6 个 server 服务
├── web                          Vue 3 控制台（17 个页面）
│   └── .env.micro               微服务版开发代理配置（指向网关 9080）
├── deploy                       Dockerfile 与 Nginx 配置
├── scripts                      启动 / 停止脚本
├── database                     MySQL 与达梦 DM8 DDL + 初始化数据
├── docs                         项目文档、UML 图、功能截图
├── archive                      历史目录归档（见下方说明，不参与构建）
├── docker-compose.monolith.yml  单体版部署编排（后端 + 前端）
├── docker-compose.micro.yml     微服务版部署编排（网关 + 6 服务 + 前端）
└── README.md
```

> **归档说明**：早期按 `monolith/`、`micro/` 两个独立工程组织的旧代码已整体移动到 `archive/monolith-legacy` 与 `archive/micro-legacy` 保留备查，**不参与 Maven 构建、不被任何 pom 或脚本引用**；现行业务代码以 `module/edu-agent-module-*` 为准。

## 环境要求

- JDK 21+（脚本会自动查找 `JAVA_HOME` 或本机 `D:\java\env\jdk2*`、`~/.jdks` 下的 21+ JDK）
- Maven 3.9+
- Node.js 20.19+（推荐 22）
- Docker 24+ / Docker Compose v2（容器化部署时需要）

## 本地启动

### 前置依赖

| 组件 | 地址 | 说明 |
| --- | --- | --- |
| MySQL | `127.0.0.1:3306`（root/root） | 默认库 `eduagent`，启动时自动建表并写入种子数据 |
| Redis | `127.0.0.1:6379` | 会话存储与缓存 |
| Nacos | 控制台 `http://localhost:8847`，服务端主端口 `127.0.0.1:8848`（账号/密码 nacos） | 仅微服务版需要；Nacos 3.x 控制台与客户端端口分离，注册/发现与网关路由统一走 8848 |
| SkyWalking OAP | `127.0.0.1:12800`（GraphQL）/ `11800`（Agent 上报） | 服务拓扑、链路、耗时瀑布的真实数据源 |

### 单体版（后端 8088）

```powershell
# 在仓库根目录统一构建
mvn -B -DskipTests install
java -jar edu-agent-boot\target\edu-agent-boot-1.0.0.jar
# 或一键启动（自动挂载 SkyWalking Agent）
.\scripts\start-monolith.ps1
```

默认 profile 为 `mysql`，连接 `jdbc:mysql://127.0.0.1:3306/eduagent`，无需手动执行 SQL（各模块 `schema-mysql.sql` 会自动初始化）。

### 微服务版（网关 9080 + 六个领域服务 9081-9086）

```powershell
# 复用同一个根工程构建产物，无需再单独构建
.\scripts\start-micro.ps1
```

> 六个 `-server` 与单体版共用同一份 `module/edu-agent-module-*` 实现，根工程一次 `mvn install` 即可产出单体与微服务两种入口。
> 启动脚本会为每个进程挂载 `D:\java\skywalking\skywalking-agent\skywalking-agent.jar`，并以 `SW_AGENT_NAME` 区分服务名。

### SkyWalking（只用于本项目）

```powershell
.\scripts\start-skywalking.ps1
```

脚本使用隔离数据库 `skywalking_eduagent`（OAP 首次启动自动建表），本项目所有服务的链路、拓扑数据都写入该库，不与其他项目混用。

各服务默认使用独立的 MySQL 库表；网关默认路由到 `127.0.0.1:9081-9086`，可通过 `EDUAGENT_SERVICES_*` 环境变量覆盖。

### 前端（开发模式）

```powershell
cd web
npm install

npm run dev          # 连单体版（默认 8088）
npm run dev:micro    # 连微服务版（网关 9080）
```

开发服务器默认 `http://127.0.0.1:5173`，`/api` 按 `VITE_API_TARGET` 代理到对应后端。

### 登录账号

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| admin | 123456 | 平台管理员 |
| teacher | 123456 | 教师 |
| student | 123456 | 学生 |

## 容器化部署

两套编排均自带前端 Nginx，构建上下文均为仓库根目录。

### 单体版

```bash
docker compose -f docker-compose.monolith.yml up -d --build
# 控制台 http://localhost:8080 ，后端 http://localhost:8088
```

### 微服务版

```bash
docker compose -f docker-compose.micro.yml up -d --build
# 控制台 http://localhost:8080 ，网关 http://localhost:9080
```

微服务版仅对外暴露网关 9080 与控制台 8080，六个领域服务在 Compose 内部网络中通信：

| 服务 | 容器端口 | 说明 |
| --- | --- | --- |
| `edu-agent-gateway` | 9080 | 统一入口，按域路由并透传 SSE |
| `edu-agent-module-system-server` | 9081 | 登录、当前用户、菜单与系统配置 |
| `edu-agent-module-agent-server` | 9082 | Agent、Prompt、工具、记忆、模型配置 |
| `edu-agent-module-chat-server` | 9083 | 会话、消息、流式对话 |
| `edu-agent-module-knowledge-server` | 9084 | 知识库、切片、检索 |
| `edu-agent-module-govern-server` | 9085 | 总览、评测、成本、审计、可观测 |
| `edu-agent-module-teaching-server` | 9086 | 学情诊断、实训陪练、备课、组卷、路径 |
| `edu-agent-console` | 80 → 8080 | 前端控制台 |

> Compose 使用 MySQL 持久化业务数据；`docker compose down -v` 会清空数据。详见 [部署运维手册](docs/04-部署运维.md)。

## 主要接口

| 分组 | 前缀 | 微服务版归属 |
| --- | --- | --- |
| 认证 | `/api/v1/auth` | system |
| 健康检查 | `/api/v1/health` | govern |
| 对话 / 会话 | `/api/v1/chat`、`/conversations`、`/messages` | chat |
| Agent / Prompt / 工具 / 记忆 | `/api/v1/agents`、`/prompts`、`/tools`、`/memory` | agent |
| 模型 / 供应商 / 路由 / 系统配置 | `/api/v1/system/*` | agent |
| 知识库 | `/api/v1/knowledge` | knowledge |
| 教学（学情 / 陪练 / 备课 / 组卷 / 路径） | `/api/v1/learning`、`/training`、`/lesson`、`/assessment`、`/path` | teaching |
| 评测 / 成本 / 审计 / 可观测 / 总览 | `/api/v1/eval`、`/cost`、`/audit`、`/observability`、`/dashboard` | govern |
| 网关 | `/api/v1/gateway` | gateway 自身 |

统一响应：`{ "success": true, "data": ..., "message": "" }`；分页：`{ list, total, page, size }`。
完整接口与 SSE 事件契约见 [接口文档](docs/03-接口文档.md)。

## 构建与验证

```powershell
# 后端：一次构建同时产出单体入口与微服务入口
mvn -B -DskipTests install

# 前端：生产构建
cd web; npm run build
```

已验证：

- 单体版 `:8088` 登录成功，`/agents`、`/knowledge/bases`、`/eval/runs`、`/system/models`、`/dashboard/overview` 均返回 `success=true`
- 微服务版网关 + 六个领域服务全部监听 `:9080-9086`；网关登录成功，17 个前端页面依赖的接口全部成功
- 网关 SSE `/api/v1/chat/stream` 可逐事件透传 `meta / memory / plan / prompt / delta / usage / done`，未被缓冲
- SkyWalking 已上报 8 个服务（`edu-agent-monolith` + 网关 + 6 个微服务），可观测页的拓扑、链路列表、耗时瀑布均来自 OAP GraphQL 真实数据
- 前端 17 个页面完成浏览器走查与窄屏溢出修复（960px 视口无横向滚动）
- 双形态同时在线验证见 [截图总览](docs/screenshots.md)

## 安全与治理

- RBAC：平台管理员 / 运营 / 教师 / 学生，工具调用按角色与读写属性鉴权
- 护栏：提示注入检测、PII 脱敏、越权工具拦截、无答案拒答
- 审计：全量操作留痕，链式 SHA-256 存证，默认留存 180 天
- 计量：Token / 成本按租户、模型、能力三维拆分，预算与配额双层限流
- 发布：Prompt / Agent 变更须通过评测门禁（Recall@5、nDCG@10、引用正确率等）后方可灰度
