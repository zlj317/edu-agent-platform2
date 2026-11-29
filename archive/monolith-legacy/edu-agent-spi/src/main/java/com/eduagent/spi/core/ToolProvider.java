package com.eduagent.spi.core;

import com.eduagent.spi.model.ToolResult;
import com.eduagent.spi.model.ToolSpec;

import java.util.List;
import java.util.Map;

/**
 * 工具提供方（MCP / 内置）。权限过滤发生在暴露给模型之前（FR-15）。
 *
 * <p>约束：listTools 必须按租户与角色裁剪，避免模型看到无权使用的工具；
 * invoke 需支持幂等（idempotencyKey 去重），高风险工具应返回待人工确认结果而非直接执行。</p>
 */
public interface ToolProvider {

    /**
     * 列出对当前租户/角色可见的工具。
     *
     * @param tenantId 租户 ID
     * @param roles    调用者角色列表
     * @return 过滤后的工具描述列表
     */
    List<ToolSpec> listTools(String tenantId, List<String> roles);

    /**
     * 调用工具。
     *
     * @param tenantId       租户 ID
     * @param userRole       调用者角色
     * @param toolName       工具名
     * @param args           工具入参
     * @param idempotencyKey 幂等键，用于重复调用去重
     * @return 调用结果（可能为待人工确认）
     */
    ToolResult invoke(String tenantId, String userRole, String toolName, Map<String, Object> args, String idempotencyKey);
}
