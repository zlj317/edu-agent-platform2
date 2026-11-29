package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 实训会话数据对象，对应表 {@code training_session}。
 *
 * <p>每次实训评分都会写入一条会话记录，维度分、优势、改进项与雷达数据以 JSON 持久化，
 * 历史记录与评分统计均由本表聚合。</p>
 */
@TableName("training_session")
public class TrainingSessionDO extends BaseDO {

    /** 会话 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 场景 ID。 */
    private String scenarioId;

    /** 场景标题（冗余）。 */
    private String scenarioTitle;

    /** 学员姓名（取当前登录用户）。 */
    private String studentName;

    /** 学员班级。 */
    private String className;

    /** 总分。 */
    private Integer score;

    /** 等级（优秀 / 良好 / 合格 / 待提升）。 */
    private String level;

    /** 是否通过：0 否、1 是。 */
    private Integer passFlag;

    /** 对话轮次数量。 */
    private Integer roundCount;

    /** 维度得分 JSON（label/score）。 */
    private String dimensionsJson;

    /** 优势项 JSON。 */
    private String strengthsJson;

    /** 改进项 JSON。 */
    private String improvementsJson;

    /** 综合建议。 */
    private String suggestion;

    /** 评测时间展示串。 */
    private String evaluatedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getScenarioId() { return scenarioId; }

    public void setScenarioId(String scenarioId) { this.scenarioId = scenarioId; }

    public String getScenarioTitle() { return scenarioTitle; }

    public void setScenarioTitle(String scenarioTitle) { this.scenarioTitle = scenarioTitle; }

    public String getStudentName() { return studentName; }

    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getClassName() { return className; }

    public void setClassName(String className) { this.className = className; }

    public Integer getScore() { return score; }

    public void setScore(Integer score) { this.score = score; }

    public String getLevel() { return level; }

    public void setLevel(String level) { this.level = level; }

    public Integer getPassFlag() { return passFlag; }

    public void setPassFlag(Integer passFlag) { this.passFlag = passFlag; }

    public Integer getRoundCount() { return roundCount; }

    public void setRoundCount(Integer roundCount) { this.roundCount = roundCount; }

    public String getDimensionsJson() { return dimensionsJson; }

    public void setDimensionsJson(String dimensionsJson) { this.dimensionsJson = dimensionsJson; }

    public String getStrengthsJson() { return strengthsJson; }

    public void setStrengthsJson(String strengthsJson) { this.strengthsJson = strengthsJson; }

    public String getImprovementsJson() { return improvementsJson; }

    public void setImprovementsJson(String improvementsJson) { this.improvementsJson = improvementsJson; }

    public String getSuggestion() { return suggestion; }

    public void setSuggestion(String suggestion) { this.suggestion = suggestion; }

    public String getEvaluatedAt() { return evaluatedAt; }

    public void setEvaluatedAt(String evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
