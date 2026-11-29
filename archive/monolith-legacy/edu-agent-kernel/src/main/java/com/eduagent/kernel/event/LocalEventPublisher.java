package com.eduagent.kernel.event;

import com.eduagent.spi.core.EventPublisher;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 领域事件发布（演示实现：内存事件流，生产替换为 RocketMQ 5.5）。
 * <p>
 * 在平台中的位置：Kernel 层的事件出口，实现 SPI 的 {@link EventPublisher}。
 * Chat 运行时在会话完成、Eval/Billing 等域在关键动作后调用 {@link #publish}，
 * Dashboard / Observability 再通过 {@link #recent(int)} 读取最近事件做实时看板。
 * 关键规则：只保留最近 80 条事件用于展示，不承担可靠投递语义。
 */
@Component
public class LocalEventPublisher implements EventPublisher {

    /** 事件时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 最近事件环形缓冲：使用写时复制列表保证多线程发布与读取安全，容量上限 80 条。 */
    private final List<Map<String, Object>> recent = new CopyOnWriteArrayList<>();

    /**
     * 发布一条领域事件到内存事件流。
     *
     * @param topic   事件主题，如 {@code agent.chat.completed}
     * @param type    事件类型标识，如 {@code CHAT_COMPLETED}
     * @param payload 事件负载，可为任意对象（通常是 Map）
     */
    @Override
    public void publish(String topic, String type, Object payload) {
        Map<String, Object> event = new LinkedHashMap<>();
        // 事件 ID 使用纳秒时间戳的 36 进制表示，保证演示环境下基本唯一且足够短
        event.put("id", "EVT-" + Long.toString(System.nanoTime(), 36));
        event.put("topic", topic);
        event.put("type", type);
        event.put("payload", payload);
        event.put("publishedAt", LocalDateTime.now().format(TS));
        // 新事件插入队首，便于 Dashboard 按“最新优先”直接截取
        recent.add(0, event);
        // 容量控制：超过 80 条时从尾部淘汰最旧事件
        while (recent.size() > 80) {
            recent.remove(recent.size() - 1);
        }
    }

    /**
     * 读取最近的事件列表。
     *
     * @param limit 期望返回的最大条数
     * @return 按发布时间倒序的事件副本列表；返回副本以免调用方修改内部缓冲
     */
    public List<Map<String, Object>> recent(int limit) {
        return new ArrayList<>(recent.stream().limit(limit).toList());
    }
}
