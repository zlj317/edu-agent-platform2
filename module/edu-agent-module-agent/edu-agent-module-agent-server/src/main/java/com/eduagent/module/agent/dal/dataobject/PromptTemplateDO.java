package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * Prompt 模板数据对象，对应表 {@code prompt_template}。
 *
 * <p>灰度配置平铺为 gray* 列，避免额外关联表；版本链存放在 {@link PromptVersionDO}。</p>
 */
@TableName("prompt_template")
public class PromptTemplateDO extends BaseDO {

    /** Prompt ID，主键（如 P-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 模板名称。 */
    private String name;

    /** 业务场景。 */
    private String scene;

    /** 负责人。 */
    private String owner;

    /** 绑定 Agent 名称。 */
    private String agentName;

    /** 用途说明。 */
    private String description;

    /** 模板状态：已发布 / 灰度中。 */
    private String status;

    /** 当前主版本。 */
    private String currentVersion;

    /** 近 30 天调用量。 */
    private Integer usage30d;

    /** 引用覆盖率（百分比）。 */
    private Double citationCoverage;

    /** 点踩率（百分比）。 */
    private Double dislikeRate;

    /** 平均 Token 消耗。 */
    private Integer avgTokens;

    /** 最新评测得分。 */
    private Double evalScore;

    /** 灰度版本号。 */
    private String grayVersion;

    /** 灰度比例（0-100）。 */
    private Integer grayPercent;

    /** 灰度分流策略。 */
    private String grayTarget;

    /** 对照主版本。 */
    private String grayWinner;

    /** 是否自动回滚。 */
    private Boolean grayAutoRollback;

    /** 灰度版本评测得分。 */
    private Double grayEvalScore;

    /** 更新时间（展示用字符串）。 */
    private String updatedAt;

    /** Nacos 配置键。 */
    private String nacosKey;

    /** 热更新轮询间隔（秒）。 */
    private Integer hotReloadSeconds;

    /** 获取 Prompt ID。 @return Prompt ID */
    public String getId() { return id; }

    /** 设置 Prompt ID。 @param id Prompt ID */
    public void setId(String id) { this.id = id; }

    /** 获取模板名称。 @return 模板名称 */
    public String getName() { return name; }

    /** 设置模板名称。 @param name 模板名称 */
    public void setName(String name) { this.name = name; }

    /** 获取业务场景。 @return 业务场景 */
    public String getScene() { return scene; }

    /** 设置业务场景。 @param scene 业务场景 */
    public void setScene(String scene) { this.scene = scene; }

    /** 获取负责人。 @return 负责人 */
    public String getOwner() { return owner; }

    /** 设置负责人。 @param owner 负责人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取绑定 Agent 名称。 @return 绑定 Agent 名称 */
    public String getAgentName() { return agentName; }

    /** 设置绑定 Agent 名称。 @param agentName 绑定 Agent 名称 */
    public void setAgentName(String agentName) { this.agentName = agentName; }

    /** 获取用途说明。 @return 用途说明 */
    public String getDescription() { return description; }

    /** 设置用途说明。 @param description 用途说明 */
    public void setDescription(String description) { this.description = description; }

    /** 获取模板状态。 @return 模板状态 */
    public String getStatus() { return status; }

    /** 设置模板状态。 @param status 模板状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取当前主版本。 @return 当前主版本 */
    public String getCurrentVersion() { return currentVersion; }

    /** 设置当前主版本。 @param currentVersion 当前主版本 */
    public void setCurrentVersion(String currentVersion) { this.currentVersion = currentVersion; }

    /** 获取近 30 天调用量。 @return 近 30 天调用量 */
    public Integer getUsage30d() { return usage30d; }

    /** 设置近 30 天调用量。 @param usage30d 近 30 天调用量 */
    public void setUsage30d(Integer usage30d) { this.usage30d = usage30d; }

    /** 获取引用覆盖率。 @return 引用覆盖率 */
    public Double getCitationCoverage() { return citationCoverage; }

    /** 设置引用覆盖率。 @param citationCoverage 引用覆盖率 */
    public void setCitationCoverage(Double citationCoverage) { this.citationCoverage = citationCoverage; }

    /** 获取点踩率。 @return 点踩率 */
    public Double getDislikeRate() { return dislikeRate; }

    /** 设置点踩率。 @param dislikeRate 点踩率 */
    public void setDislikeRate(Double dislikeRate) { this.dislikeRate = dislikeRate; }

    /** 获取平均 Token。 @return 平均 Token */
    public Integer getAvgTokens() { return avgTokens; }

    /** 设置平均 Token。 @param avgTokens 平均 Token */
    public void setAvgTokens(Integer avgTokens) { this.avgTokens = avgTokens; }

    /** 获取评测得分。 @return 评测得分 */
    public Double getEvalScore() { return evalScore; }

    /** 设置评测得分。 @param evalScore 评测得分 */
    public void setEvalScore(Double evalScore) { this.evalScore = evalScore; }

    /** 获取灰度版本号。 @return 灰度版本号 */
    public String getGrayVersion() { return grayVersion; }

    /** 设置灰度版本号。 @param grayVersion 灰度版本号 */
    public void setGrayVersion(String grayVersion) { this.grayVersion = grayVersion; }

    /** 获取灰度比例。 @return 灰度比例 */
    public Integer getGrayPercent() { return grayPercent; }

    /** 设置灰度比例。 @param grayPercent 灰度比例 */
    public void setGrayPercent(Integer grayPercent) { this.grayPercent = grayPercent; }

    /** 获取灰度分流策略。 @return 灰度分流策略 */
    public String getGrayTarget() { return grayTarget; }

    /** 设置灰度分流策略。 @param grayTarget 灰度分流策略 */
    public void setGrayTarget(String grayTarget) { this.grayTarget = grayTarget; }

    /** 获取对照主版本。 @return 对照主版本 */
    public String getGrayWinner() { return grayWinner; }

    /** 设置对照主版本。 @param grayWinner 对照主版本 */
    public void setGrayWinner(String grayWinner) { this.grayWinner = grayWinner; }

    /** 获取是否自动回滚。 @return 是否自动回滚 */
    public Boolean getGrayAutoRollback() { return grayAutoRollback; }

    /** 设置是否自动回滚。 @param grayAutoRollback 是否自动回滚 */
    public void setGrayAutoRollback(Boolean grayAutoRollback) { this.grayAutoRollback = grayAutoRollback; }

    /** 获取灰度评测得分。 @return 灰度评测得分 */
    public Double getGrayEvalScore() { return grayEvalScore; }

    /** 设置灰度评测得分。 @param grayEvalScore 灰度评测得分 */
    public void setGrayEvalScore(Double grayEvalScore) { this.grayEvalScore = grayEvalScore; }

    /** 获取更新时间展示串。 @return 更新时间展示串 */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间展示串。 @param updatedAt 更新时间展示串 */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    /** 获取 Nacos 配置键。 @return Nacos 配置键 */
    public String getNacosKey() { return nacosKey; }

    /** 设置 Nacos 配置键。 @param nacosKey Nacos 配置键 */
    public void setNacosKey(String nacosKey) { this.nacosKey = nacosKey; }

    /** 获取热更新间隔。 @return 热更新间隔（秒） */
    public Integer getHotReloadSeconds() { return hotReloadSeconds; }

    /** 设置热更新间隔。 @param hotReloadSeconds 热更新间隔（秒） */
    public void setHotReloadSeconds(Integer hotReloadSeconds) { this.hotReloadSeconds = hotReloadSeconds; }
}
