package com.eduagent.micro.govern.config;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * 治理域 Feign 负载均衡配置。
 *
 * <p>为 edu-agent-chat 指定 Nacos 实例列表供应器，使 OpenFeign 能按服务名从 Nacos 发现实例；
 * 该配置作用于 Feign 的负载均衡子上下文，避免子上下文无法感知父上下文 DiscoveryClient 的问题。</p>
 */
@Configuration(proxyBeanMethods = false)
@LoadBalancerClient(name = "edu-agent-chat", configuration = ChatNacosLoadBalancerConfiguration.class)
public class GovernLoadBalancerConfiguration {
}
