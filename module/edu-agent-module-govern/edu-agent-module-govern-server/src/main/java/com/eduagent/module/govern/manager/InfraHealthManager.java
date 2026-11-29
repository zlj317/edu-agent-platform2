package com.eduagent.module.govern.manager;

import com.eduagent.framework.monitor.ComponentHealthRegistry;
import com.eduagent.module.govern.config.GovernProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * 基础设施健康管理器：对 MySQL、Redis、Nacos、SkyWalking、MinIO 做真实探活。
 *
 * <p>探活口径：</p>
 * <ul>
 *   <li>MySQL：从 {@link DataSource} 取连接并执行 {@code isValid}；</li>
 *   <li>Redis：发送 PING 命令，期待返回 PONG；</li>
 *   <li>Nacos：优先访问 {@code /nacos/actuator/health}（Nacos 3.x 可用），失败再尝试
 *       {@code /nacos/v1/auth/login} 账号密码登录；HTTP 200 视为可用；</li>
 *   <li>SkyWalking：向 OAP {@code /graphql} 发送最小查询，HTTP 200 视为可用；</li>
 *   <li>MinIO：TCP 端口连通性探活（不依赖额外 SDK）。</li>
 * </ul>
 * <p>结果缓存 {@code probe-cache-seconds} 秒，避免每个页面请求都阻塞在外部探测上；
 * 探测结果同时回写 {@link ComponentHealthRegistry}，供其他模块复用。</p>
 */
@Component
public class InfraHealthManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(InfraHealthManager.class);

    /** 探活组件名常量。 */
    public static final String MYSQL = "mysql";
    /** Redis 组件名。 */
    public static final String REDIS = "redis";
    /** Nacos 组件名。 */
    public static final String NACOS = "nacos";
    /** SkyWalking 组件名。 */
    public static final String SKYWALKING = "skywalking";
    /** MinIO 组件名。 */
    public static final String MINIO = "minio";

    /** 数据源。 */
    private final DataSource dataSource;

    /** Redis 字符串模板。 */
    private final StringRedisTemplate redisTemplate;

    /** 治理配置。 */
    private final GovernProperties properties;

    /** 组件健康注册表。 */
    private final ComponentHealthRegistry healthRegistry;

    /** HTTP 客户端（探活专用）。 */
    private final HttpClient httpClient;

    /** 最近一次探活结果的缓存时间戳。 */
    private volatile long cacheAt = 0L;

    /** 最近一次探活结果快照。 */
    private volatile Map<String, ProbeResult> cache = Map.of();

    /**
     * 构造函数。
     *
     * @param dataSource     数据源
     * @param redisTemplate  Redis 模板
     * @param properties     治理配置
     * @param healthRegistry 组件健康注册表
     */
    public InfraHealthManager(DataSource dataSource, StringRedisTemplate redisTemplate,
                              GovernProperties properties, ComponentHealthRegistry healthRegistry) {
        this.dataSource = dataSource;
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.healthRegistry = healthRegistry;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .build();
    }

    /**
     * 探测结果。
     *
     * @param component 组件名
     * @param up        是否可用
     * @param message   说明
     * @param latencyMs 探测耗时（毫秒）
     */
    public record ProbeResult(String component, boolean up, String message, long latencyMs) {
    }

    /**
     * 获取全部基础设施探活结果（带缓存）。
     *
     * @return 组件名 → 探活结果
     */
    public Map<String, ProbeResult> probes() {
        long now = System.currentTimeMillis();
        if (now - cacheAt < properties.getProbeCacheSeconds() * 1000L && !cache.isEmpty()) {
            return cache;
        }
        synchronized (this) {
            if (now - cacheAt < properties.getProbeCacheSeconds() * 1000L && !cache.isEmpty()) {
                return cache;
            }
            Map<String, ProbeResult> result = new LinkedHashMap<>();
            result.put(MYSQL, probe("mysql", this::probeMysql));
            result.put(REDIS, probe("redis", this::probeRedis));
            result.put(NACOS, probe("nacos", this::probeNacos));
            result.put(SKYWALKING, probe("skywalking", this::probeSkyWalking));
            result.put(MINIO, probe("minio", this::probeMinio));
            cache = result;
            cacheAt = now;
            return result;
        }
    }

    /**
     * 获取单个基础设施探活结果。
     *
     * @param component 组件名
     * @return 探活结果；未知组件返回 DOWN
     */
    public ProbeResult probe(String component) {
        ProbeResult result = probes().get(component);
        return result == null ? new ProbeResult(component, false, "未配置探活： " + component, 0) : result;
    }

    /**
     * 判断组件是否可用。
     *
     * @param component 组件名
     * @return true 表示可用
     */
    public boolean isUp(String component) {
        return probe(component).up();
    }

    /**
     * 通用探活包装：计时、异常兜底并回写健康注册表。
     *
     * @param component 组件名
     * @param action    实际探测逻辑
     * @return 探活结果
     */
    private ProbeResult probe(String component, ProbeAction action) {
        long start = System.currentTimeMillis();
        try {
            String message = action.run();
            long cost = System.currentTimeMillis() - start;
            healthRegistry.markUp(component);
            return new ProbeResult(component, true, message, cost);
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - start;
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            healthRegistry.markDown(component, message);
            log.debug("基础设施探活失败：{} - {}", component, message);
            return new ProbeResult(component, false, message, cost);
        }
    }

    /**
     * 探测 MySQL：取连接并校验有效性。
     *
     * @return 说明文本
     * @throws Exception 连接失败
     */
    private String probeMysql() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(Math.max(1, properties.getProbeTimeoutMillis() / 1000));
            if (!valid) {
                throw new IllegalStateException("连接校验失败");
            }
            return "jdbc 连接可用";
        }
    }

    /**
     * 探测 Redis：发送 PING。
     *
     * @return 说明文本
     */
    private String probeRedis() {
        try (RedisConnection connection = redisTemplate.getConnectionFactory().getConnection()) {
            String pong = connection.ping();
            if (!"PONG".equalsIgnoreCase(pong)) {
                throw new IllegalStateException("PING 返回 " + pong);
            }
            return "PING PONG";
        }
    }

    /**
     * 探测 Nacos 是否可用。
     *
     * <p>Nacos 3.x 已移除 v1 服务列表 OpenAPI，并拆分出独立控制台端口（本机 8847），
     * 因此健康检查改用服务端主端口（本机 8848）的 Actuator 健康端点；
     * 若该端点不存在，再退回账号密码登录接口验证。任一返回 200 即视为可用。</p>
     *
     * @return 说明文本
     */
    private String probeNacos() throws Exception {
        // 首选：服务端 Actuator 健康端点，返回 {"status":"UP"}
        HttpRequest health = HttpRequest.newBuilder(
                        URI.create(properties.getNacosUrl() + "/nacos/actuator/health"))
                .timeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .GET().build();
        HttpResponse<String> healthResponse = httpClient.send(health,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (healthResponse.statusCode() == 200 && healthResponse.body().contains("UP")) {
            return "Nacos 服务端可用（控制台 " + properties.getNacosConsoleUrl() + "）";
        }
        // 兜底：账号密码登录接口，验证鉴权链路与账号可用性
        String form = "username=" + properties.getNacosUsername()
                + "&password=" + properties.getNacosPassword();
        HttpRequest login = HttpRequest.newBuilder(
                        URI.create(properties.getNacosUrl() + "/nacos/v1/auth/login"))
                .timeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> loginResponse = httpClient.send(login,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (loginResponse.statusCode() != 200) {
            throw new IllegalStateException("Nacos 健康端点 " + healthResponse.statusCode()
                    + "，登录接口 " + loginResponse.statusCode());
        }
        return "Nacos 登录校验通过（控制台 " + properties.getNacosConsoleUrl() + "）";
    }

    /**
     * 探测 SkyWalking OAP GraphQL。
     *
     * <p>OAP 11 已移除旧版 {@code queryServices} 字段，这里改用轻量的 {@code version}
     * 查询（返回 OAP 版本号），HTTP 200 即视为可用。</p>
     *
     * @return 说明文本
     */
    private String probeSkyWalking() throws Exception {
        String body = "{\"query\":\"query { version }\"}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.getSkywalkingUrl()))
                .timeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IllegalStateException("OAP 返回状态码 " + response.statusCode());
        }
        return "OAP GraphQL 可用";
    }

    /**
     * 探测 MinIO 端口连通性。
     *
     * @return 说明文本
     */
    private String probeMinio() throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(properties.getMinioHost(), properties.getMinioPort()),
                    properties.getProbeTimeoutMillis());
            return "TCP " + properties.getMinioHost() + ":" + properties.getMinioPort() + " 可连接";
        }
    }

    /**
     * 读取 Redis 缓存统计（命中、未命中、键数量）。
     *
     * <p>Redis 不可用时全部返回 0，不伪造数据。</p>
     *
     * @return 统计 Map
     */
    public Map<String, Object> redisStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        long hits = 0;
        long misses = 0;
        long entries = 0;
        try (RedisConnection connection = redisTemplate.getConnectionFactory().getConnection()) {
            Properties info = connection.serverCommands().info("stats");
            if (info != null) {
                hits = parseLong(info.getProperty("keyspace_hits"));
                misses = parseLong(info.getProperty("keyspace_misses"));
            }
            entries = connection.serverCommands().dbSize();
        } catch (Exception e) {
            log.debug("读取 Redis 统计失败：{}", e.getMessage());
        }
        long total = hits + misses;
        stats.put("hits", hits);
        stats.put("misses", misses);
        stats.put("entries", entries);
        stats.put("hitRate", total == 0 ? 0.0 : Math.round(hits * 1000.0 / total) / 10.0);
        return stats;
    }

    /**
     * 安全解析长整型。
     *
     * @param value 字符串值
     * @return 解析结果；失败返回 0
     */
    private long parseLong(String value) {
        try {
            return value == null ? 0L : Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /**
     * 探活动作函数式接口。
     */
    @FunctionalInterface
    private interface ProbeAction {

        /**
         * 执行探测。
         *
         * @return 说明文本
         * @throws Exception 探测失败
         */
        String run() throws Exception;
    }
}
