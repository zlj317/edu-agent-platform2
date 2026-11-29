package com.eduagent.spi.model;

/**
 * 审计日志（对应表 audit_log，关键操作 100% 留痕）。
 *
 * @param id         记录 ID
 * @param tenantId   租户 ID
 * @param actor      操作人
 * @param actorRole  操作人角色
 * @param action     操作动作
 * @param resource   资源类型
 * @param resourceId 资源 ID
 * @param detail     详情
 * @param ip         来源 IP
 * @param result     结果（如 success/failure）
 * @param createdAt  创建时间（字符串时间戳）
 */
public record AuditRecord(
        String id,
        String tenantId,
        String actor,
        String actorRole,
        String action,
        String resource,
        String resourceId,
        String detail,
        String ip,
        String result,
        String createdAt
) {
}
