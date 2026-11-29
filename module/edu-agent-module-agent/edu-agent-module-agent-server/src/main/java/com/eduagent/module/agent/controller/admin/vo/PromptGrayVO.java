package com.eduagent.module.agent.controller.admin.vo;

/**
 * Prompt 灰度配置 VO，字段与旧版 gray 对象完全一致。
 *
 * @param grayVersion   灰度版本号，可为 null
 * @param grayPercent   灰度比例
 * @param target        分流策略
 * @param winner        对照主版本
 * @param autoRollback  是否自动回滚
 * @param evalScore     灰度版本评测得分
 */
public record PromptGrayVO(String grayVersion, Integer grayPercent, String target, String winner,
                           Boolean autoRollback, Double evalScore) {
}
