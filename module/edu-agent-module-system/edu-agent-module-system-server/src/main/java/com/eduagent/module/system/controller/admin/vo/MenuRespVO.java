package com.eduagent.module.system.controller.admin.vo;

/**
 * 菜单视图 VO。
 *
 * <p>字段与旧版菜单 JSON 完全一致。</p>
 *
 * @param name  菜单唯一标识（权限白名单匹配依据）
 * @param path  前端路由路径
 * @param title 菜单显示名称
 * @param icon  图标标识
 * @param group 菜单分组
 */
public record MenuRespVO(String name, String path, String title, String icon, String group) {
}
