package com.eduagent.module.system.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.system.service.SystemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 系统 App 端接口：面向登录用户提供平台只读概览。
 *
 * <p>与 admin 端 {@code /api/v1/system} 分离，便于 C 端按最小字段授权。</p>
 */
@RestController
@RequestMapping("/api/v1/app/system")
public class AppSystemController {

    /** 系统管理服务。 */
    private final SystemService systemService;

    /**
     * 构造函数。
     *
     * @param systemService 系统管理服务
     */
    public AppSystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    /**
     * 查询平台概览（持平 admin 概览，供 App 首页展示）。
     *
     * @return 平台概览
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        // 强制登录态校验
        RequestSupport.session();
        return ApiResult.ok(systemService.overview());
    }
}
