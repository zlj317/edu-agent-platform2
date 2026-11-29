package com.eduagent.spi.model;

/**
 * 引用溯源（对应表 message_citation），与消息一对多。
 *
 * @param messageId 所属消息 ID
 * @param idx       在消息内的引用序号（从 1 开始，用于与正文角标对应）
 * @param docId     文档 ID
 * @param docName   文档名称
 * @param kbId      知识库 ID
 * @param kbName    知识库名称
 * @param page      引用所在页码（从 1 开始；未知时为 0）
 * @param title     引用分块标题
 * @param snippet   引用原文片段
 * @param score     引用相关性得分
 */
public record CitationRecord(
        String messageId,
        int idx,
        String docId,
        String docName,
        String kbId,
        String kbName,
        int page,
        String title,
        String snippet,
        double score
) {
}
