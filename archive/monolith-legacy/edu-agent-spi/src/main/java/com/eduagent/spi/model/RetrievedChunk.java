package com.eduagent.spi.model;

/**
 * 检索命中的文档分块，包含向量分、BM25 分与融合分，便于解释召回过程。
 *
 * @param chunkId     分块唯一标识
 * @param docId       文档 ID
 * @param docName     文档名称
 * @param kbId        知识库 ID
 * @param kbName      知识库名称
 * @param page        所在页码（从 1 开始；未知时为 0）
 * @param title       分块标题
 * @param content     分块正文
 * @param score       融合后的最终得分（用于排序）
 * @param vectorScore 向量召回得分
 * @param bm25Score   BM25 召回得分
 */
public record RetrievedChunk(
        String chunkId,
        String docId,
        String docName,
        String kbId,
        String kbName,
        int page,
        String title,
        String content,
        double score,
        double vectorScore,
        double bm25Score
) {
}
