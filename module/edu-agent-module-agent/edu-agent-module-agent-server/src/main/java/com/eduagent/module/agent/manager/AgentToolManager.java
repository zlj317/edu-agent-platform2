package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.agent.dal.dataobject.ToolInfoDO;
import com.eduagent.module.agent.dal.dataobject.ToolInvocationDO;
import com.eduagent.module.agent.dal.mapper.ToolInfoMapper;
import com.eduagent.module.agent.dal.mapper.ToolInvocationMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP 工具管理器：承载工具元数据与调用流水的数据库读写。
 *
 * <p>工具列表固定按 sort、id 升序，保证 Server 聚合与权限矩阵顺序稳定；
 * 调用记录按调用时间倒序并限制条数，供控制台展示最近流水。</p>
 *
 * <p>类名带 Agent 前缀以区别于会话域（chat）中的运行时 {@code ToolManager}，
 * 避免单体装配时出现同名 Bean 冲突。</p>
 */
@Component
public class AgentToolManager {

    /** 工具 Mapper。 */
    private final ToolInfoMapper toolInfoMapper;

    /** 调用流水 Mapper。 */
    private final ToolInvocationMapper invocationMapper;

    /**
     * 构造函数，注入工具与调用流水 Mapper。
     *
     * @param toolInfoMapper   工具 Mapper
     * @param invocationMapper 调用流水 Mapper
     */
    public AgentToolManager(ToolInfoMapper toolInfoMapper, ToolInvocationMapper invocationMapper) {
        this.toolInfoMapper = toolInfoMapper;
        this.invocationMapper = invocationMapper;
    }

    /**
     * 查询全部工具，按 sort、ID 升序。
     *
     * @return 工具 DO 列表
     */
    public List<ToolInfoDO> listTools() {
        return toolInfoMapper.selectList(new LambdaQueryWrapper<ToolInfoDO>()
                .orderByAsc(ToolInfoDO::getSort)
                .orderByAsc(ToolInfoDO::getId));
    }

    /**
     * 按 ID 查询工具。
     *
     * @param toolId 工具 ID
     * @return 工具 DO；不存在时返回 null
     */
    public ToolInfoDO findById(String toolId) {
        return toolInfoMapper.selectById(toolId);
    }

    /**
     * 按工具名查询工具。
     *
     * @param toolName 工具名
     * @return 工具 DO；不存在时返回 null
     */
    public ToolInfoDO findByName(String toolName) {
        return toolInfoMapper.selectOne(new LambdaQueryWrapper<ToolInfoDO>()
                .eq(ToolInfoDO::getName, toolName));
    }

    /**
     * 按主键更新工具。
     *
     * @param tool 工具 DO
     */
    public void update(ToolInfoDO tool) {
        toolInfoMapper.updateById(tool);
    }

    /**
     * 查询最近的调用流水，按调用时间倒序。
     *
     * @param limit 最多返回条数
     * @return 调用流水 DO 列表
     */
    public List<ToolInvocationDO> listRecentInvocations(int limit) {
        return invocationMapper.selectList(new LambdaQueryWrapper<ToolInvocationDO>()
                        .orderByDesc(ToolInvocationDO::getCreatedAt))
                .stream().limit(limit).toList();
    }

    /**
     * 新增一条调用流水。
     *
     * @param invocation 调用流水 DO
     */
    public void insertInvocation(ToolInvocationDO invocation) {
        invocationMapper.insert(invocation);
    }
}
