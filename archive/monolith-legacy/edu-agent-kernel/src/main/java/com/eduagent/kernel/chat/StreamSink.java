package com.eduagent.kernel.chat;

/**
 * 流式事件出口：由 API 层用 SSE 实现，Kernel 不依赖 Web 容器。
 * <p>
 * 在平台中的位置：ChatService 与传输层之间的抽象边界。运行时按
 * meta → memory → plan → prompt → retrieval → tool → route → cache → delta →
 * citations → usage → done 的顺序推送事件名与负载，API 层负责序列化为 SSE 帧。
 * 关键规则：返回值为 false 表示客户端已断开，服务端应立即停止后续推送。
 */
public interface StreamSink {

    /**
     * 推送一个流式事件。
     *
     * @param name 事件名（如 {@code delta} / {@code tool} / {@code done}）
     * @param data 事件负载，通常为 Map，由 API 层序列化
     * @return 返回 false 表示客户端已断开，服务端可提前终止。
     */
    boolean event(String name, Object data);
}
