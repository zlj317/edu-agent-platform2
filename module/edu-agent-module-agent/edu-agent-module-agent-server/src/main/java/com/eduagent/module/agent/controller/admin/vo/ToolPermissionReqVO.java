package com.eduagent.module.agent.controller.admin.vo;

/**
 * 设置角色-工具权限请求 VO。
 *
 * @param role     角色编码，为 null 时默认 student
 * @param toolName 工具名
 * @param allowed  是否授予，为 null 时默认 true
 */
public record ToolPermissionReqVO(String role, String toolName, Boolean allowed) {
}
