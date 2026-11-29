package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.chat.dal.dataobject.MessageCitationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;
import com.eduagent.module.chat.dal.mapper.MessageCitationMapper;
import com.eduagent.module.chat.dal.mapper.MessageMapper;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 消息查询管理器：封装 conversation 维度的消息查询与消息引用查询。
 */
@Component
public class MessageQueryManager {

    /** 消息 Mapper。 */
    private final MessageMapper messageMapper;

    /** 引用 Mapper。 */
    private final MessageCitationMapper messageCitationMapper;

    /**
     * 构造函数。
     *
     * @param messageMapper         消息 Mapper
     * @param messageCitationMapper 引用 Mapper
     */
    public MessageQueryManager(MessageMapper messageMapper, MessageCitationMapper messageCitationMapper) {
        this.messageMapper = messageMapper;
        this.messageCitationMapper = messageCitationMapper;
    }

    /**
     * 查询会话下的消息（限定起始日期）。
     *
     * @param conversationIds 会话 ID 集合
     * @param fromDate        起始日期
     * @return 消息列表
     */
    public List<MessageDO> listByConversationIds(Collection<String> conversationIds, String fromDate) {
        return messageMapper.selectList(new LambdaQueryWrapper<MessageDO>()
                .in(MessageDO::getConversationId, conversationIds)
                .ge(MessageDO::getCreatedAt, fromDate));
    }

    /**
     * 查询消息的引用记录。
     *
     * @param messageIds 消息 ID 集合
     * @return 引用列表
     */
    public List<MessageCitationDO> listCitationsByMessageIds(Collection<String> messageIds) {
        return messageCitationMapper.selectList(new LambdaQueryWrapper<MessageCitationDO>()
                .in(MessageCitationDO::getMessageId, messageIds));
    }
}
