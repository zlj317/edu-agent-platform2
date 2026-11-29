package com.eduagent.spi.model;

/**
 * 会话消息（对应表 message）。
 *
 * @param id             消息 ID
 * @param conversationId 所属会话 ID
 * @param role           消息角色（如 user/assistant/system）
 * @param content        消息内容
 * @param traceId        关联的链路追踪 ID，用于回放该次回答
 * @param tokens         消息消耗的 Token 数
 * @param latencyMs      生成耗时（毫秒；用户消息通常为 0）
 * @param feedback       用户反馈（如 like/dislike/mixed），默认为空
 * @param createdAt      创建时间（字符串时间戳）
 */
public record MessageRecord(
        String id,
        String conversationId,
        String role,
        String content,
        String traceId,
        int tokens,
        long latencyMs,
        String feedback,
        String createdAt
) {
}
