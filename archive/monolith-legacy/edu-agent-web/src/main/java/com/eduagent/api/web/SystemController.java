package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.kernel.model.ModelGateway;
import com.eduagent.kernel.tool.ToolRegistryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 系统设置接口分组：租户、用户、模型、供应商、路由、系统配置、API Key 与平台总览。
 *
 * <p>接口前缀：{@code /api/v1/system}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；用户/租户/模型等为平台级管理数据，
 * 新增 API Key 会记录租户与创建人。生产环境应叠加管理员角色校验。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，data 为列表或单个对象。</p>
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    /** 时间格式模板：yyyy-MM-dd HH:mm，用于配置项与应用密钥的更新时间。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 平台目录，提供租户、用户、Agent、模型、供应商等基础数据。 */
    private final PlatformCatalog catalog;

    /** 工具注册中心，用于统计工具数量。 */
    private final ToolRegistryService tools;

    /** 模型网关，提供模型路由表查询。 */
    private final ModelGateway gateway;

    /** 系统配置项内存存储（演示用），线程安全列表，元素为 key/value/env/type/description 等字段。 */
    private final List<Map<String, Object>> configs = new CopyOnWriteArrayList<>();

    /** 应用 API Key 内存存储（演示用），包含 id、name、prefix、scopes、status、用量等字段。 */
    private final List<Map<String, Object>> apiKeys = new CopyOnWriteArrayList<>();

    /**
     * 构造函数：注入依赖并初始化演示配置项与 API Key 数据。
     *
     * @param catalog 平台目录
     * @param tools   工具注册中心
     * @param gateway 模型网关
     */
    public SystemController(PlatformCatalog catalog, ToolRegistryService tools, ModelGateway gateway) {
        this.catalog = catalog;
        this.tools = tools;
        this.gateway = gateway;
        // 预置系统配置项：全局限流 QPS 阈值（单位：次/秒）
        configs.add(of("key", "ratelimit.global.qps", "value", "1000", "env", "prod",
                "type", "number", "description", "全局限流阈值（QPS）", "updatedAt", "2026-11-28 10:20", "status", "已生效"));
        // ReAct 单会话最大步数（熔断阈值，单位：步）
        configs.add(of("key", "runtime.max-steps", "value", "8", "env", "prod", "type", "number",
                "description", "ReAct 单会话最大步数熔断", "updatedAt", "2026-11-26 15:00", "status", "已生效"));
        // 混合召回 top-k（召回条数），重排后最终保留 5 条
        configs.add(of("key", "rag.retrieval.top-k", "value", "20", "env", "prod", "type", "number",
                "description", "混合召回 top-k，重排后取 5", "updatedAt", "2026-11-25 11:30", "status", "已生效"));
        // RRF 融合常数 k（用于倒数排名融合打分）
        configs.add(of("key", "rag.rrf.k", "value", "60", "env", "prod", "type", "number",
                "description", "RRF 融合常数", "updatedAt", "2026-11-25 11:30", "status", "已生效"));
        // 提示注入检测开关（true 开启）
        configs.add(of("key", "guardrail.injection.enabled", "value", "true", "env", "all",
                "type", "boolean", "description", "提示注入检测开关", "updatedAt", "2026-11-20 09:00", "status", "已生效"));
        // 语义缓存 TTL（单位：分钟）
        configs.add(of("key", "cache.semantic.ttl-minutes", "value", "30", "env", "prod", "type", "number",
                "description", "语义缓存 TTL", "updatedAt", "2026-11-18 14:20", "status", "已生效"));
        // 数据库方言枚举：mysql / dm（达梦）
        configs.add(of("key", "db.dialect", "value", "mysql", "env", "prod", "type", "enum",
                "description", "数据库方言：mysql / dm", "updatedAt", "2026-11-15 10:00", "status", "已生效"));
        // 模型降级（failover）链路顺序，按逗号分隔的模型 ID 依次尝试
        configs.add(of("key", "model.failover.chain", "value", "qwen2.5-72b-instruct,deepseek-v3,gpt-4.1-mini",
                "env", "prod", "type", "string", "description", "模型降级链顺序", "updatedAt", "2026-11-28 09:40", "status", "已生效"));

        // 预置演示 API Key：教务系统集成，权限范围 chat:write、kb:read
        apiKeys.add(of("id", "AK-001", "name", "教务系统集成", "prefix", "edu_live_7f2a", "scopes",
                list("chat:write", "kb:read"), "status", "启用", "createdAt", "2026-09-12 10:00",
                "lastUsedAt", "2026-11-28 14:02", "calls30d", 84210));
        // 仿真平台 MCP，权限范围 tools:invoke、chat:write
        apiKeys.add(of("id", "AK-002", "name", "仿真平台 MCP", "prefix", "edu_live_9c1b", "scopes",
                list("tools:invoke", "chat:write"), "status", "启用", "createdAt", "2026-10-08 15:20",
                "lastUsedAt", "2026-11-28 14:10", "calls30d", 42680));
        // 教师工作台，权限范围 eval:read、kb:write，状态为测试
        apiKeys.add(of("id", "AK-003", "name", "教师工作台", "prefix", "edu_test_3d8e", "scopes",
                list("eval:read", "kb:write"), "status", "测试", "createdAt", "2026-11-02 09:10",
                "lastUsedAt", "2026-11-27 17:44", "calls30d", 3260));
    }

    /**
     * 查询租户列表，并计算用量百分比与用户数。
     *
     * @return 租户列表（含 usedPercent、userCount、agentCount）
     */
    @GetMapping("/tenants")
    public ApiResult<List<Map<String, Object>>> tenants() {
        return ApiResult.ok(catalog.tenants.stream().map(t -> {
            // 拷贝一份，避免修改目录中的原始数据
            Map<String, Object> copy = new LinkedHashMap<>(t);
            long used = ((Number) t.get("tokenUsed")).longValue();
            long quota = ((Number) t.get("tokenQuota")).longValue();
            // 用量百分比：保留一位小数（quota 为 0 时按 0 处理，避免除零）
            copy.put("usedPercent", quota == 0 ? 0 : Math.round(used * 1000.0 / quota) / 10.0);
            // 统计该租户下的用户数量
            copy.put("userCount", catalog.users.stream()
                    .filter(u -> t.get("id").equals(u.get("tenantId"))).count());
            // Agent 数量为平台共享，直接取目录规模
            copy.put("agentCount", catalog.agents.size());
            return copy;
        }).toList());
    }

    /**
     * 查询用户列表（脱敏后），并补充演示用的登录信息。
     *
     * @return 用户列表（不含密码）
     */
    @GetMapping("/users")
    public ApiResult<List<Map<String, Object>>> users() {
        return ApiResult.ok(catalog.users.stream().map(u -> {
            Map<String, Object> copy = new LinkedHashMap<>(u);
            // 移除密码字段，避免敏感信息外泄
            copy.remove("password");
            // 演示数据：按用户 ID 哈希生成最近登录时间与近 30 天登录次数
            copy.put("lastLoginAt", "2026-11-28 " + (8 + u.get("id").hashCode() % 10) + ":2" + Math.abs(u.get("id").hashCode() % 9));
            copy.put("loginCount30d", 20 + Math.abs(u.get("id").hashCode() % 60));
            return copy;
        }).toList());
    }

    /**
     * 查询模型列表。
     *
     * @return 模型列表
     */
    @GetMapping("/models")
    public ApiResult<List<Map<String, Object>>> models() {
        return ApiResult.ok(catalog.models);
    }

    /**
     * 更新模型配置：仅覆盖请求体中出现的字段（enabled / weight / status）。
     *
     * @param id   模型 ID
     * @param body 请求体，可含 enabled、weight（权重，整数）、status
     * @return 更新后的模型信息
     * @throws IllegalArgumentException 模型不存在时抛出
     */
    @PutMapping("/models/{id}")
    public ApiResult<Map<String, Object>> updateModel(@PathVariable String id,
                                                      @RequestBody Map<String, Object> body) {
        // 模型必须存在，否则返回 400
        Map<String, Object> model = catalog.model(id)
                .orElseThrow(() -> new IllegalArgumentException("模型不存在: " + id));
        // 按字段增量更新，未出现的字段保持原值
        if (body.containsKey("enabled")) {
            model.put("enabled", Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
        }
        if (body.containsKey("weight")) {
            // weight 为路由权重，默认 10
            model.put("weight", RequestSupport.intVal(body, "weight", 10));
        }
        if (body.containsKey("status")) {
            model.put("status", String.valueOf(body.get("status")));
        }
        return ApiResult.ok(model);
    }

    /**
     * 查询模型供应商列表。
     *
     * @return 供应商列表
     */
    @GetMapping("/providers")
    public ApiResult<List<Map<String, Object>>> providers() {
        return ApiResult.ok(catalog.providers);
    }

    /**
     * 查询模型路由表。
     *
     * @return 路由规则列表
     */
    @GetMapping("/routing")
    public ApiResult<List<Map<String, Object>>> routing() {
        return ApiResult.ok(gateway.routingTable());
    }

    /**
     * 查询系统配置项列表。
     *
     * @return 配置项列表
     */
    @GetMapping("/configs")
    public ApiResult<List<Map<String, Object>>> configs() {
        return ApiResult.ok(configs);
    }

    /**
     * 更新指定配置项的值并刷新更新时间。
     *
     * @param key  配置项 key
     * @param body 请求体，读取 value（未提供时沿用原值）
     * @return 更新后的配置项
     * @throws IllegalArgumentException 配置项不存在时抛出
     */
    @PutMapping("/configs/{key}")
    public ApiResult<Map<String, Object>> updateConfig(@PathVariable String key,
                                                       @RequestBody Map<String, Object> body) {
        // 按 key 定位配置项，不存在则返回 400
        Map<String, Object> config = configs.stream().filter(c -> key.equals(c.get("key"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("配置项不存在: " + key));
        config.put("value", RequestSupport.str(body, "value", String.valueOf(config.get("value"))));
        // 记录本次修改时间
        config.put("updatedAt", LocalDateTime.now().format(TS));
        return ApiResult.ok(config);
    }

    /**
     * 查询 API Key 列表。
     *
     * @return 应用密钥列表
     */
    @GetMapping("/apikeys")
    public ApiResult<List<Map<String, Object>>> apiKeys() {
        return ApiResult.ok(apiKeys);
    }

    /**
     * 创建新的 API Key。
     *
     * @param body 请求体，读取 name（应用名称，默认“未命名应用”）与 scopes（权限范围列表）
     * @return 新建的 API Key 信息
     */
    @PostMapping("/apikeys")
    public ApiResult<Map<String, Object>> createApiKey(@RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        // id 按现有数量自增编号；prefix 由纳秒时间戳的 36 进制前 4 位生成（演示用途）
        Map<String, Object> key = of("id", "AK-" + String.format("%03d", apiKeys.size() + 1),
                "name", RequestSupport.str(body, "name", "未命名应用"),
                "prefix", "edu_live_" + Long.toString(System.nanoTime(), 36).substring(0, 4),
                "scopes", RequestSupport.list(body, "scopes"),
                "status", "启用", "createdAt", LocalDateTime.now().format(TS),
                "lastUsedAt", "-", "calls30d", 0, "tenantId", session.tenantId(),
                "createdBy", session.userName());
        // 写入内存列表并返回创建结果
        apiKeys.add(key);
        return ApiResult.ok(key);
    }

    /**
     * 查询平台总览：规模统计、环境列表、双库兼容、安全与授权信息。
     *
     * @return 平台总览数据
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        List<Map<String, Object>> envs = new ArrayList<>();
        // 生成 dev / test / pre / prod 四个环境的运行时信息（prod 实例数更多）
        for (String env : List.of("dev", "test", "pre", "prod")) {
            envs.add(of("env", env, "status", "prod".equals(env) ? "运行中" : "正常",
                    "version", "1.0.0", "instances", "prod".equals(env) ? 26 : 8,
                    "updatedAt", "2026-11-28 09:00"));
        }
        return ApiResult.ok(of("tenants", catalog.tenants.size(), "users", catalog.users.size(),
                "agents", catalog.agents.size(), "models", catalog.models.size(),
                "tools", tools.stats().get("tools"), "envs", envs,
                // 双库兼容矩阵：MySQL 主库与达梦 DM8 双库并行，兼容度 100%
                "dialects", list(of("name", "MySQL 9.7.2 LTS", "status", "主库", "compatibility", "100%"),
                        of("name", "达梦 DM8 8.1.x", "status", "双库并行", "compatibility", "100%")),
                // 安全基线：等保三级、审计保留 180 天（单位：天）、PII 脱敏、密钥托管与轮换 30 天
                "security", of("level", "等保三级", "auditRetentionDays", 180,
                        "piiMasking", true, "keyVault", "Vault", "rotationDays", 30),
                // 授权信息：企业版，2027-08-31 到期，最多 500 租户、150 万用户
                "license", of("plan", "企业版", "expireAt", "2027-08-31", "maxTenants", 500,
                        "maxUsers", 1_500_000)));
    }
}
