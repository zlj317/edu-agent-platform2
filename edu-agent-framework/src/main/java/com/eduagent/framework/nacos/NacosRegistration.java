package com.eduagent.framework.nacos;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.naming.NamingFactory;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.Properties;

/**
 * Nacos 服务注册器。
 *
 * <p>在 Spring 容器启动完成后，把当前服务以临时实例注册到 Nacos，心跳由 Nacos SDK 自行维护；
 * 容器关闭时自动注销。注册动作在后台线程执行，Nacos 不可达时只输出告警，不阻断业务启动。</p>
 */
public class NacosRegistration implements SmartLifecycle {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(NacosRegistration.class);

    /** 服务名。 */
    private final String serviceName;

    /** 服务端口。 */
    private final int port;

    /** Nacos 服务端地址。 */
    private final String serverAddr;

    /** 命名空间。 */
    private final String namespace;

    /** 分组。 */
    private final String group;

    /** Nacos 用户名（开启鉴权时必填）。 */
    private final String username;

    /** Nacos 密码（开启鉴权时必填）。 */
    private final String password;

    /** NamingService。 */
    private volatile NamingService namingService;

    /** 已注册实例，用于关闭时注销。 */
    private volatile Instance registeredInstance;

    /** 生命周期运行标记。 */
    private volatile boolean running;

    /**
     * 构造函数。
     *
     * @param serviceName 服务名，例如 edu-agent-chat
     * @param port        服务端口
     * @param serverAddr  Nacos 服务端地址
     * @param namespace   命名空间，空字符串表示默认
     * @param group       分组
     */
    public NacosRegistration(String serviceName, int port, String serverAddr, String namespace, String group) {
        this(serviceName, port, serverAddr, namespace, group, "", "");
    }

    /**
     * 构造函数（含鉴权信息）。
     *
     * @param serviceName 服务名
     * @param port        服务端口
     * @param serverAddr  Nacos 服务端地址（客户端主端口，本机为 8848）
     * @param namespace   命名空间
     * @param group       分组
     * @param username    Nacos 用户名
     * @param password    Nacos 密码
     */
    public NacosRegistration(String serviceName, int port, String serverAddr, String namespace, String group,
                             String username, String password) {
        this.serviceName = serviceName;
        this.port = port;
        this.serverAddr = serverAddr;
        this.namespace = namespace == null ? "" : namespace;
        this.group = group == null || group.isBlank() ? "DEFAULT_GROUP" : group;
        this.username = username == null ? "" : username;
        this.password = password == null ? "" : password;
    }

    /**
     * 启动注册：使用虚拟线程执行，避免 Nacos 不可达时拖慢应用启动。
     */
    @Override
    public void start() {
        running = true;
        Thread.ofVirtual().name("nacos-register-" + serviceName).start(this::register);
    }

    /**
     * 停止时注销实例并关闭 NamingService。
     */
    @Override
    public void stop() {
        running = false;
        NamingService naming = namingService;
        Instance instance = registeredInstance;
        if (naming != null && instance != null) {
            try {
                naming.deregisterInstance(serviceName, group, instance);
                log.info("已从 Nacos 注销服务：{} {}:{}", serviceName, instance.getIp(), instance.getPort());
            } catch (Exception e) {
                log.warn("从 Nacos 注销服务失败：{}", e.getMessage());
            }
        }
        if (naming != null) {
            try {
                naming.shutDown();
            } catch (Exception e) {
                log.debug("关闭 Nacos NamingService 失败：{}", e.getMessage());
            }
        }
        namingService = null;
        registeredInstance = null;
    }

    /**
     * 是否处于运行状态。
     *
     * @return true 表示已启动
     */
    @Override
    public boolean isRunning() {
        return running;
    }

    /**
     * 生命周期阶段：略晚于普通 Bean，保证端口已就绪。
     *
     * @return 阶段值
     */
    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 1000;
    }

    /**
     * 执行真实注册逻辑。
     */
    private void register() {
        try {
            Properties properties = new Properties();
            properties.setProperty(PropertyKeyConst.SERVER_ADDR, serverAddr);
            if (!namespace.isBlank()) {
                properties.setProperty(PropertyKeyConst.NAMESPACE, namespace);
            }
            // 开启鉴权时携带账号密码；未配置则保持匿名注册
            if (!username.isBlank()) {
                properties.setProperty(PropertyKeyConst.USERNAME, username);
            }
            if (!password.isBlank()) {
                properties.setProperty(PropertyKeyConst.PASSWORD, password);
            }
            NamingService naming = NamingFactory.createNamingService(properties);
            String ip = localIp();
            Instance instance = new Instance();
            instance.setIp(ip);
            instance.setPort(port);
            instance.setWeight(1.0D);
            instance.setEnabled(true);
            instance.setHealthy(true);
            instance.setEphemeral(true);
            instance.setClusterName("DEFAULT");
            instance.addMetadata("preserved.register.source", "SPRING_BOOT");
            naming.registerInstance(serviceName, group, instance);
            this.namingService = naming;
            this.registeredInstance = instance;
            log.info("已注册到 Nacos：service={}, instance={}:{}, namespace={}", serviceName, ip, port, namespace);
        } catch (Exception e) {
            log.warn("注册到 Nacos 失败（服务继续启动）：service={}, error={}", serviceName, e.getMessage());
        }
    }

    /**
     * 获取本机内网 IPv4 地址，供 Nacos 实例登记。
     *
     * @return 本机 IP；无法识别时回退 127.0.0.1
     */
    private String localIp() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback() || networkInterface.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
            InetAddress local = InetAddress.getLocalHost();
            if (local instanceof Inet4Address && !local.isLoopbackAddress()) {
                return local.getHostAddress();
            }
        } catch (Exception e) {
            log.debug("识别本机 IP 失败：{}", e.getMessage());
        }
        return "127.0.0.1";
    }
}
