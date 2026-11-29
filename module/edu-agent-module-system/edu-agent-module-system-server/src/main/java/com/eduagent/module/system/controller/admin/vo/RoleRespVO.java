package com.eduagent.module.system.controller.admin.vo;

/**
 * 角色视图 VO。
 *
 * @param id          角色 ID
 * @param code        角色编码
 * @param name        角色中文名称
 * @param description 角色说明
 */
public record RoleRespVO(String id, String code, String name, String description) {
}
