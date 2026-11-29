package com.eduagent.module.teaching.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 学习路径总览响应 VO，字段与旧版 {@code /api/v1/path/overview} 一致。
 *
 * @param kpis    KPI
 * @param targets 目标岗位
 * @param learners 学员列表
 * @param tracks  岗位轨道
 */
public record LearningPathOverviewRespVO(List<Kpi> kpis, List<String> targets, List<Learner> learners,
                                         List<Track> tracks) {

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
     * 学员路径进度。
     *
     * @param name     姓名
     * @param className 班级
     * @param target   目标岗位
     * @param progress 完成度
     * @param stage    当前阶段
     * @param risk     风险等级
     * @param updated  更新时间
     */
    public record Learner(String name, @JsonProperty("class") String className, String target, Integer progress,
                          String stage, String risk, String updated) {
    }

    /**
     * 岗位轨道。
     *
     * @param name     岗位
     * @param learners 在学人数
     * @param progress 平均进度
     * @param weeks    建议周期
     * @param core     核心能力
     */
    public record Track(String name, Integer learners, Integer progress, Integer weeks, String core) {
    }
}
