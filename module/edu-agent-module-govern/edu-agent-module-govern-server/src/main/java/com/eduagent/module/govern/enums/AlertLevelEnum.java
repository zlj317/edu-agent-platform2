package com.eduagent.module.govern.enums;

/**
 * 告警级别枚举，与旧版前端 level 字段保持一致。
 */
public enum AlertLevelEnum {

    /** 严重：组件不可用或错误率极高。 */
    CRITICAL("critical"),
    /** 警告：错误率升高、延迟超标、预算/容量逼近阈值。 */
    WARNING("warning"),
    /** 提示：容量、配置类信息。 */
    INFO("info");

    /** 接口输出值。 */
    private final String value;

    /**
     * 构造告警级别。
     *
     * @param value 接口输出值
     */
    AlertLevelEnum(String value) {
        this.value = value;
    }

    /** 获取接口输出值。 @return 接口输出值 */
    public String getValue() { return value; }
}
