package com.eduagent.module.chat.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.knowledge.manager.TextAnalyzer;
import com.eduagent.module.knowledge.service.KnowledgeRetrievalService;
import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RAG 管理器：封装知识模块的 {@link KnowledgeRetrievalService}，并记录真实检索耗时。
 *
 * <p>单体版直接注入知识模块服务，不重复实现检索逻辑；同时实现 {@link RemoteRetriever}
 * 接口，后续微服务化时可用 Feign 实现替换。每次检索向 RuntimeMetricsRegistry
 * 记录 component=rag 的耗时与成败。</p>
 */
@Component
public class RagManager implements RemoteRetriever {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(RagManager.class);

    /** 运行时指标组件名。 */
    private static final String COMPONENT = "rag";

    /** 检索策略说明。 */
    private static final String STRATEGY = "向量 + BM25 → RRF(k=60) → Rerank";

    /** 知识检索服务。 */
    private final KnowledgeRetrievalService knowledgeRetrievalService;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /**
     * 构造函数，注入检索服务与指标注册表。
     *
     * @param knowledgeRetrievalService 知识检索服务
     * @param metrics                   运行时指标注册表
     */
    public RagManager(KnowledgeRetrievalService knowledgeRetrievalService, RuntimeMetricsRegistry metrics) {
        this.knowledgeRetrievalService = knowledgeRetrievalService;
        this.metrics = metrics;
    }

    /**
     * 执行检索并返回带耗时信息的完整结果。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID
     * @param topK     返回条数
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 检索结果
     */
    public RagResult retrieveResult(String tenantId, String query, List<String> kbIds, int topK,
                                    String actor, String ip) {
        long start = System.currentTimeMillis();
        boolean success = true;
        try {
            List<KnowledgeRetrievalHitBO> hits = knowledgeRetrievalService.retrieve(tenantId, query, kbIds,
                    topK <= 0 ? 5 : topK, true, true, actor, ip);
            long latency = System.currentTimeMillis() - start;
            log.debug("RAG 检索完成：query={}, hits={}, latency={}ms", query, hits.size(), latency);
            return new RagResult(hits, latency, TextAnalyzer.rewrite(query), STRATEGY);
        } catch (RuntimeException e) {
            success = false;
            throw e;
        } finally {
            metrics.record(COMPONENT, System.currentTimeMillis() - start, success);
        }
    }

    /**
     * {@link RemoteRetriever} 的简化实现，默认记录 system 身份。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID
     * @param topK     返回条数
     * @return 命中切片
     */
    @Override
    public List<KnowledgeRetrievalHitBO> retrieve(String tenantId, String query, List<String> kbIds, int topK) {
        return retrieveResult(tenantId, query, kbIds, topK, "system", "internal").hits();
    }

    /**
     * 检索结果。
     *
     * @param hits      命中切片
     * @param latencyMs 真实检索耗时（毫秒）
     * @param rewritten 改写后的查询
     * @param strategy  检索策略说明
     */
    public record RagResult(List<KnowledgeRetrievalHitBO> hits, long latencyMs, String rewritten, String strategy) {
    }
}
