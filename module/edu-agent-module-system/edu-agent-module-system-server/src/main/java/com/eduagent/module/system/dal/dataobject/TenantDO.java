package com.eduagent.module.system.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 租户数据对象，对应表 {@code system_tenant}。
 *
 * <p>字段与旧版租户列表 JSON 保持一致；orgs 以英文逗号分隔存储，返回前拆分为列表。</p>
 */
@TableName("system_tenant")
public class TenantDO extends BaseDO {

    /** 租户 ID，主键（如 T-1001）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户全称。 */
    private String name;

    /** 租户简称。 */
    private String shortName;

    /** 套餐（企业版 / 专业版 / 标准版）。 */
    private String plan;

    /** 组织列表，英文逗号分隔。 */
    private String orgs;

    /** 学生人数。 */
    private Integer students;

    /** 教师人数。 */
    private Integer teachers;

    /** Token 配额。 */
    private Long tokenQuota;

    /** 已用 Token。 */
    private Long tokenUsed;

    /** 月度预算。 */
    private Long monthlyBudget;

    /** 月度成本。 */
    private Long monthlyCost;

    /** 租户状态（正常 / 配额预警）。 */
    private String status;

    /** 到期日期（字符串，如 2027-08-31）。 */
    private String expireAt;

    /** 联系方式。 */
    private String contact;

    /** 创建日期（展示用，如 2024-09-01）。 */
    private String createdAt;

    /** 获取租户 ID。 @return 租户 ID */
    public String getId() { return id; }

    /** 设置租户 ID。 @param id 租户 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户全称。 @return 租户全称 */
    public String getName() { return name; }

    /** 设置租户全称。 @param name 租户全称 */
    public void setName(String name) { this.name = name; }

    /** 获取租户简称。 @return 租户简称 */
    public String getShortName() { return shortName; }

    /** 设置租户简称。 @param shortName 租户简称 */
    public void setShortName(String shortName) { this.shortName = shortName; }

    /** 获取套餐。 @return 套餐 */
    public String getPlan() { return plan; }

    /** 设置套餐。 @param plan 套餐 */
    public void setPlan(String plan) { this.plan = plan; }

    /** 获取组织列表字符串。 @return 组织列表字符串 */
    public String getOrgs() { return orgs; }

    /** 设置组织列表字符串。 @param orgs 组织列表字符串 */
    public void setOrgs(String orgs) { this.orgs = orgs; }

    /** 获取学生人数。 @return 学生人数 */
    public Integer getStudents() { return students; }

    /** 设置学生人数。 @param students 学生人数 */
    public void setStudents(Integer students) { this.students = students; }

    /** 获取教师人数。 @return 教师人数 */
    public Integer getTeachers() { return teachers; }

    /** 设置教师人数。 @param teachers 教师人数 */
    public void setTeachers(Integer teachers) { this.teachers = teachers; }

    /** 获取 Token 配额。 @return Token 配额 */
    public Long getTokenQuota() { return tokenQuota; }

    /** 设置 Token 配额。 @param tokenQuota Token 配额 */
    public void setTokenQuota(Long tokenQuota) { this.tokenQuota = tokenQuota; }

    /** 获取已用 Token。 @return 已用 Token */
    public Long getTokenUsed() { return tokenUsed; }

    /** 设置已用 Token。 @param tokenUsed 已用 Token */
    public void setTokenUsed(Long tokenUsed) { this.tokenUsed = tokenUsed; }

    /** 获取月度预算。 @return 月度预算 */
    public Long getMonthlyBudget() { return monthlyBudget; }

    /** 设置月度预算。 @param monthlyBudget 月度预算 */
    public void setMonthlyBudget(Long monthlyBudget) { this.monthlyBudget = monthlyBudget; }

    /** 获取月度成本。 @return 月度成本 */
    public Long getMonthlyCost() { return monthlyCost; }

    /** 设置月度成本。 @param monthlyCost 月度成本 */
    public void setMonthlyCost(Long monthlyCost) { this.monthlyCost = monthlyCost; }

    /** 获取租户状态。 @return 租户状态 */
    public String getStatus() { return status; }

    /** 设置租户状态。 @param status 租户状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取到期日期。 @return 到期日期 */
    public String getExpireAt() { return expireAt; }

    /** 设置到期日期。 @param expireAt 到期日期 */
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }

    /** 获取联系方式。 @return 联系方式 */
    public String getContact() { return contact; }

    /** 设置联系方式。 @param contact 联系方式 */
    public void setContact(String contact) { this.contact = contact; }

    /** 获取创建日期。 @return 创建日期 */
    public String getCreatedAt() { return createdAt; }

    /** 设置创建日期。 @param createdAt 创建日期 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
