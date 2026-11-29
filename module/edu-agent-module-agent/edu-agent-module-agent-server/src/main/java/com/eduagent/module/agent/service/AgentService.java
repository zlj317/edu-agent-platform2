package com.eduagent.module.agent.service;

import com.eduagent.module.agent.controller.admin.vo.AgentCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentStatsRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;

import java.util.List;

/**
 * Agent 管理服务接口：Agent 列表、统计、详情、可用工具、创建、更新与发布。
 */
public interface AgentService {

    /**
     * 按关键词、场景与状态筛选 Agent。
     *
     * @param keyword 名称或描述关键词
     * @param scene   场景
     * @param status  状态
     * @return Agent 列表
     */
    List<AgentRespVO> list(String keyword, String scene, String status);

    /**
     * Agent 运营统计（数据库聚合）。
     *
     * @return 统计指标
     */
    AgentStatsRespVO stats();

    /**
     * 查询 Agent 详情。
     *
     * @param id Agent ID
     * @return Agent 详情
     */
    AgentRespVO detail(String id);

    /**
     * 查询指定 Agent 在某角色下可用的工具。
     *
     * @param id   Agent ID
     * @param role 当前角色
     * @return 可用工具列表
     */
    List<ToolRespVO> agentTools(String id, String role);

    /**
     * 新建 Agent 并落库。
     *
     * @param req      请求参数
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建 Agent 详情
     */
    AgentRespVO create(AgentCreateReqVO req, String tenantId, String actor);

    /**
     * 更新 Agent 白名单字段并落库。
     *
     * @param id       Agent ID
     * @param req      请求参数
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的 Agent 详情
     */
    AgentRespVO update(String id, AgentUpdateReqVO req, String tenantId, String actor);

    /**
     * 发布 Agent：状态置为已发布并递增版本号。
     *
     * @param id       Agent ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 发布后的 Agent 详情
     */
    AgentRespVO publish(String id, String tenantId, String actor);
}
