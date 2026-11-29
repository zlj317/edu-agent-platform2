package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 知识库列表项 VO。
 *
 * <p>字段名与旧版接口 JSON 完全一致；docCount、chunkCount、vectorCount、hitRate30d
 * 均由 MySQL 实时聚合得出，不读取固定值。</p>
 */
public record KnowledgeBaseRespVO(
        /** 知识库 ID。 */
        String id,
        /** 知识库名称。 */
        String name,
        /** 业务场景。 */
        String scene,
        /** 知识库说明。 */
        String description,
        /** 文档数（knowledge_doc 实时计数）。 */
        Integer docCount,
        /** 切片数（knowledge_chunk 实时计数）。 */
        Integer chunkCount,
        /** 存储占用展示值。 */
        String size,
        /** 解析覆盖率（百分比）。 */
        Double coverage,
        /** 向量模型说明。 */
        String embedding,
        /** 重排模型说明。 */
        String rerank,
        /** 状态。 */
        String status,
        /** 更新时间展示串。 */
        String updatedAt,
        /** 负责人。 */
        String owner,
        /** 权限说明。 */
        String permission,
        /** 切片大小。 */
        Integer chunkSize,
        /** 切片重叠大小。 */
        Integer overlap,
        /** 向量数量（与切片数一致）。 */
        Integer vectorCount,
        /** 近 30 天命中率（百分比，retrieval_log 聚合）。 */
        Double hitRate30d) {
}
