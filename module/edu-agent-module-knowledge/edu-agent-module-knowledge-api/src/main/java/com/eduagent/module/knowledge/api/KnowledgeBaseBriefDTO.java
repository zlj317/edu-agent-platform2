package com.eduagent.module.knowledge.api;

/**
 * 知识库简要信息。
 *
 * @param id       知识库 ID
 * @param name     知识库名称
 * @param docCount 文档数量
 */
public record KnowledgeBaseBriefDTO(String id, String name, int docCount) {
}
