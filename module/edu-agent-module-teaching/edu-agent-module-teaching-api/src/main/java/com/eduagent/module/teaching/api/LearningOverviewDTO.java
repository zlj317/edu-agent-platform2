package com.eduagent.module.teaching.api;

/**
 * 学情概览 DTO。
 *
 * @param className 班级名称
 * @param students  学生数
 * @param atRisk    风险学生数
 * @param mastery   平均掌握度
 * @param updatedAt 更新时间
 */
public record LearningOverviewDTO(String className, int students, int atRisk, double mastery, String updatedAt) {
}
