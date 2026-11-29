package com.eduagent.module.knowledge.controller.admin.vo;

import java.util.List;

/**
 * 知识文档详情 VO：文档元信息 + 切片列表 + 受控访问配置。
 */
public record KnowledgeDocDetailRespVO(
        /** 文档 ID。 */
        String id,
        /** 所属知识库 ID。 */
        String kbId,
        /** 所属知识库名称。 */
        String kbName,
        /** 文档名称。 */
        String name,
        /** 文件类型。 */
        String type,
        /** 文件大小展示值。 */
        String size,
        /** 页数。 */
        Integer pages,
        /** 切片数（实时聚合）。 */
        Integer chunkCount,
        /** 索引状态。 */
        String status,
        /** 更新时间展示串。 */
        String updatedAt,
        /** 负责人。 */
        String owner,
        /** 文档版本号。 */
        String version,
        /** 解析覆盖率（百分比）。 */
        Double coverage,
        /** 标签列表。 */
        List<String> tags,
        /** 解析引擎说明。 */
        String parseEngine,
        /** 内容校验和。 */
        String checksum,
        /** 受控预览地址。 */
        String previewUrl,
        /** 预览地址过期时间。 */
        String expireAt,
        /** 切片明细。 */
        List<KnowledgeChunkRespVO> chunkDetails,
        /** 受控访问配置。 */
        KnowledgeDocAccessRespVO access) {
}
