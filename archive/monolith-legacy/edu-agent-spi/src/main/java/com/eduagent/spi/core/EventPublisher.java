package com.eduagent.spi.core;

/**
 * 领域事件发布（RocketMQ 异步解耦；本地实现落内存队列便于演示）。
 *
 * <p>使用场景：审计、用量、轨迹等旁路能力通过事件异步驱动，避免阻塞主链路。</p>
 *
 * <p>约束：发布应为非阻塞且失败不影响主流程；topic 建议按领域划分，type 用于标识事件类型。</p>
 */
public interface EventPublisher {

    /**
     * 发布领域事件。
     *
     * @param topic   事件主题（按领域/场景划分）
     * @param type    事件类型（消费方据此分发处理）
     * @param payload 事件载荷
     */
    void publish(String topic, String type, Object payload);
}
