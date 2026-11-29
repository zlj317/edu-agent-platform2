package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * Agent 配置数据对象，对应表 {@code agent_info}。
 *
 * <p>知识库与工具以英文逗号分隔的字符串落库，读取时由转换器拆分为列表，
 * 字段与旧版 Agent 展示 JSON 保持一致。</p>
 */
@TableName("agent_info")
public class AgentDO extends BaseDO {

    /** Agent ID，主键（如 AG-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** Agent 名称。 */
    private String name;

    /** Agent 编码。 */
    private String code;

    /** 业务场景。 */
    private String scene;

    /** 场景说明。 */
    private String description;

    /** 绑定模型 ID。 */
    private String modelId;

    /** 绑定 Prompt ID。 */
    private String promptId;

    /** 知识库 ID 列表，英文逗号分隔。 */
    private String kbIds;

    /** 知识库名称列表，英文逗号分隔。 */
    private String kbNames;

    /** 工具名列表，英文逗号分隔。 */
    private String toolIds;

    /** 状态：草稿 / 灰度中 / 已发布。 */
    private String status;

    /** 当前版本号，形如 v12。 */
    private String version;

    /** 负责人。 */
    private String owner;

    /** 采样温度。 */
    private Double temperature;

    /** 最大步骤数。 */
    private Integer maxSteps;

    /** 今日会话量。 */
    private Integer todaySessions;

    /** 满意度（百分比）。 */
    private Double satisfaction;

    /** 引用覆盖率（百分比）。 */
    private Double citationCoverage;

    /** 平均延迟（毫秒）。 */
    private Integer avgLatencyMs;

    /** 标签列表，英文逗号分隔。 */
    private String tags;

    /** 更新时间（展示用字符串）。 */
    private String updatedAt;

    /** 获取 Agent ID。 @return Agent ID */
    public String getId() { return id; }

    /** 设置 Agent ID。 @param id Agent ID */
    public void setId(String id) { this.id = id; }

    /** 获取 Agent 名称。 @return Agent 名称 */
    public String getName() { return name; }

    /** 设置 Agent 名称。 @param name Agent 名称 */
    public void setName(String name) { this.name = name; }

    /** 获取 Agent 编码。 @return Agent 编码 */
    public String getCode() { return code; }

    /** 设置 Agent 编码。 @param code Agent 编码 */
    public void setCode(String code) { this.code = code; }

    /** 获取业务场景。 @return 业务场景 */
    public String getScene() { return scene; }

    /** 设置业务场景。 @param scene 业务场景 */
    public void setScene(String scene) { this.scene = scene; }

    /** 获取场景说明。 @return 场景说明 */
    public String getDescription() { return description; }

    /** 设置场景说明。 @param description 场景说明 */
    public void setDescription(String description) { this.description = description; }

    /** 获取绑定模型 ID。 @return 模型 ID */
    public String getModelId() { return modelId; }

    /** 设置绑定模型 ID。 @param modelId 模型 ID */
    public void setModelId(String modelId) { this.modelId = modelId; }

    /** 获取绑定 Prompt ID。 @return Prompt ID */
    public String getPromptId() { return promptId; }

    /** 设置绑定 Prompt ID。 @param promptId Prompt ID */
    public void setPromptId(String promptId) { this.promptId = promptId; }

    /** 获取知识库 ID 串。 @return 知识库 ID 串 */
    public String getKbIds() { return kbIds; }

    /** 设置知识库 ID 串。 @param kbIds 知识库 ID 串 */
    public void setKbIds(String kbIds) { this.kbIds = kbIds; }

    /** 获取知识库名称串。 @return 知识库名称串 */
    public String getKbNames() { return kbNames; }

    /** 设置知识库名称串。 @param kbNames 知识库名称串 */
    public void setKbNames(String kbNames) { this.kbNames = kbNames; }

    /** 获取工具名串。 @return 工具名串 */
    public String getToolIds() { return toolIds; }

    /** 设置工具名串。 @param toolIds 工具名串 */
    public void setToolIds(String toolIds) { this.toolIds = toolIds; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取版本号。 @return 版本号 */
    public String getVersion() { return version; }

    /** 设置版本号。 @param version 版本号 */
    public void setVersion(String version) { this.version = version; }

    /** 获取负责人。 @return 负责人 */
    public String getOwner() { return owner; }

    /** 设置负责人。 @param owner 负责人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取采样温度。 @return 采样温度 */
    public Double getTemperature() { return temperature; }

    /** 设置采样温度。 @param temperature 采样温度 */
    public void setTemperature(Double temperature) { this.temperature = temperature; }

    /** 获取最大步骤数。 @return 最大步骤数 */
    public Integer getMaxSteps() { return maxSteps; }

    /** 设置最大步骤数。 @param maxSteps 最大步骤数 */
    public void setMaxSteps(Integer maxSteps) { this.maxSteps = maxSteps; }

    /** 获取今日会话量。 @return 今日会话量 */
    public Integer getTodaySessions() { return todaySessions; }

    /** 设置今日会话量。 @param todaySessions 今日会话量 */
    public void setTodaySessions(Integer todaySessions) { this.todaySessions = todaySessions; }

    /** 获取满意度。 @return 满意度 */
    public Double getSatisfaction() { return satisfaction; }

    /** 设置满意度。 @param satisfaction 满意度 */
    public void setSatisfaction(Double satisfaction) { this.satisfaction = satisfaction; }

    /** 获取引用覆盖率。 @return 引用覆盖率 */
    public Double getCitationCoverage() { return citationCoverage; }

    /** 设置引用覆盖率。 @param citationCoverage 引用覆盖率 */
    public void setCitationCoverage(Double citationCoverage) { this.citationCoverage = citationCoverage; }

    /** 获取平均延迟。 @return 平均延迟（毫秒） */
    public Integer getAvgLatencyMs() { return avgLatencyMs; }

    /** 设置平均延迟。 @param avgLatencyMs 平均延迟（毫秒） */
    public void setAvgLatencyMs(Integer avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }

    /** 获取标签串。 @return 标签串 */
    public String getTags() { return tags; }

    /** 设置标签串。 @param tags 标签串 */
    public void setTags(String tags) { this.tags = tags; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
