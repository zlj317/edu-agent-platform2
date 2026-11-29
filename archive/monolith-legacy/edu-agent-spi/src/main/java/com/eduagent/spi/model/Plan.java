package com.eduagent.spi.model;

import java.util.List;

/**
 * Planner 产出的结构化 Plan（可审计、可人工修订）。
 *
 * <p>使用场景：规划阶段的输出契约，执行层据此按步骤调用检索/工具；
 * 因结构显式，可直接展示给用户或落库用于审计。</p>
 *
 * @param complexity    问题复杂度等级（如 simple/medium/complex），用于选择推理策略
 * @param intent        归一化后的用户意图
 * @param needRetrieval 是否需要知识检索
 * @param needTools     是否需要调用工具
 * @param steps         计划步骤列表
 * @param rationale     规划理由，便于解释与审计
 * @param modelHint     建议使用的模型标识
 */
public record Plan(
        String complexity,
        String intent,
        boolean needRetrieval,
        boolean needTools,
        List<Step> steps,
        String rationale,
        String modelHint
) {
    /**
     * 计划中的单个步骤。
     *
     * @param id        步骤唯一标识
     * @param title     步骤标题
     * @param type      步骤类型（如 retrieval/tool/answer）
     * @param detail    步骤具体内容或工具入参描述
     * @param dependsOn 依赖的前置步骤 ID 列表，用于表达步骤间顺序
     */
    public record Step(String id, String title, String type, String detail, List<String> dependsOn) {
    }
}
