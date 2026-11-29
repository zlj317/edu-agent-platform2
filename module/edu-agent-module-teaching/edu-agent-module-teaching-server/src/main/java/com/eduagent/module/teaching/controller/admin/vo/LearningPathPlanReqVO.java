package com.eduagent.module.teaching.controller.admin.vo;

/**
 * 学习路径生成请求 VO。
 *
 * @param learner   学员姓名
 * @param target    目标岗位
 * @param className 班级
 * @param weeks     规划周期（周）
 */
public record LearningPathPlanReqVO(String learner, String target, String className, Integer weeks) {
}
