package com.eduagent.framework.nacos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 微服务 Nacos 能力装配。
 *
 * <p>仅在 {@code eduagent.nacos.enabled=true} 且 classpath 存在 nacos-client 时生效，
 * 因此单体版（未引入 nacos-client、未开启开关）不会加载任何 Nacos 组件。</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(name = "com.alibaba.nacos.api.naming.NamingService")
@ConditionalOnProperty(prefix = "eduagent.nacos", name = "enabled", havingValue = "true")
public class NacosMicroConfiguration {

    /**
     * 注册 Nacos 服务发现 Bean。
     *
     * @param serverAddr Nacos 地址
     * @param namespace  命名空间
     * @param group      分组
     * @return 服务发现
     */
    @Bean(destroyMethod = "close")
    public NacosServiceDiscovery nacosServiceDiscovery(
            @Value("${eduagent.nacos.server-addr:127.0.0.1:8848}") String serverAddr,
            @Value("${eduagent.nacos.namespace:}") String namespace,
            @Value("${eduagent.nacos.group:DEFAULT_GROUP}") String group,
            @Value("${eduagent.nacos.username:nacos}") String username,
            @Value("${eduagent.nacos.password:nacos}") String password) {
        return new NacosServiceDiscovery(serverAddr, namespace, group, username, password);
    }

    /**
     * 注册本服务到 Nacos。
     *
     * @param serviceName 服务名
     * @param port        服务端口
     * @param serverAddr  Nacos 地址（服务端主端口 8848）
     * @param namespace   命名空间
     * @param group       分组
     * @param username    Nacos 用户名
     * @param password    Nacos 密码
     * @return 注册器
     */
    @Bean
    public NacosRegistration nacosRegistration(
            @Value("${spring.application.name:application}") String serviceName,
            @Value("${server.port:8080}") int port,
            @Value("${eduagent.nacos.server-addr:127.0.0.1:8848}") String serverAddr,
            @Value("${eduagent.nacos.namespace:}") String namespace,
            @Value("${eduagent.nacos.group:DEFAULT_GROUP}") String group,
            @Value("${eduagent.nacos.username:nacos}") String username,
            @Value("${eduagent.nacos.password:nacos}") String password) {
        return new NacosRegistration(serviceName, port, serverAddr, namespace, group, username, password);
    }

    /**
     * 注册 Spring Cloud 响应式服务发现适配器，供 Feign 负载均衡使用。
     *
     * @param discovery Nacos 服务发现
     * @return 响应式服务发现客户端
     */
    @Bean
    @ConditionalOnClass(name = "org.springframework.cloud.client.discovery.ReactiveDiscoveryClient")
    public NacosReactiveDiscoveryClient nacosReactiveDiscoveryClient(NacosServiceDiscovery discovery) {
        return new NacosReactiveDiscoveryClient(discovery);
    }
}
