package com.eduagent.module.system.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 系统数据管理器：封装用户、租户、角色、菜单的数据库查询与菜单组装。
 *
 * <p>位于 Service 与 Mapper 之间，负责组合多张表的查询逻辑（如按角色组装菜单），
 * 避免 Service 中直接散落 Mapper 调用。</p>
 */
@Component
public class AuthManager {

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
    public AuthManager(UserMapper userMapper, RoleMapper roleMapper, MenuMapper menuMapper,
                       TenantMapper tenantMapper, RoleMenuMapper roleMenuMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.tenantMapper = tenantMapper;
        this.roleMenuMapper = roleMenuMapper;
    }

    /**
     * 按登录账号查询用户。
     *
     * @param username 登录账号
     * @return 用户 DO；不存在时返回 null
     */
    public UserDO findUserByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<UserDO>().eq(UserDO::getUsername, username));
    }

    /**
     * 按用户 ID 查询用户。
     *
     * @param id 用户 ID
     * @return 用户 DO；不存在时返回 null
     */
    public UserDO findUserById(String id) {
        return userMapper.selectById(id);
    }

    /**
     * 按角色编码查询一个代表性用户，用于令牌兜底重建会话。
     *
     * @param role 角色编码
     * @return 用户 DO；该角色无用户时返回 null
     */
    public UserDO findFirstUserByRole(String role) {
        List<UserDO> users = userMapper.selectList(new LambdaQueryWrapper<UserDO>()
                .eq(UserDO::getRole, role)
                .orderByAsc(UserDO::getId));
        return users.isEmpty() ? null : users.get(0);
    }

    /**
     * 查询全部用户，按 ID 升序。
     *
     * @return 用户列表
     */
    public List<UserDO> findUsers() {
        return userMapper.selectList(new LambdaQueryWrapper<UserDO>().orderByAsc(UserDO::getId));
    }

    /**
     * 查询全部租户，按 ID 升序。
     *
     * @return 租户列表
     */
    public List<TenantDO> findTenants() {
        return tenantMapper.selectList(new LambdaQueryWrapper<TenantDO>().orderByAsc(TenantDO::getId));
    }

    /**
     * 按租户 ID 查询租户。
     *
     * @param id 租户 ID
     * @return 租户 DO；不存在时返回 null
     */
    public TenantDO findTenantById(String id) {
        return tenantMapper.selectById(id);
    }

    /**
     * 查询全部角色，按 ID 升序。
     *
     * @return 角色列表
     */
    public List<RoleDO> findRoles() {
        return roleMapper.selectList(new LambdaQueryWrapper<RoleDO>().orderByAsc(RoleDO::getId));
    }

    /**
     * 查询全部菜单，按排序值升序。
     *
     * @return 菜单列表
     */
    public List<MenuDO> findMenus() {
        return menuMapper.selectList(new LambdaQueryWrapper<MenuDO>()
                .orderByAsc(MenuDO::getSort)
                .orderByAsc(MenuDO::getId));
    }

    /**
     * 按角色编码组装可见菜单：角色 → 角色菜单关联 → 菜单明细。
     *
     * @param roleCode 角色编码
     * @return 该角色可见菜单（按排序值升序）；角色不存在或无关联菜单时返回空列表
     */
    public List<MenuDO> findMenusByRole(String roleCode) {
        // 先按编码定位角色
        RoleDO role = roleMapper.selectOne(new LambdaQueryWrapper<RoleDO>().eq(RoleDO::getCode, roleCode));
        if (role == null) {
            return List.of();
        }
        // 再取角色-菜单关联，得到菜单 ID 集合
        List<RoleMenuDO> relations = roleMenuMapper.selectList(
                new LambdaQueryWrapper<RoleMenuDO>().eq(RoleMenuDO::getRoleId, role.getId()));
        if (relations.isEmpty()) {
            return List.of();
        }
        List<String> menuIds = relations.stream().map(RoleMenuDO::getMenuId).toList();
        // 按菜单 ID 批量查询并保持排序值顺序
        return menuMapper.selectList(new LambdaQueryWrapper<MenuDO>()
                .in(MenuDO::getId, menuIds)
                .orderByAsc(MenuDO::getSort)
                .orderByAsc(MenuDO::getId));
    }

    /**
     * 统计用户总数。
     *
     * @return 用户总数
     */
    public long countUsers() {
        Long count = userMapper.selectCount(null);
        return count == null ? 0L : count;
    }

    /**
     * 按租户统计用户数量。
     *
     * @return 租户 ID → 用户数
     */
    public Map<String, Long> countUsersByTenant() {
        return userMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(UserDO::getTenantId, Collectors.counting()));
    }
}
