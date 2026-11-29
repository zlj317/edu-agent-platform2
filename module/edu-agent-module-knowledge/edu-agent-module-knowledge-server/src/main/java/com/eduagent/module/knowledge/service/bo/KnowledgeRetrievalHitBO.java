package com.eduagent.module.knowledge.service.bo;

/**
 * 知识检索命中结果（内部 BO）。
 *
 * <p>供 Chat 模块直接注入 {@code KnowledgeRetrievalService} 使用，避免依赖 Controller 层 VO。</p>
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
public record KnowledgeRetrievalHitBO(String chunkId, String docId, String docName, String kbId,
                                      String kbName, Integer page, String title, String content,
                                      Double score, Double vectorScore, Double bm25Score) {
}
