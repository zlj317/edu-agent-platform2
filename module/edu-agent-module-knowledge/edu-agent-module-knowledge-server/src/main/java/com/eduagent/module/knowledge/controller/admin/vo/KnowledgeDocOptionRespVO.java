package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 文档下拉选项 VO。
 *
 * @param id    文档 ID
 * @param name  文档名称
 * @param kbId  所属知识库 ID
 * @param pages 页数
 */
public record KnowledgeDocOptionRespVO(String id, String name, String kbId, Integer pages) {
}
