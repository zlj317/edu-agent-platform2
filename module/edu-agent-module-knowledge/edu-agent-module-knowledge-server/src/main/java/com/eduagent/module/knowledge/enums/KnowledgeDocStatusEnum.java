package com.eduagent.module.knowledge.enums;

/**
 * 知识文档索引状态枚举。
 *
 * <p>状态文案与旧版接口完全一致，避免前端展示出现差异。</p>
 */
public enum KnowledgeDocStatusEnum {

    /** 已就绪：切片完成，可参与检索。 */
    READY("已就绪"),

    /** 索引中：正在解析或构建索引。 */
    INDEXING("索引中"),

    /** 解析失败：正文解析异常，需要人工处理。 */
    FAILED("解析失败");

    /** 状态中文文案。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param label 状态中文文案
     */
    KnowledgeDocStatusEnum(String label) {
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

    /**
     * 判断给定文案是否为“已就绪”。
     *
     * @param label 状态文案
     * @return 是否已就绪
     */
    public static boolean isReady(String label) {
        return READY.label.equals(label);
    }
}
