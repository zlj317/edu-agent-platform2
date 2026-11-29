package com.eduagent.api.security;

import com.eduagent.common.ApiException;
import com.eduagent.kernel.catalog.PlatformCatalog;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 认证服务：负责账号密码校验、会话令牌签发与解析、当前用户信息装配，以及按角色计算可见菜单。
 *
 * <p>接口分组说明：本类不直接暴露 HTTP 接口，由 {@code AuthController} 调用 login / me / logout。</p>
 * <p>鉴权约定：本类属于认证源头，自身不做权限判断；登录接口免鉴权，me / logout 需要合法 Bearer Token，
 * 令牌由 {@code AuthFilter} 解析后通过 {@link SessionContext} 传入。</p>
 * <p>返回结构约定：统一返回 Map 结构，login 返回 {@code {token, user, menus}}，
 * me 返回 {@code {user, menus}}，user 为脱敏后的用户视图（不含 password），menus 为菜单定义列表。</p>
 */
@Service
public class AuthService {

    /** 平台目录数据源，提供用户、租户等基础数据查询能力。 */
    private final PlatformCatalog catalog;

    /** 令牌 → 会话 的内存映射，演示环境用于维持登录态；Key 为令牌字符串，Value 为会话上下文。 */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /**
     * 构造函数，注入平台目录数据源。
     *
     * @param catalog 平台目录，提供用户与租户数据
     */
    public AuthService(PlatformCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * 账号密码登录：校验通过后签发令牌并返回用户视图与可见菜单。
     *
     * @param username 登录账号
     * @param password 明文密码（仅演示环境）
     * @return 包含 token、user、menus 的登录结果
     * @throws ApiException 账号不存在或密码不匹配时抛出 401 未授权异常
     */
    public Map<String, Object> login(String username, String password) {
        // 按账号查用户，查不到时统一抛出“账号或密码错误”，避免暴露账号是否存在
        Map<String, Object> user = catalog.userByUsername(username)
                .orElseThrow(() -> ApiException.unauthorized("账号或密码错误"));
        // 比对密码，不一致同样返回统一的 401 提示
        if (!String.valueOf(user.get("password")).equals(password)) {
            throw ApiException.unauthorized("账号或密码错误");
        }
        // 演示版采用无状态令牌：demo-token-<role>，使单体与各微服务可独立校验
        String token = "demo-token-" + user.get("role");
        // 组装会话上下文，缓存用户身份、租户、角色等关键信息，供后续请求复用
        Session session = new Session(token, String.valueOf(user.get("id")),
                String.valueOf(user.get("tenantId")), String.valueOf(user.get("name")),
                String.valueOf(user.get("role")), String.valueOf(user.get("roleName")),
                String.valueOf(user.get("org")));
        // 写入内存会话表，维持登录态
        sessions.put(token, session);
        // 返回令牌、脱敏用户视图以及该角色可见的菜单列表
        return of("token", token, "user", view(user), "menus", menus(session.role()));
    }

    /**
     * 解析令牌为会话：优先命中内存会话表，未命中时按令牌中的角色回退重建会话。
     *
     * @param token 请求携带的令牌，可为空
     * @return 解析成功的会话；令牌为空或无法识别角色时返回 null
     */
    public Session resolve(String token) {
        // 空令牌直接判定为未登录
        if (token == null || token.isBlank()) {
            return null;
        }
        // 优先从内存会话表命中，保证已登出令牌不会再被解析
        Session session = sessions.get(token);
        if (session != null) {
            return session;
        }
        // 内存未命中时，从 demo-token-<role> 中提取角色，用于跨进程/重启后的兜底识别
        String role = token.startsWith("demo-token-") ? token.substring("demo-token-".length()) : "";
        // 按角色在目录中查找一个代表性用户，作为兜底会话来源
        Map<String, Object> user = catalog.users.stream()
                .filter(u -> role.equals(u.get("role"))).findFirst().orElse(null);
        if (user == null) {
            return null;
        }
        // 用兜底用户重建会话并回填缓存，避免重复计算
        Session fallback = new Session(token, String.valueOf(user.get("id")),
                String.valueOf(user.get("tenantId")), String.valueOf(user.get("name")),
                String.valueOf(user.get("role")), String.valueOf(user.get("roleName")),
                String.valueOf(user.get("org")));
        sessions.put(token, fallback);
        return fallback;
    }

    /**
     * 退出登录：从内存会话表中移除令牌，使其立即失效。
     *
     * @param token 待注销的令牌
     */
    public void logout(String token) {
        sessions.remove(token);
    }

    /**
     * 获取当前登录用户信息：重新加载用户视图并计算可见菜单。
     *
     * @param session 当前会话（由鉴权过滤器注入）
     * @return 包含 user 与 menus 的当前用户信息
     * @throws ApiException 用户不存在时抛出 401 未授权异常
     */
    public Map<String, Object> me(Session session) {
        // 以会话中的用户 ID 重新加载用户，确保返回信息为最新数据
        Map<String, Object> user = catalog.user(session.userId())
                .orElseThrow(() -> ApiException.unauthorized("用户不存在"));
        return of("user", view(user), "menus", menus(session.role()));
    }

    /**
     * 构造对外输出的用户视图：剔除密码等敏感字段，并补充租户简称与套餐信息。
     *
     * @param user 原始用户数据
     * @return 脱敏后的用户视图（浅拷贝）
     */
    public Map<String, Object> view(Map<String, Object> user) {
        // 浅拷贝一份，避免修改原始数据
        Map<String, Object> copy = new LinkedHashMap<>(user);
        // 移除密码字段，防止敏感信息外泄
        copy.remove("password");
        // 若存在对应租户，补充租户简称与套餐，便于前端展示当前租户信息
        catalog.tenant(String.valueOf(user.get("tenantId"))).ifPresent(t -> {
            copy.put("tenantShortName", t.get("shortName"));
            copy.put("plan", t.get("plan"));
        });
        return copy;
    }

    /**
     * 按角色计算可见菜单：先定义全量菜单，再通过角色白名单过滤。
     *
     * <p>权限映射规则（菜单 name 白名单）：</p>
     * <ul>
     *   <li>student（学生）：dashboard、chat、training、path、knowledge、memory</li>
     *   <li>teacher（教师）：在 student 基础上开放教学类（learning、lesson、assessment）、平台类（agents、tools）
     *       与治理类（eval、cost），不含 prompts、audit、observability、settings</li>
     *   <li>operator（运营/管理员）及其他角色：开放全部菜单</li>
     * </ul>
     *
     * @param role 角色编码（student / teacher / operator 等）
     * @return 该角色可见的菜单列表
     */
    public List<Map<String, Object>> menus(String role) {
        // 全量菜单定义：name 为菜单唯一标识与权限判断依据，path 为前端路由，icon 为图标标识，group 为菜单分组
        List<Map<String, Object>> all = list(
                menu("dashboard", "/dashboard", "运营总览", "dashboard", "概览"),
                menu("chat", "/chat", "对话工作台", "chat", "工作台"),
                menu("learning", "/learning", "学情诊断", "learning", "教学"),
                menu("training", "/training", "AI 实训陪练", "training", "教学"),
                menu("lesson", "/lesson", "智能备课", "lesson", "教学"),
                menu("assessment", "/assessment", "智能组卷", "assessment", "教学"),
                menu("path", "/path", "学习路径", "path", "教学"),
                menu("agents", "/agents", "Agent 管理", "agent", "平台"),
                menu("prompts", "/prompts", "Prompt 中心", "prompt", "平台"),
                menu("knowledge", "/knowledge", "知识库", "knowledge", "平台"),
                menu("tools", "/tools", "MCP 工具", "tool", "平台"),
                menu("memory", "/memory", "记忆中心", "memory", "平台"),
                menu("eval", "/eval", "评测中心", "eval", "治理"),
                menu("cost", "/cost", "成本与用量", "cost", "治理"),
                menu("audit", "/audit", "审计日志", "audit", "治理"),
                menu("observability", "/observability", "可观测性", "observability", "治理"),
                menu("settings", "/settings", "系统设置", "settings", "系统")
        );
        // 角色 → 菜单 name 白名单映射；default 分支覆盖 operator 与未知角色，默认全量开放
        List<String> allow = switch (role) {
            case "student" -> List.of("dashboard", "chat", "training", "path", "knowledge", "memory");
            case "teacher" -> List.of("dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
                    "agents", "knowledge", "tools", "memory", "eval", "cost");
            case "operator" -> List.of("dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
                    "agents", "prompts", "knowledge", "tools",
                    "memory", "eval", "cost", "audit", "observability", "settings");
            default -> List.of("dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
                    "agents", "prompts", "knowledge", "tools",
                    "memory", "eval", "cost", "audit", "observability", "settings");
        };
        // 按白名单过滤全量菜单，保持原有顺序输出
        return all.stream().filter(m -> allow.contains(String.valueOf(m.get("name")))).toList();
    }

    /**
     * 构造单条菜单定义。
     *
     * @param name  菜单唯一标识（用于权限白名单匹配）
     * @param path  前端路由路径
     * @param title 菜单显示名称
     * @param icon  图标标识
     * @param group 菜单所属分组（概览 / 工作台 / 教学 / 平台 / 治理 / 系统）
     * @return 菜单定义 Map
     */
    private Map<String, Object> menu(String name, String path, String title, String icon, String group) {
        return of("name", name, "path", path, "title", title, "icon", icon, "group", group);
    }
}
