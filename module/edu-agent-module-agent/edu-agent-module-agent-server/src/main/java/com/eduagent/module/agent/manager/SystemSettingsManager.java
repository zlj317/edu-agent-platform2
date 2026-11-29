package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.module.agent.controller.admin.vo.ApiKeyRespVO;
import com.eduagent.module.agent.controller.admin.vo.RoutingRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigRespVO;
import com.eduagent.module.agent.convert.SystemSettingsConvert;
import com.eduagent.module.agent.dal.dataobject.PlatformModelDO;
import com.eduagent.module.agent.dal.dataobject.SystemApiKeyDO;
import com.eduagent.module.agent.dal.dataobject.SystemConfigDO;
import com.eduagent.module.agent.dal.mapper.PlatformModelMapper;
import com.eduagent.module.agent.dal.mapper.SystemApiKeyMapper;
import com.eduagent.module.agent.dal.mapper.SystemConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * 系统设置管理器：承载配置中心、开放密钥与模型路由的数据库读写。
 *
 * <p>路由表直接读取 {@code platform_model} 实时计算，不经过目录缓存；
 * 配置与密钥的授权范围 JSON 序列化也集中在本管理器内，避免 Service 直接接触持久化细节。</p>
 */
@Component
public class SystemSettingsManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(SystemSettingsManager.class);

    /** 时间展示格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 路由表只统计 chat 类型模型（embedding / rerank 不参与流量权重路由）。 */
    private static final String MODEL_TYPE_CHAT = "chat";

    /** 配置 Mapper。 */
    private final SystemConfigMapper configMapper;

    /** 开放密钥 Mapper。 */
    private final SystemApiKeyMapper apiKeyMapper;

    /** 模型 Mapper（路由实时计算）。 */
    private final PlatformModelMapper modelMapper;

    /** JSON 序列化工具。 */
    private final ObjectMapper objectMapper;

    /**
     * 构造函数，注入 Mapper 与 JSON 工具。
     *
     * @param configMapper 配置 Mapper
     * @param apiKeyMapper 开放密钥 Mapper
     * @param modelMapper  模型 Mapper
     * @param objectMapper JSON 序列化工具
     */
    public SystemSettingsManager(SystemConfigMapper configMapper, SystemApiKeyMapper apiKeyMapper,
                                 PlatformModelMapper modelMapper, ObjectMapper objectMapper) {
        this.configMapper = configMapper;
        this.apiKeyMapper = apiKeyMapper;
        this.modelMapper = modelMapper;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 配置中心

    /**
     * 查询全部配置项，按 ID 升序。
     *
     * @return 配置视图列表
     */
    public List<SystemConfigRespVO> listConfigs() {
        return configMapper.selectList(new LambdaQueryWrapper<SystemConfigDO>()
                        .orderByAsc(SystemConfigDO::getId))
                .stream().map(SystemSettingsConvert::toConfigResp).toList();
    }

    /**
     * 按配置键更新配置值并刷新展示用更新时间。
     *
     * @param key   配置键
     * @param value 新配置值
     * @return 更新后的配置视图
     * @throws IllegalArgumentException 配置项不存在时抛出
     */
    public SystemConfigRespVO updateConfig(String key, String value) {
        SystemConfigDO config = configMapper.selectOne(new LambdaQueryWrapper<SystemConfigDO>()
                .eq(SystemConfigDO::getConfigKey, key)
                .last("LIMIT 1"));
        if (config == null) {
            throw new IllegalArgumentException("配置项不存在: " + key);
        }
        config.setConfigValue(value);
        config.setUpdatedAt(LocalDateTime.now().format(TS));
        configMapper.updateById(config);
        return SystemSettingsConvert.toConfigResp(config);
    }

    // ------------------------------------------------------------ 模型路由

    /**
     * 由 {@code platform_model} 实时计算路由表：仅取 chat 模型，按权重降序。
     *
     * @return 路由视图列表
     */
    public List<RoutingRespVO> listRouting() {
        return modelMapper.selectList(new LambdaQueryWrapper<PlatformModelDO>()
                        .eq(PlatformModelDO::getType, MODEL_TYPE_CHAT)
                        .orderByDesc(PlatformModelDO::getWeight)
                        .orderByAsc(PlatformModelDO::getId))
                .stream().map(SystemSettingsConvert::toRoutingResp).toList();
    }

    // ------------------------------------------------------------ 开放密钥

    /**
     * 查询全部开放密钥，按创建时间、ID 升序。
     *
     * @return 密钥视图列表
     */
    public List<ApiKeyRespVO> listApiKeys() {
        return apiKeyMapper.selectList(new LambdaQueryWrapper<SystemApiKeyDO>()
                        .orderByAsc(SystemApiKeyDO::getCreateTime)
                        .orderByAsc(SystemApiKeyDO::getId))
                .stream().map(key -> SystemSettingsConvert.toApiKeyResp(key, parseScopes(key.getScopesJson())))
                .toList();
    }

    /**
     * 创建开放密钥：生成 sk- 前缀并落库。
     *
     * @param name   应用名称
     * @param scopes 授权范围
     * @return 新建的密钥视图（含 prefix）
     */
    public ApiKeyRespVO createApiKey(String name, List<String> scopes) {
        List<String> safeScopes = scopes == null ? List.of() : scopes;
        SystemApiKeyDO apiKey = new SystemApiKeyDO();
        apiKey.setId(Ids.of("AK"));
        apiKey.setName(name == null || name.isBlank() ? "未命名应用" : name);
        // 前缀取随机 UUID 前 8 位，形如 sk-3f9a2b7c
        apiKey.setPrefix("sk-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        apiKey.setScopesJson(writeScopes(safeScopes));
        apiKey.setCalls30d(0L);
        apiKey.setLastUsedAt("-");
        apiKey.setStatus("启用");
        apiKeyMapper.insert(apiKey);
        return SystemSettingsConvert.toApiKeyResp(apiKey, safeScopes);
    }

    /**
     * 解析授权范围 JSON；格式异常时返回空列表并记录日志。
     *
     * @param json 授权范围 JSON 数组
     * @return 授权范围列表
     */
    private List<String> parseScopes(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (Exception e) {
            log.warn("解析 API Key 授权范围失败，按空列表处理：json={}, error={}", json, e.getMessage());
            return List.of();
        }
    }

    /**
     * 把授权范围序列化为 JSON 数组。
     *
     * @param scopes 授权范围
     * @return JSON 字符串；序列化失败时返回空数组
     */
    private String writeScopes(List<String> scopes) {
        try {
            return objectMapper.writeValueAsString(scopes);
        } catch (Exception e) {
            log.warn("序列化 API Key 授权范围失败，写入空数组：error={}", e.getMessage());
            return "[]";
        }
    }
}
