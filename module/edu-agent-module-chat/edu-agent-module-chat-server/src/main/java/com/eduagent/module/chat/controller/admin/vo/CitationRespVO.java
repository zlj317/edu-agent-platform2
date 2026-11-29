package com.eduagent.module.chat.controller.admin.vo;

/**
 * 引用溯源响应 VO，字段与旧版 citations JSON 完全一致。
 *
 * @param idx     引用序号
 * @param docId   文档 ID
 * @param docName 文档名称
 * @param kbId    知识库 ID
 * @param kbName  知识库名称
 * @param page    页码
 * @param title   章节标题
 * @param snippet 引用摘要
 * @param score   检索得分
 */
public record CitationRespVO(Integer idx, String docId, String docName, String kbId, String kbName,
                             Integer page, String title, String snippet, Double score) {
}
