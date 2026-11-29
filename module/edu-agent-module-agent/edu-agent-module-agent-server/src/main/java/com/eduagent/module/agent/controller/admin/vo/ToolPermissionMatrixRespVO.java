package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 角色-工具权限矩阵 VO，字段与旧版 permissions JSON 完全一致。
 *
 * @param roles 各角色的工具授权情况
 * @param tools 工具简表
 */
public record ToolPermissionMatrixRespVO(List<RolePermission> roles, List<ToolPermission> tools) {

    /**
     * 单个角色的权限。
     *
     * @param role     角色编码
     * @param roleName 角色中文名
     * @param tools    该角色对各工具的授权情况
     */
    public record RolePermission(String role, String roleName, List<ToolAccess> tools) {
    }

    /**
     * 单个工具的授权情况。
     *
     * @param name        工具名
     * @param displayName 展示名
     * @param allowed     是否授权
     */
    public record ToolAccess(String name, String displayName, Boolean allowed) {
    }

    /**
     * 工具简表项。
     *
     * @param name             工具名
     * @param displayName      展示名
     * @param readOnly         是否只读
     * @param requiresApproval 是否需要审批
     */
    public record ToolPermission(String name, String displayName, Boolean readOnly,
                                 Boolean requiresApproval) {
    }
}
