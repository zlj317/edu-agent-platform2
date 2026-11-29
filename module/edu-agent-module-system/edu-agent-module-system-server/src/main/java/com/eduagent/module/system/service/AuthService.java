package com.eduagent.module.system.service;

import com.eduagent.framework.security.Session;
import com.eduagent.framework.security.TokenAuthenticator;
import com.eduagent.module.system.controller.admin.vo.CurrentUserRespVO;
import com.eduagent.module.system.controller.admin.vo.LoginReqVO;
import com.eduagent.module.system.controller.admin.vo.LoginRespVO;
import com.eduagent.module.system.controller.admin.vo.MenuRespVO;

import java.util.List;
import java.util.Map;

/**
 * 认证服务接口：登录、当前用户、登出、菜单查询与公开概览。
 *
 * <p>继承 {@link TokenAuthenticator}，向框架层的鉴权过滤器提供「令牌 → 会话」能力。</p>
 */
public interface AuthService extends TokenAuthenticator {

    /**
     * 账号密码登录。
     *
     * @param reqVO 登录请求（账号 + 密码）
     * @return 登录结果（令牌、用户视图、可见菜单）
     */
    LoginRespVO login(LoginReqVO reqVO);

    /**
     * 获取当前登录用户信息与可见菜单。
     *
     * @param session 当前会话
     * @return 当前用户信息
     */
    CurrentUserRespVO me(Session session);

    /**
     * 退出登录。
     *
     * @param token 待失效的令牌
     */
    void logout(String token);

    /**
     * 查询指定角色的可见菜单。
     *
     * @param role 角色编码
     * @return 菜单列表
     */
    List<MenuRespVO> menus(String role);

    /**
     * 登录页公开概览数据（不含敏感信息）。
     *
     * @return 平台规模统计
     */
    Map<String, Object> publicSummary();
}
