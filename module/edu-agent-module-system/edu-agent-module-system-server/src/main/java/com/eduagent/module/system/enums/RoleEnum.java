package com.eduagent.module.system.enums;

import java.util.List;
import java.util.Optional;

/**
 * 角色枚举：定义角色编码、中文名称以及默认可见菜单白名单。
 *
 * <p>菜单白名单与旧版 AuthService 保持一致：学生 6 个、教师 13 个、运营与超级管理员 17 个。
 * 数据初始化时会据此生成角色-菜单关联记录。</p>
 */
public enum RoleEnum {

    /** 学生：基础学习与对话能力。 */
    STUDENT("student", "学生", List.of(
            "dashboard", "chat", "training", "path", "knowledge", "memory")),

    /** 教师：学生能力 + 教学、平台与治理类菜单。 */
    TEACHER("teacher", "教师", List.of(
            "dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
            "agents", "knowledge", "tools", "memory", "eval", "cost")),

    /** 平台运营：全部菜单。 */
    OPERATOR("operator", "平台运营", List.of(
            "dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
            "agents", "prompts", "knowledge", "tools", "memory", "eval", "cost",
            "audit", "observability", "settings")),

    /** 超级管理员：全部菜单。 */
    ADMIN("admin", "超级管理员", List.of(
            "dashboard", "chat", "learning", "training", "lesson", "assessment", "path",
            "agents", "prompts", "knowledge", "tools", "memory", "eval", "cost",
            "audit", "observability", "settings"));

    /** 角色编码，用于登录令牌与数据存储。 */
    private final String code;

    /** 角色中文名称。 */
    private final String roleName;

    /** 默认可见菜单 name 白名单。 */
    private final List<String> menuNames;

    /**
     * 构造角色枚举。
     *
     * @param code      角色编码
     * @param roleName  角色中文名称
     * @param menuNames 默认可见菜单 name 白名单
     */
    RoleEnum(String code, String roleName, List<String> menuNames) {
        this.code = code;
        this.roleName = roleName;
        this.menuNames = menuNames;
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
    public String getRoleName() {
        return roleName;
    }

    /**
     * 获取默认可见菜单 name 白名单。
     *
     * @return 菜单 name 列表
     */
    public List<String> getMenuNames() {
        return menuNames;
    }

    /**
     * 按角色编码查找枚举。
     *
     * @param code 角色编码
     * @return 命中的角色枚举；未命中返回空 Optional
     */
    public static Optional<RoleEnum> of(String code) {
        for (RoleEnum role : values()) {
            if (role.code.equals(code)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
