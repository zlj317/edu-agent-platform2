package com.eduagent.module.system.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 角色-菜单关联数据对象，对应表 {@code system_role_menu}。
 *
 * <p>用于按角色查询可见菜单，是菜单权限的最小数据单元。</p>
 */
@TableName("system_role_menu")
public class RoleMenuDO extends BaseDO {

    /** 关联 ID，主键（如 R-STUDENT-M-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 角色 ID。 */
    private String roleId;

    /** 菜单 ID。 */
    private String menuId;

    /** 获取关联 ID。 @return 关联 ID */
    public String getId() { return id; }

    /** 设置关联 ID。 @param id 关联 ID */
    public void setId(String id) { this.id = id; }

    /** 获取角色 ID。 @return 角色 ID */
    public String getRoleId() { return roleId; }

    /** 设置角色 ID。 @param roleId 角色 ID */
    public void setRoleId(String roleId) { this.roleId = roleId; }

    /** 获取菜单 ID。 @return 菜单 ID */
    public String getMenuId() { return menuId; }

    /** 设置菜单 ID。 @param menuId 菜单 ID */
    public void setMenuId(String menuId) { this.menuId = menuId; }
}
