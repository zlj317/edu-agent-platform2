package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * MCP Server 视图 VO，字段与旧版 Server 列表 JSON 完全一致。
 *
 * <p>toolCount / invocations24h / successRate 由 tool_info 聚合计算。</p>
 */
public record ToolServerRespVO(
        /** Server ID。 */
        String id,
        /** Server 名称。 */
        String name,
        /** 接入类型。 */
        String type,
        /** 传输方式。 */
        String transport,
        /** Server 版本。 */
        String version,
        /** 服务端点。 */
        String url,
        /** 健康状态。 */
        String status,
        /** 工具数量。 */
        Integer toolCount,
        /** 近 24 小时调用量。 */
        Long invocations24h,
        /** 成功率（百分比）。 */
        Double successRate,
        /** P95 延迟（毫秒）。 */
        Long latencyP95,
        /** 负责团队。 */
        String owner,
        /** 更新时间展示串。 */
        String updatedAt,
        /** 说明。 */
        String description,
        /** 工具简表。 */
        List<ToolBrief> tools) {

    /**
     * Server 下工具简表。
     *
     * @param name        工具名
     * @param displayName 展示名
     * @param readOnly    是否只读
     * @param enabled     是否启用
     */
    public record ToolBrief(String name, String displayName, Boolean readOnly, Boolean enabled) {
    }
}
