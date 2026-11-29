package com.eduagent.module.knowledge.controller.admin.vo;

import java.util.List;

/**
 * 文档预览 VO：带水印、禁止下载。
 */
public record KnowledgePreviewRespVO(
        /** 文档 ID。 */
        String docId,
        /** 文档名称。 */
        String name,
        /** 文件类型。 */
        String type,
        /** 文件大小展示值。 */
        String size,
        /** 页数。 */
        Integer pages,
        /** 预览地址。 */
        String url,
        /** 预览地址过期时间。 */
        String expireAt,
        /** 水印文案。 */
        String watermark,
        /** 切片明细。 */
        List<KnowledgeChunkRespVO> chunks,
        /** 是否允许下载。 */
        Boolean downloadAllowed) {
}
