package com.eduagent.module.teaching.enums;

/**
 * 教学模板枚举：与旧版备课工作台的 4 个模板完全一致。
 */
public enum TeachingTemplateEnum {

    /** 理实一体化。 */
    INTEGRATED("integrated", "理实一体化", "理论与实操交替推进，适配实训车间", "车间", 90, "brand"),

    /** 项目式教学。 */
    PROJECT("project", "项目式教学", "以真实项目贯穿，任务拆解驱动", "项目", 135, "violet"),

    /** 任务驱动。 */
    TASK("task", "任务驱动", "短任务快反馈，适合技能点突破", "任务", 45, "cyan"),

    /** 复习提升。 */
    REVIEW("review", "复习提升", "错题与薄弱点驱动，快速查漏补缺", "复习", 45, "amber");

    /** 模板 ID。 */
    private final String id;

    /** 模板名称。 */
    private final String name;

    /** 适用说明。 */
    private final String desc;

    /** 标签。 */
    private final String tag;

    /** 建议课时（分钟）。 */
    private final int minutes;

    /** 前端颜色语义。 */
    private final String tone;

    /**
     * 构造函数。
     *
     * @param id      模板 ID
     * @param name    模板名称
     * @param desc    适用说明
     * @param tag     标签
     * @param minutes 建议课时
     * @param tone    颜色语义
     */
    TeachingTemplateEnum(String id, String name, String desc, String tag, int minutes, String tone) {
        this.id = id;
        this.name = name;
        this.desc = desc;
        this.tag = tag;
        this.minutes = minutes;
        this.tone = tone;
    }

    /**
     * 获取模板 ID。
     *
     * @return 模板 ID
     */
    public String getId() {
        return id;
    }

    /**
     * 获取模板名称。
     *
     * @return 模板名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取适用说明。
     *
     * @return 适用说明
     */
    public String getDesc() {
        return desc;
    }

    /**
     * 获取标签。
     *
     * @return 标签
     */
    public String getTag() {
        return tag;
    }

    /**
     * 获取建议课时。
     *
     * @return 建议课时（分钟）
     */
    public int getMinutes() {
        return minutes;
    }

    /**
     * 获取颜色语义。
     *
     * @return 颜色语义
     */
    public String getTone() {
        return tone;
    }

    /**
     * 按模板 ID 解析模板，未命中时回退理实一体化。
     *
     * @param id 模板 ID
     * @return 教学模板
     */
    public static TeachingTemplateEnum of(String id) {
        for (TeachingTemplateEnum template : values()) {
            if (template.id.equals(id)) {
                return template;
            }
        }
        return INTEGRATED;
    }
}
