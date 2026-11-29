package com.eduagent.module.teaching.enums;

/**
 * 知识点节点类型枚举：与旧版知识图谱的 node.type 文案保持一致。
 */
public enum KnowledgePointTypeEnum {

    /** 课程：图谱的根节点。 */
    COURSE("course"),

    /** 单元：课程下的教学单元。 */
    UNIT("unit"),

    /** 技能：可训练的具体技能点。 */
    SKILL("skill");

    /** 节点类型编码。 */
    private final String code;

    /**
     * 构造函数。
     *
     * @param code 节点类型编码
     */
    KnowledgePointTypeEnum(String code) {
        this.code = code;
    }

    /**
     * 获取节点类型编码。
     *
     * @return 节点类型编码
     */
    public String getCode() {
        return code;
    }
}
