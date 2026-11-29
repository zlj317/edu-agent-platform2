package com.eduagent.module.agent.enums;

/**
 * 知识库枚举：维护知识库 ID 与中文名称的映射。
 *
 * <p>知识模块尚未迁移，Agent 列表展示所需的知识库名称在初始化 / 更新时按本枚举落库，
 * 接口统一从数据库读取，避免在响应逻辑中硬编码。</p>
 */
public enum KnowledgeBaseEnum {

    /** 机电实训教材库。 */
    KB_01("KB-01", "机电实训教材库"),

    /** 虚拟仿真操作手册。 */
    KB_02("KB-02", "虚拟仿真操作手册"),

    /** 护理实训规范库。 */
    KB_03("KB-03", "护理实训规范库"),

    /** 危化品与实验室安全。 */
    KB_04("KB-04", "危化品与实验室安全"),

    /** 教务制度与流程。 */
    KB_05("KB-05", "教务制度与流程");

    /** 知识库 ID。 */
    private final String id;

    /** 知识库名称。 */
    private final String name;

    /**
     * 构造函数。
     *
     * @param id   知识库 ID
     * @param name 知识库名称
     */
    KnowledgeBaseEnum(String id, String name) {
        this.id = id;
        this.name = name;
    }

    /**
     * 获取知识库 ID。
     *
     * @return 知识库 ID
     */
    public String getId() {
        return id;
    }

    /**
     * 获取知识库名称。
     *
     * @return 知识库名称
     */
    public String getName() {
        return name;
    }

    /**
     * 按 ID 查询知识库名称，未收录时原样返回 ID。
     *
     * @param id 知识库 ID
     * @return 知识库名称或原 ID
     */
    public static String nameOf(String id) {
        for (KnowledgeBaseEnum item : values()) {
            if (item.id.equals(id)) {
                return item.name;
            }
        }
        return id;
    }
}
