package com.eduagent.module.govern.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.govern.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 运营看板接口，路径与旧版完全一致：{@code GET /api/v1/dashboard/overview}。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    /** 看板服务。 */
    private final DashboardService dashboardService;

    /**
     * 构造函数。
     *
     * @param dashboardService 看板服务
     */
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * 查询运营总览。
     *
     * @param days 趋势窗口天数，默认 7
     * @return 总览
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview(@RequestParam(defaultValue = "7") int days) {
        Session session = RequestSupport.session();
        return ApiResult.ok(dashboardService.overview(session.tenantId(), session.userId(), days));
    }
}
