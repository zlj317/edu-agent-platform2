package com.eduagent.micro.gateway;

import com.eduagent.framework.nacos.NacosServiceDiscovery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 网关 Nacos 服务发现配置。
 *
 * <p>网关本身不注册到 Nacos，只使用 NacosServiceDiscovery 解析下游服务实例；
 * 解析失败时由代理控制器回退到静态端口。</p>
 */
@Configuration(proxyBeanMethods = false)
public class GatewayNacosConfig {

    /**
     * 创建 Nacos 服务发现客户端。
     *
     * @param serverAddr Nacos 地址（服务端主端口 8848）
     * @param namespace  命名空间
     * @param group      分组
     * @param username   Nacos 用户名
     * @param password   Nacos 密码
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
}
