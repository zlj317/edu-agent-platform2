package com.eduagent.module.agent.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.agent.controller.admin.vo.ToolApproveReqVO;
import com.eduagent.module.agent.controller.admin.vo.ToolApprovalRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolInvocationRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolInvokeReqVO;
import com.eduagent.module.agent.controller.admin.vo.ToolPermissionMatrixRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolPermissionReqVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolResultVO;
import com.eduagent.module.agent.controller.admin.vo.ToolServerRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolStatsRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolToggleReqVO;
import com.eduagent.module.agent.service.ToolService;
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
 * MCP 工具接口：Server、工具清单、统计、调用记录、审批、启停、直连调用与权限配置。
 *
 * <p>接口前缀 {@code /api/v1/tools}，URL 与返回字段与旧实现保持一致；Controller 只调用 Service。</p>
 */
@RestController
@RequestMapping("/api/v1/tools")
public class ToolController {

    /** 工具服务。 */
    private final ToolService toolService;

    /**
     * 构造函数，注入工具服务。
     *
     * @param toolService 工具服务
     */
    public ToolController(ToolService toolService) {
        this.toolService = toolService;
    }

    /**
     * 查询 MCP 工具服务器列表。
     *
     * @return 服务器列表
     */
    @GetMapping("/servers")
    public ApiResult<List<ToolServerRespVO>> servers() {
        return ApiResult.ok(toolService.servers());
    }

    /**
     * 查询工具清单。
     *
     * @param serverId 服务器 ID（可选）
     * @param keyword  关键词（可选）
     * @return 工具列表
     */
    @GetMapping
    public ApiResult<List<ToolRespVO>> tools(@RequestParam(required = false) String serverId,
                                             @RequestParam(required = false) String keyword) {
        Session session = RequestSupport.session();
        return ApiResult.ok(toolService.allTools(serverId, keyword, session.role()));
    }

    /**
     * 查询工具调用统计。
     *
     * @return 统计指标
     */
    @GetMapping("/stats")
    public ApiResult<ToolStatsRespVO> stats() {
        return ApiResult.ok(toolService.stats());
    }

    /**
     * 查询工具调用记录。
     *
     * @return 调用记录列表
     */
    @GetMapping("/invocations")
    public ApiResult<List<ToolInvocationRespVO>> invocations() {
        return ApiResult.ok(toolService.invocations());
    }

    /**
     * 查询待审批的工具调用。
     *
     * @return 待审批列表
     */
    @GetMapping("/approvals")
    public ApiResult<List<ToolApprovalRespVO>> approvals() {
        return ApiResult.ok(toolService.pending());
    }

    /**
     * 审批指定申请。
     *
     * @param id      申请 ID
     * @param body    可选请求体，approved 缺省 true
     * @param request 原始请求，用于获取客户端 IP
     * @return 审批后的工具执行结果
     */
    @PostMapping("/approvals/{id}/approve")
    public ApiResult<ToolResultVO> approve(@PathVariable String id,
                                           @RequestBody(required = false) ToolApproveReqVO body,
                                           HttpServletRequest request) {
        Session session = RequestSupport.session();
        boolean approved = body == null || body.approved() == null || body.approved();
        return ApiResult.ok(toolService.approve(id, approved, session.tenantId(), session.userName(),
                request.getRemoteAddr()));
    }

    /**
     * 启用/禁用指定工具。
     *
     * @param id      工具 ID
     * @param body    请求体，enabled 缺省 true
     * @param request 原始请求，用于获取客户端 IP
     * @return 更新后的工具
     */
    @PutMapping("/{id}/toggle")
    public ApiResult<ToolRespVO> toggle(@PathVariable String id, @RequestBody ToolToggleReqVO body,
                                        HttpServletRequest request) {
        Session session = RequestSupport.session();
        boolean enabled = body == null || body.enabled() == null || body.enabled();
        return ApiResult.ok(toolService.toggle(id, enabled, session.tenantId(), session.userName(),
                request.getRemoteAddr()));
    }

    /**
     * 控制台直连调用工具（用于调试）。
     *
     * @param id      工具 ID
     * @param body    可选请求体，args 为参数 Map，approved 缺省 false
     * @param request 原始请求，用于获取客户端 IP
     * @return 工具执行结果
     */
    @PostMapping("/{id}/invoke")
    public ApiResult<ToolResultVO> invoke(@PathVariable String id,
                                          @RequestBody(required = false) ToolInvokeReqVO body,
                                          HttpServletRequest request) {
        Session session = RequestSupport.session();
        Map<String, Object> args = body == null || body.args() == null ? Map.of() : body.args();
        boolean approved = body != null && Boolean.TRUE.equals(body.approved());
        return ApiResult.ok(toolService.invoke(session.tenantId(), session.role(), id, args,
                "console-" + System.nanoTime(), approved, session.userName(), request.getRemoteAddr()));
    }

    /**
     * 查询角色-工具权限矩阵。
     *
     * @return 权限配置
     */
    @GetMapping("/permissions")
    public ApiResult<ToolPermissionMatrixRespVO> permissions() {
        return ApiResult.ok(toolService.permissions());
    }

    /**
     * 设置某角色对某工具的访问权限。
     *
     * @param body 请求体，role 缺省 student、allowed 缺省 true
     * @return 空成功响应
     */
    @PutMapping("/permissions")
    public ApiResult<Void> setPermission(@RequestBody ToolPermissionReqVO body) {
        Session session = RequestSupport.session();
        String role = body == null || body.role() == null ? "student" : body.role();
        String toolName = body == null || body.toolName() == null ? "" : body.toolName();
        boolean allowed = body == null || body.allowed() == null || body.allowed();
        toolService.setPermission(role, toolName, allowed, session.tenantId(), session.userName());
        return ApiResult.ok();
    }
}
