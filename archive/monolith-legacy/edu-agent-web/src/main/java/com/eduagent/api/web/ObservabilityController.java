package com.eduagent.api.web;

import com.eduagent.common.ApiResult;
import com.eduagent.kernel.observability.ObservabilityService;
import com.eduagent.spi.model.TraceRecord;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 可观测性接口分组：服务拓扑、调用轨迹、告警、指标与事件。
 *
 * <p>接口前缀：{@code /api/v1/observability}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；本组均为只读查询接口。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，轨迹详情返回 {@link TraceRecord} 列表。</p>
 */
@RestController
@RequestMapping("/api/v1/observability")
public class ObservabilityController {

    /** 可观测性服务，负责拓扑、轨迹、告警与指标聚合。 */
    private final ObservabilityService observabilityService;

    /**
     * 构造函数，注入可观测性服务。
     *
     * @param observabilityService 可观测性服务
     */
    public ObservabilityController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    /**
     * 查询服务拓扑。
     *
     * @return 拓扑节点与边信息
     */
    @GetMapping("/topology")
    public ApiResult<Map<String, Object>> topology() {
        return ApiResult.ok(observabilityService.topology());
    }

    /**
     * 查询最近的调用轨迹列表。
     *
     * @param limit 返回条数上限，默认 20
     * @return 轨迹摘要列表
     */
    @GetMapping("/traces")
    public ApiResult<List<Map<String, Object>>> traces(@RequestParam(defaultValue = "20") int limit) {
        return ApiResult.ok(observabilityService.recentTraces(limit));
    }

    /**
     * 查询指定轨迹 ID 的完整步骤明细。
     *
     * @param traceId 轨迹 ID
     * @return 轨迹步骤记录列表
     */
    @GetMapping("/traces/{traceId}")
    public ApiResult<List<TraceRecord>> traceDetail(@PathVariable String traceId) {
        return ApiResult.ok(observabilityService.traceDetail(traceId));
    }

    /**
     * 查询当前告警列表。
     *
     * @return 告警列表
     */
    @GetMapping("/alerts")
    public ApiResult<List<Map<String, Object>>> alerts() {
        return ApiResult.ok(observabilityService.alerts());
    }

    /**
     * 查询指标时序数据。
     *
     * @param points 采样点数量，默认 24
     * @return 指标数据
     */
    @GetMapping("/metrics")
    public ApiResult<Map<String, Object>> metrics(@RequestParam(defaultValue = "24") int points) {
        return ApiResult.ok(observabilityService.metrics(points));
    }

    /**
     * 查询最近事件。
     *
     * @param limit 返回条数上限，默认 20
     * @return 事件列表
     */
    @GetMapping("/events")
    public ApiResult<List<Map<String, Object>>> events(@RequestParam(defaultValue = "20") int limit) {
        return ApiResult.ok(observabilityService.events(limit));
    }
}
