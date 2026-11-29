package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 组卷工作台响应 VO，字段与旧版 {@code /api/v1/assessment/workspace} 一致。
 *
 * @param kpis           KPI
 * @param knowledgePoints 知识点分布
 * @param difficulties   难度配比
 * @param recent         最近试卷
 * @param stats          统计
 */
public record AssessmentWorkspaceRespVO(List<Kpi> kpis, List<KnowledgePoint> knowledgePoints,
                                        List<Difficulty> difficulties, List<Recent> recent, Stats stats) {

    /**
     * KPI 卡片。
     *
     * @param label 指标名
     * @param value 值
     * @param unit  单位
     * @param delta 环比说明
     * @param tone  颜色语义
     */
    public record Kpi(String label, String value, String unit, String delta, String tone) {
    }

    /**
     * 知识点分布。
     *
     * @param name      知识点
     * @param questions 题库题目数
     * @param mastery   平均掌握度
     */
    public record KnowledgePoint(String name, Integer questions, Integer mastery) {
    }

    /**
     * 难度配比。
     *
     * @param name  难度
     * @param ratio 占比
     * @param color 颜色语义
     */
    public record Difficulty(String name, Integer ratio, String color) {
    }

    /**
     * 最近试卷。
     *
     * @param name   试卷名
     * @param count  题目数
     * @param avg    平均分
     * @param time   时间
     * @param status 状态
     */
    public record Recent(String name, Integer count, Double avg, String time, String status) {
    }

    /**
     * 统计。
     *
     * @param bank     题库题目数
     * @param papers   试卷数
     * @param graded   已批改数
     * @param accuracy 批改准确率
     */
    public record Stats(Integer bank, Integer papers, Integer graded, Double accuracy) {
    }
}
