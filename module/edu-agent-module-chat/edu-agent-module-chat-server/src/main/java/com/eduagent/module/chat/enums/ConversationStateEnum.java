package com.eduagent.module.chat.enums;

/**
 * 会话状态枚举。
 *
 * <p>当前仅使用 {@link #ACTIVE}，后续可扩展归档、关闭等状态；
 * 数据库中直接存储枚举的中文/英文状态值，与旧版接口保持一致。</p>
 */
public enum ConversationStateEnum {

    /** 活跃会话。 */
    ACTIVE("active");

    /** 状态值。 */
    private final String value;

    /**
     * 构造函数。
     *
     * @param value 状态值
     */
    ConversationStateEnum(String value) {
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
