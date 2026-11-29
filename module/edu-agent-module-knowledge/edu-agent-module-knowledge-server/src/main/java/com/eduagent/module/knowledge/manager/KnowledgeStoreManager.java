package com.eduagent.module.knowledge.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeBaseDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeDocDO;
import com.eduagent.module.knowledge.dal.dataobject.RetrievalLogDO;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeBaseMapper;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeChunkMapper;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeDocMapper;
import com.eduagent.module.knowledge.dal.mapper.RetrievalLogMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识库存取管理器：封装知识库、文档、切片与检索日志的表级读写。
 *
 * <p>仅承载数据访问与查询条件组装，切片切分与检索打分分别由 {@link IngestManager}、
 * {@link RetrievalManager} 负责；统计口径与展示折算仍由服务层决定。</p>
 */
@Component
public class KnowledgeStoreManager {

    /** 知识库 Mapper。 */
    private final KnowledgeBaseMapper baseMapper;

    /** 文档 Mapper。 */
    private final KnowledgeDocMapper docMapper;

    /** 切片 Mapper。 */
    private final KnowledgeChunkMapper chunkMapper;

    /** 检索日志 Mapper。 */
    private final RetrievalLogMapper retrievalLogMapper;

    /**
     * 构造函数，注入依赖。
     *
     * @param baseMapper         知识库 Mapper
     * @param docMapper          文档 Mapper
     * @param chunkMapper        切片 Mapper
     * @param retrievalLogMapper 检索日志 Mapper
     */
    public KnowledgeStoreManager(KnowledgeBaseMapper baseMapper, KnowledgeDocMapper docMapper,
                                 KnowledgeChunkMapper chunkMapper, RetrievalLogMapper retrievalLogMapper) {
        this.baseMapper = baseMapper;
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.retrievalLogMapper = retrievalLogMapper;
    }

    /**
     * 查询全部知识库，按 ID 升序。
     *
     * @return 知识库列表
     */
    public List<KnowledgeBaseDO> listBases() {
        return baseMapper.selectList(new LambdaQueryWrapper<KnowledgeBaseDO>()
                .orderByAsc(KnowledgeBaseDO::getId));
    }

    /**
     * 按 ID 查询知识库。
     *
     * @param kbId 知识库 ID
     * @return 知识库 DO，不存在时返回 null
     */
    public KnowledgeBaseDO findBase(String kbId) {
        return baseMapper.selectById(kbId);
    }

    /**
     * 更新知识库。
     *
     * @param base 知识库 DO
     */
    public void updateBase(KnowledgeBaseDO base) {
        baseMapper.updateById(base);
    }

    /**
     * 查询全部文档，按更新时间倒序。
     *
     * @return 文档列表
     */
    public List<KnowledgeDocDO> listDocsLatestFirst() {
        return docMapper.selectList(new LambdaQueryWrapper<KnowledgeDocDO>()
                .orderByDesc(KnowledgeDocDO::getUpdatedAt));
    }

    /**
     * 查询文档下拉选项，按 ID 升序。
     *
     * @return 文档列表
     */
    public List<KnowledgeDocDO> listDocOptions() {
        return docMapper.selectList(new LambdaQueryWrapper<KnowledgeDocDO>()
                .orderByAsc(KnowledgeDocDO::getId));
    }

    /**
     * 按 ID 查询文档。
     *
     * @param docId 文档 ID
     * @return 文档 DO，不存在时返回 null
     */
    public KnowledgeDocDO findDoc(String docId) {
        return docMapper.selectById(docId);
    }

    /**
     * 新增文档。
     *
     * @param doc 文档 DO
     */
    public void insertDoc(KnowledgeDocDO doc) {
        docMapper.insert(doc);
    }

    /**
     * 更新文档。
     *
     * @param doc 文档 DO
     */
    public void updateDoc(KnowledgeDocDO doc) {
        docMapper.updateById(doc);
    }

    /**
     * 按 ID 删除文档。
     *
     * @param docId 文档 ID
     */
    public void deleteDoc(String docId) {
        docMapper.deleteById(docId);
    }

    /**
     * 查询指定文档的全部切片，按切片序号升序。
     *
     * @param docId 文档 ID
     * @return 切片列表
     */
    public List<KnowledgeChunkDO> listChunksByDoc(String docId) {
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunkDO>()
                .eq(KnowledgeChunkDO::getDocId, docId)
                .orderByAsc(KnowledgeChunkDO::getChunkIndex));
    }

    /**
     * 统计知识库文档数。
     *
     * @param kbId 知识库 ID
     * @return 文档数
     */
    public int countDocsByBase(String kbId) {
        return Math.toIntExact(docMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocDO>().eq(KnowledgeDocDO::getKbId, kbId)));
    }

    /**
     * 统计知识库切片数（同时作为向量数）。
     *
     * @param kbId 知识库 ID
     * @return 切片数
     */
    public int countChunksByBase(String kbId) {
        return Math.toIntExact(chunkMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeChunkDO>().eq(KnowledgeChunkDO::getKbId, kbId)));
    }

    /**
     * 统计文档切片数。
     *
     * @param docId 文档 ID
     * @return 切片数
     */
    public int countChunksByDoc(String docId) {
        return Math.toIntExact(chunkMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeChunkDO>().eq(KnowledgeChunkDO::getDocId, docId)));
    }

    /**
     * 统计检索范围包含指定知识库的检索次数。
     *
     * @param kbId  知识库 ID
     * @param since 统计起始时间
     * @return 检索次数
     */
    public long countScopeRetrievals(String kbId, LocalDateTime since) {
        return retrievalLogMapper.selectCount(new LambdaQueryWrapper<RetrievalLogDO>()
                .ge(RetrievalLogDO::getCreateTime, since)
                .like(RetrievalLogDO::getKbIds, kbId));
    }

    /**
     * 统计命中结果包含指定知识库的检索次数。
     *
     * @param kbId  知识库 ID
     * @param since 统计起始时间
     * @return 命中次数
     */
    public long countHitRetrievals(String kbId, LocalDateTime since) {
        return retrievalLogMapper.selectCount(new LambdaQueryWrapper<RetrievalLogDO>()
                .ge(RetrievalLogDO::getCreateTime, since)
                .like(RetrievalLogDO::getKbIds, kbId)
                .like(RetrievalLogDO::getHitKbIds, kbId));
    }
}
