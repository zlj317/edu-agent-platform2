package com.eduagent.module.govern.service;

import java.util.Map;

/**
 * 运营看板服务：KPI、趋势、分布、告警与健康的真实聚合。
 */
public interface DashboardService {

    /**
     * 生成运营总览。
     *
     * @param tenantId 租户 ID，空表示全平台
     * @param userId   用户 ID
     * @param days     趋势窗口天数
     * @return 总览视图
     */
    Map<String, Object> overview(String tenantId, String userId, int days);
}
