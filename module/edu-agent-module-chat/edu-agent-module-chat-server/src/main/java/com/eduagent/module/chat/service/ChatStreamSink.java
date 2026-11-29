package com.eduagent.module.chat.service;

/**
 * 流式事件出口：由 Controller 用 SSE 实现，运行时只依赖该抽象。
 *
 * <p>事件按 meta → memory → plan → prompt → retrieval → tool → route → cache →
 * delta → citations → usage → done 的顺序推送；返回 false 表示客户端已断开，
 * 服务端应立即停止后续推送。</p>
 */
public interface ChatStreamSink {

    /**
     * 推送一个流式事件。
     *
     * @param name 事件名
     * @param data 事件负载
     * @return false 表示客户端已断开
     */
    boolean event(String name, Object data);
}
