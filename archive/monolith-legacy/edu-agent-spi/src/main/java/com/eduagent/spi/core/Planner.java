package com.eduagent.spi.core;

import com.eduagent.spi.model.Plan;

import java.util.List;

/**
 * Planner：只产出结构化 Plan，不执行工具（FR-04）。
 *
 * <p>约束：规划阶段不产生副作用，Plan 需可审计、可人工修订；
 * 工具的实际调用由执行层依据 Plan 完成。</p>
 */
public interface Planner {

    /**
     * 生成结构化计划。
     *
     * @param question       用户问题
     * @param availableTools 当前可用工具名列表（已做权限过滤）
     * @param memorySummary  记忆摘要，为规划提供上下文
     * @return 结构化计划
     */
    Plan plan(String question, List<String> availableTools, String memorySummary);
}
