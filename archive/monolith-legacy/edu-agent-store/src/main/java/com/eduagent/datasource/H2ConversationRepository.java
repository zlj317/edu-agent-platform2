package com.eduagent.datasource;

import com.eduagent.spi.model.CitationRecord;
import com.eduagent.spi.model.ConversationRecord;
import com.eduagent.spi.model.MessageRecord;
import com.eduagent.spi.port.ConversationPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 基于 H2 的会话持久化仓储（{@link ConversationPort} 的 JDBC 实现）。
 *
 * <p>使用场景：本地/演示环境保存会话主记录、消息、引用与用户反馈，
 * 支撑控制台会话列表、详情回放与删除。</p>
 *
 * <p>约束：删除会话时需按外键依赖顺序级联清理（引用 → 消息 → 轨迹 → 会话）；
 * 消息按创建时间升序返回，同时间戳时以 id 兜底排序以保证稳定。</p>
 */
@Repository
public class H2ConversationRepository implements ConversationPort {

    /** JDBC 操作模板，由 Spring 注入。 */
    private final JdbcTemplate jdbc;

    /**
     * 构造仓储。
     *
     * @param jdbc JDBC 模板
     */
    public H2ConversationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 行映射器：将 conversation 一行映射为 {@link ConversationRecord}。 */
    private static final RowMapper<ConversationRecord> CONV = (rs, i) -> new ConversationRecord(
            rs.getString("id"), rs.getString("tenant_id"), rs.getString("user_id"),
            rs.getString("agent_id"), rs.getString("agent_name"), rs.getString("title"),
            rs.getString("state"), rs.getInt("message_count"), rs.getLong("total_tokens"),
            rs.getLong("cost_micros"), rs.getString("created_at"), rs.getString("updated_at"));

    /** 行映射器：将 message 一行映射为 {@link MessageRecord}。 */
    private static final RowMapper<MessageRecord> MSG = (rs, i) -> new MessageRecord(
            rs.getString("id"), rs.getString("conversation_id"), rs.getString("role"),
            rs.getString("content"), rs.getString("trace_id"), rs.getInt("tokens"),
            rs.getLong("latency_ms"), rs.getString("feedback"), rs.getString("created_at"));

    /** 行映射器：将 message_citation 一行映射为 {@link CitationRecord}。 */
    private static final RowMapper<CitationRecord> CIT = (rs, i) -> new CitationRecord(
            rs.getString("message_id"), rs.getInt("idx"), rs.getString("doc_id"),
            rs.getString("doc_name"), rs.getString("kb_id"), rs.getString("kb_name"),
            rs.getInt("page"), rs.getString("title"), rs.getString("snippet"), rs.getDouble("score"));

    /**
     * 新建会话主记录。
     *
     * @param c 会话记录
     */
    @Override
    public void saveConversation(ConversationRecord c) {
        // 插入会话主记录，参数按列顺序绑定
        jdbc.update("""
                INSERT INTO conversation (id, tenant_id, user_id, agent_id, agent_name, title, state,
                    message_count, total_tokens, cost_micros, created_at, updated_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                """, c.id(), c.tenantId(), c.userId(), c.agentId(), c.agentName(), c.title(), c.state(),
                c.messageCount(), c.totalTokens(), c.costMicros(), c.createdAt(), c.updatedAt());
    }

    /**
     * 更新会话主记录（标题、状态、消息数、Token、费用等）。
     *
     * @param c 会话记录（以 id 定位）
     */
    @Override
    public void updateConversation(ConversationRecord c) {
        // 仅更新可变字段；id、租户、用户、智能体等创建期字段保持不变
        jdbc.update("""
                UPDATE conversation SET title=?, state=?, message_count=?, total_tokens=?, cost_micros=?, updated_at=?
                WHERE id=?
                """, c.title(), c.state(), c.messageCount(), c.totalTokens(), c.costMicros(), c.updatedAt(), c.id());
    }

    /**
     * 按 ID 查询会话。
     *
     * @param id 会话 ID
     * @return 会话记录；不存在时返回 null
     */
    @Override
    public ConversationRecord findConversation(String id) {
        // 取查询结果的第一条，无结果时返回 null
        return jdbc.query("SELECT * FROM conversation WHERE id=?", CONV, id).stream().findFirst().orElse(null);
    }

    /**
     * 查询某租户下某用户的会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话列表（按更新时间倒序）
     */
    @Override
    public List<ConversationRecord> listConversations(String tenantId, String userId) {
        // 按更新时间倒序，最近活跃的会话排在前面
        return jdbc.query("""
                SELECT * FROM conversation WHERE tenant_id=? AND user_id=? ORDER BY updated_at DESC
                """, CONV, tenantId, userId);
    }

    /**
     * 删除会话及其级联数据（引用、消息、轨迹、会话）。
     *
     * @param id 会话 ID
     */
    @Override
    public void deleteConversation(String id) {
        // 按依赖顺序清理：先删引用（依赖 message），再删消息，再删轨迹，最后删会话
        jdbc.update("DELETE FROM message_citation WHERE message_id IN (SELECT id FROM message WHERE conversation_id=?)", id);
        jdbc.update("DELETE FROM message WHERE conversation_id=?", id);
        jdbc.update("DELETE FROM trace_step WHERE conversation_id=?", id);
        jdbc.update("DELETE FROM conversation WHERE id=?", id);
    }

    /**
     * 保存一条会话消息。
     *
     * @param m 消息记录
     */
    @Override
    public void saveMessage(MessageRecord m) {
        // 插入一条消息，参数按列顺序绑定
        jdbc.update("""
                INSERT INTO message (id, conversation_id, role, content, trace_id, tokens, latency_ms, feedback, created_at)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, m.id(), m.conversationId(), m.role(), m.content(), m.traceId(), m.tokens(),
                m.latencyMs(), m.feedback(), m.createdAt());
    }

    /**
     * 查询会话的全部消息。
     *
     * @param conversationId 会话 ID
     * @return 消息列表（按创建时间升序）
     */
    @Override
    public List<MessageRecord> listMessages(String conversationId) {
        // 按创建时间升序还原对话顺序；同一时间戳时以 id 兜底，保证排序稳定
        return jdbc.query("SELECT * FROM message WHERE conversation_id=? ORDER BY created_at ASC, id ASC", MSG, conversationId);
    }

    /**
     * 更新消息的用户反馈。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈内容（如 like/dislike）
     */
    @Override
    public void updateFeedback(String messageId, String feedback) {
        // 仅更新 feedback 字段
        jdbc.update("UPDATE message SET feedback=? WHERE id=?", feedback, messageId);
    }

    /**
     * 批量保存消息的引用溯源。
     *
     * @param messageId 消息 ID
     * @param citations 引用列表
     */
    @Override
    public void saveCitations(String messageId, List<CitationRecord> citations) {
        // 逐条插入引用（一条消息对多条引用）
        for (CitationRecord c : citations) {
            jdbc.update("""
                    INSERT INTO message_citation (message_id, idx, doc_id, doc_name, kb_id, kb_name, page, title, snippet, score)
                    VALUES (?,?,?,?,?,?,?,?,?,?)
                    """, c.messageId(), c.idx(), c.docId(), c.docName(), c.kbId(), c.kbName(),
                    c.page(), c.title(), c.snippet(), c.score());
        }
    }

    /**
     * 查询消息的引用溯源。
     *
     * @param messageId 消息 ID
     * @return 引用列表（按序号升序）
     */
    @Override
    public List<CitationRecord> listCitations(String messageId) {
        // 按引用序号升序，与正文角标顺序一致
        return jdbc.query("SELECT * FROM message_citation WHERE message_id=? ORDER BY idx ASC", CIT, messageId);
    }
}
