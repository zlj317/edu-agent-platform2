package com.eduagent.module.agent.controller.admin.vo;

/**
 * 工具调用记录 VO，字段与旧版调用流水 JSON 完全一致。
 *
 * @param id         记录 ID
 * @param toolId     工具 ID
 * @param toolName   工具名
 * @param actor      调用人
 * @param status     结果状态
 * @param durationMs 耗时（毫秒）
 * @param summary    结果摘要
 * @param createdAt  调用时间
 * @param source     调用来源
 */
public record ToolInvocationRespVO(String id, String toolId, String toolName, String actor,
                                   String status, Long durationMs, String summary,
                                   String createdAt, String source) {
}
