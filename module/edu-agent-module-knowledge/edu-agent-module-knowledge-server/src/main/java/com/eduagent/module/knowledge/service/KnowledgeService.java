package com.eduagent.module.knowledge.service;

import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeBaseRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocDetailRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocOptionRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgePreviewRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeSearchRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeUploadReqVO;

import java.util.List;

/**
 * 知识库管理服务：知识库查询、文档增删改查、上传切片、检索与预览。
 */
public interface KnowledgeService {

    /**
     * 查询知识库列表，附带实时聚合的文档数、切片数与近 30 天命中率。
     *
     * @return 知识库列表
     */
    List<KnowledgeBaseRespVO> bases();

    /**
     * 按知识库与关键词筛选文档。
     *
     * @param kbId    知识库 ID，空表示全部
     * @param keyword 关键词，匹配名称或标签
     * @return 文档列表
     */
    List<KnowledgeDocRespVO> documents(String kbId, String keyword);

    /**
     * 查询文档详情，包含切片明细与受控访问配置。
     *
     * @param id 文档 ID
     * @return 文档详情
     */
    KnowledgeDocDetailRespVO document(String id);

    /**
     * 查询文档下拉选项。
     *
     * @return 下拉选项列表
     */
    List<KnowledgeDocOptionRespVO> docOptions();

    /**
     * 上传文档：切片后写入数据库。
     *
     * @param req      上传参数
     * @param tenantId 租户 ID
     * @param owner    负责人
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 新建文档
     */
    KnowledgeDocRespVO upload(KnowledgeUploadReqVO req, String tenantId, String owner, String actor, String ip);

    /**
     * 重建文档索引（恢复为已就绪并刷新时间）。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的文档
     */
    KnowledgeDocRespVO reindex(String docId, String tenantId, String actor);

    /**
     * 删除文档及其全部切片。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     */
    void deleteDoc(String docId, String tenantId, String actor);

    /**
     * 知识检索：返回改写文本、实测耗时、策略与命中片段。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID 列表，空表示全部
     * @param topK     返回条数
     * @param hybrid   是否启用混合检索
     * @param rerank   是否启用重排
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 检索结果
     */
    KnowledgeSearchRespVO search(String tenantId, String query, List<String> kbIds, int topK,
                                 boolean hybrid, boolean rerank, String actor, String ip);

    /**
     * 预览文档内容。
     *
     * @param docId 文档 ID
     * @return 预览信息
     */
    KnowledgePreviewRespVO preview(String docId);
}
