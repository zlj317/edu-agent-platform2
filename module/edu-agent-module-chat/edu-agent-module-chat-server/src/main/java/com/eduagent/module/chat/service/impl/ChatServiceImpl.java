package com.eduagent.module.chat.service.impl;

import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.controller.admin.vo.FeedbackRespVO;
import com.eduagent.module.chat.manager.AgentRuntimeManager;
import com.eduagent.module.chat.manager.ConversationManager;
import com.eduagent.module.chat.service.ChatService;
import com.eduagent.module.chat.service.ChatStreamSink;
import com.eduagent.module.chat.service.ConversationService;
import com.eduagent.module.chat.service.bo.ChatRequestBO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 对话服务实现：会话生命周期委托 {@link ConversationService}，SSE 编排委托
 * {@link AgentRuntimeManager}。
 */
@Service
public class ChatServiceImpl implements ChatService {

    /** 会话服务。 */
    private final ConversationService conversationService;

    /** 会话管理器（反馈更新）。 */
    private final ConversationManager conversationManager;

    /** Agent 运行时管理器。 */
    private final AgentRuntimeManager agentRuntimeManager;

    /**
     * 构造函数，注入依赖。
     *
     * @param conversationService   会话服务
     * @param conversationManager   会话管理器
     * @param agentRuntimeManager   Agent 运行时管理器
     */
    public ChatServiceImpl(ConversationService conversationService, ConversationManager conversationManager,
                           AgentRuntimeManager agentRuntimeManager) {
        this.conversationService = conversationService;
        this.conversationManager = conversationManager;
        this.agentRuntimeManager = agentRuntimeManager;
    }

    /**
     * 查询会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话概要列表
     */
    @Override
    public List<ConversationSummaryRespVO> listConversations(String tenantId, String userId) {
        return conversationService.list(tenantId, userId);
    }

    /**
     * 新建会话。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param agentId  Agent ID
     * @param title    标题
     * @return 新建会话
     */
    @Override
    public ConversationCreatedRespVO create(String tenantId, String userId, String agentId, String title) {
        return conversationService.create(tenantId, userId, agentId, title);
    }

    /**
     * 查询会话详情。
     *
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    @Override
    public ConversationDetailRespVO detail(String conversationId) {
        return conversationService.detail(conversationId);
    }

    /**
     * 删除会话。
     *
     * @param conversationId 会话 ID
     */
    @Override
    public void delete(String conversationId) {
        conversationService.delete(conversationId);
    }

    /**
     * 提交消息反馈。
     *
     * @param messageId 消息 ID
     * @param feedback  反馈值
     * @return 回显结果
     */
    @Override
    public FeedbackRespVO feedback(String messageId, String feedback) {
        conversationManager.updateFeedback(messageId, feedback);
        return new FeedbackRespVO(messageId, feedback);
    }

    /**
     * 流式问答。
     *
     * @param req  请求
     * @param sink 事件出口
     */
    @Override
    public void stream(ChatRequestBO req, ChatStreamSink sink) {
        agentRuntimeManager.stream(req, sink);
    }
}
