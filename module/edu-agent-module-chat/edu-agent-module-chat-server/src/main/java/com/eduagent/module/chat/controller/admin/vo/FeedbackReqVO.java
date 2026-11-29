package com.eduagent.module.chat.controller.admin.vo;

/**
 * 消息反馈请求 VO。
 *
 * @param feedback 反馈值：up 表示有帮助，其余视为需改进
 */
public record FeedbackReqVO(String feedback) {
}
