package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 个性化学习路径数据对象，对应表 {@code learning_path}。
 *
 * <p>阶段明细落 {@code learning_path_stage}，路径总览的学员进度、岗位轨道指标均由这两张表聚合。</p>
 */
@TableName("learning_path")
public class LearningPathDO extends BaseDO {

    /** 路径 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 学员姓名。 */
    private String learner;

    /** 学员班级。 */
    private String className;

    /** 目标岗位。 */
    private String target;

    /** 规划周期（周）。 */
    private Integer weeks;

    /** 路径完成度（百分比）。 */
    private Integer progress;

    /** 目标岗位核心能力。 */
    private String coreAbility;

    /** 能力雷达 JSON（indicators/values）。 */
    private String radarJson;

    /** 风险提示 JSON。 */
    private String risksJson;

    /** AI 提示 JSON。 */
    private String aiNotesJson;

    /** 生成时间展示串。 */
    private String generatedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getLearner() { return learner; }

    public void setLearner(String learner) { this.learner = learner; }

    public String getClassName() { return className; }

    public void setClassName(String className) { this.className = className; }

    public String getTarget() { return target; }

    public void setTarget(String target) { this.target = target; }

    public Integer getWeeks() { return weeks; }

    public void setWeeks(Integer weeks) { this.weeks = weeks; }

    public Integer getProgress() { return progress; }

    public void setProgress(Integer progress) { this.progress = progress; }

    public String getCoreAbility() { return coreAbility; }

    public void setCoreAbility(String coreAbility) { this.coreAbility = coreAbility; }

    public String getRadarJson() { return radarJson; }

    public void setRadarJson(String radarJson) { this.radarJson = radarJson; }

    public String getRisksJson() { return risksJson; }

    public void setRisksJson(String risksJson) { this.risksJson = risksJson; }

    public String getAiNotesJson() { return aiNotesJson; }

    public void setAiNotesJson(String aiNotesJson) { this.aiNotesJson = aiNotesJson; }

    public String getGeneratedAt() { return generatedAt; }

    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
}
