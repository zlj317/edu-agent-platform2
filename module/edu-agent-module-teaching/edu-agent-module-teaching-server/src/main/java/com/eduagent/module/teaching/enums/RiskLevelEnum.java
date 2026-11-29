package com.eduagent.module.teaching.enums;

/**
 * 风险等级枚举：由学生掌握度实时判定，不单独落库。
 *
 * <p>口径：掌握度低于 65 为高、65~75 为中、高于 75 为低。</p>
 */
public enum RiskLevelEnum {

    /** 高风险。 */
    HIGH("高", 65.0),

    /** 中风险。 */
    MEDIUM("中", 75.0),

    /** 低风险。 */
    LOW("低", 101.0);

    /** 风险中文文案。 */
    private final String label;

    /** 该等级的掌握度上界（不含）。 */
    private final double upperBound;

    /**
     * 构造函数。
     *
     * @param label      风险中文文案
     * @param upperBound 掌握度上界（不含）
     */
    RiskLevelEnum(String label, double upperBound) {
        this.label = label;
        this.upperBound = upperBound;
    }

    /**
     * 获取风险中文文案。
     *
     * @return 风险中文文案
     */
    public String getLabel() {
        return label;
    }

    /**
     * 按掌握度判定风险等级。
     *
     * @param mastery 掌握度（百分制）
     * @return 风险等级；掌握度为空时返回低风险
     */
    public static RiskLevelEnum of(Double mastery) {
        // 掌握度缺失视为无风险，避免影响聚合结果
        if (mastery == null) {
            return LOW;
        }
        for (RiskLevelEnum level : values()) {
            if (mastery < level.upperBound) {
                return level;
            }
        }
        return LOW;
    }
}
