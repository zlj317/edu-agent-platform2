package com.eduagent.module.chat.controller.admin.vo;

/**
 * 链路步骤响应 VO，字段与旧版 trace_step JSON 完全一致。
 *
 * @param id             步骤 ID
 * @param traceId        链路 ID
 * @param conversationId 会话 ID
 * @param stepNo         步骤序号
 * @param type           步骤类型
 * @param name           步骤名称
 * @param input          输入摘要
 * @param output         输出摘要
 * @param durationMs     耗时（毫秒）
 * @param status         状态
 * @param createdAt      创建时间
 */
public record TraceStepRespVO(String id, String traceId, String conversationId, Integer stepNo,
                              String type, String name, String input, String output,
                              Long durationMs, String status, String createdAt) {
}
