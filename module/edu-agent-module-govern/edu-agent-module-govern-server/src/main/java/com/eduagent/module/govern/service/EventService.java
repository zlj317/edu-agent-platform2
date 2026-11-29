package com.eduagent.module.govern.service;

import java.util.List;
import java.util.Map;

/**
 * 领域事件服务：真实事件落库与读取。
 *
 * <p>对话完成、评测完成、告警触发等事件通过 {@link #publish} 写入 {@code event_log}，
 * Observability 与 Dashboard 的事件列表统一从数据库按时间倒序读取。</p>
 */
public interface EventService {

    /**
     * 发布一条领域事件。
     *
     * @param tenantId 租户 ID，可为空
     * @param topic    事件主题
     * @param type     事件类型
     * @param payload  事件负载（会被序列化为 JSON）
     */
    void publish(String tenantId, String topic, String type, Object payload);

    /**
     * 读取最近事件。
     *
     * @param limit 返回条数
     * @return 事件列表
     */
    List<Map<String, Object>> recent(int limit);
}
