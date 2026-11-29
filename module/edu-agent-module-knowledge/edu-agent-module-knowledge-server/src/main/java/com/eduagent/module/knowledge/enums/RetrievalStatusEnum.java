package com.eduagent.module.knowledge.enums;

/**
 * 检索执行结果枚举，用于写入 retrieval_log 的 status 字段。
 */
public enum RetrievalStatusEnum {

    /** 执行成功（含无命中）。 */
    SUCCESS("成功"),

    /** 执行失败。 */
    FAILED("失败");

    /** 结果中文文案。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 结果中文文案
     */
    RetrievalStatusEnum(String label) {
        this.label = label;
    }

    /**
     * 获取结果中文文案。
     *
     * @return 结果中文文案
     */
    public String getLabel() {
        return label;
    }
}
