package com.eduagent.module.system.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.module.system.controller.admin.vo.MenuRespVO;
import com.eduagent.module.system.controller.admin.vo.RoleRespVO;
import com.eduagent.module.system.controller.admin.vo.TenantRespVO;
import com.eduagent.module.system.controller.admin.vo.UserRespVO;
import com.eduagent.module.system.service.SystemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 系统设置接口分组：租户、用户、角色、菜单与平台总览。
 *
 * <p>接口前缀：{@code /api/v1/system}；数据全部来自 MySQL（MyBatis-Plus），
 * Controller 只调用 Service，不直接访问 Mapper。</p>
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    /** 系统管理服务。 */
    private final SystemService systemService;

    /**
     * 构造函数，注入系统管理服务。
     *
     * @param systemService 系统管理服务
     */
    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    /**
     * 查询租户列表（含用量百分比、用户数与 Agent 数量）。
     *
     * @return 租户列表
     */
    @GetMapping("/tenants")
    public ApiResult<List<TenantRespVO>> tenants() {
        return ApiResult.ok(systemService.listTenants());
    }

    /**
     * 查询用户列表（脱敏）。
     *
     * @return 用户列表
     */
    @GetMapping("/users")
    public ApiResult<List<UserRespVO>> users() {
        return ApiResult.ok(systemService.listUsers());
    }

    /**
     * 查询角色列表。
     *
     * @return 角色列表
     */
    @GetMapping("/roles")
    public ApiResult<List<RoleRespVO>> roles() {
        return ApiResult.ok(systemService.listRoles());
    }

    /**
     * 查询菜单列表。
     *
     * @return 菜单列表
     */
    @GetMapping("/menus")
    public ApiResult<List<MenuRespVO>> menus() {
        return ApiResult.ok(systemService.listMenus());
    }

    /**
     * 查询平台总览。
     *
     * @return 平台总览数据
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        return ApiResult.ok(systemService.overview());
    }
}
