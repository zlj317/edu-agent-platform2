package com.eduagent.micro.gateway;

import com.eduagent.framework.nacos.NacosServiceDiscovery;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 轻量反向代理：普通请求按域转发，SSE 采用流式复制避免缓冲。
 *
 * <p>目标地址优先由 {@link NacosServiceDiscovery} 按 Nacos 服务名解析；
 * 解析失败（Nacos 不可达或无健康实例）时回退到静态端口，保证本地开发可用。</p>
 *
 * <p>HTTP 客户端使用 Apache HttpClient 5：既支持连接池与独立超时配置，
 * 又能被 SkyWalking 的 {@code apm-httpclient-5.x-plugin} 自动埋点，
 * 从而在服务拓扑中生成「网关 → 下游服务」的真实调用边。</p>
 */
@RestController
public class GatewayProxyController {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(GatewayProxyController.class);

    /**
     * 转发时需要剔除的逐跳（hop-by-hop）请求头与由 HTTP 客户端自行管理的头。
     */
    private static final Set<String> SKIP_HEADERS = Set.of(
            "host", "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailer", "transfer-encoding", "upgrade", "content-length"
    );

    /**
     * 共享的 Apache HttpClient 5 实例。
     *
     * <p>关闭自动重定向与自动解压：网关只做透明转发，重定向与压缩交给浏览器与下游处理；
     * 同时关闭 Cookie 管理，避免把不同服务的会话串在一起。</p>
     */
    private final CloseableHttpClient client = HttpClients.custom()
            .disableRedirectHandling()
            .disableContentCompression()
            .disableCookieManagement()
            .build();

    /** Nacos 服务发现。 */
    private final NacosServiceDiscovery discovery;

    /** 系统域静态回退地址。 */
    @Value("${eduagent.services.system:http://127.0.0.1:9081}")
    private String systemBase;

    /** Agent 资产域静态回退地址。 */
    @Value("${eduagent.services.agent:http://127.0.0.1:9082}")
    private String agentBase;

    /** 会话域静态回退地址。 */
    @Value("${eduagent.services.chat:http://127.0.0.1:9083}")
    private String chatBase;

    /** 知识库域静态回退地址。 */
    @Value("${eduagent.services.knowledge:http://127.0.0.1:9084}")
    private String knowledgeBase;

    /** 治理域静态回退地址。 */
    @Value("${eduagent.services.govern:http://127.0.0.1:9085}")
    private String governBase;

    /** 教学域静态回退地址。 */
    @Value("${eduagent.services.teaching:http://127.0.0.1:9086}")
    private String teachingBase;

    /**
     * 构造函数。
     *
     * @param discovery Nacos 服务发现
     */
    public GatewayProxyController(NacosServiceDiscovery discovery) {
        this.discovery = discovery;
    }

    /**
     * 容器关闭时释放 HttpClient 连接池。
     */
    @PreDestroy
    public void close() {
        try {
            client.close();
        } catch (IOException e) {
            log.debug("关闭网关 HttpClient 失败：{}", e.getMessage());
        }
    }

    /**
     * 查询网关当前路由表与解析结果，便于运维排查。
     *
     * @return 路由列表
     */
    @GetMapping("/api/v1/gateway/routes")
    public Map<String, Object> routes() {
        List<Map<String, String>> list = new ArrayList<>();
        routeTable().forEach((prefix, route) -> {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("prefix", prefix);
            row.put("service", route.serviceName());
            row.put("target", resolve(route));
            row.put("fallback", route.fallbackBaseUrl());
            list.add(row);
        });
        return Map.of("service", "edu-agent-gateway", "routes", list);
    }

    /**
     * 网关健康检查。
     *
     * @return 自身状态与路由数量
     */
    @GetMapping("/api/v1/gateway/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "edu-agent-gateway", "version", "1.0.0",
                "services", 7, "routes", routeTable().size());
    }

    /**
     * SSE 流式对话透传：边读边写不做整体缓冲。
     *
     * @param request  原始请求
     * @param response 原始响应
     * @throws IOException 读写失败
     */
    @PostMapping(value = "/api/v1/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public void stream(HttpServletRequest request, HttpServletResponse response) throws IOException {
        byte[] body = request.getInputStream().readAllBytes();
        String target = resolve(routeTable().get("/api/v1/chat"));
        HttpUriRequestBase upstream = buildRequest(request, target, body);
        // 在响应处理器内部复制流，保证连接在下游数据读完前不被关闭
        client.execute(upstream, (ClassicHttpResponse result) -> {
            response.setStatus(result.getCode());
            copyResponseHeaders(result, response);
            // 强制 SSE 内容类型与禁用缓存，保证浏览器逐条解析事件
            response.setContentType("text/event-stream;charset=UTF-8");
            response.setHeader("Cache-Control", "no-cache");
            response.setHeader("X-Accel-Buffering", "no");
            if (result.getEntity() != null) {
                ServletOutputStream out = response.getOutputStream();
                try (InputStream in = result.getEntity().getContent()) {
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        out.flush();
                    }
                }
            }
            return null;
        });
    }

    /**
     * 通用代理：处理除网关自检与 SSE 之外的全部 /api/** 请求。
     *
     * @param request  原始请求
     * @param response 原始响应
     * @throws IOException 转发或回写失败
     */
    @RequestMapping("/api/**")
    public void proxy(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            // 浏览器预检请求直接返回 204，不下发到业务服务
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }
        String path = request.getRequestURI();
        String target = resolveByPath(path);
        byte[] body = request.getInputStream().readAllBytes();
        HttpUriRequestBase upstream = buildRequest(request, target, body);
        try {
            // 在响应处理器内同步读取完整响应体，连接随处理器结束自动归还连接池
            byte[] payload = client.execute(upstream, (ClassicHttpResponse result) -> {
                response.setStatus(result.getCode());
                copyResponseHeaders(result, response);
                return result.getEntity() == null ? new byte[0] : EntityUtils.toByteArray(result.getEntity());
            });
            response.getOutputStream().write(payload);
        } catch (IOException e) {
            // 下游不可达：返回统一 502，前端可据此提示
            response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
            response.setContentType("application/json;charset=UTF-8");
            response.getOutputStream().write(("{\"success\":false,\"code\":\"GATEWAY_UNAVAILABLE\","
                    + "\"message\":\"下游服务不可用：" + target + "\",\"data\":null}")
                    .getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * 依据入站请求构造转发给上游的 Apache HttpClient 请求。
     *
     * @param request 原始请求
     * @param target  目标基地址
     * @param body    请求体字节
     * @return 上游请求
     */
    private HttpUriRequestBase buildRequest(HttpServletRequest request, String target, byte[] body) {
        String query = request.getQueryString();
        String url = target + request.getRequestURI() + (query == null || query.isBlank() ? "" : "?" + query);
        // 方法名统一大写，HttpUriRequestBase 要求标准方法名
        HttpUriRequestBase upstream = new HttpUriRequestBase(
                request.getMethod().toUpperCase(Locale.ROOT), URI.create(url));
        // 连接超时 5 秒、响应超时 90 秒：兼容大模型流式与慢查询
        upstream.setConfig(RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofSeconds(5))
                .setResponseTimeout(Timeout.ofSeconds(90))
                .build());
        // 透传客户端请求头，跳过逐跳头与由客户端自行计算的头
        Collections.list(request.getHeaderNames()).forEach(name -> {
            if (SKIP_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                return;
            }
            Collections.list(request.getHeaders(name)).forEach(value -> upstream.addHeader(name, value));
        });
        if (body.length > 0) {
            // 不显式指定 Content-Type，沿用上面透传的原始 Content-Type
            upstream.setEntity(new ByteArrayEntity(body, null));
        }
        return upstream;
    }

    /**
     * 将上游响应头复制到客户端响应，过滤逐跳头。
     *
     * @param result   上游响应
     * @param response 客户端响应
     */
    private void copyResponseHeaders(ClassicHttpResponse result, HttpServletResponse response) {
        for (Header header : result.getHeaders()) {
            if (SKIP_HEADERS.contains(header.getName().toLowerCase(Locale.ROOT))) {
                continue;
            }
            response.addHeader(header.getName(), header.getValue());
        }
    }

    /**
     * 按最长前缀优先的顺序解析目标地址。
     *
     * @param path 入站路径
     * @return 目标基地址；未命中时回退治理域
     */
    private String resolveByPath(String path) {
        for (Map.Entry<String, Route> entry : routeTable().entrySet()) {
            if (path.startsWith(entry.getKey())) {
                return resolve(entry.getValue());
            }
        }
        return resolve(routeTable().get("/api/v1/dashboard"));
    }

    /**
     * 解析路由目标：优先 Nacos，失败回退静态端口。
     *
     * @param route 路由
     * @return 目标基地址
     */
    private String resolve(Route route) {
        if (route == null) {
            return governBase;
        }
        String discovered = discovery.resolveBaseUrl(route.serviceName());
        return discovered == null ? route.fallbackBaseUrl() : discovered;
    }

    /**
     * 构建「路径前缀 → 路由」表。
     *
     * @return 有序路由表
     */
    private Map<String, Route> routeTable() {
        Map<String, Route> routes = new LinkedHashMap<>();
        // 系统域：登录、当前用户、菜单与系统配置
        routes.put("/api/v1/auth", new Route("edu-agent-system", systemBase));
        // 模型/供应商/路由/系统配置/开放密钥由 Agent 域承载，需放在 /system 之前做最长前缀匹配
        routes.put("/api/v1/system/models", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/system/providers", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/system/routing", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/system/configs", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/system/apikeys", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/system", new Route("edu-agent-system", systemBase));
        // Agent 资产域：Agent、Prompt、工具、记忆
        routes.put("/api/v1/agents", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/prompts", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/tools", new Route("edu-agent-agent", agentBase));
        routes.put("/api/v1/memory", new Route("edu-agent-agent", agentBase));
        // 会话域：对话、会话与消息
        routes.put("/api/v1/chat", new Route("edu-agent-chat", chatBase));
        routes.put("/api/v1/conversations", new Route("edu-agent-chat", chatBase));
        routes.put("/api/v1/messages", new Route("edu-agent-chat", chatBase));
        // 知识库域
        routes.put("/api/v1/knowledge", new Route("edu-agent-knowledge", knowledgeBase));
        // 教学域
        routes.put("/api/v1/learning", new Route("edu-agent-teaching", teachingBase));
        routes.put("/api/v1/training", new Route("edu-agent-teaching", teachingBase));
        routes.put("/api/v1/lesson", new Route("edu-agent-teaching", teachingBase));
        routes.put("/api/v1/assessment", new Route("edu-agent-teaching", teachingBase));
        routes.put("/api/v1/path", new Route("edu-agent-teaching", teachingBase));
        // 治理域
        routes.put("/api/v1/dashboard", new Route("edu-agent-govern", governBase));
        routes.put("/api/v1/eval", new Route("edu-agent-govern", governBase));
        routes.put("/api/v1/cost", new Route("edu-agent-govern", governBase));
        routes.put("/api/v1/audit", new Route("edu-agent-govern", governBase));
        routes.put("/api/v1/observability", new Route("edu-agent-govern", governBase));
        routes.put("/api/v1/health", new Route("edu-agent-govern", governBase));
        return routes;
    }

    /**
     * 路由定义。
     *
     * @param serviceName     Nacos 服务名
     * @param fallbackBaseUrl 静态回退地址
     */
    private record Route(String serviceName, String fallbackBaseUrl) {
    }
}
