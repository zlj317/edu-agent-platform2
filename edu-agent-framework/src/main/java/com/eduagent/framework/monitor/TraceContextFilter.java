package com.eduagent.framework.monitor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 链路追踪上下文过滤器：为每个请求生成/沿用 traceId。
 *
 * <p>规则：优先沿用请求头 {@code X-Trace-Id}（便于网关透传）；缺失时生成 32 位无连字符 UUID。
 * traceId 会写入 MDC（日志模板可通过 {@code %X{traceId}} 输出）并回写响应头，
 * 请求结束后清理 MDC，避免线程复用造成串号。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceContextFilter extends OncePerRequestFilter {

    /** 链路 ID 的 HTTP 头名称与 MDC 键名。 */
    public static final String TRACE_HEADER = "X-Trace-Id";

    /**
     * 生成或沿用 traceId，并在请求结束后清理 MDC。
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
        String traceId = request.getHeader(TRACE_HEADER);
        // 上游未传递时生成 32 位无连字符 UUID，保证全局可检索
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        MDC.put("traceId", traceId);
        response.setHeader(TRACE_HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            // 请求结束清理 MDC，避免线程复用导致 traceId 串号
            MDC.remove("traceId");
        }
    }
}
