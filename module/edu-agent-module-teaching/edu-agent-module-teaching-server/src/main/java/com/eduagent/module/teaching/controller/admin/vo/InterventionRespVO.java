package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 教学干预方案响应 VO，字段与旧版 {@code /api/v1/learning/intervention} 一致。
 *
 * @param title       方案标题
 * @param summary     方案摘要
 * @param steps       执行步骤
 * @param expected    预期效果
 * @param generatedAt 生成时间
 */
public record InterventionRespVO(String title, String summary, List<Step> steps, Expected expected,
                                 String generatedAt) {

    /**
     * 执行步骤。
     *
     * @param step   序号
     * @param title  标题
     * @param detail 具体做法
     * @param owner  责任方
     * @param eta    预计完成时间
     */
    public record Step(Integer step, String title, String detail, String owner, String eta) {
    }

    /**
     * 预期效果。
     *
     * @param mastery 掌握度提升
     * @param risk    预警人数变化
     * @param hours   投入课时
     */
    public record Expected(String mastery, String risk, String hours) {
    }
}
