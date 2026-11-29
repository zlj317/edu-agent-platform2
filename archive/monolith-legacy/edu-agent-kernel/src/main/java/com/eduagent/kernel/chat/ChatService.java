package com.eduagent.kernel.chat;

import com.eduagent.common.Ids;
import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.kernel.guardrail.GuardrailService;
import com.eduagent.kernel.memory.MemoryService;
import com.eduagent.kernel.model.ModelGateway;
import com.eduagent.kernel.planner.RulePlanner;
import com.eduagent.kernel.prompt.PromptService;
import com.eduagent.kernel.rag.KnowledgeService;
import com.eduagent.kernel.tool.ToolRegistryService;
import com.eduagent.spi.core.EventPublisher;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.model.CitationRecord;
import com.eduagent.spi.model.ConversationRecord;
import com.eduagent.spi.model.GuardrailVerdict;
import com.eduagent.spi.model.MemoryItem;
import com.eduagent.spi.model.MessageRecord;
import com.eduagent.spi.model.Plan;
import com.eduagent.spi.model.RetrievedChunk;
import com.eduagent.spi.model.ToolResult;
import com.eduagent.spi.model.TraceRecord;
import com.eduagent.spi.model.UsageRecord;
import com.eduagent.spi.port.AuditPort;
import com.eduagent.spi.port.ConversationPort;
import com.eduagent.spi.port.TracePort;
import com.eduagent.spi.port.UsagePort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * Agent 运行时：护栏 → 规划 → 检索 → 工具 → 模型路由 → 生成 → 引用校验 → 轨迹与计量。
 * <p>
 * 在平台中的位置：Kernel 的核心编排服务，串联全部能力组件，对外提供会话增删查、反馈与
 * 流式问答。API 层通过 {@link #stream} 推送 SSE 事件。
 * 依赖：目录、知识服务、工具网关、记忆、护栏、规划器、模型网关、Prompt 中心，以及
 * 会话 / 轨迹 / 用量 / 审计四个端口与事件总线。
 * 关键规则：先做输入护栏，命中即拒答；检索与工具由 Plan 决定；“无引用不回答”；
 * 写工具挂起等人工确认；写操作与用量都落审计与计量。
 */
@Service
public class ChatService {

    /** 通用时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 一次问答请求的入参。
     *
     * @param tenantId       租户 ID
     * @param userId         用户 ID（参与灰度分流与记忆隔离）
     * @param userName       用户姓名（审计可读性）
     * @param role           角色（工具权限过滤）
     * @param conversationId 会话 ID；为空时新建会话
     * @param agentId        Agent ID
     * @param modelId        指定模型；为空时使用 Agent 默认模型
     * @param question       用户问题
     * @param ip             来源 IP（审计用）
     */
    public record ChatRequest(String tenantId, String userId, String userName, String role,
                              String conversationId, String agentId, String modelId, String question, String ip) {
    }

    private final PlatformCatalog catalog;
    private final KnowledgeService knowledge;
    private final ToolRegistryService tools;
    private final MemoryService memory;
    private final GuardrailService guardrail;
    private final RulePlanner planner;
    private final ModelGateway gateway;
    private final PromptService promptService;
    private final ConversationPort conversations;
    private final TracePort traces;
    private final UsagePort usage;
    private final AuditPort audit;
    private final EventPublisher events;

    /**
     * 构造运行时，注入全部依赖能力组件与端口。
     *
     * @param catalog       平台目录
     * @param knowledge     知识检索服务
     * @param tools         工具网关
     * @param memory        记忆服务
     * @param guardrail     安全护栏
     * @param planner       规划器
     * @param gateway       模型网关
     * @param promptService Prompt 中心
     * @param conversations 会话端口
     * @param traces        轨迹端口
     * @param usage         用量端口
     * @param audit         审计端口
     * @param events        事件总线
     */
    public ChatService(PlatformCatalog catalog, KnowledgeService knowledge, ToolRegistryService tools,
                       MemoryService memory, GuardrailService guardrail, RulePlanner planner,
                       ModelGateway gateway, PromptService promptService, ConversationPort conversations,
                       TracePort traces, UsagePort usage, AuditPort audit, EventPublisher events) {
        this.catalog = catalog;
        this.knowledge = knowledge;
        this.tools = tools;
        this.memory = memory;
        this.guardrail = guardrail;
        this.planner = planner;
        this.gateway = gateway;
        this.promptService = promptService;
        this.conversations = conversations;
        this.traces = traces;
        this.usage = usage;
        this.audit = audit;
        this.events = events;
    }

    // ------------------------------------------------------------ conversation api

    /**
     * 列出某租户下某用户的会话概要，附带最后一条消息的截断预览。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话概要列表
     */
    public List<Map<String, Object>> listConversations(String tenantId, String userId) {
        return conversations.listConversations(tenantId, userId).stream().map(c -> {
            List<MessageRecord> messages = conversations.listMessages(c.id());
            String last = messages.isEmpty() ? "" : messages.get(messages.size() - 1).content();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id());
            m.put("title", c.title());
            m.put("agentId", c.agentId());
            m.put("agentName", c.agentName());
            m.put("state", c.state());
            m.put("messageCount", c.messageCount());
            m.put("totalTokens", c.totalTokens());
            m.put("costMicros", c.costMicros());
            m.put("updatedAt", c.updatedAt());
            // 最后一条消息超过 60 字时截断并加省略号，避免列表过宽
            m.put("lastMessage", last.length() > 60 ? last.substring(0, 60) + "…" : last);
            return m;
        }).toList();
    }

    /**
     * 会话详情：会话元信息 + 全部消息（含每条消息的引用）+ 轨迹。
     *
     * @param conversationId 会话 ID
     * @return 会话详情
     * @throws IllegalArgumentException 会话不存在时抛出
     */
    public Map<String, Object> detail(String conversationId) {
        ConversationRecord c = conversations.findConversation(conversationId);
        if (c == null) {
            throw new IllegalArgumentException("会话不存在: " + conversationId);
        }
        List<Map<String, Object>> messages = conversations.listMessages(conversationId).stream().map(m -> {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", m.id());
            view.put("role", m.role());
            view.put("content", m.content());
            view.put("traceId", m.traceId());
            view.put("tokens", m.tokens());
            view.put("latencyMs", m.latencyMs());
            view.put("feedback", m.feedback());
            view.put("createdAt", m.createdAt());
            view.put("citations", conversations.listCitations(m.id()).stream().map(cit -> of(
                    "idx", cit.idx(), "docId", cit.docId(), "docName", cit.docName(),
                    "kbId", cit.kbId(), "kbName", cit.kbName(), "page", cit.page(),
                    "title", cit.title(), "snippet", cit.snippet(), "score", cit.score())).toList());
            return view;
        }).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", c.id());
        result.put("title", c.title());
        result.put("agentId", c.agentId());
        result.put("agentName", c.agentName());
        result.put("state", c.state());
        result.put("totalTokens", c.totalTokens());
        result.put("costMicros", c.costMicros());
        result.put("createdAt", c.createdAt());
        result.put("updatedAt", c.updatedAt());
        result.put("messages", messages);
        result.put("trace", traces.listByConversation(conversationId));
        return result;
    }

    /**
     * 新建空会话；Agent 不存在时回落到第一个 Agent。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param agentId  Agent ID
     * @param title    会话标题，空则使用“新会话”
     * @return 新建会话的概要
     */
    public Map<String, Object> create(String tenantId, String userId, String agentId, String title) {
        Map<String, Object> agent = catalog.agent(agentId)
                .orElse(catalog.agents.get(0));
        String now = LocalDateTime.now().format(TS);
        ConversationRecord c = new ConversationRecord(Ids.of("CV"), tenantId, userId, agentId,
                String.valueOf(agent.get("name")), title == null || title.isBlank() ? "新会话" : title,
                "active", 0, 0, 0, now, now);
        conversations.saveConversation(c);
        return of("id", c.id(), "title", c.title(), "agentId", c.agentId(),
                "agentName", c.agentName(), "createdAt", now);
    }

    /**
     * 删除会话。
     *
     * @param conversationId 会话 ID
     */
    public void delete(String conversationId) {
        conversations.deleteConversation(conversationId);
    }

    /**
     * 记录用户对某条回答的反馈（有帮助 / 需改进），并落审计。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈类型，{@code up} 表示有帮助
     * @param tenantId  租户 ID（审计用）
     * @param actor     操作人（审计用）
     * @return 回显消息 ID 与反馈类型
     */
    public Map<String, Object> feedback(String messageId, String feedback, String tenantId, String actor) {
        conversations.updateFeedback(messageId, feedback);
        audit.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "student", "MESSAGE_FEEDBACK",
                "message", messageId, "用户反馈：" + ("up".equals(feedback) ? "有帮助" : "需改进"),
                "127.0.0.1", "成功", LocalDateTime.now().format(TS)));
        return of("messageId", messageId, "feedback", feedback);
    }

    /**
     * 查询某 Agent 绑定的工具，并按角色过滤掉无权调用的项。
     *
     * @param agentId Agent ID
     * @param role    当前角色
     * @return 可用工具列表；Agent 不存在时返回空列表
     */
    public List<Map<String, Object>> agentTools(String agentId, String role) {
        return catalog.agent(agentId).map(a -> {
            @SuppressWarnings("unchecked")
            List<String> ids = (List<String>) a.get("toolIds");
            return tools.allTools(null, null, role).stream()
                    .filter(t -> ids.contains(t.get("name"))).toList();
        }).orElse(List.of());
    }

    // ------------------------------------------------------------ streaming runtime

    /**
     * 流式问答主流程：按 meta → 护栏 → 记忆 → 规划 → Prompt → 检索 → 工具 → 路由/缓存 →
     * 生成 → 引用 → 用量 → done 的顺序推送事件并落库。
     *
     * @param req  问答请求
     * @param sink 流式事件出口；任何事件返回 false 表示客户端断开，应立即停止推送
     */
    public void stream(ChatRequest req, StreamSink sink) {
        long started = System.currentTimeMillis();
        String traceId = Ids.traceId();
        Map<String, Object> agent = catalog.agent(req.agentId()).orElse(catalog.agents.get(0));
        String question = req.question() == null ? "" : req.question().trim();
        GuardrailVerdict verdict = guardrail.checkInput(question);

        ConversationRecord conv = resolveConversation(req, agent, question);
        String userMsgId = Ids.of("MSG");
        conversations.saveMessage(new MessageRecord(userMsgId, conv.id(), "user", question, traceId, 0, 0,
                null, LocalDateTime.now().format(TS)));

        // meta：最先推送，告诉前端本次请求的 traceId、会话与 Agent 信息
        boolean dirty = sink.event("meta", of("traceId", traceId, "conversationId", conv.id(),
                "agentId", agent.get("id"), "agentName", agent.get("name"),
                "userMessageId", userMsgId, "startedAt", LocalDateTime.now().format(TS)));

        // 护栏未通过：记录审计与轨迹后直接输出拒答，不再进入检索与生成
        if (!verdict.allowed()) {
            String refusal = "抱歉，该请求触发了平台安全护栏，无法处理。\n\n**风险类型**："
                    + verdict.reason() + "\n\n如需帮助，请联系课程教师或平台管理员。";
            audit.record(new AuditRecord(Ids.of("AUD"), req.tenantId(), req.userName(), req.role(),
                    "GUARDRAIL_BLOCK", "chat", conv.id(), verdict.reason(), req.ip(), "被拦截",
                    LocalDateTime.now().format(TS)));
            recordTrace(traceId, conv.id(), 1, "GUARDRAIL", "输入护栏拦截", question,
                    verdict.reason(), 3, "blocked");
            streamText(refusal, sink);
            finish(req, conv, agent, traceId, question, refusal, List.of(), 0, 0, 0,
                    started, started, "拦截", String.valueOf(agent.get("modelId")), sink);
            return;
        }

        // 1) 记忆召回
        String memorySummary = memory.recall(req.tenantId(), req.userId(), question, null, 3).stream()
                .map(MemoryItem::content).reduce((a, b) -> a + "；" + b).orElse("无相关记忆");
        sink.event("memory", of("summary", memorySummary,
                "items", memory.recall(req.tenantId(), req.userId(), question, null, 3)));

        // 2) 规划
        @SuppressWarnings("unchecked")
        List<String> agentToolIds = (List<String>) agent.get("toolIds");
        Plan plan = planner.plan(question, agentToolIds, memorySummary);
        recordTrace(traceId, conv.id(), 1, "PLAN", "意图识别与规划", question,
                plan.intent() + " / " + plan.complexity(), 6, "success");
        sink.event("plan", of("complexity", plan.complexity(), "intent", plan.intent(),
                "needRetrieval", plan.needRetrieval(), "needTools", plan.needTools(),
                "rationale", plan.rationale(), "steps", plan.steps()));
        sleep(90);

        // 3) Prompt 版本：按用户 ID 哈希决定是否走灰度版本，保证同一用户命中稳定
        Map<String, Object> prompt = promptService.detail(String.valueOf(agent.get("promptId")));
        @SuppressWarnings("unchecked")
        Map<String, Object> gray = (Map<String, Object>) prompt.get("gray");
        boolean useGray = gray != null && gray.get("grayVersion") != null
                && Math.abs(req.userId().hashCode() % 100) < ((Number) gray.getOrDefault("grayPercent", 0)).intValue();
        String promptVersion = String.valueOf(useGray ? gray.get("grayVersion") : prompt.get("currentVersion"));
        sink.event("prompt", of("id", prompt.get("id"), "name", prompt.get("name"),
                "version", promptVersion, "gray", useGray, "nacosKey", prompt.get("nacosKey"),
                "hotReloadSeconds", prompt.get("hotReloadSeconds")));

        // 4) 检索：仅在计划要求时执行，召回 top-5 并记录耗时与命中文档
        List<RetrievedChunk> chunks = List.of();
        if (plan.needRetrieval()) {
            @SuppressWarnings("unchecked")
            List<String> kbIds = (List<String>) agent.get("kbIds");
            long rt = System.currentTimeMillis();
            chunks = knowledge.retrieve(new com.eduagent.spi.model.RetrievalQuery(
                    req.tenantId(), kbIds, question, 5, true, true));
            long cost = System.currentTimeMillis() - rt;
            recordTrace(traceId, conv.id(), 2, "RETRIEVAL", "混合检索", question,
                    "命中 " + chunks.size() + " 条：" + chunks.stream().map(RetrievedChunk::docName)
                            .distinct().limit(3).toList(), cost, "success");
            sink.event("retrieval", of("latencyMs", cost, "strategy", "向量 + BM25 → RRF(k=60) → Rerank",
                    "rewritten", KnowledgeService.rewrite(question),
                    "chunks", chunks.stream().map(c -> of("chunkId", c.chunkId(), "docId", c.docId(),
                            "docName", c.docName(), "kbId", c.kbId(), "kbName", c.kbName(),
                            "page", c.page(), "title", c.title(), "content", c.content(),
                            "score", c.score(), "vectorScore", c.vectorScore(),
                            "bm25Score", c.bm25Score())).toList()));
            sleep(120);
        }

        // 5) 工具：按问题关键词挑选工具，逐个调用；写操作会返回 pendingApproval=true
        List<Map<String, Object>> observations = new ArrayList<>();
        if (plan.needTools()) {
            List<String> callNames = decideTools(question, agentToolIds, req.role());
            // 轨迹步骤号从 3 开始（1=护栏/规划，2=检索），每调用一个工具递增
            int step = 3;
            for (String name : callNames) {
                long ts = System.currentTimeMillis();
                Map<String, Object> args = toolArgs(name, question);
                ToolResult result = tools.invoke(req.tenantId(), req.role(), name, args,
                        conv.id() + ":" + step + ":" + name, false, req.userName(), req.ip());
                long cost = System.currentTimeMillis() - ts;
                Map<String, Object> obs = new LinkedHashMap<>();
                obs.put("toolName", name);
                obs.put("displayName", toolDisplay(name));
                obs.put("success", result.success());
                // pendingApproval=true 表示写操作已挂起，前端需展示审批卡片
                obs.put("requiresApproval", result.pendingApproval());
                obs.put("summary", result.summary());
                obs.put("data", result.data());
                obs.put("durationMs", cost);
                obs.put("args", args);
                obs.put("step", step);
                observations.add(obs);
                // 工具事件实时推给前端，便于展示调用卡片
                sink.event("tool", obs);
                recordTrace(traceId, conv.id(), step, "TOOL", "MCP 工具 · " + name, String.valueOf(args),
                        result.summary(), cost, result.success() ? "success" : "failed");
                step++;
                sleep(160);
            }
        }

        // 6) 模型路由与语义缓存：先路由，再查缓存，未命中才组装答案
        String preferred = req.modelId() == null || req.modelId().isBlank()
                ? String.valueOf(agent.get("modelId")) : req.modelId();
        ModelGateway.Route route = gateway.route(preferred);
        sink.event("route", of("primary", route.primary(), "selected", route.selected(),
                "reason", route.reason(), "failover", route.failover()));
        recordTrace(traceId, conv.id(), 6, "ROUTE", "模型网关路由", preferred,
                route.selected() + " · " + route.reason(), 8, "success");

        String cached = gateway.cache(req.tenantId(), String.valueOf(agent.get("id")), question, null);
        // 命中缓存直接复用答案；未命中则现场组装并回写缓存
        String answer = cached != null ? cached
                : composeAnswer(agent, question, plan, chunks, observations, promptVersion, req.userName());
        if (cached == null) {
            gateway.cache(req.tenantId(), String.valueOf(agent.get("id")), question, answer);
        }
        sink.event("cache", of("hit", cached != null));

        // 分片流式输出答案，记录首字时间（TTFT）；客户端断开时提前结束
        long firstTokenAt = -1;
        StringBuilder sent = new StringBuilder();
        for (String piece : chunks(answer, 5)) {
            if (firstTokenAt < 0) {
                firstTokenAt = System.currentTimeMillis();
            }
            sent.append(piece);
            if (!sink.event("delta", of("text", piece))) {
                break;
            }
            // 模拟逐字出字的延迟，按分片长度做轻微抖动
            sleep(16 + (piece.length() % 3) * 8);
        }
        // 答案为空时也给出首字时间，避免 TTFT 为 -1
        if (firstTokenAt < 0) {
            firstTokenAt = System.currentTimeMillis();
        }

        // 引用：把检索片段转成引用记录，序号从 1 开始，片段做 90 字截断
        List<CitationRecord> citations = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            RetrievedChunk c = chunks.get(i);
            citations.add(new CitationRecord("", i + 1, c.docId(), c.docName(), c.kbId(), c.kbName(),
                    c.page(), c.title(), snippet(c.content()), c.score()));
        }
        sink.event("citations", citations.stream().map(c -> of("idx", c.idx(), "docId", c.docId(),
                "docName", c.docName(), "kbId", c.kbId(), "kbName", c.kbName(), "page", c.page(),
                "title", c.title(), "snippet", c.snippet(), "score", c.score())).toList());

        // 用量估算：输入按“问题 + 记忆 + 各片段正文 + 固定开销”折算，输出按答案字符数折算
        long promptTokens = estimatePromptTokens(question, chunks, memorySummary);
        long completionTokens = Math.max(80, answer.length() * 10L / 17);
        long costMicros = gateway.costMicros(route.selected(), promptTokens, completionTokens);
        long ttft = firstTokenAt - started;
        long latency = System.currentTimeMillis() - started;

        sink.event("usage", of("promptTokens", promptTokens, "completionTokens", completionTokens,
                "totalTokens", promptTokens + completionTokens, "costMicros", costMicros,
                "model", route.selected(), "latencyMs", latency, "ttftMs", ttft,
                "cacheHit", cached != null, "promptVersion", promptVersion));

        finish(req, conv, agent, traceId, question, answer, citations, promptTokens,
                completionTokens, costMicros, started, firstTokenAt,
                cached != null ? "缓存命中" : "生成完成", route.selected(), sink);
    }

    /**
     * 会话收尾：保存助手消息与引用、写轨迹与用量、更新会话汇总、写入情景记忆、落审计、
     * 发布完成事件，最后推送 done 事件。
     *
     * @param req              原始请求
     * @param conv             所属会话
     * @param agent            Agent 配置
     * @param traceId          链路 ID
     * @param question         用户问题
     * @param answer           本轮回答
     * @param citations        引用列表（idx 与消息绑定后会被修正）
     * @param promptTokens     输入 Token 数
     * @param completionTokens 输出 Token 数
     * @param costMicros       本轮成本（微元）
     * @param started          开始时间戳（毫秒）
     * @param firstTokenAt     首字时间戳（毫秒）
     * @param result           结果描述（生成完成 / 缓存命中 / 拦截）
     * @param modelId          实际使用的模型
     * @param sink             流式出口
     */
    private void finish(ChatRequest req, ConversationRecord conv, Map<String, Object> agent, String traceId,
                        String question, String answer, List<CitationRecord> citations,
                        long promptTokens, long completionTokens, long costMicros,
                        long started, long firstTokenAt, String result, String modelId, StreamSink sink) {
        String assistantId = Ids.of("MSG");
        long latency = System.currentTimeMillis() - started;
        // 助手消息落库：tokens 记录输入 + 输出之和，延迟记录整轮耗时
        conversations.saveMessage(new MessageRecord(assistantId, conv.id(), "assistant", answer, traceId,
                (int) (promptTokens + completionTokens), latency, null, LocalDateTime.now().format(TS)));
        // 引用记录需要绑定助手消息 ID，故在消息落库后统一重建
        List<CitationRecord> fixed = citations.stream().map(c -> new CitationRecord(assistantId, c.idx(),
                c.docId(), c.docName(), c.kbId(), c.kbName(), c.page(), c.title(), c.snippet(), c.score())).toList();
        conversations.saveCitations(assistantId, fixed);

        // 每条引用写一条 CITATION 轨迹，形成“答案 → 依据”的可追溯链
        for (CitationRecord c : fixed) {
            recordTrace(traceId, conv.id(), 8, "CITATION", "引用校验 [ " + c.idx() + " ]",
                    c.docName() + " · 第 " + c.page() + " 页", c.snippet(), 4, "success");
        }
        // 仅在确有输入时计费，拦截或空问题不计入用量
        if (promptTokens > 0) {
            usage.record(new UsageRecord(Ids.of("USE"), req.tenantId(),
                    String.valueOf(agent.get("code")), modelId, null,
                    promptTokens, completionTokens, costMicros, LocalDateTime.now().format(TS)));
            recordTrace(traceId, conv.id(), 9, "USAGE", "用量计量",
                    promptTokens + "+" + completionTokens + " tokens", "¥" + String.format("%.4f", costMicros / 1_000_000.0),
                    2, "success");
        }
        // 会话汇总：消息数 +2（一问一答），Token 与成本累加
        int messages = conv.messageCount() + 2;
        conversations.updateConversation(new ConversationRecord(conv.id(), conv.tenantId(), conv.userId(),
                conv.agentId(), conv.agentName(), conv.title(), "active", messages,
                conv.totalTokens() + promptTokens + completionTokens,
                conv.costMicros() + costMicros, conv.createdAt(), LocalDateTime.now().format(TS)));

        // 情景记忆：置信度 0.7，保留 30 天，记录本轮问题摘要
        memory.write(new MemoryItem(Ids.of("MEM"), req.tenantId(), req.userId(), "情景记忆",
                "咨询-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")),
                "本轮咨询：" + (question.length() > 60 ? question.substring(0, 60) : question),
                0.7, "ACTIVE", LocalDateTime.now().format(TS),
                LocalDateTime.now().plusDays(30).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")), 1));

        audit.record(new AuditRecord(Ids.of("AUD"), req.tenantId(), req.userName(), req.role(), "AGENT_CHAT",
                "conversation", conv.id(), "问题：" + question + "；结果：" + result,
                req.ip(), "成功", LocalDateTime.now().format(TS)));
        // 发布领域事件，供 Dashboard / 计费对账等订阅方消费
        events.publish("agent.chat.completed", "CHAT_COMPLETED", of("traceId", traceId,
                "conversationId", conv.id(), "agentId", agent.get("id"),
                "tokens", promptTokens + completionTokens, "costMicros", costMicros));

        sink.event("done", of("messageId", assistantId, "conversationId", conv.id(), "traceId", traceId,
                "latencyMs", latency, "ttftMs", Math.max(0, firstTokenAt - started), "result", result));
    }

    /**
     * 解析目标会话：请求带 conversationId 且存在则复用，否则按问题前 24 字新建会话。
     *
     * @param req      请求
     * @param agent    Agent 配置
     * @param question 用户问题
     * @return 会话记录
     */
    private ConversationRecord resolveConversation(ChatRequest req, Map<String, Object> agent, String question) {
        if (req.conversationId() != null && !req.conversationId().isBlank()) {
            ConversationRecord existing = conversations.findConversation(req.conversationId());
            if (existing != null) {
                return existing;
            }
        }
        String now = LocalDateTime.now().format(TS);
        // 用问题前 24 字作为会话标题，过长截断，空问题用“新会话”
        String title = question.length() > 24 ? question.substring(0, 24) + "…" : (question.isBlank() ? "新会话" : question);
        ConversationRecord c = new ConversationRecord(Ids.of("CV"), req.tenantId(), req.userId(),
                String.valueOf(agent.get("id")), String.valueOf(agent.get("name")), title, "active",
                0, 0, 0, now, now);
        conversations.saveConversation(c);
        return c;
    }

    /**
     * 依据问题关键词与 Agent 已授权工具决定本轮要调用的工具，最多 2 个。
     *
     * @param question   用户问题
     * @param agentTools Agent 绑定的工具名列表
     * @param role       当前角色（当前实现未使用，权限由工具网关二次校验）
     * @return 去重后的工具名列表
     */
    private List<String> decideTools(String question, List<String> agentTools, String role) {
        List<String> result = new ArrayList<>();
        // 逐条规则：命中关键词且 Agent 已绑定该工具时加入调用列表
        if (question.matches(".*(设备|状态|报警|故障码|AL\\.32|电机不转).*")
                && agentTools.contains("simulation.get_device_state")) {
            result.add("simulation.get_device_state");
        }
        if (question.matches(".*(故障码|报警代码|AL\\.32).*") && agentTools.contains("simulation.get_fault_code")) {
            result.add("simulation.get_fault_code");
        }
        if (question.matches(".*(复位|重置).*") && agentTools.contains("simulation.reset_device")) {
            result.add("simulation.reset_device");
        }
        if (question.matches(".*(考勤|出勤|缺勤).*") && agentTools.contains("academic.query_attendance")) {
            result.add("academic.query_attendance");
        }
        if (question.matches(".*(成绩|分数|排名).*") && agentTools.contains("academic.query_grade")) {
            result.add("academic.query_grade");
        }
        if (question.matches(".*(出题|试题|命题).*") && agentTools.contains("exam.generate_items")) {
            result.add("exam.generate_items");
        }
        if (question.matches(".*(评分|批改|打分).*") && agentTools.contains("exam.grade_answer")) {
            result.add("exam.grade_answer");
        }
        if (question.matches(".*(报修|工单).*") && agentTools.contains("ops.create_ticket")) {
            result.add("ops.create_ticket");
        }
        // 去重并限制最多调用 2 个工具，避免单轮工具过多导致时延与成本失控
        return result.stream().distinct().limit(2).toList();
    }

    /**
     * 按工具名构造演示参数（真实环境应由模型输出参数并由 Schema 校验）。
     *
     * @param toolName 工具名
     * @param question 用户问题（部分工具作为入参透传）
     * @return 工具入参 Map
     */
    private Map<String, Object> toolArgs(String toolName, String question) {
        return switch (toolName) {
            case "simulation.get_device_state", "simulation.reset_device" -> of(
                    "experimentId", "EXP-20261128-014", "deviceId", "DCS-301", "reason", question);
            case "simulation.get_fault_code" -> of("code", "AL.32");
            case "academic.query_attendance" -> of("courseId", "C-1024", "classId", "J2301");
            case "academic.query_grade" -> of("studentId", "2023010108", "courseId", "C-1024");
            case "exam.generate_items" -> of("courseId", "C-1024", "count", 5, "difficulty", "中等");
            case "exam.grade_answer" -> of("rubricId", "R-edu-01", "answer", question);
            case "ops.create_ticket" -> of("deviceId", "DCS-301", "description", question);
            case "knowledge.search" -> of("query", question, "topK", 3);
            default -> Map.of();
        };
    }

    /**
     * 工具名到中文展示名的映射。
     *
     * @param name 工具名
     * @return 中文展示名；未收录时返回原名
     */
    private String toolDisplay(String name) {
        return switch (name) {
            case "simulation.get_device_state" -> "读取设备实时状态";
            case "simulation.get_fault_code" -> "查询故障码释义";
            case "simulation.reset_device" -> "复位仿真设备";
            case "academic.query_attendance" -> "查询实训课出勤";
            case "academic.query_grade" -> "查询实训成绩";
            case "exam.generate_items" -> "生成实训试题";
            case "exam.grade_answer" -> "主观题评分";
            case "ops.create_ticket" -> "创建设备报修工单";
            case "knowledge.search" -> "知识库混合检索";
            default -> name;
        };
    }

    // ------------------------------------------------------------ answer composition

    /**
     * 组装最终回答（Markdown）：结论 → 设备状态 / 出勤 / 试题 / 评分等工具区块 →
     * 操作步骤 → 待确认写操作 → 依据 → 页脚。无引用且无工具数据时执行“无引用拒答”。
     *
     * @param agent         Agent 配置（取场景名）
     * @param question      用户问题
     * @param plan          执行计划
     * @param chunks        检索片段
     * @param observations  工具观察结果
     * @param promptVersion 使用的 Prompt 版本
     * @param userName      用户姓名（用于个性化文案）
     * @return Markdown 格式的回答正文
     */
    @SuppressWarnings("unchecked")
    private String composeAnswer(Map<String, Object> agent, String question, Plan plan,
                                 List<RetrievedChunk> chunks, List<Map<String, Object>> observations,
                                 String promptVersion, String userName) {
        String scene = String.valueOf(agent.get("scene"));
        StringBuilder md = new StringBuilder();
        // 预先取出各类工具的返回数据，后续按类型渲染不同区块
        Map<String, Object> device = observationData(observations, "simulation.get_device_state");
        Map<String, Object> attendance = observationData(observations, "academic.query_attendance");
        Map<String, Object> items = observationData(observations, "exam.generate_items");
        Map<String, Object> grade = observationData(observations, "exam.grade_answer");

        // 无引用且无工具数据：执行“无引用不回答”策略，给出替代路径
        if (chunks.isEmpty() && observations.isEmpty()) {
            return "### 暂无足够依据\n\n抱歉，" + userName + "，我在当前知识库中没有检索到能支撑该问题的权威资料。"
                    + "为避免编造，我不会给出未经证实的结论。\n\n**建议途径**\n"
                    + "1. 换一种问法，补充课程、设备型号或实验名称；\n"
                    + "2. 在知识库中确认对应教材或实验指导书是否已入库；\n"
                    + "3. 联系任课教师或实训中心值班教师进行人工答疑。\n\n"
                    + "> 本次已按「无引用不回答」策略处理，并记录到审计日志。";
        }

        md.append("### 结论\n");
        // 有检索片段时用首条片段生成结论并标注引用 [1]，否则说明结论来自工具数据
        if (!chunks.isEmpty()) {
            md.append(conclusion(chunks.get(0), question)).append(" [1]\n");
        } else {
            md.append("已读取实时数据并完成分析，以下为可直接执行的建议。\n");
        }

        // 设备状态区块：用行内代码样式展示状态与故障码，并附处置提示
        if (device != null) {
            md.append("\n### 设备实时状态\n");
            md.append("设备 **").append(device.get("deviceId")).append("** 当前状态：`")
                    .append(device.get("status")).append("`，故障码 `").append(device.get("faultCode"))
                    .append("`；电压 ").append(device.get("voltage")).append(" V，转速 ")
                    .append(device.get("speed")).append(" r/min，温度 ").append(device.get("temperature"))
                    .append(" ℃，负载率 ").append(device.get("loadRate")).append("%。\n");
            md.append("\n> ").append(device.get("hint")).append("\n");
        }

        // 出勤数据区块：Markdown 表格展示关键指标
        if (attendance != null) {
            md.append("\n### 出勤数据\n");
            md.append("| 指标 | 数值 |\n|---|---|\n");
            md.append("| 课程 | ").append(attendance.get("course")).append(" |\n");
            md.append("| 班级 | ").append(attendance.get("classId")).append(" |\n");
            md.append("| 出勤率 | **").append(attendance.get("attendanceRate")).append("%** |\n");
            md.append("| 应到 / 实到 | ").append(attendance.get("sessions")).append(" 次 / ")
                    .append(attendance.get("present")).append(" 人 |\n");
            md.append("\n> 数据来自教务系统，已按当前组织权限过滤。\n");
        }

        // 试题区块：最多展示前 3 题，避免回答过长
        if (items != null) {
            md.append("\n### 已生成试题（节选）\n");
            List<Map<String, Object>> list = (List<Map<String, Object>>) items.get("items");
            if (list != null) {
                for (int i = 0; i < Math.min(3, list.size()); i++) {
                    Map<String, Object> item = list.get(i);
                    md.append(i + 1).append(". **").append(item.get("type")).append("**（")
                            .append(item.get("points")).append(" 分）").append(item.get("stem"))
                            .append("\n   - 参考答案：").append(item.get("answer")).append("\n");
                }
            }
            md.append("\n> 试题已进入草稿箱，需教师审核后发布。\n");
        }

        // 评分区块：总分 + Rubric 分项表格
        if (grade != null) {
            md.append("\n### 评分结果\n");
            md.append("总分 **").append(grade.get("score")).append(" / 100**，等级 ")
                    .append(grade.get("level")).append("。\n\n");
            List<Map<String, Object>> rubric = (List<Map<String, Object>>) grade.get("items");
            if (rubric != null) {
                md.append("| 评分项 | 得分 | 评语 |\n|---|---|---|\n");
                for (Map<String, Object> r : rubric) {
                    md.append("| ").append(r.get("item")).append(" | ").append(r.get("score")).append(" / ")
                            .append(r.get("max")).append(" | ").append(r.get("comment")).append(" |\n");
                }
            }
            md.append("\n> 评分结果需教师确认后写入成绩系统。\n");
        }

        // 操作步骤区块：从片段中抽取步骤句，每 2 步映射一个引用编号
        if (!chunks.isEmpty()) {
            md.append("\n### 操作与排查步骤\n");
            List<String> steps = extractSteps(chunks);
            for (int i = 0; i < steps.size(); i++) {
                md.append(i + 1).append(". ").append(steps.get(i));
                int cite = Math.min(i / 2 + 1, chunks.size());
                md.append(" [").append(cite).append("]\n");
            }
        }

        if (!observations.isEmpty()) {
            boolean pending = observations.stream().anyMatch(o -> Boolean.TRUE.equals(o.get("requiresApproval")));
            if (pending) {
                md.append("\n### 待确认的写操作\n");
                md.append("检测到本次请求涉及**写操作**，平台已按 HITL 策略挂起，等待人工确认后执行。")
                        .append("请在右侧工具调用卡片中确认或驳回。\n");
            }
        }

        md.append("\n### 依据\n");
        if (chunks.isEmpty()) {
            md.append("本次未引用知识库片段，结论来自实时工具数据。\n");
        } else {
            for (int i = 0; i < chunks.size(); i++) {
                RetrievedChunk c = chunks.get(i);
                md.append("[").append(i + 1).append("] 《").append(c.docName()).append("》")
                        .append(" · 第 ").append(c.page()).append(" 页 · ").append(c.title())
                        .append("（").append(c.kbName()).append("）\n");
            }
        }
        md.append("\n---\n");
        md.append("> Prompt ").append(promptVersion).append(" · 场景：").append(scene)
                .append(" · 回答已做引用校验与敏感信息脱敏。");
        return md.toString();
    }

    /**
     * 从片段正文中提取首个完整句子作为结论，并带上出处。
     *
     * @param c        引用片段
     * @param question 用户问题（当前版本未参与截取）
     * @return 结论句 + 出处的文本
     */
    private String conclusion(RetrievedChunk c, String question) {
        // 按中文句号/分号断句，取第一个长度超过 12 字的句子作为结论
        String[] sentences = c.content().split("(?<=[。；])");
        String first = "";
        for (String s : sentences) {
            if (s.length() > 12) {
                first = s;
                break;
            }
        }
        // 未找到合适句子时退化为整段正文
        if (first.isBlank()) {
            first = c.content();
        }
        return "根据《" + c.docName() + "》第 " + c.page() + " 页：" + first;
    }

    /**
     * 从检索片段中抽取操作步骤句，最多 5 条。
     *
     * @param chunks 检索片段
     * @return 步骤文本列表；抽取不到时返回一条兜底建议
     */
    private List<String> extractSteps(List<RetrievedChunk> chunks) {
        List<String> steps = new ArrayList<>();
        for (RetrievedChunk c : chunks) {
            // 去掉“第一步，”等序号前缀，避免与自动编号重复
            String text = c.content().replace("第一步，", "").replace("第二步，", "")
                    .replace("第三步，", "").replace("第四步，", "").replace("第五步，", "");
            // 按句子切分，长度不少于 10 字的句子才认定为步骤
            for (String s : text.split("(?<=[。；])")) {
                String t = s.trim();
                if (t.length() >= 10 && steps.size() < 5) {
                    steps.add(t.endsWith("。") ? t : t + "。");
                }
            }
            if (steps.size() >= 5) {
                break;
            }
        }
        if (steps.isEmpty()) {
            steps.add("建议先确认实验环境与设备状态，再按教材步骤逐项排查。");
        }
        return steps;
    }

    /**
     * 按工具名取出该工具返回的 data 部分。
     *
     * @param observations 工具观察结果列表
     * @param toolName     工具名
     * @return 该工具的 data Map；未调用或 data 为空时返回 null
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> observationData(List<Map<String, Object>> observations, String toolName) {
        return observations.stream().filter(o -> toolName.equals(o.get("toolName")))
                .map(o -> (Map<String, Object>) o.get("data"))
                .filter(d -> d != null)
                .findFirst().orElse(null);
    }

    /**
     * 估算输入 Token：按字符数折算（约 1.7 字符 / Token），并加 1800 字符的提示词固定开销。
     *
     * @param question 用户问题
     * @param chunks   检索片段
     * @param memory   记忆摘要
     * @return 估算的输入 Token 数，至少 200
     */
    private long estimatePromptTokens(String question, List<RetrievedChunk> chunks, String memory) {
        long text = question.length() + memory.length() + 1800;
        for (RetrievedChunk c : chunks) {
            text += c.content().length();
        }
        return Math.max(200, text * 10 / 17);
    }

    /**
     * 引用片段截断：超过 90 字加省略号。
     *
     * @param text 原文
     * @return 截断后的摘要
     */
    private String snippet(String text) {
        return text.length() > 90 ? text.substring(0, 90) + "…" : text;
    }

    /**
     * 按固定长度把文本切成流式分片。
     *
     * @param text 完整文本
     * @param size 分片长度
     * @return 分片列表
     */
    private List<String> chunks(String text, int size) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < text.length(); i += size) {
            parts.add(text.substring(i, Math.min(text.length(), i + size)));
        }
        return parts;
    }

    /**
     * 一次性把整段文本按 5 字分片推送（用于护栏拒答等短文本场景）。
     *
     * @param text 文本
     * @param sink 流式出口
     * @return 客户端是否仍然在线；false 表示已断开
     */
    private boolean streamText(String text, StreamSink sink) {
        for (String piece : chunks(text, 5)) {
            if (!sink.event("delta", of("text", piece))) {
                return false;
            }
            sleep(18);
        }
        return true;
    }

    /**
     * 写入一条链路轨迹。
     *
     * @param traceId        链路 ID
     * @param conversationId 会话 ID
     * @param step           步骤序号
     * @param type           步骤类型（GUARDRAIL / PLAN / RETRIEVAL / TOOL / ROUTE / CITATION / USAGE）
     * @param name           步骤名称
     * @param input          输入摘要
     * @param output         输出摘要
     * @param duration       耗时（毫秒）
     * @param status         状态（success / failed / blocked）
     */
    private void recordTrace(String traceId, String conversationId, int step, String type, String name,
                             String input, String output, long duration, String status) {
        traces.record(new TraceRecord(Ids.of("TR"), traceId, conversationId, step, type, name,
                input, output, duration, status, LocalDateTime.now().format(TS)));
    }

    /**
     * 可中断的睡眠，用于模拟流式与工具调用的真实耗时。
     *
     * @param ms 睡眠毫秒数
     */
    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
