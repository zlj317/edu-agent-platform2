package com.eduagent.module.knowledge.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 知识切片数据对象，对应表 {@code knowledge_chunk}。
 *
 * <p>切片是检索与引用的最小单位；检索时按关键词与确定性哈希向量实时计算相似度，
 * 不额外存储向量列，保证数据可解释且可随内容更新立即生效。</p>
 */
@TableName("knowledge_chunk")
public class KnowledgeChunkDO extends BaseDO {

    /** 切片 ID，主键（如 CK-D-1001-1）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属文档 ID。 */
    private String docId;

    /** 所属知识库 ID。 */
    private String kbId;

    /** 所属知识库名称（冗余）。 */
    private String kbName;

    /** 所属文档名称（冗余）。 */
    private String docName;

    /** 切片在文档内的序号，从 1 开始。 */
    private Integer chunkIndex;

    /** 页码（用于引用定位）。 */
    @TableField("page_no")
    private Integer page;

    /** 章节标题。 */
    private String title;

    /** 切片正文。 */
    private String content;

    /** 切片 Token 数（按分词结果统计）。 */
    private Integer tokens;

    /** 获取切片 ID。 @return 切片 ID */
    public String getId() { return id; }

    /** 设置切片 ID。 @param id 切片 ID */
    public void setId(String id) { this.id = id; }

    /** 获取文档 ID。 @return 文档 ID */
    public String getDocId() { return docId; }

    /** 设置文档 ID。 @param docId 文档 ID */
    public void setDocId(String docId) { this.docId = docId; }

    /** 获取知识库 ID。 @return 知识库 ID */
    public String getKbId() { return kbId; }

    /** 设置知识库 ID。 @param kbId 知识库 ID */
    public void setKbId(String kbId) { this.kbId = kbId; }

    /** 获取知识库名称。 @return 知识库名称 */
    public String getKbName() { return kbName; }

    /** 设置知识库名称。 @param kbName 知识库名称 */
    public void setKbName(String kbName) { this.kbName = kbName; }

    /** 获取文档名称。 @return 文档名称 */
    public String getDocName() { return docName; }

    /** 设置文档名称。 @param docName 文档名称 */
    public void setDocName(String docName) { this.docName = docName; }

    /** 获取切片序号。 @return 切片序号 */
    public Integer getChunkIndex() { return chunkIndex; }

    /** 设置切片序号。 @param chunkIndex 切片序号 */
    public void setChunkIndex(Integer chunkIndex) { this.chunkIndex = chunkIndex; }

    /** 获取页码。 @return 页码 */
    public Integer getPage() { return page; }

    /** 设置页码。 @param page 页码 */
    public void setPage(Integer page) { this.page = page; }

    /** 获取章节标题。 @return 章节标题 */
    public String getTitle() { return title; }

    /** 设置章节标题。 @param title 章节标题 */
    public void setTitle(String title) { this.title = title; }

    /** 获取切片正文。 @return 切片正文 */
    public String getContent() { return content; }

    /** 设置切片正文。 @param content 切片正文 */
    public void setContent(String content) { this.content = content; }

    /** 获取切片 Token 数。 @return Token 数 */
    public Integer getTokens() { return tokens; }

    /** 设置切片 Token 数。 @param tokens Token 数 */
    public void setTokens(Integer tokens) { this.tokens = tokens; }
}
