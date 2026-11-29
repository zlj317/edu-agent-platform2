package com.eduagent.module.agent.enums;

/**
 * 工具角色枚举：固定角色展示顺序与中文名称。
 *
 * <p>权限矩阵按本枚举顺序输出，与旧版控制台的 学生 / 教师 / 运营 / 管理员 顺序一致。</p>
 */
public enum ToolRoleEnum {

    /** 学生：只读工具。 */
    STUDENT("student", "学生"),

    /** 教师：可读写但不含运维专属工具。 */
    TEACHER("teacher", "教师"),

    /** 运营：全部工具。 */
    OPERATOR("operator", "运营"),

    /** 管理员：全部工具。 */
    ADMIN("admin", "管理员");

    /** 角色编码。 */
    private final String code;

    /** 角色中文名称。 */
    private final String label;

    /**
     * 构造函数。
     *
     * @param code  角色编码
     * @param label 角色中文名称
     */
    ToolRoleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 获取角色编码。
     *
     * @return 角色编码
     */
    public String getCode() {
        return code;
    }

    /**
     * 获取角色中文名称。
     *
     * @return 角色中文名称
     */
    public String getLabel() {
        return label;
    }

    /**
     * 按编码获取中文名称，未收录时返回编码本身。
     *
     * @param code 角色编码
     * @return 角色中文名称或原编码
     */
    public static String labelOf(String code) {
        for (ToolRoleEnum item : values()) {
            if (item.code.equals(code)) {
                return item.label;
            }
        }
        return code;
    }
}
