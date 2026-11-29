package com.eduagent.framework.nacos;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import reactor.core.publisher.Flux;

import java.net.URI;
import java.util.Map;

/**
 * 基于 Nacos 的响应式服务发现客户端。
 *
 * <p>把 {@link NacosServiceDiscovery} 适配为 Spring Cloud 的 {@link ReactiveDiscoveryClient}，
 * 使 OpenFeign 的负载均衡器可以直接按服务名（如 edu-agent-chat）解析实例。</p>
 */
public class NacosReactiveDiscoveryClient implements ReactiveDiscoveryClient {

    /** Nacos 服务发现。 */
    private final NacosServiceDiscovery discovery;

    /**
     * 构造函数。
     *
     * @param discovery Nacos 服务发现
     */
    public NacosReactiveDiscoveryClient(NacosServiceDiscovery discovery) {
        this.discovery = discovery;
    }

    /**
     * 客户端描述。
     *
     * @return 描述文本
     */
    @Override
    public String description() {
        return "Nacos Reactive Discovery Client";
    }

    /**
     * 获取指定服务的实例列表。
     *
     * @param serviceId 服务名
     * @return 服务实例流
     */
    @Override
    public Flux<ServiceInstance> getInstances(String serviceId) {
        return Flux.defer(() -> Flux.fromIterable(discovery.getHealthyInstances(serviceId))
                .map(instance -> new NacosServiceInstance(serviceId, instance.ip(), instance.port())));
    }

    /**
     * 获取全部服务名。
     *
     * @return 服务名流
     */
    @Override
    public Flux<String> getServices() {
        return Flux.defer(() -> Flux.fromIterable(discovery.getServices()));
    }

    /**
     * Spring Cloud 服务实例的轻量实现。
     *
     * @param serviceId 服务名
     * @param host      主机
     * @param port      端口
     */
    private record NacosServiceInstance(String serviceId, String host, int port) implements ServiceInstance {

        /**
         * 实例 ID。
         *
         * @return 服务名:主机:端口
         */
        @Override
        public String getInstanceId() {
            return serviceId + ":" + host + ":" + port;
        }

        /**
         * 服务名。
         *
         * @return 服务名
         */
        @Override
        public String getServiceId() {
            return serviceId;
        }

        /**
         * 主机。
         *
         * @return 主机地址
         */
        @Override
        public String getHost() {
            return host;
        }

        /**
         * 端口。
         *
         * @return 端口
         */
        @Override
        public int getPort() {
            return port;
        }

        /**
         * 是否 HTTPS。
         *
         * @return false（微服务内部走 HTTP）
         */
        @Override
        public boolean isSecure() {
            return false;
        }

        /**
         * 实例 URI。
         *
         * @return http://host:port
         */
        @Override
        public URI getUri() {
            return URI.create("http://" + host + ":" + port);
        }

        /**
         * 元数据。
         *
         * @return 空元数据
         */
        @Override
        public Map<String, String> getMetadata() {
            return Map.of();
        }
    }
}
