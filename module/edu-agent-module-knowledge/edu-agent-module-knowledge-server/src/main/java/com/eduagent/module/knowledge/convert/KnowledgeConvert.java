package com.eduagent.module.knowledge.convert;

import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeBaseRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeChunkHitRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeChunkRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocAccessRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocDetailRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocOptionRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgePreviewRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeSearchRespVO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeBaseDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeDocDO;
import com.eduagent.module.knowledge.manager.RetrievalManager;
import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;

import java.util.Arrays;
import java.util.List;

/**
 * 知识模块对象转换器：DO / BO → VO，字段名与旧版接口 JSON 完全一致。
 */
public final class KnowledgeConvert {

    /** 文档水印文案。 */
    private static final String WATERMARK = "华东师范大学 · 内部资料";

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private KnowledgeConvert() {
    }

    /**
     * 知识库 DO 转列表项。
     *
     * @param base     知识库 DO
     * @param docCount 实时文档数
     * @param chunkCount 实时切片数
     * @param hitRate30d 近 30 天命中率
     * @return 知识库列表项
     */
    public static KnowledgeBaseRespVO toBaseResp(KnowledgeBaseDO base, int docCount, int chunkCount,
                                                 double hitRate30d) {
        return new KnowledgeBaseRespVO(base.getId(), base.getName(), base.getScene(), base.getDescription(),
                docCount, chunkCount, base.getSize(), base.getCoverage(), base.getEmbedding(), base.getRerank(),
                base.getStatus(), base.getUpdatedAt(), base.getOwner(), base.getPermission(),
                base.getChunkSize(), base.getOverlap(), chunkCount, hitRate30d);
    }

    /**
     * 文档 DO 转列表项。
     *
     * @param doc        文档 DO
     * @param chunkCount 实时切片数
     * @param expireAt   预览地址过期时间
     * @return 文档列表项
     */
    public static KnowledgeDocRespVO toDocResp(KnowledgeDocDO doc, int chunkCount, String expireAt) {
        return new KnowledgeDocRespVO(doc.getId(), doc.getKbId(), doc.getKbName(), doc.getName(), doc.getType(),
                doc.getSize(), doc.getPages(), chunkCount, doc.getStatus(), doc.getUpdatedAt(), doc.getOwner(),
                doc.getVersion(), doc.getCoverage(), split(doc.getTags()), doc.getParseEngine(), doc.getChecksum(),
                doc.getPreviewUrl(), expireAt);
    }

    /**
     * 文档 DO 转详情：在列表字段基础上追加切片明细与受控访问配置。
     *
     * @param doc        文档 DO
     * @param chunkCount 实时切片数
     * @param expireAt   预览地址过期时间
     * @param chunks     切片列表
     * @return 文档详情
     */
    public static KnowledgeDocDetailRespVO toDocDetail(KnowledgeDocDO doc, int chunkCount, String expireAt,
                                                       List<KnowledgeChunkDO> chunks) {
        List<KnowledgeChunkRespVO> details = chunks.stream().map(KnowledgeConvert::toChunkResp).toList();
        KnowledgeDocAccessRespVO access = new KnowledgeDocAccessRespVO(doc.getPreviewUrl(), expireAt,
                WATERMARK, false, true);
        return new KnowledgeDocDetailRespVO(doc.getId(), doc.getKbId(), doc.getKbName(), doc.getName(),
                doc.getType(), doc.getSize(), doc.getPages(), chunkCount, doc.getStatus(), doc.getUpdatedAt(),
                doc.getOwner(), doc.getVersion(), doc.getCoverage(), split(doc.getTags()), doc.getParseEngine(),
                doc.getChecksum(), doc.getPreviewUrl(), expireAt, details, access);
    }

    /**
     * 切片 DO 转 VO。
     *
     * @param chunk 切片 DO
     * @return 切片 VO
     */
    public static KnowledgeChunkRespVO toChunkResp(KnowledgeChunkDO chunk) {
        return new KnowledgeChunkRespVO(chunk.getId(), chunk.getPage(), chunk.getTitle(), chunk.getContent(),
                chunk.getTokens());
    }

    /**
     * 文档 DO 转下拉选项。
     *
     * @param doc 文档 DO
     * @return 下拉选项
     */
    public static KnowledgeDocOptionRespVO toOption(KnowledgeDocDO doc) {
        return new KnowledgeDocOptionRespVO(doc.getId(), doc.getName(), doc.getKbId(), doc.getPages());
    }

    /**
     * 文档详情转预览视图。
     *
     * @param detail 文档详情
     * @return 预览视图
     */
    public static KnowledgePreviewRespVO toPreview(KnowledgeDocDetailRespVO detail) {
        return new KnowledgePreviewRespVO(detail.id(), detail.name(), detail.type(), detail.size(),
                detail.pages(), detail.previewUrl(), detail.expireAt(), WATERMARK, detail.chunkDetails(), false);
    }

    /**
     * 检索命中 BO 转 VO。
     *
     * @param hit 命中结果
     * @return 命中 VO
     */
    public static KnowledgeChunkHitRespVO toHitResp(KnowledgeRetrievalHitBO hit) {
        return new KnowledgeChunkHitRespVO(hit.chunkId(), hit.docId(), hit.docName(), hit.kbId(), hit.kbName(),
                hit.page(), hit.title(), hit.content(), hit.score(), hit.vectorScore(), hit.bm25Score());
    }

    /**
     * 检索结果转搜索响应。
     *
     * @param outcome 检索结果
     * @return 搜索响应
     */
    public static KnowledgeSearchRespVO toSearchResp(RetrievalManager.SearchOutcome outcome) {
        List<KnowledgeChunkHitRespVO> chunks = outcome.chunks().stream()
                .map(KnowledgeConvert::toHitResp).toList();
        return new KnowledgeSearchRespVO(outcome.query(), outcome.rewritten(), outcome.latencyMs(),
                outcome.strategy(), outcome.vectorCandidates(), outcome.bm25Candidates(), chunks.size(), chunks);
    }

    /**
     * 拆分英文逗号分隔字符串。
     *
     * @param value 逗号分隔字符串
     * @return 字符串列表；为空时返回空列表
     */
    public static List<String> split(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
    }

    /**
     * 拼接字符串列表为英文逗号分隔字符串。
     *
     * @param values 字符串列表
     * @return 逗号分隔字符串；为空时返回 null
     */
    public static String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(",", values);
    }
}
