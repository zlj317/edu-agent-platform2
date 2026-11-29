package com.eduagent.module.teaching.controller.admin.vo;

/**
 * 教案生成请求 VO。
 *
 * @param course    课程 ID
 * @param topic     教学主题
 * @param template  模板 ID
 * @param className 授课班级
 * @param minutes   课时
 * @param focus     教学重点
 */
public record LessonGenerateReqVO(String course, String topic, String template, String className,
                                  Integer minutes, String focus) {
}
