package com.eduagent.module.chat.controller.admin.vo;

/**
 * 会话概要响应 VO，字段与旧版会话列表 JSON 完全一致。
 *
 * @param id           会话 ID
 * @param title        标题
 * @param agentId      Agent ID
 * @param agentName    Agent 名称
 * @param state        状态
 * @param messageCount 消息数
 * @param totalTokens  累计 Token
 * @param costMicros   累计成本（微元）
 * @param updatedAt    更新时间
 * @param lastMessage  最后一条消息预览（超 60 字截断）
 */
public record ConversationSummaryRespVO(String id, String title, String agentId, String agentName,
                                        String state, Integer messageCount, Long totalTokens,
                                        Long costMicros, String updatedAt, String lastMessage) {
}
