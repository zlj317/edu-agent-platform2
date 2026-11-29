package com.eduagent.module.govern.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 治理模块配置项：外部依赖探活地址与运行模式。
 *
 * <p>全部提供默认值，未配置时直接探测本机常用端口；可通过 application.yml 覆盖。</p>
 */
@Component
@ConfigurationProperties(prefix = "eduagent.govern")
public class GovernProperties {

    /** 运行模式：monolith（单体，固定组件拓扑）/ micro（微服务，从 Nacos 构建拓扑）。 */
    private String mode = "monolith";

    /** Nacos 服务端地址（客户端主端口 / 健康检查端口，本机为 8848）。 */
    private String nacosUrl = "http://127.0.0.1:8848";

    /** Nacos 控制台地址（Nacos 3.x 控制台端口，本机为 8847），用于页面跳转与展示。 */
    private String nacosConsoleUrl = "http://localhost:8847";

    /** Nacos 用户名（开启鉴权时使用）。 */
    private String nacosUsername = "nacos";

    /** Nacos 密码（开启鉴权时使用）。 */
    private String nacosPassword = "nacos";

    /** SkyWalking OAP GraphQL 地址。 */
    private String skywalkingUrl = "http://127.0.0.1:12800/graphql";

    /** MinIO 对象存储地址（仅做端口探活）。 */
    private String minioHost = "127.0.0.1";

    /** MinIO 端口。 */
    private int minioPort = 9000;

    /** 探活超时（毫秒）。 */
    private int probeTimeoutMillis = 800;

    /** 探活结果缓存时长（秒），避免每次页面请求都阻塞在外部探测。 */
    private int probeCacheSeconds = 10;

    /** 获取运行模式。 @return 运行模式 */
    public String getMode() { return mode; }

    /** 设置运行模式。 @param mode 运行模式 */
    public void setMode(String mode) { this.mode = mode; }

    /** 获取 Nacos 服务端地址。 @return Nacos 服务端地址 */
    public String getNacosUrl() { return nacosUrl; }

    /** 设置 Nacos 服务端地址。 @param nacosUrl Nacos 服务端地址 */
    public void setNacosUrl(String nacosUrl) { this.nacosUrl = nacosUrl; }

    /** 获取 Nacos 控制台地址。 @return Nacos 控制台地址 */
    public String getNacosConsoleUrl() { return nacosConsoleUrl; }

    /** 设置 Nacos 控制台地址。 @param nacosConsoleUrl Nacos 控制台地址 */
    public void setNacosConsoleUrl(String nacosConsoleUrl) { this.nacosConsoleUrl = nacosConsoleUrl; }

    /** 获取 Nacos 用户名。 @return Nacos 用户名 */
    public String getNacosUsername() { return nacosUsername; }

    /** 设置 Nacos 用户名。 @param nacosUsername Nacos 用户名 */
    public void setNacosUsername(String nacosUsername) { this.nacosUsername = nacosUsername; }

    /** 获取 Nacos 密码。 @return Nacos 密码 */
    public String getNacosPassword() { return nacosPassword; }

    /** 设置 Nacos 密码。 @param nacosPassword Nacos 密码 */
    public void setNacosPassword(String nacosPassword) { this.nacosPassword = nacosPassword; }

    /** 获取 SkyWalking 地址。 @return SkyWalking 地址 */
    public String getSkywalkingUrl() { return skywalkingUrl; }

    /** 设置 SkyWalking 地址。 @param skywalkingUrl SkyWalking 地址 */
    public void setSkywalkingUrl(String skywalkingUrl) { this.skywalkingUrl = skywalkingUrl; }

    /** 获取 MinIO 主机。 @return MinIO 主机 */
    public String getMinioHost() { return minioHost; }

    /** 设置 MinIO 主机。 @param minioHost MinIO 主机 */
    public void setMinioHost(String minioHost) { this.minioHost = minioHost; }

    /** 获取 MinIO 端口。 @return MinIO 端口 */
    public int getMinioPort() { return minioPort; }

    /** 设置 MinIO 端口。 @param minioPort MinIO 端口 */
    public void setMinioPort(int minioPort) { this.minioPort = minioPort; }

    /** 获取探活超时。 @return 探活超时（毫秒） */
    public int getProbeTimeoutMillis() { return probeTimeoutMillis; }

    /** 设置探活超时。 @param probeTimeoutMillis 探活超时（毫秒） */
    public void setProbeTimeoutMillis(int probeTimeoutMillis) { this.probeTimeoutMillis = probeTimeoutMillis; }

    /** 获取探活缓存时长。 @return 缓存时长（秒） */
    public int getProbeCacheSeconds() { return probeCacheSeconds; }

    /** 设置探活缓存时长。 @param probeCacheSeconds 缓存时长（秒） */
    public void setProbeCacheSeconds(int probeCacheSeconds) { this.probeCacheSeconds = probeCacheSeconds; }
}
