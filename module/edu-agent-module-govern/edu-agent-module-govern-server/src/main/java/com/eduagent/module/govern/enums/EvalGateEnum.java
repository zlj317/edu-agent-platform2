package com.eduagent.module.govern.enums;

/**
 * 评测门禁结论枚举。
 */
public enum EvalGateEnum {

    /** 指标达到发布门禁，可进入灰度。 */
    PASS("PASS", "通过"),
    /** 存在指标低于门禁，阻断发布。 */
    FAIL("FAIL", "未通过");

    /** 接口输出值。 */
    private final String value;

    /** 中文说明。 */
    private final String label;

    /**
     * 构造门禁枚举。
     *
     * @param value 接口输出值
     * @param label 中文说明
     */
    EvalGateEnum(String value, String label) {
        this.value = value;
        this.label = label;
    }

    /** 获取接口输出值。 @return 接口输出值 */
    public String getValue() { return value; }

    /** 获取中文说明。 @return 中文说明 */
    public String getLabel() { return label; }
}
