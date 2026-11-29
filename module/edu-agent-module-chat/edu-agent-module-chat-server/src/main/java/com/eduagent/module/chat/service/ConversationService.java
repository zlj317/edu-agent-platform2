package com.eduagent.module.chat.service;

import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;

import java.util.List;

/**
 * 会话服务：会话列表、详情、新建与删除。
 */
public interface ConversationService {

    /**
     * 查询某租户下某用户的会话列表。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 会话概要列表
     */
    List<ConversationSummaryRespVO> list(String tenantId, String userId);

    /**
     * 查询会话详情（含消息、引用与轨迹）。
     *
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    ConversationDetailRespVO detail(String conversationId);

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
     * 删除会话及其级联数据。
     *
     * @param conversationId 会话 ID
     */
    void delete(String conversationId);
}
