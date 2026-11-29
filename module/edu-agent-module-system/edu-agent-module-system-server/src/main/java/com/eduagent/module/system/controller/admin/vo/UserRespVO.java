package com.eduagent.module.system.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 用户视图 VO（返回给前端，不含密码）。
 *
 * <p>字段与旧版用户 JSON 保持一致：登录 / me 接口额外填充 tenantShortName、plan；
 * 用户列表接口额外填充 lastLoginAt、loginCount30d。为空的扩展字段不参与序列化，
 * 从而在不同接口下输出与旧版完全一致的字段集合。</p>
 *
 * @param id              用户 ID
 * @param username        登录账号
 * @param name            用户姓名
 * @param role            角色编码
 * @param roleName        角色中文名称
 * @param tenantId        租户 ID
 * @param tenantName      租户名称
 * @param org             所属组织
 * @param avatar          头像缩写
 * @param email           邮箱
 * @param phone           手机号
 * @param status          在线状态
 * @param tenantShortName 租户简称（登录 / me 接口填充）
 * @param plan            租户套餐（登录 / me 接口填充）
 * @param lastLoginAt     最近登录时间（用户列表接口填充）
 * @param loginCount30d   近 30 天登录次数（用户列表接口填充）
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserRespVO(String id, String username, String name, String role, String roleName,
                         String tenantId, String tenantName, String org, String avatar, String email,
                         String phone, String status, String tenantShortName, String plan,
                         String lastLoginAt, Integer loginCount30d) {
}
