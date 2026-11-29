package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.mapper.TraceStepMapper;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 轨迹步骤查询管理器：封装运营看板与评测中心使用的 trace_step 查询。
 */
@Component
public class TraceStepQueryManager {

    /** 轨迹 Mapper。 */
    private final TraceStepMapper traceStepMapper;

    /**
     * 构造函数。
     *
     * @param traceStepMapper 轨迹 Mapper
     */
    public TraceStepQueryManager(TraceStepMapper traceStepMapper) {
        this.traceStepMapper = traceStepMapper;
    }

    /**
     * 查询指定日期之后的轨迹步骤。
     *
     * @param fromDate 起始日期
     * @return 轨迹步骤
     */
    public List<TraceStepDO> listSince(String fromDate) {
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .ge(TraceStepDO::getCreatedAt, fromDate));
    }

    /**
     * 查询会话下的轨迹步骤（限定起始日期）。
     *
     * @param conversationIds 会话 ID 集合
     * @param fromDate        起始日期
     * @return 轨迹步骤
     */
    public List<TraceStepDO> listByConversationIds(Collection<String> conversationIds, String fromDate) {
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .in(TraceStepDO::getConversationId, conversationIds)
                .ge(TraceStepDO::getCreatedAt, fromDate));
    }

    /**
     * 查询指定类型的最近轨迹步骤（按创建时间倒序）。
     *
     * @param type  步骤类型
     * @param limit 条数
     * @return 轨迹步骤
     */
    public List<TraceStepDO> listRecentByType(String type, int limit) {
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .eq(TraceStepDO::getType, type)
                .orderByDesc(TraceStepDO::getCreatedAt)
                .last("LIMIT " + limit));
    }
}
