package com.eduagent.spi.model;

/**
 * 记忆条目：短期工作记忆不落库；情景/长期记忆结构化存储。
 *
 * @param id         记忆唯一标识
 * @param tenantId   租户 ID
 * @param userId     用户 ID
 * @param type       记忆类型（如 episodic/longTerm）
 * @param key        记忆键，用于去重或覆盖同类记忆
 * @param content    记忆内容
 * @param confidence 置信度，取值 [0,1]，越高越可信
 * @param status     状态（如 active/expired/archived）
 * @param createdAt  创建时间（字符串时间戳）
 * @param expiresAt  过期时间（字符串时间戳）；为空表示不过期
 * @param useCount   被召回/使用的次数，用于评估记忆价值
 */
public record MemoryItem(
        String id,
        String tenantId,
        String userId,
        String type,
        String key,
        String content,
        double confidence,
        String status,
        String createdAt,
        String expiresAt,
        int useCount
) {
    /**
     * 返回一个仅状态不同的副本。
     *
     * @param newStatus 新状态
     * @return 替换 status 后的新记忆条目（原对象保持不变）
     */
    public MemoryItem withStatus(String newStatus) {
        return new MemoryItem(id, tenantId, userId, type, key, content, confidence, newStatus, createdAt, expiresAt, useCount);
    }
}
