package com.eduagent.spi.model;

import java.util.List;

/**
 * MCP 工具描述。inputSchema 为 JSON Schema 原文。
 *
 * @param id               工具唯一标识
 * @param name             工具名（模型调用时使用）
 * @param displayName      展示名
 * @param description      工具描述
 * @param category         分类（用于分组展示）
 * @param serverId         所属 MCP 服务 ID
 * @param serverName       所属 MCP 服务名称
 * @param inputSchema      入参 JSON Schema 原文
 * @param readOnly         是否只读（只读工具通常无需审批）
 * @param requiresApproval 是否需要人工审批
 * @param enabled          是否启用
 * @param allowedRoles     允许使用的角色列表
 * @param invocations24h   近 24 小时调用次数
 * @param successRate      成功率，取值 [0,1]
 * @param avgLatencyMs     平均耗时（毫秒）
 */
public record ToolSpec(
        String id,
        String name,
        String displayName,
        String description,
        String category,
        String serverId,
        String serverName,
        String inputSchema,
        boolean readOnly,
        boolean requiresApproval,
        boolean enabled,
        List<String> allowedRoles,
        long invocations24h,
        double successRate,
        long avgLatencyMs
) {
    /**
     * 返回一个仅启用状态不同的副本。
     *
     * @param value 新的启用状态
     * @return 替换 enabled 后的新工具描述
     */
    public ToolSpec withEnabled(boolean value) {
        // 其余字段原样保留，仅覆盖 enabled
        return new ToolSpec(id, name, displayName, description, category, serverId, serverName, inputSchema,
                readOnly, requiresApproval, value, allowedRoles, invocations24h, successRate, avgLatencyMs);
    }

    /**
     * 返回一个更新了统计信息的副本。
     *
     * @param invocations 近 24 小时调用次数
     * @param rate        成功率，取值 [0,1]
     * @param latency     平均耗时（毫秒）
     * @return 替换统计字段后的新工具描述
     */
    public ToolSpec withStats(long invocations, double rate, long latency) {
        // 仅覆盖三项统计字段，其余保持不变
        return new ToolSpec(id, name, displayName, description, category, serverId, serverName, inputSchema,
                readOnly, requiresApproval, enabled, allowedRoles, invocations, rate, latency);
    }
}
