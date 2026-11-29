package com.eduagent.module.chat.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eduagent.common.Ids;
import com.eduagent.module.chat.config.ChatProperties;
import com.eduagent.module.chat.controller.admin.vo.CitationRespVO;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.MessageCitationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.mapper.ConversationMapper;
import com.eduagent.module.chat.dal.mapper.MessageCitationMapper;
import com.eduagent.module.chat.dal.mapper.MessageMapper;
import com.eduagent.module.chat.dal.mapper.TraceStepMapper;
import com.eduagent.module.chat.enums.ConversationStateEnum;
import com.eduagent.module.chat.enums.MessageRoleEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * 会话与消息管理器：封装会话 / 消息 / 引用的持久化与 Redis 缓存。
 *
 * <p>缓存键统一使用 {@code eduagent:chat:} 前缀，Redis 不可用时自动回退数据库，
 * 不影响主链路；新增消息或更新会话时主动失效相关缓存，保证读到的数据真实。</p>
 */
@Component
public class ConversationManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ConversationManager.class);

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 会话缓存键后缀。 */
    private static final String CONV_KEY = "conv:";

    /** 消息列表缓存键后缀。 */
    private static final String MESSAGES_KEY = "messages:";

    /** 会话 Mapper。 */
    private final ConversationMapper conversationMapper;

    /** 消息 Mapper。 */
    private final MessageMapper messageMapper;

    /** 引用 Mapper。 */
    private final MessageCitationMapper citationMapper;

    /** 轨迹 Mapper，删除会话时级联清理。 */
    private final TraceStepMapper traceStepMapper;

    /** Redis 模板。 */
    private final RedisTemplate<String, Object> redisTemplate;

    /** 配置项。 */
    private final ChatProperties properties;

    /**
     * 构造函数，注入 Mapper、Redis 与配置。
     *
     * @param conversationMapper 会话 Mapper
     * @param messageMapper      消息 Mapper
     * @param citationMapper     引用 Mapper
     * @param traceStepMapper    轨迹 Mapper
     * @param redisTemplate      Redis 模板
     * @param properties         配置项
     */
    public ConversationManager(ConversationMapper conversationMapper, MessageMapper messageMapper,
                               MessageCitationMapper citationMapper, TraceStepMapper traceStepMapper,
                               RedisTemplate<String, Object> redisTemplate, ChatProperties properties) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.citationMapper = citationMapper;
        this.traceStepMapper = traceStepMapper;
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    /**
     * 按 ID 查询会话（优先命中 Redis）。
     *
     * @param id 会话 ID
     * @return 会话 DO；不存在时返回 null
     */
    public ConversationDO findById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        Object cached = cacheGet(convKey(id));
        if (cached instanceof ConversationDO conversation) {
            return conversation;
        }
        ConversationDO conversation = conversationMapper.selectById(id);
        if (conversation != null) {
            cachePut(convKey(id), conversation);
        }
        return conversation;
    }

    /**
     * 查询某租户下某用户的会话列表，按更新时间倒序。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话列表
     */
    public List<ConversationDO> listConversations(String tenantId, String userId) {
        return conversationMapper.selectList(new LambdaQueryWrapper<ConversationDO>()
                .eq(ConversationDO::getTenantId, tenantId)
                .eq(ConversationDO::getUserId, userId)
                .orderByDesc(ConversationDO::getUpdatedAt)
                .orderByDesc(ConversationDO::getId));
    }

    /**
     * 新建会话并落库。
     *
     * @param tenantId  租户 ID
     * @param userId    用户 ID
     * @param agentId   Agent ID
     * @param agentName Agent 名称
     * @param title     标题
     * @return 新建后的会话
     */
    public ConversationDO createConversation(String tenantId, String userId, String agentId,
                                             String agentName, String title) {
        String now = LocalDateTime.now().format(TS);
        ConversationDO conversation = new ConversationDO();
        conversation.setId(Ids.of("CV"));
        conversation.setTenantId(tenantId);
        conversation.setUserId(userId);
        conversation.setAgentId(agentId);
        conversation.setAgentName(agentName);
        conversation.setTitle(title == null || title.isBlank() ? "新会话" : title);
        conversation.setState(ConversationStateEnum.ACTIVE.getValue());
        conversation.setMessageCount(0);
        conversation.setTotalTokens(0L);
        conversation.setCostMicros(0L);
        conversation.setCreatedAt(now);
        conversation.setUpdatedAt(now);
        conversationMapper.insert(conversation);
        cachePut(convKey(conversation.getId()), conversation);
        return conversation;
    }

    /**
     * 更新会话的统计字段（消息数、Token、成本、更新时间）。
     *
     * @param conversation 会话 DO
     */
    public void updateConversation(ConversationDO conversation) {
        conversationMapper.updateById(conversation);
        cachePut(convKey(conversation.getId()), conversation);
    }

    /**
     * 删除会话及其级联数据：引用 → 消息 → 轨迹 → 会话。
     *
     * @param id 会话 ID
     */
    public void deleteConversation(String id) {
        List<MessageDO> messages = messageMapper.selectList(new LambdaQueryWrapper<MessageDO>()
                .eq(MessageDO::getConversationId, id));
        List<String> messageIds = messages.stream().map(MessageDO::getId).toList();
        // 按依赖顺序清理，避免留下孤儿引用
        if (!messageIds.isEmpty()) {
            citationMapper.delete(new LambdaQueryWrapper<MessageCitationDO>()
                    .in(MessageCitationDO::getMessageId, messageIds));
        }
        messageMapper.delete(new LambdaQueryWrapper<MessageDO>().eq(MessageDO::getConversationId, id));
        traceStepMapper.delete(new LambdaQueryWrapper<TraceStepDO>().eq(TraceStepDO::getConversationId, id));
        conversationMapper.deleteById(id);
        cacheDelete(convKey(id));
        cacheDelete(messagesKey(id));
    }

    /**
     * 保存一条消息并失效消息列表缓存。
     *
     * @param conversationId 会话 ID
     * @param role           角色
     * @param content        正文
     * @param traceId        链路 ID
     * @param tokens         Token 数
     * @param latencyMs      延迟（毫秒）
     * @return 保存后的消息
     */
    public MessageDO saveMessage(String conversationId, String role, String content, String traceId,
                                 int tokens, long latencyMs) {
        MessageDO message = new MessageDO();
        message.setId(Ids.of("MSG"));
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        message.setTraceId(traceId);
        message.setTokens(tokens);
        message.setLatencyMs(latencyMs);
        message.setCreatedAt(LocalDateTime.now().format(TS));
        messageMapper.insert(message);
        cacheDelete(messagesKey(conversationId));
        return message;
    }

    /**
     * 查询会话的全部消息，按创建时间升序。
     *
     * @param conversationId 会话 ID
     * @return 消息列表
     */
    @SuppressWarnings("unchecked")
    public List<MessageDO> listMessages(String conversationId) {
        Object cached = cacheGet(messagesKey(conversationId));
        // Redis 反序列化后元素类型是 LinkedHashMap，必须校验元素类型再返回，否则调用方遍历时 ClassCastException
        if (cached instanceof List<?> list && (list.isEmpty() || list.get(0) instanceof MessageDO)) {
            return (List<MessageDO>) list;
        }
        List<MessageDO> messages = messageMapper.selectList(new LambdaQueryWrapper<MessageDO>()
                .eq(MessageDO::getConversationId, conversationId)
                .orderByAsc(MessageDO::getCreatedAt)
                .orderByAsc(MessageDO::getId));
        cachePut(messagesKey(conversationId), messages);
        return messages;
    }

    /**
     * 查询消息的引用列表，按序号升序。
     *
     * @param messageId 消息 ID
     * @return 引用列表
     */
    public List<MessageCitationDO> listCitations(String messageId) {
        return citationMapper.selectList(new LambdaQueryWrapper<MessageCitationDO>()
                .eq(MessageCitationDO::getMessageId, messageId)
                .orderByAsc(MessageCitationDO::getIdx));
    }

    /**
     * 批量保存引用，先清理同消息的旧记录，保证幂等。
     *
     * @param messageId 消息 ID
     * @param citations 引用列表
     */
    public void saveCitations(String messageId, List<CitationRespVO> citations) {
        citationMapper.delete(new LambdaQueryWrapper<MessageCitationDO>()
                .eq(MessageCitationDO::getMessageId, messageId));
        for (CitationRespVO citation : citations) {
            MessageCitationDO entity = new MessageCitationDO();
            entity.setMessageId(messageId);
            entity.setIdx(citation.idx());
            entity.setDocId(citation.docId());
            entity.setDocName(citation.docName());
            entity.setKbId(citation.kbId());
            entity.setKbName(citation.kbName());
            entity.setPage(citation.page());
            entity.setTitle(citation.title());
            entity.setSnippet(citation.snippet());
            entity.setScore(citation.score());
            citationMapper.insert(entity);
        }
    }

    /**
     * 更新消息反馈。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈值
     */
    public void updateFeedback(String messageId, String feedback) {
        messageMapper.update(null, new LambdaUpdateWrapper<MessageDO>()
                .eq(MessageDO::getId, messageId)
                .set(MessageDO::getFeedback, feedback));
    }

    /**
     * 累加会话统计：消息数 +N、Token 与成本累加，并刷新更新时间。
     *
     * @param conversation 会话 DO
     * @param addMessages  新增消息数
     * @param addTokens    新增 Token
     * @param addCost      新增成本（微元）
     */
    public void accumulate(ConversationDO conversation, int addMessages, long addTokens, long addCost) {
        conversation.setMessageCount((conversation.getMessageCount() == null ? 0 : conversation.getMessageCount())
                + addMessages);
        conversation.setTotalTokens((conversation.getTotalTokens() == null ? 0L : conversation.getTotalTokens())
                + addTokens);
        conversation.setCostMicros((conversation.getCostMicros() == null ? 0L : conversation.getCostMicros())
                + addCost);
        conversation.setUpdatedAt(LocalDateTime.now().format(TS));
        updateConversation(conversation);
    }

    /**
     * 取会话最后一条消息的预览文本。
     *
     * @param conversationId 会话 ID
     * @return 预览文本；无消息时返回空串
     */
    public String lastMessage(String conversationId) {
        List<MessageDO> messages = listMessages(conversationId);
        if (messages.isEmpty()) {
            return "";
        }
        String content = messages.get(messages.size() - 1).getContent();
        if (content == null) {
            return "";
        }
        return content.length() > 60 ? content.substring(0, 60) + "…" : content;
    }

    /**
     * 构造会话缓存键。
     *
     * @param id 会话 ID
     * @return 缓存键
     */
    private String convKey(String id) {
        return properties.getRedisPrefix() + CONV_KEY + id;
    }

    /**
     * 构造消息列表缓存键。
     *
     * @param conversationId 会话 ID
     * @return 缓存键
     */
    private String messagesKey(String conversationId) {
        return properties.getRedisPrefix() + MESSAGES_KEY + conversationId;
    }

    /**
     * 安全读取缓存。
     *
     * @param key 缓存键
     * @return 缓存值；未命中或异常时返回 null
     */
    private Object cacheGet(String key) {
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("读取对话缓存失败，回退数据库：key={}, error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 安全写入缓存。
     *
     * @param key   缓存键
     * @param value 缓存值
     */
    private void cachePut(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(key, value,
                    Duration.ofMinutes(properties.getConversationCacheMinutes()));
        } catch (Exception e) {
            log.warn("写入对话缓存失败：key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 安全删除缓存。
     *
     * @param key 缓存键
     */
    private void cacheDelete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("删除对话缓存失败：key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 判断角色是否为用户消息。
     *
     * @param role 角色
     * @return 是否为 user
     */
    public static boolean isUser(String role) {
        return MessageRoleEnum.USER.getValue().equals(role);
    }

    /**
     * 返回空消息列表（避免返回 null 引起调用方判空）。
     *
     * @return 空列表
     */
    public List<MessageDO> emptyMessages() {
        return Collections.emptyList();
    }
}
