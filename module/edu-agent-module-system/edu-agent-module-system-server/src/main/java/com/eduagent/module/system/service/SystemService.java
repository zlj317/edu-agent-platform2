package com.eduagent.module.system.service;

import com.eduagent.module.system.controller.admin.vo.MenuRespVO;
import com.eduagent.module.system.controller.admin.vo.RoleRespVO;
import com.eduagent.module.system.controller.admin.vo.TenantRespVO;
import com.eduagent.module.system.controller.admin.vo.UserRespVO;

import java.util.List;
import java.util.Map;

/**
 * 系统管理服务接口：租户、用户、角色、菜单与平台总览。
 */
public interface SystemService {

    /**
     * 查询租户列表（含用量百分比与用户数）。
     *
     * @return 租户视图列表
     */
    List<TenantRespVO> listTenants();

    /**
     * 查询用户列表（脱敏）。
     *
     * @return 用户视图列表
     */
    List<UserRespVO> listUsers();

    /**
     * 查询角色列表。
     *
     * @return 角色视图列表
     */
    List<RoleRespVO> listRoles();

    /**
     * 查询全量菜单。
     *
     * @return 菜单视图列表
     */
    List<MenuRespVO> listMenus();

    /**
     * 查询平台总览。
     *
     * @return 平台总览数据
     */
    Map<String, Object> overview();
}
