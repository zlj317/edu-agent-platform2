package com.eduagent.module.agent.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.module.agent.controller.admin.vo.ToolApprovalRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolInvocationRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolPermissionMatrixRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolResultVO;
import com.eduagent.module.agent.controller.admin.vo.ToolServerRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolStatsRespVO;
import com.eduagent.module.agent.convert.ConvertSupport;
import com.eduagent.module.agent.convert.ToolConvert;
import com.eduagent.module.agent.dal.dataobject.ToolInfoDO;
import com.eduagent.module.agent.dal.dataobject.ToolInvocationDO;
import com.eduagent.module.agent.enums.ToolRoleEnum;
import com.eduagent.module.agent.manager.AgentToolManager;
import com.eduagent.module.agent.service.ToolService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * MCP 工具服务实现：工具元数据、权限与调用流水落 MySQL，调用计数累加 Redis。
 *
 * <p>关键规则与旧实现一致：按角色白名单做前置权限过滤；写操作必须经人工确认；
 * 调用流水保留最近 60 条；工具 24 小时调用量 = 数据库基础值 + Redis 累计增量。</p>
 */
@Service
public class ToolServiceImpl implements ToolService {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ToolServiceImpl.class);

    /** 通用时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 工具调用计数 Redis 键前缀。 */
    private static final String TOOL_CALLS_PREFIX = "eduagent:agent:tool:calls:";

    /** 默认调用来源。 */
    private static final String SOURCE_RUNTIME = "Agent 运行时";

    /** 调用流水保留上限。 */
    private static final int MAX_INVOCATIONS = 60;

    /** 工具管理器。 */
    private final AgentToolManager toolManager;

    /** Redis 模板。 */
    private final RedisTemplate<String, Object> redisTemplate;

    /** 待人工确认的写操作审批单：审批号 → 审批单（运行期临时队列）。 */
    private final Map<String, PendingApproval> pendingApprovals = new ConcurrentHashMap<>();

    /**
     * 构造函数，注入工具管理器与 Redis 模板。
     *
     * @param toolManager   工具管理器
     * @param redisTemplate Redis 模板
     */
    public ToolServiceImpl(AgentToolManager toolManager, RedisTemplate<String, Object> redisTemplate) {
        this.toolManager = toolManager;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 查询 MCP Server 列表：按 server_id 聚合工具行，统计工具数与调用量。
     *
     * @return Server 列表
     */
    @Override
    public List<ToolServerRespVO> servers() {
        Map<String, List<ToolInfoDO>> grouped = new LinkedHashMap<>();
        for (ToolInfoDO tool : toolManager.listTools()) {
            grouped.computeIfAbsent(tool.getServerId(), key -> new ArrayList<>()).add(tool);
        }
        return grouped.values().stream().map(this::toServer).toList();
    }

    /**
     * 查询工具清单。
     *
     * @param serverId 所属 Server ID
     * @param keyword  名称或描述关键词
     * @param role     当前角色
     * @return 工具列表
     */
    @Override
    public List<ToolRespVO> allTools(String serverId, String keyword, String role) {
        return toolManager.listTools().stream()
                .filter(t -> serverId == null || serverId.isBlank() || serverId.equals(t.getServerId()))
                .filter(t -> keyword == null || keyword.isBlank()
                        || String.valueOf(t.getName()).contains(keyword)
                        || String.valueOf(t.getDescription()).contains(keyword))
                .map(t -> toResp(t, role, true))
                .toList();
    }

    /**
     * 查询指定工具名集合对应的工具。
     *
     * @param toolNames 工具名集合
     * @param role      当前角色
     * @return 工具列表
     */
    @Override
    public List<ToolRespVO> toolsByNames(List<String> toolNames, String role) {
        if (toolNames == null || toolNames.isEmpty()) {
            return List.of();
        }
        return toolManager.listTools().stream()
                .filter(t -> toolNames.contains(t.getName()))
                .map(t -> toResp(t, role, true))
                .toList();
    }

    /**
     * 工具网关统计（数据库 + Redis 聚合）。
     *
     * @return 统计指标
     */
    @Override
    public ToolStatsRespVO stats() {
        List<ToolInfoDO> tools = toolManager.listTools();
        long total = tools.stream().mapToLong(t -> invocationsOf(t)).sum();
        double success = tools.stream()
                .mapToDouble(t -> t.getSuccessRate() == null ? 0.0 : t.getSuccessRate())
                .average().orElse(0);
        long enabled = tools.stream().filter(t -> Boolean.TRUE.equals(t.getEnabled())).count();
        long writeTools = tools.stream().filter(t -> Boolean.FALSE.equals(t.getReadOnly())).count();
        long servers = tools.stream().map(ToolInfoDO::getServerId).distinct().count();
        return new ToolStatsRespVO((int) servers, tools.size(), enabled, total,
                Math.round(success * 10) / 10.0, writeTools, pendingApprovals.size());
    }

    /**
     * 查询最近 60 条调用记录。
     *
     * @return 调用记录列表
     */
    @Override
    public List<ToolInvocationRespVO> invocations() {
        return toolManager.listRecentInvocations(MAX_INVOCATIONS).stream()
                .map(ToolConvert::toInvocationResp).toList();
    }

    /**
     * 查询待人工确认的写操作审批单。
     *
     * @return 审批单列表
     */
    @Override
    public List<ToolApprovalRespVO> pending() {
        return pendingApprovals.values().stream()
                .sorted(Comparator.comparing(PendingApproval::createdAt).reversed())
                .map(p -> new ToolApprovalRespVO(p.id(), p.toolName(), p.args(), p.actor(), p.role(),
                        p.createdAt()))
                .toList();
    }

    /**
     * 处理写操作审批：驳回只返回失败；通过则携带 approved=true 重新执行。
     *
     * @param approvalId 审批号
     * @param approved   是否通过
     * @param tenantId   租户 ID
     * @param actor      审批人
     * @param ip         来源 IP
     * @return 执行结果
     */
    @Override
    public ToolResultVO approve(String approvalId, boolean approved, String tenantId, String actor, String ip) {
        // remove 兼具“取出 + 删除”语义，保证同一审批单只能处理一次
        PendingApproval p = pendingApprovals.remove(approvalId);
        if (p == null) {
            throw new IllegalArgumentException("审批单不存在或已处理: " + approvalId);
        }
        if (!approved) {
            return new ToolResultVO(p.toolName(), false, false, "审批已驳回，操作未执行", null, 0);
        }
        return invoke(tenantId, p.role(), p.toolName(), p.args(), approvalId, true, actor, ip);
    }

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
    @Override
    public ToolRespVO toggle(String toolId, boolean enabled, String tenantId, String actor, String ip) {
        ToolInfoDO tool = toolManager.findById(toolId);
        if (tool == null) {
            throw new IllegalArgumentException("工具不存在: " + toolId);
        }
        tool.setEnabled(enabled);
        tool.setUpdater(actor);
        toolManager.update(tool);
        return toResp(tool, null, true);
    }

    /**
     * 调用工具：权限校验 → 写操作挂起审批 → 执行 → 记录流水与 Redis 计数。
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
    @Override
    public ToolResultVO invoke(String tenantId, String userRole, String toolName, Map<String, Object> args,
                               String idempotencyKey, boolean approved, String actor, String ip) {
        ToolInfoDO tool = toolManager.listTools().stream().filter(t -> toolName.equals(t.getName())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("工具不存在: " + toolName));
        Map<String, Object> safeArgs = args == null ? Map.of() : args;
        // 前置权限过滤：角色白名单不含该工具则直接拒绝
        List<String> roles = ConvertSupport.split(tool.getAllowedRoles());
        if (!roles.contains(userRole)) {
            recordInvocation(toolName, actor, "被拦截", "角色 " + userRole + " 无权调用", 0);
            return new ToolResultVO(toolName, false, false, "当前角色无权调用该工具（权限前置过滤已生效）",
                    null, 0);
        }
        // HITL：写操作且未审批时，生成审批单并返回“待确认”
        if (Boolean.TRUE.equals(tool.getRequiresApproval()) && !approved) {
            String pid = "APV-" + UUID.randomUUID().toString().substring(0, 8);
            pendingApprovals.put(pid, new PendingApproval(pid, toolName, safeArgs, tenantId, actor,
                    userRole, LocalDateTime.now().format(TS)));
            recordInvocation(toolName, actor, "待确认", "写操作等待人工确认，审批号 " + pid, 0);
            return new ToolResultVO(toolName, true, true,
                    "该工具为写操作，已提交人工确认（审批号 " + pid + "）", of("approvalId", pid), 0);
        }
        long start = System.currentTimeMillis();
        Execution result = execute(tenantId, userRole, toolName, safeArgs);
        long duration = result.durationMs() > 0 ? result.durationMs() : System.currentTimeMillis() - start;
        recordInvocation(toolName, actor, result.success() ? "成功" : "失败", result.summary(), duration);
        // 仅真实执行后累加调用计数，与旧实现口径一致
        incrementCalls(toolName);
        return new ToolResultVO(toolName, result.success(), false, result.summary(), result.data(), duration);
    }

    /**
     * 查询角色-工具权限矩阵。
     *
     * @return 权限矩阵
     */
    @Override
    public ToolPermissionMatrixRespVO permissions() {
        List<ToolInfoDO> tools = toolManager.listTools();
        List<ToolPermissionMatrixRespVO.RolePermission> roles = new ArrayList<>();
        for (ToolRoleEnum role : ToolRoleEnum.values()) {
            List<ToolPermissionMatrixRespVO.ToolAccess> accesses = tools.stream()
                    .map(t -> new ToolPermissionMatrixRespVO.ToolAccess(t.getName(), t.getDisplayName(),
                            ConvertSupport.split(t.getAllowedRoles()).contains(role.getCode())))
                    .toList();
            roles.add(new ToolPermissionMatrixRespVO.RolePermission(role.getCode(), role.getLabel(), accesses));
        }
        List<ToolPermissionMatrixRespVO.ToolPermission> toolItems = tools.stream()
                .map(t -> new ToolPermissionMatrixRespVO.ToolPermission(t.getName(), t.getDisplayName(),
                        t.getReadOnly(), t.getRequiresApproval()))
                .toList();
        return new ToolPermissionMatrixRespVO(roles, toolItems);
    }

    /**
     * 授予或收回某角色对某工具的调用权限并落库。
     *
     * @param role     角色
     * @param toolName 工具名
     * @param allowed  是否授予
     * @param tenantId 租户 ID
     * @param actor    操作人
     */
    @Override
    public void setPermission(String role, String toolName, boolean allowed, String tenantId, String actor) {
        ToolInfoDO tool = toolManager.findByName(toolName);
        if (tool == null) {
            throw new IllegalArgumentException("工具不存在: " + toolName);
        }
        List<String> roles = new ArrayList<>(ConvertSupport.split(tool.getAllowedRoles()));
        if (allowed) {
            if (!roles.contains(role)) {
                roles.add(role);
            }
        } else {
            roles.remove(role);
        }
        tool.setAllowedRoles(ConvertSupport.join(roles));
        tool.setUpdater(actor);
        toolManager.update(tool);
    }

    /**
     * 工具 DO → VO，并叠加 Redis 调用计数。
     *
     * @param tool      工具 DO
     * @param role      当前角色，可为 null
     * @param checkRole 是否需要输出 allowed 标记
     * @return 工具视图
     */
    private ToolRespVO toResp(ToolInfoDO tool, String role, boolean checkRole) {
        List<String> roles = ConvertSupport.split(tool.getAllowedRoles());
        Boolean allowed = checkRole && role != null && !role.isBlank() ? roles.contains(role) : null;
        return ToolConvert.toResp(tool, roles, invocationsOf(tool), allowed);
    }

    /**
     * 计算工具展示用调用量：数据库基础值 + Redis 增量。
     *
     * @param tool 工具 DO
     * @return 调用量
     */
    private long invocationsOf(ToolInfoDO tool) {
        long base = tool.getInvocations24h() == null ? 0L : tool.getInvocations24h();
        return base + redisCalls(tool.getId());
    }

    /**
     * 读取 Redis 中的工具调用计数。
     *
     * @param toolId 工具 ID
     * @return 计数；Redis 不可用时返回 0
     */
    private long redisCalls(String toolId) {
        try {
            Object value = redisTemplate.opsForValue().get(TOOL_CALLS_PREFIX + toolId);
            return value == null ? 0L : Long.parseLong(String.valueOf(value));
        } catch (Exception e) {
            log.warn("读取工具调用计数失败，按 0 处理：toolId={}, error={}", toolId, e.getMessage());
            return 0L;
        }
    }

    /**
     * 累加 Redis 中的工具调用计数。
     *
     * @param toolId 工具 ID
     */
    private void incrementCalls(String toolId) {
        try {
            redisTemplate.opsForValue().increment(TOOL_CALLS_PREFIX + toolId);
        } catch (Exception e) {
            log.warn("累加工具调用计数失败：toolId={}, error={}", toolId, e.getMessage());
        }
    }

    /**
     * Server 聚合：工具数、调用量、成功率由工具行计算，其余元数据取 Server 首行。
     *
     * @param group 同一 Server 下的工具列表
     * @return Server 视图
     */
    private ToolServerRespVO toServer(List<ToolInfoDO> group) {
        ToolInfoDO first = group.get(0);
        long invocations = group.stream().mapToLong(this::invocationsOf).sum();
        double success = group.stream()
                .mapToDouble(t -> t.getSuccessRate() == null ? 0.0 : t.getSuccessRate())
                .average().orElse(0);
        List<ToolServerRespVO.ToolBrief> tools = group.stream()
                .map(t -> new ToolServerRespVO.ToolBrief(t.getName(), t.getDisplayName(), t.getReadOnly(),
                        t.getEnabled()))
                .toList();
        return new ToolServerRespVO(first.getServerId(), first.getServerName(), first.getServerType(),
                first.getServerTransport(), first.getServerVersion(), first.getServerUrl(),
                first.getServerStatus(), group.size(), invocations,
                Math.round(success * 10) / 10.0, first.getServerLatencyP95(), first.getServerOwner(),
                first.getServerUpdatedAt(), first.getServerDescription(), tools);
    }

    /**
     * 写入一条工具调用流水。
     *
     * @param toolName 工具名
     * @param actor    调用人
     * @param status   结果状态
     * @param summary  结果摘要
     * @param duration 耗时（毫秒）
     */
    private void recordInvocation(String toolName, String actor, String status, String summary, long duration) {
        ToolInvocationDO invocation = new ToolInvocationDO();
        invocation.setId(Ids.of("INV"));
        invocation.setToolId(toolName);
        invocation.setToolName(toolName);
        invocation.setActor(actor);
        invocation.setStatus(status);
        invocation.setDurationMs(duration);
        invocation.setSummary(summary);
        invocation.setSource(SOURCE_RUNTIME);
        invocation.setCreatedAt(LocalDateTime.now().format(TS));
        toolManager.insertInvocation(invocation);
    }

    /**
     * 工具真实执行逻辑（演示环境返回结构化模拟数据）。
     *
     * @param tenantId 租户 ID
     * @param userRole 调用角色
     * @param toolName 工具名
     * @param args     调用参数
     * @return 执行结果
     */
    private Execution execute(String tenantId, String userRole, String toolName, Map<String, Object> args) {
        return switch (toolName) {
            case "simulation.get_device_state" -> new Execution(true,
                    "设备 " + args.getOrDefault("deviceId", "DCS-301") + " 当前处于故障停机状态",
                    of("experimentId", args.getOrDefault("experimentId", "EXP-20261128-014"),
                            "deviceId", args.getOrDefault("deviceId", "DCS-301"),
                            "status", "FAULT", "faultCode", "AL.32", "voltage", 24.1,
                            "speed", 0, "temperature", 42.6, "loadRate", 118,
                            "lastResetAt", "2026-11-28 14:02:18",
                            "hint", "过载保护动作，检查机械卡滞并等待散热后复位"), 186);
            case "simulation.get_fault_code" -> new Execution(true, "AL.32 表示驱动器过载保护",
                    of("code", args.getOrDefault("code", "AL.32"), "name", "过载保护动作",
                            "cause", "负载卡滞、电流不平衡或散热不良",
                            "actions", list("断开使能并检查机械卡滞", "测量三相电流是否平衡",
                                    "确认散热风扇正常运转", "等待 5 分钟后长按 RESET 清除报警"),
                            "risk", "高"), 92);
            case "simulation.reset_device" -> new Execution(true,
                    "设备 " + args.getOrDefault("deviceId", "DCS-301") + " 已完成复位，回零成功",
                    of("deviceId", args.getOrDefault("deviceId", "DCS-301"), "result", "RESET_OK",
                            "zeroSpeed", "180 mm/min", "operator", userRole, "approved", true,
                            "finishedAt", LocalDateTime.now().format(TS)), 420);
            case "academic.query_attendance" -> new Execution(true,
                    "机电 2301 班实训课出勤率 94.2%，高于年级平均 2.1 个百分点",
                    of("course", "机电一体化实训", "classId", args.getOrDefault("classId", "J2301"),
                            "attendanceRate", 94.2, "sessions", 32, "present", 30, "late", 1, "absent", 1,
                            "trend", list(92.1, 93.4, 94.8, 93.9, 95.2, 94.2),
                            "absentStudents", list(of("name", "张一鸣", "times", 1, "reason", "病假"))),
                    312);
            case "academic.query_grade" -> new Execution(true, "实训成绩已按组织权限过滤返回",
                    of("student", "林晓", "course", "机电一体化实训", "score", 86,
                            "breakdown", list(of("item", "过程性考核", "score", 34, "max", 40),
                                    of("item", "操作考核", "score", 35, "max", 40),
                                    of("item", "实训报告", "score", 17, "max", 20)),
                            "rank", 12, "total", 46), 280);
            case "exam.generate_items" -> new Execution(true,
                    "已按大纲生成 5 道实训考核题（2 道客观题、3 道操作题）",
                    of("course", args.getOrDefault("courseId", "C-1024"), "count", 5,
                            "difficulty", args.getOrDefault("difficulty", "中等"),
                            "items", list(
                                    of("type", "单选题", "stem", "伺服驱动器显示 AL.32 时应首先检查？",
                                            "options", list("急停回路", "机械卡滞与负载", "通信电缆", "电源相序"),
                                            "answer", "B", "points", 5, "difficulty", "易"),
                                    of("type", "判断题", "stem", "回零速度越高，原点定位越准确。",
                                            "answer", "错误", "points", 5, "difficulty", "易"),
                                    of("type", "操作题", "stem", "完成 DCS 温控回路 PID 参数整定并记录超调量。",
                                            "answer", "按先比例、再积分、后微分顺序整定，超调量 ≤15%",
                                            "points", 20, "difficulty", "中"),
                                    of("type", "操作题", "stem", "完成数控机床对刀并输入刀补，验证首件尺寸。",
                                            "answer", "端面与轴对刀误差 ≤0.02 mm", "points", 20, "difficulty", "中"),
                                    of("type", "简答题", "stem", "简述编码器屏蔽层单端接地的原因。",
                                            "answer", "避免形成地环路，抑制共模干扰与位置反馈跳变",
                                            "points", 10, "difficulty", "难"))), 640);
            case "exam.grade_answer" -> new Execution(true, "主观题评分完成，总分 86 / 100",
                    of("rubric", args.getOrDefault("rubricId", "R-edu-01"), "score", 86,
                            "level", "良好", "items", list(
                                    of("item", "操作顺序", "score", 24, "max", 30, "comment", "步骤完整，回零前未确认安全门状态"),
                                    of("item", "关键点覆盖", "score", 28, "max", 30, "comment", "故障树分析到位"),
                                    of("item", "数据记录", "score", 18, "max", 20, "comment", "记录完整"),
                                    of("item", "安全规范", "score", 16, "max", 20, "comment", "缺少连续三次失败后的停机说明")),
                            "needTeacherConfirm", true), 880);
            case "student.get_profile" -> new Execution(true, "已读取学生画像",
                    of("name", "林晓", "class", "机电 2301", "mastery", 78.4,
                            "preference", "偏好步骤化讲解与图示",
                            "weakPoints", list("编码器信号", "PID 参数整定", "刀补方向"),
                            "goal", "通过中级电工证"), 110);
            case "ops.create_ticket" -> new Execution(true, "工单创建成功，已通知值班人员",
                    of("ticketId", "WO-20261128-03", "deviceId", args.getOrDefault("deviceId", "DCS-301"),
                            "priority", "中", "assignee", "仿真平台组 · 王工", "status", "待处理"), 980);
            // 知识模块尚未迁移，knowledge.* 工具暂由知识模块提供能力
            case "knowledge.search", "knowledge.get_document" ->
                    new Execution(false, "知识库模块尚未迁移，工具暂不可用", null, 0);
            default -> new Execution(false, "工具未实现", null, 0);
        };
    }

    /**
     * 工具执行结果内部载体。
     *
     * @param success    是否成功
     * @param summary    结果摘要
     * @param data       结构化数据
     * @param durationMs 模拟耗时
     */
    private record Execution(boolean success, String summary, Object data, long durationMs) {
    }

    /**
     * 待人工确认的写操作审批单。
     *
     * @param id        审批号
     * @param toolName  待执行工具名
     * @param args      调用参数快照
     * @param tenantId  发起租户
     * @param actor     发起人
     * @param role      发起人角色
     * @param createdAt 申请时间
     */
    private record PendingApproval(String id, String toolName, Map<String, Object> args, String tenantId,
                                   String actor, String role, String createdAt) {
    }
}
