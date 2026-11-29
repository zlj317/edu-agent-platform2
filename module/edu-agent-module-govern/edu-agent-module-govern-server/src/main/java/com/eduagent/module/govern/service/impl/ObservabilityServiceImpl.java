package com.eduagent.module.govern.service.impl;

import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.govern.manager.AlertManager;
import com.eduagent.module.govern.manager.MetricsQueryManager;
import com.eduagent.module.govern.manager.SloManager;
import com.eduagent.module.govern.manager.TopologyManager;
import com.eduagent.module.govern.manager.TraceQueryManager;
import com.eduagent.module.govern.service.EventService;
import com.eduagent.module.govern.service.ObservabilityService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 可观测性服务实现：聚合真实拓扑、轨迹、告警、指标与事件。
 *
 * <p>所有数据均来自运行时注册表、真实探活、数据库轨迹与事件表，不再包含任何演示常量。</p>
 */
@Service
public class ObservabilityServiceImpl implements ObservabilityService {

    /** 拓扑管理器。 */
    private final TopologyManager topologyManager;

    /** 指标查询管理器。 */
    private final MetricsQueryManager metricsQueryManager;

    /** SLO 管理器。 */
    private final SloManager sloManager;

    /** 告警管理器。 */
    private final AlertManager alertManager;

    /** 轨迹查询管理器。 */
    private final TraceQueryManager traceQueryManager;

    /** 事件服务。 */
    private final EventService eventService;

    /** 下钻管理器。 */
    private final com.eduagent.module.govern.manager.ObservabilityDetailManager detailManager;

    /**
     * 构造函数。
     *
     * @param topologyManager     拓扑管理器
     * @param metricsQueryManager 指标查询管理器
     * @param sloManager          SLO 管理器
     * @param alertManager        告警管理器
     * @param traceQueryManager   轨迹查询管理器
     * @param eventService        事件服务
     * @param detailManager       下钻管理器
     */
    public ObservabilityServiceImpl(TopologyManager topologyManager, MetricsQueryManager metricsQueryManager,
                                    SloManager sloManager, AlertManager alertManager,
                                    TraceQueryManager traceQueryManager, EventService eventService,
                                    com.eduagent.module.govern.manager.ObservabilityDetailManager detailManager) {
        this.topologyManager = topologyManager;
        this.metricsQueryManager = metricsQueryManager;
        this.sloManager = sloManager;
        this.alertManager = alertManager;
        this.traceQueryManager = traceQueryManager;
        this.eventService = eventService;
        this.detailManager = detailManager;
    }

    /**
     * 查询服务拓扑。
     *
     * @return 拓扑视图
     */
    @Override
    public Map<String, Object> topology() {
        return topologyManager.topology();
    }

    /**
     * 查询最近链路。
     *
     * @param limit 条数上限
     * @return 链路列表
     */
    @Override
    public List<Map<String, Object>> recentTraces(int limit) {
        return traceQueryManager.recentTraces(limit);
    }

    /**
     * 查询链路步骤明细。
     *
     * @param traceId 链路 ID
     * @return 步骤列表
     */
    @Override
    public List<TraceStepRespVO> traceDetail(String traceId) {
        return traceQueryManager.traceDetail(traceId);
    }

    /**
     * 查询当前告警。
     *
     * @return 告警列表
     */
    @Override
    public List<Map<String, Object>> alerts() {
        return alertManager.alerts();
    }

    /**
     * 查询指标曲线与 SLO。
     *
     * @param points 采样点数
     * @return 指标视图
     */
    @Override
    public Map<String, Object> metrics(int points) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("series", metricsQueryManager.series(points));
        result.put("window", "5m");
        result.put("slo", sloManager.slo());
        return result;
    }

    /**
     * 查询最近事件。
     *
     * @param limit 条数上限
     * @return 事件列表
     */
    @Override
    public List<Map<String, Object>> events(int limit) {
        return eventService.recent(limit);
    }

    /**
     * 查询拓扑节点详情。
     *
     * @param nodeId 节点 ID
     * @return 节点详情
     */
    @Override
    public Map<String, Object> nodeDetail(String nodeId) {
        return detailManager.nodeDetail(nodeId);
    }

    /**
     * 查询服务详情。
     *
     * @param serviceName 服务名
     * @return 服务详情
     */
    @Override
    public Map<String, Object> serviceOverview(String serviceName) {
        return detailManager.serviceOverview(serviceName);
    }

    /**
     * 查询服务 API 列表。
     *
     * @param serviceName 服务名
     * @param keyword     关键字
     * @param sortBy      排序字段
     * @param order       排序方向
     * @param topN        返回条数
     * @return API 列表
     */
    @Override
    public Map<String, Object> serviceApis(String serviceName, String keyword, String sortBy, String order,
                                           int topN) {
        return detailManager.serviceApis(serviceName, keyword, sortBy, order, topN);
    }

    /**
     * 查询 API 依赖拓扑。
     *
     * @param endpointId 端点 ID
     * @return 依赖拓扑
     */
    @Override
    public Map<String, Object> apiDependency(String endpointId) {
        return detailManager.apiDependency(endpointId);
    }
}
