package com.eduagent.spi.model;

/**
 * 会话主记录（对应表 conversation）。
 *
 * @param id           会话 ID
 * @param tenantId     租户 ID
 * @param userId       用户 ID
 * @param agentId      智能体 ID
 * @param agentName    智能体名称
 * @param title        会话标题
 * @param state        会话状态（如 active/archived）
 * @param messageCount 消息条数
 * @param totalTokens  累计 Token 数
 * @param costMicros   累计费用，单位为微元（1 元 = 1,000,000 微元）
 * @param createdAt    创建时间（字符串时间戳）
 * @param updatedAt    更新时间（字符串时间戳）
 */
public record ConversationRecord(
        String id,
        String tenantId,
        String userId,
        String agentId,
        String agentName,
        String title,
        String state,
        int messageCount,
        long totalTokens,
        long costMicros,
        String createdAt,
        String updatedAt
) {
}
