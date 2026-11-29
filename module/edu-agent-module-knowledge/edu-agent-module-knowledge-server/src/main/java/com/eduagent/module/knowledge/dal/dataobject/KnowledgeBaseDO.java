package com.eduagent.module.knowledge.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 知识库数据对象，对应表 {@code knowledge_base}。
 *
 * <p>只保存知识库的静态配置；文档数、切片数、命中率等运营指标由运行时聚合
 * {@code knowledge_doc}、{@code knowledge_chunk} 与 {@code retrieval_log} 得到，不落库。</p>
 */
@TableName("knowledge_base")
public class KnowledgeBaseDO extends BaseDO {

    /** 知识库 ID，主键（如 KB-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 知识库名称。 */
    private String name;

    /** 业务场景。 */
    private String scene;

    /** 知识库说明。 */
    private String description;

    /** 存储占用展示值（如 3.8 GB）。 */
    @TableField("store_size")
    private String size;

    /** 解析覆盖率（百分比）。 */
    private Double coverage;

    /** 向量模型说明。 */
    private String embedding;

    /** 重排模型说明。 */
    private String rerank;

    /** 状态：已就绪 / 索引中。 */
    private String status;

    /** 负责人。 */
    private String owner;

    /** 权限说明。 */
    private String permission;

    /** 切片大小（字符数）。 */
    private Integer chunkSize;

    /** 切片重叠大小（字符数）。 */
    private Integer overlap;

    /** 更新时间（展示用字符串）。 */
    private String updatedAt;

    /** 获取知识库 ID。 @return 知识库 ID */
    public String getId() { return id; }

    /** 设置知识库 ID。 @param id 知识库 ID */
    public void setId(String id) { this.id = id; }

    /** 获取知识库名称。 @return 知识库名称 */
    public String getName() { return name; }

    /** 设置知识库名称。 @param name 知识库名称 */
    public void setName(String name) { this.name = name; }

    /** 获取业务场景。 @return 业务场景 */
    public String getScene() { return scene; }

    /** 设置业务场景。 @param scene 业务场景 */
    public void setScene(String scene) { this.scene = scene; }

    /** 获取知识库说明。 @return 知识库说明 */
    public String getDescription() { return description; }

    /** 设置知识库说明。 @param description 知识库说明 */
    public void setDescription(String description) { this.description = description; }

    /** 获取存储占用展示值。 @return 存储占用 */
    public String getSize() { return size; }

    /** 设置存储占用展示值。 @param size 存储占用 */
    public void setSize(String size) { this.size = size; }

    /** 获取解析覆盖率。 @return 覆盖率（百分比） */
    public Double getCoverage() { return coverage; }

    /** 设置解析覆盖率。 @param coverage 覆盖率（百分比） */
    public void setCoverage(Double coverage) { this.coverage = coverage; }

    /** 获取向量模型说明。 @return 向量模型说明 */
    public String getEmbedding() { return embedding; }

    /** 设置向量模型说明。 @param embedding 向量模型说明 */
    public void setEmbedding(String embedding) { this.embedding = embedding; }

    /** 获取重排模型说明。 @return 重排模型说明 */
    public String getRerank() { return rerank; }

    /** 设置重排模型说明。 @param rerank 重排模型说明 */
    public void setRerank(String rerank) { this.rerank = rerank; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取负责人。 @return 负责人 */
    public String getOwner() { return owner; }

    /** 设置负责人。 @param owner 负责人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取权限说明。 @return 权限说明 */
    public String getPermission() { return permission; }

    /** 设置权限说明。 @param permission 权限说明 */
    public void setPermission(String permission) { this.permission = permission; }

    /** 获取切片大小。 @return 切片大小（字符数） */
    public Integer getChunkSize() { return chunkSize; }

    /** 设置切片大小。 @param chunkSize 切片大小（字符数） */
    public void setChunkSize(Integer chunkSize) { this.chunkSize = chunkSize; }

    /** 获取切片重叠大小。 @return 重叠大小（字符数） */
    public Integer getOverlap() { return overlap; }

    /** 设置切片重叠大小。 @param overlap 重叠大小（字符数） */
    public void setOverlap(Integer overlap) { this.overlap = overlap; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
