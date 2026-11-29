package com.eduagent.framework.monitor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * HTTP 请求指标过滤器：统计服务端请求耗时与错误情况。
 *
 * <p>指标以组件名 {@code http.server} 写入 {@link RuntimeMetricsRegistry}，
 * 响应状态码 &gt;= 500 视为错误；{@code /actuator} 端点不统计，避免监控流量污染业务指标。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class HttpMetricsFilter extends OncePerRequestFilter {

    /** 指标组件名。 */
    public static final String COMPONENT = "http.server";

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metricsRegistry;

    /**
     * 构造函数，注入指标注册表。
     *
     * @param metricsRegistry 运行时指标注册表
     */
    public HttpMetricsFilter(RuntimeMetricsRegistry metricsRegistry) {
        this.metricsRegistry = metricsRegistry;
    }

    /**
     * 排除 actuator 端点，避免探针与指标抓取影响业务统计。
     *
     * @param request 当前 HTTP 请求
     * @return true 表示不统计
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    /**
     * 记录请求耗时、状态码与错误标记。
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
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            // 耗时按毫秒记录；5xx 视为错误，4xx 属于客户端问题不计入错误
            long costMillis = (System.nanoTime() - start) / 1_000_000L;
            boolean success = response.getStatus() < 500;
            metricsRegistry.record(COMPONENT, costMillis, success);
        }
    }
}
