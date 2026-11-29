package com.eduagent.module.system.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 菜单数据对象，对应表 {@code system_menu}。
 *
 * <p>菜单字段与旧版返回一致：name / path / title / icon / group；
 * 其中 group 为 SQL 保留字，落库列名使用 {@code menu_group}。</p>
 */
@TableName("system_menu")
public class MenuDO extends BaseDO {

    /** 菜单 ID，主键（如 M-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 菜单唯一标识（用于权限白名单匹配）。 */
    private String name;

    /** 前端路由路径。 */
    private String path;

    /** 菜单显示名称。 */
    private String title;

    /** 图标标识。 */
    private String icon;

    /** 菜单分组（概览 / 工作台 / 教学 / 平台 / 治理 / 系统）。 */
    @TableField("menu_group")
    private String menuGroup;

    /** 排序值，数值越小越靠前。 */
    private Integer sort;

    /** 获取菜单 ID。 @return 菜单 ID */
    public String getId() { return id; }

    /** 设置菜单 ID。 @param id 菜单 ID */
    public void setId(String id) { this.id = id; }

    /** 获取菜单唯一标识。 @return 菜单唯一标识 */
    public String getName() { return name; }

    /** 设置菜单唯一标识。 @param name 菜单唯一标识 */
    public void setName(String name) { this.name = name; }

    /** 获取前端路由路径。 @return 前端路由路径 */
    public String getPath() { return path; }

    /** 设置前端路由路径。 @param path 前端路由路径 */
    public void setPath(String path) { this.path = path; }

    /** 获取菜单显示名称。 @return 菜单显示名称 */
    public String getTitle() { return title; }

    /** 设置菜单显示名称。 @param title 菜单显示名称 */
    public void setTitle(String title) { this.title = title; }

    /** 获取图标标识。 @return 图标标识 */
    public String getIcon() { return icon; }

    /** 设置图标标识。 @param icon 图标标识 */
    public void setIcon(String icon) { this.icon = icon; }

    /** 获取菜单分组。 @return 菜单分组 */
    public String getMenuGroup() { return menuGroup; }

    /** 设置菜单分组。 @param menuGroup 菜单分组 */
    public void setMenuGroup(String menuGroup) { this.menuGroup = menuGroup; }

    /** 获取排序值。 @return 排序值 */
    public Integer getSort() { return sort; }

    /** 设置排序值。 @param sort 排序值 */
    public void setSort(Integer sort) { this.sort = sort; }
}
