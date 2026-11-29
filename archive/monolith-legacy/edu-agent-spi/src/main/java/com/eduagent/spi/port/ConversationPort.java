package com.eduagent.spi.port;

import com.eduagent.spi.model.CitationRecord;
import com.eduagent.spi.model.ConversationRecord;
import com.eduagent.spi.model.MessageRecord;

import java.util.List;

/**
 * 会话持久化端口。Kernel 不感知数据库方言，由 datasource 模块实现。
 *
 * <p>使用场景：保存会话主记录、消息、引用溯源与用户反馈，
 * 供控制台会话列表、详情回放与数据导出使用。</p>
 */
public interface ConversationPort {

    /**
     * 新建会话主记录。
     *
     * @param conversation 会话记录
     */
    void saveConversation(ConversationRecord conversation);

    /**
     * 更新会话主记录（标题、状态、消息数、Token、费用等）。
     *
     * @param conversation 会话记录（以 id 定位）
     */
    void updateConversation(ConversationRecord conversation);

    /**
     * 按 ID 查询会话。
     *
     * @param id 会话 ID
     * @return 会话记录；不存在时返回 null
     */
    ConversationRecord findConversation(String id);

    /**
     * 查询某租户下某用户的会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话列表（按更新时间倒序）
     */
    List<ConversationRecord> listConversations(String tenantId, String userId);

    /**
     * 删除会话及其级联数据（消息、引用、轨迹）。
     *
     * @param id 会话 ID
     */
    void deleteConversation(String id);

    /**
     * 保存一条会话消息。
     *
     * @param message 消息记录
     */
    void saveMessage(MessageRecord message);

    /**
     * 查询会话的全部消息。
     *
     * @param conversationId 会话 ID
     * @return 消息列表（按创建时间升序）
     */
    List<MessageRecord> listMessages(String conversationId);

    /**
     * 更新消息的用户反馈。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈内容（如 like/dislike）
     */
    void updateFeedback(String messageId, String feedback);

    /**
     * 批量保存消息的引用溯源。
     *
     * @param messageId 消息 ID
     * @param citations 引用列表
     */
    void saveCitations(String messageId, List<CitationRecord> citations);

    /**
     * 查询消息的引用溯源。
     *
     * @param messageId 消息 ID
     * @return 引用列表（按序号升序）
     */
    List<CitationRecord> listCitations(String messageId);
}
