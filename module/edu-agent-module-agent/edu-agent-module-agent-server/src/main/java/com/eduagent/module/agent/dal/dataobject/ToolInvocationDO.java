package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 工具调用流水数据对象，对应表 {@code tool_invocation}。
 *
 * <p>每次调用（成功 / 失败 / 待确认 / 被拦截）都会写入一条记录，供控制台调用记录列表查询。</p>
 */
@TableName("tool_invocation")
public class ToolInvocationDO extends BaseDO {

    /** 调用记录 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 工具 ID。 */
    private String toolId;

    /** 工具名。 */
    private String toolName;

    /** 调用人。 */
    private String actor;

    /** 结果状态：成功 / 失败 / 待确认 / 被拦截。 */
    private String status;

    /** 耗时（毫秒）。 */
    private Long durationMs;

    /** 结果摘要。 */
    private String summary;

    /** 调用来源。 */
    private String source;

    /** 调用时间（展示用字符串）。 */
    private String createdAt;

    /** 获取调用记录 ID。 @return 调用记录 ID */
    public String getId() { return id; }

    /** 设置调用记录 ID。 @param id 调用记录 ID */
    public void setId(String id) { this.id = id; }

    /** 获取工具 ID。 @return 工具 ID */
    public String getToolId() { return toolId; }

    /** 设置工具 ID。 @param toolId 工具 ID */
    public void setToolId(String toolId) { this.toolId = toolId; }

    /** 获取工具名。 @return 工具名 */
    public String getToolName() { return toolName; }

    /** 设置工具名。 @param toolName 工具名 */
    public void setToolName(String toolName) { this.toolName = toolName; }

    /** 获取调用人。 @return 调用人 */
    public String getActor() { return actor; }

    /** 设置调用人。 @param actor 调用人 */
    public void setActor(String actor) { this.actor = actor; }

    /** 获取结果状态。 @return 结果状态 */
    public String getStatus() { return status; }

    /** 设置结果状态。 @param status 结果状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取耗时。 @return 耗时（毫秒） */
    public Long getDurationMs() { return durationMs; }

    /** 设置耗时。 @param durationMs 耗时（毫秒） */
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }

    /** 获取结果摘要。 @return 结果摘要 */
    public String getSummary() { return summary; }

    /** 设置结果摘要。 @param summary 结果摘要 */
    public void setSummary(String summary) { this.summary = summary; }

    /** 获取调用来源。 @return 调用来源 */
    public String getSource() { return source; }

    /** 设置调用来源。 @param source 调用来源 */
    public void setSource(String source) { this.source = source; }

    /** 获取调用时间展示串。 @return 调用时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置调用时间展示串。 @param createdAt 调用时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
