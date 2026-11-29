package com.eduagent.module.chat.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 用量流水数据对象，对应表 {@code usage_record}。
 *
 * <p>金额统一以微元存储（1 元 = 1,000,000 微元）；Cost 页面按 tenant_id / model
 * 聚合 token 与成本，字段与旧版计量流水 JSON 保持一致。</p>
 */
@TableName("usage_record")
public class UsageRecordDO extends BaseDO {

    /** 记录 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID。 */
    private String tenantId;

    /** 应用 ID（此处记录 Agent 编码）。 */
    private String appId;

    /** 模型 ID。 */
    private String model;

    /** 工具 ID。 */
    private String toolId;

    /** 输入 Token 数。 */
    private Long promptTokens;

    /** 输出 Token 数。 */
    private Long completionTokens;

    /** 成本（微元）。 */
    private Long costMicros;

    /** 创建时间展示串（yyyy-MM-dd HH:mm:ss）。 */
    private String createdAt;

    /** 获取记录 ID。 @return 记录 ID */
    public String getId() { return id; }

    /** 设置记录 ID。 @param id 记录 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取应用 ID。 @return 应用 ID */
    public String getAppId() { return appId; }

    /** 设置应用 ID。 @param appId 应用 ID */
    public void setAppId(String appId) { this.appId = appId; }

    /** 获取模型 ID。 @return 模型 ID */
    public String getModel() { return model; }

    /** 设置模型 ID。 @param model 模型 ID */
    public void setModel(String model) { this.model = model; }

    /** 获取工具 ID。 @return 工具 ID */
    public String getToolId() { return toolId; }

    /** 设置工具 ID。 @param toolId 工具 ID */
    public void setToolId(String toolId) { this.toolId = toolId; }

    /** 获取输入 Token。 @return 输入 Token */
    public Long getPromptTokens() { return promptTokens; }

    /** 设置输入 Token。 @param promptTokens 输入 Token */
    public void setPromptTokens(Long promptTokens) { this.promptTokens = promptTokens; }

    /** 获取输出 Token。 @return 输出 Token */
    public Long getCompletionTokens() { return completionTokens; }

    /** 设置输出 Token。 @param completionTokens 输出 Token */
    public void setCompletionTokens(Long completionTokens) { this.completionTokens = completionTokens; }

    /** 获取成本（微元）。 @return 成本（微元） */
    public Long getCostMicros() { return costMicros; }

    /** 设置成本（微元）。 @param costMicros 成本（微元） */
    public void setCostMicros(Long costMicros) { this.costMicros = costMicros; }

    /** 获取创建时间展示串。 @return 创建时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建时间展示串。 @param createdAt 创建时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
