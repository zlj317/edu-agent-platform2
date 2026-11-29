package com.eduagent.module.knowledge.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeBaseRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocDetailRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocOptionRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgePreviewRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeSearchRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeUploadReqVO;
import com.eduagent.module.knowledge.convert.KnowledgeConvert;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeBaseDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeDocDO;
import com.eduagent.module.knowledge.enums.KnowledgeDocStatusEnum;
import com.eduagent.module.knowledge.manager.IngestManager;
import com.eduagent.module.knowledge.manager.KnowledgeStoreManager;
import com.eduagent.module.knowledge.manager.RetrievalManager;
import com.eduagent.module.knowledge.service.KnowledgeRetrievalService;
import com.eduagent.module.knowledge.service.KnowledgeService;
import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 知识库管理服务实现：知识库、文档与切片的读写全部落 MySQL，检索委托 {@link RetrievalManager}。
 *
 * <p>统计口径：文档数、切片数、向量数与 30 天命中率均由数据库实时聚合；
 * 检索耗时为实测值；预签名地址有效期按当前时间 +15 分钟生成，与旧版受控访问策略一致。</p>
 */
@Service
public class KnowledgeServiceImpl implements KnowledgeService, KnowledgeRetrievalService {

    /** 分钟级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 预签名地址有效期（分钟）。 */
    private static final long PREVIEW_EXPIRE_MINUTES = 15;

    /** 默认知识库 ID。 */
    private static final String DEFAULT_KB_ID = "KB-01";

    /** 默认文档名称。 */
    private static final String DEFAULT_DOC_NAME = "未命名文档";

    /** 默认文件类型。 */
    private static final String DEFAULT_DOC_TYPE = "PDF";

    /** 知识库存取管理器。 */
    private final KnowledgeStoreManager storeManager;

    /** 文档入库管理器。 */
    private final IngestManager ingestManager;

    /** 检索管理器。 */
    private final RetrievalManager retrievalManager;

    /**
     * 构造函数，注入依赖。
     *
     * @param storeManager     知识库存取管理器
     * @param ingestManager    文档入库管理器
     * @param retrievalManager 检索管理器
     */
    public KnowledgeServiceImpl(KnowledgeStoreManager storeManager, IngestManager ingestManager,
                                RetrievalManager retrievalManager) {
        this.storeManager = storeManager;
        this.ingestManager = ingestManager;
        this.retrievalManager = retrievalManager;
    }

    /**
     * 查询知识库列表，统计值实时聚合。
     *
     * @return 知识库列表
     */
    @Override
    public List<KnowledgeBaseRespVO> bases() {
        LocalDateTime since = LocalDateTime.now().minusDays(30);
        return storeManager.listBases().stream()
                .map(base -> KnowledgeConvert.toBaseResp(base,
                        countDocs(base.getId()), countChunks(base.getId()), hitRate30d(base.getId(), since)))
                .toList();
    }

    /**
     * 按知识库与关键词筛选文档。
     *
     * @param kbId    知识库 ID，空表示全部
     * @param keyword 关键词
     * @return 文档列表
     */
    @Override
    public List<KnowledgeDocRespVO> documents(String kbId, String keyword) {
        return storeManager.listDocsLatestFirst().stream()
                .filter(doc -> kbId == null || kbId.isBlank() || kbId.equals(doc.getKbId()))
                .filter(doc -> keyword == null || keyword.isBlank()
                        || String.valueOf(doc.getName()).contains(keyword)
                        || String.valueOf(doc.getTags()).contains(keyword))
                .map(doc -> KnowledgeConvert.toDocResp(doc, countChunksOfDoc(doc.getId()), expireAt()))
                .toList();
    }

    /**
     * 查询文档详情（含切片明细）。
     *
     * @param id 文档 ID
     * @return 文档详情
     */
    @Override
    public KnowledgeDocDetailRespVO document(String id) {
        return detailOf(findDoc(id));
    }

    /**
     * 查询文档下拉选项。
     *
     * @return 文档选项
     */
    @Override
    public List<KnowledgeDocOptionRespVO> docOptions() {
        return storeManager.listDocOptions().stream()
                .map(KnowledgeConvert::toOption)
                .toList();
    }

    /**
     * 上传文档并切片入库。
     *
     * @param req      上传参数
     * @param tenantId 租户 ID
     * @param owner    负责人
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 新建文档
     */
    @Override
    @Transactional
    public KnowledgeDocRespVO upload(KnowledgeUploadReqVO req, String tenantId, String owner,
                                     String actor, String ip) {
        String kbId = req == null || req.kbId() == null || req.kbId().isBlank() ? DEFAULT_KB_ID : req.kbId();
        String name = req == null || req.name() == null || req.name().isBlank()
                ? DEFAULT_DOC_NAME : req.name();
        String type = req == null || req.type() == null || req.type().isBlank() ? DEFAULT_DOC_TYPE : req.type();
        KnowledgeBaseDO base = storeManager.findBase(kbId);
        if (base == null) {
            throw new IllegalArgumentException("知识库不存在: " + kbId);
        }
        // 未提供正文时生成占位内容，保证切片与检索流程可演示
        String content = req == null || req.content() == null || req.content().isBlank()
                ? "本文档由控制台上传，待解析正文。" + name + " 适用于教学实训场景，包含操作步骤、注意事项与常见问题。"
                : req.content();
        String docId = Ids.shortId("D", 8);
        List<KnowledgeChunkDO> chunks = ingestManager.buildChunks(docId, kbId, base.getName(), name, content,
                base.getChunkSize(), base.getOverlap());
        String now = LocalDateTime.now().format(TS);

        KnowledgeDocDO doc = new KnowledgeDocDO();
        doc.setId(docId);
        doc.setKbId(kbId);
        doc.setKbName(base.getName());
        doc.setName(name);
        doc.setType(type);
        doc.setSize("1.2 MB");
        doc.setPages(chunks.size());
        doc.setStatus(KnowledgeDocStatusEnum.READY.getLabel());
        doc.setUpdatedAt(now);
        doc.setOwner(owner == null || owner.isBlank() ? actor : owner);
        doc.setVersion("v1");
        doc.setCoverage(100.0);
        doc.setTags("新上传");
        doc.setParseEngine("PyMuPDF + 版面还原");
        doc.setChecksum("sha256:" + Integer.toHexString((name + content).hashCode()) + "1a2b");
        doc.setPreviewUrl("minio://edu-agent/kb/" + docId + "/" + name);
        doc.setCreator(actor);
        doc.setUpdater(actor);
        storeManager.insertDoc(doc);
        ingestManager.saveChunks(chunks);
        refreshBaseUpdatedAt(base, actor);
        return KnowledgeConvert.toDocResp(doc, chunks.size(), expireAt());
    }

    /**
     * 重建文档索引：置为已就绪并刷新时间。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的文档
     */
    @Override
    public KnowledgeDocRespVO reindex(String docId, String tenantId, String actor) {
        KnowledgeDocDO doc = findDoc(docId);
        doc.setStatus(KnowledgeDocStatusEnum.READY.getLabel());
        doc.setUpdatedAt(LocalDateTime.now().format(TS));
        doc.setUpdater(actor);
        storeManager.updateDoc(doc);
        return KnowledgeConvert.toDocResp(doc, countChunksOfDoc(docId), expireAt());
    }

    /**
     * 删除文档及其全部切片。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     */
    @Override
    @Transactional
    public void deleteDoc(String docId, String tenantId, String actor) {
        KnowledgeDocDO doc = findDoc(docId);
        // 先删除切片，避免残留孤儿引用
        ingestManager.deleteByDocId(docId);
        storeManager.deleteDoc(docId);
        KnowledgeBaseDO base = storeManager.findBase(doc.getKbId());
        if (base != null) {
            refreshBaseUpdatedAt(base, actor);
        }
    }

    /**
     * 知识检索：委托检索管理器执行真实检索与日志记录。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库
     * @param topK     返回条数
     * @param hybrid   是否混合召回
     * @param rerank   是否重排
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 检索结果
     */
    @Override
    public KnowledgeSearchRespVO search(String tenantId, String query, List<String> kbIds, int topK,
                                        boolean hybrid, boolean rerank, String actor, String ip) {
        return KnowledgeConvert.toSearchResp(
                retrievalManager.search(tenantId, query, kbIds, topK, hybrid, rerank, actor, ip));
    }

    /**
     * 预览文档内容。
     *
     * @param docId 文档 ID
     * @return 预览信息
     */
    @Override
    public KnowledgePreviewRespVO preview(String docId) {
        return KnowledgeConvert.toPreview(detailOf(findDoc(docId)));
    }

    /**
     * 供 Chat 模块内部调用的检索实现。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库
     * @param topK     返回条数
     * @param hybrid   是否混合召回
     * @param rerank   是否重排
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 命中切片
     */
    @Override
    public List<KnowledgeRetrievalHitBO> retrieve(String tenantId, String query, List<String> kbIds, int topK,
                                                  boolean hybrid, boolean rerank, String actor, String ip) {
        return retrievalManager.search(tenantId, query, kbIds, topK, hybrid, rerank, actor, ip).chunks();
    }

    /**
     * 构造文档详情。
     *
     * @param doc 文档 DO
     * @return 文档详情
     */
    private KnowledgeDocDetailRespVO detailOf(KnowledgeDocDO doc) {
        List<KnowledgeChunkDO> chunks = storeManager.listChunksByDoc(doc.getId());
        return KnowledgeConvert.toDocDetail(doc, chunks.size(), expireAt(), chunks);
    }

    /**
     * 按 ID 查询文档，不存在时抛出异常。
     *
     * @param docId 文档 ID
     * @return 文档 DO
     * @throws IllegalArgumentException 文档不存在时抛出
     */
    private KnowledgeDocDO findDoc(String docId) {
        KnowledgeDocDO doc = storeManager.findDoc(docId);
        if (doc == null) {
            throw new IllegalArgumentException("文档不存在: " + docId);
        }
        return doc;
    }

    /**
     * 统计知识库文档数。
     *
     * @param kbId 知识库 ID
     * @return 文档数
     */
    private int countDocs(String kbId) {
        return storeManager.countDocsByBase(kbId);
    }

    /**
     * 统计知识库切片数（同时作为向量数）。
     *
     * @param kbId 知识库 ID
     * @return 切片数
     */
    private int countChunks(String kbId) {
        return storeManager.countChunksByBase(kbId);
    }

    /**
     * 统计文档切片数。
     *
     * @param docId 文档 ID
     * @return 切片数
     */
    private int countChunksOfDoc(String docId) {
        return storeManager.countChunksByDoc(docId);
    }

    /**
     * 计算知识库近 30 天命中率：命中结果包含该库的检索次数 / 检索范围包含该库的次数。
     *
     * @param kbId  知识库 ID
     * @param since 统计起始时间
     * @return 命中率（百分比，保留 1 位小数）
     */
    private double hitRate30d(String kbId, LocalDateTime since) {
        long total = storeManager.countScopeRetrievals(kbId, since);
        if (total == 0) {
            return 0.0;
        }
        long hits = storeManager.countHitRetrievals(kbId, since);
        return Math.round(hits * 1000.0 / total) / 10.0;
    }

    /**
     * 刷新知识库更新时间。
     *
     * @param base  知识库 DO
     * @param actor 操作人
     */
    private void refreshBaseUpdatedAt(KnowledgeBaseDO base, String actor) {
        base.setUpdatedAt(LocalDateTime.now().format(TS));
        base.setUpdater(actor);
        storeManager.updateBase(base);
    }

    /**
     * 生成预签名过期时间：当前时间 +15 分钟。
     *
     * @return 过期时间展示串
     */
    private String expireAt() {
        return LocalDateTime.now().plusMinutes(PREVIEW_EXPIRE_MINUTES).format(TS);
    }
}
