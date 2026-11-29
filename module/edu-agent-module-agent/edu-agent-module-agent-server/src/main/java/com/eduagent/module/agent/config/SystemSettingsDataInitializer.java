package com.eduagent.module.agent.config;

import com.eduagent.module.agent.dal.dataobject.SystemApiKeyDO;
import com.eduagent.module.agent.dal.dataobject.SystemConfigDO;
import com.eduagent.module.agent.dal.mapper.SystemApiKeyMapper;
import com.eduagent.module.agent.dal.mapper.SystemConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统设置演示数据初始化器。
 *
 * <p>启动时检查 system_config 与 system_api_key：表为空才写入演示配置项与开放密钥，
 * 已存在数据时不做任何改动，避免覆盖用户在设置页的修改。</p>
 */
@Component
public class SystemSettingsDataInitializer implements ApplicationRunner {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(SystemSettingsDataInitializer.class);

    /** 配置 Mapper。 */
    private final SystemConfigMapper configMapper;

    /** 开放密钥 Mapper。 */
    private final SystemApiKeyMapper apiKeyMapper;

    /** JSON 序列化工具。 */
    private final ObjectMapper objectMapper;

    /**
     * 构造函数，注入 Mapper 与 JSON 工具。
     *
     * @param configMapper 配置 Mapper
     * @param apiKeyMapper 开放密钥 Mapper
     * @param objectMapper JSON 序列化工具
     */
    public SystemSettingsDataInitializer(SystemConfigMapper configMapper, SystemApiKeyMapper apiKeyMapper,
                                         ObjectMapper objectMapper) {
        this.configMapper = configMapper;
        this.apiKeyMapper = apiKeyMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行初始化：两张表分别为空时写入种子数据。
     *
     * @param args 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isEmpty(configMapper.selectCount(null))) {
            initConfigs();
        }
        if (isEmpty(apiKeyMapper.selectCount(null))) {
            initApiKeys();
        }
        log.info("系统设置数据检查完成：配置 {}、开放密钥 {}",
                configMapper.selectCount(null), apiKeyMapper.selectCount(null));
    }

    /**
     * 判断计数是否为空。
     *
     * @param count 计数
     * @return 为空或零返回 true
     */
    private boolean isEmpty(Long count) {
        return count == null || count == 0;
    }

    /**
     * 写入 10 条可在线修改的运行参数，覆盖限流、运行时、检索、护栏、缓存、数据库与模型路由。
     */
    private void initConfigs() {
        config("CFG-01", "ratelimit.global.qps", "全局限流阈值（QPS）", "number", "1000", "prod",
                "2026-11-28 10:20");
        config("CFG-02", "runtime.max-steps", "ReAct 单会话最大步数熔断", "number", "8", "prod",
                "2026-11-26 15:00");
        config("CFG-03", "chat.stream.timeout", "聊天流式响应超时（毫秒）", "number", "60000", "prod",
                "2026-11-27 09:30");
        config("CFG-04", "rag.topK", "混合召回 topK，重排后取 5 条", "number", "20", "prod",
                "2026-11-25 11:30");
        config("CFG-05", "rag.rrf.k", "RRF 融合常数", "number", "60", "prod",
                "2026-11-25 11:30");
        config("CFG-06", "guardrail.injection.enabled", "提示注入检测开关", "boolean", "true", "all",
                "2026-11-20 09:00");
        config("CFG-07", "cache.semantic.ttl-minutes", "语义缓存 TTL（分钟）", "number", "30", "prod",
                "2026-11-18 14:20");
        config("CFG-08", "db.dialect", "数据库方言：mysql / dm", "enum", "mysql", "prod",
                "2026-11-15 10:00");
        config("CFG-09", "model.routing.strategy", "模型路由策略：weighted-round-robin / least-latency",
                "string", "weighted-round-robin", "prod", "2026-11-28 09:40");
        config("CFG-10", "model.failover.chain", "模型降级链顺序（逗号分隔）", "string",
                "qwen2.5-72b-instruct,deepseek-v3,gpt-4.1-mini", "prod", "2026-11-28 09:40");
    }

    /**
     * 构造并写入一条配置项。
     *
     * @param id          配置 ID
     * @param key         配置键
     * @param description 配置说明
     * @param type        值类型
     * @param value       配置值
     * @param env         生效环境
     * @param updatedAt   更新时间（展示用）
     */
    private void config(String id, String key, String description, String type, String value,
                        String env, String updatedAt) {
        SystemConfigDO config = new SystemConfigDO();
        config.setId(id);
        config.setConfigKey(key);
        config.setDescription(description);
        config.setType(type);
        config.setConfigValue(value);
        config.setEnv(env);
        config.setUpdatedAt(updatedAt);
        configMapper.insert(config);
    }

    /**
     * 写入 2 条开放密钥演示数据。
     */
    private void initApiKeys() {
        apiKey("AK-001", "教务系统集成", "edu_live_7f2a", List.of("chat:write", "kb:read"),
                84_210L, "2026-11-28 14:02", "启用", LocalDateTime.of(2026, 9, 12, 10, 0));
        apiKey("AK-002", "仿真平台 MCP", "edu_live_9c1b", List.of("tools:invoke", "chat:write"),
                42_680L, "2026-11-28 14:10", "启用", LocalDateTime.of(2026, 10, 8, 15, 20));
    }

    /**
     * 构造并写入一条开放密钥。
     *
     * @param id         密钥 ID
     * @param name       应用名称
     * @param prefix     密钥前缀
     * @param scopes     授权范围
     * @param calls30d   近 30 天调用量
     * @param lastUsedAt 最近使用时间
     * @param status     状态
     * @param createdAt  创建时间
     */
    private void apiKey(String id, String name, String prefix, List<String> scopes, long calls30d,
                        String lastUsedAt, String status, LocalDateTime createdAt) {
        SystemApiKeyDO apiKey = new SystemApiKeyDO();
        apiKey.setId(id);
        apiKey.setName(name);
        apiKey.setPrefix(prefix);
        apiKey.setScopesJson(writeScopes(scopes));
        apiKey.setCalls30d(calls30d);
        apiKey.setLastUsedAt(lastUsedAt);
        apiKey.setStatus(status);
        // 显式指定创建时间，展示真实的历史开通时间
        apiKey.setCreateTime(createdAt);
        apiKeyMapper.insert(apiKey);
    }

    /**
     * 把授权范围序列化为 JSON 数组。
     *
     * @param scopes 授权范围
     * @return JSON 字符串；异常时返回空数组
     */
    private String writeScopes(List<String> scopes) {
        try {
            return objectMapper.writeValueAsString(scopes);
        } catch (Exception e) {
            log.warn("序列化种子 API Key 授权范围失败，写入空数组：error={}", e.getMessage());
            return "[]";
        }
    }
}
