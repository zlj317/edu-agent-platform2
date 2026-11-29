package com.eduagent.module.chat.service.impl;

import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.service.AgentService;
import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.controller.admin.vo.MessageRespVO;
import com.eduagent.module.chat.convert.ConversationConvert;
import com.eduagent.module.chat.convert.TraceConvert;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.dataobject.MessageDO;
import com.eduagent.module.chat.manager.ConversationManager;
import com.eduagent.module.chat.manager.TraceManager;
import com.eduagent.module.chat.service.ConversationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 会话服务实现：列表、详情、新建与删除，全部基于 MySQL 真实记录。
 *
 * <p>列表附带最后一条消息预览；详情包含消息、引用与 trace_step 轨迹；删除按依赖顺序级联清理。</p>
 */
@Service
public class ConversationServiceImpl implements ConversationService {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ConversationServiceImpl.class);

    /** 会话管理器。 */
    private final ConversationManager conversationManager;

    /** 链路管理器。 */
    private final TraceManager traceManager;

    /** Agent 服务。 */
    private final AgentService agentService;

    /**
     * 构造函数，注入依赖。
     *
     * @param conversationManager 会话管理器
     * @param traceManager        链路管理器
     * @param agentService        Agent 服务
     */
    public ConversationServiceImpl(ConversationManager conversationManager, TraceManager traceManager,
                                   AgentService agentService) {
        this.conversationManager = conversationManager;
        this.traceManager = traceManager;
        this.agentService = agentService;
    }

    /**
     * 查询会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话概要列表
     */
    @Override
    public List<ConversationSummaryRespVO> list(String tenantId, String userId) {
        return conversationManager.listConversations(tenantId, userId).stream()
                .map(c -> ConversationConvert.toSummary(c, conversationManager.lastMessage(c.getId())))
                .toList();
    }

    /**
     * 查询会话详情。
     *
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    @Override
    public ConversationDetailRespVO detail(String conversationId) {
        ConversationDO conversation = conversationManager.findById(conversationId);
        if (conversation == null) {
            throw new IllegalArgumentException("会话不存在: " + conversationId);
        }
        List<MessageRespVO> messages = conversationManager.listMessages(conversationId).stream()
                .map(m -> ConversationConvert.toMessage(m, conversationManager.listCitations(m.getId()).stream()
                        .map(ConversationConvert::toCitation).toList()))
                .toList();
        return ConversationConvert.toDetail(conversation, messages,
                traceManager.listByConversation(conversationId).stream().map(TraceConvert::toResp).toList());
    }

    /**
     * 新建会话：Agent 不存在时回落到第一个 Agent。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param agentId  Agent ID
     * @param title    标题
     * @return 新建会话
     */
    @Override
    public ConversationCreatedRespVO create(String tenantId, String userId, String agentId, String title) {
        AgentRespVO agent = resolveAgent(agentId);
        ConversationDO conversation = conversationManager.createConversation(tenantId, userId,
                agent.id(), agent.name(), title);
        return ConversationConvert.toCreated(conversation);
    }

    /**
     * 删除会话。
     *
     * @param conversationId 会话 ID
     */
    @Override
    public void delete(String conversationId) {
        conversationManager.deleteConversation(conversationId);
        log.debug("会话已删除：{}", conversationId);
    }

    /**
     * 解析 Agent，缺失时回落到第一个。
     *
     * @param agentId Agent ID
     * @return Agent
     */
    private AgentRespVO resolveAgent(String agentId) {
        if (agentId != null && !agentId.isBlank()) {
            try {
                return agentService.detail(agentId);
            } catch (IllegalArgumentException e) {
                log.warn("Agent 不存在，回落到默认 Agent：{}", agentId);
            }
        }
        List<AgentRespVO> agents = agentService.list(null, null, null);
        if (agents.isEmpty()) {
            throw new IllegalStateException("平台未配置任何 Agent");
        }
        return agents.get(0);
    }
}
