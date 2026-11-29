package com.eduagent.micro.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * EduAgent 微服务版统一入口：按领域路由到五个服务，支持 SSE 流式透传。
 *
 * <p>职责：作为微服务架构下唯一对外暴露的后端端口（默认 9080），
 * 将 /api/** 请求按前缀域分发到 auth/catalog/chat/knowledge/govern 五个下游服务，
 * 并对 /api/v1/chat/stream 做 SSE 流式透传，避免聚合缓冲。</p>
 *
 * <p>路由转发逻辑由 {@link GatewayProxyController} 实现，
 * 跨域规则由 {@link GatewayCorsConfig} 统一配置。</p>
 */
@SpringBootApplication
public class GatewayApplication {

    /**
     * 网关进程启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器：加载代理控制器与 CORS 过滤器，监听 9080 端口
        SpringApplication.run(GatewayApplication.class, args);
    }
}
