package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 审计日志数据对象，对应表 {@code audit_log}。
 *
 * <p>该表在旧版 H2 库中已存在（MySQL 库由治理模块建表脚本补齐），因此本 DO 不继承
 * {@code BaseDO}，只映射既有列，避免对历史库强加 create_time 等新列；created_at 为
 * 旧版沿用的展示时间字符串。审计只增不改。</p>
 */
@TableName("audit_log")
public class AuditLogDO {

    /** 审计记录 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID。 */
    private String tenantId;

    /** 操作人。 */
    private String actor;

    /** 操作人角色。 */
    private String actorRole;

    /** 动作编码。 */
    private String action;

    /** 资源类型。 */
    private String resource;

    /** 资源 ID。 */
    private String resourceId;

    /** 详情。 */
    private String detail;

    /** 来源 IP。 */
    private String ip;

    /** 结果：成功 / 被拦截。 */
    private String result;

    /** 展示用时间（yyyy-MM-dd HH:mm:ss）。 */
    private String createdAt;

    /** 获取记录 ID。 @return 记录 ID */
    public String getId() { return id; }

    /** 设置记录 ID。 @param id 记录 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取操作人。 @return 操作人 */
    public String getActor() { return actor; }

    /** 设置操作人。 @param actor 操作人 */
    public void setActor(String actor) { this.actor = actor; }

    /** 获取操作人角色。 @return 操作人角色 */
    public String getActorRole() { return actorRole; }

    /** 设置操作人角色。 @param actorRole 操作人角色 */
    public void setActorRole(String actorRole) { this.actorRole = actorRole; }

    /** 获取动作编码。 @return 动作编码 */
    public String getAction() { return action; }

    /** 设置动作编码。 @param action 动作编码 */
    public void setAction(String action) { this.action = action; }

    /** 获取资源类型。 @return 资源类型 */
    public String getResource() { return resource; }

    /** 设置资源类型。 @param resource 资源类型 */
    public void setResource(String resource) { this.resource = resource; }

    /** 获取资源 ID。 @return 资源 ID */
    public String getResourceId() { return resourceId; }

    /** 设置资源 ID。 @param resourceId 资源 ID */
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }

    /** 获取详情。 @return 详情 */
    public String getDetail() { return detail; }

    /** 设置详情。 @param detail 详情 */
    public void setDetail(String detail) { this.detail = detail; }

    /** 获取来源 IP。 @return 来源 IP */
    public String getIp() { return ip; }

    /** 设置来源 IP。 @param ip 来源 IP */
    public void setIp(String ip) { this.ip = ip; }

    /** 获取结果。 @return 结果 */
    public String getResult() { return result; }

    /** 设置结果。 @param result 结果 */
    public void setResult(String result) { this.result = result; }

    /** 获取展示时间。 @return 展示时间 */
    public String getCreatedAt() { return createdAt; }

    /** 设置展示时间。 @param createdAt 展示时间 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
