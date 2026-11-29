package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.ProviderRespVO;
import com.eduagent.module.agent.convert.ConvertSupport;
import com.eduagent.module.agent.dal.dataobject.PlatformModelDO;
import com.eduagent.module.agent.dal.dataobject.PlatformProviderDO;
import com.eduagent.module.agent.dal.mapper.PlatformModelMapper;
import com.eduagent.module.agent.dal.mapper.PlatformProviderMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 平台目录管理器：封装模型与供应商的数据库查询及 Redis 缓存。
 *
 * <p>缓存键统一使用 {@code eduagent:agent:} 前缀；Redis 不可用时自动回退数据库，
 * 不影响主流程。Agent 详情与列表通过本管理器补充模型展示信息。</p>
 */
@Component
public class CatalogManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(CatalogManager.class);

    /** 缓存键前缀。 */
    private static final String CACHE_PREFIX = "eduagent:agent:";

    /** 全部模型缓存键。 */
    private static final String MODELS_KEY = CACHE_PREFIX + "models";

    /** 全部供应商缓存键。 */
    private static final String PROVIDERS_KEY = CACHE_PREFIX + "providers";

    /** 单个模型缓存键前缀。 */
    private static final String MODEL_KEY_PREFIX = CACHE_PREFIX + "model:";

    /** 缓存有效期。 */
    private static final Duration TTL = Duration.ofMinutes(10);

    /** 模型 Mapper。 */
    private final PlatformModelMapper modelMapper;

    /** 供应商 Mapper。 */
    private final PlatformProviderMapper providerMapper;

    /** Redis 模板。 */
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 构造函数，注入 Mapper 与 Redis 模板。
     *
     * @param modelMapper    模型 Mapper
     * @param providerMapper 供应商 Mapper
     * @param redisTemplate  Redis 模板
     */
    public CatalogManager(PlatformModelMapper modelMapper, PlatformProviderMapper providerMapper,
                          RedisTemplate<String, Object> redisTemplate) {
        this.modelMapper = modelMapper;
        this.providerMapper = providerMapper;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 按 ID 查询模型（优先读缓存）。
     *
     * @param id 模型 ID
     * @return 模型视图；不存在时返回 null
     */
    public ModelRespVO getModel(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        String key = MODEL_KEY_PREFIX + id;
        Object cached = cacheGet(key);
        if (cached instanceof ModelRespVO model) {
            return model;
        }
        PlatformModelDO modelDO = modelMapper.selectById(id);
        if (modelDO == null) {
            return null;
        }
        ModelRespVO model = toModelResp(modelDO);
        cachePut(key, model);
        return model;
    }

    /**
     * 查询全部模型（按 ID 升序）。
     *
     * @return 模型视图列表
     */
    @SuppressWarnings("unchecked")
    public List<ModelRespVO> listModels() {
        Object cached = cacheGet(MODELS_KEY);
        if (cached instanceof List<?> list) {
            return (List<ModelRespVO>) list;
        }
        List<ModelRespVO> models = modelMapper.selectList(
                        new LambdaQueryWrapper<PlatformModelDO>().orderByAsc(PlatformModelDO::getId))
                .stream().map(this::toModelResp).toList();
        cachePut(MODELS_KEY, models);
        return models;
    }

    /**
     * 查询全部供应商（按 ID 升序）。
     *
     * @return 供应商视图列表
     */
    @SuppressWarnings("unchecked")
    public List<ProviderRespVO> listProviders() {
        Object cached = cacheGet(PROVIDERS_KEY);
        if (cached instanceof List<?> list) {
            return (List<ProviderRespVO>) list;
        }
        List<ProviderRespVO> providers = providerMapper.selectList(
                        new LambdaQueryWrapper<PlatformProviderDO>().orderByAsc(PlatformProviderDO::getId))
                .stream().map(this::toProviderResp).toList();
        cachePut(PROVIDERS_KEY, providers);
        return providers;
    }

    /**
     * 更新模型的流量权重与启用状态，并失效相关缓存。
     *
     * <p>设置页的权重滑块与启用开关直接调用本方法，保证 MySQL 真实落库；
     * 写后清理单模型与模型列表缓存，避免再次读取时命中旧值。</p>
     *
     * @param id      模型 ID
     * @param weight  流量权重，为 null 时不修改
     * @param enabled 是否启用，为 null 时不修改
     * @return 更新后的模型视图
     * @throws IllegalArgumentException 模型不存在时抛出
     */
    public ModelRespVO updateModelSettings(String id, Integer weight, Boolean enabled) {
        PlatformModelDO modelDO = modelMapper.selectById(id);
        if (modelDO == null) {
            throw new IllegalArgumentException("模型不存在: " + id);
        }
        if (weight != null) {
            modelDO.setWeight(weight);
        }
        if (enabled != null) {
            modelDO.setEnabled(enabled);
        }
        modelMapper.updateById(modelDO);
        ModelRespVO model = toModelResp(modelDO);
        // 写后失效缓存，下一次查询回源数据库
        cacheDelete(MODEL_KEY_PREFIX + id);
        cacheDelete(MODELS_KEY);
        return model;
    }

    /**
     * 安全读取缓存，异常时返回 null 并由调用方回源数据库。
     *
     * @param key 缓存键
     * @return 缓存值，未命中或读取失败时返回 null
     */
    private Object cacheGet(String key) {
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("读取 Agent 目录缓存失败，回退数据库：key={}, error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 安全写入缓存，异常仅记录日志。
     *
     * @param key   缓存键
     * @param value 缓存值
     */
    private void cachePut(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(key, value, TTL);
        } catch (Exception e) {
            log.warn("写入 Agent 目录缓存失败：key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 安全删除缓存，异常仅记录日志。
     *
     * @param key 缓存键
     */
    private void cacheDelete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("清理 Agent 目录缓存失败：key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 模型 DO → VO。
     *
     * @param model 模型 DO
     * @return 模型视图
     */
    private ModelRespVO toModelResp(PlatformModelDO model) {
        return new ModelRespVO(model.getId(), model.getName(), model.getVendor(), model.getType(),
                model.getDeployment(), model.getContextWindow(), model.getInputPrice(),
                model.getOutputPrice(), model.getEnabled(), model.getWeight(), model.getLatencyP95(),
                model.getQps(), model.getErrorRate(), model.getTodayCalls(), model.getTodayTokens(),
                model.getStatus(), model.getProviderId(), model.getNote());
    }

    /**
     * 供应商 DO → VO。
     *
     * @param provider 供应商 DO
     * @return 供应商视图
     */
    private ProviderRespVO toProviderResp(PlatformProviderDO provider) {
        return new ProviderRespVO(provider.getId(), provider.getName(), provider.getType(),
                provider.getEndpoint(), provider.getRegion(), provider.getStatus(),
                provider.getLatencyP95(), provider.getErrorRate(), provider.getQps(),
                ConvertSupport.split(provider.getModels()), provider.getWeight());
    }
}
