package com.eduagent.module.knowledge.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 知识文档数据对象，对应表 {@code knowledge_doc}。
 *
 * <p>文档切片数不落库，由 {@code knowledge_chunk} 实时聚合，保证展示值与真实切片一致。</p>
 */
@TableName("knowledge_doc")
public class KnowledgeDocDO extends BaseDO {

    /** 文档 ID，主键（如 D-1001）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属知识库 ID。 */
    private String kbId;

    /** 所属知识库名称（冗余，避免列表查询再关联）。 */
    private String kbName;

    /** 文档名称。 */
    private String name;

    /** 文件类型（PDF / DOCX 等）。 */
    @TableField("file_type")
    private String type;

    /** 文件大小展示值。 */
    @TableField("file_size")
    private String size;

    /** 页数。 */
    private Integer pages;

    /** 索引状态：已就绪 / 索引中 / 解析失败。 */
    private String status;

    /** 更新时间（展示用字符串）。 */
    private String updatedAt;

    /** 负责人。 */
    private String owner;

    /** 文档版本号。 */
    @TableField("doc_version")
    private String version;

    /** 解析覆盖率（百分比）。 */
    private Double coverage;

    /** 标签列表，英文逗号分隔。 */
    private String tags;

    /** 解析引擎说明。 */
    private String parseEngine;

    /** 内容校验和。 */
    private String checksum;

    /** 受控预览地址。 */
    private String previewUrl;

    /** 获取文档 ID。 @return 文档 ID */
    public String getId() { return id; }

    /** 设置文档 ID。 @param id 文档 ID */
    public void setId(String id) { this.id = id; }

    /** 获取知识库 ID。 @return 知识库 ID */
    public String getKbId() { return kbId; }

    /** 设置知识库 ID。 @param kbId 知识库 ID */
    public void setKbId(String kbId) { this.kbId = kbId; }

    /** 获取知识库名称。 @return 知识库名称 */
    public String getKbName() { return kbName; }

    /** 设置知识库名称。 @param kbName 知识库名称 */
    public void setKbName(String kbName) { this.kbName = kbName; }

    /** 获取文档名称。 @return 文档名称 */
    public String getName() { return name; }

    /** 设置文档名称。 @param name 文档名称 */
    public void setName(String name) { this.name = name; }

    /** 获取文件类型。 @return 文件类型 */
    public String getType() { return type; }

    /** 设置文件类型。 @param type 文件类型 */
    public void setType(String type) { this.type = type; }

    /** 获取文件大小展示值。 @return 文件大小 */
    public String getSize() { return size; }

    /** 设置文件大小展示值。 @param size 文件大小 */
    public void setSize(String size) { this.size = size; }

    /** 获取页数。 @return 页数 */
    public Integer getPages() { return pages; }

    /** 设置页数。 @param pages 页数 */
    public void setPages(Integer pages) { this.pages = pages; }

    /** 获取索引状态。 @return 索引状态 */
    public String getStatus() { return status; }

    /** 设置索引状态。 @param status 索引状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    /** 获取负责人。 @return 负责人 */
    public String getOwner() { return owner; }

    /** 设置负责人。 @param owner 负责人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取文档版本号。 @return 版本号 */
    public String getVersion() { return version; }

    /** 设置文档版本号。 @param version 版本号 */
    public void setVersion(String version) { this.version = version; }

    /** 获取解析覆盖率。 @return 覆盖率（百分比） */
    public Double getCoverage() { return coverage; }

    /** 设置解析覆盖率。 @param coverage 覆盖率（百分比） */
    public void setCoverage(Double coverage) { this.coverage = coverage; }

    /** 获取标签串。 @return 标签串 */
    public String getTags() { return tags; }

    /** 设置标签串。 @param tags 标签串 */
    public void setTags(String tags) { this.tags = tags; }

    /** 获取解析引擎说明。 @return 解析引擎说明 */
    public String getParseEngine() { return parseEngine; }

    /** 设置解析引擎说明。 @param parseEngine 解析引擎说明 */
    public void setParseEngine(String parseEngine) { this.parseEngine = parseEngine; }

    /** 获取内容校验和。 @return 内容校验和 */
    public String getChecksum() { return checksum; }

    /** 设置内容校验和。 @param checksum 内容校验和 */
    public void setChecksum(String checksum) { this.checksum = checksum; }

    /** 获取受控预览地址。 @return 预览地址 */
    public String getPreviewUrl() { return previewUrl; }

    /** 设置受控预览地址。 @param previewUrl 预览地址 */
    public void setPreviewUrl(String previewUrl) { this.previewUrl = previewUrl; }
}
