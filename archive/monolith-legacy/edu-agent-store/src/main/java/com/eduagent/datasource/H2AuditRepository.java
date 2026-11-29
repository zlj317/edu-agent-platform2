package com.eduagent.datasource;

import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.port.AuditPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 H2 的审计日志仓储（{@link AuditPort} 的 JDBC 实现）。
 *
 * <p>使用场景：本地/演示环境使用 H2 存储审计日志，供控制台分页查询与审计包导出。
 * 所有 SQL 均使用参数绑定，避免注入风险。</p>
 *
 * <p>约束：分页采用 LIMIT/OFFSET，页码从 1 开始；查询结果统一按创建时间倒序。</p>
 */
@Repository
public class H2AuditRepository implements AuditPort {

    /** JDBC 操作模板，由 Spring 注入。 */
    private final JdbcTemplate jdbc;

    /**
     * 构造仓储。
     *
     * @param jdbc JDBC 模板
     */
    public H2AuditRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 行映射器：将 audit_log 一行映射为 {@link AuditRecord}。 */
    private static final RowMapper<AuditRecord> MAPPER = (rs, i) -> new AuditRecord(
            rs.getString("id"), rs.getString("tenant_id"), rs.getString("actor"), rs.getString("actor_role"),
            rs.getString("action"), rs.getString("resource"), rs.getString("resource_id"),
            rs.getString("detail"), rs.getString("ip"), rs.getString("result"), rs.getString("created_at"));

    /**
     * 写入一条审计记录。
     *
     * @param a 审计记录
     */
    @Override
    public void record(AuditRecord a) {
        // 插入一条审计记录，参数按列顺序绑定
        jdbc.update("""
                INSERT INTO audit_log (id, tenant_id, actor, actor_role, action, resource, resource_id,
                    detail, ip, result, created_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?)
                """, a.id(), a.tenantId(), a.actor(), a.actorRole(), a.action(), a.resource(),
                a.resourceId(), a.detail(), a.ip(), a.result(), a.createdAt());
    }

    /**
     * 动态拼接查询条件。
     *
     * @param tenantId 租户 ID
     * @param keyword  模糊关键词
     * @param action   动作
     * @param result   结果
     * @param args     出参：按占位符顺序收集绑定参数
     * @return WHERE 子句（至少包含 " WHERE 1=1"）
     */
    private String where(String tenantId, String keyword, String action, String result, List<Object> args) {
        // 以 1=1 起手，便于后续统一追加 " AND ..." 条件
        StringBuilder sb = new StringBuilder(" WHERE 1=1");
        // 租户隔离条件
        if (tenantId != null && !tenantId.isBlank()) {
            sb.append(" AND tenant_id=?");
            args.add(tenantId);
        }
        // 关键词模糊匹配：操作人/动作/资源/详情四列任一命中
        if (keyword != null && !keyword.isBlank()) {
            sb.append(" AND (actor LIKE ? OR action LIKE ? OR resource LIKE ? OR detail LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        // 动作精确匹配
        if (action != null && !action.isBlank()) {
            sb.append(" AND action=?");
            args.add(action);
        }
        // 结果精确匹配
        if (result != null && !result.isBlank()) {
            sb.append(" AND result=?");
            args.add(result);
        }
        return sb.toString();
    }

    /**
     * 按条件分页查询审计记录。
     *
     * @param tenantId 租户 ID（为空表示不限制）
     * @param keyword  模糊关键词（为空表示不限制）
     * @param action   动作精确匹配（为空表示不限制）
     * @param result   结果精确匹配（为空表示不限制）
     * @param page     页码，从 1 开始
     * @param size     每页条数
     * @return 当前页审计记录（按创建时间倒序）
     */
    @Override
    public List<AuditRecord> query(String tenantId, String keyword, String action, String result, int page, int size) {
        List<Object> args = new ArrayList<>();
        // 先拼条件，再追加分页参数（顺序需与 LIMIT/OFFSET 占位符一致）
        String where = where(tenantId, keyword, action, result, args);
        args.add(size);
        // OFFSET = (page-1)*size；Math.max(0,...) 防止页码 <=0 导致负偏移
        args.add(Math.max(0, (page - 1) * size));
        return jdbc.query("SELECT * FROM audit_log" + where + " ORDER BY created_at DESC LIMIT ? OFFSET ?",
                MAPPER, args.toArray());
    }

    /**
     * 统计满足条件的审计记录总数。
     *
     * @param tenantId 租户 ID（为空表示不限制）
     * @param keyword  模糊关键词（为空表示不限制）
     * @param action   动作精确匹配（为空表示不限制）
     * @param result   结果精确匹配（为空表示不限制）
     * @return 总记录数（无结果时返回 0）
     */
    @Override
    public long count(String tenantId, String keyword, String action, String result) {
        List<Object> args = new ArrayList<>();
        String where = where(tenantId, keyword, action, result, args);
        Long v = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log" + where, Long.class, args.toArray());
        // 兜底：聚集查询理论上不会返回 null，仍防御性处理
        return v == null ? 0 : v;
    }

    /**
     * 查询租户下全部审计记录（用于导出审计包）。
     *
     * @param tenantId 租户 ID；为空表示不限制
     * @return 审计记录列表（按创建时间倒序）
     */
    @Override
    public List<AuditRecord> listAll(String tenantId) {
        // 未指定租户则导出全量
        if (tenantId == null || tenantId.isBlank()) {
            return jdbc.query("SELECT * FROM audit_log ORDER BY created_at DESC", MAPPER);
        }
        // 指定租户则按租户过滤
        return jdbc.query("SELECT * FROM audit_log WHERE tenant_id=? ORDER BY created_at DESC", MAPPER, tenantId);
    }
}
