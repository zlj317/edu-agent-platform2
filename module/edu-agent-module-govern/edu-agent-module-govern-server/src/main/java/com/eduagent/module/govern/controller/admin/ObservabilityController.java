package com.eduagent.module.govern.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.govern.service.ObservabilityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 可观测性接口，路径与旧版完全一致：拓扑、轨迹、告警、指标与事件。
 */
@RestController
@RequestMapping("/api/v1/observability")
public class ObservabilityController {

    /** 可观测性服务。 */
    private final ObservabilityService observabilityService;

    /**
     * 构造函数。
     *
     * @param observabilityService 可观测性服务
     */
    public ObservabilityController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    /**
     * 查询服务拓扑。
     *
     * @return 拓扑
     */
    @GetMapping("/topology")
    public ApiResult<Map<String, Object>> topology() {
        return ApiResult.ok(observabilityService.topology());
    }

    /**
     * 查询最近链路。
     *
     * @param limit 条数
     * @return 链路列表
     */
    @GetMapping("/traces")
    public ApiResult<List<Map<String, Object>>> traces(@RequestParam(defaultValue = "20") int limit) {
        return ApiResult.ok(observabilityService.recentTraces(limit));
    }

    /**
     * 查询链路步骤明细。
     *
     * @param traceId 链路 ID
     * @return 步骤列表
     */
    @GetMapping("/traces/{traceId}")
    public ApiResult<List<TraceStepRespVO>> traceDetail(@PathVariable String traceId) {
        return ApiResult.ok(observabilityService.traceDetail(traceId));
    }

    /**
     * 查询当前告警。
     *
     * @return 告警列表
     */
    @GetMapping("/alerts")
    public ApiResult<List<Map<String, Object>>> alerts() {
        return ApiResult.ok(observabilityService.alerts());
    }

    /**
     * 查询指标曲线与 SLO。
     *
     * @param points 采样点数
     * @return 指标视图
     */
    @GetMapping("/metrics")
    public ApiResult<Map<String, Object>> metrics(@RequestParam(defaultValue = "24") int points) {
        return ApiResult.ok(observabilityService.metrics(points));
    }

    /**
     * 查询最近事件。
     *
     * @param limit 条数
     * @return 事件列表
     */
    @GetMapping("/events")
    public ApiResult<List<Map<String, Object>>> events(@RequestParam(defaultValue = "20") int limit) {
        return ApiResult.ok(observabilityService.events(limit));
    }

    /**
     * 拓扑节点详情（深色拓扑右侧面板）。
     *
     * @param id 节点 ID
     * @return 节点详情
     */
    @GetMapping("/nodes/{id}/detail")
    public ApiResult<Map<String, Object>> nodeDetail(@PathVariable String id) {
        return ApiResult.ok(observabilityService.nodeDetail(id));
    }

    /**
     * 服务详情（真实 OAP 指标、曲线、分位热力、API 与实例排行、慢查询）。
     *
     * @param name 服务名
     * @return 服务详情
     */
    @GetMapping("/services/{name}/overview")
    public ApiResult<Map<String, Object>> serviceOverview(@PathVariable String name) {
        return ApiResult.ok(observabilityService.serviceOverview(name));
    }

    /**
     * 服务 API 列表（搜索 / 排序 / Top N）。
     *
     * @param name    服务名
     * @param keyword 关键字
     * @param sortBy  排序字段
     * @param order   排序方向
     * @param topN    返回条数
     * @return API 列表
     */
    @GetMapping("/services/{name}/apis")
    public ApiResult<Map<String, Object>> serviceApis(@PathVariable String name,
                                                      @RequestParam(defaultValue = "") String keyword,
                                                      @RequestParam(defaultValue = "") String sortBy,
                                                      @RequestParam(defaultValue = "DES") String order,
                                                      @RequestParam(defaultValue = "20") int topN) {
        return ApiResult.ok(observabilityService.serviceApis(name, keyword, sortBy, order, topN));
    }

    /**
     * API 依赖拓扑。
     *
     * <p>端点 ID 是 Base64，可能含 / 与 =，放在 path 中会被容器截断，这里改用查询参数。</p>
     *
     * @param endpointId 端点 ID
     * @return 依赖拓扑
     */
    @GetMapping("/endpoint-dependencies")
    public ApiResult<Map<String, Object>> endpointDependencies(@RequestParam String endpointId) {
        return ApiResult.ok(observabilityService.apiDependency(endpointId));
    }
}
