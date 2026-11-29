package com.eduagent.module.teaching.enums;

/**
 * 教案状态枚举。
 */
public enum LessonPlanStatusEnum {

    /** 已采用。 */
    ADOPTED("已采用"),

    /** 待确认。 */
    PENDING("待确认");

    /** 状态中文文案。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 状态中文文案
     */
    LessonPlanStatusEnum(String label) {
        this.label = label;
    }

    /**
     * 获取状态中文文案。
     *
     * @return 状态中文文案
     */
    public String getLabel() {
        return label;
    }
}
