package com.eduagent.module.teaching.enums;

/**
 * 实训场景难度枚举。
 */
public enum TrainingDifficultyEnum {

    /** 入门。 */
    INTRO("入门"),

    /** 进阶。 */
    ADVANCED("进阶");

    /** 难度中文文案。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 难度中文文案
     */
    TrainingDifficultyEnum(String label) {
        this.label = label;
    }

    /**
     * 获取难度中文文案。
     *
     * @return 难度中文文案
     */
    public String getLabel() {
        return label;
    }
}
