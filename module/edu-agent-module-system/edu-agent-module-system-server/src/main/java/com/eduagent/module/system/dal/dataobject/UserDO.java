package com.eduagent.module.system.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 用户数据对象，对应表 {@code system_user}。
 *
 * <p>字段与旧版演示用户 JSON 保持一致，仅密码字段不对外返回。</p>
 */
@TableName("system_user")
public class UserDO extends BaseDO {

    /** 用户 ID，主键（如 U-1001）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 登录账号（如 admin）。 */
    private String username;

    /** 登录密码（演示环境为明文）。 */
    private String password;

    /** 用户姓名。 */
    private String name;

    /** 角色编码（student / teacher / operator / admin）。 */
    private String role;

    /** 角色中文名称。 */
    private String roleName;

    /** 所属租户 ID。 */
    private String tenantId;

    /** 所属租户名称（冗余字段，便于列表展示）。 */
    private String tenantName;

    /** 所属组织/机构。 */
    private String org;

    /** 头像缩写。 */
    private String avatar;

    /** 邮箱。 */
    private String email;

    /** 手机号（脱敏）。 */
    private String phone;

    /** 在线状态（在线 / 离线）。 */
    private String status;

    /** 获取用户 ID。 @return 用户 ID */
    public String getId() { return id; }

    /** 设置用户 ID。 @param id 用户 ID */
    public void setId(String id) { this.id = id; }

    /** 获取登录账号。 @return 登录账号 */
    public String getUsername() { return username; }

    /** 设置登录账号。 @param username 登录账号 */
    public void setUsername(String username) { this.username = username; }

    /** 获取登录密码。 @return 登录密码 */
    public String getPassword() { return password; }

    /** 设置登录密码。 @param password 登录密码 */
    public void setPassword(String password) { this.password = password; }

    /** 获取用户姓名。 @return 用户姓名 */
    public String getName() { return name; }

    /** 设置用户姓名。 @param name 用户姓名 */
    public void setName(String name) { this.name = name; }

    /** 获取角色编码。 @return 角色编码 */
    public String getRole() { return role; }

    /** 设置角色编码。 @param role 角色编码 */
    public void setRole(String role) { this.role = role; }

    /** 获取角色中文名称。 @return 角色中文名称 */
    public String getRoleName() { return roleName; }

    /** 设置角色中文名称。 @param roleName 角色中文名称 */
    public void setRoleName(String roleName) { this.roleName = roleName; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取租户名称。 @return 租户名称 */
    public String getTenantName() { return tenantName; }

    /** 设置租户名称。 @param tenantName 租户名称 */
    public void setTenantName(String tenantName) { this.tenantName = tenantName; }

    /** 获取所属组织。 @return 所属组织 */
    public String getOrg() { return org; }

    /** 设置所属组织。 @param org 所属组织 */
    public void setOrg(String org) { this.org = org; }

    /** 获取头像缩写。 @return 头像缩写 */
    public String getAvatar() { return avatar; }

    /** 设置头像缩写。 @param avatar 头像缩写 */
    public void setAvatar(String avatar) { this.avatar = avatar; }

    /** 获取邮箱。 @return 邮箱 */
    public String getEmail() { return email; }

    /** 设置邮箱。 @param email 邮箱 */
    public void setEmail(String email) { this.email = email; }

    /** 获取手机号。 @return 手机号 */
    public String getPhone() { return phone; }

    /** 设置手机号。 @param phone 手机号 */
    public void setPhone(String phone) { this.phone = phone; }

    /** 获取在线状态。 @return 在线状态 */
    public String getStatus() { return status; }

    /** 设置在线状态。 @param status 在线状态 */
    public void setStatus(String status) { this.status = status; }
}
