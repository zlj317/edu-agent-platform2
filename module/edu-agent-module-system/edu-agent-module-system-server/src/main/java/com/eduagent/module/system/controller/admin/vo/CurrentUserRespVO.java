package com.eduagent.module.system.controller.admin.vo;

import java.util.List;

/**
 * 当前用户响应 VO（对应 /api/v1/auth/me）。
 *
 * @param user  当前用户视图
 * @param menus 当前角色可见菜单
 */
public record CurrentUserRespVO(UserRespVO user, List<MenuRespVO> menus) {
}
