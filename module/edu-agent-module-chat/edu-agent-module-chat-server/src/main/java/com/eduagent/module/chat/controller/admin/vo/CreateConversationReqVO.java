package com.eduagent.module.chat.controller.admin.vo;

import java.util.List;

/**
 * 新建会话请求 VO。
 *
 * @param agentId Agent ID，为空时默认 AG-01
 * @param title   会话标题，为空时默认“新会话”
 */
public record CreateConversationReqVO(String agentId, String title) {
}
