package com.eduagent.module.govern.service.impl;

import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.MessageCitationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.manager.AlertManager;
import com.eduagent.module.govern.manager.ConversationQueryManager;
import com.eduagent.module.govern.manager.InfraHealthManager;
import com.eduagent.module.govern.manager.MessageQueryManager;
import com.eduagent.module.govern.manager.MetricsQueryManager;
import com.eduagent.module.govern.manager.TenantManager;
import com.eduagent.module.govern.manager.TopologyManager;
import com.eduagent.module.govern.manager.TraceStepQueryManager;
import com.eduagent.module.govern.manager.UsageRecordManager;
import com.eduagent.module.govern.service.AuditService;
import com.eduagent.module.govern.service.DashboardService;
import com.eduagent.module.govern.service.EventService;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 运营看板服务实现：全部 KPI / 趋势 / 分布 / 告警均来自数据库与实时运行时指标。
 *
 * <p>数据口径：</p>
 * <ul>
 *   <li>问答量：当日 role=user 的消息条数；</li>
 *   <li>首字时延 P95：当日助手消息的 latency_ms P95；</li>
 *   <li>引用覆盖率：有 message_citation 的助手消息数 / 助手消息总数；</li>
 *   <li>成本：usage_record 的 cost_micros 汇总；</li>
 *   <li>成功率：trace_step 中 success 步骤占比；无轨迹时为 0；</li>
 *   <li>在线 Agent：当日会话去重后的 Agent 数；</li>
 *   <li>缓存命中：Redis keyspace_hits / (hits + misses)，不可用时为 0。</li>
 * </ul>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    /** 日趋势格式。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    /** 完整时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 小时标签格式。 */
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:00");
    /** 小时键格式（用于匹配 created_at）。 */
    private static final DateTimeFormatter HOUR_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH");

    /** 会话查询管理器。 */
    private final ConversationQueryManager conversationQueryManager;
    /** 消息查询管理器。 */
    private final MessageQueryManager messageQueryManager;
    /** 用量记录管理器。 */
    private final UsageRecordManager usageRecordManager;
    /** 轨迹步骤查询管理器。 */
    private final TraceStepQueryManager traceStepQueryManager;
    /** 租户管理器。 */
    private final TenantManager tenantManager;
    /** 审计服务。 */
    private final AuditService auditService;
    /** 告警管理器。 */
    private final AlertManager alertManager;
    /** 拓扑管理器。 */
    private final TopologyManager topologyManager;
    /** 基础设施探活管理器。 */
    private final InfraHealthManager infraHealthManager;
    /** 指标查询管理器。 */
    private final MetricsQueryManager metricsQueryManager;
    /** 事件服务。 */
    private final EventService eventService;

    /**
     * 构造函数。
     *
     * @param conversationQueryManager 会话查询管理器
     * @param messageQueryManager      消息查询管理器
     * @param usageRecordManager       用量记录管理器
     * @param traceStepQueryManager    轨迹步骤查询管理器
     * @param tenantManager            租户管理器
     * @param auditService             审计服务
     * @param alertManager             告警管理器
     * @param topologyManager          拓扑管理器
     * @param infraHealthManager       基础设施探活管理器
     * @param metricsQueryManager      指标查询管理器
     * @param eventService             事件服务
     */
    public DashboardServiceImpl(ConversationQueryManager conversationQueryManager,
                                MessageQueryManager messageQueryManager,
                                UsageRecordManager usageRecordManager,
                                TraceStepQueryManager traceStepQueryManager,
                                TenantManager tenantManager,
                                AuditService auditService, AlertManager alertManager,
                                TopologyManager topologyManager, InfraHealthManager infraHealthManager,
                                MetricsQueryManager metricsQueryManager, EventService eventService) {
        this.conversationQueryManager = conversationQueryManager;
        this.messageQueryManager = messageQueryManager;
        this.usageRecordManager = usageRecordManager;
        this.traceStepQueryManager = traceStepQueryManager;
        this.tenantManager = tenantManager;
        this.auditService = auditService;
        this.alertManager = alertManager;
        this.topologyManager = topologyManager;
        this.infraHealthManager = infraHealthManager;
        this.metricsQueryManager = metricsQueryManager;
        this.eventService = eventService;
    }

    /**
     * 生成运营总览。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param days     趋势窗口
     * @return 总览视图
     */
    @Override
    public Map<String, Object> overview(String tenantId, String userId, int days) {
        int span = Math.max(7, Math.min(days, 30));
        String today = LocalDate.now().toString();
        String fromDate = LocalDate.now().minusDays(span - 1L).toString();
        String yesterday = LocalDate.now().minusDays(1).toString();

        List<ConversationDO> conversations = conversationQueryManager.listRecentByTenant(tenantId, fromDate);
        Map<String, ConversationDO> conversationMap = conversations.stream()
                .collect(Collectors.toMap(ConversationDO::getId, c -> c, (a, b) -> a));
        Set<String> conversationIds = conversationMap.keySet();

        List<MessageDO> messages = conversationIds.isEmpty() ? List.of()
                : messageQueryManager.listByConversationIds(conversationIds, fromDate);
        List<UsageRecordDO> usage = usageRecordManager.listSince(tenantId, fromDate);
        List<TraceStepDO> traces = tenantId == null || tenantId.isBlank()
                ? traceStepQueryManager.listSince(fromDate)
                : (conversationIds.isEmpty() ? List.of()
                : traceStepQueryManager.listByConversationIds(conversationIds, fromDate));

        List<MessageDO> todayMessages = messages.stream()
                .filter(m -> m.getCreatedAt() != null && m.getCreatedAt().startsWith(today)).toList();
        List<UsageRecordDO> todayUsage = usage.stream()
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().startsWith(today)).toList();
        List<TraceStepDO> todayTraces = traces.stream()
                .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().startsWith(today)).toList();

        // 按日聚合：问答量、P95、成本、Token、成功率、检索成功率
        Map<String, DayAgg> dayAgg = new LinkedHashMap<>();
        for (int i = span - 1; i >= 0; i--) {
            dayAgg.put(LocalDate.now().minusDays(i).toString(), new DayAgg());
        }
        for (MessageDO message : messages) {
            String day = dayOf(message.getCreatedAt());
            DayAgg agg = dayAgg.get(day);
            if (agg == null) {
                continue;
            }
            if ("user".equals(message.getRole())) {
                agg.questions++;
            } else if (message.getLatencyMs() != null) {
                agg.latencies.add(message.getLatencyMs());
            }
        }
        for (UsageRecordDO record : usage) {
            DayAgg agg = dayAgg.get(dayOf(record.getCreatedAt()));
            if (agg == null) {
                continue;
            }
            agg.tokens += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg.costMicros += nz(record.getCostMicros());
        }
        for (ConversationDO conversation : conversations) {
            DayAgg agg = dayAgg.get(dayOf(conversation.getCreatedAt()));
            if (agg != null && conversation.getAgentId() != null) {
                agg.agents.add(conversation.getAgentId());
            }
        }
        for (TraceStepDO trace : traces) {
            DayAgg agg = dayAgg.get(dayOf(trace.getCreatedAt()));
            if (agg == null) {
                continue;
            }
            agg.traceTotal++;
            if ("success".equals(trace.getStatus())) {
                agg.traceSuccess++;
            }
            if ("RETRIEVAL".equals(trace.getType())) {
                agg.retrievalTotal++;
                if ("success".equals(trace.getStatus())) {
                    agg.retrievalSuccess++;
                }
            }
        }

        List<Map<String, Object>> trend = new ArrayList<>();
        List<Double> questionsSpark = new ArrayList<>();
        List<Double> ttftSpark = new ArrayList<>();
        List<Double> costSpark = new ArrayList<>();
        double cacheHitRate = number(infraHealthManager.redisStats().get("hitRate"));
        for (Map.Entry<String, DayAgg> entry : dayAgg.entrySet()) {
            LocalDate date = LocalDate.parse(entry.getKey());
            DayAgg agg = entry.getValue();
            long ttft = p95(agg.latencies);
            double cost = GovernConvert.microToYuan(agg.costMicros);
            double successRate = agg.traceTotal == 0 ? 0.0 : round2(agg.traceSuccess * 100.0 / agg.traceTotal);
            double retrievalRate = agg.retrievalTotal == 0 ? 0.0
                    : round2(agg.retrievalSuccess * 100.0 / agg.retrievalTotal);
            questionsSpark.add((double) agg.questions);
            ttftSpark.add((double) ttft);
            costSpark.add(cost);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", date.format(DAY));
            row.put("questions", agg.questions);
            row.put("qps", round1(agg.questions / 3600.0 * 8));
            row.put("ttft", ttft);
            row.put("cost", cost);
            row.put("tokens", agg.tokens);
            row.put("successRate", successRate);
            row.put("retrievalRate", retrievalRate);
            row.put("cacheHit", entry.getKey().equals(today) ? cacheHitRate : 0.0);
            trend.add(row);
        }

        DayAgg todayAgg = dayAgg.getOrDefault(today, new DayAgg());
        DayAgg yesterdayAgg = dayAgg.getOrDefault(yesterday, new DayAgg());
        long todayTtft = p95(todayAgg.latencies);
        long yesterdayTtft = p95(yesterdayAgg.latencies);
        double todaySuccess = successRate(todayAgg);
        double yesterdaySuccess = successRate(yesterdayAgg);
        double todayCost = GovernConvert.microToYuan(todayAgg.costMicros);
        double yesterdayCost = GovernConvert.microToYuan(yesterdayAgg.costMicros);
        int todayAgents = todayAgg.agents.size();

        double citationCoverage = citationCoverage(todayMessages);
        List<MessageDO> yesterdayMessages = messages.stream()
                .filter(m -> m.getCreatedAt() != null && m.getCreatedAt().startsWith(yesterday)).toList();
        double yesterdayCitationCoverage = citationCoverage(yesterdayMessages);

        List<Map<String, Object>> hourly = hourly(messages);
        List<Map<String, Object>> models = models(todayUsage);
        List<Map<String, Object>> tenants = tenants(todayUsage, usage, todayMessages, conversationMap, yesterday);
        List<Map<String, Object>> alerts = dashboardAlerts();
        List<Map<String, Object>> health = health();
        List<Map<String, Object>> activity = activity(tenantId);
        List<Map<String, Object>> recentConversations = recentConversations(conversations, userId);
        List<Map<String, Object>> topAgents = topAgents(conversations, messages, today);
        List<Map<String, Object>> topTools = topTools(todayTraces);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kpis", kpis(todayAgg, todayTtft, yesterdayTtft, citationCoverage, yesterdayCitationCoverage,
                todayCost, yesterdayCost, todaySuccess, yesterdaySuccess, todayAgents,
                questionsSpark, ttftSpark, costSpark, dayAgg.getOrDefault(yesterday, new DayAgg())));
        result.put("trend", trend);
        result.put("hourly", hourly);
        result.put("models", models);
        result.put("tenants", tenants);
        result.put("alerts", alerts);
        result.put("health", health);
        result.put("activity", activity);
        result.put("recentConversations", recentConversations);
        result.put("topAgents", topAgents);
        result.put("topTools", topTools);
        result.put("cache", infraHealthManager.redisStats());
        result.put("events", eventService.recent(8));
        result.put("generatedAt", LocalDateTime.now().format(TS));
        return result;
    }

    /**
     * 构造 KPI 卡片。
     */
    private List<Map<String, Object>> kpis(DayAgg todayAgg, long todayTtft, long yesterdayTtft,
                                           double citationCoverage, double yesterdayCitationCoverage,
                                           double todayCost, double yesterdayCost,
                                           double todaySuccess, double yesterdaySuccess, int todayAgents,
                                           List<Double> questionsSpark, List<Double> ttftSpark,
                                           List<Double> costSpark, DayAgg yesterdayAgg) {
        int yesterdayAgents = yesterdayAgg.agents.size();
        List<Map<String, Object>> kpis = new ArrayList<>();
        kpis.add(kpi("questions", "今日问答量", todayAgg.questions, "次",
                pctChange(todayAgg.questions, yesterdayAgg.questions), "primary", questionsSpark,
                "较昨日 " + signed(todayAgg.questions - yesterdayAgg.questions) + " 次"));
        kpis.add(kpi("ttft", "首字时延 P95", todayTtft, "ms",
                pctChange(todayTtft, yesterdayTtft), "cyan", ttftSpark,
                "目标 ≤1200ms，" + (todayTtft <= 1200 ? "已达标" : "未达标")));
        kpis.add(kpi("citation", "引用覆盖率", citationCoverage, "%",
                round2(citationCoverage - yesterdayCitationCoverage), "violet",
                List.of(citationCoverage), "当天引用覆盖率由真实消息与引用表计算"));
        kpis.add(kpi("cost", "今日成本", todayCost, "元", pctChange(todayCost, yesterdayCost), "amber",
                costSpark, "按 usage_record 实时汇总"));
        kpis.add(kpi("success", "会话成功率", todaySuccess, "%", round2(todaySuccess - yesterdaySuccess),
                "emerald", List.of(todaySuccess), "按 trace_step 成功率计算"));
        kpis.add(kpi("agents", "在线 Agent", todayAgents, "个", todayAgents - yesterdayAgents, "blue",
                List.of((double) todayAgents), "当日有会话的 Agent 数量"));
        return kpis;
    }

    /**
     * 构造单个 KPI。
     */
    private Map<String, Object> kpi(String key, String label, Number value, String unit, double delta,
                                    String tone, List<? extends Number> spark, String hint) {
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("key", key);
        kpi.put("label", label);
        kpi.put("value", value instanceof Double d ? GovernConvert.round1(d) : value);
        kpi.put("unit", unit);
        kpi.put("delta", GovernConvert.round1(delta));
        kpi.put("trend", delta >= 0 ? "up" : "down");
        kpi.put("tone", tone);
        kpi.put("spark", spark.stream().map(Number::doubleValue).toList());
        kpi.put("hint", hint);
        return kpi;
    }

    /**
     * 构造分时曲线（最近 14 个小时）。
     */
    private List<Map<String, Object>> hourly(List<MessageDO> messages) {
        List<Map<String, Object>> rows = new ArrayList<>();
        LocalDateTime currentHour = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.HOURS);
        for (int i = 13; i >= 0; i--) {
            LocalDateTime hour = currentHour.minusHours(i);
            String key = hour.format(HOUR_KEY);
            int questions = 0;
            List<Long> latencies = new ArrayList<>();
            for (MessageDO message : messages) {
                if (message.getCreatedAt() == null || !message.getCreatedAt().startsWith(key)) {
                    continue;
                }
                if ("user".equals(message.getRole())) {
                    questions++;
                } else if (message.getLatencyMs() != null) {
                    latencies.add(message.getLatencyMs());
                }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("hour", hour.format(HOUR));
            row.put("qps", round1(questions / 3600.0));
            row.put("ttft", p95(latencies));
            rows.add(row);
        }
        return rows;
    }

    /**
     * 构造模型调用分布。
     */
    private List<Map<String, Object>> models(List<UsageRecordDO> todayUsage) {
        Map<String, long[]> byModel = new LinkedHashMap<>();
        for (UsageRecordDO record : todayUsage) {
            String model = record.getModel() == null ? "unknown" : record.getModel();
            long[] agg = byModel.computeIfAbsent(model, k -> new long[3]);
            agg[0] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg[1] += nz(record.getCostMicros());
            agg[2]++;
        }
        long totalCalls = byModel.values().stream().mapToLong(v -> v[2]).sum();
        long p95 = metricsQueryManager.snapshot("model-gateway").p95Millis();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : byModel.entrySet()) {
            String model = entry.getKey();
            long[] agg = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("model", model);
            row.put("name", GovernConvert.modelName(model));
            row.put("vendor", GovernConvert.modelVendor(model));
            row.put("calls", agg[2]);
            row.put("tokens", agg[0]);
            row.put("share", totalCalls == 0 ? 0.0 : round1(agg[2] * 100.0 / totalCalls));
            row.put("cost", GovernConvert.microToYuan(agg[1]));
            row.put("status", "启用");
            row.put("latencyP95", p95);
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(((Number) b.get("calls")).longValue(),
                ((Number) a.get("calls")).longValue()));
        return rows;
    }

    /**
     * 构造租户用量排行。
     */
    private List<Map<String, Object>> tenants(List<UsageRecordDO> todayUsage, List<UsageRecordDO> allUsage,
                                              List<MessageDO> todayMessages,
                                              Map<String, ConversationDO> conversationMap, String yesterday) {
        Map<String, long[]> usageByTenant = new LinkedHashMap<>();
        for (UsageRecordDO record : todayUsage) {
            String tenant = record.getTenantId() == null ? "unknown" : record.getTenantId();
            long[] agg = usageByTenant.computeIfAbsent(tenant, k -> new long[3]);
            agg[0] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg[1] += nz(record.getCostMicros());
            agg[2]++;
        }
        // 昨日 Token，用于计算环比
        Map<String, Long> yesterdayTokens = new LinkedHashMap<>();
        for (UsageRecordDO record : allUsage) {
            if (record.getCreatedAt() == null || !record.getCreatedAt().startsWith(yesterday)) {
                continue;
            }
            String tenant = record.getTenantId() == null ? "unknown" : record.getTenantId();
            yesterdayTokens.merge(tenant, nz(record.getPromptTokens()) + nz(record.getCompletionTokens()), Long::sum);
        }
        // 每个租户今日问答量
        Map<String, Integer> questionsByTenant = new LinkedHashMap<>();
        for (MessageDO message : todayMessages) {
            if (!"user".equals(message.getRole())) {
                continue;
            }
            ConversationDO conversation = conversationMap.get(message.getConversationId());
            if (conversation == null || conversation.getTenantId() == null) {
                continue;
            }
            questionsByTenant.merge(conversation.getTenantId(), 1, Integer::sum);
        }
        Map<String, TenantDO> tenantMap = tenantManager.listAll().stream()
                .collect(Collectors.toMap(TenantDO::getId, t -> t, (a, b) -> a));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : usageByTenant.entrySet()) {
            TenantDO tenant = tenantMap.get(entry.getKey());
            long[] agg = entry.getValue();
            long yesterdayToken = yesterdayTokens.getOrDefault(entry.getKey(), 0L);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("tenantId", entry.getKey());
            row.put("tenant", tenant == null ? entry.getKey() : tenant.getShortName());
            row.put("questions", questionsByTenant.getOrDefault(entry.getKey(), 0));
            row.put("tokens", agg[0]);
            row.put("cost", GovernConvert.microToYuan(agg[1]));
            row.put("quota", tenant == null ? 0L : tenant.getTokenQuota());
            row.put("plan", tenant == null ? "-" : tenant.getPlan());
            row.put("delta", pctChange(agg[0], yesterdayToken));
            row.put("status", tenant == null ? "-" : tenant.getStatus());
            rows.add(row);
        }
        rows.sort((a, b) -> Integer.compare(((Number) b.get("questions")).intValue(),
                ((Number) a.get("questions")).intValue()));
        return rows;
    }

    /**
     * 构造看板告警（字段与旧版一致：service 而非 component）。
     */
    private List<Map<String, Object>> dashboardAlerts() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> alert : alertManager.alerts()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", alert.get("id"));
            row.put("level", alert.get("level"));
            row.put("title", alert.get("title"));
            row.put("detail", alert.get("detail"));
            row.put("time", alert.get("time"));
            row.put("service", alert.get("component"));
            row.put("status", alert.get("status"));
            rows.add(row);
            if (rows.size() >= 4) {
                break;
            }
        }
        return rows;
    }

    /**
     * 构造服务健康列表（来自真实拓扑节点）。
     */
    private List<Map<String, Object>> health() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> node : (List<Map<String, Object>>) topologyManager.topology().get("nodes")) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", node.get("name"));
            row.put("type", node.get("type"));
            row.put("status", node.get("status"));
            row.put("instances", node.get("instances"));
            row.put("qps", node.get("qps"));
            row.put("p95", node.get("p95"));
            row.put("errorRate", round2(number(node.get("errorRate")) * 100.0));
            rows.add(row);
        }
        return rows;
    }

    /**
     * 构造最近审计动态。
     */
    private List<Map<String, Object>> activity(String tenantId) {
        return auditService.recent(tenantId, 8).stream().map(a -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", a.get("id"));
            row.put("actor", a.get("actor"));
            row.put("action", a.get("action"));
            row.put("resource", a.get("resource"));
            row.put("detail", a.get("detail"));
            row.put("result", a.get("result"));
            row.put("time", a.get("createdAt"));
            return row;
        }).toList();
    }

    /**
     * 构造最近会话。
     */
    private List<Map<String, Object>> recentConversations(List<ConversationDO> conversations, String userId) {
        return conversations.stream()
                .filter(c -> userId == null || userId.isBlank() || userId.equals(c.getUserId()))
                .sorted(Comparator.comparing(ConversationDO::getUpdatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .map(c -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", c.getId());
                    row.put("title", c.getTitle());
                    row.put("agentName", c.getAgentName());
                    row.put("messageCount", c.getMessageCount());
                    row.put("updatedAt", c.getUpdatedAt());
                    return row;
                }).toList();
    }

    /**
     * 构造活跃 Agent 排行。
     */
    private List<Map<String, Object>> topAgents(List<ConversationDO> conversations, List<MessageDO> messages,
                                                String today) {
        Map<String, List<ConversationDO>> byAgent = conversations.stream()
                .filter(c -> c.getCreatedAt() != null && c.getCreatedAt().startsWith(today))
                .filter(c -> c.getAgentId() != null)
                .collect(Collectors.groupingBy(ConversationDO::getAgentId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<ConversationDO>> entry : byAgent.entrySet()) {
            List<ConversationDO> list = entry.getValue();
            Set<String> ids = list.stream().map(ConversationDO::getId).collect(Collectors.toSet());
            List<MessageDO> agentMessages = messages.stream()
                    .filter(m -> ids.contains(m.getConversationId())).toList();
            long up = agentMessages.stream().filter(m -> "up".equals(m.getFeedback())).count();
            long down = agentMessages.stream().filter(m -> "down".equals(m.getFeedback())).count();
            double satisfaction = up + down == 0 ? 0.0 : round1(up * 100.0 / (up + down));
            long totalLatency = agentMessages.stream().filter(m -> m.getLatencyMs() != null)
                    .mapToLong(MessageDO::getLatencyMs).sum();
            long latencyCount = agentMessages.stream().filter(m -> m.getLatencyMs() != null).count();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", entry.getKey());
            row.put("name", list.get(0).getAgentName() == null ? entry.getKey() : list.get(0).getAgentName());
            row.put("scene", "教学场景");
            row.put("sessions", list.size());
            row.put("satisfaction", satisfaction);
            row.put("latency", latencyCount == 0 ? 0 : Math.round(totalLatency * 1.0 / latencyCount));
            row.put("status", list.stream().anyMatch(c -> "ACTIVE".equals(c.getState())) ? "在线" : "离线");
            rows.add(row);
        }
        rows.sort((a, b) -> Integer.compare(((Number) b.get("sessions")).intValue(),
                ((Number) a.get("sessions")).intValue()));
        return rows.stream().limit(4).toList();
    }

    /**
     * 构造热门工具排行（来自 trace_step 的 TOOL 步骤）。
     */
    private List<Map<String, Object>> topTools(List<TraceStepDO> todayTraces) {
        Map<String, List<TraceStepDO>> byName = todayTraces.stream()
                .filter(t -> "TOOL".equals(t.getType()) && t.getName() != null)
                .collect(Collectors.groupingBy(TraceStepDO::getName, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<TraceStepDO>> entry : byName.entrySet()) {
            List<TraceStepDO> list = entry.getValue();
            long success = list.stream().filter(t -> "success".equals(t.getStatus())).count();
            long totalLatency = list.stream().mapToLong(t -> t.getDurationMs() == null ? 0 : t.getDurationMs()).sum();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", entry.getKey());
            row.put("tool", entry.getKey());
            row.put("invocations", list.size());
            row.put("successRate", list.isEmpty() ? 0.0 : round1(success * 100.0 / list.size()));
            row.put("latency", Math.round(totalLatency * 1.0 / Math.max(1, list.size())));
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(((Number) b.get("invocations")).longValue(),
                ((Number) a.get("invocations")).longValue()));
        return rows.stream().limit(5).toList();
    }

    /**
     * 计算引用覆盖率（百分比）。
     */
    private double citationCoverage(List<MessageDO> todayMessages) {
        List<String> assistantIds = todayMessages.stream()
                .filter(m -> "assistant".equals(m.getRole())).map(MessageDO::getId).toList();
        if (assistantIds.isEmpty()) {
            return 0.0;
        }
        List<MessageCitationDO> citations = messageQueryManager.listCitationsByMessageIds(assistantIds);
        long cited = citations.stream().map(MessageCitationDO::getMessageId).distinct().count();
        return round2(cited * 100.0 / assistantIds.size());
    }

    /**
     * 计算成功率（百分比）。
     */
    private double successRate(DayAgg agg) {
        return agg.traceTotal == 0 ? 0.0 : round2(agg.traceSuccess * 100.0 / agg.traceTotal);
    }

    /**
     * 计算 P95（毫秒）。
     */
    private long p95(List<Long> values) {
        if (values.isEmpty()) {
            return 0L;
        }
        List<Long> sorted = new ArrayList<>(values);
        sorted.sort(Comparator.naturalOrder());
        int index = (int) Math.ceil(sorted.size() * 0.95) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    /**
     * 计算环比百分比。
     */
    private double pctChange(double current, double previous) {
        if (previous == 0) {
            return current == 0 ? 0.0 : 100.0;
        }
        return round1((current - previous) * 100.0 / previous);
    }

    /**
     * 带符号整数。
     */
    private String signed(long value) {
        return (value >= 0 ? "+" : "") + value;
    }

    /**
     * 取日期部分。
     */
    private String dayOf(String createdAt) {
        return createdAt == null || createdAt.length() < 10 ? "" : createdAt.substring(0, 10);
    }

    /**
     * 空值归零。
     */
    private long nz(Long value) {
        return value == null ? 0L : value;
    }

    /**
     * 数字转 double。
     */
    private double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }

    /**
     * 保留一位小数。
     */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * 保留两位小数。
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * 单日聚合容器。
     */
    private static final class DayAgg {
        /** 用户消息数。 */
        private int questions;
        /** 助手消息耗时。 */
        private final List<Long> latencies = new ArrayList<>();
        /** Token 总数。 */
        private long tokens;
        /** 成本（微元）。 */
        private long costMicros;
        /** 轨迹步骤总数。 */
        private long traceTotal;
        /** 成功步骤数。 */
        private long traceSuccess;
        /** 检索步骤总数。 */
        private long retrievalTotal;
        /** 检索成功数。 */
        private long retrievalSuccess;
        /** 当日活跃 Agent 集合。 */
        private final Set<String> agents = new java.util.LinkedHashSet<>();
    }
}
