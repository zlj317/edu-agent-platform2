package com.eduagent.module.agent.enums;

/**
 * 记忆类型枚举。
 *
 * <p>同时携带新鲜度权重，供记忆召回打分使用（工作记忆最高、长期记忆最低）。</p>
 */
public enum MemoryTypeEnum {

    /** 长期记忆：稳定画像。 */
    LONG_TERM("长期记忆", 0.55),

    /** 情景记忆：任务轨迹。 */
    EPISODE("情景记忆", 0.72),

    /** 工作记忆：当前会话上下文。 */
    WORKING("工作记忆", 1.0);

    /** 类型中文值，与接口返回一致。 */
    private final String label;

    /** 新鲜度权重。 */
    private final double freshness;

    /**
     * 构造函数。
     *
     * @param label     类型中文值
     * @param freshness 新鲜度权重
     */
    MemoryTypeEnum(String label, double freshness) {
        this.label = label;
        this.freshness = freshness;
    }

    /**
     * 获取类型中文值。
     *
     * @return 类型中文值
     */
    public String getLabel() {
        return label;
    }

    /**
     * 获取新鲜度权重。
     *
     * @return 新鲜度权重
     */
    public double getFreshness() {
        return freshness;
    }
}
