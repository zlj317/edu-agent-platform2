package com.eduagent.module.chat.controller.admin.vo;

import java.util.List;

/**
 * 会话详情响应 VO，包含会话元信息、全部消息与链路轨迹。
 *
 * @param id          会话 ID
 * @param title       标题
 * @param agentId     Agent ID
 * @param agentName   Agent 名称
 * @param state       状态
 * @param totalTokens 累计 Token
 * @param costMicros  累计成本（微元）
 * @param createdAt   创建时间
 * @param updatedAt   更新时间
 * @param messages    消息列表
 * @param trace       轨迹步骤列表
 */
public record ConversationDetailRespVO(String id, String title, String agentId, String agentName,
                                       String state, Long totalTokens, Long costMicros,
                                       String createdAt, String updatedAt,
                                       List<MessageRespVO> messages, List<TraceStepRespVO> trace) {
}
