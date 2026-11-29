package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 批改结果数据对象，对应表 {@code assessment_result}。
 *
 * <p>逐题批改明细、错因统计、知识点正确率与讲评建议均以 JSON 持久化，
 * 组卷工作台的“自动批改”“待讲评”等指标由本表实时聚合。</p>
 */
@TableName("assessment_result")
public class AssessmentResultDO extends BaseDO {

    /** 批改记录 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 试卷 ID。 */
    private String paperId;

    /** 百分制得分。 */
    private Integer score;

    /** 实际得分。 */
    private Integer earned;

    /** 卷面总分。 */
    private Integer total;

    /** 答对题数。 */
    private Integer correctCount;

    /** 正确率（百分比）。 */
    private Double accuracy;

    /** 等级。 */
    private String level;

    /** 用时展示串。 */
    private String timeSpent;

    /** 逐题明细 JSON。 */
    private String itemsJson;

    /** 错因统计 JSON。 */
    private String errorTypesJson;

    /** 知识点正确率 JSON。 */
    private String knowledgeJson;

    /** 讲评建议 JSON。 */
    private String suggestionsJson;

    /** 班级平均分。 */
    private Double classAvg;

    /** 超过班级平均的比例（百分比）。 */
    private Integer beatRate;

    /** 批改时间展示串。 */
    private String gradedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getPaperId() { return paperId; }

    public void setPaperId(String paperId) { this.paperId = paperId; }

    public Integer getScore() { return score; }

    public void setScore(Integer score) { this.score = score; }

    public Integer getEarned() { return earned; }

    public void setEarned(Integer earned) { this.earned = earned; }

    public Integer getTotal() { return total; }

    public void setTotal(Integer total) { this.total = total; }

    public Integer getCorrectCount() { return correctCount; }

    public void setCorrectCount(Integer correctCount) { this.correctCount = correctCount; }

    public Double getAccuracy() { return accuracy; }

    public void setAccuracy(Double accuracy) { this.accuracy = accuracy; }

    public String getLevel() { return level; }

    public void setLevel(String level) { this.level = level; }

    public String getTimeSpent() { return timeSpent; }

    public void setTimeSpent(String timeSpent) { this.timeSpent = timeSpent; }

    public String getItemsJson() { return itemsJson; }

    public void setItemsJson(String itemsJson) { this.itemsJson = itemsJson; }

    public String getErrorTypesJson() { return errorTypesJson; }

    public void setErrorTypesJson(String errorTypesJson) { this.errorTypesJson = errorTypesJson; }

    public String getKnowledgeJson() { return knowledgeJson; }

    public void setKnowledgeJson(String knowledgeJson) { this.knowledgeJson = knowledgeJson; }

    public String getSuggestionsJson() { return suggestionsJson; }

    public void setSuggestionsJson(String suggestionsJson) { this.suggestionsJson = suggestionsJson; }

    public Double getClassAvg() { return classAvg; }

    public void setClassAvg(Double classAvg) { this.classAvg = classAvg; }

    public Integer getBeatRate() { return beatRate; }

    public void setBeatRate(Integer beatRate) { this.beatRate = beatRate; }

    public String getGradedAt() { return gradedAt; }

    public void setGradedAt(String gradedAt) { this.gradedAt = gradedAt; }
}
