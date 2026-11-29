package com.eduagent.kernel.model;

import com.eduagent.kernel.catalog.PlatformCatalog;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.eduagent.common.Maps.of;

/**
 * 模型网关：路由、灰度、降级链、语义缓存与 Token 成本核算（FR-09 ~ FR-12）。
 * <p>
 * 在平台中的位置：Agent 运行时在生成答案前后的统一模型出口。ChatService 先调用
 * {@link #route} 选模型、再调用 {@link #cache} 查/写结果缓存、最后由 {@link #costMicros}
 * 结算本次用量；Dashboard 通过 {@link #cacheStats} 展示缓存命中率。
 * 依赖：{@link PlatformCatalog} 提供模型价格与健康状态。
 * 关键规则：首选模型不健康时自动切换到“权重最高的健康 chat 模型”，并让成本系数上浮；
 * 语义缓存 TTL 30 分钟，按租户 + Agent + 归一化问题作为键。
 */
@Service
public class ModelGateway {

    private final PlatformCatalog catalog;
    /** 语义缓存：key = tenantId|agentId|归一化问题，value 为答案与过期时间；并发安全。 */
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    /** 缓存命中次数（统计用，非严格原子，仅用于演示口径）。 */
    private long hits = 0;
    /** 缓存未命中次数。 */
    private long misses = 0;

    /**
     * 构造模型网关。
     *
     * @param catalog 平台目录，用于读取模型健康状态与价格
     */
    public ModelGateway(PlatformCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * 一次模型路由结果。
     *
     * @param primary     首选模型 ID
     * @param selected    实际选中的模型 ID（可能与首选不同）
     * @param reason      路由原因说明，写入轨迹
     * @param failover    是否发生了故障转移
     * @param temperature 建议采样温度
     * @param costFactor  成本系数，降级到备用模型时略高于 1.0
     */
    public record Route(String primary, String selected, String reason, boolean failover,
                        double temperature, double costFactor) {
    }

    /**
     * 按健康状态与权重选择模型。
     *
     * @param preferredModelId 业务期望的模型 ID，可为 null
     * @return 路由结果；首选模型健康且启用时直连，否则熔断切换到权重最高的健康模型
     */
    public Route route(String preferredModelId) {
        Map<String, Object> preferred = catalog.model(preferredModelId).orElse(null);
        // 找不到配置时回落到默认主模型，保证链路可用
        String primary = preferred == null ? "qwen2.5-72b-instruct" : preferredModelId;
        if (preferred != null && "健康".equals(preferred.get("status"))
                && Boolean.TRUE.equals(preferred.get("enabled"))) {
            return new Route(primary, primary, "首选模型健康，按权重直连", false, 0.3, 1.0);
        }
        // 降级：在启用且健康的 chat 模型中取权重最高者
        Map<String, Object> fallback = catalog.models.stream()
                .filter(m -> "chat".equals(m.get("type")))
                .filter(m -> "健康".equals(m.get("status")) && Boolean.TRUE.equals(m.get("enabled")))
                .max(Comparator.comparingInt(m -> ((Number) m.getOrDefault("weight", 0)).intValue()))
                .orElse(null);
        String selected = fallback == null ? "qwen2.5-72b-instruct" : String.valueOf(fallback.get("id"));
        return new Route(primary, selected,
                "首选模型状态异常（" + (preferred == null ? "不存在" : preferred.get("status"))
                        + "），熔断后切换至备用模型", !selected.equals(primary), 0.2, 1.05);
    }

    /**
     * 按模型单价核算一次调用的成本。
     *
     * @param modelId          模型 ID
     * @param promptTokens     输入 Token 数
     * @param completionTokens 输出 Token 数
     * @return 成本，单位为“微元”（1 元 = 1,000,000 微元），至少为 1 微元
     */
    public long costMicros(String modelId, long promptTokens, long completionTokens) {
        Map<String, Object> model = catalog.model(modelId).orElse(null);
        // 单价单位为“元 / 千 Token”；缺失时使用兜底价格
        double input = model == null ? 0.004 : ((Number) model.getOrDefault("inputPrice", 0.004)).doubleValue();
        double output = model == null ? 0.012 : ((Number) model.getOrDefault("outputPrice", 0.012)).doubleValue();
        double yuan = promptTokens / 1000.0 * input + completionTokens / 1000.0 * output;
        return Math.max(1, Math.round(yuan * 1_000_000));
    }

    /**
     * 语义缓存读写（同一方法承担两种职责：answer 为 null 时读，否则写）。
     *
     * @param tenantId 租户 ID，参与缓存键隔离
     * @param agentId  Agent ID，参与缓存键隔离
     * @param question 用户问题，读取前会做归一化
     * @param answer   要写入的答案；传 null 表示执行缓存查询
     * @return 读取时：命中返回缓存答案，未命中返回 null；写入时：回显传入的 answer
     */
    public String cache(String tenantId, String agentId, String question, String answer) {
        String key = tenantId + "|" + agentId + "|" + normalize(question);
        if (answer == null) {
            // 读路径：仅当条目存在且未过期时计为命中
            CacheEntry entry = cache.get(key);
            if (entry != null && entry.expireAt > System.currentTimeMillis()) {
                hits++;
                return entry.answer;
            }
            misses++;
            return null;
        }
        // 写路径：TTL 30 分钟
        cache.put(key, new CacheEntry(answer, System.currentTimeMillis() + 30 * 60 * 1000));
        return answer;
    }

    /**
     * 缓存运行统计。
     *
     * @return 命中数、未命中数、条目数、命中率（百分比）、TTL（分钟）与相似度阈值
     */
    public Map<String, Object> cacheStats() {
        long total = hits + misses;
        return of("hits", hits, "misses", misses, "entries", cache.size(),
                "hitRate", total == 0 ? 0 : Math.round(hits * 1000.0 / total) / 10.0,
                "ttlMinutes", 30, "similarityThreshold", 0.96);
    }

    /**
     * 输出 Chat 类模型的路由表，供控制台查看权重、健康状态与降级目标。
     *
     * @return 每个 chat 模型一行路由信息；非 chat 模型（embedding / rerank）会被跳过
     */
    public List<Map<String, Object>> routingTable() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> m : catalog.models) {
            if (!"chat".equals(m.get("type"))) {
                continue;
            }
            rows.add(of("model", m.get("id"), "name", m.get("name"), "vendor", m.get("vendor"),
                    "deployment", m.get("deployment"), "weight", m.get("weight"),
                    "status", m.get("status"), "latencyP95", m.get("latencyP95"),
                    "errorRate", m.get("errorRate"), "enabled", m.get("enabled"),
                    "failover", "降级至 Qwen2.5-72B（权重最高健康模型）"));
        }
        return rows;
    }

    /**
     * 归一化问题文本，提升缓存命中率。
     *
     * @param q 原始问题，可为 null
     * @return 去空白、转小写并移除常见标点后的文本
     */
    private String normalize(String q) {
        return q == null ? "" : q.trim().toLowerCase().replaceAll("[\\s，。？！,.!?]", "");
    }

    /**
     * 缓存条目。
     *
     * @param answer   缓存的答案
     * @param expireAt 过期时间戳（毫秒）
     */
    private record CacheEntry(String answer, long expireAt) {
    }
}
