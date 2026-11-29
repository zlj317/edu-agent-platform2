package com.eduagent.module.knowledge.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeBaseDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.dataobject.RetrievalLogDO;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeBaseMapper;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeChunkMapper;
import com.eduagent.module.knowledge.dal.mapper.RetrievalLogMapper;
import com.eduagent.module.knowledge.enums.RetrievalStatusEnum;
import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 知识检索引擎：基于 knowledge_chunk 真实内容的关键词 + 简化 BM25 检索，结合 Redis 缓存热门查询。
 *
 * <p>实现要点：</p>
 * <ul>
 *   <li>向量分：对查询与“文档名 + 标题 + 正文”做确定性哈希嵌入后计算余弦相似度，分值为可解释的近似语义相似度；</li>
 *   <li>BM25 分：使用经典公式（k1=1.2、b=0.75），按词频与文档频率打分；</li>
 *   <li>融合：两路分数归一化后按 RRF（k=60）融合，重排开启时叠加词覆盖与标题命中权重；</li>
 *   <li>缓存：热点查询结果缓存到 Redis（5 分钟），并维护热门查询 ZSet；Redis 异常时自动降级为直接检索；</li>
 *   <li>可观测：每次检索写入 retrieval_log，并向 RuntimeMetricsRegistry 记录 component=rag/knowledge 的耗时与错误。</li>
 * </ul>
 */
@Component
public class RetrievalManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(RetrievalManager.class);

    /** 运行时指标组件名。 */
    public static final String METRICS_COMPONENT = "rag/knowledge";

    /** 查询结果缓存前缀。 */
    private static final String CACHE_PREFIX = "knowledge:search:";

    /** 热门查询 ZSet 键。 */
    private static final String HOT_QUERY_KEY = "knowledge:hot:queries";

    /** 缓存有效期（分钟）。 */
    private static final long CACHE_MINUTES = 5;

    /** 热门查询统计有效期（小时）。 */
    private static final long HOT_QUERY_HOURS = 24;

    /** 分钟级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 知识切片 Mapper。 */
    private final KnowledgeChunkMapper chunkMapper;

    /** 知识库 Mapper。 */
    private final KnowledgeBaseMapper baseMapper;

    /** 检索日志 Mapper。 */
    private final RetrievalLogMapper retrievalLogMapper;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /** Redis 字符串模板，用于缓存与热门查询统计。 */
    private final StringRedisTemplate redisTemplate;

    /** JSON 序列化器。 */
    private final ObjectMapper objectMapper;

    /**
     * 构造函数，注入依赖。
     *
     * @param chunkMapper        知识切片 Mapper
     * @param baseMapper         知识库 Mapper
     * @param retrievalLogMapper 检索日志 Mapper
     * @param metrics            运行时指标注册表
     * @param redisTemplate      Redis 字符串模板
     * @param objectMapper       JSON 序列化器
     */
    public RetrievalManager(KnowledgeChunkMapper chunkMapper, KnowledgeBaseMapper baseMapper,
                            RetrievalLogMapper retrievalLogMapper, RuntimeMetricsRegistry metrics,
                            StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.chunkMapper = chunkMapper;
        this.baseMapper = baseMapper;
        this.retrievalLogMapper = retrievalLogMapper;
        this.metrics = metrics;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行一次检索并返回完整结果。
     *
     * @param tenantId 租户 ID（写入日志）
     * @param query    原始查询
     * @param kbIds    限定知识库 ID，为空表示全部
     * @param topK     返回条数
     * @param hybrid   是否启用 BM25 混合召回
     * @param rerank   是否启用重排加权
     * @param actor    操作人（写入日志）
     * @param ip       来源 IP（写入日志）
     * @return 检索结果
     */
    public SearchOutcome search(String tenantId, String query, List<String> kbIds, int topK,
                                boolean hybrid, boolean rerank, String actor, String ip) {
        long start = System.nanoTime();
        String q = query == null ? "" : query;
        String rewritten = TextAnalyzer.rewrite(q);
        int limit = topK <= 0 ? 5 : topK;
        String strategy = strategyOf(hybrid, rerank);
        List<String> scopeKbIds = normalizeKbIds(kbIds);
        try {
            // 空查询不参与计算，但仍记录日志便于观察调用量
            if (q.isBlank()) {
                long latency = elapsed(start);
                recordLog(tenantId, q, rewritten, scopeKbIds, limit, hybrid, rerank, strategy,
                        0, 0, List.of(), latency, actor, ip, false, RetrievalStatusEnum.SUCCESS);
                metrics.record(METRICS_COMPONENT, latency, true);
                return new SearchOutcome(q, rewritten, latency, strategy, 0, 0, List.of());
            }
            String cacheKey = cacheKey(rewritten, scopeKbIds, limit, hybrid, rerank);
            CachedSearch cached = readCache(cacheKey);
            if (cached != null) {
                long latency = elapsed(start);
                recordHotQuery(rewritten);
                recordLog(tenantId, q, rewritten, scopeKbIds, limit, hybrid, rerank, strategy,
                        cached.vectorCandidates(), cached.bm25Candidates(), cached.chunks(), latency,
                        actor, ip, true, RetrievalStatusEnum.SUCCESS);
                metrics.record(METRICS_COMPONENT, latency, true);
                return new SearchOutcome(q, rewritten, latency, strategy, cached.vectorCandidates(),
                        cached.bm25Candidates(), cached.chunks());
            }
            // 从 MySQL 加载真实切片作为检索范围
            List<KnowledgeChunkDO> scope = loadScope(scopeKbIds);
            int candidates = Math.min(20, scope.size());
            List<KnowledgeRetrievalHitBO> hits = rank(scope, rewritten, limit, hybrid, rerank);
            long latency = elapsed(start);
            writeCache(cacheKey, new CachedSearch(candidates, candidates, hits));
            recordHotQuery(rewritten);
            recordLog(tenantId, q, rewritten, scopeKbIds, limit, hybrid, rerank, strategy,
                    candidates, candidates, hits, latency, actor, ip, false, RetrievalStatusEnum.SUCCESS);
            metrics.record(METRICS_COMPONENT, latency, true);
            return new SearchOutcome(q, rewritten, latency, strategy, candidates, candidates, hits);
        } catch (RuntimeException e) {
            long latency = elapsed(start);
            // 检索失败同样记录指标与日志，便于定位异常查询
            metrics.record(METRICS_COMPONENT, latency, false);
            recordLog(tenantId, q, rewritten, scopeKbIds, limit, hybrid, rerank, strategy,
                    0, 0, List.of(), latency, actor, ip, false, RetrievalStatusEnum.FAILED);
            throw e;
        }
    }

    /**
     * 解析检索范围：未指定知识库时取全部知识库 ID。
     *
     * @param kbIds 请求指定的知识库 ID
     * @return 实际检索范围
     */
    private List<String> normalizeKbIds(List<String> kbIds) {
        if (kbIds != null && !kbIds.isEmpty()) {
            return kbIds;
        }
        return baseMapper.selectList(new LambdaQueryWrapper<KnowledgeBaseDO>().orderByAsc(KnowledgeBaseDO::getId))
                .stream().map(KnowledgeBaseDO::getId).toList();
    }

    /**
     * 加载检索范围内的切片。
     *
     * @param kbIds 知识库 ID 列表
     * @return 切片列表
     */
    private List<KnowledgeChunkDO> loadScope(List<String> kbIds) {
        LambdaQueryWrapper<KnowledgeChunkDO> wrapper = new LambdaQueryWrapper<>();
        if (kbIds != null && !kbIds.isEmpty()) {
            wrapper.in(KnowledgeChunkDO::getKbId, kbIds);
        }
        wrapper.orderByAsc(KnowledgeChunkDO::getId);
        return chunkMapper.selectList(wrapper);
    }

    /**
     * 对切片打分并取 topK。
     *
     * @param scope    候选切片
     * @param rewritten 改写后的查询
     * @param topK     返回条数
     * @param hybrid   是否启用 BM25
     * @param rerank   是否启用重排
     * @return 命中列表
     */
    private List<KnowledgeRetrievalHitBO> rank(List<KnowledgeChunkDO> scope, String rewritten, int topK,
                                               boolean hybrid, boolean rerank) {
        if (scope == null || scope.isEmpty()) {
            return List.of();
        }
        Set<String> queryTokens = TextAnalyzer.tokenize(rewritten);
        float[] queryVector = TextAnalyzer.embed(rewritten);

        // 向量召回：文档名 + 标题 + 正文共同构成片段语义
        Map<String, Double> vectorScores = new HashMap<>();
        for (KnowledgeChunkDO chunk : scope) {
            String text = String.valueOf(chunk.getDocName()) + " " + String.valueOf(chunk.getTitle())
                    + " " + String.valueOf(chunk.getContent());
            vectorScores.put(chunk.getId(), TextAnalyzer.cosine(queryVector, TextAnalyzer.embed(text)));
        }
        // BM25 召回：按关键词词频与文档频率打分
        Map<String, Double> bm25Scores = TextAnalyzer.bm25(scope, queryTokens);
        TextAnalyzer.normalize(vectorScores);
        TextAnalyzer.normalize(bm25Scores);

        List<KnowledgeChunkDO> vectorRanked = new ArrayList<>(scope);
        vectorRanked.sort(Comparator.comparingDouble(
                (KnowledgeChunkDO chunk) -> vectorScores.getOrDefault(chunk.getId(), 0.0)).reversed());
        List<KnowledgeChunkDO> bm25Ranked = new ArrayList<>(scope);
        bm25Ranked.sort(Comparator.comparingDouble(
                (KnowledgeChunkDO chunk) -> bm25Scores.getOrDefault(chunk.getId(), 0.0)).reversed());

        // RRF 融合：k=60，排名越靠前贡献越大
        Map<String, Double> rrf = new HashMap<>();
        for (int i = 0; i < vectorRanked.size(); i++) {
            rrf.merge(vectorRanked.get(i).getId(), 1.0 / (60 + i + 1), Double::sum);
        }
        if (hybrid) {
            for (int i = 0; i < bm25Ranked.size(); i++) {
                rrf.merge(bm25Ranked.get(i).getId(), 1.0 / (60 + i + 1), Double::sum);
            }
        }
        TextAnalyzer.normalize(rrf);

        // 最终加权：融合分 / 向量分 / BM25 分 / 词覆盖 / 标题命中
        Map<String, Double> finalScores = new HashMap<>();
        for (KnowledgeChunkDO chunk : scope) {
            double base = rrf.getOrDefault(chunk.getId(), 0.0);
            double vector = vectorScores.getOrDefault(chunk.getId(), 0.0);
            double bm25 = bm25Scores.getOrDefault(chunk.getId(), 0.0);
            double coverage = TextAnalyzer.coverage(queryTokens,
                    TextAnalyzer.tokenize(String.valueOf(chunk.getTitle()) + " " + String.valueOf(chunk.getContent())));
            double titleHit = TextAnalyzer.containsIgnoreCase(rewritten, chunk.getTitle()) ? 1.0 : 0.0;
            double score = rerank
                    ? base * 0.42 + vector * 0.18 + bm25 * 0.18 + coverage * 0.16 + titleHit * 0.06
                    : base * 0.6 + vector * 0.25 + bm25 * 0.15;
            // 查询词全部被停用词过滤时，退化为纯向量相似度打分
            if (queryTokens.isEmpty()) {
                score = 0.5 + vector * 0.5;
            }
            finalScores.put(chunk.getId(), score);
        }
        return scope.stream()
                .sorted(Comparator.comparingDouble(
                        (KnowledgeChunkDO chunk) -> finalScores.getOrDefault(chunk.getId(), 0.0)).reversed())
                .limit(topK)
                .map(chunk -> new KnowledgeRetrievalHitBO(chunk.getId(), chunk.getDocId(), chunk.getDocName(),
                        chunk.getKbId(), chunk.getKbName(), chunk.getPage(), chunk.getTitle(), chunk.getContent(),
                        TextAnalyzer.round(finalScores.getOrDefault(chunk.getId(), 0.0)),
                        TextAnalyzer.round(vectorScores.getOrDefault(chunk.getId(), 0.0)),
                        TextAnalyzer.round(bm25Scores.getOrDefault(chunk.getId(), 0.0))))
                .toList();
    }

    /**
     * 生成检索策略说明。
     *
     * @param hybrid 是否混合召回
     * @param rerank 是否重排
     * @return 策略说明
     */
    public static String strategyOf(boolean hybrid, boolean rerank) {
        if (!hybrid) {
            return "向量召回";
        }
        return rerank ? "向量 + BM25 → RRF(k=60) → Rerank" : "向量 + BM25 → RRF(k=60)";
    }

    /**
     * 生成缓存键：对查询条件做 MD5，避免键过长。
     *
     * @param rewritten 改写后的查询
     * @param kbIds     知识库范围
     * @param topK      返回条数
     * @param hybrid    是否混合召回
     * @param rerank    是否重排
     * @return Redis 缓存键
     */
    private String cacheKey(String rewritten, List<String> kbIds, int topK, boolean hybrid, boolean rerank) {
        String raw = rewritten + "|" + String.join(",", kbIds) + "|" + topK + "|" + hybrid + "|" + rerank;
        return CACHE_PREFIX + DigestUtils.md5DigestAsHex(raw.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 读取 Redis 缓存，异常时降级为未命中。
     *
     * @param key 缓存键
     * @return 缓存内容；未命中或异常时返回 null
     */
    private CachedSearch readCache(String key) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            return json == null || json.isBlank() ? null : objectMapper.readValue(json, CachedSearch.class);
        } catch (Exception e) {
            log.debug("知识检索缓存读取失败，降级为直接检索：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 写入 Redis 缓存，异常时忽略（不影响检索主流程）。
     *
     * @param key    缓存键
     * @param cached 缓存内容
     */
    private void writeCache(String key, CachedSearch cached) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(cached),
                    CACHE_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.debug("知识检索缓存写入失败：{}", e.getMessage());
        }
    }

    /**
     * 累加热门查询计数，供运营观察高频检索词。
     *
     * @param rewritten 改写后的查询
     */
    private void recordHotQuery(String rewritten) {
        try {
            redisTemplate.opsForZSet().incrementScore(HOT_QUERY_KEY, rewritten, 1);
            redisTemplate.expire(HOT_QUERY_KEY, HOT_QUERY_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.debug("热门查询统计失败：{}", e.getMessage());
        }
    }

    /**
     * 写入检索日志。
     */
    private void recordLog(String tenantId, String query, String rewritten, List<String> kbIds, int topK,
                           boolean hybrid, boolean rerank, String strategy, int vectorCandidates,
                           int bm25Candidates, List<KnowledgeRetrievalHitBO> hits, long latency,
                           String actor, String ip, boolean cacheHit, RetrievalStatusEnum status) {
        try {
            RetrievalLogDO entity = new RetrievalLogDO();
            entity.setId(Ids.of("RL"));
            entity.setTenantId(tenantId);
            entity.setActor(actor);
            entity.setIp(ip);
            entity.setQueryText(query);
            entity.setRewritten(rewritten);
            entity.setKbIds(String.join(",", kbIds));
            // 记录命中涉及的知识库，供 30 天命中率按库聚合
            Set<String> hitKbIds = new LinkedHashSet<>();
            for (KnowledgeRetrievalHitBO hit : hits) {
                if (hit.kbId() != null) {
                    hitKbIds.add(hit.kbId());
                }
            }
            entity.setHitKbIds(String.join(",", hitKbIds));
            entity.setTopK(topK);
            entity.setHybrid(hybrid ? 1 : 0);
            entity.setRerank(rerank ? 1 : 0);
            entity.setStrategy(strategy);
            entity.setVectorCandidates(vectorCandidates);
            entity.setBm25Candidates(bm25Candidates);
            entity.setHitCount(hits.size());
            entity.setLatencyMs(latency);
            entity.setStatus(status.getLabel());
            entity.setCacheHit(cacheHit ? 1 : 0);
            entity.setCreatedAt(LocalDateTime.now().format(TS));
            entity.setCreator(actor);
            entity.setUpdater(actor);
            retrievalLogMapper.insert(entity);
        } catch (Exception e) {
            // 日志写入失败不应影响检索结果返回
            log.warn("检索日志写入失败：{}", e.getMessage());
        }
    }

    /**
     * 计算从起始纳秒到现在的毫秒耗时。
     *
     * @param startNanos 起始纳秒
     * @return 耗时（毫秒）
     */
    private long elapsed(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    /**
     * 检索结果。
     *
     * @param query            原始查询
     * @param rewritten        改写后的查询
     * @param latencyMs        实测耗时（毫秒）
     * @param strategy         检索策略
     * @param vectorCandidates 向量候选数
     * @param bm25Candidates   BM25 候选数
     * @param chunks           命中切片
     */
    public record SearchOutcome(String query, String rewritten, long latencyMs, String strategy,
                                int vectorCandidates, int bm25Candidates,
                                List<KnowledgeRetrievalHitBO> chunks) {
    }

    /**
     * Redis 缓存内容。
     *
     * @param vectorCandidates 向量候选数
     * @param bm25Candidates   BM25 候选数
     * @param chunks           命中切片
     */
    public record CachedSearch(int vectorCandidates, int bm25Candidates,
                               List<KnowledgeRetrievalHitBO> chunks) {
    }
}
