package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 试卷生成响应 VO，字段与旧版 {@code /api/v1/assessment/paper} 一致。
 *
 * @param paperId          试卷 ID
 * @param title            标题
 * @param count            题目数
 * @param totalScore       总分
 * @param duration         时长
 * @param difficulty       难度取向
 * @param coveredKnowledge 覆盖知识点
 * @param blueprint        题型蓝图
 * @param questions        学生视图题目（不含答案与解析）
 * @param generatedAt      生成时间
 * @param tips             组卷提示
 */
public record AssessmentPaperRespVO(String paperId, String title, Integer count, Integer totalScore,
                                    Integer duration, String difficulty, List<String> coveredKnowledge,
                                    List<Blueprint> blueprint, List<Question> questions,
                                    String generatedAt, List<String> tips) {

    /**
     * 题型蓝图。
     *
     * @param type  题型
     * @param count 题数
     * @param score 总分
     */
    public record Blueprint(String type, Integer count, Integer score) {
    }

    /**
     * 学生视图题目。
     *
     * @param no         题号
     * @param type       题型
     * @param knowledge  知识点
     * @param difficulty 难度
     * @param score      分值
     * @param stem       题干
     * @param options    选项
     */
    public record Question(Integer no, String type, String knowledge, String difficulty, Integer score,
                           String stem, List<String> options) {
    }
}
