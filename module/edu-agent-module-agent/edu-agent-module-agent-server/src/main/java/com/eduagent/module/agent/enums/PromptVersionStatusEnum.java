package com.eduagent.module.agent.enums;

/**
 * Prompt 版本状态枚举。
 *
 * <p>active / gray 为线上生效状态，发布与回滚时据此进行状态流转。</p>
 */
public enum PromptVersionStatusEnum {

    /** 草稿：保存但未发布。 */
    DRAFT("draft"),

    /** 生效：全量主版本。 */
    ACTIVE("active"),

    /** 灰度：按比例分流的版本。 */
    GRAY("gray"),

    /** 归档：历史版本。 */
    ARCHIVED("archived");

    /** 状态编码，与旧版接口返回一致。 */
    private final String code;

    /**
     * 构造函数。
     *
     * @param code 状态编码
     */
    PromptVersionStatusEnum(String code) {
        this.code = code;
    }

    /**
     * 获取状态编码。
     *
     * @return 状态编码
     */
    public String getCode() {
        return code;
    }

    /**
     * 判断是否为线上生效状态（active 或 gray）。
     *
     * @param code 状态编码
     * @return 是线上状态返回 true
     */
    public static boolean isOnline(String code) {
        return ACTIVE.code.equals(code) || GRAY.code.equals(code);
    }
}
