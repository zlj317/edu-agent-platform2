package com.eduagent.module.govern.manager;

import com.eduagent.framework.monitor.ComponentHealthRegistry;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.govern.enums.AlertLevelEnum;
import com.eduagent.module.govern.service.EventService;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 告警管理器：按真实健康状态与运行时指标实时计算告警。
 *
 * <p>告警规则：</p>
 * <ul>
 *   <li>MySQL / Redis / Nacos / SkyWalking / MinIO 探活失败 → critical；</li>
 *   <li>业务组件健康注册表为 DOWN → critical，DEGRADED → warning；</li>
 *   <li>组件错误率 &gt; 5% → warning，&gt; 20% → critical（仅统计有调用的组件）；</li>
 *   <li>组件 P95 超过阈值 → warning（模型网关 3000ms、运行时 2000ms、检索/工具 1000ms）；</li>
 *   <li>错误预算燃烧速率 ≥ 2x → warning。</li>
 * </ul>
 * <p>新触发的告警会写入 event_log，恢复后从已触发集合移除，允许再次触发。</p>
 */
@Component
public class AlertManager {

    /** 时间格式（HH:mm）。 */
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metricsRegistry;

    /** 组件健康注册表。 */
    private final ComponentHealthRegistry healthRegistry;

    /** 基础设施探活管理器。 */
    private final InfraHealthManager infraHealthManager;

    /** SLO 管理器。 */
    private final SloManager sloManager;

    /** 事件服务。 */
    private final EventService eventService;

    /** 已触发告警 ID，用于事件去重。 */
    private final Set<String> fired = ConcurrentHashMap.newKeySet();

    /** 组件中文名。 */
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("http.server", "agent-api"),
            Map.entry("agent-runtime", "agent-runtime"),
            Map.entry("planner", "Planner 规划器"),
            Map.entry("model-gateway", "模型网关"),
            Map.entry("rag", "RAG 检索"),
            Map.entry("rag/knowledge", "知识库检索"),
            Map.entry("mcp", "MCP 工具网关"),
            Map.entry("guardrail", "安全护栏"),
            Map.entry("mysql", "MySQL"),
            Map.entry("redis", "Redis"),
            Map.entry("nacos", "Nacos"),
            Map.entry("skywalking", "SkyWalking"),
            Map.entry("minio", "MinIO"));

    /** 组件 P95 告警阈值（毫秒），未配置的组件不告警。 */
    private static final Map<String, Long> P95_THRESHOLDS = Map.of(
            "http.server", 1000L,
            "agent-runtime", 2000L,
            "model-gateway", 3000L,
            "rag", 1200L,
            "rag/knowledge", 1000L,
            "mcp", 1200L,
            "guardrail", 500L);

    /**
     * 构造函数。
     *
     * @param metricsRegistry    运行时指标注册表
     * @param healthRegistry     组件健康注册表
     * @param infraHealthManager 基础设施探活管理器
     * @param sloManager         SLO 管理器
     * @param eventService       事件服务
     */
    public AlertManager(RuntimeMetricsRegistry metricsRegistry, ComponentHealthRegistry healthRegistry,
                        InfraHealthManager infraHealthManager, SloManager sloManager, EventService eventService) {
        this.metricsRegistry = metricsRegistry;
        this.healthRegistry = healthRegistry;
        this.infraHealthManager = infraHealthManager;
        this.sloManager = sloManager;
        this.eventService = eventService;
    }

    /**
     * 实时计算当前告警列表。
     *
     * @return 告警列表（按级别排序）
     */
    public List<Map<String, Object>> alerts() {
        List<Map<String, Object>> alerts = new ArrayList<>();
        String time = LocalDateTime.now().format(HH_MM);

        // 1. 基础设施不可用
        infraHealthManager.probes().forEach((component, probe) -> {
            if (!probe.up()) {
                add(alerts, "ALT-INFRA-" + component, AlertLevelEnum.CRITICAL,
                        NAMES.getOrDefault(component, component) + " 不可用", component,
                        "探活失败：" + probe.message(), time, runbook(component));
            }
        });

        // 2. 业务组件健康状态
        healthRegistry.snapshot().forEach((component, snapshot) -> {
            if (component.equals(InfraHealthManager.NACOS)
                    || component.equals(InfraHealthManager.SKYWALKING)
                    || component.equals(InfraHealthManager.MYSQL)
                    || component.equals(InfraHealthManager.REDIS)
                    || component.equals(InfraHealthManager.MINIO)) {
                return;
            }
            if (snapshot.status() == ComponentHealthRegistry.HealthStatus.DOWN) {
                add(alerts, "ALT-HEALTH-" + component, AlertLevelEnum.CRITICAL,
                        NAMES.getOrDefault(component, component) + " 健康状态 DOWN", component,
                        "健康注册表上报 DOWN：" + (snapshot.message() == null ? "无详情" : snapshot.message()),
                        time, runbook(component));
            } else if (snapshot.status() == ComponentHealthRegistry.HealthStatus.DEGRADED) {
                add(alerts, "ALT-HEALTH-" + component, AlertLevelEnum.WARNING,
                        NAMES.getOrDefault(component, component) + " 处于降级状态", component,
                        "健康注册表上报 DEGRADED：" + (snapshot.message() == null ? "无详情" : snapshot.message()),
                        time, runbook(component));
            }
        });

        // 3. 错误率与 P95 阈值（只统计真实产生过调用的组件）
        metricsRegistry.snapshotAll().forEach((component, snapshot) -> {
            if (snapshot.calls() <= 0) {
                return;
            }
            String name = NAMES.getOrDefault(component, component);
            if (snapshot.errorRate() > 20) {
                add(alerts, "ALT-ERR-" + component, AlertLevelEnum.CRITICAL,
                        name + " 错误率过高", component,
                        "近 5 分钟调用 " + snapshot.calls() + " 次，错误 " + snapshot.errors()
                                + " 次，错误率 " + snapshot.errorRate() + "%", time, runbook(component));
            } else if (snapshot.errorRate() > 5) {
                add(alerts, "ALT-ERR-" + component, AlertLevelEnum.WARNING,
                        name + " 错误率升高", component,
                        "近 5 分钟调用 " + snapshot.calls() + " 次，错误 " + snapshot.errors()
                                + " 次，错误率 " + snapshot.errorRate() + "%", time, runbook(component));
            }
            Long threshold = P95_THRESHOLDS.get(component);
            if (threshold != null && snapshot.p95Millis() > threshold) {
                add(alerts, "ALT-P95-" + component, AlertLevelEnum.WARNING,
                        name + " P95 超过目标", component,
                        "近 5 分钟 P95 " + snapshot.p95Millis() + "ms，阈值 " + threshold + "ms",
                        time, runbook(component));
            }
        });

        // 4. SLO 燃烧速率
        Map<String, Object> slo = sloManager.slo();
        double burnRate = ((Number) slo.get("burnRate")).doubleValue();
        if (burnRate >= 2) {
            add(alerts, "ALT-SLO-burn", AlertLevelEnum.WARNING, "错误预算燃烧过快", "agent-api",
                    "当前燃烧速率 " + burnRate + "x，可用性 " + slo.get("availability")
                            + "%，错误预算剩余 " + slo.get("errorBudget") + "%", time, "RB-SLO-001");
        }

        // 按级别排序：critical > warning > info
        alerts.sort(Comparator.comparingInt(a -> levelOrder((String) a.get("level"))));
        publishNewAlerts(alerts);
        return alerts;
    }

    /**
     * 对新增告警写入事件；已恢复的告警从已触发集合移除。
     *
     * @param alerts 当前告警
     */
    private void publishNewAlerts(List<Map<String, Object>> alerts) {
        Set<String> current = ConcurrentHashMap.newKeySet();
        for (Map<String, Object> alert : alerts) {
            String id = (String) alert.get("id");
            current.add(id);
            if (fired.add(id)) {
                eventService.publish(null, "govern.alert.triggered", "ALERT_TRIGGERED", alert);
            }
        }
        fired.retainAll(current);
    }

    /**
     * 添加一条告警。
     *
     * @param alerts    告警列表
     * @param id        告警 ID
     * @param level     级别
     * @param title     标题
     * @param component 组件
     * @param detail    详情
     * @param time      时间
     * @param runbook   Runbook 编号
     */
    private void add(List<Map<String, Object>> alerts, String id, AlertLevelEnum level, String title,
                     String component, String detail, String time, String runbook) {
        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", id);
        alert.put("level", level.getValue());
        alert.put("title", title);
        alert.put("component", component);
        alert.put("detail", detail);
        alert.put("time", time);
        alert.put("status", "待处理");
        alert.put("runbook", runbook);
        alerts.add(alert);
    }

    /**
     * 级别排序权重。
     *
     * @param level 级别
     * @return 权重
     */
    private int levelOrder(String level) {
        return switch (level == null ? "" : level) {
            case "critical" -> 0;
            case "warning" -> 1;
            default -> 2;
        };
    }

    /**
     * 按组件返回 Runbook 编号。
     *
     * @param component 组件
     * @return Runbook 编号
     */
    private String runbook(String component) {
        if (component == null) {
            return "RB-OPS-001";
        }
        if (component.startsWith("model")) {
            return "RB-MODEL-003";
        }
        if (component.startsWith("redis") || component.startsWith("mysql") || component.startsWith("minio")) {
            return "RB-INFRA-002";
        }
        if (component.startsWith("nacos") || component.startsWith("skywalking")) {
            return "RB-OBS-004";
        }
        if (component.startsWith("guardrail")) {
            return "RB-SEC-001";
        }
        return "RB-OPS-001";
    }
}
