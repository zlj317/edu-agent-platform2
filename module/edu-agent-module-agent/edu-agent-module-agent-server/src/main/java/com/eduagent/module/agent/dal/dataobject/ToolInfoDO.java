package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * MCP 工具数据对象，对应表 {@code tool_info}。
 *
 * <p>同时冗余所属 Server 的元数据列，便于按 server_id 聚合出 Server 列表，
 * 避免为演示数据额外增加 Server 表。</p>
 */
@TableName("tool_info")
public class ToolInfoDO extends BaseDO {

    /** 工具 ID，主键（与 name 一致）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 工具名（模型调用标识）。 */
    private String name;

    /** 中文展示名。 */
    private String displayName;

    /** 分类。 */
    private String category;

    /** 语义描述。 */
    private String description;

    /** 所属 MCP Server ID。 */
    private String serverId;

    /** 所属 MCP Server 名称。 */
    private String serverName;

    /** 是否只读。 */
    private Boolean readOnly;

    /** 是否需要人工审批。 */
    private Boolean requiresApproval;

    /** 是否启用。 */
    private Boolean enabled;

    /** 允许调用的角色列表，英文逗号分隔。 */
    private String allowedRoles;

    /** 近 24 小时基础调用量（列名含数字，需显式映射）。 */
    @TableField("invocations_24h")
    private Long invocations24h;

    /** 成功率（百分比）。 */
    private Double successRate;

    /** 平均延迟（毫秒）。 */
    private Long avgLatencyMs;

    /** 工具版本。 */
    private String version;

    /** 入参 JSON Schema。 */
    private String inputSchema;

    /** 排序值。 */
    private Integer sort;

    /** 更新时间（展示用字符串）。 */
    private String updatedAt;

    /** Server 接入类型。 */
    private String serverType;

    /** Server 传输方式。 */
    private String serverTransport;

    /** Server 版本。 */
    private String serverVersion;

    /** Server 端点。 */
    private String serverUrl;

    /** Server 健康状态。 */
    private String serverStatus;

    /** Server 负责团队。 */
    private String serverOwner;

    /** Server 说明。 */
    private String serverDescription;

    /** Server P95 延迟（毫秒）。 */
    private Long serverLatencyP95;

    /** Server 更新时间（展示用字符串）。 */
    private String serverUpdatedAt;

    /** 获取工具 ID。 @return 工具 ID */
    public String getId() { return id; }

    /** 设置工具 ID。 @param id 工具 ID */
    public void setId(String id) { this.id = id; }

    /** 获取工具名。 @return 工具名 */
    public String getName() { return name; }

    /** 设置工具名。 @param name 工具名 */
    public void setName(String name) { this.name = name; }

    /** 获取展示名。 @return 展示名 */
    public String getDisplayName() { return displayName; }

    /** 设置展示名。 @param displayName 展示名 */
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    /** 获取分类。 @return 分类 */
    public String getCategory() { return category; }

    /** 设置分类。 @param category 分类 */
    public void setCategory(String category) { this.category = category; }

    /** 获取描述。 @return 描述 */
    public String getDescription() { return description; }

    /** 设置描述。 @param description 描述 */
    public void setDescription(String description) { this.description = description; }

    /** 获取 Server ID。 @return Server ID */
    public String getServerId() { return serverId; }

    /** 设置 Server ID。 @param serverId Server ID */
    public void setServerId(String serverId) { this.serverId = serverId; }

    /** 获取 Server 名称。 @return Server 名称 */
    public String getServerName() { return serverName; }

    /** 设置 Server 名称。 @param serverName Server 名称 */
    public void setServerName(String serverName) { this.serverName = serverName; }

    /** 获取是否只读。 @return 是否只读 */
    public Boolean getReadOnly() { return readOnly; }

    /** 设置是否只读。 @param readOnly 是否只读 */
    public void setReadOnly(Boolean readOnly) { this.readOnly = readOnly; }

    /** 获取是否需要审批。 @return 是否需要审批 */
    public Boolean getRequiresApproval() { return requiresApproval; }

    /** 设置是否需要审批。 @param requiresApproval 是否需要审批 */
    public void setRequiresApproval(Boolean requiresApproval) { this.requiresApproval = requiresApproval; }

    /** 获取是否启用。 @return 是否启用 */
    public Boolean getEnabled() { return enabled; }

    /** 设置是否启用。 @param enabled 是否启用 */
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    /** 获取允许角色串。 @return 允许角色串 */
    public String getAllowedRoles() { return allowedRoles; }

    /** 设置允许角色串。 @param allowedRoles 允许角色串 */
    public void setAllowedRoles(String allowedRoles) { this.allowedRoles = allowedRoles; }

    /** 获取基础调用量。 @return 基础调用量 */
    public Long getInvocations24h() { return invocations24h; }

    /** 设置基础调用量。 @param invocations24h 基础调用量 */
    public void setInvocations24h(Long invocations24h) { this.invocations24h = invocations24h; }

    /** 获取成功率。 @return 成功率 */
    public Double getSuccessRate() { return successRate; }

    /** 设置成功率。 @param successRate 成功率 */
    public void setSuccessRate(Double successRate) { this.successRate = successRate; }

    /** 获取平均延迟。 @return 平均延迟（毫秒） */
    public Long getAvgLatencyMs() { return avgLatencyMs; }

    /** 设置平均延迟。 @param avgLatencyMs 平均延迟（毫秒） */
    public void setAvgLatencyMs(Long avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }

    /** 获取工具版本。 @return 工具版本 */
    public String getVersion() { return version; }

    /** 设置工具版本。 @param version 工具版本 */
    public void setVersion(String version) { this.version = version; }

    /** 获取入参 Schema。 @return 入参 Schema */
    public String getInputSchema() { return inputSchema; }

    /** 设置入参 Schema。 @param inputSchema 入参 Schema */
    public void setInputSchema(String inputSchema) { this.inputSchema = inputSchema; }

    /** 获取排序值。 @return 排序值 */
    public Integer getSort() { return sort; }

    /** 设置排序值。 @param sort 排序值 */
    public void setSort(Integer sort) { this.sort = sort; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    /** 获取 Server 接入类型。 @return Server 接入类型 */
    public String getServerType() { return serverType; }

    /** 设置 Server 接入类型。 @param serverType Server 接入类型 */
    public void setServerType(String serverType) { this.serverType = serverType; }

    /** 获取 Server 传输方式。 @return Server 传输方式 */
    public String getServerTransport() { return serverTransport; }

    /** 设置 Server 传输方式。 @param serverTransport Server 传输方式 */
    public void setServerTransport(String serverTransport) { this.serverTransport = serverTransport; }

    /** 获取 Server 版本。 @return Server 版本 */
    public String getServerVersion() { return serverVersion; }

    /** 设置 Server 版本。 @param serverVersion Server 版本 */
    public void setServerVersion(String serverVersion) { this.serverVersion = serverVersion; }

    /** 获取 Server 端点。 @return Server 端点 */
    public String getServerUrl() { return serverUrl; }

    /** 设置 Server 端点。 @param serverUrl Server 端点 */
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }

    /** 获取 Server 健康状态。 @return Server 健康状态 */
    public String getServerStatus() { return serverStatus; }

    /** 设置 Server 健康状态。 @param serverStatus Server 健康状态 */
    public void setServerStatus(String serverStatus) { this.serverStatus = serverStatus; }

    /** 获取 Server 负责团队。 @return Server 负责团队 */
    public String getServerOwner() { return serverOwner; }

    /** 设置 Server 负责团队。 @param serverOwner Server 负责团队 */
    public void setServerOwner(String serverOwner) { this.serverOwner = serverOwner; }

    /** 获取 Server 说明。 @return Server 说明 */
    public String getServerDescription() { return serverDescription; }

    /** 设置 Server 说明。 @param serverDescription Server 说明 */
    public void setServerDescription(String serverDescription) { this.serverDescription = serverDescription; }

    /** 获取 Server P95 延迟。 @return Server P95 延迟（毫秒） */
    public Long getServerLatencyP95() { return serverLatencyP95; }

    /** 设置 Server P95 延迟。 @param serverLatencyP95 Server P95 延迟（毫秒） */
    public void setServerLatencyP95(Long serverLatencyP95) { this.serverLatencyP95 = serverLatencyP95; }

    /** 获取 Server 更新时间展示串。 @return Server 更新时间展示串 */
    public String getServerUpdatedAt() { return serverUpdatedAt; }

    /** 设置 Server 更新时间展示串。 @param serverUpdatedAt Server 更新时间展示串 */
    public void setServerUpdatedAt(String serverUpdatedAt) { this.serverUpdatedAt = serverUpdatedAt; }
}
