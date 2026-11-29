package com.eduagent.datasource;

import com.eduagent.spi.model.TraceRecord;
import com.eduagent.spi.port.TracePort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 基于 H2 的业务轨迹仓储（{@link TracePort} 的 JDBC 实现）。
 *
 * <p>使用场景：本地/演示环境持久化步骤级轨迹，支持按会话或链路回放执行过程。</p>
 *
 * <p>约束：同一会话/链路内按 step_no 升序返回，便于还原执行顺序。</p>
 */
@Repository
public class H2TraceRepository implements TracePort {

    /** JDBC 操作模板，由 Spring 注入。 */
    private final JdbcTemplate jdbc;

    /**
     * 构造仓储。
     *
     * @param jdbc JDBC 模板
     */
    public H2TraceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 行映射器：将 trace_step 一行映射为 {@link TraceRecord}。 */
    private static final RowMapper<TraceRecord> MAPPER = (rs, i) -> new TraceRecord(
            rs.getString("id"), rs.getString("trace_id"), rs.getString("conversation_id"),
            rs.getInt("step_no"), rs.getString("type"), rs.getString("name"),
            rs.getString("input"), rs.getString("output"), rs.getLong("duration_ms"),
            rs.getString("status"), rs.getString("created_at"));

    /**
     * 写入一条轨迹步骤。
     *
     * @param t 轨迹记录
     */
    @Override
    public void record(TraceRecord t) {
        // 插入一条轨迹步骤，参数按列顺序绑定
        jdbc.update("""
                INSERT INTO trace_step (id, trace_id, conversation_id, step_no, type, name, input, output,
                    duration_ms, status, created_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?)
                """, t.id(), t.traceId(), t.conversationId(), t.stepNo(), t.type(), t.name(),
                t.input(), t.output(), t.durationMs(), t.status(), t.createdAt());
    }

    /**
     * 按会话查询全部轨迹步骤。
     *
     * @param conversationId 会话 ID
     * @return 轨迹列表（按步骤号升序）
     */
    @Override
    public List<TraceRecord> listByConversation(String conversationId) {
        // 按 step_no 升序还原执行顺序
        return jdbc.query("SELECT * FROM trace_step WHERE conversation_id=? ORDER BY step_no ASC", MAPPER, conversationId);
    }

    /**
     * 查询最近若干条轨迹。
     *
     * @param limit 返回条数上限
     * @return 轨迹列表（按创建时间倒序）
     */
    @Override
    public List<TraceRecord> recent(int limit) {
        // 按创建时间倒序取最近 limit 条
        return jdbc.query("SELECT * FROM trace_step ORDER BY created_at DESC LIMIT ?", MAPPER, limit);
    }

    /**
     * 按链路 ID 查询轨迹步骤。
     *
     * @param traceId 链路追踪 ID
     * @return 轨迹列表（按步骤号升序）
     */
    @Override
    public List<TraceRecord> listByTraceId(String traceId) {
        // 同一链路内按 step_no 升序排列
        return jdbc.query("SELECT * FROM trace_step WHERE trace_id=? ORDER BY step_no ASC", MAPPER, traceId);
    }
}
