package com.eduagent.spi.model;

/**
 * 工具调用结果。pendingApproval=true 表示需要人工确认（HITL）。
 *
 * @param toolId          工具 ID
 * @param success         是否成功
 * @param pendingApproval 是否待人工确认（true 表示请求已受理但尚未执行）
 * @param summary         结果摘要（便于展示）
 * @param data            结构化结果数据
 * @param durationMs      执行耗时（毫秒）
 */
public record ToolResult(
        String toolId,
        boolean success,
        boolean pendingApproval,
        String summary,
        Object data,
        long durationMs
) {
    /**
     * 构造成功结果。
     *
     * @param toolId     工具 ID
     * @param summary    结果摘要
     * @param data       结构化数据
     * @param durationMs 执行耗时（毫秒）
     * @return 成功结果
     */
    public static ToolResult ok(String toolId, String summary, Object data, long durationMs) {
        // 执行完成：成功、无需审批，携带数据与真实耗时
        return new ToolResult(toolId, true, false, summary, data, durationMs);
    }

    /**
     * 构造待人工确认结果。
     *
     * @param toolId  工具 ID
     * @param summary 提示摘要
     * @return 待确认结果（无数据，耗时记为 0）
     */
    public static ToolResult approval(String toolId, String summary) {
        // 已受理但需人工确认：尚未执行，无数据、耗时为 0
        return new ToolResult(toolId, true, true, summary, null, 0);
    }

    /**
     * 构造失败结果。
     *
     * @param toolId  工具 ID
     * @param summary 失败摘要
     * @return 失败结果（无数据，耗时记为 0）
     */
    public static ToolResult fail(String toolId, String summary) {
        // 调用失败：success=false，无数据、耗时为 0
        return new ToolResult(toolId, false, false, summary, null, 0);
    }
}
