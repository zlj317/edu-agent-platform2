package com.eduagent.module.govern.service;

import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;

import java.util.List;
import java.util.Map;

/**
 * 可观测性服务：真实拓扑、轨迹、告警、指标与事件。
 */
public interface ObservabilityService {

    /**
     * 查询服务拓扑。
     *
     * @return 拓扑视图
     */
    Map<String, Object> topology();

    /**
     * 查询最近链路概览。
     *
     * @param limit 条数上限
     * @return 链路列表
     */
    List<Map<String, Object>> recentTraces(int limit);

    /**
     * 查询链路步骤明细。
     *
     * @param traceId 链路 ID
     * @return 步骤列表
     */
    List<TraceStepRespVO> traceDetail(String traceId);

    /**
     * 查询当前告警。
     *
     * @return 告警列表
     */
    List<Map<String, Object>> alerts();

    /**
     * 查询指标曲线与 SLO。
     *
     * @param points 采样点数
     * @return 指标视图
     */
    Map<String, Object> metrics(int points);

    /**
     * 查询最近事件。
     *
     * @param limit 条数上限
     * @return 事件列表
     */
    List<Map<String, Object>> events(int limit);

    /**
     * 查询拓扑节点详情（深色拓扑右侧面板）。
     *
     * @param nodeId 节点 ID
     * @return 节点详情
     */
    Map<String, Object> nodeDetail(String nodeId);

    /**
     * 查询服务详情（概览指标、曲线、分位热力、API 与实例排行、慢查询）。
     *
     * @param serviceName 服务名
     * @return 服务详情
     */
    Map<String, Object> serviceOverview(String serviceName);

    /**
     * 查询服务 API 列表。
     *
     * @param serviceName 服务名
     * @param keyword     关键字
     * @param sortBy      排序字段
     * @param order       排序方向
     * @param topN        返回条数
     * @return API 列表视图
     */
    Map<String, Object> serviceApis(String serviceName, String keyword, String sortBy, String order, int topN);

    /**
     * 查询 API 依赖拓扑。
     *
     * @param endpointId 端点 ID
     * @return 依赖拓扑视图
     */
    Map<String, Object> apiDependency(String endpointId);
}
