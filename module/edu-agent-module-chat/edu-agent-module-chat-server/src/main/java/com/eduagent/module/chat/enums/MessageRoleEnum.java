package com.eduagent.module.chat.enums;

/**
 * 消息角色枚举。
 *
 * <p>值直接落库并返回前端，保持与旧版 message.role 一致（user / assistant）。</p>
 */
public enum MessageRoleEnum {

    /** 用户消息。 */
    USER("user"),

    /** 助手消息。 */
    ASSISTANT("assistant");

    /** 角色值。 */
    private final String value;

    /**
     * 构造函数。
     *
     * @param value 角色值
     */
    MessageRoleEnum(String value) {
        this.value = value;
    }

    /**
     * 获取角色值。
     *
     * @return 角色值
     */
    public String getValue() {
        return value;
    }
}
