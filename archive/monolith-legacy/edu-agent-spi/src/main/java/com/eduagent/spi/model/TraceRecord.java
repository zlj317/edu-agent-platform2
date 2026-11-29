package com.eduagent.spi.model;

/**
 * 业务轨迹步骤（对应表 trace_step，冷数据落 ES）。
 *
 * @param id             记录 ID
 * @param traceId        链路追踪 ID
 * @param conversationId 会话 ID
 * @param stepNo         步骤序号（同一链路内从 1 递增，用于排序）
 * @param type           步骤类型（如 plan/retrieve/tool/answer）
 * @param name           步骤名称
 * @param input          步骤输入
 * @param output         步骤输出
 * @param durationMs     执行耗时（毫秒）
 * @param status         执行状态（如 success/failure）
 * @param createdAt      创建时间（字符串时间戳）
 */
public record TraceRecord(
        String id,
        String traceId,
        String conversationId,
        int stepNo,
        String type,
        String name,
        String input,
        String output,
        long durationMs,
        String status,
        String createdAt
) {
}
