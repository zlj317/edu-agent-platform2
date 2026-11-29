package com.eduagent.module.chat.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 链路步骤数据对象，对应表 {@code trace_step}。
 *
 * <p>每次对话按阶段写入多条步骤，Observability 页面按 trace_id 聚合成一次请求；
 * 步骤耗时与状态均为运行时真实采集值。</p>
 */
@TableName("trace_step")
public class TraceStepDO extends BaseDO {

    /** 步骤 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 链路 ID。 */
    private String traceId;

    /** 会话 ID。 */
    private String conversationId;

    /** 步骤序号。 */
    private Integer stepNo;

    /** 步骤类型。 */
    private String type;

    /** 步骤名称。 */
    private String name;

    /** 输入摘要。 */
    private String input;

    /** 输出摘要。 */
    private String output;

    /** 耗时（毫秒）。 */
    private Long durationMs;

    /** 状态：success / failed / blocked。 */
    private String status;

    /** 创建时间展示串（yyyy-MM-dd HH:mm:ss）。 */
    private String createdAt;

    /** 获取步骤 ID。 @return 步骤 ID */
    public String getId() { return id; }

    /** 设置步骤 ID。 @param id 步骤 ID */
    public void setId(String id) { this.id = id; }

    /** 获取链路 ID。 @return 链路 ID */
    public String getTraceId() { return traceId; }

    /** 设置链路 ID。 @param traceId 链路 ID */
    public void setTraceId(String traceId) { this.traceId = traceId; }

    /** 获取会话 ID。 @return 会话 ID */
    public String getConversationId() { return conversationId; }

    /** 设置会话 ID。 @param conversationId 会话 ID */
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    /** 获取步骤序号。 @return 步骤序号 */
    public Integer getStepNo() { return stepNo; }

    /** 设置步骤序号。 @param stepNo 步骤序号 */
    public void setStepNo(Integer stepNo) { this.stepNo = stepNo; }

    /** 获取步骤类型。 @return 步骤类型 */
    public String getType() { return type; }

    /** 设置步骤类型。 @param type 步骤类型 */
    public void setType(String type) { this.type = type; }

    /** 获取步骤名称。 @return 步骤名称 */
    public String getName() { return name; }

    /** 设置步骤名称。 @param name 步骤名称 */
    public void setName(String name) { this.name = name; }

    /** 获取输入摘要。 @return 输入摘要 */
    public String getInput() { return input; }

    /** 设置输入摘要。 @param input 输入摘要 */
    public void setInput(String input) { this.input = input; }

    /** 获取输出摘要。 @return 输出摘要 */
    public String getOutput() { return output; }

    /** 设置输出摘要。 @param output 输出摘要 */
    public void setOutput(String output) { this.output = output; }

    /** 获取耗时。 @return 耗时（毫秒） */
    public Long getDurationMs() { return durationMs; }

    /** 设置耗时。 @param durationMs 耗时（毫秒） */
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
