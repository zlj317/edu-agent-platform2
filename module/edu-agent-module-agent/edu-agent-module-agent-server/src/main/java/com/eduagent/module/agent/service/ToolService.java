package com.eduagent.module.agent.service;

import com.eduagent.module.agent.controller.admin.vo.ToolApprovalRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolInvocationRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolPermissionMatrixRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolResultVO;
import com.eduagent.module.agent.controller.admin.vo.ToolServerRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolStatsRespVO;

import java.util.List;
import java.util.Map;

/**
 * MCP 工具服务接口：Server / 工具查询、调用、审批、启停、权限与统计。
 */
public interface ToolService {

    /**
     * 查询 MCP Server 列表（由工具表按 server_id 聚合）。
     *
     * @return Server 列表
     */
    List<ToolServerRespVO> servers();

    /**
     * 查询工具清单。
     *
     * @param serverId 所属 Server ID
     * @param keyword  名称或描述关键词
     * @param role     当前角色，非空时附带 allowed 标记
     * @return 工具列表
     */
    List<ToolRespVO> allTools(String serverId, String keyword, String role);

    /**
     * 查询指定工具名集合对应的工具（供 Agent 详情使用）。
     *
     * @param toolNames 工具名集合
     * @param role      当前角色，可为 null
     * @return 工具列表
     */
    List<ToolRespVO> toolsByNames(List<String> toolNames, String role);

    /**
     * 工具网关统计（数据库与 Redis 聚合）。
     *
     * @return 统计指标
     */
    ToolStatsRespVO stats();

    /**
     * 查询最近 60 条调用记录。
     *
     * @return 调用记录列表
     */
    List<ToolInvocationRespVO> invocations();

    /**
     * 查询待人工确认的写操作审批单。
     *
     * @return 审批单列表
     */
    List<ToolApprovalRespVO> pending();

    /**
     * 处理写操作审批。
     *
     * @param approvalId 审批号
     * @param approved   是否通过
     * @param tenantId   租户 ID
     * @param actor      审批人
     * @param ip         来源 IP
     * @return 工具执行结果
     */
    ToolResultVO approve(String approvalId, boolean approved, String tenantId, String actor, String ip);

    /**
     * 启用/停用工具并落库。
     *
     * @param toolId   工具 ID
     * @param enabled  是否启用
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 更新后的工具
     */
    ToolRespVO toggle(String toolId, boolean enabled, String tenantId, String actor, String ip);

    /**
     * 调用工具：权限校验、写操作挂起审批、执行并记录流水。
     *
     * @param tenantId       租户 ID
     * @param userRole       调用角色
     * @param toolName       工具名
     * @param args           调用参数
     * @param idempotencyKey 幂等键
     * @param approved       是否已人工审批
     * @param actor          调用人
     * @param ip             来源 IP
     * @return 工具执行结果
     */
    ToolResultVO invoke(String tenantId, String userRole, String toolName, Map<String, Object> args,
                        String idempotencyKey, boolean approved, String actor, String ip);

    /**
     * 查询角色-工具权限矩阵。
     *
     * @return 权限矩阵
     */
    ToolPermissionMatrixRespVO permissions();

    /**
     * 授予或收回某角色对某工具的调用权限并落库。
     *
     * @param role     角色
     * @param toolName 工具名
     * @param allowed  是否授予
     * @param tenantId 租户 ID
     * @param actor    操作人
     */
    void setPermission(String role, String toolName, boolean allowed, String tenantId, String actor);
}
