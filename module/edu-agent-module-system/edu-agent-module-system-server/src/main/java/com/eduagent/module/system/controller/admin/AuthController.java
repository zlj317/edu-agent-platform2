package com.eduagent.module.system.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.security.SessionContext;
import com.eduagent.module.system.controller.admin.vo.CurrentUserRespVO;
import com.eduagent.module.system.controller.admin.vo.LoginReqVO;
import com.eduagent.module.system.controller.admin.vo.LoginRespVO;
import com.eduagent.module.system.service.AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证接口分组：登录、当前用户、登出与公开概览。
 *
 * <p>接口前缀：{@code /api/v1/auth}，URL 与返回字段与旧版 AuthController 完全一致。</p>
 * <p>鉴权要求：</p>
 * <ul>
 *   <li>{@code POST /login}：免鉴权（位于 AuthFilter 白名单）；</li>
 *   <li>{@code GET /me}、{@code POST /logout}：需合法 Bearer Token；</li>
 *   <li>{@code GET /public-summary}：免鉴权（位于 /api/v1/auth/public 白名单前缀）。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    /** 认证服务。 */
    private final AuthService authService;

    /**
     * 构造函数，注入认证服务。
     *
     * @param authService 认证服务
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 账号密码登录。
     *
     * @param body 登录请求体（username、password）
     * @return 登录结果，包含 token、user 与 menus
     */
    @PostMapping("/login")
    public ApiResult<LoginRespVO> login(@RequestBody(required = false) LoginReqVO body) {
        return ApiResult.ok(authService.login(body));
    }

    /**
     * 获取当前登录用户信息与可见菜单。
     *
     * @return 当前用户信息，包含 user 与 menus
     */
    @GetMapping("/me")
    public ApiResult<CurrentUserRespVO> me() {
        // require 保证必须已登录，未登录直接抛 401
        return ApiResult.ok(authService.me(SessionContext.require()));
    }

    /**
     * 退出登录：使当前令牌失效，未登录时静默成功（幂等）。
     *
     * @return 空成功响应
     */
    @PostMapping("/logout")
    public ApiResult<Void> logout() {
        Session session = SessionContext.get();
        if (session != null) {
            authService.logout(session.token());
        }
        return ApiResult.ok();
    }

    /**
     * 公开概览数据：用于登录页展示平台规模指标，不含敏感信息。
     *
     * @return 平台规模统计
     */
    @GetMapping("/public-summary")
    public ApiResult<Map<String, Object>> publicSummary() {
        return ApiResult.ok(authService.publicSummary());
    }
}
