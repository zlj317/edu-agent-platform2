package com.eduagent.micro.govern.config;

import com.eduagent.framework.nacos.NacosServiceDiscovery;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * edu-agent-chat 的 Nacos 实例供应器。
 *
 * <p>该类只被 Spring Cloud LoadBalancer 的命名子上下文加载，不参与主容器组件扫描；
 * 通过 {@link NacosServiceDiscovery} 实时读取 chat 服务的健康实例，供 Feign 轮询调用。</p>
 */
public class ChatNacosLoadBalancerConfiguration {

    /** 目标服务名。 */
    private static final String SERVICE_NAME = "edu-agent-chat";

    /**
     * 创建 Nacos 实例列表供应器。
     *
     * @param discovery Nacos 服务发现
     * @return 实例列表供应器
     */
    @Bean
    public ServiceInstanceListSupplier chatServiceInstanceListSupplier(NacosServiceDiscovery discovery) {
        return new ServiceInstanceListSupplier() {

            /**
             * 服务名。
             *
             * @return 固定为 edu-agent-chat
             */
            @Override
            public String getServiceId() {
                return SERVICE_NAME;
            }

            /**
             * 每次负载均衡时从 Nacos 获取最新健康实例。
             *
             * @return 实例列表流
             */
            @Override
            public Flux<List<ServiceInstance>> get() {
                return Flux.defer(() -> {
                    List<ServiceInstance> instances = discovery.getHealthyInstances(SERVICE_NAME).stream()
                            .map(instance -> (ServiceInstance) new DefaultServiceInstance(
                                    SERVICE_NAME + ":" + instance.ip() + ":" + instance.port(),
                                    SERVICE_NAME, instance.ip(), instance.port(), false))
                            .toList();
                    return Flux.just(instances);
                });
            }
        };
    }
}
