package com.eduagent.spi.core;

import java.util.List;
import java.util.Map;

/**
 * 向量存储抽象（pgvector / 国产向量服务可插拔）。
 *
 * <p>使用场景：知识库文档分块向量化后的写入、删除与相似度检索，
 * 屏蔽底层向量库差异，使上层检索逻辑不依赖具体实现。</p>
 *
 * <p>约束：检索必须携带租户标识以实现数据隔离，避免跨租户泄漏；kbIds 为空时的语义由实现决定。</p>
 */
public interface VectorStore {

    /**
     * 写入或更新单条向量。
     *
     * @param id        分块唯一标识（同 ID 视为覆盖更新）
     * @param embedding 向量，维度需与索引配置一致
     * @param metadata  随向量保存的元数据（如租户、文档、知识库等）
     */
    void upsert(String id, float[] embedding, Map<String, Object> metadata);

    /**
     * 按文档 ID 删除其全部向量。
     *
     * @param docId 文档 ID
     */
    void removeByDoc(String docId);

    /**
     * 相似度检索。
     *
     * @param query    查询向量
     * @param topK     返回的最大条数
     * @param tenantId 租户 ID，用于数据隔离
     * @param kbIds    限定的知识库 ID 列表；为空时的语义由实现决定
     * @return 按相似度降序排列的命中结果
     */
    List<Scored> search(float[] query, int topK, String tenantId, List<String> kbIds);

    /**
     * 检索命中项。
     *
     * @param id       分块唯一标识
     * @param score    相似度得分（越高越相关）
     * @param metadata 随向量保存的元数据
     */
    record Scored(String id, double score, Map<String, Object> metadata) {
    }
}
