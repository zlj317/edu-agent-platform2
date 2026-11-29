package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.chat.dal.dataobject.ConversationDO;
import com.eduagent.module.chat.dal.mapper.ConversationMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 会话查询管理器：封装运营看板使用的 conversation 窗口查询。
 */
@Component
public class ConversationQueryManager {

    /** 会话 Mapper。 */
    private final ConversationMapper conversationMapper;

    /**
     * 构造函数。
     *
     * @param conversationMapper 会话 Mapper
     */
    public ConversationQueryManager(ConversationMapper conversationMapper) {
        this.conversationMapper = conversationMapper;
    }

    /**
     * 查询窗口内会话（按更新时间倒序）。
     *
     * @param tenantId 租户 ID，为空表示不限租户
     * @param fromDate 起始日期
     * @return 会话列表
     */
    public List<ConversationDO> listRecentByTenant(String tenantId, String fromDate) {
        return conversationMapper.selectList(new LambdaQueryWrapper<ConversationDO>()
                .eq(tenantId != null && !tenantId.isBlank(), ConversationDO::getTenantId, tenantId)
                .ge(ConversationDO::getCreatedAt, fromDate)
                .orderByDesc(ConversationDO::getUpdatedAt));
    }
}
