package com.eduagent.module.chat.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 消息引用数据对象，对应表 {@code message_citation}。
 *
 * <p>一条助手消息可引用多个知识片段，idx 为正文角标序号；表主键为 (message_id, idx)。
 * MyBatis-Plus 仅支持单主键，这里把 messageId 标注为逻辑主键，插入与按消息查询不受影响，
 * 不使用 selectById / updateById 等单主键方法。</p>
 */
@TableName("message_citation")
public class MessageCitationDO extends BaseDO {

    /** 所属消息 ID。 */
    @TableId(type = IdType.INPUT)
    private String messageId;

    /** 引用序号，从 1 开始。 */
    private Integer idx;

    /** 文档 ID。 */
    private String docId;

    /** 文档名称。 */
    private String docName;

    /** 知识库 ID。 */
    private String kbId;

    /** 知识库名称。 */
    private String kbName;

    /** 页码。 */
    private Integer page;

    /** 章节标题。 */
    private String title;

    /** 引用片段摘要。 */
    private String snippet;

    /** 检索得分。 */
    private Double score;

    /** 获取消息 ID。 @return 消息 ID */
    public String getMessageId() { return messageId; }

    /** 设置消息 ID。 @param messageId 消息 ID */
    public void setMessageId(String messageId) { this.messageId = messageId; }

    /** 获取引用序号。 @return 引用序号 */
    public Integer getIdx() { return idx; }

    /** 设置引用序号。 @param idx 引用序号 */
    public void setIdx(Integer idx) { this.idx = idx; }

    /** 获取文档 ID。 @return 文档 ID */
    public String getDocId() { return docId; }

    /** 设置文档 ID。 @param docId 文档 ID */
    public void setDocId(String docId) { this.docId = docId; }

    /** 获取文档名称。 @return 文档名称 */
    public String getDocName() { return docName; }

    /** 设置文档名称。 @param docName 文档名称 */
    public void setDocName(String docName) { this.docName = docName; }

    /** 获取知识库 ID。 @return 知识库 ID */
    public String getKbId() { return kbId; }

    /** 设置知识库 ID。 @param kbId 知识库 ID */
    public void setKbId(String kbId) { this.kbId = kbId; }

    /** 获取知识库名称。 @return 知识库名称 */
    public String getKbName() { return kbName; }

    /** 设置知识库名称。 @param kbName 知识库名称 */
    public void setKbName(String kbName) { this.kbName = kbName; }

    /** 获取页码。 @return 页码 */
    public Integer getPage() { return page; }

    /** 设置页码。 @param page 页码 */
    public void setPage(Integer page) { this.page = page; }

    /** 获取章节标题。 @return 章节标题 */
    public String getTitle() { return title; }

    /** 设置章节标题。 @param title 章节标题 */
    public void setTitle(String title) { this.title = title; }

    /** 获取引用摘要。 @return 引用摘要 */
    public String getSnippet() { return snippet; }

    /** 设置引用摘要。 @param snippet 引用摘要 */
    public void setSnippet(String snippet) { this.snippet = snippet; }

    /** 获取检索得分。 @return 检索得分 */
    public Double getScore() { return score; }

    /** 设置检索得分。 @param score 检索得分 */
    public void setScore(Double score) { this.score = score; }
}
