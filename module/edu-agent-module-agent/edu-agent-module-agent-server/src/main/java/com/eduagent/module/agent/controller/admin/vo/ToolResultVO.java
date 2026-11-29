package com.eduagent.module.agent.controller.admin.vo;

/**
 * 工具调用结果 VO，字段与旧版 ToolResult JSON 完全一致。
 *
 * @param toolId          工具 ID
 * @param success         是否成功
 * @param pendingApproval 是否待人工确认
 * @param summary         结果摘要
 * @param data            结构化结果数据
 * @param durationMs      执行耗时（毫秒）
 */
public record ToolResultVO(String toolId, boolean success, boolean pendingApproval,
                           String summary, Object data, long durationMs) {
}
