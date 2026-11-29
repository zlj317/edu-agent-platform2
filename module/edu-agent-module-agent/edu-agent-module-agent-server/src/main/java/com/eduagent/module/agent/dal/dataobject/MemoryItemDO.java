package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 记忆条目数据对象，对应表 {@code memory_item}。
 *
 * <p>key 为数据库保留字，落库列名为 {@code mem_key}，对外仍以 key 字段输出。</p>
 */
@TableName("memory_item")
public class MemoryItemDO extends BaseDO {

    /** 记忆 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID。 */
    private String tenantId;

    /** 用户 ID。 */
    private String userId;

    /** 记忆类型：长期记忆 / 情景记忆 / 工作记忆。 */
    private String type;

    /** 记忆键，用于同类覆盖判定（数据库列 mem_key，避免与 MySQL 保留字 key 冲突）。 */
    @TableField("mem_key")
    private String memKey;

    /** 记忆内容。 */
    private String content;

    /** 置信度。 */
    private Double confidence;

    /** 状态：ACTIVE / CONFLICTED / ARCHIVED。 */
    private String status;

    /** 创建时间（展示用字符串）。 */
    private String createdAt;

    /** 过期日期。 */
    private String expiresAt;

    /** 被召回次数。 */
    private Integer useCount;

    /** 获取记忆 ID。 @return 记忆 ID */
    public String getId() { return id; }

    /** 设置记忆 ID。 @param id 记忆 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取用户 ID。 @return 用户 ID */
    public String getUserId() { return userId; }

    /** 设置用户 ID。 @param userId 用户 ID */
    public void setUserId(String userId) { this.userId = userId; }

    /** 获取记忆类型。 @return 记忆类型 */
    public String getType() { return type; }

    /** 设置记忆类型。 @param type 记忆类型 */
    public void setType(String type) { this.type = type; }

    /** 获取记忆键。 @return 记忆键 */
    public String getMemKey() { return memKey; }

    /** 设置记忆键。 @param memKey 记忆键 */
    public void setMemKey(String memKey) { this.memKey = memKey; }

    /** 获取记忆内容。 @return 记忆内容 */
    public String getContent() { return content; }

    /** 设置记忆内容。 @param content 记忆内容 */
    public void setContent(String content) { this.content = content; }

    /** 获取置信度。 @return 置信度 */
    public Double getConfidence() { return confidence; }

    /** 设置置信度。 @param confidence 置信度 */
    public void setConfidence(Double confidence) { this.confidence = confidence; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** 获取过期日期。 @return 过期日期 */
    public String getExpiresAt() { return expiresAt; }

    /** 设置过期日期。 @param expiresAt 过期日期 */
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }

    /** 获取召回次数。 @return 召回次数 */
    public Integer getUseCount() { return useCount; }

    /** 设置召回次数。 @param useCount 召回次数 */
    public void setUseCount(Integer useCount) { this.useCount = useCount; }
}
