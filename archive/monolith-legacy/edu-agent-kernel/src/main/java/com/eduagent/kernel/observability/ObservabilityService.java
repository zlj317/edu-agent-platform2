package com.eduagent.kernel.observability;

import com.eduagent.kernel.event.LocalEventPublisher;
import com.eduagent.spi.model.TraceRecord;
import com.eduagent.spi.port.TracePort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 全链路可观测：服务拓扑、轨迹查询、告警与指标（FR-49）。
 * <p>
 * 在平台中的位置：读侧可观测服务，轨迹来自 SPI 的 {@link TracePort}（Chat 运行时写入），
 * 事件来自 {@link LocalEventPublisher}。拓扑与告警为演示数据。
 * 关键规则：轨迹按 traceId 聚合成一次请求，任一步骤 failed / blocked 即标记 ERROR；
 * 指标窗口固定 5 分钟，SLO 采用可用性与 TTFT P95 双阈值。
 */
@Service
public class ObservabilityService {

    private final TracePort tracePort;
    private final LocalEventPublisher events;

    /**
     * 构造可观测服务。
     *
     * @param tracePort 轨迹端口
     * @param events    本地事件流
     */
    public ObservabilityService(TracePort tracePort, LocalEventPublisher events) {
        this.tracePort = tracePort;
        this.events = events;
    }

    /**
     * 服务拓扑：节点带层级、QPS、P95 与实例数，边带调用量、延迟与错误率。
     *
     * @return 含 nodes / edges 与汇总指标的拓扑视图
     */
    public Map<String, Object> topology() {
        // 节点：从入口 → 接入层 → 编排层 → 能力层 → 存储/消息/可观测
        List<Map<String, Object>> nodes = list(
                of("id", "client", "name", "学员端 / 控制台", "type", "入口", "status", "健康", "qps", 268, "p95", 12, "instances", 1, "x", 4, "y", 50),
                of("id", "gateway", "name", "Nginx 网关", "type", "接入层", "status", "健康", "qps", 268, "p95", 8, "instances", 3, "x", 18, "y", 50),
                of("id", "api", "name", "agent-api", "type", "接入层", "status", "健康", "qps", 268, "p95", 42, "instances", 6, "x", 32, "y", 50),
                of("id", "runtime", "name", "agent-runtime", "type", "编排层", "status", "健康", "qps", 214, "p95", 86, "instances", 12, "x", 46, "y", 28),
                of("id", "kernel", "name", "Agent Kernel", "type", "能力层", "status", "健康", "qps", 214, "p95", 64, "instances", 12, "x", 46, "y", 72),
                of("id", "model", "name", "模型网关", "type", "能力层", "status", "降级", "qps", 198, "p95", 620, "instances", 4, "x", 60, "y", 18),
                of("id", "rag", "name", "RAG 检索", "type", "能力层", "status", "健康", "qps", 146, "p95", 238, "instances", 8, "x", 60, "y", 50),
                of("id", "mcp", "name", "MCP 工具网关", "type", "能力层", "status", "健康", "qps", 92, "p95", 186, "instances", 6, "x", 60, "y", 82),
                of("id", "mysql", "name", "MySQL 9.7 集群", "type", "存储层", "status", "健康", "qps", 620, "p95", 12, "instances", 3, "x", 74, "y", 14),
                of("id", "redis", "name", "Redis 8.6 Cluster", "type", "存储层", "status", "健康", "qps", 1240, "p95", 3, "instances", 6, "x", 74, "y", 38),
                of("id", "mq", "name", "RocketMQ 5.5", "type", "消息层", "status", "健康", "qps", 86, "p95", 18, "instances", 3, "x", 74, "y", 62),
                of("id", "oss", "name", "MinIO 对象存储", "type", "存储层", "status", "健康", "qps", 42, "p95", 36, "instances", 4, "x", 74, "y", 86),
                of("id", "sw", "name", "SkyWalking 11.1", "type", "可观测", "status", "健康", "qps", 32, "p95", 28, "instances", 2, "x", 91, "y", 50)
        );
        // 边：source → target，latency 单位毫秒，errorRate 为小数比例
        List<Map<String, Object>> edges = list(
                of("source", "client", "target", "gateway", "calls", 268, "latency", 8, "errorRate", 0.0),
                of("source", "gateway", "target", "api", "calls", 268, "latency", 14, "errorRate", 0.01),
                of("source", "api", "target", "runtime", "calls", 214, "latency", 42, "errorRate", 0.02),
                of("source", "api", "target", "kernel", "calls", 54, "latency", 36, "errorRate", 0.01),
                of("source", "runtime", "target", "model", "calls", 198, "latency", 620, "errorRate", 0.31),
                of("source", "runtime", "target", "rag", "calls", 146, "latency", 238, "errorRate", 0.01),
                of("source", "runtime", "target", "mcp", "calls", 92, "latency", 186, "errorRate", 0.03),
                of("source", "runtime", "target", "mysql", "calls", 320, "latency", 12, "errorRate", 0.0),
                of("source", "runtime", "target", "redis", "calls", 620, "latency", 3, "errorRate", 0.0),
                of("source", "runtime", "target", "mq", "calls", 86, "latency", 18, "errorRate", 0.0),
                of("source", "rag", "target", "oss", "calls", 42, "latency", 36, "errorRate", 0.0),
                of("source", "model", "target", "sw", "calls", 198, "latency", 2, "errorRate", 0.0),
                of("source", "kernel", "target", "sw", "calls", 214, "latency", 2, "errorRate", 0.0)
        );
        // 汇总：健康 / 降级节点数由节点状态实时统计，整体 QPS / P95 / 错误率为演示值
        return of("nodes", nodes, "edges", edges,
                "summary", of("services", nodes.size(), "healthy", nodes.stream()
                                .filter(n -> "健康".equals(n.get("status"))).count(),
                        "degraded", nodes.stream().filter(n -> "降级".equals(n.get("status"))).count(),
                        "qps", 268, "p95", 42, "errorRate", 0.08,
                        "traceCoverage", 99.7, "updatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))));
    }

    /**
     * 最近轨迹列表：把同一 traceId 的多个步骤聚合成一次请求。
     *
     * @param limit 返回请求数上限，夹在 1~100
     * @return 聚合后的轨迹概览
     */
    public List<Map<String, Object>> recentTraces(int limit) {
        List<TraceRecord> recent = tracePort.recent(Math.max(1, Math.min(limit, 100)));
        List<Map<String, Object>> rows = new ArrayList<>();
        // 按 traceId 分组，保持首次出现顺序
        Map<String, List<TraceRecord>> grouped = new java.util.LinkedHashMap<>();
        for (TraceRecord t : recent) {
            grouped.computeIfAbsent(t.traceId(), k -> new ArrayList<>()).add(t);
        }
        for (Map.Entry<String, List<TraceRecord>> e : grouped.entrySet()) {
            List<TraceRecord> steps = e.getValue();
            // 整条链路耗时 = 各步骤耗时之和
            long total = steps.stream().mapToLong(TraceRecord::durationMs).sum();
            // 任一步骤失败或被拦截，则整条链路标记为 ERROR
            boolean failed = steps.stream().anyMatch(s -> "failed".equals(s.status()) || "blocked".equals(s.status()));
            rows.add(of("traceId", e.getKey(),
                    "conversationId", steps.get(0).conversationId(),
                    "startedAt", steps.get(0).createdAt(), "durationMs", total,
                    "steps", steps.size(),
                    "status", failed ? "ERROR" : "OK",
                    "entry", steps.stream().map(TraceRecord::name).findFirst().orElse("-"),
                    "types", steps.stream().map(TraceRecord::type).distinct().toList()));
        }
        return rows;
    }

    /**
     * 查询单条链路的全部步骤明细。
     *
     * @param traceId 链路 ID
     * @return 该链路的轨迹记录（按步骤顺序由端口决定）
     */
    public List<TraceRecord> traceDetail(String traceId) {
        return tracePort.listByTraceId(traceId);
    }

    /**
     * 当前活跃告警列表（演示数据），含等级、组件、处置状态与 runbook 编号。
     *
     * @return 告警列表
     */
    public List<Map<String, Object>> alerts() {
        return list(
                of("id", "ALT-01", "level", "warning", "title", "模型供应商错误率升高",
                        "component", "model-gateway", "detail", "Azure OpenAI 错误率 2.8%，已熔断，流量切换至私有化 Qwen2.5-72B。",
                        "time", LocalDateTime.now().minusMinutes(12).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "status", "处理中", "runbook", "RB-MODEL-003"),
                of("id", "ALT-02", "level", "warning", "title", "租户配额接近阈值",
                        "component", "billing", "detail", "T-1003 已使用 82.2% 日配额，按趋势将在 3 小时内耗尽。",
                        "time", LocalDateTime.now().minusMinutes(46).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "status", "待处理", "runbook", "RB-QA-002"),
                of("id", "ALT-03", "level", "info", "title", "知识库索引重建中",
                        "component", "rag-retriever", "detail", "KB-05 增量索引 38/52，预计 6 分钟完成，检索质量暂降 4%。",
                        "time", LocalDateTime.now().minusHours(1).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "status", "进行中", "runbook", "RB-RAG-001"),
                of("id", "ALT-04", "level", "success", "title", "灰度指标优于基线",
                        "component", "prompt-center", "detail", "Prompt v13 引用覆盖率 +1.2pp，点踩率 -0.4pp。",
                        "time", LocalDateTime.now().minusHours(2).format(DateTimeFormatter.ofPattern("HH:mm")),
                        "status", "已完成", "runbook", "-")
        );
    }

    /**
     * 时序指标：按 5 分钟一个点生成 QPS、TTFT、P95、错误率、CPU、内存序列，并给出 SLO 状态。
     *
     * @param points 期望点数，夹在 12~48
     * @return 含 series（时序）、window（窗口）与 slo（目标达成）
     */
    public Map<String, Object> metrics(int points) {
        // 固定种子 42，保证同一请求参数的曲线稳定可复现
        Random random = new Random(42);
        int n = Math.max(12, Math.min(points, 48));
        List<Map<String, Object>> series = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        // 从最早的点向现在遍历，每个点间隔 5 分钟
        for (int i = n - 1; i >= 0; i--) {
            series.add(of("time", now.minusMinutes(i * 5L).format(DateTimeFormatter.ofPattern("HH:mm")),
                    "qps", 180 + random.nextInt(90),
                    "ttft", 720 + random.nextInt(480),
                    "p95", 3400 + random.nextInt(1600),
                    "errorRate", Math.round(random.nextDouble() * 40) / 100.0,
                    "cpu", Math.round((42 + random.nextDouble() * 28) * 10) / 10.0,
                    "memory", Math.round((58 + random.nextDouble() * 16) * 10) / 10.0));
        }
        return of("series", series, "window", "5m", "slo", of(
                "availability", 99.97, "target", 99.95, "ttftP95", 1180, "ttftTarget", 1200,
                "errorBudget", 36.4, "burnRate", 1.8));
    }

    /**
     * 最近领域事件（来自本地事件流）。
     *
     * @param limit 返回条数
     * @return 事件列表
     */
    public List<Map<String, Object>> events(int limit) {
        return events.recent(limit);
    }
}
