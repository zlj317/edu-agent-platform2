# UML 与架构图

> 项目文档导航：[README](../README.md) · [系统架构](01-系统架构.md) · [功能说明](02-功能说明.md) · [接口文档](03-接口文档.md) · [部署运维](04-部署运维.md) · [数据库设计](05-数据库设计.md) · [截图总览](screenshots.md)

所有图源文件（Mermaid）与渲染后的 SVG 均位于 `docs/uml/`，可直接在支持 Mermaid 的编辑器中修改后重新渲染。

## 1. 总体架构图

展示终端、单体版、微服务版与数据层的整体关系，以及公共模块复用方式。

![总体架构](uml/architecture.svg)

源文件：[architecture.mmd](uml/architecture.mmd)

## 2. 功能全貌图

以脑图形式呈现 12 个功能域与关键能力。

![功能全貌](uml/feature-map.svg)

源文件：[feature-map.mmd](uml/feature-map.mmd)

## 3. 用例图

四类角色（平台管理员、运营管理员、教师、学生）与平台用例的关系。

![用例图](uml/use-case.svg)

源文件：[use-case.mmd](uml/use-case.mmd)

## 4. 核心类图

核心服务、端口接口与模型网关之间的关系，体现「内核依赖 SPI 端口」的分层设计。

![核心类图](uml/class-diagram.svg)

源文件：[class-diagram.mmd](uml/class-diagram.mmd)

## 5. 对话时序图

从用户输入到 SSE 流式返回的完整调用链，包含规划、检索、工具、生成与计量事件。

![对话时序图](uml/chat-sequence.svg)

源文件：[chat-sequence.mmd](uml/chat-sequence.mmd)

## 6. 部署图

单体版与微服务版的容器化部署拓扑、端口与数据卷。

![部署图](uml/deployment.svg)

源文件：[deployment.mmd](uml/deployment.mmd)

## 7. 数据模型 ER 图

租户、用户、Agent、Prompt、知识库、会话、评测、用量、审计等核心实体的关系。

![ER 图](uml/data-er.svg)

源文件：[data-er.mmd](uml/data-er.mmd)

## 8. Agent / Prompt 发布状态机

草稿 → 待发布 → 灰度中 → 已发布 / 回滚的流转与门禁规则。

![发布状态机](uml/agent-state.svg)

源文件：[agent-state.mmd](uml/agent-state.mmd)

## 9. 重新渲染

```powershell
npm install -g @mermaid-js/mermaid-cli
cd docs/uml
mmdc -i architecture.mmd -o architecture.svg -b white --size 1700
```

如需指定本机 Chrome：

```json
{ "executablePath": "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe", "args": ["--no-sandbox"] }
```

```powershell
mmdc -i architecture.mmd -o architecture.svg -p puppeteer.json -b white --size 1700
```
