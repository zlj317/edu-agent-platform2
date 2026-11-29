package com.eduagent.module.chat.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.manager.CatalogManager;
import com.eduagent.module.chat.config.ChatProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 模型网关管理器：路由、降级、语义缓存与 Token 成本核算。
 *
 * <p>模型回复仍由本地规则引擎生成（无外部 LLM Key），但每次生成都真实计时并向
 * RuntimeMetricsRegistry 记录 component=model-gateway 的耗时与错误状态；
 * 路由依据来自 Agent 模块的模型目录（状态、权重、价格）。</p>
 */
@Component
public class ModelGatewayManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ModelGatewayManager.class);

    /** 运行时指标组件名。 */
    private static final String COMPONENT = "model-gateway";

    /** 默认模型 ID。 */
    private static final String DEFAULT_MODEL = "qwen2.5-72b-instruct";

    /** 缓存键前缀。 */
    private static final String CACHE_KEY = "model-cache:";

    /** 语义缓存本地兜底：Redis 不可用时使用，带过期时间。 */
    private final Map<String, CacheEntry> localCache = new ConcurrentHashMap<>();

    /** 平台目录管理器。 */
    private final CatalogManager catalogManager;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /** Redis 字符串模板。 */
    private final StringRedisTemplate stringRedisTemplate;

    /** 配置项。 */
    private final ChatProperties properties;

    /**
     * 构造函数，注入目录、指标、Redis 与配置。
     *
     * @param catalogManager      平台目录管理器
     * @param metrics             运行时指标注册表
     * @param stringRedisTemplate Redis 字符串模板
     * @param properties          配置项
     */
    public ModelGatewayManager(CatalogManager catalogManager, RuntimeMetricsRegistry metrics,
                               StringRedisTemplate stringRedisTemplate, ChatProperties properties) {
        this.catalogManager = catalogManager;
        this.metrics = metrics;
        this.stringRedisTemplate = stringRedisTemplate;
        this.properties = properties;
    }

    /**
     * 按健康状态与权重选择模型。
     *
     * @param preferredModelId 业务期望的模型 ID，可为空
     * @return 路由结果
     */
    public Route route(String preferredModelId) {
        long start = System.currentTimeMillis();
        boolean success = true;
        try {
            ModelRespVO preferred = catalogManager.getModel(preferredModelId);
            String primary = preferred == null ? (isBlank(preferredModelId) ? DEFAULT_MODEL : preferredModelId)
                    : preferredModelId;
            // 首选模型健康且启用时直连
            if (preferred != null && "健康".equals(preferred.status()) && Boolean.TRUE.equals(preferred.enabled())) {
                return new Route(primary, primary, "首选模型健康，按权重直连", false);
            }
            // 降级：在启用且健康的 chat 模型中取权重最高者
            List<ModelRespVO> models = catalogManager.listModels();
            ModelRespVO fallback = models.stream()
                    .filter(m -> "chat".equals(m.type()))
                    .filter(m -> "健康".equals(m.status()) && Boolean.TRUE.equals(m.enabled()))
                    .max(Comparator.comparingInt(m -> m.weight() == null ? 0 : m.weight()))
                    .orElse(null);
            String selected = fallback == null ? DEFAULT_MODEL : fallback.id();
            return new Route(primary, selected,
                    "首选模型状态异常（" + (preferred == null ? "不存在" : preferred.status())
                            + "），熔断后切换至备用模型", !selected.equals(primary));
        } catch (RuntimeException e) {
            success = false;
            log.warn("模型路由失败，回退默认模型：{}", e.getMessage());
            return new Route(DEFAULT_MODEL, DEFAULT_MODEL, "路由异常，回退默认模型", false);
        } finally {
            metrics.record(COMPONENT, System.currentTimeMillis() - start, success);
        }
    }

    /**
     * 按模型单价核算成本（微元）。
     *
     * @param modelId          模型 ID
     * @param promptTokens     输入 Token
     * @param completionTokens 输出 Token
     * @return 成本（微元），至少 1
     */
    public long costMicros(String modelId, long promptTokens, long completionTokens) {
        ModelRespVO model = catalogManager.getModel(modelId);
        double input = model == null || model.inputPrice() == null ? 0.004 : model.inputPrice();
        double output = model == null || model.outputPrice() == null ? 0.012 : model.outputPrice();
        double yuan = promptTokens / 1000.0 * input + completionTokens / 1000.0 * output;
        return Math.max(1, Math.round(yuan * 1_000_000));
    }

    /**
     * 执行一次模型生成并记录真实耗时与错误状态。
     *
     * <p>生成逻辑由调用方以 {@link Supplier} 传入（当前为本地规则引擎），
     * 本方法负责统一计时、异常兜底与指标上报。</p>
     *
     * @param modelId  模型 ID
     * @param question 用户问题
     * @param supplier 生成逻辑
     * @return 生成结果
     */
    public CallResult generate(String modelId, String question, Supplier<String> supplier) {
        long start = System.currentTimeMillis();
        boolean success = true;
        String error = null;
        String answer;
        try {
            answer = supplier.get();
            if (answer == null) {
                answer = "";
            }
        } catch (RuntimeException e) {
            success = false;
            error = e.getMessage();
            answer = "### 生成失败\n\n抱歉，模型服务暂时不可用，请稍后重试或联系平台管理员。";
            log.warn("模型生成失败：model={}, question={}, error={}", modelId, question, error);
        }
        long latency = System.currentTimeMillis() - start;
        metrics.record(COMPONENT, latency, success);
        return new CallResult(answer, latency, success, error);
    }

    /**
     * 读取语义缓存。
     *
     * @param tenantId 租户 ID
     * @param agentId  Agent ID
     * @param question 用户问题
     * @return 命中返回答案，未命中返回 null
     */
    public String cacheLookup(String tenantId, String agentId, String question) {
        String key = cacheKey(tenantId, agentId, question);
        try {
            String answer = stringRedisTemplate.opsForValue().get(key);
            if (answer != null) {
                return answer;
            }
        } catch (Exception e) {
            log.warn("读取模型缓存失败，回退本地缓存：{}", e.getMessage());
        }
        CacheEntry entry = localCache.get(key);
        if (entry != null && entry.expireAt > System.currentTimeMillis()) {
            return entry.answer;
        }
        return null;
    }

    /**
     * 写入语义缓存。
     *
     * @param tenantId 租户 ID
     * @param agentId  Agent ID
     * @param question 用户问题
     * @param answer   答案
     */
    public void cachePut(String tenantId, String agentId, String question, String answer) {
        String key = cacheKey(tenantId, agentId, question);
        try {
            stringRedisTemplate.opsForValue().set(key, answer, Duration.ofMinutes(properties.getCacheTtlMinutes()));
        } catch (Exception e) {
            log.warn("写入模型缓存失败，仅使用本地缓存：{}", e.getMessage());
        }
        localCache.put(key, new CacheEntry(answer,
                System.currentTimeMillis() + properties.getCacheTtlMinutes() * 60_000L));
    }

    /**
     * 构造语义缓存键：租户 | Agent | 归一化问题。
     *
     * @param tenantId 租户 ID
     * @param agentId  Agent ID
     * @param question 用户问题
     * @return 缓存键
     */
    private String cacheKey(String tenantId, String agentId, String question) {
        return properties.getRedisPrefix() + CACHE_KEY + tenantId + "|" + agentId + "|" + normalize(question);
    }

    /**
     * 归一化问题文本，提升缓存命中率。
     *
     * @param question 原始问题
     * @return 去空白、转小写并移除常见标点后的文本
     */
    private String normalize(String question) {
        return question == null ? "" : question.trim().toLowerCase().replaceAll("[\\s，。？！,.!?]", "");
    }

    /**
     * 判断字符串为空。
     *
     * @param value 字符串
     * @return 是否为 null 或空白
     */
    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 路由结果。
     *
     * @param primary  首选模型
     * @param selected 实际选中模型
     * @param reason   路由原因
     * @param failover 是否发生故障转移
     */
    public record Route(String primary, String selected, String reason, boolean failover) {
    }

    /**
     * 模型生成结果。
     *
     * @param answer    生成文本
     * @param latencyMs 真实耗时（毫秒）
     * @param success   是否成功
     * @param error     错误信息，成功时为 null
     */
    public record CallResult(String answer, long latencyMs, boolean success, String error) {
    }

    /**
     * 本地缓存条目。
     *
     * @param answer   答案
     * @param expireAt 过期时间戳（毫秒）
     */
    private record CacheEntry(String answer, long expireAt) {
    }
}
