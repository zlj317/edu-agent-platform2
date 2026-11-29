package com.eduagent.module.agent.controller.admin.vo;

/**
 * 记忆条目视图 VO，字段与旧版 MemoryItem JSON 完全一致。
 *
 * @param id         记忆 ID
 * @param tenantId   租户 ID
 * @param userId     用户 ID
 * @param type       记忆类型
 * @param key        记忆键
 * @param content    记忆内容
 * @param confidence 置信度
 * @param status     状态
 * @param createdAt  创建时间
 * @param expiresAt  过期日期
 * @param useCount   召回次数
 */
public record MemoryItemRespVO(String id, String tenantId, String userId, String type, String key,
                               String content, double confidence, String status, String createdAt,
                               String expiresAt, int useCount) {
}
