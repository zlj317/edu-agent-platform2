package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.tool.ToolRegistryService;
import com.eduagent.spi.model.ToolResult;
import jakarta.servlet.http.HttpServletRequest;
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
 * MCP 工具接口分组：工具服务器、工具清单、调用记录、审批、启停、直连调用与角色权限配置。
 *
 * <p>接口前缀：{@code /api/v1/tools}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；工具清单按当前角色过滤，权限配置与审批操作记录租户与操作人。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，工具调用结果为 {@link ToolResult}。</p>
 */
@RestController
@RequestMapping("/api/v1/tools")
public class ToolController {

    /** 工具注册中心服务，负责工具元数据、权限、审批与调用执行。 */
    private final ToolRegistryService registry;

    /**
     * 构造函数，注入工具注册中心。
     *
     * @param registry 工具注册中心服务
     */
    public ToolController(ToolRegistryService registry) {
        this.registry = registry;
    }

    /**
     * 查询 MCP 工具服务器列表。
     *
     * @return 服务器列表
     */
    @GetMapping("/servers")
    public ApiResult<List<Map<String, Object>>> servers() {
        return ApiResult.ok(registry.servers());
    }

    /**
     * 查询工具清单，按服务器与关键词过滤，并按角色过滤可见性。
     *
     * @param serverId 服务器 ID（可选）
     * @param keyword  关键词（可选）
     * @return 工具列表
     */
    @GetMapping
    public ApiResult<List<Map<String, Object>>> tools(@RequestParam(required = false) String serverId,
                                                      @RequestParam(required = false) String keyword) {
        // 角色决定可见工具范围，避免越权查看
        Session session = RequestSupport.session();
        return ApiResult.ok(registry.allTools(serverId, keyword, session.role()));
    }

    /**
     * 查询工具调用统计。
     *
     * @return 统计指标
     */
    @GetMapping("/stats")
    public ApiResult<Map<String, Object>> stats() {
        return ApiResult.ok(registry.stats());
    }

    /**
     * 查询工具调用记录。
     *
     * @return 调用记录列表
     */
    @GetMapping("/invocations")
    public ApiResult<List<Map<String, Object>>> invocations() {
        return ApiResult.ok(registry.invocations());
    }

    /**
     * 查询待审批的工具调用或权限申请。
     *
     * @return 待审批列表
     */
    @GetMapping("/approvals")
    public ApiResult<List<Map<String, Object>>> approvals() {
        return ApiResult.ok(registry.pending());
    }

    /**
     * 审批指定申请。
     *
     * @param id      申请 ID
     * @param body    可选请求体，读取 approved（默认 true）
     * @param request 原始请求，用于获取客户端 IP
     * @return 审批后的工具执行结果
     */
    @PostMapping("/approvals/{id}/approve")
    public ApiResult<ToolResult> approve(@PathVariable String id,
                                         @RequestBody(required = false) Map<String, Object> body,
                                         HttpServletRequest request) {
        // 审批操作记录租户、操作人与来源 IP，供审计追溯
        Session session = RequestSupport.session();
        return ApiResult.ok(registry.approve(id, RequestSupport.bool(body, "approved", true),
                session.tenantId(), session.userName(), request.getRemoteAddr()));
    }

    /**
     * 启用/禁用指定工具。
     *
     * @param id      工具 ID
     * @param body    请求体，读取 enabled（默认 true）
     * @param request 原始请求，用于获取客户端 IP
     * @return 更新后的工具信息
     */
    @PutMapping("/{id}/toggle")
    public ApiResult<Map<String, Object>> toggle(@PathVariable String id,
                                                 @RequestBody Map<String, Object> body,
                                                 HttpServletRequest request) {
        Session session = RequestSupport.session();
        return ApiResult.ok(registry.toggle(id, RequestSupport.bool(body, "enabled", true),
                session.tenantId(), session.userName(), request.getRemoteAddr()));
    }

    /**
     * 控制台直连调用工具（用于调试）。
     *
     * @param id      工具 ID
     * @param body    可选请求体，读取 args（参数 Map）与 approved（是否已审批，默认 false）
     * @param request 原始请求，用于获取客户端 IP
     * @return 工具执行结果
     */
    @PostMapping("/{id}/invoke")
    public ApiResult<ToolResult> invoke(@PathVariable String id,
                                        @RequestBody(required = false) Map<String, Object> body,
                                        HttpServletRequest request) {
        Session session = RequestSupport.session();
        // 调用批次号使用 "console-"+纳秒时间戳，便于与调用记录关联
        return ApiResult.ok(registry.invoke(session.tenantId(), session.role(), id,
                RequestSupport.map(body, "args"), "console-" + System.nanoTime(),
                RequestSupport.bool(body, "approved", false), session.userName(), request.getRemoteAddr()));
    }

    /**
     * 查询角色-工具权限矩阵。
     *
     * @return 权限配置
     */
    @GetMapping("/permissions")
    public ApiResult<Map<String, Object>> permissions() {
        return ApiResult.ok(registry.permissions());
    }

    /**
     * 设置某角色对某工具的访问权限。
     *
     * @param body 请求体，读取 role（默认 student）、toolName、allowed（默认 true）
     * @return 空成功响应
     */
    @PutMapping("/permissions")
    public ApiResult<Void> setPermission(@RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        // 权限变更需记录租户与操作人，留痕审计
        registry.setPermission(RequestSupport.str(body, "role", "student"),
                RequestSupport.str(body, "toolName", ""), RequestSupport.bool(body, "allowed", true),
                session.tenantId(), session.userName());
        return ApiResult.ok();
    }
}
