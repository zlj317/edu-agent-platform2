package com.eduagent.module.govern.manager;

import com.eduagent.module.govern.config.GovernProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nacos 服务发现管理器：通过 OpenAPI 读取真实注册服务与实例健康状态。
 *
 * <p>使用 {@code /nacos/v1/ns/service/list} 获取服务名列表，再对每个服务调用
 * {@code /nacos/v1/ns/instance/list} 获取实例（healthy / enabled / ip / port）。
 * 微服务模式下拓扑节点由本管理器输出；Nacos 不可达时返回空集合，由调用方降级为 UNKNOWN。</p>
 */
@Component
public class NacosDiscoveryManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(NacosDiscoveryManager.class);

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;

    /** 治理配置。 */
    private final GovernProperties properties;

    /** HTTP 客户端。 */
    private final HttpClient httpClient;

    /** 最近一次服务列表缓存时间。 */
    private volatile long cacheAt = 0L;

    /** 最近一次服务列表缓存。 */
    private volatile List<String> services = List.of();

    /** Nacos 最近一次调用是否成功。 */
    private volatile boolean reachable = false;

    /**
     * 构造函数。
     *
     * @param objectMapper JSON 解析器
     * @param properties   治理配置
     */
    public NacosDiscoveryManager(ObjectMapper objectMapper, GovernProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .build();
    }

    /**
     * 获取 Nacos 注册服务名列表（带缓存）。
     *
     * @return 服务名列表；不可达时为空列表
     */
    public List<String> listServices() {
        long now = System.currentTimeMillis();
        if (now - cacheAt < properties.getProbeCacheSeconds() * 1000L) {
            return services;
        }
        synchronized (this) {
            if (now - cacheAt < properties.getProbeCacheSeconds() * 1000L) {
                return services;
            }
            List<String> result = new ArrayList<>();
            try {
                String url = properties.getNacosUrl()
                        + "/nacos/v1/ns/service/list?pageNo=1&pageSize=200&namespaceId=";
                JsonNode root = get(url);
                JsonNode doms = root.path("doms");
                if (doms.isArray()) {
                    for (JsonNode item : doms) {
                        result.add(item.asText());
                    }
                }
                reachable = true;
            } catch (Exception e) {
                reachable = false;
                log.debug("读取 Nacos 服务列表失败：{}", e.getMessage());
            }
            services = result;
            cacheAt = now;
            return result;
        }
    }

    /**
     * 获取指定服务的实例列表。
     *
     * @param serviceName 服务名
     * @return 实例列表，每项包含 ip、port、healthy、enabled、weight
     */
    public List<Map<String, Object>> instances(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        try {
            String encoded = URLEncoder.encode(serviceName, StandardCharsets.UTF_8);
            String url = properties.getNacosUrl()
                    + "/nacos/v1/ns/instance/list?serviceName=" + encoded;
            JsonNode root = get(url);
            JsonNode hosts = root.path("hosts");
            if (hosts.isArray()) {
                for (JsonNode host : hosts) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("ip", host.path("ip").asText());
                    row.put("port", host.path("port").asInt());
                    row.put("healthy", host.path("healthy").asBoolean(false));
                    row.put("enabled", host.path("enabled").asBoolean(false));
                    row.put("weight", host.path("weight").asDouble(1.0));
                    rows.add(row);
                }
            }
            reachable = true;
        } catch (Exception e) {
            reachable = false;
            log.debug("读取 Nacos 实例失败：service={}, error={}", serviceName, e.getMessage());
        }
        return rows;
    }

    /**
     * 获取全部服务的实例映射。
     *
     * @return 服务名 → 实例列表
     */
    public Map<String, List<Map<String, Object>>> discover() {
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        for (String service : listServices()) {
            result.put(service, instances(service));
        }
        return result;
    }

    /**
     * 判断 Nacos 最近一次调用是否成功。
     *
     * @return true 表示可达
     */
    public boolean reachable() {
        return reachable;
    }

    /**
     * 发送 GET 请求并解析 JSON。
     *
     * @param url 请求地址
     * @return JSON 根节点
     * @throws Exception 请求失败
     */
    private JsonNode get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(properties.getProbeTimeoutMillis()))
                .GET().build();
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Nacos 返回状态码 " + response.statusCode());
        }
        return objectMapper.readTree(response.body());
    }
}
