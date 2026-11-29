package com.eduagent.module.chat.enums;

/**
 * 链路步骤状态枚举。
 *
 * <p>状态值写入 trace_step.status；可观测页面任一 failed / blocked 步骤即把整条链路标记为 ERROR。</p>
 */
public enum TraceStatusEnum {

    /** 成功。 */
    SUCCESS("success"),

    /** 失败。 */
    FAILED("failed"),

    /** 被拦截。 */
    BLOCKED("blocked");

    /** 状态值。 */
    private final String value;

    /**
     * 构造函数。
     *
     * @param value 状态值
     */
    TraceStatusEnum(String value) {
        this.value = value;
    }

    /**
     * 获取状态值。
     *
     * @return 状态值
     */
    public String getValue() {
        return value;
    }
}
