package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 实训场景响应 VO，字段与旧版 {@code /api/v1/training/scenarios} 一致。
 *
 * @param scenarios 场景列表
 * @param history   最近实训记录
 * @param stats     评分统计
 */
public record TrainingScenariosRespVO(List<Scenario> scenarios, List<History> history, Stats stats) {

    /**
     * 实训场景。
     *
     * @param id         场景 ID
     * @param title      标题
     * @param role       学员角色
     * @param scene      地点
     * @param background 背景
     * @param difficulty 难度
     * @param minutes    时长
     * @param skills     考察技能
     * @param opening    开场白
     * @param steps      分步对话
     * @param rubric     评分量表
     */
    public record Scenario(String id, String title, String role, String scene, String background,
                           String difficulty, Integer minutes, List<String> skills, String opening,
                           List<Step> steps, Rubric rubric) {
    }

    /**
     * 分步对话。
     *
     * @param title  步骤标题
     * @param reply  对方回复
     * @param prompt 提问
     */
    public record Step(String title, String reply, String prompt) {
    }

    /**
     * 评分量表。
     *
     * @param dimensions 维度
     */
    public record Rubric(List<RubricDimension> dimensions) {
    }

    /**
     * 量表维度。
     *
     * @param label  维度名
     * @param weight 权重
     */
    public record RubricDimension(String label, Integer weight) {
    }

    /**
     * 实训历史。
     *
     * @param date     日期
     * @param scenario 场景
     * @param score    得分
     * @param pass     是否通过
     */
    public record History(String date, String scenario, Integer score, Boolean pass) {
    }

    /**
     * 评分统计。
     *
     * @param total        总人次
     * @param passRate     通过率
     * @param avgScore     平均分
     * @param bestScenario 最优场景
     */
    public record Stats(Integer total, String passRate, Double avgScore, String bestScenario) {
    }
}
