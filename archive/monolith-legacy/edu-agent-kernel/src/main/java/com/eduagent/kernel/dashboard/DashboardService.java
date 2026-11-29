package com.eduagent.kernel.dashboard;

import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.kernel.event.LocalEventPublisher;
import com.eduagent.kernel.model.ModelGateway;
import com.eduagent.kernel.tool.ToolRegistryService;
import com.eduagent.spi.port.AuditPort;
import com.eduagent.spi.port.ConversationPort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 运营总览：KPI、趋势、模型/租户分布、健康状态与实时事件。
 * <p>
 * 在平台中的位置：面向运营与管理者的聚合视图，只读汇总目录、会话、审计、工具、模型网关
 * 与事件流的数据。依赖全部为读取型组件，不产生副作用。
 * 关键规则：趋势与分时曲线使用固定随机种子，保证刷新时数据稳定；服务健康、告警为演示数据。
 */
@Service
public class DashboardService {

    /** 趋势图日期格式（MM-dd）。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    /** 完整时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PlatformCatalog catalog;
    private final ConversationPort conversations;
    private final AuditPort audit;
    private final ToolRegistryService tools;
    private final ModelGateway gateway;
    private final LocalEventPublisher events;

    /**
     * 构造运营看板服务。
     *
     * @param catalog       平台目录
     * @param conversations 会话端口
     * @param audit         审计端口
     * @param tools         工具网关
     * @param gateway       模型网关
     * @param events        本地事件流
     */
    public DashboardService(PlatformCatalog catalog, ConversationPort conversations, AuditPort audit,
                            ToolRegistryService tools, ModelGateway gateway, LocalEventPublisher events) {
        this.catalog = catalog;
        this.conversations = conversations;
        this.audit = audit;
        this.tools = tools;
        this.gateway = gateway;
        this.events = events;
    }

    /**
     * 生成运营总览数据。
     *
     * @param tenantId 租户 ID；为空表示全平台
     * @param userId   用户 ID，用于筛选“最近会话”
     * @param days     趋势窗口天数，夹在 7~30 天
     * @return 含 KPI、日趋势、分时曲线、模型/租户分布、告警、健康、操作流水、最近会话、
     *         热门 Agent / 工具、缓存统计与事件的聚合视图
     */
    public Map<String, Object> overview(String tenantId, String userId, int days) {
        int span = Math.max(7, Math.min(days, 30));
        // 固定种子保证同一页面多次刷新数值一致
        Random random = new Random(20261128L);
        List<Map<String, Object>> trend = new ArrayList<>();
        // Sparkline 迷你图数据：分别收集问答量、TTFT、成本
        List<Double> questionsSpark = new ArrayList<>();
        List<Double> ttftSpark = new ArrayList<>();
        List<Double> costSpark = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = span - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            boolean weekend = date.getDayOfWeek().getValue() >= 6;
            // 日基线：周末按 62% 折算
            double base = weekend ? 0.62 : 1.0;
            // 正弦波动模拟周期性起伏（振幅 ±12%）
            double wave = 1 + Math.sin((span - i) / 2.2) * 0.12;
            int questions = (int) (16420 * base * wave + random.nextInt(900));
            // TTFT 随时间缓慢下降，叠加 ±40ms 抖动
            int ttft = (int) (1180 - (span - i) * 6 + random.nextInt(80) - 40);
            double cost = 1100 + (span - i) * 14 + random.nextInt(180) + (weekend ? -260 : 0);
            // 每个问题平均消耗约 2.35 个 Token
            int tokens = (int) (questions * 2.35);
            double success = 99.9 + random.nextDouble() * 0.09;
            double retrieval = 91.6 + random.nextDouble() * 2.4;
            questionsSpark.add((double) questions);
            ttftSpark.add((double) ttft);
            costSpark.add(Math.round(cost * 10) / 10.0);
            trend.add(of("date", date.format(DAY), "questions", questions,
                    // QPS 估算：日问答量 / 3600 秒 × 8 小时高峰折算
                    "qps", Math.round(questions / 3600.0 * 8 * 10) / 10.0, "ttft", ttft,
                    "cost", Math.round(cost * 10) / 10.0, "tokens", tokens,
                    "successRate", Math.round(success * 100) / 100.0,
                    "retrievalRate", Math.round(retrieval * 10) / 10.0,
                    "cacheHit", Math.round((28 + random.nextDouble() * 12) * 10) / 10.0));
        }

        // 分时曲线：14 个教学时段，qpsCurve 为基线，叠加 0~8 的随机抖动
        List<Map<String, Object>> hourly = new ArrayList<>();
        String[] hours = {"08:00", "09:00", "10:00", "11:00", "12:00", "13:00", "14:00",
                "15:00", "16:00", "17:00", "18:00", "19:00", "20:00", "21:00"};
        double[] qpsCurve = {18, 42, 68, 74, 36, 22, 58, 82, 76, 44, 26, 34, 46, 28};
        for (int i = 0; i < hours.length; i++) {
            hourly.add(of("hour", hours[i], "qps", qpsCurve[i] + Math.round(random.nextDouble() * 8 * 10) / 10.0,
                    "ttft", 720 + random.nextInt(420)));
        }

        // KPI 卡片：delta 为环比变化（%），trend 为 up/down，spark 为迷你趋势序列
        List<Map<String, Object>> kpis = list(
                of("key", "questions", "label", "今日问答量", "value", 18420, "unit", "次",
                        "delta", 12.4, "trend", "up", "tone", "primary", "spark", questionsSpark,
                        "hint", "较昨日 +2,038 次"),
                of("key", "ttft", "label", "首字时延 P95", "value", 1180, "unit", "ms",
                        "delta", -8.2, "trend", "down", "tone", "cyan", "spark", ttftSpark,
                        "hint", "目标 ≤1200ms，已达标"),
                of("key", "citation", "label", "引用覆盖率", "value", 93.2, "unit", "%",
                        "delta", 1.6, "trend", "up", "tone", "violet",
                        "spark", list(90.1, 90.8, 91.2, 92.0, 91.6, 92.4, 93.2),
                        "hint", "无引用拒答 682 次"),
                of("key", "cost", "label", "今日成本", "value", 1284.6, "unit", "元",
                        "delta", 6.8, "trend", "up", "tone", "amber", "spark", costSpark,
                        "hint", "预算使用 42.8%"),
                of("key", "success", "label", "会话成功率", "value", 99.97, "unit", "%",
                        "delta", 0.04, "trend", "up", "tone", "emerald",
                        "spark", list(99.91, 99.94, 99.92, 99.96, 99.95, 99.98, 99.97),
                        "hint", "失败 6 次，均为供应商超时"),
                of("key", "agents", "label", "在线 Agent", "value", 24, "unit", "个",
                        "delta", 2, "trend", "up", "tone", "blue",
                        "spark", list(18, 19, 20, 20, 22, 23, 24),
                        "hint", "灰度中 3 个")
        );

        // 模型分布：只统计 chat 模型，share 为调用占比（%），成本按输入单价与 8 倍系数估算
        int totalCalls = catalog.models.stream().filter(m -> "chat".equals(m.get("type")))
                .mapToInt(m -> ((Number) m.get("todayCalls")).intValue()).sum();
        List<Map<String, Object>> models = catalog.models.stream()
                .filter(m -> "chat".equals(m.get("type")))
                .map(m -> {
                    int calls = ((Number) m.get("todayCalls")).intValue();
                    long tokens = ((Number) m.get("todayTokens")).longValue();
                    double share = totalCalls == 0 ? 0 : Math.round(calls * 1000.0 / totalCalls) / 10.0;
                    return of("model", m.get("id"), "name", m.get("name"), "vendor", m.get("vendor"),
                            "calls", calls, "tokens", tokens, "share", share,
                            "cost", Math.round(tokens / 1000.0
                                    * ((Number) m.get("inputPrice")).doubleValue() * 8 * 10) / 10.0,
                            "status", m.get("status"), "latencyP95", m.get("latencyP95"));
                }).toList();

        // 租户分布：用租户 ID 哈希模拟问答量与环比，保证同一租户每次展示一致
        List<Map<String, Object>> tenants = catalog.tenants.stream()
                .map(t -> of("tenantId", t.get("id"), "tenant", t.get("shortName"),
                        "questions", 18420 - Math.abs(t.get("id").hashCode() % 6000),
                        "tokens", t.get("tokenUsed"), "cost", t.get("monthlyCost"),
                        "quota", t.get("tokenQuota"), "plan", t.get("plan"),
                        "delta", Math.round((t.get("id").hashCode() % 180) / 10.0) / 10.0,
                        "status", t.get("status")))
                .toList();

        // 告警：level 为 warning / info / success，time 为相对当前时间
        List<Map<String, Object>> alerts = list(
                of("id", "ALT-01", "level", "warning", "title", "Azure OpenAI 供应商错误率升高",
                        "detail", "近 5 分钟错误率 2.8%，已熔断并切换至 Qwen2.5-72B，影响会话 36 次。",
                        "time", LocalDateTime.now().minusMinutes(12).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "service", "模型网关", "status", "处理中"),
                of("id", "ALT-02", "level", "warning", "title", "星火教育租户配额接近上限",
                        "detail", "已使用 9.86M / 12M tokens（82.2%），建议提前扩容或调整配额。",
                        "time", LocalDateTime.now().minusMinutes(46).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "service", "计量计费", "status", "待处理"),
                of("id", "ALT-03", "level", "info", "title", "知识库 KB-05 增量索引进行中",
                        "detail", "52 篇文档重新切分，已处理 38 篇，预计 6 分钟完成。",
                        "time", LocalDateTime.now().minusHours(1).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "service", "RAG 管线", "status", "进行中"),
                of("id", "ALT-04", "level", "success", "title", "Prompt v13 灰度指标优于基线",
                        "detail", "引用覆盖率 +1.2pp，点踩率 -0.4pp，已满足全量发布门禁。",
                        "time", LocalDateTime.now().minusHours(2).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "service", "Prompt 中心", "status", "已完成")
        );

        // 服务健康：按接入 / 编排 / 能力 / 存储 / 消息分层展示，errorRate 为小数比例
        List<Map<String, Object>> health = list(
                of("name", "agent-api", "type", "接入层", "status", "健康", "instances", 6, "qps", 268, "p95", 42, "errorRate", 0.01),
                of("name", "agent-runtime", "type", "编排层", "status", "健康", "instances", 12, "qps", 214, "p95", 86, "errorRate", 0.02),
                of("name", "model-gateway", "type", "能力层", "status", "降级", "instances", 4, "qps", 198, "p95", 620, "errorRate", 0.31),
                of("name", "rag-retriever", "type", "能力层", "status", "健康", "instances", 8, "qps", 146, "p95", 238, "errorRate", 0.01),
                of("name", "mcp-gateway", "type", "能力层", "status", "健康", "instances", 6, "qps", 92, "p95", 186, "errorRate", 0.03),
                of("name", "mysql-cluster", "type", "存储层", "status", "健康", "instances", 3, "qps", 620, "p95", 12, "errorRate", 0.0),
                of("name", "redis-cluster", "type", "存储层", "status", "健康", "instances", 6, "qps", 1240, "p95", 3, "errorRate", 0.0),
                of("name", "rocketmq", "type", "消息层", "status", "健康", "instances", 3, "qps", 86, "p95", 18, "errorRate", 0.0)
        );

        // 操作流水：取最近 8 条审计记录
        List<Map<String, Object>> activity = audit.listAll(tenantId).stream().limit(8).map(a -> of(
                "id", a.id(), "actor", a.actor(), "action", a.action(), "resource", a.resource(),
                "detail", a.detail(), "result", a.result(), "time", a.createdAt())).toList();

        // 最近会话：取最近 5 条，用于“继续对话”入口
        List<Map<String, Object>> recentConversations = conversations.listConversations(tenantId, userId)
                .stream().limit(5).map(c -> of("id", c.id(), "title", c.title(),
                        "agentName", c.agentName(), "messageCount", c.messageCount(),
                        "updatedAt", c.updatedAt())).toList();

        // 热门 Agent：取目录前 4 个，展示今日会话、满意度与平均时延
        List<Map<String, Object>> topAgents = catalog.agents.stream().limit(4).map(a -> of(
                "id", a.get("id"), "name", a.get("name"), "scene", a.get("scene"),
                "sessions", a.get("todaySessions"), "satisfaction", a.get("satisfaction"),
                "latency", a.get("avgLatencyMs"), "status", a.get("status"))).toList();

        return of("kpis", kpis, "trend", trend, "hourly", hourly, "models", models,
                "tenants", tenants, "alerts", alerts, "health", health, "activity", activity,
                "recentConversations", recentConversations, "topAgents", topAgents,
                "topTools", tools.allTools(null, null, null).stream()
                        .sorted((a, b) -> Long.compare(((Number) b.get("invocations24h")).longValue(),
                                ((Number) a.get("invocations24h")).longValue()))
                        .limit(5).map(t -> of("name", t.get("displayName"), "tool", t.get("name"),
                                "invocations", t.get("invocations24h"), "successRate", t.get("successRate"),
                                "latency", t.get("avgLatencyMs"))).toList(),
                "cache", gateway.cacheStats(),
                "events", events.recent(8),
                "generatedAt", LocalDateTime.now().format(TS));
    }
}
