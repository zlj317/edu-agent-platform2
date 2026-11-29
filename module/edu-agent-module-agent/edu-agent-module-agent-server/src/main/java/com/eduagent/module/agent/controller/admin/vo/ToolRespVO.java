package com.eduagent.module.agent.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 工具视图 VO，字段与旧版工具清单 JSON 完全一致。
 *
 * <p>allowed 仅在请求携带角色时输出，通过 NON_NULL 实现。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ToolRespVO(
        /** 工具 ID。 */
        String id,
        /** 工具名。 */
        String name,
        /** 中文展示名。 */
        String displayName,
        /** 分类。 */
        String category,
        /** 语义描述。 */
        String description,
        /** 所属 Server ID。 */
        String serverId,
        /** 所属 Server 名称。 */
        String serverName,
        /** 是否只读。 */
        Boolean readOnly,
        /** 是否需要人工审批。 */
        Boolean requiresApproval,
        /** 是否启用。 */
        Boolean enabled,
        /** 允许调用的角色列表。 */
        List<String> allowedRoles,
        /** 近 24 小时调用量（数据库基础值 + Redis 增量）。 */
        Long invocations24h,
        /** 成功率（百分比）。 */
        Double successRate,
        /** 平均延迟（毫秒）。 */
        Long avgLatencyMs,
        /** 工具版本。 */
        String version,
        /** 入参 JSON Schema。 */
        String inputSchema,
        /** 更新时间展示串。 */
        String updatedAt,
        /** 当前角色是否可用（可选）。 */
        Boolean allowed) {
}
