package com.eduagent.module.chat.controller.admin.vo;

/**
 * 消息反馈响应 VO。
 *
 * @param messageId 消息 ID
 * @param feedback  反馈值
 */
public record FeedbackRespVO(String messageId, String feedback) {
}
