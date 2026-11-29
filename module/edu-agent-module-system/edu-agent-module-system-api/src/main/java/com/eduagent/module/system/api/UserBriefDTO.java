package com.eduagent.module.system.api;

/**
 * 用户简要信息。
 *
 * @param id       用户 ID
 * @param name     用户姓名
 * @param role     角色编码
 * @param tenantId 租户 ID
 */
public record UserBriefDTO(String id, String name, String role, String tenantId) {
}
