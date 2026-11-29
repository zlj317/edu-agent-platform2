package com.eduagent.api.security;

/**
 * 当前登录会话上下文。
 *
 * @param token    登录令牌（演示环境形如 demo-token-<role>）
 * @param userId   用户唯一标识
 * @param tenantId 所属租户 ID
 * @param userName 用户显示名称
 * @param role     角色编码（student / teacher / operator 等），用于菜单与权限判断
 * @param roleName 角色中文名称
 * @param org      所属组织/机构
 */
public record Session(String token, String userId, String tenantId, String userName,
                      String role, String roleName, String org) {
}
