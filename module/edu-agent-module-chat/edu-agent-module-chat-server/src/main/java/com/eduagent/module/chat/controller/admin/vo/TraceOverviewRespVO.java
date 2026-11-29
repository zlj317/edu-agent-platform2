package com.eduagent.module.chat.controller.admin.vo;

import java.util.List;

/**
 * 链路概览响应 VO，供可观测页面按 traceId 聚合展示。
 *
 * @param traceId        链路 ID
 * @param conversationId 会话 ID
 * @param startedAt      开始时间
 * @param durationMs     总耗时（毫秒）
 * @param steps          步骤数
 * @param status         状态：OK / ERROR
 * @param entry          入口步骤名称
 * @param types          涉及的步骤类型
 */
public record TraceOverviewRespVO(String traceId, String conversationId, String startedAt,
                                  Long durationMs, Integer steps, String status, String entry,
                                  List<String> types) {
}
