package com.eduagent.module.teaching.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 个性化学习路径响应 VO，字段与旧版 {@code /api/v1/path/plan} 一致。
 *
 * @param learner     学员
 * @param className   班级
 * @param target      目标岗位
 * @param weeks       规划周期
 * @param progress    当前完成度
 * @param stages      阶段
 * @param milestones  里程碑
 * @param radar       能力雷达
 * @param risks       风险提示
 * @param aiNotes     AI 提示
 * @param generatedAt 生成时间
 */
public record LearningPathPlanRespVO(String learner, @JsonProperty("class") String className, String target,
                                     Integer weeks, Integer progress, List<Stage> stages,
                                     List<Milestone> milestones, Radar radar, List<Risk> risks,
                                     List<String> aiNotes, String generatedAt) {

    /**
     * 阶段。
     *
     * @param index      序号
     * @param name       阶段名
     * @param weeks      周数
     * @param startWeek  起始周
     * @param progress   完成度
     * @param goal       阶段目标
     * @param resources  学习资源
     * @param checkpoint 检查点
     */
    public record Stage(Integer index, String name, Integer weeks, Integer startWeek, Integer progress,
                        String goal, List<String> resources, String checkpoint) {
    }

    /**
     * 里程碑。
     *
     * @param name 名称
     * @param week 周次
     * @param goal 目标
     */
    public record Milestone(String name, String week, String goal) {
    }

    /**
     * 能力雷达。
     *
     * @param indicators 指标
     * @param values     数值
     */
    public record Radar(List<String> indicators, List<Integer> values) {
    }

    /**
     * 风险提示。
     *
     * @param title  标题
     * @param level  等级
     * @param detail 说明
     */
    public record Risk(String title, String level, String detail) {
    }
}
