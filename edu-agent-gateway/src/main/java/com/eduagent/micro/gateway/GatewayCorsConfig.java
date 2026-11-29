package com.eduagent.micro.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

/**
 * 网关跨域（CORS）统一配置。
 *
 * <p>职责：在网关层统一放行前端控制台对 /api/** 的跨域调用，
 * 使各下游微服务无需重复配置 CORS，避免预检请求被逐级透传。</p>
 */
@Configuration
public class GatewayCorsConfig {

    /**
     * 注册全局 CORS 过滤器。
     *
     * <p>未设置 order 时，Spring Boot 会将该过滤器置于较低优先级，
     * 保证预检请求在进入反向代理逻辑前即被处理。</p>
     *
     * @return 绑定到 /api/** 路径的 CORS 过滤器
     */
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        // 允许的来源模式：使用通配符便于本地开发与多域名部署
        config.setAllowedOriginPatterns(List.of("*"));
        // 允许的 HTTP 方法：覆盖增删改查与预检请求
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        // 允许携带任意请求头（如 Authorization、Content-Type）
        config.setAllowedHeaders(List.of("*"));
        // 暴露给浏览器的响应头：文件下载场景需要读取文件名
        config.setExposedHeaders(List.of("Content-Disposition"));
        // 允许携带 Cookie 等凭证；与通配来源模式配合使用时浏览器仍可接受
        config.setAllowCredentials(true);
        // 预检结果缓存时间：3600 秒（1 小时），减少重复 OPTIONS 请求
        config.setMaxAge(3600L);
        // 仅对网关统一前缀 /api/** 生效
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return new CorsFilter(source);
    }
}
