package com.eduagent.module.agent.controller.admin.vo;

/**
 * 新增记忆请求 VO。
 *
 * @param userId     用户 ID，为 null 时取当前登录用户
 * @param type       记忆类型，为 null 时默认长期记忆
 * @param key        记忆键
 * @param content    记忆内容
 * @param confidence 置信度，为 null 时默认 0.8
 */
public record MemoryAddReqVO(String userId, String type, String key, String content, Double confidence) {
}
