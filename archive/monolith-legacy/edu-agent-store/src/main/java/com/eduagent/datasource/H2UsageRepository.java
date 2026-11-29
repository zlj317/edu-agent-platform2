package com.eduagent.datasource;

import com.eduagent.spi.model.UsageRecord;
import com.eduagent.spi.port.UsagePort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 基于 H2 的计量流水仓储（{@link UsagePort} 的 JDBC 实现）。
 *
 * <p>使用场景：本地/演示环境记录模型/工具调用的 Token 与费用，
 * 并按租户汇总成本与 Token，用于配额校验和报表展示。</p>
 *
 * <p>约束：金额以微元存储；聚合查询使用 COALESCE 保证无数据时返回 0。</p>
 */
@Repository
public class H2UsageRepository implements UsagePort {

    /** JDBC 操作模板，由 Spring 注入。 */
    private final JdbcTemplate jdbc;

    /**
     * 构造仓储。
     *
     * @param jdbc JDBC 模板
     */
    public H2UsageRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 行映射器：将 usage_record 一行映射为 {@link UsageRecord}。 */
    private static final RowMapper<UsageRecord> MAPPER = (rs, i) -> new UsageRecord(
            rs.getString("id"), rs.getString("tenant_id"), rs.getString("app_id"),
            rs.getString("model"), rs.getString("tool_id"), rs.getLong("prompt_tokens"),
            rs.getLong("completion_tokens"), rs.getLong("cost_micros"), rs.getString("created_at"));

    /**
     * 写入一条用量流水。
     *
     * @param u 用量记录
     */
    @Override
    public void record(UsageRecord u) {
        // 插入一条用量流水，参数按列顺序绑定
        jdbc.update("""
                INSERT INTO usage_record (id, tenant_id, app_id, model, tool_id, prompt_tokens,
                    completion_tokens, cost_micros, created_at)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, u.id(), u.tenantId(), u.appId(), u.model(), u.toolId(), u.promptTokens(),
                u.completionTokens(), u.costMicros(), u.createdAt());
    }

    /**
     * 查询全部用量流水。
     *
     * @return 用量流水列表（按创建时间倒序）
     */
    @Override
    public List<UsageRecord> listAll() {
        // 全量查询，最新记录在前
        return jdbc.query("SELECT * FROM usage_record ORDER BY created_at DESC", MAPPER);
    }

    /**
     * 查询指定租户的用量流水。
     *
     * @param tenantId 租户 ID
     * @return 用量流水列表（按创建时间倒序）
     */
    @Override
    public List<UsageRecord> listByTenant(String tenantId) {
        // 按租户过滤，最新记录在前
        return jdbc.query("SELECT * FROM usage_record WHERE tenant_id=? ORDER BY created_at DESC", MAPPER, tenantId);
    }

    /**
     * 统计指定租户的累计费用。
     *
     * @param tenantId 租户 ID
     * @return 累计费用，单位为微元（1 元 = 1,000,000 微元）
     */
    @Override
    public long totalCostMicros(String tenantId) {
        // COALESCE 保证无记录时返回 0 而非 null
        Long v = jdbc.queryForObject("SELECT COALESCE(SUM(cost_micros),0) FROM usage_record WHERE tenant_id=?",
                Long.class, tenantId);
        // 兜底：防御查询结果为 null
        return v == null ? 0 : v;
    }

    /**
     * 统计指定租户的累计 Token 数（输入 + 输出）。
     *
     * @param tenantId 租户 ID
     * @return 累计 Token 数
     */
    @Override
    public long totalTokens(String tenantId) {
        // 输入与输出 Token 相加后求和；COALESCE 保证无记录时返回 0
        Long v = jdbc.queryForObject(
                "SELECT COALESCE(SUM(prompt_tokens + completion_tokens),0) FROM usage_record WHERE tenant_id=?",
                Long.class, tenantId);
        // 兜底：防御查询结果为 null
        return v == null ? 0 : v;
    }
}
