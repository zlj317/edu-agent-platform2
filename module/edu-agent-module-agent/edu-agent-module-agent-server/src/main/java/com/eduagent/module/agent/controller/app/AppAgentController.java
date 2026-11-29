package com.eduagent.module.agent.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.enums.AgentStatusEnum;
import com.eduagent.module.agent.service.AgentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Agent App 端接口：面向登录用户提供已发布 Agent 的只读浏览与详情。
 *
 * <p>只返回「已发布」状态，避免草稿/灰度 Agent 暴露给终端用户。</p>
 */
@RestController
@RequestMapping("/api/v1/app/agents")
public class AppAgentController {

    /** Agent 管理服务。 */
    private final AgentService agentService;

    /**
     * 构造函数。
     *
     * @param agentService Agent 管理服务
     */
    public AppAgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    /**
     * 查询已发布 Agent 列表。
     *
     * @param keyword 关键词
     * @param scene   场景
     * @return Agent 列表
     */
    @GetMapping
    public ApiResult<List<AgentRespVO>> list(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String scene) {
        RequestSupport.session();
        return ApiResult.ok(agentService.list(keyword, scene, AgentStatusEnum.PUBLISHED.getLabel()));
    }

    /**
     * 查询 Agent 详情。
     *
     * @param id Agent ID
     * @return Agent 详情
     */
    @GetMapping("/{id}")
    public ApiResult<AgentRespVO> detail(@PathVariable String id) {
        RequestSupport.session();
        return ApiResult.ok(agentService.detail(id));
    }
}
