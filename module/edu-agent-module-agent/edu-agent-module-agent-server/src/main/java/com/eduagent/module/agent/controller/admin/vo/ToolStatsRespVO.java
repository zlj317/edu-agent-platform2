package com.eduagent.module.agent.controller.admin.vo;

/**
 * 工具网关统计 VO，字段与旧版 stats JSON 完全一致。
 *
 * @param servers           Server 数量
 * @param tools             工具数量
 * @param enabledTools      已启用工具数
 * @param invocations24h    近 24 小时调用量
 * @param successRate       平均成功率
 * @param writeTools        写工具数量
 * @param pendingApprovals  待审批数量
 */
public record ToolStatsRespVO(Integer servers, Integer tools, Long enabledTools, Long invocations24h,
                              Double successRate, Long writeTools, Integer pendingApprovals) {
}
