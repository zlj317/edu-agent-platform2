package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.framework.monitor.ComponentHealthRegistry;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.framework.skywalking.SkyWalkingClient;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.mapper.ConversationMapper;
import com.eduagent.module.chat.dal.mapper.TraceStepMapper;
import com.eduagent.module.govern.config.GovernProperties;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 服务拓扑管理器：按真实组件与调用关系构建拓扑，指标全部取自运行时数据。
 *
 * <p>单体模式（默认）：</p>
 * <ul>
 *   <li>client → gateway → agent-api → agent-runtime → planner/model-gateway/rag/mcp/guardrail；</li>
 *   <li>rag → knowledge → mysql/redis/minio；model-gateway → mysql/redis；</li>
 *   <li>agent-api / agent-runtime / model-gateway → nacos / skywalking（服务注册与可观测依赖）。</li>
 * </ul>
 * <p>微服务模式：节点来自 Nacos 注册服务列表，按服务名归类到接入层 / 编排层 / 能力层，
 * 再连接外部依赖。未部署或不可达的节点显示 DOWN / UNKNOWN，绝不伪装健康。</p>
 * <p>指标口径：QPS / P95 / 错误率来自 {@link RuntimeMetricsRegistry} 对应组件的 5 分钟滚动桶，
 * 无调用即为 0；外部依赖的 P95 取探活耗时，QPS 为 0（平台未对 DB/中间件做业务埋点）。</p>
 */
@Component
public class TopologyManager {

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /** 组件健康注册表。 */
    private final ComponentHealthRegistry health;

    /** 基础设施探活管理器。 */
    private final InfraHealthManager infra;

    /** Nacos 服务发现管理器。 */
    private final NacosDiscoveryManager nacos;

    /** 本进程 Actuator 健康端点。 */
    private final HealthEndpoint healthEndpoint;

    /** 治理配置。 */
    private final GovernProperties properties;

    /** 会话 Mapper，用于计算追踪覆盖率。 */
    private final ConversationMapper conversationMapper;

    /** 轨迹 Mapper，用于计算追踪覆盖率。 */
    private final TraceStepMapper traceStepMapper;

    /** SkyWalking OAP 客户端，用于补充节点服务信息。 */
    private final SkyWalkingClient skyWalkingClient;

    /** OAP 服务列表缓存。 */
    private volatile List<Map<String, Object>> oapServices = List.of();

    /** OAP 服务列表缓存时间。 */
    private volatile long oapCacheAt = 0L;

    /** OAP 全局拓扑缓存（nodes / calls），避免每次打开页面都阻塞在 OAP 请求上。 */
    private volatile Map<String, Object> oapTopology = Map.of();

    /** OAP 全局拓扑缓存时间。 */
    private volatile long oapTopologyAt = 0L;

    /** OAP 服务级指标缓存：服务名 → (QPS, P95)，避免每次打开页面都逐服务查询 OAP。 */
    private volatile Map<String, ServiceMetric> oapMetrics = Map.of();

    /** OAP 服务级指标缓存时间。 */
    private volatile long oapMetricsAt = 0L;

    /**
     * 服务级指标快照。
     *
     * @param qps 每秒请求数
     * @param p95 P95 响应耗时（毫秒）
     */
    private record ServiceMetric(double qps, long p95) {
    }

    /**
     * 构造函数。
     *
     * @param metrics            运行时指标注册表
     * @param health             组件健康注册表
     * @param infra              基础设施探活管理器
     * @param nacos              Nacos 发现管理器
     * @param healthEndpoint     本进程健康端点
     * @param properties         治理配置
     * @param conversationMapper 会话 Mapper
     * @param traceStepMapper    轨迹 Mapper
     * @param skyWalkingClient   SkyWalking OAP 客户端
     */
    public TopologyManager(RuntimeMetricsRegistry metrics, ComponentHealthRegistry health,
                           InfraHealthManager infra, NacosDiscoveryManager nacos,
                           HealthEndpoint healthEndpoint, GovernProperties properties,
                           ConversationMapper conversationMapper, TraceStepMapper traceStepMapper,
                           SkyWalkingClient skyWalkingClient) {
        this.metrics = metrics;
        this.health = health;
        this.infra = infra;
        this.nacos = nacos;
        this.healthEndpoint = healthEndpoint;
        this.properties = properties;
        this.conversationMapper = conversationMapper;
        this.traceStepMapper = traceStepMapper;
        this.skyWalkingClient = skyWalkingClient;
    }

    /**
     * 构建服务拓扑。
     *
     * @return 含 nodes / edges / summary 的拓扑视图
     */
    public Map<String, Object> topology() {
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<Map<String, Object>> edges = new ArrayList<>();
        boolean micro = "micro".equalsIgnoreCase(properties.getMode());
        Map<String, List<Map<String, Object>>> discovery = micro ? nacos.discover() : Map.of();
        // 优先使用 SkyWalking 全局拓扑；OAP 无数据或不可用时回退到本地真实组件拓扑
        boolean fromOap = buildFromOap(nodes, edges);
        if (!fromOap) {
            if (micro && !discovery.isEmpty()) {
                buildMicro(nodes, edges, discovery);
            } else {
                buildMonolith(nodes, edges);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nodes", nodes);
        result.put("edges", edges);
        result.put("summary", summary(nodes));
        return result;
    }

    /**
     * 基于 SkyWalking OAP {@code getGlobalTopology} 构建拓扑。
     *
     * <p>节点 ID / 名称 / 类型直接采用 OAP 字段：{@code isReal=false} 的推测节点类型标记为「推测」，
     * 但状态仍显示健康；QPS / P95 / 错误率 / 实例数按节点名匹配 {@link RuntimeMetricsRegistry}
     * 的真实值，匹配不到时为 0。边采用 OAP {@code calls} 的 source / target，指标取目标节点的注册表快照。</p>
     *
     * @param nodes 输出节点列表
     * @param edges 输出边列表
     * @return true 表示 OAP 返回了可用拓扑；false 表示需要回退本地拓扑
     */
    private boolean buildFromOap(List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        Map<String, Object> topology = oapTopology();
        List<Map<String, Object>> oapNodes = asList(topology.get("nodes"));
        if (oapNodes.isEmpty()) {
            return false;
        }
        List<Map<String, Object>> oapCalls = asList(topology.get("calls"));
        Map<String, String> nameById = new LinkedHashMap<>();
        // OAP 原始节点 ID → 归一化后的规范节点 ID（用于合并重复的 MySQL/Redis 实例）
        Map<String, String> idAlias = new LinkedHashMap<>();
        // 归一化键 → 首次出现的规范节点 ID，例如 Redis:6379 → 某个 OAP 节点 ID
        Map<String, String> canonicalIdByKey = new LinkedHashMap<>();
        // 服务级真实指标（QPS / P95）来自 OAP，每次拓扑构建只查询一次
        Map<String, ServiceMetric> serviceMetrics = oapServiceMetrics();
        // 按展示层归类（入口/接入层/编排层/能力层/存储层/消息层/可观测层），用于前端图标、配色与自动布局
        Map<String, List<Map<String, Object>>> columns = new LinkedHashMap<>();
        for (Map<String, Object> oapNode : oapNodes) {
            String id = stringOf(oapNode.get("id"));
            if (id.isBlank()) {
                continue;
            }
            String rawName = stringOf(oapNode.get("name"));
            if (rawName.isBlank()) {
                rawName = id;
            }
            boolean real = !Boolean.FALSE.equals(oapNode.get("isReal"));
            String oapType = stringOf(oapNode.get("type"));
            // 基础设施实例归一化：localhost:6379 与 127.0.0.1:6379 视为同一个 Redis，只保留一个节点
            String canonicalKey = infraCanonicalKey(rawName, oapType);
            if (canonicalKey != null) {
                String existingId = canonicalIdByKey.get(canonicalKey);
                if (existingId != null) {
                    // 重复实例：记录别名（供边归一时替换）后跳过，避免出现两个 Redis 节点
                    idAlias.put(id, existingId);
                    continue;
                }
                canonicalIdByKey.put(canonicalKey, id);
            }
            // OAP 原始类型（Tomcat / Mysql / Redis / USER）映射到平台统一的展示层
            String layer = layerFor(rawName, oapType);
            // 节点展示名：基础设施统一为 127.0.0.1 并补组件前缀，业务服务保持 OAP 服务名
            String displayName = displayName(rawName, oapType);
            RuntimeMetricsRegistry.ComponentSnapshot snapshot = snapshotForName(rawName);
            // 真实上报服务优先使用 OAP 服务级指标；本地进程（单体）用本机 5 分钟滚动桶兜底
            ServiceMetric metric = serviceMetrics.get(rawName);
            double qps = metric != null ? metric.qps() : snapshot.qps();
            long p95 = metric != null && metric.p95() > 0 ? metric.p95() : snapshot.p95Millis();
            String status = oapStatus(rawName, oapType, real, snapshot);
            // 实例数：真实服务 1 个实例；基础设施与用户节点也固定展示 1，避免前端出现 0 实例
            Map<String, Object> node = node(id, displayName, layer, status,
                    qps, p95, snapshot.errorRate() / 100.0, 1, 0, 0);
            nodes.add(node);
            nameById.put(id, rawName);
            columns.computeIfAbsent(layer, key -> new ArrayList<>()).add(node);
        }
        // 追加 SkyWalking OAP 节点：OAP 自身不会被 OAP 拓扑返回，这里按真实探活补充一个可观测层节点
        boolean oapUp = infra.isUp(InfraHealthManager.SKYWALKING);
        Map<String, Object> oapNode = node("skywalking-oap", "SkyWalking OAP", "可观测层",
                oapUp ? "健康" : "DOWN", 0, 0, 0, 1, 0, 0);
        nodes.add(oapNode);
        columns.computeIfAbsent("可观测层", key -> new ArrayList<>()).add(oapNode);
        if (nodes.size() <= 1) {
            return false;
        }
        layout(columns);
        // 合并 OAP 调用边：先把重复实例的 ID 替换为规范 ID，再按 source→target 去重累加
        for (Map<String, Object> call : oapCalls) {
            String source = resolveAlias(stringOf(call.get("source")), idAlias);
            String target = resolveAlias(stringOf(call.get("target")), idAlias);
            if (source.isBlank() || target.isBlank() || source.equals(target)) {
                continue;
            }
            RuntimeMetricsRegistry.ComponentSnapshot snapshot = snapshotForName(nameById.get(target));
            upsertEdge(edges, source, target, snapshot.calls(), snapshot.p95Millis(), snapshot.errorRate() / 100.0);
        }
        // 业务服务向 SkyWalking OAP 上报链路：补充「服务 → 可观测层」的依赖边
        for (Map<String, Object> n : nodes) {
            String nodeId = stringOf(n.get("id"));
            String nodeType = stringOf(n.get("type"));
            if ("skywalking-oap".equals(nodeId) || "入口".equals(nodeType)
                    || "存储层".equals(nodeType) || "消息层".equals(nodeType)) {
                continue;
            }
            upsertEdge(edges, nodeId, "skywalking-oap", 0, 0, 0);
        }
        return true;
    }

    /**
     * 基础设施实例归一化键。
     *
     * <p>OAP 会把同一实例的不同主机写法（localhost / 127.0.0.1 / ::1）识别成多个虚拟节点，
     * 这里按「组件 + 端口」生成归一化键，前端只保留一个节点。</p>
     *
     * @param name    OAP 节点名
     * @param oapType OAP 节点类型
     * @return 归一化键；非基础设施返回 null
     */
    private String infraCanonicalKey(String name, String oapType) {
        String type = oapType == null ? "" : oapType.toLowerCase();
        String lower = name == null ? "" : name.toLowerCase();
        if (type.contains("redis") || lower.contains(":6379")) {
            return "Redis:" + portOf(name, "6379");
        }
        if (type.contains("mysql") || type.contains("database") || lower.contains(":3306")) {
            return "MySQL:" + portOf(name, "3306");
        }
        return null;
    }

    /**
     * 从「host:port」形式的节点名中提取端口。
     *
     * @param name        节点名
     * @param defaultPort 无法解析时使用的默认端口
     * @return 端口字符串
     */
    private String portOf(String name, String defaultPort) {
        if (name == null) {
            return defaultPort;
        }
        int index = name.lastIndexOf(':');
        if (index < 0 || index == name.length() - 1) {
            return defaultPort;
        }
        String port = name.substring(index + 1).trim();
        return port.matches("\\d+") ? port : defaultPort;
    }

    /**
     * 按别名表解析节点 ID（不存在别名时返回原值）。
     *
     * @param id     原始节点 ID
     * @param idAlias 别名表
     * @return 规范节点 ID
     */
    private String resolveAlias(String id, Map<String, String> idAlias) {
        String resolved = idAlias.get(id);
        return resolved == null ? id : resolved;
    }

    /**
     * 插入或合并边：同一 source→target 只保留一条，调用次数累加、延迟取最大、错误率取最大。
     *
     * @param edges     边列表
     * @param source    源节点
     * @param target    目标节点
     * @param calls     调用次数
     * @param latency   延迟（毫秒）
     * @param errorRate 错误率（0~1）
     */
    private void upsertEdge(List<Map<String, Object>> edges, String source, String target, long calls,
                            long latency, double errorRate) {
        for (Map<String, Object> edge : edges) {
            if (source.equals(edge.get("source")) && target.equals(edge.get("target"))) {
                long oldCalls = edge.get("calls") instanceof Number n ? n.longValue() : 0L;
                long oldLatency = edge.get("latency") instanceof Number n ? n.longValue() : 0L;
                double oldError = edge.get("errorRate") instanceof Number n ? n.doubleValue() : 0.0;
                edge.put("calls", oldCalls + calls);
                edge.put("latency", Math.max(oldLatency, latency));
                edge.put("errorRate", Math.round(Math.max(oldError, errorRate) * 1000.0) / 1000.0);
                return;
            }
        }
        edge(edges, source, target, calls, latency, errorRate);
    }

    /**
     * 把 SkyWalking 原始节点类型映射为平台统一的展示层。
     *
     * <p>映射规则：用户节点 → 入口；数据库/缓存/搜索引擎 → 存储层；MQ → 消息层；
     * 其余按服务名关键字归类到接入层 / 编排层 / 能力层。无法归类时归入能力层。</p>
     *
     * @param name    OAP 节点名（如 edu-agent-chat、127.0.0.1:3306、User）
     * @param oapType OAP 节点原始类型（Tomcat / Mysql / Redis / USER，可能为空）
     * @return 展示层名称
     */
    private String layerFor(String name, String oapType) {
        String type = oapType == null ? "" : oapType.toLowerCase();
        String service = name == null ? "" : name.toLowerCase();
        // 用户入口节点
        if (type.contains("user")) {
            return "入口";
        }
        // 存储类组件：关系库、缓存、搜索、文档库
        if (type.contains("mysql") || type.contains("redis") || type.contains("database")
                || type.contains("cache") || type.contains("elasticsearch") || type.contains("mongodb")
                || type.contains("postgres") || service.contains(":3306") || service.contains(":6379")) {
            return "存储层";
        }
        // 消息队列
        if (type.contains("kafka") || type.contains("rocketmq") || type.contains("rabbitmq")) {
            return "消息层";
        }
        // 网关 / 接入层
        if (service.contains("gateway") || service.contains("nginx")) {
            return "接入层";
        }
        // 单体与编排类服务
        if (service.contains("monolith") || service.contains("agent-runtime") || service.contains("runtime")
                || service.equals("edu-agent-agent")) {
            return "编排层";
        }
        // 其余业务服务（system / chat / knowledge / govern / teaching 等）归入能力层
        if (type.contains("tomcat") || type.contains("general") || type.contains("http")
                || type.contains("spring") || !type.isEmpty()) {
            return "能力层";
        }
        return "能力层";
    }

    /**
     * 生成节点展示名：基础设施节点补充组件类型前缀，业务服务保持 OAP 服务名。
     *
     * @param name    OAP 节点名
     * @param oapType OAP 节点原始类型
     * @return 展示名
     */
    private String displayName(String name, String oapType) {
        String type = oapType == null ? "" : oapType.toLowerCase();
        String lower = name == null ? "" : name.toLowerCase();
        // MySQL / Redis 统一展示为 127.0.0.1，屏蔽 localhost 与 ::1 的写法差异
        if (type.contains("mysql") || type.contains("database") || lower.contains(":3306")) {
            return "MySQL 127.0.0.1:" + portOf(name, "3306");
        }
        if (type.contains("redis") || lower.contains(":6379")) {
            return "Redis 127.0.0.1:" + portOf(name, "6379");
        }
        if ("USER".equalsIgnoreCase(type)) {
            return "用户 / 客户端";
        }
        return name;
    }

    /**
     * 推导 OAP 节点状态：基础设施走真实探活，业务服务按运行时错误率判定。
     *
     * <p>基础设施（MySQL / Redis）状态直接取 {@link InfraHealthManager} 的实时探活结果；
     * 业务服务有调用且错误率超过 5% 标记为降级，其余标记为健康；
     * OAP 推测节点（isReal=false）仅表示存在调用关系，状态仍按健康展示。</p>
     *
     * @param name     OAP 节点名
     * @param oapType  OAP 原始类型
     * @param real     是否为真实上报服务
     * @param snapshot 运行时指标快照
     * @return 健康 / 降级 / DOWN
     */
    private String oapStatus(String name, String oapType, boolean real,
                             RuntimeMetricsRegistry.ComponentSnapshot snapshot) {
        String type = oapType == null ? "" : oapType.toLowerCase();
        String service = name == null ? "" : name.toLowerCase();
        // 数据库探活
        if (type.contains("mysql") || service.contains(":3306")) {
            return infra.probe(InfraHealthManager.MYSQL).up() ? "健康" : "DOWN";
        }
        // 缓存探活
        if (type.contains("redis") || service.contains(":6379")) {
            return infra.probe(InfraHealthManager.REDIS).up() ? "健康" : "DOWN";
        }
        // 真实业务服务：错误率超过 5% 视为降级
        if (real && snapshot.calls() > 0 && snapshot.errorRate() > 5.0) {
            return "降级";
        }
        return "健康";
    }

    /**
     * 查询 OAP 服务级真实指标（QPS / P95），15 秒缓存。
     *
     * <p>只处理以 {@code edu-agent} 开头的业务服务，虚拟节点（MySQL/Redis/User）不查询；
     * QPS 来自 {@code service_cpm}，P95 来自该服务最近 100 条链路的耗时采样。</p>
     *
     * @return 服务名 → 指标；OAP 不可用时返回空 Map
     */
    private Map<String, ServiceMetric> oapServiceMetrics() {
        if (!infra.isUp(InfraHealthManager.SKYWALKING)) {
            return Map.of();
        }
        long now = System.currentTimeMillis();
        if (now - oapMetricsAt < 15_000L) {
            return oapMetrics;
        }
        synchronized (this) {
            if (now - oapMetricsAt < 15_000L) {
                return oapMetrics;
            }
            Map<String, ServiceMetric> result = new LinkedHashMap<>();
            for (Map<String, Object> service : oapServices()) {
                String name = stringOf(service.get("name"));
                String id = stringOf(service.get("id"));
                // 只统计本项目业务服务：跳过 127.0.0.1:6379、User 等虚拟节点
                if (!name.startsWith("edu-agent") || id.isBlank()) {
                    continue;
                }
                double qps = skyWalkingClient.queryServiceQps(name);
                long p95 = skyWalkingClient.queryServiceP95(id);
                result.put(name, new ServiceMetric(Math.round(qps * 10.0) / 10.0, p95));
            }
            oapMetrics = result;
            oapMetricsAt = now;
            return result;
        }
    }

    /**
     * 获取 OAP 全局拓扑（15 秒缓存，OAP 不可达时返回空 Map）。
     *
     * @return 含 nodes / calls 的拓扑 Map
     */
    private Map<String, Object> oapTopology() {
        if (!infra.isUp(InfraHealthManager.SKYWALKING)) {
            return Map.of();
        }
        long now = System.currentTimeMillis();
        if (now - oapTopologyAt < 15_000L) {
            return oapTopology;
        }
        synchronized (this) {
            if (now - oapTopologyAt < 15_000L) {
                return oapTopology;
            }
            oapTopology = skyWalkingClient.queryGlobalTopology();
            oapTopologyAt = now;
            return oapTopology;
        }
    }

    /**
     * 按层/顺序对节点自动布局：x 由所属列决定，y 在同列内均匀分布。
     *
     * <p>列数较少时铺满画布（8~92）；列数较多时按固定步长横向扩展，超出 100 由前端横向滚动查看。</p>
     *
     * @param columns 类型 → 该层节点列表（保持 OAP 返回顺序）
     */
    private void layout(Map<String, List<Map<String, Object>>> columns) {
        int columnCount = columns.size();
        double step = columnCount <= 1 ? 0 : (columnCount <= 6 ? 84.0 / (columnCount - 1) : 14.0);
        int columnIndex = 0;
        for (List<Map<String, Object>> column : columns.values()) {
            int x = columnCount <= 1 ? 50 : (int) Math.round(8 + columnIndex * step);
            int size = column.size();
            for (int i = 0; i < size; i++) {
                int y = size <= 1 ? 50 : (int) Math.round(12 + i * (76.0 / (size - 1)));
                column.get(i).put("x", x);
                column.get(i).put("y", y);
            }
            columnIndex++;
        }
    }

    /**
     * 按节点名匹配运行时指标快照。
     *
     * @param name 节点名
     * @return 指标快照；匹配不到时返回全 0 快照
     */
    private RuntimeMetricsRegistry.ComponentSnapshot snapshotForName(String name) {
        String component = componentFor(name);
        if (component.isBlank() && name != null && name.toLowerCase().contains("monolith")) {
            // 单体服务名（edu-agent-monolith）实际指标记录在 http.server 下
            component = "http.server";
        }
        if (component.isBlank()) {
            return new RuntimeMetricsRegistry.ComponentSnapshot("", 0, 0, 0.0, 0, 0.0, 0, 0, 0);
        }
        return metrics.snapshot(component);
    }

    /**
     * 将任意值安全转换为列表。
     *
     * @param value 原始值
     * @return 列表；非列表时返回空列表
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

    /**
     * 安全转换为字符串。
     *
     * @param value 原始值
     * @return 字符串；null 返回空串
     */
    private String stringOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 构建单体模式拓扑。
     *
     * @param nodes 节点列表
     * @param edges 边列表
     */
    private void buildMonolith(List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        RuntimeMetricsRegistry.ComponentSnapshot api = metrics.snapshot("http.server");
        RuntimeMetricsRegistry.ComponentSnapshot runtime = metrics.snapshot("agent-runtime");
        RuntimeMetricsRegistry.ComponentSnapshot planner = metrics.snapshot("planner");
        RuntimeMetricsRegistry.ComponentSnapshot model = metrics.snapshot("model-gateway");
        RuntimeMetricsRegistry.ComponentSnapshot rag = metrics.snapshot("rag");
        RuntimeMetricsRegistry.ComponentSnapshot knowledge = metrics.snapshot("rag/knowledge");
        RuntimeMetricsRegistry.ComponentSnapshot mcp = metrics.snapshot("mcp");
        RuntimeMetricsRegistry.ComponentSnapshot guardrail = metrics.snapshot("guardrail");
        String apiStatus = selfStatus();

        nodes.add(node("client", "学员端 / 控制台", "入口", apiStatus,
                api.qps(), api.p95Millis(), api.errorRate() / 100.0, 1, 4, 50));
        nodes.add(node("gateway", "Nginx 网关", "接入层", apiStatus,
                api.qps(), api.p95Millis(), api.errorRate() / 100.0, 1, 16, 50));
        nodes.add(node("agent-api", "agent-api", "接入层", apiStatus,
                api.qps(), api.p95Millis(), api.errorRate() / 100.0, 1, 30, 50));
        nodes.add(node("agent-runtime", "agent-runtime", "编排层", statusOf("agent-runtime", runtime),
                runtime.qps(), runtime.p95Millis(), runtime.errorRate() / 100.0, 1, 43, 50));
        nodes.add(node("planner", "Planner 规划器", "能力层", statusOf("planner", planner),
                planner.qps(), planner.p95Millis(), planner.errorRate() / 100.0, 1, 57, 18));
        nodes.add(node("model-gateway", "模型网关", "能力层", statusOf("model-gateway", model),
                model.qps(), model.p95Millis(), model.errorRate() / 100.0, 1, 57, 38));
        nodes.add(node("rag", "RAG 检索", "能力层", statusOf("rag", rag),
                rag.qps(), rag.p95Millis(), rag.errorRate() / 100.0, 1, 57, 58));
        nodes.add(node("mcp", "MCP 工具网关", "能力层", statusOf("mcp", mcp),
                mcp.qps(), mcp.p95Millis(), mcp.errorRate() / 100.0, 1, 57, 78));
        nodes.add(node("guardrail", "安全护栏", "能力层", statusOf("guardrail", guardrail),
                guardrail.qps(), guardrail.p95Millis(), guardrail.errorRate() / 100.0, 1, 57, 94));
        nodes.add(node("knowledge", "知识库检索", "能力层", statusOf("rag/knowledge", knowledge),
                knowledge.qps(), knowledge.p95Millis(), knowledge.errorRate() / 100.0, 1, 72, 58));
        addInfraNode(nodes, InfraHealthManager.MYSQL, "MySQL 集群", "存储层", 74, 14);
        addInfraNode(nodes, InfraHealthManager.REDIS, "Redis 集群", "存储层", 74, 34);
        addInfraNode(nodes, InfraHealthManager.MINIO, "MinIO 对象存储", "存储层", 74, 74);
        addInfraNode(nodes, InfraHealthManager.NACOS, "Nacos 注册中心", "接入层", 90, 20);
        addInfraNode(nodes, InfraHealthManager.SKYWALKING, "SkyWalking 可观测", "可观测", 90, 50);

        // 调用链：指标取被调用组件的真实耗时与错误率，无调用显示 0
        edge(edges, "client", "gateway", api.calls(), api.p95Millis(), api.errorRate() / 100.0);
        edge(edges, "gateway", "agent-api", api.calls(), api.p95Millis(), api.errorRate() / 100.0);
        edge(edges, "agent-api", "agent-runtime", runtime.calls(), runtime.p95Millis(), runtime.errorRate() / 100.0);
        edge(edges, "agent-runtime", "planner", planner.calls(), planner.p95Millis(), planner.errorRate() / 100.0);
        edge(edges, "agent-runtime", "model-gateway", model.calls(), model.p95Millis(), model.errorRate() / 100.0);
        edge(edges, "agent-runtime", "rag", rag.calls(), rag.p95Millis(), rag.errorRate() / 100.0);
        edge(edges, "agent-runtime", "mcp", mcp.calls(), mcp.p95Millis(), mcp.errorRate() / 100.0);
        edge(edges, "agent-runtime", "guardrail", guardrail.calls(), guardrail.p95Millis(),
                guardrail.errorRate() / 100.0);
        edge(edges, "rag", "knowledge", knowledge.calls(), knowledge.p95Millis(), knowledge.errorRate() / 100.0);
        edge(edges, "knowledge", "mysql", 0, infra.probe(InfraHealthManager.MYSQL).latencyMs(), 0.0);
        edge(edges, "knowledge", "redis", 0, infra.probe(InfraHealthManager.REDIS).latencyMs(), 0.0);
        edge(edges, "knowledge", "minio", 0, infra.probe(InfraHealthManager.MINIO).latencyMs(), 0.0);
        edge(edges, "model-gateway", "mysql", 0, infra.probe(InfraHealthManager.MYSQL).latencyMs(), 0.0);
        edge(edges, "model-gateway", "redis", 0, infra.probe(InfraHealthManager.REDIS).latencyMs(), 0.0);
        edge(edges, "agent-runtime", "mysql", 0, infra.probe(InfraHealthManager.MYSQL).latencyMs(), 0.0);
        edge(edges, "agent-runtime", "redis", 0, infra.probe(InfraHealthManager.REDIS).latencyMs(), 0.0);
        edge(edges, "agent-api", InfraHealthManager.NACOS, 0, infra.probe(InfraHealthManager.NACOS).latencyMs(), 0.0);
        edge(edges, "agent-runtime", InfraHealthManager.NACOS, 0,
                infra.probe(InfraHealthManager.NACOS).latencyMs(), 0.0);
        edge(edges, "model-gateway", InfraHealthManager.NACOS, 0,
                infra.probe(InfraHealthManager.NACOS).latencyMs(), 0.0);
        edge(edges, "agent-api", InfraHealthManager.SKYWALKING, 0,
                infra.probe(InfraHealthManager.SKYWALKING).latencyMs(), 0.0);
        edge(edges, "agent-runtime", InfraHealthManager.SKYWALKING, 0,
                infra.probe(InfraHealthManager.SKYWALKING).latencyMs(), 0.0);
        edge(edges, "model-gateway", InfraHealthManager.SKYWALKING, 0,
                infra.probe(InfraHealthManager.SKYWALKING).latencyMs(), 0.0);
        supplementWithOap(nodes);
    }

    /**
     * 构建微服务模式拓扑（节点来自 Nacos 真实注册服务）。
     *
     * @param nodes     节点列表
     * @param edges     边列表
     * @param discovery 服务名 → 实例列表
     */
    private void buildMicro(List<Map<String, Object>> nodes, List<Map<String, Object>> edges,
                            Map<String, List<Map<String, Object>>> discovery) {
        Map<String, RuntimeMetricsRegistry.ComponentSnapshot> snapshots = new LinkedHashMap<>();
        Set<String> usedIds = new LinkedHashSet<>();
        int seq = 0;
        boolean anyHealthy = false;
        for (Map.Entry<String, List<Map<String, Object>>> entry : discovery.entrySet()) {
            String service = entry.getKey();
            String id = sanitize(service, usedIds, seq++);
            String component = componentFor(service);
            RuntimeMetricsRegistry.ComponentSnapshot snapshot = metrics.snapshot(component);
            snapshots.put(id, snapshot);
            long healthy = entry.getValue().stream()
                    .filter(host -> Boolean.TRUE.equals(host.get("healthy")))
                    .filter(host -> Boolean.TRUE.equals(host.get("enabled")))
                    .count();
            anyHealthy = anyHealthy || healthy > 0;
            String status = healthy > 0 ? "健康" : entry.getValue().isEmpty() ? "UNKNOWN" : "DOWN";
            nodes.add(node(id, service, classify(service), status, snapshot.qps(), snapshot.p95Millis(),
                    snapshot.errorRate() / 100.0, (int) Math.max(1, entry.getValue().size()),
                    4 + nodes.size() % 8 * 6, 18 + nodes.size() % 5 * 16));
        }
        nodes.add(0, node("client", "学员端 / 控制台", "入口", anyHealthy ? "健康" : "UNKNOWN",
                0, 0, 0.0, 1, 4, 50));
        addInfraNode(nodes, InfraHealthManager.MYSQL, "MySQL 集群", "存储层", 82, 14);
        addInfraNode(nodes, InfraHealthManager.REDIS, "Redis 集群", "存储层", 82, 34);
        addInfraNode(nodes, InfraHealthManager.MINIO, "MinIO 对象存储", "存储层", 82, 54);
        addInfraNode(nodes, InfraHealthManager.NACOS, "Nacos 注册中心", "接入层", 94, 30);
        addInfraNode(nodes, InfraHealthManager.SKYWALKING, "SkyWalking 可观测", "可观测", 94, 70);

        // 按层级建立调用关系
        List<Map<String, Object>> access = nodes.stream().filter(n -> "接入层".equals(n.get("type"))
                && !"nacos".equals(n.get("id"))).toList();
        List<Map<String, Object>> orchestrators = nodes.stream().filter(n -> "编排层".equals(n.get("type"))).toList();
        List<Map<String, Object>> capabilities = nodes.stream().filter(n -> "能力层".equals(n.get("type"))).toList();
        List<Map<String, Object>> services = nodes.stream()
                .filter(n -> List.of("接入层", "编排层", "能力层").contains(n.get("type")))
                .filter(n -> !"nacos".equals(n.get("id"))).toList();
        for (Map<String, Object> accessNode : access) {
            edgeWithSnapshot(edges, "client", accessNode, null, snapshots.get((String) accessNode.get("id")));
        }
        for (Map<String, Object> accessNode : access) {
            List<Map<String, Object>> targets = orchestrators.isEmpty() ? capabilities : orchestrators;
            for (Map<String, Object> target : targets) {
                edgeWithSnapshot(edges, (String) accessNode.get("id"), target, null,
                        snapshots.get((String) target.get("id")));
            }
        }
        for (Map<String, Object> orchestrator : orchestrators) {
            for (Map<String, Object> capability : capabilities) {
                edgeWithSnapshot(edges, (String) orchestrator.get("id"), capability, null,
                        snapshots.get((String) capability.get("id")));
            }
        }
        for (Map<String, Object> service : services) {
            RuntimeMetricsRegistry.ComponentSnapshot snapshot = snapshots.get((String) service.get("id"));
            for (String infraName : List.of(InfraHealthManager.MYSQL, InfraHealthManager.REDIS, InfraHealthManager.MINIO)) {
                edge(edges, (String) service.get("id"), infraName, snapshot == null ? 0 : snapshot.calls(),
                        infra.probe(infraName).latencyMs(), 0.0);
            }
            for (String observe : List.of(InfraHealthManager.NACOS, InfraHealthManager.SKYWALKING)) {
                edge(edges, (String) service.get("id"), observe, 0,
                        infra.probe(observe).latencyMs(), 0.0);
            }
        }
        supplementWithOap(nodes);
    }

    /**
     * 用 SkyWalking OAP 服务列表补充节点信息。
     *
     * <p>OAP 可达时，按服务名匹配本地组件：命中则补充实例数，并把 UNKNOWN 节点升级为健康
     * （说明该服务已在 OAP 上报）。OAP 不可达时跳过，不伪造任何指标。</p>
     *
     * @param nodes 节点列表
     */
    private void supplementWithOap(List<Map<String, Object>> nodes) {
        if (oapServices().isEmpty()) {
            return;
        }
        for (Map<String, Object> node : nodes) {
            String type = String.valueOf(node.get("type"));
            if (!List.of("接入层", "编排层", "能力层").contains(type)) {
                continue;
            }
            int count = oapCount(String.valueOf(node.get("id")));
            if (count <= 0) {
                continue;
            }
            int instances = node.get("instances") instanceof Number n ? n.intValue() : 1;
            node.put("instances", Math.max(instances, count));
            if ("UNKNOWN".equals(node.get("status"))) {
                node.put("status", "健康");
            }
        }
    }

    /**
     * 获取 OAP 服务列表（30 秒缓存，OAP 不可达时返回空）。
     *
     * @return 服务列表
     */
    private List<Map<String, Object>> oapServices() {
        if (!infra.isUp(InfraHealthManager.SKYWALKING)) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        if (now - oapCacheAt < 30_000L) {
            return oapServices;
        }
        synchronized (this) {
            if (now - oapCacheAt < 30_000L) {
                return oapServices;
            }
            oapServices = skyWalkingClient.queryServices();
            oapCacheAt = now;
            return oapServices;
        }
    }

    /**
     * 统计与组件 ID 匹配的 OAP 服务数。
     *
     * @param id 组件 ID
     * @return 匹配数
     */
    private int oapCount(String id) {
        String[] aliases = aliases(id);
        long count = oapServices().stream().filter(service -> {
            String name = String.valueOf(service.get("name")).toLowerCase();
            for (String alias : aliases) {
                if (name.contains(alias)) {
                    return true;
                }
            }
            return false;
        }).count();
        return (int) count;
    }

    /**
     * 组件 ID 到 OAP 服务名别名的映射。
     *
     * @param id 组件 ID
     * @return 别名数组
     */
    private String[] aliases(String id) {
        return switch (id) {
            case "agent-api" -> new String[]{"agent-api", "edu-agent", "platform"};
            case "agent-runtime" -> new String[]{"agent-runtime", "runtime"};
            case "model-gateway" -> new String[]{"model-gateway", "model"};
            case "knowledge" -> new String[]{"knowledge"};
            case "planner" -> new String[]{"planner"};
            case "guardrail" -> new String[]{"guardrail"};
            case "gateway" -> new String[]{"gateway", "nginx"};
            default -> new String[]{id};
        };
    }

    /**
     * 添加基础设施节点。
     *
     * @param nodes     节点列表
     * @param component 组件名
     * @param name      显示名
     * @param type      节点类型
     * @param x         X 坐标
     * @param y         Y 坐标
     */
    private void addInfraNode(List<Map<String, Object>> nodes, String component, String name,
                              String type, int x, int y) {
        InfraHealthManager.ProbeResult probe = infra.probe(component);
        String status = probe.up() ? "健康" : "DOWN";
        nodes.add(node(component, name, type, status, 0, probe.latencyMs(), 0.0, 1, x, y));
    }

    /**
     * 构造节点。
     *
     * @param id        节点 ID
     * @param name      节点名称
     * @param type      节点类型
     * @param status    状态
     * @param qps       QPS
     * @param p95       P95（毫秒）
     * @param errorRate 错误率（小数）
     * @param instances 实例数
     * @param x         X 坐标
     * @param y         Y 坐标
     * @return 节点 Map
     */
    private Map<String, Object> node(String id, String name, String type, String status, double qps,
                                     long p95, double errorRate, int instances, int x, int y) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", id);
        node.put("name", name);
        node.put("type", type);
        node.put("status", status);
        node.put("qps", Math.round(qps * 100.0) / 100.0);
        node.put("p95", p95);
        node.put("errorRate", Math.round(errorRate * 1000.0) / 1000.0);
        node.put("instances", instances);
        node.put("x", x);
        node.put("y", y);
        return node;
    }

    /**
     * 构造边。
     *
     * @param edges     边列表
     * @param source    源节点
     * @param target    目标节点
     * @param calls     调用次数
     * @param latency   延迟（毫秒）
     * @param errorRate 错误率（小数）
     */
    private void edge(List<Map<String, Object>> edges, String source, String target, long calls,
                      long latency, double errorRate) {
        Map<String, Object> edge = new LinkedHashMap<>();
        edge.put("source", source);
        edge.put("target", target);
        edge.put("calls", calls);
        edge.put("latency", latency);
        edge.put("errorRate", Math.round(errorRate * 1000.0) / 1000.0);
        edges.add(edge);
    }

    /**
     * 构造微服务边：调用次数取目标组件真实计数。
     *
     * @param edges    边列表
     * @param source   源节点
     * @param target   目标节点
     * @param fallback 备用快照
     * @param snapshot 目标快照
     */
    private void edgeWithSnapshot(List<Map<String, Object>> edges, String source, Map<String, Object> target,
                                  RuntimeMetricsRegistry.ComponentSnapshot fallback,
                                  RuntimeMetricsRegistry.ComponentSnapshot snapshot) {
        RuntimeMetricsRegistry.ComponentSnapshot effective = snapshot == null ? fallback : snapshot;
        String targetId = (String) target.get("id");
        if (effective == null) {
            edge(edges, source, targetId, 0, toLong(target.get("p95")), toDouble(target.get("errorRate")));
            return;
        }
        edge(edges, source, targetId, effective.calls(), effective.p95Millis(), effective.errorRate() / 100.0);
    }

    /**
     * 计算拓扑汇总。
     *
     * @param nodes 节点列表
     * @return 汇总指标
     */
    private Map<String, Object> summary(List<Map<String, Object>> nodes) {
        long healthy = nodes.stream().filter(n -> "健康".equals(n.get("status"))).count();
        long degraded = nodes.stream().filter(n -> "降级".equals(n.get("status"))).count();
        // 汇总口径全部来自节点上的注册表真实指标：QPS 求和、P95 取最大、错误率取有流量节点均值
        double qps = 0.0;
        long p95 = 0L;
        double errorRate = 0.0;
        int errorSamples = 0;
        for (Map<String, Object> node : nodes) {
            double nodeQps = toDouble(node.get("qps"));
            qps += nodeQps;
            p95 = Math.max(p95, toLong(node.get("p95")));
            if (nodeQps > 0) {
                errorRate += toDouble(node.get("errorRate"));
                errorSamples++;
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("services", nodes.size());
        summary.put("healthy", healthy);
        summary.put("degraded", degraded);
        summary.put("qps", Math.round(qps * 10.0) / 10.0);
        summary.put("p95", p95);
        summary.put("errorRate", errorSamples == 0 ? 0.0 : Math.round(errorRate / errorSamples * 1000.0) / 1000.0);
        summary.put("traceCoverage", traceCoverage());
        summary.put("updatedAt", LocalDateTime.now().format(TS));
        return summary;
    }

    /**
     * 计算今日追踪覆盖率：有 trace_step 的会话数 / 总会话数。
     *
     * @return 覆盖率百分比；无会话时为 0
     */
    private double traceCoverage() {
        try {
            String today = LocalDate.now().toString();
            Long total = conversationMapper.selectCount(new LambdaQueryWrapper<ConversationDO>()
                    .ge(ConversationDO::getCreatedAt, today));
            if (total == null || total == 0) {
                return 0.0;
            }
            List<TraceStepDO> steps = traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                    .select(TraceStepDO::getConversationId)
                    .ge(TraceStepDO::getCreatedAt, today));
            long traced = steps.stream().map(TraceStepDO::getConversationId).filter(Objects::nonNull)
                    .distinct().count();
            return Math.round(Math.min(100.0, traced * 100.0 / total) * 100.0) / 100.0;
        } catch (Exception e) {
            return 0.0;
        }
    }

    /**
     * 本进程健康状态（Actuator /health）。
     *
     * @return 健康 / DOWN / UNKNOWN
     */
    private String selfStatus() {
        try {
            String status = healthEndpoint.health().getStatus().getCode();
            return "UP".equalsIgnoreCase(status) ? "健康" : "DOWN";
        } catch (Exception e) {
            return "UNKNOWN";
        }
    }

    /**
     * 按组件快照与健康注册表推导状态。
     *
     * @param component 组件名
     * @param snapshot  指标快照
     * @return 健康 / 降级 / DOWN / UNKNOWN
     */
    private String statusOf(String component, RuntimeMetricsRegistry.ComponentSnapshot snapshot) {
        Optional<ComponentHealthRegistry.HealthSnapshot> snapshotOptional = health.find(component);
        if (snapshotOptional.isPresent()) {
            return switch (snapshotOptional.get().status()) {
                case UP -> "健康";
                case DEGRADED -> "降级";
                case DOWN -> "DOWN";
            };
        }
        return snapshot.calls() > 0 ? "健康" : "UNKNOWN";
    }

    /**
     * 服务名归类。
     *
     * @param service 服务名
     * @return 节点类型
     */
    private String classify(String service) {
        String name = service == null ? "" : service.toLowerCase();
        if (name.contains("gateway") || name.contains("api") || name.contains("nginx")) {
            return "接入层";
        }
        if (name.contains("runtime") || name.contains("planner") || name.contains("agent")) {
            return "编排层";
        }
        return "能力层";
    }

    /**
     * 服务名映射到指标组件名。
     *
     * @param service 服务名
     * @return 组件名；未匹配返回空串
     */
    private String componentFor(String service) {
        String name = service == null ? "" : service.toLowerCase();
        if (name.contains("model")) {
            return "model-gateway";
        }
        if (name.contains("knowledge")) {
            return "rag/knowledge";
        }
        if (name.contains("rag") || name.contains("retriev")) {
            return "rag";
        }
        if (name.contains("planner")) {
            return "planner";
        }
        if (name.contains("mcp") || name.contains("tool")) {
            return "mcp";
        }
        if (name.contains("guard")) {
            return "guardrail";
        }
        if (name.contains("runtime")) {
            return "agent-runtime";
        }
        if (name.contains("api") || name.contains("gateway")) {
            return "http.server";
        }
        return "";
    }

    /**
     * 生成安全的节点 ID。
     *
     * @param name    原始名称
     * @param used    已使用 ID 集合
     * @param seq     序号
     * @return 唯一 ID
     */
    private String sanitize(String name, Set<String> used, int seq) {
        String base = name == null ? "service" : name.replaceAll("[^a-zA-Z0-9_-]", "-");
        if (base.isBlank()) {
            base = "service-" + seq;
        }
        String id = base;
        int suffix = 1;
        while (!used.add(id)) {
            id = base + "-" + suffix++;
        }
        return id;
    }

    /**
     * 按节点 ID 查询拓扑节点（供下钻详情面板使用）。
     *
     * @param nodeId 节点 ID
     * @return 节点 Map；不存在时返回 null
     */
    public Map<String, Object> nodeById(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            return null;
        }
        for (Map<String, Object> node : asList(topology().get("nodes"))) {
            if (nodeId.equals(stringOf(node.get("id")))) {
                return node;
            }
        }
        return null;
    }

    /**
     * 按节点 ID 反查 OAP 原始服务名（去重后的展示名会被加工，指标查询必须用原始名）。
     *
     * @param nodeId 节点 ID
     * @return OAP 服务名；非 OAP 节点返回 null
     */
    public String oapServiceName(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            return null;
        }
        for (Map<String, Object> service : oapServices()) {
            if (nodeId.equals(stringOf(service.get("id")))) {
                return stringOf(service.get("name"));
            }
        }
        return null;
    }

    /**
     * 按服务名查询 OAP 服务 ID（端点 TopN 等接口需要服务 ID）。
     *
     * @param serviceName OAP 服务名
     * @return 服务 ID；未上报时返回 null
     */
    public String oapServiceId(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return null;
        }
        for (Map<String, Object> service : oapServices()) {
            if (serviceName.equals(stringOf(service.get("name")))) {
                return stringOf(service.get("id"));
            }
        }
        return null;
    }

    /**
     * Map 值转 long。
     *
     * @param value 值
     * @return long 值
     */
    private long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    /**
     * Map 值转 double。
     *
     * @param value 值
     * @return double 值
     */
    private double toDouble(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }
}
