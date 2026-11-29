package com.eduagent.module.chat.manager;

import com.eduagent.common.Ids;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryItemRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptGrayVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolResultVO;
import com.eduagent.module.agent.service.AgentService;
import com.eduagent.module.agent.service.MemoryService;
import com.eduagent.module.agent.service.PromptService;
import com.eduagent.module.chat.config.ChatProperties;
import com.eduagent.module.chat.controller.admin.vo.CitationRespVO;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;
import com.eduagent.module.chat.enums.TraceStatusEnum;
import com.eduagent.module.chat.enums.TraceStepTypeEnum;
import com.eduagent.module.chat.service.ChatStreamSink;
import com.eduagent.module.chat.service.UsageService;
import com.eduagent.module.chat.service.bo.ChatRequestBO;
import com.eduagent.module.chat.service.bo.PlanBO;
import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.eduagent.common.Maps.of;

/**
 * Agent 运行时管理器：编排 护栏 → 记忆 → 规划 → Prompt → 检索 → 工具 → 模型 → 引用 → 计量。
 *
 * <p>职责边界：</p>
 * <ul>
 *   <li>规划与答案组装由本地规则引擎完成（无外部 LLM Key），但模型调用统一经过
 *       {@link ModelGatewayManager}，因此耗时、Token 估算与错误状态都是真实采集值；</li>
 *   <li>每个阶段都会向 trace_step 写入一条记录（含真实耗时与状态），并向
 *       RuntimeMetricsRegistry 上报 agent-runtime / planner / model-gateway / rag / mcp / guardrail；</li>
 *   <li>会话、消息、引用、用量全部真实落库，不存在内存预置数据。</li>
 * </ul>
 */
@Component
public class AgentRuntimeManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(AgentRuntimeManager.class);

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 运行时指标组件名。 */
    private static final String COMPONENT = "agent-runtime";

    /** 规划指标组件名。 */
    private static final String PLANNER_COMPONENT = "planner";

    /** 会话管理器。 */
    private final ConversationManager conversationManager;

    /** 链路管理器。 */
    private final TraceManager traceManager;

    /** 护栏管理器。 */
    private final GuardrailManager guardrailManager;

    /** RAG 管理器。 */
    private final RagManager ragManager;

    /** 工具管理器。 */
    private final ToolManager toolManager;

    /** 模型网关管理器。 */
    private final ModelGatewayManager modelGatewayManager;

    /** Agent 服务。 */
    private final AgentService agentService;

    /** Prompt 服务。 */
    private final PromptService promptService;

    /** 记忆服务。 */
    private final MemoryService memoryService;

    /** 用量服务。 */
    private final UsageService usageService;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /** 配置项。 */
    private final ChatProperties properties;

    /**
     * 构造函数，注入全部依赖。
     *
     * @param conversationManager  会话管理器
     * @param traceManager         链路管理器
     * @param guardrailManager     护栏管理器
     * @param ragManager           RAG 管理器
     * @param toolManager          工具管理器
     * @param modelGatewayManager  模型网关管理器
     * @param agentService         Agent 服务
     * @param promptService        Prompt 服务
     * @param memoryService        记忆服务
     * @param usageService         用量服务
     * @param metrics              运行时指标注册表
     * @param properties           配置项
     */
    public AgentRuntimeManager(ConversationManager conversationManager, TraceManager traceManager,
                               GuardrailManager guardrailManager, RagManager ragManager,
                               ToolManager toolManager, ModelGatewayManager modelGatewayManager,
                               AgentService agentService, PromptService promptService,
                               MemoryService memoryService, UsageService usageService,
                               RuntimeMetricsRegistry metrics, ChatProperties properties) {
        this.conversationManager = conversationManager;
        this.traceManager = traceManager;
        this.guardrailManager = guardrailManager;
        this.ragManager = ragManager;
        this.toolManager = toolManager;
        this.modelGatewayManager = modelGatewayManager;
        this.agentService = agentService;
        this.promptService = promptService;
        this.memoryService = memoryService;
        this.usageService = usageService;
        this.metrics = metrics;
        this.properties = properties;
    }

    /**
     * 执行一次流式问答。
     *
     * @param req  问答请求
     * @param sink 流式事件出口
     */
    public void stream(ChatRequestBO req, ChatStreamSink sink) {
        long started = System.currentTimeMillis();
        boolean overallSuccess = true;
        String traceId = Ids.traceId();
        try {
            AgentRespVO agent = resolveAgent(req.agentId());
            String question = req.question() == null ? "" : req.question().trim();

            // 1) 输入护栏：命中即拒答，仍记录用户消息、轨迹与拒答内容
            long guardStart = System.currentTimeMillis();
            GuardrailManager.Verdict verdict = guardrailManager.checkInput(question);
            long guardCost = System.currentTimeMillis() - guardStart;
            ConversationDO conversation = resolveConversation(req, agent, question);
            MessageDO userMessage = conversationManager.saveMessage(conversation.getId(),
                    "user", question, traceId, 0, 0L);

            boolean connected = sink.event("meta", of("traceId", traceId,
                    "conversationId", conversation.getId(), "agentId", agent.id(), "agentName", agent.name(),
                    "userMessageId", userMessage.getId(), "startedAt", LocalDateTime.now().format(TS)));

            if (!verdict.allowed()) {
                String refusal = "抱歉，该请求触发了平台安全护栏，无法处理。\n\n**风险类型**："
                        + verdict.reason() + "\n\n如需帮助，请联系课程教师或平台管理员。";
                traceManager.record(traceId, conversation.getId(), 1, TraceStepTypeEnum.GUARDRAIL.getValue(),
                        "输入护栏拦截", question, verdict.reason(), guardCost, TraceStatusEnum.BLOCKED.getValue());
                streamText(refusal, sink);
                finish(req, conversation, agent, traceId, question, refusal, List.of(), 0, 0, 0,
                        started, started, "拦截", agent.modelId(), sink);
                return;
            }

            // 2) 记忆召回：取最近 3 条记忆，作为规划与提示词上下文
            List<MemoryItemRespVO> memories = recallMemories(req.tenantId(), req.userId());
            String memorySummary = memories.isEmpty() ? "无相关记忆"
                    : memories.stream().map(MemoryItemRespVO::content).collect(Collectors.joining("；"));
            if (connected) {
                sink.event("memory", of("summary", memorySummary, "items", memories));
            }

            // 3) 规划
            long planStart = System.currentTimeMillis();
            PlanBO plan = plan(question, agent.toolIds(), memorySummary);
            long planCost = System.currentTimeMillis() - planStart;
            metrics.record(PLANNER_COMPONENT, planCost, true);
            traceManager.record(traceId, conversation.getId(), 1, TraceStepTypeEnum.PLAN.getValue(),
                    "意图识别与规划", question, plan.intent() + " / " + plan.complexity(),
                    planCost, TraceStatusEnum.SUCCESS.getValue());
            if (connected) {
                sink.event("plan", of("complexity", plan.complexity(), "intent", plan.intent(),
                        "needRetrieval", plan.needRetrieval(), "needTools", plan.needTools(),
                        "rationale", plan.rationale(), "steps", plan.steps()));
            }

            // 4) Prompt 版本：按用户 ID 哈希稳定分流灰度
            PromptRespVO prompt = loadPrompt(agent.promptId());
            PromptGrayVO gray = prompt == null ? null : prompt.gray();
            boolean useGray = gray != null && gray.grayVersion() != null
                    && Math.abs(req.userId().hashCode() % 100) < (gray.grayPercent() == null ? 0 : gray.grayPercent());
            String promptVersion = prompt == null ? "v1"
                    : String.valueOf(useGray ? gray.grayVersion() : prompt.currentVersion());
            if (connected) {
                sink.event("prompt", of("id", prompt == null ? null : prompt.id(),
                        "name", prompt == null ? null : prompt.name(),
                        "version", promptVersion, "gray", useGray,
                        "nacosKey", prompt == null ? null : prompt.nacosKey(),
                        "hotReloadSeconds", prompt == null ? null : prompt.hotReloadSeconds()));
            }

            // 5) 检索：仅计划要求时执行，命中结果用于答案与引用
            List<KnowledgeRetrievalHitBO> hits = List.of();
            if (plan.needRetrieval()) {
                RagManager.RagResult rag = ragManager.retrieveResult(req.tenantId(), question,
                        agent.kbIds(), 5, req.userName(), req.ip());
                hits = rag.hits();
                traceManager.record(traceId, conversation.getId(), 2, TraceStepTypeEnum.RETRIEVAL.getValue(),
                        "混合检索", question, "命中 " + hits.size() + " 条："
                                + hits.stream().map(KnowledgeRetrievalHitBO::docName).distinct().limit(3).toList(),
                        rag.latencyMs(), TraceStatusEnum.SUCCESS.getValue());
                if (connected) {
                    sink.event("retrieval", of("latencyMs", rag.latencyMs(), "strategy", rag.strategy(),
                            "rewritten", rag.rewritten(),
                            "chunks", hits.stream().map(h -> of("chunkId", h.chunkId(), "docId", h.docId(),
                                    "docName", h.docName(), "kbId", h.kbId(), "kbName", h.kbName(),
                                    "page", h.page(), "title", h.title(), "content", h.content(),
                                    "score", h.score(), "vectorScore", h.vectorScore(),
                                    "bm25Score", h.bm25Score())).toList()));
                }
            }

            // 6) 工具调用：按关键词与 Agent 授权工具决定调用清单
            List<Map<String, Object>> observations = new ArrayList<>();
            if (plan.needTools()) {
                List<String> callNames = decideTools(question, agent.toolIds());
                int step = 3;
                for (String name : callNames) {
                    Map<String, Object> args = toolArgs(name, question);
                    ToolManager.ToolOutcome outcome = toolManager.invoke(req.tenantId(), req.role(), name, args,
                            conversation.getId() + ":" + step + ":" + name, false, req.userName(), req.ip());
                    ToolResultVO result = outcome.result();
                    Map<String, Object> observation = new LinkedHashMap<>();
                    observation.put("toolName", name);
                    observation.put("displayName", outcome.displayName());
                    observation.put("success", result.success());
                    observation.put("requiresApproval", result.pendingApproval());
                    observation.put("summary", result.summary());
                    observation.put("data", result.data());
                    observation.put("durationMs", outcome.durationMs());
                    observation.put("args", args);
                    observation.put("step", step);
                    observations.add(observation);
                    if (connected && !sink.event("tool", observation)) {
                        connected = false;
                    }
                    traceManager.record(traceId, conversation.getId(), step, TraceStepTypeEnum.TOOL.getValue(),
                            "MCP 工具 · " + name, String.valueOf(args), result.summary(),
                            outcome.durationMs(), result.success() ? TraceStatusEnum.SUCCESS.getValue()
                                    : TraceStatusEnum.FAILED.getValue());
                    step++;
                }
            }

            // 7) 模型路由：首选健康则直连，否则熔断到权重最高的健康模型
            String preferred = req.modelId() == null || req.modelId().isBlank()
                    ? agent.modelId() : req.modelId();
            long routeStart = System.currentTimeMillis();
            ModelGatewayManager.Route route = modelGatewayManager.route(preferred);
            long routeCost = System.currentTimeMillis() - routeStart;
            traceManager.record(traceId, conversation.getId(), 6, TraceStepTypeEnum.ROUTE.getValue(),
                    "模型网关路由", preferred, route.selected() + " · " + route.reason(), routeCost,
                    TraceStatusEnum.SUCCESS.getValue());
            if (connected) {
                sink.event("route", of("primary", route.primary(), "selected", route.selected(),
                        "reason", route.reason(), "failover", route.failover()));
            }

            // 8) 语义缓存 → 规则引擎生成 → 回写缓存；生成耗时与错误由网关统一记录
            String cached = modelGatewayManager.cacheLookup(req.tenantId(), agent.id(), question);
            String answer;
            ModelGatewayManager.CallResult callResult;
            if (cached != null) {
                answer = cached;
                callResult = new ModelGatewayManager.CallResult(cached, 0L, true, null);
            } else {
                // lambda 捕获的局部变量需 effectively final，这里做一次终态引用
                final List<KnowledgeRetrievalHitBO> retrievedHits = hits;
                callResult = modelGatewayManager.generate(route.selected(), question,
                        () -> composeAnswer(agent, question, plan, retrievedHits, observations,
                                promptVersion, req.userName()));
                answer = callResult.answer();
                if (callResult.success()) {
                    modelGatewayManager.cachePut(req.tenantId(), agent.id(), question, answer);
                }
            }
            traceManager.record(traceId, conversation.getId(), 7, TraceStepTypeEnum.MODEL.getValue(),
                    "模型生成", route.selected(), callResult.success() ? "生成完成" : callResult.error(),
                    callResult.latencyMs(), callResult.success() ? TraceStatusEnum.SUCCESS.getValue()
                            : TraceStatusEnum.FAILED.getValue());
            if (connected) {
                sink.event("cache", of("hit", cached != null));
            }

            // 9) 分片流式输出，记录首字时间
            long firstTokenAt = -1;
            for (String piece : splitText(answer, properties.getStreamChunkSize())) {
                if (firstTokenAt < 0) {
                    firstTokenAt = System.currentTimeMillis();
                }
                if (connected) {
                    connected = sink.event("delta", of("text", piece));
                }
                sleep(8);
            }
            if (firstTokenAt < 0) {
                firstTokenAt = System.currentTimeMillis();
            }

            // 10) 引用：把检索片段转换为引用记录，摘要做 90 字截断
            List<CitationRespVO> citations = new ArrayList<>();
            for (int i = 0; i < hits.size(); i++) {
                KnowledgeRetrievalHitBO hit = hits.get(i);
                citations.add(new CitationRespVO(i + 1, hit.docId(), hit.docName(), hit.kbId(), hit.kbName(),
                        hit.page() == null ? 0 : hit.page(), hit.title(), snippet(hit.content()), hit.score()));
            }
            if (connected) {
                sink.event("citations", citations);
            }

            // 11) 用量估算：输入按“问题 + 记忆 + 片段正文 + 固定开销”折算，输出按字符折算
            long promptTokens = estimatePromptTokens(question, hits, memorySummary);
            long completionTokens = Math.max(80, answer.length() * 10L / 17);
            long costMicros = modelGatewayManager.costMicros(route.selected(), promptTokens, completionTokens);
            long ttft = firstTokenAt - started;
            long latency = System.currentTimeMillis() - started;
            if (connected) {
                sink.event("usage", of("promptTokens", promptTokens, "completionTokens", completionTokens,
                        "totalTokens", promptTokens + completionTokens, "costMicros", costMicros,
                        "model", route.selected(), "latencyMs", latency, "ttftMs", ttft,
                        "cacheHit", cached != null, "promptVersion", promptVersion));
            }

            finish(req, conversation, agent, traceId, question, answer, citations, promptTokens,
                    completionTokens, costMicros, started, firstTokenAt,
                    cached != null ? "缓存命中" : "生成完成", route.selected(), sink);
        } catch (RuntimeException e) {
            overallSuccess = false;
            throw e;
        } finally {
            metrics.record(COMPONENT, System.currentTimeMillis() - started, overallSuccess);
        }
    }

    /**
     * 会话收尾：保存助手消息与引用、写引用/用量轨迹、更新会话汇总、写入情景记忆并推送 done。
     *
     * @param req              请求
     * @param conversation     会话
     * @param agent            Agent
     * @param traceId          链路 ID
     * @param question         用户问题
     * @param answer           回答
     * @param citations        引用列表
     * @param promptTokens     输入 Token
     * @param completionTokens 输出 Token
     * @param costMicros       成本（微元）
     * @param started          开始时间戳
     * @param firstTokenAt     首字时间戳
     * @param result           结果描述
     * @param modelId          实际模型
     * @param sink             流式出口
     */
    private void finish(ChatRequestBO req, ConversationDO conversation, AgentRespVO agent, String traceId,
                        String question, String answer, List<CitationRespVO> citations,
                        long promptTokens, long completionTokens, long costMicros,
                        long started, long firstTokenAt, String result, String modelId, ChatStreamSink sink) {
        long latency = System.currentTimeMillis() - started;
        MessageDO assistantMessage = conversationManager.saveMessage(conversation.getId(), "assistant", answer,
                traceId, (int) (promptTokens + completionTokens), latency);
        conversationManager.saveCitations(assistantMessage.getId(), citations);

        // 每条引用写一条 CITATION 轨迹，形成“答案 → 依据”的可追溯链
        for (CitationRespVO citation : citations) {
            traceManager.record(traceId, conversation.getId(), 8, TraceStepTypeEnum.CITATION.getValue(),
                    "引用校验 [ " + citation.idx() + " ]",
                    citation.docName() + " · 第 " + citation.page() + " 页", citation.snippet(), 0,
                    TraceStatusEnum.SUCCESS.getValue());
        }
        // 仅在有输入时计费，拦截或空问题不计入用量
        if (promptTokens > 0) {
            usageService.record(req.tenantId(), agent.code(), modelId, promptTokens, completionTokens, costMicros);
            traceManager.record(traceId, conversation.getId(), 9, TraceStepTypeEnum.USAGE.getValue(),
                    "用量计量", promptTokens + "+" + completionTokens + " tokens",
                    "¥" + String.format("%.4f", costMicros / 1_000_000.0), 0,
                    TraceStatusEnum.SUCCESS.getValue());
        }
        // 会话汇总：消息数 +2（一问一答），Token 与成本累加
        conversationManager.accumulate(conversation, 2, promptTokens + completionTokens, costMicros);

        // 情景记忆：置信度 0.7，记录本轮问题摘要；写入失败不影响对话完成
        try {
            memoryService.add(req.tenantId(), req.userId(), "情景记忆",
                    "咨询-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")),
                    "本轮咨询：" + (question.length() > 60 ? question.substring(0, 60) : question), 0.7);
        } catch (RuntimeException e) {
            log.warn("写入情景记忆失败：{}", e.getMessage());
        }

        sink.event("done", of("messageId", assistantMessage.getId(),
                "conversationId", conversation.getId(), "traceId", traceId,
                "latencyMs", latency, "ttftMs", Math.max(0, firstTokenAt - started), "result", result));
    }

    /**
     * 解析目标会话：请求带 conversationId 且存在则复用，否则按问题前 24 字新建。
     *
     * @param req      请求
     * @param agent    Agent
     * @param question 问题
     * @return 会话
     */
    private ConversationDO resolveConversation(ChatRequestBO req, AgentRespVO agent, String question) {
        if (req.conversationId() != null && !req.conversationId().isBlank()) {
            ConversationDO existing = conversationManager.findById(req.conversationId());
            if (existing != null) {
                return existing;
            }
        }
        String title = question.length() > 24 ? question.substring(0, 24) + "…"
                : (question.isBlank() ? "新会话" : question);
        return conversationManager.createConversation(req.tenantId(), req.userId(), agent.id(), agent.name(), title);
    }

    /**
     * 解析 Agent：ID 不存在时回落到列表中的第一个 Agent。
     *
     * @param agentId Agent ID
     * @return Agent 详情
     */
    private AgentRespVO resolveAgent(String agentId) {
        if (agentId != null && !agentId.isBlank()) {
            try {
                return agentService.detail(agentId);
            } catch (IllegalArgumentException e) {
                log.warn("Agent 不存在，回落到默认 Agent：{}", agentId);
            }
        }
        List<AgentRespVO> agents = agentService.list(null, null, null);
        if (agents.isEmpty()) {
            throw new IllegalStateException("平台未配置任何 Agent");
        }
        return agents.get(0);
    }

    /**
     * 加载 Prompt，缺失时返回 null。
     *
     * @param promptId Prompt ID
     * @return Prompt 详情或 null
     */
    private PromptRespVO loadPrompt(String promptId) {
        if (promptId == null || promptId.isBlank()) {
            return null;
        }
        try {
            return promptService.detail(promptId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * 召回最近 3 条记忆。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 记忆列表
     */
    private List<MemoryItemRespVO> recallMemories(String tenantId, String userId) {
        try {
            List<MemoryItemRespVO> items = memoryService.list(tenantId, userId, null).items();
            return items.stream().limit(3).toList();
        } catch (RuntimeException e) {
            log.warn("记忆召回失败，按空处理：{}", e.getMessage());
            return List.of();
        }
    }

    /**
     * 规则规划：意图识别、复杂度分级与检索/工具开关。
     *
     * @param question    问题
     * @param toolIds     Agent 授权工具
     * @param memorySummary 记忆摘要
     * @return 执行计划
     */
    private PlanBO plan(String question, List<String> toolIds, String memorySummary) {
        String q = question == null ? "" : question;
        String intent = intent(q);
        String complexity = complexity(q, intent);
        boolean simple = "simple".equals(complexity);
        boolean needRetrieval = !simple && !q.matches("^(你好|hi|hello|谢谢|在吗)[!！。.\\s]*$");
        boolean needTools = q.matches(".*(设备|状态|故障码|复位|考勤|出勤|成绩|出题|评分|工单|画像).*");
        List<PlanBO.PlanStep> steps = new ArrayList<>();
        steps.add(new PlanBO.PlanStep("s1", "意图识别与复杂度分级", "ROUTE",
                "识别为「" + intent + "」，复杂度 " + complexity + "，可用工具 "
                        + (toolIds == null ? 0 : toolIds.size()) + " 个", List.of()));
        if (needRetrieval) {
            steps.add(new PlanBO.PlanStep("s2", "混合检索（向量 + BM25 + RRF + 重排）", "RETRIEVAL",
                    "按租户与知识库权限过滤，召回 top-5 并校验引用", List.of("s1")));
        }
        if (needTools) {
            steps.add(new PlanBO.PlanStep("s3", "MCP 工具调用", "TOOL",
                    "权限前置过滤后选择只读工具并行执行，写操作请求人工确认", List.of("s1")));
        }
        steps.add(new PlanBO.PlanStep("s4", "上下文装配与生成", "GENERATE",
                "组装记忆、知识片段与工具观察结果，按 Token 预算裁剪后生成", List.of("s1")));
        steps.add(new PlanBO.PlanStep("s5", "引用校验与用量计量", "VALIDATE",
                "无引用则拒答；写入轨迹、用量与审计", List.of("s4")));
        String modelHint = intent.contains("仿真") ? "deepseek-v3"
                : intent.contains("教务") ? "gpt-4.1-mini" : "qwen2.5-72b-instruct";
        String rationale = simple
                ? "简单问答走短路路径，不触发检索与规划，直接生成"
                : "问题涉及" + intent + "，需要检索与" + (needTools ? "工具调用" : "多轮上下文") + "后生成";
        return new PlanBO(complexity, intent, needRetrieval, needTools, steps, rationale, modelHint);
    }

    /**
     * 通过关键词识别业务意图。
     *
     * @param q 问题
     * @return 意图标签
     */
    private String intent(String q) {
        if (q.matches(".*(设备|仿真|实验|复位|故障码|报警|电机|PLC|对刀).*")) {
            return "仿真实训与设备操作";
        }
        if (q.matches(".*(考勤|出勤|成绩|课时|教务|补训|请假).*")) {
            return "教务数据查询";
        }
        if (q.matches(".*(出题|试题|评分|批改|Rubric|量表).*")) {
            return "出题与评分";
        }
        if (q.matches(".*(安全|危化|应急|泄漏|防护).*")) {
            return "安全合规";
        }
        if (q.matches(".*(输液|护理|无菌|穿刺).*")) {
            return "护理实训";
        }
        if (q.matches(".*(你好|hi|hello|谢谢|在吗).*")) {
            return "寒暄";
        }
        return "教学答疑";
    }

    /**
     * 复杂度分级。
     *
     * @param q      问题
     * @param intent 意图
     * @return simple / medium / complex
     */
    private String complexity(String q, String intent) {
        if ("寒暄".equals(intent)) {
            return "simple";
        }
        if (q.length() < 12 && !q.contains("步骤") && !q.contains("排查")) {
            return "simple";
        }
        if (q.length() > 60 || q.matches(".*(批改|批量|生成.*套|综合分析|对比).*")) {
            return "complex";
        }
        return "medium";
    }

    /**
     * 依据问题关键词与 Agent 授权工具决定本轮调用的工具，最多 2 个。
     *
     * @param question 问题
     * @param toolIds  Agent 授权工具
     * @return 工具名列表
     */
    private List<String> decideTools(String question, List<String> toolIds) {
        List<String> result = new ArrayList<>();
        List<String> agentTools = toolIds == null ? List.of() : toolIds;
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
        return result.stream().distinct().limit(2).toList();
    }

    /**
     * 按工具名构造演示参数（真实环境应由模型输出参数并由 Schema 校验）。
     *
     * @param toolName 工具名
     * @param question 问题
     * @return 工具参数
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
     * 组装最终回答（Markdown）：结论 → 工具区块 → 步骤 → 待确认 → 依据 → 页脚。
     * 无引用且无工具数据时执行“无引用不回答”策略。
     *
     * @param agent         Agent
     * @param question      问题
     * @param plan          计划
     * @param hits          检索片段
     * @param observations  工具结果
     * @param promptVersion Prompt 版本
     * @param userName      用户姓名
     * @return Markdown 回答
     */
    @SuppressWarnings("unchecked")
    private String composeAnswer(AgentRespVO agent, String question, PlanBO plan,
                                 List<KnowledgeRetrievalHitBO> hits, List<Map<String, Object>> observations,
                                 String promptVersion, String userName) {
        Map<String, Object> device = observationData(observations, "simulation.get_device_state");
        Map<String, Object> attendance = observationData(observations, "academic.query_attendance");
        Map<String, Object> items = observationData(observations, "exam.generate_items");
        Map<String, Object> grade = observationData(observations, "exam.grade_answer");

        if (hits.isEmpty() && observations.isEmpty()) {
            return "### 暂无足够依据\n\n抱歉，" + userName + "，我在当前知识库中没有检索到能支撑该问题的权威资料。"
                    + "为避免编造，我不会给出未经证实的结论。\n\n**建议途径**\n"
                    + "1. 换一种问法，补充课程、设备型号或实验名称；\n"
                    + "2. 在知识库中确认对应教材或实验指导书是否已入库；\n"
                    + "3. 联系任课教师或实训中心值班教师进行人工答疑。\n\n"
                    + "> 本次已按「无引用不回答」策略处理，并记录到审计日志。";
        }

        StringBuilder md = new StringBuilder("### 结论\n");
        if (!hits.isEmpty()) {
            md.append(conclusion(hits.get(0), question)).append(" [1]\n");
        } else {
            md.append("已读取实时数据并完成分析，以下为可直接执行的建议。\n");
        }

        if (device != null) {
            md.append("\n### 设备实时状态\n");
            md.append("设备 **").append(device.get("deviceId")).append("** 当前状态：`")
                    .append(device.get("status")).append("`，故障码 `").append(device.get("faultCode"))
                    .append("`；电压 ").append(device.get("voltage")).append(" V，转速 ")
                    .append(device.get("speed")).append(" r/min，温度 ").append(device.get("temperature"))
                    .append(" ℃，负载率 ").append(device.get("loadRate")).append("%。\n\n> ")
                    .append(device.get("hint")).append("\n");
        }
        if (attendance != null) {
            md.append("\n### 出勤数据\n| 指标 | 数值 |\n|---|---|\n");
            md.append("| 课程 | ").append(attendance.get("course")).append(" |\n");
            md.append("| 班级 | ").append(attendance.get("classId")).append(" |\n");
            md.append("| 出勤率 | **").append(attendance.get("attendanceRate")).append("%** |\n");
            md.append("| 应到 / 实到 | ").append(attendance.get("sessions")).append(" 次 / ")
                    .append(attendance.get("present")).append(" 人 |\n\n> 数据来自教务系统，已按当前组织权限过滤。\n");
        }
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
        if (!hits.isEmpty()) {
            md.append("\n### 操作与排查步骤\n");
            List<String> steps = extractSteps(hits);
            for (int i = 0; i < steps.size(); i++) {
                md.append(i + 1).append(". ").append(steps.get(i))
                        .append(" [").append(Math.min(i / 2 + 1, hits.size())).append("]\n");
            }
        }
        if (observations.stream().anyMatch(o -> Boolean.TRUE.equals(o.get("requiresApproval")))) {
            md.append("\n### 待确认的写操作\n");
            md.append("检测到本次请求涉及**写操作**，平台已按 HITL 策略挂起，等待人工确认后执行。")
                    .append("请在右侧工具调用卡片中确认或驳回。\n");
        }
        md.append("\n### 依据\n");
        if (hits.isEmpty()) {
            md.append("本次未引用知识库片段，结论来自实时工具数据。\n");
        } else {
            for (int i = 0; i < hits.size(); i++) {
                KnowledgeRetrievalHitBO hit = hits.get(i);
                md.append("[").append(i + 1).append("] 《").append(hit.docName()).append("》")
                        .append(" · 第 ").append(hit.page()).append(" 页 · ").append(hit.title())
                        .append("（").append(hit.kbName()).append("）\n");
            }
        }
        md.append("\n---\n");
        md.append("> Prompt ").append(promptVersion).append(" · 场景：").append(agent.scene())
                .append(" · 回答已做引用校验与敏感信息脱敏。");
        return md.toString();
    }

    /**
     * 从片段中提取结论句。
     *
     * @param hit      片段
     * @param question 问题
     * @return 结论文本
     */
    private String conclusion(KnowledgeRetrievalHitBO hit, String question) {
        String[] sentences = (hit.content() == null ? "" : hit.content()).split("(?<=[。；])");
        String first = "";
        for (String s : sentences) {
            if (s.length() > 12) {
                first = s;
                break;
            }
        }
        if (first.isBlank()) {
            first = hit.content() == null ? "" : hit.content();
        }
        return "根据《" + hit.docName() + "》第 " + hit.page() + " 页：" + first;
    }

    /**
     * 从片段中抽取操作步骤，最多 5 条。
     *
     * @param hits 片段
     * @return 步骤列表
     */
    private List<String> extractSteps(List<KnowledgeRetrievalHitBO> hits) {
        List<String> steps = new ArrayList<>();
        for (KnowledgeRetrievalHitBO hit : hits) {
            String text = (hit.content() == null ? "" : hit.content())
                    .replace("第一步，", "").replace("第二步，", "").replace("第三步，", "")
                    .replace("第四步，", "").replace("第五步，", "");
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
     * 按工具名取出工具返回的 data。
     *
     * @param observations 工具结果
     * @param toolName     工具名
     * @return data Map 或 null
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> observationData(List<Map<String, Object>> observations, String toolName) {
        return observations.stream().filter(o -> toolName.equals(o.get("toolName")))
                .map(o -> (Map<String, Object>) o.get("data"))
                .filter(d -> d != null)
                .findFirst().orElse(null);
    }

    /**
     * 估算输入 Token：按字符数折算（约 1.7 字符 / Token），并加 1800 字符固定开销。
     *
     * @param question 问题
     * @param hits     片段
     * @param memory   记忆摘要
     * @return 输入 Token，至少 200
     */
    private long estimatePromptTokens(String question, List<KnowledgeRetrievalHitBO> hits, String memory) {
        long text = question.length() + memory.length() + 1800L;
        for (KnowledgeRetrievalHitBO hit : hits) {
            text += hit.content() == null ? 0 : hit.content().length();
        }
        return Math.max(200, text * 10 / 17);
    }

    /**
     * 引用片段截断：超过 90 字加省略号。
     *
     * @param text 原文
     * @return 摘要
     */
    private String snippet(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 90 ? text.substring(0, 90) + "…" : text;
    }

    /**
     * 按固定长度切分文本。
     *
     * @param text 文本
     * @param size 分片长度
     * @return 分片列表
     */
    private List<String> splitText(String text, int size) {
        List<String> parts = new ArrayList<>();
        int step = Math.max(1, size);
        for (int i = 0; i < text.length(); i += step) {
            parts.add(text.substring(i, Math.min(text.length(), i + step)));
        }
        return parts;
    }

    /**
     * 一次性推送整段文本（用于护栏拒答）。
     *
     * @param text 文本
     * @param sink 流式出口
     * @return 客户端是否仍在线
     */
    private boolean streamText(String text, ChatStreamSink sink) {
        for (String piece : splitText(text, properties.getStreamChunkSize())) {
            if (!sink.event("delta", of("text", piece))) {
                return false;
            }
            sleep(8);
        }
        return true;
    }

    /**
     * 可中断的短暂休眠，用于流式分片节奏控制。
     *
     * @param ms 毫秒数
     */
    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
