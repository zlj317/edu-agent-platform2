package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 领域事件数据对象，对应表 {@code event_log}。
 *
 * <p>对话完成、评测完成、告警触发等真实事件由业务服务写入本表，Observability 与
 * Dashboard 的事件列表均从数据库读取，重启后仍然保留。</p>
 */
@TableName("event_log")
public class EventLogDO extends BaseDO {

    /** 事件 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID，可为空表示平台级事件。 */
    private String tenantId;

    /** 事件主题，如 agent.chat.completed。 */
    private String topic;

    /** 事件类型编码，如 CHAT_COMPLETED。 */
    private String type;

    /** 事件负载，JSON 字符串或纯文本。 */
    private String payload;

    /** 发布时间（yyyy-MM-dd HH:mm:ss）。 */
    private String publishedAt;

    /** 获取事件 ID。 @return 事件 ID */
    public String getId() { return id; }

    /** 设置事件 ID。 @param id 事件 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取事件主题。 @return 事件主题 */
    public String getTopic() { return topic; }

    /** 设置事件主题。 @param topic 事件主题 */
    public void setTopic(String topic) { this.topic = topic; }

    /** 获取事件类型。 @return 事件类型 */
    public String getType() { return type; }

    /** 设置事件类型。 @param type 事件类型 */
    public void setType(String type) { this.type = type; }

    /** 获取事件负载。 @return 事件负载 */
    public String getPayload() { return payload; }

    /** 设置事件负载。 @param payload 事件负载 */
    public void setPayload(String payload) { this.payload = payload; }

    /** 获取发布时间。 @return 发布时间 */
    public String getPublishedAt() { return publishedAt; }

    /** 设置发布时间。 @param publishedAt 发布时间 */
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
}
