package com.eduagent.module.teaching.enums;

/**
 * 试卷批改状态枚举：状态由试卷是否存在批改结果实时判定。
 */
public enum AssessmentPaperStatusEnum {

    /** 已批改：存在批改结果。 */
    GRADED("已批改"),

    /** 待讲评：尚未批改。 */
    PENDING("待讲评");

    /** 状态中文文案。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 状态中文文案
     */
    AssessmentPaperStatusEnum(String label) {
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
