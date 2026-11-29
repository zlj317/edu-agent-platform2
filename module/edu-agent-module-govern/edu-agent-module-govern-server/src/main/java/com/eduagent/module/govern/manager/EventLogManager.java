package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.govern.dal.dataobject.EventLogDO;
import com.eduagent.module.govern.dal.mapper.EventLogMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 领域事件管理器：封装 event_log 的写入与最近事件读取。
 */
@Component
public class EventLogManager {

    /** 事件 Mapper。 */
    private final EventLogMapper eventLogMapper;

    /**
     * 构造函数。
     *
     * @param eventLogMapper 事件 Mapper
     */
    public EventLogManager(EventLogMapper eventLogMapper) {
        this.eventLogMapper = eventLogMapper;
    }

    /**
     * 写入事件记录。
     *
     * @param event 事件记录
     */
    public void create(EventLogDO event) {
        eventLogMapper.insert(event);
    }

    /**
     * 读取最近事件（按发布时间倒序）。
     *
     * @param limit 返回条数
     * @return 事件列表
     */
    public List<EventLogDO> listRecent(int limit) {
        return eventLogMapper.selectList(new LambdaQueryWrapper<EventLogDO>()
                .orderByDesc(EventLogDO::getPublishedAt)
                .orderByDesc(EventLogDO::getId)
                .last("LIMIT " + limit));
    }
}
