package com.eduagent.module.system.controller.admin.vo;

import java.util.List;

/**
 * 登录响应 VO。
 *
 * @param token 登录令牌（demo-token-&lt;role&gt;）
 * @param user  脱敏后的用户视图
 * @param menus 该角色可见菜单
 */
public record LoginRespVO(String token, UserRespVO user, List<MenuRespVO> menus) {
}
