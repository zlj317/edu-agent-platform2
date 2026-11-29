package com.eduagent.api.web;

import com.eduagent.api.security.AuthService;
import com.eduagent.api.security.Session;
import com.eduagent.api.security.SessionContext;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.catalog.PlatformCatalog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static com.eduagent.common.Maps.of;

/**
 * 认证接口分组：登录、当前用户、登出与公开概览。
 *
 * <p>接口前缀：{@code /api/v1/auth}。</p>
 * <p>鉴权要求：</p>
 * <ul>
 *   <li>{@code POST /login}：免鉴权（位于 AuthFilter 白名单）；</li>
 *   <li>{@code GET /me}、{@code POST /logout}：需合法 Bearer Token；</li>
 *   <li>{@code GET /public-summary}：免鉴权（位于 /api/v1/auth/public 白名单前缀）。</li>
 * </ul>
 * <p>返回结构约定：统一 {@code ApiResult<T>}；登录返回 token、user、menus，me 返回 user、menus。</p>
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    /** 认证服务，负责账号校验、令牌签发与用户信息装配。 */
    private final AuthService authService;

    /** 平台目录，用于读取 Agent/模型等静态统计（公开概览接口使用）。 */
    private final PlatformCatalog catalog;

    /**
     * 构造函数，注入认证服务与平台目录。
     *
     * @param authService 认证服务
     * @param catalog     平台目录
     */
    public AuthController(AuthService authService, PlatformCatalog catalog) {
        this.authService = authService;
        this.catalog = catalog;
    }

    /**
     * 账号密码登录。
     *
     * @param body 请求体，读取 username 与 password 字段
     * @return 登录结果，包含 token、user（脱敏）与 menus
     * @throws com.eduagent.common.ApiException 账号或密码错误时抛出 401
     */
    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        // 从请求体解析账号密码（缺省为空串），交由认证服务校验并签发令牌
        return ApiResult.ok(authService.login(RequestSupport.str(body, "username", ""),
                RequestSupport.str(body, "password", "")));
    }

    /**
     * 获取当前登录用户信息与可见菜单。
     *
     * @return 当前用户信息，包含 user 与 menus
     * @throws com.eduagent.common.ApiException 未登录时抛出 401
     */
    @GetMapping("/me")
    public ApiResult<Map<String, Object>> me() {
        // require 保证必须已登录，未登录直接抛 401
        return ApiResult.ok(authService.me(SessionContext.require()));
    }

    /**
     * 退出登录：从会话表中移除当前令牌，使其失效。
     *
     * @param authorization Authorization 请求头（可选，实际以会话上下文为准）
     * @return 空成功响应
     */
    @PostMapping("/logout")
    public ApiResult<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        // 取当前会话；若未登录则静默返回成功，保证登出接口幂等
        Session session = SessionContext.get();
        if (session != null) {
            authService.logout(session.token());
        }
        return ApiResult.ok();
    }

    /**
     * 公开概览数据：用于登录页等未登录场景展示平台规模指标，不含敏感信息。
     *
     * @return 平台规模统计（租户、用户、Agent、文档、模型等）
     */
    @GetMapping("/public-summary")
    public ApiResult<Map<String, Object>> publicSummary() {
        // 部分指标基于目录规模推算（如 agents 在现有数量上补 18 个演示 Agent），仅用于展示
        return ApiResult.ok(of(
                "tenants", 50, "users", 1_500_000, "agents", catalog.agents.size() + 18,
                "documents", 48620, "chunks", 1_280_000, "qpsPeak", 812,
                "availability", "99.97%", "providers", 4, "models", catalog.models.size(),
                "features", new String[]{"RAG 引用溯源", "MCP 工具生态", "三层记忆", "Prompt 灰度",
                        "双库兼容", "全链路可观测"}));
    }
}
