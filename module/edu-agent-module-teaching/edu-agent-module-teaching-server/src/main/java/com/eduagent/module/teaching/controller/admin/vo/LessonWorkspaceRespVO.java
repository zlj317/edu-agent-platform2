package com.eduagent.module.teaching.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 备课工作台响应 VO，字段与旧版 {@code /api/v1/lesson/workspace} 一致。
 *
 * @param courses   可选课程
 * @param templates 教学模板
 * @param stats     备课统计
 * @param recent    最近备课记录
 */
public record LessonWorkspaceRespVO(List<Course> courses, List<Template> templates, Stats stats,
                                    List<Recent> recent) {

    /**
     * 课程。
     *
     * @param id       课程 ID
     * @param name     课程名
     * @param classes  授课班级
     * @param chapters 章节数
     * @param focus    教学重点
     */
    public record Course(String id, String name, String classes, Integer chapters, String focus) {
    }

    /**
     * 教学模板。
     *
     * @param id      模板 ID
     * @param name    模板名
     * @param desc    适用说明
     * @param tag     标签
     * @param minutes 建议课时
     * @param tone    颜色语义
     */
    public record Template(String id, String name, String desc, String tag, Integer minutes, String tone) {
    }

    /**
     * 备课统计。
     *
     * @param plans        累计教案数
     * @param weekPlans    本周教案数
     * @param avgMinutes   平均课时
     * @param adoptionRate 采用率
     * @param resources    资源总数
     */
    public record Stats(Integer plans, Integer weekPlans, Integer avgMinutes, Double adoptionRate,
                        Integer resources) {
    }

    /**
     * 最近备课记录。
     *
     * @param title     教案标题
     * @param template  模板
     * @param className 班级
     * @param time      时间
     * @param status    状态
     */
    public record Recent(String title, String template, @JsonProperty("class") String className,
                         String time, String status) {
    }
}
