package com.eduagent.spi.port;

import com.eduagent.spi.model.TraceRecord;

import java.util.List;

/**
 * 轨迹记录端口：步骤级 Span 双写（SkyWalking + 业务轨迹）。
 *
 * <p>使用场景：按会话/链路查询每一步的执行明细（输入、输出、耗时、状态），
 * 用于问题定位与链路回放。</p>
 */
public interface TracePort {

    /**
     * 写入一条轨迹步骤。
     *
     * @param trace 轨迹记录
     */
    void record(TraceRecord trace);

    /**
     * 按会话查询全部轨迹步骤。
     *
     * @param conversationId 会话 ID
     * @return 轨迹列表（按步骤号升序）
     */
    List<TraceRecord> listByConversation(String conversationId);

    /**
     * 查询最近若干条轨迹。
     *
     * @param limit 返回条数上限
     * @return 轨迹列表（按创建时间倒序）
     */
    List<TraceRecord> recent(int limit);

    /**
     * 按链路 ID 查询轨迹步骤。
     *
     * @param traceId 链路追踪 ID
     * @return 轨迹列表（按步骤号升序）
     */
    List<TraceRecord> listByTraceId(String traceId);
}
