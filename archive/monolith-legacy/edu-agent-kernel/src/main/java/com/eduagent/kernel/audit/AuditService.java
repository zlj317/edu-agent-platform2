package com.eduagent.kernel.audit;

import com.eduagent.common.Ids;
import com.eduagent.common.PageResult;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.port.AuditPort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.eduagent.common.Maps.of;

/**
 * 审计查询与合规导出（FR-44）。
 * <p>
 * 在平台中的位置：面向运营 / 合规的读侧服务，底层通过 SPI 的 {@link AuditPort} 读写审计存储；
 * Chat、Tool、Prompt、Agent、Eval、Billing 等域在关键动作后写入审计，本服务负责分页查询、
 * 统计与 CSV 导出。Dashboard 也复用该端口展示最近操作。
 * 关键规则：审计只增不改；导出时把详情中的英文逗号替换为中文逗号，避免破坏 CSV 列分隔。
 */
@Service
public class AuditService {

    /** 完整时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 日期格式，用于统计“今日”记录数。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final AuditPort auditPort;

    /**
     * 构造审计服务。
     *
     * @param auditPort 审计端口
     */
    public AuditService(AuditPort auditPort) {
        this.auditPort = auditPort;
    }

    /**
     * 启动时装填演示审计记录（仅当 T-1001 尚无记录时执行，避免重复灌数据）。
     */
    @PostConstruct
    public void seed() {
        if (auditPort.count("T-1001", null, null, null) > 0) {
            return;
        }
        // 每行依次为：操作人、角色、动作、资源、资源ID、详情、结果
        String[][] rows = {
                {"周敏", "operator", "PROMPT_PUBLISH", "prompt", "P-01", "发布 v12，全量生效", "成功"},
                {"周敏", "operator", "PROMPT_SAVE", "prompt", "P-01", "保存 v13 草稿", "成功"},
                {"周敏", "operator", "GRAY_RELEASE", "prompt", "P-01", "v13 灰度 20%，目标：按用户哈希", "成功"},
                {"陈立", "teacher", "TOOL_INVOKE", "tool", "simulation.get_device_state", "读取 DCS-301 状态", "成功"},
                {"陈立", "teacher", "TOOL_APPROVE", "tool", "simulation.reset_device", "确认复位 DCS-301", "成功"},
                {"林晓", "student", "AGENT_CHAT", "conversation", "CV-20261128-001", "伺服电机复位失败排查", "成功"},
                {"林晓", "student", "MESSAGE_FEEDBACK", "message", "MSG-20261128-011", "反馈：有帮助", "成功"},
                {"沈舟", "admin", "MODEL_SWITCH", "model", "gpt-4.1-mini", "错误率 2.8% 触发熔断，权重降至 5%", "成功"},
                {"沈舟", "admin", "QUOTA_UPDATE", "tenant", "T-1003", "日配额 12M → 15M", "成功"},
                {"周敏", "operator", "KB_IMPORT", "knowledge_document", "D-1006", "上传《伺服系统实验任务书》", "成功"},
                {"周敏", "operator", "KB_REINDEX", "knowledge_document", "D-1005", "重建索引完成", "成功"},
                {"安全官", "system", "GUARDRAIL_BLOCK", "chat", "CV-20261127-033", "命中提示注入规则 IGNORE_INSTRUCTION", "被拦截"},
                {"林晓", "student", "TOOL_INVOKE", "tool", "simulation.reset_device", "学生角色无写操作权限", "被拦截"},
                {"周敏", "operator", "PERMISSION_CHANGE", "tool_permission", "student:simulation.reset_device", "收回学生写操作权限", "成功"},
                {"沈舟", "admin", "AUDIT_EXPORT", "audit_log", "T-1001", "导出审计包（48 条）", "成功"},
                {"顾雯", "teacher", "KB_RETRIEVE", "knowledge", "KB-03", "检索：静脉输液评分要点", "成功"},
                {"陈立", "teacher", "AGENT_CHAT", "conversation", "CV-20261127-018", "查询机电 2301 出勤率", "成功"},
                {"周敏", "operator", "TOOL_ENABLE", "tool", "ops.create_ticket", "启用运维工单工具", "成功"},
                {"沈舟", "admin", "CONFIG_UPDATE", "config", "ratelimit.global.qps", "全局限流 800 → 1000 QPS", "成功"},
                {"周敏", "operator", "MEMORY_DELETE", "memory", "MEM-012", "按用户请求删除记忆条目", "成功"},
                {"林晓", "student", "AUTH_LOGIN", "user", "U-1001", "SSO 登录成功", "成功"},
                {"陈立", "teacher", "AUTH_LOGIN", "user", "U-1002", "SSO 登录成功", "成功"},
                {"周敏", "operator", "EVAL_RUN", "eval_run", "R-20261126-01", "教学助理 v12 回归评测", "成功"},
                {"沈舟", "admin", "TENANT_CREATE", "tenant", "T-1004", "创建租户：苏州卫生职业技术学院", "成功"}
        };
        LocalDateTime now = LocalDateTime.now();
        // 每条记录时间间隔 37 分钟，IP 在 10.24.18.20~27 之间轮转
        for (int i = 0; i < rows.length; i++) {
            auditPort.record(new AuditRecord(Ids.of("AUD"), "T-1001", rows[i][0], rows[i][1],
                    rows[i][2], rows[i][3], rows[i][4], rows[i][5], "10.24.18." + (20 + i % 8),
                    rows[i][6], now.minusMinutes(i * 37L).format(TS)));
        }
    }

    /**
     * 分页查询审计记录。
     *
     * @param tenantId 租户 ID
     * @param keyword  关键词（操作人 / 详情等，由端口实现决定匹配字段）
     * @param action   动作过滤
     * @param result   结果过滤（成功 / 被拦截）
     * @param page     页码，从 1 开始
     * @param size     每页条数，最大 100
     * @return 分页结果
     */
    public PageResult<Map<String, Object>> query(String tenantId, String keyword, String action,
                                                 String result, int page, int size) {
        int p = Math.max(1, page);
        int s = Math.max(1, Math.min(size, 100));
        List<AuditRecord> list = auditPort.query(tenantId, keyword, action, result, p, s);
        long total = auditPort.count(tenantId, keyword, action, result);
        List<Map<String, Object>> views = list.stream().map(a -> of("id", a.id(), "tenantId", a.tenantId(),
                "actor", a.actor(), "actorRole", a.actorRole(), "action", a.action(),
                "resource", a.resource(), "resourceId", a.resourceId(), "detail", a.detail(),
                "ip", a.ip(), "result", a.result(), "createdAt", a.createdAt())).toList();
        return PageResult.of(views, total, p, s);
    }

    /**
     * 查询单条审计详情。
     *
     * @param id 审计记录 ID
     * @return 审计详情
     * @throws IllegalArgumentException 记录不存在时抛出
     */
    public Map<String, Object> detail(String id) {
        // 演示环境直接在 T-1001 的前 1000 条内查找
        return auditPort.query("T-1001", null, null, null, 1, 1000).stream()
                .filter(a -> id.equals(a.id())).findFirst()
                .map(a -> of("id", a.id(), "tenantId", a.tenantId(), "actor", a.actor(),
                        "actorRole", a.actorRole(), "action", a.action(), "resource", a.resource(),
                        "resourceId", a.resourceId(), "detail", a.detail(), "ip", a.ip(),
                        "result", a.result(), "createdAt", a.createdAt()))
                .orElseThrow(() -> new IllegalArgumentException("审计记录不存在: " + id));
    }

    /**
     * 列出出现过的审计动作类型（去重，保持出现顺序）。
     *
     * @return 动作编码列表
     */
    public List<String> actions() {
        Set<String> set = new LinkedHashSet<>();
        auditPort.listAll(null).forEach(a -> set.add(a.action()));
        return new ArrayList<>(set);
    }

    /**
     * 审计统计：总量、今日量、拦截量、完整性与保留期。
     *
     * @param tenantId 租户 ID
     * @return 统计指标 Map
     */
    public Map<String, Object> stats(String tenantId) {
        List<AuditRecord> all = auditPort.listAll(tenantId);
        // 被拦截记录数与“今日”（按 yyyy-MM-dd 前缀匹配）记录数
        long blocked = all.stream().filter(a -> "被拦截".equals(a.result())).count();
        long today = all.stream().filter(a -> a.createdAt() != null
                && a.createdAt().startsWith(LocalDateTime.now().format(DAY))).count();
        return of("total", all.size(), "today", today, "blocked", blocked,
                "integrity", 100.0, "retentionDays", 180,
                "latest", all.isEmpty() ? null : all.get(0).createdAt());
    }

    /**
     * 导出审计 CSV（用于合规留存与离线核查）。
     *
     * @param tenantId 租户 ID
     * @return CSV 文本
     */
    public String exportCsv(String tenantId) {
        StringBuilder sb = new StringBuilder("时间,操作人,角色,动作,资源,资源ID,详情,IP,结果\n");
        // 详情字段内的英文逗号替换为中文逗号，防止 CSV 列错位
        auditPort.listAll(tenantId).forEach(a -> sb.append(a.createdAt()).append(',')
                .append(a.actor()).append(',').append(a.actorRole()).append(',')
                .append(a.action()).append(',').append(a.resource()).append(',')
                .append(a.resourceId()).append(',')
                .append(String.valueOf(a.detail()).replace(",", "，")).append(',')
                .append(a.ip()).append(',').append(a.result()).append('\n'));
        return sb.toString();
    }
}
