package com.eduagent.module.chat.service.bo;

/**
 * 一次问答请求的内部 BO（由 Controller 组装，贯穿运行时）。
 *
 * @param tenantId       租户 ID
 * @param userId         用户 ID
 * @param userName       用户姓名
 * @param role           用户角色
 * @param conversationId 会话 ID，可为空
 * @param agentId        Agent ID
 * @param modelId        指定模型，可为空
 * @param question       用户问题
 * @param ip             来源 IP
 */
public record ChatRequestBO(String tenantId, String userId, String userName, String role,
                            String conversationId, String agentId, String modelId, String question, String ip) {
}
