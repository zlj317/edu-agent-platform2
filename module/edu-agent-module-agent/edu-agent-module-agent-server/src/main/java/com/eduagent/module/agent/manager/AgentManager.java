package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.agent.dal.dataobject.AgentDO;
import com.eduagent.module.agent.dal.mapper.AgentMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Agent 管理器：承载 Agent 配置的数据库读写。
 *
 * <p>列表查询统一按 ID 升序，保证列表、统计与新 ID 生成使用同一份有序数据集；
 * 详情查询区分“可为空”与“不存在即抛异常”两种语义，供 Service 按场景选择。</p>
 */
@Component
public class AgentManager {

    /** Agent Mapper。 */
    private final AgentMapper agentMapper;

    /**
     * 构造函数，注入 Agent Mapper。
     *
     * @param agentMapper Agent Mapper
     */
    public AgentManager(AgentMapper agentMapper) {
        this.agentMapper = agentMapper;
    }

    /**
     * 查询全部 Agent，按 ID 升序。
     *
     * @return Agent DO 列表
     */
    public List<AgentDO> listAll() {
        return agentMapper.selectList(new LambdaQueryWrapper<AgentDO>().orderByAsc(AgentDO::getId));
    }

    /**
     * 按 ID 查询 Agent。
     *
     * @param id Agent ID
     * @return Agent DO；不存在时返回 null
     */
    public AgentDO findById(String id) {
        return agentMapper.selectById(id);
    }

    /**
     * 按 ID 查询 Agent，不存在时抛出异常。
     *
     * @param id Agent ID
     * @return Agent DO
     * @throws IllegalArgumentException Agent 不存在时抛出
     */
    public AgentDO findRequired(String id) {
        AgentDO agent = agentMapper.selectById(id);
        if (agent == null) {
            throw new IllegalArgumentException("Agent 不存在: " + id);
        }
        return agent;
    }

    /**
     * 新增 Agent。
     *
     * @param agent Agent DO
     */
    public void insert(AgentDO agent) {
        agentMapper.insert(agent);
    }

    /**
     * 按主键更新 Agent。
     *
     * @param agent Agent DO
     */
    public void update(AgentDO agent) {
        agentMapper.updateById(agent);
    }
}
