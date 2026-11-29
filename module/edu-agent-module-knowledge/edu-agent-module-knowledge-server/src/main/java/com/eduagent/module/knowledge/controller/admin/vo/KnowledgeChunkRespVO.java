package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 文档切片 VO：用于文档详情与预览接口。
 *
 * @param id      切片 ID
 * @param page    页码
 * @param title   章节标题
 * @param content 切片正文
 * @param tokens  Token 数
 */
public record KnowledgeChunkRespVO(String id, Integer page, String title, String content, Integer tokens) {
}
