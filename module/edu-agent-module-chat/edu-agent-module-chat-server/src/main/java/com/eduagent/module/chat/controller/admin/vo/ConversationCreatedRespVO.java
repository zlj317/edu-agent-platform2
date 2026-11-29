package com.eduagent.module.chat.controller.admin.vo;

/**
 * 新建会话响应 VO，字段与旧版新建接口 JSON 一致。
 *
 * @param id        会话 ID
 * @param title     标题
 * @param agentId   Agent ID
 * @param agentName Agent 名称
 * @param createdAt 创建时间
 */
public record ConversationCreatedRespVO(String id, String title, String agentId, String agentName,
                                       String createdAt) {
}
