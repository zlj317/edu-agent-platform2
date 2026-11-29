package com.eduagent.module.chat.service.bo;

import java.util.List;

/**
 * 执行计划 BO：由运行时规划阶段产出，决定是否检索、是否调用工具。
 *
 * @param complexity    复杂度等级
 * @param intent        识别出的意图
 * @param needRetrieval 是否需要检索
 * @param needTools     是否需要调用工具
 * @param steps         计划步骤
 * @param rationale     规划理由
 * @param modelHint     推荐模型
 */
public record PlanBO(String complexity, String intent, boolean needRetrieval, boolean needTools,
                     List<PlanStep> steps, String rationale, String modelHint) {

    /**
     * 计划步骤。
     *
     * @param id        步骤 ID
     * @param title     标题
     * @param type      类型
     * @param detail    说明
     * @param dependsOn 依赖步骤
     */
    public record PlanStep(String id, String title, String type, String detail, List<String> dependsOn) {
    }
}
