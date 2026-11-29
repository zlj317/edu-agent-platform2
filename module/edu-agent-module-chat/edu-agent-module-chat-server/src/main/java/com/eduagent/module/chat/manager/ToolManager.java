package com.eduagent.module.chat.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolResultVO;
import com.eduagent.module.agent.service.ToolService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 工具管理器：封装 Agent 模块的工具网关，记录真实调用耗时。
 *
 * <p>权限前置过滤、写操作 HITL 与调用流水均由工具服务统一处理；本管理器只补充
 * 展示名解析与 component=mcp 的指标上报，避免重复实现。</p>
 */
@Component
public class ToolManager {

    /** 运行时指标组件名。 */
    private static final String COMPONENT = "mcp";

    /** 工具服务。 */
    private final ToolService toolService;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /**
     * 构造函数，注入工具服务与指标注册表。
     *
     * @param toolService 工具服务
     * @param metrics     运行时指标注册表
     */
    public ToolManager(ToolService toolService, RuntimeMetricsRegistry metrics) {
        this.toolService = toolService;
        this.metrics = metrics;
    }

    /**
     * 调用工具，记录真实耗时与发起结果。
     *
     * @param tenantId       租户 ID
     * @param role           角色
     * @param toolName       工具名
     * @param args           调用参数
     * @param idempotencyKey 幂等键
     * @param approved       是否已人工审批
     * @param actor          调用人
     * @param ip             来源 IP
     * @return 工具调用结果
     */
    public ToolOutcome invoke(String tenantId, String role, String toolName, Map<String, Object> args,
                              String idempotencyKey, boolean approved, String actor, String ip) {
        long start = System.currentTimeMillis();
        boolean success = true;
        try {
            ToolResultVO result = toolService.invoke(tenantId, role, toolName, args, idempotencyKey,
                    approved, actor, ip);
            long duration = System.currentTimeMillis() - start;
            if (!result.success()) {
                success = false;
            }
            return new ToolOutcome(result, displayName(toolName), duration);
        } catch (RuntimeException e) {
            success = false;
            throw e;
        } finally {
            metrics.record(COMPONENT, System.currentTimeMillis() - start, success);
        }
    }

    /**
     * 查询工具的展示名。
     *
     * @param toolName 工具名
     * @return 中文展示名；未收录时返回原名
     */
    public String displayName(String toolName) {
        List<ToolRespVO> tools = toolService.allTools(null, null, null);
        return tools.stream().filter(t -> toolName.equals(t.name()))
                .map(ToolRespVO::displayName)
                .findFirst()
                .orElse(toolName);
    }

    /**
     * 工具调用结果包装。
     *
     * @param result      工具服务返回结果
     * @param displayName 中文展示名
     * @param durationMs  真实耗时（毫秒）
     */
    public record ToolOutcome(ToolResultVO result, String displayName, long durationMs) {
    }
}
