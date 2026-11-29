package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * Prompt 版本数据对象，对应表 {@code prompt_version}。
 *
 * <p>version 为展示版本号（v12），sort 保证版本链顺序，发布/回滚时以状态字段流转。</p>
 */
@TableName("prompt_version")
public class PromptVersionDO extends BaseDO {

    /** 版本记录 ID，主键（Prompt ID + 版本号）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属 Prompt ID。 */
    private String promptId;

    /** 版本号，形如 v12。 */
    private String version;

    /** 状态：active / gray / archived / draft。 */
    private String status;

    /** 作者。 */
    private String author;

    /** 创建时间（展示用字符串）。 */
    private String createdAt;

    /** 版本变更说明。 */
    private String note;

    /** 版本评测得分。 */
    private Double evalScore;

    /** 提示词正文。 */
    private String content;

    /** 平均 Token 数。 */
    private Integer tokens;

    /** 版本顺序（升序）。 */
    private Integer sort;

    /** 获取版本记录 ID。 @return 版本记录 ID */
    public String getId() { return id; }

    /** 设置版本记录 ID。 @param id 版本记录 ID */
    public void setId(String id) { this.id = id; }

    /** 获取 Prompt ID。 @return Prompt ID */
    public String getPromptId() { return promptId; }

    /** 设置 Prompt ID。 @param promptId Prompt ID */
    public void setPromptId(String promptId) { this.promptId = promptId; }

    /** 获取版本号。 @return 版本号 */
    public String getVersion() { return version; }

    /** 设置版本号。 @param version 版本号 */
    public void setVersion(String version) { this.version = version; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取作者。 @return 作者 */
    public String getAuthor() { return author; }

    /** 设置作者。 @param author 作者 */
    public void setAuthor(String author) { this.author = author; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** 获取变更说明。 @return 变更说明 */
    public String getNote() { return note; }

    /** 设置变更说明。 @param note 变更说明 */
    public void setNote(String note) { this.note = note; }

    /** 获取评测得分。 @return 评测得分 */
    public Double getEvalScore() { return evalScore; }

    /** 设置评测得分。 @param evalScore 评测得分 */
    public void setEvalScore(Double evalScore) { this.evalScore = evalScore; }

    /** 获取提示词正文。 @return 提示词正文 */
    public String getContent() { return content; }

    /** 设置提示词正文。 @param content 提示词正文 */
    public void setContent(String content) { this.content = content; }

    /** 获取平均 Token 数。 @return 平均 Token 数 */
    public Integer getTokens() { return tokens; }

    /** 设置平均 Token 数。 @param tokens 平均 Token 数 */
    public void setTokens(Integer tokens) { this.tokens = tokens; }

    /** 获取版本顺序。 @return 版本顺序 */
    public Integer getSort() { return sort; }

    /** 设置版本顺序。 @param sort 版本顺序 */
    public void setSort(Integer sort) { this.sort = sort; }
}
