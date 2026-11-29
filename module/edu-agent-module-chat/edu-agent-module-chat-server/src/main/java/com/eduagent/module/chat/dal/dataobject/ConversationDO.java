package com.eduagent.module.chat.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 会话数据对象，对应表 {@code conversation}。
 *
 * <p>字段与旧版 H2 schema 对齐，并补充 BaseDO 的 create_time / update_time / creator /
 * updater / deleted；created_at / updated_at 为前端展示用的字符串时间。</p>
 */
@TableName("conversation")
public class ConversationDO extends BaseDO {

    /** 会话 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID。 */
    private String tenantId;

    /** 用户 ID。 */
    private String userId;

    /** Agent ID。 */
    private String agentId;

    /** Agent 名称（冗余，便于列表展示）。 */
    private String agentName;

    /** 会话标题。 */
    private String title;

    /** 会话状态。 */
    private String state;

    /** 消息数量（一问一答计 2 条）。 */
    private Integer messageCount;

    /** 累计 Token 数。 */
    private Long totalTokens;

    /** 累计成本（微元）。 */
    private Long costMicros;

    /** 创建时间展示串（yyyy-MM-dd HH:mm:ss）。 */
    private String createdAt;

    /** 更新时间展示串（yyyy-MM-dd HH:mm:ss）。 */
    private String updatedAt;

    /** 获取会话 ID。 @return 会话 ID */
    public String getId() { return id; }

    /** 设置会话 ID。 @param id 会话 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取用户 ID。 @return 用户 ID */
    public String getUserId() { return userId; }

    /** 设置用户 ID。 @param userId 用户 ID */
    public void setUserId(String userId) { this.userId = userId; }

    /** 获取 Agent ID。 @return Agent ID */
    public String getAgentId() { return agentId; }

    /** 设置 Agent ID。 @param agentId Agent ID */
    public void setAgentId(String agentId) { this.agentId = agentId; }

    /** 获取 Agent 名称。 @return Agent 名称 */
    public String getAgentName() { return agentName; }

    /** 设置 Agent 名称。 @param agentName Agent 名称 */
    public void setAgentName(String agentName) { this.agentName = agentName; }

    /** 获取标题。 @return 标题 */
    public String getTitle() { return title; }

    /** 设置标题。 @param title 标题 */
    public void setTitle(String title) { this.title = title; }

    /** 获取状态。 @return 状态 */
    public String getState() { return state; }

    /** 设置状态。 @param state 状态 */
    public void setState(String state) { this.state = state; }

    /** 获取消息数。 @return 消息数 */
    public Integer getMessageCount() { return messageCount; }

    /** 设置消息数。 @param messageCount 消息数 */
    public void setMessageCount(Integer messageCount) { this.messageCount = messageCount; }

    /** 获取累计 Token。 @return 累计 Token */
    public Long getTotalTokens() { return totalTokens; }

    /** 设置累计 Token。 @param totalTokens 累计 Token */
    public void setTotalTokens(Long totalTokens) { this.totalTokens = totalTokens; }

    /** 获取累计成本（微元）。 @return 累计成本 */
    public Long getCostMicros() { return costMicros; }

    /** 设置累计成本（微元）。 @param costMicros 累计成本 */
    public void setCostMicros(Long costMicros) { this.costMicros = costMicros; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
