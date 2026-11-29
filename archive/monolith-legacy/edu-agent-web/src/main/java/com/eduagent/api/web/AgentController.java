package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.agent.AgentService;
import com.eduagent.kernel.chat.ChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Agent 管理接口分组：Agent 列表、统计、详情、可用工具、增改与发布。
 *
 * <p>接口前缀：{@code /api/v1/agents}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；列表/统计/详情为只读接口，写操作（创建、更新、发布）
 * 会记录操作人与租户，供审计使用。tools 接口按当前角色过滤可见工具。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，data 为 Agent 集合或单个 Agent 详情。</p>
 */
@RestController
@RequestMapping("/api/v1/agents")
public class AgentController {

    /** Agent 管理服务，负责 Agent 的查询与增改发布。 */
    private final AgentService agentService;

    /** 对话服务，用于按角色查询 Agent 可用的工具集合。 */
    private final ChatService chatService;

    /**
     * 构造函数，注入 Agent 服务与对话服务。
     *
     * @param agentService Agent 管理服务
     * @param chatService  对话服务
     */
    public AgentController(AgentService agentService, ChatService chatService) {
        this.agentService = agentService;
        this.chatService = chatService;
    }

    /**
     * 查询 Agent 列表，支持模糊搜索与条件过滤。
     *
     * @param keyword 关键词（可选），匹配名称/描述等
     * @param scene   场景过滤（可选）
     * @param status  状态过滤（可选，如 draft/published）
     * @return Agent 列表
     */
    @GetMapping
    public ApiResult<List<Map<String, Object>>> list(@RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String scene,
                                                     @RequestParam(required = false) String status) {
        return ApiResult.ok(agentService.list(keyword, scene, status));
    }

    /**
     * 查询 Agent 统计概览。
     *
     * @return 统计指标集合
     */
    @GetMapping("/stats")
    public ApiResult<Map<String, Object>> stats() {
        return ApiResult.ok(agentService.stats());
    }

    /**
     * 查询单个 Agent 详情。
     *
     * @param id Agent ID
     * @return Agent 详情
     */
    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResult.ok(agentService.detail(id));
    }

    /**
     * 查询指定 Agent 在指定角色下可用的工具列表（按角色权限过滤）。
     *
     * @param id Agent ID
     * @return 可用工具列表
     */
    @GetMapping("/{id}/tools")
    public ApiResult<List<Map<String, Object>>> tools(@PathVariable String id) {
        // 以当前登录角色作为工具可见性过滤依据
        Session session = RequestSupport.session();
        return ApiResult.ok(chatService.agentTools(id, session.role()));
    }

    /**
     * 创建 Agent。
     *
     * @param body 请求体，包含 Agent 各属性字段
     * @return 创建后的 Agent 信息
     */
    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        // 补充租户与操作人信息，便于归属与审计
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.create(body, session.tenantId(), session.userName()));
    }

    /**
     * 更新 Agent。
     *
     * @param id   Agent ID
     * @param body 请求体，包含待更新字段
     * @return 更新后的 Agent 信息
     */
    @PutMapping("/{id}")
    public ApiResult<Map<String, Object>> update(@PathVariable String id,
                                                 @RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.update(id, body, session.tenantId(), session.userName()));
    }

    /**
     * 发布 Agent：状态由草稿流转为已发布。
     *
     * @param id Agent ID
     * @return 发布后的 Agent 信息
     */
    @PostMapping("/{id}/publish")
    public ApiResult<Map<String, Object>> publish(@PathVariable String id) {
        Session session = RequestSupport.session();
        return ApiResult.ok(agentService.publish(id, session.tenantId(), session.userName()));
    }
}
