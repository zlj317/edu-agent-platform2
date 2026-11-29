package com.eduagent.module.agent.convert;

import com.eduagent.module.agent.controller.admin.vo.ToolInvocationRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.dal.dataobject.ToolInfoDO;
import com.eduagent.module.agent.dal.dataobject.ToolInvocationDO;

import java.util.List;

/**
 * 工具对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class ToolConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private ToolConvert() {
    }

    /**
     * 转换为工具视图。
     *
     * @param tool        工具 DO
     * @param roles       允许角色列表
     * @param invocations 展示用调用量（数据库基础值 + Redis 增量）
     * @param allowed     当前角色是否可用，未指定角色时传 null
     * @return 工具视图
     */
    public static ToolRespVO toResp(ToolInfoDO tool, List<String> roles, long invocations, Boolean allowed) {
        return new ToolRespVO(tool.getId(), tool.getName(), tool.getDisplayName(), tool.getCategory(),
                tool.getDescription(), tool.getServerId(), tool.getServerName(), tool.getReadOnly(),
                tool.getRequiresApproval(), tool.getEnabled(), roles, invocations, tool.getSuccessRate(),
                tool.getAvgLatencyMs(), tool.getVersion(), tool.getInputSchema(), tool.getUpdatedAt(),
                allowed);
    }

    /**
     * 转换为工具调用记录视图。
     *
     * @param invocation 调用流水 DO
     * @return 调用记录视图
     */
    public static ToolInvocationRespVO toInvocationResp(ToolInvocationDO invocation) {
        return new ToolInvocationRespVO(invocation.getId(), invocation.getToolId(),
                invocation.getToolName(), invocation.getActor(), invocation.getStatus(),
                invocation.getDurationMs(), invocation.getSummary(), invocation.getCreatedAt(),
                invocation.getSource());
    }
}
