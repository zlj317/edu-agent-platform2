package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 检索命中的切片 VO。
 *
 * <p>score / vectorScore / bm25Score 均为基于真实切片内容计算的可解释分值：
 * 向量分来自关键词词元的确定性哈希余弦相似度，BM25 分来自经典 BM25 公式。</p>
 *
 * @param chunkId     切片 ID
 * @param docId       文档 ID
 * @param docName     文档名称
 * @param kbId        知识库 ID
 * @param kbName      知识库名称
 * @param page        页码
 * @param title       章节标题
 * @param content     切片正文
 * @param score       最终得分
 * @param vectorScore 向量相似度分
 * @param bm25Score   BM25 分
 */
public record KnowledgeChunkHitRespVO(String chunkId, String docId, String docName, String kbId,
                                      String kbName, Integer page, String title, String content,
                                      Double score, Double vectorScore, Double bm25Score) {
}
