package com.eduagent.module.system.config;

import com.eduagent.module.system.dal.dataobject.MenuDO;
import com.eduagent.module.system.dal.dataobject.RoleDO;
import com.eduagent.module.system.dal.dataobject.RoleMenuDO;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import com.eduagent.module.system.dal.dataobject.UserDO;
import com.eduagent.module.system.dal.mapper.MenuMapper;
import com.eduagent.module.system.dal.mapper.RoleMapper;
import com.eduagent.module.system.dal.mapper.RoleMenuMapper;
import com.eduagent.module.system.dal.mapper.TenantMapper;
import com.eduagent.module.system.dal.mapper.UserMapper;
import com.eduagent.module.system.enums.RoleEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统演示数据初始化器。
 *
 * <p>启动时检查用户表是否为空，为空则写入旧版演示的租户、角色、菜单、用户以及角色-菜单关联数据，
 * 保证前端接口返回结构与本阶段迁移前一致。已存在数据时不做任何改动。</p>
 */
@Component
public class SystemDataInitializer implements ApplicationRunner {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(SystemDataInitializer.class);

    /** 用户 Mapper。 */
    private final UserMapper userMapper;
    /** 角色 Mapper。 */
    private final RoleMapper roleMapper;
    /** 菜单 Mapper。 */
    private final MenuMapper menuMapper;
    /** 租户 Mapper。 */
    private final TenantMapper tenantMapper;
    /** 角色-菜单关联 Mapper。 */
    private final RoleMenuMapper roleMenuMapper;

    /**
     * 构造函数，注入全部 Mapper。
     *
     * @param userMapper     用户 Mapper
     * @param roleMapper     角色 Mapper
     * @param menuMapper     菜单 Mapper
     * @param tenantMapper   租户 Mapper
     * @param roleMenuMapper 角色-菜单关联 Mapper
     */
    public SystemDataInitializer(UserMapper userMapper, RoleMapper roleMapper, MenuMapper menuMapper,
                                 TenantMapper tenantMapper, RoleMenuMapper roleMenuMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.tenantMapper = tenantMapper;
        this.roleMenuMapper = roleMenuMapper;
    }

    /**
     * 执行初始化：用户表非空时直接跳过。
     *
     * @param args 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long count = userMapper.selectCount(null);
        if (count != null && count > 0) {
            // 升级场景：基础数据已存在时不再重复插入，但必须补齐「后新增」的菜单与角色授权，
            // 否则芋道化重建后新增的教学模块（学情诊断/实训陪练/智能备课/智能组卷/学习路径）不会出现在侧边栏
            int addedMenus = ensureMenus();
            int addedGrants = ensureRoleMenus();
            log.info("系统数据已存在，跳过基础初始化；本次补齐菜单 {} 个、角色授权 {} 条", addedMenus, addedGrants);
            return;
        }
        // 初始化顺序：租户 → 角色 → 菜单 → 用户 → 角色菜单关联
        initTenants();
        initRoles();
        initMenus();
        initUsers();
        initRoleMenus();
        log.info("系统演示数据初始化完成：租户 {}、角色 {}、菜单 {}、用户 {}",
                tenantMapper.selectCount(null), roleMapper.selectCount(null),
                menuMapper.selectCount(null), userMapper.selectCount(null));
    }

    /**
     * 幂等补齐菜单：已存在的按最新定义同步标题/路径/分组/排序，缺失的插入。
     *
     * @return 新增菜单数量
     */
    private int ensureMenus() {
        int added = 0;
        for (MenuDef def : MENUS) {
            MenuDO existing = menuMapper.selectById(def.id());
            if (existing == null) {
                menuMapper.insert(toMenu(def));
                added++;
                continue;
            }
            // 同步可展示字段，避免历史菜单标题/路径与最新定义不一致
            existing.setName(def.name());
            existing.setPath(def.path());
            existing.setTitle(def.title());
            existing.setIcon(def.icon());
            existing.setMenuGroup(def.group());
            existing.setSort(def.sort());
            menuMapper.updateById(existing);
        }
        return added;
    }

    /**
     * 幂等补齐角色-菜单授权：缺失的关联才插入，已存在的不重复写。
     *
     * @return 新增授权数量
     */
    private int ensureRoleMenus() {
        // 菜单 name → ID 映射，便于把枚举中的 name 白名单转换为菜单 ID
        Map<String, String> menuIdByName = new LinkedHashMap<>();
        for (MenuDef def : MENUS) {
            menuIdByName.put(def.name(), def.id());
        }
        int added = 0;
        for (RoleEnum role : RoleEnum.values()) {
            String roleId = "R-" + role.getCode().toUpperCase();
            for (String menuName : role.getMenuNames()) {
                String menuId = menuIdByName.get(menuName);
                if (menuId == null) {
                    continue;
                }
                String relationId = roleId + "-" + menuId;
                if (roleMenuMapper.selectById(relationId) != null) {
                    continue;
                }
                RoleMenuDO relation = new RoleMenuDO();
                relation.setId(relationId);
                relation.setRoleId(roleId);
                relation.setMenuId(menuId);
                roleMenuMapper.insert(relation);
                added++;
            }
        }
        return added;
    }

    /**
     * 写入 4 个演示租户。
     */
    private void initTenants() {
        tenantMapper.insert(tenant("T-1001", "华东师范大学", "华东师大", "企业版",
                "信息工程学院,机电工程系,护理学院,教务处", 12800, 860,
                50_000_000L, 31_420_000L, 120_000L, 78_640L, "正常", "2027-08-31",
                "王老师 · 021-6223****", "2024-09-01"));
        tenantMapper.insert(tenant("T-1002", "浙江机电职业技术学院", "浙机电", "专业版",
                "智能制造学院,自动化系,实训中心", 8600, 520,
                30_000_000L, 18_760_000L, 60_000L, 42_180L, "正常", "2027-03-31",
                "李主任 · 0571-8777****", "2025-03-12"));
        tenantMapper.insert(tenant("T-1003", "星火教育集团", "星火教育", "标准版",
                "教研中心,运营中心", 3200, 210,
                12_000_000L, 9_860_000L, 30_000L, 24_620L, "配额预警", "2026-12-31",
                "赵经理 · 020-3888****", "2025-11-08"));
        tenantMapper.insert(tenant("T-1004", "苏州卫生职业技术学院", "苏卫院", "专业版",
                "护理学院,临床医学院,实训中心", 6400, 430,
                25_000_000L, 14_320_000L, 55_000L, 36_540L, "正常", "2027-06-30",
                "孙老师 · 0512-6260****", "2025-06-18"));
    }

    /**
     * 构造租户 DO。
     *
     * @return 租户 DO
     */
    private TenantDO tenant(String id, String name, String shortName, String plan, String orgs,
                            Integer students, Integer teachers, Long tokenQuota, Long tokenUsed,
                            Long monthlyBudget, Long monthlyCost, String status, String expireAt,
                            String contact, String createdAt) {
        TenantDO tenant = new TenantDO();
        tenant.setId(id);
        tenant.setName(name);
        tenant.setShortName(shortName);
        tenant.setPlan(plan);
        tenant.setOrgs(orgs);
        tenant.setStudents(students);
        tenant.setTeachers(teachers);
        tenant.setTokenQuota(tokenQuota);
        tenant.setTokenUsed(tokenUsed);
        tenant.setMonthlyBudget(monthlyBudget);
        tenant.setMonthlyCost(monthlyCost);
        tenant.setStatus(status);
        tenant.setExpireAt(expireAt);
        tenant.setContact(contact);
        tenant.setCreatedAt(createdAt);
        return tenant;
    }

    /**
     * 写入 4 个角色。
     */
    private void initRoles() {
        for (RoleEnum role : RoleEnum.values()) {
            RoleDO roleDO = new RoleDO();
            roleDO.setId("R-" + role.getCode().toUpperCase());
            roleDO.setCode(role.getCode());
            roleDO.setName(role.getRoleName());
            roleDO.setDescription(role.getRoleName() + "角色");
            roleMapper.insert(roleDO);
        }
    }

    /**
     * 写入 17 个菜单（顺序与旧版 AuthService 一致）。
     */
    private void initMenus() {
        for (MenuDef def : MENUS) {
            menuMapper.insert(toMenu(def));
        }
    }

    /**
     * 菜单定义 → 菜单 DO。
     *
     * @param def 菜单定义
     * @return 菜单 DO
     */
    private MenuDO toMenu(MenuDef def) {
        MenuDO menu = new MenuDO();
        menu.setId(def.id());
        menu.setName(def.name());
        menu.setPath(def.path());
        menu.setTitle(def.title());
        menu.setIcon(def.icon());
        menu.setMenuGroup(def.group());
        menu.setSort(def.sort());
        return menu;
    }

    /**
     * 写入 5 个演示用户，密码统一为 123456。
     */
    private void initUsers() {
        userMapper.insert(user("U-1001", "student", "林晓", "student", "学生", "T-1001", "华东师范大学",
                "机电工程系 · 机电 2301", "LX", "linxiao@ecnu.edu.cn", "138****6621", "在线"));
        userMapper.insert(user("U-1002", "teacher", "陈立", "teacher", "教师", "T-1001", "华东师范大学",
                "机电工程系 · 实训教研组", "CL", "chenli@ecnu.edu.cn", "139****2088", "在线"));
        userMapper.insert(user("U-1003", "operator", "周敏", "operator", "平台运营", "T-1001", "华东师范大学",
                "信息化办公室 · AI 平台组", "ZM", "zhoumin@ecnu.edu.cn", "137****5510", "在线"));
        userMapper.insert(user("U-1004", "admin", "沈舟", "admin", "超级管理员", "T-1001", "华东师范大学",
                "信息化办公室", "SZ", "shenzhou@ecnu.edu.cn", "136****9102", "在线"));
        userMapper.insert(user("U-1005", "teacher2", "顾雯", "teacher", "教师", "T-1001", "华东师范大学",
                "护理学院 · 基础护理教研室", "GW", "guwen@ecnu.edu.cn", "135****7742", "离线"));
    }

    /**
     * 构造用户 DO。
     *
     * @return 用户 DO
     */
    private UserDO user(String id, String username, String name, String role, String roleName,
                        String tenantId, String tenantName, String org, String avatar,
                        String email, String phone, String status) {
        UserDO user = new UserDO();
        user.setId(id);
        user.setUsername(username);
        // 演示环境统一使用明文密码 123456
        user.setPassword("123456");
        user.setName(name);
        user.setRole(role);
        user.setRoleName(roleName);
        user.setTenantId(tenantId);
        user.setTenantName(tenantName);
        user.setOrg(org);
        user.setAvatar(avatar);
        user.setEmail(email);
        user.setPhone(phone);
        user.setStatus(status);
        return user;
    }

    /**
     * 按角色枚举的菜单白名单写入角色-菜单关联。
     */
    private void initRoleMenus() {
        // 初始库为空时等价于全量插入，复用幂等逻辑即可
        ensureRoleMenus();
    }

    /**
     * 菜单种子定义。
     *
     * @param id    菜单 ID
     * @param name  菜单唯一标识
     * @param path  前端路由
     * @param title 显示名称
     * @param icon  图标标识
     * @param group 菜单分组
     * @param sort  排序值
     */
    private record MenuDef(String id, String name, String path, String title, String icon,
                           String group, int sort) {
    }

    /** 全量 17 个菜单定义，与旧版 AuthService 保持完全一致。 */
    private static final List<MenuDef> MENUS = List.of(
            new MenuDef("M-01", "dashboard", "/dashboard", "运营总览", "dashboard", "概览", 1),
            new MenuDef("M-02", "chat", "/chat", "对话工作台", "chat", "工作台", 2),
            new MenuDef("M-03", "learning", "/learning", "学情诊断", "learning", "教学", 3),
            new MenuDef("M-04", "training", "/training", "AI 实训陪练", "training", "教学", 4),
            new MenuDef("M-05", "lesson", "/lesson", "智能备课", "lesson", "教学", 5),
            new MenuDef("M-06", "assessment", "/assessment", "智能组卷", "assessment", "教学", 6),
            new MenuDef("M-07", "path", "/path", "学习路径", "path", "教学", 7),
            new MenuDef("M-08", "agents", "/agents", "Agent 管理", "agent", "平台", 8),
            new MenuDef("M-09", "prompts", "/prompts", "Prompt 中心", "prompt", "平台", 9),
            new MenuDef("M-10", "knowledge", "/knowledge", "知识库", "knowledge", "平台", 10),
            new MenuDef("M-11", "tools", "/tools", "MCP 工具", "tool", "平台", 11),
            new MenuDef("M-12", "memory", "/memory", "记忆中心", "memory", "平台", 12),
            new MenuDef("M-13", "eval", "/eval", "评测中心", "eval", "治理", 13),
            new MenuDef("M-14", "cost", "/cost", "成本与用量", "cost", "治理", 14),
            new MenuDef("M-15", "audit", "/audit", "审计日志", "audit", "治理", 15),
            new MenuDef("M-16", "observability", "/observability", "可观测性", "observability", "治理", 16),
            new MenuDef("M-17", "settings", "/settings", "系统设置", "settings", "系统", 17)
    );
}
