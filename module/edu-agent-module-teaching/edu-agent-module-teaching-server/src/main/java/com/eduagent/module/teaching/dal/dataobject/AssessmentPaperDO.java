package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 试卷数据对象，对应表 {@code assessment_paper}。
 *
 * <p>题目数量与题型蓝图在组卷时落库，批改状态由 {@code assessment_result} 是否存在实时判定。</p>
 */
@TableName("assessment_paper")
public class AssessmentPaperDO extends BaseDO {

    /** 试卷 ID，主键（如 PAPER-2301）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 试卷标题。 */
    private String title;

    /** 题目数量。 */
    private Integer questionCount;

    /** 总分。 */
    private Integer totalScore;

    /** 建议时长（分钟）。 */
    private Integer duration;

    /** 难度取向。 */
    private String difficulty;

    /** 覆盖知识点，英文逗号分隔。 */
    private String coveredKnowledge;

    /** 题型蓝图 JSON（type/count/score）。 */
    private String blueprintJson;

    /** 组卷提示 JSON。 */
    private String tipsJson;

    /** 生成时间展示串。 */
    private String generatedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }

    public void setTitle(String title) { this.title = title; }

    public Integer getQuestionCount() { return questionCount; }

    public void setQuestionCount(Integer questionCount) { this.questionCount = questionCount; }

    public Integer getTotalScore() { return totalScore; }

    public void setTotalScore(Integer totalScore) { this.totalScore = totalScore; }

    public Integer getDuration() { return duration; }

    public void setDuration(Integer duration) { this.duration = duration; }

    public String getDifficulty() { return difficulty; }

    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public String getCoveredKnowledge() { return coveredKnowledge; }

    public void setCoveredKnowledge(String coveredKnowledge) { this.coveredKnowledge = coveredKnowledge; }

    public String getBlueprintJson() { return blueprintJson; }

    public void setBlueprintJson(String blueprintJson) { this.blueprintJson = blueprintJson; }

    public String getTipsJson() { return tipsJson; }

    public void setTipsJson(String tipsJson) { this.tipsJson = tipsJson; }

    public String getGeneratedAt() { return generatedAt; }

    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
}
