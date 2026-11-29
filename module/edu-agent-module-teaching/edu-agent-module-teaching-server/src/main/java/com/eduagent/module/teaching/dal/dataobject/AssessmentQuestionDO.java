package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 试题数据对象，对应表 {@code assessment_question}。
 *
 * <p>{@code paperId} 为空表示题库题目；组卷时复制题库题目并绑定试卷 ID，
 * 这样试卷内容固定、题库统计仍可独立聚合。</p>
 */
@TableName("assessment_question")
public class AssessmentQuestionDO extends BaseDO {

    /** 题目 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属试卷 ID；为空表示题库题目。 */
    private String paperId;

    /** 试卷内题号，从 1 开始；题库题目为空。 */
    private Integer questionNo;

    /** 题型：单选 / 多选 / 判断 / 简答。 */
    private String questionType;

    /** 知识点。 */
    private String knowledge;

    /** 难度：基础 / 进阶 / 挑战。 */
    private String difficulty;

    /** 分值。 */
    private Integer score;

    /** 题干。 */
    private String stem;

    /** 选项 JSON 数组；简答题为空数组。 */
    private String optionsJson;

    /** 标准答案。 */
    private String answer;

    /** 解析。 */
    private String analysis;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getPaperId() { return paperId; }

    public void setPaperId(String paperId) { this.paperId = paperId; }

    public Integer getQuestionNo() { return questionNo; }

    public void setQuestionNo(Integer questionNo) { this.questionNo = questionNo; }

    public String getQuestionType() { return questionType; }

    public void setQuestionType(String questionType) { this.questionType = questionType; }

    public String getKnowledge() { return knowledge; }

    public void setKnowledge(String knowledge) { this.knowledge = knowledge; }

    public String getDifficulty() { return difficulty; }

    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public Integer getScore() { return score; }

    public void setScore(Integer score) { this.score = score; }

    public String getStem() { return stem; }

    public void setStem(String stem) { this.stem = stem; }

    public String getOptionsJson() { return optionsJson; }

    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }

    public String getAnswer() { return answer; }

    public void setAnswer(String answer) { this.answer = answer; }

    public String getAnalysis() { return analysis; }

    public void setAnalysis(String analysis) { this.analysis = analysis; }
}
