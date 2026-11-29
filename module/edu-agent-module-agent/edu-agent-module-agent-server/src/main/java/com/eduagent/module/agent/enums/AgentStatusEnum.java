package com.eduagent.module.agent.enums;

/**
 * Agent 状态枚举。
 *
 * <p>值为旧版接口直接展示的中文状态，统计时按枚举归类，避免散落字符串常量。</p>
 */
public enum AgentStatusEnum {

    /** 草稿：新建 Agent 的默认状态。 */
    DRAFT("草稿"),

    /** 灰度中：部分流量生效。 */
    GRAY("灰度中"),

    /** 已发布：全量生效。 */
    PUBLISHED("已发布");

    /** 中文状态值，与前端展示保持一致。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 中文状态值
     */
    AgentStatusEnum(String label) {
        this.label = label;
    }

    /**
     * 获取中文状态值。
     *
     * @return 中文状态值
     */
    public String getLabel() {
        return label;
    }
}
