package com.eduagent.kernel.tool;

import com.eduagent.common.Ids;
import com.eduagent.kernel.rag.KnowledgeService;
import com.eduagent.spi.core.ToolProvider;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.model.RetrievedChunk;
import com.eduagent.spi.model.ToolResult;
import com.eduagent.spi.model.ToolSpec;
import com.eduagent.spi.port.AuditPort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * MCP 工具注册与工具网关：工具发现、权限前置过滤、幂等、HITL 写操作确认、调用审计。
 * <p>
 * 在平台中的位置：Agent 的工具能力中枢，实现 SPI 的 {@link ToolProvider}。
 * ChatService 在计划需要工具时调用 {@link #invoke}，并据 {@link ToolResult#pendingApproval()}
 * 决定是否提示“待人工确认”；控制台通过权限矩阵与待审批列表完成治理。
 * 依赖：{@link AuditPort} 记录每次调用/审批/权限变更，{@link KnowledgeService} 承接知识检索类工具。
 * 关键规则：按角色白名单做前置权限过滤；写操作（requiresApproval=true）必须经
 * {@link #approve} 二次确认后才真正执行；调用流水只保留最近 60 条。
 */
@Service
public class ToolRegistryService implements ToolProvider {

    /** 通用时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 待人工确认的写操作审批单。
     *
     * @param id        审批号，形如 {@code APV-xxxxxxxx}
     * @param toolName  待执行的工具名
     * @param args      调用参数快照
     * @param tenantId  发起租户
     * @param actor     发起人
     * @param role      发起人角色（审批通过后按该角色重新鉴权执行）
     * @param createdAt 申请时间
     */
    public record Pending(String id, String toolName, Map<String, Object> args, String tenantId,
                          String actor, String role, String createdAt) {
    }

    private final AuditPort auditPort;
    private final KnowledgeService knowledgeService;

    /** MCP Server 列表：记录传输方式、版本、健康状态与延迟。 */
    private final List<Map<String, Object>> servers = new ArrayList<>();
    /** 工具注册表：含分类、读写属性、是否需审批、允许角色与调用统计。 */
    private final List<Map<String, Object>> tools = new ArrayList<>();
    /** 角色 → 允许调用的工具名集合：权限前置过滤的唯一依据。 */
    private final Map<String, Set<String>> permissions = new LinkedHashMap<>();
    /** 最近调用流水（最新在前），容量上限 60 条。 */
    private final List<Map<String, Object>> invocations = new ArrayList<>();
    /** 待审批写操作：审批号 → 审批单；并发容器保证多线程审批安全。 */
    private final Map<String, Pending> pendingApprovals = new ConcurrentHashMap<>();

    /**
     * 构造工具网关。
     *
     * @param auditPort        审计端口
     * @param knowledgeService 知识服务，供 knowledge.* 工具直接复用检索能力
     */
    public ToolRegistryService(AuditPort auditPort, KnowledgeService knowledgeService) {
        this.auditPort = auditPort;
        this.knowledgeService = knowledgeService;
    }

    /**
     * 启动时装载演示数据：5 个 MCP Server、12 个工具、4 类角色权限与调用流水样例。
     */
    @PostConstruct
    public void init() {
        // MCP Server：覆盖原生 MCP、HTTP 零代码适配等接入形态，MCP-OPS 处于降级用于演示告警
        servers.add(of("id", "MCP-SIM", "name", "仿真设备网关", "type", "原生 MCP Server",
                "transport", "SSE", "version", "v2.4.1", "url", "https://mcp.edu.internal/simulation",
                "status", "健康", "toolCount", 3, "invocations24h", 12840, "successRate", 99.6,
                "latencyP95", 186, "owner", "仿真平台组", "updatedAt", "2026-11-27 18:00",
                "description", "对接虚拟仿真平台，读取设备实时状态与故障码，执行受控复位。"));
        servers.add(of("id", "MCP-ACADEMIC", "name", "教务系统适配器", "type", "HTTP → MCP 零代码",
                "transport", "Streamable HTTP", "version", "v1.8.0", "url", "https://mcp.edu.internal/academic",
                "status", "健康", "toolCount", 2, "invocations24h", 4280, "successRate", 99.1,
                "latencyP95", 320, "owner", "教务信息科", "updatedAt", "2026-11-26 09:30",
                "description", "通过配置化映射将既有教务 HTTP API 转为 MCP 工具，存量系统零改造。"));
        servers.add(of("id", "MCP-EXAM", "name", "题库与评分服务", "type", "原生 MCP Server",
                "transport", "SSE", "version", "v3.1.2", "url", "https://mcp.edu.internal/exam",
                "status", "健康", "toolCount", 2, "invocations24h", 2160, "successRate", 98.4,
                "latencyP95", 640, "owner", "题库中心", "updatedAt", "2026-11-25 14:20",
                "description", "按大纲生成试题、按 Rubric 对主观题分项评分，写操作需教师确认。"));
        servers.add(of("id", "MCP-KB", "name", "知识检索服务", "type", "原生 MCP Server",
                "transport", "Streaming HTTP", "version", "v2.0.6", "url", "https://mcp.edu.internal/knowledge",
                "status", "健康", "toolCount", 2, "invocations24h", 24680, "successRate", 99.9,
                "latencyP95", 96, "owner", "知识工程组", "updatedAt", "2026-11-28 08:10",
                "description", "混合检索与原文读取，支持知识库版本过滤与引用元数据。"));
        servers.add(of("id", "MCP-OPS", "name", "运维工单", "type", "HTTP → MCP 零代码",
                "transport", "Streamable HTTP", "version", "v1.2.0", "url", "https://mcp.edu.internal/ops",
                "status", "降级", "toolCount", 1, "invocations24h", 86, "successRate", 96.5,
                "latencyP95", 1180, "owner", "运维中心", "updatedAt", "2026-11-28 10:40",
                "description", "设备故障报修与工单创建，依赖的 OA 系统响应偏慢。"));

        // 工具注册：readOnly=false 的工具一律 requiresApproval=true，体现“写操作必须人工确认”
        tool("simulation.get_device_state", "simulation.get_device_state", "读取设备实时状态", "simulation",
                "读取虚拟仿真实验中指定设备的实时状态（电压、转速、温度、故障码），用于判断学生操作是否正确。",
                "MCP-SIM", "仿真设备网关", true, false,
                List.of("student", "teacher", "operator", "admin"), 12480, 99.6, 186,
                "{\"type\":\"object\",\"properties\":{\"experimentId\":{\"type\":\"string\"},\"deviceId\":{\"type\":\"string\"}},\"required\":[\"experimentId\",\"deviceId\"]}");
        tool("simulation.get_fault_code", "simulation.get_fault_code", "查询故障码释义", "simulation",
                "根据驱动器或设备返回的故障代码查询原因与处理建议，例如 AL.32、E-021。",
                "MCP-SIM", "仿真设备网关", true, false,
                List.of("student", "teacher", "operator", "admin"), 8640, 99.8, 92,
                "{\"type\":\"object\",\"properties\":{\"code\":{\"type\":\"string\"}},\"required\":[\"code\"]}");
        tool("simulation.reset_device", "simulation.reset_device", "复位仿真设备", "simulation",
                "对指定设备执行受控复位。属于写操作，必须经教师或运维人工确认后执行。",
                "MCP-SIM", "仿真设备网关", false, true,
                List.of("teacher", "operator", "admin"), 1260, 98.2, 420,
                "{\"type\":\"object\",\"properties\":{\"experimentId\":{\"type\":\"string\"},\"deviceId\":{\"type\":\"string\"},\"reason\":{\"type\":\"string\"}},\"required\":[\"experimentId\",\"deviceId\"]}");
        tool("academic.query_attendance", "academic.query_attendance", "查询实训课出勤", "academic",
                "查询指定课程或班级的实训课出勤率、缺勤名单与趋势，数据按组织权限过滤。",
                "MCP-ACADEMIC", "教务系统适配器", true, false,
                List.of("teacher", "operator", "admin"), 3820, 99.1, 320,
                "{\"type\":\"object\",\"properties\":{\"courseId\":{\"type\":\"string\"},\"classId\":{\"type\":\"string\"}},\"required\":[\"courseId\"]}");
        tool("academic.query_grade", "academic.query_grade", "查询实训成绩", "academic",
                "查询学生实训课程成绩构成与排名，仅教师与教务可查看他人成绩。",
                "MCP-ACADEMIC", "教务系统适配器", true, false,
                List.of("teacher", "operator", "admin"), 1460, 99.4, 280,
                "{\"type\":\"object\",\"properties\":{\"studentId\":{\"type\":\"string\"},\"courseId\":{\"type\":\"string\"}},\"required\":[\"studentId\"]}");
        tool("exam.generate_items", "exam.generate_items", "生成实训试题", "exam",
                "按教学大纲与难度分布批量生成客观题与操作题，返回题干、答案与评分要点。",
                "MCP-EXAM", "题库与评分服务", false, true,
                List.of("teacher", "operator", "admin"), 1620, 98.4, 640,
                "{\"type\":\"object\",\"properties\":{\"courseId\":{\"type\":\"string\"},\"count\":{\"type\":\"integer\"},\"difficulty\":{\"type\":\"string\"}},\"required\":[\"courseId\",\"count\"]}");
        tool("exam.grade_answer", "exam.grade_answer", "主观题评分", "exam",
                "依据评分量表对主观题分项评分并生成评语，结果写入成绩系统前需教师确认。",
                "MCP-EXAM", "题库与评分服务", false, true,
                List.of("teacher", "operator", "admin"), 540, 97.8, 880,
                "{\"type\":\"object\",\"properties\":{\"rubricId\":{\"type\":\"string\"},\"answer\":{\"type\":\"string\"}},\"required\":[\"rubricId\",\"answer\"]}");
        tool("knowledge.search", "knowledge.search", "知识库混合检索", "knowledge",
                "在指定知识库中执行向量 + BM25 混合检索，返回带页码与标题路径的引用片段。",
                "MCP-KB", "知识检索服务", true, false,
                List.of("student", "teacher", "operator", "admin"), 24680, 99.9, 96,
                "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"},\"kbIds\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"topK\":{\"type\":\"integer\"}},\"required\":[\"query\"]}");
        tool("knowledge.get_document", "knowledge.get_document", "读取文档原文", "knowledge",
                "按文档 ID 返回原文分块与页码，用于引用跳转与浏览器内预览。",
                "MCP-KB", "知识检索服务", true, false,
                List.of("student", "teacher", "operator", "admin"), 5680, 99.9, 74,
                "{\"type\":\"object\",\"properties\":{\"docId\":{\"type\":\"string\"}},\"required\":[\"docId\"]}");
        tool("student.get_profile", "student.get_profile", "读取学生画像", "student",
                "读取当前学生的课程、薄弱知识点与学习偏好，用于个性化讲解。",
                "MCP-ACADEMIC", "教务系统适配器", true, false,
                List.of("student", "teacher", "operator", "admin"), 6420, 99.7, 110,
                "{\"type\":\"object\",\"properties\":{\"studentId\":{\"type\":\"string\"}}}");
        tool("ops.create_ticket", "ops.create_ticket", "创建设备报修工单", "ops",
                "为故障设备创建运维工单并通知值班人员，属于写操作，需人工确认。",
                "MCP-OPS", "运维工单", false, true,
                List.of("teacher", "operator", "admin"), 86, 96.5, 1180,
                "{\"type\":\"object\",\"properties\":{\"deviceId\":{\"type\":\"string\"},\"description\":{\"type\":\"string\"}},\"required\":[\"deviceId\"]}");

        // 角色权限：学生只读；教师可读写但不含运维专属；运营与管理员拥有全部工具
        permissions.put("student", new HashSet<>(List.of("knowledge.search", "knowledge.get_document",
                "student.get_profile", "simulation.get_device_state", "simulation.get_fault_code")));
        permissions.put("teacher", new HashSet<>(List.of("knowledge.search", "knowledge.get_document",
                "student.get_profile", "simulation.get_device_state", "simulation.get_fault_code",
                "simulation.reset_device", "academic.query_attendance", "academic.query_grade",
                "exam.generate_items", "exam.grade_answer", "ops.create_ticket")));
        permissions.put("operator", new HashSet<>(allToolNames()));
        permissions.put("admin", new HashSet<>(allToolNames()));

        // 预置调用流水，包含成功 / 待确认 / 被拦截三种结果，便于演示
        seedInvocations();
    }

    /**
     * 注册一个工具。
     *
     * @param id               工具 ID（与 name 一致）
     * @param name             工具名，也是调用标识
     * @param displayName      中文展示名
     * @param category         分类（simulation / academic / exam / knowledge / student / ops）
     * @param description      语义描述，供模型选择工具时理解用途
     * @param serverId         所属 MCP Server ID
     * @param serverName       所属 MCP Server 名称
     * @param readOnly         是否只读
     * @param requiresApproval 是否需要人工审批（写操作）
     * @param allowedRoles     允许调用的角色（仅作展示，实际以 permissions 为准）
     * @param invocations24h   近 24 小时调用量
     * @param successRate      成功率（%）
     * @param avgLatencyMs     平均延迟（毫秒）
     * @param inputSchema      入参 JSON Schema
     */
    private void tool(String id, String name, String displayName, String category, String description,
                      String serverId, String serverName, boolean readOnly, boolean requiresApproval,
                      List<String> allowedRoles, long invocations24h, double successRate, long avgLatencyMs,
                      String inputSchema) {
        tools.add(of("id", id, "name", name, "displayName", displayName, "category", category,
                "description", description, "serverId", serverId, "serverName", serverName,
                "readOnly", readOnly, "requiresApproval", requiresApproval, "enabled", true,
                "allowedRoles", allowedRoles, "invocations24h", invocations24h, "successRate", successRate,
                "avgLatencyMs", avgLatencyMs, "version", "v1.3.0", "inputSchema", inputSchema,
                "updatedAt", "2026-11-27 12:00"));
    }

    /**
     * 收集当前注册的全部工具名。
     *
     * @return 工具名列表
     */
    private List<String> allToolNames() {
        return tools.stream().map(t -> String.valueOf(t.get("name"))).toList();
    }

    /**
     * 预置调用流水样例：每行依次为 工具名、调用人、结果、耗时（ms）、摘要。
     */
    private void seedInvocations() {
        String[][] rows = {
                {"simulation.get_device_state", "陈立", "成功", "186", "DCS-301 状态读取：转速 0，故障码 AL.32"},
                {"knowledge.search", "林晓", "成功", "94", "查询“伺服电机复位失败”，命中 5 条"},
                {"academic.query_attendance", "陈立", "成功", "312", "机电 2301 出勤率 94.2%"},
                {"exam.grade_answer", "周敏", "待确认", "0", "等待教师确认评分结果"},
                {"simulation.reset_device", "林晓", "被拦截", "12", "学生角色无写操作权限"},
                {"knowledge.get_document", "林晓", "成功", "66", "打开《伺服电机复位故障排查手册》"},
                {"student.get_profile", "林晓", "成功", "108", "读取画像：薄弱点 编码器信号"},
                {"ops.create_ticket", "陈立", "成功", "980", "工单 WO-20261128-01 已创建"}
        };
        LocalDateTime now = LocalDateTime.now();
        // 按索引递增时间（每条间隔 7 分钟），最旧的记录排在列表尾部
        for (int i = 0; i < rows.length; i++) {
            Map<String, Object> inv = of("id", "INV-" + (1000 + i), "toolId", rows[i][0],
                    "toolName", rows[i][0], "actor", rows[i][1], "status", rows[i][2],
                    "durationMs", Integer.parseInt(rows[i][3]), "summary", rows[i][4],
                    "createdAt", now.minusMinutes(i * 7L).format(TS), "source", i % 2 == 0 ? "Agent 运行时" : "控制台调试");
            invocations.add(inv);
        }
    }

    // ---------------------------------------------------------------- ports

    /**
     * SPI 发现接口：返回给定角色集合可用的工具规格。
     *
     * @param tenantId 租户 ID（演示实现未使用）
     * @param roles    调用方角色集合，取并集后与工具白名单求交
     * @return 启用且被任一角色授权的工具规格列表
     */
    @Override
    public List<ToolSpec> listTools(String tenantId, List<String> roles) {
        Set<String> allow = new HashSet<>();
        for (String role : roles) {
            allow.addAll(permissions.getOrDefault(role, Set.of()));
        }
        return tools.stream()
                .filter(t -> Boolean.TRUE.equals(t.get("enabled")))
                .filter(t -> allow.contains(String.valueOf(t.get("name"))))
                .map(this::toSpec)
                .toList();
    }

    /**
     * 控制台工具列表：按 Server、关键词过滤，并可附加“当前角色是否可用”标记。
     *
     * @param serverId 所属 Server ID，空表示不过滤
     * @param keyword  名称或描述关键词，空表示不过滤
     * @param role     角色；非空时每个工具增加 allowed 字段
     * @return 工具视图列表
     */
    public List<Map<String, Object>> allTools(String serverId, String keyword, String role) {
        return tools.stream()
                .filter(t -> serverId == null || serverId.isBlank() || serverId.equals(t.get("serverId")))
                .filter(t -> keyword == null || keyword.isBlank()
                        || String.valueOf(t.get("name")).contains(keyword)
                        || String.valueOf(t.get("description")).contains(keyword))
                .map(t -> {
                    Map<String, Object> copy = new LinkedHashMap<>(t);
                    if (role != null && !role.isBlank()) {
                        copy.put("allowed", permissions.getOrDefault(role, Set.of()).contains(t.get("name")));
                    }
                    return copy;
                })
                .toList();
    }

    /**
     * 控制台 Server 列表：每个 Server 附带其下工具的简表。
     *
     * @return Server 视图列表
     */
    public List<Map<String, Object>> servers() {
        return servers.stream().map(s -> {
            Map<String, Object> copy = new LinkedHashMap<>(s);
            copy.put("tools", tools.stream().filter(t -> s.get("id").equals(t.get("serverId")))
                    .map(t -> of("name", t.get("name"), "displayName", t.get("displayName"),
                            "readOnly", t.get("readOnly"), "enabled", t.get("enabled")))
                    .toList());
            return copy;
        }).toList();
    }

    /**
     * SPI 简化调用入口：以系统身份、非审批模式调用工具。
     *
     * @param tenantId       租户 ID
     * @param userRole       调用角色，用于权限前置过滤
     * @param toolName       工具名
     * @param args           调用参数
     * @param idempotencyKey 幂等键
     * @return 工具执行结果
     */
    @Override
    public ToolResult invoke(String tenantId, String userRole, String toolName, Map<String, Object> args,
                             String idempotencyKey) {
        return invoke(tenantId, userRole, toolName, args, idempotencyKey, false, "系统", "127.0.0.1");
    }

    /**
     * 完整工具调用流程：权限校验 → 写操作挂起审批 → 真实执行 → 记录流水与审计。
     *
     * @param tenantId       租户 ID
     * @param userRole       调用角色
     * @param toolName       工具名
     * @param args           调用参数，可为 null
     * @param idempotencyKey 幂等键（当前实现仅记录，未做去重）
     * @param approved       是否已获人工审批（审批通过后为 true）
     * @param actor          调用人
     * @param ip             调用来源 IP
     * @return 工具执行结果；无权限时返回失败，写操作未审批时返回 pendingApproval=true
     * @throws IllegalArgumentException 工具不存在时抛出
     */
    public ToolResult invoke(String tenantId, String userRole, String toolName, Map<String, Object> args,
                             String idempotencyKey, boolean approved, String actor, String ip) {
        long start = System.currentTimeMillis();
        Map<String, Object> tool = tools.stream().filter(t -> toolName.equals(t.get("name"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("工具不存在: " + toolName));
        // 前置权限过滤：角色白名单不含该工具则直接拒绝，不进入执行分支
        boolean allowed = permissions.getOrDefault(userRole, Set.of()).contains(toolName);
        if (!allowed) {
            record(tenantId, actor, toolName, "被拦截", "角色 " + userRole + " 无权调用", 0, ip);
            return ToolResult.fail(toolName, "当前角色无权调用该工具（权限前置过滤已生效）");
        }
        // HITL：写操作且未审批时，生成审批单并返回“待确认”，不执行真实逻辑
        boolean requiresApproval = Boolean.TRUE.equals(tool.get("requiresApproval"));
        if (requiresApproval && !approved) {
            String pid = "APV-" + UUID.randomUUID().toString().substring(0, 8);
            pendingApprovals.put(pid, new Pending(pid, toolName, args == null ? Map.of() : args,
                    tenantId, actor, userRole, LocalDateTime.now().format(TS)));
            record(tenantId, actor, toolName, "待确认", "写操作等待人工确认，审批号 " + pid, 0, ip);
            return new ToolResult(toolName, true, true,
                    "该工具为写操作，已提交人工确认（审批号 " + pid + "）", of("approvalId", pid), 0);
        }
        // 执行真实逻辑（演示为内存模拟数据）
        ToolResult result = execute(tenantId, userRole, toolName, args == null ? Map.of() : args);
        long duration = System.currentTimeMillis() - start;
        // 调用流水插到队首，并裁剪到 60 条
        invocations.add(0, of("id", Ids.of("INV"), "toolId", toolName, "toolName", toolName,
                "actor", actor, "status", result.success() ? "成功" : "失败",
                "durationMs", duration, "summary", result.summary(),
                "createdAt", LocalDateTime.now().format(TS), "source", "Agent 运行时"));
        while (invocations.size() > 60) {
            invocations.remove(invocations.size() - 1);
        }
        // 累计工具的 24 小时调用量，供 Dashboard 排序展示
        Map<String, Object> stat = tool;
        stat.put("invocations24h", ((Number) stat.get("invocations24h")).longValue() + 1);
        record(tenantId, actor, toolName, result.success() ? "成功" : "失败", result.summary(), duration, ip);
        return new ToolResult(toolName, result.success(), false, result.summary(), result.data(), duration);
    }

    /**
     * 处理写操作审批：驳回则只记审计；通过则携带 approved=true 重新执行原调用。
     *
     * @param approvalId 审批号
     * @param approved   是否通过
     * @param tenantId   租户 ID
     * @param actor      审批人
     * @param ip         审批来源 IP
     * @return 执行结果；驳回时返回失败结果
     * @throws IllegalArgumentException 审批单不存在或已处理时抛出
     */
    public ToolResult approve(String approvalId, boolean approved, String tenantId, String actor, String ip) {
        // remove 兼具“取出 + 删除”语义，保证同一审批单只能处理一次
        Pending p = pendingApprovals.remove(approvalId);
        if (p == null) {
            throw new IllegalArgumentException("审批单不存在或已处理: " + approvalId);
        }
        if (!approved) {
            auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, p.role(), "TOOL_REJECT",
                    "tool", p.toolName(), "驳回写操作审批 " + approvalId, ip, "成功",
                    LocalDateTime.now().format(TS)));
            return ToolResult.fail(p.toolName(), "审批已驳回，操作未执行");
        }
        return invoke(tenantId, p.role(), p.toolName(), p.args(), approvalId, true, actor, ip);
    }

    /**
     * 工具真实执行逻辑（演示环境以内存模拟数据返回）。
     *
     * @param tenantId 租户 ID
     * @param userRole 调用角色
     * @param toolName 工具名
     * @param args     调用参数
     * @return 工具结果；未知工具返回失败
     */
    private ToolResult execute(String tenantId, String userRole, String toolName, Map<String, Object> args) {
        return switch (toolName) {
            case "simulation.get_device_state" -> ToolResult.ok(toolName,
                    "设备 " + args.getOrDefault("deviceId", "DCS-301") + " 当前处于故障停机状态",
                    of("experimentId", args.getOrDefault("experimentId", "EXP-20261128-014"),
                            "deviceId", args.getOrDefault("deviceId", "DCS-301"),
                            "status", "FAULT", "faultCode", "AL.32", "voltage", 24.1,
                            "speed", 0, "temperature", 42.6, "loadRate", 118,
                            "lastResetAt", "2026-11-28 14:02:18",
                            "hint", "过载保护动作，检查机械卡滞并等待散热后复位"), 186);
            case "simulation.get_fault_code" -> ToolResult.ok(toolName, "AL.32 表示驱动器过载保护",
                    of("code", args.getOrDefault("code", "AL.32"), "name", "过载保护动作",
                            "cause", "负载卡滞、电流不平衡或散热不良",
                            "actions", list("断开使能并检查机械卡滞", "测量三相电流是否平衡",
                                    "确认散热风扇正常运转", "等待 5 分钟后长按 RESET 清除报警"),
                            "risk", "高"), 92);
            case "simulation.reset_device" -> ToolResult.ok(toolName,
                    "设备 " + args.getOrDefault("deviceId", "DCS-301") + " 已完成复位，回零成功",
                    of("deviceId", args.getOrDefault("deviceId", "DCS-301"), "result", "RESET_OK",
                            "zeroSpeed", "180 mm/min", "operator", userRole, "approved", true,
                            "finishedAt", LocalDateTime.now().format(TS)), 420);
            case "academic.query_attendance" -> ToolResult.ok(toolName,
                    "机电 2301 班实训课出勤率 94.2%，高于年级平均 2.1 个百分点",
                    of("course", "机电一体化实训", "classId", args.getOrDefault("classId", "J2301"),
                            "attendanceRate", 94.2, "sessions", 32, "present", 30, "late", 1, "absent", 1,
                            "trend", list(92.1, 93.4, 94.8, 93.9, 95.2, 94.2),
                            "absentStudents", list(of("name", "张一鸣", "times", 1, "reason", "病假"))),
                    312);
            case "academic.query_grade" -> ToolResult.ok(toolName, "实训成绩已按组织权限过滤返回",
                    of("student", "林晓", "course", "机电一体化实训", "score", 86,
                            "breakdown", list(of("item", "过程性考核", "score", 34, "max", 40),
                                    of("item", "操作考核", "score", 35, "max", 40),
                                    of("item", "实训报告", "score", 17, "max", 20)),
                            "rank", 12, "total", 46), 280);
            case "exam.generate_items" -> ToolResult.ok(toolName,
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
            case "exam.grade_answer" -> ToolResult.ok(toolName, "主观题评分完成，总分 86 / 100",
                    of("rubric", args.getOrDefault("rubricId", "R-edu-01"), "score", 86,
                            "level", "良好", "items", list(
                                    of("item", "操作顺序", "score", 24, "max", 30, "comment", "步骤完整，回零前未确认安全门状态"),
                                    of("item", "关键点覆盖", "score", 28, "max", 30, "comment", "故障树分析到位"),
                                    of("item", "数据记录", "score", 18, "max", 20, "comment", "记录完整"),
                                    of("item", "安全规范", "score", 16, "max", 20, "comment", "缺少连续三次失败后的停机说明")),
                            "needTeacherConfirm", true), 880);
            case "knowledge.search" -> {
                List<RetrievedChunk> hits = knowledgeService.retrieve(new com.eduagent.spi.model.RetrievalQuery(
                        tenantId, null, String.valueOf(args.getOrDefault("query", "")),
                        intArg(args.get("topK"), 3), true, true));
                yield ToolResult.ok(toolName, "知识库命中 " + hits.size() + " 条引用",
                        of("hits", hits.stream().map(h -> of("docName", h.docName(), "page", h.page(),
                                "title", h.title(), "score", h.score())).toList()), 96);
            }
            case "knowledge.get_document" -> ToolResult.ok(toolName, "已读取文档原文",
                    knowledgeService.document(String.valueOf(args.getOrDefault("docId", "D-1001"))), 74);
            case "student.get_profile" -> ToolResult.ok(toolName, "已读取学生画像",
                    of("name", "林晓", "class", "机电 2301", "mastery", 78.4,
                            "preference", "偏好步骤化讲解与图示",
                            "weakPoints", list("编码器信号", "PID 参数整定", "刀补方向"),
                            "goal", "通过中级电工证"), 110);
            case "ops.create_ticket" -> ToolResult.ok(toolName, "工单创建成功，已通知值班人员",
                    of("ticketId", "WO-20261128-03", "deviceId", args.getOrDefault("deviceId", "DCS-301"),
                            "priority", "中", "assignee", "仿真平台组 · 王工", "status", "待处理"), 980);
            default -> ToolResult.fail(toolName, "工具未实现");
        };
    }

    /**
     * 解析整型参数，失败时回退默认值。
     *
     * @param v   原始参数值（可能是 Number 或字符串）
     * @param def 解析失败时的默认值
     * @return 整型参数
     */
    private int intArg(Object v, int def) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }

    /**
     * 记录一次工具调用：写入调用流水并落审计。
     *
     * @param tenantId 租户 ID
     * @param actor    调用人
     * @param toolName 工具名
     * @param result   调用结果状态（成功 / 失败 / 被拦截 / 待确认）
     * @param detail   结果摘要
     * @param duration 耗时（毫秒）
     * @param ip       来源 IP
     */
    private void record(String tenantId, String actor, String toolName, String result, String detail,
                        long duration, String ip) {
        invocations.add(0, of("id", Ids.of("INV"), "toolId", toolName, "toolName", toolName,
                "actor", actor, "status", result, "durationMs", duration, "summary", detail,
                "createdAt", LocalDateTime.now().format(TS), "source", "Agent 运行时"));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "agent", "TOOL_INVOKE",
                "tool", toolName, detail, ip, result, LocalDateTime.now().format(TS)));
    }

    /**
     * 把内部工具 Map 转换为 SPI 的 {@link ToolSpec}。
     *
     * @param t 工具 Map
     * @return 工具规格
     */
    private ToolSpec toSpec(Map<String, Object> t) {
        @SuppressWarnings("unchecked")
        List<String> roles = (List<String>) t.get("allowedRoles");
        return new ToolSpec(String.valueOf(t.get("id")), String.valueOf(t.get("name")),
                String.valueOf(t.get("displayName")), String.valueOf(t.get("description")),
                String.valueOf(t.get("category")), String.valueOf(t.get("serverId")),
                String.valueOf(t.get("serverName")), String.valueOf(t.get("inputSchema")),
                Boolean.TRUE.equals(t.get("readOnly")), Boolean.TRUE.equals(t.get("requiresApproval")),
                Boolean.TRUE.equals(t.get("enabled")), roles,
                ((Number) t.get("invocations24h")).longValue(),
                ((Number) t.get("successRate")).doubleValue(),
                ((Number) t.get("avgLatencyMs")).longValue());
    }

    /**
     * 查询最近调用流水。
     *
     * @return 调用记录列表（最新在前）
     */
    public List<Map<String, Object>> invocations() {
        return invocations;
    }

    /**
     * 查询待人工确认的写操作审批单。
     *
     * @return 审批单列表，按申请时间倒序
     */
    public List<Map<String, Object>> pending() {
        return pendingApprovals.values().stream()
                .sorted(Comparator.comparing(Pending::createdAt).reversed())
                .map(p -> of("id", p.id(), "toolName", p.toolName(), "args", p.args(),
                        "actor", p.actor(), "role", p.role(), "createdAt", p.createdAt()))
                .toList();
    }

    /**
     * 启停一个工具，并记录审计。
     *
     * @param toolId   工具 ID
     * @param enabled  是否启用
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @param ip       来源 IP
     * @return 更新后的工具 Map
     * @throws IllegalArgumentException 工具不存在时抛出
     */
    public Map<String, Object> toggle(String toolId, boolean enabled, String tenantId, String actor, String ip) {
        Map<String, Object> tool = tools.stream().filter(t -> toolId.equals(t.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("工具不存在: " + toolId));
        tool.put("enabled", enabled);
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator",
                enabled ? "TOOL_ENABLE" : "TOOL_DISABLE", "tool", toolId,
                (enabled ? "启用" : "停用") + "工具 " + tool.get("displayName"), ip, "成功",
                LocalDateTime.now().format(TS)));
        return tool;
    }

    /**
     * 输出权限矩阵：每个角色对每个工具是否允许调用。
     *
     * @return 含 roles（矩阵）与 tools（工具简表）的视图
     */
    public Map<String, Object> permissions() {
        List<Map<String, Object>> matrix = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : permissions.entrySet()) {
            matrix.add(of("role", entry.getKey(), "roleName", switch (entry.getKey()) {
                case "student" -> "学生";
                case "teacher" -> "教师";
                case "operator" -> "运营";
                case "admin" -> "管理员";
                default -> entry.getKey();
            }, "tools", tools.stream().map(t -> of("name", t.get("name"),
                    "displayName", t.get("displayName"), "allowed",
                    entry.getValue().contains(t.get("name")))).toList()));
        }
        return of("roles", matrix,
                "tools", tools.stream().map(t -> of("name", t.get("name"), "displayName", t.get("displayName"),
                        "readOnly", t.get("readOnly"), "requiresApproval", t.get("requiresApproval"))).toList());
    }

    /**
     * 授予或收回某角色对某工具的调用权限。
     *
     * @param role     角色
     * @param toolName 工具名
     * @param allowed  true 为授予，false 为收回
     * @param tenantId 租户 ID
     * @param actor    操作人
     */
    public void setPermission(String role, String toolName, boolean allowed, String tenantId, String actor) {
        Set<String> set = permissions.computeIfAbsent(role, k -> new HashSet<>());
        if (allowed) {
            set.add(toolName);
        } else {
            set.remove(toolName);
        }
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "PERMISSION_CHANGE",
                "tool_permission", role + ":" + toolName,
                (allowed ? "授予" : "收回") + " " + role + " 对 " + toolName + " 的调用权限",
                "127.0.0.1", "成功", LocalDateTime.now().format(TS)));
    }

    /**
     * 工具网关统计：Server / 工具数量、启用数、调用量、成功率、写工具数与待审批数。
     *
     * @return 统计指标 Map
     */
    public Map<String, Object> stats() {
        long total = tools.stream().mapToLong(t -> ((Number) t.get("invocations24h")).longValue()).sum();
        double success = tools.stream().mapToDouble(t -> ((Number) t.get("successRate")).doubleValue()).average().orElse(0);
        return of("servers", servers.size(), "tools", tools.size(),
                "enabledTools", tools.stream().filter(t -> Boolean.TRUE.equals(t.get("enabled"))).count(),
                "invocations24h", total, "successRate", Math.round(success * 10) / 10.0,
                "writeTools", tools.stream().filter(t -> Boolean.FALSE.equals(t.get("readOnly"))).count(),
                "pendingApprovals", pendingApprovals.size());
    }
}
