package com.eduagent.module.govern.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 治理域内部服务契约。
 *
 * <p>供其它服务获取平台健康摘要，用于启动自检与容量面板聚合。</p>
 */
@FeignClient(name = "edu-agent-govern", path = "/internal")
public interface GovernApi {

    /**
     * 查询治理摘要。
     *
     * @return 治理摘要
     */
    @GetMapping("/dashboard/summary")
    DashboardSummaryDTO dashboardSummary();
}
