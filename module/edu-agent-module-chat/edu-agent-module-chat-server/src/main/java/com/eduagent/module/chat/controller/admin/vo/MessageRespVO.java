package com.eduagent.module.chat.controller.admin.vo;

import java.util.List;

/**
 * 消息响应 VO，包含正文、用量信息与引用溯源。
 *
 * @param id        消息 ID
 * @param role      角色
 * @param content   正文
 * @param traceId   链路 ID
 * @param tokens    Token 数
 * @param latencyMs 延迟（毫秒）
 * @param feedback  用户反馈
 * @param createdAt 创建时间
 * @param citations 引用列表
 */
public record MessageRespVO(String id, String role, String content, String traceId, Integer tokens,
                            Long latencyMs, String feedback, String createdAt,
                            List<CitationRespVO> citations) {
}
