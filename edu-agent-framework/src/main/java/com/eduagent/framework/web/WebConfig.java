package com.eduagent.framework.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 全局配置：统一配置跨域（CORS）策略。
 *
 * <p>该配置作用于所有 {@code /api/**} 接口，属于传输层配置，不涉及业务鉴权；
 * 接口鉴权仍由 {@link com.eduagent.framework.security.AuthFilter} 负责。</p>
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * 注册跨域映射规则：允许任意来源、常用方法与请求头，并暴露下载文件名响应头。
     *
     * @param registry CORS 规则注册表
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 仅对 API 路径生效，避免影响静态资源与页面
        registry.addMapping("/api/**")
                // 允许任意来源模式（配合凭据时不能直接使用 "*"）
                .allowedOriginPatterns("*")
                // 允许的 HTTP 方法集合
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                // 允许任意请求头
                .allowedHeaders("*")
                // 暴露 Content-Disposition，便于前端读取下载文件名
                .exposedHeaders("Content-Disposition")
                // 允许携带 Cookie 等凭据
                .allowCredentials(true)
                // 预检请求缓存时间，单位：秒（3600 秒 = 1 小时）
                .maxAge(3600);
    }
}
