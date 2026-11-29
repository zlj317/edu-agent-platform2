package com.eduagent.framework.skywalking;

import com.eduagent.framework.monitor.ComponentHealthRegistry;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * SkyWalking OAP GraphQL 客户端（11.x 协议）。
 *
 * <p>封装治理大盘所需的三类真实查询：服务列表 {@code getAllServices}、全局拓扑
 * {@code getGlobalTopology}、基础链路 {@code queryBasicTraces} 与链路详情 {@code queryTrace}。
 * 所有查询统一使用当天 00:00:00~23:59:59 的 Duration，单次请求超时 1.5 秒。</p>
 *
 * <p>优雅降级策略：调用成功时把 skywalking 组件标记为 UP；HTTP 非 200、连接失败或超时标记 DOWN；
 * GraphQL 语义错误标记 DEGRADED。任何异常都只返回空集合，绝不向调用方抛出，
 * 保证 OAP 未监听时业务与治理页面仍然可用。</p>
 */
@Component
public class SkyWalkingClient {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(SkyWalkingClient.class);

    /** SkyWalking OAP GraphQL 地址（OAP 11.0.0 默认 12800 端口）。 */
    private static final String GRAPHQL_ENDPOINT = "http://127.0.0.1:12800/graphql";

    /** 健康注册表中的组件名。 */
    private static final String COMPONENT = "skywalking";

    /** 连接超时 800ms，避免 OAP 未监听时长时间占用连接。 */
    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(800);

    /** 单次请求超时 1500ms，符合可观测性「不阻塞」要求。 */
    private static final Duration REQUEST_TIMEOUT = Duration.ofMillis(1500);

    /** 分钟步长的时间格式，用于拼接 Duration 的 start / end（OAP 11 对 MINUTE 步长要求 yyyy-MM-dd HHmm）。 */
    private static final DateTimeFormatter MINUTE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm");

    /** 小时步长的时间格式，用于拼接 Duration 的 start / end（OAP 11 对 HOUR 步长要求 yyyy-MM-dd HH）。 */
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH");

    /** JSON 序列化器。 */
    private final ObjectMapper objectMapper;

    /** 组件健康注册表，用于上报 OAP 可用性。 */
    private final ComponentHealthRegistry healthRegistry;

    /** Java 11+ 内置 HTTP 客户端，按连接超时构建。 */
    private final HttpClient httpClient;

    /**
     * 构造函数，注入 Jackson 与健康注册表。
     *
     * @param objectMapper    JSON 序列化器
     * @param healthRegistry  组件健康注册表
     */
    public SkyWalkingClient(ObjectMapper objectMapper, ComponentHealthRegistry healthRegistry) {
        this.objectMapper = objectMapper;
        this.healthRegistry = healthRegistry;
        this.httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    /**
     * 查询 SkyWalking 已上报的服务列表（当天维度）。
     *
     * <p>兼容旧调用方：等价于 {@link #queryServicesToday()}。</p>
     *
     * @return 服务列表，每个元素包含 id、name、group、layers；调用失败时返回空列表
     */
    public List<Map<String, Object>> queryServices() {
        return queryServicesToday();
    }

    /**
     * 查询当天 SkyWalking 已上报的服务列表。
     *
     * <p>对应 GraphQL：{@code getAllServices(duration: Duration!, group: String): [Service!]!}，
     * Duration 取当天 00:00:00~23:59:59，step 为 HOUR。</p>
     *
     * @return 服务列表（id / name / group / layers）；调用失败时返回空列表
     */
    public List<Map<String, Object>> queryServicesToday() {
        String query = "query { getAllServices(duration: " + todayDuration("MINUTE") + ") {"
                + " id name group layers } }";
        return executeList(query, "getAllServices");
    }

    /**
     * 查询当天全局服务拓扑。
     *
     * <p>对应 GraphQL：{@code getGlobalTopology(duration: Duration!, layer: String, debug: Boolean): Topology}。
     * layer 传 null 表示不按层过滤，返回全部节点与调用关系。</p>
     *
     * @return 含 nodes / calls 两个列表的拓扑 Map；OAP 不可用或无数据时返回空 Map
     */
    public Map<String, Object> queryGlobalTopology() {
        String query = "query { getGlobalTopology(duration: " + todayDuration("MINUTE") + ", layer: null) {"
                + " nodes { id name type isReal layers }"
                + " calls { source target sourceComponents targetComponents id detectPoints } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return Map.of();
        }
        JsonNode topology = data.path("getGlobalTopology");
        if (topology.isMissingNode() || topology.isNull()) {
            return Map.of();
        }
        return objectMapper.convertValue(topology, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 查询基础链路列表（当天、按耗时倒序）。
     *
     * <p>对应 GraphQL：{@code queryBasicTraces(condition: TraceQueryCondition, debug: Boolean): TraceBrief}。
     * 当 serviceId 为空时查询全部服务，便于 OAP 已汇聚但本地未指定服务时仍能看到链路。</p>
     *
     * @param serviceId 服务 ID，可为空
     * @param limit     返回条数上限
     * @return 链路概览列表（segmentId / endpointNames / duration / start / isError / traceIds）；
     *         调用失败时返回空列表
     */
    public List<Map<String, Object>> queryBasicTraces(String serviceId, int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        StringBuilder condition = new StringBuilder("{");
        if (serviceId != null && !serviceId.isBlank()) {
            condition.append("serviceId: \"").append(escape(serviceId)).append("\", ");
        }
        condition.append("queryDuration: ").append(todayDuration("MINUTE"))
                .append(", traceState: ALL, queryOrder: BY_DURATION,")
                .append(" paging: {pageNum: 1, pageSize: ").append(size).append("}}");
        String query = "query { queryBasicTraces(condition: " + condition + ") {"
                + " traces { segmentId endpointNames duration start isError traceIds } } }";
        return executeList(query, "queryBasicTraces.traces");
    }

    /**
     * 兼容旧调用方：按服务查询最近 20 条基础链路。
     *
     * @param serviceId 服务 ID
     * @return 链路概览列表；参数为空或调用失败时返回空列表
     */
    public List<Map<String, Object>> queryBasicTraces(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        return queryBasicTraces(serviceId, 20);
    }

    /**
     * 查询单条链路的全部 Span 明细。
     *
     * <p>对应 GraphQL：{@code queryTrace(traceId: ID!): Trace}，返回 Trace.spans 列表。</p>
     *
     * @param traceId 链路 ID
     * @return Span 列表（traceId / spanId / serviceCode / startTime / endTime / endpointName 等）；
     *         参数为空或调用失败时返回空列表
     */
    public List<Map<String, Object>> queryTrace(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            return List.of();
        }
        String query = "query { queryTrace(traceId: \"" + escape(traceId) + "\") { spans {"
                + " traceId segmentId spanId parentSpanId serviceCode serviceInstanceName"
                + " startTime endTime endpointName type peer component isError layer } } }";
        return executeList(query, "queryTrace.spans");
    }

    /**
     * 查询服务级每分钟调用次数（service_cpm），换算为 QPS。
     *
     * <p>OAP 的 readMetricsValues 要求时间区间不超过 500 分钟，这里固定取最近 5 分钟，
     * 用最后 5 个分钟桶的均值除以 60 得到当前 QPS。无数据时返回 0。</p>
     *
     * @param serviceName 服务名（例如 edu-agent-gateway）
     * @return QPS；无数据或调用失败返回 0
     */
    public double queryServiceQps(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return 0.0;
        }
        String query = "query { readMetricsValues(condition: {name: \"service_cpm\","
                + " entity: {scope: Service, serviceName: \"" + escape(serviceName) + "\", normal: true}},"
                + " duration: " + recentDuration(5) + ") { values { values { value } } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return 0.0;
        }
        JsonNode values = data.path("readMetricsValues").path("values").path("values");
        if (!values.isArray() || values.isEmpty()) {
            return 0.0;
        }
        // 只取最后 5 个分钟桶：优先使用最近一个非零值，避免把空闲分钟平均进来导致恒为 0
        int size = values.size();
        int from = Math.max(0, size - 5);
        double latest = values.get(size - 1).path("value").asDouble(0.0);
        for (int i = size - 1; i >= from; i--) {
            double value = values.get(i).path("value").asDouble(0.0);
            if (value > 0) {
                latest = value;
                break;
            }
        }
        // service_cpm 表示每分钟调用次数，除以 60 得到 QPS
        return latest / 60.0;
    }

    /**
     * 查询服务级 P95 响应耗时（毫秒）。
     *
     * <p>OAP 默认未开启服务级分位指标，这里改用「按耗时倒序取该服务最近 100 条链路」，
     * 对 Segment 耗时排序后取 95 分位，作为真实采样 P95。无数据返回 0。</p>
     *
     * @param serviceId 服务 ID
     * @return P95（毫秒）；无数据或调用失败返回 0
     */
    public long queryServiceP95(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return 0L;
        }
        List<Map<String, Object>> traces = queryBasicTraces(serviceId, 100);
        if (traces.isEmpty()) {
            return 0L;
        }
        List<Long> durations = new ArrayList<>();
        for (Map<String, Object> trace : traces) {
            Object duration = trace.get("duration");
            if (duration instanceof Number number) {
                durations.add(number.longValue());
            }
        }
        if (durations.isEmpty()) {
            return 0L;
        }
        durations.sort(Long::compareTo);
        // 95 分位下标：ceil(0.95 * n) - 1，越界时取最后一条
        int index = (int) Math.ceil(durations.size() * 0.95) - 1;
        index = Math.max(0, Math.min(index, durations.size() - 1));
        return durations.get(index);
    }

    /**
     * 查询单个服务的调用拓扑（服务详情与 API 拓扑下钻使用）。
     *
     * <p>对应 GraphQL：{@code getServiceTopology(serviceId: ID!, duration: Duration!)}。</p>
     *
     * @param serviceId 服务 ID
     * @param minutes   回溯分钟数
     * @return 含 nodes / calls 的拓扑；无数据或调用失败返回空 Map
     */
    public Map<String, Object> queryServiceTopology(String serviceId, int minutes) {
        if (serviceId == null || serviceId.isBlank()) {
            return Map.of();
        }
        String query = "query { getServiceTopology(serviceId: \"" + escape(serviceId) + "\", duration: "
                + recentDuration(minutes) + ") { nodes { id name type isReal layers }"
                + " calls { source target id detectPoints } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return Map.of();
        }
        JsonNode topology = data.path("getServiceTopology");
        if (topology.isMissingNode() || topology.isNull()) {
            return Map.of();
        }
        return objectMapper.convertValue(topology, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 查询服务实例列表。
     *
     * @param serviceId 服务 ID
     * @param minutes   回溯分钟数
     * @return 实例列表（id / name / language / attributes）；调用失败返回空列表
     */
    public List<Map<String, Object>> queryServiceInstances(String serviceId, int minutes) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        String query = "query { getServiceInstances(serviceId: \"" + escape(serviceId) + "\", duration: "
                + recentDuration(minutes) + ") { id name language instanceUUID"
                + " attributes { name value } } }";
        return executeList(query, "getServiceInstances");
    }

    /**
     * 搜索服务端点（API 目录）。
     *
     * @param serviceId 服务 ID
     * @param keyword   名称关键字，可为空
     * @param limit     条数上限
     * @return 端点列表（id / name）；调用失败返回空列表
     */
    public List<Map<String, Object>> searchEndpoints(String serviceId, String keyword, int limit) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        int size = Math.max(1, Math.min(limit, 200));
        String query = "query { searchEndpoint(serviceId: \"" + escape(serviceId) + "\", keyword: \""
                + escape(keyword == null ? "" : keyword) + "\", limit: " + size + ") { id name } }";
        return executeList(query, "searchEndpoint");
    }

    /**
     * 查询服务级 TopN（服务列表页排序与排行）。
     *
     * @param metricName 指标名，如 service_resp_time / service_cpm / service_sla
     * @param topN       条数
     * @param order      ASC / DES
     * @param minutes    回溯分钟数
     * @return TopN 记录（name / id / value）；调用失败返回空列表
     */
    public List<Map<String, Object>> queryServiceTopN(String metricName, int topN, String order, int minutes) {
        String query = "query { getServiceTopN(name: \"" + escape(metricName) + "\", topN: "
                + Math.max(1, Math.min(topN, 50)) + ", duration: " + recentDuration(minutes)
                + ", order: " + safeOrder(order) + ") { name id value } }";
        return executeList(query, "getServiceTopN");
    }

    /**
     * 查询单个服务下端点 TopN（API 调用排行）。
     *
     * @param serviceId  服务 ID
     * @param metricName 指标名，如 endpoint_resp_time / endpoint_cpm / endpoint_sla
     * @param topN       条数
     * @param order      ASC / DES
     * @param minutes    回溯分钟数
     * @return TopN 记录（name / id / value）；调用失败返回空列表
     */
    public List<Map<String, Object>> queryEndpointTopN(String serviceId, String metricName, int topN,
                                                       String order, int minutes) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        String query = "query { getEndpointTopN(serviceId: \"" + escape(serviceId) + "\", name: \""
                + escape(metricName) + "\", topN: " + Math.max(1, Math.min(topN, 50))
                + ", duration: " + recentDuration(minutes) + ", order: " + safeOrder(order) + ")"
                + " { name id value } }";
        return executeList(query, "getEndpointTopN");
    }

    /**
     * 查询服务实例 TopN（按负载 / 耗时 / 成功率排名）。
     *
     * @param serviceId  服务 ID
     * @param metricName 指标名，如 service_instance_cpm / service_instance_resp_time / service_instance_sla
     * @param topN       条数
     * @param order      ASC / DES
     * @param minutes    回溯分钟数
     * @return TopN 记录（name / id / value）；调用失败返回空列表
     */
    public List<Map<String, Object>> queryInstanceTopN(String serviceId, String metricName, int topN,
                                                       String order, int minutes) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        String query = "query { getServiceInstanceTopN(serviceId: \"" + escape(serviceId) + "\", name: \""
                + escape(metricName) + "\", topN: " + Math.max(1, Math.min(topN, 50))
                + ", duration: " + recentDuration(minutes) + ", order: " + safeOrder(order) + ")"
                + " { name id value } }";
        return executeList(query, "getServiceInstanceTopN");
    }

    /**
     * 查询慢数据库语句（TopN 采样记录）。
     *
     * @param serviceId 服务 ID
     * @param topN      条数
     * @param minutes   回溯分钟数
     * @return 慢语句列表（statement / latency / traceId）；OAP 未采样时返回空列表
     */
    public List<Map<String, Object>> querySlowStatements(String serviceId, int topN, int minutes) {
        if (serviceId == null || serviceId.isBlank()) {
            return List.of();
        }
        String query = "query { getTopNRecords(condition: {serviceId: \"" + escape(serviceId)
                + "\", metricName: \"top_n_database_statement\", topN: " + Math.max(1, Math.min(topN, 50))
                + ", order: DES, duration: " + recentDuration(minutes) + "})"
                + " { statement latency traceId } }";
        return executeList(query, "getTopNRecords");
    }

    /**
     * 查询端点依赖拓扑（API 依赖图）。
     *
     * @param endpointId 端点 ID
     * @param minutes    回溯分钟数
     * @return 含 nodes / calls 的端点拓扑；无数据或调用失败返回空 Map
     */
    public Map<String, Object> queryEndpointDependencies(String endpointId, int minutes) {
        if (endpointId == null || endpointId.isBlank()) {
            return Map.of();
        }
        String query = "query { getEndpointDependencies(endpointId: \"" + escape(endpointId) + "\", duration: "
                + recentDuration(minutes) + ") { nodes { id name type isReal }"
                + " calls { source target id detectPoints } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return Map.of();
        }
        JsonNode topology = data.path("getEndpointDependencies");
        if (topology.isMissingNode() || topology.isNull()) {
            return Map.of();
        }
        return objectMapper.convertValue(topology, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 查询服务级指标时间序列。
     *
     * @param serviceName 服务名
     * @param metricName  指标名，如 service_cpm / service_resp_time / service_sla / service_apdex
     * @param minutes     回溯分钟数
     * @return 时间 → 值 的序列；无数据返回空列表
     */
    public List<Map<String, Object>> queryServiceMetricSeries(String serviceName, String metricName, int minutes) {
        return metricSeries(metricName, serviceEntity(serviceName), minutes);
    }

    /**
     * 查询服务级指标聚合值（OAP 按窗口聚合）。
     *
     * @param serviceName 服务名
     * @param metricName  指标名
     * @param minutes     回溯分钟数
     * @return 聚合值；无数据返回 null
     */
    public Double queryServiceMetricValue(String serviceName, String metricName, int minutes) {
        return metricValue(metricName, serviceEntity(serviceName), minutes);
    }

    /**
     * 查询端点级指标时间序列。
     *
     * @param serviceName  服务名
     * @param endpointName 端点名
     * @param metricName   指标名
     * @param minutes      回溯分钟数
     * @return 时间 → 值 的序列；无数据返回空列表
     */
    public List<Map<String, Object>> queryEndpointMetricSeries(String serviceName, String endpointName,
                                                               String metricName, int minutes) {
        return metricSeries(metricName, endpointEntity(serviceName, endpointName), minutes);
    }

    /**
     * 查询端点级指标聚合值。
     *
     * @param serviceName  服务名
     * @param endpointName 端点名
     * @param metricName   指标名
     * @param minutes      回溯分钟数
     * @return 聚合值；无数据返回 null
     */
    public Double queryEndpointMetricValue(String serviceName, String endpointName, String metricName,
                                           int minutes) {
        return metricValue(metricName, endpointEntity(serviceName, endpointName), minutes);
    }

    /**
     * 查询实例级指标时间序列。
     *
     * @param serviceName  服务名
     * @param instanceName 实例名
     * @param metricName   指标名
     * @param minutes      回溯分钟数
     * @return 时间 → 值 的序列；无数据返回空列表
     */
    public List<Map<String, Object>> queryInstanceMetricSeries(String serviceName, String instanceName,
                                                               String metricName, int minutes) {
        return metricSeries(metricName, instanceEntity(serviceName, instanceName), minutes);
    }

    /**
     * 查询实例级指标聚合值。
     *
     * @param serviceName  服务名
     * @param instanceName 实例名
     * @param metricName   指标名
     * @param minutes      回溯分钟数
     * @return 聚合值；无数据返回 null
     */
    public Double queryInstanceMetricValue(String serviceName, String instanceName, String metricName,
                                           int minutes) {
        return metricValue(metricName, instanceEntity(serviceName, instanceName), minutes);
    }

    /**
     * 查询响应时间热力图（OAP 原生 heatmap 指标）。
     *
     * @param serviceName 服务名
     * @param minutes     回溯分钟数
     * @return 含 values（按分钟的分布）与 buckets（响应时间区间）的 Map；无数据返回空 Map
     */
    public Map<String, Object> queryHeatMap(String serviceName, int minutes) {
        String query = "query { readHeatMap(condition: {name: \"service_resp_time\", entity: "
                + serviceEntity(serviceName) + "}, duration: " + recentDuration(minutes) + ")"
                + " { values { id values } buckets { min max } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return Map.of();
        }
        JsonNode heatMap = data.path("readHeatMap");
        if (heatMap.isMissingNode() || heatMap.isNull()) {
            return Map.of();
        }
        return objectMapper.convertValue(heatMap, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 通用指标时间序列查询，按分钟对齐并补齐时间标签。
     *
     * @param metricName 指标名
     * @param entity     实体 GraphQL 字面量
     * @param minutes    回溯分钟数
     * @return 时间 → 值 的序列；无数据返回空列表
     */
    private List<Map<String, Object>> metricSeries(String metricName, String entity, int minutes) {
        String query = "query { readMetricsValues(condition: {name: \"" + escape(metricName)
                + "\", entity: " + entity + "}, duration: " + recentDuration(minutes)
                + ") { values { values { value } } } }";
        JsonNode data = executeData(query);
        if (data == null) {
            return List.of();
        }
        JsonNode values = data.path("readMetricsValues").path("values").path("values");
        if (!values.isArray() || values.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        LocalDateTime end = LocalDateTime.now().withSecond(0).withNano(0);
        int size = values.size();
        DateTimeFormatter hhmm = DateTimeFormatter.ofPattern("HH:mm");
        for (int i = 0; i < size; i++) {
            Map<String, Object> point = new java.util.LinkedHashMap<>();
            point.put("time", end.minusMinutes(size - 1 - i).format(hhmm));
            point.put("value", values.get(i).path("value").asDouble(0.0));
            result.add(point);
        }
        return result;
    }

    /**
     * 通用指标聚合值查询。
     *
     * @param metricName 指标名
     * @param entity     实体 GraphQL 字面量
     * @param minutes    回溯分钟数
     * @return 聚合值；OAP 不可用或返回空值时返回 null
     */
    private Double metricValue(String metricName, String entity, int minutes) {
        String query = "query { readMetricsValue(condition: {name: \"" + escape(metricName)
                + "\", entity: " + entity + "}, duration: " + recentDuration(minutes) + ") }";
        JsonNode data = executeData(query);
        if (data == null) {
            return null;
        }
        JsonNode value = data.path("readMetricsValue");
        if (value.isMissingNode() || value.isNull() || !value.isNumber()) {
            return null;
        }
        return value.asDouble();
    }

    /**
     * 批量查询多个端点在同一服务下的 RPM / 成功率 / 平均耗时。
     *
     * <p>用 GraphQL alias 把 N 个端点的 3 个指标合并到一次 HTTP 请求，避免 API 拓扑节点多时 N×3 次往返。</p>
     *
     * @param serviceName   服务名
     * @param endpointNames 端点名列表
     * @param minutes       回溯分钟数
     * @return 端点名 → {rpm, sla, respTime}；无数据的端点不出现在结果中
     */
    public Map<String, Map<String, Object>> queryEndpointMetricsBatch(String serviceName,
                                                                      List<String> endpointNames,
                                                                      int minutes) {
        Map<String, Map<String, Object>> result = new java.util.LinkedHashMap<>();
        if (serviceName == null || serviceName.isBlank() || endpointNames == null || endpointNames.isEmpty()) {
            return result;
        }
        // 限制批量规模，避免 GraphQL 语句过长
        List<String> names = endpointNames.stream().filter(n -> n != null && !n.isBlank()).distinct()
                .limit(40).toList();
        StringBuilder query = new StringBuilder("query {");
        for (int i = 0; i < names.size(); i++) {
            String entity = endpointEntity(serviceName, names.get(i));
            for (String metric : List.of("endpoint_cpm", "endpoint_sla", "endpoint_resp_time")) {
                String alias = "m" + i + "_" + metric;
                query.append(' ').append(alias).append(": readMetricsValue(condition: {name: \"")
                        .append(metric).append("\", entity: ").append(entity)
                        .append("}, duration: ").append(recentDuration(minutes)).append(')');
            }
        }
        query.append(" }");
        JsonNode data = executeData(query.toString());
        if (data == null) {
            return result;
        }
        for (int i = 0; i < names.size(); i++) {
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("rpm", numberOrNull(data.path("m" + i + "_endpoint_cpm")));
            row.put("sla", numberOrNull(data.path("m" + i + "_endpoint_sla")));
            row.put("respTime", numberOrNull(data.path("m" + i + "_endpoint_resp_time")));
            if (row.values().stream().anyMatch(Objects::nonNull)) {
                result.put(names.get(i), row);
            }
        }
        return result;
    }

    /**
     * JsonNode 数值转 Double，非数值返回 null。
     *
     * @param node JSON 节点
     * @return 数值或 null
     */
    private Double numberOrNull(JsonNode node) {
        return node != null && node.isNumber() ? node.asDouble() : null;
    }

    /**
     * 构造服务实体的 GraphQL 字面量。
     *
     * @param serviceName 服务名
     * @return 实体字面量
     */
    private String serviceEntity(String serviceName) {
        return "{scope: Service, serviceName: \"" + escape(serviceName) + "\", normal: true}";
    }

    /**
     * 构造端点实体的 GraphQL 字面量。
     *
     * @param serviceName  服务名
     * @param endpointName 端点名
     * @return 实体字面量
     */
    private String endpointEntity(String serviceName, String endpointName) {
        return "{scope: Endpoint, serviceName: \"" + escape(serviceName) + "\", endpointName: \""
                + escape(endpointName) + "\", normal: true}";
    }

    /**
     * 构造实例实体的 GraphQL 字面量。
     *
     * @param serviceName  服务名
     * @param instanceName 实例名
     * @return 实体字面量
     */
    private String instanceEntity(String serviceName, String instanceName) {
        return "{scope: ServiceInstance, serviceName: \"" + escape(serviceName) + "\", serviceInstanceName: \""
                + escape(instanceName) + "\", normal: true}";
    }

    /**
     * 规范化排序方向：OAP 枚举仅接受 ASC / DES。
     *
     * @param order 原始方向
     * @return 合法枚举值
     */
    private String safeOrder(String order) {
        return "ASC".equalsIgnoreCase(order) ? "ASC" : "DES";
    }

    /**
     * 构造最近 N 分钟的 GraphQL Duration 字面量（分钟步长）。
     *
     * @param minutes 回溯分钟数
     * @return Duration 入参字面量
     */
    private String recentDuration(int minutes) {
        // OAP 限制 readMetricsValues 的跨度不超过 500 分钟，这里统一收敛到 480 分钟
        int span = Math.max(1, Math.min(minutes, 480));
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusMinutes(span);
        String startText = start.format(MINUTE_FORMAT);
        String endText = now.format(MINUTE_FORMAT);
        return "{start: \"" + startText + "\", end: \"" + endText + "\", step: MINUTE}";
    }

    /**
     * 执行 GraphQL 查询并按点分路径提取数组。
     *
     * @param query GraphQL 查询语句
     * @param path  data 下目标数组的点分路径，例如 {@code getAllServices}
     * @return 数组元素转成的 Map 列表；任何异常均返回空列表
     */
    private List<Map<String, Object>> executeList(String query, String path) {
        JsonNode data = executeData(query);
        if (data == null) {
            return List.of();
        }
        JsonNode node = data;
        for (String segment : path.split("\\.")) {
            node = node.path(segment);
        }
        if (!node.isArray()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (JsonNode item : node) {
            // 使用 Jackson 把任意结构节点转为通用 Map，保持字段稳定
            result.add(objectMapper.convertValue(item, new TypeReference<Map<String, Object>>() {
            }));
        }
        return result;
    }

    /**
     * 执行 GraphQL 请求并返回 data 节点，同时维护组件健康状态。
     *
     * @param query GraphQL 查询语句
     * @return data 节点；OAP 不可用、返回错误或解析失败时返回 null
     */
    private JsonNode executeData(String query) {
        try {
            // 组装标准 GraphQL 请求体 {"query": "..."}
            String requestBody = objectMapper.writeValueAsString(Map.of("query", query));
            HttpRequest request = HttpRequest.newBuilder(URI.create(GRAPHQL_ENDPOINT))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                // 非 200 视为 OAP 不可用，记录 DOWN 但不影响调用方
                healthRegistry.markDown(COMPONENT, "OAP GraphQL 返回状态码 " + response.statusCode());
                return null;
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.has("errors") && !root.get("errors").isEmpty()) {
                // GraphQL 语义错误（如参数不合法）标记为降级，便于运维发现协议问题
                healthRegistry.markDegraded(COMPONENT, "OAP GraphQL 返回错误: " + root.get("errors"));
                return null;
            }
            JsonNode data = root.path("data");
            if (data.isMissingNode() || data.isNull()) {
                healthRegistry.markDegraded(COMPONENT, "OAP GraphQL 未返回 data");
                return null;
            }
            // 调用成功，刷新组件健康状态
            healthRegistry.markUp(COMPONENT);
            return data;
        } catch (InterruptedException e) {
            // 恢复中断标记，避免吞掉线程中断信号
            Thread.currentThread().interrupt();
            healthRegistry.markDown(COMPONENT, "OAP 调用被中断");
            return null;
        } catch (Exception e) {
            // 连接失败、超时或解析失败：记录 DOWN 并降级为空结果，不阻塞主流程
            log.warn("SkyWalking OAP 调用失败: {}", e.getMessage());
            healthRegistry.markDown(COMPONENT, "OAP 调用失败: " + e.getMessage());
            return null;
        }
    }

    /**
     * 构造当天全天的 GraphQL Duration 字面量。
     *
     * <p>OAP 11 的时间解析随 step 变化：MINUTE 步长接受 {@code yyyy-MM-dd HHmm}，
     * HOUR 步长接受 {@code yyyy-MM-dd HH}。为保证一天内的数据都能被覆盖，
     * 这里统一使用 MINUTE 步长 + 分钟级时间。</p>
     *
     * @param step 时间步长，本客户端固定传 MINUTE
     * @return GraphQL Duration 入参字面量
     */
    private String todayDuration(String step) {
        LocalDate day = LocalDate.now();
        // 分钟步长：起始 0000、结束 2359，覆盖当天全部数据
        if ("MINUTE".equals(step)) {
            String start = day.atTime(0, 0).format(MINUTE_FORMAT);
            String end = day.atTime(23, 59).format(MINUTE_FORMAT);
            return "{start: \"" + start + "\", end: \"" + end + "\", step: MINUTE}";
        }
        // 小时步长：起始 00、结束 23
        String start = day.atTime(0, 0).format(HOUR_FORMAT);
        String end = day.atTime(23, 0).format(HOUR_FORMAT);
        return "{start: \"" + start + "\", end: \"" + end + "\", step: " + step + "}";
    }

    /**
     * 转义 GraphQL 字符串中的双引号与反斜杠。
     *
     * @param value 原始字符串
     * @return 可安全嵌入 GraphQL 字符串字面量的内容
     */
    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
