package com.eduagent.framework.nacos;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.naming.NamingFactory;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Nacos 服务发现客户端。
 *
 * <p>职责：按服务名从 Nacos 获取健康且启用的实例列表，并提供「服务名 → 可用基地址」的解析能力。
 * 网关使用 {@link #resolveBaseUrl(String)} 做路由寻址，Feign 适配器使用 {@link #getHealthyInstances(String)}
 * 把 Nacos 实例转换为 Spring Cloud 的实例模型。</p>
 *
 * <p>本类不依赖 Spring 容器，既可由 {@link NacosMicroConfiguration} 注册为 Bean，
 * 也可由网关直接 new 出来使用。NamingService 采用懒加载，Nacos 不可达时只告警并返回空列表，
 * 不会阻断调用方启动。</p>
 */
public class NacosServiceDiscovery {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(NacosServiceDiscovery.class);

    /** 实例列表缓存有效期（毫秒），避免每次请求都访问 Nacos。 */
    private static final long CACHE_MILLIS = 3_000L;

    /** NamingService 初始化失败后的重试间隔（毫秒）。 */
    private static final long INIT_RETRY_MILLIS = 10_000L;

    /** Nacos 服务端地址。 */
    private final String serverAddr;

    /** 命名空间，空字符串表示 public 默认命名空间。 */
    private final String namespace;

    /** 默认分组。 */
    private final String group;

    /** Nacos 用户名（开启鉴权时必填）。 */
    private final String username;

    /** Nacos 密码（开启鉴权时必填）。 */
    private final String password;

    /** NamingService，延迟创建。 */
    private volatile NamingService namingService;

    /** 最近一次创建 NamingService 的时间。 */
    private volatile long lastInitAt = 0L;

    /** 服务名 → 实例缓存。 */
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    /** 轮询计数器，简单实现多实例负载均衡。 */
    private final Map<String, AtomicInteger> counters = new ConcurrentHashMap<>();

    /**
     * 构造函数。
     *
     * @param serverAddr Nacos 服务端地址，例如 127.0.0.1:8848
     * @param namespace  命名空间，空字符串表示默认命名空间
     */
    public NacosServiceDiscovery(String serverAddr, String namespace) {
        this(serverAddr, namespace, "DEFAULT_GROUP", "", "");
    }

    /**
     * 构造函数。
     *
     * @param serverAddr Nacos 服务端地址
     * @param namespace  命名空间
     * @param group      分组
     */
    public NacosServiceDiscovery(String serverAddr, String namespace, String group) {
        this(serverAddr, namespace, group, "", "");
    }

    /**
     * 构造函数（含鉴权信息）。
     *
     * @param serverAddr Nacos 服务端地址（客户端必须使用服务端主端口，本机为 8848）
     * @param namespace  命名空间
     * @param group      分组
     * @param username   Nacos 用户名
     * @param password   Nacos 密码
     */
    public NacosServiceDiscovery(String serverAddr, String namespace, String group,
                                 String username, String password) {
        this.serverAddr = serverAddr;
        this.namespace = namespace == null ? "" : namespace;
        this.group = group == null || group.isBlank() ? "DEFAULT_GROUP" : group;
        this.username = username == null ? "" : username;
        this.password = password == null ? "" : password;
    }

    /**
     * 获取指定服务的健康实例列表。
     *
     * @param serviceName Nacos 服务名
     * @return 健康且启用的实例；Nacos 不可达或服务不存在时返回空列表
     */
    public List<NacosInstance> getHealthyInstances(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return List.of();
        }
        CacheEntry cached = cache.get(serviceName);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.at() < CACHE_MILLIS) {
            return cached.instances();
        }
        List<NacosInstance> instances = loadInstances(serviceName);
        cache.put(serviceName, new CacheEntry(instances, now));
        return instances;
    }

    /**
     * 解析服务的可用基地址，按实例轮询选择。
     *
     * @param serviceName Nacos 服务名
     * @return 形如 http://ip:port 的基地址；无可用实例时返回 null
     */
    public String resolveBaseUrl(String serviceName) {
        List<NacosInstance> instances = getHealthyInstances(serviceName);
        if (instances.isEmpty()) {
            return null;
        }
        AtomicInteger counter = counters.computeIfAbsent(serviceName, key -> new AtomicInteger());
        int index = Math.floorMod(counter.getAndIncrement(), instances.size());
        return instances.get(index).baseUrl();
    }

    /**
     * 获取 Nacos 中已注册的服务名列表。
     *
     * @return 服务名列表；Nacos 不可达时返回空列表
     */
    public List<String> getServices() {
        NamingService naming = namingServiceOrNull();
        if (naming == null) {
            return List.of();
        }
        try {
            List<String> result = new ArrayList<>(naming.getServicesOfServer(1, 200, group).getData());
            result.sort(String::compareTo);
            return result;
        } catch (Exception e) {
            log.warn("读取 Nacos 服务列表失败：{}", e.getMessage());
            return List.of();
        }
    }

    /**
     * 关闭 NamingService，释放后台心跳线程。
     */
    public void close() {
        NamingService naming = namingService;
        namingService = null;
        if (naming != null) {
            try {
                naming.shutDown();
            } catch (Exception e) {
                log.debug("关闭 Nacos NamingService 失败：{}", e.getMessage());
            }
        }
    }

    /**
     * 从 Nacos 拉取实例并过滤为健康、启用且权重大于 0 的实例。
     *
     * @param serviceName 服务名
     * @return 过滤后的实例列表
     */
    private List<NacosInstance> loadInstances(String serviceName) {
        NamingService naming = namingServiceOrNull();
        if (naming == null) {
            return List.of();
        }
        try {
            List<Instance> raw = naming.selectInstances(serviceName, group, true);
            List<NacosInstance> result = new ArrayList<>();
            for (Instance instance : raw) {
                // 只返回健康、启用且权重为正的实例，避免把下线节点交给网关或 Feign
                if (instance.isHealthy() && instance.isEnabled() && instance.getWeight() > 0) {
                    result.add(new NacosInstance(instance.getIp(), instance.getPort(),
                            instance.isHealthy(), instance.isEnabled(), instance.getWeight()));
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("从 Nacos 获取服务实例失败：service={}, error={}", serviceName, e.getMessage());
            return List.of();
        }
    }

    /**
     * 懒加载 NamingService；失败后按间隔重试，避免每次请求都阻塞。
     *
     * @return NamingService；不可用时返回 null
     */
    private NamingService namingServiceOrNull() {
        NamingService current = namingService;
        if (current != null) {
            return current;
        }
        long now = System.currentTimeMillis();
        if (now - lastInitAt < INIT_RETRY_MILLIS) {
            return null;
        }
        synchronized (this) {
            if (namingService != null) {
                return namingService;
            }
            if (System.currentTimeMillis() - lastInitAt < INIT_RETRY_MILLIS) {
                return null;
            }
            lastInitAt = System.currentTimeMillis();
            try {
                Properties properties = new Properties();
                properties.setProperty(PropertyKeyConst.SERVER_ADDR, serverAddr);
                if (!namespace.isBlank()) {
                    properties.setProperty(PropertyKeyConst.NAMESPACE, namespace);
                }
                // 开启鉴权时携带账号密码；未配置则保持匿名访问
                if (!username.isBlank()) {
                    properties.setProperty(PropertyKeyConst.USERNAME, username);
                }
                if (!password.isBlank()) {
                    properties.setProperty(PropertyKeyConst.PASSWORD, password);
                }
                namingService = NamingFactory.createNamingService(properties);
                log.info("Nacos 服务发现客户端已创建：server={}, namespace={}, username={}",
                        serverAddr, namespace, username.isBlank() ? "(anonymous)" : username);
            } catch (Exception e) {
                log.warn("创建 Nacos 服务发现客户端失败，稍后重试：{}", e.getMessage());
            }
            return namingService;
        }
    }

    /**
     * 实例缓存条目。
     *
     * @param instances 实例列表
     * @param at        缓存时间
     */
    private record CacheEntry(List<NacosInstance> instances, long at) {
    }

    /**
     * Nacos 实例视图。
     *
     * @param ip      实例 IP
     * @param port    实例端口
     * @param healthy 是否健康
     * @param enabled 是否启用
     * @param weight  权重
     */
    public record NacosInstance(String ip, int port, boolean healthy, boolean enabled, double weight) {

        /**
         * 实例基地址。
         *
         * @return http://ip:port
         */
        public String baseUrl() {
            return "http://" + ip + ":" + port;
        }
    }
}
