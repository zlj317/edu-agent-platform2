package com.eduagent.module.govern.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.dal.dataobject.EventLogDO;
import com.eduagent.module.govern.manager.EventLogManager;
import com.eduagent.module.govern.service.EventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 领域事件服务实现：事件写入 event_log，读取时按发布时间倒序。
 *
 * <p>写库失败仅记录告警日志，不影响事件生产方的主流程。</p>
 */
@Service
public class EventServiceImpl implements EventService {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(EventServiceImpl.class);

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 事件日志管理器。 */
    private final EventLogManager eventLogManager;

    /**
     * 构造函数。
     *
     * @param eventLogManager 事件日志管理器
     */
    public EventServiceImpl(EventLogManager eventLogManager) {
        this.eventLogManager = eventLogManager;
    }

    /**
     * 发布事件并持久化。
     *
     * @param tenantId 租户 ID
     * @param topic    主题
     * @param type     类型
     * @param payload  负载
     */
    @Override
    public void publish(String tenantId, String topic, String type, Object payload) {
        EventLogDO event = new EventLogDO();
        event.setId(Ids.of("EVT"));
        event.setTenantId(tenantId);
        event.setTopic(topic);
        event.setType(type);
        event.setPayload(payload == null ? null : GovernConvert.json(payload));
        event.setPublishedAt(LocalDateTime.now().format(TS));
        try {
            eventLogManager.create(event);
        } catch (Exception e) {
            log.warn("事件写入失败：topic={}, error={}", topic, e.getMessage());
        }
    }

    /**
     * 读取最近事件。
     *
     * @param limit 返回条数，夹在 1~200
     * @return 事件列表
     */
    @Override
    public List<Map<String, Object>> recent(int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        List<EventLogDO> rows = eventLogManager.listRecent(size);
        return rows.stream().map(GovernConvert::eventToMap).toList();
    }
}
