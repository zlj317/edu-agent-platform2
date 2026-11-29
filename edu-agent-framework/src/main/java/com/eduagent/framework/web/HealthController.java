package com.eduagent.framework.web;

import com.eduagent.common.ApiResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 健康检查接口：供负载均衡、K8s 探针与监控系统探测服务存活状态。
 *
 * <p>接口分组：系统级基础接口，统一前缀 {@code /api/v1}。</p>
 * <p>鉴权要求：{@code /api/v1/health} 在 {@code AuthFilter} 白名单中，无需登录即可访问。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 中固定包含 status、service、version、time 四个字段。</p>
 */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    /** 服务名称，取自配置项 spring.application.name，缺省值为 edu-agent-boot。 */
    @Value("${spring.application.name:edu-agent-boot}")
    private String serviceName;

    /**
     * 健康检查端点：返回服务存活状态与基础元信息。
     *
     * @return 统一响应结构，data 含 status（UP）、service、version、time（ISO 时间字符串）
     */
    @GetMapping("/health")
    public ApiResult<Map<String, Object>> health() {
        // 组装健康状态与运行时信息，time 采用 LocalDateTime 默认的 ISO-8601 字符串
        return ApiResult.ok(Map.of(
                "status", "UP",
                "service", serviceName,
                "version", "1.0.0",
                "time", LocalDateTime.now().toString()
        ));
    }
}
