package com.eduagent.module.knowledge.controller.admin.vo;

import java.util.List;

/**
 * 知识检索结果 VO。
 *
 * <p>字段与旧版 /api/v1/knowledge/search 返回完全一致；latencyMs 为本次检索实测耗时，
 * vectorCandidates / bm25Candidates 为参与打分的真实切片数量。</p>
 */
public record KnowledgeSearchRespVO(
        /** 原始查询。 */
        String query,
        /** 改写后的查询。 */
        String rewritten,
        /** 检索耗时（毫秒，实测）。 */
        Long latencyMs,
        /** 检索策略说明。 */
        String strategy,
        /** 向量召回候选数。 */
        Integer vectorCandidates,
        /** BM25 召回候选数。 */
        Integer bm25Candidates,
        /** 返回条数。 */
        Integer returned,
        /** 命中切片列表。 */
        List<KnowledgeChunkHitRespVO> chunks) {
}
