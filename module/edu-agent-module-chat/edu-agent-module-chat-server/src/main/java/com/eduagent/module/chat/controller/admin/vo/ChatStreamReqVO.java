package com.eduagent.module.chat.controller.admin.vo;

/**
 * 流式问答请求 VO。
 *
 * @param conversationId 会话 ID，可为空（为空时新建会话）
 * @param agentId        Agent ID，可为空（默认 AG-01）
 * @param modelId        指定模型，可为空（使用 Agent 默认模型）
 * @param question       用户问题
 */
public record ChatStreamReqVO(String conversationId, String agentId, String modelId, String question) {
}
