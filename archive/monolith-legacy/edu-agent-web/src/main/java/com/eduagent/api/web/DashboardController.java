package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.dashboard.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 运营总览接口分组：提供首页仪表盘的聚合统计数据。
 *
 * <p>接口前缀：{@code /api/v1/dashboard}。</p>
 * <p>鉴权要求：需登录（Bearer Token），数据按当前会话的租户与用户维度隔离。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为概览聚合结果。</p>
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    /** 仪表盘统计服务，负责按租户/用户聚合指标。 */
    private final DashboardService dashboardService;

    /**
     * 构造函数，注入仪表盘统计服务。
     *
     * @param dashboardService 仪表盘统计服务
     */
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * 获取运营总览数据。
     *
     * @param days 统计时间窗口，单位：天，默认 14 天
     * @return 统一响应结构，data 为总览指标
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview(@RequestParam(defaultValue = "14") int days) {
        // 从会话中取租户与用户维度，保证数据按权限范围隔离
        Session session = RequestSupport.session();
        return ApiResult.ok(dashboardService.overview(session.tenantId(), session.userId(), days));
    }
}
