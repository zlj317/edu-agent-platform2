package com.eduagent.module.agent.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.agent.controller.admin.vo.AgentCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentStatsRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.service.AgentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Agent 管理接口：Agent 列表、统计、详情、可用工具、创建、更新与发布。
 *
 * <p>接口前缀 {@code /api/v1/agents}，URL 与返回字段与旧实现保持一致；Controller 只调用 Service。</p>
 */
@RestController
@RequestMapping("/api/v1/agents")
public class AgentController {

    /** Agent 管理服务。 */
    private final AgentService agentService;

    /**
     * 构造函数，注入 Agent 服务。
     *
     * @param agentService Agent 管理服务
     */
    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    /**
     * 查询 Agent 列表。
     *
     * @param keyword 关键词（可选）
     * @param scene   场景（可选）
     * @param status  状态（可选）
     * @return Agent 列表
     */
    @GetMapping
    public ApiResult<List<AgentRespVO>> list(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String scene,
                                             @RequestParam(required = false) String status) {
        return ApiResult.ok(agentService.list(keyword, scene, status));
    }

    /**
     * 查询 Agent 统计概览。
     *
     * @return 统计指标
     */
    @GetMapping("/stats")
    public ApiResult<AgentStatsRespVO> stats() {
        return ApiResult.ok(agentService.stats());
    }

    /**
     * 查询 Agent 详情。
     *
     * @param id Agent ID
     * @return Agent 详情
     */
    @GetMapping("/{id}")
    public ApiResult<AgentRespVO> detail(@PathVariable String id) {
        return ApiResult.ok(agentService.detail(id));
    }

    /**
     * 查询指定 Agent 在当前角色下可用的工具。
     *
     * @param id Agent ID
     * @return 可用工具列表
     */
    @GetMapping("/{id}/tools")
    public ApiResult<List<ToolRespVO>> tools(@PathVariable String id) {
        // 以当前登录角色作为工具可见性过滤依据
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.agentTools(id, session.role()));
    }

    /**
     * 创建 Agent。
     *
     * @param req 请求体
     * @return 创建后的 Agent 详情
     */
    @PostMapping
    public ApiResult<AgentRespVO> create(@RequestBody AgentCreateReqVO req) {
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.create(req, session.tenantId(), session.userName()));
    }

    /**
     * 更新 Agent。
     *
     * @param id  Agent ID
     * @param req 请求体
     * @return 更新后的 Agent 详情
     */
    @PutMapping("/{id}")
    public ApiResult<AgentRespVO> update(@PathVariable String id, @RequestBody AgentUpdateReqVO req) {
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.update(id, req, session.tenantId(), session.userName()));
    }

    /**
     * 发布 Agent。
     *
     * @param id Agent ID
     * @return 发布后的 Agent 详情
     */
    @PostMapping("/{id}/publish")
    public ApiResult<AgentRespVO> publish(@PathVariable String id) {
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.publish(id, session.tenantId(), session.userName()));
    }
}
