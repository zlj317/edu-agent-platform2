package com.eduagent.module.chat.convert;

import com.eduagent.module.chat.controller.admin.vo.CitationRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.controller.admin.vo.MessageRespVO;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.MessageCitationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;

import java.util.List;

/**
 * 会话相关转换器：DO 与展示 VO 之间的字段映射。
 *
 * <p>所有转换均为纯函数，不做 IO，便于复用与测试；字段名与旧版接口 JSON 一一对应。</p>
 */
public final class ConversationConvert {

    /** 工具类禁止实例化。 */
    private ConversationConvert() {
    }

    /**
     * 会话 DO → 概要 VO。
     *
     * @param conversation 会话 DO
     * @param lastMessage  最后一条消息预览
     * @return 会话概要
     */
    public static ConversationSummaryRespVO toSummary(ConversationDO conversation, String lastMessage) {
        return new ConversationSummaryRespVO(conversation.getId(), conversation.getTitle(),
                conversation.getAgentId(), conversation.getAgentName(), conversation.getState(),
                conversation.getMessageCount(), conversation.getTotalTokens(), conversation.getCostMicros(),
                conversation.getUpdatedAt(), lastMessage);
    }

    /**
     * 会话 DO → 新建响应 VO。
     *
     * @param conversation 会话 DO
     * @return 新建响应
     */
    public static ConversationCreatedRespVO toCreated(ConversationDO conversation) {
        return new ConversationCreatedRespVO(conversation.getId(), conversation.getTitle(),
                conversation.getAgentId(), conversation.getAgentName(), conversation.getCreatedAt());
    }

    /**
     * 会话 DO → 详情 VO。
     *
     * @param conversation 会话 DO
     * @param messages     消息列表
     * @param trace        轨迹列表
     * @return 会话详情
     */
    public static ConversationDetailRespVO toDetail(ConversationDO conversation, List<MessageRespVO> messages,
                                                    List<com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO> trace) {
        return new ConversationDetailRespVO(conversation.getId(), conversation.getTitle(),
                conversation.getAgentId(), conversation.getAgentName(), conversation.getState(),
                conversation.getTotalTokens(), conversation.getCostMicros(), conversation.getCreatedAt(),
                conversation.getUpdatedAt(), messages, trace);
    }

    /**
     * 消息 DO → 消息 VO。
     *
     * @param message   消息 DO
     * @param citations 引用列表
     * @return 消息视图
     */
    public static MessageRespVO toMessage(MessageDO message, List<CitationRespVO> citations) {
        return new MessageRespVO(message.getId(), message.getRole(), message.getContent(), message.getTraceId(),
                message.getTokens(), message.getLatencyMs(), message.getFeedback(), message.getCreatedAt(),
                citations);
    }

    /**
     * 引用 DO → 引用 VO。
     *
     * @param citation 引用 DO
     * @return 引用视图
     */
    public static CitationRespVO toCitation(MessageCitationDO citation) {
        return new CitationRespVO(citation.getIdx(), citation.getDocId(), citation.getDocName(),
                citation.getKbId(), citation.getKbName(), citation.getPage(), citation.getTitle(),
                citation.getSnippet(), citation.getScore());
    }
}
