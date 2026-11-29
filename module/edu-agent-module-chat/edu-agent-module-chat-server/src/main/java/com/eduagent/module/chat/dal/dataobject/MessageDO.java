package com.eduagent.module.chat.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 会话消息数据对象，对应表 {@code message}。
 *
 * <p>一条对话消息；tokens 记录输入 + 输出之和，latency_ms 记录所在轮次的整轮耗时，
 * feedback 保存用户的点赞/点踩反馈。</p>
 */
@TableName("message")
public class MessageDO extends BaseDO {

    /** 消息 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属会话 ID。 */
    private String conversationId;

    /** 角色：user / assistant。 */
    private String role;

    /** 消息正文。 */
    private String content;

    /** 链路追踪 ID。 */
    private String traceId;

    /** Token 数。 */
    private Integer tokens;

    /** 延迟（毫秒）。 */
    private Long latencyMs;

    /** 用户反馈：up / down。 */
    private String feedback;

    /** 创建时间展示串（yyyy-MM-dd HH:mm:ss）。 */
    private String createdAt;

    /** 获取消息 ID。 @return 消息 ID */
    public String getId() { return id; }

    /** 设置消息 ID。 @param id 消息 ID */
    public void setId(String id) { this.id = id; }

    /** 获取会话 ID。 @return 会话 ID */
    public String getConversationId() { return conversationId; }

    /** 设置会话 ID。 @param conversationId 会话 ID */
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    /** 获取角色。 @return 角色 */
    public String getRole() { return role; }

    /** 设置角色。 @param role 角色 */
    public void setRole(String role) { this.role = role; }

    /** 获取正文。 @return 正文 */
    public String getContent() { return content; }

    /** 设置正文。 @param content 正文 */
    public void setContent(String content) { this.content = content; }

    /** 获取链路 ID。 @return 链路 ID */
    public String getTraceId() { return traceId; }

    /** 设置链路 ID。 @param traceId 链路 ID */
    public void setTraceId(String traceId) { this.traceId = traceId; }

    /** 获取 Token 数。 @return Token 数 */
    public Integer getTokens() { return tokens; }

    /** 设置 Token 数。 @param tokens Token 数 */
    public void setTokens(Integer tokens) { this.tokens = tokens; }

    /** 获取延迟。 @return 延迟（毫秒） */
    public Long getLatencyMs() { return latencyMs; }

    /** 设置延迟。 @param latencyMs 延迟（毫秒） */
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }

    /** 获取反馈。 @return 反馈 */
    public String getFeedback() { return feedback; }

    /** 设置反馈。 @param feedback 反馈 */
    public void setFeedback(String feedback) { this.feedback = feedback; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
