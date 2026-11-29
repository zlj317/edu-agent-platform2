package com.eduagent.spi.core;

import com.eduagent.spi.model.RetrievalQuery;
import com.eduagent.spi.model.RetrievedChunk;

import java.util.List;

/**
 * 检索抽象：查询改写 + 向量/BM25 混合召回 + RRF + 重排（FR-19）。
 *
 * <p>使用场景：RAG 链路中根据问题召回知识库分块，
 * 返回结果同时携带向量分与 BM25 分，便于解释召回过程。</p>
 */
public interface Retriever {

    /**
     * 执行检索。
     *
     * @param query 检索请求（租户、知识库范围、问题、召回参数等）
     * @return 排序后的命中分块；无命中时返回空列表
     */
    List<RetrievedChunk> retrieve(RetrievalQuery query);
}
