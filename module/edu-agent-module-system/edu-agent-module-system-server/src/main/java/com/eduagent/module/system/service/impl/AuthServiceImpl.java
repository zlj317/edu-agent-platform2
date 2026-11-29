package com.eduagent.module.system.service.impl;

import com.eduagent.common.ApiException;
import com.eduagent.framework.security.Session;
import com.eduagent.module.system.controller.admin.vo.CurrentUserRespVO;
import com.eduagent.module.system.controller.admin.vo.LoginReqVO;
import com.eduagent.module.system.controller.admin.vo.LoginRespVO;
import com.eduagent.module.system.controller.admin.vo.MenuRespVO;
import com.eduagent.module.system.convert.MenuConvert;
import com.eduagent.module.system.convert.UserConvert;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import com.eduagent.module.system.dal.dataobject.UserDO;
import com.eduagent.module.system.manager.AuthManager;
import com.eduagent.module.system.service.AuthService;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.eduagent.common.Maps.of;

/**
 * 认证服务实现：MySQL 校验账号密码，Redis 保存会话，Redis 不可用时回退内存。
 *
 * <p>令牌规则沿用旧版：{@code demo-token-<role>}；
 * Redis Key 为 {@code eduagent:session:<token>}，TTL 8 小时。
 * 本地内存仅作为 Redis 故障时的兜底，同样按 8 小时过期。</p>
 */
@Service
public class AuthServiceImpl implements AuthService {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    /** 会话 Key 前缀。 */
    private static final String SESSION_KEY_PREFIX = "eduagent:session:";

    /** 演示令牌前缀。 */
    private static final String TOKEN_PREFIX = "demo-token-";

    /** 会话有效期：8 小时。 */
    private static final long SESSION_TTL_SECONDS = 8 * 60 * 60L;

    /** 登录失败统一提示，避免暴露账号是否存在。 */
    private static final String LOGIN_FAILED_MESSAGE = "账号或密码错误";

    /** 系统数据管理器。 */
    private final AuthManager authManager;

    /** 字符串 Redis 模板，用于保存会话 JSON。 */
    private final StringRedisTemplate stringRedisTemplate;

    /** JSON 序列化器，负责会话对象的序列化与反序列化。 */
    private final ObjectMapper objectMapper;

    /** Redis 不可用时的本地会话兜底缓存。 */
    private final Map<String, MemorySession> memorySessions = new ConcurrentHashMap<>();

    /**
     * 构造函数，注入依赖。
     *
     * @param authManager         系统数据管理器
     * @param stringRedisTemplate 字符串 Redis 模板
     * @param objectMapper        JSON 序列化器
     */
    public AuthServiceImpl(AuthManager authManager, StringRedisTemplate stringRedisTemplate,
                           ObjectMapper objectMapper) {
        this.authManager = authManager;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 账号密码登录：校验通过后签发令牌、写入会话并返回用户视图与可见菜单。
     *
     * @param reqVO 登录请求
     * @return 登录结果
     * @throws ApiException 账号不存在或密码不匹配时抛出 401
     */
    @Override
    public LoginRespVO login(LoginReqVO reqVO) {
        String username = reqVO == null ? null : reqVO.username();
        String password = reqVO == null ? null : reqVO.password();
        // 按账号查用户，查不到时统一提示，避免暴露账号是否存在
        UserDO user = authManager.findUserByUsername(username);
        if (user == null || !user.getPassword().equals(password)) {
            throw ApiException.unauthorized(LOGIN_FAILED_MESSAGE);
        }
        // 演示版无状态令牌：demo-token-<role>
        String token = TOKEN_PREFIX + user.getRole();
        Session session = buildSession(token, user);
        saveSession(session);
        TenantDO tenant = authManager.findTenantById(user.getTenantId());
        // 返回令牌、脱敏用户视图与角色可见菜单
        return new LoginRespVO(token, UserConvert.toView(user, tenant),
                MenuConvert.toRespList(authManager.findMenusByRole(user.getRole())));
    }

    /**
     * 解析令牌为会话：优先读取 Redis，其次读取本地兜底缓存，最后按令牌角色重建。
     *
     * @param token 请求令牌，可为空
     * @return 会话；无法识别时返回 null
     */
    @Override
    public Session authenticate(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session cached = readSession(token);
        if (cached != null) {
            return cached;
        }
        // 缓存未命中时，从 demo-token-<role> 提取角色，用该角色代表用户重建会话
        if (!token.startsWith(TOKEN_PREFIX)) {
            return null;
        }
        String role = token.substring(TOKEN_PREFIX.length());
        UserDO user = authManager.findFirstUserByRole(role);
        if (user == null) {
            return null;
        }
        Session rebuilt = buildSession(token, user);
        saveSession(rebuilt);
        return rebuilt;
    }

    /**
     * 退出登录：删除 Redis 与会话缓存中的令牌。
     *
     * @param token 待失效的令牌
     */
    @Override
    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        memorySessions.remove(token);
        try {
            stringRedisTemplate.delete(SESSION_KEY_PREFIX + token);
        } catch (Exception e) {
            // Redis 不可用时仅记录告警，内存缓存已清理即可保证当前实例登出
            log.warn("登出时删除 Redis 会话失败: {}", e.getMessage());
        }
    }

    /**
     * 获取当前登录用户信息与菜单。
     *
     * @param session 当前会话
     * @return 当前用户信息
     * @throws ApiException 用户不存在时抛出 401
     */
    @Override
    public CurrentUserRespVO me(Session session) {
        UserDO user = authManager.findUserById(session.userId());
        if (user == null) {
            throw ApiException.unauthorized("用户不存在");
        }
        TenantDO tenant = authManager.findTenantById(user.getTenantId());
        return new CurrentUserRespVO(UserConvert.toView(user, tenant),
                MenuConvert.toRespList(authManager.findMenusByRole(session.role())));
    }

    /**
     * 查询指定角色的可见菜单。
     *
     * @param role 角色编码
     * @return 菜单列表
     */
    @Override
    public List<MenuRespVO> menus(String role) {
        return MenuConvert.toRespList(authManager.findMenusByRole(role));
    }

    /**
     * 登录页公开概览数据，字段与旧版 /api/v1/auth/public-summary 完全一致。
     *
     * @return 平台规模统计
     */
    @Override
    public Map<String, Object> publicSummary() {
        // 演示数据保持与旧版一致的规模指标，便于前端登录页展示
        return of("tenants", 50, "users", 1_500_000, "agents", 24,
                "documents", 48620, "chunks", 1_280_000, "qpsPeak", 812,
                "availability", "99.97%", "providers", 4, "models", 6,
                "features", new String[]{"RAG 引用溯源", "MCP 工具生态", "三层记忆", "Prompt 灰度",
                        "双库兼容", "全链路可观测"});
    }

    /**
     * 根据用户构造会话对象。
     *
     * @param token 登录令牌
     * @param user  用户 DO
     * @return 会话
     */
    private Session buildSession(String token, UserDO user) {
        return new Session(token, user.getId(), user.getTenantId(), user.getName(),
                user.getRole(), user.getRoleName(), user.getOrg());
    }

    /**
     * 保存会话：写入 Redis（TTL 8 小时），同时写入本地兜底缓存。
     *
     * @param session 会话
     */
    private void saveSession(Session session) {
        long expireAt = System.currentTimeMillis() + SESSION_TTL_SECONDS * 1000L;
        // 本地缓存始终写入，作为 Redis 故障时的兜底
        memorySessions.put(session.token(), new MemorySession(session, expireAt));
        purgeExpiredSessions();
        try {
            String json = objectMapper.writeValueAsString(session);
            stringRedisTemplate.opsForValue().set(SESSION_KEY_PREFIX + session.token(), json,
                    java.time.Duration.ofSeconds(SESSION_TTL_SECONDS));
        } catch (Exception e) {
            // Redis 不可用时退化为纯内存会话，不阻断登录流程
            log.warn("写入 Redis 会话失败，已回退内存会话: {}", e.getMessage());
        }
    }

    /**
     * 读取会话：优先 Redis，其次本地兜底缓存。
     *
     * @param token 令牌
     * @return 会话；不存在或已过期时返回 null
     */
    private Session readSession(String token) {
        try {
            String json = stringRedisTemplate.opsForValue().get(SESSION_KEY_PREFIX + token);
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, Session.class);
            }
        } catch (Exception e) {
            // Redis 不可用时静默降级到内存缓存
            log.warn("读取 Redis 会话失败，使用内存会话兜底: {}", e.getMessage());
        }
        MemorySession memory = memorySessions.get(token);
        if (memory == null) {
            return null;
        }
        // 内存会话同样校验 8 小时有效期
        if (memory.expireAt() < System.currentTimeMillis()) {
            memorySessions.remove(token);
            return null;
        }
        return memory.session();
    }

    /**
     * 清理已过期的内存会话，防止长时间运行后内存持续增长。
     */
    private void purgeExpiredSessions() {
        long now = System.currentTimeMillis();
        memorySessions.entrySet().removeIf(entry -> entry.getValue().expireAt() < now);
    }

    /**
     * 本地兜底会话条目。
     *
     * @param session  会话内容
     * @param expireAt 过期时间（毫秒时间戳）
     */
    private record MemorySession(Session session, long expireAt) {
    }
}
