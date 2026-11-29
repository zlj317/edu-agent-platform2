package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 实训评测响应 VO，字段与旧版 {@code /api/v1/training/evaluate} 一致。
 *
 * @param score        总分
 * @param level        等级
 * @param dimensions   维度得分
 * @param strengths    优势项
 * @param improvements 改进项
 * @param suggestion   综合建议
 * @param radar        雷达数据
 */
public record TrainingEvaluateRespVO(Integer score, String level, List<Dimension> dimensions,
                                    List<String> strengths, List<String> improvements, String suggestion,
                                    Radar radar) {

    /**
     * 维度得分。
     *
     * @param label 维度名
     * @param score 得分
     */
    public record Dimension(String label, Integer score) {
    }

    /**
     * 雷达数据。
     *
     * @param indicators 指标
     * @param values     数值
     */
    public record Radar(List<String> indicators, List<Integer> values) {
    }
}
