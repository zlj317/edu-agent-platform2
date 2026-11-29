package com.eduagent.framework.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Bearer Token 鉴权过滤器。放行登录、健康检查与静态资源。
 *
 * <p>鉴权规则概述：</p>
 * <ul>
 *   <li>白名单路径（登录、公开接口、健康检查、actuator）直接放行，不校验令牌；</li>
 *   <li>非 /api/ 前缀的路径（静态资源等）不拦截；</li>
 *   <li>其余 /api/ 接口必须携带有效令牌，否则返回 401 {@code UNAUTHORIZED} JSON。</li>
 * </ul>
 * <p>返回结构约定：鉴权失败时直接写出统一 JSON {@code {success:false, code:"UNAUTHORIZED", message, data:null}}。</p>
 */
@Component
@Order(1)
public class AuthFilter extends OncePerRequestFilter {

    /** 令牌认证扩展点，由业务模块提供实现（例如基于 Redis 的会话认证）。 */
    private final TokenAuthenticator tokenAuthenticator;

    /**
     * 构造函数，注入令牌认证扩展点。
     *
     * @param tokenAuthenticator 令牌解析与会话认证实现
     */
    public AuthFilter(TokenAuthenticator tokenAuthenticator) {
        this.tokenAuthenticator = tokenAuthenticator;
    }

    /**
     * 判断当前请求是否跳过鉴权。
     *
     * @param request 当前 HTTP 请求
     * @return true 表示不经过鉴权过滤（非 API 请求或命中白名单路径）
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 取请求路径用于白名单匹配
        String path = request.getRequestURI();
        // 非 /api/ 请求（静态资源、页面等）直接跳过；登录、公开、健康检查与 actuator 端点放行
        return !path.startsWith("/api/") || path.startsWith("/api/v1/auth/login")
                || path.startsWith("/api/v1/auth/public") || path.startsWith("/api/v1/health")
                || path.startsWith("/actuator");
    }

    /**
     * 核心过滤逻辑：提取并解析令牌，成功则写入会话上下文放行，失败则返回 401。
     *
     * @param request  当前 HTTP 请求
     * @param response 当前 HTTP 响应
     * @param chain    过滤器链
     * @throws ServletException Servlet 处理异常
     * @throws IOException      IO 异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // 读取 Authorization 头，支持 "Bearer xxx" 与裸令牌两种形式
        String header = request.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : header;
        // 委托认证扩展点把令牌解析为会话，框架层不感知具体存储实现
        Session session = tokenAuthenticator.authenticate(token);
        if (session == null) {
            // 令牌缺失或无效：写出与全局响应一致结构的 401 JSON 并结束请求
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"code\":\"UNAUTHORIZED\","
                    + "\"message\":\"未登录或登录已过期\",\"data\":null}");
            return;
        }
        // 鉴权通过：把会话绑定到当前线程，供下游 Controller 使用
        SessionContext.set(session);
        try {
            chain.doFilter(request, response);
        } finally {
            // 请求结束务必清理 ThreadLocal，避免线程复用导致会话串号
            SessionContext.clear();
        }
    }
}
