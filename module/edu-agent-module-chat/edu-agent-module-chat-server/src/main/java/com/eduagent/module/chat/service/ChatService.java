package com.eduagent.module.chat.service;

import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.controller.admin.vo.FeedbackRespVO;
import com.eduagent.module.chat.service.bo.ChatRequestBO;

import java.util.List;

/**
 * 对话服务：会话生命周期与 SSE 流式问答编排。
 */
public interface ChatService {

    /**
     * 查询会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话概要列表
     */
    List<ConversationSummaryRespVO> listConversations(String tenantId, String userId);

    /**
     * 新建会话。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param agentId  Agent ID
     * @param title    标题
     * @return 新建会话
     */
    ConversationCreatedRespVO create(String tenantId, String userId, String agentId, String title);

    /**
     * 查询会话详情。
     *
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    ConversationDetailRespVO detail(String conversationId);

    /**
     * 删除会话。
     *
     * @param conversationId 会话 ID
     */
    void delete(String conversationId);

    /**
     * 提交消息反馈。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈值
     * @return 回显结果
     */
    FeedbackRespVO feedback(String messageId, String feedback);

    /**
     * 流式问答。
     *
     * @param req  请求
     * @param sink 事件出口
     */
    void stream(ChatRequestBO req, ChatStreamSink sink);
}
