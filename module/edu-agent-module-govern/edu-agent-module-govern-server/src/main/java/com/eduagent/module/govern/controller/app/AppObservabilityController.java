package com.eduagent.module.govern.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.govern.service.ObservabilityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 可观测性 App 端接口：面向登录用户提供只读的服务拓扑与告警，便于 C 端状态页展示。
 */
@RestController
@RequestMapping("/api/v1/app/observability")
public class AppObservabilityController {

    /** 可观测性服务。 */
    private final ObservabilityService observabilityService;

    /**
     * 构造函数。
     *
     * @param observabilityService 可观测性服务
     */
    public AppObservabilityController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    /**
     * 查询服务拓扑。
     *
     * @return 拓扑视图
     */
    @GetMapping("/topology")
    public ApiResult<Map<String, Object>> topology() {
        RequestSupport.session();
        return ApiResult.ok(observabilityService.topology());
    }

    /**
     * 查询告警列表。
     *
     * @return 告警列表
     */
    @GetMapping("/alerts")
    public ApiResult<List<Map<String, Object>>> alerts() {
        RequestSupport.session();
        return ApiResult.ok(observabilityService.alerts());
    }
}
