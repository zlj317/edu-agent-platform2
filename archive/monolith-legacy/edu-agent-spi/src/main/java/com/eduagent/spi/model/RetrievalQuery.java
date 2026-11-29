package com.eduagent.spi.model;

import java.util.List;

/**
 * 检索请求参数。
 *
 * <p>使用场景：由 RAG 链路构造并交由 {@link com.eduagent.spi.core.Retriever} 执行，
 * 描述检索范围与召回策略。</p>
 *
 * @param tenantId 租户 ID，用于数据隔离
 * @param kbIds    限定的知识库 ID 列表；为空时的语义由实现决定
 * @param query    用户查询文本
 * @param topK     返回的最大条数
 * @param hybrid   是否启用向量 + BM25 混合召回
 * @param rerank   是否对召回结果做重排
 */
public record RetrievalQuery(
        String tenantId,
        List<String> kbIds,
        String query,
        int topK,
        boolean hybrid,
        boolean rerank
) {
}
