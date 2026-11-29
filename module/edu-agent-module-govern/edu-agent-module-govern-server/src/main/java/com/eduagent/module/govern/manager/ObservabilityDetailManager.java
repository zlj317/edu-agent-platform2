package com.eduagent.module.govern.manager;

import com.eduagent.framework.skywalking.SkyWalkingClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 可观测性下钻管理器：把 SkyWalking OAP 的真实指标组装成节点详情、服务详情、API 列表与 API 依赖拓扑。
 *
 * <p>数据口径：</p>
 * <ul>
 *   <li>RPM 取 {@code service_cpm / endpoint_cpm} 的最近非零分钟桶；</li>
 *   <li>成功率 / APDEX 取 OAP 的 10000 分制指标，统一换算为 0~100；</li>
 *   <li>分位与分位热力基于最近 100 条真实链路耗时采样计算（OAP 未开启 percentile / heatmap 指标时仍可用）；</li>
 *   <li>慢 SQL 取 {@code getTopNRecords(top_n_database_statement)}，OAP 未采样时不返回任何记录；</li>
 *   <li>任何查询无数据时返回 null 或空集合，由前端明确展示「无数据」，绝不编造。</li>
 * </ul>
 */
@Component
public class ObservabilityDetailManager {

    /** 指标窗口（分钟），OAP 限制不超过 500 分钟，这里取 60 分钟。 */
    private static final int WINDOW_MINUTES = 60;

    /** 链接名分隔展示。 */
    private static final DateTimeFormatter SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 分钟展示格式。 */
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    /** SkyWalking OAP 客户端。 */
    private final SkyWalkingClient client;

    /** 拓扑管理器（复用其 OAP 服务缓存与拓扑视图）。 */
    private final TopologyManager topologyManager;

    /** 落库管理器。 */
    private final ObservabilityPersistenceManager persistence;

    /** 服务详情 10 秒缓存，避免同一页面重复拉取 OAP。 */
    private final Map<String, CacheEntry> overviewCache = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 构造管理器。
     *
     * @param client          OAP 客户端
     * @param topologyManager 拓扑管理器
     * @param persistence     落库管理器
     */
    public ObservabilityDetailManager(SkyWalkingClient client, TopologyManager topologyManager,
                                      ObservabilityPersistenceManager persistence) {
        this.client = client;
        this.topologyManager = topologyManager;
        this.persistence = persistence;
    }

    /**
     * 节点详情：深色拓扑点击节点后的右侧面板数据。
     *
     * @param nodeId 拓扑节点 ID
     * @return 节点基础信息 + RPM / SLA / 延迟 / 上下游
     */
    public Map<String, Object> nodeDetail(String nodeId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> node = topologyManager.nodeById(nodeId);
        if (node == null) {
            result.put("found", false);
            return result;
        }
        result.put("found", true);
        result.putAll(node);
        String oapName = topologyManager.oapServiceName(nodeId);
        String kind = oapName != null ? "service" : ("skywalking-oap".equals(nodeId) ? "oap" : "infra");
        result.put("kind", kind);
        result.put("serviceName", oapName);
        if ("service".equals(kind)) {
            String serviceId = topologyManager.oapServiceId(oapName);
            List<Map<String, Object>> traffic = client.queryServiceMetricSeries(oapName, "service_cpm",
                    WINDOW_MINUTES);
            Double slaRaw = client.queryServiceMetricValue(oapName, "service_sla", WINDOW_MINUTES);
            Double apdexRaw = client.queryServiceMetricValue(oapName, "service_apdex", WINDOW_MINUTES);
            Double avgRaw = client.queryServiceMetricValue(oapName, "service_resp_time", WINDOW_MINUTES);
            List<Long> durations = sampleDurations(serviceId);
            Map<String, Object> percentiles = percentiles(durations);
            result.put("rpm", round(lastNonZero(traffic), 1));
            result.put("sla", round(percentOf10000(slaRaw), 2));
            result.put("apdex", round(percentOf10000(apdexRaw), 2));
            result.put("latency", round(avgRaw, 0));
            result.put("p95", percentiles.get("p95"));
            result.put("p99", percentiles.get("p99"));
            result.put("errorRate", slaRaw == null ? null : round(Math.max(0, 100 - percentOf10000(slaRaw)), 2));
            result.put("instances", client.queryServiceInstances(serviceId, WINDOW_MINUTES).size());
            result.put("hasMetric", slaRaw != null || avgRaw != null || lastNonZero(traffic) > 0);
        } else {
            result.put("rpm", null);
            result.put("sla", null);
            result.put("latency", null);
            result.put("hasMetric", false);
        }
        fillLinks(result, nodeId);
        result.put("updatedAt", LocalDateTime.now().format(SEC));
        return result;
    }

    /**
     * 服务详情：概览指标 + 曲线 + 分位 + 热力 + API 排行 + 实例排行 + 慢查询。
     *
     * @param serviceName 服务名（OAP serviceName）
     * @return 服务详情视图；服务未上报时返回 found=false
     */
    public Map<String, Object> serviceOverview(String serviceName) {
        CacheEntry cached = overviewCache.get(serviceName);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.at < 10_000L) {
            return cached.data;
        }
        Map<String, Object> result = buildOverview(serviceName);
        overviewCache.put(serviceName, new CacheEntry(result, now));
        return result;
    }

    /**
     * 构建服务详情（内部实现）。
     *
     * @param serviceName 服务名
     * @return 服务详情视图
     */
    private Map<String, Object> buildOverview(String serviceName) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serviceName", serviceName);
        String serviceId = topologyManager.oapServiceId(serviceName);
        if (serviceId == null) {
            result.put("found", false);
            result.put("noDataReason", "SkyWalking OAP 未上报该服务");
            return result;
        }
        result.put("found", true);
        result.put("serviceId", serviceId);
        String windowStart = LocalDateTime.now().minusMinutes(WINDOW_MINUTES).format(SEC);
        String windowEnd = LocalDateTime.now().format(SEC);
        result.put("window", WINDOW_MINUTES + "m");
        result.put("windowStart", windowStart);
        result.put("windowEnd", windowEnd);

        // 曲线：流量 / 错误率 / APDEX / 平均耗时（均来自 OAP 指标时间序列）
        List<Map<String, Object>> traffic = client.queryServiceMetricSeries(serviceName, "service_cpm",
                WINDOW_MINUTES);
        List<Map<String, Object>> slaSeries = client.queryServiceMetricSeries(serviceName, "service_sla",
                WINDOW_MINUTES);
        List<Map<String, Object>> apdexSeries = client.queryServiceMetricSeries(serviceName, "service_apdex",
                WINDOW_MINUTES);
        List<Map<String, Object>> respSeries = client.queryServiceMetricSeries(serviceName, "service_resp_time",
                WINDOW_MINUTES);
        List<Map<String, Object>> errorSeries = new ArrayList<>();
        for (Map<String, Object> point : slaSeries) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("time", point.get("time"));
            Double sla = number(point.get("value"));
            item.put("value", sla == null ? null : round(Math.max(0, 100 - sla / 100.0), 2));
            errorSeries.add(item);
        }
        List<Map<String, Object>> apdexPercent = new ArrayList<>();
        for (Map<String, Object> point : apdexSeries) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("time", point.get("time"));
            Double value = number(point.get("value"));
            item.put("value", value == null ? null : round(value / 100.0, 2));
            apdexPercent.add(item);
        }
        Double slaRaw = client.queryServiceMetricValue(serviceName, "service_sla", WINDOW_MINUTES);
        Double apdexRaw = client.queryServiceMetricValue(serviceName, "service_apdex", WINDOW_MINUTES);
        Double avgRaw = client.queryServiceMetricValue(serviceName, "service_resp_time", WINDOW_MINUTES);
        List<Long> durations = sampleDurations(serviceId);
        Map<String, Object> percentiles = percentiles(durations);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("rpm", round(lastNonZero(traffic), 1));
        metrics.put("sla", round(percentOf10000(slaRaw), 2));
        metrics.put("apdex", round(percentOf10000(apdexRaw), 2));
        metrics.put("avgRespTime", round(avgRaw, 0));
        metrics.put("p95", percentiles.get("p95"));
        metrics.put("p99", percentiles.get("p99"));
        metrics.put("errorRate", slaRaw == null ? null : round(Math.max(0, 100 - percentOf10000(slaRaw)), 2));
        metrics.put("sample", percentiles.get("sample"));
        result.put("metrics", metrics);
        result.put("series", Map.of("traffic", traffic, "error", errorSeries,
                "apdex", apdexPercent, "respTime", respSeries));
        result.put("percentiles", percentiles);

        // 分位热力：OAP 原生 heatmap 优先，未开启时用真实链路采样构造
        Map<String, Object> nativeHeatMap = client.queryHeatMap(serviceName, WINDOW_MINUTES);
        Map<String, Object> heatmap = traceHeatMap(serviceId);
        boolean nativeAvailable = nativeHeatMap != null && !nativeHeatMap.isEmpty()
                && hasHeatMapData(nativeHeatMap);
        result.put("heatmap", nativeAvailable ? convertNativeHeatMap(nativeHeatMap) : heatmap);
        result.put("heatmapSource", nativeAvailable ? "OAP heatmap" : "最近 100 条真实链路采样");

        // API 排行：耗时 / 吞吐 / 成功率三张 TopN 合并
        Map<String, Map<String, Object>> apiRows = mergeEndpointRows(serviceId);
        List<Map<String, Object>> apiList = new ArrayList<>(apiRows.values());
        Comparator<Double> respComparator = Comparator.nullsLast(Comparator.reverseOrder());
        apiList.sort(Comparator.comparing((Map<String, Object> row) -> number(row.get("respTime")),
                respComparator));
        result.put("apis", apiList);
        persistence.saveApis(serviceName, apiList, windowStart, windowEnd);

        // 实例排行：负载 / 耗时 / 成功率
        Map<String, Object> instances = new LinkedHashMap<>();
        instances.put("load", withPercent(client.queryInstanceTopN(serviceId, "service_instance_cpm", 10, "DES",
                WINDOW_MINUTES)));
        instances.put("latency", client.queryInstanceTopN(serviceId, "service_instance_resp_time", 10, "DES",
                WINDOW_MINUTES));
        instances.put("success", withPercent(client.queryInstanceTopN(serviceId, "service_instance_sla", 10,
                "DES", WINDOW_MINUTES)));
        result.put("instances", instances);
        result.put("instanceTotal", client.queryServiceInstances(serviceId, WINDOW_MINUTES).size());

        // 慢数据库语句：OAP 未采样时为空列表，前端展示「无数据」
        List<Map<String, Object>> slowQueries = client.querySlowStatements(serviceId, 20, WINDOW_MINUTES);
        result.put("slowQueries", slowQueries);
        persistence.saveSlowQueries(serviceName, slowQueries);

        // MQ 消费速率与延迟（无 MQ 的服务返回 null）
        Double mqConsumed = client.queryServiceMetricValue(serviceName, "service_mq_consumed_cpm", WINDOW_MINUTES);
        Double mqLatency = client.queryServiceMetricValue(serviceName, "service_mq_latency", WINDOW_MINUTES);
        Map<String, Object> mq = new LinkedHashMap<>();
        mq.put("consumed", mqConsumed);
        mq.put("latency", mqLatency);
        result.put("mq", mq);

        persistence.saveServiceSnapshot(serviceName, number(metrics.get("rpm")), number(metrics.get("sla")),
                number(metrics.get("apdex")), number(metrics.get("avgRespTime")),
                number(metrics.get("p95")), number(metrics.get("p99")), number(metrics.get("errorRate")),
                windowStart, windowEnd);
        result.put("updatedAt", LocalDateTime.now().format(SEC));
        return result;
    }

    /**
     * 服务 API 列表：支持搜索、按指标排序与 Top N。
     *
     * @param serviceName 服务名
     * @param keyword     名称关键字
     * @param sortBy      排序字段：respTime / rpm / sla，空表示按 OAP 返回顺序
     * @param order       ASC / DES
     * @param topN        返回条数
     * @return API 列表视图
     */
    public Map<String, Object> serviceApis(String serviceName, String keyword, String sortBy, String order, int topN) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serviceName", serviceName);
        String serviceId = topologyManager.oapServiceId(serviceName);
        if (serviceId == null) {
            result.put("found", false);
            result.put("rows", List.of());
            result.put("total", 0);
            result.put("noDataReason", "SkyWalking OAP 未上报该服务");
            return result;
        }
        result.put("found", true);
        result.put("serviceId", serviceId);
        int limit = Math.max(1, Math.min(topN, 200));
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        // 目录：OAP 真实端点列表（最多 200 条），作为完整 API 目录
        List<Map<String, Object>> catalog = client.searchEndpoints(serviceId, keyword == null ? "" : keyword, 200);
        // 指标：三张 TopN 合并，目录之外的端点指标为 null（前端显示无数据）
        Map<String, Map<String, Object>> metricRows = mergeEndpointRows(serviceId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> endpoint : catalog) {
            String name = stringOf(endpoint.get("name"));
            if (!kw.isEmpty() && !name.toLowerCase().contains(kw)) {
                continue;
            }
            Map<String, Object> metric = metricRows.get(name);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", endpoint.get("id"));
            row.put("name", name);
            row.put("serviceName", serviceName);
            row.put("method", methodOf(name));
            row.put("rpm", metric == null ? null : metric.get("rpm"));
            row.put("respTime", metric == null ? null : metric.get("respTime"));
            row.put("sla", metric == null ? null : metric.get("sla"));
            row.put("errorRate", metric == null ? null : metric.get("errorRate"));
            rows.add(row);
        }
        // 排序：指标缺失的排在最后
        String field = sortBy == null ? "" : sortBy;
        boolean asc = "ASC".equalsIgnoreCase(order);
        if (List.of("rpm", "respTime", "sla").contains(field)) {
            Comparator<Double> valueComparator = asc ? Comparator.naturalOrder() : Comparator.reverseOrder();
            Comparator<Map<String, Object>> comparator = Comparator.comparing(
                    (Map<String, Object> row) -> number(row.get(field)),
                    Comparator.nullsLast(valueComparator));
            rows.sort(comparator);
        }
        List<Map<String, Object>> limited = rows.size() > limit ? new ArrayList<>(rows.subList(0, limit)) : rows;
        result.put("rows", limited);
        result.put("total", rows.size());
        result.put("sortBy", field);
        result.put("order", order);
        result.put("topN", limit);
        String windowStart = LocalDateTime.now().minusMinutes(WINDOW_MINUTES).format(SEC);
        String windowEnd = LocalDateTime.now().format(SEC);
        persistence.saveApis(serviceName, limited, windowStart, windowEnd);
        persistence.saveDependencies(dependenciesOfService(serviceName), windowStart, windowEnd);
        result.put("updatedAt", LocalDateTime.now().format(SEC));
        return result;
    }

    /**
     * API 依赖拓扑：以端点为中心展示服务间调用关系。
     *
     * @param endpointId 端点 ID
     * @return 含 nodes / edges 的端点依赖视图
     */
    public Map<String, Object> apiDependency(String endpointId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpointId", endpointId);
        Map<String, Object> topology = client.queryEndpointDependencies(endpointId, 120);
        List<Map<String, Object>> rawNodes = asList(topology.get("nodes"));
        List<Map<String, Object>> rawCalls = asList(topology.get("calls"));
        if (rawNodes.isEmpty()) {
            result.put("found", false);
            result.put("nodes", List.of());
            result.put("edges", List.of());
            result.put("noDataReason", "SkyWalking OAP 未返回该端点的依赖拓扑");
            return result;
        }
        result.put("found", true);
        // 端点 ID 形如 <serviceId>_<base64(endpointName)>，解码后按服务分组批量查指标
        Map<String, List<String>> endpointNamesByService = new LinkedHashMap<>();
        Map<String, Map<String, Object>> nodeIndex = new LinkedHashMap<>();
        for (Map<String, Object> raw : rawNodes) {
            String nodeId = stringOf(raw.get("id"));
            String serviceId = serviceIdOfEndpoint(nodeId);
            String serviceName = serviceId == null ? null : topologyManager.oapServiceName(serviceId);
            String endpointName = endpointNameOf(nodeId, stringOf(raw.get("name")));
            boolean userNode = "USER".equalsIgnoreCase(stringOf(raw.get("type")))
                    || "User".equalsIgnoreCase(stringOf(raw.get("name")))
                    || "USER".equalsIgnoreCase(stringOf(raw.get("name")));
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", nodeId);
            node.put("name", endpointName);
            node.put("serviceName", serviceName);
            node.put("serviceId", serviceId);
            node.put("type", userNode ? "入口" : "服务");
            node.put("isReal", raw.get("isReal"));
            node.put("rpm", null);
            node.put("sla", null);
            node.put("respTime", null);
            nodeIndex.put(nodeId, node);
            if (serviceName != null && !endpointName.isBlank()) {
                endpointNamesByService.computeIfAbsent(serviceName, key -> new ArrayList<>()).add(endpointName);
            }
        }
        // 每个服务一次批量指标查询
        for (Map.Entry<String, List<String>> entry : endpointNamesByService.entrySet()) {
            Map<String, Map<String, Object>> batch = client.queryEndpointMetricsBatch(entry.getKey(),
                    entry.getValue(), WINDOW_MINUTES);
            for (Map<String, Object> node : nodeIndex.values()) {
                if (!entry.getKey().equals(node.get("serviceName"))) {
                    continue;
                }
                Map<String, Object> metric = batch.get(stringOf(node.get("name")));
                if (metric == null) {
                    continue;
                }
                node.put("rpm", round(number(metric.get("rpm")), 1));
                Double slaRaw = number(metric.get("sla"));
                // OAP 对无数据的端点会返回 0，端点级 0% 成功率实际是缺采样，这里按无数据处理
                node.put("sla", slaRaw == null || slaRaw == 0 ? null : round(slaRaw / 100.0, 2));
                node.put("respTime", round(number(metric.get("respTime")), 0));
            }
        }
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Map<String, Object> call : rawCalls) {
            String source = stringOf(call.get("source"));
            String target = stringOf(call.get("target"));
            if (source.isBlank() || target.isBlank()) {
                continue;
            }
            Map<String, Object> edge = new LinkedHashMap<>();
            edge.put("source", source);
            edge.put("target", target);
            Map<String, Object> targetNode = nodeIndex.get(target);
            Long latency = targetNode == null || targetNode.get("respTime") == null ? null
                    : longOf(targetNode.get("respTime"));
            edge.put("calls", 0);
            edge.put("latency", latency);
            edges.add(edge);
        }
        result.put("nodes", new ArrayList<>(nodeIndex.values()));
        result.put("edges", edges);
        result.put("updatedAt", LocalDateTime.now().format(SEC));
        String windowStart = LocalDateTime.now().minusMinutes(WINDOW_MINUTES).format(SEC);
        String windowEnd = LocalDateTime.now().format(SEC);
        persistence.saveDependencies(endpointDependencies(result, "API"), windowStart, windowEnd);
        return result;
    }

    /**
     * 合并端点 TopN（耗时 / 吞吐 / 成功率）为统一 API 指标行。
     *
     * @param serviceId 服务 ID
     * @return 端点名 → 指标行
     */
    private Map<String, Map<String, Object>> mergeEndpointRows(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return Map.of();
        }
        Map<String, Map<String, Object>> rows = new LinkedHashMap<>();
        putTopN(rows, client.queryEndpointTopN(serviceId, "endpoint_resp_time", 20, "DES", WINDOW_MINUTES),
                "respTime");
        putTopN(rows, client.queryEndpointTopN(serviceId, "endpoint_cpm", 20, "DES", WINDOW_MINUTES), "rpm");
        putTopN(rows, client.queryEndpointTopN(serviceId, "endpoint_sla", 20, "DES", WINDOW_MINUTES), "slaRaw");
        for (Map<String, Object> row : rows.values()) {
            Double sla = number(row.remove("slaRaw"));
            row.put("sla", sla == null ? null : round(sla / 100.0, 2));
            Double slaValue = number(row.get("sla"));
            row.put("errorRate", slaValue == null ? null : round(Math.max(0, 100 - slaValue), 2));
        }
        return rows;
    }

    /**
     * 把 TopN 结果写入行集合。
     *
     * @param rows 行集合
     * @param topN TopN 记录
     * @param field 指标字段
     */
    private void putTopN(Map<String, Map<String, Object>> rows, List<Map<String, Object>> topN, String field) {
        for (Map<String, Object> item : topN) {
            String name = stringOf(item.get("name"));
            if (name.isBlank()) {
                continue;
            }
            Double value = number(item.get("value"));
            Map<String, Object> row = rows.computeIfAbsent(name, key -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put("id", item.get("id"));
                created.put("name", key);
                created.put("respTime", null);
                created.put("rpm", null);
                created.put("sla", null);
                created.put("errorRate", null);
                return created;
            });
            if (row.get("id") == null || stringOf(row.get("id")).isBlank()) {
                row.put("id", item.get("id"));
            }
            row.put(field, value == null ? null : round(value, "respTime".equals(field) ? 0 : 1));
        }
    }

    /**
     * 采样最近 100 条真实链路的耗时（毫秒）。
     *
     * @param serviceId 服务 ID
     * @return 耗时列表
     */
    private List<Long> sampleDurations(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        List<Long> durations = new ArrayList<>();
        for (Map<String, Object> trace : client.queryBasicTraces(serviceId, 100)) {
            Object duration = trace.get("duration");
            if (duration instanceof Number number) {
                durations.add(number.longValue());
            }
        }
        return durations;
    }

    /**
     * 计算分位值（p50 / p75 / p90 / p95 / p99）。
     *
     * @param durations 耗时样本
     * @return 分位视图；无样本时全部为 null
     */
    private Map<String, Object> percentiles(List<Long> durations) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (durations == null || durations.isEmpty()) {
            result.put("p50", null);
            result.put("p75", null);
            result.put("p90", null);
            result.put("p95", null);
            result.put("p99", null);
            result.put("sample", 0);
            return result;
        }
        List<Long> sorted = new ArrayList<>(durations);
        sorted.sort(Long::compareTo);
        for (String key : List.of("p50", "p75", "p90", "p95", "p99")) {
            int q = Integer.parseInt(key.substring(1));
            int index = (int) Math.ceil(sorted.size() * q / 100.0) - 1;
            index = Math.max(0, Math.min(index, sorted.size() - 1));
            result.put(key, sorted.get(index));
        }
        result.put("sample", sorted.size());
        return result;
    }

    /**
     * 用真实链路耗时构造分位热力（最近 60 分钟，每 10 分钟一列）。
     *
     * @param serviceId 服务 ID
     * @return 热力视图
     */
    private Map<String, Object> traceHeatMap(String serviceId) {
        int columns = 6;
        int[] bucketEdges = {50, 100, 200, 500, 1000, 3000};
        String[] bucketLabels = {"0-50ms", "50-100ms", "100-200ms", "200-500ms", "500-1s", "1-3s", "3s+"};
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        int[][] matrix = new int[columns][bucketLabels.length];
        int sample = 0;
        for (Map<String, Object> trace : client.queryBasicTraces(serviceId, 100)) {
            Object start = trace.get("start");
            long startMillis = start instanceof Number n ? n.longValue() : 0L;
            if (startMillis <= 0) {
                continue;
            }
            LocalDateTime time = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault())
                    .toLocalDateTime();
            long minutesAgo = java.time.Duration.between(time, now).toMinutes();
            if (minutesAgo < 0 || minutesAgo >= 60) {
                continue;
            }
            int column = columns - 1 - (int) (minutesAgo / 10);
            Object durationValue = trace.get("duration");
            long duration = durationValue instanceof Number n ? n.longValue() : 0L;
            int bucket = bucketEdges.length;
            for (int i = 0; i < bucketEdges.length; i++) {
                if (duration < bucketEdges[i]) {
                    bucket = i;
                    break;
                }
            }
            matrix[column][bucket]++;
            sample++;
        }
        List<Map<String, Object>> cols = new ArrayList<>();
        for (int c = 0; c < columns; c++) {
            Map<String, Object> column = new LinkedHashMap<>();
            column.put("time", now.minusMinutes((long) (columns - 1 - c) * 10).format(HHMM));
            List<Integer> counts = new ArrayList<>();
            for (int b = 0; b < bucketLabels.length; b++) {
                counts.add(matrix[c][b]);
            }
            column.put("counts", counts);
            cols.add(column);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("buckets", List.of(bucketLabels));
        result.put("columns", cols);
        result.put("sample", sample);
        return result;
    }

    /**
     * 判断 OAP 原生 heatmap 是否含有效数据。
     *
     * @param heatMap 原生 heatmap
     * @return true 表示有数据
     */
    @SuppressWarnings("unchecked")
    private boolean hasHeatMapData(Map<String, Object> heatMap) {
        Object buckets = heatMap.get("buckets");
        if (!(buckets instanceof List<?> list) || list.isEmpty()) {
            return false;
        }
        Object values = heatMap.get("values");
        if (!(values instanceof List<?> columns) || columns.isEmpty()) {
            return false;
        }
        for (Object column : columns) {
            if (column instanceof Map<?, ?> map) {
                Object counts = map.get("values");
                if (counts instanceof List<?> countList && countList.stream()
                        .anyMatch(v -> v instanceof Number n && n.longValue() > 0)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 把 OAP 原生 heatmap 转换为前端统一结构。
     *
     * @param heatMap 原生 heatmap
     * @return 统一结构
     */
    private Map<String, Object> convertNativeHeatMap(Map<String, Object> heatMap) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> cols = new ArrayList<>();
        for (Map<String, Object> column : asList(heatMap.get("values"))) {
            Map<String, Object> item = new LinkedHashMap<>();
            String id = stringOf(column.get("id"));
            // id 形如 service_resp_time_202611291500_xxx，截取 12 位时间并格式化为 HH:mm
            int timeIndex = id.lastIndexOf('_', id.lastIndexOf('_') - 1);
            String time = "";
            if (timeIndex > 0) {
                String digits = id.substring(timeIndex + 1, Math.min(id.length(), timeIndex + 13));
                if (digits.length() >= 12 && digits.chars().allMatch(Character::isDigit)) {
                    time = digits.substring(8, 10) + ":" + digits.substring(10, 12);
                }
            }
            item.put("time", time);
            item.put("counts", column.get("values") instanceof List<?> list ? list : List.of());
            cols.add(item);
        }
        List<String> labels = new ArrayList<>();
        for (Map<String, Object> bucket : asList(heatMap.get("buckets"))) {
            labels.add(stringOf(bucket.get("min")) + "-" + stringOf(bucket.get("max")) + "ms");
        }
        result.put("buckets", labels);
        result.put("columns", cols);
        result.put("sample", null);
        return result;
    }

    /**
     * 填充节点的上下游名称列表。
     *
     * @param result 输出结果
     * @param nodeId 节点 ID
     */
    private void fillLinks(Map<String, Object> result, String nodeId) {
        Map<String, Object> topology = topologyManager.topology();
        Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> node : asList(topology.get("nodes"))) {
            nodes.put(stringOf(node.get("id")), node);
        }
        List<Map<String, Object>> upstream = new ArrayList<>();
        List<Map<String, Object>> downstream = new ArrayList<>();
        for (Map<String, Object> edge : asList(topology.get("edges"))) {
            if (nodeId.equals(stringOf(edge.get("target")))) {
                upstream.add(link(nodes.get(stringOf(edge.get("source"))), edge));
            } else if (nodeId.equals(stringOf(edge.get("source")))) {
                downstream.add(link(nodes.get(stringOf(edge.get("target"))), edge));
            }
        }
        result.put("upstream", upstream);
        result.put("downstream", downstream);
        result.put("upstreamCount", upstream.size());
        result.put("downstreamCount", downstream.size());
    }

    /**
     * 构造上下游条目。
     *
     * @param node 对端节点
     * @param edge 边
     * @return 条目
     */
    private Map<String, Object> link(Map<String, Object> node, Map<String, Object> edge) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", node == null ? null : node.get("id"));
        item.put("name", node == null ? "未知节点" : node.get("name"));
        item.put("type", node == null ? null : node.get("type"));
        item.put("calls", edge.get("calls"));
        item.put("latency", edge.get("latency"));
        item.put("errorRate", edge.get("errorRate"));
        return item;
    }

    /**
     * 依据当前拓扑构造服务级依赖行（用于落库）。
     *
     * @param serviceName 服务名
     * @return 依赖行
     */
    private List<Map<String, Object>> dependenciesOfService(String serviceName) {
        Map<String, Object> topology = topologyManager.topology();
        Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> node : asList(topology.get("nodes"))) {
            nodes.put(stringOf(node.get("id")), node);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> edge : asList(topology.get("edges"))) {
            Map<String, Object> source = nodes.get(stringOf(edge.get("source")));
            Map<String, Object> target = nodes.get(stringOf(edge.get("target")));
            if (source == null || target == null) {
                continue;
            }
            String sourceName = stringOf(source.get("name"));
            String targetName = stringOf(target.get("name"));
            if (!sourceName.equals(serviceName) && !targetName.equals(serviceName)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sourceName", sourceName);
            row.put("targetName", targetName);
            row.put("sourceType", source.get("type"));
            row.put("targetType", target.get("type"));
            row.put("calls", edge.get("calls"));
            row.put("latency", edge.get("latency"));
            row.put("errorRate", edge.get("errorRate"));
            rows.add(row);
        }
        return rows;
    }

    /**
     * 把 API 依赖视图转换为落库依赖行。
     *
     * @param view  API 依赖视图
     * @param scope 来源范围标记
     * @return 依赖行
     */
    private List<Map<String, Object>> endpointDependencies(Map<String, Object> view, String scope) {
        Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> node : asList(view.get("nodes"))) {
            nodes.put(stringOf(node.get("id")), node);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> edge : asList(view.get("edges"))) {
            Map<String, Object> source = nodes.get(stringOf(edge.get("source")));
            Map<String, Object> target = nodes.get(stringOf(edge.get("target")));
            if (source == null || target == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sourceName", stringOf(source.get("serviceName")) + " " + stringOf(source.get("name")));
            row.put("targetName", stringOf(target.get("serviceName")) + " " + stringOf(target.get("name")));
            row.put("sourceType", scope);
            row.put("targetType", scope);
            row.put("calls", edge.get("calls"));
            row.put("latency", edge.get("latency"));
            row.put("errorRate", null);
            rows.add(row);
        }
        return rows;
    }

    /**
     * 成功率 TopN 转百分比（OAP 返回 10000 分制）。
     *
     * @param list TopN 列表
     * @return 转换后的列表
     */
    private List<Map<String, Object>> withPercent(List<Map<String, Object>> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> item : list) {
            Map<String, Object> row = new LinkedHashMap<>(item);
            row.put("value", round(percentOf10000(number(item.get("value"))), 2));
            result.add(row);
        }
        return result;
    }

    /**
     * 取时间序列最后一个非零值（分钟桶存在空闲区间，取 0 会误判为无流量）。
     *
     * @param series 时间序列
     * @return 最后一个非零值；全为 0 时返回 0
     */
    private double lastNonZero(List<Map<String, Object>> series) {
        for (int i = series.size() - 1; i >= 0; i--) {
            Double value = number(series.get(i).get("value"));
            if (value != null && value > 0) {
                return value;
            }
        }
        return 0.0;
    }

    /**
     * 10000 分制转百分比。
     *
     * @param value 原始值
     * @return 0~100 的值；入参 null 返回 null
     */
    private Double percentOf10000(Double value) {
        return value == null ? null : value / 100.0;
    }

    /**
     * 端点 ID 中的服务 ID 部分。
     *
     * @param endpointId 端点 ID
     * @return 服务 ID；格式不符返回 null
     */
    private String serviceIdOfEndpoint(String endpointId) {
        if (endpointId == null) {
            return null;
        }
        int index = endpointId.indexOf('_');
        return index <= 0 ? null : endpointId.substring(0, index);
    }

    /**
     * 端点 ID 解码出端点名。
     *
     * @param endpointId 端点 ID
     * @param fallback   OAP 返回的节点名
     * @return 端点名
     */
    private String endpointNameOf(String endpointId, String fallback) {
        if (endpointId != null) {
            int index = endpointId.indexOf('_');
            if (index > 0 && index < endpointId.length() - 1) {
                String encoded = endpointId.substring(index + 1);
                try {
                    byte[] bytes = Base64.getDecoder().decode(padBase64(encoded));
                    String decoded = new String(bytes, StandardCharsets.UTF_8);
                    if (!decoded.isBlank()) {
                        return decoded;
                    }
                } catch (Exception ignored) {
                    // 解码失败时回退到 OAP 返回的名称
                }
            }
        }
        return fallback == null ? "" : fallback;
    }

    /**
     * 补齐 Base64 的 = 填充。
     *
     * @param value 原始字符串
     * @return 补齐后的字符串
     */
    private String padBase64(String value) {
        int remainder = value.length() % 4;
        return remainder == 0 ? value : value + "=".repeat(4 - remainder);
    }

    /**
     * 从端点名解析 HTTP 方法。
     *
     * @param name 端点名
     * @return 方法；无方法前缀时返回 OTHER
     */
    private String methodOf(String name) {
        int index = name.indexOf(':');
        return index > 0 ? name.substring(0, index) : "OTHER";
    }

    /**
     * 将任意值转换为 Map 列表。
     *
     * @param value 原始值
     * @return Map 列表
     */
    private List<Map<String, Object>> asList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> row = new LinkedHashMap<>();
                map.forEach((key, val) -> row.put(String.valueOf(key), val));
                result.add(row);
            }
        }
        return result;
    }

    /** 安全转字符串。 @param value 值 @return 字符串 */
    private String stringOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** 安全转 Double。 @param value 值 @return Double 或 null */
    private Double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : null;
    }

    /** 安全转 long。 @param value 值 @return long 值 */
    private long longOf(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    /** 四舍五入，null 原样返回。 @param value 值 @param digits 小数位 @return 结果 */
    private Double round(Double value, int digits) {
        if (value == null) {
            return null;
        }
        double factor = Math.pow(10, digits);
        return Math.round(value * factor) / factor;
    }

    /**
     * 服务详情缓存条目。
     *
     * @param data 缓存数据
     * @param at   写入时间戳
     */
    private record CacheEntry(Map<String, Object> data, long at) {
    }
}
