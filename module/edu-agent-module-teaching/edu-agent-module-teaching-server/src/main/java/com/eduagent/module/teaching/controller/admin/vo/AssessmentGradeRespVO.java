package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 批改响应 VO，字段与旧版 {@code /api/v1/assessment/grade} 一致。
 *
 * @param paperId      试卷 ID
 * @param score        百分制得分
 * @param earned       实际得分
 * @param total        卷面总分
 * @param correctCount 答对题数
 * @param accuracy     正确率
 * @param level        等级
 * @param timeSpent    用时
 * @param items        逐题明细
 * @param errorTypes   错因统计
 * @param knowledge    知识点正确率
 * @param suggestions  讲评建议
 * @param classAvg     班级平均分
 * @param beatRate     超过班级平均的比例
 * @param gradedAt     批改时间
 */
public record AssessmentGradeRespVO(String paperId, Integer score, Integer earned, Integer total,
                                    Integer correctCount, Double accuracy, String level, String timeSpent,
                                    List<Item> items, List<ErrorType> errorTypes, List<KnowledgeRate> knowledge,
                                    List<String> suggestions, Double classAvg, Integer beatRate,
                                    String gradedAt) {

    /**
     * 逐题批改明细。
     *
     * @param no            题号
     * @param type          题型
     * @param knowledge     知识点
     * @param stem          题干
     * @param correct       是否正确
     * @param score         分值
     * @param earned        得分
     * @param answer        正确答案
     * @param studentAnswer 学生答案
     * @param analysis      解析
     */
    public record Item(Integer no, String type, String knowledge, String stem, Boolean correct, Integer score,
                       Integer earned, String answer, String studentAnswer, String analysis) {
    }

    /**
     * 错因统计。
     *
     * @param name  错因
     * @param count 题数
     * @param ratio 占比
     */
    public record ErrorType(String name, Long count, Double ratio) {
    }

    /**
     * 知识点正确率。
     *
     * @param name  知识点
     * @param rate  正确率
     * @param total 题目数
     */
    public record KnowledgeRate(String name, Integer rate, Integer total) {
    }
}
