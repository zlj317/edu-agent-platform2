package com.eduagent.module.knowledge.service;

import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;

import java.util.List;

/**
 * 知识检索服务：供 Chat 模块在单体进程内直接注入使用的对外接口。
 *
 * <p>检索会写入 retrieval_log 并上报 rag/knowledge 运行时指标，
 * 返回值按最终得分降序排列，包含页码与引用片段元数据。</p>
 */
public interface KnowledgeRetrievalService {

    /**
     * 以默认参数执行检索（混合召回 + 重排，操作人记为 system）。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID，空表示全部
     * @param topK     返回条数
     * @return 命中切片
     */
    default List<KnowledgeRetrievalHitBO> retrieve(String tenantId, String query, List<String> kbIds, int topK) {
        return retrieve(tenantId, query, kbIds, topK, true, true, "system", "internal");
    }

    /**
     * 执行检索。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID，空表示全部
     * @param topK     返回条数
     * @param hybrid   是否启用 BM25 混合召回
     * @param rerank   是否启用重排
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 命中切片
     */
    List<KnowledgeRetrievalHitBO> retrieve(String tenantId, String query, List<String> kbIds, int topK,
                                           boolean hybrid, boolean rerank, String actor, String ip);
}
